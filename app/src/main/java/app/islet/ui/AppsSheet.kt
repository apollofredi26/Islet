package app.islet.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.islet.R
import app.islet.core.AppInfo
import app.islet.data.IslandSettings
import app.islet.data.SettingsStore
import app.islet.ui.components.IsletSwitch
import app.islet.ui.components.SectionLabel
import app.islet.ui.components.groupShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator

data class InstalledApp(val packageName: String, val label: String)

object InstalledApps {
    /** Everything with a symbol on the home screen, plus what has already been in the island. */
    fun read(context: Context, seen: Collection<String>): List<InstalledApp> {
        val pm = context.packageManager
        val launchable = runCatching { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0) }.getOrDefault(emptyList())
            .mapNotNull { it.activityInfo?.packageName }
        // An app that was removed since then has no name any more.
        val known = seen.filter { p -> runCatching { pm.getApplicationInfo(p, 0) }.isSuccess }
        val order = Collator.getInstance()
        return (launchable + known).distinct().filter { it != context.packageName }
            .map { InstalledApp(it, AppInfo.label(context, it)) }
            .sortedWith { a, b -> order.compare(a.label, b.label) }
    }
}

/** Which apps may be in the island. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
        val context = LocalContext.current
        val s by SettingsStore.state.collectAsState()
        // The order must not jump while someone taps through the list.
        val seen = remember { s.seenApps + s.offApps.filter { it !in s.seenApps } }
        val apps by produceState<List<InstalledApp>?>(null) { value = withContext(Dispatchers.IO) { InstalledApps.read(context, seen) } }
        AppsContent(apps, seen, s)
    }
}

@Composable
fun AppsContent(apps: List<InstalledApp>?, seen: List<String>, s: IslandSettings) {
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(apps, query) { apps.orEmpty().filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) } }
    val (known, others) = remember(found, seen) { found.partition { it.packageName in seen } }
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.apps), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Text(stringResource(R.string.apps_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp))
        TextField(
            query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, shape = CircleShape,
            placeholder = { Text(stringResource(R.string.apps_search)) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = if (query.isEmpty()) null else { { IconButton({ query = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.close)) } } },
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        )
        AllAtOnce(found, s)
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            for ((title, list) in listOf(R.string.apps_seen to known, R.string.apps_all to others)) {
                if (list.isEmpty()) continue
                item(key = title) { SectionLabel(stringResource(title)) }
                itemsIndexed(list, key = { _, app -> app.packageName }) { i, app ->
                    Surface(shape = groupShape(i, list.size), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)) { AppRow(app, !s.isOff(app.packageName)) }
                }
            }
            if (apps != null && found.isEmpty()) item {
                Text(stringResource(R.string.apps_nothing), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 40.dp))
            }
        }
    }
}

/** For everything in the list, or for what the search has found. */
@Composable
private fun AllAtOnce(found: List<InstalledApp>, s: IslandSettings) {
    val names = remember(found) { found.map { it.packageName }.toSet() }
    val off = remember(names, s.offApps) { names.count { it in s.offApps } }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton({ SettingsStore.update { it.copy(offApps = it.offApps - names) } }, modifier = Modifier.weight(1f), enabled = off > 0, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.apps_all_on), maxLines = 1) }
        FilledTonalButton({ SettingsStore.update { it.copy(offApps = it.offApps + names) } }, modifier = Modifier.weight(1f), enabled = off < names.size, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.apps_all_off), maxLines = 1) }
    }
}

@Composable
private fun AppRow(app: InstalledApp, on: Boolean) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.packageName) { value = withContext(Dispatchers.IO) { AppInfo.icon(context, app.packageName) } }
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(on, role = Role.Switch) { v -> SettingsStore.update { it.copy(offApps = if (v) it.offApps - app.packageName else it.offApps + app.packageName) } }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) { icon?.let { Image(it, null, Modifier.fillMaxSize()) } }
        Spacer(Modifier.width(14.dp))
        Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        IsletSwitch(on)
    }
}
