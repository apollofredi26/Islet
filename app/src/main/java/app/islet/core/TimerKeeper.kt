package app.islet.core

/**
 * Keeps a running timer that loses its notification while the display is off. Nobody can stop a timer in the dark,
 * so it still runs, and Islet knows when it ends. It goes as soon as its app says something new or is opened, because
 * then the app is right.
 */
class TimerKeeper {
    private val kept = LinkedHashMap<String, TimerActivity>()

    /** The last few disappearances, for the report in the app. Contains no names. */
    val log = ArrayDeque<String>()

    /**
     * The notification behind [a] is gone. True = the timer stays. [awakeFor] = ms since the display came on, null = it
     * is off. What arrives right after waking up happened before.
     */
    fun lost(a: LiveActivity?, awakeFor: Long?, inFront: Boolean, now: Long, reason: Int = 0): Boolean {
        val t = a as? TimerActivity ?: return false
        val dark = awakeFor == null || (awakeFor < SETTLE_MS && !inFront)
        val keep = dark && t.running && (!t.countDown || t.baseWallTime > now + 1_000)
        log.addLast("${if (t.countDown) "timer" else "stopwatch"} reason=$reason awake=${awakeFor ?: "off"} front=$inFront running=${t.running} kept=$keep")
        while (log.size > 6) log.removeFirst()
        if (keep) kept[t.key] = t else kept.remove(t.key)
        return keep
    }

    /** Something new from the app. Returns the kept timers it replaces, apart from the one with the same key. */
    fun posted(a: LiveActivity): List<String> {
        kept.remove(a.key)
        if (a !is TimerActivity) return emptyList()
        return take { it.packageName == a.packageName && it.countDown == a.countDown && kotlin.math.abs(it.baseWallTime - a.baseWallTime) < 3_000 }
    }

    /** The app came to the front and shows its timers itself. */
    fun opened(packageName: String): List<String> = take { it.packageName == packageName }

    fun over(now: Long): List<String> = take { it.countDown && it.baseWallTime <= now }

    /** Wall clock time at which the next kept timer ends. */
    fun nextEnd(): Long? = kept.values.filter { it.countDown }.minOfOrNull { it.baseWallTime }

    private fun take(which: (TimerActivity) -> Boolean): List<String> =
        kept.values.filter(which).map { it.key }.also { keys -> keys.forEach(kept::remove) }

    companion object {
        const val SETTLE_MS = 1_500L
    }
}
