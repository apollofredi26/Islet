package app.islet.overlay.halo

import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.delay
import kotlin.math.exp

/** Two heads of light leave the island, run down both sides of the display and meet at the bottom. */
object EdgeShader {
    const val SOURCE = """
uniform float2 uSize;    // px
uniform float  uDp;
uniform float  uCorner;  // dp, rounding of the display
uniform float  uAge;     // s
uniform float  uLevel;
uniform float3 uCalm[4];
uniform float3 uLoud[4];

float hash(float2 p) {
    float3 q = fract(float3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + float2(1, 0)), f.x), mix(hash(i + float2(0, 1)), hash(i + float2(1, 1)), f.x), f.y);
}
// Distance to the edge of the display (inwards) and the way there from the island, 0..1.
float2 along(float2 p, float2 z) {
    float2 c = p - 0.5 * z;
    float2 q = abs(c) - 0.5 * z + uCorner;
    float d = uCorner - min(max(q.x, q.y), 0.0) - length(max(q, 0.0));
    float w = 0.5 * z.x;
    float x = abs(c.x);
    float side = w - x;
    float below = z.y - p.y;
    // The second terms make neighbouring sides agree on the diagonal of a corner, so no seam shows.
    float s = p.y < min(side, below) ? x + p.y : (below < side ? 2.0 * w + z.y - x - below : w + p.y + side * (2.0 * p.y / z.y - 1.0));
    return float2(d, s / (2.0 * w + z.y));
}
float3 four(float t) {
    t = fract(t) * 4.0;
    float f = smoothstep(0.1, 0.9, fract(t));
    float grow = smoothstep(0.75, 1.35, uAge);
    float3 a = mix(uLoud[0], uCalm[0], grow);
    float3 b = mix(uLoud[1], uCalm[1], grow);
    float3 c = mix(uLoud[2], uCalm[2], grow);
    float3 e = mix(uLoud[3], uCalm[3], grow);
    if (t < 1.0) return mix(a, b, f);
    if (t < 2.0) return mix(b, c, f);
    if (t < 3.0) return mix(c, e, f);
    return mix(e, a, f);
}
float strength(float s) {
    float run = clamp(uAge / 0.92, 0.0, 1.0);
    float head = (run * run * (3.0 - 2.0 * run)) * 1.06 - 0.03;
    float behind = head - s;
    float trail = behind > 0.0 ? exp(-behind * 2.3) : exp(-behind * behind * 2600.0);
    float fade = exp(-max(uAge - 0.80, 0.0) * 3.0);
    float meet = exp(-(1.0 - s) * (1.0 - s) * 70.0) * exp(-(uAge - 0.95) * (uAge - 0.95) * 42.0);
    return trail * fade * min(uAge * 9.0, 1.0) + 1.5 * meet;
}
half4 main(float2 coord) {
    float2 p = coord / uDp;
    float2 z = uSize / uDp;
    float2 e = along(p, z);
    if (e.x > 92.0) return half4(0.0);
    float d = max(e.x, 0.0);
    float amp = strength(e.y);
    float n = noise(float2(e.y * 17.0 - uAge * 2.6, d * 0.022 + uAge * 0.7));
    float reach = 0.55 + 1.05 * n;
    float3 color = four(e.y * 0.9 - uAge * 0.34 + 0.10 * n);
    float3 pale = mix(color, float3(1.0), 0.62);
    float3 light = color * (exp(-d / (10.0 * reach)) * 1.05 + exp(-d / (30.0 * reach)) * 0.42) * amp;
    light += pale * exp(-d / 1.7) * 1.25 * amp;

    float cell = 3.9;
    float2 g = float2(p.x + p.y, p.y - p.x) * 0.70711 / cell;
    float2 id = floor(g);
    float2 f = g - id - 0.5;
    float2 cg = (id + 0.5) * cell;
    float2 ce = along(float2(cg.x - cg.y, cg.x + cg.y) * 0.70711, z);
    float level = clamp(strength(ce.y) * exp(-max(ce.x, 0.0) / (24.0 * reach)) * 0.95, 0.0, 1.0) * smoothstep(2.0, 6.0, ce.x);
    level *= 0.65 + 0.35 * sin(uAge * 9.0 + hash(id) * 6.28);
    float rad = 0.31 * sqrt(level);
    float aa = 0.8 / (cell * uDp);
    light += mix(color, float3(1.0), 0.70) * smoothstep(rad + aa, rad - aa, length(f)) * smoothstep(0.03, 0.10, rad) * (0.25 + 0.75 * level);

    light *= smoothstep(92.0, 50.0, d) * uLevel;
    float3 rgb = 1.0 - exp(-1.45 * light);
    float m = max(rgb.r, max(rgb.g, rgb.b));
    rgb += (hash(coord + fract(uAge) * 61.0) - 0.5) / 200.0 * step(0.004, m);
    return half4(half3(clamp(rgb, 0.0, m)), half(m));
}
"""
}

@RequiresApi(33)
private class EdgeProgram {
    val shader = RuntimeShader(EdgeShader.SOURCE)
    val brush = ShaderBrush(shader)
}

/** Plays [style] once around the display – again and again if it repeats, e.g. while the phone rings. */
@Composable
fun EdgeLight(style: LightStyle?, cornerDp: Float, modifier: Modifier = Modifier, delayMs: Long = 0L, speed: Float = 1f) {
    if (Build.VERSION.SDK_INT < 33) return
    val program = remember { runCatching { EdgeProgram() }.onFailure { Log.e("Islet", "Edge shader", it) }.getOrNull() } ?: return
    var playing by remember { mutableStateOf<LightStyle?>(null) }
    val age = remember { mutableFloatStateOf(0f) }
    val level = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(style?.key) {
        if (style == null) {
            // Stopped in the middle of a run: let it die away.
            var last = withFrameNanos { it }
            while (level.floatValue > 0.01f) withFrameNanos { now ->
                val dt = (now - last) / 1_000_000_000f
                last = now
                age.floatValue += dt * speed
                level.floatValue *= exp(-dt * 9f)
            }
            playing = null
            return@LaunchedEffect
        }
        delay(delayMs)
        do {
            playing = style
            age.floatValue = 0f
            level.floatValue = style.edge
            val start = withFrameNanos { it }
            while (age.floatValue < RUN_SECONDS) withFrameNanos { age.floatValue = (it - start) / 1_000_000_000f * speed }
            playing = null
            if (style.repeat > RUN_SECONDS) delay(((style.repeat - RUN_SECONDS) * 1000f / speed).toLong())
        } while (style.repeat > 0f)
        level.floatValue = 0f
    }
    val now = playing ?: return
    Canvas(modifier) { draw(program, now, age.floatValue, level.floatValue, cornerDp) }
}

private const val RUN_SECONDS = 2.1f

@RequiresApi(33)
private fun DrawScope.draw(program: EdgeProgram, style: LightStyle, age: Float, level: Float, cornerDp: Float) {
    val s = program.shader
    s.setFloatUniform("uSize", size.width, size.height)
    s.setFloatUniform("uDp", density)
    s.setFloatUniform("uCorner", cornerDp)
    s.setFloatUniform("uAge", age)
    s.setFloatUniform("uLevel", level)
    s.setFloatUniform("uCalm", style.calm)
    s.setFloatUniform("uLoud", style.loud)
    drawRect(program.brush)
}
