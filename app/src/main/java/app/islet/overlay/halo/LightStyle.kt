package app.islet.overlay.halo

import kotlin.math.abs

/**
 * What kind of light surrounds the island. [calm] are the four colours it settles in, [loud] the ones it
 * ignites with (each 4 × RGB). Plain numbers without Android types, like the rest of the light.
 */
class LightStyle(
    /** A new key ignites a new wave. */
    val key: String,
    val calm: FloatArray,
    val loud: FloatArray,
    /** Brightness once it has settled. */
    val energy: Float = 1f,
    /** Strength of the wave that runs outwards. */
    val burst: Float = 1f,
    val dots: Float = 1f,
    val sparks: Float = 1f,
    val reach: Float = 1f,
    /** Seconds until it goes out by itself; endless light would only cost battery. */
    val hold: Float = Float.MAX_VALUE,
    /** Seconds between further waves (ringing), 0 = just the first one. */
    val repeat: Float = 0f,
    /** No new wave if this key was lit before – used when a panel folds up to its small form. */
    val quietAfter: String? = null,
    /** Strength of the light that also runs around the whole display, 0 = none. */
    val edge: Float = 0f,
) {
    companion object {
        val Gemini = LightStyle(
            key = "gemini",
            calm = floatArrayOf(0.10f, 0.34f, 1.00f, 0.47f, 0.27f, 1.00f, 0.16f, 0.62f, 1.00f, 0.30f, 0.24f, 0.98f),
            loud = floatArrayOf(0.14f, 0.42f, 1.00f, 1.00f, 0.20f, 0.33f, 1.00f, 0.62f, 0.10f, 0.04f, 0.70f, 0.64f),
            edge = 1f,
        )

        /** Four related colours around one accent (0xRRGGBB). */
        fun palette(color: Int, bright: Float = 0f): FloatArray {
            val (hue, s, l) = toHsl(color)
            // Bright light shifts orange towards yellow, so it starts a little redder.
            val h = if (hue in 14f..70f) hue - 7f else hue
            // How far the neighbours may stray. Orange leans towards red and gold but never into
            // green, red stays clear of pink, green drifts towards mint.
            val (warm, cool) = when (h) {
                in 0f..14f, in 346f..360f -> 13f to -11f
                in 14f..70f -> -9f to -18f
                in 70f..175f -> 27f to 11f
                else -> 26f to -18f
            }
            val sat = if (s < 0.10f) s else s.coerceAtLeast(0.72f)
            val li = l.coerceIn(0.42f, 0.60f) + bright
            return fromHsl(h, sat, li) + fromHsl(h + warm, sat, li * 0.94f) +
                fromHsl(h + cool, sat, (li * 1.10f).coerceAtMost(0.78f)) + fromHsl(h + warm * 0.4f, sat, li * 0.82f)
        }

        fun palette(colors: List<Int>): FloatArray {
            if (colors.isEmpty()) return palette(0xFFFFFF)
            if (colors.size == 1) return palette(colors[0])
            return (0 until 4).map { colors[it % colors.size] }.map { c ->
                val (h, s, l) = toHsl(c)
                fromHsl(h, if (s < 0.10f) s else (s * 1.15f).coerceAtMost(1f), l.coerceIn(0.38f, 0.66f))
            }.reduce { a, b -> a + b }
        }

        private fun toHsl(color: Int): Triple<Float, Float, Float> {
            val r = (color shr 16 and 255) / 255f
            val g = (color shr 8 and 255) / 255f
            val b = (color and 255) / 255f
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val d = max - min
            val l = (max + min) / 2f
            if (d < 0.0001f) return Triple(0f, 0f, l)
            val s = d / (1f - abs(2f * l - 1f))
            val h = when (max) {
                r -> 60f * (((g - b) / d) % 6f)
                g -> 60f * ((b - r) / d + 2f)
                else -> 60f * ((r - g) / d + 4f)
            }
            return Triple((h + 360f) % 360f, s.coerceIn(0f, 1f), l)
        }

        private fun fromHsl(hue: Float, s: Float, l: Float): FloatArray {
            val h = ((hue % 360f) + 360f) % 360f
            val c = (1f - abs(2f * l - 1f)) * s
            val x = c * (1f - abs((h / 60f) % 2f - 1f))
            val m = l - c / 2f
            val (r, g, b) = when ((h / 60f).toInt()) {
                0 -> Triple(c, x, 0f)
                1 -> Triple(x, c, 0f)
                2 -> Triple(0f, c, x)
                3 -> Triple(0f, x, c)
                4 -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }
            return floatArrayOf(r + m, g + m, b + m)
        }
    }
}
