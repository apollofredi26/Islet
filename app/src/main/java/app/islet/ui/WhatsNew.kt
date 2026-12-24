package app.islet.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.islet.BuildConfig
import app.islet.R
import app.islet.core.ActionRole
import app.islet.core.AirplaneAlert
import app.islet.core.AlertEntry
import app.islet.core.ChargingAlert
import app.islet.core.IslandAlert
import app.islet.core.Season
import app.islet.core.Texts
import app.islet.core.TransferDoneAlert
import app.islet.core.IslandAction
import app.islet.core.IslandMetrics
import app.islet.core.IslandScene
import app.islet.data.IslandSettings
import app.islet.data.SettingsStore
import app.islet.demo.Demo
import app.islet.overlay.IslandMotion
import app.islet.ui.components.ActionRow
import app.islet.ui.components.SectionLabel
import app.islet.ui.components.SettingsGroup
import app.islet.ui.components.SwitchRow
import app.islet.ui.screens.ChargingIslandRow
import app.islet.ui.screens.OpenTimeRow
import app.islet.ui.screens.SongPopupRow
import kotlinx.coroutines.launch

object WhatsNew {
    /** Goes up with every version. The number that was read last is kept in the settings. */
    const val PAGE = 4

    /** The version the page is about. A test makes sure that no version comes out without its page. */
    const val VERSION = "0.6.Christmas"

    /** The pages of 0.6 and 0.6.5. Who hasn't seen them yet gets their news too. */
    const val V06 = 1
    const val V065 = 2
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
        WhatsNewContent(metrics, motion, seen = settings.newsSeen) { scope.launch { sheet.hide() }.invokeOnCompletion { seen() } }
    }
}

/** [seen] = the page that was read last. Everything after it is on this one. */
@Composable
fun WhatsNewContent(metrics: IslandMetrics, motion: IslandMotion, seen: Int, onDone: () -> Unit) {
    val s by SettingsStore.state.collectAsState()
    val context = LocalContext.current
    val christmas = remember { Season.isChristmas() }
    val scenes = remember {
        (if (christmas) christmasScenes() else updateScenes(updateAlert(context, WhatsNew.VERSION))) +
            (if (seen < WhatsNew.V06) featureScenes() else emptyList()) + (if (seen < WhatsNew.V065) fixScenes() else emptyList())
    }
    // The button stays in reach, however long the page gets.
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding()) {
        FadingColumn(Modifier.weight(1f, fill = false)) {
            if (christmas) SheetTitle(stringResource(R.string.christmas_title), stringResource(R.string.christmas_intro, BuildConfig.VERSION_NAME))
            else SheetTitle(stringResource(R.string.news_title, BuildConfig.VERSION_NAME), stringResource(R.string.news_intro))
            PlayedPreview(scenes, metrics, motion)
            Spacer(Modifier.height(14.dp))
            if (christmas) {
                SettingsGroup {
                    row { ChristmasRow(s) }
                    row { ChristmasDecorRow(s) }
                }
                Spacer(Modifier.height(12.dp))
            }
            SettingsGroup {
                row { AutoUpdateRow() }
                row { ActionRow(stringResource(R.string.news_french), stringResource(R.string.news_french_text), Icons.Rounded.Translate, Color(0xFF5856D6)) }
                if (seen < WhatsNew.V06) {
                    row { SongPopupRow(s, SettingsStore::update) }
                    row { ChargingIslandRow(s, SettingsStore::update) }
                    row { OpenTimeRow(s, SettingsStore::update) }
                    row { ActionRow(stringResource(R.string.update_title), stringResource(R.string.news_updates_text), Icons.Rounded.Update, Color(0xFF34C759)) }
                }
            }
            Text(stringResource(R.string.news_footer), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp))
            val fixes = FixesNow + (if (seen < WhatsNew.V065) FixesIn065 else emptyList()) + (if (seen < WhatsNew.V06) FixesIn06 else emptyList())
            SectionLabel(stringResource(R.string.news_fixed))
            SettingsGroup { row { NoteList(fixes.map { stringResource(it) }, Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.tertiary) } }
            Spacer(Modifier.height(14.dp))
        }
        MainButton(stringResource(R.string.news_done), onClick = onDone)
        Spacer(Modifier.height(12.dp))
    }
}

private val FixesNow = listOf(R.string.fix_sleep, R.string.fix_double, R.string.fix_timer, R.string.fix_clocks, R.string.fix_stopwatch, R.string.fix_arrival, R.string.fix_online)
private val FixesIn065 = listOf(R.string.fix_gemini, R.string.fix_play, R.string.fix_hangup, R.string.fix_call_tap, R.string.fix_corner, R.string.fix_twelve, R.string.fix_call_over)
private val FixesIn06 = listOf(R.string.fix_skip, R.string.fix_messages, R.string.fix_songs, R.string.fix_alerts, R.string.fix_font, R.string.fix_time, R.string.fix_status, R.string.fix_rtl)

@Composable
fun ChristmasRow(s: IslandSettings) = SwitchRow(
    stringResource(R.string.christmas_objects), s.christmas, { v -> SettingsStore.update { it.copy(christmas = v) } },
    stringResource(R.string.christmas_objects_text), Icons.Rounded.CardGiftcard, Color(0xFFE0262E),
)

@Composable
fun ChristmasDecorRow(s: IslandSettings) = SwitchRow(
    stringResource(R.string.christmas_decor), s.christmasDecor, { v -> SettingsStore.update { it.copy(christmasDecor = v) } },
    stringResource(R.string.christmas_decor_text), Icons.Rounded.AcUnit, Color(0xFF32ADE6),
)

/** The sleigh, the snow globe, a present and the candle. */
private fun christmasScenes(): List<Pair<IslandScene, Long>> {
    fun alert(a: IslandAlert, id: Long) = IslandScene.Alert(AlertEntry(a, id))
    return listOf(
        IslandScene.Idle to 900L,
        alert(AirplaneAlert(true), 11) to 4_600L,
        IslandScene.Idle to 900L,
        alert(ChargingAlert(72, wireless = true), 12) to 4_600L,
        IslandScene.Idle to 900L,
        alert(TransferDoneAlert(Texts.get(R.string.demo_gift), incoming = true), 13) to 4_200L,
        IslandScene.Idle to 900L,
        alert(ChargingAlert(9, low = true), 14) to 3_800L,
    )
}

/** The fixes of 0.6.5: Gemini, a call that is hung up, then a song that pauses and goes on. */
private fun fixScenes(): List<Pair<IslandScene, Long>> {
    fun button(role: ActionRole) = IslandAction("", role) {}
    val call = Demo.call(false, listOf(button(ActionRole.Mute), button(ActionRole.Speaker), button(ActionRole.HangUp)))
    val song = Demo.media(1)
    val paused = Demo.media(1, playing = false)
    return listOf(
        IslandScene.Idle to 500L,
        IslandScene.Gemini(listening = true) to 3_400L,
        IslandScene.Idle to 700L,
        IslandScene.Compact(call, emptyList()) to 1_500L,
        IslandScene.Expanded(call) to 3_600L,
        IslandScene.Idle to 900L,
        IslandScene.Compact(song, emptyList()) to 1_300L,
        IslandScene.Expanded(song) to 2_400L,
        IslandScene.Expanded(paused) to 1_600L,
        IslandScene.Expanded(song) to 2_200L,
        IslandScene.Idle to 900L,
    )
}

/** The features of 0.6: a new song, then the battery in small and large. */
private fun featureScenes(): List<Pair<IslandScene, Long>> {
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
