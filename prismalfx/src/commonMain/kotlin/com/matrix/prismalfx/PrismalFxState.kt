package com.matrix.prismalfx

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.time.Duration
import kotlinx.coroutines.flow.first

/** Controls one running effect. Returned by [PrismalFxState.play]. */
@Stable
interface PrismalFxHandle {
    /** Current parameters of the effect. */
    val effect: PrismalEffect

    /** False once the effect has been removed from the screen. */
    val isActive: Boolean

    val isPaused: Boolean

    /** True once a finite effect has reached the end of its timeline (it may still be held on screen). */
    val hasEnded: Boolean

    /** Position inside the current cycle, 0..1. */
    val progress: Float

    /** Seconds on the effect's timeline. */
    val time: Float

    /** Live playback rate, multiplied with [PrismalTiming.speed]. */
    var speed: Float

    /** Replaces the parameters while the effect keeps running, for example to follow a finger. */
    fun update(effect: PrismalEffect)

    /** Freezes the effect on its current frame. */
    fun pause()

    fun resume()

    /** Jumps to [progress] (0..1) of the current cycle. Combine with [pause] to drive an effect by hand. */
    fun seek(progress: Float)

    /** Jumps to an absolute position on the effect's timeline. */
    fun seekTo(time: Duration)

    /** Fades the effect out over [PrismalTiming.fadeOut], then removes it. */
    fun stop()

    /** Removes the effect immediately. */
    fun cancel()

    /** Suspends until the effect reaches the end of its timeline or is removed. */
    suspend fun awaitEnd()
}

/** Changes a running effect by copying its parameters: `handle.update<LiquidLens> { it.copy(center = p) }`. */
inline fun <reified T : PrismalEffect> PrismalFxHandle.update(transform: (T) -> T) {
    val current = effect as? T ?: return
    update(transform(current))
}

/**
 * Holds the effects running on a [PrismalFxHost].
 *
 * @param maxConcurrent the most effects drawn at once. Each effect is one full-screen shader pass, so
 * when the limit is passed the oldest effect is removed.
 */
@Stable
class PrismalFxState(private val maxConcurrent: Int = 6) {

    private val instances = mutableStateListOf<FxInstance>()
    private val pool = HashMap<String, ArrayList<PlatformShader>>()
    private val writer = UniformWriter()

    /** Size and density of the host as of its last frame; zero before the first one. Plain fields, not state. */
    internal var hostSize: Size = Size.Zero
        private set
    internal var hostDensity: Float = 1f
        private set

    /** Corner radius of the screen in pixels as the device reports it, or NaN where it does not. */
    internal var screenCorner by mutableFloatStateOf(Float.NaN)

    /** Handles of every effect that is on screen, oldest first. */
    val activeEffects: List<PrismalFxHandle> get() = instances

    /** True while at least one effect is on screen. */
    val isRunning: Boolean get() = instances.isNotEmpty()

    /**
     * Starts [effect] on top of any effects that are already running.
     *
     * @param paused starts frozen on the first frame; drive it with [PrismalFxHandle.seek].
     */
    fun play(effect: PrismalEffect, paused: Boolean = false): PrismalFxHandle {
        while (instances.size >= maxConcurrent.coerceAtLeast(1)) {
            remove(instances.first())
        }
        val instance = FxInstance(effect, this)
        if (paused) instance.pause()
        instances.add(instance)
        return instance
    }

    /** Stops every effect, fading them out unless [immediate] is true. */
    fun stopAll(immediate: Boolean = false) {
        for (instance in instances.toList()) {
            if (immediate) instance.cancel() else instance.stop()
        }
    }

    internal fun remove(instance: FxInstance) {
        if (instances.remove(instance)) {
            instance.markRemoved()?.let { (source, shader) ->
                pool.getOrPut(source) { ArrayList() }.add(shader)
            }
        }
    }

    internal fun advance(frameNanos: Long) {
        for (instance in instances.toList()) {
            if (!instance.advance(frameNanos)) remove(instance)
        }
    }

    private fun obtainShader(source: String): PlatformShader {
        val cached = pool[source]
        return if (!cached.isNullOrEmpty()) cached.removeAt(cached.lastIndex) else createPlatformShader(source)
    }

    /** Builds the render effect for this frame. Reads snapshot state, so the layer redraws as effects move. */
    internal fun renderEffect(size: Size, density: Float): RenderEffect? {
        hostSize = size
        hostDensity = density
        if (instances.isEmpty() || size.width <= 0f || size.height <= 0f) return null
        val shaders = ArrayList<PlatformShader>(instances.size)
        for (instance in instances) {
            val shader = instance.shaderOrNull(::obtainShader) ?: continue
            val effect = instance.effect
            writer.target = shader
            writer.size = size
            writer.density = density
            writer.screenCorner = if (screenCorner.isNaN()) 28f * density else screenCorner
            shader.set("uRes", size.width, size.height)
            shader.set("uDensity", density)
            shader.set("uTime", instance.time)
            shader.set("uProgress", instance.progress)
            shader.set("uDuration", instance.durationSec)
            shader.set("uAmount", instance.amount)
            shader.set("uIntensity", effect.intensity)
            shader.set("uBlur", effect.blur.value.coerceAtLeast(0f) * density)
            shader.set("uBlurCover", effect.blurCoverage.coerceIn(0f, 1f))
            shader.set("uChroma", effect.chromaticAberration.coerceAtLeast(0f))
            shader.set("uLobes", 0f, 0f, 0f, 0f)
            with(effect) { writer.uniforms() }
            shaders.add(shader)
        }
        writer.target = null
        return if (shaders.isEmpty()) null else chainShaders(shaders)
    }

    /** Draws the gradient stand-ins used where runtime shaders are unavailable. */
    internal fun drawFallback(scope: DrawScope) {
        hostSize = scope.size
        hostDensity = scope.density
        for (instance in instances) {
            val frame = PrismalFrame(instance.time, instance.progress, instance.amount, instance.durationSec)
            with(instance.effect) { scope.fallback(frame) }
        }
    }
}

/** Creates and remembers a [PrismalFxState]. */
@Composable
fun rememberPrismalFxState(maxConcurrent: Int = 6): PrismalFxState =
    remember(maxConcurrent) { PrismalFxState(maxConcurrent) }

private class UniformWriter : PrismalUniforms {
    var target: PlatformShader? = null
    override var size: Size = Size.Zero
    override var density: Float = 1f
    override var screenCorner: Float = 0f

    override fun float(name: String, value: Float) {
        target?.set(name, value)
    }

    override fun float2(name: String, x: Float, y: Float) {
        target?.set(name, x, y)
    }

    override fun float3(name: String, x: Float, y: Float, z: Float) {
        target?.set(name, x, y, z)
    }

    override fun float4(name: String, x: Float, y: Float, z: Float, w: Float) {
        target?.set(name, x, y, z, w)
    }
}

internal class FxInstance(effect: PrismalEffect, internal val owner: PrismalFxState) : PrismalFxHandle {

    override var effect: PrismalEffect by mutableStateOf(effect)
        private set
    override var isActive: Boolean by mutableStateOf(true)
        private set
    override var isPaused: Boolean by mutableStateOf(false)
        private set
    override var speed: Float by mutableFloatStateOf(1f)

    private var clock by mutableFloatStateOf(0f)
    private var stopClock by mutableFloatStateOf(-1f)
    private var lastNanos = -1L

    private var shader: PlatformShader? = null
    private var shaderSource: String? = null
    private var shaderFailed = false

    private val timing: PrismalTiming get() = effect.timing

    val durationSec: Float get() = timing.duration.seconds().coerceAtLeast(0.001f)

    private val totalSec: Float
        get() = if (timing.isInfinite) Float.POSITIVE_INFINITY else durationSec * timing.repeat.coerceAtLeast(1)

    override val time: Float get() = clock

    override val hasEnded: Boolean get() = clock >= totalSec

    override val progress: Float
        get() {
            val c = clock
            if (c >= totalSec) return 1f
            val cycles = c / durationSec
            return cycles - kotlin.math.floor(cycles)
        }

    val amount: Float
        get() {
            val t = timing
            val c = clock
            val fadeIn = t.fadeIn.seconds()
            val fadeOut = t.fadeOut.seconds()
            var a = if (fadeIn <= 0f) 1f else smooth(c / fadeIn)
            if (!t.isInfinite && !t.holdAtEnd && fadeOut > 0f) a *= smooth((totalSec - c) / fadeOut)
            val s = stopClock
            if (s >= 0f) a *= if (fadeOut <= 0f) 0f else smooth(1f - s / fadeOut)
            return a
        }

    /** Moves the timeline to [frameNanos]. Returns false when the effect is finished. */
    fun advance(frameNanos: Long): Boolean {
        val dt = if (lastNanos < 0L) 0f else ((frameNanos - lastNanos) / 1e9f).coerceIn(0f, 0.1f)
        lastNanos = frameNanos
        if (stopClock >= 0f) {
            stopClock += dt
            if (stopClock >= timing.fadeOut.seconds()) return false
        }
        if (!isPaused) {
            val next = (clock + dt * speed * timing.speed).coerceAtLeast(0f)
            if (next >= totalSec) {
                clock = totalSec
                if (!timing.holdAtEnd) return false
            } else {
                clock = next
            }
        }
        return true
    }

    fun shaderOrNull(obtain: (String) -> PlatformShader): PlatformShader? {
        val source = effect.shader
        if (source != shaderSource) {
            shader = null
            shaderSource = source
            shaderFailed = false
        }
        if (shader == null && !shaderFailed) {
            try {
                shader = obtain(source)
            } catch (e: Exception) {
                shaderFailed = true
                println("PrismalFX: shader for ${effect::class.simpleName} failed to compile: ${e.message}")
            }
        }
        return shader
    }

    /** Marks the effect as gone and hands back its shader for reuse. */
    fun markRemoved(): Pair<String, PlatformShader>? {
        isActive = false
        val source = shaderSource
        val current = shader
        shader = null
        return if (source != null && current != null) source to current else null
    }

    override fun update(effect: PrismalEffect) {
        if (isActive) this.effect = effect
    }

    override fun pause() {
        isPaused = true
    }

    override fun resume() {
        isPaused = false
    }

    override fun seek(progress: Float) {
        val p = progress.coerceIn(0f, 1f)
        val cycle = if (clock >= totalSec) timing.repeat.coerceAtLeast(1) - 1
        else kotlin.math.floor(clock / durationSec).toInt()
        clock = ((cycle + p) * durationSec).coerceAtMost(totalSec)
    }

    override fun seekTo(time: Duration) {
        clock = time.seconds().coerceIn(0f, totalSec)
    }

    override fun stop() {
        if (!isActive) return
        if (timing.fadeOut.seconds() <= 0f) cancel() else if (stopClock < 0f) stopClock = 0f
    }

    override fun cancel() {
        owner.remove(this)
    }

    override suspend fun awaitEnd() {
        snapshotFlow { !isActive || hasEnded }.first { it }
    }

    private fun smooth(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }
}

private fun Duration.seconds(): Float = (inWholeMicroseconds / 1_000_000.0).toFloat()
