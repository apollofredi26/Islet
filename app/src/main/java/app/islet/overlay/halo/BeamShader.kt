package app.islet.overlay.halo

/** The light cone of the flashlight: haze, shafts, drifting dust and a flare on the lens. Plain AGSL. */
object BeamShader {
    const val SOURCE = """
uniform float2 uApex;    // px, centre of the lens
uniform float  uDp;
uniform float  uTime;
uniform float  uHalf;    // half opening angle (rad)
uniform float  uLight;   // 0..1
uniform float  uReach;   // dp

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
float fbm(float2 p) { return 0.55 * noise(p) + 0.30 * noise(p * 2.1 + 9.0) + 0.15 * noise(p * 4.3 + 21.0); }

float cone(float a, float r, float halfAngle) {
    // The lens has a width, so the beam starts as a disc and not as a point.
    float lens = 17.0 / max(r + 17.0, 1.0);
    float edge = halfAngle + lens * 0.55;
    float soft = 0.045 + 0.10 * halfAngle + 0.20 * lens;
    return smoothstep(edge + soft, edge - soft, abs(a));
}
half4 main(float2 coord) {
    float2 p = (coord - uApex) / uDp;
    float r = length(p);
    float a = atan(p.x, -p.y);
    float up = smoothstep(9.0, -7.0, p.y);
    float tight = clamp(1.0 - uHalf / 0.80, 0.0, 1.0);

    // Three slightly different openings: the prism fringe of a real lens.
    float3 inside = float3(cone(a - 0.010, r, uHalf + 0.030), cone(a, r, uHalf), cone(a + 0.010, r, uHalf + 0.018)) * up;
    float fall = 1.0 / (1.0 + pow(r / mix(74.0, 150.0, tight), 1.6));
    fall *= smoothstep(uReach, uReach * 0.42, r);
    float smoke = 0.55 + 0.95 * fbm(float2(p.x * 0.022 + 0.5 * sin(uTime * 0.12), p.y * 0.020 + uTime * 0.16));
    float shafts = 0.84 + 0.32 * noise(float2(a * 15.0 / (0.35 + uHalf), uTime * 0.35)) ;
    float k = a / max(uHalf, 0.05);
    float core = exp(-k * k * 1.7) * mix(0.55, 1.15, tight);
    float3 white = float3(1.0, 0.97, 0.90);
    float3 cool = float3(0.72, 0.68, 1.0);
    float3 body = mix(cool, white, clamp(core + 0.25 * fall, 0.0, 1.0));
    float3 light = body * inside * fall * smoke * shafts * (0.95 + 1.75 * core);
    light += white * inside.g * core * 1.1 * exp(-r / 46.0);
    // A second, wide veil that spills over the edge of the cone.
    light += cool * 0.20 * exp(-pow(max(abs(a) - uHalf, 0.0) * 2.6, 2.0)) * up * fall;

    // Dust.
    float dust = 0.0;
    for (int i = 0; i < 2; i++) {
        float layer = float(i);
        float size = 21.0 + 13.0 * layer;
        float2 g = float2(p.x + 5.0 * sin(uTime * 0.31 + layer * 2.0), p.y + uTime * (5.0 + 4.0 * layer)) / size + layer * 17.0;
        float2 id = floor(g);
        float2 o = float2(hash(id + 3.0), hash(id + 11.0)) * 0.7 + 0.15;
        float d = length((g - id - o) * size);
        float s = 0.45 + 0.95 * hash(id + 29.0);
        dust += smoothstep(s, s * 0.25, d) * (0.35 + 0.65 * sin(uTime * (0.8 + hash(id)) + hash(id + 5.0) * 6.28)) * step(0.30, hash(id + 41.0));
    }
    light += white * max(dust, 0.0) * inside.g * (0.25 + 0.75 * fall) * 1.15;

    // Lens: glow, star and a flat anamorphic streak.
    float2 q = float2(p.x, p.y * 2.1);
    light += white * (1.8 * exp(-length(q) / 8.0) + 0.55 * exp(-length(q) / 27.0));
    light += cool * 0.75 * exp(-abs(p.y) / 0.9) * exp(-abs(p.x) / 34.0);

    float3 rgb = 1.0 - exp(-1.5 * light * uLight);
    float m = max(rgb.r, max(rgb.g, rgb.b));
    rgb += (hash(coord + fract(uTime) * 61.0) - 0.5) / 180.0 * step(0.004, m);
    return half4(half3(clamp(rgb, 0.0, m)), half(m));
}
"""
}
