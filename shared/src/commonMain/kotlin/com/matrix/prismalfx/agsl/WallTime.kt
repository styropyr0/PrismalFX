package com.matrix.prismalfx.agsl

/**
 * The local time of day and date, as a wall clock shows it.
 *
 * @param weekday 0 is Sunday, 6 is Saturday. @param month 0 is January, 11 is December.
 */
data class WallTime(val hour: Int, val minute: Int, val weekday: Int, val day: Int, val month: Int)

/** The current local time on this device. */
expect fun currentWallTime(): WallTime
