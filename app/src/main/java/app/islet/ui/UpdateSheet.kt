package app.islet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.islet.BuildConfig
import app.islet.R
import app.islet.core.AlertEntry
import app.islet.core.AppInfo
import app.islet.data.RestInfo
import app.islet.core.IslandColors
import app.islet.core.IslandMetrics
import app.islet.core.IslandScene
import app.islet.core.NotificationAlert
import app.islet.core.Texts
import app.islet.data.SettingsStore
import app.islet.overlay.IslandMotion
import app.islet.ui.components.PhonePreview
import app.islet.ui.components.SectionLabel
import app.islet.ui.components.SettingsGroup
import app.islet.ui.components.SwitchRow
import app.islet.ui.theme.TitleStyle
import app.islet.update.Step
import app.islet.update.Update
import app.islet.update.UpdateCenter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The switch for the only thing Islet uses the internet for. Nobody turns it on without having read the warning. */
@Composable
fun AutoUpdateRow() {
    val s by SettingsStore.state.collectAsState()
    var asking by rememberSaveable { mutableStateOf(false) }
    SwitchRow(
        stringResource(R.string.auto_update), s.autoUpdate, { on -> if (on) asking = true else UpdateCenter.switch(false) },
        stringResource(R.string.auto_update_text), Icons.Rounded.SystemUpdate, Color(0xFF007AFF),
    )
    if (asking) InternetWarning({ asking = false }) {
        asking = false
        UpdateCenter.switch(true)
    }
}

/** Blue leaves everything as it is, red turns it on. */
@Composable
fun InternetWarning(onNo: () -> Unit, onYes: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        icon = { Icon(Icons.Rounded.Public, null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(stringResource(R.string.internet_warning_title), textAlign = TextAlign.Center) },
        text = { Text(stringResource(R.string.internet_warning_text), style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            Button(
                onClick = onYes, shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White),
            ) { Text(stringResource(R.string.internet_warning_yes)) }
        },
        dismissButton = {
            TextButton(
                onClick = onNo, shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            ) { Text(stringResource(R.string.internet_warning_no)) }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
}

/** Flies in when a newer version was found. */
@Composable
fun UpdateSheet(metrics: IslandMetrics, motion: IslandMotion) {
    val open by UpdateCenter.open.collectAsState()
    val update by UpdateCenter.found.collectAsState()
    val step by UpdateCenter.step.collectAsState()
    val context = LocalContext.current
    val u = update
    if (!open || u == null) return
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close(then: () -> Unit) = scope.launch { sheet.hide() }.invokeOnCompletion { then() }
    ModalBottomSheet(onDismissRequest = { UpdateCenter.later() }, sheetState = sheet, containerColor = MaterialTheme.colorScheme.background) {
        UpdateContent(
            u, step, metrics, motion,
            onInstall = { UpdateCenter.install(context) },
            onBrowser = { Updates.open(context) },
            onLater = { close { UpdateCenter.later() } },
            onSkip = { close { UpdateCenter.skip() } },
        )
    }
}

@Composable
fun UpdateContent(
    update: Update, step: Step, metrics: IslandMetrics, motion: IslandMotion,
    onInstall: () -> Unit, onBrowser: () -> Unit, onLater: () -> Unit, onSkip: () -> Unit,
) {
    val context = LocalContext.current
    val scenes = remember(update.version) { updateScenes(updateAlert(context, update.version)) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding()) {
        FadingColumn(Modifier.weight(1f, fill = false)) {
            SheetTitle(stringResource(R.string.update_found, update.version), stringResource(R.string.update_found_text, BuildConfig.VERSION_NAME))
            PlayedPreview(scenes.map { Triple(it.first, it.second, RestLook.Own) }, metrics, motion)
            if (update.features.isNotEmpty()) {
                SectionLabel(stringResource(R.string.update_new))
                SettingsGroup { row { NoteList(update.features, Icons.Rounded.AutoAwesome, MaterialTheme.colorScheme.primary) } }
            }
            if (update.fixes.isNotEmpty()) {
                SectionLabel(stringResource(R.string.news_fixed))
                SettingsGroup { row { NoteList(update.fixes, Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.tertiary) } }
            }
            Spacer(Modifier.height(14.dp))
        }
        when (step) {
            Step.Ready -> Unit
            is Step.Loading -> {
                Text(stringResource(R.string.update_loading, (step.progress * 100).toInt()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                LinearWavyProgressIndicator(progress = { step.progress }, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
            }
            Step.Asking -> Hint(stringResource(R.string.update_asking))
            is Step.Failed -> Hint(stringResource(if (step.wrongFile) R.string.update_wrong_file else if (step.refused) R.string.update_refused else R.string.update_failed))
        }
        val busy = step is Step.Loading || step == Step.Asking
        when {
            step is Step.Failed && step.refused -> MainButton(stringResource(R.string.update_browser), onClick = onBrowser)
            step is Step.Failed -> MainButton(stringResource(R.string.update_again), onClick = onInstall)
            else -> MainButton(stringResource(R.string.update_install), enabled = !busy, onClick = onInstall)
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onLater, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f)) { Text(stringResource(R.string.update_later), textAlign = TextAlign.Center) }
            TextButton(onClick = onSkip, shapes = ButtonDefaults.shapes(), modifier = Modifier.weight(1f)) { Text(stringResource(R.string.update_skip), textAlign = TextAlign.Center) }
        }
    }
}

@Composable
internal fun MainButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(54.dp)) { Text(text) }
}

@Composable
private fun Hint(text: String) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
    }
}

@Composable
internal fun SheetTitle(title: String, text: String) {
    Text(title, style = TitleStyle.copy(fontSize = TitleStyle.fontSize * 0.78f, lineHeight = TitleStyle.lineHeight * 0.80f), color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 4.dp))
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 14.dp))
}

/** Scrolls, and fades out at the bottom for as long as there is more to read. What comes below stays in reach. */
@Composable
internal fun FadingColumn(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val background = MaterialTheme.colorScheme.background
    Column(
        modifier.drawWithContent {
            drawContent()
            val rest = (scroll.maxValue - scroll.value).coerceAtLeast(0) / 48.dp.toPx()
            if (rest > 0f) drawRect(Brush.verticalGradient(listOf(background.copy(alpha = 0f), background), size.height - 48.dp.toPx(), size.height), alpha = rest.coerceAtMost(1f))
        }.verticalScroll(scroll),
        content = content,
    )
}

@Composable
internal fun PlayedPreview(scenes: List<Triple<IslandScene, Long, RestLook>>, metrics: IslandMetrics, motion: IslandMotion, height: androidx.compose.ui.unit.Dp = 262.dp) {
    var index by remember(scenes) { mutableIntStateOf(0) }
    LaunchedEffect(scenes) {
        while (true) {
            delay(scenes[index].second)
            index = (index + 1) % scenes.size
        }
    }
    val look = when (scenes[index].third) {
        RestLook.Own -> metrics
        RestLook.Dot -> metrics.copy(restSize = 0f, restLeft = RestInfo.None, restRight = RestInfo.None)
        RestLook.Told -> metrics.copy(restLeft = RestInfo.Time, restRight = RestInfo.Battery)
    }
    PhonePreview(scenes[index].first, look, motion, virtualHeight = height)
}

@Composable
internal fun NoteList(texts: List<String>, icon: ImageVector, tint: Color) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (text in texts) Row {
            Icon(icon, null, tint = tint, modifier = Modifier.padding(top = 1.dp).size(18.dp))
            Spacer(Modifier.width(12.dp))
            Text(withBold(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** **Bold** the way it is written on GitHub. */
internal fun withBold(text: String) = buildAnnotatedString {
    text.split("**").forEachIndexed { i, part -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(part) } else append(part) }
}

/** What the island shows when there is something new. A tap opens the page in the app. */
fun updateAlert(context: android.content.Context, version: String, open: (() -> Unit)? = null) = NotificationAlert(
    key = "islet:update", packageName = context.packageName, appName = Texts.get(R.string.app_name),
    title = Texts.get(R.string.update_found, version), text = Texts.get(R.string.update_island),
    icon = null, appIcon = AppInfo.icon(context, context.packageName), open = open, accent = IslandColors.Sky,
)

internal fun updateScenes(alert: NotificationAlert): List<Pair<IslandScene, Long>> =
    listOf(IslandScene.Idle to 700L, IslandScene.Alert(AlertEntry(alert, 1)) to 4_800L, IslandScene.Idle to 1_200L)
