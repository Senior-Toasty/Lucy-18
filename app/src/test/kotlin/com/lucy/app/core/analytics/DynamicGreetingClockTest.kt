package com.lucy.app.core.analytics

import org.junit.Assert.assertEquals
import org.junit.Test

class DynamicGreetingClockTest {

    @Test
    fun timeGreetingCoversAllDayBoundariesAndFallbackName() {
        assertEquals("Good morning, Sam", LucyDashboardAdvisor.timeGreeting(0, "Sam"))
        assertEquals("Good morning, Sam", LucyDashboardAdvisor.timeGreeting(4, "Sam"))
        assertEquals("Good morning, Sam", LucyDashboardAdvisor.timeGreeting(5, "Sam"))
        assertEquals("Good morning, Sam", LucyDashboardAdvisor.timeGreeting(11, "Sam"))

        assertEquals("Good afternoon, Sam", LucyDashboardAdvisor.timeGreeting(12, "Sam"))
        assertEquals("Good afternoon, Sam", LucyDashboardAdvisor.timeGreeting(16, "Sam"))

        assertEquals("Good evening, Sam", LucyDashboardAdvisor.timeGreeting(17, "Sam"))
        assertEquals("Good evening, Sam", LucyDashboardAdvisor.timeGreeting(20, "Sam"))
        assertEquals("Good evening, Sam", LucyDashboardAdvisor.timeGreeting(21, "Sam"))
        assertEquals("Good evening, Sam", LucyDashboardAdvisor.timeGreeting(23, "Sam"))

        // Wrap-around hours and blank display name handling
        assertEquals("Good evening, Friend", LucyDashboardAdvisor.timeGreeting(-1, "   "))
        assertEquals("Good morning, Ava", LucyDashboardAdvisor.timeGreeting(24, " Ava "))
        assertEquals("Good afternoon, Ava", LucyDashboardAdvisor.timeGreeting(36, "Ava"))
    }

    @Test
    fun timePeriodSubheadingCoversMorningAfternoonEveningAndLateNight() {
        assertEquals("Late-night ledger view · UTC", LucyDashboardAdvisor.timePeriodSubheading(0, "UTC"))
        assertEquals("Late-night ledger view · UTC", LucyDashboardAdvisor.timePeriodSubheading(4, "UTC"))

        assertEquals("Fresh morning focus · America/New_York", LucyDashboardAdvisor.timePeriodSubheading(5, "America/New_York"))
        assertEquals("Fresh morning focus · America/New_York", LucyDashboardAdvisor.timePeriodSubheading(11, "America/New_York"))

        assertEquals("Afternoon financial check-in · Europe/London", LucyDashboardAdvisor.timePeriodSubheading(12, "Europe/London"))
        assertEquals("Afternoon financial check-in · Europe/London", LucyDashboardAdvisor.timePeriodSubheading(16, "Europe/London"))

        assertEquals("Evening wrap-up · Asia/Tokyo", LucyDashboardAdvisor.timePeriodSubheading(17, "Asia/Tokyo"))
        assertEquals("Evening wrap-up · Asia/Tokyo", LucyDashboardAdvisor.timePeriodSubheading(20, "Asia/Tokyo"))
        assertEquals("Evening wrap-up · Asia/Tokyo", LucyDashboardAdvisor.timePeriodSubheading(21, "Asia/Tokyo"))

        assertEquals("Late-night ledger view · Africa/Johannesburg", LucyDashboardAdvisor.timePeriodSubheading(22, "Africa/Johannesburg"))
        assertEquals("Late-night ledger view · Africa/Johannesburg", LucyDashboardAdvisor.timePeriodSubheading(23, "Africa/Johannesburg"))

        // Negative / >23 wrap-around
        assertEquals("Late-night ledger view · UTC", LucyDashboardAdvisor.timePeriodSubheading(-1, "UTC"))
        assertEquals("Fresh morning focus · UTC", LucyDashboardAdvisor.timePeriodSubheading(29, "UTC"))
    }
}
