package com.matrix.prismalfx.agsl

import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitWeekday
import platform.Foundation.NSDate

actual fun currentWallTime(): WallTime {
    val units = NSCalendarUnitHour or NSCalendarUnitMinute or NSCalendarUnitWeekday or NSCalendarUnitDay or
        NSCalendarUnitMonth
    val parts = NSCalendar.currentCalendar.components(units, fromDate = NSDate())
    return WallTime(
        hour = parts.hour.toInt(),
        minute = parts.minute.toInt(),
        weekday = parts.weekday.toInt() - 1,
        day = parts.day.toInt(),
        month = parts.month.toInt() - 1,
    )
}
