package com.matrix.prismalfx

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Default colours shared by the effects. */
object PrismalColors {
    val Cyan = Color(0xFF4FD8FF)
    val Violet = Color(0xFF9B6BFF)
    val Pink = Color(0xFFFF6FD8)
    val Amber = Color(0xFFFFC46B)
    val Mint = Color(0xFF6BFFC9)
    val Ice = Color(0xFFDFF4FF)
}

// Light-only stand-ins for platforms without runtime shaders. They carry colour and timing, not refraction.

internal fun DrawScope.fallbackEdgeGlow(colors: List<Color>, widthPx: Float, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0f || widthPx <= 0f || colors.isEmpty()) return
    val w = widthPx.coerceAtMost(max(size.width, size.height) / 2f)
    fun c(i: Int) = colors[i % colors.size].copy(alpha = a)
    drawRect(Brush.verticalGradient(listOf(c(0), Color.Transparent), 0f, w), size = Size(size.width, w))
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, c(2)), size.height - w, size.height),
        topLeft = Offset(0f, size.height - w),
        size = Size(size.width, w),
    )
    drawRect(Brush.horizontalGradient(listOf(c(3), Color.Transparent), 0f, w), size = Size(w, size.height))
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, c(1)), size.width - w, size.width),
        topLeft = Offset(size.width - w, 0f),
        size = Size(w, size.height),
    )
}

internal fun DrawScope.fallbackRing(center: Offset, radius: Float, thickness: Float, color: Color, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0f || radius <= 0f) return
    drawCircle(color.copy(alpha = a), radius, center, style = Stroke(thickness.coerceAtLeast(1f)))
}

internal fun DrawScope.fallbackOrb(center: Offset, radius: Float, color: Color, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0f || radius <= 0f) return
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = a), Color.Transparent), center, radius),
        radius,
        center,
    )
}

internal fun DrawScope.fallbackScrim(color: Color, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    if (a > 0f) drawRect(color.copy(alpha = a))
}

/** A soft band of light crossing the screen along [angleRad]; [position] runs 0..1 across the screen. */
internal fun DrawScope.fallbackBand(angleRad: Float, position: Float, widthPx: Float, color: Color, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0f || widthPx <= 0f) return
    val dx = cos(angleRad)
    val dy = sin(angleRad)
    val span = abs(dx) * size.width + abs(dy) * size.height
    val min = (if (dx < 0f) dx * size.width else 0f) + (if (dy < 0f) dy * size.height else 0f)
    val p = min - widthPx + (span + 2f * widthPx) * position
    val start = Offset(dx * (p - widthPx), dy * (p - widthPx))
    val end = Offset(dx * (p + widthPx), dy * (p + widthPx))
    drawRect(
        Brush.linearGradient(
            listOf(Color.Transparent, color.copy(alpha = a), Color.Transparent),
            start,
            end,
        ),
    )
}

/** A tinted liquid body filling the bottom [level] (0..1) of the screen. */
internal fun DrawScope.fallbackFill(level: Float, top: Color, bottom: Color, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    val l = level.coerceIn(0f, 1f)
    if (a <= 0f || l <= 0f) return
    val y = size.height * (1f - l)
    drawRect(
        Brush.verticalGradient(listOf(top.copy(alpha = a), bottom.copy(alpha = a)), y, size.height),
        topLeft = Offset(0f, y),
        size = Size(size.width, size.height - y),
    )
    drawLine(Color.White.copy(alpha = a), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
}

internal fun DrawScope.farthestCorner(from: Offset): Float {
    val dx = max(from.x, size.width - from.x)
    val dy = max(from.y, size.height - from.y)
    return kotlin.math.sqrt(dx * dx + dy * dy)
}
