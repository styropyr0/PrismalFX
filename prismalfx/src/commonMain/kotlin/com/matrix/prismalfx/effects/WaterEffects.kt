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
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Something drops into the screen: the surface dips and rebounds at the centre, a ring with ripples behind
 * it runs outward and dies away. Plays once. Made for a drop, a like, a
 * payment going through, or adding something.
 *
 * @param origin where the drop lands.
 * @param radius how far the ring travels.
 * @param thickness width of the ring and of the ripples behind it.
 * @param refraction how far the water bends the content.
 * @param color colour of the light on the water.
 * @param chromaticAberration colour fringing in the ring, 0..1.
 * @param blur blur of the water thrown up around the ring.
 * @param blurCoverage how wide a belt around the ring is blurred.
 */
@Immutable
data class Splash(
    val origin: FxPoint = FxPoint.Center,
    val radius: Dp = 170.dp,
    val thickness: Dp = 16.dp,
    val refraction: Dp = 18.dp,
    val color: Color = PrismalColors.Ice,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 8.dp,
    override val blurCoverage: Float = 0.3f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(1.2.seconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        point("uOrigin", origin)
        dp("uRadius", radius)
        dp("uThick", thickness)
        dp("uRefract", refraction)
        color("uColor", color)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val o = origin.resolve(size)
        val a = (1f - frame.progress) * frame.amount * intensity
        fallbackRing(o, frame.progress * radius.toPx(), thickness.toPx() * 0.4f, color, 0.7f * a)
        fallbackOrb(o, radius.toPx() * 0.35f, color, 0.5f * a)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uOrigin;
uniform float uRadius;
uniform float uThick;
uniform float uRefract;
uniform float4 uColor;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float p = clamp(uProgress, 0.0, 1.0);
    float2 v = xy - uOrigin;
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float thick = max(uThick, 1.0);
    float life = pow(1.0 - p, 1.3);
    float front = uRadius * (1.0 - pow(1.0 - p, 2.4));
    float x = (r - front) / thick;
    // The ring, with ripples that die away behind it.
    float slope = (-2.2 * sin(2.2 * x) - 0.6 * x * cos(2.2 * x)) * exp(-0.3 * x * x) * smoothstep(2.6, 1.2, x);
    float2 off = dir * slope * uRefract * 0.6 * life * A;

    // The centre dips and comes back up, which swells what is under it a little.
    float bump = exp(-r * r / (thick * thick * 5.0)) * sin(PI * clamp(p / 0.5, 0.0, 1.0)) * A;
    off -= v * bump * 0.22;

    float4 col = disp(xy, off, uChroma);
    float wide = 1.0 + uBlurCover * 7.0;
    col = soften(col, xy + off, exp(-x * x / (wide * wide)) * life * min(A, 1.0), 0.4);
    float3 rgb = lit(col.rgb, uColor.rgb, (max(slope, 0.0) * 0.3 * life + bump * 0.08) * A);
    rgb *= 1.0 - 0.1 * max(-slope, 0.0) * life * min(A, 1.0);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * Rain falls on a still pond: here and there a drop lands and a ring spreads out and fades, crossing the
 * others. Runs until stopped. Made for ambient screens, idle states and weather.
 *
 * @param rate how often drops land.
 * @param spacing rough distance between drops; smaller means more of them at once.
 * @param ringWidth width of the rings.
 * @param refraction how far the rings bend the content.
 * @param color colour of the light on the rings; its alpha sets the strength.
 * @param chromaticAberration colour fringing on the rings, 0..1.
 * @param blur blur of the water where a ring is passing.
 * @param blurCoverage how wide a belt around each ring is blurred.
 */
@Immutable
data class PondRipples(
    val rate: Float = 1f,
    val spacing: Dp = 190.dp,
    val ringWidth: Dp = 13.dp,
    val refraction: Dp = 13.dp,
    val color: Color = PrismalColors.Ice,
    override val chromaticAberration: Float = 0.35f,
    override val blur: Dp = 5.dp,
    override val blurCoverage: Float = 0.4f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 600.milliseconds, fadeOut = 800.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        float("uRate", rate)
        dp("uSpacing", spacing)
        dp("uWidth", ringWidth)
        dp("uRefract", refraction)
        color("uColor", color)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackScrim(color.copy(alpha = 1f), 0.08f * color.alpha * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uRate;
uniform float uSpacing;
uniform float uWidth;
uniform float uRefract;
uniform float4 uColor;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float cell = max(uSpacing, 8.0);
    float w = max(uWidth, 1.0);
    float2 id = floor(xy / cell);
    float2 off = float2(0.0);
    float light = 0.0;
    float mist = 0.0;
    // Each cell of a grid lands one drop after another, each somewhere else in the cell.
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float2 cid = id + float2(float(i), float(j));
            float rnd = hash21(cid + float2(2.9));
            float tt = uTime * uRate * (0.32 + 0.3 * rnd) + rnd * 11.0;
            float ph = fract(tt);
            float2 c = (cid + float2(0.5) + (hash22(cid + float2(floor(tt) * 1.37)) - 0.5) * 0.85) * cell;
            float2 v = xy - c;
            float r = length(v);
            float x = (r - ph * cell * 1.25) / w;
            float env = (1.0 - ph) * (1.0 - ph) * smoothstep(0.0, 0.06, ph);
            float e = exp(-0.3 * x * x) * env;
            float slope = (-1.9 * sin(1.9 * x) - 0.6 * x * cos(1.9 * x)) * e;
            off += v / max(r, 0.001) * slope;
            light += max(slope, 0.0);
            mist += exp(-x * x / ((1.0 + uBlurCover * 6.0) * (1.0 + uBlurCover * 6.0))) * env;
        }
    }
    off *= uRefract * 0.38 * A;
    float4 col = disp(xy, off, uChroma);
    col = soften(col, xy + off, clamp(mist, 0.0, 1.0) * min(A, 1.0), 0.0);
    float3 rgb = lit(col.rgb, uColor.rgb, light * 0.22 * uColor.a * A);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * The whole screen sinks under water: it sways in a slow swell, takes the colour of the water and loses
 * focus with depth, while a net of light plays over it and shafts of sun come down from above. Runs until
 * stopped. Made for focus and sleep modes, a paused game, or a muted state.
 *
 * @param color colour of the water.
 * @param depth how strongly the water colours the content, 0..1. It deepens toward the bottom.
 * @param swell how far the content sways.
 * @param caustics brightness of the net of light.
 * @param rays brightness of the shafts of sun.
 * @param chromaticAberration colour fringing of the swaying content, 0..1.
 * @param blur how far out of focus the content is at the bottom of the screen.
 * @param blurCoverage how high up that loss of focus reaches; 1 blurs the whole screen.
 */
@Immutable
data class Underwater(
    val color: Color = Color(0xFF1FA8C9),
    val depth: Float = 0.55f,
    val swell: Dp = 9.dp,
    val caustics: Float = 0.6f,
    val rays: Float = 0.5f,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 6.dp,
    override val blurCoverage: Float = 0.5f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 900.milliseconds, fadeOut = 900.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        color("uColor", color)
        float("uDepth", depth)
        dp("uSwell", swell)
        float("uCaustics", caustics)
        float("uRays", rays)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackFill(1f, color.copy(alpha = 0.6f), color, 0.5f * depth * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float4 uColor;
uniform float uDepth;
uniform float uSwell;
uniform float uCaustics;
uniform float uRays;

half4 main(float2 xy) {
    float A = uAmount * clamp(uIntensity, 0.0, 1.5);
    float2 q = xy / uDensity;
    float t = uTime;
    float deep = clamp(xy.y / uRes.y, 0.0, 1.0);
    float2 wv = float2(
        sin(q.y * 0.019 + t * 0.9) + 0.5 * sin(q.y * 0.043 - t * 1.3 + q.x * 0.011),
        0.6 * cos(q.x * 0.017 + t * 0.7) + 0.3 * sin(q.x * 0.039 + q.y * 0.008 - t * 1.1));
    float2 off = wv * uSwell * A;
    float4 col = disp(xy, off, uChroma * (0.2 + 0.25 * length(wv)));
    col = soften(col, xy + off, smoothstep(1.0 - uBlurCover * 1.1, 1.0, deep + 0.15) * min(A, 1.0), 0.0);

    float k = clamp(uDepth * (0.4 + 0.6 * deep) * A, 0.0, 1.0);
    float3 rgb = mix(col.rgb, col.rgb * (uColor.rgb * 1.25 + float3(0.1)) + uColor.rgb * 0.1, k);

    // A net of light: bright where two travelling waves cancel.
    float2 cp = q * 0.013 + wv * 0.12;
    float c1 = sin(cp.x * 3.1 + t * 0.8 + 1.6 * sin(cp.y * 2.3 + t * 0.5));
    float c2 = sin(cp.y * 3.4 - t * 0.6 + 1.6 * sin(cp.x * 2.7 - t * 0.4));
    float net = pow(1.0 - abs(c1 + c2) * 0.5, 7.0);
    // Shafts of sun, slanted, strongest at the top.
    float rx = q.x * 0.011 + q.y * 0.0035;
    float ray = pow(0.5 + 0.5 * sin(rx * 5.0 + 2.0 * sin(rx * 2.3 + t * 0.3) + t * 0.2), 3.0) * pow(1.0 - deep, 1.5);
    float3 sun = mix(float3(1.0), uColor.rgb, 0.35);
    rgb += sun * (net * uCaustics * 0.3 * (1.0 - 0.6 * deep) + ray * uRays * 0.16) * A;
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * A wave runs up the screen from the bottom with a lacy edge of foam, stands for a moment, and draws back
 * leaving the glass wet. Plays once. Made for refresh, clearing a list, or a new page washing in.
 *
 * @param reach how far up the screen the wave runs, 0..1.
 * @param color colour of the water; its alpha sets the strength.
 * @param foam how white the edge of the wave is, 0..1.
 * @param refraction how far the water bends the content.
 * @param roughness how uneven the edge of the wave is.
 * @param cornerRadius corner radius of the screen; by default the one the device reports.
 * @param chromaticAberration colour fringing of the content under the water, 0..1.
 * @param blur blur of the content under deep water.
 * @param blurCoverage how close to the edge of the wave the blur starts; 1 blurs right up to it.
 */
@Immutable
data class TideWash(
    val reach: Float = 0.72f,
    val color: Color = Color(0xFF2FB6D6).copy(alpha = 0.7f),
    val foam: Float = 0.8f,
    val refraction: Dp = 12.dp,
    val roughness: Dp = 46.dp,
    val cornerRadius: Dp = Dp.Unspecified,
    override val chromaticAberration: Float = 0.35f,
    override val blur: Dp = 7.dp,
    override val blurCoverage: Float = 0.5f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(2.6.seconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        float("uReach", reach)
        color("uColor", color)
        float("uFoam", foam)
        dp("uRefract", refraction)
        dp("uRough", roughness)
        corner("uCorner", cornerRadius)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val level = reach * sin(PI.toFloat() * frame.progress)
        fallbackFill(level, Color.White, color.copy(alpha = 1f), 0.5f * color.alpha * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uReach;
uniform float4 uColor;
uniform float uFoam;
uniform float uRefract;
uniform float uRough;
uniform float uCorner;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float p = clamp(uProgress, 0.0, 1.0);
    float2 q = xy / uDensity;
    float t = uTime;
    // The wave runs up fast and draws back slowly.
    float pp = pow(p, 0.7);
    float lv = uReach * sin(PI * pp);
    float wob = (fbm(float2(q.x * 0.011, t * 0.35)) - 0.5) * 2.0 * uRough + sin(q.x * 0.021 + t * 2.2) * uRough * 0.12;
    float y0 = uRes.y * (1.0 - lv) + wob * sin(PI * pp);
    // The water climbs a little where it meets the sides of the screen.
    float side = min(xy.x, uRes.x - xy.x);
    y0 -= 12.0 * uDensity * exp(-side / (16.0 * uDensity)) * sin(PI * pp);
    // It lies inside the screen, so its edge follows the rounded corners at the bottom.
    float wall = max(edgeDist(xy, uCorner), 0.0);
    float dd = (xy.y - y0) / uDensity;
    float inw = smoothstep(-2.0, 5.0, dd) * step(0.002, lv);
    float deepw = clamp(dd / 260.0, 0.0, 1.0);

    float2 off = float2(sin(q.y * 0.05 + t * 3.0), cos(q.x * 0.04 - t * 2.2)) * uRefract * 0.45 * inw;
    off.y -= exp(-dd * dd / 500.0) * uRefract * 1.2 * inw;
    off += edgeNormal(xy, uCorner) * exp(-wall / (14.0 * uDensity)) * uRefract * 0.9 * inw;
    off *= A;
    float4 col = disp(xy, off, uChroma);
    col = soften(col, xy + off, inw * smoothstep(0.0, 1.0 - uBlurCover * 0.95, deepw + 0.03) * min(A, 1.0), 0.0);
    float3 rgb = mix(col.rgb, uColor.rgb, clamp(uColor.a * 0.4 * inw * (0.35 + 0.65 * deepw) * A, 0.0, 1.0));

    // Foam: a bright line at the very edge, and lace that thins out behind it.
    float lace = smoothstep(0.42, 0.7, fbm(q * 0.045 + float2(t * 0.2, t * 0.6)));
    float fm = (exp(-max(dd, 0.0) / 22.0) * lace + exp(-dd * dd / 14.0)) * inw;
    // Foam gathers along the walls and round the corners, and the water bends the light there.
    float rim = exp(-wall / (7.0 * uDensity)) * inw;
    fm += rim * (0.35 + 0.45 * lace);
    rgb = mix(rgb, float3(1.0), clamp(fm * uFoam * A, 0.0, 1.0));

    // What the wave has left is wet: a little darker, with a faint sheen.
    float top = uRes.y * (1.0 - (pp > 0.5 ? uReach : lv));
    float wet = smoothstep(top - 4.0, top + 20.0 * uDensity, xy.y - wob) * (1.0 - inw) * (1.0 - p) * step(0.5, pp) * min(A, 1.0);
    rgb *= 1.0 - 0.14 * wet;
    rgb += float3(0.07 * wet * vnoise(q * 0.06 + float2(0.0, t * 0.1)));
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * Hot air rises off the bottom of the screen and the content shimmers through it, with a glow where the
 * heat comes from. Runs until stopped. Made for a warning, a device running hot, or a fast charge.
 *
 * @param height how far up the screen the shimmer reaches, 0..1.
 * @param strength how far the content is displaced.
 * @param speed how fast the air rises.
 * @param color colour of the glow at the bottom; its alpha sets the strength.
 * @param chromaticAberration colour fringing in the shimmer, 0..1.
 * @param blur softening of the content seen through the hot air.
 * @param blurCoverage how far up from the bottom that softening reaches.
 */
@Immutable
data class HeatHaze(
    val height: Float = 0.7f,
    val strength: Dp = 7.dp,
    val speed: Float = 1f,
    val color: Color = Color(0xFFFF7A2E).copy(alpha = 0.5f),
    override val chromaticAberration: Float = 0.6f,
    override val blur: Dp = 4.dp,
    override val blurCoverage: Float = 0.5f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 700.milliseconds, fadeOut = 700.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        float("uHeight", height)
        dp("uStrength", strength)
        float("uSpeed", speed)
        color("uColor", color)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackFill(height * 0.5f, Color.Transparent, color.copy(alpha = 1f), color.alpha * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uHeight;
uniform float uStrength;
uniform float uSpeed;
uniform float4 uColor;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float2 q = xy / uDensity;
    float t = uTime * uSpeed;
    float up = 1.0 - xy.y / uRes.y;
    float m = pow(1.0 - smoothstep(0.0, max(uHeight, 0.01), up), 1.5);
    // Two sizes of rising eddies.
    float n1 = fbm(float2(q.x * 0.02, q.y * 0.034 + t * 1.6));
    float n2 = fbm(float2(q.x * 0.047 + 7.0, q.y * 0.07 + t * 2.7));
    float2 off = float2((n1 - 0.5) + (n2 - 0.5) * 0.5, (n2 - 0.5) * 0.45) * 2.4 * uStrength * m * A;
    float4 col = disp(xy, off, uChroma * 1.6);
    col = soften(col, xy + off, (1.0 - smoothstep(0.0, max(uHeight * uBlurCover * 1.6, 0.01), up)) * min(A, 1.0), 0.0);
    float3 rgb = lit(col.rgb, uColor.rgb, uColor.a * pow(m, 3.0) * (0.55 + 0.45 * n1) * A);
    return fin(rgb, col.a);
}
"""
    }
}
