package com.matrix.prismalfx.effects

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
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
import com.matrix.prismalfx.fallbackBand
import com.matrix.prismalfx.fallbackEdgeGlow
import com.matrix.prismalfx.fallbackOrb
import com.matrix.prismalfx.fallbackScrim
import kotlin.math.PI
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * A pulse of light leaves one point on the border and runs round the screen both ways, the glass swelling
 * under it, until the two halves meet on the far side in a flash. Plays once. Made for a notification, a
 * fingerprint or face unlock, or a charger being plugged in.
 *
 * @param origin where the pulse starts; the nearest point of the border is used.
 * @param width how far the light reaches in from the border.
 * @param length length of the tail behind each pulse, as a fraction of the border.
 * @param color colour of the pulse as it sets off.
 * @param endColor colour it has turned by the time the halves meet.
 * @param refraction how far the content is bent under the pulse.
 * @param cornerRadius corner radius of the screen; by default the one the device reports.
 * @param chromaticAberration colour fringing of the content under the pulse, 0..1.
 * @param blur frost of the glass the pulse swells.
 * @param blurCoverage how far in from the border that frost reaches.
 */
@Immutable
data class EdgePulse(
    val origin: FxPoint = FxPoint.BottomCenter,
    val width: Dp = 26.dp,
    val length: Float = 0.16f,
    val color: Color = PrismalColors.Cyan,
    val endColor: Color = PrismalColors.Violet,
    val refraction: Dp = 14.dp,
    val cornerRadius: Dp = Dp.Unspecified,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 8.dp,
    override val blurCoverage: Float = 0.35f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(1.3.seconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        point("uOrigin", origin)
        dp("uWidth", width)
        float("uLength", length)
        color("uColor", color)
        color("uColor2", endColor)
        dp("uRefract", refraction)
        corner("uCorner", cornerRadius)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val a = (1f - frame.progress) * frame.amount * intensity
        fallbackEdgeGlow(listOf(color, endColor), width.toPx() * 1.5f, a)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uOrigin;
uniform float uWidth;
uniform float uLength;
uniform float4 uColor;
uniform float4 uColor2;
uniform float uRefract;
uniform float uCorner;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float p = clamp(uProgress, 0.0, 1.0);
    float d = max(edgeDist(xy, uCorner), 0.0);
    float2 n = edgeNormal(xy, uCorner);
    // Distance along the border from the origin, 0 at the origin and 0.5 on the far side.
    float ds = abs(fract(perim(xy) - perim(uOrigin) + 0.5) - 0.5);
    float head = 0.5 * (1.0 - pow(1.0 - p, 2.2)) * 1.08;
    float x = (ds - head) / max(uLength, 0.01);
    float along = x > 0.0 ? exp(-x * x * 90.0) : exp(x * 2.2);
    float meet = exp(-pow((0.5 - ds) * 9.0, 2.0)) * smoothstep(0.62, 0.8, p);
    float life = 1.0 - smoothstep(0.82, 1.0, p);
    float w = max(uWidth, 1.0);
    float g = clamp(along + meet, 0.0, 1.5) * exp(-d / w) * life * A;

    float2 off = n * g * uRefract;
    float4 col = disp(xy, off, uChroma);
    col = soften(col, xy + off, clamp(along + meet, 0.0, 1.0) * exp(-d / (w * (0.6 + uBlurCover * 2.5))) * life * min(A, 1.0), 0.2);
    float3 tone = mix(uColor.rgb, uColor2.rgb, smoothstep(0.0, 0.5, ds));
    float3 rgb = lit(col.rgb, tone, g * 1.1);
    // A hot line right on the border under the head of the pulse.
    rgb += mix(float3(1.0), tone, 0.4) * exp(-d / (w * 0.14)) * clamp(exp(-x * x * 30.0) + meet, 0.0, 1.0) * life * A * 0.7;
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * Points of light twinkle along the border of the screen, over a thin rim of glass. Runs until stopped.
 * Made for success, a reward, or something new to look at.
 *
 * @param colors four colours the sparkles take along the border.
 * @param width how far in from the border the sparkles sit.
 * @param count how many sparkles there are, 0..1.
 * @param spacing spacing of the sparkles, which also sets how large they are.
 * @param twinkle how fast they come and go.
 * @param refraction how far the rim of glass bends the content.
 * @param cornerRadius corner radius of the screen; by default the one the device reports.
 * @param chromaticAberration colour fringing in the rim of glass, 0..1.
 * @param blur frost of the rim of glass.
 * @param blurCoverage how far in from the border that frost reaches.
 */
@Immutable
data class EdgeSparkle(
    val colors: List<Color> = listOf(PrismalColors.Amber, PrismalColors.Pink, PrismalColors.Cyan, PrismalColors.Mint),
    val width: Dp = 34.dp,
    val count: Float = 0.7f,
    val spacing: Dp = 26.dp,
    val twinkle: Float = 1f,
    val refraction: Dp = 8.dp,
    val cornerRadius: Dp = Dp.Unspecified,
    override val chromaticAberration: Float = 0.35f,
    override val blur: Dp = 5.dp,
    override val blurCoverage: Float = 0.4f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 400.milliseconds, fadeOut = 500.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        palette(colors)
        dp("uWidth", width)
        float("uCount", count)
        dp("uSize", spacing)
        float("uTwinkle", twinkle)
        dp("uRefract", refraction)
        corner("uCorner", cornerRadius)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackEdgeGlow(colors, width.toPx(), 0.5f * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float4 uC1;
uniform float4 uC2;
uniform float4 uC3;
uniform float4 uC4;
uniform float uWidth;
uniform float uCount;
uniform float uSize;
uniform float uTwinkle;
uniform float uRefract;
uniform float uCorner;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float d = max(edgeDist(xy, uCorner), 0.0);
    float2 n = edgeNormal(xy, uCorner);
    float w = max(uWidth, 1.0);
    float band = exp(-d / w);
    float2 off = n * band * band * uRefract * A;
    float4 col = disp(xy, off, uChroma);
    col = soften(col, xy + off, (1.0 - smoothstep(0.0, w * (0.3 + uBlurCover * 1.3), d)) * min(A, 1.0), 0.3);

    float s = perim(xy);
    float3 tone = pal4(s + uTime * 0.03, uC1.rgb, uC2.rgb, uC3.rgb, uC4.rgb);
    float3 rgb = lit(col.rgb, tone, band * band * 0.3 * A);

    // One sparkle at most in each cell of a grid laid along the border.
    float cell = max(uSize, 4.0);
    float2 gp = float2(s * perimLength(), d) / cell;
    float2 id = floor(gp);
    float2 f = fract(gp) - 0.5;
    float rnd = hash21(id + float2(1.7));
    float2 q = f - (hash22(id + float2(3.1)) - 0.5) * 0.5;
    float tw = pow(max(sin(uTime * uTwinkle * (1.6 + 3.0 * rnd) + rnd * TAU), 0.0), 5.0);
    float on = step(1.0 - uCount * 0.8, hash21(id + float2(7.7))) * exp(-d / (w * 0.8));
    float star = exp(-dot(q, q) * 120.0)
        + (exp(-abs(q.x) * 70.0) * exp(-abs(q.y) * 9.0) + exp(-abs(q.y) * 70.0) * exp(-abs(q.x) * 9.0)) * 0.55;
    rgb += mix(float3(1.0), tone, 0.35) * star * tw * on * (0.7 + 0.8 * rnd) * A;
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * A bar of light sweeps across the screen like a scanner, bending the content as it passes and leaving
 * a trace of fine lines that fades behind it. Plays once. Made for scanning a document or a code, a
 * security check, or a search.
 *
 * @param angle direction of travel in degrees; 90 is top to bottom, 0 left to right.
 * @param width thickness of the beam.
 * @param color colour of the beam.
 * @param refraction how far the beam bends the content.
 * @param trace strength of the lines left behind the beam.
 * @param chromaticAberration colour fringing under the beam, 0..1.
 * @param blur blur of the content right under the beam.
 * @param blurCoverage how far behind the beam the blur trails.
 */
@Immutable
data class ScanBeam(
    val angle: Float = 90f,
    val width: Dp = 54.dp,
    val color: Color = PrismalColors.Cyan,
    val refraction: Dp = 18.dp,
    val trace: Float = 0.6f,
    override val chromaticAberration: Float = 0.5f,
    override val blur: Dp = 10.dp,
    override val blurCoverage: Float = 0.3f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(1.5.seconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        float("uAngle", angle * PI.toFloat() / 180f)
        dp("uWidth", width)
        color("uColor", color)
        dp("uRefract", refraction)
        float("uTrace", trace)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackBand(angle * PI.toFloat() / 180f, frame.progress, width.toPx(), color, 0.6f * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uAngle;
uniform float uWidth;
uniform float4 uColor;
uniform float uRefract;
uniform float uTrace;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float2 dir = float2(cos(uAngle), sin(uAngle));
    float span = abs(dir.x) * uRes.x + abs(dir.y) * uRes.y;
    float lo = min(dir.x, 0.0) * uRes.x + min(dir.y, 0.0) * uRes.y;
    float w = max(uWidth, 1.0);
    float pos = lo - w * 2.0 + (span + w * 4.0) * ease(uProgress);
    float along = dot(xy, dir);
    float x = (along - pos) / w;
    float g = exp(-x * x);
    // What the beam has passed keeps a fading trace.
    float behind = step(x, 0.0) * exp(x * 0.5);

    float2 off = dir * (-2.0 * x * g) * uRefract * A;
    float4 col = disp(xy, off, uChroma);
    col = soften(col, xy + off, clamp(g + behind * exp(x * (1.0 - uBlurCover) * 2.0) * uBlurCover * 2.0, 0.0, 1.0) * min(A, 1.0), 0.0);
    float3 rgb = lit(col.rgb, uColor.rgb, g * g * 0.8 * A);
    rgb += mix(float3(1.0), uColor.rgb, 0.5) * exp(-x * x * 60.0) * 0.8 * A;
    float lines = 0.5 + 0.5 * sin(along / (2.2 * uDensity));
    rgb = lit(rgb, uColor.rgb, lines * lines * behind * uTrace * 0.35 * A);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * Everything dims and goes out of focus except a pool of light, whose edge bends the content like the rim
 * of a lens. Runs until stopped. Let it follow a finger with `handle.followLiquid { fingerPosition }`. Made
 * for onboarding, pointing something out, and focus modes.
 *
 * @param center middle of the pool of light.
 * @param radius size of the pool of light.
 * @param softness width of the soft edge of the pool.
 * @param dim how dark everything outside the pool gets, 0..1.
 * @param color colour of the light on the edge of the pool.
 * @param rimLight strength of that light.
 * @param motion how it is deformed by its own movement; `followLiquid` sets it.
 * @param chromaticAberration colour fringing on the edge of the pool, 0..1.
 * @param blur blur of everything outside the pool.
 * @param blurCoverage how close to the pool the blur comes; 1 starts right at its edge.
 */
@Immutable
data class Spotlight(
    override val center: FxPoint = FxPoint.Center,
    val radius: Dp = 110.dp,
    val softness: Dp = 46.dp,
    val dim: Float = 0.62f,
    val color: Color = Color.White,
    val rimLight: Float = 0.5f,
    override val motion: LiquidMotion = LiquidMotion.Rest,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 12.dp,
    override val blurCoverage: Float = 0.6f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 350.milliseconds, fadeOut = 300.milliseconds),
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
        dp("uSoft", softness)
        float("uDim", dim)
        color("uColor", color)
        float("uRim", rimLight)
        motion("uMotion", motion, radius.value * density)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val c = this@Spotlight.center.resolve(size)
        fallbackScrim(Color.Black, dim * 0.6f * frame.amount * intensity)
        fallbackOrb(c, radius.toPx() * 1.4f, color, 0.35f * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uCenter;
uniform float uRadius;
uniform float uSoft;
uniform float uDim;
uniform float4 uColor;
uniform float uRim;
uniform float4 uMotion;

half4 main(float2 xy) {
    float A = clamp(uIntensity, 0.0, 1.5);
    float grow = ease(uAmount);
    float2 v = liquid(xy - uCenter, uMotion);
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    // The pool closes in from far away as the effect fades in.
    float R = uRadius + (1.0 - grow) * length(uRes);
    float soft = max(uSoft, 1.0);
    float outside = smoothstep(R, R + soft, r);
    float x = (r - R - soft * 0.5) / (soft * 0.45);
    float edge = exp(-x * x) * grow;

    float2 off = -dir * edge * 9.0 * uDensity * A;
    float4 col = disp(xy, off, uChroma);
    float far = smoothstep(R, R + soft + (1.0 - uBlurCover) * uRadius * 3.0, r);
    col = soften(col, xy + off, far * grow * min(A, 1.0), 0.0);
    float3 rgb = col.rgb * (1.0 - clamp(uDim * outside * grow * A, 0.0, 1.0));
    rgb += uColor.rgb * edge * uRim * 0.16 * A;
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * A film of iridescent foil lies over the content: bands of rainbow colour that slide across it as it
 * tilts, with fine glitter and a slight embossed grain. Runs until stopped. Drive [tilt] from the motion
 * sensors or a drag. Made for cards, badges, rewards and anything premium.
 *
 * @param tilt how the surface is tilted, each axis -1..1. The colours slide as it changes.
 * @param bandWidth width of one band of colour.
 * @param strength how strongly the foil colours the content, 0..1.
 * @param glitter amount of fine glitter, 0..1.
 * @param drift how fast the colours move on their own; 0 leaves it all to [tilt].
 * @param grain how far the embossed grain of the foil bends the content.
 * @param chromaticAberration colour fringing in the grain of the foil, 0..1.
 * @param blur frost of the foil; zero keeps it clear.
 * @param blurCoverage how much of the foil is frosted: 0 only the brightest bands, 1 all of it.
 */
@Immutable
data class Holofoil(
    val tilt: Offset = Offset.Zero,
    val bandWidth: Dp = 150.dp,
    val strength: Float = 0.55f,
    val glitter: Float = 0.5f,
    val drift: Float = 1f,
    val grain: Dp = 3.dp,
    override val chromaticAberration: Float = 0.6f,
    override val blur: Dp = 0.dp,
    override val blurCoverage: Float = 0.6f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 500.milliseconds, fadeOut = 500.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        float2("uTilt", tilt.x, tilt.y)
        dp("uBand", bandWidth)
        float("uStrength", strength)
        float("uGlitter", glitter)
        float("uDrift", drift)
        dp("uGrain", grain)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackEdgeGlow(
        listOf(PrismalColors.Pink, PrismalColors.Cyan, PrismalColors.Mint, PrismalColors.Amber),
        size.minDimension * 0.5f,
        0.3f * strength * frame.amount * intensity,
        )
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uTilt;
uniform float uBand;
uniform float uStrength;
uniform float uGlitter;
uniform float uDrift;
uniform float uGrain;

half4 main(float2 xy) {
    float A = uAmount * clamp(uIntensity, 0.0, 1.5);
    float2 p = xy / max(uBand, 1.0);
    float warp = fbm(p * 1.4 + float2(0.0, uTime * 0.03 * uDrift));
    float phase = dot(p, float2(0.86, 0.5)) + warp * 0.7 + dot(uTilt, float2(1.3, 0.9)) * 1.4 + uTime * 0.08 * uDrift;
    float3 rainbow = float3(0.5) + 0.5 * cos(TAU * (phase + float3(0.0, 0.33, 0.67)));
    // The foil is not even: it shows in broad bands that move with the colours.
    float m = 0.5 + 0.5 * sin(TAU * (phase * 0.5 + fbm(p * 0.6 + float2(4.0)) + 0.2));

    float2 off = float2(cos(phase * TAU), sin(phase * TAU * 0.7 + warp * 3.0)) * uGrain * m * A;
    float4 col = disp(xy, off, uChroma * 1.5);
    col = soften(col, xy + off, smoothstep(1.0 - uBlurCover, 1.0 - uBlurCover * 0.5, m) * min(A, 1.0), 0.6);
    float lum = dot(col.rgb, float3(0.3, 0.59, 0.11));
    float k = clamp(uStrength * m * A, 0.0, 1.0);
    // Screened on, so it lights the content and never darkens it.
    float3 rgb = float3(1.0) - (float3(1.0) - col.rgb) * (float3(1.0) - rainbow * k * (0.45 + 0.4 * lum));
    float2 gid = floor(xy / (2.6 * uDensity));
    float gl = pow(max(sin(hash21(gid) * TAU + phase * 9.0 + uTime * uDrift), 0.0), 24.0);
    rgb += mix(float3(1.0), rainbow, 0.5) * gl * step(0.9, hash21(gid + float2(5.5))) * uGlitter * m * A * 0.8;
    return fin(rgb, col.a);
}
"""
    }
}
