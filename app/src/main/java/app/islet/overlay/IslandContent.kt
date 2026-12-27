package app.islet.overlay

import androidx.compose.material.icons.rounded.Check
import app.islet.core.ChargingActivity
import app.islet.core.ChargeState
import androidx.compose.material.icons.rounded.Bolt
import app.islet.R
import androidx.compose.ui.res.stringResource
import app.islet.core.TravelMode
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.Train
import android.os.Build
import app.islet.data.UnlockLook
import app.islet.core.AirplaneAlert
import app.islet.core.HotspotActivity
import app.islet.core.NetworkAlert
import app.islet.core.PaymentAlert
import app.islet.core.TransferActivity
import app.islet.core.TransferDoneAlert
import app.islet.overlay.model.Model
import app.islet.overlay.model.Model3D
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.sin
import android.media.AudioManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.ui.graphics.Brush
import app.islet.core.AppChoice
import app.islet.core.Detail
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.core.AlarmActivity
import app.islet.core.BluetoothAlert
import app.islet.core.BtDeviceType
import app.islet.core.CallActivity
import app.islet.core.ChargingAlert
import app.islet.core.FlashlightActivity
import app.islet.core.FocusAlert
import app.islet.core.IslandAlert
import app.islet.core.IslandColors
import app.islet.core.IslandLayout
import app.islet.core.IslandMetrics
import app.islet.core.IslandScene
import app.islet.core.LiveActivity
import app.islet.core.LiveUpdateActivity
import app.islet.core.MediaActivity
import app.islet.core.NavigationActivity
import app.islet.core.NotificationAlert
import app.islet.core.RingerAlert
import app.islet.core.ScreenRecordingActivity
import app.islet.core.TimerActivity
import app.islet.core.UnlockAlert
import app.islet.core.formatElapsed
import app.islet.overlay.halo.LocalHalo
import app.islet.ui.theme.Fonts
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.delay

internal val Orange = Color(IslandColors.Orange)
internal val Green = Color(IslandColors.Green)
internal val Red = Color(IslandColors.Red)
internal val Indigo = Color(IslandColors.Indigo)

internal fun num(size: TextUnit, weight: FontWeight = FontWeight.SemiBold, family: FontFamily = Fonts.IslandNumbers) = TextStyle(
    fontFamily = family,
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = "tnum",
    letterSpacing = 0.sp,
    lineHeight = size * 1.08f,
)

internal val Label = TextStyle(fontFamily = Fonts.Island, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)

@Composable
fun SceneContent(scene: IslandScene, metrics: IslandMetrics, width: Float) {
    when (scene) {
        IslandScene.Hidden -> Unit
        IslandScene.Idle -> Fitted(metrics, width) { m, _ -> RestContent(m) }
        is IslandScene.Compact -> Fitted(metrics, width) { m, w -> CompactContent(scene.primary, m, w) }
        is IslandScene.Gemini -> GeminiContent(metrics, width)
        is IslandScene.TurnOff -> BelowCamera(IslandLayout.clearance(scene, metrics)) { TurnOffContent(scene.app) }
        is IslandScene.Expanded -> BelowCamera(IslandLayout.clearance(scene, metrics)) { ExpandedContent(scene.primary) }
        // The unlock animation spans the whole shape (its rim glows) and handles the inset itself.
        is IslandScene.Alert -> {
            val alert = scene.entry.alert
            BelowCamera(if (alert is UnlockAlert) 0f else IslandLayout.clearance(scene, metrics)) {
                if (metrics.bigAlerts && alert !is UnlockAlert) StageAlert(alert, IslandLayout.clearance(scene, metrics))
                else if (alert is UnlockAlert || alert is NotificationAlert) AlertContent(alert, metrics, width) else Fitted(metrics, width) { m, w -> AlertContent(alert, m, w) }
            }
        }
    }
}

/** The content is made for a pill of a certain height. In a lower one all of it gets smaller, instead of touching the edge. */
@Composable
private fun Fitted(m: IslandMetrics, width: Float, content: @Composable (IslandMetrics, Float) -> Unit) {
    val k = m.baseHeight / IslandMetrics.SMALL_HEIGHT
    if (k >= 1f) return content(m, width)
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density * k, density.fontScale)) {
        content(m.copy(baseWidth = m.baseWidth / k, baseHeight = IslandMetrics.SMALL_HEIGHT), width / k)
    }
}

/** Spark on the left, voice on the right – drawn by the same clock as the light around the island. */
@Composable
private fun GeminiContent(m: IslandMetrics, width: Float) {
    val halo = LocalHalo.current
    if (halo != null && halo.hasShader) {
        Canvas(Modifier.fillMaxSize()) { halo.drawContent(this) }
    } else {
        CompactRow(m, width,
            leading = { Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF8AA4FF), modifier = Modifier.size(21.dp)) },
            trailing = { Waveform(Color(0xFF8AA4FF), true, Modifier.size(24.dp, 15.dp)) },
        )
    }
}

/** Keeps tall layouts clear of the real camera hole (see IslandLayout.clearance). */
@Composable
private fun BelowCamera(inset: Float, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(top = inset.dp)) { content() }
}

// =================================================================================================
// Compact: leading + trailing views on both sides of the camera area.
// =================================================================================================

@Composable
private fun CompactRow(
    metrics: IslandMetrics,
    width: Float,
    leading: @Composable BoxScope.() -> Unit,
    trailing: @Composable BoxScope.() -> Unit,
) {
    val inset = ((metrics.baseHeight - 24f) / 2f).coerceAtLeast(6f)
    val side = ((width - metrics.baseWidth) / 2f + metrics.baseWidth * 0.14f).coerceAtLeast(metrics.baseHeight)
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(side.dp).fillMaxHeight().padding(start = inset.dp), contentAlignment = Alignment.CenterStart, content = leading)
        Spacer(Modifier.weight(1f))
        Box(Modifier.width(side.dp).fillMaxHeight().padding(end = (inset + 2f).dp), contentAlignment = Alignment.CenterEnd, content = trailing)
    }
}

/** Room (dp) for what stands on the right, see [CompactRow]. */
private fun trailingRoom(m: IslandMetrics, width: Float) =
    (((width - m.baseWidth) / 2f + m.baseWidth * 0.14f).coerceAtLeast(m.baseHeight) - ((m.baseHeight - 24f) / 2f).coerceAtLeast(6f) - 2f).dp

@Composable
private fun CompactContent(a: LiveActivity, m: IslandMetrics, width: Float) {
    when (a) {
        is MediaActivity -> CompactRow(m, width,
            leading = { ArtImage(a.art, 24.dp, 6.dp) },
            trailing = { Waveform(Color(a.accent), a.playing, Modifier.size(25.dp, 17.dp), second = Color(a.palette.firstOrNull() ?: a.accent), moving = LocalChoices.current.on(Detail.MusicWave)) },
        )
        is TimerActivity -> {
            val now = rememberNow()
            CompactRow(m, width,
                leading = { SecondRing(a, now) },
                trailing = { a.display(now).let { RollingText(it, fittingStyle(it, num(15.sp), trailingRoom(m, width)), Orange, down = a.countDown) } },
            )
        }
        is CallActivity -> {
            val now = rememberNow()
            CompactRow(m, width,
                leading = { Icon(Icons.Rounded.Phone, null, tint = Green, modifier = Modifier.size(20.dp)) },
                trailing = {
                    if (a.startedAt != null) formatElapsed(now - a.startedAt).let { RollingText(it, fittingStyle(it, num(15.sp), trailingRoom(m, width)), Green, down = false) }
                    else Waveform(Green, true, Modifier.size(24.dp, 14.dp))
                },
            )
        }
        is AlarmActivity -> CompactRow(m, width,
            leading = {
                Model3D(Model.Alarm, Orange, Icons.Rounded.Alarm, Modifier.size(30.dp), unit = 0.47f) { t ->
                    p0 = sin(t * 60f)
                    roll = 0.12f * sin(t * 45f)
                    glow = 0.2f
                }
            },
            trailing = { PulsingDot(Orange, 9.dp) },
        )
        is NavigationActivity -> CompactNavigation(a, m, width)
        is LiveUpdateActivity -> {
            val now = rememberNow()
            CompactRow(m, width,
                leading = { AppGlyph(a.largeIcon ?: a.appIcon, 22.dp) },
                trailing = {
                    val t = a.trailingText(now)
                    if (t != null && t.length <= 8) RollingText(t, num(15.sp), Color(a.accent), down = a.chronoCountDown)
                    else if (t != null) Text(t, style = num(15.sp), color = Color(a.accent), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    else PulsingDot(Color(a.accent), 8.dp)
                },
            )
        }
        is FlashlightActivity -> CompactRow(m, width,
            leading = {
                TorchGlyph(Modifier.size(30.dp), if (a.maxLevel > 1) a.level / a.maxLevel.toFloat() else 1f)
            },
            trailing = {
                val f = if (a.maxLevel > 1) a.level / a.maxLevel.toFloat() else 1f
                LevelPill(f, Modifier.size(24.dp, 8.dp))
            },
        )
        is ScreenRecordingActivity -> {
            val el = rememberElapsed(500)
            CompactRow(m, width,
                leading = { PulsingDot(Red, 11.dp) },
                trailing = { formatElapsed(el - a.startedAt).let { RollingText(it, fittingStyle(it, num(15.sp), trailingRoom(m, width)), Red, down = false) } },
            )
        }
        is TransferActivity -> CompactRow(m, width,
            leading = { TransferRing(a.progress, a.incoming, Modifier.size(25.dp), stroke = 2.4f) },
            trailing = {
                if (a.progress != null) RollingText(stringResource(R.string.percent, (a.progress * 100).toInt()), num(15.sp), Color(IslandColors.Sky), down = false)
                else PulsingDot(Color(IslandColors.Sky), 8.dp)
            },
        )
        is ChargingActivity -> {
            val level by animateFloatAsState(a.level / 100f, spring(0.8f, 60f), label = "charge")
            CompactRow(m, width,
                leading = { BatteryGlyph(level, Green, charging = a.state == ChargeState.Charging, modifier = Modifier.size(27.dp, 13.dp)) },
                trailing = { RollingText(stringResource(R.string.percent, a.level), num(15.sp), Green, down = false) },
            )
        }
        is HotspotActivity -> CompactRow(m, width,
            leading = {
                Model3D(Model.Links, Color(a.accent), Icons.Rounded.WifiTethering, Modifier.size(30.dp), unit = 0.47f, still = true) { yaw = 0.3f; pitch = 0.2f; glow = 0.2f }
            },
            trailing = { Icon(Icons.Rounded.WifiTethering, null, tint = Color(a.accent), modifier = Modifier.size(18.dp)) },
        )
    }
}

/** Small navigation: arrow and distance, the line and its stops, or the taxi and its minutes. */
@Composable
private fun CompactNavigation(a: NavigationActivity, m: IslandMetrics, width: Float) {
    val accent = Color(a.accent)
    val t = a.trip
    val text = when (a.mode) {
        TravelMode.Transit -> when {
            t.stopsLeft != null -> if (t.stopsLeft == 1) stringResource(R.string.nav_one_stop) else stringResource(R.string.nav_stops, t.stopsLeft)
            t.departsIn != null -> duration(t.departsIn)
            else -> t.departure ?: t.arrival ?: t.minutes?.let { duration(it) } ?: a.primary
        }
        TravelMode.Ride -> (t.departsIn ?: t.minutes)?.let { duration(it) } ?: a.primary
        else -> a.primary
    }
    CompactRow(m, width,
        leading = {
            when (a.mode) {
                TravelMode.Transit -> LineBadge(t, accent, large = false)
                TravelMode.Ride -> Icon(Icons.Rounded.LocalTaxi, null, tint = accent, modifier = Modifier.size(22.dp))
                else -> if (a.maneuver != null) Maneuver(a.maneuver, accent, 22.dp) else TurnArrow(a.turn ?: 0f, accent, Modifier.size(22.dp))
            }
        },
        trailing = {
            val soon = a.mode == TravelMode.Transit && t.stopsLeft == 1
            if (text.length <= 8) RollingText(text, num(15.sp), if (soon) Orange else Color.White)
            else Text(text, style = Label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    )
}

/** The running second as a small ring. Moves once per second, so a long timer costs next to nothing. */
@Composable
private fun SecondRing(a: TimerActivity, now: Long) {
    val sec = if (!a.running) 0 else ((kotlin.math.abs(a.baseWallTime - now) / 1000) % 60).toInt()
    val f by animateFloatAsState(sec / 60f, spring(0.62f, 380f), label = "second")
    Canvas(Modifier.size(23.dp)) {
        glowRing(f, Orange, 2.3.dp.toPx(), track = 0.22f)
        val c = Offset(size.width / 2f, size.height / 2f)
        val angle = (f * 360f - 90f) * (Math.PI / 180.0).toFloat()
        drawLine(Orange, c, Offset(c.x + kotlin.math.cos(angle) * size.width * 0.19f, c.y + sin(angle) * size.width * 0.19f), 2.dp.toPx(), StrokeCap.Round)
    }
}

/** The flashlight for the small island, with a glow in front of the lens that is as strong as the light. */
@Composable
internal fun TorchGlyph(modifier: Modifier, level: Float = 1f) {
    val shine by animateFloatAsState(level.coerceIn(0.1f, 1f), spring(0.85f, 260f), label = "torch")
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val lens = Offset(size.width * 0.73f, size.height * 0.27f)
            softLight(listOf(Color(0xFFFFF0C4).copy(alpha = 0.45f + 0.50f * shine), Color(0xFFD9C8FF).copy(alpha = 0.10f + 0.22f * shine), Color.Transparent), lens, size.width * (0.44f + 0.18f * shine))
        }
        Model3D(Model.TorchSmall, Color(IslandColors.Lavender), Icons.Rounded.FlashlightOn, Modifier.fillMaxSize(), unit = 0.52f, still = true) {
            roll = -0.78f; pitch = 0.52f; yaw = 0.30f; p0 = 0.35f + 0.65f * shine; glow = 0f
        }
    }
}

/** Holding the open island: should this app stay out of it from now on? */
@Composable
private fun TurnOffContent(app: AppChoice) {
    val cb = LocalIslandCallbacks.current
    Row(Modifier.fillMaxSize().padding(start = 20.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.rise(0)) { AppGlyph(app.icon, 42.dp) }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f).rise(1)) {
            Text(app.label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.turn_off_ask), color = Color.White.copy(alpha = 0.66f), fontSize = 14.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        CircleAction(Icons.Rounded.Close, IslandFill, Color.White, Modifier.rise(2), label = stringResource(R.string.turn_off_no)) { cb.onTurnOff(null) }
        Spacer(Modifier.width(10.dp))
        CircleAction(Icons.Rounded.VisibilityOff, Red, Color.White, Modifier.rise(3), label = stringResource(R.string.turn_off_yes, app.label)) { cb.onTurnOff(app) }
    }
}

// =================================================================================================
// Minimal: the small circle that splits off for a second (or third) activity.
// =================================================================================================

@Composable
fun MinimalContent(a: LiveActivity) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (a) {
            is MediaActivity -> if (a.art != null) {
                Image(a.art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().padding(7.dp).clip(CircleShape))
            } else {
                Waveform(Color(a.accent), a.playing, Modifier.size(18.dp, 12.dp), bars = 4)
            }
            is TimerActivity -> Icon(if (a.countDown) Icons.Rounded.Timer else Icons.Rounded.AvTimer, null, tint = Orange, modifier = Modifier.size(19.dp))
            is CallActivity -> Icon(Icons.Rounded.Phone, null, tint = Green, modifier = Modifier.size(18.dp))
            is AlarmActivity -> Icon(Icons.Rounded.Alarm, null, tint = Orange, modifier = Modifier.size(19.dp))
            is NavigationActivity -> when (a.mode) {
                TravelMode.Transit -> Icon(Icons.Rounded.Train, null, tint = Color(a.accent), modifier = Modifier.size(19.dp))
                TravelMode.Ride -> Icon(Icons.Rounded.LocalTaxi, null, tint = Color(a.accent), modifier = Modifier.size(19.dp))
                else -> if (a.maneuver != null) Maneuver(a.maneuver, Color(a.accent), 19.dp) else TurnArrow(a.turn ?: 0f, Color(a.accent), Modifier.size(19.dp))
            }
            is LiveUpdateActivity -> AppGlyph(a.largeIcon ?: a.appIcon, 20.dp)
            is FlashlightActivity -> TorchGlyph(Modifier.size(24.dp), if (a.maxLevel > 1) a.level / a.maxLevel.toFloat() else 1f)
            is ScreenRecordingActivity -> PulsingDot(Red, 10.dp)
            is TransferActivity -> TransferRing(a.progress, a.incoming, Modifier.size(24.dp), stroke = 2.4f)
            is HotspotActivity -> Icon(Icons.Rounded.WifiTethering, null, tint = Color(a.accent), modifier = Modifier.size(18.dp))
            is ChargingActivity -> {
                RingProgress(a.level / 100f, Green, Modifier.size(24.dp), stroke = 2.4.dp)
                Icon(Icons.Rounded.Bolt, null, tint = Green, modifier = Modifier.size(14.dp))
            }
        }
    }
}

// =================================================================================================
// Alerts
// =================================================================================================

/** One symbol and one word, as narrow as the music. [mark] stands where there is nothing to say. */
@Composable
private fun Slim(alert: IslandAlert, m: IslandMetrics, width: Float, color: Color, mark: ImageVector? = null, symbol: @Composable BoxScope.() -> Unit) = CompactRow(m, width,
    leading = symbol,
    trailing = {
        val word = IslandLayout.slimLabel(alert)
        if (word != null) Text(word, style = fittingStyle(word, if (word.any { it.isDigit() }) num(15.sp) else Label, trailingRoom(m, width)), color = color, maxLines = 1, softWrap = false)
        else if (mark != null) Icon(mark, null, tint = color, modifier = Modifier.size(21.dp))
    },
)

@Composable
private fun AlertContent(alert: IslandAlert, m: IslandMetrics, width: Float) {
    when (alert) {
        is ChargingAlert -> {
            val color = if (alert.low) Red else Green
            val anim = remember { Animatable(if (alert.low) alert.level / 100f else 0f) }
            LaunchedEffect(alert.level) { anim.animateTo(alert.level / 100f, spring(0.8f, 60f)) }
            Slim(alert, m, width, color) { BatteryGlyph(anim.value, color, charging = !alert.low, modifier = Modifier.size(27.dp, 13.dp)) }
        }
        is RingerAlert -> {
            val (icon, color) = when (alert.mode) {
                AudioManager.RINGER_MODE_SILENT -> Icons.Rounded.NotificationsOff to Red
                AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration to Orange
                else -> Icons.Rounded.Notifications to Color.White
            }
            Slim(alert, m, width, color) { SwingIcon(icon, color, 20.dp) }
        }
        is FocusAlert -> (if (alert.on) Indigo else IslandSecondary).let { Slim(alert, m, width, it) { Icon(Icons.Rounded.DarkMode, stringResource(R.string.dnd), tint = it, modifier = Modifier.size(20.dp)) } }
        is BluetoothAlert -> Slim(alert, m, width, Green, Icons.Rounded.Check) { Icon(btIcon(alert.device), alert.name, tint = Color.White, modifier = Modifier.size(21.dp)) }
        is AirplaneAlert -> (if (alert.on) Orange else IslandSecondary).let { Slim(alert, m, width, it) { Icon(Icons.Rounded.AirplanemodeActive, stringResource(R.string.airplane_mode), tint = it, modifier = Modifier.size(20.dp)) } }
        is NetworkAlert -> (if (alert.online) Color(IslandColors.Sky) else Red).let {
            Slim(alert, m, width, it, if (alert.online) Icons.Rounded.Check else Icons.Rounded.Close) { Icon(if (alert.online) Icons.Rounded.Wifi else Icons.Rounded.WifiOff, stringResource(R.string.internet), tint = it, modifier = Modifier.size(20.dp)) }
        }
        is PaymentAlert -> Slim(alert, m, width, Green) { Icon(Icons.Rounded.CreditCard, stringResource(R.string.payment), tint = Green, modifier = Modifier.size(20.dp)) }
        is TransferDoneAlert -> Slim(alert, m, width, Color(IslandColors.Sky), Icons.Rounded.Check) { Icon(Icons.Rounded.SwapVert, stringResource(if (alert.incoming) R.string.received else R.string.sent), tint = Color(IslandColors.Sky), modifier = Modifier.size(20.dp)) }
        is UnlockAlert -> m.clearance(IslandLayout.contentTop(alert, m)).let { inset ->
            if (m.unlockLook == UnlockLook.Hologram && Build.VERSION.SDK_INT >= 33) UnlockHologram(alert, inset) else UnlockContent(alert, inset)
        }
        is NotificationAlert -> Row(
            Modifier.fillMaxSize().padding(start = 14.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(46.dp).rise(0)) {
                val main = alert.icon ?: alert.appIcon
                if (main != null) {
                    Image(
                        main, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(if (alert.icon != null) CircleShape else RoundedCornerShape(12.dp)),
                    )
                } else {
                    Avatar(null, alert.title.ifBlank { alert.appName }, 46.dp)
                }
                if (alert.icon != null && alert.appIcon != null) {
                    Image(
                        alert.appIcon, null,
                        modifier = Modifier.size(18.dp).align(Alignment.BottomEnd).clip(RoundedCornerShape(5.dp)),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).rise(1)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(alert.title.ifBlank { alert.appName }, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.now), color = IslandSecondary, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
                }
                if (alert.text.isNotBlank()) {
                    Text(alert.text, color = IslandSecondary, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 18.sp)
                }
            }
        }
    }
}

// =================================================================================================
// Small building blocks
// =================================================================================================

private fun btIcon(type: BtDeviceType): ImageVector = when (type) {
    BtDeviceType.Headphones -> Icons.Rounded.Headphones
    BtDeviceType.Speaker -> Icons.Rounded.Speaker
    BtDeviceType.Watch -> Icons.Rounded.Watch
    BtDeviceType.Car -> Icons.Rounded.DirectionsCar
    BtDeviceType.Other -> Icons.Rounded.Bluetooth
}

@Composable
private fun SwingIcon(icon: ImageVector, tint: Color, size: Dp, repeat: Boolean = false) {
    val rot = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        do {
            delay(140)
            for (angle in listOf(-26f, 22f, -16f, 11f, -6f, 3f, 0f)) rot.animateTo(angle, tween(75))
            if (repeat) delay(500)
        } while (repeat)
    }
    Icon(
        icon, null, tint = tint,
        modifier = Modifier.size(size).graphicsLayer {
            rotationZ = rot.value
            transformOrigin = TransformOrigin(0.5f, 0.12f)
        },
    )
}

@Composable
internal fun Maneuver(bitmap: ImageBitmap?, tint: Color, size: Dp) {
    if (bitmap != null) {
        Image(bitmap, null, colorFilter = ColorFilter.tint(tint), modifier = Modifier.size(size))
    } else {
        Icon(Icons.Rounded.Navigation, null, tint = tint, modifier = Modifier.size(size))
    }
}

@Composable
internal fun AppGlyph(bitmap: ImageBitmap?, size: Dp) {
    if (bitmap != null) {
        Image(bitmap, null, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(CircleShape))
    } else {
        Box(Modifier.size(size).clip(CircleShape).background(IslandFill))
    }
}

@Composable
internal fun Avatar(bitmap: ImageBitmap?, name: String, size: Dp) {
    if (bitmap != null) {
        Image(bitmap, null, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(CircleShape))
    } else {
        val initials = name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
        Box(
            Modifier.size(size).clip(CircleShape).background(Color(0xFF636366)),
            contentAlignment = Alignment.Center,
        ) {
            Text(initials.ifEmpty { "?" }, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** How bright the flashlight shines. */
@Composable
private fun LevelPill(fraction: Float, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(fraction.coerceIn(0.10f, 1f), spring(0.85f, 260f), label = "level")
    Canvas(modifier) {
        val y = size.height / 2f
        val r = size.height / 2f
        drawLine(Color(0xFFC9C3FF).copy(alpha = 0.24f), Offset(r, y), Offset(size.width - r, y), size.height, StrokeCap.Round)
        val end = r + (size.width - 2f * r) * f
        drawLine(Brush.horizontalGradient(listOf(Color(0xFFA99CFF), Color.White), 0f, end), Offset(r, y), Offset(end, y), size.height, StrokeCap.Round)
    }
}
