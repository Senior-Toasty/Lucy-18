package com.lucy.app.core.time

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

/**
 * Pure API-24-compatible helpers for strict YYYY-MM-DD calendar date validation and local-date labels.
 */
object IsoDateValidator {
    private val UTC_TIME_ZONE: TimeZone = TimeZone.getTimeZone("UTC")
    private val TIME_ZONE_CACHE = ConcurrentHashMap<String, TimeZone>()

    private val threadLocalUtcCalendar = object : ThreadLocal<Calendar>() {
        override fun initialValue(): Calendar = Calendar.getInstance(UTC_TIME_ZONE)
    }

    private val threadLocalIsoFormatter = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
        override fun initialValue(): MutableMap<String, SimpleDateFormat> = HashMap(4)
    }

    private fun resolveTimeZone(timezoneId: String): TimeZone =
        if (timezoneId == "UTC") UTC_TIME_ZONE else TIME_ZONE_CACHE.getOrPut(timezoneId) {
            TimeZone.getTimeZone(timezoneId)
        }

    private fun isoFormatterFor(timezoneId: String): SimpleDateFormat {
        val map = threadLocalIsoFormatter.get()!!
        return map.getOrPut(timezoneId) {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = resolveTimeZone(timezoneId)
            }
        }
    }

    fun normalizeAndValidate(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.length != 10 || trimmed[4] != '-' || trimmed[7] != '-') return null
        val year = parseDigits(trimmed, 0, 4) ?: return null
        val month = parseDigits(trimmed, 5, 7) ?: return null
        val day = parseDigits(trimmed, 8, 10) ?: return null
        if (year !in 1900..9999 || month !in 1..12) return null
        val maxDay = daysInMonth(year, month)
        if (day !in 1..maxDay) return null
        return trimmed
    }

    private fun parseDigits(source: String, start: Int, end: Int): Int? {
        var value = 0
        for (i in start until end) {
            val ch = source[i]
            if (ch !in '0'..'9') return null
            value = value * 10 + (ch - '0')
        }
        return value
    }

    fun daysInMonth(year: Int, month: Int): Int =
        when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> 0
        }

    fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun shiftIsoDate(isoDate: String, deltaDays: Int): String? {
        val normalized = normalizeAndValidate(isoDate) ?: return null
        val year = parseDigits(normalized, 0, 4) ?: return null
        val month = parseDigits(normalized, 5, 7) ?: return null
        val day = parseDigits(normalized, 8, 10) ?: return null
        val cal = threadLocalUtcCalendar.get()!!
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return isoFormatterFor("UTC").format(cal.timeInMillis)
    }

    fun epochMsToIsoDate(epochMs: Long, timezoneId: String): String =
        isoFormatterFor(timezoneId).format(epochMs)

    fun isoDateToUtcMidnightMs(isoDate: String): Long? {
        val normalized = normalizeAndValidate(isoDate) ?: return null
        val year = parseDigits(normalized, 0, 4) ?: return null
        val month = parseDigits(normalized, 5, 7) ?: return null
        val day = parseDigits(normalized, 8, 10) ?: return null
        val cal = threadLocalUtcCalendar.get()!!
        cal.clear()
        cal.set(year, month - 1, day, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun daysBetween(fromIso: String, toIso: String): Int? {
        val fromNorm = normalizeAndValidate(fromIso) ?: return null
        val toNorm = normalizeAndValidate(toIso) ?: return null
        val cal = threadLocalUtcCalendar.get()!!
        cal.clear()
        cal.set(
            parseDigits(fromNorm, 0, 4)!!,
            parseDigits(fromNorm, 5, 7)!! - 1,
            parseDigits(fromNorm, 8, 10)!!,
            12,
            0,
            0,
        )
        val fromMs = cal.timeInMillis
        cal.clear()
        cal.set(
            parseDigits(toNorm, 0, 4)!!,
            parseDigits(toNorm, 5, 7)!! - 1,
            parseDigits(toNorm, 8, 10)!!,
            12,
            0,
            0,
        )
        val toMs = cal.timeInMillis
        return ((toMs - fromMs) / 86_400_000L).toInt()
    }

    fun isoWeekBounds(isoDate: String): Pair<String, String>? {
        val normalized = normalizeAndValidate(isoDate) ?: return null
        val year = parseDigits(normalized, 0, 4) ?: return null
        val month = parseDigits(normalized, 5, 7) ?: return null
        val day = parseDigits(normalized, 8, 10) ?: return null
        val cal = threadLocalUtcCalendar.get()!!
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val offsetFromMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else (dayOfWeek - Calendar.MONDAY)
        val weekStart = shiftIsoDate(normalized, -offsetFromMonday) ?: return null
        val weekEnd = shiftIsoDate(normalized, 6 - offsetFromMonday) ?: return null
        return weekStart to weekEnd
    }
}

object DateLabelFormatter {
    private val UTC_TIME_ZONE: TimeZone = TimeZone.getTimeZone("UTC")
    private val TIME_ZONE_CACHE = ConcurrentHashMap<String, TimeZone>()

    private data class FormatKey(
        val localeTag: String,
        val timezoneId: String,
    )

    private val threadLocalUtcCalendar = object : ThreadLocal<Calendar>() {
        override fun initialValue(): Calendar = Calendar.getInstance(UTC_TIME_ZONE)
    }

    private val threadLocalReadableFormatters = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
        override fun initialValue(): MutableMap<String, SimpleDateFormat> = HashMap(4)
    }

    private val threadLocalTimestampFormatters = object : ThreadLocal<MutableMap<FormatKey, SimpleDateFormat>>() {
        override fun initialValue(): MutableMap<FormatKey, SimpleDateFormat> = HashMap(4)
    }

    fun formatTransactionDayHeader(isoDate: String, todayIso: String): String {
        if (isoDate == todayIso) return "Today"
        val yesterdayIso = IsoDateValidator.shiftIsoDate(todayIso, -1)
        if (isoDate == yesterdayIso) return "Yesterday"
        return formatReadableDate(isoDate)
    }

    fun formatReadableDate(isoDate: String): String {
        val normalized = IsoDateValidator.normalizeAndValidate(isoDate) ?: return isoDate
        val year = normalized.substring(0, 4).toInt()
        val month = normalized.substring(5, 7).toInt()
        val day = normalized.substring(8, 10).toInt()
        val cal = threadLocalUtcCalendar.get()!!
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        val locale = Locale.getDefault()
        val fmt = threadLocalReadableFormatters.get()!!.getOrPut(locale.toLanguageTag()) {
            SimpleDateFormat("MMM d, yyyy", locale).apply {
                timeZone = UTC_TIME_ZONE
            }
        }
        return fmt.format(cal.timeInMillis)
    }

    fun formatTimestamp(epochMs: Long, timezoneId: String): String {
        val locale = Locale.getDefault()
        val key = FormatKey(localeTag = locale.toLanguageTag(), timezoneId = timezoneId)
        val fmt = threadLocalTimestampFormatters.get()!!.getOrPut(key) {
            val tz = if (timezoneId == "UTC") {
                UTC_TIME_ZONE
            } else {
                TIME_ZONE_CACHE.getOrPut(timezoneId) { TimeZone.getTimeZone(timezoneId) }
            }
            SimpleDateFormat("MMM d, yyyy · h:mm a", locale).apply {
                timeZone = tz
            }
        }
        return fmt.format(epochMs)
    }

    fun deadlineStatusLabel(deadlineIso: String, todayIso: String): String {
        val daysLeft = IsoDateValidator.daysBetween(todayIso, deadlineIso)
            ?: return "Target $deadlineIso"
        return when {
            daysLeft < 0 -> "${-daysLeft}d overdue"
            daysLeft == 0 -> "Due today"
            daysLeft == 1 -> "1d left"
            else -> "${daysLeft}d left"
        }
    }
}
