package app.islet.overlay

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import kotlin.math.sqrt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.islet.core.IslandLayout
import app.islet.core.UnlockAlert
import app.islet.core.UnlockStage
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** How long the pill stays pinched before it drops into the square (reference: 0.33 s). */
const val UNLOCK_PINCH_MS = 330

private val RingGreen = Color(0xFFAAF79A)

/** One ring of the gyroscope: its own tilt wobble and orientation in the screen plane. */
private class Ring(val baseAngle: Float, val tiltAmp: Float, val tiltSpeed: Float, val phase: Float)

private val Rings = listOf(
    Ring(baseAngle = 0.35f, tiltAmp = 1.22f, tiltSpeed = 5.6f, phase = 0.0f),
    Ring(baseAngle = 1.75f, tiltAmp = 1.30f, tiltSpeed = 4.7f, phase = 1.9f),
    Ring(baseAngle = 2.80f, tiltAmp = 1.12f, tiltSpeed = 6.4f, phase = 3.3f),
)

/** In-plane rotation of the whole gyroscope (rad/s). */
private const val SPIN = 2.3f

/** Motion-blur trail: number of ghost rings and the time between them (s). */
private const val TRAIL_SAMPLES = 8
private const val TRAIL_STEP = 0.014f

/** Extra softening of the trail layer at full speed. */
private const val TRAIL_BLUR_DP = 2.6f

/**
 * Unlock content (reference timeline at speed 1):
 *  0.29 s  rings fade in as the square drops,
 *  scanning: rings orbit like a spinning gyroscope with motion blur,
 *  success:  after ≥0.52 s of orbit the rings turn face-on and slow down until they coincide
 *            as one circle (0.42 s), then a check mark draws itself (0.24 s),
 *  closing:  everything fades while the square folds up from below.
 *
 * [inset] keeps the drawing below the real camera hole.
 */
@Composable
fun UnlockContent(alert: UnlockAlert, inset: Float) {
    val motion = LocalIslandMotion.current
    val shownAt = remember { SystemClock.uptimeMillis() }
    val appear = remember { Animatable(0f) }
    val converge = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val orbit = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        delay(motion.ms(UNLOCK_PINCH_MS - 40).toLong())
        appear.animateTo(1f, tween(motion.ms(220)))
    }
    // Orbit clock: runs at full speed while scanning and slows to a stop while converging.
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (converge.value < 1f) {
            withFrameNanos { now ->
                val dt = (now - last) / 1_000_000_000f
                last = now
                orbit.floatValue += dt * motion.speed * (1f - converge.value)
            }
        }
    }
    val recognised = alert.stage != UnlockStage.Scanning
    LaunchedEffect(recognised) {
        if (!recognised) return@LaunchedEffect
        val earliest = shownAt + motion.ms(UNLOCK_PINCH_MS + 520)
        val wait = earliest - SystemClock.uptimeMillis()
        if (wait > 0) delay(wait)
        converge.animateTo(1f, tween(motion.ms(420), easing = FastOutSlowInEasing))
        delay(motion.ms(90).toLong())
        check.animateTo(1f, tween(motion.ms(240), easing = LinearOutSlowInEasing))
    }
    val closing = alert.stage == UnlockStage.Closing
    LaunchedEffect(closing) {
        if (closing) fade.animateTo(0f, tween(motion.ms(170)))
    }

    Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }) {
        // Trail layer: ghost rings of the last ~0.11 s, softened by a real blur that fades out
        // together with the motion while the rings converge.
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val r = TRAIL_BLUR_DP.dp.toPx() * (1f - converge.value)
                    renderEffect = if (r > 0.3f) BlurEffect(r, r, TileMode.Decal) else null
                }
        ) {
            val a = appear.value
            if (a <= 0.001f || converge.value >= 0.98f) return@Canvas
            val (c, radius, stroke) = ringGeometry(inset, a)
            drawGyroscope(c, radius, stroke, orbit.floatValue, converge.value, a, trail = true)
        }
        // Sharp layer: the rings right now, then the circle and the check mark.
        Canvas(Modifier.fillMaxSize()) {
            val a = appear.value
            if (a <= 0.001f) return@Canvas
            val (c, radius, stroke) = ringGeometry(inset, a)
            drawGyroscope(c, radius, stroke, orbit.floatValue, converge.value, a, trail = false)
            val ck = check.value
            if (ck > 0f) drawCheck(c, radius, stroke, ck)
        }
    }
}

private data class RingGeometry(val center: Offset, val radius: Float, val stroke: Float)

private fun DrawScope.ringGeometry(inset: Float, appear: Float): RingGeometry {
    val insetPx = inset.dp.toPx()
    val c = Offset(size.width / 2f, insetPx + (size.height - insetPx) / 2f)
    val radius = size.width * (IslandLayout.UNLOCK_RING_FRACTION / 2f) * 0.98f * mix(0.72f, 1f, appear)
    return RingGeometry(c, radius, size.width * 0.026f)
}

private fun DrawScope.drawGyroscope(
    c: Offset,
    radius: Float,
    stroke: Float,
    t: Float,
    converge: Float,
    alpha: Float,
    trail: Boolean,
) {
    if (converge >= 0.999f) {
        if (!trail) drawCircle(RingGreen.copy(alpha = alpha), radius, c, style = Stroke(stroke))
        return
    }
    val open = 1f - converge
    val samples = if (trail) 1..TRAIL_SAMPLES else 0..0
    for (ring in Rings) {
        for (k in samples) {
            val tt = t - k * TRAIL_STEP
            // A circle tilted by `tilt` out of the screen plane projects to an ellipse whose short
            // axis is cos(tilt); converging flattens the tilt to 0 → face-on circle.
            val tilt = ring.tiltAmp * sin(ring.tiltSpeed * tt + ring.phase) * open
            val minor = (radius * abs(cos(tilt))).coerceAtLeast(stroke * 0.6f)
            val spinDeg = ((ring.baseAngle + SPIN * tt) * 180f / PI.toFloat()) * open
            val fall = 1f - k / (TRAIL_SAMPLES + 1f)
            val ghost = if (k == 0) 1f else 0.62f * fall * sqrt(fall) * open
            val width = if (k == 0) stroke else stroke * (1.3f + 1.2f * k / TRAIL_SAMPLES)
            rotate(spinDeg, pivot = c) {
                drawOval(
                    color = RingGreen.copy(alpha = alpha * ghost),
                    topLeft = Offset(c.x - radius, c.y - minor),
                    size = Size(2f * radius, 2f * minor),
                    style = Stroke(width),
                )
            }
        }
    }
}

private fun DrawScope.drawCheck(c: Offset, radius: Float, stroke: Float, progress: Float) {
    val path = Path().apply {
        moveTo(c.x - 0.44f * radius, c.y + 0.04f * radius)
        lineTo(c.x - 0.12f * radius, c.y + 0.36f * radius)
        lineTo(c.x + 0.46f * radius, c.y - 0.34f * radius)
    }
    val measure = PathMeasure().apply { setPath(path, false) }
    val segment = Path()
    measure.getSegment(0f, measure.length * progress, segment, true)
    drawPath(segment, RingGreen, style = Stroke(stroke * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
