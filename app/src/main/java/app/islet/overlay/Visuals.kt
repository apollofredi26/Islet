package app.islet.overlay

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

val IslandSecondary = Color(0x99EBEBF5)
val IslandFill = Color(0x3D787880)

@Composable
fun rememberNow(periodMs: Long = 250L): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(periodMs)
        }
    }
    return now
}

@Composable
fun rememberElapsed(periodMs: Long = 250L): Long {
    val now by produceState(SystemClock.elapsedRealtime()) {
        while (true) {
            value = SystemClock.elapsedRealtime()
            delay(periodMs)
        }
    }
    return now
}

/** Animated level meter, tinted with the artwork colour. Bars settle into dots when paused. */
@Composable
fun Waveform(color: Color, playing: Boolean, modifier: Modifier = Modifier, bars: Int = 6, second: Color? = null, moving: Boolean = true) {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, moving) {
        if (!playing || !moving) return@LaunchedEffect
        val offset = time.floatValue
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { time.floatValue = offset + (it - start) / 1_000_000_000f }
        }
    }
    val amp by animateFloatAsState(if (playing) 1f else 0f, tween(380), label = "amp")
    Canvas(modifier) {
        val t = time.floatValue
        val barW = size.width / (bars * 1.75f)
        val step = if (bars > 1) (size.width - barW) / (bars - 1) else 0f
        for (i in 0 until bars) {
            val a = sin(t * (5.1f + i * 1.37f) + i * 1.9f)
            val b = sin(t * (8.3f + i * 0.71f) + i * 0.4f)
            val v = abs(a * 0.62f + b * 0.38f)
            val envelope = 0.55f + 0.45f * sin(PI.toFloat() * (i + 0.5f) / bars)
            val frac = mix(0.0f, 0.18f + 0.82f * v * envelope, amp)
            val bh = max(barW, size.height * frac)
            val c = if (second == null) color else lerp(second, color, i / (bars - 1f))
            // Soft light around the loud bars, bright tips on top of it.
            val g = barW * 0.9f
            drawRoundRect(c.copy(alpha = 0.16f * amp), Offset(i * step - g, (size.height - bh) / 2f - g), Size(barW + 2 * g, bh + 2 * g), CornerRadius(barW / 2f + g))
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(lerp(c, Color.White, 0.45f * v * amp), c, lerp(c, Color.White, 0.45f * v * amp)), (size.height - bh) / 2f, (size.height + bh) / 2f),
                topLeft = Offset(i * step, (size.height - bh) / 2f),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

/** Battery outline with fill and optional bolt. Drawn by hand to keep it crisp at every size. */
@Composable
fun BatteryGlyph(level: Float, color: Color, charging: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = 1.2.dp.toPx()
        val tipW = size.width * 0.07f
        val bodyW = size.width - tipW - stroke
        val r = size.height * 0.32f
        drawRoundRect(
            color = color.copy(alpha = 0.4f),
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(bodyW - stroke, size.height - stroke),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(stroke),
        )
        drawRoundRect(
            color = color.copy(alpha = 0.45f),
            topLeft = Offset(bodyW + stroke * 0.6f, size.height * 0.33f),
            size = Size(tipW, size.height * 0.34f),
            cornerRadius = CornerRadius(tipW, tipW),
        )
        val inset = stroke + 1.dp.toPx()
        val fillW = (bodyW - 2 * inset) * level.coerceIn(0f, 1f)
        if (fillW > 0.5f) {
            drawRoundRect(
                color = color,
                topLeft = Offset(inset, inset),
                size = Size(fillW, size.height - 2 * inset),
                cornerRadius = CornerRadius(r * 0.6f, r * 0.6f),
            )
        }
        if (charging) {
            val cx = bodyW / 2f
            val h = size.height
            val bolt = Path().apply {
                moveTo(cx + h * 0.10f, h * 0.12f)
                lineTo(cx - h * 0.22f, h * 0.56f)
                lineTo(cx - h * 0.01f, h * 0.56f)
                lineTo(cx - h * 0.10f, h * 0.88f)
                lineTo(cx + h * 0.22f, h * 0.44f)
                lineTo(cx + h * 0.01f, h * 0.44f)
                close()
            }
            drawPath(bolt, Color.Black)
        }
    }
}

@Composable
fun RingProgress(fraction: Float, color: Color, modifier: Modifier = Modifier, stroke: Dp = 3.dp) {
    Canvas(modifier) {
        val s = stroke.toPx()
        val d = size.minDimension - s
        val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
        drawArc(color.copy(alpha = 0.25f), 0f, 360f, false, tl, Size(d, d), style = Stroke(s))
        drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, tl, Size(d, d), style = Stroke(s, cap = StrokeCap.Round))
    }
}

@Composable
fun PulsingDot(color: Color, size: Dp, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(1f, 0.35f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "pulse-a")
    Box(modifier.size(size).graphicsLayer { alpha = a }.background(color, CircleShape))
}

@Composable
fun ArtImage(art: ImageBitmap?, size: Dp, corner: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(Color(0xFF2C2C2E)),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(art, animationSpec = tween(320), label = "art") { a ->
            if (a != null) {
                Image(a, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, null, tint = IslandSecondary, modifier = Modifier.size(size * 0.55f))
                }
            }
        }
    }
}

/** Icon button with the soft "press" highlight used inside the island. */
@Composable
fun IslandIconButton(
    icon: ImageVector,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    enabled: Boolean = true,
    label: String? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.84f else 1f, androidx.compose.animation.core.spring(0.5f, 700f), label = "btn-scale")
    val bg by animateFloatAsState(if (pressed) 0.16f else 0f, tween(120), label = "btn-bg")
    Box(
        modifier
            .size(iconSize + 22.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(Color.White.copy(alpha = bg))
            .clickable(interaction, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = tint.copy(alpha = if (enabled) tint.alpha else 0.35f), modifier = Modifier.size(iconSize))
    }
}

/** Filled circular action (timer pause/stop, call accept/decline). */
@Composable
fun CircleAction(
    icon: ImageVector,
    background: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    label: String? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, androidx.compose.animation.core.spring(0.5f, 700f), label = "circle-scale")
    Box(
        modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(
                // Lit from above, so the button reads as a solid object.
                Brush.verticalGradient(listOf(lerp(background, Color.White, 0.22f).copy(alpha = background.alpha), background, lerp(background, Color.Black, 0.18f).copy(alpha = background.alpha)))
            )
            .clickable(interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}
