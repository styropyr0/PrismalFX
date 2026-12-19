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
import com.matrix.prismalfx.fallbackBand
import com.matrix.prismalfx.fallbackOrb
import com.matrix.prismalfx.fallbackRing
import com.matrix.prismalfx.fallbackScrim
import com.matrix.prismalfx.farthestCorner
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * A blob of liquid glass that magnifies what is under it, with colour fringing and a bright rim.
 * Runs until stopped. Let it follow a finger with `handle.followLiquid { fingerPosition }`: it lags,
 * overshoots, stretches along its path and wobbles to rest. Or place it yourself with
 * `handle.update<LiquidLens> { it.copy(center = FxPoint.px(pos)) }`.
 *
 * @param center middle of the lens.
 * @param radius size of the lens.
 * @param magnification zoom at the middle of the lens; 1 is none.
 * @param wobble how much the outline moves like liquid, 0..1.
 * @param tint colour of the glass; its alpha sets the strength.
 * @param rimLight strength of the rim and specular highlights.
 * @param shadow strength of the soft shadow around the lens.
 * @param motion how the lens is deformed by its own movement; `followLiquid` sets it.
 * @param chromaticAberration colour fringing toward the rim of the lens, 0..1.
 * @param blur blur of the content seen through the lens.
 * @param blurCoverage how far the blur reaches from the rim of the lens toward its centre; 1 blurs all of it.
 */
@Immutable
data class LiquidLens(
    override val center: FxPoint = FxPoint.Center,
    val radius: Dp = 96.dp,
    val magnification: Float = 1.6f,
    val wobble: Float = 0.05f,
    val tint: Color = PrismalColors.Ice.copy(alpha = 0.25f),
    val rimLight: Float = 1f,
    val shadow: Float = 0.6f,
    override val motion: LiquidMotion = LiquidMotion.Rest,
    override val chromaticAberration: Float = 0.35f,
    override val blur: Dp = 6.dp,
    override val blurCoverage: Float = 0.45f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 350.milliseconds, fadeOut = 300.milliseconds),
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
        dp("uRadius", radius)
        float("uMag", magnification.coerceAtLeast(0.1f))
        float("uWobble", wobble)
        color("uTint", tint)
        float("uRim", rimLight)
        float("uShadow", shadow)
        motion("uMotion", motion, radius.value * density)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val c = this@LiquidLens.center.resolve(size)
        val r = radius.toPx() * frame.amount
        fallbackOrb(c, r, tint.copy(alpha = 1f), tint.alpha * intensity)
        fallbackRing(c, r, 2f, Color.White, 0.6f * rimLight * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uCenter;
uniform float uRadius;
uniform float uMag;
uniform float uWobble;
uniform float4 uTint;
uniform float uRim;
uniform float uShadow;
uniform float4 uMotion;

half4 main(float2 xy) {
    float A = clamp(uIntensity, 0.0, 2.0);
    float grow = ease(uAmount);
    // v0 is the real offset from the centre, v the same place in the round lens before it was deformed:
    // the outline, the rim and the light follow v, the magnified picture follows v0.
    float2 v0 = xy - uCenter;
    float2 v = liquid(v0, uMotion);
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float t = uTime;
    // The outline breathes in a few slow waves that travel round it. They are smooth all the way round,
    // where a noise would leave flat stretches and corners in the outline.
    float ang = atan(dir.y, dir.x);
    float wob = 0.5 * sin(2.0 * ang + t * 1.1) + 0.32 * sin(3.0 * ang - t * 1.7 + 1.3) + 0.18 * sin(5.0 * ang + t * 2.3 + 4.0);
    float R = max(uRadius * grow * (1.0 + uWobble * wob), 1.0);
    float q = clamp(r / R, 0.0, 1.0);

    float4 base = src(xy);
    float2 sv = v - float2(0.0, 7.0 * uDensity);
    float sh = exp(-max(length(sv) - R, 0.0) / (14.0 * uDensity)) * uShadow * grow;
    float3 outside = base.rgb * (1.0 - sh * 0.35);

    float mag = mix(1.0, uMag, min(A, 1.0)) * max(A, 1.0);
    float scale = (1.0 / mag) * (1.0 + (mag - 1.0) * pow(q, 5.0));
    float edge = smoothstep(0.7, 1.0, q);
    float2 sp = uCenter + v0 * scale - dir * edge * edge * R * 0.12 * min(A, 1.0);
    float4 glass = disp(xy, sp - xy, uChroma * (0.3 + edge * 2.0));
    // Blur inside the lens: it starts at the rim and reaches toward the centre with the coverage.
    glass = soften(glass, sp, smoothstep(1.0 - uBlurCover * 1.3, 1.0, q) * min(A, 1.0), 0.1);
    float3 g = mix(glass.rgb, uTint.rgb, uTint.a * (0.15 + 0.5 * pow(q, 3.0)));

    float2 L = normalize(float2(-0.6, -0.8));
    float facing = 0.5 + 0.5 * dot(dir, L);
    float rim = pow(q, 10.0) * uRim;
    g += float3(rim * (0.25 + 0.75 * facing * facing) * 0.8);
    g += float3(rim * pow(1.0 - facing, 3.0) * 0.35);
    g += float3(smoothstep(0.32, 0.0, length(v / R - L * 0.55)) * 0.35 * uRim);

    float mask = smoothstep(R + 0.75, R - 0.75, r) * step(0.001, grow);
    return fin(mix(outside, g, mask), mix(base.a, glass.a, mask));
}
"""
    }
}

/**
 * The colours of the screen burst apart like light through a prism, then settle back together.
 * Plays once. Made for unlock and mode changes.
 *
 * @param origin the point the colours split away from.
 * @param spread how far the colours separate at the peak.
 * @param twist how much the split swirls around the origin instead of pointing straight out, 0..1.
 * @param radial 1 makes the split grow with distance from the origin; 0 splits the whole screen evenly.
 * @param flash brightness of the ring of light that travels outward.
 * @param chromaticAberration scales how far the colours separate; 1 is the designed split, 0 keeps them together.
 * @param blur how far the picture defocuses while the colours are apart.
 * @param blurCoverage 0 defocuses only where the split is strongest, 1 the whole screen.
 */
@Immutable
data class PrismSplit(
    val origin: FxPoint = FxPoint.Center,
    val spread: Dp = 22.dp,
    val twist: Float = 0.35f,
    val radial: Float = 0.7f,
    val flash: Float = 0.5f,
    override val chromaticAberration: Float = 1f,
    override val blur: Dp = 6.dp,
    override val blurCoverage: Float = 0.5f,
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
        dp("uSpread", spread)
        float("uTwist", twist)
        float("uRadial", radial.coerceIn(0f, 1f))
        float("uFlash", flash)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val o = origin.resolve(size)
        val a = flash * (1f - frame.progress) * intensity
        val r = frame.progress * farthestCorner(o)
        fallbackRing(o, r, 6f, PrismalColors.Pink, a)
        fallbackRing(o, r * 0.94f, 6f, PrismalColors.Mint, a)
        fallbackRing(o, r * 0.88f, 6f, PrismalColors.Cyan, a)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float2 uOrigin;
uniform float uSpread;
uniform float uTwist;
uniform float uRadial;
uniform float uFlash;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float p = uProgress;
    float s = smoothstep(0.0, 0.12, p) * pow(1.0 - p, 2.0);
    s *= 1.0 + 0.25 * sin(p * 24.0) * (1.0 - p);
    float2 v = xy - uOrigin;
    float r = length(v);
    float2 dir = v / max(r, 0.001);
    float maxR = length(max(uOrigin, uRes - uOrigin));
    float fall = mix(1.0, clamp(r / maxR, 0.0, 1.0) * 1.25, uRadial);
    float2 axis = normalize(dir + float2(-dir.y, dir.x) * uTwist + float2(0.0001));
    float amt = uSpread * s * fall * A * uChroma;

    // The picture defocuses while the colours are apart. The defocus is part of the spectral taps, so it
    // softens the separated colours instead of replacing them with a plain blur.
    float soft = uBlur * clamp(s * mix(fall, 1.0, uBlurCover) * min(A, 1.0), 0.0, 1.0);
    float a0 = hash21(xy) * TAU;

    // Twenty-four taps across the spectrum: red sampled furthest out, blue furthest in.
    float3 acc = float3(0.0);
    float3 wsum = float3(0.0);
    for (int i = 0; i < 24; i++) {
        float fi = float(i);
        float k = fi / 11.5 - 1.0;
        float3 w = max(float3(0.0), float3(1.0) - abs(float3(k - 1.0, k, k + 1.0)));
        // Each tap also sits on a disc of the blur radius; the scrambled radius keeps it independent of k.
        float da = fi * 2.39996 + a0;
        float2 disc = float2(cos(da), sin(da)) * sqrt(fract(fi * 0.618034 + 0.31)) * soft;
        acc += src(xy + axis * k * amt + disc).rgb * w;
        wsum += w;
    }
    float3 rgb = acc / wsum;
    float ringW = 46.0 * uDensity;
    float x = (r - p * maxR * 1.3) / ringW;
    float ring = exp(-x * x) * (1.0 - p) * uFlash * A;
    float3 rainbow = float3(0.5) + 0.5 * cos(TAU * (x * 0.35 + float3(0.0, 0.33, 0.67)));
    rgb = lit(rgb, mix(float3(1.0), rainbow, 0.6), ring * 0.6);
    return fin(rgb, src(xy).a);
}
"""
    }
}

/**
 * A band of light sweeps across the screen as if it were a sheet of glass being tilted, bending the
 * content slightly as it passes. Plays once. Made for success and refresh.
 *
 * @param angle direction the band travels, in degrees; 0 moves left to right, 90 top to bottom.
 * @param width width of the band.
 * @param color colour of the light; its alpha sets the strength.
 * @param refraction how far the content is bent under the band.
 * @param rainbow how much the edges of the band break into colour, 0..1.
 * @param chromaticAberration colour fringing under the band, 0..1.
 * @param blur blur of the thick glass under the band of light.
 * @param blurCoverage width of the blurred strip around the band.
 */
@Immutable
data class GlassSheen(
    val angle: Float = 25f,
    val width: Dp = 90.dp,
    val color: Color = Color.White,
    val refraction: Dp = 10.dp,
    val rainbow: Float = 0.6f,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 8.dp,
    override val blurCoverage: Float = 0.4f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.oneShot(1.2.seconds, fadeOut = 0.milliseconds),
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
        float("uRainbow", rainbow)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackBand(
            angle * PI.toFloat() / 180f,
            frame.progress,
            width.toPx(),
            color,
            0.5f * color.alpha * frame.amount * intensity,
        )
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uAngle;
uniform float uWidth;
uniform float4 uColor;
uniform float uRefract;
uniform float uRainbow;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float2 d = float2(cos(uAngle), sin(uAngle));
    float proj = dot(xy, d);
    float pmin = min(0.0, d.x * uRes.x) + min(0.0, d.y * uRes.y);
    float pmax = max(0.0, d.x * uRes.x) + max(0.0, d.y * uRes.y);
    float w = max(uWidth, 1.0);
    float pos = mix(pmin - w * 2.0, pmax + w * 2.0, ease(uProgress));
    float x = (proj - pos) / w;
    float band = exp(-x * x * 2.5);
    float x2 = (proj - pos + w * 1.35) / (w * 0.28);
    float band2 = exp(-x2 * x2 * 2.5) * 0.55;
    float slope = -x * band * 2.0 - x2 * band2;
    float4 col = disp(xy, d * slope * uRefract * A, uChroma);
    // The passing band is thick glass; coverage widens the blurred strip around it.
    float wide = 0.4 + uBlurCover * 3.0;
    col = soften(col, xy + d * slope * uRefract * A, exp(-x * x * 2.5 / (wide * wide)) * min(A, 1.0), 0.2);
    float3 rain = float3(0.5) + 0.5 * cos(TAU * (x * 0.35 + float3(0.0, 0.33, 0.67)));
    float3 sheen = mix(uColor.rgb, rain, uRainbow * smoothstep(0.2, 1.0, abs(x)));
    float k = (band + band2) * uColor.a * 0.6 * A;
    float3 rgb = col.rgb + sheen * k * (float3(1.0) - col.rgb * 0.5);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * Frost grows across the screen behind a bright, clear leading edge. The frost is made of ice crystals:
 * each one bends and blurs the content a little differently, their seams catch the light, and some of
 * them sparkle. The growing front is uneven, as real frost is.
 * With [hold] it frosts the whole screen and stays until stopped. Made for transitions and privacy.
 *
 * @param angle direction the frost travels, in degrees; 0 moves left to right, 90 top to bottom.
 * @param hold when true the frost fills in behind the edge and stays; [PrismalTiming.duration] is then
 * the time the edge takes to cross.
 * @param tint colour of the frost; its alpha sets the strength.
 * @param grain how sandblasted the ice looks, 0..1.
 * @param edgeLight brightness of the leading edge.
 * @param refraction how far the content is bent at the leading edge.
 * @param crystals how strongly the frost breaks into ice crystals, 0..1; 0 gives smooth frosted glass.
 * @param crystalSize size of one ice crystal.
 * @param chromaticAberration colour fringing at the clear leading edge, 0..1.
 * @param blur blur radius of the frosted glass.
 * @param blurCoverage width of the frosted band as a fraction of the screen (ignored with [hold]).
 */
@Immutable
data class FrostedSweep(
    val angle: Float = 0f,
    val hold: Boolean = false,
    val tint: Color = PrismalColors.Ice.copy(alpha = 0.22f),
    val grain: Float = 0.7f,
    val edgeLight: Float = 0.8f,
    val refraction: Dp = 18.dp,
    val crystals: Float = 0.7f,
    val crystalSize: Dp = 20.dp,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 18.dp,
    override val blurCoverage: Float = 0.45f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming =
        if (hold) PrismalTiming(1.1.seconds, PrismalTiming.Infinite, fadeOut = 500.milliseconds)
        else PrismalTiming.oneShot(1.6.seconds, fadeOut = 0.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        float("uAngle", angle * PI.toFloat() / 180f)
        flag("uHold", hold)
        color("uTint", tint)
        float("uGrain", grain)
        float("uEdge", edgeLight)
        dp("uRefract", refraction)
        float("uCrystals", crystals)
        dp("uCell", crystalSize)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val a = angle * PI.toFloat() / 180f
        if (hold) {
            val covered = (frame.time / frame.duration).coerceIn(0f, 1f)
            fallbackScrim(tint.copy(alpha = 1f), (tint.alpha + 0.3f) * covered * frame.amount * intensity)
        } else {
            fallbackBand(a, frame.progress, blurCoverage * size.maxDimension * 0.5f, tint.copy(alpha = 1f), 0.6f * intensity)
        }
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uAngle;
uniform float uHold;
uniform float4 uTint;
uniform float uGrain;
uniform float uEdge;
uniform float uRefract;
uniform float uCrystals;
uniform float uCell;

// The ice crystal under p (in crystal widths): a random lean for it (xy, -0.5..0.5), the distance to its
// nearest seam (z) and a random number for it (w).
float4 crystal(float2 p) {
    float2 ip = floor(p);
    float2 fp = fract(p);
    float d1 = 8.0;
    float d2 = 8.0;
    float2 id = float2(0.0);
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float2 g = float2(float(i), float(j));
            float2 r = g + hash22(ip + g) - fp;
            float dd = dot(r, r);
            if (dd < d1) {
                d2 = d1;
                d1 = dd;
                id = ip + g;
            } else if (dd < d2) {
                d2 = dd;
            }
        }
    }
    return float4(hash22(id + float2(4.7)) - 0.5, sqrt(d2) - sqrt(d1), hash21(id + float2(3.1)));
}

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float2 d = float2(cos(uAngle), sin(uAngle));
    float proj = dot(xy, d);
    float pmin = min(0.0, d.x * uRes.x) + min(0.0, d.y * uRes.y);
    float pmax = max(0.0, d.x * uRes.x) + max(0.0, d.y * uRes.y);
    float soft = 30.0 * uDensity;
    float bandPx = max(uBlurCover, 0.02) * (pmax - pmin);
    float pr = uProgress;
    float travel = bandPx + soft * 3.0;
    if (uHold > 0.5) {
        pr = clamp(uTime / uDuration, 0.0, 1.0);
        travel = soft * 5.0;
    }
    float front = mix(pmin - soft * 2.0, pmax + travel, pr);

    // Frost does not advance in a straight line: it reaches ahead in some places and lags in others.
    float2 q = xy / uDensity;
    float rough = (fbm(q * 0.012) - 0.5) * 2.4 + (vnoise(q * 0.09) - 0.5) * 0.8;
    float behind = front - proj + rough * soft * uCrystals;
    float m = smoothstep(0.0, soft, behind);
    if (uHold < 0.5) { m *= 1.0 - smoothstep(bandPx - soft, bandPx, behind); }
    m *= min(A, 1.0);

    float4 cr = crystal(xy / max(uCell, 2.0));
    float ex = behind / (soft * 0.5);
    float e = exp(-ex * ex) * uAmount;
    // The edge bends the content as it passes; behind it each crystal leans its own way.
    float2 off = d * e * uRefract * A + cr.xy * uCell * 0.6 * uCrystals * m;
    float4 col = disp(xy, off, uChroma);
    float rad = uBlur * m * max(A, 1.0) * mix(1.0, 0.6 + 0.8 * cr.w, uCrystals);
    if (rad > 0.5) { col = blur(xy + off, rad, uGrain); }

    float3 rgb = mix(col.rgb, uTint.rgb, clamp(uTint.a * m * mix(1.0, 0.7 + 0.6 * cr.w, uCrystals), 0.0, 1.0));
    // Each crystal is a little lighter or darker than its neighbours, and the seams between them shine.
    rgb *= 1.0 + (cr.w - 0.5) * 0.16 * uCrystals * m;
    rgb += float3((1.0 - smoothstep(0.0, 0.06, cr.z)) * 0.1 * uCrystals * m);
    // A few crystals sparkle, each in its own time.
    float twinkle = pow(max(sin(uTime * 3.0 + cr.w * 40.0), 0.0), 20.0) * step(0.72, fract(cr.w * 7.3));
    rgb += float3(twinkle * smoothstep(0.12, 0.4, cr.z) * 0.45 * uCrystals * m);
    rgb += float3((hash21(xy) - 0.5) * 0.05 * uGrain * m);

    float lineW = 1.5 * uDensity;
    float lx = (behind - soft * 0.1) / lineW;
    rgb += float3(e * 0.3 + exp(-lx * lx) * 0.5) * uEdge * A;
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * A patch wiped clear in [Condensation] fog. With only [center] it is a circle; with [end] it is the
 * stroke of a finger from [center] to [end]. `handle.followWipe { fingerPosition }` makes these from a
 * finger for you.
 *
 * @param radius half the width of the patch.
 * @param strength 1 is freshly wiped, 0 is fogged over again.
 * @param age seconds since it was wiped. The water pushed to its lower edge gathers and runs down as it ages.
 */
@Immutable
data class ClearSpot(
    val center: FxPoint,
    val radius: Dp = 70.dp,
    val end: FxPoint = center,
    val strength: Float = 1f,
    val age: Float = 0f,
)

/**
 * The screen fogs over from the edges like a cold window. The fog is made of water: beads form in it,
 * now and then one grows heavy and runs down leaving a clear streak, and wherever the glass is wiped it
 * clears, with a wet ridge pushed up around the wiped patch; the water wiped off gathers under the patch
 * and runs down the glass, and after a while the fog closes over it again. Runs until stopped. Made for lock and focus
 * modes.
 *
 * @param fog colour of the fog; its alpha sets how milky it is.
 * @param grain how sandblasted the fog looks, 0..1.
 * @param droplets how many beads of water sit in the fog, 0..1.
 * @param drips how often a bead runs down the glass, 0..1; 0 turns the drips off.
 * @param clearSpots up to [MaxClearSpots] wiped patches. `handle.followWipe { fingerPosition }` keeps them up to
 * date from a finger.
 * @param chromaticAberration colour fringing in the water: the beads, the drips and the edge of the fog, 0..1.
 * @param blur blur radius of the fogged glass.
 * @param blurCoverage how far the fog reaches toward the middle; 0 is none, 1 covers nearly everything.
 */
@Immutable
data class Condensation(
    val fog: Color = PrismalColors.Ice.copy(alpha = 0.4f),
    val grain: Float = 0.6f,
    val droplets: Float = 0.7f,
    val drips: Float = 0.6f,
    val clearSpots: List<ClearSpot> = emptyList(),
    val cornerRadius: Dp = Dp.Unspecified,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 16.dp,
    override val blurCoverage: Float = 0.85f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 1600.milliseconds, fadeOut = 900.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        color("uFog", fog)
        float("uGrain", grain)
        float("uDroplets", droplets)
        float("uDrips", drips)
        corner("uCorner", cornerRadius)
        // When there are more patches than the shader draws, the newest ones win.
        val shown = clearSpots.takeLast(MaxClearSpots)
        for (i in 0 until MaxClearSpots) {
            val spot = shown.getOrNull(i)
            if (spot == null) {
                float4("uS$i", 0f, 0f, 0f, 0f)
                float3("uT$i", 0f, 0f, 0f)
            } else {
                val a = spot.center.resolve(size)
                val b = spot.end.resolve(size)
                float4("uS$i", a.x, a.y, b.x, b.y)
                float3("uT$i", spot.radius.value * density, spot.strength.coerceIn(0f, 1f), spot.age.coerceAtLeast(0f))
            }
        }
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackScrim(fog.copy(alpha = 1f), fog.alpha * blurCoverage * frame.amount * intensity)
    }

    companion object {
        /** The most wiped patches drawn at once. */
        const val MaxClearSpots: Int = 6

        private val Source = PrismalShaderLib.Prelude + """
uniform float4 uFog;
uniform float uGrain;
uniform float uDroplets;
uniform float uDrips;
uniform float uCorner;
uniform float4 uS0;
uniform float4 uS1;
uniform float4 uS2;
uniform float4 uS3;
uniform float4 uS4;
uniform float4 uS5;
uniform float3 uT0;
uniform float3 uT1;
uniform float3 uT2;
uniform float3 uT3;
uniform float3 uT4;
uniform float3 uT5;

// A wiped stroke from s.xy to s.zw with an uneven, hand-wiped outline. t is its half width, its strength
// and its age. z is 1 inside it, xy points outward and is strongest on its edge, where the wipe pushed
// the water into a ridge. As the strength falls the fog closes in from the sides. The stronger of prev
// and this stroke is returned.
float3 wipe(float3 prev, float2 xy, float4 s, float3 t, float n) {
    if (t.x <= 0.0 || t.y <= 0.0) { return prev; }
    float2 ab = s.zw - s.xy;
    float h = clamp(dot(xy - s.xy, ab) / max(dot(ab, ab), 0.0001), 0.0, 1.0);
    float2 v = xy - (s.xy + ab * h);
    float r = length(v);
    float rad = t.x * mix(0.45, 1.0, t.y);
    float m = (1.0 - smoothstep(rad * (0.7 + n * 0.2), rad * (1.0 + n * 0.25), r)) * smoothstep(0.0, 0.3, t.y);
    if (m <= prev.z) { return prev; }
    return float3(v / max(r, 0.001) * m * (1.0 - m) * 4.0, m);
}

// The water wiped off a stroke gathers along its lower edge and, lane by lane, grows heavy and runs
// down. q is the position in dp. Returns the bead at the head of a run (xy: position inside it, in
// radii; z: its mask) and the clear streak it leaves (w). The stronger of prev and this is returned.
float4 runoff(float4 prev, float2 q, float4 s, float3 t) {
    if (t.x <= 0.0 || t.y <= 0.0) { return prev; }
    float2 a = s.xy / uDensity;
    float2 b = s.zw / uDensity;
    float rad = t.x / uDensity * 0.9;
    float laneW = 22.0;
    float lane = floor(q.x / laneW);
    float l1 = hash21(float2(lane, 3.0 + floor(a.x * 0.37)));
    float l2 = hash21(float2(lane, 11.0 + floor(a.y * 0.37)));
    float lx = (lane + 0.5 + (l1 - 0.5) * 0.5) * laneW;
    // The lowest point of the stroke in this lane.
    float y0 = -100000.0;
    float da = lx - a.x;
    float db = lx - b.x;
    if (abs(da) < rad) { y0 = max(y0, a.y + sqrt(rad * rad - da * da)); }
    if (abs(db) < rad) { y0 = max(y0, b.y + sqrt(rad * rad - db * db)); }
    float span = b.x - a.x;
    if (abs(span) > 1.0) {
        float h = (lx - a.x) / span;
        if (h > 0.0 && h < 1.0) { y0 = max(y0, mix(a.y, b.y, h) + rad); }
    }
    if (y0 < -50000.0 || l2 < 0.35) { return prev; }
    // The bead swells first, then lets go and creeps down, slowing as it runs out of water.
    float wait = 0.25 + l1 * 1.5;
    float run = max(t.z - wait, 0.0);
    float reach = 50.0 + 230.0 * l2 * l2;
    float fall = reach * (1.0 - exp(-run * (0.35 + 0.5 * l1)));
    float size = smoothstep(0.0, wait, t.z) * smoothstep(0.0, 0.25, t.y);
    float wdt = (2.2 + 1.8 * l1) * size;
    float headY = y0 - 3.0 + fall;
    float x = q.x - lx - 2.0 * sin(q.y * 0.05 + l1 * 30.0) * smoothstep(0.0, 30.0, q.y - y0);
    float streak = smoothstep(wdt, wdt * 0.4, abs(x)) * step(y0 - 6.0, q.y) * step(q.y, headY) * step(0.01, size);
    float2 hv = float2(x, (q.y - headY) * 0.8) / max(wdt * 1.7, 0.01);
    float head = smoothstep(1.0, 0.75, length(hv)) * step(0.01, size);
    float4 d = float4(hv * head, head, streak);
    if (prev.z > d.z) { d.xyz = prev.xyz; }
    d.w = max(d.w, prev.w);
    return d;
}

// Beads of water, one per cell at most. Returns the lens vector (xy: position inside the bead from its
// centre, in radii) and the mask (z).
float3 beads(float2 p, float seed) {
    float2 id = floor(p);
    float2 f = fract(p) - 0.5;
    float n = hash21(id + float2(seed));
    float rad = 0.1 + 0.26 * n * n;
    float2 q = (f - (hash22(id + float2(3.3, seed)) - 0.5) * 0.5) / rad;
    float m = smoothstep(1.0, 0.75, length(q)) * step(1.0 - uDroplets * 0.75, hash21(id + float2(8.1, seed)));
    return float3(q * m, m);
}

half4 main(float2 xy) {
    float d = max(edgeDist(xy, uCorner), 0.0);
    float hm = 0.5 * min(uRes.x, uRes.y);
    float2 q = xy / uDensity;
    float n = fbm(q * 0.006 + float2(0.0, uTime * 0.02));
    float n2 = fbm(q * 0.03 + float2(5.0));
    float reach = uBlurCover * uAmount * hm * 2.0;
    float fogm = 1.0 - smoothstep(reach * 0.35, max(reach, 1.0), d + (n - 0.5) * hm * 0.6);
    fogm *= step(0.001, uAmount * uBlurCover);
    // The thin edge of the fog bends light toward the border. Along the middle of the screen the two
    // sides meet and pull opposite ways, so it lets go there.
    float film = fogm * (1.0 - fogm) * 4.0 * smoothstep(0.0, 0.3 * hm, hm - d);

    float3 w = float3(0.0);
    w = wipe(w, xy, uS0, uT0, n2);
    w = wipe(w, xy, uS1, uT1, n2);
    w = wipe(w, xy, uS2, uT2, n2);
    w = wipe(w, xy, uS3, uT3, n2);
    w = wipe(w, xy, uS4, uT4, n2);
    w = wipe(w, xy, uS5, uT5, n2);

    // Drips: in some lanes a heavy bead creeps down the glass and leaves a clear streak above it.
    float laneW = 46.0;
    float lane = floor(q.x / laneW);
    float lr = hash21(float2(lane, 5.0));
    float cycle = uTime * 0.035 * (0.5 + lr) + lr * 7.0;
    float has = step(1.0 - uDrips * 0.6, hash21(float2(lane, floor(cycle))));
    float headY = fract(cycle) * (uRes.y / uDensity + 60.0) - 20.0;
    float lx = (lane + 0.5 + (lr - 0.5) * 0.5) * laneW + 5.0 * sin(q.y * 0.03 + lr * 20.0);
    float above = headY - q.y;
    float dripW = 3.5 + 2.0 * lr;
    float streak = smoothstep(dripW, dripW * 0.5, abs(q.x - lx)) * step(0.0, above) * exp(-above / 260.0) * has;
    float2 hv = float2(q.x - lx, (q.y - headY) * 0.85) / (dripW * 1.6);
    float head = smoothstep(1.0, 0.75, length(hv)) * has;

    // Water running off the wiped strokes joins the drips.
    float4 ro = float4(0.0);
    ro = runoff(ro, q, uS0, uT0);
    ro = runoff(ro, q, uS1, uT1);
    ro = runoff(ro, q, uS2, uT2);
    ro = runoff(ro, q, uS3, uT3);
    ro = runoff(ro, q, uS4, uT4);
    ro = runoff(ro, q, uS5, uT5);
    // It only shows outside the wiped patches, where there is fog for it to cut through.
    ro *= 1.0 - w.z;
    streak = max(streak, ro.w);
    if (ro.z > head) { hv = ro.xy / max(ro.z, 0.001); head = ro.z; }

    // Beads only sit where there is fog to form them, and a wipe or a drip sweeps them away.
    float3 b1 = beads(q / 9.0, 1.0);
    float3 b2 = beads(q / 4.5 + float2(3.3), 2.0) * (1.0 - b1.z);
    float wet = smoothstep(0.05, 0.4, fogm) * (1.0 - w.z) * (1.0 - streak) * (1.0 - head);
    float2 lens = (b1.xy + b2.xy) * wet + hv * head * fogm;
    float water = clamp((b1.z + b2.z) * wet + head * fogm, 0.0, 1.0);

    fogm *= (1.0 - w.z) * (1.0 - streak * 0.9) * (1.0 - water * 0.85);
    float k = fogm * clamp(uIntensity, 0.0, 1.5);

    // Water bends light: the beads show the scene upside down, the ridge of a wipe and the thin edge of
    // the fog pull it sideways.
    float2 off = edgeNormal(xy, uCorner) * film * 14.0 * uDensity + w.xy * 9.0 * uDensity * uAmount
        - lens * 9.0 * uDensity * uAmount;
    float4 col = disp(xy, off, uChroma);
    if (k > 0.01) { col = blur(xy + off, uBlur * k, uGrain); }
    float3 rgb = mix(col.rgb, uFog.rgb, clamp(uFog.a * k, 0.0, 1.0));

    // Each bead is dark above, bright below, and carries a glint. The wiped ridge catches a little light,
    // and a wipe leaves faint streaks of film behind.
    float rho = clamp(dot(lens, lens), 0.0, 1.0);
    float A = min(uAmount * uIntensity, 1.0);
    rgb *= 1.0 - water * rho * rho * (0.05 + 0.18 * clamp(-lens.y, 0.0, 1.0)) * A;
    rgb += float3(water * (0.04 + rho * smoothstep(0.1, 1.0, lens.y) * 0.3) * A);
    rgb += float3(smoothstep(0.3, 0.08, length(lens + float2(0.35, 0.4))) * water * 0.45 * A);
    rgb += float3(length(w.xy) * 0.1 * A);
    rgb = mix(rgb, uFog.rgb, w.z * 0.07 * vnoise(float2(q.x * 0.4, q.y * 0.02)) * uFog.a * A);
    rgb += float3((hash21(xy) - 0.5) * 0.04 * uGrain * k);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * The screen breaks into glass facets that each bend the content their own way, then fits back together.
 * Plays once. Pause it at 0.5 to hold the broken state. Made for theme and mode switches.
 *
 * @param facetSize average size of one facet.
 * @param refraction how far each facet shifts the content.
 * @param edgeLight brightness of the lines between facets.
 * @param tint colour some facets pick up; its alpha sets the strength.
 * @param shimmer how fast the facets shift while broken.
 * @param chromaticAberration colour fringing inside the facets, 0..1.
 * @param blur frost of the frosted facets.
 * @param blurCoverage share of the facets that are frosted.
 */
@Immutable
data class CrystalFacets(
    val facetSize: Dp = 120.dp,
    val refraction: Dp = 22.dp,
    val edgeLight: Float = 0.6f,
    val tint: Color = PrismalColors.Cyan.copy(alpha = 0.5f),
    val shimmer: Float = 1f,
    override val chromaticAberration: Float = 0.28f,
    override val blur: Dp = 10.dp,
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
        dp("uSize", facetSize)
        dp("uRefract", refraction)
        float("uEdge", edgeLight)
        color("uTint", tint)
        float("uShimmer", shimmer)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val bell = sin(PI.toFloat() * frame.progress)
        fallbackScrim(tint.copy(alpha = 1f), 0.25f * tint.alpha * bell * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uSize;
uniform float uRefract;
uniform float uEdge;
uniform float4 uTint;
uniform float uShimmer;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float k = pow(max(sin(PI * clamp(uProgress, 0.0, 1.0)), 0.0), 0.7) * A;
    float cell = max(uSize, 4.0);
    float2 p = xy / cell;
    float2 ip = floor(p);
    float2 fp = fract(p);

    // Nearest and second nearest cell points give the facet and the distance to its border.
    float d1 = 8.0;
    float d2 = 8.0;
    float2 cid = float2(0.0);
    float2 cpos = float2(0.0);
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float2 g = float2(float(i), float(j));
            float2 o = float2(0.5) + 0.4 * sin(float2(uTime * uShimmer * 0.6) + TAU * hash22(ip + g));
            float2 r = g + o - fp;
            float dd = dot(r, r);
            if (dd < d1) {
                d2 = d1;
                d1 = dd;
                cid = ip + g;
                cpos = r;
            } else if (dd < d2) {
                d2 = dd;
            }
        }
    }
    float border = sqrt(d2) - sqrt(d1);
    float2 rnd = hash22(cid + float2(4.7)) - 0.5;
    float tilt = hash21(cid + float2(9.1));
    float2 off = (rnd * 2.0 * uRefract + cpos * cell * 0.25 * tilt) * k;
    float4 col = disp(xy, off, uChroma);
    // Some facets are frosted; coverage sets how many, and each has its own strength.
    float frost = step(hash21(cid + float2(2.3)), uBlurCover) * (0.4 + 0.6 * tilt);
    col = soften(col, xy + off, frost * min(k, 1.0), 0.5);

    float3 rgb = col.rgb * (1.0 + (tilt - 0.5) * 0.3 * min(k, 1.0));
    rgb = mix(rgb, uTint.rgb, clamp(uTint.a * k * 0.3 * tilt, 0.0, 1.0));
    float line = 1.0 - smoothstep(0.0, 0.035, border);
    rgb += float3(line * uEdge * k * 0.6);
    float glint = pow(max(sin(tilt * TAU + uProgress * TAU * 1.5), 0.0), 12.0);
    rgb += float3(glint * 0.22 * k);
    return fin(rgb, col.a);
}
"""
    }
}
