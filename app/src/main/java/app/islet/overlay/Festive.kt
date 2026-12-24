package app.islet.overlay

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.islet.core.IslandScene
import app.islet.core.Season
import app.islet.core.contentKey
import app.islet.core.UnlockAlert
import app.islet.data.SettingsStore
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** What the season changes: the objects of the alerts, and the snow and lights on the island. */
data class Festive(val objects: Boolean, val decor: Boolean) {
    companion object {
        val None = Festive(objects = false, decor = false)
    }
}

internal val LocalFestive = staticCompositionLocalOf { Festive.None }

/** Looks at the calendar with every new [scene]. */
@Composable
internal fun rememberFestive(scene: IslandScene): Festive {
    val s by SettingsStore.state.collectAsState()
    val now = remember(scene) { Season.isChristmas() }
    return if (now) Festive(objects = s.christmas, decor = s.christmasDecor) else Festive.None
}

/** Outline of the island in px. Stretched, its corners are no quarter circles any more, and each one is different. */
internal class Rim(val rect: Rect, val topLeft: Size, val topRight: Size, val bottomRight: Size, val bottomLeft: Size)

private fun random(seed: Int): Float = (sin(seed * 127.1f + 11.7f) * 43758.547f).let { it - floor(it) }

private fun smooth(from: Float, to: Float, v: Float): Float = ((v - from) / (to - from)).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

private val Bulbs = listOf(Color(0xFFFF2E22), Color(0xFF22D458), Color(0xFFFFB52E), Color(0xFF2F7BFF))

/** Snow on top of the island and a string of lights along its lower edge. */
@Composable
internal fun IslandDecor(scene: IslandScene, modifier: Modifier, rim: DrawScope.() -> Rim) {
    // The lights twinkle while something happens and for a moment afterwards. Then they simply glow,
    // so the resting island is not drawn again and again.
    val resting = scene is IslandScene.Idle || scene is IslandScene.Compact || scene is IslandScene.Hidden
    var lively by remember { mutableStateOf(true) }
    LaunchedEffect(scene.contentKey(), resting) {
        lively = true
        if (resting) {
            delay(9_000)
            lively = false
        }
    }
    val seconds = rememberSeconds(lively)
    val snow = remember { Path() }
    val wire = remember { Path() }
    val bulb = remember {
        // One unit wide to each side, hanging down from the origin.
        Path().apply {
            moveTo(-0.52f, 0f)
            cubicTo(-0.70f, 0.35f, -1.0f, 0.62f, -1.0f, 1.18f)
            cubicTo(-1.0f, 1.95f, -0.42f, 2.35f, 0f, 3.05f)
            cubicTo(0.42f, 2.35f, 1.0f, 1.95f, 1.0f, 1.18f)
            cubicTo(1.0f, 0.62f, 0.70f, 0.35f, 0.52f, 0f)
            close()
        }
    }
    Canvas(modifier) {
        val r = rim()
        if (r.rect.width < 8f) return@Canvas
        lights(r, seconds.floatValue, wire, bulb)
        snowCap(r, seconds.floatValue, snow)
    }
}

/** Snow that has settled on the upper edge: thick in the middle, thin where the corners fall away, with a soft drooping lower side. */
private fun DrawScope.snowCap(rim: Rim, time: Float, path: Path) {
    val b = rim.rect
    val dp = density
    val cx = b.center.x
    val steps = (b.width / (1.6f * dp)).toInt().coerceIn(40, 260)
    val high = min(5.2f * dp, b.top * 0.62f)
    // How far into the corner, 0..1, and which one.
    fun corner(x: Float) = max(max((b.left + rim.topLeft.width - x) / rim.topLeft.width, (x - b.right + rim.topRight.width) / rim.topRight.width), 0f).coerceAtMost(1f)
    fun edge(x: Float) = b.top + (if (x < cx) rim.topLeft else rim.topRight).height * (1f - sqrt(1f - corner(x).let { it * it }))
    fun lies(x: Float) = smooth(0.90f, 0.30f, corner(x))
    fun up(x: Float): Float {
        val u = (x - cx) / dp
        return high * lies(x).pow(0.8f) * (0.74f + 0.15f * sin(u * 0.093f + 0.8f) + 0.08f * sin(u * 0.231f + 2.1f) + 0.04f * sin(u * 0.61f + 0.4f))
    }
    fun down(x: Float): Float {
        val u = (x - cx) / dp
        // It droops here and there, never twice the same.
        val at = floor(u / 9f).toInt()
        var droop = 0f
        for (k in at - 1..at + 1) {
            val d = (u - (k + 0.15f + 0.70f * random(k + 200)) * 9f) / (2.0f + 2.4f * random(k + 300))
            droop = max(droop, (0.3f + 3.6f * random(k + 400).pow(1.6f)) * kotlin.math.exp(-d * d))
        }
        return dp * lies(x) * (0.9f + droop)
    }
    fun trace(top: (Float) -> Float, bottom: (Float) -> Float) {
        path.reset()
        val from = b.left + rim.topLeft.width * 0.10f
        val to = b.right - rim.topRight.width * 0.10f
        for (i in 0..steps) (from + (to - from) * i / steps).let { x -> if (i == 0) path.moveTo(x, top(x)) else path.lineTo(x, top(x)) }
        for (i in steps downTo 0) (from + (to - from) * i / steps).let { x -> path.lineTo(x, bottom(x)) }
        path.close()
    }
    trace({ edge(it) - up(it) }, { edge(it) + down(it) })
    drawPath(path, Brush.verticalGradient(0f to Color.White, 0.50f to Color(0xFFF1F6FF), 0.80f to Color(0xFFC9DAF4), 1f to Color(0xFF93B1DE), startY = b.top - high, endY = b.top + 4.2f * dp))
    // The crest catches the light.
    trace({ edge(it) - up(it) * 0.94f }, { edge(it) - up(it) * 0.45f })
    drawPath(path, Color.White.copy(alpha = 0.75f))
    // A few crystals glint.
    for (i in 0 until 9) {
        val x = cx + (random(i * 3 + 1) - 0.5f) * (b.width - (rim.topLeft.width + rim.topRight.width) * 0.45f)
        val glint = max(0f, sin(time * (1.3f + random(i)) + i * 2.4f)).pow(6f)
        if (glint > 0.02f) star(Offset(x, edge(x) - up(x) * (0.15f + 0.6f * random(i + 40))), 2.6f * dp * (0.6f + 0.4f * random(i + 9)), Color(0xFF6FA8FF).copy(alpha = 0.9f * glint))
    }
}

/** Four thin rays with a bright middle. */
private fun DrawScope.star(c: Offset, reach: Float, color: Color) {
    if (reach < 0.5f) return
    softLight(listOf(color, color.copy(alpha = 0f)), c, reach * 0.62f)
    for (k in 0 until 2) {
        val d = if (k == 0) Offset(reach, 0f) else Offset(0f, reach)
        drawLine(Brush.linearGradient(listOf(color.copy(alpha = 0f), color, color.copy(alpha = 0f)), c - d, c + d), c - d, c + d, reach * 0.14f, StrokeCap.Round)
    }
}

/** Length of a quarter of an ellipse, near enough. */
private fun arc(r: Size): Float = PI.toFloat() / 2f * sqrt((r.width * r.width + r.height * r.height) / 2f).coerceAtLeast(0.5f)

/** Coloured bulbs on a wire that follows the lower edge from one side to the other. */
private fun DrawScope.lights(rim: Rim, time: Float, wire: Path, bulb: Path) {
    val b = rim.rect
    val dp = density
    val gap = (13f + 7f * smooth(130f, 380f, b.width / dp)) * dp
    val cx = b.center.x
    // Point on the outline [d] px away from the middle of the lower edge, and the direction outwards.
    fun at(d: Float, side: Float): Pair<Offset, Offset> {
        val r = if (side < 0f) rim.bottomLeft else rim.bottomRight
        val flat = max(b.width / 2f - r.width, 0f)
        val arc = arc(r)
        return when {
            d <= flat -> Offset(cx + side * d, b.bottom) to Offset(0f, 1f)
            d <= flat + arc -> {
                val a = (d - flat) / arc * PI.toFloat() / 2f
                val n = Offset(side * sin(a) * r.height, cos(a) * r.width)
                Offset(cx + side * (flat + r.width * sin(a)), b.bottom - r.height * (1f - cos(a))) to n / n.getDistance().coerceAtLeast(0.001f)
            }
            else -> Offset(cx + side * b.width / 2f, b.bottom - r.height - (d - flat - arc)) to Offset(side, 0f)
        }
    }
    // Up to the middle of both sides.
    val end = listOf(rim.bottomLeft, rim.bottomRight).minOf { max(b.width / 2f - it.width, 0f) + arc(it) + max(b.height / 2f - it.height, 0f) } - 3f * dp
    if (end < gap) return
    wire.reset()
    val parts = 90
    for (i in -parts..parts) {
        val d = abs(i) / parts.toFloat() * end
        val (p, n) = at(d, if (i < 0) -1f else 1f)
        val f = d / gap
        val sag = 1f - (2f * (f - floor(f)) - 1f).let { it * it }
        val q = p + n * ((0.7f + 1.5f * sag) * dp)
        if (i == -parts) wire.moveTo(q.x, q.y) else wire.lineTo(q.x, q.y)
    }
    drawPath(wire, Color(0xFF0D3A20), style = Stroke(1.5f * dp, cap = StrokeCap.Round))
    drawPath(wire, Color(0xFF3C8F5C), style = Stroke(0.6f * dp, cap = StrokeCap.Round))
    val count = floor(end / gap).toInt()
    for (k in -count..count) {
        val (p, n) = at(abs(k) * gap, if (k < 0) -1f else 1f)
        val hang = (n + Offset(0f, 0.75f)).let { it / it.getDistance() }
        val color = Bulbs[(k % 4 + 4) % 4]
        val on = 0.62f + 0.38f * sin(time * 2.7f + k * 2.3f)
        val foot = p + n * (0.9f * dp)
        val middle = foot + hang * (4.6f * dp)
        softLight(listOf(color.copy(alpha = 0.60f * on), color.copy(alpha = 0.18f * on), Color.Transparent), middle, 10f * dp)
        val turn = -Math.toDegrees(kotlin.math.atan2(hang.x.toDouble(), hang.y.toDouble())).toFloat()
        withTransform({
            translate(foot.x, foot.y)
            rotate(turn, Offset.Zero)
        }) {
            drawRoundRect(Color(0xFF134A2A), Offset(-1.25f * dp, -0.6f * dp), Size(2.5f * dp, 2.4f * dp), CornerRadius(0.7f * dp))
            val w = 1.95f * dp
            withTransform({
                translate(0f, 1.5f * dp)
                scale(w, w, Offset.Zero)
            }) {
                drawPath(
                    bulb,
                    Brush.radialGradient(
                        0f to lerp(color, Color.White, 0.25f + 0.60f * on), 0.45f to lerp(color, Color.White, 0.10f + 0.12f * on), 1f to lerp(Color.Black, color, 0.45f + 0.45f * on),
                        center = Offset(-0.12f, 1.25f), radius = 1.95f,
                    ),
                )
                // Reflection on the glass.
                drawOval(Color.White.copy(alpha = 0.75f), Offset(-0.62f, 0.62f), Size(0.34f, 0.72f))
            }
        }
    }
}

// ---- Falling snow ---------------------------------------------------------------------------------------------------

/** Real crystals have six arms with branches. Drawn once, then only turned and moved. */
private val Crystals: List<ImageBitmap> by lazy {
    List(4) { kind ->
        val size = 96
        val image = ImageBitmap(size, size)
        val canvas = Canvas(image)
        val c = size / 2f
        fun draw(color: Color, extra: Float) {
            val paint = Paint().apply { this.color = color; style = PaintingStyle.Stroke; strokeCap = StrokeCap.Round; isAntiAlias = true }
            for (arm in 0 until 6) {
                val a = arm * PI.toFloat() / 3f
                fun p(along: Float, across: Float) = Offset(c + (cos(a) * along - sin(a) * across) * c, c + (sin(a) * along + cos(a) * across) * c)
                paint.strokeWidth = 4.2f + extra
                canvas.drawLine(p(0f, 0f), p(0.88f, 0f), paint)
                paint.strokeWidth = 3.2f + extra
                for (branch in 0 until 2 + kind % 2) {
                    val from = 0.34f + 0.20f * branch
                    val long = (0.26f - 0.055f * branch) * (if (kind < 2) 1f else 0.78f)
                    for (side in listOf(-1f, 1f)) canvas.drawLine(p(from, 0f), p(from + long * 0.62f, side * long), paint)
                }
                if (kind >= 2) {
                    // A plate in the middle.
                    val b = (arm + 1) * PI.toFloat() / 3f
                    canvas.drawLine(p(0.24f, 0f), Offset(c + cos(b) * 0.24f * c, c + sin(b) * 0.24f * c), paint)
                }
            }
        }
        // A thin blue seam keeps them visible on white.
        draw(Color(0xFF5C86C8).copy(alpha = 0.55f), 3.2f)
        draw(Color.White, 0f)
        image
    }
}

/** Snow around the island while an alert is on. Behind it and above the app, thinning out towards the bottom. */
@Composable
internal fun SnowFall(scene: IslandScene, modifier: Modifier) {
    val alert = (scene as? IslandScene.Alert)?.entry?.alert
    val falling = alert != null && !(alert is UnlockAlert && alert.stage == app.islet.core.UnlockStage.Scanning)
    val amount by animateFloatAsState(if (falling) 1f else 0f, tween(if (falling) 700 else 1_500), label = "snow")
    if (amount <= 0.004f) return
    val seconds = rememberSeconds()
    Canvas(modifier) {
        val t = seconds.floatValue + 20f
        val dp = density
        val flakes = 58
        for (i in 0 until flakes) {
            // Near ones are larger and faster.
            val near = (i + 0.5f) / flakes
            val depth = near * near
            val span = size.height + 30f * dp
            val y = (random(i) * span + t * (20f + 52f * depth) * dp) % span - 15f * dp
            val drift = sin(t * (0.5f + 0.6f * random(i + 7)) + i) * (5f + 11f * depth) * dp
            val x = ((random(i + 100) * (size.width + 40f * dp) + t * 7f * dp * depth) % (size.width + 40f * dp)) - 20f * dp + drift
            val shown = amount * (0.45f + 0.50f * near) * smooth(size.height, size.height * 0.52f, y)
            if (shown < 0.02f) continue
            val reach = (1.3f + 6.2f * depth) * dp
            if (reach < 2.4f * dp) {
                softLight(listOf(Color.White.copy(alpha = shown), Color.White.copy(alpha = shown * 0.6f), Color.Transparent), Offset(x, y), reach * 1.25f)
            } else {
                val turn = t * (18f + 50f * random(i + 31)) * (if (i % 2 == 0) 1f else -1f)
                val tumble = 0.55f + 0.45f * abs(cos(t * (0.6f + random(i + 53)) + i))
                withTransform({
                    translate(x, y)
                    rotate(turn, Offset.Zero)
                    scale(1f, tumble, Offset.Zero)
                }) {
                    drawImage(
                        Crystals[i % Crystals.size], dstOffset = IntOffset((-reach).roundToInt(), (-reach).roundToInt()),
                        dstSize = IntSize((2f * reach).roundToInt(), (2f * reach).roundToInt()), alpha = shown, filterQuality = FilterQuality.Medium,
                    )
                }
            }
        }
    }
}

// ---- Stardust behind the sleigh ---------------------------------------------------------------------------------------

/** Glittering dust that stays behind in the air and sinks. */
@Stable
internal class Stardust {
    private val x = FloatArray(COUNT)
    private val y = FloatArray(COUNT)
    private val born = FloatArray(COUNT) { -10f }
    private var next = 0
    private var due = 0f

    /** [speed] in px per frame: the faster it flies, the more dust. */
    fun emit(at: Offset, spread: Float, time: Float, speed: Float) {
        due += (0.35f + speed * 0.10f).coerceAtMost(3.4f)
        while (due >= 1f) {
            due -= 1f
            x[next] = at.x + (random(next * 5 + 3) - 0.5f) * spread
            y[next] = at.y + (random(next * 7 + 1) - 0.5f) * spread * 0.55f
            born[next] = time - random(next) * 0.05f
            next = (next + 1) % COUNT
        }
    }

    fun DrawScope.draw(time: Float) {
        for (i in 0 until COUNT) {
            val life = 0.9f + 0.8f * random(i + 5)
            val age = (time - born[i]) / life
            if (age !in 0f..1f) continue
            val fade = (1f - age) * smooth(0f, 0.08f, age)
            val twinkle = 0.55f + 0.45f * sin(time * 19f + i * 2.7f)
            val c = Offset(x[i] - 10f * density * age, y[i] + 26f * density * age * age)
            val color = lerp(Color(0xFFFFC04A), Color(0xFFFFF4D8), random(i + 11))
            val reach = (1.6f + 4.4f * random(i + 23).pow(2.2f)) * density
            star(c, reach * (0.5f + 0.7f * twinkle), color.copy(alpha = fade * (0.35f + 0.65f * twinkle)))
        }
    }

    private companion object {
        const val COUNT = 150
    }
}
