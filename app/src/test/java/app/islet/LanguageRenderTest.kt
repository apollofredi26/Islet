package app.islet

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.islet.core.ActionRole
import app.islet.core.AirplaneAlert
import app.islet.core.AlarmActivity
import app.islet.core.BluetoothAlert
import app.islet.core.BtDeviceType
import app.islet.core.ChargeState
import app.islet.core.ChargingAlert
import app.islet.core.DeviceInfo
import app.islet.core.FlashlightActivity
import app.islet.core.FocusAlert
import app.islet.core.HotspotActivity
import app.islet.core.IslandAction
import app.islet.core.IslandHub
import app.islet.core.IslandScene
import app.islet.core.LineKind
import app.islet.core.NavigationActivity
import app.islet.core.NetworkAlert
import app.islet.core.PaymentAlert
import app.islet.core.RingerAlert
import app.islet.core.ScreenRecordingActivity
import app.islet.core.StopAction
import app.islet.core.Texts
import app.islet.core.TransferDoneAlert
import app.islet.core.TravelMode
import app.islet.core.Trip
import app.islet.demo.Demo
import app.islet.overlay.IslandMotion
import app.islet.overlay.IslandSurface
import app.islet.ui.SetupStatus
import app.islet.ui.WhatsNewContent
import app.islet.ui.screens.ActivitiesScreen
import app.islet.ui.screens.DesignScreen
import app.islet.ui.screens.HomeScreen
import app.islet.ui.theme.IsletTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private const val SCREEN = "w411dp-h923dp-hdpi"

/** Every view of the island and every page of the app in one language. The pictures go to build/shots/lang. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class LanguageRenderTest(private val tag: String) : RenderHarness() {
    private val dir = File("build/shots/lang/$tag").apply { mkdirs() }

    private fun shoot(name: String) {
        val bmp = rule.onNodeWithTag("stage").captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun act(role: ActionRole, text: Int) = IslandAction(Texts.get(text), role) {}

    private fun scenes(): List<Pair<String, IslandScene>> {
        val headphones = BluetoothAlert("x", Texts.get(R.string.headphones), BtDeviceType.Headphones, 76)
        return listOf(
            "call" to IslandScene.Expanded(Demo.call(true, listOf(act(ActionRole.Decline, R.string.decline), act(ActionRole.Answer, R.string.answer)))),
            "drive" to IslandScene.Expanded(Demo.navigation()),
            "walk" to IslandScene.Expanded(Demo.walk()),
            "transitWaiting" to IslandScene.Expanded(Demo.transit(null, departsIn = 4)),
            "transit" to IslandScene.Expanded(Demo.transit(1)),
            "bus" to IslandScene.Expanded(NavigationActivity("b", null, "", "", null, null, null, trip = Trip(TravelMode.Transit, kind = LineKind.Bus, direction = Texts.get(R.string.demo_direction), stop = Texts.get(R.string.demo_stop_to), action = StopAction.Transfer, departure = Texts.clock(17, 5), delay = 12, platform = "4B", arrival = Texts.clock(18, 45), minutes = 98, meters = 23_400f))),
            "taxi" to IslandScene.Expanded(Demo.ride()),
            "timer" to IslandScene.Expanded(Demo.timer(5, actions = listOf(act(ActionRole.Pause, R.string.pause), act(ActionRole.Stop, R.string.stop)))),
            "alarm" to IslandScene.Expanded(AlarmActivity("a", null, Texts.get(R.string.alarm), Texts.clock(7, 0), listOf(act(ActionRole.Stop, R.string.stop)), null)),
            "transfer" to IslandScene.Expanded(Demo.transfer(0.64f)),
            "hotspot" to IslandScene.Expanded(HotspotActivity({})),
            "charge" to IslandScene.Expanded(Demo.charging().copy(minutes = 98)),
            "chargePaused" to IslandScene.Expanded(Demo.charging().copy(state = ChargeState.Paused, watts = null, minutes = null, fullAt = null, openSettings = {})),
            "recording" to IslandScene.Expanded(ScreenRecordingActivity("r", 0, {})),
            "charging" to alert(ChargingAlert(82)),
            "batteryLow" to alert(ChargingAlert(18, low = true)),
            "silent" to alert(RingerAlert(0)),
            "focus" to alert(FocusAlert(true)),
            "airplane" to alert(AirplaneAlert(true)),
            "offline" to alert(NetworkAlert(false)),
            "payment" to alert(PaymentAlert(Texts.get(R.string.demo_amount), Texts.get(R.string.demo_shop))),
            "received" to alert(TransferDoneAlert(Texts.get(R.string.demo_file), true)),
            "headphones" to alert(headphones),
            "message" to alert(Demo.message()),
            "compactTransit" to IslandScene.Compact(Demo.transit(3), listOf(FlashlightActivity(35, 45, {}, {}))),
            "compactRide" to IslandScene.Compact(Demo.ride(), emptyList()),
        )
    }

    @Test fun island() {
        IslandHub.speed.value = 13.4f
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxWidth().height(262.dp).testTag("stage").background(Color(0xFF35255A))) {
                IslandSurface(stage, metrics, IslandMotion(), Modifier.fillMaxSize(), interactive = false, outline = 0.5f)
            }
        }
        for ((name, scene) in scenes()) {
            rule.runOnUiThread { stage = scene }
            rule.mainClock.advanceTimeByFrame()
            rule.onNodeWithTag("stage").captureToImage()
            forward(2_400)
            shoot(name)
        }
        metrics = metrics.copy(bigAlerts = false)
        for ((name, a) in listOf("slimCharging" to ChargingAlert(82), "slimFocus" to FocusAlert(true), "slimAirplane" to AirplaneAlert(true), "slimOffline" to NetworkAlert(false), "slimSilent" to RingerAlert(0))) {
            rule.runOnUiThread { stage = alert(a) }
            rule.mainClock.advanceTimeByFrame()
            rule.onNodeWithTag("stage").captureToImage()
            forward(1_600)
            shoot(name)
        }
    }

    private fun page(name: String, heightDp: Int, content: @androidx.compose.runtime.Composable () -> Unit) {
        org.robolectric.RuntimeEnvironment.setQualifiers("+h${heightDp}dp-mdpi")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            IsletTheme { Box(Modifier.fillMaxWidth().height(heightDp.dp).testTag("stage").background(MaterialTheme.colorScheme.background)) { content() } }
        }
        rule.mainClock.advanceTimeBy(1_900)
        rule.onNodeWithTag("stage").captureToImage()
        forward(2_200)
        shoot(name)
    }

    @Test fun setup() = page("page0-setup", 2900) { HomeScreen(SetupStatus(), false, metrics, IslandMotion(), PaddingValues()) {} }
    @Test fun reminder() {
        app.islet.data.SettingsStore.update { it.copy(updateVersion = BuildConfig.VERSION_CODE, updateLookedAt = System.currentTimeMillis() - app.islet.ui.Updates.EVERY_MS - 1_000) }
        page("page5-reminder", 760) { HomeScreen(SetupStatus(true, true, true, true, true), true, metrics, IslandMotion(), PaddingValues()) {} }
    }
    @Test fun news() = page("page4-news", 1650) { WhatsNewContent(metrics, IslandMotion(), seen = 4) {} }
    @Test fun newsSince07() = page("page4-news-07", 900) { WhatsNewContent(metrics, IslandMotion(), seen = 5) {} }
    @Test fun newsSinceTheLastVersion() = page("page4-news-071", 900) { WhatsNewContent(metrics, IslandMotion(), seen = 6) {} }
    @Test fun room() = page("page9-room", 1000) {
        app.islet.ui.RoomContent(app.islet.data.IslandSettings(), true, listOf("Phone", "Clock", "Maps").map { app.islet.ui.InstalledApp("x.$it", it) })
    }
    @Test fun newsSinceFirstVersion() = page("page4-news-all", 3000) { WhatsNewContent(metrics, IslandMotion(), seen = 0) {} }
    private val update = app.islet.update.Update(
        "0.8", listOf("**Song title** in the small island", "**Flashlight button** in the large view"),
        listOf("Fixed a bug where the island stayed open", "Fixed a bug where the timer jumped"), "", 1, null,
    )
    @Test fun updatePage() = page("page6-update", 900) { app.islet.ui.UpdateContent(update, app.islet.update.Step.Ready, metrics, IslandMotion(), {}, {}, {}, {}) }
    @Test fun updateLoading() = page("page6-update-loading", 900) { app.islet.ui.UpdateContent(update, app.islet.update.Step.Loading(0.43f), metrics, IslandMotion(), {}, {}, {}, {}) }
    @Test fun updateAsking() = page("page6-update-asking", 900) { app.islet.ui.UpdateContent(update, app.islet.update.Step.Asking, metrics, IslandMotion(), {}, {}, {}, {}) }
    @Test fun newsSinceTheLastFixes() = page("page4-news-065", 2100) { WhatsNewContent(metrics, IslandMotion(), seen = 2) {} }
    private fun topic(topic: app.islet.core.Topic, height: Int) = page("page8-${topic.name}", height) { ActivitiesScreen(PaddingValues(), metrics, IslandMotion(), page = topic) }
    @Test fun topicCalls() = topic(app.islet.core.Topic.Calls, 1050)
    @Test fun topicMessages() = topic(app.islet.core.Topic.Messages, 1400)
    @Test fun topicCharging() = topic(app.islet.core.Topic.Charging, 1450)
    @Test fun apps() = page("page7-apps", 900) {
        val names = listOf("Spotify", "Google Maps", "1DM", "Calendar", "Camera", "Chrome", "Gmail", "Photos", "WhatsApp")
        app.islet.ui.AppsContent(names.map { app.islet.ui.InstalledApp("x.$it", it) }, listOf("x.Spotify", "x.1DM"), app.islet.data.IslandSettings(offApps = setOf("x.1DM", "x.Chrome")))
    }
    @Test fun home() = page("page1-home", 2700) { HomeScreen(SetupStatus(true, true, true, true, true), true, metrics, IslandMotion(), PaddingValues()) {} }
    @Test fun design() = page("page2-design", 3300) {
        DesignScreen(DeviceInfo(411f, 923f, 2.625f, 16f, 205.7f, 30f, 24f, 24f), metrics, IslandMotion(), true, PaddingValues())
    }
    @Test fun activities() = page("page3-activities", 4000) { ActivitiesScreen(PaddingValues(), metrics, IslandMotion(), locationAllowed = true) {} }
}

@Config(sdk = [36], qualifiers = "en-rUS-$SCREEN") class EnglishUsRenderTest : LanguageRenderTest("en-US")
@Config(sdk = [36], qualifiers = "en-rGB-$SCREEN") class EnglishUkRenderTest : LanguageRenderTest("en-GB")
@Config(sdk = [36], qualifiers = "en-rCA-$SCREEN") class EnglishCanadaRenderTest : LanguageRenderTest("en-CA")
@Config(sdk = [36], qualifiers = "de-rDE-$SCREEN") class GermanRenderTest : LanguageRenderTest("de-DE")
@Config(sdk = [36], qualifiers = "de-rAT-$SCREEN") class GermanAustriaRenderTest : LanguageRenderTest("de-AT")
@Config(sdk = [36], qualifiers = "de-rCH-$SCREEN") class GermanSwitzerlandRenderTest : LanguageRenderTest("de-CH")
@Config(sdk = [36], qualifiers = "fr-rFR-$SCREEN") class FrenchRenderTest : LanguageRenderTest("fr-FR")
@Config(sdk = [36], qualifiers = "b+zh+Hans+CN-$SCREEN") class ChineseSimplifiedRenderTest : LanguageRenderTest("zh-CN")
@Config(sdk = [36], qualifiers = "b+zh+Hant+TW-$SCREEN") class ChineseTraditionalRenderTest : LanguageRenderTest("zh-TW")

/** The right texts and units for each region, and English for everyone else. */
@RunWith(RobolectricTestRunner::class)
class RegionsTest {
    private fun check(airplane: String, imperial: Boolean) {
        assertEquals(airplane, Texts.get(R.string.airplane_mode))
        assertEquals(imperial, app.islet.core.Units.imperial)
    }

    @Test @Config(sdk = [36], qualifiers = "en-rUS") fun unitedStates() { check("Airplane mode", true); assertEquals("Gray outline", Texts.get(R.string.outline_gray)); assertTrue(!app.islet.core.Units.yards) }
    @Test @Config(sdk = [36], qualifiers = "en-rGB") fun unitedKingdom() { check("Aeroplane mode", true); assertEquals("Torch", Texts.get(R.string.flashlight)); assertTrue(app.islet.core.Units.yards) }
    @Test @Config(sdk = [36], qualifiers = "en-rCA") fun canada() { check("Airplane mode", false); assertEquals("Grey outline", Texts.get(R.string.outline_gray)) }
    @Test @Config(sdk = [36], qualifiers = "de-rDE") fun germany() { check("Flugmodus", false); assertEquals("Größe", Texts.get(R.string.size)) }
    @Test @Config(sdk = [36], qualifiers = "de-rAT") fun austria() { check("Flugmodus", false); assertEquals("Bahnsteig 2", Texts.get(R.string.nav_platform, "2")) }
    @Test @Config(sdk = [36], qualifiers = "de-rCH") fun switzerland() { check("Flugmodus", false); assertEquals("Grösse", Texts.get(R.string.size)) }
    @Test @Config(sdk = [36], qualifiers = "b+zh+Hans+CN") fun mainlandChina() = check("飞行模式", false)
    @Test @Config(sdk = [36], qualifiers = "b+zh+Hant+TW") fun taiwan() = check("飛航模式", false)
    @Test @Config(sdk = [36], qualifiers = "b+zh+Hant+HK") fun hongKong() = check("飛航模式", false)
    @Test @Config(sdk = [36], qualifiers = "fr-rFR") fun france() { check("Mode Avion", false); assertEquals("20\u00a0%", Texts.get(R.string.percent, 20)) }
    @Test @Config(sdk = [36], qualifiers = "fr-rCA") fun quebec() = check("Mode Avion", false)
    @Test @Config(sdk = [36], qualifiers = "es-rES") fun everyoneElse() = check("Airplane mode", false)
}
