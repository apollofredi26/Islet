package app.islet.ui

import app.islet.ui.components.ActionRow
import androidx.compose.material.icons.rounded.Update
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import app.islet.ui.components.SectionLabel
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.islet.BuildConfig
import app.islet.R
import app.islet.core.IslandMetrics
import app.islet.core.IslandScene
import app.islet.data.SettingsStore
import app.islet.demo.Demo
import app.islet.overlay.IslandMotion
import app.islet.ui.components.PhonePreview
import app.islet.ui.components.SettingsGroup
import app.islet.ui.screens.ChargingIslandRow
import app.islet.ui.screens.OpenTimeRow
import app.islet.ui.screens.SongPopupRow
import app.islet.ui.theme.TitleStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object WhatsNew {
    /** Goes up by one whenever there is a new page. The number that was read last is kept in the settings. */
    const val PAGE = 1
}

/** Comes up once after an update, as soon as the setup is done. */
@Composable
fun WhatsNewSheet(metrics: IslandMetrics, motion: IslandMotion) {
    val settings by SettingsStore.state.collectAsState()
    if (settings.newsSeen >= WhatsNew.PAGE) return
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun seen() = SettingsStore.update { it.copy(newsSeen = WhatsNew.PAGE) }
    ModalBottomSheet(onDismissRequest = ::seen, sheetState = sheet, containerColor = MaterialTheme.colorScheme.background) {
        WhatsNewContent(metrics, motion) { scope.launch { sheet.hide() }.invokeOnCompletion { seen() } }
    }
}

@Composable
fun WhatsNewContent(metrics: IslandMetrics, motion: IslandMotion, onDone: () -> Unit) {
    val s by SettingsStore.state.collectAsState()
    val scenes = remember { scenes() }
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(scenes[index].second)
            index = (index + 1) % scenes.size
        }
    }
    // The button stays in reach, however long the page gets.
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding()) {
        val scroll = rememberScrollState()
        val background = MaterialTheme.colorScheme.background
        Column(
            Modifier.weight(1f, fill = false)
                // Fades out at the bottom for as long as there is more to read.
                .drawWithContent {
                    drawContent()
                    val rest = (scroll.maxValue - scroll.value).coerceAtLeast(0) / 48.dp.toPx()
                    if (rest > 0f) drawRect(Brush.verticalGradient(listOf(background.copy(alpha = 0f), background), size.height - 48.dp.toPx(), size.height), alpha = rest.coerceAtMost(1f))
                }
                .verticalScroll(scroll)
        ) {
            Text(stringResource(R.string.news_title, BuildConfig.VERSION_NAME), style = TitleStyle.copy(fontSize = TitleStyle.fontSize * 0.78f, lineHeight = TitleStyle.lineHeight * 0.80f), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 4.dp))
            Text(stringResource(R.string.news_intro), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 14.dp))
            PhonePreview(scenes[index].first, metrics, motion, virtualHeight = 262.dp)
            Spacer(Modifier.height(14.dp))
            SettingsGroup {
                row { SongPopupRow(s, SettingsStore::update) }
                row { ChargingIslandRow(s, SettingsStore::update) }
                row { OpenTimeRow(s, SettingsStore::update) }
                row { ActionRow(stringResource(R.string.update_title), stringResource(R.string.news_updates_text), Icons.Rounded.Update, Color(0xFF007AFF)) }
            }
            Text(stringResource(R.string.news_footer), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp))
            SectionLabel(stringResource(R.string.news_fixed))
            SettingsGroup {
                row {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (fix in Fixes) Row {
                            Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(top = 1.dp).size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(fix), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        Button(onClick = onDone, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(54.dp)) { Text(stringResource(R.string.news_done)) }
        Spacer(Modifier.height(12.dp))
    }
}

private val Fixes = listOf(R.string.fix_skip, R.string.fix_messages, R.string.fix_songs, R.string.fix_alerts, R.string.fix_font, R.string.fix_time, R.string.fix_status, R.string.fix_rtl)

/** What the page is about, played in the preview: the battery in small and large, then a new song. */
private fun scenes(): List<Pair<IslandScene, Long>> {
    val battery = Demo.charging()
    val first = Demo.media(0)
    val next = Demo.media(1)
    return listOf(
        IslandScene.Compact(first, emptyList()) to 1_500L,
        IslandScene.Expanded(next) to 3_400L,
        IslandScene.Compact(next, emptyList()) to 1_500L,
        IslandScene.Idle to 700L,
        IslandScene.Compact(battery, emptyList()) to 1_900L,
        IslandScene.Expanded(battery) to 4_600L,
        IslandScene.Compact(battery, emptyList()) to 1_300L,
        IslandScene.Idle to 700L,
    )
}
