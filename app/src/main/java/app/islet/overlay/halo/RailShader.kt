package app.islet.overlay.halo

/** Rails at night: through a lit tunnel or under the open sky, with a platform when a stop is near. Plain AGSL. */
object RailShader {
    const val SOURCE = """
uniform float2 uSize;     // px
uniform float  uDp;
uniform float  uTime;
uniform float  uTravel;   // distance in ring spacings
uniform float  uPace;     // 0..1
uniform float  uHorizon;  // dp from the top
uniform float  uFloor;    // dp from the top where the scene ends and the facts begin
uniform float  uTunnel;   // 1 = tunnel, 0 = open air
uniform float  uStation;  // 0..1 platform
uniform float  uShow;
uniform float3 uTint;
""" + RoadShader.NIGHT + """
float bendAt(float depth) { return 0.020 * depth * sin(depth * 0.12 + uTravel * 0.11); }

half4 main(float2 coord) {
    float2 p = coord / uDp;
    float2 z = uSize / uDp;
    float cx = 0.5 * z.x;
    float hz = uHorizon;
    float near = uFloor - hz;
    float3 lampColor = float3(1.0, 0.90, 0.74);
    float3 col;
    float open = 1.0 - uTunnel;
    if (p.y < hz || uTunnel > 0.5) {
        if (uTunnel > 0.5) {
            // Tube: how far away the wall is follows from the distance to the vanishing point.
            float2 q = (p - float2(cx, hz)) / float2(1.75, 0.92);
            float r = length(q) + 0.35;
            float depth = near * 0.95 / r;
            q.x -= bendAt(depth) * r * 0.6;
            float along = depth * 0.55 + uTravel;
            float a = atan(q.y, abs(q.x));          // 0 = to the side, negative = up
            float grain = 0.6 + 0.7 * noise(float2(a * 9.0, along * 7.0));
            float fog = exp(-depth * 0.105);
            col = mix(float3(0.020, 0.023, 0.036), uTint * 0.045, 0.45) * grain;
            float seam = smoothstep(0.05, 0.0, abs(fract(along * 1.0) - 0.5) - 0.455 + 0.02);
            col *= 0.65 + 0.35 * seam;
            // Lamps on both walls, stretched by the speed, and what they light up.
            float lampA = exp(-pow((a + 0.60) * 26.0, 2.0)) * smoothstep(0.0, 1.4, depth - 0.75);
            float on = smoothstep(0.30 + 0.45 * uPace, 0.10, abs(fract(along) - 0.5));
            col += lampColor * lampA * on * 1.15 * fog;
            col += lampColor * 0.030 * exp(-abs(a + 0.60) * 2.6) * (0.25 + 0.75 * on) * fog;
            // Ribs of the tube slide by.
            col *= 1.0 - 0.45 * smoothstep(0.09, 0.03, abs(fract(along * 2.0) - 0.5) - 0.0);
            // Strips in the colour of the line.
            col += uTint * exp(-pow((a - 0.16) * 38.0, 2.0)) * 0.85 * fog * (0.75 + 0.25 * sin(along * 2.0 - uTime * 2.0));
            col += uTint * exp(-abs(a - 0.16) * 9.0) * 0.055 * fog;
            col += mix(uTint, float3(1.0), 0.45) * 0.55 * exp(-r / 6.0);
        } else {
            float t = (hz - p.y) / hz;
            float3 dusk = mix(uTint, float3(0.42, 0.34, 1.0), 0.68);
            col = mix(dusk * 0.62, float3(0.012, 0.014, 0.038), pow(t, 0.44));
            col += mix(dusk, float3(1.0, 0.62, 0.40), 0.5) * 0.34 * exp(-pow((p.x - cx) / 80.0, 2.0)) * exp(-t * 4.2);
            float3 city = skyline(p, hz, 9.0 * sin(uTravel * 0.09));
            col = city.r + city.g + city.b > 0.0 ? city + dusk * 0.10 * (1.0 - t) : col;
        }
    }
    if (p.y >= hz) {
        float k = p.y - hz + 0.30;
        float depth = near / k;
        float x = (p.x - cx) / k - bendAt(depth);
        float along = depth * 0.55 + uTravel;
        float side = abs(x);
        float px = depth / near;
        float fog = exp(-depth * 0.090);
        float ground = uTunnel > 0.5 ? smoothstep(1.05 + px, 1.05 - px, side) : 1.0;
        float3 bed = float3(0.050, 0.048, 0.050) * (0.5 + 1.0 * noise(float2(x * 24.0, along * 40.0)));
        // Sleepers and rails.
        float sleeper = smoothstep(0.34, 0.26, abs(fract(along * 5.0) - 0.5)) * smoothstep(0.60 + px, 0.60 - px, side) * smoothstep(9.0, 3.0, depth);
        bed = mix(bed, float3(0.120, 0.105, 0.095), sleeper * 0.85);
        float rail = smoothstep(0.034 + px, 0.034 - px * 0.5, abs(side - 0.385));
        float shine = 0.35 + 1.1 * pow(0.5 + 0.5 * cos(2.0 * PI * (along - 0.5)), 5.0);
        bed = mix(bed, mix(float3(0.62, 0.66, 0.74), uTint, 0.35) * shine, rail * 0.92);
        bed += uTint * 0.22 * exp(-abs(side - 0.385) * 9.0) * shine;
        // Light of the train on the track.
        bed += float3(1.0, 0.94, 0.82) * 0.20 * exp(-pow(x / (0.34 + 0.05 * depth), 2.0)) * smoothstep(1.5, 2.2, depth) * exp(-(depth - 1.8) * 0.25);
        // Platform on both sides with its yellow line.
        float edge = 0.80;
        float plat = smoothstep(edge - px, edge + px, side) * uStation;
        float tiles = 0.82 + 0.18 * step(0.06, fract(side * 4.0)) * step(0.06, fract(along * 4.0));
        float3 stone = float3(0.30, 0.30, 0.33) * tiles * (0.75 + 0.5 * pow(0.5 + 0.5 * cos(2.0 * PI * along), 2.0));
        float yellow = smoothstep(0.045 + px, 0.045 - px, abs(side - edge - 0.16)) * step(0.22, fract(along * 9.0));
        stone = mix(stone, float3(1.0, 0.78, 0.12), yellow);
        stone += float3(1.0) * smoothstep(0.022 + px, 0.0, abs(side - edge - 0.01)) * 0.5;
        bed = mix(bed, stone, plat);
        bed = mix(uTint * 0.10 * (1.0 - uTunnel) + float3(0.02), bed, clamp(fog * 1.35, 0.0, 1.0));
        col = uTunnel > 0.5 ? mix(col, bed, max(ground, plat)) : bed;
    }
    if (open > 0.5) {
        // Masts of the overhead line rush by.
        for (int i = 1; i < 7; i++) {
            float d = (float(i) - fract(uTravel * 0.7)) / 0.40;
            if (d < 0.9) continue;
            float k = near / d;
            float dim = exp(-d * 0.09) * smoothstep(0.9, 1.4, d);
            for (int s = 0; s < 2; s++) {
                float dir = s == 0 ? -1.0 : 1.0;
                float bx = cx + (dir * 1.05 + bendAt(d)) * k;
                float top = hz + k - 2.05 * k;
                float mast = smoothstep(0.022 * k + 0.6, 0.022 * k, abs(p.x - bx)) * step(top, p.y) * step(p.y, hz + k);
                float arm = smoothstep(0.016 * k + 0.5, 0.016 * k, abs(p.y - top)) * step(min(bx, cx), p.x) * step(p.x, max(bx, cx));
                col = mix(col, float3(0.055, 0.060, 0.088), max(mast, arm) * 0.9 * dim);
                float r = length(p - float2(bx - dir * 0.10 * k, top + 0.12 * k));
                col += lampColor * dim * (1.2 * exp(-r / (0.035 * k + 0.45)) + 0.22 * exp(-r / (0.22 * k + 1.4)));
            }
        }
    }
    col += float3(1.0, 0.92, 0.80) * 0.10 * uStation * exp(-abs(p.y - hz) / 46.0);
    float u = p.x / z.x;
    float room = mix(0.30, 1.0, smoothstep(0.02, 0.34, u) * smoothstep(0.98, 0.66, u));
    col *= room * smoothstep(12.0, 46.0, p.y) * smoothstep(uFloor + 16.0, uFloor - 26.0, p.y) * uShow;
    col = 1.0 - exp(-2.0 * col);
    col = pow(col, float3(0.88));
    col += (hash(coord + fract(uTime) * 61.0) - 0.5) / 160.0;
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""
}
