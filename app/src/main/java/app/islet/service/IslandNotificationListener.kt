package app.islet.service

import android.os.SystemClock
import app.islet.core.NavigationActivity
import app.islet.core.TravelSense
import android.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import app.islet.core.IslandAction
import app.islet.core.roleFor
import app.islet.core.TransferDoneAlert
import app.islet.core.TransferActivity
import android.media.AudioManager
import android.media.AudioDeviceInfo
import android.media.AudioDeviceCallback
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.islet.core.AppInfo
import app.islet.core.ArtColors
import app.islet.core.IconLoader
import app.islet.core.IslandColors
import app.islet.core.IslandHub
import app.islet.core.Launch
import app.islet.core.MediaActivity
import app.islet.core.MediaControls
import app.islet.core.NotificationAlert
import app.islet.core.Skip
import app.islet.core.TimerActivity
import app.islet.core.TimerKeeper
import app.islet.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import app.islet.core.LiveUpdateActivity
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Reads media sessions (title, artist, album artwork straight from Spotify, YouTube Music, …)
 * and ongoing notifications (timers, calls, navigation, live updates).
 */
class IslandNotificationListener : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sessionManager: MediaSessionManager? = null
    private val sessions = LinkedHashMap<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private val alertSignatures = HashMap<String, Int>()

    private var mediaJob: Job? = null
    private var offJob: Job? = null
    private class Art(val key: String, val image: ImageBitmap?, val accent: Int, val palette: List<Int>)

    private var artCache: Art? = null

    private val sense = TravelSense()
    private val player by lazy { PlayerControl(this, handler) }

    private val timers = TimerKeeper()

    /** Transfers in progress: notification key → last known state. */
    private val transfers = HashMap<String, TransferActivity>()

    private val outputCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) = refreshOutput()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) = refreshOutput()
    }
    private var currentToken: MediaSession.Token? = null
    private var hiddenPausedToken: MediaSession.Token? = null
    private var lastPlaying = false
    private val hidePausedMedia = Runnable {
        hiddenPausedToken = currentToken
        removeMedia()
    }

    /** Also stops a cover that is still loading – it would bring back a player that is gone. */
    private fun removeMedia() {
        mediaJob?.cancel()
        IslandHub.remove(MEDIA_KEY)
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> onSessions(list) }

    private fun component() = ComponentName(this, IslandNotificationListener::class.java)

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        SettingsStore.init(this)
        IslandHub.listenerConnected.value = true
        val manager = getSystemService(MediaSessionManager::class.java)
        sessionManager = manager
        runCatching {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component(), handler)
            onSessions(manager.getActiveSessions(component()))
        }
        // One that can't be read must not keep the others away.
        runCatching { activeNotifications }.getOrNull()?.forEach { sbn -> runCatching { handle(sbn, initial = true) } }
        getSystemService(AudioManager::class.java).registerAudioDeviceCallback(outputCallback, handler)
        offJob?.cancel()
        // Another player may be next in line when the music app is turned off, or on again.
        offJob = scope.launch { SettingsStore.state.map { it.offApps }.distinctUntilChanged().drop(1).collect { refreshMedia() } }
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        IslandHub.listenerConnected.value = false
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        sessions.values.forEach { (c, cb) -> runCatching { c.unregisterCallback(cb) } }
        sessions.clear()
        handler.removeCallbacks(hidePausedMedia)
        mediaJob?.cancel()
        offJob?.cancel()
        getSystemService(AudioManager::class.java).unregisterAudioDeviceCallback(outputCallback)
        IslandHub.removeWhere { it.startsWith("n:") || it == MEDIA_KEY }
        requestRebind(component())
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn, initial = false)

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap?, reason: Int) = gone(sbn, reason)

    private val timerOver = Runnable { endTimers(timers.over(System.currentTimeMillis())) }

    private fun endTimers(keys: List<String>) {
        keys.forEach(IslandHub::remove)
        handler.removeCallbacks(timerOver)
        // The app itself rings then. The moment in between is for its own notification.
        timers.nextEnd()?.let { handler.postDelayed(timerOver, (it - System.currentTimeMillis()).coerceAtLeast(0) + 1_500) }
    }

    private fun keeps(sbn: StatusBarNotification, reason: Int): Boolean {
        val kept = timers.lost(IslandHub["n:" + sbn.key], IslandHub.awakeFor, IslandHub.frontPackage == sbn.packageName, System.currentTimeMillis(), reason)
        if (kept) endTimers(emptyList())
        return kept
    }

    /** An app came to the front: it knows better than a timer that was only kept. */
    fun onOpened(packageName: String) = endTimers(timers.opened(packageName))

    private val catchUp = Runnable {
        endTimers(timers.over(System.currentTimeMillis()))
        if (!getSystemService(KeyguardManager::class.java).isKeyguardLocked) IslandHub.frontPackage?.let(::onOpened)
        // Whatever still runs but got lost on the way comes back.
        runCatching { activeNotifications }.getOrNull()?.forEach { sbn ->
            if (IslandHub["n:" + sbn.key] == null && (sbn.isOngoing || NotificationParser.isClock(sbn.packageName))) runCatching { handle(sbn, initial = true) }
        }
    }

    private fun gone(sbn: StatusBarNotification, reason: Int) {
        if (!keeps(sbn, reason)) IslandHub.remove("n:" + sbn.key)
        player.forget(sbn)
        alertSignatures.remove(sbn.key)
        sense.forget("n:" + sbn.key)
        // Gone right at the end of the bar: it arrived.
        transfers.remove(sbn.key)?.let { if ((it.progress ?: 0f) > 0.97f) announceTransfer(it) }
    }

    // ---------------------------------------------------------------------------------------------
    // Notifications
    // ---------------------------------------------------------------------------------------------

    private fun handle(sbn: StatusBarNotification, initial: Boolean) {
        if (sbn.packageName == packageName) return
        player.remember(sbn)
        val activity = runCatching { NotificationParser.parse(this, sbn) }.getOrNull()
            .let { if (it is TimerActivity) it.after(IslandHub[it.key]) else it }
            // The heading of a group with a bar of its own only counts if nothing in the group has one.
            ?.takeUnless { it is LiveUpdateActivity && sbn.isHeading && hasMembers(sbn) }
        if (activity != null) {
            SettingsStore.seen(activity.packageName)
            endTimers(timers.posted(activity))
            if (activity is TransferActivity) transfers[sbn.key] = activity
            if (activity is NavigationActivity) {
                val mode = sense.refine(activity.key, activity.trip.mode, activity.meters, SystemClock.elapsedRealtime(), IslandHub.speed.value)
                IslandHub.put(if (mode == activity.mode) activity else NavigationActivity(
                    activity.key, activity.packageName, activity.primary, activity.secondary, activity.maneuver, activity.appIcon, activity.open, activity.turn, activity.trip, mode,
                ))
                return
            }
            IslandHub.put(activity)
            return
        }
        if (keeps(sbn, REASON_UNREADABLE)) return
        IslandHub.remove("n:" + sbn.key)
        val e = sbn.notification?.extras
        val title = e?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = e?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val finished = transfers.remove(sbn.key)
        if (finished != null && NotificationParser.saysDone("$title $text")) {
            announceTransfer(finished)
            return
        }
        if (SettingsStore.current.isOff(sbn.packageName)) return
        if (!initial && SettingsStore.current.payments) {
            val open: (() -> Unit)? = sbn.notification?.contentIntent?.let { pi -> { Launch.pendingIntent(this, pi) } }
            val payment = Payments.parse(sbn.packageName, title, text, open)
            val signature = (title + text).hashCode()
            if (payment != null && alertSignatures.put(sbn.key, signature) != signature) {
                IslandHub.showAlert(payment)
                return
            }
        }
        maybeAlert(sbn, initial)
    }

    private val StatusBarNotification.isHeading: Boolean get() = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0

    private fun hasMembers(heading: StatusBarNotification) = runCatching { activeNotifications }.getOrNull().orEmpty().any { it.groupKey == heading.groupKey && !it.isHeading }

    private fun announceTransfer(t: TransferActivity) {
        if (SettingsStore.current.transfers && !SettingsStore.current.isOff(t.packageName)) IslandHub.showAlert(TransferDoneAlert(t.text.ifEmpty { t.title }, t.incoming, t.open))
    }

    private fun maybeAlert(sbn: StatusBarNotification, initial: Boolean) {
        if (initial || !SettingsStore.current.notifications) return
        val n = sbn.notification ?: return
        if (sbn.isOngoing || n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (sbn.packageName == "android" || sbn.packageName == "com.android.systemui") return
        val template = n.extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        if (template.contains("MediaStyle")) return
        val ranking = Ranking()
        if (currentRanking?.getRanking(sbn.key, ranking) == true) {
            if (ranking.importance < NotificationManager.IMPORTANCE_DEFAULT) return
            if (ranking.isSuspended) return
            if (ranking.suppressedVisualEffects and NotificationManager.Policy.SUPPRESSED_EFFECT_PEEK != 0) return
        }
        val e = n.extras
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (e.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: e.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return
        val signature = (title + "\u0000" + text).hashCode()
        val previous = alertSignatures.put(sbn.key, signature)
        if (previous == signature) return
        if (previous != null && n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0) return
        val pkg = sbn.packageName
        val appIcon = AppInfo.icon(this, pkg)
        SettingsStore.seen(pkg)
        IslandHub.showNotification(
            NotificationAlert(
                key = sbn.key,
                packageName = pkg,
                appName = AppInfo.label(this, pkg),
                title = title,
                text = text,
                icon = IconLoader.load(this, n.getLargeIcon(), 128),
                appIcon = appIcon,
                open = n.contentIntent?.let { pi -> { Launch.pendingIntent(this, pi) } },
                accent = n.color.takeIf { it != Notification.COLOR_DEFAULT && Color.alpha(it) > 0 }?.let { ArtColors.forDarkBackground(it) }
                    ?: appIcon?.let { runCatching { ArtColors.accent(it.asAndroidBitmap()) }.getOrNull() } ?: IslandColors.Sky,
                // Answers that need a keyboard don't work inside the island.
                actions = n.actions.orEmpty().filter { it.remoteInputs.isNullOrEmpty() && !it.title.isNullOrBlank() && it.actionIntent != null }.take(2)
                    .map { action -> IslandAction(action.title.toString(), roleFor(action.title)) { Launch.pendingIntent(this, action.actionIntent) } },
            )
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Media sessions
    // ---------------------------------------------------------------------------------------------

    private fun onSessions(list: List<MediaController>?) {
        val controllers = list.orEmpty()
        val tokens = controllers.map { it.sessionToken }.toSet()
        val it = sessions.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next()
            if (entry.key !in tokens) {
                runCatching { entry.value.first.unregisterCallback(entry.value.second) }
                it.remove()
            }
        }
        for (c in controllers) {
            if (c.sessionToken in sessions) continue
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = refreshMedia()
                override fun onMetadataChanged(metadata: MediaMetadata?) = refreshMedia()
                override fun onSessionDestroyed() {
                    sessions.remove(c.sessionToken)
                    refreshMedia()
                }
            }
            c.registerCallback(cb, handler)
            sessions[c.sessionToken] = c to cb
        }
        refreshMedia()
    }

    private fun isPlaying(state: PlaybackState?): Boolean =
        state?.state == PlaybackState.STATE_PLAYING || state?.state == PlaybackState.STATE_BUFFERING

    private fun refreshMedia() {
        val controllers = sessions.values.map { it.first }.filterNot { SettingsStore.current.isOff(it.packageName) }
        val playing = controllers.firstOrNull { it.metadata != null && isPlaying(it.playbackState) }
        val candidate = playing ?: controllers
            .filter { it.metadata != null && it.playbackState?.state == PlaybackState.STATE_PAUSED }
            .maxByOrNull { it.playbackState?.lastPositionUpdateTime ?: 0L }

        if (candidate == null) {
            handler.removeCallbacks(hidePausedMedia)
            currentToken = null
            lastPlaying = false
            removeMedia()
            return
        }
        val token = candidate.sessionToken
        val nowPlaying = candidate === playing
        if (nowPlaying) {
            hiddenPausedToken = null
            handler.removeCallbacks(hidePausedMedia)
        } else {
            if (hiddenPausedToken == token) {
                removeMedia()
                return
            }
            if (lastPlaying || currentToken != token) {
                handler.removeCallbacks(hidePausedMedia)
                val timeout = SettingsStore.current.pausedMediaTimeout
                if (timeout > 0) handler.postDelayed(hidePausedMedia, timeout * 1000L)
            }
        }
        lastPlaying = nowPlaying
        currentToken = token
        publish(candidate, nowPlaying)
    }

    private fun publish(c: MediaController, playing: Boolean) {
        val md = c.metadata ?: return
        val state = c.playbackState
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        val bitmap = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val artUri = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI) ?: md.getString(MediaMetadata.METADATA_KEY_ART_URI)
        val artKey = "$title|$artist|${bitmap?.generationId}|${bitmap?.width}|$artUri"
        val actions = state?.actions ?: 0L
        val controls = object : MediaControls {
            override fun playPause() = player.playPause(c)
            override fun next() = player.press(c, Skip.Press.Next)
            override fun previous() = player.press(c, Skip.Press.Previous)
            override fun seekTo(positionMs: Long) = c.transportControls.seekTo(positionMs)
        }
        val pkg = c.packageName
        SettingsStore.seen(pkg)
        val build = { a: Art ->
            MediaActivity(
                key = MEDIA_KEY,
                packageName = pkg,
                title = title,
                artist = artist,
                art = a.image,
                accent = a.accent,
                palette = a.palette,
                output = AudioOutputs.current(this, c),
                openOutput = { AudioOutputs.openSwitcher(this, pkg, c.sessionToken) },
                playing = playing,
                durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION),
                positionMs = state?.position ?: 0L,
                positionAt = state?.lastPositionUpdateTime ?: android.os.SystemClock.elapsedRealtime(),
                speed = state?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
                canPrev = player.possible(c, Skip.Press.Previous),
                canNext = player.possible(c, Skip.Press.Next),
                canSeek = actions and PlaybackState.ACTION_SEEK_TO != 0L,
                controls = controls,
                open = { if (!Launch.pendingIntent(this, c.sessionActivity)) Launch.app(this, pkg) },
            )
        }
        // Skipping quickly: the cover of the song before must not overtake this one.
        mediaJob?.cancel()
        val cached = artCache
        if (cached != null && cached.key == artKey) {
            IslandHub.put(build(cached))
            return
        }
        mediaJob = scope.launch {
            val art = withContext(Dispatchers.Default) { processArt(artKey, bitmap, artUri) }
            artCache = art
            IslandHub.put(build(art))
        }
    }

    private fun refreshOutput() {
        if (IslandHub[MEDIA_KEY] != null) refreshMedia()
    }

    private fun processArt(key: String, bitmap: Bitmap?, uri: String?): Art {
        val source = bitmap ?: uri?.let { loadUri(it) } ?: return Art(key, null, IslandColors.White, emptyList())
        return runCatching {
            val soft = if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source
            val maxSide = max(soft.width, soft.height)
            val scaled = if (maxSide > 320) {
                val f = 320f / maxSide
                Bitmap.createScaledBitmap(soft, (soft.width * f).toInt().coerceAtLeast(1), (soft.height * f).toInt().coerceAtLeast(1), true)
            } else soft
            Art(key, scaled.asImageBitmap(), ArtColors.accent(scaled), ArtColors.palette(scaled))
        }.getOrElse { Art(key, null, IslandColors.White, emptyList()) }
    }

    private fun loadUri(value: String): Bitmap? = runCatching {
        val uri = Uri.parse(value)
        if (uri.scheme !in setOf("content", "file", "android.resource")) return null
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val side = max(info.size.width, info.size.height)
            if (side > 320) {
                val f = 320f / side
                decoder.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
            }
        }
    }.getOrNull()

    companion object {
        const val MEDIA_KEY = "media"

        /** Not from Android: the notification is still there, but there is no timer in it any more. */
        private const val REASON_UNREADABLE = -1

        /** The display came on, or the phone was unlocked. */
        fun onAwake(context: Context) {
            val listener = instance
            if (listener == null) {
                // Android has let go of the listener and forgot to come back.
                if (NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName))
                    runCatching { requestRebind(ComponentName(context, IslandNotificationListener::class.java)) }
                return
            }
            listener.handler.removeCallbacks(listener.catchUp)
            listener.handler.postDelayed(listener.catchUp, 900)
        }

        /** For the report in the app. */
        val timerLog: List<String> get() = instance?.timers?.log?.toList().orEmpty()

        /** The connected listener, used by the in-app diagnostics. */
        @Volatile
        var instance: IslandNotificationListener? = null
            private set
    }
}
