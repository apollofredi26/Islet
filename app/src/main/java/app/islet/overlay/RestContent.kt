package app.islet.overlay

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.R
import app.islet.core.IslandHub
import app.islet.core.IslandMetrics
import app.islet.core.NetKind
import app.islet.core.PhoneStatus
import app.islet.data.RestInfo
import java.text.SimpleDateFormat
import java.util.Date

/** What stands next to the camera while nothing is going on. Stands still: it only changes with the minute or the battery. */
@Composable
internal fun RestContent(m: IslandMetrics) {
    if (m.restLeft == RestInfo.None && m.restRight == RestInfo.None) return
    val phone by IslandHub.phone.collectAsState()
    Row(Modifier.fillMaxSize().padding(horizontal = m.restMargin.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight(), Alignment.CenterStart) { RestItem(m.restLeft, phone) }
        Box(Modifier.weight(1f).fillMaxHeight(), Alignment.CenterEnd) { RestItem(m.restRight, phone) }
    }
}

@Composable
private fun RestItem(info: RestInfo, phone: PhoneStatus) {
    when (info) {
        RestInfo.None -> Unit
        RestInfo.Time -> {
            val context = LocalContext.current
            val locale = LocalConfiguration.current.locales[0]
            val time = remember(phone.minute, locale) {
                SimpleDateFormat(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", locale).format(Date(phone.minute.takeIf { it > 0 } ?: System.currentTimeMillis()))
            }
            RollingText(time, num(15.sp), Color.White, down = false)
        }
        RestInfo.Battery -> Row(verticalAlignment = Alignment.CenterVertically) {
            if (phone.charging) Icon(Icons.Rounded.Bolt, null, tint = Green, modifier = Modifier.padding(end = 1.dp).size(13.dp))
            BatteryNumber(phone.level, if (phone.charging) Green else if (phone.level <= 20) Red else Color.White)
        }
        RestInfo.Internet -> NetGlyph(phone)
    }
}

/** A battery with its number inside. Where it is empty the number is white, where it is full it is black. */
@Composable
private fun BatteryNumber(level: Int, color: Color) {
    val fill by animateFloatAsState(level / 100f, spring(0.8f, 60f), label = "battery")
    val tint by animateColorAsState(color, label = "battery-color")
    val text = rememberTextMeasurer().measure(level.toString(), num(12.sp, FontWeight.Bold))
    val said = stringResource(R.string.percent, level)
    val path = remember { Path() }
    Canvas(Modifier.size(31.dp, 17.dp).semantics { contentDescription = said }) {
        val r = CornerRadius(6.dp.toPx())
        path.reset()
        path.addRoundRect(RoundRect(0f, 0f, size.width, size.height, r))
        val split = size.width * fill
        val at = Offset((size.width - text.size.width) / 2f, (size.height - text.size.height) / 2f)
        clipPath(path) {
            drawRect(tint.copy(alpha = 0.32f))
            clipRect(right = split) {
                drawRect(tint)
                drawText(text, Color.Black, at)
            }
            clipRect(left = split) { drawText(text, Color.White, at) }
        }
    }
}

/** Wi-Fi as waves, mobile data as bars, nothing as a crossed out wave. */
@Composable
private fun NetGlyph(phone: PhoneStatus) {
    val on = Color.White
    val off = Color.White.copy(alpha = 0.30f)
    val said = stringResource(if (phone.net == NetKind.None) R.string.disconnected else R.string.info_internet)
    Canvas(Modifier.size(20.dp, 16.dp).semantics { contentDescription = said }) {
        if (phone.net == NetKind.Mobile) {
            val w = size.width * 0.17f
            val step = (size.width - w) / 3f
            for (i in 0..3) {
                val h = size.height * (0.34f + 0.22f * i)
                drawRoundRect(if (i < phone.bars) on else off, Offset(i * step, size.height - h), Size(w, h), CornerRadius(w / 2f))
            }
            return@Canvas
        }
        val c = Offset(size.width / 2f, size.height * 0.93f)
        val line = size.height * 0.145f
        val bars = if (phone.net == NetKind.None) 0 else phone.bars.coerceAtLeast(1)
        drawCircle(if (bars >= 1) on else off, line * 0.86f, c - Offset(0f, line * 0.4f))
        for (i in 1..3) {
            val r = size.height * 0.27f * i + line * 0.4f
            // Four steps: the dot and one wave each.
            drawArc(if (bars > i) on else off, -135f, 90f, false, c - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(line, cap = StrokeCap.Round))
        }
        if (phone.net == NetKind.None) drawLine(Red, Offset(size.width * 0.16f, size.height * 0.08f), Offset(size.width * 0.84f, size.height * 0.95f), line, StrokeCap.Round)
    }
}
