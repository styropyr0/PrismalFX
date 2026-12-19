package com.matrix.prismalfx.agsl

import kotlin.js.Date

actual fun currentWallTime(): WallTime {
    val now = Date()
    return WallTime(now.getHours(), now.getMinutes(), now.getDay(), now.getDate(), now.getMonth())
}
