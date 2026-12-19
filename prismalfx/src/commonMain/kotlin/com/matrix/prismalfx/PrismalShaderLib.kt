package com.matrix.prismalfx

/**
 * AGSL shared by every effect. AGSL and Skia's SkSL are the same language, so this one source runs on
 * Android's `RuntimeShader` and on Skia's `RuntimeEffect` (iOS, desktop, web).
 */
object PrismalShaderLib {

    /**
     * Uniforms and helpers that are prepended to every effect.
     *
     * - `content`: the screen content. Sample it with `src(xy)`.
     * - `uRes`: host size in pixels. `uDensity`: pixels per dp.
     * - `uTime`: seconds since the effect started. `uProgress`: 0..1 inside the current cycle.
     * - `uDuration`: cycle length in seconds. `uAmount`: fade envelope 0..1. `uIntensity`: user strength.
     * - `uChroma`: the effect's chromatic aberration, 0..1.
     * - `uBlur`: the effect's blur radius in pixels. `uBlurCover`: how much of the screen it reaches, 0..1.
     */
    const val Prelude: String = """
uniform shader content;
uniform float2 uRes;
uniform float uDensity;
uniform float uTime;
uniform float uProgress;
uniform float uDuration;
uniform float uAmount;
uniform float uIntensity;
uniform float uBlur;
uniform float uBlurCover;
uniform float uChroma;
// Surface modes of a liquid body, set by PrismalUniforms.motion(): xy the three-lobed wobble, zw the four-lobed.
uniform float4 uLobes;

const float PI = 3.14159265;
const float TAU = 6.28318531;

// Screen content at a pixel position, clamped to the screen.
float4 src(float2 p) {
    return content.eval(clamp(p, float2(0.5), uRes - float2(0.5)));
}

// Content displaced by off, with red and blue pushed apart by spread (chromatic dispersion).
float4 disp(float2 p, float2 off, float spread) {
    float4 c = src(p + off);
    if (spread > 0.001) {
        c.r = src(p + off * (1.0 + spread)).r;
        c.b = src(p + off * (1.0 - spread)).b;
    }
    return c;
}

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float2 hash22(float2 p) {
    float n = hash21(p);
    return float2(n, hash21(p + n + 17.17));
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(float2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        s += a * vnoise(p);
        p = p * 2.03 + float2(17.1, 9.2);
        a *= 0.5;
    }
    return s / 0.9375;
}

float ease(float x) {
    x = clamp(x, 0.0, 1.0);
    return x * x * (3.0 - 2.0 * x);
}

float2 rot(float2 v, float a) {
    float s = sin(a);
    float c = cos(a);
    return float2(c * v.x - s * v.y, s * v.x + c * v.y);
}

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float sdRoundRect(float2 p, float2 hs, float r) {
    r = min(r, min(hs.x, hs.y));
    float2 q = abs(p) - hs + float2(r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

// Deforms the space around a liquid body. v is a position relative to the body; the result is where that
// position sits in the undisturbed, round body. m.xy is the squash (stretch amount, at twice the angle of
// the stretch axis) and m.zw the tail, in body radii. The area of the body is kept.
float2 liquid(float2 v, float4 m) {
    float2 e = m.xy;
    float det = max(1.0 - dot(e, e), 0.2);
    float2 w = float2((1.0 - e.x) * v.x - e.y * v.y, (1.0 + e.x) * v.y - e.y * v.x) / sqrt(det);
    float l = max(length(w), 0.001);
    // The surface also rings in three and four lobes, set off by sudden changes of movement.
    float a = atan(w.y, w.x);
    float lobes = uLobes.x * cos(3.0 * a) + uLobes.y * sin(3.0 * a) + uLobes.z * cos(4.0 * a) + uLobes.w * sin(4.0 * a);
    return w / ((1.0 + dot(w / l, m.zw)) * max(1.0 + lobes, 0.5));
}

// Distance in pixels from the screen border, measured inward. r is the corner radius.
// At the border it follows a corner of radius r exactly. Further in, a plain distance would turn its
// corners square, with a crease running in from each one, so it passes over to the distance from a
// rounder outline, and what an effect draws along the border stays round all the way in.
float edgeDist(float2 xy, float r) {
    float2 p = xy - 0.5 * uRes;
    float2 hs = 0.5 * uRes;
    r = min(r, min(hs.x, hs.y));
    float most = min(hs.x, hs.y);
    float big = min(2.5 * r + 24.0 * uDensity, most);
    float exact = -sdRoundRect(p, hs, r);
    float soft = -sdRoundRect(p, hs, big);
    float d = mix(exact, soft, smoothstep(0.0, 0.7 * big, exact));
    // Deep inside it goes on to the roundest outline there is, slowly enough to keep rising all the way.
    float gap = (most - big) * 0.4143;
    return mix(d, -sdRoundRect(p, hs, most), smoothstep(0.7 * big, 0.7 * big + 2.0 * gap + 1.0, d));
}

// Unit vector pointing from the border toward the inside of the screen.
float2 edgeNormal(float2 xy, float r) {
    float2 e = float2(1.0, 0.0);
    float2 g = float2(
        edgeDist(xy + e.xy, r) - edgeDist(xy - e.xy, r),
        edgeDist(xy + e.yx, r) - edgeDist(xy - e.yx, r));
    return g / max(length(g), 0.0001);
}

// The border is followed round its corners on arcs of this radius, so that positions along it run
// smoothly through a corner instead of jumping across the diagonal.
float perimBend() {
    return 0.24 * min(uRes.x, uRes.y);
}

// Length in pixels of the path that perim() measures along.
float perimLength() {
    float R = perimBend();
    return 2.0 * (uRes.x + uRes.y) - 8.0 * R + TAU * R;
}

// Position along the screen border, 0..1, clockwise from the top-left corner.
float perim(float2 xy) {
    float w = uRes.x;
    float h = uRes.y;
    float R = perimBend();
    float lw = w - 2.0 * R;
    float lh = h - 2.0 * R;
    float arc = 0.25 * TAU * R;
    float2 p = clamp(xy, float2(0.0), uRes);
    bool west = p.x < R;
    bool east = p.x > w - R;
    bool north = p.y < R;
    bool south = p.y > h - R;
    float t = 0.0;
    if (east && north) {
        t = lw + atan(p.x - (w - R), R - p.y) * R;
    } else if (east && south) {
        t = lw + arc + lh + atan(p.y - (h - R), p.x - (w - R)) * R;
    } else if (west && south) {
        t = 2.0 * lw + 2.0 * arc + lh + atan(R - p.x, p.y - (h - R)) * R;
    } else if (west && north) {
        t = 2.0 * lw + 3.0 * arc + 2.0 * lh + atan(R - p.y, R - p.x) * R;
    } else if (min(p.x, w - p.x) < min(p.y, h - p.y)) {
        // Nearest to the left or the right edge.
        if (p.x > 0.5 * w) { t = lw + arc + clamp(p.y - R, 0.0, lh); }
        else { t = 2.0 * lw + 3.0 * arc + lh + clamp(h - R - p.y, 0.0, lh); }
    } else {
        if (p.y < 0.5 * h) { t = clamp(p.x - R, 0.0, lw); }
        else { t = lw + 2.0 * arc + lh + clamp(w - R - p.x, 0.0, lw); }
    }
    // Zero is in the middle of the top-left corner.
    return fract((t + 0.5 * arc) / (2.0 * lw + 2.0 * lh + 4.0 * arc));
}

// Cyclic blend through four colours.
float3 pal4(float t, float3 a, float3 b, float3 c, float3 d) {
    t = fract(t) * 4.0;
    float f = fract(t);
    f = f * f * (3.0 - 2.0 * f);
    if (t < 1.0) { return mix(a, b, f); }
    if (t < 2.0) { return mix(b, c, f); }
    if (t < 3.0) { return mix(c, d, f); }
    return mix(d, a, f);
}

// Adds coloured light to a surface: tints it, then brightens what headroom is left.
float3 lit(float3 base, float3 color, float k) {
    k = clamp(k, 0.0, 1.5);
    float3 m = mix(base, color, min(k, 1.0) * 0.55);
    return m + color * k * 0.5 * (float3(1.0) - m);
}

// 16-tap disc blur. grain 0 gives a smooth blur, 1 a frosted, sandblasted one.
float4 blur(float2 p, float radius, float grain) {
    float4 acc = float4(0.0);
    float a0 = hash21(p) * TAU * grain;
    for (int i = 0; i < 16; i++) {
        float fi = float(i);
        float rr = sqrt((fi + 0.5) / 16.0) * radius;
        float a = fi * 2.39996 + a0;
        acc += src(p + float2(cos(a), sin(a)) * rr);
    }
    return acc / 16.0;
}

// The effect's own blur: c is the sharp colour sampled at p, k (0..1) is how blurred this pixel is.
// The radius is k * uBlur, so the blur follows whatever shape the effect gives k.
float4 soften(float4 c, float2 p, float k, float grain) {
    float r = uBlur * clamp(k, 0.0, 1.0);
    if (r < 0.5) { return c; }
    float4 b = blur(p, r, grain);
    // c may carry a colour fringe that the plain blur does not have; most of it is kept.
    b.rgb += (c.rgb - src(p).rgb) * 0.7;
    return mix(c, b, clamp((r - 0.5) / (1.5 * uDensity), 0.0, 1.0));
}

// Motion blur: the content smeared along the vector v, centred on p.
float4 smear(float2 p, float2 v) {
    float4 acc = float4(0.0);
    // Each pixel starts its taps at a different point, which turns banding into fine grain.
    float j = hash21(p);
    for (int i = 0; i < 12; i++) {
        acc += src(p + v * ((float(i) + j) / 12.0 - 0.5));
    }
    return acc / 12.0;
}

// Final colour: keeps the result a valid premultiplied colour when light lands on transparent areas.
half4 fin(float3 rgb, float a) {
    rgb = clamp(rgb, float3(0.0), float3(1.0));
    a = clamp(max(a, max(rgb.r, max(rgb.g, rgb.b))), 0.0, 1.0);
    return half4(rgb.r, rgb.g, rgb.b, a);
}
"""
}
