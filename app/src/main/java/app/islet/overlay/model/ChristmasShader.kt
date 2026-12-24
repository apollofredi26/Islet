package app.islet.overlay.model

/** The objects of the Christmas season, in the same studio as [ModelShader]. */
object ChristmasShader {
    private const val PARTS = """
// A capsule that gets thinner on its way.
float cone(float3 p, float3 a, float3 b, float ra, float rb) {
    float3 pa = p - a;
    float3 ba = b - a;
    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
    return (length(pa - ba * h) - mix(ra, rb, h)) * 0.92;
}
float fluff(float3 p, float s) { return 0.62 * noise(p.xy * s + p.z * s * 0.73) + 0.38 * noise(p.zy * s * 2.1 + p.x * s); }
const float3 FUR = float3(0.95, 0.95, 0.97);
const float3 RED = float3(0.80, 0.055, 0.075);
const float3 GOLD = float3(1.00, 0.76, 0.34);
"""

    /** Santa's hat, standing on the origin with a radius of about 0.36. 1 = cloth, 2 = fur. */
    private const val HAT = """
float2 santaHat(float3 p) {
    float sway = 0.03 * sin(uTime * 2.3);
    float cloth = cone(p, float3(0.0, 0.03, 0.0), float3(0.06, 0.32, 0.0), 0.285, 0.190);
    cloth = smin(cloth, cone(p, float3(0.06, 0.32, 0.0), float3(0.25, 0.50, 0.02), 0.190, 0.115), 0.10);
    cloth = smin(cloth, cone(p, float3(0.25, 0.50, 0.02), float3(0.47, 0.40 + sway, 0.05), 0.115, 0.055), 0.07);
    // Folds where the cloth bends over.
    cloth += 0.010 * sin(p.y * 34.0 - p.x * 22.0) * smoothstep(0.10, 0.30, p.y) * smoothstep(0.60, 0.42, p.y);
    cloth = max(cloth, -p.y - 0.02);
    float fur = torus(p, 0.285, 0.088);
    fur = min(fur, length(p - float3(0.545, 0.315 + sway * 1.4, 0.06)) - 0.105);
    if (fur < 0.12) fur -= 0.034 * fluff(p, 15.0);
    return float2(min(cloth, fur) * 0.85, fur < cloth ? 2.0 : 1.0);
}
void hatSurface(float kind, float3 p, inout Surf s) {
    if (kind > 1.5) { s.albedo = FUR; s.rough = 0.95; s.metal = 0.0; s.emit = float3(0.04); }
    else { s.albedo = RED * 1.05; s.rough = 0.72; s.metal = 0.0; s.emit = float3(0.0); }
}
"""

    /** Fir, holly and a bow. */
    private const val DECOR = """
// Holly leaf along +x, one unit long, with its spikes and a raised rib.
float leaf(float3 p, float bend) {
    p.y -= bend * p.x * p.x;
    float x = clamp(p.x, 0.0, 1.0);
    float wide = 0.27 * sqrt(max(sin(PI * pow(x, 0.85)), 0.0)) * (0.78 + 0.34 * abs(cos(x * PI * 3.0)));
    float edge = abs(p.z) - wide;
    float thin = abs(p.y - 0.22 * abs(p.z)) - 0.016 - 0.02 * smoothstep(0.03, 0.0, abs(p.z));
    float3 q = float3(max(max(-p.x, p.x - 1.0), 0.0), 0.0, 0.0);
    return (length(max(float2(edge, thin), 0.0)) + min(max(edge, thin), 0.0) + q.x) * 0.55;
}
// Ribbon tied to a bow, about 0.5 to each side, facing +z.
float bow(float3 p) {
    float3 q = float3(abs(p.x), p.y, p.z);
    float3 l = q - float3(0.235, 0.075, 0.0);
    l.xy = rot(l.xy, -0.38);
    float len = length(l.xy * float2(0.80, 1.55));
    float2 w = float2(abs(len - 0.170) - 0.013, abs(l.z) - 0.085 * smoothstep(-0.26, 0.10, l.x) - 0.020);
    float d = (length(max(w, 0.0)) + min(max(w.x, w.y), 0.0) - 0.008) * 0.62;
    return smin(d, ell(p, float3(0.070, 0.082, 0.072)), 0.02);
}
"""

    /**
     * Santa's sleigh with a reindeer, on its way to +x. uP: x = nose of the reindeer lit 0..1
     */
    val SLEIGH = ModelShader.model(PARTS + """
float2 tub(float2 q) {
    // Side view of the sleigh: a seat, a high back that rolls over and a dashboard that curls forward.
    float2 s = abs(q - float2(-0.07, -0.11)) - float2(0.30, 0.02);
    float d = length(max(s, 0.0)) + min(max(s.x, s.y), 0.0) - 0.13;
    float2 b0 = q - float2(-0.40, -0.10);
    float2 bd = float2(-0.20, 0.50);
    float h = clamp(dot(b0, bd) / dot(bd, bd), 0.0, 1.0);
    d = smin(d, length(b0 - bd * h - float2(0.055 * sin(h * 3.1), 0.0)) - mix(0.13, 0.055, h), 0.16);
    float2 f0 = q - float2(0.24, -0.12);
    float2 fd = float2(0.27, 0.30);
    h = clamp(dot(f0, fd) / dot(fd, fd), 0.0, 1.0);
    d = smin(d, length(f0 - fd * h - float2(0.05 * sin(h * 3.1), -0.03 * sin(h * 3.1))) - mix(0.12, 0.045, h), 0.14);
    return float2(d, 0.0);
}
float2 sleigh(float3 p) {
    float3 q = p;
    float az = abs(q.z);
    float d2 = tub(q.xy).x;
    float2 w = float2(d2, az - 0.265);
    float body = min(max(w.x, w.y), 0.0) + length(max(w, 0.0)) - 0.012;
    // Room to sit in.
    float room = max(max(d2 + 0.045, az - 0.215), -(q.y + 0.02));
    float open = max(max(abs(q.x + 0.06) - 0.33, az - 0.215), -(q.y + 0.02));
    body = max(body, -min(room, open));
    float2 res = float2(body, 1.0);
    // A golden bead along every edge.
    res = pick(res, float2(length(float2(d2 - 0.004, az - 0.268)) - 0.020, 2.0));
    // Runners with a curl at the front.
    float2 r = q.xy;
    r.y -= 0.10 * smoothstep(-0.50, -0.80, r.x);
    float2 c = r - float2(0.40, -0.235);
    float line = length(float2(max(max(-0.76 - r.x, r.x - 0.40), 0.0), r.y + 0.455));
    float hook = c.x > 0.0 ? abs(length(c) - 0.22) : 10.0;
    float2 c2 = r - float2(0.40, -0.085);
    float curl = c2.x < 0.0 ? abs(length(c2) - 0.07) : 10.0;
    float run = length(float2(min(line, min(hook, curl)), az - 0.225)) - 0.021;
    res = pick(res, float2(run, 2.0));
    float3 m = float3(q.xy, az);
    float strut = min(caps(m, float3(-0.38, -0.20, 0.215), float3(-0.46, -0.45, 0.225), 0.017), caps(m, float3(0.16, -0.20, 0.215), float3(0.22, -0.45, 0.225), 0.017));
    return pick(res, float2(strut, 2.0));
}
float2 sack(float3 p) {
    // The sack, tied together, with parcels on top.
    float bag = ell(p - float3(-0.41, 0.19, 0.0), float3(0.20, 0.27, 0.215));
    bag = smin(bag, ell(p - float3(-0.43, 0.40, 0.02), float3(0.13, 0.12, 0.14)), 0.09);
    bag += 0.012 * sin(p.x * 23.0 + p.y * 9.0) * sin(p.z * 21.0 - p.y * 7.0);
    float2 res = float2(bag * 0.85, 3.0);
    float3 g = p - float3(-0.36, 0.56, 0.075);
    g.xy = rot(g.xy, 0.35);
    g.xz = rot(g.xz, 0.5);
    res = pick(res, float2(box(g, float3(0.085, 0.085, 0.085), 0.010), 4.0));
    g = p - float3(-0.50, 0.55, -0.07);
    g.xy = rot(g.xy, -0.30);
    g.xz = rot(g.xz, -0.4);
    return pick(res, float2(box(g, float3(0.080, 0.105, 0.080), 0.010), 5.0));
}
float2 santa(float3 p) {
    float3 m = float3(p.xy, abs(p.z));
    // Coat, arms, mittens.
    float coat = ell(p - float3(-0.055, 0.17, 0.0), float3(0.175, 0.255, 0.185));
    coat = smin(coat, cone(m, float3(-0.045, 0.31, 0.135), float3(0.095, 0.17, 0.175), 0.068, 0.056), 0.05);
    coat = smin(coat, cone(m, float3(0.095, 0.17, 0.175), float3(0.225, 0.215, 0.135), 0.056, 0.048), 0.03);
    float2 res = float2(coat, 6.0);
    float cuff = length(m - float3(0.232, 0.217, 0.133)) - 0.058;
    res = pick(res, float2(cuff, 7.0));
    res = pick(res, float2(length(m - float3(0.285, 0.230, 0.122)) - 0.047, 8.0));
    // Head, beard, nose.
    float3 h = p - float3(-0.030, 0.495, 0.0);
    res = pick(res, float2(length(h) - 0.115, 9.0));
    float beard = ell(h - float3(0.055, -0.085, 0.0), float3(0.095, 0.135, 0.112));
    beard = smin(beard, ell(float3(h.x, h.y, abs(h.z)) - float3(0.108, -0.030, 0.035), float3(0.030, 0.024, 0.048)), 0.02);
    beard = smin(beard, ell(h - float3(-0.055, -0.035, 0.0), float3(0.080, 0.090, 0.125)), 0.03);
    if (beard < 0.08) beard -= 0.016 * fluff(p, 30.0);
    res = pick(res, float2(beard, 7.0));
    res = pick(res, float2(length(h - float3(0.122, 0.002, 0.0)) - 0.025, 9.0));
    // The hat falls backwards in the wind.
    float hat = cone(h, float3(-0.012, 0.075, 0.0), float3(-0.095, 0.235, 0.0), 0.108, 0.070);
    hat = smin(hat, cone(h, float3(-0.095, 0.235, 0.0), float3(-0.235, 0.255 + 0.015 * sin(uTime * 7.0), 0.0), 0.070, 0.030), 0.05);
    res = pick(res, float2(hat, 6.0));
    float3 b = h - float3(-0.006, 0.070, 0.0);
    b.xy = rot(b.xy, -0.20);
    float fur = torus(b, 0.100, 0.036);
    fur = min(fur, length(h - float3(-0.275, 0.235 + 0.02 * sin(uTime * 7.0 - 0.6), 0.0)) - 0.050);
    if (fur < 0.08) fur -= 0.012 * fluff(p, 34.0);
    return pick(res, float2(fur, 7.0));
}
float2 deer(float3 p) {
    float run = uTime * 7.0;
    p.y -= 0.020 * sin(run);
    float side = p.z < 0.0 ? 0.35 : -0.35;
    float3 m = float3(p.xy, abs(p.z));
    float body = ell(p - float3(-0.01, 0.0, 0.0), float3(0.31, 0.135, 0.122));
    body = smin(body, ell(p - float3(0.19, 0.025, 0.0), float3(0.145, 0.165, 0.122)), 0.08);
    body = smin(body, ell(p - float3(-0.22, 0.025, 0.0), float3(0.135, 0.142, 0.118)), 0.08);
    body = smin(body, cone(p, float3(0.23, 0.08, 0.0), float3(0.375, 0.355, 0.0), 0.112, 0.066), 0.07);
    body = smin(body, cone(p, float3(0.375, 0.400, 0.0), float3(0.575, 0.340, 0.0), 0.078, 0.043), 0.045);
    // Ears.
    body = smin(body, ell(m - float3(0.315, 0.455, 0.118), float3(0.030, 0.024, 0.075)), 0.02);
    // Legs in full gallop, front and back against each other.
    float a = -0.62 + 0.40 * sin(run + side);
    float k = -2.05 + 0.55 * sin(run + side - 0.8);
    float3 h0 = float3(0.215, -0.055, 0.070);
    float3 h1 = h0 + 0.215 * float3(cos(a), sin(a), 0.0);
    float3 h2 = h1 + 0.215 * float3(cos(k), sin(k), 0.0);
    float legs = min(cone(m, h0, h1, 0.056, 0.031), cone(m, h1, h2, 0.031, 0.021));
    float hoof = cone(m, h2, h2 + 0.040 * float3(cos(k), sin(k), 0.0), 0.026, 0.032);
    a = -2.30 - 0.40 * sin(run + side + 0.5);
    k = -2.75 - 0.40 * sin(run + side - 0.4);
    h0 = float3(-0.255, -0.030, 0.066);
    h1 = h0 + 0.200 * float3(cos(a), sin(a), 0.0);
    h2 = h1 + 0.235 * float3(cos(k), sin(k), 0.0);
    legs = min(legs, min(cone(m, h0, h1, 0.070, 0.033), cone(m, h1, h2, 0.033, 0.021)));
    hoof = min(hoof, cone(m, h2, h2 + 0.040 * float3(cos(k), sin(k), 0.0), 0.026, 0.032));
    body = smin(body, legs, 0.045);
    float tail = ell(p - float3(-0.365, 0.075, 0.0), float3(0.060, 0.042, 0.036));
    float2 res = float2(smin(body, tail, 0.03), 11.0);
    res = pick(res, float2(hoof, 12.0));
    // Antlers with their branches.
    float up = box(m - float3(0.28, 0.665, 0.11), float3(0.17, 0.235, 0.10), 0.0);
    if (up > 0.15) res = pick(res, float2(up, 13.0)); else {
    float3 b0 = float3(0.345, 0.455, 0.035);
    float3 b1 = float3(0.235, 0.615, 0.120);
    float3 b2 = float3(0.235, 0.760, 0.175);
    float3 b3 = float3(0.330, 0.880, 0.185);
    float horn = min(cone(m, b0, b1, 0.022, 0.018), min(cone(m, b1, b2, 0.018, 0.015), cone(m, b2, b3, 0.015, 0.007)));
    horn = min(horn, cone(m, float3(0.300, 0.520, 0.070), float3(0.430, 0.600, 0.085), 0.014, 0.006));
    horn = min(horn, cone(m, b1, float3(0.355, 0.715, 0.125), 0.015, 0.006));
    horn = min(horn, cone(m, b2, float3(0.125, 0.855, 0.200), 0.013, 0.006));
    res = pick(res, float2(horn, 13.0));
    }
    res = pick(res, float2(length(p - float3(0.622, 0.338, 0.0)) - 0.036, 14.0));
    res = pick(res, float2(length(m - float3(0.440, 0.418, 0.066)) - 0.0165, 15.0));
    // Collar with little bells.
    float3 c = p - float3(0.285, 0.170, 0.0);
    c.xy = rot(c.xy, 0.50);
    res = pick(res, float2(length(float2(length(c.xz) - 0.108, max(abs(c.y) - 0.020, 0.0))) - 0.012, 16.0));
    res = pick(res, float2(length(p - float3(0.395, 0.115, 0.0)) - 0.034, 2.0));
    return pick(res, float2(length(m - float3(0.350, 0.110, 0.085)) - 0.026, 2.0));
}
const float3 S0 = float3(-0.61, -0.14, 0.0);
const float3 D0 = float3(0.77, 0.00, 0.0);
float2 map(float3 p) {
    float2 res = float2(10.0, 0.0);
    float3 q = p - S0;
    // Far away from a group its box is good enough.
    float b = box(q - float3(-0.07, -0.13, 0.0), float3(0.74, 0.38, 0.30), 0.0);
    res = b > 0.25 ? float2(b, 1.0) : sleigh(q);
    b = box(q - float3(-0.42, 0.28, 0.0), float3(0.21, 0.39, 0.22), 0.0);
    res = pick(res, b > 0.20 ? float2(b, 3.0) : sack(q));
    b = box(q - float3(-0.01, 0.35, 0.0), float3(0.35, 0.45, 0.24), 0.0);
    res = pick(res, b > 0.20 ? float2(b, 6.0) : santa(q));
    q = p - D0;
    b = box(q - float3(0.03, 0.20, 0.0), float3(0.64, 0.72, 0.24), 0.0);
    res = pick(res, b > 0.25 ? float2(b, 11.0) : deer(q));
    // Reins from the mittens to the collar.
    float3 m = float3(p.xy, abs(p.z));
    float sag = 0.055 * sin(clamp((p.x + 0.32) / 1.36, 0.0, 1.0) * PI);
    float rein = caps(m + float3(0.0, sag, 0.0), S0 + float3(0.300, 0.235, 0.120), D0 + float3(0.270, 0.175, 0.112), 0.0075);
    return pick(res, float2(rein * 0.8, 17.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    float3 q = p - S0;
    if (id < 1.5) {
        // Lacquered wood with golden scrolls.
        s.albedo = RED; s.rough = 0.10;
        float side = smoothstep(0.7, 0.9, abs(n.z));
        float2 c = q.xy - float2(-0.10, -0.10);
        float r = length(c);
        float a = atan(c.y, c.x);
        float flake = smoothstep(0.012, 0.004, abs(abs(sin(a * 3.0)) * r - 0.004)) * step(r, 0.085);
        float ring = smoothstep(0.009, 0.003, abs(r - 0.105));
        float2 v = float2(abs(c.x) - 0.215, c.y - 0.01 * sign(c.x));
        float sa = atan(v.y, v.x);
        float sr = length(v);
        float scroll = smoothstep(0.010, 0.003, abs(sr - 0.030 - 0.0095 * (sa + PI))) * step(sr, 0.092);
        float gold = clamp(flake + ring + scroll, 0.0, 1.0) * side;
        s.albedo = mix(s.albedo, GOLD, gold);
        s.metal = gold;
        if (abs(q.z) < 0.225) { s.albedo = float3(0.33, 0.045, 0.06); s.rough = 0.8; }
    } else if (id < 2.5) { s.albedo = GOLD; s.metal = 1.0; s.rough = 0.13; }
    else if (id < 3.5) {
        float weave = 0.5 + 0.5 * sin(q.x * 150.0) * sin(q.y * 150.0);
        float tie = smoothstep(0.018, 0.010, abs(q.y - 0.395 - 0.02 * sin(q.x * 9.0)));
        s.albedo = mix(float3(0.62, 0.43, 0.24), float3(0.45, 0.29, 0.15), weave);
        s.albedo = mix(s.albedo, GOLD, tie);
        s.rough = 0.9;
    } else if (id < 5.5) {
        float3 g = id < 4.5 ? q - float3(-0.36, 0.56, 0.075) : q - float3(-0.50, 0.55, -0.07);
        g.xy = rot(g.xy, id < 4.5 ? 0.35 : -0.30);
        g.xz = rot(g.xz, id < 4.5 ? 0.5 : -0.4);
        float3 t = abs(g);
        float band = max(step(t.x, 0.018), step(t.z, 0.018));
        s.albedo = mix(id < 4.5 ? float3(0.10, 0.50, 0.26) : float3(0.22, 0.40, 0.86), id < 4.5 ? GOLD : float3(0.95), band);
        s.metal = id < 4.5 ? band : 0.0;
        s.rough = 0.2;
    } else if (id < 6.5) {
        s.albedo = RED * 1.05; s.rough = 0.75;
        // Fur down the front and a belt.
        float3 c = q - float3(-0.055, 0.17, 0.0);
        if (q.y < 0.37 && c.x > 0.02 && abs(c.z) < 0.034) s.albedo = FUR;
        if (abs(c.y + 0.045) < 0.026 && length(c.xz) < 0.21) { s.albedo = float3(0.04); s.rough = 0.25; if (c.x > 0.1 && abs(c.z) < 0.040) { s.albedo = GOLD; s.metal = 1.0; } }
    } else if (id < 7.5) { s.albedo = FUR; s.rough = 0.95; s.emit = float3(0.05); }
    else if (id < 8.5) { s.albedo = float3(0.05, 0.05, 0.06); s.rough = 0.6; }
    else if (id < 9.5) {
        float3 h = q - float3(-0.030, 0.495, 0.0);
        s.albedo = mix(float3(0.93, 0.70, 0.57), float3(0.93, 0.45, 0.38), smoothstep(0.05, 0.0, abs(length(float2(h.y + 0.005, abs(h.z) - 0.062)) - 0.012)) * 0.7);
        if (h.x > 0.11) s.albedo = float3(0.95, 0.50, 0.42);
        s.rough = 0.55;
        float eye = length(float2(h.y - 0.028, abs(h.z) - 0.042));
        if (h.x > 0.0) s.albedo = mix(float3(0.03), s.albedo, smoothstep(0.010, 0.014, eye));
    } else {
        float3 d = p - D0;
        d.y -= 0.020 * sin(uTime * 7.0);
        if (id < 11.5) {
            // Coat of the reindeer: dark back, light belly, muzzle and tail.
            float hair = noise(float2(d.x * 26.0 + d.y * 40.0, d.y * 70.0 - d.x * 50.0) + d.z * 30.0);
            float3 brown = mix(float3(0.42, 0.25, 0.14), float3(0.60, 0.39, 0.23), hair);
            float light = max(smoothstep(0.02, -0.75, n.y) * step(-0.20, d.y), smoothstep(0.51, 0.57, d.x));
            light = max(light, smoothstep(-0.330, -0.355, d.x) * step(-0.02, d.y));
            light = max(light, 0.65 * smoothstep(0.30, 0.38, d.x + 0.5 * (d.y - 0.10)) * step(d.y, 0.26) * step(-0.02, d.y));
            s.albedo = mix(brown, float3(0.90, 0.83, 0.74), clamp(light, 0.0, 1.0) * 0.9);
            s.rough = 0.85;
            // Red girth with a golden border.
            float g = abs(d.x + 0.02);
            if (g < 0.050 && d.y > -0.20) { s.albedo = RED; s.rough = 0.4; }
            if (abs(g - 0.050) < 0.009 && d.y > -0.20) { s.albedo = GOLD; s.metal = 1.0; s.rough = 0.2; }
        } else if (id < 12.5) { s.albedo = float3(0.10, 0.075, 0.06); s.rough = 0.35; }
        else if (id < 13.5) { s.albedo = mix(float3(0.72, 0.56, 0.38), float3(0.95, 0.88, 0.74), smoothstep(0.45, 0.90, d.y)); s.rough = 0.45; }
        else if (id < 14.5) { s.albedo = float3(1.0, 0.10, 0.08); s.rough = 0.08; s.emit = float3(1.0, 0.03, 0.02) * (0.10 + 0.75 * uP.x); }
        else if (id < 15.5) { s.albedo = float3(0.02); s.rough = 0.03; }
        else if (id < 16.5) { s.albedo = RED; s.rough = 0.35; }
        else { s.albedo = float3(0.36, 0.18, 0.08); s.rough = 0.5; }
    }
}
""")

    /** The bell with a bow and holly. uP like [ModelShader.BELL]. */
    val BELL = ModelShader.model(PARTS + DECOR + """
float2 map(float3 p) {
    p.y += 0.06;
    float y = p.y;
    float r = length(p.xz);
    float prof = 0.27 + 0.135 * smoothstep(0.50, -0.10, y) + 0.25 * pow(smoothstep(0.05, -0.56, y), 2.2);
    float dome = sqrt(max(1.0 - pow(max(y - 0.20, 0.0) / 0.36, 2.0), 0.0));
    float outer = max((r - prof * dome) * 0.62, abs(y - 0.01) - 0.57);
    float inner = max((r - (prof - 0.050) * dome) * 0.62, -(y + 0.70));
    float shell = max(outer, -max(inner, y - 0.40));
    float lip = torus(p - float3(0, -0.535, 0), 0.625, 0.050);
    float2 res = float2(smin(shell, lip, 0.05), 1.0);
    res = pick(res, float2(torus(p - float3(0, -0.36, 0), 0.500, 0.016), 1.0));
    float loop = torusZ(p - float3(0, 0.665, 0), 0.090, 0.034);
    res = pick(res, float2(loop, 1.0));
    float3 q = p - float3(0, 0.40, 0);
    q.xy = rot(q.xy, uP.y);
    res = pick(res, float2(length(q + float3(0, 1.06, 0)) - 0.150, 2.0));
    // Everything that sits on top, a little in front.
    float3 t = p - float3(0.0, 0.535, 0.205);
    if (length(t) < 1.10) {
        t.yz = rot(t.yz, -0.55);
        res = pick(res, float2(bow(t / 1.30) * 1.30, 4.0));
        float3 l = float3(abs(t.x), t.yz) - float3(0.06, 0.02, -0.085);
        float3 a = l;
        a.xy = rot(a.xy, -0.62);
        a.yz = a.zy;
        res = pick(res, float2(leaf(a / 0.62, 0.10) * 0.62, 5.0));
        a = l;
        a.xy = rot(a.xy, 0.16);
        a.yz = a.zy;
        res = pick(res, float2(leaf(a / 0.56, 0.12) * 0.56, 5.0));
        float berry = min(length(t - float3(0.0, 0.135, 0.075)), min(length(t - float3(-0.085, 0.075, 0.110)), length(t - float3(0.080, 0.070, 0.115)))) - 0.062;
        res = pick(res, float2(berry, 6.0));
    }
    float len = 2.05 * uP.x;
    float3 a = float3(-0.76, 0.80, 0.72);
    float3 dir = normalize(float3(1.52, -1.66, 0.0));
    float bar = uP.x > 0.01 ? caps(p, a, a + dir * len, 0.070) : 10.0;
    return pick(res, float2(bar, 3.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id < 2.5) {
        s.albedo = mix(float3(1.00, 0.72, 0.30), float3(0.78, 0.66, 0.50), uP.x * 0.8);
        s.metal = 1.0;
        s.rough = id > 1.5 ? 0.25 : 0.12;
        // A ring of engraved stars.
        float a = atan(p.x, p.z) * 7.0 / PI;
        float2 c = float2((fract(a) - 0.5) * 0.24, p.y + 0.17);
        float sa = atan(c.x, c.y);
        float star = smoothstep(0.008, -0.004, length(c) - 0.030 - 0.022 * pow(abs(cos(sa * 2.5)), 3.0));
        if (id < 1.5) { s.albedo = mix(s.albedo, float3(0.55, 0.33, 0.09), star); s.rough = mix(s.rough, 0.45, star); }
    } else if (id < 3.5) { s.albedo = float3(1.0, 0.20, 0.18); s.rough = 0.25; s.emit = float3(1.0, 0.10, 0.10) * 0.75; }
    else if (id < 4.5) { s.albedo = RED * 1.05; s.rough = 0.28; }
    else if (id < 5.5) {
        s.albedo = mix(float3(0.05, 0.30, 0.13), float3(0.10, 0.44, 0.19), noise(p.xy * 14.0));
        s.rough = 0.16;
    } else { s.albedo = float3(0.86, 0.04, 0.06); s.rough = 0.06; }
}
""")

    /** The moon wears a hat. uP like [ModelShader.MOON]. */
    val MOON = ModelShader.model(PARTS + HAT + """
float3 onMoon(float3 p) {
    float3 q = p - float3(-0.015, 0.555, 0.02);
    q.xy = rot(q.xy, 0.20);
    q.yz = rot(q.yz, -0.10);
    return q / 1.14;
}
float2 map(float3 p) {
    p.y += 0.16;
    float ball = ell(p, float3(0.80, 0.80, 0.48));
    float bite = length((p - float3(0.40, 0.14, 0.0)).xy) - 0.60;
    float dents = 0.0;
    if (ball < 0.10) dents = 0.018 * smoothstep(0.55, 0.85, noise(p.xy * 4.2 + p.z * 3.0 + 7.0)) + 0.007 * noise(p.yx * 13.0 + p.z * 9.0);
    float2 res = float2(smax(ball + dents, -bite, 0.09) * 0.80, 1.0);
    for (int i = 0; i < 3; i++) {
        float k = float(i);
        float a = uTime * (0.55 + 0.17 * k) + k * 2.2;
        float3 c = float3(0.44 + 0.10 * k * (2.0 - k) + 0.04 * cos(a), 0.22 - 0.27 * k + 0.04 * sin(a * 1.3), 0.10 * sin(a));
        float3 q = abs(p - c);
        float sz = (0.175 - 0.040 * k) * uP.x;
        float star = (pow(q.x + 0.0001, 0.62) + pow(q.y + 0.0001, 0.62) + pow(q.z + 0.0001, 0.62) - pow(max(sz, 0.001), 0.62)) * 0.10;
        res = pick(res, float2(max(star, length(p - c) - sz), 2.0));
    }
    float far = length(p - float3(0.20, 0.80, 0.03)) - 0.72;
    if (far > 0.25) return pick(res, float2(far, 3.0));
    float2 h = santaHat(onMoon(p));
    return pick(res, float2(h.x * 1.14, 2.0 + h.y));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    p.y += 0.16;
    if (id < 1.5) {
        s.albedo = mix(float3(0.52, 0.54, 0.62), float3(0.86, 0.84, 0.96), uP.x);
        s.rough = 0.55;
        float cut = smoothstep(0.26, 0.0, length((p - float3(0.40, 0.14, 0.0)).xy) - 0.60);
        s.emit = uTint * uP.x * (0.10 + 0.95 * cut * cut);
    } else if (id < 2.5) { s.albedo = float3(1.0); s.emit = float3(1.0, 0.86, 0.52) * 1.5 * uP.x; }
    else hatSurface(id - 2.0, onMoon(p), s);
}
""")

    /** A candle in a wreath. It is as tall as the battery is full. uP: x = level 0..1, y = swing of the flame, z = 0 almost out … 1 burning well */
    val CANDLE = ModelShader.model(PARTS + DECOR + """
float top() { return -0.60 + mix(0.16, 1.02, uP.x); }
float2 map(float3 p) {
    p.y += 0.06;
    float r = length(p.xz);
    float a = atan(p.z, p.x);
    float h = top();
    // Wax with runs down its side and a hollow at the wick.
    float wax = cyl(p - float3(0.0, 0.5 * (h - 0.80), 0.0), 0.5 * (h + 0.80), 0.265, 0.045);
    float n = 7.0;
    float i = floor(a / (2.0 * PI) * n + 0.5);
    float wrapped = i < 0.0 ? i + n : i;
    float b = i * 2.0 * PI / n;
    float3 q = p;
    q.xz = rot(p.xz, -b);
    float drop = (0.10 + 0.42 * hash(float2(wrapped, 5.0))) * min(1.0, (h + 0.62) / 0.55);
    float run = cone(q, float3(0.252, h - 0.03, 0.0), float3(0.262, h - drop, 0.0), 0.034, 0.047);
    wax = smin(wax, run, 0.035);
    wax = smax(wax, -(length((p - float3(0.0, h + 0.115, 0.0)) * float3(1.0, 1.25, 1.0)) - 0.205), 0.035);
    float2 res = float2(wax * 0.9, 1.0);
    res = pick(res, float2(caps(p, float3(0.0, h - 0.10, 0.0), float3(0.018, h + 0.055, 0.0), 0.014), 2.0));
    // The flame bends with the air.
    float3 f = p - float3(0.018, h + 0.045, 0.0);
    float tall = mix(0.24, 0.40, uP.z) * (1.0 + 0.05 * sin(uTime * 11.0) + 0.04 * sin(uTime * 17.3));
    float v = clamp(f.y / tall, 0.0, 1.0);
    f.x -= (uP.y + 0.030 * sin(uTime * 5.3)) * v * v;
    float wide = 0.265 * tall * pow(max(sin(PI * pow(v, 0.62)), 0.0), 0.85) * (1.0 - 0.25 * v);
    float flame = length(float3(f.x, max(max(-f.y, f.y - tall), 0.0), f.z)) - max(wide, 0.004);
    res = pick(res, float2(flame * 0.55, 3.0));
    // Wreath of fir with berries and golden balls, on a brass plate.
    float ring = length(float2(r - 0.475, (p.y + 0.665) * 1.12));
    float fir = ring - 0.135;
    if (fir < 0.14) {
        float tw = atan(p.y + 0.665, r - 0.475);
        float s1 = abs(sin(a * 23.0 + tw * 3.0));
        float s2 = abs(sin(a * 31.0 - tw * 4.0 + 1.3));
        fir = ring - 0.085 - 0.110 * pow(max(s1, s2 * 0.92), 5.0) * (0.60 + 0.40 * noise(float2(a * 9.0, tw * 3.0)));
    }
    res = pick(res, float2(fir * 0.42, 4.0));
    float m = 6.0;
    float k = floor(a / (2.0 * PI) * m + 0.5);
    q = p;
    q.xz = rot(p.xz, -k * 2.0 * PI / m);
    float ball = length(q - float3(0.560, -0.590, 0.0)) - 0.075;
    res = pick(res, float2(ball, mod(k + 12.0, 2.0) < 0.5 ? 5.0 : 6.0));
    q = p;
    k = floor(a / (2.0 * PI) * m);
    q.xz = rot(p.xz, -(k + 0.5) * 2.0 * PI / m);
    float berry = min(length(q - float3(0.500, -0.545, 0.045)), min(length(q - float3(0.535, -0.565, -0.035)), length(q - float3(0.460, -0.535, -0.025)))) - 0.036;
    res = pick(res, float2(berry, 5.0));
    float plate = smin(cyl(p + float3(0.0, 0.815, 0.0), 0.018, 0.60, 0.012), torus(p + float3(0.0, 0.795, 0.0), 0.61, 0.022), 0.03);
    return pick(res, float2(plate, 7.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    p.y += 0.06;
    float h = top();
    if (id < 1.5) {
        // The flame shines through the upper part of the wax.
        float down = h - p.y;
        s.albedo = float3(0.72, 0.045, 0.06);
        s.rough = 0.30;
        s.emit = float3(1.0, 0.24, 0.07) * (0.85 * exp(-max(down, 0.0) * 7.5) + 0.015) * (0.45 + 0.55 * uP.z);
        if (down < 0.10 && length(p.xz) < 0.20) s.emit += float3(1.0, 0.52, 0.18) * 0.55 * uP.z;
    } else if (id < 2.5) { s.albedo = float3(0.03); s.emit = float3(1.0, 0.35, 0.08) * smoothstep(h + 0.01, h + 0.06, p.y); }
    else if (id < 3.5) {
        float v = (p.y - h - 0.045) / mix(0.24, 0.40, uP.z);
        float edge = 1.0 - abs(n.z);
        float3 fire = mix(float3(1.0, 0.86, 0.42), float3(1.0, 0.46, 0.07), clamp(0.55 * edge + 0.55 * smoothstep(0.45, 1.0, v), 0.0, 1.0));
        fire = mix(float3(0.16, 0.30, 1.0), fire, smoothstep(0.0, 0.20, v));
        s.albedo = float3(0.0);
        s.metal = -1.0;
        s.emit = fire * mix(1.1, 2.6, uP.z);
    } else if (id < 4.5) {
        float r = length(float2(length(p.xz) - 0.475, p.y + 0.665));
        s.albedo = mix(float3(0.03, 0.13, 0.06), float3(0.16, 0.42, 0.17), smoothstep(0.09, 0.18, r));
        s.rough = 0.65;
        s.emit = float3(0.20, 0.11, 0.02) * max(n.y, 0.0) * uP.z * 0.35;
    } else if (id < 5.5) { s.albedo = float3(0.85, 0.04, 0.06); s.rough = 0.05; }
    else { s.albedo = GOLD; s.metal = 1.0; s.rough = 0.14; }
}
""")

    /** A present. uP: x = lid open 0..1 */
    val GIFT = ModelShader.model(PARTS + DECOR + """
float3 onLid(float3 p) {
    float3 q = p - float3(-0.60, 0.20, 0.0);
    q.xy = rot(q.xy, -0.62 * uP.x);
    return q - float3(0.60, 0.02 + 0.13 * uP.x, 0.0);
}
float2 map(float3 p) {
    p.y += 0.10;
    float3 b = p + float3(0.0, 0.28, 0.0);
    float d = box(b, float3(0.60, 0.47, 0.60), 0.025);
    d = max(d, -box(b - float3(0.0, 0.10, 0.0), float3(0.55, 0.47, 0.55), 0.01));
    float2 res = float2(d, 1.0);
    float3 q = abs(b);
    float band = min(max(q.x - 0.095, box(b, float3(0.62, 0.475, 0.612), 0.02)), max(q.z - 0.095, box(b, float3(0.612, 0.475, 0.62), 0.02)));
    res = pick(res, float2(max(band, -box(b - float3(0.0, 0.10, 0.0), float3(0.55, 0.47, 0.55), 0.01)), 2.0));
    // Light inside, once it is open.
    res = pick(res, float2(box(b + float3(0.0, 0.12, 0.0), float3(0.55, 0.30, 0.55), 0.01), 4.0));
    float3 l = onLid(p);
    float lid = box(l, float3(0.655, 0.095, 0.655), 0.025);
    res = pick(res, float2(lid, 3.0));
    q = abs(l);
    band = min(max(q.x - 0.095, box(l, float3(0.667, 0.107, 0.667), 0.02)), max(q.z - 0.095, box(l, float3(0.667, 0.107, 0.667), 0.02)));
    res = pick(res, float2(band, 2.0));
    float3 w = l - float3(0.0, 0.215, 0.0);
    if (length(w) < 1.0) {
        w.xz = rot(w.xz, 0.55);
        res = pick(res, float2(bow(w / 1.12) * 1.12, 2.0));
        w.xz = rot(w.xz, -1.35);
        res = pick(res, float2(bow((w - float3(0.0, 0.01, 0.0)) / 0.98) * 0.98, 2.0));
    }
    return res;
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    p.y += 0.10;
    if (id > 3.5) { s.albedo = float3(0.2, 0.1, 0.02); s.emit = float3(1.0, 0.72, 0.28) * 2.4 * uP.x; return; }
    if (id > 1.5 && id < 2.5) { s.albedo = GOLD; s.metal = 0.85; s.rough = 0.20; return; }
    float3 q = id > 2.5 ? onLid(p) : p;
    // Paper with snow crystals.
    float2 u = abs(n.x) > 0.6 ? q.zy : (abs(n.y) > 0.6 ? q.xz : q.xy);
    float2 c = (fract(u * 3.1 + 0.5) - 0.5) / 3.1;
    float r = length(c);
    float a = atan(c.y, c.x);
    float arm = abs(sin(a * 3.0)) * r;
    float flake = smoothstep(0.013, 0.005, arm) * step(r, 0.105);
    float twig = abs(abs(sin(a * 3.0)) * r - (r - 0.055) * 0.62);
    flake = max(flake, smoothstep(0.010, 0.004, twig) * step(0.055, r) * step(r, 0.085));
    s.albedo = mix(RED * (id > 2.5 ? 1.12 : 1.0), float3(1.0, 0.86, 0.80), flake * 0.85);
    s.rough = 0.24;
    s.emit = float3(1.0, 0.55, 0.18) * uP.x * 0.55 * (id > 2.5 ? smoothstep(-0.2, -0.9, n.y) : smoothstep(0.02, 0.20, q.y));
}
""")

    /**
     * Snow globe inside a string of lights. The snow lies as high as the battery is full.
     * uP like [ModelShader.ORB]: x = level 0..1, y = lights in place 0..1, z = lights on 0..1, w = slosh
     */
    val GLOBE = ModelShader.model(PARTS + """
const float N = 16.0;
float3 cellOf(float3 p, out float index) {
    float a = atan(p.x, p.y);
    index = floor(a / (2.0 * PI) * N + 0.5);
    index = index < 0.0 ? index + N : index;
    float3 q = p;
    q.xy = rot(p.xy, index * 2.0 * PI / N);
    return q;
}
float2 map(float3 p) {
    float2 res = float2(length(p) - 0.655, 1.0);
    float i;
    float3 q = cellOf(p, i);
    float h = hash(float2(i, 3.0));
    float open = clamp(1.0 - uP.y * 1.35 + 0.35 * h, 0.0, 1.0);
    open *= open;
    q.y -= 0.940 + open * 0.55;
    q.xz = rot(q.xz, open * 5.0 * (h - 0.5));
    q.yz = rot(q.yz, open * 6.0 * (hash(float2(i, 9.0)) - 0.5));
    // A bulb in its socket, tip outwards.
    float bulb = smin(length(q - float3(0.0, 0.005, 0.0)) - 0.078, cone(q, float3(0.0, 0.02, 0.0), float3(0.0, 0.125, 0.0), 0.066, 0.016), 0.03);
    res = pick(res, float2(bulb * 0.9, 2.0));
    res = pick(res, float2(cyl(q + float3(0.0, 0.092, 0.0), 0.038, 0.047, 0.010), 4.0));
    float wire = torusZ(p, 0.822 + 0.008 * sin(atan(p.x, p.y) * N), 0.013);
    res = pick(res, float2(wire, 4.0));
    float rim = torusZ(p, 0.700, 0.026);
    return pick(res, float2(rim, 3.0));
}
float tree(float2 q, float2 at, float high) {
    // A fir as a paper cut: three skirts, each a little wider.
    float2 c = (q - at) / high;
    float v = clamp(c.y, 0.0, 1.0);
    float wide = 0.40 * (1.0 - v) * (0.62 + 0.38 * fract(v * 3.0 + 0.02)) ;
    wide = 0.36 * (1.0 - v) + 0.10 * (1.0 - fract(v * 3.2)) * (1.0 - v);
    return max(abs(c.x) - wide, max(-c.y, c.y - 1.0)) * high;
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id > 3.5) { s.albedo = float3(0.04, 0.16, 0.08); s.rough = 0.4; return; }
    if (id > 2.5) { s.albedo = GOLD; s.metal = 1.0; s.rough = 0.12; return; }
    if (id > 1.5) {
        float i;
        cellOf(p, i);
        float turn = fract(i / N + 1.0);
        float lit = smoothstep(-0.5 / N, 0.5 / N, uP.z - turn - 0.25 / N);
        float k = mod(i, 4.0);
        float3 c = k < 0.5 ? float3(1.0, 0.10, 0.07) : (k < 1.5 ? float3(0.12, 0.90, 0.25) : (k < 2.5 ? float3(1.0, 0.66, 0.14) : float3(0.16, 0.42, 1.0)));
        float twinkle = 0.62 + 0.38 * sin(uTime * 3.1 + i * 2.4);
        s.albedo = c * 0.55;
        s.rough = 0.05;
        s.emit = c * (0.05 + lit * (0.35 + 0.95 * twinkle));
        return;
    }
    s.albedo = float3(0.015);
    s.rough = 0.015;
    float2 q = p.xy / 0.655;
    float r2 = dot(q, q);
    float deep = sqrt(max(1.0 - r2, 0.0));
    // Night sky with a warm glow behind the hills.
    float ground = mix(-1.02, 1.02, uP.x);
    float3 sky = mix(float3(0.02, 0.05, 0.16), float3(0.10, 0.17, 0.40), smoothstep(0.9, -0.8, q.y));
    float3 c = sky * (0.55 + 0.45 * deep);
    // Two rows of firs that stand in the snow.
    float hill = ground - 0.10 + 0.07 * sin(q.x * 3.1 + 1.0) - uP.w * q.x;
    for (int i = 0; i < 5; i++) {
        float k = float(i);
        float x = -0.72 + 0.36 * k + 0.05 * sin(k * 5.0);
        float d = tree(q, float2(x, hill - 0.05), 0.44 + 0.16 * hash(float2(k, 4.0)));
        float3 green = mix(float3(0.02, 0.12, 0.09), float3(0.55, 0.68, 0.80), 0.55 * smoothstep(0.25, 0.75, noise(q * 13.0 + k)) * step(0.0, q.y - hill));
        c = mix(c, green * 0.55, smoothstep(0.012, -0.012, d));
    }
    float front = ground + 0.045 * sin(q.x * 4.6 + uTime * 0.0 + 0.5) + 0.02 * sin(q.x * 11.0) + uP.w * q.x;
    float snow = smoothstep(0.014, -0.014, q.y - front);
    float depth = clamp((front - q.y) * 1.2, 0.0, 1.0);
    float3 white = mix(float3(0.62, 0.76, 1.0), float3(0.17, 0.27, 0.56), depth) * (0.80 + 0.20 * noise(q * 16.0));
    // Dark enough in the middle that white digits stand out.
    white *= mix(0.42, 1.0, smoothstep(0.10, 0.62, length(q * float2(0.85, 1.35))));
    float glint = pow(noise(q * 46.0 + 3.0), 14.0) * (0.5 + 0.5 * sin(uTime * 3.0 + q.x * 40.0));
    c = mix(c, white + glint * 1.6, snow);
    // Flakes in three depths.
    for (int l = 0; l < 3; l++) {
        float k = float(l);
        float z = 5.0 + 2.6 * k;
        float2 g = q * z + float2(0.55 * sin(uTime * 0.7 + k * 2.0 + q.y * 1.4) - uP.w * 2.0, uTime * (0.95 - 0.16 * k) + k * 7.3);
        float2 cell = floor(g);
        float2 o = float2(hash(cell + k * 17.0), hash(cell + 31.0 + k * 5.0)) * 0.6 + 0.2;
        float d = length(fract(g) - o);
        c += float3(0.85, 0.92, 1.0) * smoothstep(0.15, 0.03, d) * (0.85 - 0.2 * k) * step(0.35, hash(cell + 3.7)) * mix(0.35, 1.0, smoothstep(0.10, 0.60, length(q)));
    }
    s.emit = c * 0.95 + float3(0.35, 0.50, 0.95) * pow(1.0 - deep, 3.0) * 0.45;
}
""")

    /** Picture on a tile or coin that wears a hat. uP like [ModelShader.TILE]. */
    val TILE = ModelShader.model(PARTS + HAT + """
uniform shader uFace;
uniform float2 uFaceSize;
float3 onTile(float3 p) {
    float2 at = mix(float2(0.50, 0.70), float2(0.40, 0.66), uP.x);
    float3 q = p - float3(at, 0.02);
    q.xy = rot(q.xy, 0.50);
    return q / 0.98;
}
float2 map(float3 p) {
    float corner = mix(0.330, 0.800, uP.x);
    float d = length(max(abs(p.xy) - 0.800 + corner, 0.0)) - corner;
    float2 w = float2(d, abs(p.z) - 0.085);
    float edge = min(max(w.x, w.y), 0.0) + length(max(w, 0.0)) - 0.035;
    float far = length(p - float3(0.52, 0.90, 0.04)) - 0.66;
    if (far > 0.25) return pick(float2(edge * 0.95, 0.0), float2(far, 1.0));
    float2 h = santaHat(onTile(p));
    return pick(float2(edge * 0.95, 0.0), float2(h.x * 0.98, h.y));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id > 0.5) { hatSurface(id, onTile(p), s); return; }
    float2 uv = p.xy / 0.815;
    if (abs(n.z) > 0.75) {
        uv.x *= sign(p.z);
        float2 q = clamp(float2(0.5 + 0.5 * uv.x, 0.5 - 0.5 * uv.y), 0.004, 0.996) * uFaceSize;
        float4 c = float4(uFace.eval(q));
        float3 base = c.a > 0.01 ? c.rgb / c.a : float3(1.0);
        s.albedo = mix(mix(uTint, float3(1.0), 0.85), base, c.a);
        s.rough = 0.10;
        s.emit = s.albedo * s.albedo * 0.34;
    } else {
        s.albedo = mix(uTint, float3(0.92, 0.94, 1.0), 0.45);
        s.metal = 0.9;
        s.rough = 0.14;
    }
}
""")
}
