package com.matrix.prismalfx.effects

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.matrix.prismalfx.FxPoint
import com.matrix.prismalfx.PrismalColors
import com.matrix.prismalfx.PrismalEffect
import com.matrix.prismalfx.PrismalFrame
import com.matrix.prismalfx.PrismalShaderLib
import com.matrix.prismalfx.PrismalTiming
import com.matrix.prismalfx.PrismalUniforms
import com.matrix.prismalfx.fallbackFill
import com.matrix.prismalfx.fallbackOrb
import com.matrix.prismalfx.fallbackRing
import com.matrix.prismalfx.fallbackScrim
import com.matrix.prismalfx.farthestCorner
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * A train of refractive rings that rises from a point (the charging port by default) and crosses the
 * whole screen, each ring carrying a bright crest. Plays once. Made for "charger connected".
 *
 * @param origin where the rings start.
 * @param color colour of the crests near the origin. @param farColor colour they shift to far away.
 * @param rings number of rings in the train.
 * @param wavelength distance between two rings.
 * @param refraction how far the content is bent by each ring.
 * @param glow radius of the light bloom at the origin; 0 turns it off.
 * @param chromaticAberration colour fringing on the rings, 0..1.
 * @param blur blur of the glass ridges that make the rings.
 * @param blurCoverage 0 blurs only the crests, 1 the whole train of rings.
 */
@Immutable
data class ChargeRipple(
    val origin: FxPoint = FxPoint.BottomCenter,
    val color: Color = PrismalColors.Mint,
    val farColor: Color = PrismalColors.Cyan,
    val rings: Int = 4,
    val wavelength: Dp = 110.dp,
    val refraction: Dp = 12.dp,
    val glow: Dp = 150.dp,
    override val chromaticAberration: Float = 0.35f,
    override val blur: Dp = 8.dp,
    override val blurCoverage: Float = 0.4f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(2.6.seconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        point("uOrigin", origin)
        color("uC1", color)
        color("uC2", farColor)
        float("uRings", rings.coerceAtLeast(1).toFloat())
        dp("uWave", wavelength)
        dp("uRefract", refraction)
        dp("uGlow", glow)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val o = origin.resolve(size)
        val wave = wavelength.toPx()
        val span = farthestCorner(o) + (rings + 1) * wave
        val a = frame.amount * intensity
        for (i in 0 until rings.coerceAtLeast(1)) {
            fallbackRing(o, frame.progress * span - (i + 0.5f) * wave, wave * 0.12f, color, 0.6f * a)
        }
        fallbackOrb(o, glow.toPx(), color, 0.6f * a * (1f - frame.progress))
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uOrigin;
uniform float4 uC1;
uniform float4 uC2;
uniform float uRings;
uniform float uWave;
uniform float uRefract;
uniform float uGlow;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float2 v = xy - uOrigin;
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float maxR = length(max(uOrigin, uRes - uOrigin));
    float wave = max(uWave, 1.0);
    float front = uProgress * (maxR + (uRings + 1.0) * wave);
    float x = (front - r) / wave;
    float env = smoothstep(0.0, 0.6, x) * (1.0 - smoothstep(uRings - 0.6, uRings, x));
    float k = env * (1.0 - 0.7 * smoothstep(0.0, maxR, r));
    float crestWave = sin(x * TAU);
    float slope = cos(x * TAU);
    float4 col = disp(xy, dir * slope * k * uRefract * A, uChroma);
    // Each ring is a ridge of thick glass: blurred on the crest, and across the whole train at full coverage.
    float ridge = k * mix(pow(max(crestWave, 0.0), 2.0), 1.0, uBlurCover);
    col = soften(col, xy + dir * slope * k * uRefract * A, ridge * min(A, 1.0), 0.0);
    float crest = pow(max(crestWave, 0.0), 5.0) * k;
    float3 g = mix(uC1.rgb, uC2.rgb, clamp(r / maxR, 0.0, 1.0));
    float3 rgb = lit(col.rgb, g, crest * A * 0.9);
    rgb += float3(crest * 0.25 * A);
    rgb *= 1.0 - 0.1 * max(-crestWave, 0.0) * k * A;
    float bloom = exp(-r / max(uGlow, 1.0)) * smoothstep(0.0, 0.08, uProgress) * (1.0 - smoothstep(0.45, 1.0, uProgress));
    rgb = lit(rgb, uC1.rgb, bloom * A * step(0.5, uGlow));
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * A water-drop ripple that spreads from a touch point and dies out. Plays once. Use
 * `Modifier.prismalTouchFx` to play it on every touch.
 *
 * @param origin the touch point.
 * @param radius how far the ripple travels.
 * @param wavelength width of one ring.
 * @param refraction how far the content is bent.
 * @param highlight strength of the light on the crest.
 * @param color colour of that light.
 * @param chromaticAberration colour fringing on the ring, 0..1.
 * @param blur blur of the disturbed water behind the ring.
 * @param blurCoverage how far back toward the touch point the blur reaches.
 */
@Immutable
data class TouchRipple(
    val origin: FxPoint = FxPoint.Center,
    val radius: Dp = 190.dp,
    val wavelength: Dp = 44.dp,
    val refraction: Dp = 12.dp,
    val highlight: Float = 0.5f,
    val color: Color = Color.White,
    override val chromaticAberration: Float = 0.25f,
    override val blur: Dp = 5.dp,
    override val blurCoverage: Float = 0.4f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(900.milliseconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        point("uOrigin", origin)
        dp("uRadius", radius)
        dp("uWave", wavelength)
        dp("uRefract", refraction)
        float("uHighlight", highlight)
        color("uColor", color)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val p = 1f - (1f - frame.progress) * (1f - frame.progress)
        fallbackRing(
            origin.resolve(size),
            p * radius.toPx(),
            wavelength.toPx() * 0.15f,
            color,
            highlight * (1f - frame.progress) * intensity,
        )
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uOrigin;
uniform float uRadius;
uniform float uWave;
uniform float uRefract;
uniform float uHighlight;
uniform float4 uColor;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float2 v = xy - uOrigin;
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float front = (1.0 - pow(1.0 - uProgress, 2.2)) * uRadius;
    float x = (r - front) / max(uWave, 1.0);
    float pack = exp(-x * x * 1.4);
    float life = pow(1.0 - uProgress, 1.5);
    float wave = sin(x * TAU) * pack;
    float slope = cos(x * TAU) * pack;
    float4 col = disp(xy, dir * slope * uRefract * life * A, uChroma);
    // The water is disturbed behind the ring; the coverage sets how far back toward the touch.
    float behind = smoothstep(0.6, -0.4, x) * mix(smoothstep(-1.5 - uBlurCover * 6.0, -0.4, x), 1.0, uBlurCover);
    col = soften(col, xy + dir * slope * uRefract * life * A, behind * life * min(A, 1.0), 0.0);
    float3 rgb = lit(col.rgb, uColor.rgb, pow(max(wave, 0.0), 3.0) * uHighlight * life * A);
    rgb *= 1.0 - 0.12 * max(-wave, 0.0) * life * A;
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * One fast ring that punches through the content with strong colour fringing. Plays once.
 * Made for send, confirm and screenshot.
 *
 * @param origin centre of the blast.
 * @param thickness width of the ring.
 * @param strength how far the content is pushed.
 * @param color colour of the light on the ring.
 * @param flash brightness of that light and of the burst at the origin.
 * @param chromaticAberration colour fringing on the ring, 0..1.
 * @param blur length of the motion blur along the blast.
 * @param blurCoverage how wide a belt around the ring is smeared.
 */
@Immutable
data class Shockwave(
    val origin: FxPoint = FxPoint.Center,
    val thickness: Dp = 44.dp,
    val strength: Dp = 20.dp,
    val color: Color = Color.White,
    val flash: Float = 0.4f,
    override val chromaticAberration: Float = 0.45f,
    override val blur: Dp = 10.dp,
    override val blurCoverage: Float = 0.2f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(850.milliseconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        point("uOrigin", origin)
        dp("uThick", thickness)
        dp("uStrength", strength)
        color("uColor", color)
        float("uFlash", flash)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val o = origin.resolve(size)
        fallbackRing(
            o,
            frame.progress * (farthestCorner(o) + thickness.toPx()),
            thickness.toPx() * 0.3f,
            color,
            flash * (1f - frame.progress) * intensity,
        )
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uOrigin;
uniform float uThick;
uniform float uStrength;
uniform float4 uColor;
uniform float uFlash;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float2 v = xy - uOrigin;
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float maxR = length(max(uOrigin, uRes - uOrigin));
    float thick = max(uThick, 1.0);
    float p = 1.0 - pow(1.0 - uProgress, 1.6);
    float front = p * (maxR + thick * 2.0);
    float x = (r - front) / thick;
    float g = exp(-x * x);
    float life = 1.0 - smoothstep(0.55, 1.0, uProgress);
    float2 push = dir * (-x) * g * 1.6 * uStrength * life * A;
    float4 col = disp(xy, push, uChroma);
    // Motion blur along the blast, in a belt around the ring that widens with coverage.
    float wide = 1.0 + uBlurCover * 6.0;
    float len = uBlur * 1.3 * exp(-x * x / (wide * wide)) * life * min(A, 1.0);
    if (len > 0.5) {
        // The smear keeps the colour fringe of the bent content.
        float4 sm = smear(xy + push, dir * len);
        sm.rgb += col.rgb - src(xy + push).rgb;
        col = mix(col, sm, clamp(len / (2.0 * uDensity), 0.0, 1.0));
    }
    float3 rgb = lit(col.rgb, uColor.rgb, g * g * g * uFlash * life * A * 0.6);
    float burst = exp(-r / (thick * 1.2)) * (1.0 - smoothstep(0.0, 0.3, uProgress));
    rgb = lit(rgb, uColor.rgb, burst * uFlash * A);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * Clear liquid that rises from the bottom of the screen like water behind a pane of glass: a moving
 * surface seen slightly from above, light rippling through the water, colour that deepens toward the
 * bottom, and streams of fine air bubbles. Runs until stopped. Made for charging progress and loading.
 *
 * Drive the level live with `handle.update<LiquidFill> { it.copy(level = battery) }`.
 *
 * @param level how full the screen is, 0..1.
 * @param riseDuration time the liquid takes to rise to [level] when the effect starts; zero starts full.
 * @param color colour of the liquid near the surface. @param deepColor colour at the bottom.
 * @param tint how strongly the liquid colours the content, 0..1.
 * @param waveHeight height of the surface waves.
 * @param waveSpeed speed of the surface waves.
 * @param refraction how far the content is bent under the surface.
 * @param bubbles how many streams of fine air bubbles rise through the water, 0..1; 0 gives none.
 * @param surfaceDepth how much of the top of the water is visible, as if seen from above; 0 gives a flat line.
 * @param caustics brightness of the light patterns rippling through the water, 0..1.
 * @param chromaticAberration colour fringing of the content under water, 0..1.
 * @param blur haze of the deep water.
 * @param blurCoverage how close to the surface the haze starts; 1 hazes all of the water.
 */
@Immutable
data class LiquidFill(
    val level: Float = 0.6f,
    val riseDuration: Duration = 1.8.seconds,
    val color: Color = PrismalColors.Mint,
    val deepColor: Color = PrismalColors.Cyan,
    val tint: Float = 0.45f,
    val waveHeight: Dp = 8.dp,
    val waveSpeed: Float = 1f,
    val refraction: Dp = 10.dp,
    val bubbles: Float = 0.3f,
    val surfaceDepth: Dp = 14.dp,
    val caustics: Float = 0.6f,
    override val chromaticAberration: Float = 0.3f,
    override val blur: Dp = 6.dp,
    override val blurCoverage: Float = 0.6f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 0.milliseconds, fadeOut = 900.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        float("uLevel", level.coerceIn(0f, 1f))
        float("uRise", riseDuration.inWholeMilliseconds / 1000f)
        color("uC1", color)
        color("uC2", deepColor)
        float("uTint", tint)
        dp("uWaveH", waveHeight)
        float("uWaveSpeed", waveSpeed)
        dp("uRefract", refraction)
        float("uBubbles", bubbles)
        dp("uSurface", surfaceDepth)
        float("uCaustics", caustics)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val rise = riseDuration.inWholeMilliseconds / 1000f
        val risen = if (rise <= 0f) 1f else (frame.time / rise).coerceIn(0f, 1f)
        fallbackFill(level * risen * frame.amount, color, deepColor, tint * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uLevel;
uniform float uRise;
uniform float4 uC1;
uniform float4 uC2;
uniform float uTint;
uniform float uWaveH;
uniform float uWaveSpeed;
uniform float uRefract;
uniform float uBubbles;
uniform float uSurface;
uniform float uCaustics;

// Height of the surface at x (in dp), about -1..1: long swells with shorter waves riding on them.
float waveAt(float x, float t) {
    float w = sin(x * 0.018 + t * 1.3) * 0.5 + sin(x * 0.041 - t * 1.9 + 1.7) * 0.26 + sin(x * 0.083 + t * 2.7) * 0.1;
    return w + (vnoise(float2(x * 0.02 - t * 0.3, t * 0.5)) - 0.5) * 0.5;
}

// Fine air bubbles rising in narrow streams, as from a point on the bottom. q is in dp. Returns the
// position inside the bubble from its centre in radii (xy), the bubble mask (z) and the distance (w).
float4 bubbleAt(float2 q, float t, float seed) {
    float lane = 74.0;
    float col = floor(q.x / lane);
    float has = step(hash21(float2(col, seed)), uBubbles);
    float cx = (col + 0.3 + 0.4 * hash21(float2(col, seed + 3.0))) * lane;
    float gap = 24.0 + 30.0 * hash21(float2(col, seed + 5.0));
    float y = q.y / gap + t * (1.5 + 0.9 * hash21(float2(col, seed + 9.0)));
    float row = floor(y);
    float n = hash21(float2(col * 7.0 + seed, row));
    float n2 = hash21(float2(row, col * 3.0 + seed));
    // Most bubbles are tiny; they wobble from side to side as they climb.
    float rad = 0.9 + 2.6 * n * n;
    float sway = sin(t * 3.0 + row * 1.7 + n * TAU) * (2.0 + 4.0 * n2) + (n2 - 0.5) * 12.0;
    float2 v = float2(q.x - cx - sway, (y - row - 0.5) * gap * 1.15) / rad;
    float l = length(v);
    return float4(v, smoothstep(1.0, 0.7, l) * has * step(0.3, n), l);
}

half4 main(float2 xy) {
    float A = min(uIntensity, 1.5);
    float Am = min(A, 1.0);
    float rise = 1.0;
    if (uRise > 0.001) { rise = ease(uTime / uRise); }
    float level = uLevel * rise * uAmount;
    float on = step(0.0005, level);
    float t = uTime * uWaveSpeed;
    float2 q = xy / uDensity;
    float wq = uRes.x / uDensity;

    // The surface has a near edge (against the glass) and a far edge; the band between them is the top
    // of the water. It climbs a little where it touches the sides, and sloshes harder while filling.
    float slosh = 1.0 + (1.0 - rise) * 2.0;
    float wall = exp(-q.x / 10.0) + exp(-(wq - q.x) / 10.0);
    float base = uRes.y * (1.0 - level);
    float front = base + waveAt(q.x, t) * uWaveH * slosh - wall * 4.0 * uDensity;
    float back = base - uSurface + waveAt(q.x * 0.8 + 170.0, t * 0.8 + 2.0) * uWaveH * slosh * 0.6 - wall * 2.0 * uDensity;
    back = min(back, front - 1.0);
    float depthPx = xy.y - front;
    float under = smoothstep(-1.0, 1.0, depthPx) * on;
    float top = smoothstep(-1.0, 1.0, xy.y - back) * (1.0 - under) * on;
    float depthDp = max(depthPx, 0.0) / uDensity;
    float depthN = clamp(depthPx / max(uRes.y - base, 1.0), 0.0, 1.0);
    float band = clamp((xy.y - back) / max(front - back, 1.0), 0.0, 1.0);

    float4 b = bubbleAt(q, t, 3.0);
    if (b.z < 0.001) { b = bubbleAt(q + float2(37.0, 0.0), t * 1.2, 7.0); }
    float bm = b.z * smoothstep(6.0, 26.0, depthDp) * under;
    float bl = clamp(b.w, 0.0, 1.0);

    // Water sways the content, squeezes it just under the surface, and each bubble is a small lens.
    float2 wob = float2(
        vnoise(q * 0.011 + float2(0.0, t * 0.5)) - 0.5,
        vnoise(q * 0.011 + float2(31.0, -t * 0.45)) - 0.5);
    float men = exp(-depthDp / 12.0);
    float2 off = (wob * 2.0 * uRefract + float2(0.0, men * uRefract * 1.7)) * under * A;
    off += float2(sin(q.x * 0.05 + t * 2.0) * 0.3 * uRefract, (front - xy.y) * 0.7) * top * Am;
    off -= b.xy * bl * bl * 1.5 * uDensity * bm;
    float4 col = disp(xy, off, uChroma);

    // Haze: deep water is cloudier than the water near the surface.
    float haze = under * smoothstep(1.0 - uBlurCover * 1.4, 1.6 - uBlurCover * 1.4, depthN);
    col = soften(col, xy + off, haze * Am, 0.15);

    // The water filters the light that passes through it, more with depth, and scatters a little back.
    float3 liquid = mix(uC1.rgb, uC2.rgb, depthN);
    float3 through = mix(float3(1.0), liquid, clamp(uTint * (0.5 + 0.5 * depthN) * A, 0.0, 1.0));
    float3 body = mix(col.rgb * through, liquid, clamp(uTint * 0.4 * (0.5 + 0.5 * depthN) * A, 0.0, 1.0));
    body += uC1.rgb * exp(-depthDp / 70.0) * 0.12 * uTint * A;
    body *= mix(1.0, 0.72, depthN * Am);
    // Light focused by the waves drifts through the water in soft patches, and falls in slanting shafts.
    float ca = vnoise(q * 0.012 + float2(t * 0.2, t * 0.14));
    float cb = vnoise(q * 0.021 + float2(-t * 0.16, t * 0.18) + float2(9.0));
    float caus = pow(1.0 - min(abs(ca - cb) * 3.0, 1.0), 3.0);
    body += mix(float3(1.0), uC1.rgb, 0.5) * caus * uCaustics * 0.16 * exp(-depthDp / 170.0) * A;
    float shaft = vnoise(float2(q.x * 0.018 + depthDp * 0.004, t * 0.25));
    body += uC1.rgb * shaft * shaft * uCaustics * 0.2 * exp(-depthDp / 220.0) * A;
    body *= 1.0 - 0.2 * exp(-depthDp / 5.0) * Am;

    // Tiny air bubbles: a dark outline, light caught on the upper edge, and a glint.
    body *= 1.0 - 0.35 * bm * smoothstep(0.5, 0.95, bl);
    body += float3(bm * smoothstep(0.1, -0.9, b.y) * smoothstep(0.35, 0.9, bl) * 0.55);
    body += float3(bm * smoothstep(0.45, 0.0, length(b.xy + float2(0.3, 0.4))) * 0.7);

    // The top of the water: paler, with glints that stretch sideways.
    float3 surf = mix(col.rgb, uC1.rgb, clamp(uTint * 0.5 * A, 0.0, 1.0));
    float gl = pow(vnoise(float2(q.x * 0.06 + t * 0.8, band * 4.0 - t * 0.6)), 3.0);
    surf += float3(0.08 + 0.3 * gl) * (1.0 - band * 0.5) * A;

    float3 rgb = mix(mix(col.rgb, surf, top), body, under);
    float lw = 0.9 * uDensity;
    float nearLine = exp(-(depthPx * depthPx) / (lw * lw)) * on;
    float farLine = exp(-((xy.y - back) * (xy.y - back)) / (lw * lw)) * on * (1.0 - under);
    // The edge of the surface only glints where a wave turns it toward the light.
    float turn = vnoise(float2(q.x * 0.04 - t * 0.9, t * 0.4));
    rgb += float3(nearLine * (0.16 + 0.5 * turn * turn) * A);
    rgb += float3(farLine * 0.1 * A);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * Rain on a window: beads of water sit on the glass, the heavy ones let go and run down crooked paths,
 * each trailing a rivulet of water that thins out and breaks into beads. Every drop is a tiny lens that shows the scene
 * upside down. The glass between them is misted. Runs until stopped. Made for ambient and weather moments.
 *
 * @param dropSize width of one lane of running drops.
 * @param speed how fast the drops run.
 * @param refraction how far the content is bent inside a drop.
 * @param fog how milky the mist is, 0..1.
 * @param fogColor colour of the mist.
 * @param staticDrops amount of small beads that sit still, 0..1.
 * @param trails how clearly the rivulet behind a running drop wipes the mist, 0..1.
 * @param chromaticAberration colour fringing inside the drops, 0..1.
 * @param blur blur of the misted glass.
 * @param blurCoverage share of the glass that is misted; below 1 the mist breaks into patches.
 */
@Immutable
data class RainOnGlass(
    val dropSize: Dp = 70.dp,
    val speed: Float = 1f,
    val refraction: Dp = 26.dp,
    val fog: Float = 0.5f,
    val fogColor: Color = PrismalColors.Ice,
    val staticDrops: Float = 1f,
    val trails: Float = 1f,
    override val chromaticAberration: Float = 0.2f,
    override val blur: Dp = 5.dp,
    override val blurCoverage: Float = 1f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 900.milliseconds, fadeOut = 900.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        dp("uSize", dropSize)
        float("uSpeed", speed)
        dp("uRefract", refraction)
        float("uFog", fog)
        color("uFogColor", fogColor)
        float("uStatic", staticDrops)
        float("uTrails", trails)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackScrim(fogColor, 0.3f * fog * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uSize;
uniform float uSpeed;
uniform float uRefract;
uniform float uFog;
uniform float4 uFogColor;
uniform float uStatic;
uniform float uTrails;

// The crooked path a lane's drops follow down the glass: x inside the lane at height y.
float pathX(float y, float c, float c2) {
    return 0.5 + (c - 0.5) * 0.25 + 0.09 * sin(y * 1.3 + c * 30.0) + 0.04 * sin(y * 3.1 + c2 * 20.0);
}

// One layer of running drops. p is in lane widths. Returns the lens vector (xy: position inside the
// drop from its centre, in radii), the drop mask (z) and the wet track above the drop (w).
float4 runningDrops(float2 p, float t, float seed) {
    float lane = floor(p.x);
    float fx = fract(p.x);
    float c = hash21(float2(lane, seed));
    float c2 = hash21(float2(lane, seed + 7.7));
    // Stick and slip: a drop creeps, lets go, and never runs back up.
    float tau = t * (0.6 + 0.8 * c) + c * 40.0;
    float fall = tau + 0.5 * sin(tau) + 0.2 * sin(2.3 * tau + c2 * TAU);
    float cellH = 5.0;
    float y = p.y / cellH - fall * 0.09 - c2 * 9.0;
    float2 id = float2(lane, floor(y));
    float fy = fract(y);
    float n = hash21(id + float2(seed * 13.0, 1.0));
    float n2 = hash21(id + float2(91.7, seed));
    float exists = step(0.4, n);
    float rad = 0.12 + 0.09 * n2;
    float cy = 0.5 + 0.35 * n2;
    float up = (cy - fy) * cellH;

    // The drop: heavier at the bottom and narrower at the top, as gravity pulls it.
    float2 q = float2(fx - pathX(p.y + up, c, c2), -up);
    float2 qs = float2(q.x * (1.0 + 0.22 * smoothstep(0.0, -rad, q.y)), q.y * mix(1.0, 0.8, step(q.y, 0.0)));
    float l = length(qs) / rad;
    float m = smoothstep(1.0, 0.8, l) * exists;
    float2 lens = qs / rad * m;

    // Behind it runs a rivulet: a ridge of water nearly as wide as the drop, with an uneven width, that
    // thins out and breaks into beads further up. It is water too, so it bends light like the drop does.
    float len = min(cy * cellH, 3.2);
    float age = clamp(up / len, 0.0, 1.0);
    float side = fx - pathX(p.y, c, c2);
    float lumpy = 0.7 + 0.5 * vnoise(float2(lane * 7.0 + seed, p.y * 3.5));
    float tw = rad * mix(0.62, 0.22, age) * lumpy;
    float whole = 1.0 - smoothstep(0.25, 0.6, age);
    float beads = smoothstep(0.35, 0.6, vnoise(float2(lane * 3.0 + seed, p.y * 7.0)));
    float alive = step(0.0, up) * (1.0 - age) * mix(beads, 1.0, whole) * exists;
    float ridge = smoothstep(1.0, 0.7, abs(side) / tw) * alive;
    lens += float2(side / tw, 0.0) * ridge * (1.0 - m);
    // The glass around the rivulet is wiped clear of mist, a little wider than the water itself.
    float track = smoothstep(tw * 1.9, tw * 0.9, abs(side)) * step(0.0, up) * (1.0 - age * age) * exists;
    return float4(lens, max(m, ridge), track);
}

// Beads that sit still, slowly swelling and drying. Returns the lens vector (xy) and the mask (z).
float3 stillDrops(float2 p, float t, float seed) {
    float2 id = floor(p);
    float2 f = fract(p) - 0.5;
    float n = hash21(id + float2(seed));
    float2 o = (hash22(id + float2(3.3, seed)) - 0.5) * 0.55;
    float life = fract(t * 0.05 * (0.5 + n) + n * 5.0);
    float rad = (0.07 + 0.2 * n * n) * smoothstep(0.0, 0.08, life) * (1.0 - smoothstep(0.75, 1.0, life));
    float2 q = (f - o) * float2(1.0 + 0.25 * (hash21(id + float2(1.7)) - 0.5), 1.0) / max(rad, 0.0001);
    float m = smoothstep(1.0, 0.75, length(q)) * step(0.45, hash21(id + float2(8.1, seed))) * step(0.0001, rad);
    return float3(q * m, m);
}

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float Am = min(A, 1.0);
    float2 p = xy / max(uSize, 1.0);
    float t = uTime * uSpeed;
    float4 d1 = runningDrops(p, t, 1.0);
    float4 d2 = runningDrops(p * 1.9 + float2(4.3, 1.1), t * 1.15, 2.0);
    float track = clamp(max(d1.w, d2.w), 0.0, 1.0);
    // A running drop sweeps up the still beads in its way.
    float keep = uStatic * (1.0 - track) * (1.0 - max(d1.z, d2.z));
    float3 s1 = stillDrops(p * 4.5, t, 1.0) * keep;
    float3 s2 = stillDrops(p * 9.0 + float2(3.3), t, 2.0) * keep * (1.0 - s1.z);
    float2 lens = d1.xy + d2.xy * (1.0 - d1.z) + s1.xy + s2.xy;
    float mask = clamp(max(max(d1.z, d2.z), max(s1.z, s2.z)), 0.0, 1.0);

    // Mist covers the glass, in patches when the coverage is below 1, and is wiped clear by water.
    float patchy = fbm(xy / uDensity * 0.004 + float2(0.0, t * 0.01));
    float misted = smoothstep(1.0 - uBlurCover * 1.35, 1.25 - uBlurCover * 1.35, patchy);
    float clear = clamp(mask + track * 0.9 * uTrails, 0.0, 1.0);
    float mist = misted * (1.0 - clear) * Am;

    // A drop shows the scene behind it upside down and shrunk, so the lens vector is flipped.
    float4 col = disp(xy, -lens * uRefract * A, uChroma);
    col = soften(col, xy, mist, 0.6);
    float3 rgb = mix(col.rgb, uFogColor.rgb, mist * uFog * 0.32);

    // Each bead is dark along its upper edge, gathers light along its lower edge, and carries one glint.
    float rho = clamp(dot(lens, lens), 0.0, 1.0);
    rgb *= 1.0 - mask * rho * rho * (0.06 + 0.2 * clamp(-lens.y, 0.0, 1.0)) * Am;
    rgb += float3(mask * (0.05 + rho * smoothstep(0.1, 1.0, lens.y) * 0.35) * Am);
    // The side of a rivulet that faces the light shines.
    rgb += float3(mask * rho * smoothstep(0.35, 1.0, -lens.x) * (1.0 - abs(lens.y)) * 0.16 * Am);
    float2 g = float2(0.35, 0.4);
    float spec = smoothstep(0.3, 0.08, length(d1.xy + g)) * d1.z + smoothstep(0.3, 0.08, length(d2.xy + g)) * d2.z
        + smoothstep(0.3, 0.08, length(s1.xy + g)) * s1.z * 0.8;
    rgb += float3(spec * 0.55 * Am);
    return fin(rgb, col.a);
}
"""
    }
}
