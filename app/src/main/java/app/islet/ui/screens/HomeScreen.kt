package app.islet.ui.screens

import app.islet.BuildConfig
import app.islet.ui.Updates
import app.islet.ui.components.ActionRow
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.EventRepeat
import app.islet.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.islet.core.IslandMetrics
import app.islet.data.SettingsStore
import app.islet.demo.Demo
import app.islet.overlay.IslandMotion
import app.islet.ui.Setup
import app.islet.ui.AutoUpdateRow
import app.islet.ui.RoomRow
import app.islet.ui.SetupStatus
import app.islet.update.Look
import app.islet.update.UpdateCenter
import app.islet.ui.components.LargeTitle
import app.islet.ui.components.PhonePreview
import app.islet.ui.components.SectionFooter
import app.islet.ui.components.SectionLabel
import app.islet.ui.components.SettingsGroup
import app.islet.ui.components.SwitchRow
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    status: SetupStatus,
    overlayRunning: Boolean,
    metrics: IslandMetrics,
    motion: IslandMotion,
    contentPadding: PaddingValues,
    onRequestBluetooth: () -> Unit,
) {
    val context = LocalContext.current
    val settings by SettingsStore.state.collectAsState()
    val scenes = remember { Demo.previewScenes() }
    var index by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(scenes[index % scenes.size].second)
            index = (index + 1) % scenes.size
        }
    }

    val now = remember { System.currentTimeMillis() }
    LaunchedEffect(Unit) { SettingsStore.update { Updates.started(it, BuildConfig.VERSION_CODE, now) } }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item { LargeTitle(stringResource(R.string.app_name), stringResource(R.string.home_subtitle)) }
        item { PhonePreview(scenes[index % scenes.size].first, metrics, motion) }

        if (!status.ready) {
            item { SectionLabel(stringResource(R.string.setup)) }
            item {
                SettingsGroup {
                    row {
                        SetupRow(1, Icons.Rounded.Accessibility, Color(0xFF007AFF), stringResource(R.string.setup_accessibility),
                            stringResource(R.string.setup_accessibility_text),
                            status.accessibility, stringResource(R.string.action_enable)) { Setup.openAccessibility(context) }
                    }
                    row {
                        SetupRow(2, Icons.Rounded.Notifications, Color(0xFFFF3B30), stringResource(R.string.setup_notifications),
                            stringResource(R.string.setup_notifications_text),
                            status.listener, stringResource(R.string.action_allow)) { Setup.openNotificationAccess(context) }
                    }
                    row {
                        SetupRow(3, Icons.Rounded.Bluetooth, Color(0xFF0A84FF), stringResource(R.string.setup_bluetooth),
                            stringResource(R.string.setup_bluetooth_text),
                            status.bluetooth, stringResource(R.string.action_allow), onRequestBluetooth)
                    }
                    row {
                        SetupRow(4, Icons.Rounded.BatterySaver, Color(0xFF34C759), stringResource(R.string.setup_battery),
                            stringResource(R.string.setup_battery_text),
                            status.battery, stringResource(R.string.action_exempt)) { Setup.requestBatteryExemption(context) }
                    }
                }
            }
            item { RestrictedSettingsHint { Setup.openAppInfo(context) } }
        } else {
            item { Spacer(Modifier.height(16.dp)) }
            if (Updates.due(settings, now)) item { UpdateCard({ Updates.open(context) }, { Updates.looked() }) }
            item { StatusCard(overlayRunning, settings.enabled) }
            item { Spacer(Modifier.height(2.dp)) }
            item {
                SettingsGroup {
                    row {
                        SwitchRow(stringResource(R.string.show_island), settings.enabled, { v -> SettingsStore.update { it.copy(enabled = v) } },
                            subtitle = stringResource(R.string.show_island_text))
                    }
                    row { RoomRow() }
                    if (!status.bluetooth || !status.battery) {
                        row {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
                                if (!status.bluetooth) TextButton(onClick = onRequestBluetooth) { Text(stringResource(R.string.allow_bluetooth)) }
                                if (!status.battery) TextButton(onClick = { Setup.requestBatteryExemption(context) }) { Text(stringResource(R.string.exempt_battery)) }
                            }
                        }
                    }
                }
            }
        }

        item { SectionLabel(stringResource(R.string.try_it)) }
        item { DemoButtons(enabled = overlayRunning && settings.enabled) }
        item {
            SectionFooter(
                if (overlayRunning && !settings.enabled) stringResource(R.string.status_off_text)
                else if (overlayRunning) stringResource(R.string.try_it_on)
                else stringResource(R.string.try_it_off)
            )
        }

        item { SectionLabel(stringResource(R.string.gestures)) }
        item {
            SettingsGroup {
                row { GestureRow(stringResource(R.string.gesture_tap), stringResource(R.string.gesture_tap_text)) }
                row { GestureRow(stringResource(R.string.gesture_hold), stringResource(R.string.gesture_hold_text)) }
                row { GestureRow(stringResource(R.string.gesture_hold_idle), stringResource(R.string.gesture_hold_idle_text)) }
                row { GestureRow(stringResource(R.string.gesture_drag), stringResource(R.string.gesture_drag_text)) }
                row { GestureRow(stringResource(R.string.gesture_side), stringResource(R.string.gesture_side_text)) }
                row { GestureRow(stringResource(R.string.gesture_up), stringResource(R.string.gesture_up_text)) }
                row { GestureRow(stringResource(R.string.gesture_down), stringResource(R.string.gesture_down_text)) }
            }
        }

        item { SectionLabel(stringResource(R.string.about)) }
        item {
            SettingsGroup {
                row {
                    val look by UpdateCenter.look.collectAsState()
                    val text = if (!settings.autoUpdate) R.string.update_text else when (look) {
                        Look.None -> R.string.update_text_auto
                        Look.Looking -> R.string.update_looking
                        Look.Newest -> R.string.update_newest
                        Look.Unreachable -> R.string.update_unreachable
                    }
                    ActionRow(stringResource(R.string.update_title), stringResource(text), Icons.Rounded.Update, Color(0xFF34C759)) {
                        FilledTonalButton(onClick = { if (settings.autoUpdate) UpdateCenter.lookNow() else Updates.open(context) }, enabled = look != Look.Looking, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(if (settings.autoUpdate) R.string.update_look else R.string.update_open))
                        }
                    }
                }
                row { AutoUpdateRow() }
                if (!settings.autoUpdate) row {
                    SwitchRow(stringResource(R.string.update_remind), settings.updateReminder, { v -> SettingsStore.update { it.copy(updateReminder = v) } }, stringResource(R.string.update_remind_text), Icons.Rounded.EventRepeat, Color(0xFF5856D6))
                }
            }
        }
        item { SectionFooter(stringResource(R.string.version, BuildConfig.VERSION_NAME)) }
    }
}

@Composable
private fun SetupRow(
    step: Int,
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    done: Boolean,
    action: String,
    onClick: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("$step. $title", style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        if (done) {
            val scale by animateFloatAsState(1f, spring(0.5f, 400f), label = "done")
            Box(
                Modifier.size(30.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(CircleShape).background(MaterialTheme.colorScheme.tertiary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, stringResource(R.string.done), tint = Color.White, modifier = Modifier.size(18.dp))
            }
        } else {
            FilledTonalButton(onClick = onClick, shapes = ButtonDefaults.shapes()) { Text(action) }
        }
    }
}

@Composable
private fun RestrictedSettingsHint(onOpenAppInfo: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.restricted_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.restricted_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = onOpenAppInfo, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.open_app_info)) }
        }
    }
}

/** Every three weeks, until someone has looked or puts it off. */
@Composable
private fun UpdateCard(onLook: () -> Unit, onLater: () -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Update, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.update_card_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(stringResource(R.string.update_card_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
                TextButton(onClick = onLater, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.later)) }
                Button(onClick = onLook, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.update_look)) }
            }
        }
    }
}

@Composable
private fun StatusCard(running: Boolean, shown: Boolean) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            if (running) {
                Box(
                    Modifier.size(48.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(if (shown) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (shown) Icons.Rounded.Check else Icons.Rounded.Close, null, tint = Color.White)
                }
            } else {
                LoadingIndicator(Modifier.size(48.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(if (running && !shown) stringResource(R.string.status_off) else if (running) stringResource(R.string.status_active) else stringResource(R.string.status_starting), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (running && !shown) stringResource(R.string.status_off_text)
                    else if (running) stringResource(R.string.status_active_text)
                    else stringResource(R.string.status_starting_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DemoButtons(enabled: Boolean) {
    val context = LocalContext.current
    val items: List<Triple<String, ImageVector, () -> Unit>> = listOf(
        Triple(stringResource(R.string.demo_gemini), Icons.Rounded.AutoAwesome) { Demo.showGemini() },
        Triple(stringResource(R.string.demo_music), Icons.Rounded.MusicNote) { Demo.showMedia() },
        Triple(stringResource(R.string.timer), Icons.Rounded.Timer) { Demo.showTimer() },
        Triple(stringResource(R.string.stopwatch), Icons.Rounded.AvTimer) { Demo.showStopwatch() },
        Triple(stringResource(R.string.demo_two), Icons.Rounded.Layers) { Demo.showTwo() },
        Triple(stringResource(R.string.call), Icons.Rounded.Call) { Demo.showIncomingCall() },
        Triple(stringResource(R.string.demo_drive), Icons.Rounded.DirectionsCar) { Demo.showNavigation() },
        Triple(stringResource(R.string.demo_walk), Icons.AutoMirrored.Rounded.DirectionsWalk) { Demo.showWalk() },
        Triple(stringResource(R.string.line_subway), Icons.Rounded.Train) { Demo.showTransit() },
        Triple(stringResource(R.string.demo_taxi), Icons.Rounded.LocalTaxi) { Demo.showRide() },
        Triple(stringResource(R.string.charging), Icons.Rounded.BatteryChargingFull) { Demo.showCharging(context, wireless = false) },
        Triple(stringResource(R.string.demo_wireless), Icons.Rounded.Bolt) { Demo.showCharging(context, wireless = true) },
        Triple(stringResource(R.string.battery_low), Icons.Rounded.BatteryAlert) { Demo.showLowBattery() },
        Triple(stringResource(R.string.payment), Icons.Rounded.CreditCard) { Demo.showPayment() },
        Triple(stringResource(R.string.airplane_mode), Icons.Rounded.AirplanemodeActive) { Demo.showAirplane() },
        Triple(stringResource(R.string.internet), Icons.Rounded.Wifi) { Demo.showNetwork() },
        Triple(stringResource(R.string.quick_share), Icons.Rounded.SwapVert) { Demo.showTransfer() },
        Triple(stringResource(R.string.hotspot), Icons.Rounded.WifiTethering) { Demo.showHotspot() },
        Triple(stringResource(R.string.demo_privacy), Icons.Rounded.Mic) { Demo.showPrivacy() },
        Triple(stringResource(R.string.silent), Icons.Rounded.NotificationsOff) { Demo.showSilent() },
        Triple(stringResource(R.string.dnd), Icons.Rounded.DarkMode) { Demo.showFocus() },
        Triple(stringResource(R.string.headphones), Icons.Rounded.Bluetooth) { Demo.showBluetooth() },
        Triple(stringResource(R.string.flashlight), Icons.Rounded.FlashlightOn) { Demo.showFlashlight() },
        Triple(stringResource(R.string.unlock), Icons.Rounded.LockOpen) { Demo.showUnlock() },
        Triple(stringResource(R.string.demo_notification), Icons.Rounded.Notifications) { Demo.showNotification() },
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items.forEach { (label, icon, action) ->
            FilledTonalButton(onClick = action, enabled = enabled, shapes = ButtonDefaults.shapes()) {
                Icon(icon, null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(label)
            }
        }
        AnimatedVisibility(enabled) {
            TextButton(onClick = { Demo.clear() }, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Rounded.Close, null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.demo_stop_all))
            }
        }
    }
}

@Composable
private fun GestureRow(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
