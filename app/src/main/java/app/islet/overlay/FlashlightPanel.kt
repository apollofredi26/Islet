package app.islet.overlay

import app.islet.R
import androidx.compose.ui.res.stringResource
import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Text
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ShaderBrush
import app.islet.core.IslandColors
import app.islet.overlay.halo.BeamShader
import app.islet.overlay.model.Model
import app.islet.overlay.model.Model3D
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.graphics.BlurMaskFilter
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.core.FlashlightActivity
import app.islet.core.Haptics
import app.islet.ui.theme.Fonts
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Beam width. Phone LEDs can't change their beam physically, so this is a visual setting –
 * it is remembered for the whole session.
 */
object FlashlightUi {
    val focus = mutableFloatStateOf(0.35f)
}

private const val AXIS_NONE = 0
private const val AXIS_VERTICAL = 1
private const val AXIS_HORIZONTAL = 2

/** Widest and narrowest half-angle of the beam in degrees. */
private const val WIDE_DEG = 46f
private const val NARROW_DEG = 6f

private val Lavender = Color(0xFFC9C3FF)

@Composable
private fun widthName(focus: Float) = when {
    focus < 0.18f -> stringResource(R.string.beam_very_wide)
    focus < 0.42f -> stringResource(R.string.beam_wide)
    focus < 0.66f -> stringResource(R.string.beam_medium)
    focus < 0.88f -> stringResource(R.string.beam_narrow)
    else -> stringResource(R.string.beam_spot)
}

/**
 * Expanded flashlight: a 3D torch that throws a real cone of light through dusty air.
 * Swipe up/down = brightness (real torch strength levels), left/right = beam width,
 * tap the button or the torch = off. The direction is locked per swipe, and the panel claims touches before
 * the island's own swipe handling sees them.
 */
@Composable
fun FlashlightPanel(a: FlashlightActivity) {
    val cb = LocalIslandCallbacks.current
    val context = LocalContext.current
    val current by rememberUpdatedState(a)
    val hasLevels = a.maxLevel > 1
    var brightness by remember { mutableFloatStateOf(if (hasLevels) a.level / a.maxLevel.toFloat() else 1f) }
    var axis by remember { mutableIntStateOf(AXIS_NONE) }
    var lastLevel by remember { mutableIntStateOf(a.level) }
    var focus by FlashlightUi.focus
    LaunchedEffect(a.level, a.maxLevel) {
        if (axis != AXIS_VERTICAL && hasLevels) brightness = a.level / a.maxLevel.toFloat()
    }

    // Switching on: the button goes down, the light flickers once and stands.
    val press = remember { Animatable(1f) }
    val lit = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(260)
        launch { press.animateTo(0f, spring(0.5f, 500f)) }
        lit.animateTo(0.85f, tween(45))
        lit.animateTo(0.25f, tween(70))
        lit.animateTo(1f, spring(0.6f, 190f))
    }
    var powerPressed by remember { mutableStateOf(false) }
    // The torch leans into a sideways swipe.
    val lean by animateFloatAsState(if (axis == AXIS_HORIZONTAL) (0.5f - focus) * 0.10f else 0f, spring(0.45f, 130f), label = "lean")
    val seconds = rememberSeconds()
    // The plain symbol is shorter than the torch, so it stands a little deeper in its socket.
    val drop = if (LocalPlain.current || Build.VERSION.SDK_INT < 33) FLAT_DROP else 0f
    val beam = if (LocalPlain.current) null else remember { TorchBeam.create() }

    val b by animateFloatAsState(brightness, spring(0.85f, 260f), label = "beam-b")
    val f by animateFloatAsState(focus, spring(0.78f, 260f), label = "beam-f")
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(0.72f, 130f)) }
    val brightAlpha by animateFloatAsState(if (axis == AXIS_VERTICAL && hasLevels) 1f else 0f, tween(200), label = "b-label")
    val widthAlpha by animateFloatAsState(if (axis == AXIS_HORIZONTAL) 1f else 0f, tween(200), label = "w-label")
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontFamily = Fonts.IslandNumbers, fontWeight = FontWeight.SemiBold)
    val brightLabel = measurer.measure(stringResource(R.string.percent, (brightness * 100).roundToInt()), labelStyle)
    val widthLabel = measurer.measure(widthName(focus), labelStyle)

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(hasLevels) {
                awaitEachGesture {
                    // Initial pass = before the island underneath (swipe to dismiss, tap) sees it.
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    down.consume()
                    powerPressed = size.height - down.position.y < (POWER_INSET + POWER_HEIGHT + 4f).dp.toPx()
                    var total = Offset.Zero
                    var locked = AXIS_NONE
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                val torch = change.position.y > size.height * 0.62f && abs(change.position.x - size.width / 2f) < size.width * 0.24f
                                if (locked == AXIS_NONE && (powerPressed || torch)) {
                                    Haptics.click(context)
                                    current.turnOff()
                                }
                                break
                            }
                            val delta = change.positionChange()
                            change.consume()
                            total += delta
                            if (locked == AXIS_NONE && total.getDistance() > viewConfiguration.touchSlop) {
                                // Whoever starts to swipe on the button wants more or less light, not none.
                                powerPressed = false
                                locked = if (abs(total.y) > abs(total.x)) AXIS_VERTICAL else AXIS_HORIZONTAL
                                axis = locked
                            }
                            when (locked) {
                                AXIS_VERTICAL -> if (hasLevels) {
                                    brightness = (brightness - delta.y / (size.height * 0.5f)).coerceIn(0.04f, 1f)
                                    val level = ceil(brightness * current.maxLevel).toInt().coerceIn(1, current.maxLevel)
                                    if (level != lastLevel) {
                                        lastLevel = level
                                        current.setLevel(level)
                                        Haptics.tick(context)
                                    }
                                }
                                AXIS_HORIZONTAL -> {
                                    val before = focus
                                    // Swipe right = wider beam, swipe left = narrower.
                                    focus = (focus - delta.x / (size.width * 0.6f)).coerceIn(0f, 1f)
                                    if ((before * 8).toInt() != (focus * 8).toInt()) Haptics.tick(context)
                                }
                            }
                            if (locked != AXIS_NONE) cb.onInteraction()
                        }
                    } finally {
                        axis = AXIS_NONE
                        powerPressed = false
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val g = geometry(b, f, appear.value, drop)
            val light = (0.30f + 0.70f * b) * lit.value
            if (beam != null) {
                beam.draw(this, g.apex, seconds.floatValue, rad(g.halfDeg), light, g.reach / density * 1.30f)
            } else {
                drawCone(g, light)
            }
        }
        Canvas(Modifier.fillMaxSize()) { drawSocket() }
        Model3D(
            Model.Torch, Color(IslandColors.Lavender), Icons.Rounded.FlashlightOn,
            // Whatever is below the opening is inside of the button.
            Modifier.fillMaxSize().drawWithContent { clipRect(bottom = opening().y + SOCKET_RY.dp.toPx()) { this@drawWithContent.drawContent() } }
                .wrapContentSize(Alignment.BottomCenter).padding(bottom = (TORCH_BOTTOM - drop).dp).size((TORCH_UNIT * 2.3f).dp),
            unit = 1f / 2.3f,
        ) { t ->
            val v = appear.value
            // The head turns like a focus ring while the beam gets narrower.
            yaw = 0.35f + f * 2.4f + (1f - v) * 3f
            pitch = TORCH_PITCH
            roll = lean + 0.008f * sin(t * 1.1f)
            // It turns in its socket and not around its middle.
            x = -0.95f * cos(TORCH_PITCH) * sin(roll)
            y = TORCH_CENTER - (1f - v) * 1.5f
            p0 = ((0.25f + 0.75f * b) * lit.value).coerceIn(0f, 1f)
            p1 = press.value
            glow = 0.18f + 0.25f * p0
        }
        Canvas(Modifier.fillMaxSize()) {
            drawIndicators(geometry(b, f, appear.value, drop), b, appear.value, brightLabel, brightAlpha, widthLabel, widthAlpha)
        }
        PowerButton(powerPressed, { lit.value * (0.30f + 0.70f * b) }) { current.turnOff() }
    }
}

/**
 * The button below the torch (dp). Its lower corners follow the corners of the panel. In the middle its upper edge
 * rises into a socket, and the torch runs into it.
 */
private const val POWER_INSET = 10f
private const val POWER_HEIGHT = 58f
private const val POWER_CORNER = 20f
private const val SOCKET_RISE = 12f
private const val SOCKET_RX = 19f

/** As flat as the end of the torch, seen from the same height. */
private const val SOCKET_RY = 8.6f

/** How far the edge takes to rise to the socket. */
private const val SOCKET_SLOPE = 42f

/** Middle of the opening. */
private fun DrawScope.opening() = Offset(size.width / 2f, size.height - (POWER_INSET + POWER_HEIGHT + SOCKET_RISE).dp.toPx())

/** The inside of the socket and the rim behind the torch. */
private fun DrawScope.drawSocket() {
    val c = opening()
    val rx = SOCKET_RX.dp.toPx()
    val ry = SOCKET_RY.dp.toPx()
    val at = Offset(c.x - rx, c.y - ry)
    val box = Size(2f * rx, 2f * ry)
    drawOval(Brush.verticalGradient(listOf(Color(0xFF2B2748), Color(0xFF050409)), at.y, at.y + box.height), at, box)
    drawArc(Color(0xFFCFC7FF).copy(alpha = 0.55f), 180f, 180f, false, at, box, style = Stroke(1.2.dp.toPx()))
}

/** Outline of the button in front of the torch. */
private fun DrawScope.powerShape(path: Path): Path {
    val c = opening()
    val left = POWER_INSET.dp.toPx()
    val right = size.width - left
    val bottom = size.height - left
    val top = bottom - POWER_HEIGHT.dp.toPx()
    val corner = POWER_CORNER.dp.toPx()
    // The same centre as the corner of the panel.
    val low = min(size.width * 0.22f - left, bottom - top - corner)
    val rx = SOCKET_RX.dp.toPx()
    val ry = SOCKET_RY.dp.toPx()
    val slope = SOCKET_SLOPE.dp.toPx()
    path.reset()
    path.moveTo(left, top + corner)
    path.arcTo(Rect(left, top, left + 2f * corner, top + 2f * corner), 180f, 90f, false)
    path.lineTo(c.x - rx - slope, top)
    path.cubicTo(c.x - rx - slope * 0.42f, top, c.x - rx, top - (top - c.y) * 0.15f, c.x - rx, c.y)
    // The front of the rim, below the torch.
    path.arcTo(Rect(c.x - rx, c.y - ry, c.x + rx, c.y + ry), 180f, -180f, false)
    path.cubicTo(c.x + rx, top - (top - c.y) * 0.15f, c.x + rx + slope * 0.42f, top, c.x + rx + slope, top)
    path.lineTo(right - corner, top)
    path.arcTo(Rect(right - 2f * corner, top, right, top + 2f * corner), 270f, 90f, false)
    path.lineTo(right, bottom - low)
    path.arcTo(Rect(right - 2f * low, bottom - 2f * low, right, bottom), 0f, 90f, false)
    path.lineTo(left + low, bottom)
    path.arcTo(Rect(left, bottom - 2f * low, left + 2f * low, bottom), 90f, 90f, false)
    path.close()
    return path
}

/** Only the look of a button: the touches of the panel are all handled in one place. [light] = how bright the torch shines. */
@Composable
private fun BoxScope.PowerButton(pressed: Boolean, light: () -> Float, turnOff: () -> Unit) {
    val said = stringResource(R.string.torch_off)
    val push by animateFloatAsState(if (pressed) 1f else 0f, spring(0.5f, 700f), label = "power")
    val path = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        val shape = powerShape(path)
        val c = opening()
        val top = c.y + SOCKET_RISE.dp.toPx()
        val bottom = size.height - POWER_INSET.dp.toPx()
        val l = light().coerceIn(0f, 1f)
        val dark = 0.45f * push
        drawPath(shape, Brush.verticalGradient(listOf(lerp(Color(0xFF4A4378), Color.Black, dark), lerp(Color(0xFF332E57), Color.Black, dark), lerp(Color(0xFF1F1C35), Color.Black, dark)), c.y, bottom))
        // The light runs down from the torch and spreads.
        clipPath(shape) {
            drawRect(Brush.radialGradient(listOf(Color(0xFFD9D1FF).copy(alpha = 0.50f * l), Color(0xFF9C8CFF).copy(alpha = 0.20f * l), Color.Transparent), Offset(c.x, c.y + SOCKET_RY.dp.toPx()), size.width * 0.44f), Offset(0f, c.y - 20.dp.toPx()), Size(size.width, bottom - c.y + 20.dp.toPx()))
        }
        val edge = Stroke(1.2.dp.toPx())
        drawPath(shape, Brush.verticalGradient(0f to Color(0xFFE6E0FF).copy(alpha = 0.75f), 0.30f to Color(0xFFCFC7FF).copy(alpha = 0.28f), 1f to Color(0xFFCFC7FF).copy(alpha = 0.05f), startY = c.y, endY = top + (bottom - top) * 0.8f), style = edge)
    }
    Row(
        Modifier.align(Alignment.BottomCenter).padding(bottom = POWER_INSET.dp).fillMaxWidth().height(POWER_HEIGHT.dp).rise(2)
            .graphicsLayer { scaleX = 1f - 0.05f * push; scaleY = 1f - 0.05f * push; alpha = 1f - 0.25f * push }
            .clearAndSetSemantics { contentDescription = said; role = Role.Button; onClick { turnOff(); true } },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        // Drawn, so that its line is as strong as the letters next to it.
        Canvas(Modifier.size(19.dp)) {
            val stroke = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
            val s = size.width / 2f - stroke.width
            val y = size.height / 2f + s * 0.10f
            drawArc(Color.White, -90f + 40f, 280f, false, Offset(size.width / 2f - s, y - s), Size(2f * s, 2f * s), style = stroke)
            drawLine(Color.White, Offset(size.width / 2f, y - s * 1.24f), Offset(size.width / 2f, y - s * 0.14f), stroke.width, StrokeCap.Round)
        }
        Spacer(Modifier.width(9.dp))
        Text(stringResource(R.string.torch_off_short), style = Label.copy(fontSize = 16.sp), color = Color.White, maxLines = 1)
    }
}

/** dp per model unit, distance from the lower edge and tilt towards the viewer. */
private const val TORCH_UNIT = 63f
private const val TORCH_BOTTOM = 52f
private const val TORCH_PITCH = 0.50f

private const val FLAT_DROP = 17f

/** Moves the torch down inside its box so the lens stays clear of the upper edge. */
private const val TORCH_CENTER = 0.02f

/** Height of the lens above the centre of the model (units), before the tilt. */
private const val LENS = 0.76f

private class Geometry(val apex: Offset, val radius: Float, val reach: Float, val halfDeg: Float, val maxVisibleDeg: Float)

private fun DrawScope.geometry(brightness: Float, focus: Float, appear: Float, drop: Float): Geometry {
    val w = size.width
    val unit = TORCH_UNIT.dp.toPx()
    // While the torch rises into place, light and scale rise with it.
    val centerY = size.height - (TORCH_BOTTOM - drop).dp.toPx() - unit * 1.15f - (TORCH_CENTER - (1f - appear) * 1.5f) * unit
    val apex = Offset(w / 2f, centerY - LENS * cos(TORCH_PITCH) * unit)
    // The arc (and the sun next to it) must stay inside the panel at every width, otherwise a
    // wider beam would only grow outside the visible area.
    val sideRoom = w / 2f - 18.dp.toPx()
    val topRoom = (apex.y - 30.dp.toPx()).coerceAtLeast(40.dp.toPx())
    val rWide = min(sideRoom / sin(rad(WIDE_DEG + 8f)), topRoom)
    // A focused beam throws further, a wide one stays closer – like a real torch.
    val r = mix(rWide, topRoom, focus) * mix(0.88f, 1f, brightness) * mix(0.6f, 1f, appear)
    return Geometry(
        apex = apex, radius = r, reach = (r - 6.dp.toPx()).coerceAtLeast(1f), halfDeg = mix(WIDE_DEG, NARROW_DEG, focus),
        // Largest angle at radius r that is still inside the panel.
        maxVisibleDeg = if (r > sideRoom) deg(asin(sideRoom / r)) else 80f,
    )
}

/** The cone of light, see [BeamShader]. */
private class TorchBeam private constructor(private val program: Any) {
    fun draw(scope: DrawScope, apex: Offset, time: Float, half: Float, light: Float, reachDp: Float) {
        if (Build.VERSION.SDK_INT < 33) return
        val (shader, brush) = program as BeamProgram
        shader.setFloatUniform("uApex", apex.x, apex.y)
        shader.setFloatUniform("uDp", scope.density)
        shader.setFloatUniform("uTime", time)
        shader.setFloatUniform("uHalf", half)
        shader.setFloatUniform("uLight", light)
        shader.setFloatUniform("uReach", reachDp)
        with(scope) { drawRect(brush) }
    }

    companion object {
        fun create(): TorchBeam? {
            if (Build.VERSION.SDK_INT < 33) return null
            return runCatching {
                val shader = RuntimeShader(BeamShader.SOURCE)
                TorchBeam(BeamProgram(shader, ShaderBrush(shader)))
            }.onFailure { Log.e("Islet", "Beam shader", it) }.getOrNull()
        }
    }
}

@RequiresApi(33)
private data class BeamProgram(val shader: RuntimeShader, val brush: ShaderBrush)

private fun deg(rad: Float) = rad * 180f / PI.toFloat()
private fun rad(deg: Float) = deg * PI.toFloat() / 180f

/** Plain cone for Android versions without runtime shaders. */
private fun DrawScope.drawCone(g: Geometry, light: Float) {
    val cone = Path().apply {
        // It leaves the lens over its whole width.
        val lens = min(19.dp.toPx(), g.reach * sin(rad(g.halfDeg)))
        val top = g.apex.y + 4.dp.toPx()
        moveTo(g.apex.x + lens, top)
        lineTo(g.apex.x - lens, top)
        arcTo(Rect(g.apex, g.reach), -90f - g.halfDeg, 2f * g.halfDeg, false)
        close()
    }
    drawPath(cone, Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f * light), Lavender.copy(alpha = 0.4f * light), Color.Transparent), g.apex, g.reach))
}

private fun DrawScope.drawIndicators(
    g: Geometry,
    brightness: Float,
    appear: Float,
    brightLabel: TextLayoutResult,
    brightAlpha: Float,
    widthLabel: TextLayoutResult,
    widthAlpha: Float,
) {
    val w = size.width
    val apex = g.apex
    val r = g.radius
    val halfDeg = g.halfDeg
    // ---- Indicators ----------------------------------------------------------------------------
    val dotsDeg = min(WIDE_DEG + 4f, g.maxVisibleDeg - 3f)
    var d = -dotsDeg
    while (d <= dotsDeg + 0.01f) {
        val a = rad(d - 90f)
        drawCircle(Color.White.copy(alpha = 0.32f * appear), 1.1.dp.toPx(), Offset(apex.x + cos(a) * r, apex.y + sin(a) * r))
        d += 3.2f
    }
    drawArc(
        color = Lavender.copy(alpha = 0.22f * appear),
        startAngle = -90f - halfDeg,
        sweepAngle = 2f * halfDeg,
        useCenter = false,
        topLeft = Offset(apex.x - r, apex.y - r),
        size = Size(2f * r, 2f * r),
        style = Stroke(7.dp.toPx(), cap = StrokeCap.Round),
    )
    drawArc(
        color = Color.White.copy(alpha = 0.92f * appear),
        startAngle = -90f - halfDeg,
        sweepAngle = 2f * halfDeg,
        useCenter = false,
        topLeft = Offset(apex.x - r, apex.y - r),
        size = Size(2f * r, 2f * r),
        style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round),
    )

    // Brightness sun just right of the arc's end, kept inside the panel.
    val sunDeg = min(halfDeg + 11f, g.maxVisibleDeg)
    val sunA = rad(sunDeg - 90f)
    val sun = Offset(apex.x + cos(sunA) * r, apex.y + sin(sunA) * r)
    val sunAlpha = (0.55f + 0.45f * brightness) * appear
    drawCircle(Color.White.copy(alpha = sunAlpha), 3.dp.toPx(), sun, style = Stroke(1.4.dp.toPx()))
    for (i in 0 until 8) {
        val ra = rad(i * 45f)
        val inner = 5.dp.toPx()
        val outer = inner + (1.5f + 2.5f * brightness).dp.toPx()
        drawLine(
            Color.White.copy(alpha = sunAlpha),
            Offset(sun.x + cos(ra) * inner, sun.y + sin(ra) * inner),
            Offset(sun.x + cos(ra) * outer, sun.y + sin(ra) * outer),
            strokeWidth = 1.3.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    if (brightAlpha > 0.01f) {
        val x = (sun.x - brightLabel.size.width / 2f).coerceIn(6.dp.toPx(), w - brightLabel.size.width - 6.dp.toPx())
        drawText(brightLabel, topLeft = Offset(x, sun.y - 12.dp.toPx() - brightLabel.size.height), alpha = brightAlpha)
    }
    if (widthAlpha > 0.01f) {
        val y = (apex.y - r - 10.dp.toPx() - widthLabel.size.height).coerceAtLeast(4.dp.toPx())
        drawText(widthLabel, topLeft = Offset(apex.x - widthLabel.size.width / 2f, y), alpha = widthAlpha)
    }
}
