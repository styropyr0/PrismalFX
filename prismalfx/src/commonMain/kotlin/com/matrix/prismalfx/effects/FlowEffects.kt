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
import com.matrix.prismalfx.fallbackFill
import com.matrix.prismalfx.fallbackOrb
import com.matrix.prismalfx.fallbackRing
import com.matrix.prismalfx.farthestCorner
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The whole screen is set wobbling like a slab of jelly that has been poked: a wave runs out from the
 * touch, and everything it has passed keeps swinging back and forth until it settles. Plays once. Made for
 * a tap that did nothing, a limit that was hit, and playful feedback.
 *
 * @param origin where the poke lands.
 * @param strength how far the content swings.
 * @param wobbles number of swings before it settles.
 * @param color colour of the sheen on the jelly as it bulges; its alpha sets the strength.
 * @param chromaticAberration colour fringing of the swinging content, 0..1.
 * @param blur length of the motion blur as the content swings.
 * @param blurCoverage how far from the poke the motion blur reaches.
 */
@Immutable
data class Jelly(
    val origin: FxPoint = FxPoint.Center,
    val strength: Dp = 22.dp,
    val wobbles: Float = 4f,
    val color: Color = PrismalColors.Ice.copy(alpha = 0.5f),
    override val chromaticAberration: Float = 0.5f,
    override val blur: Dp = 8.dp,
    override val blurCoverage: Float = 0.5f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(1.5.seconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        point("uOrigin", origin)
        dp("uStrength", strength)
        float("uWobbles", wobbles)
        color("uColor", color)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val o = origin.resolve(size)
        fallbackRing(o, frame.progress * farthestCorner(o), 6f, color.copy(alpha = 1f), color.alpha * (1f - frame.progress) * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uOrigin;
uniform float uStrength;
uniform float uWobbles;
uniform float4 uColor;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float p = clamp(uProgress, 0.0, 1.0);
    float2 v = xy - uOrigin;
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float maxR = length(max(uOrigin, uRes - uOrigin));
    // tl is how long ago the wave reached this pixel, as a share of the whole time.
    float tl = p - 0.22 * r / maxR;
    float on = smoothstep(0.0, 0.03, tl) * (1.0 - smoothstep(0.82, 1.0, p));
    float env = exp(-max(tl, 0.0) * 4.5) * on;
    float ph = max(tl, 0.0) * uWobbles * TAU;
    float amp = uStrength * (0.35 + 0.65 * exp(-r / (maxR * 0.45))) * A;

    float2 off = dir * sin(ph) * env * amp;
    float4 col = disp(xy, off, uChroma);
    // It blurs along its swing when it is moving fastest, which is as it passes through rest.
    float len = uBlur * abs(cos(ph)) * env * mix(exp(-r / (maxR * 0.25)), 1.0, uBlurCover) * min(A, 1.0);
    if (len > 0.5) {
        float4 sm = smear(xy + off, dir * len * 2.0);
        sm.rgb += col.rgb - src(xy + off).rgb;
        col = mix(col, sm, clamp(len / (2.0 * uDensity), 0.0, 1.0));
    }
    float3 rgb = lit(col.rgb, uColor.rgb, max(sin(ph), 0.0) * env * 0.25 * uColor.a * A);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * The screen melts: it sags and runs down in thick, glossy drips of different lengths, and then draws back
 * up into place. Plays once; pause it at 0.5 to hold it melted, or swap what is on screen at that moment.
 * Made for delete, dismiss, and game over.
 *
 * @param drip how far the longest drips run.
 * @param columnWidth width of one drip.
 * @param gloss strength of the light on the drips.
 * @param tint colour mixed into the melted content; its alpha sets the strength.
 * @param chromaticAberration colour fringing along the run of the drips, 0..1.
 * @param blur length of the smear along the run of the drips.
 * @param blurCoverage 0 smears only the longest drips, 1 all of them.
 */
@Immutable
data class MeltDown(
    val drip: Dp = 120.dp,
    val columnWidth: Dp = 38.dp,
    val gloss: Float = 0.6f,
    val tint: Color = Color.White.copy(alpha = 0f),
    override val chromaticAberration: Float = 0.5f,
    override val blur: Dp = 10.dp,
    override val blurCoverage: Float = 0.5f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(2.2.seconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        dp("uDrip", drip)
        dp("uColumn", columnWidth)
        float("uGloss", gloss)
        color("uTint", tint)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val bell = sin(PI.toFloat() * frame.progress)
        fallbackFill(0.4f * bell, Color.Transparent, Color.Black, 0.4f * bell * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uDrip;
uniform float uColumn;
uniform float uGloss;
uniform float4 uTint;

// How far the drip at column position c runs, 0..1.
float run(float c) {
    float a = vnoise(float2(c, 1.7)) * 0.65 + vnoise(float2(c * 2.7, 9.2)) * 0.35;
    return 0.15 + 0.85 * a * a;
}

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float k = ease(sin(PI * clamp(uProgress, 0.0, 1.0))) * A;
    float km = min(k, 1.0);
    float cw = max(uColumn, 2.0);
    float c = xy.x / cw;
    float n = run(c);
    float dn = (run(c + 0.05) - run(c - 0.05)) / 0.1;

    // Everything slides down by the length of its drip, and leans in toward the middle of the drip.
    float2 off = float2(dn * cw * 0.35, -uDrip * n) * k;
    // The fringe has a fixed width however far the drip has run.
    float4 col = disp(xy, off, uChroma * min(0.6, 5.0 * uDensity / max(length(off), 1.0)));
    float len = uBlur * 2.5 * km * mix(n * n, 1.0, uBlurCover);
    if (len > 0.5) {
        float4 sm = smear(xy + off, float2(0.0, len));
        sm.rgb += col.rgb - src(xy + off).rgb;
        col = mix(col, sm, clamp(len / (2.0 * uDensity), 0.0, 1.0));
    }
    float3 rgb = mix(col.rgb, uTint.rgb, clamp(uTint.a * km * n, 0.0, 1.0));
    // The drips are round, so one flank of each catches the light and the other is in shade.
    rgb += float3(pow(clamp(-dn * 0.9, 0.0, 1.0), 2.0) * uGloss * 0.3 * km);
    rgb *= 1.0 - pow(clamp(dn * 0.9, 0.0, 1.0), 2.0) * uGloss * 0.25 * km;
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * A drop of ink falls into the screen and blooms: a cloud that spreads from the point with curling edges,
 * stains what is under it, bends it where the cloud is thin, and then disperses. Plays once. Made for
 * marking something, a colour or mode change, and reveals.
 *
 * @param origin where the ink lands.
 * @param color colour of the ink.
 * @param radius how far the cloud spreads.
 * @param opacity how strongly the ink stains the content, 0..1.
 * @param curl how much the edge of the cloud curls and feathers, 0..1.
 * @param refraction how far the thin edge of the cloud bends the content.
 * @param chromaticAberration colour fringing at the edge of the cloud, 0..1.
 * @param blur blur of the content seen through the ink.
 * @param blurCoverage how far the blur reaches from the thick middle of the cloud toward its edge.
 */
@Immutable
data class InkBloom(
    val origin: FxPoint = FxPoint.Center,
    val color: Color = Color(0xFF4B2BD6),
    val radius: Dp = 230.dp,
    val opacity: Float = 0.85f,
    val curl: Float = 0.6f,
    val refraction: Dp = 14.dp,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 9.dp,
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
        point("uOrigin", origin)
        color("uColor", color)
        dp("uRadius", radius)
        float("uInk", opacity)
        float("uCurl", curl)
        dp("uRefract", refraction)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val o = origin.resolve(size)
        val bell = sin(PI.toFloat() * frame.progress)
        fallbackOrb(o, radius.toPx() * (0.3f + 0.7f * frame.progress), color, opacity * bell * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uOrigin;
uniform float4 uColor;
uniform float uRadius;
uniform float uInk;
uniform float uCurl;
uniform float uRefract;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float p = clamp(uProgress, 0.0, 1.0);
    float R0 = max(uRadius, 1.0);
    float2 v = xy - uOrigin;
    float t = uTime;
    // The cloud is pushed about by slow currents, which is what curls its edge.
    float2 pp = v / (R0 * 0.55);
    float2 w = float2(fbm(pp + float2(t * 0.15, 0.0)), fbm(pp + float2(5.2, -t * 0.15))) - 0.5;
    float2 vw = v + w * uCurl * R0 * 0.9;
    float rr = length(vw);
    float R = R0 * (1.0 - pow(1.0 - p, 2.6));
    float m = 1.0 - smoothstep(R * 0.45, max(R, 1.0), rr);
    m *= 0.55 + 0.45 * fbm(v / (R0 * 0.22) + w * 2.5 + float2(0.0, t * 0.08));
    float life = 1.0 - smoothstep(0.55, 1.0, p);
    float thin = m * (1.0 - m) * 4.0;

    float2 off = vw / max(rr, 0.001) * thin * uRefract * life * A;
    float4 col = disp(xy, off, uChroma * 1.5);
    col = soften(col, xy + off, pow(m, mix(2.5, 0.35, uBlurCover)) * life * min(A, 1.0), 0.0);
    float k = clamp(m * uInk * life * A, 0.0, 1.0);
    float3 rgb = mix(col.rgb, col.rgb * uColor.rgb, k);
    rgb = mix(rgb, uColor.rgb, k * m * 0.45);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * Large blobs of coloured glass drift slowly up and down the screen, joining and pulling apart, each one a
 * soft lens lit from inside. Runs until stopped. Made for ambient and idle screens, music, and waiting.
 *
 * @param blobs number of blobs, 1..6.
 * @param blobSize size of a blob.
 * @param speed how fast they drift.
 * @param colors four colours of the light inside the blobs, from the top of the screen to the bottom.
 * @param glow strength of that light.
 * @param refraction how far the content is bent inside the glass.
 * @param chromaticAberration colour fringing inside the glass, 0..1.
 * @param blur frost of the glass the blobs are made of.
 * @param blurCoverage how far the frost reaches from the surface of a blob toward its middle; 1 frosts all of it.
 */
@Immutable
data class LavaLamp(
    val blobs: Int = 5,
    val blobSize: Dp = 62.dp,
    val speed: Float = 1f,
    val colors: List<Color> = listOf(PrismalColors.Pink, PrismalColors.Amber, PrismalColors.Violet, PrismalColors.Cyan),
    val glow: Float = 0.75f,
    val refraction: Dp = 34.dp,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 6.dp,
    override val blurCoverage: Float = 0.4f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 900.milliseconds, fadeOut = 700.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        float("uCount", blobs.toFloat())
        dp("uSize", blobSize)
        float("uSpeed", speed)
        palette(colors)
        float("uGlow", glow)
        dp("uRefract", refraction)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val a = glow * 0.6f * frame.amount * intensity
        fallbackOrb(Offset(size.width * 0.3f, size.height * (0.5f + 0.3f * sin(frame.time * 0.3f))), blobSize.toPx() * 1.6f, colors.firstOrNull() ?: Color.White, a)
        fallbackOrb(Offset(size.width * 0.7f, size.height * (0.5f - 0.3f * sin(frame.time * 0.23f))), blobSize.toPx() * 1.6f, colors.getOrElse(2) { Color.White }, a)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uCount;
uniform float uSize;
uniform float uSpeed;
uniform float4 uC1;
uniform float4 uC2;
uniform float4 uC3;
uniform float4 uC4;
uniform float uGlow;
uniform float uRefract;

// Signed distance to the union of the blobs, smoothed so they flow into each other.
float field(float2 p) {
    float d = 100000.0;
    float t = uTime * uSpeed;
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float on = step(fi + 0.5, uCount);
        float h = hash21(float2(fi, 2.2));
        float h2 = hash21(float2(fi, 7.4));
        float2 c = float2(
            uRes.x * (0.16 + 0.68 * h + 0.07 * sin(t * 0.31 + fi * 2.1)),
            uRes.y * (0.5 + 0.56 * sin(t * (0.12 + 0.07 * h2) + fi * 1.7)));
        float rr = uSize * (0.75 + 0.6 * h2) * uAmount;
        d = smin(d, length(p - c) - rr + (1.0 - on) * 100000.0, uSize * 0.9);
    }
    return d;
}

half4 main(float2 xy) {
    float A = clamp(uIntensity, 0.0, 2.0);
    float4 base = src(xy);
    float d = field(xy);
    float3 tone = pal4(xy.y / uRes.y * 0.75 + 0.1 * sin(uTime * 0.2), uC1.rgb, uC2.rgb, uC3.rgb, uC4.rgb);
    float halo = exp(-max(d, 0.0) / max(uSize * 0.4, 1.0)) * uGlow * 0.4 * uAmount * A;
    float3 outside = lit(base.rgb, tone, halo);
    if (d > 2.0) { return fin(outside, base.a); }

    float2 e2 = float2(1.5, 0.0);
    float2 g = float2(field(xy + e2.xy) - field(xy - e2.xy), field(xy + e2.yx) - field(xy - e2.yx));
    float2 n = g / max(length(g), 0.0001);
    float depth = clamp(-d / max(uSize * 0.6, 1.0), 0.0, 1.0);
    float bend = (1.0 - depth) * (1.0 - depth);
    float2 off = -n * bend * uRefract * A;
    float4 glass = disp(xy, off, uChroma);
    float reach = 1.0 - smoothstep(uBlurCover * 1.3 - 0.3, uBlurCover * 1.3, depth);
    glass = soften(glass, xy + off, reach * uAmount * min(A, 1.0), 0.2);
    float3 body = lit(glass.rgb, tone, uGlow * (0.45 + 0.55 * bend) * A);
    float2 L = normalize(float2(-0.6, -0.8));
    float facing = 0.5 + 0.5 * dot(n, L);
    body += float3(pow(1.0 - depth, 6.0) * (0.2 + 0.8 * facing * facing) * 0.5);
    float mask = smoothstep(0.75, -0.75, d);
    return fin(mix(outside, body, mask), mix(base.a, glass.a, mask));
}
"""
    }
}

/**
 * A heavy point in the screen bends the light around it: the content is pulled into a ring and turned
 * inside out within it, a disc of glowing matter circles a black middle, and a thin ring of light marks the
 * edge of the dark. Runs until stopped. Let it follow a finger with `handle.followLiquid { fingerPosition }`.
 * Made for deleting, absorbing or collecting things, and for loading.
 *
 * @param center where the heavy point is.
 * @param radius radius of the ring the content is pulled into.
 * @param color colour of the glowing disc; its alpha sets the strength.
 * @param ring brightness of the thin ring of light.
 * @param spin how fast the disc turns.
 * @param motion how it is deformed by its own movement; `followLiquid` sets it.
 * @param chromaticAberration colour fringing of the bent content, 0..1.
 * @param blur blur of the content close to the heavy point.
 * @param blurCoverage how far out from it the blur reaches.
 */
@Immutable
data class GravityWell(
    override val center: FxPoint = FxPoint.Center,
    val radius: Dp = 64.dp,
    val color: Color = PrismalColors.Amber,
    val ring: Float = 0.8f,
    val spin: Float = 1f,
    override val motion: LiquidMotion = LiquidMotion.Rest,
    override val chromaticAberration: Float = 0.5f,
    override val blur: Dp = 6.dp,
    override val blurCoverage: Float = 0.4f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 500.milliseconds, fadeOut = 400.milliseconds),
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
        color("uColor", color)
        float("uRing", ring)
        float("uSpin", spin)
        motion("uMotion", motion, radius.value * density)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val c = this@GravityWell.center.resolve(size)
        fallbackOrb(c, radius.toPx() * 2.2f, color.copy(alpha = 1f), 0.5f * color.alpha * frame.amount * intensity)
        fallbackOrb(c, radius.toPx() * 0.7f, Color.Black, frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uCenter;
uniform float uRadius;
uniform float4 uColor;
uniform float uRing;
uniform float uSpin;
uniform float4 uMotion;

half4 main(float2 xy) {
    float A = clamp(uIntensity, 0.0, 1.5);
    float grow = ease(uAmount);
    float2 v = liquid(xy - uCenter, uMotion);
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float Re = max(uRadius * grow * min(A, 1.0) * sqrt(max(A, 1.0)), 0.5);
    float q = r / Re;
    // Light passing at distance r is turned toward the point by Re squared over r, out to a few radii.
    float defl = Re / max(q, 0.25) * (1.0 - smoothstep(2.0, 5.0, q));
    float2 off = -dir * defl;
    float4 col = disp(xy, off, uChroma * min(0.5, 10.0 * uDensity / max(defl, 1.0)));
    col = soften(col, xy + off, (1.0 - smoothstep(0.7, 1.0 + uBlurCover * 5.0, q)) * grow, 0.0);

    float hole = smoothstep(0.62, 0.48, q);
    float3 rgb = col.rgb * (1.0 - hole * grow);
    // The disc: bright streaks wound round the point, brighter on the side that turns toward the viewer.
    float a = atan(v.y, v.x);
    float band = exp(-pow((q - 1.05) / 0.36, 2.0));
    float streak = 0.55 + 0.45 * sin(a * 3.0 - uTime * uSpin * 2.4 + log(max(q, 0.05)) * 7.0);
    float side = 0.55 + 0.45 * cos(a - 0.6);
    rgb = lit(rgb, uColor.rgb, band * streak * side * uColor.a * 0.8 * grow * A);
    float x = (q - 0.55) / 0.045;
    rgb += mix(float3(1.0), uColor.rgb, 0.4) * exp(-x * x) * uRing * 0.8 * grow * min(A, 1.0);
    return fin(rgb, col.a);
}
"""
    }
}
