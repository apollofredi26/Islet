package app.islet.core

import app.islet.data.IslandSettings
import app.islet.data.IslandStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The camera hole has to stay covered, however the empty island is pulled. */
class StretchTest {
    private fun device(holeDp: Float, centerYDp: Float) = DeviceInfo(
        screenWidthDp = 1080f / 2.625f, screenHeightDp = 2424f / 2.625f, density = 2.625f, pxPerMm = 422f / 25.4f,
        cutoutCenterXDp = 1080f / 2.625f / 2f, cutoutCenterYDp = centerYDp, cutoutWidthDp = holeDp, cutoutHeightDp = holeDp,
    )

    private fun StretchedShape.contains(x: Float, y: Float): Boolean {
        if (x < left || x > right || y < top || y > bottom) return false
        fun outside(r: StretchedShape.Radius, dx: Float, dy: Float) =
            dx < r.x && dy < r.y && ((r.x - dx) / r.x).let { it * it } + ((r.y - dy) / r.y).let { it * it } > 1.0001f
        return !outside(topLeft, x - left, y - top) && !outside(topRight, right - x, y - top) &&
            !outside(bottomRight, right - x, bottom - y) && !outside(bottomLeft, x - left, bottom - y)
    }

    @Test
    fun cameraStaysCoveredInEveryDirection() {
        var checked = 0
        for (hole in listOf(18f, 22f, 26f, 30f, 34f)) for (cy in listOf(22f, 26f, 30f, 34f))
            for (style in IslandStyle.entries) for (dw in listOf(-40f, 0f, 60f)) for (dh in listOf(-10f, 0f, 16f))
                for (ox in listOf(0f, -6f)) {
                    val m = IslandMetrics.compute(device(hole, cy), IslandSettings(style = style, widthDelta = dw, heightDelta = dh, offsetX = ox))
                    val cam = m.camera!!
                    val rest = IslandStretch.shape(m.baseWidth, m.baseHeight, m.baseHeight / 2f, 0f, 0f, cam)
                    // Half a dp of black around the hole. The touch spring may swing 1.5 % below full size.
                    val points = (0 until 48).map { i ->
                        val a = i * 2.0 * PI / 48
                        val x = cam.x + (cam.halfWidth + 0.5f) * cos(a).toFloat()
                        val y = cam.y + (cam.halfHeight + 0.5f) * sin(a).toFloat()
                        x / 0.985f to m.baseHeight / 2f + (y - m.baseHeight / 2f) / 0.985f
                    }
                    // Only what the resting island covers can be uncovered (extreme manual settings).
                    if (points.any { !rest.contains(it.first, it.second) }) continue
                    // Further than a finger can pull, so the swing back is included.
                    for (dx in -56..56 step 4) for (dy in -20..44 step 2) {
                        val s = IslandStretch.shape(m.baseWidth, m.baseHeight, m.baseHeight / 2f, dx.toFloat(), dy.toFloat(), cam)
                        for ((x, y) in points) {
                            assertTrue("hole=$hole cy=$cy $style dw=$dw dh=$dh ox=$ox pull=$dx/$dy → $s", s.contains(x, y))
                        }
                        checked++
                    }
                }
        println("checked $checked shapes")
        assertTrue(checked > 100_000)
    }

    @Test
    fun restsExactlyAsAPill() {
        val s = IslandStretch.shape(131f, 39f, 19.5f, 0f, 0f, null)
        assertEquals(StretchedShape.Radius(19.5f, 19.5f), s.topLeft)
        assertEquals(StretchedShape.Radius(19.5f, 19.5f), s.bottomRight)
        assertEquals(131f, s.right - s.left, 0.001f)
        assertEquals(39f, s.bottom - s.top, 0.001f)
    }

    @Test
    fun pullingUpNeverLeavesTheScreen() {
        val m = IslandMetrics.compute(device(26f, 30f), IslandSettings())
        for (t in 0..400) assertTrue(m.top + IslandStretch.rubberY(-t.toFloat(), m) >= 0f)
    }
}
