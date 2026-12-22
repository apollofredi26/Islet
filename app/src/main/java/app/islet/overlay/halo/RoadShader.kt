package app.islet.overlay.halo

/**
 * A street at night, seen from behind the car: asphalt, lane markings, the glowing route, street lamps
 * and a skyline. The street bends towards the next turn, sooner the closer it is. Plain AGSL.
 */
object RoadShader {
    internal const val NIGHT = """
const float PI = 3.14159265;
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
float3 skyline(float2 p, float hz, float shift) {
    float3 c = float3(0.0);
    for (int i = 0; i < 2; i++) {
        float layer = float(i);
        float w = 13.0 - 4.5 * layer;
        float x = p.x + shift * (0.5 + 0.7 * layer) + layer * 71.0;
        float id = floor(x / w);
        float h = (9.0 + 25.0 * hash(float2(id, layer + 2.0)) * hash(float2(id + 9.0, layer))) * (1.0 - 0.35 * layer);
        float up = hz - p.y;
        if (up < h && up > 0.0) {
            c = mix(float3(0.030, 0.036, 0.075), float3(0.014, 0.017, 0.038), layer);
            float2 g = float2(fract(x / w) * w, up);
            float2 cell = floor(g / float2(2.3, 2.9));
            float on = step(0.60, hash(cell + float2(id * 7.0, layer * 13.0 + 1.0)));
            float2 f = abs(fract(g / float2(2.3, 2.9)) - 0.5);
            float win = smoothstep(0.34, 0.24, f.x) * smoothstep(0.34, 0.24, f.y) * step(1.0, g.x) * step(g.x, w - 1.0);
            float3 warm = mix(float3(1.0, 0.74, 0.36), float3(0.55, 0.78, 1.0), step(0.72, hash(cell + id)));
            c += warm * win * on * (0.42 - 0.12 * layer);
        }
    }
    return c;
}
"""

    const val SOURCE = """
uniform float2 uSize;     // px
uniform float  uDp;
uniform float  uTime;
uniform float  uTravel;   // distance driven, in lamp spacings
uniform float  uPace;     // 0..1 speed
uniform float  uBend;     // -1.3..1.3 direction of the turn
uniform float  uNear;     // 0 = far away, 1 = turning now
uniform float  uHorizon;  // dp from the top
uniform float  uFloor;    // dp from the top where the scene ends, beyond the panel = never
uniform float  uCenter;   // 0..1 position of the street
uniform float  uShow;     // 0..1 fades the scene in
uniform float3 uTint;

""" + NIGHT + """
// Sideways course of the street at a depth, in road units.
float course(float depth) {
    float start = mix(9.0, 1.7, uNear);
    float over = max(depth - start, 0.0);
    float turn = uBend * min(over * over * mix(0.020, 0.150, uNear), 9.0);
    return turn + 0.030 * depth * sin(depth * 0.16 + uTravel * 0.21) * (1.0 - uNear);
}
half4 main(float2 coord) {
    float2 p = coord / uDp;
    float2 z = uSize / uDp;
    float cx = uCenter * z.x;
    float hz = uHorizon;
    float near = min(uFloor, z.y) - hz;
    float3 dusk = mix(uTint, float3(0.42, 0.34, 1.0), 0.74);
    float shift = uBend * uNear * 46.0 + 5.0 * sin(uTravel * 0.21);
    float3 col;
    if (p.y < hz) {
        float t = (hz - p.y) / hz;
        col = mix(dusk * 0.62, float3(0.012, 0.014, 0.038), pow(t, 0.44));
        // Glow of the city where the street disappears.
        col += mix(dusk, float3(1.0, 0.62, 0.40), 0.55) * 0.34 * exp(-pow((p.x - cx - shift) / 74.0, 2.0)) * exp(-t * 4.2);
        float2 s = floor(p / 3.0);
        col += float3(0.7, 0.8, 1.0) * step(0.985, hash(s + 5.0)) * smoothstep(1.1, 0.3, length(p - (s + 0.5) * 3.0)) * t * (0.5 + 0.5 * sin(uTime * 2.0 + hash(s) * 20.0));
        float3 city = skyline(p, hz, shift);
        col = city.r + city.g + city.b > 0.0 ? city + dusk * 0.10 * (1.0 - t) : col;
    } else {
        float k = p.y - hz + 0.30;
        float depth = near / k;
        float x = (p.x - cx) / k - course(depth);
        float along = depth * 0.55 + uTravel;
        float side = abs(x);
        float px = depth / near;                       // width of one dp in road units
        float grain = noise(float2(x * 9.0, along * 14.0)) * 0.6 + noise(float2(x * 34.0, along * 46.0)) * 0.4;
        float3 asphalt = float3(0.052, 0.056, 0.078) * (0.72 + 0.56 * grain);
        float3 verge = float3(0.016, 0.022, 0.030) * (0.6 + 0.9 * noise(float2(x * 3.0, along * 5.0)));
        float road = smoothstep(1.24 + px, 1.24 - px, side);
        col = mix(verge, asphalt, road);
        // Headlights on the ground.
        float beam = exp(-pow(x / (0.24 + 0.055 * depth), 2.0)) * smoothstep(1.15, 1.9, depth) * exp(-(depth - 1.4) * 0.26);
        col += float3(1.0, 0.95, 0.84) * beam * (0.20 + 0.16 * grain) * road;
        // Markings.
        float edge = smoothstep(0.026 + px, 0.026 - px * 0.4, abs(side - 1.13));
        float dash = smoothstep(0.0, 0.06, fract(along * 2.0) - 0.42);
        float lane = smoothstep(0.020 + px, 0.020 - px * 0.4, abs(side - 0.43)) * dash;
        float fogged = exp(-depth * 0.085);
        col += float3(0.78, 0.82, 0.92) * max(edge * 0.75, lane) * fogged * (0.55 + 1.6 * beam);
        // The route: a ribbon of light with pulses running ahead.
        float ribbon = smoothstep(0.155 + px, 0.155 - px, side);
        float halo = exp(-max(side - 0.12, 0.0) * 7.0);
        float pulse = pow(0.5 + 0.5 * cos(2.0 * PI * (along * 0.55 - uTime * 0.9 - uTravel)), 8.0);
        float bright = (0.40 + 0.95 * pulse) * (0.35 + 0.65 * fogged) * (1.0 + 0.8 * uNear);
        col = mix(col, uTint * bright + float3(1.0) * pulse * 0.16, ribbon * 0.86);
        col += uTint * halo * bright * 0.30;
        col = mix(dusk * 0.30, col, clamp(fogged * 1.35, 0.0, 1.0));
    }
    // Lamps fly past on both sides, each with its pool of light on the wet street.
    for (int i = 1; i < 9; i++) {
        float d = (float(i) - fract(uTravel)) / 0.55;
        if (d < 0.75) continue;
        float k = near / d;
        float dim = exp(-d * 0.10) * smoothstep(0.75, 1.1, d);
        float c = course(d);
        for (int s = 0; s < 2; s++) {
            float dir = s == 0 ? -1.0 : 1.0;
            float2 base = float2(cx + (dir * 1.50 + c) * k, hz + k);
            float2 head = float2(cx + (dir * 1.22 + c) * k, hz + k - 1.28 * k);
            float2 q = p - head;
            q.y /= 1.0 + 1.1 * uPace;
            float r = length(q);
            col += float3(1.0, 0.80, 0.50) * dim * (1.5 * exp(-r / (0.030 * k + 0.45)) + 0.26 * exp(-r / (0.20 * k + 1.4)));
            float pole = smoothstep(0.012 * k + 0.5, 0.012 * k, abs(p.x - base.x)) * step(head.y, p.y) * step(p.y, base.y);
            col = mix(col, float3(0.050, 0.055, 0.080), pole * 0.8 * dim);
            if (p.y > hz) {
                float2 g = (p - float2(cx + (dir * 0.92 + c) * k, base.y)) / float2(0.52 * k + 1.0, 0.135 * k + 0.6);
                col += float3(1.0, 0.76, 0.44) * 0.17 * dim * exp(-dot(g, g));
            }
        }
    }
    // Room for text on both sides, black where the camera sits.
    float u = p.x / z.x;
    float room = mix(0.24, 1.0, smoothstep(0.10, 0.43, u) * smoothstep(0.93, 0.66, u));
    col *= room * smoothstep(14.0, 50.0, p.y) * uShow;
    col *= uFloor < z.y ? smoothstep(uFloor + 16.0, uFloor - 26.0, p.y) : 1.0;
    col = 1.0 - exp(-2.05 * col);
    col = pow(col, float3(0.88));
    col += (hash(coord + fract(uTime) * 61.0) - 0.5) / 160.0;
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""
}
