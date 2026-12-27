package app.islet

import app.islet.core.Topic
import app.islet.core.Style
import app.islet.core.with
import app.islet.core.AppChoice
import app.islet.core.NetKind
import app.islet.core.PhoneStatus
import app.islet.data.RestInfo
import app.islet.core.LineKind
import app.islet.core.NavigationActivity
import app.islet.core.TravelMode
import app.islet.core.Trip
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
import app.islet.core.ChargeState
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
import app.islet.core.Directions
import app.islet.core.IslandHub
import app.islet.core.UnlockStage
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

/**
 * Plays every state of the island on Android's real graphics stack. Fails if anything crashes or a
 * shader does not compile; the pictures end up in build/shots.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h923dp-420dpi")
class RenderTest : RenderHarness() {
    @Test fun gemini() = play("gemini", IslandScene.Gemini(true), 220, 420, 2400)
    @Test fun media() = play("media", IslandScene.Expanded(Demo.media(0)), 180, 340, 1500)
    @Test fun mediaLight() = play("mediaLight", IslandScene.Expanded(Demo.media(1)), 1500, light = true)
    @Test fun timer() = play("timer", IslandScene.Expanded(Demo.timer(5, actions = listOf(action(ActionRole.Pause), action(ActionRole.Stop)))), 260, 1400)
    @Test fun call() = play("call", IslandScene.Expanded(Demo.call(true, listOf(action(ActionRole.Decline), action(ActionRole.Answer)))), 330, 620, 1000, 1700, 2700)
    @Test fun callInitials() = play("callInitials", IslandScene.Expanded(Demo.call(true, listOf(action(ActionRole.Decline), action(ActionRole.Answer)), picture = false).copy(caller = "Praxis Dr. Reinhardt & Kollegen", subtitle = "WhatsApp-Sprachanruf")), 2700, light = true)
    @Test fun callRunning() = play("callRunning", IslandScene.Expanded(Demo.call(false, listOf(action(ActionRole.Mute), action(ActionRole.Speaker), action(ActionRole.HangUp)))), 1500)
    @Test fun walk() = play("walk", IslandScene.Expanded(Demo.walk(60)), 300, 2600)
    @Test fun transit() = play("transit", IslandScene.Expanded(Demo.transit(3)), 300, 2600)
    @Test fun transitWaiting() = play("transitWaiting", IslandScene.Expanded(Demo.transit(null, departsIn = 4)), 2600)
    @Test fun transitTrain() = play("transitTrain", IslandScene.Expanded(Demo.train()), 2600)
    @Test fun transitBare() = play("transitBare", IslandScene.Expanded(NavigationActivity("n", null, "Bus nehmen", "", null, null, null, trip = Trip(TravelMode.Transit, kind = LineKind.Bus))), 2600)
    @Test fun taxi() = play("taxi", IslandScene.Expanded(Demo.ride()), 2600)
    @Test fun navigationUnknown() = play("navigationUnknown", IslandScene.Expanded(NavigationActivity("n", null, "200 m", "Geradeaus auf Ringstraße", null, null, null)), 2600)
    @Test fun compactTransit() = play("compactTransit", IslandScene.Compact(Demo.transit(3), emptyList()), 1500)
    @Test fun compactRide() = play("compactRide", IslandScene.Compact(Demo.ride(), emptyList()), 1500)
    @Test fun compactWalk() = play("compactWalk", IslandScene.Compact(Demo.walk(), emptyList()), 300)
    @Test fun alarm() = play("alarm", IslandScene.Expanded(AlarmActivity("a", null, "Wecker", "07:00", listOf(action(ActionRole.Snooze), action(ActionRole.Stop)), null)), 330, 620, 1000, 2200)
    @Test fun navigation() {
        IslandHub.speed.value = 13.4f
        play("navigation", IslandScene.Expanded(Demo.navigation(350)), 200, 420, 1600)
    }

    @Test fun navigationTurn() {
        IslandHub.speed.value = 7.2f
        play("navigationTurn", IslandScene.Expanded(Demo.navigation(40)), 3200)
    }

    @Test fun navigationNoSpeed() {
        IslandHub.speed.value = null
        play("navigationNoSpeed", IslandScene.Expanded(Demo.navigation(120).copy(secondary = "Links abbiegen", turn = -1f)), 2600)
    }

    @Test fun arrows() {
        fun arrow(right: Boolean) = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also { b ->
            val c = android.graphics.Canvas(b)
            val p = android.graphics.Paint().apply { color = -1; strokeWidth = 8f }
            if (!right) c.scale(-1f, 1f, 32f, 32f)
            c.drawLine(18f, 60f, 18f, 24f, p); c.drawLine(18f, 24f, 46f, 24f, p); c.drawLine(46f, 24f, 36f, 14f, p); c.drawLine(46f, 24f, 36f, 34f, p)
        }
        org.junit.Assert.assertTrue(Directions.turnOfArrow(arrow(true))!! > 0.4f)
        org.junit.Assert.assertTrue(Directions.turnOfArrow(arrow(false))!! < -0.4f)
    }

    @Test fun live() = play("live", IslandScene.Expanded(LiveUpdateActivity("l", null, "Pizza ist unterwegs", "Ankunft in 12 Minuten", null, null, null, 0.62f, false, null, false, emptyList(), null, 0xFFFF7A3C.toInt())), 1300)
    @Test fun recording() = play("recording", IslandScene.Expanded(ScreenRecordingActivity("r", 0, {})), 1300)
    @Test fun transfer() = play("transfer", IslandScene.Expanded(Demo.transfer(0.64f)), 1300)
    @Test fun hotspot() = play("hotspot", IslandScene.Expanded(HotspotActivity({})), 1300)
    @Test fun torch() = play("torch", IslandScene.Expanded(FlashlightActivity(35, 45, {}, {})), 200, 420, 1600, heightDp = 420)
    @Test fun charging() = play("charging", alert(ChargingAlert(82)), 150, 330, 620, 860, 1000, 2400)
    @Test fun wireless() = play("wireless", alert(ChargingAlert(64, wireless = true)), 260, 420, 620, 900, 1050, 2600)
    @Test fun lowBattery() = play("lowBattery", alert(ChargingAlert(18, low = true)), 2600)
    @Test fun silent() = play("silent", alert(RingerAlert(0)), 640, 800, 880, 940, 1000, 1060, 1150, 1900)
    @Test fun ringing() = play("ringing", alert(RingerAlert(2)), 420)
    @Test fun vibrate() = play("vibrate", alert(RingerAlert(1)), 2600)
    @Test fun focus() = play("focus", alert(FocusAlert(true)), 2600)
    @Test fun headphones() = play("headphones", alert(BluetoothAlert("x", "Kopfhörer", BtDeviceType.Headphones, 76)), 330, 620, 900, 1060, 2600)
    @Test fun buds() = play("buds", alert(BluetoothAlert("x", "Pixel Buds Pro", BtDeviceType.Headphones, 91)), 2600)
    @Test fun car() = play("car", alert(BluetoothAlert("x", "VW Golf", BtDeviceType.Car, null)), 2600)
    @Test fun airplane() = play("airplane", alert(AirplaneAlert(true)), 260, 420, 620, 900, 1060, 2200)
    @Test fun offline() = play("offline", alert(NetworkAlert(false)), 2600)
    @Test fun payment() = play("payment", alert(PaymentAlert("12,40 €", "Bäckerei Lindner")), 330, 620, 900, 2600)
    @Test fun transferDone() = play("transferDone", alert(TransferDoneAlert("Urlaub.mp4", true)), 2600)
    @Test fun notification() = play("notification", alert(Demo.message()), 330, 620, 900, 1150, 2600)
    /** The first message leaps, the next one only swaps the text, a later one comes in quietly. */
    @Test fun messagesInARow() {
        play("messages", alert(Demo.message()), 1700)
        change2("messages", alert(Demo.message().copy(text = "Und noch was: Wo treffen wir uns?", update = 1)), 90, 600)
        change2("messagesQuiet", IslandScene.Alert(AlertEntry(Demo.message().copy(text = "Hallo?", quiet = true), 9)), 200, 900)
    }
    @Test fun notificationTile() = play("notificationTile", alert(Demo.message(withPicture = false, answers = false)), 2600)
    @Test fun unlock() {
        play("unlock", alert(UnlockAlert(UnlockStage.Scanning)), 330, 380, 420, 480, 760, 1500, heightDp = 700, edge = true)
        change2("unlock", alert(UnlockAlert(UnlockStage.Success)), 100, 200, 300, 420, 560, 640, 760, 1000, 1400)
        change2("unlock", IslandScene.Idle, 1500, 1580, 1700)
    }
    @Test fun compactMedia() = play("compactMedia", IslandScene.Compact(Demo.media(0), listOf(Demo.timer(4))), 300, 1800)
    @Test fun compactTimer() = play("compactTimer", IslandScene.Compact(Demo.timer(4), emptyList()), 500, privacy = PrivacyState(microphone = true, camera = true))
    @Test fun compactOthers() = play("compactTorch", IslandScene.Compact(FlashlightActivity(35, 45, {}, {}), listOf(HotspotActivity(null))), 1500)
    @Test fun edge() = play("edge", alert(ChargingAlert(64, wireless = true)), 300, 560, 860, 1100, 1500, heightDp = 900, edge = true)
    @Test fun edgeGemini() = play("edgeGemini", IslandScene.Gemini(true), 420, 860, heightDp = 900, edge = true, light = true)
    @Test fun mediaCloses() = change("mediaCloses", IslandScene.Expanded(Demo.media(0)), IslandScene.Compact(Demo.media(0), emptyList()), 90, 200, 420, 1400)
    @Test fun alertCloses() = change("alertCloses", alert(ChargingAlert(82)), IslandScene.Idle, 30, 60, 100, 150, 220)

    @Test fun slimAlerts() {
        metrics = metrics.copy(bigAlerts = false)
        play("slimPayment", alert(PaymentAlert("12,40 €", "Bäckerei Lindner")), 1200)
    }

    @Test fun slimCharging() {
        metrics = metrics.copy(bigAlerts = false)
        play("slimCharging", alert(ChargingAlert(82, wireless = true)), 1200)
    }

    @Test fun slimAirplane() {
        metrics = metrics.copy(bigAlerts = false)
        play("slimAirplane", alert(AirplaneAlert(true)), 1200)
    }

    @Test fun unlockRings() {
        metrics = metrics.copy(unlockLook = app.islet.data.UnlockLook.Rings)
        play("unlockRings", alert(UnlockAlert()), 700, 1500)
    }

    @Test fun unlockDirect() = play("unlockDirect", alert(UnlockAlert(direct = true)), 500, 760)

    @Test fun silentCloses() = change("silentCloses", alert(RingerAlert(0)), IslandScene.Idle, 30, 60, 100, 150, 220)
    @Test fun messageCloses() = change("messageCloses", alert(Demo.message()), IslandScene.Compact(Demo.media(0), emptyList()), 30, 60, 100, 150, 220)
    @Test fun nextAlert() = change("nextAlert", alert(RingerAlert(0)), IslandScene.Alert(AlertEntry(FocusAlert(true), 2)), 30, 60, 100, 200, 330)

    @Test fun charge() = play("charge", IslandScene.Expanded(Demo.charging()), 180, 340, 1600)
    @Test fun chargeWireless() = play("chargeWireless", IslandScene.Expanded(Demo.charging(wireless = true, level = 100)), 1600, light = true)
    @Test fun chargeEarly() = play("chargeEarly", IslandScene.Expanded(Demo.charging(level = 7).copy(watts = null, minutes = null, fullAt = null, state = ChargeState.Paused)), 1600)
    @Test fun compactCharge() = play("compactCharge", IslandScene.Compact(Demo.charging(), emptyList()), 1500)
    @Test fun bubbleCharge() = play("bubbleCharge", IslandScene.Compact(Demo.media(0), listOf(Demo.charging())), 1500)

    /** Neither a huge system font nor a language from right to left may change the island. */
    @Test @Config(qualifiers = "ar-rEG-ldrtl-w411dp-h923dp-420dpi") fun rightToLeftAndLargeFont() {
        org.robolectric.RuntimeEnvironment.setFontScale(2f)
        play("rtl", IslandScene.Expanded(Demo.charging()), 1600)
        change2("rtl", IslandScene.Compact(Demo.media(0), listOf(Demo.charging())), 1500)
        change2("rtl2", alert(RingerAlert(0)), 2600)
    }

    @Test fun compactTransfer() = play("compactTransfer", IslandScene.Compact(Demo.transfer(0.42f), emptyList()), 1500)

    // ---- 0.7: the empty island in every size, apps that are turned off, long timers, the new flashlight ----

    private fun rest(size: Float = 1f, left: RestInfo = RestInfo.None, right: RestInfo = RestInfo.None) {
        metrics = metrics.copy(restSize = size, restLeft = left, restRight = right)
    }

    @Test @Config(qualifiers = "de-rDE-w411dp-h923dp-420dpi") fun restCameraLongTime() {
        android.provider.Settings.System.putString(org.robolectric.RuntimeEnvironment.getApplication().contentResolver, android.provider.Settings.System.TIME_12_24, "24")
        lens = true
        metrics = IslandMetrics.compute(pixel, IslandSettings(restLeft = RestInfo.Time, restRight = RestInfo.Battery))
        IslandHub.phone.value = PhoneStatus(level = 82, minute = 1_798_758_480_000)
        play("restCameraLong", IslandScene.Idle, 500)
    }

    /** The torch stands in its button, whose ring shows how bright it is. */
    @Test @Config(qualifiers = "de-rDE-w411dp-h923dp-420dpi") fun torchOnThePhone() {
        lens = true
        metrics = IslandMetrics.compute(pixel, IslandSettings())
        play("torchPhone", IslandScene.Expanded(FlashlightActivity(35, 45, {}, {})), 200, 320, 450, 600, 1600, heightDp = 480)
        change2("torchDim", IslandScene.Expanded(FlashlightActivity(6, 45, {}, {})), 1600)
        change2("torchFull", IslandScene.Expanded(FlashlightActivity(45, 45, {}, {})), 1600)
        change2("torchSimple", IslandScene.Expanded(FlashlightActivity(1, 1, {}, {})), 1600)
    }
    @Test fun restCamera() {
        lens = true
        for ((i, s) in listOf(IslandSettings(restLeft = RestInfo.Time, restRight = RestInfo.Battery), IslandSettings(style = app.islet.data.IslandStyle.Slim, restLeft = RestInfo.Internet, restRight = RestInfo.Time), IslandSettings(heightDelta = -18f, widthDelta = -90f, restLeft = RestInfo.Time, restRight = RestInfo.Time)).withIndex()) {
            metrics = IslandMetrics.compute(pixel, s)
            IslandHub.phone.value = PhoneStatus(level = 100, charging = true, minute = 1_798_721_880_000)
            if (i == 0) play("restCamera", IslandScene.Idle, 500) else { rule.runOnUiThread { stage = IslandScene.Hidden }; forward(700); rule.runOnUiThread { stage = IslandScene.Idle }; forward(1_200); rule.onNodeWithTag("stage").captureToImage(); forward(50); save("restCamera-$i.png") }
        }
    }
    @Test fun restDot() { rest(0f); play("restDot", IslandScene.Compact(Demo.media(0), emptyList()), 60, 120, 200, 600); change2("restDot", IslandScene.Idle, 0, 60, 120, 200, 320, 900) }
    @Test fun restHalf() { rest(0.4f); play("restHalf", IslandScene.Idle, 500) }
    @Test fun restWide() { rest(2f); play("restWide", IslandScene.Idle, 500) }
    @Test fun restPrivacy() { rest(0f); play("restPrivacy", IslandScene.Idle, 900, privacy = PrivacyState(microphone = true, camera = true)) }
    @Test fun restTold() {
        rest(0f, RestInfo.Time, RestInfo.Battery)
        IslandHub.phone.value = PhoneStatus(level = 82, minute = 1_798_727_520_000)
        play("restTold", IslandScene.Idle, 500)
        rule.runOnUiThread { IslandHub.phone.value = PhoneStatus(level = 17, minute = 1_798_727_580_000) }
        forward(900); save("restTold-low.png")
        rule.runOnUiThread { IslandHub.phone.value = PhoneStatus(level = 100, charging = true, minute = 1_798_727_580_000) }
        forward(2_000); save("restTold-charging.png")
    }
    @Test fun restNet() {
        rest(1f, RestInfo.Internet, RestInfo.Internet)
        for ((i, p) in listOf(PhoneStatus(net = NetKind.Wifi, bars = 4), PhoneStatus(net = NetKind.Wifi, bars = 2), PhoneStatus(net = NetKind.Mobile, bars = 3), PhoneStatus(net = NetKind.None, bars = 0)).withIndex()) {
            IslandHub.phone.value = p
            if (i == 0) play("restNet", IslandScene.Idle, 500) else { forward(300); save("restNet-$i.png") }
        }
    }
    /** Without the empty island everything comes out of the camera and goes back into it. */
    @Test fun hides() = change("hides", alert(Demo.message()), IslandScene.Hidden, 40, 90, 140, 190, 240, 300, 380)
    @Test fun appears() { play("appears", IslandScene.Hidden, 900); change2("appears", IslandScene.Compact(Demo.media(0), emptyList()), 20, 40, 60, 75, 90, 105, 120, 150, 240, 700) }
    @Test fun turnOff() = play("turnOff", IslandScene.TurnOff(AppChoice("x", "Spotify", Demo.art(0).first)), 300, 1500)
    /** The time shrinks instead of losing its last digit, even on a narrow phone. */
    @Test fun timerLong() {
        metrics = metrics.copy(screenWidth = 360f)
        play("timerLong", IslandScene.Expanded(Demo.timer(70, actions = listOf(action(ActionRole.Pause), action(ActionRole.Stop)))), 1400)
        change2("timerLonger", IslandScene.Expanded(Demo.timer(610, key = "b", actions = listOf(action(ActionRole.Pause), action(ActionRole.Stop)))), 1400)
    }
    @Test fun timerLongSmall() = play("timerLongSmall", IslandScene.Compact(Demo.timer(70), listOf(Demo.media(1))), 1500)
    @Test fun callLong() = play("callLong", IslandScene.Expanded(Demo.call(false, listOf(action(ActionRole.Mute), action(ActionRole.Speaker), action(ActionRole.HangUp))).copy(startedAt = System.currentTimeMillis() - 36_655_000)), 1500)
    /** As small as the sliders go: the content shrinks along instead of touching the edge. */
    @Test fun smallest() {
        metrics = IslandMetrics.compute(DeviceInfo(1080f / 2.625f, 2424f / 2.625f, 2.625f, 422f / 25.4f, 1080f / 2.625f / 2f, 22f, 20f, 20f), IslandSettings(widthDelta = -90f, heightDelta = -18f))
        play("smallest", IslandScene.Compact(Demo.media(0), listOf(Demo.timer(4))), 1500)
        change2("smallestTimer", IslandScene.Compact(Demo.timer(70), listOf(Demo.media(1))), 1500)
        change2("smallestTorch", IslandScene.Compact(FlashlightActivity(35, 45, {}, {}), emptyList()), 1500)
    }

    // ---- Without 3D: small alerts and plain symbols, also in the open island ----

    private fun calm() { metrics = IslandMetrics.compute(pixel, IslandSettings(bigAlerts = false)); lens = true }

    @Test fun calmAlerts() {
        calm()
        val all = listOf<IslandAlert>(ChargingAlert(82, wireless = true), ChargingAlert(9, low = true), RingerAlert(0), FocusAlert(true), BluetoothAlert("x", "Kopfhörer", BtDeviceType.Headphones, 76), BluetoothAlert("x", "Golf", BtDeviceType.Car, null), AirplaneAlert(true), NetworkAlert(false), PaymentAlert("12,40 €", "Bäckerei"), TransferDoneAlert("Urlaub.mp4", true))
        play("calmAlert", IslandScene.Idle, 100)
        all.forEachIndexed { i, a -> rule.runOnUiThread { stage = IslandScene.Alert(AlertEntry(a, 100L + i)) }; forward(1_300); rule.onNodeWithTag("stage").captureToImage(); forward(60); save("calmAlert-%02d.png".format(i)) }
    }
    @Test fun calmPanels() {
        calm()
        val all = listOf(
            Demo.charging(), Demo.call(true, listOf(action(ActionRole.Decline), action(ActionRole.Answer))), Demo.call(false, listOf(action(ActionRole.Mute), action(ActionRole.Speaker), action(ActionRole.HangUp))), Demo.media(0),
            Demo.navigation(), Demo.transit(3), Demo.ride(), HotspotActivity({}), AlarmActivity("a", null, "Wecker", "07:00", listOf(action(ActionRole.Snooze), action(ActionRole.Stop)), null), FlashlightActivity(35, 45, {}, {}),
        )
        play("calmPanel", IslandScene.Idle, 100, heightDp = 480)
        all.forEachIndexed { i, a -> rule.runOnUiThread { stage = IslandScene.Expanded(a) }; forward(1_600); rule.onNodeWithTag("stage").captureToImage(); forward(60); save("calmPanel-%02d.png".format(i)) }
    }
    @Test fun calmCharge() { calm(); play("calmCharge", IslandScene.Compact(Demo.charging(), emptyList()), 1200); change2("calmCharge", IslandScene.Expanded(Demo.charging(wireless = true)), 1500) }
    @Test fun calmTorch() { calm(); play("calmTorch", IslandScene.Expanded(FlashlightActivity(35, 45, {}, {})), 1600, heightDp = 480) }
    /** Only one topic is calm, the rest stays as it is. */
    @Test fun oneCalmTopic() {
        lens = true
        metrics = IslandMetrics.compute(pixel, IslandSettings().with(Topic.Calls, Style.Big, false).with(Topic.Calls, Style.Light, false))
        play("oneCalm", IslandScene.Expanded(Demo.call(true, listOf(action(ActionRole.Decline), action(ActionRole.Answer)))), 200, 1500)
        change2("oneCalm", alert(ChargingAlert(82)), 2600)
    }
}
