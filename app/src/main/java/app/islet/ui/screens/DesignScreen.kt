package app.islet.ui.screens

import app.islet.ui.components.FullEffects
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale
import app.islet.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.rounded.BorderOuter
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.WidthNormal
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.islet.core.DeviceInfo
import app.islet.core.IslandMetrics
import app.islet.core.IslandScene
import app.islet.core.Season
import app.islet.ui.ChristmasDecorRow
import app.islet.ui.ChristmasRow
import app.islet.data.IslandSettings
import app.islet.data.IslandStyle
import app.islet.data.RestInfo
import app.islet.ui.components.IconBadge
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.AlignHorizontalLeft
import androidx.compose.material.icons.rounded.AlignHorizontalRight
import app.islet.data.SettingsStore
import app.islet.demo.Demo
import app.islet.overlay.IslandMotion
import app.islet.ui.components.ConnectedChoice
import app.islet.ui.components.LargeTitle
import app.islet.ui.components.PhonePreview
import app.islet.ui.components.SectionFooter
import app.islet.ui.components.SectionLabel
import app.islet.ui.components.SettingsGroup
import app.islet.ui.components.SliderRow
import app.islet.ui.components.SwitchRow
import kotlin.math.roundToInt

@Composable
fun DesignScreen(
    device: DeviceInfo,
    metrics: IslandMetrics,
    motion: IslandMotion,
    overlayRunning: Boolean,
    contentPadding: PaddingValues,
) {
    val s by SettingsStore.state.collectAsState()
    var previewMode by rememberSaveable { mutableIntStateOf(1) }
    var previewOnBlack by remember { mutableStateOf(false) }
    val media = Demo.media(1)
    val christmas = remember { Season.isChristmas() }
    val scene = when (previewMode) {
        0 -> IslandScene.Idle
        1 -> IslandScene.Compact(media, emptyList())
        2 -> IslandScene.Expanded(media)
        else -> IslandScene.Compact(Demo.timer(3), if (s.style == IslandStyle.Slim) listOf(media, Demo.navigation()) else listOf(media))
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item { LargeTitle(stringResource(R.string.tab_design), stringResource(R.string.design_subtitle)) }
        item { PhonePreview(scene, metrics, motion, onBlack = previewOnBlack) }
        item {
            ConnectedChoice(
                options = listOf(0 to stringResource(R.string.preview_idle), 1 to stringResource(R.string.preview_compact), 2 to stringResource(R.string.preview_expanded), 3 to stringResource(R.string.preview_several)),
                selected = previewMode,
                onSelect = {
                    previewMode = it
                    previewOnBlack = false
                },
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        if (christmas) {
            item { SectionLabel(stringResource(R.string.christmas)) }
            item {
                SettingsGroup {
                    row { ChristmasRow(s) }
                    row { ChristmasDecorRow(s) }
                }
            }
        }

        item { SectionLabel(stringResource(R.string.style)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StyleCard(
                    selected = s.style == IslandStyle.Classic,
                    title = stringResource(R.string.style_classic),
                    caption = stringResource(R.string.style_classic_text),
                    pillFraction = IslandMetrics.presetWidth(device, IslandStyle.Classic) / device.screenWidthDp,
                    modifier = Modifier.weight(1f),
                ) { SettingsStore.update { it.copy(style = IslandStyle.Classic) } }
                StyleCard(
                    selected = s.style == IslandStyle.Slim,
                    title = stringResource(R.string.style_slim),
                    caption = stringResource(R.string.style_slim_text),
                    pillFraction = IslandMetrics.presetWidth(device, IslandStyle.Slim) / device.screenWidthDp,
                    modifier = Modifier.weight(1f),
                ) { SettingsStore.update { it.copy(style = IslandStyle.Slim) } }
            }
        }
        item {
            SectionFooter(
                if (s.style == IslandStyle.Slim) stringResource(R.string.style_slim_footer)
                else stringResource(R.string.style_classic_footer)
            )
        }

        item { SectionLabel(stringResource(R.string.effects)) }
        item {
            SettingsGroup {
                row {
                    SwitchRow(stringResource(R.string.effect_light), s.lights, { v -> SettingsStore.update { it.copy(lights = v) } },
                        subtitle = stringResource(if (FullEffects) R.string.effect_light_text else R.string.effect_light_text_flat),
                        icon = Icons.Rounded.AutoAwesome, iconColor = Color(0xFF7B5CFF))
                }
                row {
                    SwitchRow(stringResource(R.string.effect_edge), s.edgeLight && FullEffects, enabled = FullEffects, onChange = { v -> SettingsStore.update { it.copy(edgeLight = v) } },
                        subtitle = stringResource(if (FullEffects) R.string.effect_edge_text else R.string.needs_android_13),
                        icon = Icons.Rounded.BorderOuter, iconColor = Color(0xFF0A84FF))
                }
                row {
                    SwitchRow(stringResource(R.string.effect_big), s.bigAlerts, { v -> SettingsStore.update { it.copy(bigAlerts = v) } },
                        subtitle = stringResource(if (FullEffects) R.string.effect_big_text else R.string.effect_big_text_flat),
                        icon = Icons.Rounded.ViewInAr, iconColor = Color(0xFF34C759))
                }
            }
        }

        item { SectionLabel(stringResource(R.string.outline)) }
        item {
            SettingsGroup {
                row {
                    SliderRow(stringResource(R.string.outline_gray), if (s.outline <= 0f) stringResource(R.string.off) else stringResource(R.string.percent, (s.outline * 100).roundToInt()), s.outline, 0f..1f,
                        { v ->
                            previewOnBlack = true
                            SettingsStore.update { it.copy(outline = (v * 20).roundToInt() / 20f) }
                        },
                        icon = Icons.Rounded.Contrast, iconColor = Color(0xFF636366))
                }
            }
        }
        item { SectionFooter(stringResource(R.string.outline_footer)) }

        item { SectionLabel(stringResource(R.string.size)) }
        item {
            SettingsGroup {
                row {
                    SliderRow(stringResource(R.string.width), "${metrics.baseWidth.roundToInt()} dp", s.widthDelta, -90f..60f,
                        { v -> SettingsStore.update { it.copy(widthDelta = v.roundToInt().toFloat()) } },
                        icon = Icons.Rounded.WidthNormal, iconColor = Color(0xFF007AFF))
                }
                row {
                    SliderRow(stringResource(R.string.height), "${metrics.baseHeight.roundToInt()} dp", s.heightDelta, -18f..16f,
                        { v -> SettingsStore.update { it.copy(heightDelta = v.roundToInt().toFloat()) } },
                        icon = Icons.Rounded.Height, iconColor = Color(0xFF5856D6))
                }
            }
        }

        item { SectionLabel(stringResource(R.string.rest_section)) }
        item {
            SettingsGroup {
                row { RestSizeRow(s, metrics) { previewMode = 0 } }
                row { RestInfoRow(s, left = true) { previewMode = 0 } }
                row { RestInfoRow(s, left = false) { previewMode = 0 } }
            }
        }
        item { SectionFooter(stringResource(if (s.showIdle) R.string.rest_footer else R.string.rest_hidden)) }

        item { SectionLabel(stringResource(R.string.position)) }
        item {
            SettingsGroup {
                row {
                    SwitchRow(stringResource(R.string.align_camera), s.autoAlign, { v -> SettingsStore.update { it.copy(autoAlign = v) } },
                        subtitle = if (device.cutoutCenterYDp != null) stringResource(R.string.align_camera_text) else stringResource(R.string.no_cutout),
                        icon = Icons.Rounded.CenterFocusStrong, iconColor = Color(0xFF34C759))
                }
                row {
                    SliderRow(stringResource(R.string.vertical), signed(s.offsetY), s.offsetY, -20f..30f,
                        { v -> SettingsStore.update { it.copy(offsetY = (v * 2).roundToInt() / 2f) } },
                        icon = Icons.Rounded.SwapVert, iconColor = Color(0xFFFF9500))
                }
                row {
                    SliderRow(stringResource(R.string.horizontal), signed(s.offsetX), s.offsetX, -80f..80f,
                        { v -> SettingsStore.update { it.copy(offsetX = (v * 2).roundToInt() / 2f) } },
                        icon = Icons.Rounded.SwapHoriz, iconColor = Color(0xFFFF2D55))
                }
                row {
                    SliderRow(stringResource(R.string.camera_gap), signed(s.contentNudge), s.contentNudge, -20f..30f,
                        { v ->
                            previewMode = 2
                            SettingsStore.update { it.copy(contentNudge = v.roundToInt().toFloat()) }
                        },
                        icon = Icons.Rounded.VerticalAlignBottom, iconColor = Color(0xFF5AC8FA))
                }
            }
        }
        item {
            SectionFooter(
                metrics.cameraBottom?.let {
                    stringResource(R.string.camera_footer, device.cutoutWidthDp.roundToInt(), it.roundToInt())
                } ?: stringResource(R.string.no_camera_footer)
            )
        }
        item {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.CenterEnd) {
                OutlinedButton(onClick = { SettingsStore.resetGeometry() }, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.reset_geometry))
                }
            }
        }

        item { SectionLabel(stringResource(R.string.animation)) }
        item {
            SettingsGroup {
                row {
                    SliderRow(stringResource(R.string.anim_speed), "%.1f×".format(LocalConfiguration.current.locales[0], s.animationSpeed), s.animationSpeed, 0.6f..1.5f,
                        { v -> SettingsStore.update { it.copy(animationSpeed = (v * 20).roundToInt() / 20f) } },
                        icon = Icons.Rounded.Speed, iconColor = Color(0xFF0A84FF))
                }
                row {
                    SliderRow(stringResource(R.string.anim_bounce), bounceLabel(s.bounce), s.bounce, 0f..1f,
                        { v -> SettingsStore.update { it.copy(bounce = (v * 20).roundToInt() / 20f) } },
                        icon = Icons.Rounded.Animation, iconColor = Color(0xFFAF52DE))
                }
                row {
                    SwitchRow(stringResource(R.string.haptics), s.haptics, { v -> SettingsStore.update { it.copy(haptics = v) } },
                        subtitle = stringResource(R.string.haptics_text),
                        icon = Icons.Rounded.Vibration, iconColor = Color(0xFF8E8E93))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                FilledTonalButton(
                    onClick = { Demo.showTwo() },
                    enabled = overlayRunning && s.enabled,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.test_real))
                }
            }
        }
    }
}

/** From a ring around the camera up to the width of an island with something in it. Also part of the "What's new" page. */
@Composable
internal fun RestSizeRow(s: IslandSettings, metrics: IslandMetrics, onTouch: () -> Unit = {}) {
    val plain = s.restLeft == RestInfo.None && s.restRight == RestInfo.None
    val rest = metrics.rest
    SliderRow(
        stringResource(R.string.rest_size), stringResource(R.string.rest_size_value, rest.w.roundToInt(), rest.h.roundToInt()), if (plain) s.restSize else 1f, 0f..2f,
        { v ->
            onTouch()
            SettingsStore.update { it.copy(restSize = (v * 20).roundToInt() / 20f) }
        },
        icon = Icons.Rounded.RadioButtonUnchecked, iconColor = Color(0xFF1C1C1E), enabled = s.showIdle && plain,
    )
}

@Composable
internal fun RestInfoRow(s: IslandSettings, left: Boolean, onTouch: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(if (left) Icons.Rounded.AlignHorizontalLeft else Icons.Rounded.AlignHorizontalRight, Color(0xFF0A84FF))
            Spacer(Modifier.width(14.dp))
            Text(stringResource(if (left) R.string.rest_left else R.string.rest_right), style = MaterialTheme.typography.bodyLarge)
        }
        ConnectedChoice(
            options = listOf(RestInfo.None to R.string.info_none, RestInfo.Time to R.string.info_time, RestInfo.Battery to R.string.info_battery, RestInfo.Internet to R.string.info_internet)
                .map { (info, name) -> info to stringResource(name) },
            selected = if (left) s.restLeft else s.restRight,
            onSelect = { v ->
                onTouch()
                SettingsStore.update { if (left) it.copy(restLeft = v) else it.copy(restRight = v) }
            },
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

private fun signed(v: Float): String = when {
    v > 0f -> "+${fmt(v)} dp"
    v < 0f -> "−${fmt(-v)} dp"
    else -> "0 dp"
}

private fun fmt(v: Float) = if (v % 1f == 0f) v.toInt().toString() else "%.1f".format(Locale.getDefault(), v)

@Composable
private fun bounceLabel(b: Float) = when {
    b < 0.25f -> stringResource(R.string.bounce_soft)
    b < 0.6f -> stringResource(R.string.bounce_natural)
    b < 0.85f -> stringResource(R.string.bounce_playful)
    else -> stringResource(R.string.bounce_elastic)
}

@Composable
private fun StyleCard(
    selected: Boolean,
    title: String,
    caption: String,
    pillFraction: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val border by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, label = "border")
    val pillWidth by animateDpAsState((150 * pillFraction).dp, label = "pill")
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(2.dp, border),
        modifier = modifier,
    ) {
        Column(Modifier.padding(12.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF2B2E4A), Color(0xFF7B3F67)))),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(Modifier.padding(top = 9.dp).width(pillWidth).height(15.dp).clip(CircleShape).background(Color.Black))
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .padding(top = 2.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
