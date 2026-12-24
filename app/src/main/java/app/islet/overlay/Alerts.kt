package app.islet.overlay

import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import app.islet.overlay.model.ModelPrograms
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import app.islet.R
import androidx.compose.ui.res.stringResource
import app.islet.core.NotificationAlert
import app.islet.core.UnlockAlert
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import android.media.AudioManager
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Shadow
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Sledding
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.core.AirplaneAlert
import app.islet.core.BluetoothAlert
import app.islet.core.BtDeviceType
import app.islet.core.ChargingAlert
import app.islet.core.FocusAlert
import app.islet.core.IslandAlert
import app.islet.core.IslandColors
import app.islet.core.NetworkAlert
import app.islet.core.PaymentAlert
import app.islet.core.RingerAlert
import app.islet.core.TransferDoneAlert
import app.islet.overlay.model.Model
import app.islet.overlay.model.Model3D
import app.islet.ui.theme.Fonts
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

// =================================================================================================
// Alerts on the stage: a 3D object enters, the text follows.
// =================================================================================================

/** How far (dp) the row was pushed down to clear the camera. */
private val LocalStageLift = compositionLocalOf { 0f }

/** Resting place of every object on the stage: a little larger than its slot, so it leans out of the island. */
private val StageDock = HeroDock(fromLeft = 53f, below = 1f, unit = 47f, bigUnit = 92f)
private val CandleDock = HeroDock(fromLeft = 53f, below = 1f, unit = 45f, bigUnit = 96f)
private val GiftDock = HeroDock(fromLeft = 53f, below = 5f, unit = 38f, bigUnit = 84f)

/** The sleigh is one and a half times as long as everything else. */
private val SleighDock = HeroDock(fromLeft = 55f, below = 1f, unit = 31f, bigUnit = 88f)

@Composable
private fun rememberProgress(delayMs: Int, durationMs: Int): Animatable<Float, *> {
    val motion = LocalIslandMotion.current
    val held = LocalEntranceDelay.current
    val v = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(motion.ms(held + delayMs).toLong())
        v.animateTo(1f, tween(motion.ms(durationMs), easing = FastOutSlowInEasing))
    }
    return v
}

@Composable
private fun Stage(
    title: String,
    subtitle: String,
    titleColor: Color = Color.White,
    model: @Composable () -> Unit,
    lift: Float = LocalStageLift.current,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(Modifier.fillMaxSize().padding(start = 8.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        // The text has to clear the camera, the object on the left may use the full height.
        Box(Modifier.width(88.dp).fillMaxHeight().offset(y = -(lift / 2f).dp), contentAlignment = Alignment.Center) { model() }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.rise(2))
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = Color.White.copy(alpha = 0.66f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.rise(3))
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            Box(Modifier.rise(4), contentAlignment = Alignment.Center) { trailing() }
        }
    }
}

/** Counts up to [target] once it is on screen. */
@Composable
private fun countUp(target: Int, from: Int = 0, delayMs: Int = 180, durationMs: Int = 900): Int {
    val motion = LocalIslandMotion.current
    val held = LocalEntranceDelay.current
    val v = remember { Animatable(from.toFloat()) }
    LaunchedEffect(target) {
        if (v.value == from.toFloat()) delay(motion.ms(held + delayMs).toLong())
        v.animateTo(target.toFloat(), tween(motion.ms(durationMs), easing = FastOutSlowInEasing))
    }
    return v.value.toInt()
}

@Composable
internal fun StageAlert(alert: IslandAlert, lift: Float) = CompositionLocalProvider(LocalStageLift provides lift) {
    when (alert) {
        is ChargingAlert -> if (alert.wireless && !alert.low) PowerOrb(alert) else ChargingStage(alert)
        is RingerAlert -> RingerStage(alert)
        is FocusAlert -> FocusStage(alert)
        is BluetoothAlert -> BluetoothStage(alert)
        is AirplaneAlert -> AirplaneStage(alert)
        is NetworkAlert -> NetworkStage(alert)
        is PaymentAlert -> PaymentStage(alert)
        is TransferDoneAlert -> TransferStage(alert)
        is NotificationAlert -> NotificationStage(alert)
        is UnlockAlert -> Unit
    }
}

@Composable
private fun ChargingStage(a: ChargingAlert) {
    val color = if (a.low) Red else Green
    val motion = LocalIslandMotion.current
    val level = remember { Animatable(if (a.low) 0.55f else 0f) }
    LaunchedEffect(a.level) {
        delay(motion.ms(360).toLong())
        level.animateTo(a.level / 100f, spring(0.62f, motion.k(20f)))
    }
    Stage(
        title = if (a.low) stringResource(R.string.battery_low) else stringResource(R.string.alert_charging),
        subtitle = if (a.low) stringResource(R.string.alert_charge_soon) else stringResource(R.string.alert_cable),
        model = {
            if (LocalFestive.current.objects) Hero(Model.Candle, color, Icons.Rounded.BatteryChargingFull, CandleDock, Modifier.size(88.dp)) { t ->
                // As tall as the battery is full. Almost empty, the flame struggles.
                val swing = exp(-t * 0.8f)
                yaw = 0.30f * sin(t * 0.7f)
                pitch = 0.26f + 0.03f * sin(t * 0.9f)
                roll = 0.05f * sin(t * 4.2f) * swing
                p0 = level.value.coerceIn(0.02f, 1f)
                p1 = 0.16f * sin(t * 4.2f + 2.2f) * swing + 0.03f * sin(t * 2.3f)
                p2 = if (a.low) 0.18f + 0.22f * (0.5f + 0.5f * sin(t * 6.1f) * sin(t * 2.7f)) else 1f
                glow = if (a.low) 0.30f + 0.25f * (0.5f + 0.5f * sin(t * 4.6f)) else 0.40f
            } else Hero(Model.Cell, color, Icons.Rounded.BatteryChargingFull, StageDock, Modifier.size(88.dp)) { t ->
                // The liquid keeps swinging after the cell has stopped turning.
                val swing = exp(-t * 0.75f)
                yaw = -0.42f + 0.10f * sin(t * 1.1f)
                pitch = 0.16f + 0.05f * cos(t * 0.8f)
                roll = 0.13f + 0.10f * sin(t * 4.6f) * swing
                p0 = level.value.coerceIn(0.02f, 1f)
                p1 = 0.55f * sin(t * 5.4f) * swing + 0.05f * sin(t * 2.1f)
                p2 = if (a.low) 0f else 1f
                glow = if (a.low) 0.35f + 0.30f * (0.5f + 0.5f * sin(t * 4.6f)) else 0.55f
            }
        },
        trailing = {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${countUp(a.level, from = if (a.low) 55 else 0)}", style = num(32.sp, FontWeight.Bold, Fonts.Stretched), color = color, maxLines = 1)
                Text("%", style = num(17.sp, FontWeight.Bold), color = color, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
            }
        },
    )
}

/** The segments around the percentage without the coil in the middle, for older Android. */
@Composable
private fun FlatRing(level: () -> Float) = Canvas(Modifier.size(116.dp)) {
    val lit = level() * 16f
    val thick = 9.dp.toPx()
    for (i in 0 until 16) drawArc(
        lerp(Color.White.copy(alpha = 0.16f), Green, (lit - i).coerceIn(0f, 1f)), -90f + i * 22.5f + 3.5f, 15.5f, false,
        Offset(thick / 2f, thick / 2f), Size(size.width - thick, size.height - thick), style = Stroke(thick),
    )
}

/**
 * Wireless charging: magnets fly together around a glass sphere and lock, then energy pours in up to the
 * battery level. The sphere is the whole picture – only the number floats in it.
 */
@Composable
private fun PowerOrb(a: ChargingAlert) {
    val motion = LocalIslandMotion.current
    val lift = LocalStageLift.current
    val snap = remember { Animatable(0f) }
    val fill = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(motion.ms(HeroTiming.LAUNCH + 130).toLong())
        snap.animateTo(1f, tween(motion.ms(400), easing = LinearOutSlowInEasing))
    }
    LaunchedEffect(a.level) {
        delay(motion.ms(470).toLong())
        launch { ring.animateTo(a.level / 100f, tween(motion.ms(1250), easing = FastOutSlowInEasing)) }
        fill.animateTo(a.level / 100f, spring(0.55f, motion.k(15f)))
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (ModelPrograms.get(Model.Orb) == null) FlatRing { ring.value } else Hero(if (LocalFestive.current.objects) Model.Globe else Model.Orb, Green, Icons.Rounded.Bolt, HeroDock(fromLeft = null, below = lift / 2f, unit = 61f, bigUnit = 100f), Modifier.size(128.dp)) { t ->
            val swing = exp(-t * 0.55f)
            yaw = 0.30f * sin(t * 1.0f) * (0.35f + 0.65f * swing)
            pitch = 0.12f + 0.16f * cos(t * 1.2f) * swing
            // The hit of the magnets: a short jolt.
            size = 1f + 0.07f * sin((snap.value * PI.toFloat())) * snap.value
            roll = (1f - snap.value) * -1.1f
            p0 = fill.value.coerceIn(0f, 1f)
            p1 = snap.value
            p2 = ring.value
            p3 = 0.40f * sin(t * 4.4f) * swing + 0.03f * sin(t * 1.9f)
            glow = 0.30f + 0.25f * snap.value
        }
        val shade = Shadow(Color.Black.copy(alpha = 0.75f), blurRadius = 22f)
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.rise(7, from = 10.dp)) {
            Text("${countUp(a.level, delayMs = 340, durationMs = 800)}", style = num(33.sp, FontWeight.Bold).copy(shadow = shade), color = Color.White, maxLines = 1)
            Text("%", style = num(15.sp, FontWeight.Bold).copy(shadow = shade), color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(start = 1.dp, bottom = 5.dp))
        }
    }
}

@Composable
private fun RingerStage(a: RingerAlert) {
    val silent = a.mode == AudioManager.RINGER_MODE_SILENT
    val vibrate = a.mode == AudioManager.RINGER_MODE_VIBRATE
    val strike = remember { Animatable(0f) }
    val motion = LocalIslandMotion.current
    LaunchedEffect(Unit) {
        if (!silent) return@LaunchedEffect
        // One hard hit while the bell still hangs in the air.
        delay(motion.ms(HeroTiming.DOCK - 190).toLong())
        strike.animateTo(1f, spring(0.72f, motion.k(330f)))
    }
    Stage(
        title = if (silent) stringResource(R.string.silent) else if (vibrate) stringResource(R.string.vibration) else stringResource(R.string.ringing),
        subtitle = if (silent) stringResource(R.string.alert_silent_text) else if (vibrate) stringResource(R.string.alert_vibrate_text) else stringResource(R.string.alert_ring_text),
        titleColor = if (silent) Color(0xFFFF6B60) else Color.White,
        model = {
            if (vibrate) {
                Hero(Model.Phone, Orange, Icons.Rounded.Vibration, StageDock, Modifier.size(88.dp)) { t ->
                    val p = (t - 0.42f).coerceAtLeast(0f) % 1.15f
                    val buzz = if (t > 0.42f && p < 0.5f) 1f else 0f
                    yaw = -0.45f
                    pitch = 0.12f
                    roll = 0.12f + 0.05f * sin(t * 95f) * buzz
                    x = 0.035f * sin(t * 120f) * buzz
                    glow = 0.35f + 0.35f * buzz
                }
            } else {
                Hero(if (LocalFestive.current.objects) Model.FestiveBell else Model.Bell, if (silent) Red else Color(0xFFFFB43C), if (silent) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications, StageDock, Modifier.size(88.dp)) { t ->
                    // Swings from its loop; the clapper lags behind. Silencing stops it with one hit.
                    val calm = if (silent) exp(-t * 0.9f) * (1f - 0.92f * strike.value.coerceIn(0f, 1f)) else exp(-t * 0.60f)
                    val swing = 0.62f * sin(t * 9.2f) * calm
                    roll = swing
                    x = 0.62f * sin(swing)
                    y = 0.10f - 0.62f * (1f - cos(swing))
                    yaw = 0.35f
                    pitch = 0.16f
                    size = 1f - 0.12f * sin((strike.value.coerceIn(0f, 1f)) * PI.toFloat())
                    p0 = strike.value.coerceIn(0f, 1f)
                    p1 = -0.42f * sin(t * 9.2f - 0.9f) * calm
                    glow = 0.45f
                }
            }
        },
        trailing = {
            val t = rememberSeconds()
            Canvas(Modifier.size(34.dp, 40.dp)) {
                // Sound waves that die down – or stay flat when silent.
                val c = if (silent) Red else if (vibrate) Orange else Color(0xFFFFB43C)
                val since = (t.floatValue - 0.85f).coerceAtLeast(0f)
                val loud = if (silent) exp(-since * 3.2f) else 0.35f + 0.65f * exp(-since * 0.7f)
                val bars = 5
                val w = 3.2.dp.toPx()
                for (i in 0 until bars) {
                    val x = w / 2f + i * (size.width - w) / (bars - 1)
                    val v = (0.25f + 0.75f * abs(sin(t.floatValue * (7f + i) + i * 1.7f))) * loud
                    val h = maxOf(0.5f, size.height * 0.5f * v)
                    drawLine(c, Offset(x, size.height / 2f - h), Offset(x, size.height / 2f + h), w, StrokeCap.Round)
                }
            }
        },
    )
}

@Composable
private fun FocusStage(a: FocusAlert) {
    val on by animateFloatAsState(if (a.on) 1f else 0f, tween(700), label = "moon")
    Stage(
        title = stringResource(R.string.dnd),
        subtitle = if (a.on) stringResource(R.string.alert_dnd_on) else stringResource(R.string.off),
        model = {
            Hero(if (LocalFestive.current.objects) Model.FestiveMoon else Model.Moon, Indigo, Icons.Rounded.DarkMode, StageDock, Modifier.size(88.dp)) { t ->
                yaw = 0.28f * sin(t * 0.8f)
                pitch = 0.10f * sin(t * 0.6f)
                roll = -0.22f + 0.10f * sin(t * 1.1f)
                p0 = on
                glow = 0.15f + 0.50f * on
            }
        },
    )
}

@Composable
private fun BluetoothStage(a: BluetoothAlert) {
    val model = when (a.device) {
        BtDeviceType.Headphones -> if (Regex("(?i)buds|pods|ear|in-?ear|tws").containsMatchIn(a.name)) Model.Buds else Model.Headphones
        BtDeviceType.Speaker -> Model.Speaker
        BtDeviceType.Watch -> Model.Watch
        BtDeviceType.Car -> Model.Car
        BtDeviceType.Other -> Model.Headphones
    }
    val tint = Color(IslandColors.Sky)
    Stage(
        title = a.name,
        subtitle = stringResource(R.string.connected),
        model = {
            Hero(model, tint, Icons.Rounded.Bluetooth, StageDock, Modifier.size(88.dp)) { t ->
                yaw = (if (model == Model.Car) -0.75f else 0f) + 0.55f * sin(t * 0.95f)
                pitch = if (model == Model.Speaker) 0.42f else if (model == Model.Car) 0.28f else 0.14f
                roll = 0.06f * sin(t * 1.3f)
                y = 0.05f * sin(t * 1.9f)
                size = if (model == Model.Watch) 0.88f else 1f
                p0 = (a.battery ?: 100) / 100f
                glow = 0.55f
            }
        },
        trailing = a.battery?.let { battery ->
            {
                val fill = countUp(battery, delayMs = 300, durationMs = 1100)
                Box(contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(52.dp)) { glowRing(fill / 100f, if (battery <= 20) Red else Green, 4.2.dp.toPx()) }
                    Text("$fill", style = num(16.sp, FontWeight.Bold), color = Color.White, maxLines = 1)
                }
            }
        },
    )
}

@Composable
private fun AirplaneStage(a: AirplaneAlert) {
    val tint = if (a.on) Orange else Color(IslandColors.Sky)
    if (LocalFestive.current.objects) return Stage(
        title = stringResource(R.string.airplane_mode),
        subtitle = stringResource(if (a.on) R.string.christmas_airplane_on else R.string.christmas_airplane_off),
        model = {
            Hero(Model.Sleigh, Color(0xFFFFB84D), Icons.Rounded.Sledding, SleighDock, Modifier.size(88.dp), entrance = HeroEntrance.FlyBy) { t ->
                // Rides over waves of air.
                y = 0.05f * sin(t * 2.1f)
                yaw = -0.68f + 0.08f * sin(t * 0.8f)
                pitch = 0.20f + 0.04f * sin(t * 1.1f)
                roll = 0.10f + 0.07f * sin(t * 2.1f + 0.9f)
                p0 = 0.6f + 0.4f * sin(t * 4.5f)
                glow = 0.16f
            }
        },
    )
    Stage(
        title = stringResource(R.string.airplane_mode),
        subtitle = if (a.on) stringResource(R.string.alert_airplane_on) else stringResource(R.string.alert_airplane_off),
        model = {
            Hero(Model.Plane, tint, Icons.Rounded.AirplanemodeActive, StageDock, Modifier.size(88.dp), entrance = HeroEntrance.FlyBy) { t ->
                y = 0.05f * sin(t * 1.6f)
                yaw = -0.62f + 0.10f * sin(t * 0.9f)
                pitch = 0.42f + 0.05f * sin(t * 1.2f)
                roll = 0.30f + 0.05f * sin(t * 1.4f)
                glow = 0.22f
            }
        },
    )
}

@Composable
private fun NetworkStage(a: NetworkAlert) {
    val motion = LocalIslandMotion.current
    val strength = remember { Animatable(if (a.online) 0f else 1f) }
    val strike = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(motion.ms(330).toLong())
        strength.animateTo(if (a.online) 1f else 0f, tween(motion.ms(420)))
        if (!a.online) strike.animateTo(1f, spring(0.72f, motion.k(240f)))
    }
    Stage(
        title = if (a.online) stringResource(R.string.alert_online) else stringResource(R.string.alert_offline),
        subtitle = if (a.online) stringResource(R.string.alert_online_text) else stringResource(R.string.alert_offline_text),
        titleColor = if (a.online) Color.White else Color(0xFFFF6B60),
        model = {
            Hero(Model.Waves, Color(IslandColors.Sky), Icons.Rounded.Wifi, StageDock, Modifier.size(88.dp)) { t ->
                yaw = 0.32f * sin(t * 0.9f)
                pitch = 0.10f
                p0 = strength.value
                p1 = strike.value.coerceIn(0f, 1f)
                glow = 0.12f + 0.45f * strength.value
            }
        },
    )
}

@Composable
private fun CheckBadge(color: Color, delayMs: Int) {
    val ring = rememberProgress(delayMs, 420)
    val tick = rememberProgress(delayMs + 300, 300)
    val t = rememberSeconds()
    Canvas(Modifier.size(46.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        if (tick.value > 0f) ripples(c, size.width * 0.42f, size.width * 0.80f, color, t.floatValue, period = 2.2f, count = 2)
        glowRing(ring.value, color, 3.6.dp.toPx(), track = 0.10f, headGlow = 1f - tick.value)
        check(c, size.width * 0.46f, Color.White, 3.8.dp.toPx(), tick.value)
    }
}

@Composable
private fun PaymentStage(a: PaymentAlert) {
    Stage(
        title = a.amount,
        subtitle = a.merchant,
        model = {
            Hero(Model.Card, Color(0xFF5C7CFF), Icons.Rounded.CreditCard, StageDock, Modifier.size(88.dp)) { t ->
                yaw = 0.42f * sin(t * 1.0f)
                pitch = 0.18f + 0.10f * cos(t * 0.8f)
                roll = -0.16f
                glow = 0.45f
            }
        },
        trailing = { CheckBadge(Green, 200) },
    )
}

@Composable
private fun TransferStage(a: TransferDoneAlert) {
    if (LocalFestive.current.objects) return GiftStage(a)
    Stage(
        title = if (a.incoming) stringResource(R.string.received) else stringResource(R.string.sent),
        subtitle = a.name,
        model = {
            Hero(Model.Phone, Color(IslandColors.Sky), Icons.Rounded.Notifications, StageDock, Modifier.size(88.dp)) { t ->
                yaw = -0.4f + 0.22f * sin(t)
                pitch = 0.12f
                roll = 0.10f
                glow = 0.5f
            }
        },
        trailing = { CheckBadge(Color(IslandColors.Sky), 180) },
    )
}

/** What arrives is unwrapped, what was sent is closed with a lid. */
@Composable
private fun GiftStage(a: TransferDoneAlert) {
    val motion = LocalIslandMotion.current
    val lid = remember { Animatable(if (a.incoming) 0f else 1f) }
    LaunchedEffect(Unit) {
        delay(motion.ms(HeroTiming.DOCK + 260).toLong())
        lid.animateTo(if (a.incoming) 1f else 0f, spring(if (a.incoming) 0.48f else 0.9f, motion.k(90f)))
    }
    Stage(
        title = if (a.incoming) stringResource(R.string.received) else stringResource(R.string.sent),
        subtitle = a.name,
        model = {
            Hero(Model.Gift, Color(0xFFFFB84D), Icons.Rounded.CardGiftcard, GiftDock, Modifier.size(88.dp)) { t ->
                yaw = 0.52f + 0.16f * sin(t * 0.9f)
                pitch = 0.40f + 0.03f * sin(t * 1.2f)
                p0 = lid.value.coerceIn(0f, 1.15f)
                glow = 0.25f + 0.40f * lid.value.coerceIn(0f, 1f)
            }
        },
        trailing = { CheckBadge(Color(IslandColors.Sky), 180) },
    )
}

/** Text that is written by a passing light, from left to right. */
@Composable
private fun Modifier.written(index: Int): Modifier {
    val p = rememberProgress(120 + index * 90, 620)
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val x = p.value * 1.35f - 0.35f
        if (x < 1f) drawRect(
            Brush.horizontalGradient(0f to Color.Black, x.coerceIn(0f, 1f) to Color.Black, (x + 0.35f).coerceIn(0.001f, 1f) to Color.Transparent, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }
}

/** Sender and text of a notification. */
@Composable
private fun Message(a: NotificationAlert, tint: Color) {
    Column(Modifier.height(88.dp), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.rise(1)) {
            Text(a.title.ifBlank { a.appName }, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.now), color = lerp(tint, Color.White, 0.42f), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        if (a.text.isNotBlank()) {
            Text(
                a.text, color = Color.White.copy(alpha = 0.82f), fontSize = 15.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp).written(0),
            )
        }
    }
}

/**
 * A message: the picture of the sender becomes a coin (an app without a picture a tile), flips through the
 * air and lands in the island. Then the text writes itself.
 */
@Composable
private fun NotificationStage(a: NotificationAlert) {
    val cb = LocalIslandCallbacks.current
    val lift = LocalStageLift.current
    val face = a.icon ?: a.appIcon
    val coin = a.icon != null
    val tint = Color(a.accent)
    val tall = a.actions.isNotEmpty()
    Box(Modifier.fillMaxSize()) {
        // Everything belongs to the upper 88 dp; answers sit below.
        val dock = HeroDock(fromLeft = 47f, below = if (tall) -20f else 0f, unit = 31f, bigUnit = 74f)
        if (face != null) {
            val entrance = if (a.quiet || a.update > 0) HeroEntrance.InPlace else HeroEntrance.Leap
            Hero(if (LocalFestive.current.objects) Model.FestiveTile else Model.Tile, tint, Icons.Rounded.Notifications, dock, Modifier.padding(start = 17.dp).size(60.dp), entrance = entrance, face = face) { t ->
                val settle = (t - 0.8f).coerceAtLeast(0f)
                yaw = 0.34f * sin(settle * 1.25f)
                pitch = 0.10f * sin(settle * 0.9f)
                roll = 0.05f * sin(t * 1.4f)
                p0 = if (coin) 1f else 0f
                glow = 0.45f
            }
            if (coin && a.appIcon != null) {
                Image(a.appIcon, null, Modifier.offset(x = 60.dp, y = (44f + 9f - lift / 2f).dp).size(20.dp).rise(4).clip(RoundedCornerShape(6.dp)))
            }
        } else {
            Box(Modifier.padding(start = 23.dp, top = 20.dp).rise(0)) { Avatar(null, a.title.ifBlank { a.appName }, 48.dp) }
        }
        Column(Modifier.fillMaxSize().padding(start = 90.dp, end = 20.dp)) {
            // More from the same app: the new text pushes the old one up, everything else stays.
            AnimatedContent(
                a, contentKey = { it.update }, label = "message",
                transitionSpec = {
                    (fadeIn(tween(180, 60)) + slideInVertically(tween(260)) { it / 4 }) togetherWith
                        (fadeOut(tween(110)) + slideOutVertically(tween(200)) { -it / 5 }) using SizeTransform(clip = false)
                },
            ) { shown ->
                CompositionLocalProvider(LocalEntranceDelay provides if (shown.update > 0) 0 else LocalEntranceDelay.current) { Message(shown, tint) }
            }
            if (tall) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    a.actions.take(2).forEachIndexed { i, action ->
                        Box(
                            Modifier.rise(5 + i).height(32.dp).clip(CircleShape).background(if (i == 0) tint.copy(alpha = 0.30f) else IslandFill)
                                .clickable { action.run(); cb.onAlertHandled() }.padding(horizontal = 15.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(action.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
    }
}
