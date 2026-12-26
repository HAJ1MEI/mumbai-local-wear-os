package com.example.mumbailocalwo.domain

import android.content.Context
import android.text.format.DateFormat
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/**
 * Railway time. A service day runs from 03:00 to 02:59, so a 00:20 train belongs to the evening
 * before it. Minutes are counted from that day's midnight: 00:20 is 1460, not 20. Everything that
 * orders trains or compares them with the clock uses these "service minutes".
 */
object ServiceTime {
    const val DAY = 24 * 60
    private const val DAY_START = 3 * 60
    val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

    /** Converts minutes from midnight (0..1439) into service minutes. */
    fun normalise(minutes: Int): Int = if (minutes < DAY_START) minutes + DAY else minutes

    /** The first time at or after [serviceMinute] when the clock reads [clockMinutes]. */
    fun after(serviceMinute: Int, clockMinutes: Int): Int =
        serviceMinute + Math.floorMod(clockMinutes - serviceMinute, DAY)

    /** Whether times are written as 18:05 or 6:05. Follows the watch; see [followSystemClock]. */
    @Volatile
    var use24Hour: Boolean = true

    fun followSystemClock(context: Context) {
        use24Hour = DateFormat.is24HourFormat(context)
    }

    /** The time of day, such as "18:05" or "6:05". */
    fun clock(serviceMinute: Int): String {
        val m = Math.floorMod(serviceMinute, DAY)
        return if (use24Hour) String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60)
        else String.format(Locale.ROOT, "%d:%02d", (m / 60 + 11) % 12 + 1, m % 60)
    }

    /** "am" or "pm" on a 12-hour watch, otherwise null. */
    fun amPm(serviceMinute: Int): String? = when {
        use24Hour -> null
        Math.floorMod(serviceMinute, DAY) < DAY / 2 -> "am"
        else -> "pm"
    }

    fun duration(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

/** A moment on the railway clock: which service day it is, and how far into it we are. */
data class ServiceNow(val day: DayOfWeek, val minute: Int) {
    /** What people call the next service day: after midnight it is already "this morning". */
    val nextDayName: String get() = if (minute >= ServiceTime.DAY) "this morning" else "tomorrow"

    companion object {
        fun of(time: ZonedDateTime = ZonedDateTime.now(ServiceTime.ZONE)): ServiceNow {
            val clock = time.hour * 60 + time.minute
            val minute = ServiceTime.normalise(clock)
            val date = if (minute >= ServiceTime.DAY) time.minusDays(1) else time
            return ServiceNow(date.dayOfWeek, minute)
        }
    }
}
