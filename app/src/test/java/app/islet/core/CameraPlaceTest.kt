package app.islet.core

import app.islet.data.IslandSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Where the island sits, depending on where the phone has its camera. */
class CameraPlaceTest {
    private fun phone(width: Float, camera: Float?, y: Float = 21f) = DeviceInfo(width, 800f, 2.6f, 16f, camera, y, 22f, 22f)
    private fun metrics(info: DeviceInfo, s: IslandSettings = IslandSettings()) = IslandMetrics.compute(info, s)

    /** Both edges of the open island. */
    private fun fits(m: IslandMetrics) = abs(m.offsetX) + m.expandedWidth / 2f <= m.screenWidth / 2f

    @Test
    fun coversACameraInTheMiddle() {
        val m = metrics(phone(411f, 205.7f))
        assertEquals(0.2f, m.offsetX, 0.01f)
        assertNotNull(m.camera)
        assertTrue(fits(m))
        assertEquals("a little beside the middle", 4f, metrics(phone(411f, 209.5f)).offsetX, 0.01f)
    }

    @Test
    fun staysOnTheScreenIfTheCameraIsInACorner() {
        for ((name, info) in listOf(
            "Galaxy S10" to phone(360f, 327f), "Pixel 5" to phone(393f, 33f), "OnePlus 9" to phone(412f, 36f),
            "inner display of a foldable" to phone(673f, 640f),
        )) {
            val m = metrics(info)
            assertEquals(name, 0f, m.offsetX, 0f)
            assertTrue("$name: open island fits", fits(m))
            assertNull("$name: no hole under the island", m.camera)
            assertTrue("$name: level with the camera, but not at the edge", m.top in 5f..21f && m.top + m.baseHeight > 21f)
        }
    }

    @Test
    fun canStillBeMovedByHand() {
        assertEquals(-30f, metrics(phone(360f, 327f), IslandSettings(offsetX = -30f)).offsetX, 0f)
        assertEquals(12.2f, metrics(phone(411f, 205.7f), IslandSettings(offsetX = 12f)).offsetX, 0.01f)
    }
}
