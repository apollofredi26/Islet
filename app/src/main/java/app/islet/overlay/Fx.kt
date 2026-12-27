package app.islet.overlay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.islet.overlay.halo.LocalHalo
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Seconds since this came on screen, updated every frame. Read it while drawing. */
@Composable
fun rememberSeconds(running: Boolean = true): MutableFloatState {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            seconds.floatValue += (now - last) / 1_000_000_000f
            last = now
        }
    }
    return seconds
}

/** Parts of a panel arrive one after the other: they rise, come into focus and settle. */
fun Modifier.rise(index: Int, from: Dp = 16.dp): Modifier = composed {
    val motion = LocalIslandMotion.current
    val held = LocalEntranceDelay.current
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(motion.ms(held + 70 + index * 42).toLong())
        p.animateTo(1f, spring(0.68f, motion.k(230f)))
    }
    graphicsLayer {
        val v = p.value
        val rest = (1f - v).coerceIn(0f, 1f)
        alpha = (v * 1.6f).coerceIn(0f, 1f)
        translationY = (1f - v) * from.toPx()
        val s = 0.90f + 0.10f * v
        scaleX = s
        scaleY = s
        val blur = rest * 9.dp.toPx()
        renderEffect = if (blur > 0.4f) BlurEffect(blur, blur, TileMode.Decal) else null
    }
}

/** Digits that roll like a mechanical counter – only the ones that change. */
@Composable
fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier, down: Boolean = true) {
    Row(modifier) {
        text.forEachIndexed { i, c ->
            // Count from the right, so 9:59 → 10:00 keeps the seconds in place.
            key(text.length - i) {
                AnimatedContent(
                    targetState = c,
                    transitionSpec = {
                        val dir = if (down) 1 else -1
                        (slideInVertically(spring(0.72f, 420f)) { h -> -dir * h * 7 / 10 } + fadeIn(tween(170)) + scaleIn(initialScale = 0.7f, animationSpec = spring(0.72f, 420f))) togetherWith
                            (slideOutVertically(tween(190)) { h -> dir * h * 6 / 10 } + fadeOut(tween(130)) + scaleOut(targetScale = 0.7f, animationSpec = tween(190))) using
                            SizeTransform(clip = false)
                    },
                    label = "digit",
                ) { Text(it.toString(), style = style, color = color, maxLines = 1, softWrap = false) }
            }
        }
    }
}

/** The size of [style], or as much smaller as it takes for [text] to fit into [width]. Counting digits don't change it. */
@Composable
fun fittingStyle(text: String, style: TextStyle, width: Dp): TextStyle {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    // Every digit is measured by itself, just like RollingText shows them.
    val shape = text.map { if (it.isDigit()) '0' else it }.joinToString("")
    return remember(shape, style, width, density) {
        val needed = shape.toSet().associateWith { c -> measurer.measure(c.toString(), style).size.width }.let { w -> shape.sumOf { w.getValue(it) } }
        val room = with(density) { width.toPx() }
        if (needed <= room || room <= 0f) style else (style.fontSize * (room / needed * 0.985f)).let { style.copy(fontSize = it, lineHeight = it * 1.08f) }
    }
}

/** Colour mist of the current light behind the content of a panel. */
@Composable
fun FlowBackground(modifier: Modifier = Modifier, blackTop: Float = 34f) {
    val halo = LocalHalo.current ?: return
    Canvas(modifier) { halo.drawFlow(this, blackTop) }
}

/** Soft round light. A radius of zero – the first frame of many springs – is not allowed for gradients. */
fun DrawScope.softLight(colors: List<Color>, center: Offset, radius: Float) {
    if (radius < 0.5f) return
    drawCircle(Brush.radialGradient(colors, center, radius), radius, center)
}

/** Rings that keep leaving a round element. */
fun DrawScope.ripples(center: Offset, from: Float, to: Float, color: Color, time: Float, period: Float = 1.5f, count: Int = 3) {
    for (i in 0 until count) {
        val f = ((time / period + i.toFloat() / count) % 1f)
        val ease = 1f - (1f - f) * (1f - f)
        drawCircle(color.copy(alpha = 0.55f * (1f - f) * (1f - f)), from + (to - from) * ease, center, style = Stroke((1f - f) * 2.4.dp.toPx() + 0.4.dp.toPx()))
    }
}

/** Progress bar filled with moving light; a bright head pushes the filled part forward. */
@Composable
fun GlowBar(fraction: Float, color: Color, modifier: Modifier = Modifier, indeterminate: Boolean = false) {
    val t = rememberSeconds()
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), spring(0.9f, 120f), label = "bar")
    Canvas(modifier) {
        val time = t.floatValue
        val h = size.height * 0.42f
        val y = size.height / 2f
        val r = CornerRadius(h / 2f)
        drawRoundRect(Color.White.copy(alpha = 0.14f), Offset(0f, y - h / 2f), Size(size.width, h), r)
        val from: Float
        val to: Float
        if (indeterminate) {
            val c = 0.5f + 0.5f * sin(time * 2.1f)
            val half = 0.12f + 0.07f * cos(time * 4.2f)
            from = ((c - half) * size.width).coerceAtLeast(0f)
            to = ((c + half) * size.width).coerceAtMost(size.width)
        } else {
            from = 0f
            to = max(h, f * size.width)
        }
        val bright = lerp(color, Color.White, 0.55f)
        // Glow under the bar.
        for (i in 3 downTo 1) {
            val g = i * h * 0.42f
            drawRoundRect(color.copy(alpha = 0.10f), Offset(from - g, y - h / 2f - g), Size(to - from + 2 * g, h + 2 * g), CornerRadius(h / 2f + g))
        }
        val phase = (time * 0.75f % 1f) * (size.width * 1.4f) - size.width * 0.2f
        drawRoundRect(
            Brush.horizontalGradient(listOf(lerp(color, Color.Black, 0.25f), color, bright), startX = from, endX = to),
            Offset(from, y - h / 2f), Size(to - from, h), r,
        )
        if (phase in from..to) {
            val w = 26.dp.toPx()
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.75f), Color.Transparent), startX = phase - w, endX = phase + w),
                Offset(max(from, phase - w), y - h / 2f), Size(minOf(to, phase + w) - max(from, phase - w), h), r,
            )
        }
        val head = Offset(to - h / 2f, y)
        softLight(listOf(Color.White.copy(alpha = 0.95f), color.copy(alpha = 0.45f), Color.Transparent), head, h * 1.9f)
    }
}

/**
 * Playback position as a travelling wave, the Material 3 Expressive way. It lies flat while paused or
 * while a finger drags it.
 */
fun DrawScope.wavyTrack(fraction: Float, amplitude: Float, time: Float, colors: List<Color>, thickness: Float, path: Path) {
    val y = size.height / 2f
    val x = fraction.coerceIn(0f, 1f) * size.width
    val gap = thickness * 1.5f
    if (x + gap < size.width) {
        drawLine(Color.White.copy(alpha = 0.20f), Offset(x + gap, y), Offset(size.width - thickness / 2f, y), thickness * 0.72f, StrokeCap.Round)
    }
    val length = 30.dp.toPx()
    val amp = amplitude * size.height * 0.25f
    path.reset()
    path.moveTo(thickness / 2f, y)
    var px = thickness / 2f
    val step = 2.dp.toPx()
    while (px < x) {
        val edge = ((px / (length * 0.6f)).coerceAtMost(1f) * ((x - px) / (length * 0.35f)).coerceAtMost(1f))
        path.lineTo(px, y + sin((px / length - time * 0.75f) * 2f * PI.toFloat()) * amp * edge)
        px += step
    }
    path.lineTo(max(thickness / 2f, x), y)
    val brush = Brush.horizontalGradient(colors, endX = max(x, 1f))
    drawPath(path, brush, alpha = 0.20f, style = Stroke(thickness * 3.0f, cap = StrokeCap.Round))
    drawPath(path, brush, style = Stroke(thickness, cap = StrokeCap.Round))
    val head = Offset(max(thickness / 2f, x), y)
    softLight(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), head, thickness * 3.4f)
    drawLine(Color.White, Offset(head.x, y - thickness * 1.55f), Offset(head.x, y + thickness * 1.55f), thickness * 0.95f, StrokeCap.Round)
}

/** Ring with a glowing head, e.g. a battery level or the running second. */
fun DrawScope.glowRing(fraction: Float, color: Color, stroke: Float, track: Float = 0.16f, headGlow: Float = 1f) {
    val d = size.minDimension - stroke * 2.2f
    if (d <= 1f) return
    val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
    val c = Offset(size.width / 2f, size.height / 2f)
    drawArc(Color.White.copy(alpha = track), 0f, 360f, false, tl, Size(d, d), style = Stroke(stroke))
    val f = fraction.coerceIn(0f, 1f)
    if (f <= 0.001f) return
    val bright = lerp(color, Color.White, 0.5f)
    rotate(-90f, c) {
        val sweep = Brush.sweepGradient(0f to lerp(color, Color.Black, 0.35f), f to bright, minOf(1f, f + 0.001f) to color, 1f to lerp(color, Color.Black, 0.35f), center = c)
        drawArc(color.copy(alpha = 0.18f), 0f, 360f * f, false, tl, Size(d, d), style = Stroke(stroke * 2.6f, cap = StrokeCap.Round))
        drawArc(sweep, 0f, 360f * f, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
        val a = f * 2f * PI.toFloat()
        val head = Offset(c.x + cos(a) * d / 2f, c.y + sin(a) * d / 2f)
        softLight(listOf(Color.White.copy(alpha = 0.95f * headGlow), color.copy(alpha = 0.40f * headGlow), Color.Transparent), head, stroke * 2.3f)
    }
}

/** Check mark that writes itself. */
fun DrawScope.check(center: Offset, radius: Float, color: Color, stroke: Float, progress: Float) {
    if (progress <= 0f) return
    val a = Offset(center.x - 0.44f * radius, center.y + 0.04f * radius)
    val b = Offset(center.x - 0.12f * radius, center.y + 0.36f * radius)
    val c = Offset(center.x + 0.46f * radius, center.y - 0.34f * radius)
    val first = 0.36f
    val p1 = (progress / first).coerceIn(0f, 1f)
    drawLine(color, a, a + (b - a) * p1, stroke, StrokeCap.Round)
    if (progress > first) drawLine(color, b, b + (c - b) * ((progress - first) / (1f - first)).coerceIn(0f, 1f), stroke, StrokeCap.Round)
}
