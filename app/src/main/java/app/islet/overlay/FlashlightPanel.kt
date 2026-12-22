package app.islet.overlay

import app.islet.R
import androidx.compose.ui.res.stringResource
import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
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
 * tap the torch = off. The direction is locked per swipe, and the panel claims touches before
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
    // The torch leans into a sideways swipe.
    val lean by animateFloatAsState(if (axis == AXIS_HORIZONTAL) (0.5f - focus) * 0.30f else 0f, spring(0.45f, 130f), label = "lean")
    val seconds = rememberSeconds()
    val beam = remember { TorchBeam.create() }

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
                    var total = Offset.Zero
                    var locked = AXIS_NONE
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                if (locked == AXIS_NONE && change.position.y > size.height * 0.66f) {
                                    Haptics.click(context)
                                    current.turnOff()
                                }
                                break
                            }
                            val delta = change.positionChange()
                            change.consume()
                            total += delta
                            if (locked == AXIS_NONE && total.getDistance() > viewConfiguration.touchSlop) {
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
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val g = geometry(b, f, appear.value)
            val light = (0.30f + 0.70f * b) * lit.value
            if (beam != null) {
                beam.draw(this, g.apex, seconds.floatValue, rad(g.halfDeg), light, g.reach / density * 1.30f)
            } else {
                drawCone(g, light)
            }
        }
        Model3D(
            Model.Torch, Color(IslandColors.Lavender), Icons.Rounded.FlashlightOn,
            Modifier.align(Alignment.BottomCenter).padding(bottom = TORCH_BOTTOM.dp).size((TORCH_UNIT * 2.3f).dp),
            unit = 1f / 2.3f,
        ) { t ->
            val v = appear.value
            // The head turns like a focus ring while the beam gets narrower.
            yaw = 0.35f + f * 2.4f + (1f - v) * 3f
            pitch = TORCH_PITCH
            roll = lean + 0.012f * sin(t * 1.1f)
            y = TORCH_CENTER - (1f - v) * 1.5f
            p0 = ((0.25f + 0.75f * b) * lit.value).coerceIn(0f, 1f)
            p1 = press.value
            glow = 0.18f + 0.25f * p0
        }
        Canvas(Modifier.fillMaxSize()) {
            drawIndicators(geometry(b, f, appear.value), b, appear.value, brightLabel, brightAlpha, widthLabel, widthAlpha)
        }
    }
}

/** dp per model unit, distance from the lower edge and tilt towards the viewer. */
private const val TORCH_UNIT = 63f
private const val TORCH_BOTTOM = 8f
private const val TORCH_PITCH = 0.50f

/** Moves the torch down inside its box so the lens stays clear of the upper edge. */
private const val TORCH_CENTER = 0.02f

/** Height of the lens above the centre of the model (units), before the tilt. */
private const val LENS = 0.76f

private class Geometry(val apex: Offset, val radius: Float, val reach: Float, val halfDeg: Float, val maxVisibleDeg: Float)

private fun DrawScope.geometry(brightness: Float, focus: Float, appear: Float): Geometry {
    val w = size.width
    val unit = TORCH_UNIT.dp.toPx()
    // While the torch rises into place, light and scale rise with it.
    val centerY = size.height - TORCH_BOTTOM.dp.toPx() - unit * 1.15f - (TORCH_CENTER - (1f - appear) * 1.5f) * unit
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
        moveTo(g.apex.x, g.apex.y)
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
