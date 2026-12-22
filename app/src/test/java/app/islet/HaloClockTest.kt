package app.islet

import app.islet.overlay.halo.HaloClock
import app.islet.overlay.halo.LightStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HaloClockTest {
    private val dt = 1f / 120f
    private fun HaloClock.run(seconds: Float, style: LightStyle?, charging: Float = 0f) =
        repeat((seconds / dt).toInt()) { step(dt, style, charging, listening = true) }

    private fun style(key: String, hold: Float = Float.MAX_VALUE, repeat: Float = 0f, quietAfter: String? = null, energy: Float = 1f) =
        LightStyle(key, LightStyle.palette(0x30D158), LightStyle.palette(0x30D158, bright = 0.1f), energy = energy, hold = hold, repeat = repeat, quietAfter = quietAfter)

    @Test
    fun darkUntilNeeded() {
        val k = HaloClock()
        k.run(1f, null)
        assertFalse(k.visible)
    }

    @Test
    fun releasingEarlyLetsTheLightSinkBack() {
        val k = HaloClock()
        k.run(0.3f, null, charging = 0.7f)
        assertTrue(k.charge > 0.6f)
        k.run(1f, null)
        assertFalse(k.visible)
    }

    @Test
    fun ignitesInColourAndSettles() {
        val k = HaloClock()
        k.run(0.2f, LightStyle.Gemini)
        assertEquals(1f, k.spectrum, 0.001f)
        assertTrue(k.energy > 1.1f)
        k.run(3f, LightStyle.Gemini)
        assertEquals(0f, k.spectrum, 0.001f)
        assertEquals(1f, k.energy, 0.03f)
    }

    @Test
    fun goesOutCompletelyAndStartsInColourAgain() {
        val k = HaloClock()
        k.run(3f, LightStyle.Gemini)
        k.run(1.2f, null)
        assertFalse(k.visible)
        k.run(0.1f, LightStyle.Gemini)
        assertEquals(1f, k.spectrum, 0.001f)
        assertTrue(k.age < 0.12f)
    }

    /** A small activity may stay for hours – its light must not keep the GPU busy. */
    @Test
    fun shortLightGoesOutByItself() {
        val k = HaloClock()
        val s = style("song", hold = 0.9f)
        k.run(0.5f, s)
        assertTrue(k.visible)
        k.run(2.5f, s)
        assertFalse(k.visible)
    }

    @Test
    fun ringingSendsWaveAfterWave() {
        val k = HaloClock()
        val s = style("call", repeat = 1.5f)
        k.run(1.6f, s)
        assertTrue(k.age < 0.2f)
        assertEquals(1f, k.open, 0f)
    }

    @Test
    fun foldingUpAPanelStaysQuiet() {
        val k = HaloClock()
        k.run(2f, style("big"))
        k.run(0.05f, style("small", hold = 0.9f, quietAfter = "big"))
        assertTrue(k.age > 1.9f)
        k.run(2f, style("small", hold = 0.9f, quietAfter = "big"))
        assertFalse(k.visible)
    }
}
