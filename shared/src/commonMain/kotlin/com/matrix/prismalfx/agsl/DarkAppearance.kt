package com.matrix.prismalfx.agsl

import androidx.compose.runtime.Composable

/**
 * Shows [content] as it looks in the dark theme, whatever the theme of the system is. For controls that
 * sit on a surface that is always dark.
 */
@Composable
expect fun DarkAppearance(content: @Composable () -> Unit)
