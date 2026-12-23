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
import app.islet.core.Skip.Press
import app.islet.core.Skip.Way

/** Presses a button of a player and looks whether it helped, see [Skip]. */
class PlayerControl(private val context: Context, private val handler: Handler) {
    private class Buttons(val key: String, val previous: PendingIntent?, val next: PendingIntent?, val play: PendingIntent?, val pause: PendingIntent?)
    private class Attempt(val c: MediaController, val press: Press, val ways: List<Way>, val before: Skip.Moment, var index: Int, var at: Long, val check: Runnable)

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
        fun named(press: Press) = all.firstOrNull { Skip.means(press, it.title?.toString().orEmpty()) }
        var previous = named(Press.Previous)
        var next = named(Press.Next)
        var play = named(Press.Play)
        var pause = named(Press.Pause)
        // Without readable names: the three buttons of the small player are previous, play, next.
        val small = n.extras.getIntArray(Notification.EXTRA_COMPACT_ACTIONS)
        if (small != null && small.size == 3) {
            if (previous == null && next == null) {
                previous = all.getOrNull(small[0])
                next = all.getOrNull(small[2])
            }
            if (play == null && pause == null) {
                val middle = all.getOrNull(small[1])
                if (middle != null && middle !== previous && middle !== next) {
                    play = middle
                    pause = middle
                }
            }
        }
        buttons[sbn.packageName] = Buttons(sbn.key, previous?.actionIntent, next?.actionIntent, play?.actionIntent, pause?.actionIntent)
    }

    fun forget(sbn: StatusBarNotification) {
        if (buttons[sbn.packageName]?.key == sbn.key) buttons.remove(sbn.packageName)
    }

    /** A button is only grey if there is nothing to skip to: neither announced nor offered, and no track with an end. */
    fun possible(c: MediaController, press: Press): Boolean =
        announced(c, press) || button(c, press) != null || custom(c, press) != null ||
            (c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L) > 0L

    fun playPause(c: MediaController) = press(c, if (moment(c).playing) Press.Pause else Press.Play)

    fun press(c: MediaController, press: Press) {
        val now = SystemClock.elapsedRealtime()
        val last = running
        if (last != null) {
            handler.removeCallbacks(last.check)
            val same = last.c.sessionToken == c.sessionToken && last.press == press
            val worked = Skip.worked(press, last.before, moment(c))
            // Pressed again although nothing has happened yet: don't insist on what doesn't work.
            if (same && !worked && now - last.at > IMPATIENT_MS) return next(last)
            if (same && worked) learn(last)
        }
        val ways = Skip.ways(press, announced(c, press), button(c, press) != null, custom(c, press) != null, learned[id(c, press)] ?: known(c, press))
        lateinit var attempt: Attempt
        attempt = Attempt(c, press, ways, moment(c), 0, now, Runnable { check(attempt) })
        running = attempt
        go(attempt)
    }

    /** A player that ignores one command mostly ignores the others too, so what helped there comes first here. */
    private fun known(c: MediaController, press: Press): Way? =
        Press.entries.filter { it != press }.firstNotNullOfOrNull { learned[id(c, it)] }?.takeIf {
            (it != Way.Button || button(c, press) != null) && (it != Way.Custom || custom(c, press) != null)
        }

    private fun check(a: Attempt) {
        if (Skip.worked(a.press, a.before, moment(a.c))) {
            learn(a)
            running = null
        } else next(a)
    }

    private fun next(a: Attempt) {
        // It worked once and doesn't any more: look again from the start at the next press.
        learned.remove(id(a.c, a.press))
        if (++a.index >= a.ways.size) {
            running = null
            return
        }
        a.at = SystemClock.elapsedRealtime()
        running = a
        go(a)
    }

    private fun learn(a: Attempt) {
        learned[id(a.c, a.press)] = a.ways[a.index.coerceAtMost(a.ways.lastIndex)]
    }

    private fun go(a: Attempt) {
        val c = a.c
        runCatching {
            when (a.ways[a.index]) {
                Way.Command -> with(c.transportControls) {
                    when (a.press) {
                        Press.Next -> skipToNext()
                        Press.Previous -> skipToPrevious()
                        Press.Play -> play()
                        Press.Pause -> pause()
                    }
                }
                Way.Button -> button(c, a.press)?.let { Launch.pendingIntent(context, it) }
                Way.Custom -> custom(c, a.press)?.let { c.transportControls.sendCustomAction(it, it.extras) }
                Way.Key -> keys(a.press) { c.dispatchMediaButtonEvent(it) }
                Way.Headset -> keys(a.press) { audio.dispatchMediaKeyEvent(it) }
            }
        }
        handler.postDelayed(a.check, if (a.press.skips) CHECK_SKIP_MS else CHECK_PLAY_MS)
    }

    private inline fun keys(press: Press, send: (KeyEvent) -> Unit) {
        // Play and pause have a key each. The common one would switch back what a slow player has just done.
        val code = when (press) {
            Press.Next -> KeyEvent.KEYCODE_MEDIA_NEXT
            Press.Previous -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            Press.Play -> KeyEvent.KEYCODE_MEDIA_PLAY
            Press.Pause -> KeyEvent.KEYCODE_MEDIA_PAUSE
        }
        val t = SystemClock.uptimeMillis()
        send(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
        send(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0))
    }

    private fun id(c: MediaController, press: Press) = "${c.packageName}|$press"

    private fun announced(c: MediaController, press: Press): Boolean {
        val actions = c.playbackState?.actions ?: 0L
        return actions == 0L || actions and when (press) {
            Press.Next -> PlaybackState.ACTION_SKIP_TO_NEXT
            Press.Previous -> PlaybackState.ACTION_SKIP_TO_PREVIOUS
            Press.Play -> PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE
            Press.Pause -> PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE
        } != 0L
    }

    private fun button(c: MediaController, press: Press) = buttons[c.packageName]?.let {
        when (press) {
            Press.Next -> it.next
            Press.Previous -> it.previous
            Press.Play -> it.play
            Press.Pause -> it.pause
        }
    }

    private fun custom(c: MediaController, press: Press) =
        c.playbackState?.customActions?.firstOrNull { Skip.means(press, "${it.action} ${it.name}") }

    private fun moment(c: MediaController): Skip.Moment {
        val m = c.metadata
        val s = c.playbackState
        val position = if (s == null) 0L else if (s.state == PlaybackState.STATE_PLAYING) s.position + ((SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong() else s.position
        return Skip.Moment(
            track = listOf(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_MEDIA_ID).joinToString("|") { m?.getString(it).orEmpty() },
            positionMs = position,
            changing = s?.state == PlaybackState.STATE_SKIPPING_TO_NEXT || s?.state == PlaybackState.STATE_SKIPPING_TO_PREVIOUS ||
                s?.state == PlaybackState.STATE_BUFFERING || s?.state == PlaybackState.STATE_CONNECTING,
            playing = s?.state == PlaybackState.STATE_PLAYING || s?.state == PlaybackState.STATE_BUFFERING,
        )
    }

    companion object {
        /** Long enough for a player that loads the next song over a slow connection. */
        private const val CHECK_SKIP_MS = 1_700L

        /** Playing and pausing shows at once, and asking twice does no harm. */
        private const val CHECK_PLAY_MS = 900L
        private const val IMPATIENT_MS = 700L
    }
}
