package app.islet

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import app.islet.core.AlertEntry
import app.islet.core.IslandScene
import app.islet.core.NotificationAlert
import app.islet.ui.theme.Dark
import app.islet.ui.theme.Light
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** What people recognise has to look the way they know it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h923dp-420dpi")
class TrueColourTest : RenderHarness() {
    /** Four fields of an icon, seen on the 3D tile and compared with the icon itself. */
    private fun check(name: String, colors: List<Int>) {
        val icon = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        for (y in 0 until 112) for (x in 0 until 112) icon.setPixel(x, y, colors[(if (x < 56) 0 else 1) + (if (y < 56) 0 else 2)])
        val a = NotificationAlert("k", "x", "App", "Titel", "Text", null, icon.asImageBitmap(), null, 0xFF0A84FF.toInt())
        play("tile-$name", IslandScene.Alert(AlertEntry(a, 1)), 2600)
        val shot = rule.onNodeWithTag("stage").captureToImage().asAndroidBitmap()
        // The middle of the tile: 47 dp from the left edge, 44 dp below the upper one.
        val left = (metrics.screenWidth - metrics.expandedWidth) / 2f
        val cx = (left + 47f) * 2.625f
        val cy = (metrics.top + 44f + app.islet.core.IslandLayout.clearance(stage, metrics)) * 2.625f
        for (i in 0..3) {
            val x = (cx + (if (i % 2 == 0) -1 else 1) * 9f * 2.625f).toInt()
            val y = (cy + (if (i < 2) -1 else 1) * 9f * 2.625f).toInt()
            val seen = Color(shot.getPixel(x, y))
            val real = Color(colors[i])
            println("$name $i real ${hex(real)} seen ${hex(seen)}")
            for ((s, r) in listOf(seen.red to real.red, seen.green to real.green, seen.blue to real.blue)) assertTrue("$name field $i: ${hex(real)} became ${hex(seen)}", s - r < 0.06f && r - s < 0.13f)
        }
    }

    private fun hex(c: Color) = "%08X".format(c.toArgb())

    @Test fun iconsKeepTheirColours() = check("colours", listOf(0xFF25D366.toInt(), 0xFFEA4335.toInt(), 0xFF229ED9.toInt(), 0xFF7F5AF0.toInt()))
    @Test fun greysStayGrey() = check("greys", listOf(0xFF202124.toInt(), 0xFF5F6368.toInt(), 0xFF9AA0A6.toInt(), 0xFFFFFFFF.toInt()))

    /** The name of the open tab at the bottom, small text on the bar. */
    @Test fun openTabIsReadable() {
        for (scheme in listOf(Light, Dark)) {
            val (a, b) = listOf(scheme.secondary.luminance(), scheme.surfaceContainer.luminance()).sortedDescending()
            assertTrue("contrast ${(a + 0.05f) / (b + 0.05f)}", (a + 0.05f) / (b + 0.05f) >= 4.5f)
        }
    }
}
