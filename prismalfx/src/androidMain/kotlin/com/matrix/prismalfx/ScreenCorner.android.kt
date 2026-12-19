package com.matrix.prismalfx

import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView

@Composable
internal actual fun rememberScreenCornerRadius(): Float {
    val view = LocalView.current
    var radius by remember(view) { mutableFloatStateOf(screenCornerRadius(view)) }
    DisposableEffect(view) {
        // The insets are not there before the view is attached, and they change when the display does.
        val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> radius = screenCornerRadius(view) }
        val root = view.rootView
        root.addOnLayoutChangeListener(listener)
        radius = screenCornerRadius(view)
        onDispose { root.removeOnLayoutChangeListener(listener) }
    }
    return radius
}

private fun screenCornerRadius(view: View): Float {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return Float.NaN
    val insets = view.rootWindowInsets ?: return Float.NaN
    var largest = -1
    for (position in intArrayOf(
        RoundedCorner.POSITION_TOP_LEFT,
        RoundedCorner.POSITION_TOP_RIGHT,
        RoundedCorner.POSITION_BOTTOM_RIGHT,
        RoundedCorner.POSITION_BOTTOM_LEFT,
    )) {
        insets.getRoundedCorner(position)?.let { largest = maxOf(largest, it.radius) }
    }
    return if (largest < 0) Float.NaN else largest.toFloat()
}
