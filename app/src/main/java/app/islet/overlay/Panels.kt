package app.islet.overlay

import androidx.compose.foundation.layout.widthIn
import app.islet.core.ChargingActivity
import app.islet.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.core.ActionRole
import app.islet.core.AlarmActivity
import app.islet.core.CallActivity
import app.islet.core.FlashlightActivity
import app.islet.core.HotspotActivity
import app.islet.core.IslandColors
import app.islet.core.LiveActivity
import app.islet.core.LiveUpdateActivity
import app.islet.core.Detail
import app.islet.core.MediaActivity
import app.islet.core.NavigationActivity
import app.islet.core.OutputType
import app.islet.core.ScreenRecordingActivity
import app.islet.core.TimerActivity
import app.islet.core.TransferActivity
import app.islet.core.formatElapsed
import app.islet.overlay.halo.LocalHalo
import app.islet.overlay.model.Model
import app.islet.overlay.model.Model3D
import app.islet.ui.theme.Fonts
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

// =================================================================================================
// Expanded: the large panels.
// =================================================================================================

@Composable
internal fun ExpandedContent(a: LiveActivity) {
    when (a) {
        is MediaActivity -> MediaExpanded(a)
        is TimerActivity -> TimerExpanded(a)
        is CallActivity -> CallExpanded(a)
        is AlarmActivity -> AlarmExpanded(a)
        is NavigationActivity -> NavigationExpanded(a)
        is ChargingActivity -> ChargingExpanded(a)
        is LiveUpdateActivity -> LiveExpanded(a)
        is FlashlightActivity -> FlashlightPanel(a)
        is ScreenRecordingActivity -> ScreenRecordingExpanded(a)
        is TransferActivity -> TransferExpanded(a)
        is HotspotActivity -> HotspotExpanded(a)
    }
}

@Composable
private fun MediaExpanded(a: MediaActivity) {
    val cb = LocalIslandCallbacks.current
    val halo = LocalHalo.current
    val now = rememberElapsed(250)
    Column(Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(a, Modifier.rise(0))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).rise(1)) {
                Text(
                    a.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    modifier = Modifier.basicMarquee(initialDelayMillis = 1600),
                )
                Text(a.artist, color = Color.White.copy(alpha = 0.66f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Waveform(Color(a.accent), a.playing, Modifier.size(34.dp, 26.dp).rise(2), bars = 7, second = halo?.color(2)?.takeIf { a.palette.isNotEmpty() }, moving = LocalChoices.current.on(Detail.MusicWave))
        }
        Spacer(Modifier.height(13.dp))
        MediaProgress(a, a.positionNow(now), Modifier.rise(3)) {
            a.controls.seekTo(it)
            cb.onInteraction()
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().rise(4), contentAlignment = Alignment.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                IslandIconButton(Icons.Rounded.FastRewind, 34.dp, enabled = a.canPrev) { a.controls.previous(); cb.onInteraction() }
                PlayPause(a.playing) { a.controls.playPause(); cb.onInteraction() }
                IslandIconButton(Icons.Rounded.FastForward, 34.dp, enabled = a.canNext) { a.controls.next(); cb.onInteraction() }
            }
            val out = a.output
            if (out != null) {
                val away = out.type != OutputType.Phone
                IslandIconButton(
                    outputIcon(out.type), 21.dp, Modifier.align(Alignment.CenterEnd),
                    tint = if (away) Color(a.accent) else Color.White.copy(alpha = 0.72f),
                    enabled = a.openOutput != null, label = stringResource(R.string.audio_output, out.name),
                ) { a.openOutput?.invoke(); cb.onOpenedElsewhere() }
            }
        }
    }
}

private fun outputIcon(type: OutputType): ImageVector = when (type) {
    OutputType.Phone -> Icons.Rounded.Smartphone
    OutputType.Headphones -> Icons.Rounded.Headphones
    OutputType.Speaker -> Icons.Rounded.Speaker
    OutputType.Cast -> Icons.Rounded.Cast
}

/** Artwork that floats a little and flips over when the song changes. */
@Composable
private fun Cover(a: MediaActivity, modifier: Modifier) {
    val motion = LocalIslandMotion.current
    val t = rememberSeconds(a.playing)
    val float = if (LocalPlain.current) 0f else 1f
    val flip = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(a.art) }
    LaunchedEffect(a.title, a.art) {
        if (shown === a.art) return@LaunchedEffect
        flip.animateTo(90f, tween(motion.ms(150)))
        shown = a.art
        flip.snapTo(-90f)
        flip.animateTo(0f, spring(0.55f, motion.k(170f)))
    }
    val size by animateFloatAsState(if (a.playing) 1f else 0.90f, spring(0.6f, 260f), label = "cover")
    val accent = Color(a.accent)
    Box(modifier.size(58.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.width * (0.98f + 0.05f * sin(t.floatValue * 2.2f))
            softLight(listOf(accent.copy(alpha = (0.55f * size).coerceIn(0f, 1f)), Color.Transparent), center, r)
        }
        ArtImage(
            shown, 58.dp, 14.dp,
            Modifier.graphicsLayer {
                val s = t.floatValue
                cameraDistance = 9f * density
                rotationY = flip.value + float * 7f * sin(s * 0.9f)
                rotationX = float * 5f * cos(s * 0.7f)
                scaleX = size
                scaleY = size
            },
        )
    }
}

@Composable
private fun PlayPause(playing: Boolean, onClick: () -> Unit) {
    Box(contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = playing,
            transitionSpec = {
                (fadeIn(tween(160)) + scaleIn(initialScale = 0.5f, animationSpec = spring(0.5f, 560f))) togetherWith
                    (fadeOut(tween(110)) + scaleOut(targetScale = 0.5f))
            },
            label = "playpause",
        ) { p ->
            IslandIconButton(if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 44.dp, onClick = onClick)
        }
    }
}

@Composable
private fun MediaProgress(a: MediaActivity, positionMs: Long, modifier: Modifier, onSeek: (Long) -> Unit) {
    val durationMs = a.durationMs
    var drag by remember { mutableStateOf<Float?>(null) }
    val position = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    // The position arrives four times a second; gliding there keeps the head moving evenly.
    val glide by animateFloatAsState(position, tween(260, easing = androidx.compose.animation.core.LinearEasing), label = "position")
    val shown = drag?.let { (it * durationMs).toLong() } ?: positionMs
    val thickness by animateFloatAsState(if (drag != null) 7f else 4.2f, spring(0.55f, 500f), label = "bar")
    val amplitude by animateFloatAsState(if (a.playing && drag == null) 1f else 0f, spring(0.7f, 120f), label = "wave")
    val t = rememberSeconds(a.playing || drag != null)
    val halo = LocalHalo.current
    val accent = Color(a.accent)
    val path = remember { Path() }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(formatElapsed(shown), style = num(12.sp, FontWeight.Medium), color = Color.White.copy(alpha = 0.66f), maxLines = 1, softWrap = false, modifier = Modifier.widthIn(min = 42.dp))
        Canvas(
            Modifier
                .weight(1f)
                .height(24.dp)
                .pointerInput(a.canSeek, durationMs) {
                    if (!a.canSeek || durationMs <= 0) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = {
                            drag?.let { onSeek((it * durationMs).toLong()) }
                            drag = null
                        },
                        onDragCancel = { drag = null },
                    ) { change, _ ->
                        change.consume()
                        drag = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                }
        ) {
            val first = halo?.color(1)?.takeIf { halo.strength > 0.05f } ?: accent
            wavyTrack(drag ?: glide, amplitude, t.floatValue, listOf(first, accent, Color.White), thickness.dp.toPx(), path)
        }
        Text(
            if (durationMs > 0) "-" + formatElapsed(durationMs - shown) else "",
            style = num(12.sp, FontWeight.Medium), color = Color.White.copy(alpha = 0.66f), textAlign = TextAlign.End, maxLines = 1, softWrap = false, modifier = Modifier.widthIn(min = 46.dp),
        )
    }
}

@Composable
private fun TimerExpanded(a: TimerActivity) {
    val cb = LocalIslandCallbacks.current
    val now = rememberNow(100)
    val toggle = a.actions.firstOrNull { it.role == ActionRole.Pause || it.role == ActionRole.Resume }
    val lap = a.actions.firstOrNull { it.role == ActionRole.Lap }
    val stop = a.actions.firstOrNull { it.role == ActionRole.Stop }
    val t = rememberSeconds(a.running)
    Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(60.dp).rise(0), contentAlignment = Alignment.Center) {
            // The second runs around the button.
            Canvas(Modifier.fillMaxSize()) {
                t.floatValue
                val wall = System.currentTimeMillis()
                val s = if (!a.running) 0f else (abs(if (a.countDown) a.baseWallTime - wall else wall - a.baseWallTime) % 60_000L) / 60_000f
                glowRing(s, Orange, 2.6.dp.toPx())
            }
            if (toggle != null) {
                CircleAction(if (toggle.role == ActionRole.Pause) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, Orange.copy(alpha = 0.24f), Orange, size = 44.dp) {
                    toggle.run(); cb.onInteraction()
                }
            } else {
                Icon(Icons.Rounded.Alarm, null, tint = Orange, modifier = Modifier.size(24.dp))
            }
        }
        val second = stop ?: lap
        if (second != null) {
            Spacer(Modifier.width(8.dp))
            CircleAction(if (second.role == ActionRole.Lap) Icons.Rounded.Flag else Icons.Rounded.Close, IslandFill, Color.White, Modifier.rise(1), size = 44.dp) {
                second.run(); cb.onInteraction()
            }
        }
        BoxWithConstraints(Modifier.weight(1f).padding(start = 12.dp), Alignment.CenterEnd) {
            val room = maxWidth
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.rise(2)) {
                Text(a.label, color = Orange.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val time = a.display(now)
                // From one hour on the time gets longer than the room next to the buttons.
                RollingText(time, fittingStyle(time, num(40.sp, FontWeight.Medium, Fonts.Stretched), room), Orange, down = a.countDown)
            }
        }
    }
}

@Composable
private fun AlarmExpanded(a: AlarmActivity) {
    val cb = LocalIslandCallbacks.current
    Row(Modifier.fillMaxSize().padding(start = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(82.dp)) {
            Hero(Model.Alarm, Orange, Icons.Rounded.Alarm, HeroDock(fromLeft = 52f, below = 3f, unit = 47f, bigUnit = 92f), Modifier.fillMaxSize()) { t ->
            // Rings in bursts: the whole clock rattles while the hammer hits both bells.
            val p = t % 1.1f
            val ring = if (p < 0.72f) 1f else exp(-(p - 0.72f) * 14f)
            p0 = sin(t * 62f) * ring
            roll = 0.11f * sin(t * 47f) * ring
            x = 0.03f * sin(t * 71f) * ring
            y = 0.04f * abs(sin(t * 33f)) * ring
            yaw = -0.35f + 0.12f * sin(t * 1.3f)
            pitch = 0.12f
            glow = 0.35f + 0.35f * ring
            }
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f).rise(1)) {
            Text(a.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (a.subtitle.isNotBlank()) Text(a.subtitle, color = Color.White.copy(alpha = 0.66f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        a.actions.firstOrNull { it.role == ActionRole.Snooze || it.role == ActionRole.Add }?.let { s ->
            CircleAction(Icons.Rounded.Snooze, IslandFill, Color.White, Modifier.rise(2)) { s.run(); cb.onInteraction() }
            Spacer(Modifier.width(10.dp))
        }
        (a.actions.firstOrNull { it.role == ActionRole.Stop } ?: a.actions.lastOrNull())?.let { st ->
            CircleAction(Icons.Rounded.Close, Orange, Color.Black, Modifier.rise(3)) { st.run(); cb.onInteraction() }
        }
    }
}

@Composable
private fun LiveExpanded(a: LiveUpdateActivity) {
    val now = rememberNow()
    val t = rememberSeconds()
    val accent = Color(a.accent)
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.rise(0), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(42.dp)) { ripples(Offset(size.width / 2f, size.height / 2f), size.width * 0.46f, size.width * 0.78f, accent, t.floatValue, period = 2.8f, count = 2) }
                AppGlyph(a.largeIcon ?: a.appIcon, 42.dp)
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f).rise(1)) {
                Text(a.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.text.isNotBlank()) Text(a.text, color = Color.White.copy(alpha = 0.66f), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            a.trailingText(now)?.let {
                Spacer(Modifier.width(10.dp))
                RollingText(it, num(19.sp, FontWeight.Bold), accent, Modifier.rise(2), down = a.chronoCountDown)
            }
        }
        if (a.progress != null || a.indeterminate) {
            Spacer(Modifier.height(10.dp))
            GlowBar(a.progress ?: 0.35f, accent, Modifier.fillMaxWidth().height(18.dp).rise(3), indeterminate = a.progress == null)
        }
    }
}

/** Ring with an arrow that keeps travelling through it, in the direction of the file. */
@Composable
internal fun TransferRing(progress: Float?, incoming: Boolean, modifier: Modifier, stroke: Float = 3.4f) {
    val t = rememberSeconds()
    val f by animateFloatAsState(progress ?: 0f, spring(0.9f, 90f), label = "transfer")
    val color = Color(IslandColors.Sky)
    val path = remember { Path() }
    Canvas(modifier) {
        val s = t.floatValue
        if (progress != null) glowRing(f, color, stroke.dp.toPx()) else glowRing(0.18f + 0.10f * sin(s * 2f), color, stroke.dp.toPx())
        val c = Offset(size.width / 2f, size.height / 2f)
        val u = size.minDimension
        for (i in 0 until 2) {
            val p = (s * 0.8f + i * 0.5f) % 1f
            val dir = if (incoming) 1f else -1f
            val y = c.y + dir * (p - 0.5f) * u * 0.50f
            val k = sin(p * PI.toFloat())
            path.reset()
            path.moveTo(c.x - u * 0.13f, y - dir * u * 0.06f)
            path.lineTo(c.x, y + dir * u * 0.08f)
            path.lineTo(c.x + u * 0.13f, y - dir * u * 0.06f)
            drawPath(path, Color.White.copy(alpha = k * k), style = Stroke(u * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun TransferExpanded(a: TransferActivity) {
    val cb = LocalIslandCallbacks.current
    val cancel = a.actions.firstOrNull { it.role == ActionRole.Decline || it.role == ActionRole.Stop } ?: a.actions.firstOrNull()
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        TransferRing(a.progress, a.incoming, Modifier.size(66.dp).rise(0), stroke = 4.4f)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).rise(1)) {
            Text(if (a.incoming) stringResource(R.string.receiving) else stringResource(R.string.sending), color = Color(IslandColors.Sky), fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(a.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (a.text.isNotBlank()) Text(a.text, color = Color.White.copy(alpha = 0.66f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        a.progress?.let {
            Spacer(Modifier.width(8.dp))
            RollingText(stringResource(R.string.percent, (it * 100).toInt()), num(22.sp, FontWeight.Bold, Fonts.Stretched), Color.White, Modifier.rise(2), down = false)
        }
        if (cancel != null) {
            Spacer(Modifier.width(10.dp))
            CircleAction(Icons.Rounded.Close, IslandFill, Color.White, Modifier.rise(3), size = 38.dp) { cancel.run(); cb.onInteraction() }
        }
    }
}

@Composable
private fun HotspotExpanded(a: HotspotActivity) {
    val cb = LocalIslandCallbacks.current
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(0.6f, 90f)) }
    Row(Modifier.fillMaxSize().padding(start = 12.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Model3D(Model.Links, Color(a.accent), Icons.Rounded.WifiTethering, Modifier.size(74.dp), unit = 0.46f) { t ->
            yaw = (1f - enter.value) * -5f + 0.5f * sin(t * 0.9f)
            pitch = 0.2f + 0.15f * cos(t * 0.7f)
            size = enter.value.coerceAtLeast(0f)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).rise(1)) {
            Text(stringResource(R.string.hotspot), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.hotspot_sharing), color = Color.White.copy(alpha = 0.66f), fontSize = 14.sp, maxLines = 1)
        }
        a.open?.let { open -> CircleAction(Icons.Rounded.Settings, IslandFill, Color.White, Modifier.rise(2)) { open(); cb.onOpenedElsewhere() } }
    }
}

@Composable
private fun ScreenRecordingExpanded(a: ScreenRecordingActivity) {
    val cb = LocalIslandCallbacks.current
    val el = rememberElapsed(250)
    val t = rememberSeconds()
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(50.dp).rise(0)) {
            val s = t.floatValue
            val c = Offset(size.width / 2f, size.height / 2f)
            val beat = 0.5f + 0.5f * sin(s * 3.7f)
            ripples(c, size.width * 0.22f, size.width * 0.72f, Red, s, period = 1.7f, count = 2)
            glowRing((s * 0.5f) % 1f, Red, 2.4.dp.toPx(), track = 0.10f)
            val r = size.width * (0.20f + 0.03f * beat)
            softLight(listOf(Red.copy(alpha = 0.6f), Color.Transparent), c, r * 2.6f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFF9A8F), Red, Color(0xFFC4161B)), Offset(c.x - r * 0.35f, c.y - r * 0.4f), r * 1.7f), r, c)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).rise(1)) {
            Text(stringResource(R.string.screen_recording), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            RollingText(formatElapsed(el - a.startedAt), num(15.sp, FontWeight.Medium), Red, down = false)
        }
        a.stop?.let { stop -> CircleAction(Icons.Rounded.Close, IslandFill, Color.White, Modifier.rise(2)) { stop(); cb.onInteraction() } }
    }
}
