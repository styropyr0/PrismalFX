package com.matrix.prismalfx

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.dp
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * How an effect moves through time.
 *
 * @param duration length of one cycle. One-shot effects play their whole animation in one cycle.
 * @param repeat number of cycles, or [Infinite] to run until the handle is stopped.
 * @param fadeIn time the effect takes to reach full strength after it starts.
 * @param fadeOut time the effect takes to disappear, at the end of a finite run or after `stop()`.
 * @param speed playback rate multiplier; 1 is normal, 0.5 is half speed.
 * @param holdAtEnd when true a finite effect stays on its last frame until it is stopped.
 */
@Immutable
data class PrismalTiming(
    val duration: Duration,
    val repeat: Int = 1,
    val fadeIn: Duration = Duration.ZERO,
    val fadeOut: Duration = 250.milliseconds,
    val speed: Float = 1f,
    val holdAtEnd: Boolean = false,
) {
    val isInfinite: Boolean get() = repeat == Infinite

    companion object {
        const val Infinite: Int = -1

        /** Plays once and removes itself. */
        fun oneShot(duration: Duration, fadeOut: Duration = 250.milliseconds): PrismalTiming =
            PrismalTiming(duration = duration, repeat = 1, fadeOut = fadeOut)

        /** Runs until stopped, fading in and out. [cycle] is the loop length for effects that loop. */
        fun sustained(
            cycle: Duration = 8.seconds,
            fadeIn: Duration = 450.milliseconds,
            fadeOut: Duration = 600.milliseconds,
        ): PrismalTiming = PrismalTiming(cycle, Infinite, fadeIn, fadeOut)

        /** Plays [count] cycles and removes itself. */
        fun repeating(duration: Duration, count: Int): PrismalTiming =
            PrismalTiming(duration = duration, repeat = count)
    }
}

/** A position on the host, either as a fraction of its size or in pixels. */
@Immutable
class FxPoint private constructor(val x: Float, val y: Float, val isFraction: Boolean) {

    internal fun resolve(size: Size): Offset =
        if (isFraction) Offset(x * size.width, y * size.height) else Offset(x, y)

    override fun equals(other: Any?): Boolean =
        other is FxPoint && other.x == x && other.y == y && other.isFraction == isFraction

    override fun hashCode(): Int = (x.hashCode() * 31 + y.hashCode()) * 31 + isFraction.hashCode()

    override fun toString(): String = if (isFraction) "FxPoint.fraction($x, $y)" else "FxPoint.px($x, $y)"

    companion object {
        /** A point at ([x], [y]) where 0 is the left/top edge and 1 is the right/bottom edge. */
        fun fraction(x: Float, y: Float): FxPoint = FxPoint(x, y, true)

        /** A point in pixels, in the coordinates of the host. */
        fun px(x: Float, y: Float): FxPoint = FxPoint(x, y, false)

        /** A point in pixels, such as a pointer position reported inside the host. */
        fun px(offset: Offset): FxPoint = FxPoint(offset.x, offset.y, false)

        val Center = fraction(0.5f, 0.5f)
        val TopCenter = fraction(0.5f, 0f)
        val BottomCenter = fraction(0.5f, 1f)
        val CenterStart = fraction(0f, 0.5f)
        val CenterEnd = fraction(1f, 0.5f)
    }
}

/**
 * How a body of liquid is deformed by its own movement. [PrismalFxHandle.followLiquid] produces it from
 * spring physics; [Rest] is the undisturbed shape.
 *
 * @param squash stretch of the body as a direction-less vector: its length is the amount (0 is round,
 * 0.4 is strongly stretched) and its angle is twice the angle of the stretch axis. A body that wobbles
 * passes through zero and comes out stretched across its former axis, which is what jelly does.
 * @param tail offset in pixels from the body to the part of it that is still catching up. The body grows
 * a tail toward it.
 * @param lobes a three-lobed wobble of the surface: its length is the amount (0.15 is strong) and its
 * angle three times the direction of one lobe.
 * @param quads the same in four lobes, its angle four times the direction of one of them.
 */
@Immutable
data class LiquidMotion(
    val squash: Offset = Offset.Zero,
    val tail: Offset = Offset.Zero,
    val lobes: Offset = Offset.Zero,
    val quads: Offset = Offset.Zero,
) {
    companion object {
        val Rest = LiquidMotion()
    }
}

/** An effect that is a body of liquid at a position, and so can be dragged with [PrismalFxHandle.followLiquid]. */
interface LiquidShape {
    val center: FxPoint
    val motion: LiquidMotion

    /** A copy of this effect at another position, deformed by [motion]. */
    fun moved(center: FxPoint, motion: LiquidMotion): PrismalEffect
}

/** Receives the uniform values of an effect for the current frame. */
interface PrismalUniforms {
    /** Size of the host in pixels. */
    val size: Size

    /** Pixels per dp. */
    val density: Float

    /**
     * Corner radius of the screen in pixels: what the device reports where it does, and a typical
     * 28 dp otherwise.
     */
    val screenCorner: Float get() = 28f * density

    fun float(name: String, value: Float)
    fun float2(name: String, x: Float, y: Float)
    fun float3(name: String, x: Float, y: Float, z: Float)
    fun float4(name: String, x: Float, y: Float, z: Float, w: Float)

    /** Writes [color] as a `float4` of straight (not premultiplied) sRGB red, green, blue, alpha. */
    fun color(name: String, color: Color) = float4(name, color.red, color.green, color.blue, color.alpha)

    /** Writes [value] converted to pixels. */
    fun dp(name: String, value: Dp) = float(name, value.value * density)

    /** Writes a corner radius in pixels: [radius], or the screen's own when it is [Dp.Unspecified]. */
    fun corner(name: String, radius: Dp) =
        float(name, if (radius.isSpecified) radius.value * density else screenCorner)

    /** Writes [point] as a `float2` in pixels. */
    fun point(name: String, point: FxPoint) {
        val o = point.resolve(size)
        float2(name, o.x, o.y)
    }

    fun flag(name: String, value: Boolean) = float(name, if (value) 1f else 0f)

    /** Writes [motion] as the `float4` that the prelude's `liquid()` takes, for a body of [radius] pixels. */
    fun motion(name: String, motion: LiquidMotion, radius: Float) {
        val s = motion.squash
        val sl = s.getDistance()
        val sk = if (sl > 0.5f) 0.5f / sl else 1f
        val t = motion.tail / radius.coerceAtLeast(1f)
        val tl = t.getDistance()
        val tk = if (tl > 0.45f) 0.45f / tl else 1f
        float4(name, s.x * sk, s.y * sk, t.x * tk, t.y * tk)
        val l = motion.lobes
        val lk = l.getDistance().let { if (it > 0.25f) 0.25f / it else 1f }
        val q = motion.quads
        val qk = q.getDistance().let { if (it > 0.18f) 0.18f / it else 1f }
        float4("uLobes", l.x * lk, l.y * lk, q.x * qk, q.y * qk)
    }
}

/** Timeline values of one running effect, handed to the gradient fallback. */
class PrismalFrame internal constructor(
    /** Seconds since the effect started, scaled by speed. */
    val time: Float,
    /** Position inside the current cycle, 0..1. */
    val progress: Float,
    /** Fade envelope, 0..1. */
    val amount: Float,
    /** Length of one cycle in seconds. */
    val duration: Float,
)

/**
 * A full-screen effect. Every effect is an immutable set of parameters; change a running one with
 * [PrismalFxHandle.update].
 *
 * The built-in effects live in `com.matrix.prismalfx.effects`. Use [ShaderEffect] to run your own AGSL.
 */
@Immutable
abstract class PrismalEffect {
    /** Overall strength. 0 is invisible, 1 is the designed look, above 1 exaggerates. */
    abstract val intensity: Float

    abstract val timing: PrismalTiming

    /**
     * Radius of the effect's blur; zero turns it off. Every effect blurs in its own way: a rim frosts
     * the glass it is made of, a ripple blurs its wake, a shockwave smears along its blast, and so on.
     */
    open val blur: Dp get() = 0.dp

    /**
     * How far the blur reaches, 0..1. The blur stays inside the effect's own shape and starts at its edge:
     * 0 keeps it on the rim, 1 carries it to the centre of the shape (the middle of a lens, the deepest
     * part of a rim, the touch point of a ripple).
     */
    open val blurCoverage: Float get() = 0.5f

    /**
     * Chromatic aberration: how far red and blue are pulled apart wherever the effect bends the content.
     * 0 gives clean refraction, values around 0.3 a glassy fringe, 1 a strong prism look.
     */
    open val chromaticAberration: Float get() = 0f

    /** A copy of this effect with another chromatic aberration. */
    open fun withChromaticAberration(value: Float): PrismalEffect = this

    /** A copy of this effect with another blur radius and coverage. */
    open fun withBlur(blur: Dp, coverage: Float = blurCoverage): PrismalEffect = this

    /** Complete AGSL source, including [PrismalShaderLib.Prelude]. */
    internal abstract val shader: String

    internal abstract fun PrismalUniforms.uniforms()

    /** Drawn over the content where runtime shaders are unavailable (Android 12 and below). */
    internal open fun DrawScope.fallback(frame: PrismalFrame) {}
}

/**
 * Runs custom AGSL as a full-screen effect.
 *
 * [agsl] is appended to [PrismalShaderLib.Prelude], so it can use `content`, `uRes`, `uDensity`, `uTime`,
 * `uProgress`, `uDuration`, `uAmount`, `uIntensity`, `uBlur`, `uBlurCover`, `uChroma` and the prelude helpers (such as
 * `soften` and `smear` for blur), and must define `half4 main(float2 xy)`. Declare any extra uniforms in
 * [agsl] and set them in [uniforms].
 */
@Immutable
class ShaderEffect(
    private val agsl: String,
    override val intensity: Float = 1f,
    override val timing: PrismalTiming = PrismalTiming.sustained(),
    override val blur: Dp = 0.dp,
    override val blurCoverage: Float = 0.5f,
    override val chromaticAberration: Float = 0f,
    private val uniforms: PrismalUniforms.() -> Unit = {},
) : PrismalEffect() {
    override val shader: String = PrismalShaderLib.Prelude + agsl
    override fun PrismalUniforms.uniforms() = this@ShaderEffect.uniforms.invoke(this)
    override fun withBlur(blur: Dp, coverage: Float): PrismalEffect =
        ShaderEffect(agsl, intensity, timing, blur, coverage, chromaticAberration, uniforms)
    override fun withChromaticAberration(value: Float): PrismalEffect =
        ShaderEffect(agsl, intensity, timing, blur, blurCoverage, value, uniforms)
}
