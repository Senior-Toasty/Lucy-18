package com.lucy.app.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DateHelpersTest {
    @Test
    fun validatesCalendarDatesIncludingLeapYears() {
        assertEquals("2024-02-29", IsoDateValidator.normalizeAndValidate("2024-02-29"))
        assertNull(IsoDateValidator.normalizeAndValidate("2025-02-29"))
        assertNull(IsoDateValidator.normalizeAndValidate("2026-04-31"))
        assertNull(IsoDateValidator.normalizeAndValidate("2026-13-01"))
        assertNull(IsoDateValidator.normalizeAndValidate("not-a-date"))
    }

    @Test
    fun formatsTodayYesterdayAndDeadlineLabelsDeterministically() {
        assertEquals("Today", DateLabelFormatter.formatTransactionDayHeader("2026-11-29", "2026-11-29"))
        assertEquals("Yesterday", DateLabelFormatter.formatTransactionDayHeader("2026-11-28", "2026-11-29"))
        assertEquals("2026-11-30", IsoDateValidator.shiftIsoDate("2026-11-29", 1))
        assertEquals("Due today", DateLabelFormatter.deadlineStatusLabel("2026-11-29", "2026-11-29"))
        assertEquals("1d left", DateLabelFormatter.deadlineStatusLabel("2026-11-30", "2026-11-29"))
        assertEquals("2d overdue", DateLabelFormatter.deadlineStatusLabel("2026-11-27", "2026-11-29"))
    }

    @Test
    fun convertsDatePickerUtcMillisWithoutTimezoneDrift() {
        val utcMillis = IsoDateValidator.isoDateToUtcMidnightMs("2026-11-29")!!
        assertEquals("2026-11-29", IsoDateValidator.epochMsToIsoDate(utcMillis, "UTC"))
        // 2026-11-29T00:00:00Z is Nov 28 in America/Los_Angeles (-08:00) and Nov 29 in Asia/Tokyo (+09:00)
        assertEquals("2026-11-28", IsoDateValidator.epochMsToIsoDate(utcMillis, "America/Los_Angeles"))
        assertEquals("2026-11-29", IsoDateValidator.epochMsToIsoDate(utcMillis, "Asia/Tokyo"))
    }
}
