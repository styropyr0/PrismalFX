package com.matrix.prismalfx.effects

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.matrix.prismalfx.PrismalColors
import com.matrix.prismalfx.PrismalEffect
import com.matrix.prismalfx.PrismalFrame
import com.matrix.prismalfx.PrismalShaderLib
import com.matrix.prismalfx.PrismalTiming
import com.matrix.prismalfx.PrismalUniforms
import com.matrix.prismalfx.fallbackEdgeGlow
import com.matrix.prismalfx.fallbackOrb
import com.matrix.prismalfx.fallbackScrim
import kotlin.math.PI
import kotlin.math.cos
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Flowing multi-colour light around the screen border, with the content bending at the rim.
 * Runs until stopped. Made for assistant or voice invocation.
 *
 * @param colors four colours the light cycles through along the border.
 * @param width average depth of the glow band.
 * @param refraction how far the content is pulled at the rim.
 * @param flow speed of the colour and width motion; 1 is the designed speed.
 * @param cornerRadius corner radius of the screen the glow follows.
 * @param chromaticAberration colour fringing of the bent content: red and blue pulled apart, 0..1.
 * @param blur frost of the glowing band.
 * @param blurCoverage how far the frost reaches in from the border; 1 reaches the middle.
 */
@Immutable
data class AuroraEdge(
    val colors: List<Color> = listOf(PrismalColors.Cyan, PrismalColors.Violet, PrismalColors.Pink, PrismalColors.Amber),
    val width: Dp = 34.dp,
    val refraction: Dp = 16.dp,
    val flow: Float = 1f,
    val cornerRadius: Dp = Dp.Unspecified,
    override val chromaticAberration: Float = 0.22f,
    override val blur: Dp = 8.dp,
    override val blurCoverage: Float = 0.1f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        palette(colors)
        dp("uWidth", width)
        dp("uRefract", refraction)
        float("uFlow", flow)
        corner("uCorner", cornerRadius)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackEdgeGlow(colors, width.toPx() * 1.6f, 0.75f * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float4 uC1;
uniform float4 uC2;
uniform float4 uC3;
uniform float4 uC4;
uniform float uWidth;
uniform float uRefract;
uniform float uFlow;
uniform float uCorner;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float d = max(edgeDist(xy, uCorner), 0.0);
    float2 n = edgeNormal(xy, uCorner);
    float2 c = (xy - 0.5 * uRes) / uRes;
    float ang = atan(c.y, c.x);
    float2 ring = float2(cos(ang), sin(ang));
    float t = uTime * uFlow;
    float wob = fbm(ring * 1.6 + float2(t * 0.45, -t * 0.3));
    float wob2 = fbm(ring * 2.6 - float2(t * 0.25, t * 0.5) + float2(7.0));
    float w = max(uWidth * (0.45 + 1.1 * wob) * uAmount, 1.0);
    float band = exp(-d / w);
    float core = exp(-d / (w * 0.2));
    float lens = smoothstep(w * 2.4, 0.0, d);
    float2 off = n * lens * lens * uRefract * A;
    float4 col = disp(xy, off, uChroma);
    // Frost: the glow band is frosted glass, reaching further in as the coverage grows.
    float reach = w * 1.2 + uBlurCover * 0.6 * min(uRes.x, uRes.y);
    col = soften(col, xy + off, pow(1.0 - clamp(d / reach, 0.0, 1.0), 1.5) * min(A, 1.0), 0.3);
    float3 g = pal4(ang / TAU + t * 0.12 + wob2 * 0.35, uC1.rgb, uC2.rgb, uC3.rgb, uC4.rgb);
    float3 rgb = lit(col.rgb, g, band * A * 1.15);
    rgb += (g * 0.5 + float3(0.5)) * core * 0.55 * A;
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * Water clinging to the edge of the screen. It is thick in some places and thin in others, pools along
 * the bottom, and drops travel around the border and melt into it. The water is clear: it bends and
 * colour-splits what is under it and picks up light on its curved surface.
 * Runs until stopped. Made for listening and recording states.
 *
 * @param width how thick the water gets at its deepest.
 * @param refraction how far the content is bent under the water.
 * @param tint colour of the water; its alpha sets how strongly it colours the content.
 * @param highlight colour of the light on the water.
 * @param wobble how uneven the water is around the border, 0..1; 0 gives an even band.
 * @param flow how fast the water moves.
 * @param drops number of drops travelling around the border, 0..6.
 * @param iridescence strength of the oil-film colours on the surface, 0..1.
 * @param glints brightness of the lights that travel around the border; 0 turns them off.
 * @param shadow strength of the shadow the water casts on the content, 0..1.
 * @param chromaticAberration colour fringing where the water is steep, 0..1.
 * @param blur blur of the content seen through the water.
 * @param blurCoverage how far the blur reaches from the edge of the water into its thickest parts.
 */
@Immutable
data class LiquidRim(
    val width: Dp = 30.dp,
    val refraction: Dp = 34.dp,
    val tint: Color = PrismalColors.Cyan.copy(alpha = 0.2f),
    val highlight: Color = Color.White,
    val wobble: Float = 0.6f,
    val flow: Float = 1f,
    val drops: Int = 6,
    val iridescence: Float = 0.3f,
    val glints: Float = 1f,
    val shadow: Float = 0.6f,
    val cornerRadius: Dp = Dp.Unspecified,
    override val chromaticAberration: Float = 0.5f,
    override val blur: Dp = 3.dp,
    override val blurCoverage: Float = 0.6f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        dp("uWidth", width)
        dp("uRefract", refraction)
        color("uTint", tint)
        color("uHighlight", highlight)
        float("uWobble", wobble)
        float("uFlow", flow)
        float("uDrops", drops.coerceIn(0, 6).toFloat())
        float("uIrid", iridescence)
        float("uGlints", glints)
        float("uShadow", shadow)
        corner("uCorner", cornerRadius)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackEdgeGlow(listOf(tint.copy(alpha = 1f)), width.toPx(), (tint.alpha + 0.2f) * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float uWidth;
uniform float uRefract;
uniform float4 uTint;
uniform float4 uHighlight;
uniform float uWobble;
uniform float uFlow;
uniform float uDrops;
uniform float uIrid;
uniform float uGlints;
uniform float uShadow;
uniform float uCorner;

// A point on the border of the screen, m pixels in from the edge. s runs 0..1 clockwise.
float2 rimPoint(float s, float m) {
    float w = uRes.x - 2.0 * m;
    float h = uRes.y - 2.0 * m;
    float p = fract(s) * 2.0 * (w + h);
    if (p < w) { return float2(m + p, m); }
    p -= w;
    if (p < h) { return float2(m + w, m + p); }
    p -= h;
    if (p < w) { return float2(m + w - p, m + h); }
    return float2(m, m + h - (p - w));
}

// Signed distance to the surface of the water: negative inside it. The water is an uneven band along
// the border, deeper at the bottom where it pools, with drops that melt into it as they pass.
float water(float2 xy) {
    float2 c = (xy - 0.5 * uRes) / uRes;
    float ang = atan(c.y, c.x);
    float2 ring = float2(cos(ang), sin(ang));
    float t = uTime * uFlow;
    float vn = 0.6 * vnoise(ring * 2.0 + float2(t * 0.35, -t * 0.25))
        + 0.4 * vnoise(ring * 4.5 + float2(-t * 0.5, t * 0.3) + float2(7.0));
    float w = uWidth * uAmount * (mix(0.7, 0.2, uWobble) + uWobble * 1.5 * vn + 0.3 * smoothstep(-0.2, 0.5, c.y));
    // Measured from a rounder outline, so the water keeps soft corners on its inner side.
    float d = edgeDist(xy, uCorner + uWidth) - w;
    float k = max(uWidth * 0.8, 1.0);
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float on = step(fi + 0.5, uDrops);
        float dir = mix(-1.0, 1.0, step(0.5, fract(fi * 0.5)));
        float s = fi * 0.167 + dir * t * (0.018 + 0.011 * fi) + 0.02 * sin(t * 0.9 + fi * 2.3);
        float r = uWidth * (0.55 + 0.4 * sin(t * 0.8 + fi * 2.1)) * uAmount;
        d = smin(d, length(xy - rimPoint(s, uWidth * 0.35)) - r + (1.0 - on) * 100000.0, k);
    }
    return d;
}

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float Am = min(A, 1.0);
    float4 base = src(xy);
    float d = water(xy);
    // The water throws a soft shadow onto the screen beside it.
    float sh = exp(-max(d, 0.0) / (10.0 * uDensity)) * 0.3 * uShadow * Am;
    float3 outside = base.rgb * (1.0 - sh);
    if (d > 2.0 || uAmount < 0.001) { return fin(outside, base.a); }

    float2 e = float2(1.5, 0.0);
    float2 g = float2(water(xy + e.xy) - water(xy - e.xy), water(xy + e.yx) - water(xy - e.yx));
    float2 n = g / max(length(g), 0.0001);
    float depth = clamp(-d / max(uWidth * 0.55, 1.0), 0.0, 1.0);
    // The surface is steep at the edge of the water and flat where it is deep; the steep part is the lens.
    float bend = (1.0 - depth) * (1.0 - depth);
    // It shows what lies further in, squeezed, so the water stays clear instead of smearing the border.
    float2 off = n * bend * uRefract * A;
    float4 glass = disp(xy, off, uChroma * (0.3 + bend));
    // Blur starts at the edge of the water and reaches toward its deepest parts with the coverage.
    float reach = 1.0 - smoothstep(uBlurCover * 1.3 - 0.3, uBlurCover * 1.3, depth);
    glass = soften(glass, xy + off, reach * Am, 0.1);

    float3 body = mix(glass.rgb, uTint.rgb, uTint.a * (0.3 + 0.5 * depth) * Am);
    float2 c = (xy - 0.5 * uRes) / uRes;
    float ang = atan(c.y, c.x);
    float t = uTime * uFlow;
    float3 film = float3(0.5) + 0.5 * cos(TAU * (depth * 0.9 + ang / TAU * 2.0 + t * 0.06 + float3(0.0, 0.33, 0.67)));
    body = lit(body, film, uIrid * bend * 0.5 * A);

    // Light from the upper left: a bright line where the surface faces it, a faint one opposite,
    // and glints that travel around the border.
    float2 L = normalize(float2(-0.6, -0.8));
    float facing = 0.5 + 0.5 * dot(n, L);
    float glint = pow(max(cos(ang - t * 0.9), 0.0), 16.0) + 0.6 * pow(max(cos(ang + t * 0.6 + 2.0), 0.0), 24.0);
    float rim = pow(1.0 - depth, 6.0);
    body += uHighlight.rgb * rim * (0.12 + 0.75 * facing * facing + 0.9 * glint * uGlints) * 0.7 * A;
    body += uHighlight.rgb * rim * pow(1.0 - facing, 3.0) * 0.22 * A;
    // A soft sheen on the deep water.
    body += uHighlight.rgb * depth * (0.04 + 0.12 * glint * uGlints) * A;

    float mask = smoothstep(0.75, -0.75, d);
    return fin(mix(outside, body, mask), mix(base.a, glass.a, mask));
}
"""
    }
}

/**
 * A slow pulsing glow from the edges with a gentle lens swell of the whole screen, like breathing.
 * Runs until stopped. Made for idle and waiting states.
 *
 * @param color main glow colour. @param secondaryColor colour it drifts toward around the border.
 * @param depth how far the glow reaches into the screen.
 * @param period length of one breath.
 * @param swell how much the content swells at the edges with each breath, as a fraction of the screen.
 * @param chromaticAberration colour fringing of the swelling edges, 0..1.
 * @param blur how far the edges fall out of focus on each breath in.
 * @param blurCoverage how far toward the middle the soft focus reaches.
 */
@Immutable
data class BreathingHalo(
    val color: Color = PrismalColors.Violet,
    val secondaryColor: Color = PrismalColors.Cyan,
    val depth: Dp = 56.dp,
    val period: Duration = 3.6.seconds,
    val swell: Float = 0.035f,
    val cornerRadius: Dp = Dp.Unspecified,
    override val chromaticAberration: Float = 0.3f,
    override val blur: Dp = 6.dp,
    override val blurCoverage: Float = 0.25f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 900.milliseconds, fadeOut = 900.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        color("uC1", color)
        color("uC2", secondaryColor)
        dp("uDepth", depth)
        float("uPeriod", (period.inWholeMilliseconds / 1000f).coerceAtLeast(0.05f))
        float("uSwell", swell)
        corner("uCorner", cornerRadius)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        val seconds = (period.inWholeMilliseconds / 1000f).coerceAtLeast(0.05f)
        val breath = 0.5f - 0.5f * cos(frame.time * 2f * PI.toFloat() / seconds)
        fallbackEdgeGlow(
            listOf(color, secondaryColor),
            depth.toPx(),
            (0.25f + 0.45f * breath) * frame.amount * intensity,
        )
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float4 uC1;
uniform float4 uC2;
uniform float uDepth;
uniform float uPeriod;
uniform float uSwell;
uniform float uCorner;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float breath = ease(0.5 - 0.5 * cos(uTime * TAU / uPeriod));
    float d = max(edgeDist(xy, uCorner), 0.0);
    float2 c = xy - 0.5 * uRes;
    float rn = length(c / (0.5 * uRes));
    float k = uSwell * A * (0.3 + 0.7 * breath) * smoothstep(0.15, 1.3, rn);
    float4 col = disp(xy, -c * k, uChroma);
    // Focus breathes with the light: the edges soften on each breath in.
    float soft = smoothstep(1.15 - uBlurCover * 1.3, 1.45 - uBlurCover * 0.6, rn) * (0.35 + 0.65 * breath);
    col = soften(col, xy - c * k, soft * min(A, 1.0), 0.0);
    float depth = max(uDepth * (0.6 + 0.4 * breath), 1.0);
    float glow = exp(-d / depth);
    float inner = exp(-d / (depth * 0.22));
    float3 g = mix(uC1.rgb, uC2.rgb, 0.5 + 0.5 * sin(atan(c.y, c.x) * 2.0 + uTime * 0.5));
    float3 rgb = lit(col.rgb, g, glow * A * (0.22 + 0.5 * breath));
    rgb += g * inner * 0.3 * A * breath;
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * A bead of light that runs along the screen border with a fading tail, bending the content it passes.
 * Plays once. Made for notifications.
 *
 * @param color colour of the head. @param tailColor colour of the tail.
 * @param laps how many times it travels the whole border during one cycle.
 * @param start where on the border it starts: 0 is the top-left corner, 0.25 is roughly the top-right
 * corner, running clockwise to 1.
 * @param clockwise direction of travel.
 * @param size radius of the bead.
 * @param tailLength length of the tail as a fraction of the border.
 * @param refraction how far the content bulges under the bead.
 * @param chromaticAberration colour fringing under the bead, 0..1.
 * @param blur fog of the wake the bead leaves on the glass.
 * @param blurCoverage how deep into the screen the wake reaches.
 */
@Immutable
data class EdgeComet(
    val color: Color = PrismalColors.Ice,
    val tailColor: Color = PrismalColors.Cyan,
    val laps: Float = 1f,
    val start: Float = 0.12f,
    val clockwise: Boolean = true,
    val size: Dp = 26.dp,
    val tailLength: Float = 0.16f,
    val refraction: Dp = 26.dp,
    val cornerRadius: Dp = Dp.Unspecified,
    override val chromaticAberration: Float = 0.4f,
    override val blur: Dp = 8.dp,
    override val blurCoverage: Float = 0.25f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming(
        duration = 2.4.seconds,
        fadeIn = 200.milliseconds,
        fadeOut = 350.milliseconds,
    ),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        color("uColor", color)
        color("uTail", tailColor)
        float("uLaps", laps)
        float("uStart", start)
        float("uDir", if (clockwise) 1f else -1f)
        dp("uSize", this@EdgeComet.size)
        float("uTailLen", tailLength.coerceAtLeast(0.001f))
        dp("uRefract", refraction)
        corner("uCorner", cornerRadius)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        // Walk the border rectangle to find the head of the comet.
        val w = this.size.width
        val h = this.size.height
        val direction = if (clockwise) 1f else -1f
        var s = (start + direction * frame.progress * laps) % 1f
        if (s < 0f) s += 1f
        val p = s * 2f * (w + h)
        val head = when {
            p < w -> androidx.compose.ui.geometry.Offset(p, 0f)
            p < w + h -> androidx.compose.ui.geometry.Offset(w, p - w)
            p < 2f * w + h -> androidx.compose.ui.geometry.Offset(w - (p - w - h), h)
            else -> androidx.compose.ui.geometry.Offset(0f, h - (p - 2f * w - h))
        }
        fallbackOrb(head, this@EdgeComet.size.toPx() * 3f, tailColor, 0.8f * frame.amount * intensity)
        fallbackOrb(head, this@EdgeComet.size.toPx(), color, frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float4 uColor;
uniform float4 uTail;
uniform float uLaps;
uniform float uStart;
uniform float uDir;
uniform float uSize;
uniform float uTailLen;
uniform float uRefract;
uniform float uCorner;

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float d = max(edgeDist(xy, uCorner), 0.0);
    float2 n = edgeNormal(xy, uCorner);
    float s = perim(xy);
    float border = perimLength();
    // It gathers speed as it sets off and slows as it arrives.
    float travelled = mix(uProgress, ease(uProgress), 0.6) * uLaps;
    float head = fract(uStart + uDir * travelled);
    float behind = fract((head - s) * uDir + 1.0);
    float t = behind / uTailLen;

    // The tail: it thins and cools toward its end, and there is none where the comet has not been yet.
    float tail = exp(-t * 1.5) * (1.0 - smoothstep(2.4, 3.2, t)) * smoothstep(travelled + 0.03, travelled, behind);
    // It starts from under the bead, not from a hard line beside it.
    float gone = behind * border / max(uSize, 1.0);
    tail *= 1.0 - exp(-gone * gone * 1.5);
    float tw = uSize * mix(0.62, 0.14, clamp(t / 2.6, 0.0, 1.0));
    float3 tone = mix(uColor.rgb, uTail.rgb, smoothstep(0.0, 0.7, t));

    // The head is a bead of glass riding the border. q is this pixel seen from the middle of the bead.
    float2 q = float2((fract(s - head + 0.5) - 0.5) * border, d - uSize * 0.55);
    float rb = length(q) / uSize;
    float bead = smoothstep(1.0, 0.88, rb);
    float2 tang = float2(n.y, -n.x);
    float lens = bead * (1.0 - rb * rb);
    float glow = exp(-dot(q, q) / (uSize * uSize * 2.6));

    float2 off = (-(tang * q.x + n * q.y) * lens * 0.55 * uRefract / max(uSize, 1.0)
        + n * (glow * (1.0 - bead) * 0.35 + tail * exp(-d / tw) * 0.25) * uRefract) * A;
    float4 col = disp(xy, off, uChroma);
    // The bead leaves a wake of fogged glass that clears behind it.
    float wake = tail * exp(-d / (uSize * (0.5 + uBlurCover * 2.5)));
    col = soften(col, xy + off, wake * (1.0 - bead) * min(A, 1.0), 0.4);

    float3 rgb = lit(col.rgb, tone, (tail * exp(-d / tw) * 1.3 + tail * exp(-d / (uSize * 1.1)) * 0.2) * A);
    rgb += tone * tail * exp(-d / (tw * 0.22)) * 0.6 * A;
    rgb = lit(rgb, uColor.rgb, glow * (1.0 - 0.6 * bead) * 0.6 * A);

    // Sparks come off the tail, drift in from the border and flicker out.
    float2 gp = float2(s * border, d) / (uSize * 0.5);
    gp.y -= t * 0.9;
    float2 id = floor(gp);
    float rnd = hash21(id + float2(1.9));
    float2 sq = fract(gp) - 0.5 - (hash22(id + float2(3.1)) - 0.5) * 0.6;
    float flick = pow(max(sin(uTime * (5.0 + 7.0 * rnd) + rnd * TAU), 0.0), 4.0);
    float spark = exp(-dot(sq, sq) * 90.0) * step(0.5, hash21(id + float2(7.7))) * flick
        * tail * (1.0 - exp(-t * 4.0)) * exp(-d / (uSize * 1.7));
    rgb += mix(float3(1.0), tone, 0.5) * spark * 1.3 * A;

    // The bead itself: bright at its heart, a lit rim, and one glint.
    float glint = smoothstep(0.3, 0.05, length(q / uSize + float2(0.28, -0.3)));
    rgb += (uColor.rgb * (1.0 - rb * rb) * 0.12 + float3(smoothstep(0.7, 1.0, rb) * 0.28 + glint * 0.75)) * bead * min(A, 1.2);
    return fin(rgb, col.a);
}
"""
    }
}

/**
 * The screen seen from under water: sunlight focused by the surface plays over the content in bright,
 * shifting lines with faintly coloured edges, while the content sways and dims a little.
 * Runs until stopped. Made for ambient, music and success moments.
 *
 * @param color colour of the light.
 * @param scale size of the light pattern.
 * @param speed how fast the pattern drifts.
 * @param refraction how far the content sways.
 * @param brightness strength of the light lines.
 * @param chromaticAberration colour fringing of the swaying content and of the light lines, 0..1.
 * @param blur cloudiness of the water.
 * @param blurCoverage share of the screen under cloudy water; the patches drift with the swells.
 */
@Immutable
data class CausticDrift(
    val color: Color = PrismalColors.Ice,
    val scale: Dp = 96.dp,
    val speed: Float = 1f,
    val refraction: Dp = 7.dp,
    val brightness: Float = 1f,
    override val chromaticAberration: Float = 0.35f,
    override val blur: Dp = 4.dp,
    override val blurCoverage: Float = 0.5f,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(fadeIn = 800.milliseconds, fadeOut = 800.milliseconds),
) : PrismalEffect() {
    override val shader: String get() = Source

    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        copy(blur = blur, blurCoverage = coverage)

    override fun withChromaticAberration(value: Float): PrismalEffect =
        copy(chromaticAberration = value)

    override fun PrismalUniforms.uniforms() {
        color("uColor", color)
        dp("uScale", scale)
        float("uSpeed", speed)
        dp("uRefract", refraction)
        float("uBright", brightness)
    }

    override fun DrawScope.fallback(frame: PrismalFrame) {
        fallbackScrim(color, 0.1f * brightness * frame.amount * intensity)
    }

    private companion object {
        val Source = PrismalShaderLib.Prelude + """
uniform float4 uColor;
uniform float uScale;
uniform float uSpeed;
uniform float uRefract;
uniform float uBright;

// Sunlight focused by a rippled surface onto what lies below: bright curved lines that join, split and
// slide over each other. Built by folding the plane through a few rounds of interfering waves.
float caustic(float2 p, float t) {
    float2 i = p;
    float c = 1.0;
    float inten = 0.005;
    for (int n = 0; n < 5; n++) {
        float tt = t * (1.0 - 3.5 / float(n + 1));
        i = p + float2(cos(tt - i.x) + sin(tt + i.y), sin(tt - i.y) + cos(tt + i.x));
        float2 w = float2(p.x * inten / (sin(i.x + tt) + 0.0001), p.y * inten / (cos(i.y + tt) + 0.0001));
        c += 1.0 / max(length(w), 0.0001);
    }
    c = 1.17 - pow(c / 5.0, 1.4);
    return pow(abs(c), 8.0);
}

float swell(float2 p, float t) {
    return vnoise(p * 0.9 + float2(t * 0.25, -t * 0.2)) + 0.5 * vnoise(p * 2.1 + float2(-t * 0.3, t * 0.22) + float2(7.0));
}

half4 main(float2 xy) {
    float A = uAmount * uIntensity;
    float Am = min(A, 1.0);
    float t = uTime * uSpeed;
    float2 p = xy / max(uScale, 1.0);
    float e = 0.08;
    float h = swell(p, t);
    float2 grad = float2(
        swell(p + float2(e, 0.0), t) - swell(p - float2(e, 0.0), t),
        swell(p + float2(0.0, e), t) - swell(p - float2(0.0, e), t)) / (2.0 * e);
    // The content sways as the surface above it moves.
    float2 off = grad * uRefract * A;
    float4 col = disp(xy, off, uChroma);
    // Thicker water is cloudier: the swells carry patches of blur with them.
    float murk = smoothstep(1.9 - uBlurCover * 1.9, 2.5 - uBlurCover * 1.9, h + 0.6);
    col = soften(col, xy + off, murk * Am, 0.0);

    // Water takes a little light and colour out of everything under it.
    float3 rgb = col.rgb * mix(float3(1.0), mix(float3(0.82), uColor.rgb, 0.25), Am);

    // The light pattern moves with the swells. Red, green and blue focus in slightly different places,
    // which gives real caustics their coloured edges. A second, larger and softer layer sits deeper.
    float2 cp = p * 2.6 + grad * 0.35 - float2(250.0);
    float ts = t * 0.55 + 23.0;
    float split = 0.07 * uChroma;
    float3 fine = float3(
        caustic(cp * (1.0 + split), ts),
        caustic(cp, ts),
        caustic(cp * (1.0 - split), ts));
    float deep = caustic(cp * 0.55 + float2(31.0, 17.0), ts * 0.8 + 5.0);
    // Light is not spread evenly: it gathers where the surface is calm and thins out elsewhere.
    float gather = 0.45 + 0.75 * smoothstep(0.4, 1.2, h);
    float3 light = (fine * 0.75 + float3(deep) * 0.3) * gather * uBright;
    float3 tinted = light * mix(float3(1.0), uColor.rgb, 0.6);
    rgb += tinted * (0.3 + 0.9 * rgb) * 0.55 * A;
    return fin(rgb, col.a);
}
"""
    }
}

/** Writes four palette colours as `uC1`..`uC4`, repeating the list when it has fewer than four. */
internal fun PrismalUniforms.palette(colors: List<Color>) {
    val list = colors.ifEmpty { listOf(Color.White) }
    color("uC1", list[0])
    color("uC2", list[1 % list.size])
    color("uC3", list[2 % list.size])
    color("uC4", list[3 % list.size])
}
