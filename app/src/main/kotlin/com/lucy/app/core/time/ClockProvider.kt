package com.lucy.app.core.time

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Explicit clock and timezone abstraction so domain logic never reads system time implicitly.
 * Uses API 24-safe java.util calendar/timezone APIs (no java.time requirement).
 */
interface ClockProvider {
    fun nowEpochMs(): Long
    fun todayIsoLocalDate(): String
    fun timezoneId(): String
    fun currentHourOfDay(): Int = 12
    fun currentMinuteOfHour(): Int = 0
}

class SystemClockProvider : ClockProvider {
    override fun nowEpochMs(): Long = System.currentTimeMillis()

    override fun todayIsoLocalDate(): String {
        val tz = TimeZone.getDefault()
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = tz
            isLenient = false
        }
        return formatter.format(Calendar.getInstance(tz).time)
    }

    override fun timezoneId(): String = TimeZone.getDefault().id

    override fun currentHourOfDay(): Int =
        Calendar.getInstance(TimeZone.getDefault()).get(Calendar.HOUR_OF_DAY)

    override fun currentMinuteOfHour(): Int =
        Calendar.getInstance(TimeZone.getDefault()).get(Calendar.MINUTE)
}
