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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h923dp-mdpi")
class EveryFrameTest : RenderHarness() {
    /**
     * Plays all scenes back to back and draws *every* frame of the first moments. Springs start at zero and
     * overshoot, and that is where drawing code breaks.
     */
    @Test fun everyFrame() {
        if (wanted.isNotEmpty()) return
        val buttons = ActionRole.entries.map(::action)
        val scenes = listOf(
            alert(ChargingAlert(64, wireless = true)), alert(ChargingAlert(82)), alert(ChargingAlert(3, low = true)), alert(RingerAlert(0)), alert(RingerAlert(1)),
            alert(RingerAlert(2)), alert(FocusAlert(true)), alert(FocusAlert(false)), alert(AirplaneAlert(true)), alert(NetworkAlert(false)), alert(NetworkAlert(true)),
            alert(PaymentAlert("12,40 €", "Bäckerei Lindner")), alert(TransferDoneAlert("Urlaub.mp4", false)), alert(UnlockAlert()),
            alert(NotificationAlert("n", null, "App", "", "", null, null, null)), alert(Demo.message()), alert(Demo.message(withPicture = false)),
            alert(UnlockAlert(app.islet.core.UnlockStage.Scanning)), alert(UnlockAlert(direct = true)), IslandScene.Expanded(Demo.navigation(20)), IslandScene.Expanded(Demo.walk()), IslandScene.Expanded(Demo.transit(3)),
            IslandScene.Expanded(Demo.transit(null, 1)), IslandScene.Expanded(Demo.transit(0)), IslandScene.Expanded(Demo.ride(0)), IslandScene.Expanded(Demo.train()),
            *BtDeviceType.entries.map { alert(BluetoothAlert("x", "Gerät", it, if (it == BtDeviceType.Car) null else 0)) }.toTypedArray(),
            IslandScene.Gemini(false), IslandScene.Expanded(Demo.media(0)), IslandScene.Expanded(Demo.media(1, playing = false)),
            IslandScene.Expanded(Demo.media(2).copy(durationMs = 0, art = null, palette = emptyList(), output = null)),
            IslandScene.Expanded(Demo.timer(5, actions = buttons)), IslandScene.Expanded(Demo.call(true, buttons)), IslandScene.Expanded(Demo.call(false, buttons)),
            IslandScene.Expanded(AlarmActivity("a", null, "Wecker", "", buttons, null)), IslandScene.Expanded(Demo.navigation()),
            IslandScene.Expanded(LiveUpdateActivity("l", null, "Upload", "", null, null, null, null, true, null, false, emptyList(), null, 0xFF000000.toInt())),
            IslandScene.Expanded(LiveUpdateActivity("l2", null, "Upload", "", null, null, null, 0f, false, null, false, emptyList(), null, 0xFFFFFFFF.toInt())),
            IslandScene.Expanded(ScreenRecordingActivity("r", 0, null)), IslandScene.Expanded(Demo.transfer(0f)),
            IslandScene.Expanded(Demo.transfer(1f).copy(progress = null, actions = emptyList())), IslandScene.Expanded(HotspotActivity(null)),
            IslandScene.Expanded(FlashlightActivity(1, 45, {}, {})), IslandScene.Expanded(FlashlightActivity(1, 1, {}, {})),
            IslandScene.Compact(AlarmActivity("a", null, "Wecker", "", emptyList(), null), listOf(Demo.media(0))), IslandScene.Compact(Demo.navigation(), listOf(Demo.transfer(0f))),
            IslandScene.Compact(ScreenRecordingActivity("r", 0, null), emptyList()), IslandScene.Compact(HotspotActivity(null), emptyList()), IslandScene.Hidden, IslandScene.Idle,
        )
        play("everyFrame", IslandScene.Idle, 16, privacy = PrivacyState(microphone = true, camera = true))
        for (s in scenes) {
            rule.runOnUiThread { stage = s }
            repeat(9) {
                rule.mainClock.advanceTimeByFrame()
                rule.onNodeWithTag("stage").captureToImage()
            }
            rule.mainClock.advanceTimeBy(260)
            repeat(2) {
                rule.onNodeWithTag("stage").captureToImage()
                rule.mainClock.advanceTimeBy(320)
            }
        }
    }
}
