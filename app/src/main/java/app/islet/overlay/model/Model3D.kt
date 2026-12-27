package app.islet.overlay.model

import androidx.compose.ui.graphics.graphicsLayer
import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.islet.overlay.LocalPlain
import app.islet.overlay.rememberSeconds
import kotlinx.coroutines.delay

enum class Model(internal val source: String, internal val festive: Boolean = false) {
    Torch(ModelShader.TORCH), TorchSmall(ModelShader.TORCH_SMALL), Headphones(ModelShader.HEADPHONES), Buds(ModelShader.BUDS), Speaker(ModelShader.SPEAKER),
    Watch(ModelShader.WATCH), Car(ModelShader.CAR), Bell(ModelShader.BELL), Phone(ModelShader.PHONE), Moon(ModelShader.MOON),
    Plane(ModelShader.PLANE), Cell(ModelShader.CELL), Card(ModelShader.CARD), Links(ModelShader.LINKS), Waves(ModelShader.WAVES),
    Alarm(ModelShader.ALARM), Bolt(ModelShader.BOLT), Orb(ModelShader.ORB),
    Lock(ModelShader.LOCK), HeadScan(ModelShader.HEAD_SCAN), Tile(ModelShader.TILE),
    Taxi(ModelShader.TAXI), Train(ModelShader.TRAIN), Bus(ModelShader.BUS), Puck(ModelShader.PUCK),

    // Only around Christmas.
    Sleigh(ChristmasShader.SLEIGH, festive = true), FestiveBell(ChristmasShader.BELL, festive = true), FestiveMoon(ChristmasShader.MOON, festive = true),
    Candle(ChristmasShader.CANDLE, festive = true), Gift(ChristmasShader.GIFT, festive = true), Globe(ChristmasShader.GLOBE, festive = true),
    FestiveTile(ChristmasShader.TILE, festive = true),
}

/** Where a model is and what it is doing. Angles in radians, [x] / [y] in model units, p0… see [ModelShader]. */
class Pose {
    var yaw = 0f
    var pitch = 0f
    var roll = 0f
    var x = 0f
    var y = 0f
    var size = 1f
    var glow = 0.5f
    var p0 = 0f
    var p1 = 0f
    var p2 = 0f
    var p3 = 0f

    internal fun reset() {
        yaw = 0f; pitch = 0f; roll = 0f; x = 0f; y = 0f; size = 1f; glow = 0.5f
        p0 = 0f; p1 = 0f; p2 = 0f; p3 = 0f
    }
}

@RequiresApi(33)
private class Program(source: String) {
    val shader = RuntimeShader(source)
    val brush = ShaderBrush(shader)
    private var face: ImageBitmap? = null

    fun show(image: ImageBitmap) {
        if (face === image) return
        face = image
        shader.setInputShader("uFace", BitmapShader(image.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        shader.setFloatUniform("uFaceSize", image.width.toFloat(), image.height.toFloat())
    }
}

/** Something to put on a tile that has no picture. */
private val Blank: ImageBitmap by lazy { ImageBitmap(2, 2) }

internal object ModelPrograms {
    private val programs = HashMap<Model, Any?>()

    /** Compiled once per process, null where runtime shaders don't exist. */
    fun get(model: Model): Any? {
        if (Build.VERSION.SDK_INT < 33) return null
        return programs.getOrPut(model) {
            runCatching { Program(model.source) }.onFailure { Log.e("Islet", "Model $model", it) }.getOrNull()
        }
    }

    /** Like [draw], but anywhere on a large canvas: [center] in px, [unit] in px per model unit. */
    fun drawAt(scope: DrawScope, program: Any, center: Offset, unit: Float, tint: Color, time: Float, pose: Pose, face: ImageBitmap? = null) {
        if (Build.VERSION.SDK_INT < 33 || program !is Program) return
        if (face != null) program.show(face)
        with(scope) {
            val u = unit * pose.size
            if (u < 1f) return
            val c = center + Offset(pose.x, -pose.y) * unit
            // Nothing of a model reaches further than 1.6 units.
            val r = u * 1.6f
            val s = program.shader
            s.setFloatUniform("uSize", c.x * 2f, c.y * 2f)
            s.setFloatUniform("uUnit", u)
            s.setFloatUniform("uShift", 0f, 0f)
            s.setFloatUniform("uTurn", pose.yaw, pose.pitch, pose.roll)
            s.setFloatUniform("uTime", time)
            s.setFloatUniform("uP", pose.p0, pose.p1, pose.p2, pose.p3)
            s.setFloatUniform("uTint", tint.red, tint.green, tint.blue)
            s.setFloatUniform("uGlow", pose.glow)
            drawRect(program.brush, Offset(c.x - r, c.y - r), Size(2f * r, 2f * r))
        }
    }

    fun draw(scope: DrawScope, program: Any, unit: Float, tint: Color, time: Float, pose: Pose, bleed: Float) {
        if (Build.VERSION.SDK_INT < 33 || program !is Program || pose.size < 0.02f) return
        with(scope) {
            val s = program.shader
            s.setFloatUniform("uSize", size.width, size.height)
            s.setFloatUniform("uUnit", unit * pose.size)
            s.setFloatUniform("uShift", pose.x / pose.size, pose.y / pose.size)
            s.setFloatUniform("uTurn", pose.yaw, pose.pitch, pose.roll)
            s.setFloatUniform("uTime", time)
            s.setFloatUniform("uP", pose.p0, pose.p1, pose.p2, pose.p3)
            s.setFloatUniform("uTint", tint.red, tint.green, tint.blue)
            s.setFloatUniform("uGlow", pose.glow)
            drawRect(program.brush, Offset(-bleed, -bleed), Size(size.width + 2f * bleed, size.height + 2f * bleed))
        }
    }
}

/**
 * A live-rendered 3D object. [unit] is the size of one model unit as a share of the smaller side – most
 * models reach about one unit from their centre. [pose] runs once per frame with the time in seconds;
 * a [still] model is only drawn again when something read inside [pose] changes.
 */
@Composable
fun Model3D(
    model: Model,
    tint: Color,
    fallback: ImageVector,
    modifier: Modifier = Modifier,
    unit: Float = 0.44f,
    still: Boolean = false,
    pose: Pose.(time: Float) -> Unit,
) {
    val program = if (LocalPlain.current) null else remember(model) { ModelPrograms.get(model) }
    if (program == null) {
        // Older Android, or someone who doesn't want any 3D: a flat symbol in the same place.
        val flat = remember { Pose() }
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(fallback, null, tint = tint, modifier = Modifier.fillMaxSize(0.6f).graphicsLayer {
                flat.reset()
                flat.pose(0f)
                translationX = flat.x * unit * size.minDimension / 0.6f
            })
        }
        return
    }
    val seconds = if (still) null else rememberSeconds()
    val p = remember { Pose() }
    Canvas(modifier) {
        val t = seconds?.floatValue ?: 0f
        p.reset()
        p.pose(t)
        ModelPrograms.draw(this, program, size.minDimension * unit, tint, t, p, bleed = 14.dp.toPx())
    }
}

/**
 * Draws every model once, two pixels large, shortly after the island starts. The graphics driver then has
 * all programs ready, and no alert stutters the first time it appears.
 */
@Composable
fun ModelWarmUp(festive: Boolean) {
    if (Build.VERSION.SDK_INT < 33) return
    var index by remember { mutableIntStateOf(-1) }
    LaunchedEffect(festive) {
        delay(2_500)
        for (i in Model.entries.indices) {
            if (Model.entries[i].festive && !festive) continue
            index = i
            delay(180)
        }
        index = -1
    }
    val i = index
    if (i < 0) return
    val pose = remember { Pose() }
    Canvas(Modifier.size(1.dp)) {
        val model = Model.entries[i]
        val face = if (model == Model.Tile || model == Model.FestiveTile) Blank else null
        ModelPrograms.get(model)?.let { ModelPrograms.drawAt(this, it, Offset.Zero, 1.dp.toPx(), Color.Black, 0f, pose.apply { glow = 0f }, face) }
    }
}
