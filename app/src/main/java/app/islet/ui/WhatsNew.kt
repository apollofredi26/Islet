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
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import app.islet.core.AppChoice
import app.islet.core.FlashlightActivity
import app.islet.core.Texts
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
import app.islet.ui.screens.AppsButtonRow
import app.islet.ui.screens.ChargingIslandRow
import app.islet.ui.screens.MediaAwayRow
import app.islet.ui.screens.RestInfoRow
import app.islet.ui.screens.RestSizeRow
import app.islet.ui.screens.OpenTimeRow
import app.islet.ui.screens.SongPopupRow
import kotlinx.coroutines.launch

object WhatsNew {
    /** Goes up with every version. The number that was read last is kept in the settings. */
    const val PAGE = 7

    /** The version the page is about. A test makes sure that no version comes out without its page. */
    const val VERSION = "0.7.5"

    /** The pages of 0.6, 0.6.5, 0.6.Christmas, 0.7 and 0.7.1. Who hasn't seen them yet gets their news too. */
    const val V06 = 1
    const val V065 = 2
    const val CHRISTMAS = 4
    const val V07 = 5
    const val V071 = 6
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
    val features = seen < WhatsNew.V07
    // The button stays in reach, however long the page gets.
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding()) {
        FadingColumn(Modifier.weight(1f, fill = false)) {
            SheetTitle(stringResource(R.string.news_title, BuildConfig.VERSION_NAME), stringResource(if (features) R.string.news_intro else R.string.news_intro_small))
            if (features) Features(metrics, motion, seen) else SettingsGroup {
                row { RoomRow() }
                row { AppsButtonRow(SettingsStore.state.collectAsState().value, stringResource(R.string.news_apps_all_text)) }
            }
            val fixes = FixesNow + (if (seen < WhatsNew.V071) FixesIn071 else emptyList()) + (if (features) FixesIn07 else emptyList()) + (if (seen < WhatsNew.CHRISTMAS) FixesInChristmas else emptyList()) + (if (seen < WhatsNew.V065) FixesIn065 else emptyList()) + (if (seen < WhatsNew.V06) FixesIn06 else emptyList())
            SectionLabel(stringResource(R.string.news_fixed))
            SettingsGroup { row { NoteList(fixes.map { stringResource(it) }, Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.tertiary) } }
            Spacer(Modifier.height(14.dp))
        }
        MainButton(stringResource(R.string.news_done), onClick = onDone)
        Spacer(Modifier.height(12.dp))
    }
}

/** What is new since 0.7, and in the versions before it for those who haven't seen them. */
@Composable
private fun Features(metrics: IslandMetrics, motion: IslandMotion, seen: Int) {
    val s by SettingsStore.state.collectAsState()
    val now = remember { newScenes() }
    val before = remember { (if (seen < WhatsNew.V065) fixScenes() else emptyList()) + (if (seen < WhatsNew.V06) featureScenes() else emptyList()) }
    // Who changes something here wants to see their own island, not the show.
    var own by remember { mutableStateOf(false) }
    val mine = remember { listOf(Triple<IslandScene, Long, RestLook>(IslandScene.Idle, 60_000L, RestLook.Own)) }
    val show = remember { now + before.map { Triple(it.first, it.second, RestLook.Own) } }
    PlayedPreview(if (own) mine else show, metrics, motion, height = 440.dp) // The flashlight is the tallest of them all.
    SectionLabel(stringResource(R.string.rest_section))
    SettingsGroup {
        row { RestSizeRow(s, metrics) { own = true } }
        row { RestInfoRow(s, left = true) { own = true } }
        row { RestInfoRow(s, left = false) { own = true } }
    }
    Spacer(Modifier.height(12.dp))
    SettingsGroup {
        row { RoomRow() }
        row { AppsButtonRow(s, stringResource(R.string.news_apps_text)) }
        row { ActionRow(stringResource(R.string.news_pages), stringResource(R.string.news_pages_text), Icons.Rounded.Tune, Color(0xFFFF9500)) }
        row { MediaAwayRow(s, SettingsStore::update, enabled = s.media) }
        row { ActionRow(stringResource(R.string.news_torch), stringResource(R.string.news_torch_text), Icons.Rounded.FlashlightOn, Color(0xFF8E8E93)) }
        row { ActionRow(stringResource(R.string.news_close), stringResource(R.string.news_close_text), Icons.Rounded.CenterFocusStrong, Color(0xFF34C759)) }
        if (seen < WhatsNew.CHRISTMAS) {
            row { AutoUpdateRow() }
            row { ActionRow(stringResource(R.string.news_french), stringResource(R.string.news_french_text), Icons.Rounded.Translate, Color(0xFF5856D6)) }
        }
        if (seen < WhatsNew.V06) {
            row { SongPopupRow(s, SettingsStore::update) }
            row { ChargingIslandRow(s, SettingsStore::update) }
            row { OpenTimeRow(s, SettingsStore::update) }
            row { ActionRow(stringResource(R.string.update_title), stringResource(R.string.news_updates_text), Icons.Rounded.Update, Color(0xFF34C759)) }
        }
    }
    Text(stringResource(R.string.news_footer), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp))
}

private val FixesNow = listOf(R.string.fix_call_panel, R.string.fix_bright, R.string.fix_tab)
private val FixesIn071 = listOf(R.string.fix_letters)
private val FixesIn07 = listOf(R.string.fix_long_timer, R.string.fix_missed, R.string.fix_downloads, R.string.fix_bold, R.string.fix_3d, R.string.fix_wide)
private val FixesInChristmas = listOf(R.string.fix_sleep, R.string.fix_double, R.string.fix_timer, R.string.fix_clocks, R.string.fix_stopwatch, R.string.fix_arrival, R.string.fix_online)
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

/** How the empty island looks in a scene of the preview. */
internal enum class RestLook { Own, Dot, Told }

/** The news of 0.7: out of the camera and back, the time and the battery, an app that is turned off, the flashlight. */
private fun newScenes(): List<Triple<IslandScene, Long, RestLook>> {
    val song = Demo.media(0)
    return listOf(
        Triple(IslandScene.Idle, 1_500L, RestLook.Dot),
        Triple(IslandScene.Compact(song, emptyList()), 1_700L, RestLook.Dot),
        Triple(IslandScene.Idle, 1_300L, RestLook.Dot),
        Triple(IslandScene.Idle, 2_600L, RestLook.Told),
        Triple(IslandScene.Expanded(song), 2_200L, RestLook.Told),
        Triple(IslandScene.TurnOff(AppChoice("demo", Texts.get(R.string.music_podcasts), song.art)), 2_800L, RestLook.Told),
        Triple(IslandScene.Idle, 1_500L, RestLook.Told),
        Triple(IslandScene.Expanded(FlashlightActivity(30, 45, {}, {})), 3_400L, RestLook.Told),
        Triple(IslandScene.Compact(FlashlightActivity(30, 45, {}, {}), emptyList()), 1_900L, RestLook.Told),
        Triple(IslandScene.Idle, 1_300L, RestLook.Dot),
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
