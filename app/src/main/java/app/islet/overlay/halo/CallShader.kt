package app.islet.overlay.halo

/**
 * Liquid light around the picture of a caller: ribbons that wind around it like a voice, waves with every
 * ring and a fine halftone that swells with them. Plain AGSL.
 */
object CallShader {
    const val SOURCE = """
uniform float2 uSize;     // px
uniform float  uDp;
uniform float  uTime;
uniform float2 uCenter;   // dp
uniform float  uR;        // dp, radius of the picture
uniform float  uRing;     // 0..1 it rings
uniform float  uTalk;     // 0..1 somebody speaks
uniform float  uBeat;     // s since the last ring
uniform float  uShow;
uniform float  uQuietTop; // dp below which text needs a calm background
uniform float3 uC[4];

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
float3 hue(float t) {
    t = fract(t) * 4.0;
    float f = smoothstep(0.0, 1.0, fract(t));
    if (t < 1.0) return mix(uC[0], uC[1], f);
    if (t < 2.0) return mix(uC[1], uC[2], f);
    if (t < 3.0) return mix(uC[2], uC[3], f);
    return mix(uC[3], uC[0], f);
}
half4 main(float2 coord) {
    float2 p = coord / uDp;
    float2 z = uSize / uDp;
    float2 q = p - uCenter;
    float r = length(q);
    float2 dir = q / max(r, 0.001);
    float a = atan(q.y, q.x) / (2.0 * PI);
    float out_ = max(r - uR, 0.0);
    float3 col = float3(0.0);

    // How strong it moves: a hard beat with every ring, a restless one while talking.
    float kick = uRing * exp(-uBeat * 2.6) * min(uBeat * 14.0, 1.0);
    float voice = uTalk * (0.35 + 0.65 * abs(sin(uTime * 3.1) * sin(uTime * 7.7 + 1.0)));
    float amp = 0.45 + 1.15 * kick + 0.95 * voice;
    float sz = uR / 41.0;   // everything scales with the picture

    // Ribbons.
    for (int i = 0; i < 5; i++) {
        float k = float(i);
        float n1 = noise(dir * (1.25 + 0.22 * k) + float2(uTime * (0.32 + 0.05 * k), k * 7.3));
        float n2 = noise(dir * (2.6 + 0.4 * k) + float2(-uTime * 0.55, k * 3.1 + uTime * 0.2));
        float radius = uR + sz * (6.0 + 4.6 * k + (n1 - 0.38) * (15.0 + 7.0 * k) * amp + (n2 - 0.5) * 7.0 * amp);
        float d = abs(r - radius);
        float3 c = hue(a + 0.17 * k + uTime * 0.06 + 0.3 * n1);
        float thin = 0.75 + 0.35 * k;
        col += c * (1.05 * exp(-d / thin) + 0.34 * exp(-d / (4.5 + 1.8 * k))) * (0.45 + 0.75 * n2) * (1.0 - 0.10 * k);
        col += float3(1.0) * 0.42 * exp(-d / (0.45 * thin)) * smoothstep(0.55, 0.85, n1);
    }
    // Body of light behind it.
    float3 base = hue(a + uTime * 0.05);
    col += base * (0.42 + 0.55 * kick + 0.25 * voice) * exp(-out_ / (17.0 * sz));
    col += base * 0.16 * exp(-out_ / 62.0);

    // Waves run through the whole panel.
    for (int i = 0; i < 2; i++) {
        float age = uBeat + float(i) * 1.55;
        float front = uR + 235.0 * (1.0 - exp(-1.7 * age));
        float e = r - front - 9.0 * (noise(dir * 2.2 + age) - 0.5);
        float lip = e > 0.0 ? exp(-e * e / 9.0) : exp(e / (9.0 + 0.10 * front));
        float fade = exp(-1.75 * age) * uRing;
        col += hue(a * 0.5 + 0.1 * age) * lip * fade * 0.75;
        col += float3(1.0) * exp(-e * e / 3.0) * fade * 0.28;
    }

    // Halftone.
    float cell = 4.1;
    float2 g = float2(p.x + p.y, p.y - p.x) * 0.70711 / cell;
    float2 id = floor(g);
    float2 f = g - id - 0.5;
    float2 cg = (id + 0.5) * cell;
    float2 cp = float2(cg.x - cg.y, cg.x + cg.y) * 0.70711 - uCenter;
    float cr = length(cp);
    float front = uR + 235.0 * (1.0 - exp(-1.7 * uBeat));
    float ce = cr - front;
    float level = (ce > 0.0 ? exp(-ce * ce / 80.0) : exp(ce / 34.0)) * exp(-1.35 * uBeat) * uRing;
    level += 0.55 * exp(-max(cr - uR, 0.0) / 24.0) * (0.5 + 0.5 * sin(cr * 0.22 - uTime * 3.4)) * (0.55 + 0.45 * amp);
    level = clamp(level, 0.0, 1.0) * smoothstep(uR + 2.0, uR + 7.0, cr) * (0.6 + 0.4 * sin(uTime * 5.0 + hash(id) * 6.28));
    float rad = 0.31 * sqrt(level);
    float aa = 0.8 / (cell * uDp);
    col += mix(base, float3(1.0), 0.65) * smoothstep(rad + aa, rad - aa, length(f)) * smoothstep(0.03, 0.10, rad) * (0.25 + 0.75 * level);

    // Mist from below.
    float m = noise(p * 0.014 + float2(uTime * 0.08, -uTime * 0.05)) * 0.6 + noise(p * 0.030 - uTime * 0.06) * 0.4;
    col += hue(0.25 * p.x / z.x + 0.4 * m + 0.1) * smoothstep(z.y * 0.35, z.y * 1.08, p.y) * (0.10 + 0.42 * m * m);

    col *= mix(1.0, 0.46, smoothstep(uQuietTop - 8.0, uQuietTop + 10.0, p.y) * smoothstep(150.0, 60.0, abs(q.x)));
    col *= smoothstep(4.0, 40.0, p.y + 0.4 * abs(q.x)) * uShow;
    col = 1.0 - exp(-1.45 * col);
    col += (hash(coord + fract(uTime) * 61.0) - 0.5) / 180.0;
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""
}
