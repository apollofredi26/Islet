package app.islet.overlay

import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.R
import app.islet.core.ChargeState
import app.islet.core.ChargingActivity
import app.islet.core.Units
import app.islet.overlay.model.Model
import app.islet.overlay.model.Model3D
import app.islet.ui.theme.Fonts
import java.util.Date
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

private val Soft = Color.White.copy(alpha = 0.66f)

/** Charging in detail: the battery as an object, how long it takes, how much power flows, how warm it gets. */
@Composable
internal fun ChargingExpanded(a: ChargingActivity) {
    val cb = LocalIslandCallbacks.current
    val motion = LocalIslandMotion.current
    val fill = remember { Animatable(0f) }
    LaunchedEffect(a.level) { fill.animateTo(a.level / 100f, spring(0.62f, motion.k(24f))) }
    val flowing = a.state == ChargeState.Charging
    val facts = buildList {
        a.fullAt?.let { add(stringResource(R.string.charge_full_at) to DateFormat.getTimeFormat(LocalContext.current).format(Date(it))) }
        a.watts?.let { add(stringResource(R.string.charge_power) to stringResource(R.string.unit_watt, it)) }
        a.celsius?.let {
            add(stringResource(R.string.charge_temperature) to if (Units.fahrenheit) stringResource(R.string.unit_fahrenheit, (it * 1.8f + 32f).roundToInt()) else stringResource(R.string.unit_celsius, it))
        }
    }
    Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (a.wireless) Model3D(Model.Orb, Green, Icons.Rounded.Bolt, Modifier.size(92.dp).rise(0), unit = 0.47f) { t ->
                yaw = 0.20f * sin(t)
                pitch = 0.12f + 0.05f * cos(t * 1.2f)
                p0 = fill.value.coerceIn(0f, 1f)
                p1 = 1f
                p2 = fill.value.coerceIn(0f, 1f)
                p3 = 0.22f * exp(-t * 0.6f) * sin(t * 4.4f) + 0.03f * sin(t * 1.9f)
                glow = if (flowing) 0.40f + 0.12f * sin(t * 2.2f) else 0.18f
            } else Model3D(Model.Cell, Green, Icons.Rounded.BatteryChargingFull, Modifier.size(92.dp).rise(0), unit = 0.50f) { t ->
                val swing = exp(-t * 0.75f)
                yaw = -0.42f + 0.10f * sin(t * 1.1f)
                pitch = 0.16f + 0.05f * cos(t * 0.8f)
                roll = 0.13f + 0.08f * sin(t * 4.6f) * swing
                p0 = fill.value.coerceIn(0.02f, 1f)
                p1 = 0.45f * sin(t * 5.4f) * swing + 0.05f * sin(t * 2.1f)
                p2 = if (flowing) 1f else 0f
                glow = if (flowing) 0.45f + 0.12f * sin(t * 2.2f) else 0.20f
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.rise(1)) {
                    RollingText("${a.level}", num(38.sp, FontWeight.Bold, Fonts.Stretched), Color.White, down = false)
                    Text("%", style = num(18.sp, FontWeight.Bold), color = Soft, modifier = Modifier.padding(start = 3.dp, bottom = 6.dp))
                }
                val what = stringResource(
                    when {
                        a.state == ChargeState.Full -> R.string.charge_full
                        a.state == ChargeState.Paused -> R.string.charge_paused
                        a.fast -> R.string.charge_fast
                        a.wireless -> R.string.demo_wireless
                        else -> R.string.alert_charging
                    }
                )
                Text(what, color = if (a.state == ChargeState.Paused) Orange else Green, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.rise(2))
                a.minutes?.let {
                    Text(stringResource(R.string.charge_left, duration(it)), color = Soft, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.rise(2))
                }
            }
            a.openSettings?.let { open ->
                CircleAction(Icons.Rounded.Settings, IslandFill, Color.White, Modifier.rise(3), size = 40.dp) { open(); cb.onOpenedElsewhere() }
            }
        }
        if (facts.isNotEmpty()) Row(Modifier.fillMaxWidth().height(52.dp).rise(4), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            facts.forEach { (name, value) ->
                Column(
                    Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(17.dp)).background(Color.White.copy(alpha = 0.10f)).padding(horizontal = 11.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(name, color = Soft, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(value, color = Color.White, style = num(16.sp, FontWeight.Bold), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
