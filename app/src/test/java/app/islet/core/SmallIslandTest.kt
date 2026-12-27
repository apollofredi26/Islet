package app.islet.core

import app.islet.data.IslandSettings
import app.islet.data.RestInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** The empty island in every size, on phones with their camera in different places. */
class SmallIslandTest {
    private val phones = mapOf(
        "Pixel 10" to DeviceInfo(411.4f, 923f, 2.625f, 16.6f, 205.7f, 30f, 24f, 24f),
        "Pixel 10 as it says itself" to DeviceInfo(411.4f, 923f, 2.625f, 16.6f, 205.7f, 34.5f, 32f, 32f),
        "small hole" to DeviceInfo(384f, 832f, 3.75f, 20f, 192f, 18f, 20f, 20f),
        "a little beside the middle" to DeviceInfo(411f, 900f, 2.6f, 16f, 209.5f, 22f, 22f, 22f),
        "camera in the corner" to DeviceInfo(360f, 760f, 4f, 21.6f, 327f, 21f, 22f, 22f),
        "no camera" to DeviceInfo(411f, 900f, 2.6f, 16f, null, null, 0f, 0f),
    )

    private fun ShapeSpec.covers(c: CameraHole): Boolean {
        // Every point of the hole lies inside of the rounded shape.
        return (0 until 360 step 5).all { d ->
            val a = Math.toRadians(d.toDouble())
            val x = c.x + c.halfWidth * Math.cos(a).toFloat()
            val y = c.y + c.halfHeight * Math.sin(a).toFloat() - drop
            val inX = x.coerceIn(-(w / 2f - r), w / 2f - r)
            val inY = y.coerceIn(r, h - r)
            hypot(x - inX, y - inY) <= r
        }
    }

    @Test
    fun coversTheCameraInEverySize() {
        for ((name, info) in phones) for (step in 0..40) {
            val m = IslandMetrics.compute(info, IslandSettings(restSize = step / 20f))
            val s = m.rest
            m.camera?.let { assertTrue("$name at $step", s.covers(it)) }
            assertTrue("$name: inside of the usual island", s.drop >= 0f && s.drop + s.h <= m.baseHeight + 0.01f)
            assertTrue("$name: fits on the screen", s.w <= m.expandedWidth)
        }
    }

    @Test
    fun goesFromTheCameraToTheWidthOfTheSmallIsland() {
        val info = phones.getValue("small hole")
        fun at(v: Float) = IslandMetrics.compute(info, IslandSettings(restSize = v)).rest
        assertTrue("a ring around the camera", at(0f).w in 24f..26f && at(0f).w == at(0f).h)
        val usual = IslandMetrics.compute(info, IslandSettings())
        assertEquals(ShapeSpec(usual.baseWidth, usual.baseHeight, usual.baseHeight / 2f), at(1f))
        assertEquals("nothing changes unless someone wants it to", at(1f), usual.rest)
        assertEquals(IslandLayout.main(IslandScene.Compact(app.islet.core.HotspotActivity(null), emptyList()), usual).w, at(2f).w, 0.1f)
        for (i in 1..40) assertTrue("always wider", at(i / 20f).w > at((i - 1) / 20f).w)
    }

    @Test
    fun makesRoomForTheTime() {
        for (style in app.islet.data.IslandStyle.entries) for ((name, info) in phones) {
            val m = IslandMetrics.compute(info, IslandSettings(style = style, restSize = 0f, restLeft = RestInfo.Time))
            val hole = m.camera?.let { abs(it.x) + it.halfWidth } ?: 0f
            assertEquals("$name: full height", m.baseHeight, m.rest.h, 0f)
            // 49.9 dp is the widest time there is, with the bold text of the system.
            val free = m.rest.w / 2f - hole - m.restMargin - 49.9f * (m.baseHeight / IslandMetrics.SMALL_HEIGHT).coerceAtMost(1f)
            assertTrue("$name $style: $free dp between time and camera", free >= if (m.camera == null) 0f else 6f)
        }
    }

    @Test
    fun nothingReachesTheCameraHoweverNarrow() {
        for ((name, info) in phones) for (width in listOf(-90f, -40f, 0f)) for (height in listOf(-18f, 0f, 10f)) {
            val m = IslandMetrics.compute(info, IslandSettings(widthDelta = width, heightDelta = height))
            val a = TimerActivity("t", null, "", false, true, System.currentTimeMillis() - 4_000_000, null, emptyList(), null)
            val w = IslandLayout.main(IslandScene.Compact(a, emptyList()), m).w
            val hole = m.camera ?: continue
            assertTrue("$name: $width, $height", w / 2f - abs(hole.x) - hole.halfWidth >= IslandLayout.compactSide(a, m) + 5.9f)
        }
    }

    @Test
    fun staysEasyToHit() {
        val m = IslandMetrics.compute(phones.getValue("small hole"), IslandSettings(restSize = 0f))
        val (w, h) = IslandLayout.windowSize(IslandScene.Idle, m)
        assertTrue("$w x $h", w >= 44f && h >= 36f)
        val top = IslandLayout.windowTop(IslandScene.Idle, m)
        assertTrue(top <= m.top + m.rest.drop && top + h >= m.top + m.rest.drop + m.rest.h)
    }

    @Test
    fun theSlidersCantUncoverTheCamera() {
        for ((name, info) in phones) {
            val m = IslandMetrics.compute(info, IslandSettings(widthDelta = -90f, heightDelta = -18f))
            m.camera?.let { assertTrue(name, ShapeSpec(m.baseWidth, m.baseHeight, m.baseHeight / 2f).covers(it)) }
        }
        val plain = IslandMetrics.compute(phones.getValue("Pixel 10"), IslandSettings())
        assertFalse(plain.baseWidth == plain.dot.w)
    }
}
