package com.matrix.prismalfx.agsl

private fun jsHours(): Int = js("new Date().getHours()")
private fun jsMinutes(): Int = js("new Date().getMinutes()")
private fun jsWeekday(): Int = js("new Date().getDay()")
private fun jsDay(): Int = js("new Date().getDate()")
private fun jsMonth(): Int = js("new Date().getMonth()")

actual fun currentWallTime(): WallTime = WallTime(jsHours(), jsMinutes(), jsWeekday(), jsDay(), jsMonth())
