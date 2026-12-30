package app.islet.overlay.model

/**
 * Small objects, modelled as signed distance fields and lit like a product shot: a large soft light from
 * the upper left, a cool strip from the right and a coloured glow from below that ties them to the light
 * around the island. Rendered live, so they can turn, swing, fill up or switch off.
 *
 * Plain AGSL without Android types. One unit = the radius of a model; [uP] has its own meaning per model.
 */
object ModelShader {
    private const val HEAD = """
uniform float2 uSize;     // px
uniform float  uUnit;     // px per unit
uniform float2 uShift;    // units, position of the model
uniform float3 uTurn;     // yaw, pitch, roll
uniform float  uTime;
uniform float4 uP;
uniform float3 uTint;
uniform float  uGlow;     // 0..1 aura

const float PI = 3.14159265;
const float EXPOSURE = 0.68;

struct Surf { float3 albedo; float rough; float metal; float3 emit; };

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
float2 rot(float2 p, float a) { float c = cos(a); float s = sin(a); return float2(c * p.x - s * p.y, s * p.x + c * p.y); }
float smin(float a, float b, float k) { float h = max(k - abs(a - b), 0.0) / k; return min(a, b) - h * h * k * 0.25; }
float smax(float a, float b, float k) { return -smin(-a, -b, k); }
float box(float3 p, float3 b, float r) { float3 q = abs(p) - b + r; return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0) - r; }
float cyl(float3 p, float h, float r, float e) { float2 d = float2(length(p.xz) - r + e, abs(p.y) - h + e); return min(max(d.x, d.y), 0.0) + length(max(d, 0.0)) - e; }
float cylX(float3 p, float h, float r, float e) { return cyl(p.yxz, h, r, e); }
float cylZ(float3 p, float h, float r, float e) { return cyl(p.xzy, h, r, e); }
float caps(float3 p, float3 a, float3 b, float r) { float3 pa = p - a; float3 ba = b - a; return length(pa - ba * clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0)) - r; }
float torus(float3 p, float R, float r) { return length(float2(length(p.xz) - R, p.y)) - r; }
float torusZ(float3 p, float R, float r) { return length(float2(length(p.xy) - R, p.z)) - r; }
float ell(float3 p, float3 r) { float k0 = length(p / r); float k1 = length(p / (r * r)); return k0 * (k0 - 1.0) / max(k1, 0.0001); }
float2 pick(float2 a, float2 b) { return a.x < b.x ? a : b; }
"""

    private const val TAIL = """
float3 toObject(float3 v) {
    v.xy = rot(v.xy, -uTurn.z);
    v.yz = rot(v.yz, -uTurn.y);
    v.xz = rot(v.xz, uTurn.x);
    return v;
}
float3 toWorld(float3 v) {
    v.xz = rot(v.xz, -uTurn.x);
    v.yz = rot(v.yz, uTurn.y);
    v.xy = rot(v.xy, uTurn.z);
    return v;
}
float panel(float3 r, float3 dir, float3 side, float2 size, float soft) {
    float d = dot(r, dir);
    float3 up = cross(dir, side);
    float2 q = abs(float2(dot(r, side), dot(r, up)) / max(d, 0.05)) - size;
    return d <= 0.0 ? 0.0 : smoothstep(soft, -soft, q.x) * smoothstep(soft, -soft, q.y);
}
// The studio, as seen in a mirror.
float3 studio(float3 r, float rough) {
    float soft = 0.06 + 0.9 * rough;
    float3 e = mix(float3(0.015, 0.016, 0.022), float3(0.20, 0.21, 0.26), smoothstep(-0.7, 1.0, r.y));
    e += float3(1.00, 0.97, 0.93) * 3.0 * panel(r, normalize(float3(-0.55, 0.72, 0.55)), normalize(float3(0.72, 0.0, 0.72)), float2(0.62, 0.34), soft) / (1.0 + 1.6 * rough);
    e += float3(0.62, 0.74, 1.00) * 1.9 * panel(r, normalize(float3(0.95, 0.10, 0.18)), float3(0.0, 1.0, 0.0), float2(1.3, 0.16), soft) / (1.0 + 1.6 * rough);
    e += uTint * 1.1 * smoothstep(0.35, -0.9, r.y);
    return e;
}

half4 main(float2 coord) {
    float2 uv = float2(coord.x - 0.5 * uSize.x, 0.5 * uSize.y - coord.y) / uUnit - uShift;
    float px = 1.0 / uUnit;
    float3 ro = float3(0.0, 0.0, 6.0);
    float3 rd = normalize(float3(uv, -6.0));
    // Nothing outside this sphere.
    float b = dot(ro, rd);
    float disc = b * b - dot(ro, ro) + 2.4;
    if (disc < 0.0) return half4(0.0);
    disc = sqrt(disc);
    float t = -b - disc;
    float far = -b + disc;
    float3 o = toObject(ro);
    float3 d = toObject(rd);
    float near = 1000.0;
    float hit = 0.0;
    float id = 0.0;
    for (int i = 0; i < 72; i++) {
        float2 m = map(o + d * t);
        near = min(near, m.x);
        if (m.x < 0.0012) { hit = 1.0; id = m.y; break; }
        t += m.x * 0.88;
        if (t > far) break;
    }
    float cover = hit > 0.5 ? 1.0 : smoothstep(1.1 * px, 0.0, near);
    float3 aura = uTint * uGlow * 0.62 * exp(-max(near, 0.0) * 6.5) * smoothstep(0.0, 0.5, disc);
    float auraA = max(aura.r, max(aura.g, aura.b));
    if (cover < 0.004) return half4(half3(aura), half(auraA));

    float3 p = o + d * t;
    if (hit < 0.5) id = map(p).y;
    float2 e = float2(1.0, -1.0) * 0.0025;
    float3 nO = normalize(e.xyy * map(p + e.xyy).x + e.yyx * map(p + e.yyx).x + e.yxy * map(p + e.yxy).x + e.xxx * map(p + e.xxx).x);
    float occ = clamp(0.35 + 0.65 * map(p + nO * 0.14).x / 0.14, 0.0, 1.0);
    Surf s;
    s.albedo = float3(0.8);
    s.rough = 0.4;
    s.metal = 0.0;
    s.emit = float3(0.0);
    surface(id, p, nO, s);
    s.albedo *= s.albedo;
    s.emit *= 0.55 + 0.45 * s.emit / max(max(s.emit.r, max(s.emit.g, s.emit.b)), 0.001);
    float3 n = normalize(toWorld(nO));
    float nv = max(dot(n, -rd), 0.0);
    float fres = pow(1.0 - nv, 5.0);
    float3 key = normalize(float3(-0.55, 0.72, 0.60));
    float diff = max(dot(n, key) * 0.75 + 0.25, 0.0);
    float3 light = float3(1.0, 0.97, 0.93) * 1.25 * diff + float3(0.30, 0.34, 0.45) * (0.5 + 0.5 * n.y)
                 + float3(0.35, 0.45, 0.70) * max(dot(n, float3(0.92, 0.1, 0.38)), 0.0) + uTint * 0.45 * max(-n.y * 0.8 + 0.2, 0.0);
    float3 refl = s.metal < 0.0 ? float3(0.0) : studio(reflect(rd, n), s.rough);
    s.metal = max(s.metal, 0.0);
    float3 f0 = mix(float3(0.045), s.albedo, s.metal);
    float3 c = s.albedo * (1.0 - s.metal) * light * occ;
    c += refl * (f0 + (1.0 - f0) * fres * (1.0 - 0.7 * s.rough)) * mix(1.0, occ, 0.6);
    c += s.albedo * s.metal * 0.10 * light;
    // On the black of the island everything looks brighter than it is, so the studio is a little darker.
    c = c * EXPOSURE + s.emit;
    c = c * (2.51 * c + 0.03) / (c * (2.43 * c + 0.59) + 0.14);
    c = pow(clamp(c, 0.0, 1.0), float3(1.0 / 1.9));
    return half4(half3(c * cover + aura * (1.0 - cover)), half(max(cover, auraA)));
}
"""

    internal fun model(body: String) = HEAD + body + TAIL

    /** uP: x = light 0..1, y = switch pressed 0..1 */
    val TORCH = model("""
float2 map(float3 p) {
    float r = length(p.xz);
    float a = atan(p.z, p.x);
    // Handle with a fine diamond knurl between two smooth rings.
    float grip = smoothstep(-0.98, -0.93, p.y) * smoothstep(-0.16, -0.21, p.y);
    float knurl = 0.009 * grip * smoothstep(-0.5, 1.0, sin(a * 13.0 + p.y * 34.0) * sin(a * 13.0 - p.y * 34.0));
    float body = cyl(p + float3(0, 0.52, 0), 0.62, 0.215, 0.035) - knurl;
    body = max(body, -(torus(p + float3(0, 1.02, 0), 0.222, 0.018)));
    float neck = max(max(r - mix(0.20, 0.385, smoothstep(0.05, 0.30, p.y)), p.y - 0.34), -(p.y - 0.02)) * 0.75;
    body = smin(body, neck, 0.05);
    // Head with cooling fins and a crenellated bezel.
    float fins = 0.018 * smoothstep(0.35, 0.40, p.y) * smoothstep(0.62, 0.57, p.y) * smoothstep(-0.7, 0.8, sin(p.y * 92.0));
    float head = cyl(p - float3(0, 0.56, 0), 0.26, 0.405, 0.03) + fins;
    float crown = 0.035 * smoothstep(-0.1, 0.25, cos(a * 8.0));
    head = max(head, p.y - 0.79 - crown);
    float bowl = length(float3(p.x, (p.y - 0.86) * 0.80, p.z)) - 0.335;
    head = max(head, -bowl);
    float2 res = float2(min(body, head), 1.0);
    float led = length((p - float3(0, 0.585, 0)) * float3(1.0, 1.3, 1.0)) - 0.105;
    res = pick(res, float2(led, 3.0));
    float glass = max(abs(p.y - 0.745) - 0.012, r - 0.345);
    res = pick(res, float2(glass, 4.0 + step(0.5, 0.0)));
    float button = ell(p - float3(0, -0.02, 0.265 - 0.025 * uP.y), float3(0.085, 0.125, 0.05));
    res = pick(res, float2(button, 5.0));
    float ring = torus(p - float3(0, -0.175, 0), 0.219, 0.013);
    res = pick(res, float2(ring, 6.0));
    // The fine grooves are steeper than a distance field may be. Smaller steps don't jump over them.
    // Only close to the surface: further away the distance also shapes the glow around the torch.
    return float2(res.x - 0.38 * clamp(res.x, 0.0, 0.10), res.y);
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    float on = uP.x;
    float3 warm = float3(1.0, 0.95, 0.86);
    if (id < 1.5) {
        s.albedo = float3(0.78, 0.80, 0.86);
        s.metal = 1.0;
        s.rough = 0.22;
        if (p.y < -0.18 && p.y > -0.96) { s.albedo = float3(0.36, 0.38, 0.46); s.rough = 0.38; }
        float inside = smoothstep(0.36, 0.30, length(p.xz)) * step(0.45, p.y);
        s.emit = warm * inside * on * 2.6;
        s.emit += warm * on * 0.5 * smoothstep(0.70, 0.84, p.y);
    } else if (id < 3.5) {
        s.albedo = float3(1.0, 0.92, 0.6);
        s.emit = warm * (0.15 + 6.0 * on);
    } else if (id < 4.7) {
        float d = length(p.xz);
        s.albedo = float3(0.10, 0.12, 0.18);
        s.rough = 0.02;
        float rings = 0.75 + 0.25 * sin(d * 70.0);
        s.emit = warm * on * (3.4 * exp(-d * 5.5) + 1.15 * rings) + float3(0.10, 0.12, 0.22) * exp(-d * 6.0);
    } else if (id < 5.5) {
        s.albedo = mix(float3(0.10, 0.10, 0.13), uTint, 0.15);
        s.rough = 0.5;
        s.emit = uTint * (0.12 + 0.75 * on) * smoothstep(0.06, 0.0, abs(length(p.xy - float2(0, -0.02)) - 0.045));
    } else {
        s.albedo = uTint;
        s.metal = 0.6;
        s.rough = 0.25;
        s.emit = uTint * (0.15 + 0.85 * on);
    }
}
""")

    /** The same flashlight for a few millimetres: few, big, smooth shapes. uP.x = light 0..1 */
    val TORCH_SMALL = model("""
float2 map(float3 p) {
    float r = length(p.xz);
    float body = cyl(p + float3(0, 0.50, 0), 0.50, 0.290, 0.12);
    body = max(body, -(torus(p + float3(0, 0.80, 0), 0.312, 0.034)));
    float head = cyl(p - float3(0, 0.40, 0), 0.30, 0.50, 0.10);
    float neck = max(max(r - mix(0.275, 0.47, smoothstep(-0.10, 0.24, p.y)), p.y - 0.30), -(p.y + 0.12)) * 0.8;
    float2 res = pick(float2(body, 1.0), float2(smin(head, neck, 0.08), 2.0));
    res = pick(res, float2(torus(p - float3(0, 0.70, 0), 0.445, 0.062), 3.0));
    res = pick(res, float2(ell(p - float3(0, 0.68, 0), float3(0.41, 0.15, 0.41)), 4.0));
    return pick(res, float2(ell(p - float3(0, -0.38, 0.275), float3(0.115, 0.190, 0.065)), 5.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    float on = uP.x;
    float3 warm = float3(1.0, 0.94, 0.80);
    if (id < 1.5) {
        s.albedo = float3(0.50, 0.45, 0.92);
        s.rough = 0.32;
    } else if (id < 2.5) {
        s.albedo = float3(0.90, 0.90, 0.98);
        s.metal = 0.85;
        s.rough = 0.30;
        s.emit = warm * on * 0.35 * smoothstep(0.30, 0.72, p.y);
    } else if (id < 3.5) {
        s.albedo = float3(0.97, 0.96, 1.0);
        s.metal = 1.0;
        s.rough = 0.12;
        s.emit = warm * on * 0.8;
    } else if (id < 4.5) {
        s.albedo = float3(1.0, 0.96, 0.86);
        s.rough = 0.05;
        s.emit = warm * (0.25 + (2.2 + 2.6 * exp(-length(p.xz) * 5.0)) * on);
    } else {
        s.albedo = float3(0.97, 0.96, 1.0);
        s.rough = 0.25;
        s.emit = warm * 0.30 * on;
    }
}
""")

    /** Over-ear headphones. */
    val HEADPHONES = model("""
float2 map(float3 p) {
    p.y += 0.10;
    float3 q = float3(abs(p.x), p.yz);
    float2 arc = float2(length(p.xy - float2(0, 0.08)) - 0.74, p.z);
    float band = length(max(abs(arc) - float2(0.018, 0.085), 0.0)) - 0.028;
    band = max(band, -(p.y - 0.16));
    float pad = length(max(abs(float2(arc.x + 0.055, arc.y)) - float2(0.012, 0.06), 0.0)) - 0.035;
    pad = max(pad, -(p.y - 0.50));
    float2 res = pick(float2(band, 1.0), float2(pad, 2.0));
    float arm = box(q - float3(0.752, 0.02, 0), float3(0.028, 0.20, 0.042), 0.025);
    res = pick(res, float2(arm, 3.0));
    float3 c = q - float3(0.70, -0.27, 0);
    c.xy = rot(c.xy, 0.10);
    float cup = cylX(c - float3(0.055, 0, 0), 0.105, 0.335, 0.075);
    res = pick(res, float2(cup, 1.0));
    float plate = cylX(c - float3(0.158, 0, 0), 0.012, 0.225, 0.010);
    res = pick(res, float2(plate, 4.0));
    float cushion = length(float2(length(c.yz) - 0.225, (c.x + 0.105) * 1.05)) - 0.105;
    return pick(res, float2(cushion, 2.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id < 1.5) { s.albedo = float3(0.80, 0.82, 0.88); s.metal = 0.55; s.rough = 0.30; }
    else if (id < 2.5) { s.albedo = float3(0.075, 0.08, 0.10); s.rough = 0.75; }
    else if (id < 3.5) { s.albedo = float3(0.92, 0.93, 0.97); s.metal = 1.0; s.rough = 0.10; }
    else {
        float d = length(float2(p.y + 0.37, p.z));
        s.albedo = float3(0.55, 0.57, 0.64); s.metal = 1.0; s.rough = 0.16;
        s.emit = uTint * 1.6 * smoothstep(0.018, 0.0, abs(d - 0.150 - 0.02 * sin(uTime * 3.0)));
    }
}
""")

    /** A pair of in-ear buds. */
    val BUDS = model("""
float2 one(float3 p) {
    // Outer face looks to +z, the tip goes into the ear.
    float shell = ell(p, float3(0.37, 0.38, 0.235));
    float inner = ell(p - float3(-0.05, 0.02, -0.15), float3(0.25, 0.26, 0.24));
    float2 res = float2(smin(shell, inner, 0.12), 1.0);
    float neck = caps(p, float3(-0.07, 0.03, -0.24), float3(-0.17, 0.07, -0.44), 0.105);
    res.x = smin(res.x, neck, 0.08);
    // A fine groove separates the touch cap.
    float groove = length(float2(length(p.xy) - 0.262, p.z - 0.166)) - 0.014;
    res.x = smax(res.x, -groove, 0.012);
    float3 q = p - float3(-0.205, 0.085, -0.50);
    float tip = smax(ell(q, float3(0.19, 0.19, 0.145)), -(length(q - float3(-0.06, 0.03, -0.16)) - 0.075), 0.03);
    res = pick(res, float2(tip, 2.0));
    float led = length(p - float3(0.0, -0.315, 0.128)) - 0.020;
    return pick(res, float2(led, 3.0));
}
float2 map(float3 p) {
    float bob = 0.05 * sin(uTime * 1.7);
    float3 a = p - float3(-0.48, 0.02 + bob, 0.05);
    a.xz = rot(a.xz, -0.75);
    a.xy = rot(a.xy, 0.22);
    float3 b = p - float3(0.48, -0.02 - bob, 0.05);
    b.x = -b.x;
    b.xz = rot(b.xz, -0.75);
    b.xy = rot(b.xy, 0.22);
    return pick(one(a), one(b));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id < 1.5) { s.albedo = float3(0.93, 0.94, 0.97); s.rough = 0.13; }
    else if (id < 2.5) { s.albedo = float3(0.50, 0.53, 0.62); s.rough = 0.6; }
    else { s.albedo = uTint; s.emit = uTint * 2.0; }
}
""")

    val SPEAKER = model("""
float2 map(float3 p) {
    float r = length(p.xz);
    float a = atan(p.z, p.x);
    float body = cyl(p, 0.78, 0.60, 0.26);
    body -= 0.012 * smoothstep(0.62, 0.45, abs(p.y)) * sin(a * 34.0 + p.y * 40.0) * sin(a * 34.0 - p.y * 40.0) * step(0.4, r);
    float2 res = float2(body * 0.85, 1.0);
    float top = cyl(p - float3(0, 0.775, 0), 0.02, 0.36, 0.015);
    return pick(res, float2(top, 2.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id < 1.5) { s.albedo = float3(0.23, 0.24, 0.29); s.rough = 0.8; }
    else {
        float2 q = p.xz;
        float a = atan(q.y, q.x) + uTime * 1.6;
        float d = length(q);
        s.albedo = float3(0.03); s.rough = 0.05;
        s.emit = (mix(uTint, float3(1.0), 0.35 + 0.35 * sin(a * 2.0)) * 1.8) * exp(-pow((d - 0.20 - 0.03 * sin(a * 3.0 + uTime)) * 9.0, 2.0));
    }
}
""")

    val WATCH = model("""
float2 map(float3 p) {
    float puck = ell(p, float3(0.56, 0.56, 0.23));
    puck = smax(puck, abs(p.z) - 0.17, 0.10);
    float2 res = float2(puck, 1.0);
    float glass = max(ell(p - float3(0, 0, 0.015), float3(0.535, 0.535, 0.235)), 0.095 - p.z);
    res = pick(res, float2(glass, 2.0));
    float crown = cylX(p - float3(0.585, 0.0, 0), 0.045, 0.075, 0.02);
    res = pick(res, float2(crown, 3.0));
    float3 q = float3(p.x, abs(p.y) - 0.42, p.z);
    q.z += 0.62 * q.y * q.y + 0.02;
    float strap = box(q - float3(0, 0.34, -0.06), float3(0.29 - 0.07 * smoothstep(0.0, 0.8, q.y), 0.38, 0.045), 0.04) * 0.75;
    return pick(res, float2(strap, 4.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id < 1.5 || (id > 2.5 && id < 3.5)) { s.albedo = float3(0.86, 0.86, 0.90); s.metal = 1.0; s.rough = 0.12; }
    else if (id < 2.5) {
        float d = length(p.xy);
        float a = atan(p.x, p.y);
        s.albedo = float3(0.01); s.rough = 0.03;
        float ring = smoothstep(0.022, 0.0, abs(d - 0.40) - 0.012) * step(a / (2.0 * PI) + 0.5, uP.x);
        float hand = smoothstep(0.016, 0.004, abs(rot(p.xy, uTime * 0.5).x)) * step(0.0, rot(p.xy, uTime * 0.5).y) * step(d, 0.27);
        s.emit = uTint * 1.7 * ring + float3(1.0) * hand + float3(1.0) * smoothstep(0.035, 0.02, d);
    } else { s.albedo = float3(0.17, 0.18, 0.23); s.rough = 0.65; }
}
""")

    /** Fastback; the nose points to +x. uP: x = brake lights 0..1, y = headlights 0..1, z = wheel turn (rad), w = indicator (sign) */
    val CAR = model("""
float2 map(float3 p) {
    float3 b = p;
    b.z *= 1.0 + 0.16 * smoothstep(0.55, 1.0, abs(p.x));
    b.y += 0.045 * smoothstep(0.35, 0.95, p.x);
    float body = box(b - float3(0, -0.035, 0), float3(0.95, 0.150, 0.425), 0.115);
    float cabin = ell(p - float3(-0.10, 0.075, 0), float3(0.70, 0.305, 0.345));
    cabin = max(cabin, -p.y);
    float shell = smin(body, cabin, 0.075);
    float3 w = float3(abs(p.x + 0.015) - 0.575, p.y + 0.150, abs(p.z) - 0.385);
    shell = smax(shell, -cylZ(w, 0.13, 0.205, 0.02), 0.02);
    // Crease along the flank and a cut under the tail.
    shell += 0.010 * smoothstep(0.018, 0.0, abs(p.y - 0.035)) * smoothstep(0.30, 0.40, abs(p.z));
    float2 res = float2(shell, 1.0);
    float lip = box(p - float3(-0.885, 0.128, 0), float3(0.050, 0.011, 0.335), 0.010);
    res = pick(res, float2(lip, 7.0));
    float under = box(p - float3(-0.02, -0.195, 0), float3(0.86, 0.030, 0.36), 0.025);
    res = pick(res, float2(under, 7.0));
    float tyre = cylZ(w, 0.070, 0.170, 0.035);
    res = pick(res, float2(tyre, 3.0));
    float rim = cylZ(w - float3(0, 0, 0.022), 0.056, 0.118, 0.012);
    return pick(res, float2(rim, 4.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id < 1.5) {
        s.albedo = mix(uTint, float3(0.80, 0.86, 1.0), 0.18);
        s.metal = 0.50; s.rough = 0.11;
        // Glass roof from windscreen to tail, held by a thin body line.
        float glass = smoothstep(0.165, 0.185, p.y) * (1.0 - 0.0 * p.x);
        float pillar = smoothstep(0.016, 0.006, abs(abs(p.x + 0.10) - 0.20)) * smoothstep(0.24, 0.30, abs(p.z));
        s.albedo = mix(s.albedo, float3(0.030, 0.036, 0.055), glass * (1.0 - pillar));
        s.metal = mix(s.metal, 0.0, glass);
        s.rough = mix(s.rough, 0.02, glass);
        float rear = step(p.x, -0.80);
        float bar = smoothstep(0.024, 0.014, abs(p.y - 0.045)) * smoothstep(0.385, 0.365, abs(p.z)) * rear;
        float corner = smoothstep(0.050, 0.036, abs(p.y - 0.045)) * smoothstep(0.26, 0.30, abs(p.z)) * smoothstep(0.42, 0.40, abs(p.z)) * rear;
        float tail = max(bar, corner);
        s.albedo = mix(s.albedo, float3(0.12, 0.0, 0.01), tail);
        s.emit += float3(1.0, 0.045, 0.06) * tail * (0.95 + 2.6 * uP.x);
        float blink = corner * step(0.02, p.z * uP.w) * step(0.5, fract(uTime * 1.5));
        s.emit = mix(s.emit, float3(1.0, 0.42, 0.03) * 3.2, blink);
        float plate = smoothstep(0.012, 0.004, abs(p.y + 0.055) - 0.030) * smoothstep(0.012, 0.004, abs(p.z) - 0.115) * rear;
        s.albedo = mix(s.albedo, float3(0.86, 0.88, 0.92), plate);
        s.metal *= 1.0 - plate;
        float front = step(0.80, p.x);
        float lamp = smoothstep(0.028, 0.016, abs(p.y - 0.020)) * smoothstep(0.17, 0.21, abs(p.z)) * smoothstep(0.40, 0.38, abs(p.z)) * front;
        s.emit += float3(0.93, 0.97, 1.0) * lamp * (0.6 + 2.6 * uP.y);
    }
    else if (id < 3.5) { s.albedo = float3(0.09); s.rough = 0.75; }
    else if (id < 4.5) {
        float2 q = float2(abs(p.x + 0.015) - 0.575, p.y + 0.150);
        q.x *= sign(p.x + 0.015);
        float a = atan(q.y, q.x) + uP.z;
        float spoke = smoothstep(-0.25, 0.25, cos(a * 5.0)) * smoothstep(0.020, 0.035, length(q));
        s.albedo = mix(float3(0.12, 0.13, 0.16), float3(0.92, 0.93, 0.97), spoke);
        s.metal = 0.9; s.rough = 0.18;
    } else { s.albedo = float3(0.10, 0.11, 0.14); s.rough = 0.35; s.metal = 0.3; }
}
""")

    /** The same car with a lit sign on its roof. */
    val TAXI = CAR
        .replace("    float rim = cylZ(", "    res = pick(res, float2(box(p - float3(-0.08, 0.430, 0), float3(0.075, 0.052, 0.170), 0.030), 9.0));\n    float rim = cylZ(")
        .replace("    } else { s.albedo = float3(0.10, 0.11, 0.14); s.rough = 0.35; s.metal = 0.3; }", "    } else if (id > 8.5) { s.albedo = float3(1.0, 0.86, 0.35); s.emit = float3(1.0, 0.78, 0.22) * 1.5; }\n    else { s.albedo = float3(0.10, 0.11, 0.14); s.rough = 0.35; s.metal = 0.3; }")

    /** Metro train; the nose points to +x. uP: x = doors lit 0..1, y = headlights 0..1 */
    val TRAIN = model("""
float2 map(float3 p) {
    float3 b = p;
    b.y -= 0.02;
    // Slightly slanted ends and a rounded roof.
    float end = 1.150 - 0.10 * smoothstep(0.0, 0.45, b.y);
    float2 q = abs(float2(b.y - 0.02, b.z)) - float2(0.365, 0.320) + 0.105;
    float profile = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.105;
    float body = smax(profile, abs(b.x) - end, 0.10);
    // Joint between two cars.
    body = max(body, 0.022 - abs(b.x - 0.10));
    float2 res = float2(body * 0.92, 1.0);
    float bellow = max(profile + 0.045, abs(b.x - 0.10) - 0.05);
    res = pick(res, float2(bellow, 3.0));
    float3 w = float3(abs(abs(p.x - 0.10) - 0.62) - 0.13, p.y + 0.400, abs(p.z) - 0.230);
    res = pick(res, float2(cylZ(w, 0.045, 0.085, 0.012), 4.0));
    float skirt = box(p - float3(0, -0.365, 0), float3(1.04, 0.045, 0.255), 0.02);
    res = pick(res, float2(skirt, 3.0));
    float unit = box(p - float3(-0.45, 0.415, 0), float3(0.26, 0.030, 0.190), 0.02);
    return pick(res, float2(unit, 3.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id > 3.5) { s.albedo = float3(0.55, 0.57, 0.62); s.metal = 1.0; s.rough = 0.25; return; }
    if (id > 2.5) { s.albedo = float3(0.10, 0.11, 0.14); s.rough = 0.5; return; }
    s.albedo = float3(0.90, 0.92, 0.96); s.metal = 0.35; s.rough = 0.16;
    float side = smoothstep(0.55, 0.80, abs(n.z));
    float ends = smoothstep(0.55, 0.80, abs(n.x));
    // Colour of the line: belt below the windows and the whole front.
    float belt = smoothstep(0.012, 0.0, abs(p.y + 0.150) - 0.060);
    s.albedo = mix(s.albedo, uTint, max(belt * side, ends * smoothstep(-0.05, -0.09, p.y)));
    float x = p.x - 0.10;
    float band = smoothstep(0.010, 0.0, abs(p.y - 0.085) - 0.115);
    float cellX = abs(fract(x * 3.1 + 0.5) - 0.5) / 3.1;
    float window = band * smoothstep(0.006, -0.006, cellX - 0.128) * side;
    float door = smoothstep(0.008, -0.004, abs(abs(x) - 0.56) - 0.088) * smoothstep(0.010, 0.0, abs(p.y - 0.005) - 0.245) * side;
    float inside = 0.72 + 0.28 * sin(floor(x * 3.1 + 0.5) * 5.1);
    float3 warm = float3(1.0, 0.86, 0.62);
    s.albedo = mix(s.albedo, float3(0.03), window);
    s.emit += warm * window * inside * 1.05;
    s.albedo = mix(s.albedo, mix(uTint, float3(0.92), 0.25), door * (1.0 - window) * 0.75);
    s.emit += float3(1.0) * door * uP.x * 0.35;
    // Ends: dark glass, a lit destination sign, lights.
    float glass = smoothstep(0.012, 0.0, abs(p.y - 0.100) - 0.120) * smoothstep(0.012, 0.0, abs(p.z) - 0.245) * ends;
    s.albedo = mix(s.albedo, float3(0.020, 0.024, 0.035), glass);
    s.rough = mix(s.rough, 0.03, glass);
    float sign = smoothstep(0.010, 0.0, abs(p.y - 0.275) - 0.034) * smoothstep(0.010, 0.0, abs(p.z) - 0.175) * ends;
    float text = step(0.32, fract(p.z * 21.0)) * step(abs(p.y - 0.275), 0.018);
    s.albedo = mix(s.albedo, float3(0.01), sign);
    s.emit += float3(1.0, 0.62, 0.10) * sign * text * 1.7;
    float lamp = smoothstep(0.044, 0.034, length(float2(abs(p.z) - 0.215, p.y + 0.170))) * ends;
    float halo = smoothstep(0.016, 0.0, abs(p.y + 0.170) - 0.010) * smoothstep(0.19, 0.17, abs(p.z)) * ends;
    float light = clamp(lamp + halo * step(p.x, 0.0), 0.0, 1.0);
    s.albedo = mix(s.albedo, float3(0.02), light);
    s.metal *= 1.0 - light;
    s.emit += (p.x < 0.0 ? float3(1.0, 0.03, 0.04) * (lamp * 1.25 + halo * 0.75) : float3(0.95, 0.98, 1.0) * lamp * (0.6 + 2.6 * uP.y));
}
""")

    /** City bus: one piece, on tyres. */
    val BUS = TRAIN
        .replace("    body = max(body, 0.022 - abs(b.x - 0.10));\n", "")
        .replace("    float bellow = max(profile + 0.045, abs(b.x - 0.10) - 0.05);\n    res = pick(res, float2(bellow, 3.0));\n", "")
        .replace("float3 w = float3(abs(abs(p.x - 0.10) - 0.62) - 0.13, p.y + 0.400, abs(p.z) - 0.230);", "float3 w = float3(abs(p.x) - 0.70, p.y + 0.345, abs(p.z) - 0.255);")
        .replace("res = pick(res, float2(cylZ(w, 0.045, 0.085, 0.012), 4.0));", "res = pick(res, float2(cylZ(w, 0.070, 0.130, 0.025), 3.0));\n    res = pick(res, float2(cylZ(w - float3(0, 0, 0.022), 0.054, 0.078, 0.010), 4.0));")

    /** Navigation arrow lying in the air above the way. */
    val PUCK = model("""
float seg(float2 p, float2 a, float2 b) { float2 pa = p - a; float2 ba = b - a; return length(pa - ba * clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0)); }
float2 map(float3 p) {
    float2 q = float2(abs(p.x), p.y);
    float2 a = float2(0.0, 0.92);
    float2 b = float2(0.66, -0.74);
    float2 c = float2(0.0, -0.40);
    float d = min(seg(q, a, b), seg(q, b, c));
    float2 e1 = b - a;
    float2 e2 = c - b;
    float inside = (e1.x * (q.y - a.y) - e1.y * (q.x - a.x) < 0.0 && e2.x * (q.y - b.y) - e2.y * (q.x - b.x) < 0.0) ? 1.0 : 0.0;
    d = inside > 0.5 ? -d : d;
    // Raised along the spine like a folded sheet.
    float spine = 0.150 * smoothstep(0.62, 0.0, q.x);
    float2 w = float2(d + 0.05, abs(p.z - spine * 0.5) - 0.045 - spine * 0.45);
    return float2((min(max(w.x, w.y), 0.0) + length(max(w, 0.0)) - 0.060) * 0.72, 1.0);
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    s.albedo = mix(uTint, float3(1.0), 0.18 + 0.20 * smoothstep(0.0, 0.5, n.x));
    s.metal = 0.30; s.rough = 0.14;
    s.emit = uTint * (0.06 + 0.10 * uP.x);
}
""")

    /** uP: x = 0 ringing … 1 silenced (strike bar), y = clapper swing (rad) */
    val BELL = model("""
float2 map(float3 p) {
    p.y -= 0.06;
    float y = p.y;
    float r = length(p.xz);
    float prof = 0.30 + 0.145 * smoothstep(0.55, -0.10, y) + 0.27 * pow(smoothstep(0.05, -0.56, y), 2.2);
    float dome = sqrt(max(1.0 - pow(max(y - 0.25, 0.0) / 0.40, 2.0), 0.0));
    float outer = max((r - prof * dome) * 0.62, abs(y - 0.045) - 0.60);
    float inner = max((r - (prof - 0.055) * dome) * 0.62, -(y + 0.70));
    float shell = max(outer, -max(inner, y - 0.45));
    float lip = torus(p - float3(0, -0.535, 0), 0.685, 0.050);
    float2 res = float2(smin(shell, lip, 0.05), 1.0);
    float loop = torusZ(p - float3(0, 0.735, 0), 0.105, 0.040);
    res = pick(res, float2(loop, 1.0));
    float3 q = p - float3(0, 0.40, 0);
    q.xy = rot(q.xy, uP.y);
    res = pick(res, float2(length(q + float3(0, 1.10, 0)) - 0.165, 2.0));
    // Strike bar, drawn from the top left to the bottom right.
    float len = 2.05 * uP.x;
    float3 a = float3(-0.76, 0.86, 0.62);
    float3 dir = normalize(float3(1.52, -1.66, 0.0));
    float bar = uP.x > 0.01 ? caps(p, a, a + dir * len, 0.070) : 10.0;
    return pick(res, float2(bar, 3.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    float3 gold = float3(1.00, 0.72, 0.30);
    float3 mute = float3(0.62, 0.64, 0.72);
    s.albedo = mix(gold, mute, uP.x);
    s.metal = 1.0;
    s.rough = 0.16;
    if (id > 1.5 && id < 2.5) { s.albedo *= 0.8; s.rough = 0.25; }
    if (id > 2.5) { s.albedo = float3(1.0, 0.20, 0.18); s.metal = 0.0; s.rough = 0.25; s.emit = float3(1.0, 0.10, 0.10) * 0.75; }
}
""")

    /** Phone that shakes for "vibrate". */
    val PHONE = model("""
float2 map(float3 p) {
    float body = box(p, float3(0.44, 0.90, 0.065), 0.060);
    body = max(body, -box(p, float3(0.6, 1.2, 0.2), 0.0) * 0.0 + body);
    float2 res = float2(body, 1.0);
    float screen = box(p - float3(0, 0, 0.055), float3(0.405, 0.862, 0.014), 0.012);
    res = pick(res, float2(screen, 2.0));
    float bar = box(p - float3(0, 0.55, -0.085), float3(0.36, 0.095, 0.035), 0.034);
    return pick(res, float2(bar, 3.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id < 1.5) { s.albedo = float3(0.80, 0.82, 0.90); s.metal = 0.9; s.rough = 0.14; }
    else if (id < 2.5) {
        s.albedo = float3(0.01); s.rough = 0.04;
        float r = length(p.xy);
        float w = exp(-pow((r - fract(uTime * 0.9) * 0.95) * 11.0, 2.0)) * (1.0 - fract(uTime * 0.9));
        float edge = smoothstep(0.012, 0.0, abs(length(max(abs(p.xy) - float2(0.30, 0.76), 0.0)) - 0.085));
        s.emit = uTint * (0.28 + 1.7 * w) * (0.55 + 0.45 * p.y) + 0.0 * edge;
        s.emit *= smoothstep(0.060, 0.045, length((p.xy - float2(0, 0.76)) * float2(0.55, 1.0)) - 0.0) > 0.5 ? 0.0 : 1.0;
    } else { s.albedo = float3(0.10); s.metal = 0.8; s.rough = 0.1; }
}
""")

    /** uP: x = 1 on … 0 off */
    val MOON = model("""
float2 map(float3 p) {
    float ball = ell(p, float3(0.86, 0.86, 0.50));
    float bite = length((p - float3(0.40, 0.20, 0.0)).xy) - 0.66;
    float dents = 0.018 * smoothstep(0.55, 0.85, noise(p.xy * 4.2 + p.z * 3.0 + 7.0)) + 0.007 * noise(p.yx * 13.0 + p.z * 9.0);
    float2 res = float2(smax(ball + dents, -bite, 0.09) * 0.80, 1.0);
    for (int i = 0; i < 3; i++) {
        float k = float(i);
        float a = uTime * (0.55 + 0.17 * k) + k * 2.2;
        float3 c = float3(0.34 + 0.24 * k - 0.10 * k * k + 0.07 * cos(a), 0.52 - 0.44 * k + 0.12 * k * k + 0.07 * sin(a * 1.3), 0.12 * sin(a));
        float3 q = abs(p - c);
        float sz = (0.185 - 0.045 * k) * uP.x;
        float star = (pow(q.x + 0.0001, 0.62) + pow(q.y + 0.0001, 0.62) + pow(q.z + 0.0001, 0.62) - pow(max(sz, 0.001), 0.62)) * 0.10;
        res = pick(res, float2(max(star, length(p - c) - sz), 2.0));
    }
    return res;
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id < 1.5) {
        s.albedo = mix(float3(0.52, 0.54, 0.62), float3(0.80, 0.80, 1.0), uP.x);
        s.rough = 0.55;
        float cut = smoothstep(0.26, 0.0, length((p - float3(0.40, 0.20, 0.0)).xy) - 0.66);
        s.emit = uTint * uP.x * (0.10 + 0.95 * cut * cut);
    } else { s.albedo = float3(1.0); s.emit = float3(1.0, 0.93, 0.72) * 1.5 * uP.x; }
}
""")

    val PLANE = model("""
float2 map(float3 p) {
    // Nose points to +x.
    float t = clamp((p.x + 0.95) / 1.9, 0.0, 1.0);
    float rad = 0.165 * smoothstep(-0.10, 0.42, t) * sqrt(max(1.0 - pow(max(t - 0.78, 0.0) / 0.225, 2.0), 0.0)) + 0.004;
    float lift = 0.07 * smoothstep(0.40, 0.0, t);
    float fus = max(length(float2(p.y - lift, p.z)) - rad, abs(p.x) - 0.95) * 0.55;
    float2 res = float2(fus, 1.0);
    float3 q = float3(p.x, p.y, abs(p.z));
    float sweep = q.x - 0.16 + 0.62 * q.z;
    float chord = mix(0.27, 0.10, clamp(q.z / 0.98, 0.0, 1.0));
    float wing = max(max(abs(sweep) - chord, abs(q.y + 0.045 - 0.10 * q.z) - 0.028 * (1.15 - q.z)), q.z - 0.98) * 0.62;
    res = pick(res, float2(wing - 0.004, 2.0));
    float ts = q.x + 0.76 + 0.60 * q.z;
    float tail = max(max(abs(ts) - mix(0.13, 0.06, q.z / 0.40), abs(q.y - 0.10) - 0.018), q.z - 0.40) * 0.62;
    res = pick(res, float2(tail - 0.004, 2.0));
    float fx = p.x + 0.74 + 0.70 * (p.y - 0.10);
    float fin = max(max(abs(fx) - mix(0.17, 0.07, clamp((p.y - 0.1) / 0.42, 0.0, 1.0)), abs(p.z) - 0.018), max(p.y - 0.52, 0.02 - p.y)) * 0.62;
    res = pick(res, float2(fin - 0.004, 3.0));
    float3 e = q - float3(0.10, -0.135, 0.36);
    res = pick(res, float2(cylX(e, 0.155, 0.072, 0.03), 4.0));
    return res;
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    s.albedo = float3(0.93, 0.94, 0.97);
    s.rough = 0.16;
    if (id < 1.5) {
        float win = smoothstep(0.022, 0.012, abs(p.y - 0.035)) * smoothstep(0.5, 0.7, sin(p.x * 62.0)) * step(-0.5, p.x) * step(p.x, 0.58);
        float cock = smoothstep(0.02, 0.0, abs(p.y - 0.075) - 0.03) * step(0.66, p.x) * step(p.x, 0.80);
        s.albedo = mix(s.albedo, float3(0.04, 0.05, 0.09), max(win, cock));
        s.albedo = mix(s.albedo, uTint, smoothstep(-0.02, -0.05, p.y));
    } else if (id > 2.5 && id < 3.5) { s.albedo = uTint; s.emit = uTint * 0.25; }
    else if (id > 3.5) { s.albedo = float3(0.70, 0.72, 0.78); s.metal = 1.0; s.emit = float3(1.0, 0.55, 0.2) * 1.4 * smoothstep(-0.03, -0.055, p.x); }
}
""")

    /** Glass cell with glowing liquid. uP: x = level 0..1, y = slosh angle, z = charging 0..1 */
    val CELL = model("""
float2 map(float3 p) {
    float glass = cylX(p, 0.80, 0.42, 0.17);
    float2 res = float2(abs(glass + 0.022) - 0.012, 1.0);
    float band = max(cylX(p, 0.835, 0.445, 0.17), 0.70 - abs(p.x));
    res = pick(res, float2(band, 2.0));
    float tip = cylX(p - float3(0.885, 0, 0), 0.065, 0.175, 0.045);
    return pick(res, float2(tip, 2.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id > 1.5) { s.albedo = float3(0.86, 0.88, 0.94); s.metal = 1.0; s.rough = 0.14; return; }
    s.albedo = float3(0.02);
    s.rough = 0.02;
    // Liquid seen through the glass.
    float edge = mix(-0.74, 0.74, uP.x);
    float wave = 0.045 * sin(p.y * 7.0 + uTime * 4.2) + 0.030 * sin(p.z * 9.0 - uTime * 3.1) + uP.y * p.y;
    float x = p.x + wave;
    float fill = smoothstep(edge + 0.012, edge - 0.012, x);
    float crest = exp(-abs(x - edge) * 26.0) * step(0.01, uP.x);
    float bub = 0.0;
    for (int i = 0; i < 5; i++) {
        float k = float(i);
        float f = fract(uTime * (0.23 + 0.05 * k) + k * 0.37);
        float2 c = float2(mix(-0.72, edge, f), 0.24 * sin(k * 2.4 + f * 4.0));
        float d = length(p.xy - c) - 0.030 - 0.010 * sin(k * 3.0);
        bub += smoothstep(0.012, -0.012, abs(d) - 0.004) * (1.0 - f) * uP.z;
    }
    float deep = 0.45 + 0.55 * smoothstep(-0.42, 0.42, p.y);
    float flow = 0.75 + 0.25 * noise(float2(p.x * 5.0 - uTime * 2.2 * uP.z, p.y * 6.0));
    s.emit = uTint * fill * deep * flow * 1.25 + mix(uTint, float3(1.0), 0.6) * (crest * 1.1 + bub * 0.8 * fill);
}
""")

    /** Payment card. uP: x = check mark 0..1 */
    val CARD = model("""
float2 map(float3 p) {
    float card = box(p, float3(0.92, 0.58, 0.028), 0.026);
    float corner = length(max(abs(p.xy) - float2(0.92, 0.58) + 0.11, 0.0)) - 0.11;
    float2 res = float2(smax(card, corner, 0.02), 1.0);
    float chip = box(p - float3(-0.56, 0.08, 0.028), float3(0.135, 0.105, 0.010), 0.010);
    return pick(res, float2(chip, 2.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id > 1.5) {
        float2 q = (p.xy - float2(-0.56, 0.08)) * 26.0;
        s.albedo = float3(1.0, 0.80, 0.42) * (0.72 + 0.28 * step(0.18, abs(fract(q.x) - 0.5)) * step(0.18, abs(fract(q.y) - 0.5)));
        s.metal = 1.0; s.rough = 0.2;
        return;
    }
    float n1 = noise(p.xy * 1.6 + 3.0);
    float sheen = 0.5 + 0.5 * sin(p.x * 2.6 + p.y * 3.4 + uTurn.x * 3.0 + n1 * 4.0);
    s.albedo = mix(float3(0.07, 0.16, 0.75), float3(0.50, 0.20, 0.95), sheen);
    s.albedo = mix(s.albedo, float3(0.10, 0.62, 0.98), 0.6 * smoothstep(0.55, 1.0, n1));
    s.metal = 0.35;
    s.rough = 0.14;
    if (p.z > 0.0) {
        float w = 0.0;
        for (int i = 0; i < 3; i++) {
            float2 q = p.xy - float2(-0.36, 0.08);
            float r = 0.07 + 0.055 * float(i);
            w += smoothstep(0.016, 0.004, abs(length(q) - r)) * smoothstep(0.55, 0.75, normalize(q + 0.0001).x);
        }
        for (int i = 0; i < 4; i++) {
            float2 q = abs(p.xy - float2(-0.58 + 0.30 * float(i), -0.32)) - float2(0.09, 0.0);
            w += smoothstep(0.034, 0.022, length(max(q, 0.0))) * 0.8;
        }
        s.albedo = mix(s.albedo, float3(1.0), clamp(w, 0.0, 1.0));
        s.emit = float3(0.35) * w;
    } else if (abs(p.y - 0.26) < 0.11) { s.albedo = float3(0.02); s.metal = 0.0; }
}
""")

    /** Two linked rings for the hotspot. */
    val LINKS = model("""
float link(float3 p) {
    p.x -= clamp(p.x, -0.20, 0.20);
    return torusZ(p, 0.29, 0.088);
}
float2 map(float3 p) {
    p.xy = rot(p.xy, 0.72);
    float3 a = p - float3(-0.37, 0, 0);
    a.yz = rot(a.yz, 0.52);
    float3 b = p - float3(0.37, 0, 0);
    b.yz = rot(b.yz, -0.52);
    return pick(float2(link(a), 1.0), float2(link(b), 2.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    s.metal = 0.9; s.rough = 0.13;
    s.albedo = id < 1.5 ? mix(uTint, float3(1.0), 0.25) : float3(0.90, 0.92, 0.97);
    float w = exp(-pow((fract(uTime * 0.6) * 3.0 - 1.5 - p.x - p.y) * 3.5, 2.0));
    s.emit = uTint * w * 0.9;
}
""")

    /** Radio waves. uP: x = strength 0..1, y = strike bar 0..1 */
    val WAVES = model("""
float arcs(float3 p, float R) {
    float2 q = float2(abs(p.x), p.y);
    float a = 0.80;
    float2 e = float2(sin(a), cos(a)) * R;
    float side = cos(a) * q.x - sin(a) * q.y;
    float d = side > 0.0 ? length(q - e) : abs(length(q) - R);
    return length(float2(max(d - 0.045, 0.0), max(abs(p.z) - 0.05, 0.0))) - 0.050;
}
float2 map(float3 p) {
    p.y += 0.62;
    float2 res = float2(ell(p - float3(0, 0.02, 0), float3(0.135, 0.135, 0.115)), 1.0);
    res = pick(res, float2(arcs(p, 0.47), 2.0));
    res = pick(res, float2(arcs(p, 0.82), 3.0));
    res = pick(res, float2(arcs(p, 1.17), 4.0));
    float3 a = float3(-0.72, 1.32, 0.24);
    float bar = uP.y > 0.01 ? caps(p, a, a + normalize(float3(1.44, -1.42, 0.0)) * 2.0 * uP.y, 0.072) : 10.0;
    return pick(res, float2(bar, 6.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id > 5.5) { s.albedo = float3(1.0, 0.22, 0.18); s.rough = 0.25; s.emit = float3(1.0, 0.10, 0.10) * 0.75; return; }
    float lit = smoothstep((id - 1.2) * 0.25, (id - 0.8) * 0.25, uP.x + 0.02);
    s.albedo = mix(float3(0.34, 0.35, 0.42), mix(uTint, float3(1.0), 0.45), lit);
    s.rough = 0.18; s.metal = 0.25;
    s.emit = uTint * lit * (0.25 + 0.35 * pow(0.5 + 0.5 * sin(uTime * 5.0 - id * 1.3), 4.0));
}
""")

    /** Twin-bell alarm clock. uP: x = hammer -1..1 */
    val ALARM = model("""
float2 map(float3 p) {
    p.y += 0.06;
    float2 res = float2(cylZ(p, 0.21, 0.62, 0.09), 1.0);
    float dial = cylZ(p - float3(0, 0, 0.205), 0.016, 0.515, 0.010);
    res = pick(res, float2(dial, 2.0));
    float3 q = float3(abs(p.x), p.yz);
    float3 b = q - float3(0.415, 0.60, 0);
    b.xy = rot(b.xy, 0.62);
    float bell = max(abs(length(b) - 0.255) - 0.022, -b.y - 0.02);
    res = pick(res, float2(bell, 3.0));
    res = pick(res, float2(caps(b, float3(0, 0.2, 0), float3(0, 0.30, 0), 0.036), 3.0));
    res = pick(res, float2(caps(q, float3(0.36, -0.50, 0), float3(0.50, -0.76, 0), 0.055), 3.0));
    float3 h = p - float3(0, 0.60, 0);
    h.xy = rot(h.xy, uP.x * 0.42);
    float hammer = min(caps(h, float3(0), float3(0, 0.26, 0), 0.026), caps(h, float3(-0.07, 0.27, 0), float3(0.07, 0.27, 0), 0.058));
    return pick(res, float2(hammer, 4.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id < 1.5) { s.albedo = uTint; s.metal = 0.45; s.rough = 0.16; }
    else if (id < 2.5) {
        float2 q = p.xy + float2(0, 0.06);
        float d = length(q);
        float a = atan(q.x, q.y);
        s.albedo = float3(0.97, 0.96, 0.93); s.rough = 0.25;
        float tick = smoothstep(0.03, 0.015, abs(fract(a / (2.0 * PI) * 12.0 + 0.5) - 0.5) * d) * smoothstep(0.02, 0.0, abs(d - 0.42) - 0.035);
        float2 m = rot(q, uTime * 1.4);
        float2 hr = rot(q, 1.0 + uTime * 0.12);
        float hands = max(smoothstep(0.022, 0.012, abs(m.x)) * step(-0.05, m.y) * step(m.y, 0.38), smoothstep(0.030, 0.018, abs(hr.x)) * step(-0.05, hr.y) * step(hr.y, 0.25));
        s.albedo = mix(s.albedo, float3(0.07, 0.07, 0.10), max(max(tick, hands), smoothstep(0.050, 0.035, d)));
    } else { s.albedo = float3(0.95, 0.90, 0.82); s.metal = 1.0; s.rough = 0.12; }
}
""")

    /** Bolt. uP: x = energy pulse 0..1 */
    val BOLT = model("""
float seg(float2 p, float2 a, float2 b) { float2 pa = p - a; float2 ba = b - a; return length(pa - ba * clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0)); }
float cross2(float2 a, float2 b) { return a.x * b.y - a.y * b.x; }
float tri(float2 p, float2 a, float2 b, float2 c) {
    float d = min(seg(p, a, b), min(seg(p, b, c), seg(p, c, a)));
    float s1 = cross2(b - a, p - a);
    float s2 = cross2(c - b, p - b);
    float s3 = cross2(a - c, p - c);
    float inside = (s1 >= 0.0 && s2 >= 0.0 && s3 >= 0.0) || (s1 <= 0.0 && s2 <= 0.0 && s3 <= 0.0) ? 1.0 : 0.0;
    return inside > 0.5 ? -d : d;
}
float2 map(float3 p) {
    float a = tri(p.xy, float2(0.22, 0.95), float2(-0.52, -0.10), float2(0.10, -0.02));
    float b = tri(p.xy, float2(-0.22, -0.95), float2(0.52, 0.10), float2(-0.10, 0.02));
    float d = min(a, b);
    float2 w = float2(d - 0.01, abs(p.z) - 0.07 + 0.05 * smoothstep(-0.16, 0.02, d));
    return float2((min(max(w.x, w.y), 0.0) + length(max(w, 0.0)) - 0.08) * 0.8, 1.0);
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    s.albedo = mix(uTint, float3(1.0), 0.22);
    s.metal = 0.55; s.rough = 0.14;
    s.emit = uTint * (0.10 + 1.1 * uP.x * exp(-pow((p.y - 1.4 + fract(uTime * 0.8) * 2.8) * 2.4, 2.0)));
}
""")

    /**
     * Glass sphere full of energy inside a ring of magnets, for wireless charging.
     * uP: x = level 0..1, y = magnets 0 (scattered) .. 1 (snapped), z = share of the ring that is lit, w = slosh
     */
    val ORB = model("""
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
    float open = clamp(1.0 - uP.y * (1.35 + 0.0 * h) + 0.35 * h, 0.0, 1.0);
    open *= open;
    q.y -= 0.965 + open * 0.55;
    q.xz = rot(q.xz, open * 5.0 * (h - 0.5));
    q.yz = rot(q.yz, open * 6.0 * (hash(float2(i, 9.0)) - 0.5));
    float seg = box(q, float3(0.150, 0.062, 0.075), 0.034);
    res = pick(res, float2(seg * 0.85, 2.0));
    float rim = torusZ(p, 0.735, 0.018);
    return pick(res, float2(rim, 3.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id > 2.5) { s.albedo = float3(0.90, 0.93, 0.97); s.metal = 1.0; s.rough = 0.10; s.emit = uTint * 0.25 * uP.y; return; }
    if (id > 1.5) {
        float i;
        cellOf(p, i);
        float turn = fract(i / N + 1.0);
        float lit = smoothstep(-0.5 / N, 0.5 / N, uP.z - turn - 0.25 / N);
        s.albedo = mix(float3(0.60, 0.63, 0.70), uTint, lit * 0.85);
        s.metal = 0.85; s.rough = 0.16;
        float chase = pow(0.5 + 0.5 * cos(2.0 * PI * (turn - uTime * 0.55)), 14.0);
        s.emit = uTint * lit * (0.55 + 1.3 * chase);
        return;
    }
    // Liquid light seen through the glass: a glowing body with a bright, moving surface.
    s.albedo = float3(0.015);
    s.rough = 0.015;
    float2 q = p.xy / 0.655;
    float surfaceY = mix(-1.02, 1.02, uP.x);
    float wave = 0.050 * sin(q.x * 5.0 + uTime * 3.6) + 0.030 * sin(q.x * 9.0 - uTime * 4.9) + uP.w * q.x;
    float back = 0.045 * sin(q.x * 4.2 - uTime * 2.7 + 1.0) - uP.w * q.x * 0.7 + 0.055;
    float r2 = dot(q, q);
    float deep = sqrt(max(1.0 - r2, 0.0));
    float fill = smoothstep(0.018, -0.018, q.y - surfaceY - wave);
    float behind = smoothstep(0.018, -0.018, q.y - surfaceY - back) * (1.0 - fill);
    float a1 = noise(q * 2.3 + float2(0.0, -uTime * 0.55));
    float a2 = noise(rot(q, 1.1) * 4.1 + float2(uTime * 0.4, -uTime * 0.7) + a1 * 1.6);
    float veins = pow(1.0 - abs(2.0 * a2 - 1.0), 5.0);
    // Dark enough in the middle that white digits stand out.
    float3 body = uTint * (0.12 + 0.30 * deep + 0.34 * r2) * (0.55 + 0.75 * a1) + uTint * veins * 0.34 * deep;
    float crest = exp(-abs(q.y - surfaceY - wave) * 24.0) * step(0.015, uP.x) * step(uP.x, 0.985);
    float bub = 0.0;
    for (int k = 0; k < 7; k++) {
        float f = float(k);
        float up = fract(uTime * (0.17 + 0.04 * f) + f * 0.381);
        float2 c = float2(0.62 * sin(f * 2.4 + up * 2.2), mix(-0.95, surfaceY, up));
        float d = length(q - c) - (0.030 + 0.022 * hash(float2(f, 2.0)));
        bub += smoothstep(0.016, -0.016, abs(d) - 0.004) * (1.0 - up);
    }
    s.emit = body * fill + uTint * behind * 0.42 + mix(uTint, float3(1.0), 0.70) * (crest * mix(1.15, 0.45, smoothstep(0.62, 0.15, abs(q.x))) + bub * fill * 0.8);
    s.emit += uTint * pow(1.0 - deep, 3.0) * 0.50;
}
""")

    /** Padlock. uP: x = open 0..1, y = light of the keyhole 0..1 */
    val LOCK = model("""
float2 map(float3 p) {
    float body = box(p - float3(0, -0.300, 0), float3(0.510, 0.400, 0.190), 0.130);
    float2 res = float2(body, 1.0);
    float plate = length(max(abs(p.xy - float2(0, -0.300)) - float2(0.240, 0.140), 0.0)) - 0.130;
    plate = max(plate, abs(p.z - 0.192) - 0.013) - 0.004;
    res = pick(res, float2(plate, 2.0));
    // The shackle jumps up and swings around its left leg.
    float3 q = p - float3(0, 0.300 + 0.165 * uP.x, 0);
    q.x += 0.275;
    q.xz = rot(q.xz, 1.05 * max(uP.x - 0.35, 0.0) / 0.65);
    q.x -= 0.275;
    float arc = q.y > 0.0 ? torusZ(q, 0.275, 0.074)
              : length(float3(abs(q.x) - 0.275, max(-q.y - 0.300, 0.0), q.z)) - 0.074;
    return pick(res, float2(arc, 3.0));
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    if (id < 1.5) { s.albedo = mix(uTint, float3(0.86, 0.95, 0.88), 0.22); s.metal = 0.65; s.rough = 0.15; }
    else if (id < 2.5) {
        s.albedo = float3(0.030, 0.038, 0.040); s.rough = 0.06;
        float2 q = p.xy - float2(0.0, -0.265);
        float hole = min(length(q) - 0.078, max(abs(q.x) - 0.028 - 0.10 * max(-q.y - 0.06, 0.0), abs(q.y + 0.095) - 0.095));
        float ring = abs(length(p.xy - float2(0, -0.300)) - 0.205) - 0.010;
        s.emit = mix(uTint, float3(1.0), 0.45) * (smoothstep(0.014, -0.004, hole) * (0.5 + 1.5 * uP.y) + smoothstep(0.012, 0.0, ring) * uP.y * 0.9);
    }
    else { s.albedo = float3(0.90, 0.92, 0.95); s.metal = 1.0; s.rough = 0.09; }
}
""")

    /** Hologram of a head, built from slices of light. uP: x = built up 0..1, y = scan plane -1..1, z = flash 0..1 */
    val HEAD_SCAN = model("""
float2 map(float3 p) {
    float3 q = float3(abs(p.x), p.yz);
    float skull = ell(p - float3(0, 0.250, -0.080), float3(0.505, 0.570, 0.600));
    float jaw = ell(p - float3(0, -0.230, 0.090), float3(0.365, 0.480, 0.420));
    float d = smin(skull, jaw, 0.26);
    d = smin(d, caps(q, float3(0.0, 0.225, 0.480), float3(0.230, 0.200, 0.420), 0.075), 0.11);
    d = smin(d, caps(p, float3(0, 0.130, 0.515), float3(0, -0.085, 0.640), 0.056), 0.09);
    d = smin(d, ell(q - float3(0.045, -0.105, 0.580), float3(0.070, 0.045, 0.060)), 0.05);
    d = smax(d, -(length(q - float3(0.195, 0.095, 0.600)) - 0.120), 0.12);
    d = smin(d, ell(q - float3(0.190, 0.085, 0.415), float3(0.085, 0.055, 0.070)), 0.04);
    d = smin(d, caps(q, float3(0.205, -0.040, 0.400), float3(0.300, 0.010, 0.270), 0.085), 0.12);
    d = smin(d, ell(p - float3(0, -0.300, 0.500), float3(0.140, 0.032, 0.050)), 0.045);
    d = smin(d, ell(p - float3(0, -0.365, 0.488), float3(0.115, 0.036, 0.050)), 0.045);
    d = smin(d, length(p - float3(0, -0.560, 0.390)) - 0.105, 0.15);
    d = smin(d, ell(q - float3(0.515, 0.040, -0.060), float3(0.050, 0.150, 0.095)), 0.05);
    float neck = max(length(float2(p.x, p.z + 0.080)) - 0.260 - 0.10 * smoothstep(-0.75, -1.15, p.y), abs(p.y + 0.80) - 0.38);
    d = smin(d, neck, 0.16);
    return float2(d * 0.85, 1.0);
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    s.albedo = float3(0.004);
    s.rough = 1.0;
    float top = mix(-1.1, 0.90, uP.x);
    float shown = smoothstep(top + 0.02, top - 0.02, p.y);
    float k = p.y * 19.0;
    float line = smoothstep(0.24, 0.09, abs(fract(k) - 0.5));
    float a = atan(p.x, p.z);
    float dash = smoothstep(0.30, 0.16, abs(fract(a * 9.0 + 0.5 * floor(k)) - 0.5));
    float facing = 0.25 + 0.75 * max(n.z, 0.0);
    // The plane leaves a wake of light that fades above and below it.
    float away = abs(p.y - uP.y);
    float scan = exp(-away * away * 150.0);
    float wake = exp(-away * 3.4);
    float front = exp(-abs(p.y - top) * 16.0) * step(0.001, uP.x) * step(uP.x, 0.999);
    float low = smoothstep(-0.98, -0.62, p.y);
    float3 hot = mix(uTint, float3(1.0), 0.45);
    // Pure light: nothing of the studio is reflected.
    s.metal = -1.0;
    s.emit += mix(uTint, hot, scan) * line * mix(dash, 1.0, 0.25 + 0.75 * scan) * (0.17 * facing + 0.75 * wake * facing + 1.5 * scan) * shown * low;
    s.emit += uTint * pow(1.0 - max(n.z, 0.0), 2.5) * 0.55 * shown * low;
    s.emit += hot * (0.20 * scan * shown + 0.7 * front * line) * low;
    s.emit += hot * uP.z * (0.18 + 1.5 * line) * low;
}
""")

    /**
     * A picture on a solid piece. It has to look like the picture itself, not like a lamp: this turns the light of the
     * studio and its film around, so that every colour comes out the way it went in when the piece faces the viewer.
     */
    internal const val PICTURE = """
uniform shader uFace;
uniform float2 uFaceSize;
void picture(float2 uv, inout Surf s) {
    float2 q = clamp(float2(0.5 + 0.5 * uv.x, 0.5 - 0.5 * uv.y), 0.004, 0.996) * uFaceSize;
    float4 c = float4(uFace.eval(q));
    float3 base = c.a > 0.01 ? c.rgb / c.a : float3(1.0);
    base = mix(mix(uTint, float3(1.0), 0.85), base, c.a);
    // White next to black would still dazzle.
    float3 want = pow(clamp(base * (1.0 - 0.07 * base), 0.0, 0.94), float3(1.9));
    float3 a = 2.43 * want - 2.51;
    float3 b = 0.59 * want - 0.03;
    float3 x = (-b - sqrt(max(b * b - 0.56 * a * want, 0.0))) / (2.0 * a);
    // Most of it is lit, so it gets darker when it turns away. The rest keeps it readable.
    s.albedo = sqrt(x * 0.65 / (EXPOSURE * (float3(1.106, 1.130, 1.255) + 0.09 * uTint)));
    float3 e = x * 0.35;
    float m = max(max(e.r, max(e.g, e.b)), 0.0001);
    s.emit = m * (sqrt(0.3025 + 1.8 * e / m) - 0.55) / 0.9;
    s.rough = 0.10;
}
"""

    /**
     * The icon of an app or the picture of a person on a solid piece: a tile, or a coin.
     * uP: x = 0 tile … 1 coin
     */
    val TILE = model(PICTURE + """
float2 map(float3 p) {
    float corner = mix(0.330, 0.800, uP.x);
    float d = length(max(abs(p.xy) - 0.800 + corner, 0.0)) - corner;
    float2 w = float2(d, abs(p.z) - 0.085);
    float edge = min(max(w.x, w.y), 0.0) + length(max(w, 0.0)) - 0.035;
    return float2(edge * 0.95, 1.0);
}
void surface(float id, float3 p, float3 n, inout Surf s) {
    float2 uv = p.xy / 0.815;
    if (abs(n.z) > 0.75) {
        uv.x *= sign(p.z);
        picture(uv, s);
    } else {
        s.albedo = mix(uTint, float3(0.92, 0.94, 1.0), 0.45);
        s.metal = 0.9;
        s.rough = 0.14;
    }
}
""")

    val ALL = mapOf(
        "TORCH" to TORCH, "TORCH_SMALL" to TORCH_SMALL, "HEADPHONES" to HEADPHONES, "BUDS" to BUDS, "SPEAKER" to SPEAKER, "WATCH" to WATCH, "CAR" to CAR,
        "BELL" to BELL, "PHONE" to PHONE, "MOON" to MOON, "PLANE" to PLANE, "CELL" to CELL, "CARD" to CARD,
        "LINKS" to LINKS, "WAVES" to WAVES, "ALARM" to ALARM, "BOLT" to BOLT, "ORB" to ORB, "LOCK" to LOCK, "HEAD_SCAN" to HEAD_SCAN, "TAXI" to TAXI, "TRAIN" to TRAIN, "BUS" to BUS, "PUCK" to PUCK,
    )
}
