package com.matrix.prismalfx

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.matrix.prismalfx.effects.ClearSpot
import com.matrix.prismalfx.effects.Condensation
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * A body of liquid that is pulled toward a target by a spring. It lags behind a fast finger, overshoots
 * when the finger stops, stretches along its movement and wobbles back to round, and part of it trails
 * behind. [PrismalFxHandle.followLiquid] runs one of these for an effect; use it directly to drive
 * anything else with the same motion.
 *
 * @param position where the body starts, in pixels.
 * @param stiffness how hard the body is pulled toward its target; higher follows the finger more tightly.
 * @param bounce how springy the body is, 0..1: 0 settles without overshoot, 1 keeps wobbling for a while.
 */
class LiquidBody(position: Offset, private val stiffness: Float = 18f, bounce: Float = 0.5f) {

    var position: Offset = position
        private set

    /** Pixels per second. */
    var velocity: Offset = Offset.Zero
        private set

    private var squash = Offset.Zero
    private var squashVelocity = Offset.Zero
    private var lobes = Offset.Zero
    private var lobesVelocity = Offset.Zero
    private var quads = Offset.Zero
    private var quadsVelocity = Offset.Zero
    private var follower = position
    private var followerVelocity = Offset.Zero
    private val damping = (1f - bounce).coerceIn(0.15f, 1f)

    /** The deformation of the body right now. */
    val motion: LiquidMotion get() = LiquidMotion(squash, follower - position, lobes, quads)

    /** True once the body has stopped moving and is round again. */
    val isSettled: Boolean
        get() = velocity.getDistance() < 2f && squash.getDistance() < 0.004f &&
            squashVelocity.getDistance() < 0.02f && (follower - position).getDistance() < 0.5f &&
            lobes.getDistance() < 0.003f && quads.getDistance() < 0.003f

    /** Moves the body to [position] at once, at rest. */
    fun jumpTo(position: Offset) {
        this.position = position
        follower = position
        velocity = Offset.Zero
        followerVelocity = Offset.Zero
        squash = Offset.Zero
        squashVelocity = Offset.Zero
        lobes = Offset.Zero
        lobesVelocity = Offset.Zero
        quads = Offset.Zero
        quadsVelocity = Offset.Zero
    }

    /**
     * Advances the body by [seconds] toward [target]. [density] is pixels per dp; it makes the stretch
     * depend on the physical speed of the finger rather than on the resolution of the screen.
     */
    fun step(target: Offset, seconds: Float, density: Float = 1f) {
        var left = seconds.coerceIn(0f, 0.1f)
        while (left > 0f) {
            val h = min(left, 1f / 240f)
            left -= h

            // The body: a spring toward the target, a little under-damped so it overshoots.
            val w = stiffness
            val pull = (target - position) * (w * w) - velocity * (2f * damping * w)
            velocity += pull * h
            position += velocity * h

            // The surface: a jolt sets it ringing in three and four lobes, each at its own pitch, so the
            // outline depends on how the body was thrown about and not only on how fast it is going.
            val jolt = min(pull.getDistance() / (52000f * density.coerceAtLeast(0.1f)), 1f)
            val toward = atan2(pull.y, pull.x)
            val lobesGoal = Offset(cos(3f * toward), sin(3f * toward)) * (jolt * 0.17f)
            val quadsGoal = Offset(cos(4f * toward), sin(4f * toward)) * (jolt * 0.1f)
            val wl = 30f
            lobesVelocity += ((lobesGoal - lobes) * (wl * wl) - lobesVelocity * (2f * damping * 0.4f * wl)) * h
            lobes += lobesVelocity * h
            val wq = 41f
            quadsVelocity += ((quadsGoal - quads) * (wq * wq) - quadsVelocity * (2f * damping * 0.36f * wq)) * h
            quads += quadsVelocity * h

            // The shape: it stretches along the movement, and is loose enough to ring when that changes.
            val speed = velocity.getDistance()
            val amount = min(speed / (1700f * density.coerceAtLeast(0.1f)), 1f) * 0.42f
            val axis = if (speed > 1f) 2f * atan2(velocity.y, velocity.x) else 0f
            val goal = Offset(cos(axis), sin(axis)) * amount
            val ws = 26f
            squashVelocity += ((goal - squash) * (ws * ws) - squashVelocity * (2f * damping * 0.5f * ws)) * h
            squash += squashVelocity * h

            // The slow part of the body, which the rest drags along behind it.
            val wf = stiffness * 0.5f
            followerVelocity += ((position - follower) * (wf * wf) - followerVelocity * (2f * 0.85f * wf)) * h
            follower += followerVelocity * h
        }
    }
}

/**
 * Makes this effect follow a finger like liquid. Every frame it reads [target] (the position of the
 * finger in pixels, or null while nothing is touching) and moves the effect toward it with spring
 * physics: the body lags, overshoots, stretches along its path and wobbles to rest.
 *
 * It works for effects that are a [LiquidShape] ([com.matrix.prismalfx.effects.LiquidLens] and
 * [com.matrix.prismalfx.effects.BlobMerge]). It suspends until the effect is removed, so call it from a
 * coroutine that lives as long as the effect:
 *
 * ```
 * LaunchedEffect(handle) { handle.followLiquid { fingerPosition } }
 * ```
 *
 * @param stiffness how tightly the body follows; see [LiquidBody].
 * @param bounce how springy it is, 0..1.
 */
suspend fun PrismalFxHandle.followLiquid(stiffness: Float = 18f, bounce: Float = 0.5f, target: () -> Offset?) {
    val host = (this as? FxInstance)?.owner ?: return
    var body: LiquidBody? = null
    var goal: Offset? = null
    var last = -1L
    while (this.isActive) {
        withFrameNanos { now ->
            val seconds = if (last < 0L) 0f else (now - last) / 1e9f
            last = now
            val shape = effect as? LiquidShape ?: return@withFrameNanos
            val size = host.hostSize
            if (size.width <= 0f || size.height <= 0f) return@withFrameNanos
            val current = body ?: LiquidBody(shape.center.resolve(size), stiffness, bounce).also { body = it }
            target()?.let { goal = it }
            val to = goal ?: return@withFrameNanos
            if (current.isSettled && (to - current.position).getDistance() < 0.5f) return@withFrameNanos
            current.step(to, seconds, host.hostDensity)
            update(shape.moved(FxPoint.px(current.position), current.motion))
        }
    }
}

/**
 * The wiped path of a finger on fogged glass, for [Condensation]. Each stretch of the path stays clear
 * for a while, sheds the water that was pushed off it, and then fogs over again.
 * [PrismalFxHandle.followWipe] runs one of these for an effect.
 *
 * @param radius half the width of the wiped path.
 * @param clearFor how long a wiped stretch stays clear before the fog starts to return.
 * @param refogIn how long the fog takes to close it again.
 */
class WipeTrail(
    private val radius: Dp = 56.dp,
    private val clearFor: Duration = 3.seconds,
    private val refogIn: Duration = 5.seconds,
) {
    private class Stroke(var from: Offset, var to: Offset, var age: Float)

    private val strokes = ArrayList<Stroke>()
    private var touching = false

    /** The finger is at [position] (pixels). [density] is pixels per dp. */
    fun wipe(position: Offset, density: Float) {
        val r = radius.value * density
        val open = strokes.lastOrNull()?.takeIf { touching }
        touching = true
        if (open == null) {
            add(Stroke(position, position, 0f))
            return
        }
        val along = open.to - open.from
        val length = along.getDistance()
        if (length < r * 0.5f) {
            // Too short to have a direction yet: it simply grows to wherever the finger is.
            open.to = position
        } else {
            // Stays one stroke for as long as the finger keeps going straight, and starts another at a bend.
            val step = position - open.to
            val side = abs(along.x * step.y - along.y * step.x) / length
            val forward = (along.x * step.x + along.y * step.y) / length
            if (side < r * 0.18f && forward > -r * 0.2f && length < r * 9f) {
                if (forward > 0f) open.to = position
            } else {
                add(Stroke(open.to, position, 0f))
            }
        }
    }

    /** The finger left the glass. */
    fun lift() {
        touching = false
    }

    /** Lets [seconds] pass: wiped stretches age, and the oldest fog over and are forgotten. */
    fun step(seconds: Float) {
        val limit = (clearFor + refogIn).inWholeMilliseconds / 1000f
        val open = strokes.lastOrNull()?.takeIf { touching }
        val each = strokes.iterator()
        while (each.hasNext()) {
            val stroke = each.next()
            // The stretch under the finger is being wiped right now, so its water has not started to run.
            if (stroke !== open) stroke.age += seconds.coerceIn(0f, 0.1f)
            if (stroke.age >= limit) each.remove()
        }
    }

    /** The wiped stretches as [ClearSpot]s, for [Condensation.clearSpots]. */
    fun spots(): List<ClearSpot> {
        val hold = clearFor.inWholeMilliseconds / 1000f
        val fade = (refogIn.inWholeMilliseconds / 1000f).coerceAtLeast(0.001f)
        return strokes.map { stroke ->
            val strength = (1f - (stroke.age - hold) / fade).coerceIn(0f, 1f)
            ClearSpot(FxPoint.px(stroke.from), radius, FxPoint.px(stroke.to), strength, stroke.age)
        }
    }

    private fun add(stroke: Stroke) {
        // The shader draws a fixed number of strokes; the oldest gives way.
        while (strokes.size >= Condensation.MaxClearSpots) strokes.removeAt(0)
        strokes.add(stroke)
    }
}

/**
 * Lets a finger wipe the fog of a [Condensation] effect. Every frame it reads [target] (the position of
 * the finger in pixels, or null while nothing is touching), clears the glass along the path, lets the
 * water that was pushed aside run down, and lets the fog return. It suspends until the effect is removed:
 *
 * ```
 * LaunchedEffect(handle) { handle.followWipe { fingerPosition } }
 * ```
 */
suspend fun PrismalFxHandle.followWipe(trail: WipeTrail = WipeTrail(), target: () -> Offset?) {
    val host = (this as? FxInstance)?.owner ?: return
    var last = -1L
    while (this.isActive) {
        withFrameNanos { now ->
            val seconds = if (last < 0L) 0f else (now - last) / 1e9f
            last = now
            val fog = effect as? Condensation ?: return@withFrameNanos
            val at = target()
            if (at != null) trail.wipe(at, host.hostDensity) else trail.lift()
            trail.step(seconds)
            val spots = trail.spots()
            if (spots != fog.clearSpots) update(fog.copy(clearSpots = spots))
        }
    }
}
