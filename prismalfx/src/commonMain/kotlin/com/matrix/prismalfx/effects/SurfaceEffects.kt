package com.matrix.prismalfx.effects

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.matrix.prismalfx.FxPoint
import com.matrix.prismalfx.LiquidMotion
import com.matrix.prismalfx.LiquidShape
import com.matrix.prismalfx.PrismalColors
import com.matrix.prismalfx.PrismalEffect
import com.matrix.prismalfx.PrismalFrame
import com.matrix.prismalfx.PrismalShaderLib
import com.matrix.prismalfx.PrismalTiming
import com.matrix.prismalfx.PrismalUniforms
import com.matrix.prismalfx.fallbackEdgeGlow
import com.matrix.prismalfx.fallbackOrb
import com.matrix.prismalfx.fallbackRing
import com.matrix.prismalfx.fallbackScrim
import com.matrix.prismalfx.farthestCorner
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * A sheet of fluted glass slides over the screen: every rib is a small lens that squeezes and repeats what
 * is behind it, so shapes and colours stay readable but text does not. Runs until stopped. Made for privacy,
 * a locked or paused state, and the layer behind a dialog.
 *
 * @param ribWidth width of one rib.
 * @param strength how strongly each rib bends the content; above 1 it flips it.
 * @param angle tilt of the ribs in degrees; 0 is upright.
 * @param tint colour of the glass; its alpha sets the strength.
 * @param shine strength of the line of light on each rib.
 * @param chromaticAberration colour fringing toward the edges of each rib, 0..1.
 * @param blur frost of the glass.
 * @param blurCoverage how much of each rib is frosted: 0 only its edges, 1 all of it.
 */
@Immutable
data class FlutedGlass(
    val ribWidth: Dp = 20.dp,
    val strength: Float = 0.7f,
    val angle: Float = 0f,
    val tint: Color = PrismalColors.Ice.copy(alpha = 0.12f),
    val shine: Float = 0.6f,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 6.dp,
    override val blurCoverage: Float = 0.5f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 750.milliseconds, fadeOut = 600.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        dp("uRib", ribWidth)
        float("uStrength", strength)
        float("uAngle", angle * PI.toFloat() / 180f)
        color("uTint", tint)
        float("uShine", shine)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackScrim(tint.copy(alpha = 1f), (0.15f + tint.alpha) * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uRib;
uniform float uStrength;
uniform float uAngle;
uniform float4 uTint;
uniform float uShine;

half4 main(float2 xy) {
    float A = clamp(uIntensity, 0.0, 1.5);
    float w = max(uRib, 2.0);
    float2 u = rot(xy - 0.5 * uRes, -uAngle);
    float c = u.x / w;
    float f = fract(c) - 0.5;
    // The sheet slides in rib by rib, from one side to the other.
    float span = abs(cos(uAngle)) * uRes.x + abs(sin(uAngle)) * uRes.y;
    float place = (floor(c) + 0.5) * w / max(span, 1.0) + 0.5;
    float k = smoothstep(place - 0.25, place, uAmount * 1.25) * min(A, 1.0);
    float e = abs(f) * 2.0;

    float2 off = rot(float2(-f * w * 2.0 * uStrength * max(A, 1.0), 0.0), uAngle) * k;
    float4 col = disp(xy, off, uChroma * e);
    col = soften(col, xy + off, k * mix(e * e, 1.0, uBlurCover), 0.2);
    float3 rgb = mix(col.rgb, uTint.rgb, clamp(uTint.a * k, 0.0, 1.0));
    // Each rib is dark in the seam and carries a line of light on one side.
    rgb *= 1.0 - 0.22 * k * pow(e, 4.0);
    rgb += float3(exp(-pow((f + 0.26) * 10.0, 2.0)) * uShine * 0.16 * k);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * The screen turns into a wall of glass bricks in a wave from one corner to the other, each brick a thick
 * lens with a bevelled edge, and then goes flat again. Plays once; scrub or pause it to hold the wall.
 * Made for a theme or layout change, and for covering a screen while it reloads.
 *
 * @param blockSize size of one brick.
 * @param strength how strongly each brick bends the content, 0..1.
 * @param bevel strength of the dark joints and lit edges.
 * @param tint colour of the glass; its alpha sets the strength.
 * @param chromaticAberration colour fringing toward the edge of each brick, 0..1.
 * @param blur frost of the frosted bricks.
 * @param blurCoverage share of the bricks that are frosted, 0..1.
 */
@Immutable
data class GlassBlocks(
    val blockSize: Dp = 64.dp,
    val strength: Float = 0.45f,
    val bevel: Float = 0.7f,
    val tint: Color = PrismalColors.Ice.copy(alpha = 0.2f),
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 10.dp,
    override val blurCoverage: Float = 0.4f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(1.9.seconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        dp("uSize", blockSize)
        float("uStrength", strength)
        float("uBevel", bevel)
        color("uTint", tint)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val bell = sin(PI.toFloat() * frame.progress)
        fallbackScrim(tint.copy(alpha = 1f), 0.3f * tint.alpha * bell * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uSize;
uniform float uStrength;
uniform float uBevel;
uniform float4 uTint;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float cell = max(uSize, 6.0);
    float2 g = xy / cell;
    float2 id = floor(g);
    float2 f = fract(g) - 0.5;
    // Bricks nearer the top left turn first.
    float wave = ((id.x + 0.5) * cell / uRes.x + (id.y + 0.5) * cell / uRes.y) * 0.5;
    float lp = clamp(uProgress * 1.5 - wave * 0.5, 0.0, 1.0);
    float k = pow(max(sin(PI * lp), 0.0), 0.6) * A;
    float km = min(k, 1.0);
    float e = max(abs(f.x), abs(f.y)) * 2.0;

    float2 off = -f * cell * uStrength * (0.25 + 1.1 * e * e) * k;
    float4 col = disp(xy, off, uChroma * (0.15 + 0.5 * e));
    float rnd = hash21(id + float2(2.3));
    col = soften(col, xy + off, step(rnd, uBlurCover) * (0.5 + 0.5 * hash21(id + float2(6.1))) * km, 0.5);
    float3 rgb = mix(col.rgb, uTint.rgb, clamp(uTint.a * km * (0.3 + 0.7 * rnd), 0.0, 1.0));
    float joint = smoothstep(0.86, 1.0, e);
    rgb *= 1.0 - 0.45 * joint * uBevel * km;
    // Light from the upper left catches two edges of every brick, and the opposite two are in shade.
    float lit2 = smoothstep(0.7, 0.9, max(-f.x, -f.y) * 2.0) * (1.0 - joint);
    float shade = smoothstep(0.7, 0.9, max(f.x, f.y) * 2.0) * (1.0 - joint);
    rgb += float3(lit2 * 0.2 * uBevel * km);
    rgb *= 1.0 - shade * 0.14 * uBevel * km;
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * The glass breaks from one point: cracks shoot out to the edges and ring the point of impact, the pieces
 * between them shift a little, and light catches the broken edges. Plays once and mends as it fades. Made
 * for an error, a destructive action, or a hard hit in a game.
 *
 * @param origin the point of impact.
 * @param cracks number of cracks running outward, 3..24.
 * @param ringSpacing distance between the cracks that ring the impact.
 * @param shift how far the pieces move out of place.
 * @param glint how brightly the broken edges catch the light.
 * @param chromaticAberration colour fringing in the shifted pieces, 0..1.
 * @param blur frost of the pieces that were crazed by the impact.
 * @param blurCoverage share of the pieces that are crazed, 0..1.
 */
@Immutable
data class CrackedGlass(
    val origin: FxPoint = FxPoint.Center,
    val cracks: Int = 11,
    val ringSpacing: Dp = 74.dp,
    val shift: Dp = 7.dp,
    val glint: Float = 0.8f,
    override val chromaticAberration: Float = 0.6f,
    override val blur: Dp = 3.dp,
    override val blurCoverage: Float = 0.3f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming(duration = 2.4.seconds, fadeOut = 500.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        point("uOrigin", origin)
        float("uCracks", cracks.toFloat())
        dp("uRing", ringSpacing)
        dp("uShift", shift)
        float("uGlint", glint)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val o = origin.resolve(size)
        fallbackOrb(o, farthestCorner(o) * 0.4f, Color.White, 0.35f * glint * (1f - frame.progress) * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uOrigin;
uniform float uCracks;
uniform float uRing;
uniform float uShift;
uniform float uGlint;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float p = clamp(uProgress, 0.0, 1.0);
    float2 v = xy - uOrigin;
    float r = length(v);
    float maxR = length(max(uOrigin, uRes - uOrigin));
    float count = clamp(uCracks, 3.0, 24.0);
    // The cracks run out to the edges in the first fifth of the time.
    float reach = maxR * 1.05 * (1.0 - pow(1.0 - clamp(p / 0.2, 0.0, 1.0), 3.0));
    float grown = smoothstep(reach, reach - 30.0 * uDensity, r) * step(0.0005, p);

    // Sectors between the cracks; the cracks wander a little as they go.
    float sa = atan(v.y, v.x) / TAU * count + (vnoise(float2(r / (70.0 * uDensity), 3.0)) - 0.5) * 0.6;
    float sid = floor(sa);
    float dRad = (0.5 - abs(fract(sa) - 0.5)) * TAU / count * r;
    // Each sector is cut across at its own distances from the impact.
    float ring = max(uRing, 4.0);
    float rr = r / ring + hash21(float2(sid, 4.4));
    float rid = floor(rr);
    float dRing = (0.5 - abs(fract(rr) - 0.5)) * ring;
    float cut = step(0.4, hash21(float2(sid, floor(rr + 0.5) + 0.5)));

    float2 pid = float2(sid, rid);
    float2 rnd = hash22(pid + float2(1.3));
    float2 off = (rnd - 0.5) * 2.0 * uShift * grown * A;
    float4 col = disp(xy, off, uChroma);
    col = soften(col, xy + off, step(hash21(pid + float2(8.8)), uBlurCover) * grown * min(A, 1.0), 0.8);
    float3 rgb = col.rgb * (1.0 + (rnd.x - 0.5) * 0.18 * grown * min(A, 1.0));

    float thin = 0.9 * uDensity;
    float line = max(exp(-dRad / thin), exp(-dRing / thin) * cut) * grown;
    float halo = max(exp(-dRad / (thin * 5.0)), exp(-dRing / (thin * 5.0)) * cut) * grown;
    float catchl = 0.35 + 0.65 * hash21(pid + float2(5.1));
    rgb *= 1.0 - 0.45 * line * min(A, 1.0);
    rgb += float3((line * catchl + halo * 0.12) * uGlint * A);
    // The glass is crushed white at the point of impact.
    rgb += float3(exp(-r / (12.0 * uDensity)) * 0.5 * grown * A);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * A calm frame of frosted glass lies round the screen and leaves the middle clear. Where the frost
 * ends there is a thin bevel that bends the content and catches the light. Runs until stopped. Made for
 * focus and reading modes, a camera or call screen, and drawing the eye to the middle.
 *
 * @param width how far the frost reaches in from the border.
 * @param tint colour of the frosted glass; its alpha sets the strength.
 * @param bevel strength of the light on the inner edge of the frame.
 * @param refraction how far that edge bends the content.
 * @param grain how sandblasted the frost looks: 0 is a smooth blur, 1 coarse.
 * @param cornerRadius corner radius of the screen; by default the one the device reports.
 * @param chromaticAberration colour fringing in the bevel, 0..1.
 * @param blur frost of the frame.
 * @param blurCoverage how much of the width of the frame is fully frosted; the rest fades out toward the bevel.
 */
@Immutable
data class FrostedEdge(
    val width: Dp = 40.dp,
    val tint: Color = PrismalColors.Ice.copy(alpha = 0.14f),
    val bevel: Float = 0.7f,
    val refraction: Dp = 4.dp,
    val grain: Float = 0.3f,
    val cornerRadius: Dp = Dp.Unspecified,
    override val chromaticAberration: Float = 0.2f,
    override val blur: Dp = 9.dp,
    override val blurCoverage: Float = 0.85f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 600.milliseconds, fadeOut = 450.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        dp("uWidth", width)
        color("uTint", tint)
        float("uBevel", bevel)
        dp("uRefract", refraction)
        float("uGrain", grain)
        corner("uCorner", cornerRadius)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackEdgeGlow(listOf(tint.copy(alpha = 1f)), width.toPx(), (0.25f + tint.alpha) * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uWidth;
uniform float4 uTint;
uniform float uBevel;
uniform float uRefract;
uniform float uGrain;
uniform float uCorner;

float window(float2 xy, float w) {
    return sdRoundRect(xy - 0.5 * uRes, 0.5 * uRes - float2(w), uCorner + w * 0.5);
}

half4 main(float2 xy) {
    float A = clamp(uIntensity, 0.0, 1.5);
    float grow = ease(uAmount);
    float d = max(edgeDist(xy, uCorner), 0.0);
    // The frame grows in from the border as the effect fades in.
    float w = max(uWidth * grow, 0.5);
    // e is the distance out from the clear window in the middle, whose corners are rounder than the screen's.
    float e = window(xy, w);
    float2 n = -float2(window(xy + float2(1.0, 0.0), w) - window(xy - float2(1.0, 0.0), w),
        window(xy + float2(0.0, 1.0), w) - window(xy - float2(0.0, 1.0), w));
    n = n / max(length(n), 0.0001);
    float m = smoothstep(0.0, max(w * (1.0 - clamp(uBlurCover, 0.0, 1.0)), 2.0 * uDensity), e) * grow;
    float x = e / (5.0 * uDensity);
    float bev = exp(-x * x) * grow;

    float2 off = n * bev * uRefract * A;
    float4 col = disp(xy, off, uChroma);
    col = soften(col, xy + off, m * min(A, 1.0), uGrain);
    float3 rgb = mix(col.rgb, uTint.rgb, clamp(uTint.a * m * A, 0.0, 1.0));
    // Light from the upper left: the bevel is bright where it faces it and in shade where it faces away.
    float facing = 0.5 + 0.5 * dot(n, normalize(float2(0.6, 0.8)));
    rgb += float3(bev * uBevel * 0.22 * facing * facing * min(A, 1.2));
    rgb *= 1.0 - bev * uBevel * 0.14 * (1.0 - facing) * (1.0 - facing) * min(A, 1.0);
    rgb += float3(exp(-d / (1.3 * uDensity)) * 0.14 * grow * min(A, 1.0));
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * The screen gives under a finger like soft glass: a dent that pulls the content in, darker in the middle,
 * with light on the far wall and shade on the near one. Runs until stopped. Let it follow a finger with
 * `handle.followLiquid { fingerPosition }`. Made for press and hold, drag handles, and force-touch feedback.
 *
 * @param center middle of the dent.
 * @param radius size of the dent.
 * @param depth how deep it is, 0..1.
 * @param rimLight strength of the light and shade on its walls.
 * @param motion how it is deformed by its own movement; `followLiquid` sets it.
 * @param chromaticAberration colour fringing on the walls of the dent, 0..1.
 * @param blur blur of the content at the bottom of the dent.
 * @param blurCoverage how far that blur reaches from the middle toward the walls.
 */
@Immutable
data class GlassPress(
    override val center: FxPoint = FxPoint.Center,
    val radius: Dp = 130.dp,
    val depth: Float = 0.5f,
    val rimLight: Float = 0.7f,
    override val motion: LiquidMotion = LiquidMotion.Rest,
    override val chromaticAberration: Float = 0.5f,
    override val blur: Dp = 5.dp,
    override val blurCoverage: Float = 0.4f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 180.milliseconds, fadeOut = 350.milliseconds),
) : PrismalEffect(), LiquidShape {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun moved(center: FxPoint, motion: LiquidMotion): PrismalEffect =
        copy(center = center, motion = motion)

    override fun PrismalUniforms.uniforms() {
        point("uCenter", center)
        dp("uRadius", radius)
        float("uDepth", depth)
        float("uRim", rimLight)
        motion("uMotion", motion, radius.value * density)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val c = this@GlassPress.center.resolve(size)
        fallbackOrb(c, radius.toPx(), Color.Black, 0.3f * depth * frame.amount * intensity)
        fallbackRing(c, radius.toPx() * 0.8f, 2f, Color.White, 0.3f * rimLight * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uCenter;
uniform float uRadius;
uniform float uDepth;
uniform float uRim;
uniform float4 uMotion;

half4 main(float2 xy) {
    float A = clamp(uIntensity, 0.0, 1.5);
    float2 v0 = xy - uCenter;
    float2 v = liquid(v0, uMotion);
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float q = r / max(uRadius, 1.0);
    float K = uDepth * ease(uAmount) * A;
    // The profile of the dent, and how steep its wall is.
    float f = pow(max(1.0 - q * q, 0.0), 2.0);
    float wall = 2.6 * q * max(1.0 - q * q, 0.0);

    float2 off = v0 * K * f * 0.75;
    float4 col = disp(xy, off, uChroma * (0.3 + wall));
    col = soften(col, xy + off, pow(f, mix(4.0, 0.4, uBlurCover)) * min(K * 2.0, 1.0), 0.0);
    float3 rgb = col.rgb * (1.0 - 0.3 * K * f);
    float2 L = normalize(float2(-0.6, -0.8));
    float away = 0.5 - 0.5 * dot(dir, L);
    rgb += float3(wall * K * uRim * 0.32 * away * away);
    rgb *= 1.0 - wall * K * uRim * 0.3 * (1.0 - away) * (1.0 - away);
    return fin(rgb, col.a);
}
"""
    }
}
