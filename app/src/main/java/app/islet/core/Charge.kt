package app.islet.core

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Charging power from current and voltage. Phones report the current in different ways: with either sign,
 * and a few in milliamperes although Android asks for microamperes.
 */
class PowerMeter {
    private var micro = false
    private var smooth: Float? = null

    fun reset() {
        smooth = null
    }

    /** Watts, or null if the reading makes no sense. */
    fun add(current: Long, milliVolts: Int, level: Int): Int? {
        if (current == Long.MIN_VALUE || current == Int.MIN_VALUE.toLong() || milliVolts <= 0) return null
        val raw = abs(current)
        // 20 000 µA are 20 mA, 20 000 mA would melt the cable: from here on the unit is certain.
        if (raw >= 20_000) micro = true
        val amps = when {
            micro -> raw / 1_000_000f
            // Small numbers while the battery is far from full can only be milliamperes.
            raw >= 100 && level < 90 -> raw / 1_000f
            else -> return null
        }
        // A few phones give the voltage in volts.
        val volts = if (milliVolts < 100) milliVolts.toFloat() else milliVolts / 1_000f
        val watts = amps * volts
        if (watts > 200f) return null
        val s = smooth?.let { it + (watts - it) * 0.4f } ?: watts
        smooth = s
        return s.roundToInt().takeIf { it > 0 }
    }

    companion object {
        const val FAST_WATTS = 15
    }
}

/** Tells the next track from everything else that players write into the title, such as lyrics. */
class TrackSense {
    private class Track(val title: String, val durationMs: Long, val positionMs: Long, val at: Long)

    private var last: Track? = null

    /** True once for every new track. The first one ever only sets the starting point. */
    fun isNew(title: String, playing: Boolean, durationMs: Long, positionMs: Long, now: Long): Boolean {
        // Between two tracks many players pause for a moment: wait until the new one really plays.
        if (!playing || title.isBlank()) return false
        val before = last
        last = Track(title, durationMs, positionMs, now)
        if (before == null || before.title == title) return false
        val expected = before.positionMs + (now - before.at)
        val runsOn = durationMs > 0 && durationMs == before.durationMs && positionMs > 2_000 && abs(positionMs - expected) < 2_500
        return !runsOn
    }
}
