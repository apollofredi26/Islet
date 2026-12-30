package app.islet.overlay

import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import app.islet.R
import androidx.compose.ui.res.stringResource
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.islet.core.ActionRole
import app.islet.core.CallActivity
import app.islet.core.IslandAction
import app.islet.core.IslandLayout
import app.islet.core.formatElapsed
import app.islet.overlay.halo.CallShader
import app.islet.overlay.halo.LightStyle
import app.islet.overlay.model.Model
import app.islet.ui.theme.Fonts
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/** Seconds between two rings – the waves around the island and the display follow the same beat. */
private const val RING_SECONDS = 1.55f

/** A picture for callers without one: their initials on their own colour. */
@Composable
internal fun rememberFace(picture: ImageBitmap?, name: String): ImageBitmap = remember(picture, name) {
    picture ?: run {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val hue = abs(name.hashCode() % 360).toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.48f, 0.98f)), android.graphics.Color.HSVToColor(floatArrayOf((hue + 48f) % 360f, 0.74f, 0.72f)), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        p.color = android.graphics.Color.WHITE
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create(Typeface.DEFAULT, 600, false)
        val letters = name.split(" ").filter { it.isNotBlank() && it.first().isLetter() }.let { w -> if (w.size > 1) listOf(w.first(), w.last()) else w }.joinToString("") { it.first().uppercase() }
        if (letters.isEmpty()) {
            c.drawCircle(size * 0.5f, size * 0.40f, size * 0.16f, p)
            c.drawOval(size * 0.21f, size * 0.62f, size * 0.79f, size * 1.18f, p)
        } else {
            p.textSize = size * if (letters.length > 1) 0.40f else 0.50f
            c.drawText(letters, size / 2f, size / 2f - (p.ascent() + p.descent()) / 2f, p)
        }
        bmp.asImageBitmap()
    }
}

private fun colors(a: CallActivity): FloatArray {
    val green = LightStyle.palette(a.accent)
    if (a.palette.isEmpty()) return green
    // The colours of the picture, tied together by the green of a call.
    val own = LightStyle.palette(a.palette)
    return own.copyOfRange(0, 3) + green.copyOfRange(0, 3) + own.copyOfRange(6, 9) + green.copyOfRange(3, 6)
}

@Composable
internal fun CallExpanded(a: CallActivity) {
    if (LocalPlain.current) CalmCall(a) else if (a.incoming) IncomingCall(a) else RunningCall(a)
}

/** Only what is needed: the picture, who it is, and the buttons. No higher than a timer. */
@Composable
private fun CalmCall(a: CallActivity) {
    val cb = LocalIslandCallbacks.current
    val now = rememberNow()
    fun action(vararg roles: ActionRole) = a.actions.firstOrNull { it.role in roles }
    val end = action(ActionRole.Decline, ActionRole.HangUp)
    Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(rememberFace(a.avatar, a.caller), null, contentScale = ContentScale.Crop, modifier = Modifier.size(50.dp).clip(CircleShape).rise(0))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).rise(1)) {
            Text(a.caller, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val time = a.startedAt?.takeIf { !a.incoming }?.let { formatElapsed(now - it) }
            if (time != null) RollingText(time, num(15.sp, FontWeight.SemiBold), Green, down = false)
            else Text(a.subtitle, color = Color.White.copy(alpha = 0.66f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        Row(Modifier.rise(2), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            if (!a.incoming) for ((it, icon) in listOf(action(ActionRole.Mute) to Icons.Rounded.MicOff, action(ActionRole.Speaker) to Icons.AutoMirrored.Rounded.VolumeUp))
                if (it != null) CircleAction(icon, IslandFill, Color.White, size = 42.dp, label = it.label) { it.run(); cb.onInteraction() }
            if (end != null) CircleAction(Icons.Rounded.CallEnd, Red, Color.White, size = if (a.incoming) 48.dp else 42.dp, label = end.label) { end.run(); cb.onInteraction() }
            if (a.incoming) action(ActionRole.Answer)?.let { CircleAction(Icons.Rounded.Call, Green, Color.White, size = 48.dp, label = it.label) { it.run(); cb.onInteraction() } }
        }
    }
}

/** Light of a call. Lies under the picture of the caller, which is drawn in front of the island's black. */
@Composable
internal fun CallBackdrop(a: CallActivity, modifier: Modifier) {
    val t = rememberSeconds()
    val scene = remember { ShaderScene.create(CallShader.SOURCE) }
    val palette = remember(a.palette, a.accent) { colors(a) }
    // From ringing to talking the picture moves to the left, and the light goes with it.
    val talk by animateFloatAsState(if (a.incoming) 0f else 1f, spring(0.85f, 130f), label = "talk")
    Canvas(modifier) {
        scene?.draw(this) {
            set("uTime", t.floatValue)
            set("uCenter", mix(size.width / density / 2f, 70f, talk), mix(IslandLayout.CALL_FACE_Y, 78f, talk))
            set("uR", mix(FACE_RADIUS, 30f, talk))
            set("uRing", 1f - talk)
            set("uTalk", talk)
            set("uBeat", t.floatValue % RING_SECONDS)
            set("uShow", 1f)
            set("uQuietTop", mix(IslandLayout.CALL_FACE_Y + FACE_RADIUS + 12f, 400f, talk))
            set("uC", *palette)
        }
    }
}

/** Incoming: the picture floats in liquid light, decline and answer beside it, the name in large letters below. */
@Composable
private fun IncomingCall(a: CallActivity) {
    val cb = LocalIslandCallbacks.current
    val t = rememberSeconds()
    val face = rememberFace(a.avatar, a.caller)
    val decline = a.actions.firstOrNull { it.role == ActionRole.Decline || it.role == ActionRole.HangUp }
    val answer = a.actions.firstOrNull { it.role == ActionRole.Answer }
    val centerY = IslandLayout.CALL_FACE_Y
    Box(Modifier.fillMaxSize()) {
        Hero(
            Model.Tile, Color(a.accent), Icons.Rounded.Person,
            HeroDock(fromLeft = null, below = centerY - IslandLayout.CALL_HEIGHT / 2f, unit = FACE_RADIUS / 0.835f, bigUnit = 100f),
            Modifier.align(Alignment.TopCenter).offset(y = (centerY - 60f).dp).size(120.dp), face = face,
        ) { time ->
            // Trembles with every ring, like a bell that was hit.
            val beat = time % RING_SECONDS
            val hit = exp(-beat * 3.2f)
            yaw = 0.30f * sin(time * 1.1f) + 0.16f * sin(beat * 30f) * hit
            pitch = 0.10f * sin(time * 0.8f)
            roll = 0.09f * sin(beat * 34f) * hit
            size = 1f + 0.085f * exp(-beat * 5f) * (beat * 16f).coerceAtMost(1f)
            p0 = 1f
            glow = 0.35f + 0.45f * hit
        }
        // The island is open long before the picture lands, and nobody should have to wait for the buttons.
        CompositionLocalProvider(LocalEntranceDelay provides LocalEntranceDelay.current.coerceAtMost(BUTTONS_AFTER)) {
            if (decline != null) GlassButton(Icons.Rounded.CallEnd, stringResource(R.string.decline), Red, 66.dp, Modifier.align(Alignment.TopStart).offset(x = 26.dp, y = (centerY - 33f).dp).rise(2)) { decline.run(); cb.onInteraction() }
            if (answer != null) GlassButton(
                Icons.Rounded.Call, stringResource(R.string.answer), Green, 66.dp,
                Modifier.align(Alignment.TopEnd).offset(x = (-26).dp, y = (centerY - 33f).dp).rise(3), pulse = { t.floatValue % RING_SECONDS },
            ) { answer.run(); cb.onInteraction() }
        }
        Column(Modifier.align(Alignment.TopCenter).padding(top = (centerY + FACE_RADIUS + 15f).dp).fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                a.caller, color = Color.White, fontSize = if (a.caller.length > 18) 21.sp else 26.sp, fontWeight = FontWeight.Bold, fontFamily = Fonts.Stretched, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                style = Label.copy(shadow = Shadow(Color.Black.copy(alpha = 0.7f), blurRadius = 18f)), modifier = Modifier.rise(4),
            )
            Text(a.subtitle, color = Color.White.copy(alpha = 0.78f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp).rise(5))
        }
    }
}

private const val FACE_RADIUS = 41f
private const val BUTTONS_AFTER = 220

/** Running: the light moves like a voice, the time counts in large digits. */
@Composable
private fun RunningCall(a: CallActivity) {
    val cb = LocalIslandCallbacks.current
    val now = rememberNow()
    val face = rememberFace(a.avatar, a.caller)
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.55f, 160f)) }
    val mute = a.actions.firstOrNull { it.role == ActionRole.Mute }
    val speaker = a.actions.firstOrNull { it.role == ActionRole.Speaker }
    val end = a.actions.firstOrNull { it.role == ActionRole.HangUp || it.role == ActionRole.Decline }
    Box(Modifier.fillMaxSize()) {
        Hero(
            Model.Tile, Color(a.accent), Icons.Rounded.Person,
            HeroDock(fromLeft = 70f, below = 78f - IslandLayout.CALL_RUNNING_HEIGHT / 2f, unit = 30f / 0.835f, bigUnit = 36f),
            Modifier.offset(x = 30.dp, y = 38.dp).size(80.dp), HeroEntrance.InPlace, face,
        ) { time ->
            yaw = 0.26f * sin(time * 0.9f)
            pitch = 0.08f * sin(time * 0.7f)
            size = pop.value.coerceAtLeast(0f)
            p0 = 1f
            glow = 0.35f
        }
        Column(Modifier.padding(start = 136.dp, end = 20.dp, top = 47.dp)) {
            Text(a.caller, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.rise(1))
            val time = a.startedAt?.let { formatElapsed(now - it) }
            Box(Modifier.rise(2)) {
                if (time != null) RollingText(time, num(31.sp, FontWeight.Bold, Fonts.Stretched), Green, down = false)
                else Text(a.subtitle, color = Green, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            for ((action, icon) in listOf(mute to Icons.Rounded.MicOff, speaker to Icons.AutoMirrored.Rounded.VolumeUp)) {
                if (action != null) PillButton(icon, action, Color.White.copy(alpha = 0.17f), Modifier.weight(1f).rise(3)) { cb.onInteraction() }
            }
            if (end != null) PillButton(Icons.Rounded.CallEnd, end, Red, Modifier.weight(1.25f).rise(4)) { cb.onInteraction() }
        }
    }
}

@Composable
private fun PillButton(icon: ImageVector, action: IslandAction, color: Color, modifier: Modifier, then: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, spring(0.5f, 700f), label = "pill")
    Box(
        modifier.height(46.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
            .background(Brush.verticalGradient(listOf(lerp(color, Color.White, 0.20f).copy(alpha = color.alpha), color)))
            .clickable(touch, indication = null) { action.run(); then() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, action.label, tint = Color.White, modifier = Modifier.size(24.dp)) }
}

/** Large round button like a drop of coloured glass that glows from inside. [pulse] = seconds since the last ring. */
@Composable
private fun GlassButton(icon: ImageVector, label: String, color: Color, size: Dp, modifier: Modifier, pulse: (() -> Float)? = null, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.86f else 1f, spring(0.45f, 620f), label = "glass")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { scaleX = press; scaleY = press }.clickable(touch, indication = null, onClick = onClick)) {
                val c = center
                val r = this.size.width / 2f
                val beat = pulse?.invoke()
                val hit = beat?.let { exp(-it * 3.4f) } ?: 0f
                if (beat != null) ripples(c, r * 0.98f, r * 1.75f, color, beat, period = RING_SECONDS, count = 2)
                softLight(listOf(color.copy(alpha = 0.55f + 0.3f * hit), Color.Transparent), c, r * (1.42f + 0.16f * hit))
                drawCircle(Brush.radialGradient(listOf(lerp(color, Color.White, 0.26f), color, lerp(color, Color.Black, 0.30f)), Offset(c.x - r * 0.20f, c.y - r * 0.60f), r * 1.95f), r, c)
                // A thin rim of light, strongest where it comes from.
                drawCircle(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.22f)), c.y - r, c.y + r), r - 0.8.dp.toPx(), c, style = Stroke(1.4.dp.toPx()))
            }
            Icon(
                icon, label, tint = Color.White,
                modifier = Modifier.size(size * 0.48f).graphicsLayer {
                    val beat = pulse?.invoke()
                    val shake = beat?.let { exp(-it * 3.2f) } ?: 0f
                    rotationZ = if (beat != null) 17f * sin(beat * 34f) * shake else 0f
                    val s = press * (1f + 0.12f * shake)
                    scaleX = s
                    scaleY = s
                },
            )
        }
        Text(label, color = Color.White.copy(alpha = 0.86f), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.padding(top = 5.dp))
    }
}
