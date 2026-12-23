package app.islet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.islet.core.ActionRole
import app.islet.core.ChargingAlert
import app.islet.core.DeviceInfo
import app.islet.core.FlashlightActivity
import app.islet.core.IslandHub
import app.islet.core.IslandScene
import app.islet.core.RingerAlert
import app.islet.core.Texts
import app.islet.core.UnlockAlert
import app.islet.demo.Demo
import app.islet.overlay.IslandMotion
import app.islet.ui.screens.DesignScreen
import app.islet.ui.theme.IsletTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Android 12 has no programs for light and 3D. Everything has to work without them, and the app has to say so. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31], qualifiers = "en-rUS-w411dp-h1250dp-hdpi")
class AndroidTwelveTest : RenderHarness() {
    @Test fun call() = play("twelve-call", IslandScene.Expanded(Demo.call(true, listOf(action(ActionRole.Decline), action(ActionRole.Answer)))), 300, 2700)
    @Test fun callRunning() = play("twelve-callRunning", IslandScene.Expanded(Demo.call(false, listOf(action(ActionRole.Mute), action(ActionRole.Speaker), action(ActionRole.HangUp)), picture = false)), 1500)
    @Test fun drive() {
        IslandHub.speed.value = 13.4f
        play("twelve-drive", IslandScene.Expanded(Demo.navigation(350)), 2600)
    }
    @Test fun transit() = play("twelve-transit", IslandScene.Expanded(Demo.transit(3)), 2600)
    @Test fun wireless() = play("twelve-wireless", alert(ChargingAlert(64, wireless = true)), 700, 2600)
    @Test fun charging() = play("twelve-charging", alert(ChargingAlert(82)), 2600)
    @Test fun silent() = play("twelve-silent", alert(RingerAlert(0)), 2600)
    @Test fun message() = play("twelve-message", alert(Demo.message()), 2600)
    @Test fun unlock() = play("twelve-unlock", alert(UnlockAlert(direct = true)), 700)
    @Test fun torch() = play("twelve-torch", IslandScene.Expanded(FlashlightActivity(35, 45, {}, {})), 1600, heightDp = 420)
    @Test fun battery() = play("twelve-battery", IslandScene.Expanded(Demo.charging()), 1600)
    @Test fun gemini() = play("twelve-gemini", IslandScene.Gemini(true), 1600)

    @Test fun settingsSayWhatIsMissing() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            IsletTheme {
                Box(Modifier.requiredSize(411.dp, 1250.dp).testTag("stage").background(MaterialTheme.colorScheme.background)) {
                    DesignScreen(DeviceInfo(411f, 923f, 2.625f, 16f, 205.7f, 30f, 24f, 24f), metrics, IslandMotion(), true, PaddingValues())
                }
            }
        }
        rule.mainClock.advanceTimeBy(1_900)
        rule.onNodeWithTag("stage").captureToImage()
        forward(1_500)
        save("twelve-design.png")
        rule.onNode(isToggleable() and hasText(Texts.get(R.string.effect_edge))).assertIsNotEnabled().assertIsOff()
        rule.onNode(isToggleable() and hasText(Texts.get(R.string.needs_android_13))).assertExists()
        rule.onNode(isToggleable() and hasText(Texts.get(R.string.effect_big_text_flat))).assertExists()
    }
}
