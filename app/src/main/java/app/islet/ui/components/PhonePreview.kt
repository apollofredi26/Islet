package app.islet.ui.components

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import android.text.format.DateFormat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.core.IslandMetrics
import app.islet.core.IslandScene
import app.islet.data.SettingsStore
import app.islet.overlay.BatteryGlyph
import app.islet.overlay.IslandMotion
import app.islet.overlay.IslandSurface
import app.islet.overlay.rememberNow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Renders a phone screen at its real dp size and scales it down to fit the card. */
@Composable
fun ScaledViewport(virtualWidth: Dp, virtualHeight: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        val scale = maxWidth / virtualWidth
        Box(
            Modifier.layout { measurable, _ ->
                val placeable = measurable.measure(Constraints.fixed(virtualWidth.roundToPx(), virtualHeight.roundToPx()))
                layout((virtualWidth * scale).roundToPx(), (virtualHeight * scale).roundToPx()) {
                    placeable.placeWithLayer(0, 0) {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                }
            }
        ) {
            content()
        }
    }
}

private val Wallpaper = Brush.linearGradient(
    colors = listOf(Color(0xFF141E30), Color(0xFF35255A), Color(0xFF7B3F67), Color(0xFFE0876A)),
    start = Offset(0f, 0f),
    end = Offset(900f, 1400f),
)

@Composable
fun PhonePreview(
    scene: IslandScene,
    metrics: IslandMetrics,
    motion: IslandMotion,
    modifier: Modifier = Modifier,
    virtualHeight: Dp = 285.dp,
    /** Black backdrop instead of the wallpaper, to judge the hairline around the island. */
    onBlack: Boolean = false,
) {
    val settings by SettingsStore.state.collectAsState()
    val black by animateFloatAsState(if (onBlack) 1f else 0f, tween(300), label = "backdrop")
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Wallpaper)
            .drawBehind { drawRect(Color.Black, alpha = black) }
    ) {
        ScaledViewport(metrics.screenWidth.dp, virtualHeight, Modifier.fillMaxWidth()) {
            // A picture of a phone: its clock doesn't grow with the font size of the system.
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) { Box(Modifier.fillMaxSize()) {
                StatusBar(metrics)
                // A hint of a home screen below the island.
                Column(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    repeat(1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                            repeat(4) {
                                Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.16f)))
                            }
                        }
                    }
                }
                IslandSurface(
                    scene = scene,
                    metrics = metrics,
                    motion = motion,
                    modifier = Modifier.fillMaxSize(),
                    applyHorizontalOffset = true,
                    interactive = false,
                    outline = settings.outline,
                    lights = settings.lights,
                )
            } }
        }
    }
}

@Composable
private fun StatusBar(metrics: IslandMetrics) {
    val now = rememberNow(10_000)
    val time = SimpleDateFormat(if (DateFormat.is24HourFormat(LocalContext.current)) "HH:mm" else "h:mm", LocalConfiguration.current.locales[0]).format(Date(now))
    val centerY = metrics.top + metrics.baseHeight / 2f
    Row(
        Modifier
            .fillMaxWidth()
            .offset(y = (centerY - 10f).dp)
            .height(20.dp)
            .padding(horizontal = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(time, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Rounded.SignalCellularAlt, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Rounded.Wifi, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        BatteryGlyph(0.8f, Color.White, charging = false, modifier = Modifier.size(24.dp, 12.dp))
    }
}
