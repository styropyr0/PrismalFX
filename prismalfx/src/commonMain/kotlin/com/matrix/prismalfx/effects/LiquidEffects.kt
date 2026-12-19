package com.matrix.prismalfx.effects

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import com.matrix.prismalfx.FxPoint
import com.matrix.prismalfx.LiquidMotion
import com.matrix.prismalfx.LiquidShape
import com.matrix.prismalfx.PrismalColors
import com.matrix.prismalfx.PrismalEffect
import com.matrix.prismalfx.PrismalFrame
import com.matrix.prismalfx.PrismalFxState
import com.matrix.prismalfx.PrismalShaderLib
import com.matrix.prismalfx.PrismalTiming
import com.matrix.prismalfx.PrismalUniforms
import com.matrix.prismalfx.fallbackOrb
import com.matrix.prismalfx.fallbackRing
import com.matrix.prismalfx.fallbackScrim
import com.matrix.prismalfx.farthestCorner
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Blobs of liquid glass fly in from the edges and merge into one glowing, slowly churning orb.
 * Runs until stopped. Made for assistant and overlay entry. Let it follow a finger with
 * `handle.followLiquid { fingerPosition }`: the orb stretches along its path, its blobs string out behind it
 * and flow back together, and it wobbles to rest.
 *
 * @param center where the blobs meet.
 * @param blobs number of blobs, 1..6.
 * @param radius size of the merged orb.
 * @param entryDuration time the blobs take to arrive.
 * @param refraction how far the content is bent inside the glass.
 * @param wobble how loosely the blobs keep moving after they merge, 0..1.
 * @param colors four colours of the light inside the orb.
 * @param glow strength of that light.
 * @param motion how the orb is deformed by its own movement; `followLiquid` sets it.
 * @param chromaticAberration colour fringing inside the glass, 0..1.
 * @param blur frost of the glass the orb is made of.
 * @param blurCoverage how far the frost reaches from the surface of the orb toward its middle; 1 frosts all of it.
 */
@Immutable
data class BlobMerge(
    override val center: FxPoint = FxPoint.Center,
    val blobs: Int = 5,
    val radius: Dp = 92.dp,
    val entryDuration: Duration = 1.1.seconds,
    val refraction: Dp = 40.dp,
    val wobble: Float = 1f,
    val colors: List<Color> = listOf(PrismalColors.Cyan, PrismalColors.Violet, PrismalColors.Pink, PrismalColors.Amber),
    val glow: Float = 0.8f,
    override val motion: LiquidMotion = LiquidMotion.Rest,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 10.dp,
    override val blurCoverage: Float = 0.6f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 120.milliseconds, fadeOut = 450.milliseconds),
) : PrismalEffect(), LiquidShape {
    override val shader: String get() = Source

    override fun moved(center: FxPoint, motion: LiquidMotion): PrismalEffect =
        copy(center = center, motion = motion)

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        point("uCenter", center)
        float("uCount", blobs.coerceIn(1, 6).toFloat())
        dp("uRadius", radius)
        float("uEntry", entryDuration.inWholeMilliseconds / 1000f)
        dp("uRefract", refraction)
        float("uWobble", wobble)
        palette(colors)
        float("uGlow", glow)
        val r = radius.value * density
        // The shape takes the squash; the tail is spent on the blobs, which string out along it.
        motion("uMotion", motion.copy(tail = Offset.Zero), r)
        val tail = motion.tail
        val k = (r * 2.2f / tail.getDistance().coerceAtLeast(0.001f)).coerceAtMost(1f)
        float2("uTrail", tail.x * k, tail.y * k)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val entry = entryDuration.inWholeMilliseconds / 1000f
        val e = if (entry <= 0f) 1f else (frame.time / entry).coerceIn(0f, 1f)
        val c = this@BlobMerge.center.resolve(size)
        val a = frame.amount * intensity
        fallbackOrb(c, radius.toPx() * (1.5f + (1f - e) * 3f), colors.firstOrNull() ?: Color.White, 0.35f * glow * a)
        fallbackOrb(c, radius.toPx() * e, colors.getOrElse(1) { Color.White }, glow * a)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uCenter;
uniform float uCount;
uniform float uRadius;
uniform float uEntry;
uniform float uRefract;
uniform float uWobble;
uniform float4 uC1;
uniform float4 uC2;
uniform float4 uC3;
uniform float4 uC4;
uniform float uGlow;
uniform float4 uMotion;
uniform float2 uTrail;

// Signed distance to the union of the blobs, smoothed so they flow into each other.
float field(float2 p) {
    p = uCenter + liquid(p - uCenter, uMotion);
    float e = 1.0;
    if (uEntry > 0.001) { e = clamp(uTime / uEntry, 0.0, 1.0); }
    float far = length(uRes) * 0.75;
    float d = 100000.0;
    float k = uRadius * 0.6;
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float on = step(fi + 0.5, uCount);
        float a = fi * TAU / max(uCount, 1.0) + 0.6 + uTime * 0.35;
        float ei = clamp(e * 1.35 - fi * 0.35 / max(uCount, 1.0), 0.0, 1.0);
        ei = 1.0 - pow(1.0 - ei, 3.0);
        float orbit = uRadius * 0.45 * uWobble * (1.0 + 0.3 * sin(uTime * 1.3 + fi * 2.1));
        float2 c = uCenter + float2(cos(a), sin(a)) * mix(far, orbit, ei);
        // While the orb is moving each blob hangs back by a different amount, so it draws out into a string.
        c += uTrail * (fi + 0.35) / max(uCount, 1.0);
        float rr = uRadius * (0.55 + 0.1 * sin(fi * 3.7 + uTime * 1.7)) * uAmount;
        d = smin(d, length(p - c) - rr + (1.0 - on) * 100000.0, k);
    }
    return d;
}

half4 main(float2 xy) {
    float A = clamp(uIntensity, 0.0, 2.0);
    float4 base = src(xy);
    float d = field(xy);
    float t = uTime;
    float3 aur = pal4(
        fbm(xy / max(uRadius, 1.0) * 1.2 + float2(t * 0.3, -t * 0.2)) + t * 0.1,
        uC1.rgb, uC2.rgb, uC3.rgb, uC4.rgb);
    float halo = exp(-max(d, 0.0) / max(uRadius * 0.35, 1.0)) * uGlow * 0.5 * uAmount * A;
    float sh = exp(-max(d, 0.0) / (16.0 * uDensity)) * 0.2 * uAmount;
    float3 outside = lit(base.rgb * (1.0 - sh), aur, halo);
    if (d > 2.0) { return fin(outside, base.a); }

    float2 e2 = float2(1.5, 0.0);
    float2 g = float2(field(xy + e2.xy) - field(xy - e2.xy), field(xy + e2.yx) - field(xy - e2.yx));
    float2 n = g / max(length(g), 0.0001);
    float depth = clamp(-d / max(uRadius * 0.55, 1.0), 0.0, 1.0);
    float bend = (1.0 - depth) * (1.0 - depth);
    float4 glass = disp(xy, -n * bend * uRefract * A, uChroma);
    // Blur inside the orb: it starts at the surface and reaches toward the middle with the coverage.
    float reach = 1.0 - smoothstep(uBlurCover * 1.3 - 0.3, uBlurCover * 1.3, depth);
    glass = soften(glass, xy - n * bend * uRefract * A, reach * uAmount * min(A, 1.0), 0.2);
    float3 body = lit(glass.rgb, aur, uGlow * (0.5 + 0.5 * bend) * A);
    float2 L = normalize(float2(-0.6, -0.8));
    float facing = 0.5 + 0.5 * dot(n, L);
    body += float3(pow(1.0 - depth, 6.0) * (0.2 + 0.8 * facing * facing) * 0.6);
    body += float3(pow(1.0 - depth, 6.0) * pow(1.0 - facing, 3.0) * 0.25);
    float mask = smoothstep(0.75, -0.75, d);
    return fin(mix(outside, body, mask), mix(base.a, glass.a, mask));
}
"""
    }
}

/**
 * The content is drawn into a whirlpool: it turns faster the nearer it is to the centre, smears with its own
 * spin and falls away into a dark funnel, with thin arms of light wound into the water, then it all unwinds.
 * The whirlpool fades out toward its radius, so it has no outline. Plays once. Pause it at 0.5 to hold the
 * full twist. Made for delete and close.
 *
 * @param center middle of the whirlpool.
 * @param radius reach of the whirlpool; `Dp.Unspecified` sizes it to the width of the screen.
 * @param twists number of full turns at the centre at the peak.
 * @param pull how strongly the content is drawn toward the centre, 0..1.
 * @param color colour of the light on the water; its alpha sets the strength.
 * @param arms number of spiral arms of light wound into the water.
 * @param chromaticAberration colour fringing of the twisted content, 0..1.
 * @param blur length of the spin blur, the smear along the rotation.
 * @param blurCoverage how far out from the centre the spin blur reaches.
 */
@Immutable
data class Vortex(
    val center: FxPoint = FxPoint.Center,
    val radius: Dp = Dp.Unspecified,
    val twists: Float = 1.25f,
    val pull: Float = 0.5f,
    val color: Color = PrismalColors.Ice.copy(alpha = 0.8f),
    val arms: Int = 3,
    override val chromaticAberration: Float = 0.6f,
    override val blur: Dp = 10.dp,
    override val blurCoverage: Float = 0.5f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(1.6.seconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        point("uCenter", center)
        float("uRadius", if (radius == Dp.Unspecified) 0f else radius.value * density)
        float("uTwists", twists)
        float("uPull", pull)
        color("uColor", color)
        float("uArms", arms.toFloat())
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val c = this@Vortex.center.resolve(size)
        val reach = if (radius == Dp.Unspecified) 0.62f * size.minDimension else radius.toPx()
        val bell = sin(PI.toFloat() * frame.progress)
        fallbackOrb(c, reach * 0.6f, color.copy(alpha = 1f), 0.5f * color.alpha * bell * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uCenter;
uniform float uRadius;
uniform float uTwists;
uniform float uPull;
uniform float4 uColor;
uniform float uArms;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float k = ease(sin(PI * clamp(uProgress, 0.0, 1.0))) * A;
    float km = min(k, 1.0);
    float2 v = xy - uCenter;
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float R = uRadius;
    if (R < 0.5) { R = 0.62 * min(uRes.x, uRes.y); }
    float q = r / R;
    // The whirlpool fades out smoothly toward its radius, so it has no outline.
    float f = pow(max(1.0 - q * q, 0.0), 3.0);
    float4 base = src(xy);
    if (f * k < 0.0004) { return half4(base); }

    // Water turns faster the nearer it is to the centre, and is drawn in toward it.
    float ang = uTwists * TAU * k * f * 0.35 / (0.35 + 2.2 * q);
    float pull = 1.0 + min(uPull * k * 1.4, 1.4) * f;

    // Spiral arms that are carried round with the water: they wind up as it turns and unwind after.
    float lq = log(q + 0.03);
    float phase = (atan(v.y, v.x) + ang) * uArms + lq * 2.5 - uTime * 2.0;
    float window = f * smoothstep(0.04, 0.16, q) * km;
    float crest = pow(0.5 + 0.5 * sin(phase), 8.0) * (0.35 + 0.65 * vnoise(float2(lq * 6.0 - uTime * 1.5, 3.0)));

    // The funnel: g is the distance from the centre in funnel widths, wall is how steep the water is.
    float g = q / 0.13;
    float core = 1.0 / ((1.0 + g * g) * (1.0 + g * g));
    float wall = 2.6 * g * core;

    // The arms and the wall of the funnel are slopes, so they bend what is under them.
    float2 at = rot(v, ang) * pull + rot(dir, ang) * (cos(phase) * crest * window * 7.0 + wall * km * 10.0) * uDensity;
    float sp = uChroma * 0.1;
    float4 mid = src(uCenter + at);
    float3 rgb = float3(
        src(uCenter + rot(at, ang * sp) * (1.0 + 0.03 * sp * k * f)).r,
        mid.g,
        src(uCenter + rot(at, -ang * sp) * (1.0 - 0.03 * sp * k * f)).b);

    // Spin blur: the content smears along its own rotation. Coverage sets how far out it reaches.
    float reach = pow(f, mix(1.6, 0.2, uBlurCover)) * km;
    float arc = uBlur * 2.0 * reach / max(r, uBlur + 1.0);
    if (arc > 0.002) {
        float3 acc = float3(0.0);
        float j = hash21(xy);
        for (int i = 0; i < 12; i++) {
            acc += src(uCenter + rot(at, arc * ((float(i) + j) / 12.0 - 0.5))).rgb;
        }
        // The smear keeps the colour fringe of the turned content.
        acc = acc / 12.0 + rgb - mid.rgb;
        rgb = mix(rgb, acc, clamp(arc * r / (2.0 * uDensity), 0.0, 1.0));
    }

    // Light from the upper left. The far wall of the funnel catches it, the near wall is in shade, and
    // the middle falls away into the dark.
    float2 L = normalize(float2(-0.6, -0.8));
    float away = 0.5 - 0.5 * dot(dir, L);
    rgb *= 1.0 - wall * km * (0.12 + 0.3 * (1.0 - away));
    rgb = lit(rgb, uColor.rgb, wall * away * away * uColor.a * km * 0.45);
    rgb *= 1.0 - 0.88 * core * km;
    // A thin glint on the crest of each arm.
    rgb = lit(rgb, uColor.rgb, crest * window * (0.35 + 0.65 * away) * uColor.a * 0.4);
    return fin(rgb, mid.a);
}
"""
    }
}

/**
 * A blob of liquid opens from a point with a thick refractive lip, uncovering the content from under a
 * cover of hazy glass that is misty near the lip and solid further back. With [invert] the blob is the cover and spreads over the content instead. Plays once.
 *
 * For a screen change, use [liquidTransition], which covers the screen, lets you swap the content, and
 * uncovers it.
 *
 * @param origin the point the blob grows from.
 * @param cover the colour hiding the content; its alpha sets how opaque the cover is.
 * @param invert false uncovers the content from [origin]; true covers it.
 * @param lipWidth thickness of the refractive lip.
 * @param refraction how far the content is bent in the lip.
 * @param wobble how uneven the outline of the blob is, 0..1.
 * @param lipColor colour of the light on the lip; its alpha sets the strength.
 * @param chromaticAberration colour fringing in the lip, 0..1.
 * @param blur haze of the cover: behind the lip the content shows through it blurred.
 * @param blurCoverage how deep the hazy belt behind the lip is before the cover turns solid.
 */
@Immutable
data class LiquidReveal(
    val origin: FxPoint = FxPoint.Center,
    val cover: Color = Color(0xFF0B1020),
    val invert: Boolean = false,
    val lipWidth: Dp = 34.dp,
    val refraction: Dp = 30.dp,
    val wobble: Float = 0.25f,
    val lipColor: Color = PrismalColors.Ice,
    override val chromaticAberration: Float = 0.6f,
    override val blur: Dp = 22.dp,
    override val blurCoverage: Float = 0.35f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(1.1.seconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        point("uOrigin", origin)
        color("uCover", cover)
        flag("uInvert", invert)
        dp("uLip", lipWidth)
        dp("uRefract", refraction)
        float("uWobble", wobble)
        color("uLipColor", lipColor)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val covered = if (invert) frame.progress else 1f - frame.progress
        fallbackScrim(cover.copy(alpha = 1f), cover.alpha * covered)
        val o = origin.resolve(size)
        fallbackRing(o, frame.progress * farthestCorner(o), 3f, lipColor, lipColor.alpha * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uOrigin;
uniform float4 uCover;
uniform float uInvert;
uniform float uLip;
uniform float uRefract;
uniform float uWobble;
uniform float4 uLipColor;

half4 main(float2 xy) {
    float A = uIntensity;
    float Am = min(A, 1.0);
    float2 v = xy - uOrigin;
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float maxR = length(max(uOrigin, uRes - uOrigin));
    float lipW = max(uLip, 1.0);
    float p = ease(uProgress);
    float wob = (vnoise(dir * 1.3 + float2(uTime * 0.7, -uTime * 0.5)) - 0.5) * 2.0
        + (vnoise(dir * 3.1 + float2(-uTime * 0.9, uTime * 0.6) + float2(4.0)) - 0.5) * 0.7;
    float belt = lipW * (2.0 + uBlurCover * 10.0);
    float R = p * (maxR + lipW * 3.0 + belt) * (1.0 + uWobble * sin(PI * uProgress) * wob) - lipW;
    float sd = r - R;
    float x = sd / lipW;
    float lip = exp(-x * x);
    float seen = smoothstep(0.0, 0.03, uProgress) * (1.0 - smoothstep(0.97, 1.0, uProgress));

    // How far this pixel lies inside the covered side. Just behind the lip the cover is hazy glass:
    // the content shows through it blurred. Deeper in, the haze thickens until nothing shows.
    float cd = mix(sd, -sd, uInvert);
    float covered = smoothstep(-1.0, 1.0, cd);
    float deep = smoothstep(0.0, belt, cd);

    float2 off = dir * (-x) * lip * uRefract * A * 1.6 * seen;
    float4 col = disp(xy, off, uChroma);
    float haze = max(covered * (0.4 + 0.6 * deep), lip * 0.5 * seen);
    col = soften(col, xy + off, haze * Am, 0.35);

    float coverA = uCover.a * covered * mix(0.4, 1.0, deep);
    float3 rgb = mix(col.rgb, uCover.rgb, coverA);
    float alpha = max(col.a, coverA);
    // The haze scatters a little light, and the lip shades the clear side beside it.
    rgb += uLipColor.rgb * covered * (1.0 - deep) * 0.07 * uLipColor.a;
    rgb *= 1.0 - (1.0 - covered) * exp(-abs(sd) / (12.0 * uDensity)) * 0.22 * seen;

    // The lip is a rounded ridge of liquid: a broad soft glow, and a brighter band on the side that
    // faces the light instead of a drawn outline.
    float2 L = normalize(float2(-0.6, -0.8));
    float facing = 0.5 + 0.5 * dot(dir, L);
    rgb = lit(rgb, uLipColor.rgb, lip * 0.3 * uLipColor.a * seen * A);
    float hx = (x + 0.3) / 0.28;
    rgb += uLipColor.rgb * exp(-hx * hx) * (0.12 + 0.6 * facing * facing) * 0.5 * uLipColor.a * seen * A;
    float bx = (x - 0.5) / 0.3;
    rgb += uLipColor.rgb * exp(-bx * bx) * pow(1.0 - facing, 2.0) * 0.2 * uLipColor.a * seen * A;
    return fin(rgb, alpha);
}
"""
    }
}

/**
 * Covers the screen with a spreading blob of liquid, calls [swapContent] while everything is hidden, then
 * opens the blob again to show the new content.
 *
 * @param effect look of the transition; its `invert` and timing hold settings are managed here.
 */
suspend fun PrismalFxState.liquidTransition(
    effect: LiquidReveal = LiquidReveal(),
    swapContent: () -> Unit,
) {
    val cover = play(effect.copy(invert = true, timing = effect.timing.copy(holdAtEnd = true)))
    cover.awaitEnd()
    swapContent()
    val reveal = play(effect.copy(invert = false, timing = effect.timing.copy(holdAtEnd = false)))
    cover.cancel()
    reveal.awaitEnd()
}

/**
 * Soap bubbles float up the screen: clear in the middle, with swirling film colours toward the edge and
 * curved reflections of the light. Plays for five seconds by
 * default; pass `PrismalTiming.sustained()` to keep them rising.
 * Made for "fully charged" and celebrations.
 *
 * @param bubbleSize size of one bubble slot; bubbles are up to about half this wide.
 * @param speed how fast the bubbles rise.
 * @param amount share of slots that hold a bubble, 0..1.
 * @param refraction how far the content is bent inside a bubble.
 * @param tint colour of the bubbles; its alpha sets the strength.
 * @param sway how much the bubbles drift from side to side, 0..1.
 * @param rimLight strength of the rim and specular highlights.
 * @param riseIn time the first bubbles take to climb from the bottom to the top; zero fills the screen at once.
 * @param chromaticAberration colour fringing at the edge of each bubble, 0..1.
 * @param blur frost of the bubble glass.
 * @param blurCoverage how far the frost reaches from the rim of each bubble toward its centre; 1 frosts all of it.
 */
@Immutable
data class BubbleRise(
    val bubbleSize: Dp = 120.dp,
    val speed: Float = 1f,
    val amount: Float = 0.6f,
    val refraction: Dp = 26.dp,
    val tint: Color = PrismalColors.Cyan.copy(alpha = 0.3f),
    val sway: Float = 1f,
    val rimLight: Float = 1f,
    val riseIn: Duration = 1.6.seconds,
    override val chromaticAberration: Float = 0.35f,
    override val blur: Dp = 2.dp,
    override val blurCoverage: Float = 0.4f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming(
        duration = 5.seconds,
        fadeIn = 300.milliseconds,
        fadeOut = 800.milliseconds,
    ),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        dp("uSize", bubbleSize)
        float("uSpeed", speed)
        float("uCount", amount)
        dp("uRefract", refraction)
        color("uTint", tint)
        float("uSway", sway)
        float("uRim", rimLight)
        float("uRiseIn", riseIn.inWholeMilliseconds / 1000f)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackScrim(tint.copy(alpha = 1f), 0.2f * tint.alpha * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uSize;
uniform float uSpeed;
uniform float uCount;
uniform float uRefract;
uniform float4 uTint;
uniform float uSway;
uniform float uRim;
uniform float uRiseIn;

// One layer of bubbles. p is in slot widths. Returns the position inside the bubble as a vector from
// its centre in units of its radius (xy), the bubble mask (z) and the distance from the centre (w).
float4 bubbleLayer(float2 p, float t, float seed) {
    float colRnd = hash21(float2(floor(p.x), seed));
    p.y += t * (0.5 + 0.6 * colRnd) + colRnd * 13.0;
    float2 id = floor(p);
    float2 f = fract(p) - 0.5;
    float n = hash21(id + float2(seed * 7.0));
    float n2 = hash21(id + float2(31.3 + seed));
    float rad = 0.07 + 0.24 * n2 * n2;
    float2 c = float2((n - 0.5) * 0.2 + uSway * 0.08 * sin(t * 2.0 + n * TAU), (n2 - 0.5) * 0.2);
    // A bubble is never quite round: it flexes as it rises.
    float flex = 0.05 * sin(t * 3.1 + n * TAU);
    float2 q = (f - c) / rad * float2(1.0 + flex, 1.0 - flex);
    float l = length(q);
    float m = smoothstep(1.0, 0.96, l) * step(n, uCount);
    return float4(q, m, l);
}

half4 main(float2 xy) {
    float A = clamp(uIntensity, 0.0, 2.0);
    float t = uTime * uSpeed;
    float2 p = xy / max(uSize, 1.0);
    float4 b = bubbleLayer(p, t, 1.0);
    if (b.z < 0.001) { b = bubbleLayer(p * 1.9 + float2(3.1, 0.7), t * 1.25, 2.0); }

    // The first bubbles climb in from the bottom edge.
    float vis = 1.0;
    if (uRiseIn > 0.001) {
        float frontY = uRes.y * (1.0 - uTime / uRiseIn * 1.2);
        vis = smoothstep(frontY - 60.0 * uDensity, frontY + 60.0 * uDensity, xy.y);
    }
    float m = b.z * vis * min(uAmount, 1.0);
    float l = clamp(b.w, 0.0, 1.0);
    float2 q = b.xy;
    float2 nd = q / max(b.w, 0.001);
    // A soap film bends light only near its edge; the middle of a bubble is almost clear.
    float bend = pow(l, 4.0);
    float2 off = -q * (0.05 + 0.9 * bend) * uRefract * A * m;
    float4 col = disp(xy, off, uChroma * bend);
    // The film can be frosted from the rim toward the centre.
    col = soften(col, xy + off, m * smoothstep(1.0 - uBlurCover * 1.3, 1.0, l) * min(A, 1.0), 0.2);
    float3 rgb = col.rgb;

    // Thin-film colours swirl over the skin and gather toward the edge.
    float swirl = vnoise(q * 1.6 + float2(t * 0.25, -t * 0.2) + xy / max(uSize, 1.0) * 0.7);
    float3 film = float3(0.5) + 0.5 * cos(TAU * (l * 1.3 + swirl * 1.3 + atan(q.y, q.x) / TAU + float3(0.0, 0.33, 0.67)));
    float skin = (0.05 + 0.6 * pow(l, 3.0)) * m;
    rgb = mix(rgb, mix(film, uTint.rgb, 0.4), clamp(uTint.a * skin * 1.2, 0.0, 1.0));
    rgb += film * skin * 0.22 * uRim;

    // The edge is a hair-thin bright line. The light source shows as a curved reflection on the upper
    // left, a fainter one opposite it, and one sharp glint.
    float2 L = normalize(float2(-0.6, -0.8));
    float toward = dot(nd, L);
    rgb += float3(pow(l, 16.0) * 0.5 * m * uRim);
    float arc = smoothstep(0.6, 0.72, l) * (1.0 - smoothstep(0.82, 0.92, l)) * m * uRim;
    rgb += float3(arc * smoothstep(0.6, 0.92, toward) * 0.65);
    rgb += float3(arc * smoothstep(0.78, 0.98, -toward) * 0.25);
    rgb += float3(smoothstep(0.1, 0.0, length(q - L * 0.5)) * 0.9 * m * uRim);
    return fin(rgb, col.a);
}
"""
    }
}
