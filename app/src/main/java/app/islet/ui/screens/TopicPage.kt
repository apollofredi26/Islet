package app.islet.ui.screens

import android.media.AudioManager
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.islet.R
import app.islet.core.ActionRole
import app.islet.core.AlarmActivity
import app.islet.core.AlertEntry
import app.islet.core.BluetoothAlert
import app.islet.core.BtDeviceType
import app.islet.core.ChargingAlert
import app.islet.core.Detail
import app.islet.core.FlashlightActivity
import app.islet.core.IslandAction
import app.islet.core.IslandAlert
import app.islet.core.IslandColors
import app.islet.core.IslandMetrics
import app.islet.core.IslandScene
import app.islet.core.LiveActivity
import app.islet.core.LiveUpdateActivity
import app.islet.core.NetworkAlert
import app.islet.core.PaymentAlert
import app.islet.core.RingerAlert
import app.islet.core.Style
import app.islet.core.Texts
import app.islet.core.Topic
import app.islet.core.UnlockAlert
import app.islet.core.trimmed
import app.islet.core.wantedIn
import app.islet.core.with
import app.islet.data.IslandSettings
import app.islet.data.SettingsStore
import app.islet.demo.Demo
import app.islet.overlay.IslandMotion
import app.islet.ui.PlayedPreview
import app.islet.ui.RestLook
import app.islet.ui.components.ConnectedChoice
import app.islet.ui.components.DetailSwitchRow
import app.islet.ui.components.FullEffects
import app.islet.ui.components.SectionLabel
import app.islet.ui.components.SettingsGroup
import app.islet.ui.components.SwitchRow
import app.islet.ui.theme.TitleStyle

/** The row of a topic: its name, its symbol and its main switch. [page] = there is more to choose behind it. */
internal class TopicRow(
    val topic: Topic, @param:StringRes val title: Int, @param:StringRes val text: Int?, val icon: ImageVector, val color: Color,
    val page: Boolean, val isOn: (IslandSettings) -> Boolean, val turn: IslandSettings.(Boolean) -> IslandSettings,
)

internal val LiveTopics = listOf(
    TopicRow(Topic.Gemini, R.string.gemini_glow, R.string.gemini_glow_text, Icons.Rounded.AutoAwesome, Color(0xFF4B63FF), true, { it.gemini }) { copy(gemini = it) },
    TopicRow(Topic.Music, R.string.music_podcasts, R.string.music_podcasts_text, Icons.Rounded.MusicNote, Color(0xFFFF2D55), true, { it.media }) { copy(media = it) },
    TopicRow(Topic.Clock, R.string.clock_activities, R.string.clock_activities_text, Icons.Rounded.Timer, Color(0xFFFF9500), true, { it.timers }) { copy(timers = it) },
    TopicRow(Topic.Calls, R.string.calls, R.string.calls_text, Icons.Rounded.Call, Color(0xFF34C759), true, { it.calls }) { copy(calls = it) },
    TopicRow(Topic.Navigation, R.string.navigation, R.string.navigation_text, Icons.Rounded.Navigation, Color(0xFF0A84FF), true, { it.navigation }) { copy(navigation = it) },
    TopicRow(Topic.Live, R.string.live_updates, R.string.live_updates_text, Icons.Rounded.Update, Color(0xFF5856D6), true, { it.liveUpdates }) { copy(liveUpdates = it) },
    TopicRow(Topic.Share, R.string.quick_share, R.string.quick_share_text, Icons.Rounded.SwapVert, Color(0xFF3D9BFF), false, { it.transfers }) { copy(transfers = it) },
    TopicRow(Topic.Hotspot, R.string.hotspot, R.string.hotspot_text, Icons.Rounded.WifiTethering, Color(0xFF2FB98D), false, { it.hotspot }) { copy(hotspot = it) },
    TopicRow(Topic.Flashlight, R.string.flashlight, R.string.flashlight_text, Icons.Rounded.FlashlightOn, Color(0xFF8E8E93), true, { it.flashlight }) { copy(flashlight = it) },
    TopicRow(Topic.Recording, R.string.screen_recording, R.string.screen_recording_text, Icons.Rounded.FiberManualRecord, Color(0xFFFF3B30), false, { it.screenRecording }) { copy(screenRecording = it) },
)

internal val AlertTopics = listOf(
    TopicRow(Topic.Charging, R.string.charging, R.string.charging_text, Icons.Rounded.BatteryChargingFull, Color(0xFF34C759), true, { it.charging }) { copy(charging = it) },
    TopicRow(Topic.LowBattery, R.string.battery_low, R.string.battery_low_text, Icons.Rounded.BatteryAlert, Color(0xFFFF3B30), true, { it.lowBattery }) { copy(lowBattery = it) },
    TopicRow(Topic.Ringer, R.string.ringer, R.string.ringer_text, Icons.Rounded.NotificationsOff, Color(0xFFFF3B30), true, { it.ringer }) { copy(ringer = it) },
    TopicRow(Topic.Focus, R.string.dnd, null, Icons.Rounded.DarkMode, Color(0xFF5856D6), false, { it.focus }) { copy(focus = it) },
    TopicRow(Topic.Bluetooth, R.string.bluetooth_audio, R.string.bluetooth_audio_text, Icons.Rounded.Bluetooth, Color(0xFF0A84FF), true, { it.bluetooth }) { copy(bluetooth = it) },
    TopicRow(Topic.Airplane, R.string.airplane_mode, null, Icons.Rounded.AirplanemodeActive, Color(0xFFFF9500), false, { it.airplane }) { copy(airplane = it) },
    TopicRow(Topic.Internet, R.string.internet, R.string.internet_text, Icons.Rounded.Wifi, Color(0xFF0A84FF), true, { it.network }) { copy(network = it) },
    TopicRow(Topic.Payment, R.string.payment, R.string.payment_text, Icons.Rounded.CreditCard, Color(0xFF5C5CE6), true, { it.payments }) { copy(payments = it) },
    TopicRow(Topic.Unlock, R.string.unlock, R.string.unlock_text, Icons.Rounded.LockOpen, Color(0xFF636366), true, { it.unlock }) { copy(unlock = it) },
    TopicRow(Topic.Messages, R.string.notifications, R.string.notifications_text, Icons.Rounded.Notifications, Color(0xFFFF3B30), true, { it.notifications }) { copy(notifications = it) },
)

@Composable
internal fun TopicSwitch(row: TopicRow, s: IslandSettings, onOpen: (Topic) -> Unit) {
    val change = { v: Boolean -> SettingsStore.update { row.turn(it, v) } }
    val text = row.text?.let { stringResource(it) }
    if (row.page) DetailSwitchRow(stringResource(row.title), row.isOn(s), change, { onOpen(row.topic) }, text, row.icon, row.color)
    else SwitchRow(stringResource(row.title), row.isOn(s), change, text, row.icon, row.color)
}

/** Everything about one topic: how it looks right now, what it shows, and how calm it is. */
@Composable
internal fun TopicPage(topic: Topic, metrics: IslandMetrics, motion: IslandMotion, padding: PaddingValues, locationAllowed: Boolean, onRequestLocation: () -> Unit, onBack: () -> Unit) {
    val s by SettingsStore.state.collectAsState()
    val row = remember(topic) { (LiveTopics + AlertTopics).first { it.topic == topic } }
    val on = row.isOn(s)
    val scenes = remember(topic, s.off, s.unlockLook) { topicScenes(topic, s).map { Triple(it.first.trimmed(s), it.second, RestLook.Own) } }
    val shows = parts(topic, s, on, locationAllowed, onRequestLocation)
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                Text(stringResource(row.title), style = TitleStyle.copy(fontSize = TitleStyle.fontSize * 0.72f, lineHeight = TitleStyle.lineHeight * 0.76f), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(start = 4.dp))
            }
        }
        item { PlayedPreview(scenes, metrics, motion, height = if (topic == Topic.Flashlight) 440.dp else if (topic == Topic.Navigation || topic == Topic.Calls || topic == Topic.Music) 290.dp else 236.dp) }
        item { Spacer(Modifier.height(12.dp)) }
        item { SettingsGroup { row { SwitchRow(stringResource(row.title), on, { v -> SettingsStore.update { row.turn(it, v) } }, row.text?.let { stringResource(it) }, row.icon, row.color) } } }
        if (shows.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.page_shows)) }
            item { SettingsGroup { shows.forEach { part -> row { part() } } } }
        }
        item { SectionLabel(stringResource(R.string.page_looks)) }
        item { SettingsGroup { stylesOf(topic).forEach { style -> row { StyleRow(topic, style, s, on) } } } }
    }
}

private fun stylesOf(topic: Topic): List<Style> = when (topic) {
    Topic.Gemini -> listOf(Style.Edge)
    Topic.Live -> listOf(Style.Light)
    Topic.Music, Topic.Navigation, Topic.Flashlight -> listOf(Style.Light, Style.Big)
    Topic.Clock, Topic.Calls -> listOf(Style.Light, Style.Edge, Style.Big)
    Topic.Unlock -> listOf(Style.Light, Style.Edge)
    Topic.Charging, Topic.Payment -> listOf(Style.Light, Style.Edge, Style.Big, Style.Buzz)
    else -> listOf(Style.Light, Style.Big, Style.Buzz)
}

/** A look for this topic alone. Whoever has turned it off for everything finds out here where that was. */
@Composable
private fun StyleRow(topic: Topic, style: Style, s: IslandSettings, topicOn: Boolean) {
    val everywhere = when (style) {
        Style.Light -> s.lights
        // The light at the edge of the display is part of the light around the island. Only Gemini always has its own.
        Style.Edge -> s.edgeLight && FullEffects && (topic == Topic.Gemini || s.lights && s.on(topic, Style.Light))
        Style.Big -> s.bigAlerts
        Style.Buzz -> s.haptics
    }
    val global = when (style) { Style.Light -> s.lights; Style.Edge -> s.edgeLight; Style.Big -> s.bigAlerts; Style.Buzz -> s.haptics }
    val text = when {
        style == Style.Edge && !FullEffects -> stringResource(R.string.needs_android_13)
        !global -> stringResource(R.string.style_off_everywhere)
        style == Style.Big -> stringResource(when (topic) { Topic.Calls -> R.string.style_3d_call; Topic.Messages -> R.string.style_3d_note; Topic.Music, Topic.Clock, Topic.Navigation, Topic.Flashlight -> R.string.style_3d_panel; else -> R.string.style_3d_alert })
        else -> null
    }
    val (title, icon, color) = when (style) {
        Style.Light -> Triple(R.string.effect_light, Icons.Rounded.AutoAwesome, Color(0xFF7B5CFF))
        Style.Edge -> Triple(R.string.effect_edge, Icons.Rounded.BorderOuter, Color(0xFF0A84FF))
        Style.Big -> Triple(R.string.style_3d, Icons.Rounded.ViewInAr, Color(0xFF34C759))
        Style.Buzz -> Triple(R.string.style_buzz, Icons.Rounded.Vibration, Color(0xFF8E8E93))
    }
    SwitchRow(stringResource(title), everywhere && s.on(topic, style), { v -> SettingsStore.update { it.with(topic, style, v) } }, text, icon, color, enabled = topicOn && everywhere)
}

/** The rows of a page. The older settings of a topic have moved here from the long list. */
@Composable
private fun parts(topic: Topic, s: IslandSettings, on: Boolean, locationAllowed: Boolean, onRequestLocation: () -> Unit): List<@Composable () -> Unit> {
    fun set(block: (IslandSettings) -> IslandSettings) = SettingsStore.update(block)
    fun part(detail: Detail, title: @Composable () -> String, icon: ImageVector, color: Long, text: Int? = null, enabled: Boolean = on): @Composable () -> Unit = {
        SwitchRow(title(), s.on(detail), { v -> set { it.with(detail, v) } }, text?.let { stringResource(it) }, icon, Color(color), enabled = enabled)
    }
    fun part(detail: Detail, @StringRes title: Int, icon: ImageVector, color: Long, text: Int? = null, enabled: Boolean = on) = part(detail, { stringResource(title) }, icon, color, text, enabled)
    return when (topic) {
        Topic.Gemini -> listOf({ SwitchRow(stringResource(R.string.hold_gemini), s.holdForGemini, { v -> set { it.copy(holdForGemini = v) } }, stringResource(R.string.hold_gemini_text), Icons.Rounded.TouchApp, Color(0xFF7B5CFF)) })
        Topic.Music -> listOf(
            { SongPopupRow(s, ::set, enabled = on) }, { MediaAwayRow(s, ::set, enabled = on) },
            part(Detail.MusicWave, R.string.d_music_wave, Icons.Rounded.GraphicEq, 0xFFAF52DE), part(Detail.MusicColors, R.string.d_music_colors, Icons.Rounded.Palette, 0xFFFF9500), { HidePausedRow(s, ::set) },
        )
        Topic.Clock -> listOf(
            part(Detail.ClockTimer, R.string.timer, Icons.Rounded.Timer, 0xFFFF9500), part(Detail.ClockStopwatch, R.string.stopwatch, Icons.Rounded.AvTimer, 0xFF0A84FF), part(Detail.ClockAlarm, R.string.alarm, Icons.Rounded.Alarm, 0xFFFF3B30),
        )
        Topic.Calls -> listOf(
            part(Detail.CallIncoming, R.string.incoming_call, Icons.Rounded.Call, 0xFF34C759),
            part(Detail.CallOpens, R.string.d_call_opens, Icons.Rounded.OpenInFull, 0xFF0A84FF, R.string.d_call_opens_text, on && s.on(Detail.CallIncoming)),
            part(Detail.CallRunning, R.string.d_call_running, Icons.Rounded.PhoneInTalk, 0xFF2FB98D),
        )
        Topic.Navigation -> listOf(
            part(Detail.NavDrive, R.string.d_nav_drive, Icons.Rounded.DirectionsCar, 0xFF0A84FF), part(Detail.NavTransit, R.string.d_nav_transit, Icons.Rounded.Train, 0xFF34C759),
            part(Detail.NavRide, R.string.d_nav_ride, Icons.Rounded.LocalTaxi, 0xFFFF9500), part(Detail.NavWalk, R.string.d_nav_walk, Icons.AutoMirrored.Rounded.DirectionsWalk, 0xFF5AC8FA),
            {
                SwitchRow(
                    stringResource(R.string.nav_speed), s.speed && locationAllowed, { v -> if (v && !locationAllowed) onRequestLocation() else set { it.copy(speed = v) } },
                    stringResource(R.string.nav_speed_text), Icons.Rounded.Speed, Color(0xFF34C759), enabled = on,
                )
            },
            { SwitchRow(stringResource(R.string.nav_popup), s.navigationPopup, { v -> set { it.copy(navigationPopup = v) } }, stringResource(R.string.nav_popup_text), Icons.Rounded.OpenInFull, Color(0xFF5AC8FA), enabled = on) },
        )
        Topic.Live -> listOf(
            part(Detail.LiveProgress, R.string.d_live_progress, Icons.Rounded.Download, 0xFF34C759), part(Detail.LiveOther, R.string.d_live_other, Icons.Rounded.Update, 0xFF5856D6, R.string.d_live_other_text), { AppsButtonRow(s) },
        )
        Topic.Flashlight -> listOf(part(Detail.TorchOpens, R.string.d_torch_opens, Icons.Rounded.OpenInFull, 0xFF0A84FF))
        Topic.Charging -> listOf(
            part(Detail.ChargeCable, R.string.d_charge_cable, Icons.Rounded.Cable, 0xFF34C759), part(Detail.ChargeWireless, R.string.d_charge_wireless, Icons.Rounded.Bolt, 0xFF30B0C7), { ChargingIslandRow(s, ::set) },
            part(Detail.ChargeTime, R.string.d_charge_time, Icons.Rounded.Schedule, 0xFF5856D6, enabled = s.chargingIsland), part(Detail.ChargePower, R.string.charge_power, Icons.Rounded.ElectricBolt, 0xFFFF9500, enabled = s.chargingIsland),
            part(Detail.ChargeWarmth, R.string.charge_temperature, Icons.Rounded.Thermostat, 0xFFFF3B30, enabled = s.chargingIsland),
        )
        Topic.LowBattery -> listOf(
            part(Detail.Low20, { stringResource(R.string.d_low, 20) }, Icons.Rounded.Battery2Bar, 0xFFFF9500), part(Detail.Low10, { stringResource(R.string.d_low, 10) }, Icons.Rounded.Battery1Bar, 0xFFFF3B30),
        )
        Topic.Ringer -> listOf(
            part(Detail.RingSilent, R.string.silent, Icons.Rounded.NotificationsOff, 0xFFFF3B30), part(Detail.RingVibrate, R.string.vibration, Icons.Rounded.Vibration, 0xFFFF9500), part(Detail.RingLoud, R.string.ringing, Icons.Rounded.NotificationsActive, 0xFF34C759),
        )
        Topic.Bluetooth -> listOf(
            part(Detail.SoundHeadphones, R.string.headphones, Icons.Rounded.Headphones, 0xFF0A84FF), part(Detail.SoundSpeaker, R.string.d_speaker, Icons.Rounded.Speaker, 0xFFFF9500),
            part(Detail.SoundCar, R.string.d_car, Icons.Rounded.DirectionsCar, 0xFF34C759), part(Detail.SoundWatch, R.string.d_watch, Icons.Rounded.Watch, 0xFF5856D6),
        )
        Topic.Internet -> listOf(part(Detail.NetLost, R.string.d_net_lost, Icons.Rounded.WifiOff, 0xFFFF3B30), part(Detail.NetBack, R.string.d_net_back, Icons.Rounded.Wifi, 0xFF0A84FF))
        Topic.Payment -> listOf(part(Detail.PayAmount, R.string.d_pay_amount, Icons.Rounded.Payments, 0xFF34C759, R.string.d_pay_amount_text))
        Topic.Unlock -> listOf(
            { UnlockLookRow(s, ::set, on) },
            { SwitchRow(stringResource(R.string.face_scan), s.faceScan, { v -> set { it.copy(faceScan = v) } }, stringResource(R.string.face_scan_text), Icons.Rounded.Face, Color(0xFF34C759), enabled = on) },
        )
        Topic.Messages -> listOf(
            { AppsButtonRow(s) }, part(Detail.NotePicture, R.string.d_note_picture, Icons.Rounded.AccountCircle, 0xFF0A84FF), part(Detail.NoteText, R.string.d_note_text, Icons.Rounded.Notes, 0xFF5856D6, R.string.d_note_text_text),
            part(Detail.NoteButtons, R.string.d_note_buttons, Icons.Rounded.SmartButton, 0xFF34C759, enabled = on && s.big(topic)), part(Detail.NoteLocked, R.string.d_note_locked, Icons.Rounded.ScreenLockPortrait, 0xFF636366),
            {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    ActionRowHeader(stringResource(R.string.song_popup_time), Icons.Rounded.HourglassBottom, Color(0xFFFF9500))
                    ConnectedChoice(
                        listOf(3, 5, 8).map { it to stringResource(R.string.seconds_short, it) } + (0 to stringResource(R.string.d_note_swipe)), s.noteSeconds, { v -> set { it.copy(noteSeconds = v) } }, Modifier.padding(top = 12.dp),
                    )
                    Text(stringResource(R.string.d_note_swipe_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                }
            },
        )
        else -> emptyList()
    }
}

/** What the preview of a page plays. Parts that are turned off are left out. */
private fun topicScenes(topic: Topic, s: IslandSettings): List<Pair<IslandScene, Long>> {
    fun button(role: ActionRole) = IslandAction("", role) {}
    var id = 50L
    val show = mutableListOf<Pair<IslandScene, Long>>(IslandScene.Idle to 700L)
    fun large(a: LiveActivity, ms: Long = 3_200) { if (a.wantedIn(s)) show += IslandScene.Expanded(a) to ms }
    fun small(a: LiveActivity, ms: Long = 1_600) { if (a.wantedIn(s)) show += IslandScene.Compact(a, emptyList()) to ms }
    fun alert(a: IslandAlert, wanted: Boolean = true, ms: Long = 3_400) { if (wanted) { show += IslandScene.Alert(AlertEntry(a, id++)) to ms; show += IslandScene.Idle to 800L } }
    when (topic) {
        Topic.Gemini -> show += IslandScene.Gemini(listening = true) to 4_200L
        Topic.Music -> Demo.media(0).let { small(it, 1_900); large(it, 3_800); small(it, 1_200) }
        Topic.Clock -> {
            val timer = Demo.timer(4, actions = listOf(button(ActionRole.Pause), button(ActionRole.Stop)))
            small(timer); large(timer)
            large(AlarmActivity("demo:alarm", null, Texts.get(R.string.alarm), Texts.clock(7, 0), listOf(button(ActionRole.Snooze), button(ActionRole.Stop)), null))
        }
        Topic.Calls -> {
            val rings = Demo.call(true, listOf(IslandAction(Texts.get(R.string.decline), ActionRole.Decline) {}, IslandAction(Texts.get(R.string.answer), ActionRole.Answer) {}))
            val runs = Demo.call(false, listOf(button(ActionRole.Mute), button(ActionRole.Speaker), button(ActionRole.HangUp)))
            if (s.on(Detail.CallOpens)) large(rings, 3_600) else small(rings, 2_400)
            large(runs); small(runs)
        }
        Topic.Navigation -> { large(Demo.navigation()); large(Demo.transit(3)); large(Demo.ride()); large(Demo.walk(60), 2_600) }
        Topic.Live -> LiveUpdateActivity("demo:live", null, Texts.get(R.string.demo_file), "", null, Demo.art(1).first, null, 0.62f, false, null, false, emptyList(), null, IslandColors.Sky).let { small(it); large(it) }
        Topic.Flashlight -> FlashlightActivity(30, 45, {}, {}).let { if (s.on(Detail.TorchOpens)) large(it, 3_600); small(it, 2_000) }
        Topic.Charging -> {
            alert(ChargingAlert(82), s.on(Detail.ChargeCable)); alert(ChargingAlert(64, wireless = true), s.on(Detail.ChargeWireless))
            if (s.chargingIsland) Demo.charging().let { small(it); large(it, 3_600) }
        }
        Topic.LowBattery -> { alert(ChargingAlert(20, low = true), s.on(Detail.Low20)); alert(ChargingAlert(10, low = true), s.on(Detail.Low10)) }
        Topic.Ringer -> { alert(RingerAlert(AudioManager.RINGER_MODE_SILENT), s.on(Detail.RingSilent)); alert(RingerAlert(AudioManager.RINGER_MODE_VIBRATE), s.on(Detail.RingVibrate)); alert(RingerAlert(AudioManager.RINGER_MODE_NORMAL), s.on(Detail.RingLoud)) }
        Topic.Bluetooth -> {
            alert(BluetoothAlert("p", Texts.get(R.string.headphones), BtDeviceType.Headphones, 76), s.on(Detail.SoundHeadphones)); alert(BluetoothAlert("p", Texts.get(R.string.d_speaker), BtDeviceType.Speaker, null), s.on(Detail.SoundSpeaker))
        }
        Topic.Internet -> { alert(NetworkAlert(online = false), s.on(Detail.NetLost)); alert(NetworkAlert(online = true), s.on(Detail.NetBack)) }
        Topic.Payment -> alert(PaymentAlert(Texts.get(R.string.demo_amount), Texts.get(R.string.demo_shop)))
        Topic.Unlock -> alert(UnlockAlert(), ms = 1_900)
        Topic.Messages -> alert(Demo.message(), ms = 4_400)
        else -> Unit
    }
    return show
}
