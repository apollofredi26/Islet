package app.islet.overlay

import androidx.compose.runtime.DisposableEffect
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.islet.core.UnlockAlert
import app.islet.core.UnlockStage
import app.islet.overlay.model.Model
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private val ScanGreen = Color(0xFF4CF08A)

/**
 * Unlocking as a small scene:
 *  scanning: a hologram of a head builds up from slices of light, a plane of light runs over it,
 *  success:  the hologram flashes and implodes, a padlock snaps into its place and springs open –
 *            for a moment it is larger than the island,
 *  closing:  everything shrinks back while the island folds up.
 * Unlocking without a face (fingerprint, PIN) starts with the padlock.
 */
@Composable
internal fun UnlockHologram(alert: UnlockAlert, inset: Float) {
    val motion = LocalIslandMotion.current
    val cb = LocalIslandCallbacks.current
    val shownAt = remember { SystemClock.uptimeMillis() }
    val scanned = remember { !alert.direct }
    var padlock by remember { mutableStateOf(!scanned) }
    val build = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    val implode = remember { Animatable(0f) }
    val snap = remember { Animatable(0f) }
    val open = remember { Animatable(0f) }
    val wave = remember { Animatable(0f) }
    val close = remember { Animatable(0f) }
    val t = rememberSeconds()
    val stage = LocalHeroStage.current
    DisposableEffect(Unit) { onDispose { stage?.unlocked = false } }

    LaunchedEffect(Unit) {
        delay(motion.ms(UNLOCK_PINCH_MS - 30).toLong())
        build.animateTo(1f, tween(motion.ms(430), easing = FastOutSlowInEasing))
    }
    val recognised = alert.stage != UnlockStage.Scanning
    LaunchedEffect(recognised) {
        if (!recognised) return@LaunchedEffect
        val earliest = shownAt + motion.ms(UNLOCK_PINCH_MS + if (scanned) 430 else 40)
        val wait = earliest - SystemClock.uptimeMillis()
        if (wait > 0) delay(wait)
        if (scanned) {
            launch { flash.animateTo(1f, tween(motion.ms(110))) }
            delay(motion.ms(70).toLong())
            implode.animateTo(1f, tween(motion.ms(190), easing = FastOutLinearInEasing))
            padlock = true
        }
        launch { snap.animateTo(1f, spring(0.52f, motion.k(270f))) }
        delay(motion.ms(270).toLong())
        cb.onUnlocked()
        stage?.unlocked = true
        launch { wave.animateTo(1f, tween(motion.ms(760), easing = FastOutSlowInEasing)) }
        open.animateTo(1f, spring(0.40f, motion.k(260f)))
    }
    val closing = alert.stage == UnlockStage.Closing
    LaunchedEffect(closing) { if (closing) close.animateTo(1f, tween(motion.ms(170), easing = FastOutLinearInEasing)) }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, inset.dp.toPx() + (size.height - inset.dp.toPx()) / 2f)
            val gone = 1f - close.value
            // Viewfinder: four corners that breathe while it looks and jump inwards when it knows.
            val seen = build.value * (1f - implode.value) * gone
            if (seen > 0.01f && scanned) {
                val half = size.width * (0.395f + 0.012f * sin(t.floatValue * 4.4f)) * (1.14f - 0.14f * build.value) * (1f - 0.35f * implode.value)
                val arm = half * 0.42f
                val r = half * 0.52f
                val stroke = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round)
                for (k in 0 until 4) {
                    val sx = if (k % 2 == 0) -1f else 1f
                    val sy = if (k < 2) -1f else 1f
                    val corner = Offset(c.x + sx * half, c.y + sy * half)
                    val color = ScanGreen.copy(alpha = 0.85f * seen)
                    drawArc(color, if (k == 0) 180f else if (k == 1) 270f else if (k == 2) 90f else 0f, 90f, false,
                        Offset(if (sx < 0) corner.x else corner.x - 2f * r, if (sy < 0) corner.y else corner.y - 2f * r), Size(2f * r, 2f * r), style = stroke)
                    drawLine(color, Offset(corner.x - sx * r, corner.y), Offset(corner.x - sx * (r + arm * 0.35f), corner.y), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(corner.x, corner.y - sy * r), Offset(corner.x, corner.y - sy * (r + arm * 0.35f)), stroke.width, StrokeCap.Round)
                }
            }
            // The point where one object turns into the other.
            val spark = sin((implode.value * 0.5f + snap.value.coerceIn(0f, 1f) * 0.5f) * PI.toFloat()) * (if (scanned) 1f else 0f)
            softLight(listOf(Color.White.copy(alpha = 0.85f * spark * gone), ScanGreen.copy(alpha = 0.40f * spark * gone), Color.Transparent), c, size.width * 0.34f * spark)
            if (wave.value > 0f && wave.value < 1f) {
                for (k in 0 until 3) {
                    val f = (wave.value * 1.25f - k * 0.12f).coerceIn(0f, 1f)
                    drawCircle(ScanGreen.copy(alpha = 0.55f * (1f - f) * gone), size.width * (0.36f + 0.46f * f), c, style = Stroke((1f - f) * 3.dp.toPx() + 0.4.dp.toPx()))
                }
            }
        }
        if (!padlock) {
            Hero(Model.HeadScan, ScanGreen, Icons.Rounded.Face, HeroDock(null, inset / 2f, unit = 47f, bigUnit = 47f), Modifier.fillMaxSize(), HeroEntrance.InPlace) { time ->
                val out = implode.value
                yaw = 0.62f * sin(time * 1.55f) + out * out * 5f
                pitch = 0.07f + 0.05f * sin(time * 1.1f)
                y = 0.14f
                // Grows with the island; its dark, unscanned part must never stick out of the small pill.
                size = (1f - out * out) * (build.value * 1.5f).coerceAtMost(1f) * (1f - close.value)
                p0 = build.value
                p1 = -0.10f + 0.72f * sin(time * 2.7f)
                p2 = flash.value
                glow = 0.10f + 0.40f * flash.value
            }
        } else {
            Hero(Model.Lock, ScanGreen, Icons.Rounded.LockOpen, HeroDock(null, inset / 2f, unit = 43f, bigUnit = 43f), Modifier.fillMaxSize(), HeroEntrance.InPlace) { time ->
                val o = open.value
                // Springing open it leans towards the viewer and out of the island.
                val pop = sin(o.coerceIn(0f, 1f) * PI.toFloat())
                size = snap.value.coerceAtLeast(0f) * (1f + 0.42f * pop) * (1f - close.value)
                yaw = -0.30f + (1f - snap.value) * -4.6f + 0.22f * sin(time * 1.3f) + 0.25f * pop
                pitch = 0.14f + 0.22f * pop
                roll = -0.10f * pop
                y = 0.05f - 0.10f * o.coerceIn(0f, 1.4f)
                p0 = o.coerceIn(0f, 1.25f)
                p1 = o.coerceIn(0f, 1f)
                glow = 0.35f + 0.45f * pop
            }
        }
    }
}
