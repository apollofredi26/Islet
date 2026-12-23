package app.islet.overlay

import androidx.compose.ui.unit.TextUnit
import kotlin.math.min
import java.util.Locale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import app.islet.core.Units
import app.islet.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Train
import androidx.compose.runtime.MutableFloatState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import app.islet.core.LineKind
import app.islet.core.StopAction
import app.islet.core.TravelMode
import app.islet.core.Trip
import app.islet.overlay.halo.RailShader
import kotlin.math.floor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.core.IslandHub
import app.islet.core.NavigationActivity
import app.islet.overlay.halo.RoadShader
import app.islet.overlay.model.Model
import app.islet.overlay.model.Model3D
import app.islet.ui.theme.Fonts
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val ReadShade = Shadow(Color.Black.copy(alpha = 0.85f), blurRadius = 14f)
private val Soft = Color.White.copy(alpha = 0.72f)

/** Navigation looks like the way someone travels: loud in a car, full of facts on a train, quiet on foot. */
@Composable
internal fun NavigationExpanded(a: NavigationActivity) {
    Crossfade(a.mode, animationSpec = tween(420), label = "mode") { mode ->
        when (mode) {
            TravelMode.Walk -> WalkPanel(a)
            TravelMode.Transit -> TransitPanel(a)
            else -> RoadPanel(a, mode)
        }
    }
}

/** Seconds and driven distance; the distance keeps its value when the speed changes. */
private class Ride(val seconds: MutableFloatState, val travel: MutableFloatState)

@Composable
private fun rememberRide(perSecond: () -> Float): Ride {
    val ride = remember { Ride(mutableFloatStateOf(0f), mutableFloatStateOf(0f)) }
    val rate by rememberUpdatedState(perSecond)
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            val dt = (now - last) / 1_000_000_000f
            last = now
            ride.seconds.floatValue += dt
            ride.travel.floatValue += dt * rate()
        }
    }
    return ride
}

@Composable
private fun rememberArrival(damping: Float, stiffness: Float): Animatable<Float, *> {
    val v = remember { Animatable(0f) }
    LaunchedEffect(Unit) { v.animateTo(1f, spring(damping, stiffness)) }
    return v
}

// =================================================================================================
// Street: car, taxi – or just an arrow as long as nobody knows how someone travels.
// =================================================================================================

/** Horizon and car, in dp from the top of the panel. */
private const val HORIZON = 84f
private const val CAR_Y = 133f

/** Speed that is shown on the road while the real one is unknown (m/s, about 50 km/h). */
private const val DEFAULT_SPEED = 14f

/** The street runs a little right of the middle, the text needs more room than the speed. */
private const val ROAD_X = 0.53f
private const val ROAD_SHIFT = 0.25f

/** One lamp every so many metres. */
private const val LAMP_METERS = 19f

@Composable
private fun RoadPanel(a: NavigationActivity, mode: TravelMode) {
    val speed by IslandHub.speed.collectAsState()
    val ride = mode == TravelMode.Ride
    val plain = mode == TravelMode.Unknown || mode == TravelMode.Bike
    val usual = if (mode == TravelMode.Bike) 5f else if (plain) 6f else DEFAULT_SPEED
    val meters = a.meters
    val turn = if (ride) 0f else a.turn ?: 0f
    val nearness by animateFloatAsState(if (turn == 0f || meters == null) 0f else (1f - (meters - 15f) / 320f).coerceIn(0f, 1f), spring(1f, 6f), label = "near")
    val bend by animateFloatAsState(turn, spring(1f, 12f), label = "bend")
    val pace by animateFloatAsState(if (ride) usual else speed ?: usual, spring(1f, 8f), label = "pace")
    val braking by animateFloatAsState(if ((speed ?: usual) < pace - 0.7f || nearness > 0.80f) 1f else 0f, tween(180), label = "brake")
    val show = remember { Animatable(0f) }
    LaunchedEffect(Unit) { show.animateTo(1f, tween(520)) }
    val arrive = rememberArrival(0.72f, 34f)
    val clock = rememberRide { pace / LAMP_METERS * (1f + 0.8f * (1f - arrive.value).coerceIn(0f, 1f)) }
    val road = remember { ShaderScene.create(RoadShader.SOURCE) }
    val accent = Color(a.accent)

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            road?.draw(this) {
                set("uTime", clock.seconds.floatValue)
                set("uTravel", clock.travel.floatValue)
                set("uPace", (pace / 36f).coerceIn(0f, 1f))
                set("uBend", bend)
                set("uNear", nearness)
                set("uHorizon", HORIZON)
                set("uFloor", 9_999f)
                set("uCenter", ROAD_X)
                set("uShow", show.value * if (plain) 0.72f else 1f)
                set("uTint", accent.red, accent.green, accent.blue)
            }
            // Older Android: the lane as three plain lines.
            if (road == null) {
                val far = Offset(size.width * ROAD_X, HORIZON.dp.toPx())
                val low = size.height
                for (side in listOf(-1f, 1f)) drawLine(Color.White.copy(alpha = 0.34f * show.value), far + Offset(side * 5.dp.toPx(), 0f), Offset(far.x + side * 74.dp.toPx(), low), 2.dp.toPx())
                for (k in 0 until 5) {
                    val p = ((k + clock.travel.floatValue * 1.6f) % 5f) / 5f
                    fun y(v: Float) = far.y + (low - far.y) * v * v
                    drawLine(accent.copy(alpha = 0.75f * show.value * p), Offset(far.x, y(p)), Offset(far.x, y((p + 0.10f).coerceAtMost(1f))), (1f + 3f * p).dp.toPx())
                }
            }
            val c = Offset(size.width * ROAD_X, (CAR_Y + 17f).dp.toPx())
            val r = (if (plain) 24.dp else 32.dp).toPx() * arrive.value.coerceIn(0.1f, 1.2f)
            scale(1f, 0.26f, c) { softLight(listOf(Color.Black.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.55f), Color.Transparent), c, r) }
        }
        val spot = Modifier.align(Alignment.TopCenter).offset(y = (CAR_Y - 55f).dp).size(110.dp)
        if (plain) {
            Model3D(Model.Puck, Color(0xFF4DA3FF), Icons.Rounded.Navigation, spot, unit = 0.27f) { t ->
                val v = arrive.value
                yaw = 0f
                roll = -bend * nearness * 0.75f - 0.05f * sin(t * 0.7f)
                pitch = -0.98f
                x = ROAD_SHIFT * 1.6f + 0.10f * bend * nearness
                y = 0.06f * sin(t * 2.0f) - (1f - v) * 1.2f
                size = v.coerceAtLeast(0f)
                p0 = 1f
                glow = 0.45f
            }
        } else {
            Model3D(if (ride) Model.Taxi else Model.Car, if (ride) Color(0xFFFFC21A) else Color(0xFFF2F5FF), Icons.Rounded.DirectionsCar, spot, unit = 0.43f) { t ->
                val v = arrive.value
                val steer = bend * nearness
                val rough = pace / 30f
                // Pulls in from behind the viewer.
                size = 1f + (1f - v) * 0.9f
                y = -(1f - v) * 1.5f + 0.010f * sin(t * 27f) * rough
                x = 0.10f * steer + 0.03f * sin(t * 0.7f) + ROAD_SHIFT
                yaw = PI.toFloat() / 2f - steer * 0.42f - 0.05f * sin(t * 0.7f)
                pitch = 0.31f
                roll = 0.035f * steer + 0.004f * sin(t * 31f) * rough
                p0 = if (ride) 0f else braking
                p1 = 0.7f
                p2 = -clock.travel.floatValue * 40f
                p3 = if (meters != null && meters < 260f && abs(turn) > 0.3f) turn else 0f
                glow = 0.10f
            }
        }

        if (ride) RideFacts(a, accent) else {
            Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 14.dp).width(146.dp)) {
                Heading(a, accent, turn)
                val rest = listOfNotNull(a.trip.arrival?.let { stringResource(R.string.nav_arrival, shortClock(it)) }, a.trip.minutes?.let { duration(it) }, a.trip.meters?.let { distance(it, a.imperial) }).take(2).joinToString("  ·  ")
                if (rest.isNotEmpty()) Text(rest, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, style = Label.copy(shadow = ReadShade), maxLines = 1, modifier = Modifier.padding(top = 5.dp).rise(3))
            }
            speed?.let { Speedometer(it, a.imperial, accent, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 14.dp).rise(3)) }
        }
    }
}

/** Largest size up to [max] at which [text] fits into [width] dp. [em] is the average width of a letter; Chinese characters are square. */
private fun fitting(text: String, width: Float, max: Float, em: Float): TextUnit =
    min(max, width / text.fold(0f) { sum, c -> sum + if (c.code > 0x2E80) 1.10f else if (c in " .,:") 0.36f else em }.coerceAtLeast(1f)).sp

/** Arrow, distance and street. */
@Composable
private fun Heading(a: NavigationActivity, accent: Color, turn: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.rise(1)) {
        if (a.maneuver != null) Maneuver(a.maneuver, accent, 33.dp) else TurnArrow(turn, accent, Modifier.size(33.dp))
        Spacer(Modifier.width(9.dp))
        RollingText(a.primary.take(10), num(fitting(a.primary.take(10), 102f, 26f, 0.68f), FontWeight.Bold).copy(shadow = ReadShade), Color.White)
    }
    if (a.secondary.isNotBlank()) Text(
        a.secondary, color = Color.White.copy(alpha = 0.82f), fontSize = 14.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
        style = Label.copy(shadow = ReadShade, fontWeight = FontWeight.Medium), modifier = Modifier.padding(top = 5.dp).rise(2),
    )
}

/** Taxi and ride services: who comes, with which car, and when. */
@Composable
private fun BoxScope.RideFacts(a: NavigationActivity, accent: Color) {
    val t = a.trip
    val wait = t.departsIn ?: t.minutes
    Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 16.dp).width(150.dp)) {
        Text(a.primary, color = Color.White, fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, style = Label.copy(shadow = ReadShade), modifier = Modifier.rise(1))
        if (a.secondary.isNotBlank()) Text(a.secondary, color = Soft, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, style = Label.copy(shadow = ReadShade, fontWeight = FontWeight.Medium), modifier = Modifier.padding(top = 3.dp).rise(2))
        t.plate?.let {
            Box(Modifier.padding(top = 7.dp).rise(3).clip(RoundedCornerShape(5.dp)).background(Color(0xFFF4F5F8)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Text(it, color = Color(0xFF14161C), style = num(14.sp, FontWeight.Bold), maxLines = 1)
            }
        }
    }
    if (wait != null) Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 14.dp).size(80.dp).rise(3), contentAlignment = Alignment.Center) {
        val time = rememberSeconds()
        Canvas(Modifier.fillMaxSize()) {
            softLight(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.45f), Color.Transparent), center, size.width * 0.62f)
            if (t.progress != null) glowRing(t.progress, accent, 5.dp.toPx())
            else glowRing((time.floatValue * 0.32f) % 1f, accent, 5.dp.toPx())
        }
        BigNumber("$wait", stringResource(R.string.unit_min))
    }
}

@Composable
private fun BigNumber(value: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RollingText(value, num(27.sp, FontWeight.Bold), Color.White)
        Text(unit, color = Soft, fontSize = 10.sp, lineHeight = 11.sp, fontFamily = Fonts.Island, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
internal fun duration(minutes: Int): String =
    if (minutes < 60) stringResource(R.string.nav_minutes, minutes) else stringResource(R.string.nav_hours, minutes / 60, minutes % 60)

/** In the units the navigation app itself uses: metres and kilometres, or feet, yards and miles. */
@Composable
internal fun distance(meters: Float, imperial: Boolean): String {
    fun tens(v: Float) = (v / 10).roundToInt() * 10
    fun point(v: Float) = "%.1f".format(Locale.getDefault(), v)
    return when {
        !imperial && meters < 1000f -> stringResource(R.string.unit_m, tens(meters))
        !imperial -> stringResource(R.string.unit_km, point(meters / 1000f))
        meters >= 160f -> stringResource(R.string.unit_mi, point(meters / 1609.344f))
        Units.yards -> stringResource(R.string.unit_yd, tens(meters / 0.9144f))
        else -> stringResource(R.string.unit_ft, tens(meters / 0.3048f))
    }
}

// =================================================================================================
// On foot: quiet. A path of dots, a point that walks along it, footprints that fade.
// =================================================================================================

@Composable
private fun WalkPanel(a: NavigationActivity) {
    val accent = Color(a.accent)
    val turn = a.turn ?: 0f
    val bend by animateFloatAsState(turn, spring(1f, 14f), label = "bend")
    val near by animateFloatAsState(a.meters?.let { (1f - (it - 10f) / 140f).coerceIn(0f, 1f) } ?: 0.4f, spring(1f, 8f), label = "near")
    val show = remember { Animatable(0f) }
    LaunchedEffect(Unit) { show.animateTo(1f, tween(900)) }
    val t = rememberSeconds()
    val path = remember { Path() }
    val measure = remember { PathMeasure() }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val s = t.floatValue
            val x = size.width * 0.56f
            val knee = size.height * (0.52f - 0.10f * (1f - near))
            path.reset()
            path.moveTo(x, size.height + 14.dp.toPx())
            path.cubicTo(x, size.height * 0.80f, x, knee + 16.dp.toPx(), x + bend * 12.dp.toPx(), knee)
            path.cubicTo(x + bend * 24.dp.toPx(), knee - 13.dp.toPx() * (1.4f - abs(bend) * 0.6f), x + bend * 58.dp.toPx(), knee - 16.dp.toPx() * (1.8f - abs(bend)), x + bend * 104.dp.toPx(), knee - 20.dp.toPx() * (2.4f - 1.6f * abs(bend).coerceAtMost(1f)))
            measure.setPath(path, false)
            val length = measure.length
            val here = length * 0.36f
            // The way ahead: dots that come closer at walking pace.
            val gap = 9.dp.toPx()
            var d = here + gap * 1.6f - (s * 5.5.dp.toPx()) % gap
            while (d < length) {
                val f = (d - here) / (length - here)
                val fade = (1f - f) * ((d - here - gap * 0.6f) / gap).coerceIn(0f, 1f)
                drawCircle(accent.copy(alpha = 0.95f * fade * show.value), (2.3f - 0.9f * f).dp.toPx(), measure.getPosition(d))
                d += gap
            }
            // Behind: footprints, left and right in turn.
            val step = 12.dp.toPx()
            val walked = s * 5.5.dp.toPx()
            val first = floor(walked / step).toInt()
            for (n in 0 until 7) {
                val back = n * step + walked % step
                val at = here - back - 4.dp.toPx()
                if (at < 0f) break
                val p = measure.getPosition(at)
                val dir = measure.getTangent(at)
                val left = if ((first - n) % 2 == 0) 1f else -1f
                val foot = Offset(p.x - dir.y * left * 4.2.dp.toPx(), p.y + dir.x * left * 4.2.dp.toPx())
                val alpha = 0.55f * (1f - back / (step * 7f)).coerceIn(0f, 1f) * (back / (step * 0.4f)).coerceIn(0f, 1f) * show.value
                rotate(Math.toDegrees(kotlin.math.atan2(dir.x, -dir.y).toDouble()).toFloat(), foot) {
                    drawOval(Color.White.copy(alpha = alpha), Offset(foot.x - 1.7.dp.toPx(), foot.y - 3.4.dp.toPx()), Size(3.4.dp.toPx(), 5.0.dp.toPx()))
                    drawOval(Color.White.copy(alpha = alpha), Offset(foot.x - 1.3.dp.toPx(), foot.y + 2.3.dp.toPx()), Size(2.6.dp.toPx(), 2.6.dp.toPx()))
                }
            }
            // You.
            val me = measure.getPosition(here)
            val breath = 0.5f + 0.5f * sin(s * 1.6f)
            softLight(listOf(accent.copy(alpha = (0.34f + 0.14f * breath) * show.value), Color.Transparent), me, (22f + 5f * breath).dp.toPx())
            drawCircle(Color.White.copy(alpha = show.value), 7.4.dp.toPx(), me)
            drawCircle(accent.copy(alpha = show.value), 5.4.dp.toPx(), me)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 14.dp).width(172.dp)) { Heading(a, accent, turn) }
        val time = a.trip.minutes
        if (time != null || a.trip.arrival != null) Column(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 16.dp).rise(3), horizontalAlignment = Alignment.End) {
            time?.let { Text(duration(it), style = num(19.sp, FontWeight.Bold), color = Color.White, maxLines = 1) }
            a.trip.arrival?.let { Text(stringResource(R.string.nav_arrival, it), color = Soft, fontSize = 13.sp, maxLines = 1) }
            a.trip.meters?.let { Text(distance(it, a.imperial), color = Soft, fontSize = 13.sp, maxLines = 1) }
        }
    }
}

// =================================================================================================
// Bus and train: which line, where to, which stop, how long.
// =================================================================================================

/** dp from the top: vanishing point, train, lower end of the scene. */
private const val RAIL_HORIZON = 68f
private const val TRAIN_Y = 92f
private const val RAIL_FLOOR = 134f

@Composable
private fun TransitPanel(a: NavigationActivity) {
    val trip = a.trip
    val accent = Color(a.accent)
    val waiting = trip.action == StopAction.Board || (trip.stopsLeft == null && trip.departsIn != null)
    val arriving = waiting || (trip.stopsLeft ?: 9) <= 1
    val station by animateFloatAsState(if (arriving) 1f else 0f, spring(1f, 6f), label = "station")
    val pace by animateFloatAsState(if (waiting) 0f else if (arriving) 0.35f else 1f, spring(1f, 3f), label = "pace")
    val show = remember { Animatable(0f) }
    LaunchedEffect(Unit) { show.animateTo(1f, tween(560)) }
    val arrive = rememberArrival(0.80f, 22f)
    val clock = rememberRide { 0.95f * pace + 1.3f * (1f - arrive.value).coerceIn(0f, 1f) }
    val bus = trip.kind == LineKind.Bus
    val rails = remember(bus) { ShaderScene.create(if (bus) RoadShader.SOURCE else RailShader.SOURCE) }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            rails?.draw(this) {
                set("uTime", clock.seconds.floatValue)
                set("uTravel", clock.travel.floatValue)
                set("uPace", pace)
                set("uHorizon", RAIL_HORIZON)
                set("uFloor", RAIL_FLOOR)
                if (bus) {
                    set("uCenter", 0.5f)
                    set("uBend", 0f)
                    set("uNear", 0f)
                } else {
                    set("uTunnel", if (trip.kind == LineKind.Subway) 1f else 0f)
                    set("uStation", station)
                }
                set("uShow", show.value)
                set("uTint", accent.red, accent.green, accent.blue)
            }
            val c = Offset(size.width / 2f, (TRAIN_Y + 25f).dp.toPx())
            scale(1f, 0.24f, c) { softLight(listOf(Color.Black.copy(alpha = 0.9f), Color.Black.copy(alpha = 0.55f), Color.Transparent), c, 38.dp.toPx() * arrive.value.coerceIn(0.1f, 1.1f)) }
        }
        Model3D(if (bus) Model.Bus else Model.Train, accent, if (bus) Icons.Rounded.DirectionsBus else Icons.Rounded.Train, Modifier.align(Alignment.TopCenter).offset(y = (TRAIN_Y - 62f).dp).size(124.dp), unit = 0.42f) { t ->
            val v = arrive.value
            size = 1f + (1f - v) * 0.8f
            y = -(1f - v) * 1.6f + 0.006f * sin(t * 24f) * pace
            x = 0.02f * sin(t * 1.1f) * pace
            yaw = PI.toFloat() / 2f - 0.10f * sin(t * 0.35f)
            pitch = 0.22f
            roll = 0.008f * sin(t * 13f) * pace
            p0 = station * if (waiting) 1f else 0.4f
            p1 = 0.8f
            glow = 0.12f
        }

        // Line and direction on the left, the number that matters now on the right.
        Column(Modifier.align(Alignment.TopStart).padding(start = 20.dp, top = 52.dp).width(122.dp)) {
            Box(Modifier.rise(1)) { LineBadge(trip, accent, large = true) }
            trip.direction?.let {
                Text(stringResource(R.string.nav_towards), color = Soft, fontSize = 11.sp, lineHeight = 13.sp, style = Label.copy(shadow = ReadShade, fontWeight = FontWeight.Medium), modifier = Modifier.padding(top = 7.dp).rise(2))
                Text(it, color = Color.White, fontSize = 15.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, style = Label.copy(shadow = ReadShade), modifier = Modifier.rise(2))
            }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(end = 20.dp, top = 50.dp).width(118.dp).rise(2), horizontalAlignment = Alignment.End) {
            val (value, unit) = when {
                waiting && trip.departsIn != null -> "${trip.departsIn}" to stringResource(if (trip.departsIn == 1) R.string.nav_minute_to_departure else R.string.nav_minutes_to_departure)
                waiting && trip.departure != null -> shortClock(trip.departure) to stringResource(R.string.nav_departure_label)
                trip.stopsLeft != null -> "${trip.stopsLeft}" to stringResource(if (trip.stopsLeft == 1) R.string.nav_last_stop else R.string.nav_stops_label)
                trip.minutes != null -> duration(trip.minutes) to stringResource(R.string.nav_to_destination)
                trip.departure != null -> shortClock(trip.departure) to stringResource(R.string.nav_departure_label)
                else -> "" to ""
            }
            if (value.isNotEmpty()) {
                RollingText(value, num(fitting(value, 118f, if (value.length > 3) 24f else 38f, 0.90f), FontWeight.Bold, Fonts.Stretched).copy(shadow = ReadShade), if (trip.stopsLeft == 1) Orange else Color.White)
                Text(unit, color = Soft, fontSize = 12.sp, lineHeight = 14.sp, textAlign = TextAlign.End, style = Label.copy(shadow = ReadShade, fontWeight = FontWeight.Medium), maxLines = 2)
            }
        }

        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 15.dp)) {
            val what = when (trip.action) {
                StopAction.Exit -> stringResource(R.string.nav_get_off)
                StopAction.Transfer -> stringResource(R.string.nav_change)
                StopAction.Board -> stringResource(R.string.nav_board)
                StopAction.None -> null
            }
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.rise(3)) {
                if (what != null && trip.stop != null) {
                    Text(what, color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(bottom = 1.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(trip.stop, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Text(a.primary, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            StopLine(a, accent, Modifier.fillMaxWidth().height(24.dp).rise(4))
            val facts = buildList {
                val late = trip.delay?.let { " +$it" }.orEmpty()
                if (trip.departure != null) add(Fact(stringResource(R.string.nav_departure, shortClock(trip.departure)) + late, Red.takeIf { trip.delay != null }))
                else trip.delay?.let { add(Fact(stringResource(R.string.nav_late, it), Red)) }
                trip.platform?.let { add(Fact(stringResource(if (bus) R.string.nav_stand else R.string.nav_platform, it), null)) }
                trip.arrival?.let { add(Fact(stringResource(R.string.nav_arrival, shortClock(it)), null)) }
                trip.minutes?.let { add(Fact(duration(it), null)) }
                trip.meters?.let { add(Fact(distance(it, a.imperial), null)) }
            }
            if (facts.isNotEmpty()) FittingRow(6.dp, Modifier.padding(top = 5.dp).rise(5)) {
                facts.forEach { f ->
                    Box(Modifier.height(25.dp).clip(CircleShape).background((f.color ?: Color.White).copy(alpha = if (f.color != null) 0.26f else 0.13f)).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(f.text, style = num(12.5f.sp, FontWeight.SemiBold), color = f.color?.let { lerp(it, Color.White, 0.35f) } ?: Color.White, maxLines = 1)
                    }
                }
            }
        }
    }
}

private class Fact(val text: String, val color: Color?)

/** "2:05 PM" → "2:05": on the panel it is clear which half of the day is meant. */
private fun shortClock(time: String) = time.replace(Regex("\\s?[AaPp]\\.?[Mm]\\.?$"), "")

/** A row that leaves out what doesn't fit instead of cutting it off. The most important child comes first. */
@Composable
private fun FittingRow(gap: Dp, modifier: Modifier, content: @Composable () -> Unit) = Layout(content, modifier) { measurables, limits ->
    var x = 0
    val placed = buildList {
        for (m in measurables) {
            val p = m.measure(limits.copy(minWidth = 0, maxWidth = Constraints.Infinity))
            if (x + p.width > limits.maxWidth) continue
            add(p to x)
            x += p.width + gap.roundToPx()
        }
    }
    layout(limits.maxWidth, placed.maxOfOrNull { it.first.height } ?: 0) { placed.forEach { (p, at) -> p.place(at, 0) } }
}

@Composable
internal fun LineBadge(trip: Trip, accent: Color, large: Boolean) {
    val name = trip.line ?: stringResource((trip.kind ?: LineKind.Train).label)
    Box(
        Modifier.clip(RoundedCornerShape(if (large) 9.dp else 6.dp)).background(Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.20f), accent, lerp(accent, Color.Black, 0.16f))))
            .padding(horizontal = if (large) 11.dp else 6.dp, vertical = if (large) 3.dp else 1.5.dp),
        contentAlignment = Alignment.Center,
    ) { Text(name, color = Color.White, style = num(if (large) 21.sp else 13.sp, FontWeight.Bold), maxLines = 1) }
}

/** Longest known number of stops per ride, so the line doesn't shrink while the train moves on. */
private val knownStops = HashMap<String, Int>()

/** The line as on a map: stops, the part already driven, and the train on its way to the last one. */
@Composable
private fun StopLine(a: NavigationActivity, accent: Color, modifier: Modifier) {
    val trip = a.trip
    val id = a.key + trip.line + trip.stop
    val left = trip.stopsLeft
    val all = if (left == null) null else maxOf(left, knownStops[id] ?: 0).also { knownStops[id] = it }
    val marks = when {
        trip.marks.isNotEmpty() -> trip.marks
        all != null && all in 1..14 -> List(all + 1) { it / all.toFloat() }
        else -> listOf(0f, 1f)
    }
    val goal = trip.progress ?: if (all != null && left != null) 1f - left / all.toFloat() else null
    val at by animateFloatAsState(goal ?: 0f, spring(1f, 7f), label = "train")
    val t = rememberSeconds()
    Canvas(modifier) {
        val y = size.height / 2f
        val from = 6.dp.toPx()
        val to = size.width - 7.dp.toPx()
        val s = t.floatValue
        // Without any progress the light just runs along the line.
        val head = if (goal != null) from + (to - from) * at else from + (to - from) * ((s * 0.22f) % 1f)
        drawLine(Color.White.copy(alpha = 0.18f), Offset(from, y), Offset(to, y), 4.dp.toPx(), StrokeCap.Round)
        val start = if (goal != null) from else (head - 60.dp.toPx()).coerceAtLeast(from)
        drawLine(accent.copy(alpha = 0.28f), Offset(start, y), Offset(head, y), 10.dp.toPx(), StrokeCap.Round)
        drawLine(Brush.horizontalGradient(listOf(if (goal != null) accent else Color.Transparent, accent, Color.White), start, maxOf(head, start + 1f)), Offset(start, y), Offset(head, y), 4.dp.toPx(), StrokeCap.Round)
        marks.forEachIndexed { i, m ->
            val c = Offset(from + (to - from) * m, y)
            val passed = c.x <= head + 1f
            val last = i == marks.lastIndex
            if (last) {
                val beat = 0.5f + 0.5f * sin(s * 3.2f)
                softLight(listOf(accent.copy(alpha = 0.35f + 0.35f * beat), Color.Transparent), c, (11f + 3f * beat).dp.toPx())
                drawCircle(Color.White, 6.4.dp.toPx(), c)
                drawCircle(accent, 4.0.dp.toPx(), c)
            } else {
                drawCircle(if (passed) Color.White else Color(0xFF55585F), 3.7.dp.toPx(), c)
                drawCircle(Color.Black, 1.7.dp.toPx(), c)
            }
        }
        if (goal != null && at < 0.985f) {
            softLight(listOf(Color.White.copy(alpha = 0.9f), accent.copy(alpha = 0.5f), Color.Transparent), Offset(head, y), 13.dp.toPx())
            drawRoundRect(Color.White, Offset(head - 9.dp.toPx(), y - 4.6.dp.toPx()), Size(16.dp.toPx(), 9.2.dp.toPx()), CornerRadius(4.dp.toPx()))
            for (w in 0 until 3) drawRoundRect(lerp(accent, Color.Black, 0.35f), Offset(head + (-6.6f + 4.2f * w).dp.toPx(), y - 2.4.dp.toPx()), Size(2.9.dp.toPx(), 3.2.dp.toPx()), CornerRadius(0.8.dp.toPx()))
        }
    }
}

/** Arrow for apps that send no picture of the manoeuvre. */
@Composable
internal fun TurnArrow(turn: Float, color: Color, modifier: Modifier = Modifier) {
    val t by animateFloatAsState(turn, spring(0.7f, 120f), label = "turn")
    val path = remember { Path() }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.125f
        val angle = t * PI.toFloat() / 2f
        val foot = Offset(w * (0.5f - 0.24f * t.coerceIn(-1f, 1f)), h * 0.90f)
        val knee = Offset(foot.x, h * (0.12f + 0.26f * abs(t).coerceAtMost(1f)))
        val tip = if (abs(t) < 0.05f) Offset(foot.x, h * 0.12f) else knee + Offset(sin(angle), -cos(angle)) * (w * 0.60f)
        path.reset()
        path.moveTo(foot.x, foot.y)
        if (abs(t) < 0.05f) path.lineTo(tip.x, tip.y)
        else {
            path.lineTo(foot.x, knee.y + h * 0.18f)
            val on = knee + (tip - knee) * 0.34f
            path.quadraticTo(knee.x, knee.y, on.x, on.y)
            path.lineTo(tip.x, tip.y)
        }
        for (side in listOf(-1f, 1f)) {
            val a = angle + side * 2.42f
            path.moveTo(tip.x, tip.y)
            path.lineTo(tip.x + sin(a) * w * 0.27f, tip.y - cos(a) * w * 0.27f)
        }
        drawPath(path, color.copy(alpha = 0.25f), style = Stroke(stroke * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun Speedometer(speed: Float, imperial: Boolean, accent: Color, modifier: Modifier) {
    val shown by animateFloatAsState(speed * if (imperial) 2.23694f else 3.6f, spring(1f, 30f), label = "speed")
    Box(modifier.size(78.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            val d = size.width - stroke * 2.4f
            val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            val f = (shown / if (imperial) 100f else 160f).coerceIn(0f, 1f)
            val c = Offset(size.width / 2f, size.height / 2f)
            softLight(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.45f), Color.Transparent), c, size.width * 0.62f)
            drawArc(Color.White.copy(alpha = 0.16f), 140f, 260f, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
            if (f > 0.004f) {
                drawArc(accent.copy(alpha = 0.20f), 140f, 260f * f, false, tl, Size(d, d), style = Stroke(stroke * 2.5f, cap = StrokeCap.Round))
                drawArc(Brush.linearGradient(listOf(accent, Color.White), Offset(0f, size.height), Offset(size.width, 0f)), 140f, 260f * f, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
                val angle = (140f + 260f * f) * PI.toFloat() / 180f
                val head = Offset(c.x + cos(angle) * d / 2f, c.y + sin(angle) * d / 2f)
                softLight(listOf(Color.White, accent.copy(alpha = 0.45f), Color.Transparent), head, stroke * 2.2f)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${shown.roundToInt()}", style = num(27.sp, FontWeight.Bold), color = Color.White, maxLines = 1)
            Text(stringResource(if (imperial) R.string.unit_mph else R.string.unit_kmh), color = Color.White.copy(alpha = 0.70f), fontSize = 10.sp, lineHeight = 11.sp, fontFamily = Fonts.Island, fontWeight = FontWeight.Medium)
        }
    }
}
