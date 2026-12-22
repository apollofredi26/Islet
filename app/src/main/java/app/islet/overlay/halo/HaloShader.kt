package app.islet.overlay.halo

/**
 * The light around and inside the island. Plain AGSL, no Android types, so the very same
 * source can be rendered off-device.
 *
 * Built from the vocabulary of Google's current Gemini look: a luminous blue-violet gradient, a fine
 * halftone of dots that swells in waves, a few small sparks – and the four Google colours, which only
 * flare up at the moment of ignition. Every other activity uses the same light in its own colours and
 * proportions, see [LightStyle].
 */
object HaloShader {
    private const val COMMON = """
const float PI = 3.14159265;

float hash(float2 p) {
    float3 q = fract(float3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    return mix(mix(hash(i), hash(i + float2(1, 0)), f.x), mix(hash(i + float2(0, 1)), hash(i + float2(1, 1)), f.x), f.y);
}
float fbm(float2 p) {
    float a = 0.60 * noise(p);
    p = float2(0.8 * p.x - 0.6 * p.y, 0.6 * p.x + 0.8 * p.y) * 2.03 + 17.1;
    return a + 0.40 * noise(p);
}
// Four-pointed spark with softly rounded tips: a square with a quarter circle taken out of every
// corner. < 0 inside.
float spark(float2 p, float size) {
    p = abs(p) / size * 1.06;
    float body = 1.0 - length(p - 1.0);
    float tip = min(length(p - float2(1.0, 0.0)), length(p - float2(0.0, 1.0)));
    float s = max(p.x, p.y) > 1.0 ? tip : min(body, tip);
    return (s - 0.06) * size / 1.06;
}
"""

    const val GLOW = """
uniform float2 uCenter;   // px
uniform float2 uHalf;     // dp, half size of the island
uniform float  uRadius;   // dp
uniform float  uDp;       // px per dp
uniform float  uFlow;     // slow phase of all inner motion
uniform float  uAge;      // s since ignition
uniform float  uEnergy;   // 0 = dark, 1 = steady
uniform float  uCharge;   // 0..1 while the finger builds it up
uniform float  uSpectrum; // 1 = four colours, 0 = blue-violet
uniform float  uFold;     // 0..1 light is drawn back into the island
uniform float  uSwirl;    // rotation of the colours around the island
uniform float  uOpen;     // 0 = the first wave uncovers the light, 1 = it already stands
uniform float  uBurst;    // strength of the wave
uniform float  uDots;
uniform float  uSparks;
uniform float  uReach;
uniform float3 uCalm[4];
uniform float3 uLoud[4];
""" + COMMON + """
float shape(float2 p) {
    float2 q = abs(p) - uHalf + uRadius;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - uRadius;
}
float near(float2 p, float turn) {
    float a = uSwirl + turn;
    float2 c = float2(cos(a) * (uHalf.x + 6.0), sin(a) * (uHalf.y + 26.0) + 8.0);
    float2 v = p - c;
    return exp(-dot(v, v) / 5200.0) + 0.0004;
}
// Four soft lights circle the island and mix like wet paint.
float3 paint(float2 p, float loudness) {
    float4 w = float4(near(p, 0.0) * 1.25, near(p, 0.5 * PI), near(p, PI) * 0.85, near(p, 1.5 * PI) * 0.60);
    w /= w.x + w.y + w.z + w.w;
    float3 calm = uCalm[0] * w.x + uCalm[1] * w.y + uCalm[2] * w.z + uCalm[3] * w.w;
    float3 loud = uLoud[0] * w.x + uLoud[1] * w.y + uLoud[2] * w.z + uLoud[3] * w.w;
    float3 c = mix(calm, loud, loudness);
    float grey = dot(c, float3(0.30, 0.55, 0.15));
    return max(mix(float3(grey), c, 1.0 + 1.6 * loudness * (1.0 - loudness) + 0.30 * loudness), 0.0);
}

half4 main(float2 coord) {
    float2 p = (coord - uCenter) / uDp;
    float d = shape(p);
    if (d > 180.0 || d < -3.0) return half4(0.0);
    float o = max(d, 0.0);
    float2 dir = normalize(p / (uHalf + 26.0) + 0.0001);

    // Slow drapery: colours bend and the reach of the light keeps shifting.
    float2 drift = float2(uFlow * 0.17, -uFlow * 0.13);
    float n = fbm(p * 0.017 + drift);
    float m = fbm(p * 0.026 - drift.yx + 40.0);
    float folds = fbm(dir * 1.35 + float2(-uFlow * 0.24, o * 0.010 + uFlow * 0.15) + 9.0);
    float fade = 1.0 - uFold;
    float reach = (0.10 + 0.62 * uEnergy) * (1.0 - 0.80 * uFold) * (0.52 + 1.05 * folds);
    reach *= uReach * (1.0 + 0.35 * smoothstep(-0.2, 1.0, dir.y));
    float2 bent = p + 58.0 * (float2(n, m) - 0.5);
    // The calm blue follows the ignition from the inside out.
    float calmFront = (1.0 - uSpectrum) * 260.0 - 40.0;
    float loudness = smoothstep(calmFront - 40.0, calmFront + 40.0, d + 22.0 * (m - 0.5)) * step(0.002, uSpectrum);
    float3 color = paint(bent, loudness);
    float3 pale = mix(color, float3(0.86, 0.90, 1.0), 0.55);

    // A highlight wanders along the rim so that it never looks like a plain outline.
    float lit = 0.30 + 0.70 * smoothstep(0.35, 0.80, fbm(dir * 1.1 + uFlow * float2(0.42, -0.31)));

    // Body of light: hot rim, saturated body, wide veil.
    float3 light = color * exp(-pow(o / (66.0 * reach + 2.0), 1.3)) * 0.68;
    light += color * exp(-o / (17.0 * reach + 1.0)) * 1.00;
    light += pale * exp(-o / (3.2 * reach + 0.8)) * 0.55 * lit;
    light += float3(0.93, 0.95, 1.0) * exp(-o / 0.75) * 1.10 * lit;

    // Ignition: a front of light with a sharp lip and a long tail runs outwards.
    float front = (55.0 + 120.0 * min(uReach, 1.0)) * (1.0 - exp(-2.5 * uAge)) - 4.0;
    light *= uEnergy * max(uOpen, max(smoothstep(front + 14.0, front - 26.0, d - 6.0), smoothstep(1.2, 2.0, uAge)));
    float ripple = d - front - 16.0 * (n - 0.5) * min(uAge * 3.0, 1.0);
    float lip = ripple > 0.0 ? exp(-ripple * ripple / 14.0) : exp(ripple / (7.0 + 0.16 * front));
    float burst = exp(-3.1 * uAge) * min(uAge * 16.0, 1.0) * uBurst;
    light += color * lip * burst * 1.25;
    light += pale * exp(-ripple * ripple / 5.0) * burst * 0.50;
    float run = 1.0 - 2.0 * (1.0 - exp(-3.6 * uAge));
    float2 pull = float2(abs(dir.x), dir.y);
    float comet = exp(-abs(pull.y + run) * 7.0) * exp(-o / 3.5) * exp(-2.6 * uAge) * min(uAge * 16.0, 1.0) * uBurst;
    light += float3(1.0) * comet * 1.6;

    float3 veil = 1.0 - exp(-1.45 * light);

    // Halftone: a fine, even grid. Only the size of the dots changes, in waves leaving the island.
    float cell = 3.7;
    float2 g = float2(p.x + p.y, p.y - p.x) * 0.70711 / cell;
    float2 id = floor(g);
    float2 f = g - id - 0.5;
    float2 cg = (id + 0.5) * cell;
    float2 cp = float2(cg.x - cg.y, cg.x + cg.y) * 0.70711;
    float cd = shape(cp);
    float co = max(cd, 0.0);
    float cn = fbm(cp * 0.024 + drift * 1.8 + 80.0);
    float h = hash(id);
    float wave = 0.5 + 0.5 * cos(2.0 * PI * (co / 46.0 - uFlow * 0.55 + 1.6 * cn));
    float level = (0.10 + wave * wave * smoothstep(0.26, 0.62, cn)) * exp(-co / (30.0 * reach + 8.0)) * 1.05 * min(uEnergy, 1.0) * fade * uDots;
    float cr = cd - front - 16.0 * (n - 0.5) * min(uAge * 3.0, 1.0);
    level += (cr > 0.0 ? exp(-cr * cr / 90.0) : exp(cr / (9.0 + 0.14 * front))) * exp(-1.7 * uAge) * min(uAge * 16.0, 1.0) * 0.85 * uBurst * uDots;
    level += uCharge * exp(-co / (4.0 + 9.0 * uCharge)) * 0.75;
    level *= 0.62 + 0.38 * sin(uFlow * 4.0 + h * 6.2832);
    level *= smoothstep(1.5, 5.0, cd) * smoothstep(150.0, 60.0, cd);
    level = clamp(level, 0.0, 1.0);
    float rad = 0.31 * sqrt(level);
    float aa = 0.8 / (cell * uDp);
    float dots = smoothstep(rad + aa, rad - aa, length(f)) * smoothstep(0.03, 0.10, rad);
    light += mix(color, float3(1.0), 0.70) * dots * (0.25 + 0.75 * level);

    // Sparks: few, small, each with its own short life.
    float2 sg = p / 31.0;
    float2 sid = floor(sg);
    float sh = hash(sid + 7.0);
    float life = uFlow * 0.50 + sh * 9.0;
    float turn = floor(life);
    float glow = pow(sin(PI * fract(life)), 3.0);
    float pick = step(0.72, hash(sid + turn * 3.7));
    float2 off = float2(hash(sid + turn), hash(sid - turn)) * 0.56 + 0.22;
    float sd = shape((sid + off) * 31.0);
    float2 sp = (sg - sid - off) * 31.0;
    float size = (2.6 + 3.4 * sh) * (0.35 + 0.65 * glow);
    float body = smoothstep(0.35, -0.35, spark(sp, size));
    float aura = exp(-dot(sp, sp) / (size * size * 0.9)) * 0.35;
    float there = glow * pick * smoothstep(5.0, 11.0, sd) * exp(-max(sd, 0.0) / 34.0) * min(uEnergy, 1.2) * fade * uSparks * max(uOpen, max(smoothstep(0.0, 20.0, front - d), smoothstep(1.2, 2.0, uAge)));
    light += (mix(pale, float3(1.0), 0.7) * body * 1.7 + color * aura * 1.6) * there;

    // While the finger builds it up, light seeps out of the edge.
    float seep = uCharge * uCharge;
    light += pale * uCharge * (1.1 * exp(-o / 0.8) + 0.55 * exp(-o / (1.0 + 4.0 * seep))) * lit;
    light += color * seep * 0.75 * exp(-o / (3.0 + 15.0 * seep * folds));

    light *= smoothstep(180.0, 95.0, d);
    float3 rgb = 1.0 - exp(-1.45 * light);
    float peak = max(rgb.r, max(rgb.g, rgb.b));
    // Slightly more opaque than additive light, so the colours stay rich on bright backgrounds.
    float dense = max(veil.r, max(veil.g, veil.b)) * smoothstep(180.0, 95.0, d);
    float a = peak + 0.30 * dense * (1.0 - peak) * smoothstep(0.10, 0.55, dense);
    rgb += (hash(coord + fract(uFlow) * 61.0) - 0.5) / 200.0 * step(0.004, peak);
    return half4(half3(clamp(rgb, 0.0, a)), half(a));
}
"""

    /**
     * Mist of colour inside a large panel. It rises from the lower edge and stays black at the top, where
     * the camera sits.
     */
    const val FLOW = """
uniform float2 uSize;     // px
uniform float  uDp;
uniform float  uFlow;
uniform float  uLevel;
uniform float  uTop;      // dp that stay black
uniform float3 uCalm[4];
""" + COMMON + """
half4 main(float2 coord) {
    float2 p = coord / uDp;
    float2 z = uSize / uDp;
    float2 q = p / 150.0;
    float t = uFlow * 0.13;
    float2 w = float2(fbm(q * 1.5 + float2(t, -t * 0.7)), fbm(q * 1.5 + float2(-t * 0.8, t) + 31.0));
    float2 r = q + 0.85 * (w - 0.5);
    float a = fbm(r * 1.9 + float2(0.0, t * 1.6) + 7.0);
    float b = fbm(r * 2.3 - float2(t * 1.2, 0.0) + 53.0);
    // Silk: thin bright folds where the field turns.
    float fold = pow(1.0 - abs(2.0 * a - 1.0), 5.0);
    float3 c = mix(uCalm[0], uCalm[1], smoothstep(0.25, 0.75, a));
    c = mix(c, uCalm[2], smoothstep(0.45, 0.85, b));
    c = mix(c, uCalm[3], smoothstep(0.55, 0.15, b) * 0.7);
    float x = p.x / z.x - 0.5;
    float rise = smoothstep(uTop, z.y + 26.0, p.y + 26.0 * (w.x - 0.5) + 60.0 * x * x);
    float3 rgb = c * rise * rise * (0.40 + 0.38 * a) + mix(c, float3(1.0), 0.35) * fold * rise * 0.10;
    rgb *= uLevel;
    rgb += (hash(coord + fract(uFlow) * 61.0) - 0.5) / 200.0 * step(0.004, rgb.r + rgb.g + rgb.b);
    return half4(half3(clamp(rgb, 0.0, 1.0)), 1.0);
}
"""

    /** What the island itself shows: the spark on the left, a voice on the right. */
    const val CONTENT = """
uniform float2 uSize;     // px
uniform float  uDp;
uniform float  uFlow;
uniform float  uAge;
uniform float  uListen;   // 1 = bars move with a voice, 0 = dots pass a pulse along
uniform float  uSpectrum;
""" + COMMON + """
float3 hue(float2 q) {
    float3 blue = float3(0.27, 0.53, 1.0);
    float3 red = float3(1.0, 0.33, 0.40);
    float3 yellow = float3(1.0, 0.78, 0.25);
    float3 green = float3(0.25, 0.80, 0.50);
    float4 w = float4(exp(3.4 * q.x), exp(-3.4 * q.y), exp(-3.4 * q.x), exp(3.4 * q.y));
    w /= w.x + w.y + w.z + w.w;
    return blue * w.x + red * w.y + yellow * w.z + green * w.w;
}
float bar(float2 p, float half_, float r) {
    p.y -= clamp(p.y, -half_, half_);
    return length(p) - r;
}
half4 main(float2 coord) {
    float2 p = coord / uDp;
    float2 z = uSize / uDp;
    float3 rgb = float3(0.0);
    float aa = 0.7 / uDp;

    // Spark: springs open with a half turn, then breathes.
    float t = max(uAge - 0.10, 0.0);
    float open = 1.0 - exp(-8.5 * t) * cos(11.0 * t);
    float spin = PI * exp(-5.0 * t);
    float beat = 1.0 + 0.05 * sin(uFlow * 3.0) + 0.05 * uListen * sin(uFlow * 7.3);
    float size = z.y * 0.315 * open * beat;
    float2 q = p - float2(z.y * 0.56, z.y * 0.5);
    float cs = cos(spin);
    float sn = sin(spin);
    q = float2(cs * q.x - sn * q.y, sn * q.x + cs * q.y);
    if (size > 0.3) {
        float2 u = clamp(q / size, -1.6, 1.6);
        float sway = uFlow * 0.8;
        float2 v = float2(cos(sway) * u.x - sin(sway) * u.y, sin(sway) * u.x + cos(sway) * u.y);
        float3 calm = mix(float3(0.24, 0.50, 1.0), float3(0.66, 0.52, 1.0), 0.5 + 0.5 * clamp(v.x + v.y * 0.6, -1.0, 1.0));
        float3 c = mix(calm, hue(u * 1.25), 0.35 + 0.65 * uSpectrum);
        c = mix(c, float3(1.0), 0.55 * exp(-5.0 * dot(u, u)));
        float s = spark(q, size);
        rgb += c * smoothstep(aa, -aa, s);
        rgb += c * 0.30 * exp(-max(s, 0.0) / (1.6 + 1.2 * uListen));
    }

    // Voice: four round bars. Listening they dance, otherwise a pulse runs through them.
    float pitch = z.y * 0.135;
    float x0 = z.x - z.y * 0.56 - 1.5 * pitch;
    for (int i = 0; i < 4; i++) {
        float k = float(i);
        float show = clamp(1.0 - exp(-9.0 * max(uAge - 0.16 - 0.05 * k, 0.0)), 0.0, 1.0);
        float voice = 0.5 + 0.5 * sin(uFlow * (6.1 + 1.7 * k) + k * 2.1);
        voice = 0.25 + 0.75 * voice * (0.55 + 0.45 * sin(uFlow * 2.3 + k * 0.9));
        float pulse = pow(0.5 + 0.5 * cos(uFlow * 4.2 - k * 0.85), 4.0);
        float len = mix(pulse * 0.045, voice * 0.185, uListen) * z.y;
        float r = z.y * 0.042 * show * mix(0.80 + 0.45 * pulse, 1.0, uListen);
        float s = bar(p - float2(x0 + k * pitch, z.y * 0.5), len * show, r);
        float3 loud = i == 0 ? float3(0.27, 0.53, 1.0) : i == 1 ? float3(1.0, 0.33, 0.40) : i == 2 ? float3(1.0, 0.78, 0.25) : float3(0.25, 0.80, 0.50);
        float3 calm = mix(float3(0.36, 0.62, 1.0), float3(0.70, 0.58, 1.0), k / 3.0);
        float3 c = mix(calm, loud, uSpectrum);
        c = mix(c, float3(1.0), 0.22);
        rgb += c * smoothstep(aa, -aa, s) * show;
        rgb += c * 0.22 * exp(-max(s, 0.0) / 1.7) * show;
    }
    rgb = min(rgb, float3(1.0));
    float a = max(rgb.r, max(rgb.g, rgb.b));
    return half4(half3(rgb), half(a));
}
"""
}
