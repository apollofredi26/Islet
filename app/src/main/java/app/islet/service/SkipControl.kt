package app.islet.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Handler
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import app.islet.core.Launch
import app.islet.core.Skip
import app.islet.core.Skip.Way

/** Presses next or previous and looks whether it helped, see [Skip]. */
class SkipControl(private val context: Context, private val handler: Handler) {
    private class Buttons(val key: String, val previous: PendingIntent?, val next: PendingIntent?)
    private class Attempt(val c: MediaController, val forward: Boolean, val ways: List<Way>, val before: Skip.Moment, var index: Int, var at: Long, val check: Runnable)

    private val audio = context.getSystemService(AudioManager::class.java)
    private val buttons = HashMap<String, Buttons>()
    private val learned = HashMap<String, Way>()
    private var running: Attempt? = null

    /** Remembers the buttons of a player's own notification. */
    fun remember(sbn: StatusBarNotification) {
        val n = sbn.notification ?: return
        val template = n.extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
        if (!template.contains("MediaStyle") && !template.contains("MediaCustomViewStyle")) return
        val all = n.actions.orEmpty()
        var previous = all.firstOrNull { Skip.isPrevious(it.title?.toString().orEmpty()) }
        var next = all.firstOrNull { Skip.isNext(it.title?.toString().orEmpty()) }
        // Without readable names: the three buttons of the small player are previous, play, next.
        val small = n.extras.getIntArray(Notification.EXTRA_COMPACT_ACTIONS)
        if (previous == null && next == null && small != null && small.size == 3) {
            previous = all.getOrNull(small[0])
            next = all.getOrNull(small[2])
        }
        buttons[sbn.packageName] = Buttons(sbn.key, previous?.actionIntent, next?.actionIntent)
    }

    fun forget(sbn: StatusBarNotification) {
        if (buttons[sbn.packageName]?.key == sbn.key) buttons.remove(sbn.packageName)
    }

    /** A button is only grey if there is nothing to skip to: neither announced nor offered, and no track with an end. */
    fun possible(c: MediaController, forward: Boolean): Boolean =
        announced(c, forward) || button(c, forward) != null || custom(c, forward) != null ||
            (c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L) > 0L

    fun skip(c: MediaController, forward: Boolean) {
        val now = SystemClock.elapsedRealtime()
        val last = running
        if (last != null) {
            handler.removeCallbacks(last.check)
            // Pressed again although nothing has happened yet: don't insist on what doesn't work.
            if (last.c.sessionToken == c.sessionToken && last.forward == forward && now - last.at > IMPATIENT_MS && !Skip.worked(last.before, moment(c))) return next(last)
            if (last.c.sessionToken == c.sessionToken && last.forward == forward && Skip.worked(last.before, moment(c))) learn(last)
        }
        val ways = Skip.ways(announced(c, forward), button(c, forward) != null, custom(c, forward) != null, learned[id(c, forward)])
        lateinit var attempt: Attempt
        attempt = Attempt(c, forward, ways, moment(c), 0, now, Runnable { check(attempt) })
        running = attempt
        press(attempt)
    }

    private fun check(a: Attempt) {
        if (Skip.worked(a.before, moment(a.c))) {
            learn(a)
            running = null
        } else next(a)
    }

    private fun next(a: Attempt) {
        // It worked once and doesn't any more: look again from the start at the next press.
        learned.remove(id(a.c, a.forward))
        if (++a.index >= a.ways.size) {
            running = null
            return
        }
        a.at = SystemClock.elapsedRealtime()
        running = a
        press(a)
    }

    private fun learn(a: Attempt) {
        learned[id(a.c, a.forward)] = a.ways[a.index.coerceAtMost(a.ways.lastIndex)]
    }

    private fun press(a: Attempt) {
        val c = a.c
        runCatching {
            when (a.ways[a.index]) {
                Way.Command -> if (a.forward) c.transportControls.skipToNext() else c.transportControls.skipToPrevious()
                Way.Button -> button(c, a.forward)?.let { Launch.pendingIntent(context, it) }
                Way.Custom -> custom(c, a.forward)?.let { c.transportControls.sendCustomAction(it, it.extras) }
                Way.Key -> keys(a.forward) { c.dispatchMediaButtonEvent(it) }
                Way.Headset -> keys(a.forward) { audio.dispatchMediaKeyEvent(it) }
            }
        }
        handler.postDelayed(a.check, CHECK_MS)
    }

    private inline fun keys(forward: Boolean, send: (KeyEvent) -> Unit) {
        val code = if (forward) KeyEvent.KEYCODE_MEDIA_NEXT else KeyEvent.KEYCODE_MEDIA_PREVIOUS
        val t = SystemClock.uptimeMillis()
        send(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
        send(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0))
    }

    private fun id(c: MediaController, forward: Boolean) = c.packageName + if (forward) ">" else "<"

    private fun announced(c: MediaController, forward: Boolean): Boolean {
        val actions = c.playbackState?.actions ?: 0L
        return actions == 0L || actions and (if (forward) PlaybackState.ACTION_SKIP_TO_NEXT else PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L
    }

    private fun button(c: MediaController, forward: Boolean) = buttons[c.packageName]?.let { if (forward) it.next else it.previous }

    private fun custom(c: MediaController, forward: Boolean) = c.playbackState?.customActions?.firstOrNull {
        val name = "${it.action} ${it.name}"
        if (forward) Skip.isNext(name) else Skip.isPrevious(name)
    }

    private fun moment(c: MediaController): Skip.Moment {
        val m = c.metadata
        val s = c.playbackState
        val position = if (s == null) 0L else if (s.state == PlaybackState.STATE_PLAYING) s.position + ((SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong() else s.position
        return Skip.Moment(
            track = listOf(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_MEDIA_ID).joinToString("|") { m?.getString(it).orEmpty() },
            positionMs = position,
            changing = s?.state == PlaybackState.STATE_SKIPPING_TO_NEXT || s?.state == PlaybackState.STATE_SKIPPING_TO_PREVIOUS ||
                s?.state == PlaybackState.STATE_BUFFERING || s?.state == PlaybackState.STATE_CONNECTING,
        )
    }

    companion object {
        /** Long enough for a player that loads the next song over a slow connection. */
        private const val CHECK_MS = 1_700L
        private const val IMPATIENT_MS = 700L
    }
}
