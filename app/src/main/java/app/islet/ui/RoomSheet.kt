package app.islet.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.islet.R
import app.islet.core.AppInfo
import app.islet.data.IslandSettings
import app.islet.data.SettingsStore
import app.islet.ui.components.ActionRow
import app.islet.ui.components.SectionFooter
import app.islet.ui.components.SectionLabel
import app.islet.ui.components.SettingsGroup
import app.islet.ui.components.SwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What the phone itself draws around the camera. Android lets no app turn it off, so Islet only knows the way
 * to the right page of the settings.
 */
object PhoneDisplays {
    /** Since Android 17: whether the status bar shows symbols of notifications. Not in the SDK as a constant. */
    private const val STATUS_BAR = "android.settings.STATUS_BAR_SETTINGS"

    private fun statusBar() = Intent(STATUS_BAR)

    private fun liveUpdates(packageName: String) = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)

    private fun exists(context: Context, intent: Intent) = runCatching { intent.resolveActivity(context.packageManager) != null }.getOrDefault(false)

    fun hasStatusBarPage(context: Context) = exists(context, statusBar())

    /** The apps whose live updates stand next to the time and are in the island as well. */
    fun liveApps(context: Context): List<InstalledApp> {
        if (Build.VERSION.SDK_INT < 36) return emptyList()
        val phone = runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()
        return listOfNotNull(phone, "com.google.android.deskclock", "com.google.android.apps.maps").distinct()
            .filter { p -> runCatching { context.packageManager.getApplicationInfo(p, 0).enabled }.getOrDefault(false) && exists(context, liveUpdates(p)) }
            .map { InstalledApp(it, AppInfo.label(context, it)) }
    }

    // Without a task of its own, so that "back" leads to Islet again.
    fun openStatusBar(context: Context) = runCatching { context.startActivity(statusBar()) }
    fun openLiveUpdates(context: Context, packageName: String) = runCatching { context.startActivity(liveUpdates(packageName)) }
}

/** Opens the page about everything the phone shows around the camera. */
@Composable
internal fun RoomRow() {
    var open by rememberSaveable { mutableStateOf(false) }
    ActionRow(stringResource(R.string.room), stringResource(R.string.room_text), Icons.Rounded.FilterCenterFocus, Color(0xFFFF9500)) { OpenButton { open = true } }
    if (open) RoomSheet { open = false }
}

@Composable
private fun OpenButton(onClick: () -> Unit) = FilledTonalButton(onClick = onClick, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.update_open)) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
        val context = LocalContext.current
        val s by SettingsStore.state.collectAsState()
        val symbols = remember { PhoneDisplays.hasStatusBarPage(context) }
        val live by produceState(emptyList<InstalledApp>()) { value = withContext(Dispatchers.IO) { PhoneDisplays.liveApps(context) } }
        RoomContent(s, symbols, live)
    }
}

@Composable
fun RoomContent(s: IslandSettings, symbols: Boolean, live: List<InstalledApp>) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding()) {
        FadingColumn(Modifier.weight(1f, fill = false)) {
            SheetTitle(stringResource(R.string.room), stringResource(R.string.room_intro))
            if (symbols) SettingsGroup {
                row { ActionRow(stringResource(R.string.room_symbols), stringResource(R.string.room_symbols_text), Icons.Rounded.Notifications, Color(0xFFFF3B30)) { OpenButton { PhoneDisplays.openStatusBar(context) } } }
            }
            if (live.isNotEmpty()) {
                SectionLabel(stringResource(R.string.room_live))
                SettingsGroup { live.forEach { app -> row { LiveAppRow(app) { PhoneDisplays.openLiveUpdates(context, app.packageName) } } } }
                SectionFooter(stringResource(R.string.room_live_footer))
            }
            SectionLabel(stringResource(R.string.room_face))
            SettingsGroup {
                row { SwitchRow(stringResource(R.string.face_scan), s.faceScan && s.unlock, { v -> SettingsStore.update { it.copy(faceScan = v) } }, stringResource(R.string.face_scan_text), Icons.Rounded.Face, Color(0xFF34C759), enabled = s.unlock) }
                row { SwitchRow(stringResource(R.string.rest_locked), s.restLocked && s.showIdle && s.showOnLockscreen, { v -> SettingsStore.update { it.copy(restLocked = v) } }, stringResource(R.string.rest_locked_text), Icons.Rounded.RadioButtonUnchecked, Color(0xFF1C1C1E), enabled = s.showIdle && s.showOnLockscreen) }
            }
            SectionFooter(stringResource(R.string.room_face_footer))
            Spacer(Modifier.height(20.dp))
            SettingsGroup { row { ActionRow(stringResource(R.string.calls), stringResource(R.string.room_calls), Icons.Rounded.Call, Color(0xFF34C759)) } }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LiveAppRow(app: InstalledApp, onOpen: () -> Unit) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.packageName) { value = withContext(Dispatchers.IO) { AppInfo.icon(context, app.packageName) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) { icon?.let { Image(it, null, Modifier.fillMaxSize()) } }
        Spacer(Modifier.width(14.dp))
        Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        OpenButton(onOpen)
    }
}
