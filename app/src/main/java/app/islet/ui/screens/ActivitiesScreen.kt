package app.islet.ui.screens

import app.islet.ui.components.FullEffects
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.HourglassBottom
import app.islet.R
import androidx.compose.ui.res.stringResource
import app.islet.data.UnlockLook
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Mic
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import app.islet.service.Diagnostics
import app.islet.ui.components.ActionRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.islet.data.IslandSettings
import app.islet.data.SettingsStore
import app.islet.data.TapAction
import app.islet.ui.components.ConnectedChoice
import app.islet.ui.components.IconBadge
import app.islet.ui.components.LargeTitle
import app.islet.ui.components.SectionFooter
import app.islet.ui.components.SectionLabel
import app.islet.ui.components.SettingsGroup
import app.islet.ui.components.SwitchRow

@Composable
fun ActivitiesScreen(contentPadding: PaddingValues, locationAllowed: Boolean = false, onRequestLocation: () -> Unit = {}) {
    val s by SettingsStore.state.collectAsState()
    fun set(block: (IslandSettings) -> IslandSettings) = SettingsStore.update(block)
    var report by remember { mutableStateOf<String?>(null) }
    report?.let { text -> DiagnosticsDialog(text) { report = null } }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item { LargeTitle(stringResource(R.string.tab_activities), stringResource(R.string.activities_subtitle)) }

        item { SectionLabel(stringResource(R.string.live_activities)) }
        item {
            SettingsGroup {
                row { SwitchRow(stringResource(R.string.gemini_glow), s.gemini, { v -> set { it.copy(gemini = v) } }, stringResource(R.string.gemini_glow_text), Icons.Rounded.AutoAwesome, Color(0xFF4B63FF)) }
                row { SwitchRow(stringResource(R.string.music_podcasts), s.media, { v -> set { it.copy(media = v) } }, stringResource(R.string.music_podcasts_text), Icons.Rounded.MusicNote, Color(0xFFFF2D55)) }
                row { SongPopupRow(s, ::set, enabled = s.media) }
                row { SwitchRow(stringResource(R.string.clock_activities), s.timers, { v -> set { it.copy(timers = v) } }, stringResource(R.string.clock_activities_text), Icons.Rounded.Timer, Color(0xFFFF9500)) }
                row { SwitchRow(stringResource(R.string.calls), s.calls, { v -> set { it.copy(calls = v) } }, stringResource(R.string.calls_text), Icons.Rounded.Call, Color(0xFF34C759)) }
                row { SwitchRow(stringResource(R.string.navigation), s.navigation, { v -> set { it.copy(navigation = v) } }, stringResource(R.string.navigation_text), Icons.Rounded.Navigation, Color(0xFF0A84FF)) }
                row {
                    SwitchRow(
                        stringResource(R.string.nav_speed), s.speed && locationAllowed,
                        { v -> if (v && !locationAllowed) onRequestLocation() else set { it.copy(speed = v) } },
                        stringResource(R.string.nav_speed_text), Icons.Rounded.Speed, Color(0xFF34C759), enabled = s.navigation,
                    )
                }
                row { SwitchRow(stringResource(R.string.nav_popup), s.navigationPopup, { v -> set { it.copy(navigationPopup = v) } }, stringResource(R.string.nav_popup_text), Icons.Rounded.DirectionsCar, Color(0xFF5AC8FA), enabled = s.navigation) }
                row { SwitchRow(stringResource(R.string.live_updates), s.liveUpdates, { v -> set { it.copy(liveUpdates = v) } }, stringResource(R.string.live_updates_text), Icons.Rounded.Update, Color(0xFF5856D6)) }
                row { SwitchRow(stringResource(R.string.quick_share), s.transfers, { v -> set { it.copy(transfers = v) } }, stringResource(R.string.quick_share_text), Icons.Rounded.SwapVert, Color(0xFF3D9BFF)) }
                row { SwitchRow(stringResource(R.string.hotspot), s.hotspot, { v -> set { it.copy(hotspot = v) } }, stringResource(R.string.hotspot_text), Icons.Rounded.WifiTethering, Color(0xFF2FB98D)) }
                row { ChargingIslandRow(s, ::set) }
                row { SwitchRow(stringResource(R.string.flashlight), s.flashlight, { v -> set { it.copy(flashlight = v) } }, stringResource(R.string.flashlight_text), Icons.Rounded.FlashlightOn, Color(0xFF8E8E93)) }
                row { SwitchRow(stringResource(R.string.screen_recording), s.screenRecording, { v -> set { it.copy(screenRecording = v) } }, stringResource(R.string.screen_recording_text), Icons.Rounded.FiberManualRecord, Color(0xFFFF3B30)) }
            }
        }

        item { SectionLabel(stringResource(R.string.short_alerts)) }
        item {
            SettingsGroup {
                row { SwitchRow(stringResource(R.string.charging), s.charging, { v -> set { it.copy(charging = v) } }, stringResource(R.string.charging_text), Icons.Rounded.BatteryChargingFull, Color(0xFF34C759)) }
                row { SwitchRow(stringResource(R.string.battery_low), s.lowBattery, { v -> set { it.copy(lowBattery = v) } }, stringResource(R.string.battery_low_text), Icons.Rounded.BatteryAlert, Color(0xFFFF3B30)) }
                row { SwitchRow(stringResource(R.string.ringer), s.ringer, { v -> set { it.copy(ringer = v) } }, stringResource(R.string.ringer_text), Icons.Rounded.NotificationsOff, Color(0xFFFF3B30)) }
                row { SwitchRow(stringResource(R.string.dnd), s.focus, { v -> set { it.copy(focus = v) } }, null, Icons.Rounded.DarkMode, Color(0xFF5856D6)) }
                row { SwitchRow(stringResource(R.string.bluetooth_audio), s.bluetooth, { v -> set { it.copy(bluetooth = v) } }, stringResource(R.string.bluetooth_audio_text), Icons.Rounded.Bluetooth, Color(0xFF0A84FF)) }
                row { SwitchRow(stringResource(R.string.airplane_mode), s.airplane, { v -> set { it.copy(airplane = v) } }, null, Icons.Rounded.AirplanemodeActive, Color(0xFFFF9500)) }
                row { SwitchRow(stringResource(R.string.internet), s.network, { v -> set { it.copy(network = v) } }, stringResource(R.string.internet_text), Icons.Rounded.Wifi, Color(0xFF0A84FF)) }
                row { SwitchRow(stringResource(R.string.payment), s.payments, { v -> set { it.copy(payments = v) } }, stringResource(R.string.payment_text), Icons.Rounded.CreditCard, Color(0xFF5C5CE6)) }
                row { SwitchRow(stringResource(R.string.unlock), s.unlock, { v -> set { it.copy(unlock = v) } }, stringResource(R.string.unlock_text), Icons.Rounded.LockOpen, Color(0xFF636366)) }
                if (s.unlock) row {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        ActionRowHeader(stringResource(R.string.unlock_look), Icons.Rounded.LockOpen, Color(0xFF4CC97A))
                        ConnectedChoice(
                            options = listOf(UnlockLook.Hologram to stringResource(R.string.unlock_hologram), UnlockLook.Rings to stringResource(R.string.unlock_rings)),
                            selected = if (FullEffects) s.unlockLook else UnlockLook.Rings,
                            onSelect = { v -> if (FullEffects) set { it.copy(unlockLook = v) } },
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        if (!FullEffects) Text(stringResource(R.string.unlock_look_flat), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                    }
                }
                row {
                    SwitchRow(
                        stringResource(R.string.face_scan), s.faceScan, { v -> set { it.copy(faceScan = v) } },
                        stringResource(R.string.face_scan_text), Icons.Rounded.Face, Color(0xFF34C759),
                        enabled = s.unlock,
                    )
                }
                row { SwitchRow(stringResource(R.string.notifications), s.notifications, { v -> set { it.copy(notifications = v) } }, stringResource(R.string.notifications_text), Icons.Rounded.Notifications, Color(0xFFFF3B30)) }
            }
        }
        item { SectionFooter(stringResource(R.string.notifications_footer)) }

        item { SectionLabel(stringResource(R.string.behavior)) }
        item {
            SettingsGroup {
                row {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        ActionRowHeader(stringResource(R.string.tap_on_island), Icons.Rounded.TouchApp, Color(0xFF007AFF))
                        ConnectedChoice(
                            options = listOf(TapAction.OpenApp to stringResource(R.string.tap_open_app), TapAction.Expand to stringResource(R.string.tap_expand)),
                            selected = s.tapAction,
                            onSelect = { v -> set { it.copy(tapAction = v) } },
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                row { OpenTimeRow(s, ::set) }
                row {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        ActionRowHeader(stringResource(R.string.hide_paused), Icons.Rounded.PauseCircle, Color(0xFFFF2D55))
                        ConnectedChoice(
                            options = listOf(10 to stringResource(R.string.seconds_short, 10), 30 to stringResource(R.string.seconds_short, 30), 120 to stringResource(R.string.minutes_short, 2), 0 to stringResource(R.string.never)),
                            selected = s.pausedMediaTimeout,
                            onSelect = { v -> set { it.copy(pausedMediaTimeout = v) } },
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
                row { SwitchRow(stringResource(R.string.privacy_dots), s.privacyDots, { v -> set { it.copy(privacyDots = v) } }, stringResource(R.string.privacy_dots_text), Icons.Rounded.Mic, Color(0xFFFF9F0A)) }
                row { SwitchRow(stringResource(R.string.hold_gemini), s.holdForGemini, { v -> set { it.copy(holdForGemini = v) } }, stringResource(R.string.hold_gemini_text), Icons.Rounded.AutoAwesome, Color(0xFF7B5CFF)) }
                row { SwitchRow(stringResource(R.string.show_idle), s.showIdle, { v -> set { it.copy(showIdle = v) } }, stringResource(R.string.show_idle_text), Icons.Rounded.RadioButtonUnchecked, Color(0xFF1C1C1E)) }
                row { SwitchRow(stringResource(R.string.on_lockscreen), s.showOnLockscreen, { v -> set { it.copy(showOnLockscreen = v) } }, null, Icons.Rounded.ScreenLockPortrait, Color(0xFF636366)) }
                row { SwitchRow(stringResource(R.string.hide_landscape), s.hideInLandscape, { v -> set { it.copy(hideInLandscape = v) } }, null, Icons.Rounded.ScreenRotation, Color(0xFFFF9500)) }
                row { SwitchRow(stringResource(R.string.hide_fullscreen), s.hideInFullscreen, { v -> set { it.copy(hideInFullscreen = v) } }, stringResource(R.string.hide_fullscreen_text), Icons.Rounded.Fullscreen, Color(0xFF34C759)) }
            }
        }

        item { SectionLabel(stringResource(R.string.troubleshooting)) }
        item {
            SettingsGroup {
                row {
                    ActionRow(
                        title = stringResource(R.string.analyze_clock),
                        subtitle = stringResource(R.string.analyze_clock_text),
                        icon = Icons.Rounded.BugReport,
                        iconColor = Color(0xFF8E8E93),
                    ) {
                        FilledTonalButton(onClick = { report = Diagnostics.clockReport() }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.analyze))
                        }
                    }
                }
                row {
                    ActionRow(
                        title = stringResource(R.string.analyze_navigation),
                        subtitle = stringResource(R.string.analyze_navigation_text),
                        icon = Icons.Rounded.BugReport,
                        iconColor = Color(0xFF8E8E93),
                    ) {
                        FilledTonalButton(onClick = { report = Diagnostics.navigationReport() }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.analyze)) }
                    }
                }
                row {
                    ActionRow(
                        title = stringResource(R.string.analyze_gemini),
                        subtitle = stringResource(R.string.analyze_gemini_text),
                        icon = Icons.Rounded.BugReport,
                        iconColor = Color(0xFF8E8E93),
                    ) {
                        FilledTonalButton(onClick = { report = Diagnostics.geminiReport() }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.analyze))
                        }
                    }
                }
            }
        }
        item { SectionFooter(stringResource(R.string.analyze_footer)) }
    }
}

/** Switch, and below it how long the player stays open. Also part of the "What's new" page. */
@Composable
internal fun SongPopupRow(s: IslandSettings, set: ((IslandSettings) -> IslandSettings) -> Unit, enabled: Boolean = true) {
    Column {
        SwitchRow(stringResource(R.string.song_popup), s.songPopup, { v -> set { it.copy(songPopup = v) } }, stringResource(R.string.song_popup_text), Icons.AutoMirrored.Rounded.QueueMusic, Color(0xFFFF2D55), enabled = enabled)
        AnimatedVisibility(s.songPopup && enabled) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                Text(stringResource(R.string.song_popup_time), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ConnectedChoice(
                    options = listOf(3, 4, 6, 10).map { it to stringResource(R.string.seconds_short, it) },
                    selected = s.songSeconds,
                    onSelect = { v -> set { it.copy(songSeconds = v) } },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
internal fun ChargingIslandRow(s: IslandSettings, set: ((IslandSettings) -> IslandSettings) -> Unit) =
    SwitchRow(stringResource(R.string.charging_island), s.chargingIsland, { v -> set { it.copy(chargingIsland = v) } }, stringResource(R.string.charging_island_text), Icons.Rounded.BatteryChargingFull, Color(0xFF34C759))

@Composable
internal fun OpenTimeRow(s: IslandSettings, set: ((IslandSettings) -> IslandSettings) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        ActionRowHeader(stringResource(R.string.open_time), Icons.Rounded.HourglassBottom, Color(0xFF5856D6))
        ConnectedChoice(
            options = listOf(5, 9, 15).map { it to stringResource(R.string.seconds_short, it) } + (0 to stringResource(R.string.never)),
            selected = s.openSeconds,
            onSelect = { v -> set { it.copy(openSeconds = v) } },
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun DiagnosticsDialog(text: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipName = stringResource(R.string.report_clip)
    val shareName = stringResource(R.string.report_share)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report)) },
        text = {
            SelectionContainer {
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp),
                    modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText(clipName, text))
            }) { Text(stringResource(R.string.copy)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(send, shareName))
                }) { Text(stringResource(R.string.share)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        },
    )
}

@Composable
private fun ActionRowHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        IconBadge(icon, color)
        androidx.compose.foundation.layout.Spacer(Modifier.padding(start = 14.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}
