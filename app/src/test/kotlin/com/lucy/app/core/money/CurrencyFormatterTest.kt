package com.lucy.app.core.money

import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.lucy_core.CurrencyInfo
import java.util.Locale

class CurrencyFormatterTest {
    private val currencies = listOf(
        CurrencyInfo("USD", 2u, "US$", "US Dollar"),
        CurrencyInfo("JPY", 0u, "JP¥", "Japanese Yen"),
        CurrencyInfo("KRW", 0u, "₩", "South Korean Won"),
        CurrencyInfo("VND", 0u, "₫", "Vietnamese Dong"),
        CurrencyInfo("ZAR", 2u, "R", "South African Rand"),
        CurrencyInfo("EUR", 2u, "€", "Euro"),
        CurrencyInfo("KWD", 3u, "KWD", "Kuwaiti Dinar"),
        CurrencyInfo("BHD", 3u, "BD", "Bahraini Dinar"),
    )

    @Test
    fun formatsZeroTwoDecimalZeroDecimalAndThreeDecimalCurrenciesExactly() {
        assertEquals("US$0.00", CurrencyFormatter.formatMinor(0L, "USD", currencies, Locale.US))
        assertEquals("US$1,234.56", CurrencyFormatter.formatMinor(123_456L, "USD", currencies, Locale.US))
        assertEquals("-US$50.05", CurrencyFormatter.formatMinor(-5_005L, "USD", currencies, Locale.US))
        assertEquals("JP¥1,500", CurrencyFormatter.formatMinor(1_500L, "JPY", currencies, Locale.US))
        assertEquals("₩25,000", CurrencyFormatter.formatMinor(25_000L, "KRW", currencies, Locale.US))
        assertEquals("₫150,000", CurrencyFormatter.formatMinor(150_000L, "VND", currencies, Locale.US))
        assertEquals("R99.90", CurrencyFormatter.formatMinor(9_990L, "ZAR", currencies, Locale.US))
        assertEquals("KWD12.345", CurrencyFormatter.formatMinor(12_345L, "KWD", currencies, Locale.US))
        assertEquals("BD0.005", CurrencyFormatter.formatMinor(5L, "BHD", currencies, Locale.US))
        assertEquals("-KWD1.250", CurrencyFormatter.formatMinor(-1_250L, "KWD", currencies, Locale.US))
    }

    @Test
    fun formatsLargeValuesAndRatesWithoutFloatPrecisionLoss() {
        val maxMinor = 999_999_999_999_999L
        assertEquals(
            "US$9,999,999,999,999.99",
            CurrencyFormatter.formatMinor(maxMinor, "USD", currencies, Locale.US),
        )
        assertEquals("9999999999999.99", CurrencyFormatter.minorToPlainInput(maxMinor, 2))
        assertEquals("1500", CurrencyFormatter.minorToPlainInput(1500L, 0))
        assertEquals("10.50", CurrencyFormatter.minorToPlainInput(1050L, 2))
        assertEquals("2.050", CurrencyFormatter.minorToPlainInput(2050L, 3))

        assertEquals("0.925", CurrencyFormatter.formatRateDisplay("0.925000", maxFractionDigits = 6))
        assertEquals("154.123457", CurrencyFormatter.formatRateDisplay("154.1234567", maxFractionDigits = 6))
        assertEquals("20", CurrencyFormatter.formatRateDisplay("20.000"))
    }
}

