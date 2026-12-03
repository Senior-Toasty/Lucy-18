package com.lucy.app.core.money

import uniffi.lucy_core.CurrencyInfo
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Exact monetary display formatting backed by integer minor units and ISO 4217 currency exponents.
 * Never converts monetary values to binary floating-point types (Double/Float).
 */
object CurrencyFormatter {
    private data class FormatCacheKey(
        val localeTag: String,
        val exponent: Int,
    )

    private val threadLocalFormats = object : ThreadLocal<MutableMap<FormatCacheKey, DecimalFormat>>() {
        override fun initialValue(): MutableMap<FormatCacheKey, DecimalFormat> = HashMap(8)
    }

    private fun decimalFormatFor(exponent: Int, locale: Locale): DecimalFormat {
        val safeExponent = exponent.coerceAtLeast(0)
        val key = FormatCacheKey(localeTag = locale.toLanguageTag(), exponent = safeExponent)
        val cache = threadLocalFormats.get()!!
        return cache.getOrPut(key) {
            val symbols = DecimalFormatSymbols.getInstance(locale)
            val pattern = if (safeExponent <= 0) {
                "#,##0"
            } else {
                buildString(6 + safeExponent) {
                    append("#,##0.")
                    repeat(safeExponent) { append('0') }
                }
            }
            DecimalFormat(pattern, symbols).apply {
                isGroupingUsed = true
                minimumFractionDigits = safeExponent
                maximumFractionDigits = safeExponent
            }
        }
    }

    fun formatMinor(
        minor: Long,
        currencyCode: String,
        currencies: List<CurrencyInfo>,
        locale: Locale = Locale.getDefault(),
    ): String {
        val info = currencies.firstOrNull { it.code.equals(currencyCode, ignoreCase = true) }
        val exponent = info?.exponent?.toInt() ?: defaultExponent(currencyCode)
        val symbol = info?.displaySymbol ?: currencyCode.uppercase(Locale.US)
        return formatMinorWithExponent(minor, exponent, symbol, locale)
    }

    fun formatMinorWithExponent(
        minor: Long,
        exponent: Int,
        displaySymbol: String,
        locale: Locale = Locale.getDefault(),
    ): String {
        val isNegative = minor < 0L
        val absDecimal = BigDecimal.valueOf(minor).abs().movePointLeft(exponent)
        val decimalFormat = decimalFormatFor(exponent, locale)
        val formattedNumber = decimalFormat.format(absDecimal)
        return if (isNegative) {
            "-$displaySymbol$formattedNumber"
        } else {
            "$displaySymbol$formattedNumber"
        }
    }

    fun minorToPlainInput(
        minor: Long,
        exponent: Int,
    ): String = BigDecimal.valueOf(minor).movePointLeft(exponent).toPlainString()

    fun exponentFor(
        currencyCode: String,
        currencies: List<CurrencyInfo>,
    ): Int = currencies.firstOrNull { it.code.equals(currencyCode, ignoreCase = true) }
        ?.exponent?.toInt()
        ?: defaultExponent(currencyCode)

    fun formatRateDisplay(
        rateDecimal: String,
        maxFractionDigits: Int = 8,
    ): String {
        val bd = runCatching { BigDecimal(rateDecimal.trim()) }.getOrNull() ?: return rateDecimal
        val scaled = if (bd.scale() > maxFractionDigits) {
            bd.setScale(maxFractionDigits, RoundingMode.HALF_UP)
        } else {
            bd
        }
        val normalized = scaled.stripTrailingZeros().toPlainString()
        return if (normalized == "-0") "0" else normalized
    }

    private fun defaultExponent(code: String): Int =
        when (code.trim().uppercase(Locale.US)) {
            "JPY", "KRW", "CLP", "ISK", "PYG", "UGX", "VND" -> 0
            "BHD", "JOD", "KWD", "OMR", "TND" -> 3
            else -> 2
        }
}
