package app.islet.core

/**
 * Decides which changes of the ringer and of Do Not Disturb are worth an alert: only those that happen while someone
 * looks. Schedules, bedtime and "face down" switch while the phone lies there, and nobody wants to read about that
 * after picking it up. Times are milliseconds since boot, deep sleep included.
 */
class SoundNews(private var ringer: Int, private var focus: Boolean, private var awakeSince: Long?) {
    private var focusAt: Long? = null

    fun screen(on: Boolean, now: Long) {
        awakeSince = if (on) now else null
    }

    fun focus(on: Boolean, now: Long): Boolean {
        val changed = on != focus
        focus = on
        if (changed) focusAt = now
        return changed && looking(now)
    }

    /** True = ask [ringerAlone] a moment later. */
    fun ringer(mode: Int, now: Long): Boolean {
        val changed = mode != ringer
        ringer = mode
        return changed && looking(now)
    }

    /**
     * Do Not Disturb takes the ringer along. That is one change, not two. [focusNow] = how it really is at the moment,
     * because Android sometimes reports the ringer first and Do Not Disturb much later.
     */
    fun ringerAlone(focusNow: Boolean, now: Long): Boolean = focusNow == focus && focusAt.let { it == null || now - it > TOGETHER_MS }

    private fun looking(now: Long): Boolean = awakeSince.let { it != null && now - it >= SETTLE_MS }

    companion object {
        /** What is reported right after waking up happened before. */
        const val SETTLE_MS = 4_000L
        const val TOGETHER_MS = 1_500L

        /** How long the alert for the ringer waits for a change of Do Not Disturb. */
        const val WAIT_MS = 250L
    }
}
