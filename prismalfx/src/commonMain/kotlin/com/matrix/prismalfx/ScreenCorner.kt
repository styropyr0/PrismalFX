package com.matrix.prismalfx

import androidx.compose.runtime.Composable

/**
 * Corner radius of the physical screen in pixels, or NaN where the platform does not tell. It is the
 * radius of the whole display, so it only suits a host that fills the screen.
 */
@Composable
internal expect fun rememberScreenCornerRadius(): Float
