package app.islet

import app.islet.core.ActionRole
import app.islet.core.AlertEntry
import app.islet.core.AppChoice
import app.islet.core.Detail
import app.islet.core.with
import app.islet.core.IslandAction
import app.islet.core.IslandScene
import app.islet.core.LiveActivity
import app.islet.core.LiveUpdateActivity
import app.islet.core.RingerAlert
import app.islet.core.SceneBuilder
import app.islet.core.UiFlags
import app.islet.data.IslandSettings
import app.islet.data.SettingsStore
import app.islet.data.RestInfo
import app.islet.demo.Demo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the island shows when someone has a say in it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ScenesTest {
    private val music = Demo.media(0).copy(key = "media", packageName = "music")
    private val download = LiveUpdateActivity("n:1", "loader", "File", "", null, null, null, 0.4f, false, null, false, emptyList(), null, 0)
    private fun scene(s: IslandSettings, flags: UiFlags = UiFlags(), alert: AlertEntry? = null, vararg activities: LiveActivity) =
        SceneBuilder.build(activities.toList(), alert, flags, s, 1) { 0L }

    @Test
    fun appsThatAreTurnedOffStayOut() {
        val on = scene(IslandSettings(), activities = arrayOf(music, download)) as IslandScene.Compact
        assertEquals(listOf("n:1", "media"), listOf(on.primary.key) + on.secondary.map { it.key })
        val off = scene(IslandSettings(offApps = setOf("loader")), activities = arrayOf(music, download)) as IslandScene.Compact
        assertEquals("media", off.primary.key)
        assertTrue(off.secondary.isEmpty())
        assertEquals(IslandScene.Idle, scene(IslandSettings(offApps = setOf("loader", "music")), activities = arrayOf(music, download)))
        assertEquals("also if it was open", IslandScene.Idle, scene(IslandSettings(offApps = setOf("music")), UiFlags(expandedKey = "media"), activities = arrayOf(music)))
    }

    @Test
    fun musicMakesRoomForItsOwnApp() {
        val s = IslandSettings(mediaAway = true)
        assertEquals(IslandScene.Idle, scene(s, UiFlags(front = "music"), activities = arrayOf(music)))
        assertTrue("another app", scene(s, UiFlags(front = "browser"), activities = arrayOf(music)) is IslandScene.Compact)
        assertTrue("on the lock screen the app isn't to be seen", scene(s, UiFlags(front = "music", locked = true), activities = arrayOf(music)) is IslandScene.Compact)
        assertTrue("only if someone wants it", scene(IslandSettings(), UiFlags(front = "music"), activities = arrayOf(music)) is IslandScene.Compact)
        assertEquals("the rest stays", "n:1", (scene(s, UiFlags(front = "music"), activities = arrayOf(music, download)) as IslandScene.Compact).primary.key)
    }

    @Test
    fun aCallIsMoreImportantThanAQuestion() {
        val ask = UiFlags(turnOff = AppChoice("music", "Music", null))
        assertTrue(scene(IslandSettings(), ask, AlertEntry(RingerAlert(0), 1), music) is IslandScene.TurnOff)
        val call = Demo.call(true, listOf(IslandAction("", ActionRole.Answer) {}))
        assertEquals(call, (scene(IslandSettings(), ask, null, music, call) as IslandScene.Expanded).primary)
        assertTrue("not on the lock screen", scene(IslandSettings(), ask.copy(locked = true), null, music) is IslandScene.Compact)
    }

    @Test
    fun remembersWhatWasChosen() {
        val context = RuntimeEnvironment.getApplication()
        SettingsStore.init(context)
        SettingsStore.seen("first"); SettingsStore.seen("second"); SettingsStore.seen("first"); SettingsStore.seen("com.android.systemui"); SettingsStore.seen(null)
        assertEquals(listOf("second", "first"), SettingsStore.current.seenApps)
        repeat(20) { SettingsStore.seen("app$it") }
        assertEquals(IslandSettings.SEEN_MOST, SettingsStore.current.seenApps.size)
        SettingsStore.update { it.copy(offApps = setOf("a", "b"), restSize = 0.35f, restLeft = RestInfo.Time, restRight = RestInfo.Internet, mediaAway = true, noteSeconds = 8).with(Detail.NoteText, false).with(app.islet.core.Topic.Calls, app.islet.core.Style.Big, false) }
        val wanted = SettingsStore.current
        // Read back from the file, as after a restart.
        val file = SettingsStore::class.java.getDeclaredField("prefs").apply { isAccessible = true }.get(SettingsStore)
        val read = SettingsStore::class.java.getDeclaredMethod("read", android.content.SharedPreferences::class.java).apply { isAccessible = true }
        assertEquals(wanted, read.invoke(SettingsStore, file))
        SettingsStore.resetGeometry()
        assertEquals(1f, SettingsStore.current.restSize, 0f)
        assertEquals("what stands in it isn't a size", RestInfo.Time, SettingsStore.current.restLeft)
    }

    // ---- The single parts of every topic ----

    private fun without(vararg d: Detail) = d.fold(IslandSettings()) { s, x -> s.with(x, false) }

    @Test
    fun partsAreLeftOut() {
        val stopwatch = Demo.timer(3).copy(key = "n:t", countDown = false)
        val timer = Demo.timer(3).copy(key = "n:t")
        val rings = Demo.call(true).copy(key = "n:c")
        val drive = Demo.navigation().copy(key = "n:n")
        for ((what, activity) in listOf(Detail.ClockStopwatch to stopwatch, Detail.ClockTimer to timer, Detail.CallIncoming to rings, Detail.CallRunning to Demo.call(false).copy(key = "n:c"), Detail.NavDrive to drive, Detail.NavTransit to Demo.transit(3).copy(key = "n:n"), Detail.NavRide to Demo.ride().copy(key = "n:n"), Detail.NavWalk to Demo.walk().copy(key = "n:n"), Detail.LiveProgress to download, Detail.LiveOther to download.copy(progress = null))) {
            assertEquals("$what", IslandScene.Idle, scene(without(what), activities = arrayOf(activity)))
            for (other in Detail.entries) if (other != what) assertTrue("$other doesn't touch $what", scene(without(other), activities = arrayOf(activity)) != IslandScene.Idle)
        }
        assertTrue("rings, but stays small", scene(without(Detail.CallOpens), activities = arrayOf(rings)) is IslandScene.Compact)
        assertTrue(scene(IslandSettings(), activities = arrayOf(rings)) is IslandScene.Expanded)
    }

    @Test
    fun theLockedCameraCanBeLeftAlone() {
        val s = IslandSettings(restLocked = false)
        assertEquals("room for the ring of face unlock", IslandScene.Hidden, scene(s, UiFlags(locked = true)))
        assertEquals("back as soon as it is unlocked", IslandScene.Idle, scene(s))
        assertTrue("music still shows", scene(s, UiFlags(locked = true), activities = arrayOf(music)) is IslandScene.Compact)
        assertEquals("nothing changes for those who don't ask for it", IslandScene.Idle, scene(IslandSettings(), UiFlags(locked = true)))
    }

    @Test
    fun privateThingsStayPrivate() {
        val s = without(Detail.NoteText, Detail.NotePicture, Detail.NoteButtons, Detail.PayAmount, Detail.NoteLocked)
        val note = (scene(s, alert = AlertEntry(Demo.message(), 1)) as IslandScene.Alert).entry.alert as app.islet.core.NotificationAlert
        assertEquals("", note.text)
        assertTrue(note.icon == null && note.actions.isEmpty() && note.title.isNotEmpty())
        val paid = (scene(s, alert = AlertEntry(app.islet.core.PaymentAlert("12,40 €", "Shop"), 1)) as IslandScene.Alert).entry.alert as app.islet.core.PaymentAlert
        assertTrue(paid.amount, '1' !in paid.amount)
        assertEquals("not on the lock screen", IslandScene.Idle, scene(s, UiFlags(locked = true), AlertEntry(Demo.message(), 1)))
        assertTrue(scene(IslandSettings(), UiFlags(locked = true), AlertEntry(Demo.message(), 1)) is IslandScene.Alert)
        val charge = Demo.charging()
        val bare = (scene(without(Detail.ChargeTime, Detail.ChargePower, Detail.ChargeWarmth), activities = arrayOf(charge)) as IslandScene.Compact).primary as app.islet.core.ChargingActivity
        assertTrue(bare.watts == null && bare.celsius == null && bare.minutes == null && bare.fullAt == null && bare.level == charge.level)
    }

    @Test
    fun oneTopicCanBeCalm() {
        val phone = app.islet.core.DeviceInfo(411.4f, 923f, 2.625f, 16.6f, 205.7f, 34.5f, 32f, 32f)
        val ring = IslandScene.Expanded(Demo.call(true))
        val plug = IslandScene.Alert(AlertEntry(app.islet.core.ChargingAlert(82), 1))
        fun height(s: IslandSettings, scene: IslandScene) = app.islet.core.IslandLayout.main(scene, app.islet.core.IslandMetrics.compute(phone, s))
        val usual = IslandSettings()
        val calm = usual.with(app.islet.core.Topic.Calls, app.islet.core.Style.Big, false)
        assertTrue("a small card", height(calm, ring).h < height(usual, ring).h * 0.6f)
        assertEquals("the rest stays large", height(usual, plug), height(calm, plug))
        // Slim alerts are no wider than the music, as long as they only show a symbol or a short word.
        val slim = usual.copy(bigAlerts = false)
        val music = height(slim, IslandScene.Compact(Demo.media(0), emptyList())).w
        for (a in listOf(app.islet.core.ChargingAlert(100, wireless = true), app.islet.core.NetworkAlert(false), app.islet.core.AirplaneAlert(true), app.islet.core.FocusAlert(false), app.islet.core.BluetoothAlert("", "A very long name", app.islet.core.BtDeviceType.Headphones, 76), app.islet.core.TransferDoneAlert("x", true)))
            assertEquals("$a", music, height(slim, IslandScene.Alert(AlertEntry(a, 1))).w, 3f)
        val price = height(slim, IslandScene.Alert(AlertEntry(app.islet.core.PaymentAlert("1.234,56 €", ""), 1))).w
        assertTrue("a long price still leaves room for the status bar: $price", price > music && price < phone.screenWidthDp * 0.76f)
    }

    /** What is off is remembered by name, so a choice must never get another name, and nothing new may be off by itself. */
    @Test
    fun namesOfChoicesStay() {
        val s = Detail.entries.fold(IslandSettings()) { all, d -> all.with(d, false) }.with(app.islet.core.Topic.Calls, app.islet.core.Style.Light, false)
        assertEquals(Detail.entries.size + 1, s.off.size)
        assertTrue("Calls.Light" in s.off && "MusicWave" in s.off)
        assertTrue(Detail.entries.none(s::on) && Detail.entries.all(IslandSettings()::on))
        assertEquals(IslandSettings(), Detail.entries.fold(s) { all, d -> all.with(d, true) }.with(app.islet.core.Topic.Calls, app.islet.core.Style.Light, true))
    }

    /** A notification can wait for someone to swipe it away, but nothing else waits for it. */
    @Test
    fun aNotificationCanStay() {
        val hub = app.islet.core.IslandHub
        val looper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
        SettingsStore.init(RuntimeEnvironment.getApplication())
        SettingsStore.update { it.copy(noteSeconds = 0) }
        hub.showAlert(Demo.message()); looper.idleFor(java.time.Duration.ofMinutes(2))
        assertTrue(hub.alert.value?.alert is app.islet.core.NotificationAlert)
        hub.showAlert(RingerAlert(0)); looper.idleFor(java.time.Duration.ofMillis(100))
        assertTrue(hub.alert.value?.alert is RingerAlert)
        looper.idleFor(java.time.Duration.ofSeconds(8))
        assertEquals(null, hub.alert.value)
        SettingsStore.update { it.copy(noteSeconds = 3) }
        hub.showAlert(Demo.message()); looper.idleFor(java.time.Duration.ofMillis(3_300))
        assertTrue(hub.alert.value != null)
        looper.idleFor(java.time.Duration.ofMillis(700))
        assertEquals(null, hub.alert.value)
        SettingsStore.update { it.copy(noteSeconds = IslandSettings.NOTE_SECONDS) }
    }
}
