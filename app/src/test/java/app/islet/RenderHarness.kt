package app.islet

import app.islet.overlay.halo.EdgeLight
import app.islet.overlay.lightFor
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.islet.core.ActionRole
import app.islet.core.AirplaneAlert
import app.islet.core.AlarmActivity
import app.islet.core.AlertEntry
import app.islet.core.BluetoothAlert
import app.islet.core.BtDeviceType
import app.islet.core.ChargingAlert
import app.islet.core.FlashlightActivity
import app.islet.core.FocusAlert
import app.islet.core.HotspotActivity
import app.islet.core.IslandAction
import app.islet.core.IslandAlert
import app.islet.core.LiveUpdateActivity
import app.islet.core.NetworkAlert
import app.islet.core.NotificationAlert
import app.islet.core.PaymentAlert
import app.islet.core.PrivacyState
import app.islet.core.RingerAlert
import app.islet.core.ScreenRecordingActivity
import app.islet.core.TransferDoneAlert
import app.islet.core.UnlockAlert
import app.islet.core.DeviceInfo
import app.islet.core.IslandMetrics
import app.islet.core.IslandScene
import app.islet.data.IslandSettings
import app.islet.demo.Demo
import app.islet.overlay.IslandMotion
import app.islet.overlay.IslandSurface
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The island on a stage whose clock the test controls. */
abstract class RenderHarness {
    /** The pictures must not depend on the day they are made. */
    protected open val day: java.time.LocalDate = java.time.LocalDate.of(2026, 7, 1)

    @org.junit.Before fun setDay() { app.islet.core.Season.today = { day } }

    @get:Rule
    val rule = createComposeRule()

    protected val wanted = System.getProperty("islet.shots").orEmpty().split(",").filter { it.isNotBlank() }
    protected val out = File("build/shots").apply { mkdirs() }
    /** Draws the camera where it really is. */
    protected var lens = false
    protected val pixel = DeviceInfo(1080f / 2.625f, 2424f / 2.625f, 2.625f, 422f / 25.4f, 1080f / 2.625f / 2f, 34.5f, 32f, 32f)
    protected var stage by mutableStateOf<IslandScene>(IslandScene.Idle)
    protected var metrics by mutableStateOf(IslandMetrics.compute(
        DeviceInfo(1080f / 2.625f, 2424f / 2.625f, 2.625f, 422f / 25.4f, 1080f / 2.625f / 2f, 30f, 24f, 24f), IslandSettings(),
    ))

    /** From the empty island into [scene]; one picture at each of [times] (ms after the change). */
    protected fun play(name: String, scene: IslandScene, vararg times: Long, light: Boolean = false, heightDp: Int = 340, privacy: PrivacyState = PrivacyState(), edge: Boolean = false) {
        if (wanted.isNotEmpty() && name !in wanted) return
        stage = IslandScene.Idle
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(
                Modifier.fillMaxWidth().height(heightDp.dp).testTag("stage").background(
                    if (light) Brush.linearGradient(listOf(Color(0xFFF7F7FA), Color(0xFFE6E9F2)))
                    else Brush.linearGradient(listOf(Color(0xFF141E30), Color(0xFF35255A), Color(0xFF7B3F67)), Offset.Zero, Offset(1080f, 1100f))
                )
            ) {
                if (edge) EdgeLight(lightFor(stage, true, app.islet.core.Season.isChristmas())?.takeIf { it.edge > 0f }, 40f, Modifier.fillMaxSize())
                IslandSurface(stage, metrics, IslandMotion(), Modifier.fillMaxSize(), interactive = false, outline = 0.5f, privacy = privacy)
                // The camera is not part of a screenshot. On the phone it hides whatever comes too close.
                metrics.camera?.takeIf { lens }?.let { c ->
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val o = Offset(size.width / 2f + (metrics.offsetX + c.x) * density, (metrics.top + c.y) * density)
                        drawCircle(Color(0xFF10131C), c.halfWidth * density, o)
                        drawCircle(Color(0xFF3A4260), c.halfWidth * 0.45f * density, o)
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(200)
        rule.runOnUiThread { stage = scene }
        rule.mainClock.advanceTimeByFrame()
        // The first copy after a change still shows the old frame.
        rule.onNodeWithTag("stage").captureToImage()
        var now = 0L
        for (t in times) {
            forward(t - now)
            now = t
            save("$name-%05d.png".format(t))
        }
    }

    /** Opens [from], then changes to [to] – the way back matters as much as the way there. */
    protected fun change(name: String, from: IslandScene, to: IslandScene, vararg times: Long) {
        if (wanted.isNotEmpty() && name !in wanted) return
        play(name, from, 1700)
        rule.runOnUiThread { stage = to }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag("stage").captureToImage()
        var now = 0L
        for (t in times) {
            forward(t - now)
            now = t
            save("$name-back-%05d.png".format(t))
        }
    }

    /** Continues with [to] from whatever is on stage. */
    protected fun change2(name: String, to: IslandScene, vararg times: Long) {
        if (wanted.isNotEmpty() && name !in wanted) return
        rule.runOnUiThread { stage = to }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag("stage").captureToImage()
        var now = 0L
        for (t in times) {
            forward(t - now)
            now = t
            save("$name-then-%05d.png".format(t))
        }
    }

    /** Moves the animation clock and the system clock together. */
    protected fun forward(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(ms))
    }

    protected fun save(file: String) {
        val bmp = rule.onNodeWithTag("stage").captureToImage().asAndroidBitmap()
        File(out, file).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    protected fun alert(a: IslandAlert) = IslandScene.Alert(AlertEntry(a, 1))
    protected fun action(role: ActionRole) = IslandAction(role.name, role) {}
}
