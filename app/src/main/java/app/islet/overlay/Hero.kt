package app.islet.overlay

import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.animation.core.Animatable
import android.os.SystemClock
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.islet.overlay.model.Model
import app.islet.overlay.model.Model3D
import app.islet.overlay.model.ModelPrograms
import app.islet.overlay.model.Pose
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Timeline of a big entrance in ms (at speed 1). The island opens when the object comes back to it. */
object HeroTiming {
    /** The island breathes in, then throws the object out. */
    const val LAUNCH = 110

    /** The object turns back towards the island, which opens to catch it. */
    const val DOCK = 800

    /** Texts wait for the object. */
    const val CONTENT = 760
}

/** How long the entrances inside a panel are held back (ms). */
internal val LocalEntranceDelay = compositionLocalOf { 0 }

/** Where in the panel an object finally rests, relative to the island's left edge / centre. */
class HeroDock(
    /** dp from the left edge, null = the middle. */
    val fromLeft: Float?,
    /** dp below the vertical middle of the island. */
    val below: Float = 0f,
    /** dp per model unit once docked, and while it hovers in front of the screen. */
    val unit: Float,
    val bigUnit: Float,
)

enum class HeroEntrance {
    /** Out of the island, hover, back. */
    Leap,

    /** Crosses the screen first. */
    FlyBy,

    /** Stays inside the island, but may grow beyond its edge. */
    InPlace,
}

/** An object that is drawn in front of everything, not clipped by the island. */
@Stable
class HeroAct(
    val model: Model,
    val tint: Color,
    val dock: HeroDock,
    val entrance: HeroEntrance,
    /** Picture on the front of a [Model.Tile]. */
    val face: ImageBitmap?,
    /** Content key of the scene it belongs to; once another scene is on, the object leaves. */
    val owner: String,
    val pose: Pose.(time: Float) -> Unit,
)

/** The stage above the island. Panels put their object here, [HeroLayer] moves and draws it. */
@Stable
class HeroStage {
    var act by mutableStateOf<HeroAct?>(null)
        private set

    /** The padlock has sprung open – the moment for the big light. */
    var unlocked by mutableStateOf(false)

    fun enter(a: HeroAct) {
        act = a
    }

    fun leave(a: HeroAct) {
        if (act === a) act = null
    }
}

internal val LocalHeroStage = staticCompositionLocalOf<HeroStage?> { null }
internal val LocalHeroOwner = compositionLocalOf { "" }

/**
 * Declares the 3D object of a panel. It leaps out of the island, hovers in front of the screen and
 * flies back to [dock]. [pose] describes only what the object itself does; the flight is added on top.
 */
@Composable
internal fun Hero(
    model: Model,
    tint: Color,
    fallback: ImageVector,
    dock: HeroDock,
    modifier: Modifier = Modifier,
    entrance: HeroEntrance = HeroEntrance.Leap,
    face: ImageBitmap? = null,
    pose: Pose.(time: Float) -> Unit,
) {
    val stage = LocalHeroStage.current
    if (stage == null || LocalPlain.current || ModelPrograms.get(model) == null) {
        if (face == null) Model3D(model, tint, fallback, modifier, pose = pose) else Box(modifier, contentAlignment = Alignment.Center) {
            // Older Android: the picture without depth, as round as the tile would be.
            val round = remember { Pose().apply { pose(0f) }.p0.coerceIn(0f, 1f) }
            Image(face, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(0.72f).clip(RoundedCornerShape(percent = (26f + 24f * round).toInt())))
        }
        return
    }
    val current by rememberUpdatedState(pose)
    val owner = LocalHeroOwner.current
    DisposableEffect(model, tint, face, owner) {
        val act = HeroAct(model, tint, dock, entrance, face, owner) { t -> current(t) }
        stage.enter(act)
        onDispose { stage.leave(act) }
    }
}

/**
 * Draws the object of [stage] across the whole overlay. [island] is its current rectangle in px: centre x,
 * top, width, height – followed by the width and height it will have once it is open.
 */
@Composable
internal fun HeroLayer(stage: HeroStage, owner: String, modifier: Modifier, island: () -> FloatArray, onLaunch: () -> Unit) {
    val motion = LocalIslandMotion.current
    val act = stage.act
    // The last object stays until it has slipped back into the island.
    var shown by remember { mutableStateOf<HeroAct?>(null) }
    val out = remember { Animatable(0f) }
    val home = remember { Animatable(0f) }
    val gone = remember { Animatable(0f) }
    val launch by rememberUpdatedState(onLaunch)
    LaunchedEffect(act) {
        if (act == null) return@LaunchedEffect
        // Another one is still on stage: it leaves while the island breathes in for the next.
        val began = SystemClock.uptimeMillis()
        if (shown != null && gone.value < 1f) gone.animateTo(1f, tween(motion.ms(90), easing = FastOutLinearInEasing))
        val passed = SystemClock.uptimeMillis() - began
        val still = act.entrance == HeroEntrance.InPlace
        out.snapTo(if (still) 1f else 0f)
        home.snapTo(if (still) 1f else 0f)
        gone.snapTo(0f)
        shown = act
        if (still) return@LaunchedEffect
        delay((motion.ms(HeroTiming.LAUNCH) - passed).coerceAtLeast(0))
        launch()
        out.animateTo(1f, spring(0.62f, motion.k(118f)))
    }
    LaunchedEffect(act) {
        if (act == null || act.entrance == HeroEntrance.InPlace) return@LaunchedEffect
        delay(motion.ms(HeroTiming.DOCK).toLong())
        // Straight home and no bouncing past the slot: the island does the bouncing.
        home.animateTo(1f, spring(0.86f, motion.k(125f)))
    }
    // Leaves the moment the scene changes. Waiting for its panel to fade out would be too late: the island
    // is closing already and the object would stick out of it.
    val leaving = shown.let { it != null && it.owner != owner }
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        val who = shown
        gone.animateTo(1f, tween(motion.ms(150), easing = FastOutLinearInEasing))
        if (shown === who) shown = null
    }
    val a = shown ?: return
    val program = remember(a.model) { ModelPrograms.get(a.model) } ?: return
    val seconds = rememberSeconds()
    val pose = remember { Pose() }
    val last = remember { FloatArray(4) }
    val dust = remember(a) { if (a.model == Model.Sleigh) Stardust() else null }
    // Size of the open island. Stays what it was while leaving, so the slot doesn't jump.
    val slot = remember(a) { FloatArray(2) }

    fun place(i: FloatArray, density: Float): FloatArray {
        val o = out.value
        val h = home.value
        val g = gone.value
        val start = Offset(i[0], i[1] + i[3] / 2f)
        // Hovers below the pill, a little off centre so the way back is a curve.
        val far = Offset(i[0], i[1] + (39f + 34f + a.dock.bigUnit * 1.05f) * density)
        // Aims at the slot of the *open* island. Following the moving edge would bend the flight.
        if (!leaving || slot[0] == 0f) {
            slot[0] = i[4]
            slot[1] = i[5]
        }
        val open = a.entrance != HeroEntrance.InPlace
        val w = if (open) slot[0] else i[2]
        val high = if (open) slot[1] else i[3]
        val rest = Offset(
            if (a.dock.fromLeft == null) i[0] else i[0] - w / 2f + a.dock.fromLeft * density,
            i[1] + high / 2f + a.dock.below * density,
        )
        val from = if (a.entrance == HeroEntrance.FlyBy) Offset(-a.dock.bigUnit * 1.6f * density, far.y + 46f * density) else start
        val p = from + (far - from) * o
        val arc = sin(h.coerceIn(0f, 1f) * PI.toFloat())
        var x = p.x + (rest.x - p.x) * h
        var y = p.y + (rest.y - p.y) * h + arc * 9f * density
        var unit = (a.dock.bigUnit * (if (a.entrance == HeroEntrance.FlyBy) 0.75f + 0.25f * o else 0.12f + 0.88f * o))
        unit += (a.dock.unit - unit) * h
        // Leaving: shrinks into the island faster than the island itself, and always inside of it.
        x += (i[0] - x) * g * 0.55f
        y += (i[1] + i[3] / 2f - y) * g
        unit *= 1f - g
        if (g > 0f) {
            unit = min(unit, i[3] / density * 0.50f)
            // The island may close down to the camera. What sticks to its side has to come along.
            val room = (i[2] / 2f - unit * density).coerceAtLeast(0f)
            x = x.coerceIn(i[0] - room, i[0] + room)
        }
        return floatArrayOf(x, y, unit.coerceAtLeast(0f), o)
    }

    if (dust != null) Canvas(modifier) {
        val t = seconds.floatValue
        val now = place(island(), density)
        // Leaves the runners at the back of the sleigh.
        if (gone.value == 0f && now[3] > 0.01f) dust.emit(Offset(now[0] - now[2] * 0.95f * density, now[1] + now[2] * 0.30f * density), now[2] * 0.55f * density, t, last[3])
        with(dust) { draw(t) }
    }
    Canvas(
        modifier.graphicsLayer {
            // Speed of the flight turns into motion blur.
            seconds.floatValue
            val now = place(island(), density)
            val v = hypot(now[0] - last[0], now[1] - last[1]) + 0.6f * kotlin.math.abs(now[2] - last[2]) * density
            last[0] = now[0]; last[1] = now[1]; last[2] = now[2]
            last[3] = last[3] * 0.5f + v * 0.5f
            val blur = ((last[3] / density - 7f) * 0.32f).coerceIn(0f, 3.2f) * density
            renderEffect = if (blur > 0.8f) BlurEffect(blur, blur, TileMode.Decal) else null
        }
    ) {
        val t = seconds.floatValue
        val now = place(island(), density)
        val o = out.value
        val h = home.value.coerceIn(0f, 1f)
        val center = Offset(now[0], now[1])
        val unit = now[2] * density
        if (o <= 0.002f || unit < 1f) return@Canvas
        // While it hovers over an app, a soft shadow and its own light lift it off the background.
        val lifted = (o.coerceIn(0f, 1f) * (1f - h) * (1f - gone.value)).coerceIn(0f, 1f)
        softLight(listOf(Color.Black.copy(alpha = 0.50f * lifted), Color.Black.copy(alpha = 0.26f * lifted), Color.Transparent), center + Offset(0f, unit * 0.12f), unit * 2.05f)
        softLight(listOf(a.tint.copy(alpha = 0.42f * lifted), Color.Transparent), center, unit * 1.75f)
        pose.reset()
        a.pose(pose, t)
        // It spins on the way out. On the way home it only leans into the flight, so that parts in front
        // of it (the bar of the muted bell) don't swing around.
        val lean = sin(h * PI.toFloat())
        if (a.entrance == HeroEntrance.Leap && a.model != Model.Orb && a.model != Model.Globe) {
            pose.yaw += (1f - o) * 4.4f - lean * 0.30f
            pose.roll += lean * 0.20f
            pose.pitch += (1f - h) * 0.10f - lean * 0.18f
        } else if (a.entrance == HeroEntrance.FlyBy) {
            pose.roll += (1f - o) * -0.5f + sin(h * PI.toFloat()) * 0.7f
            pose.yaw += sin(h * PI.toFloat()) * 1.1f
        }
        ModelPrograms.drawAt(this, program, center, unit, a.tint, t, pose, a.face)
    }
}
