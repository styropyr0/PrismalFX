package com.matrix.prismalfx.agsl

import java.util.Calendar

actual fun currentWallTime(): WallTime {
    val now = Calendar.getInstance()
    return WallTime(
        hour = now.get(Calendar.HOUR_OF_DAY),
        minute = now.get(Calendar.MINUTE),
        weekday = now.get(Calendar.DAY_OF_WEEK) - 1,
        day = now.get(Calendar.DAY_OF_MONTH),
        month = now.get(Calendar.MONTH),
    )
}
