package com.matrix.prismalfx

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.matrix.prismalfx.effects.TouchRipple
import kotlinx.coroutines.flow.collectLatest

/**
 * Wraps [content] so the effects played on [state] refract and light it. Put it at the root of a screen
 * for full-screen effects.
 *
 * @param forceFallback draws the gradient stand-ins even where shaders are available, to preview what
 * Android 12 and below will show.
 */
@Composable
fun PrismalFxHost(
    state: PrismalFxState,
    modifier: Modifier = Modifier,
    forceFallback: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.prismalFx(state, forceFallback), content = content)
}

/** Applies the effects played on [state] to this element. [PrismalFxHost] is a `Box` with this modifier. */
fun Modifier.prismalFx(state: PrismalFxState, forceFallback: Boolean = false): Modifier = composed {
    // Effects that follow the border of the screen round its corners as the device does.
    val screenCorner = rememberScreenCornerRadius()
    SideEffect { state.screenCorner = screenCorner }
    LaunchedEffect(state) {
        // The frame loop only runs while something is on screen.
        snapshotFlow { state.isRunning }.collectLatest { running ->
            if (running) {
                while (true) withFrameNanos { state.advance(it) }
            }
        }
    }
    if (runtimeShadersSupported() && !forceFallback) {
        graphicsLayer {
            renderEffect = state.renderEffect(size, density)
        }
    } else {
        drawWithContent {
            drawContent()
            state.drawFallback(this)
        }
    }
}

/**
 * Keeps [effect] running on [state] while [active] is true and this call stays in the composition.
 * Passing a new [effect] value updates the running effect in place.
 */
@Composable
fun PrismalFxEffect(state: PrismalFxState, effect: PrismalEffect, active: Boolean = true) {
    val handle = remember { mutableStateOf<PrismalFxHandle?>(null) }
    val latest = rememberUpdatedState(effect)
    DisposableEffect(state, active) {
        if (active) handle.value = state.play(latest.value)
        onDispose {
            handle.value?.stop()
            handle.value = null
        }
    }
    SideEffect {
        val current = handle.value
        if (current != null && current.isActive && current.effect != effect) current.update(effect)
    }
}

/**
 * Plays an effect wherever a pointer goes down, without consuming the touch. Apply it to the same
 * element as [prismalFx] (or to the [PrismalFxHost]) so positions line up.
 */
fun Modifier.prismalTouchFx(
    state: PrismalFxState,
    enabled: Boolean = true,
    effect: (Offset) -> PrismalEffect = { TouchRipple(origin = FxPoint.px(it)) },
): Modifier = if (!enabled) this else pointerInput(state, effect) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        state.play(effect(down.position))
    }
}
