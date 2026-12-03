package com.lucy.app.data.currency

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.util.Locale

enum class RateFreshnessState {
    LIVE,
    CACHED,
    STALE,
    OFFLINE_CACHED,
    UNAVAILABLE,
}

enum class HistoryRange(
    val label: String,
    val lookbackDays: Long,
) {
    WEEK_7D("7D", 7L),
    MONTH_1M("1M", 30L),
    QUARTER_3M("3M", 90L),
    YEAR_1Y("1Y", 365L),
}

@Serializable
data class CachedExchangeRateSnapshot(
    val baseCurrency: String,
    val rates: Map<String, String>,
    val providerName: String,
    val providerAttributionUrl: String,
    val providerUpdatedAtMs: Long? = null,
    val fetchedAtMs: Long,
    val nextUpdateAtMs: Long? = null,
)

data class ExchangeRatesSnapshot(
    val baseCurrency: String,
    val rates: Map<String, String>,
    val providerName: String,
    val providerAttributionUrl: String,
    val providerUpdatedAtMs: Long?,
    val fetchedAtMs: Long,
    val freshness: RateFreshnessState,
    val isDerivedFromCrossRate: Boolean = false,
    val derivedFromBaseCurrency: String? = null,
    val noticeMessage: String? = null,
    val nextUpdateAtMs: Long? = null,
) {
    fun rateFor(currencyCode: String): String? {
        val code = currencyCode.trim().uppercase(Locale.US)
        if (code == baseCurrency) return "1"
        return rates[code]
    }

    fun isStaleAge(nowEpochMs: Long, staleThresholdMs: Long = DEFAULT_STALE_THRESHOLD_MS): Boolean =
        nowEpochMs - fetchedAtMs > staleThresholdMs

    companion object {
        const val DEFAULT_FRESH_CACHE_WINDOW_MS: Long = 12L * 60L * 60L * 1000L
        const val DEFAULT_STALE_THRESHOLD_MS: Long = 24L * 60L * 60L * 1000L
    }
}

sealed interface ExchangeRateLoadResult {
    data class Ready(val snapshot: ExchangeRatesSnapshot) : ExchangeRateLoadResult
    data class Unavailable(
        val baseCurrency: String,
        val reason: String,
        val isOffline: Boolean,
    ) : ExchangeRateLoadResult
}

data class HistoricalRatePoint(
    val dateIso: String,
    val rateDecimal: String,
)

sealed interface HistoricalSeriesResult {
    data class Available(
        val baseCurrency: String,
        val targetCurrency: String,
        val range: HistoryRange,
        val providerName: String,
        val points: List<HistoricalRatePoint>,
        val fetchedAtMs: Long? = null,
        val isCached: Boolean = false,
    ) : HistoricalSeriesResult

    data class Unavailable(
        val reason: String,
        val unsupportedPair: Boolean = false,
    ) : HistoricalSeriesResult
}

@Serializable
private data class FxRateCacheEnvelope(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val snapshotsByBase: Map<String, CachedExchangeRateSnapshot> = emptyMap(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object FxRateCacheCodec {
    private const val CURRENT_SCHEMA_VERSION = 1
    private const val MAX_CACHED_BASES = 20

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    fun encode(cache: Map<String, CachedExchangeRateSnapshot>): String {
        val cleaned = cache.entries
            .mapNotNull { (rawBase, snapshot) ->
                val base = rawBase.trim().uppercase(Locale.US)
                if (!isValidIsoCode(base) || snapshot.rates.isEmpty() || snapshot.fetchedAtMs <= 0L) {
                    null
                } else {
                    val sanitizedRates = sanitizeRates(base, snapshot.rates)
                    if (sanitizedRates.isEmpty()) {
                        null
                    } else {
                        base to snapshot.copy(
                            baseCurrency = base,
                            rates = sanitizedRates,
                        )
                    }
                }
            }
            .sortedByDescending { it.second.fetchedAtMs }
            .take(MAX_CACHED_BASES)
            .toMap()

        return json.encodeToString(
            FxRateCacheEnvelope(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                snapshotsByBase = cleaned,
            ),
        )
    }

    fun decodeOrEmpty(raw: String?): Map<String, CachedExchangeRateSnapshot> {
        if (raw.isNullOrBlank()) return emptyMap()
        val envelope = runCatching {
            json.decodeFromString(FxRateCacheEnvelope.serializer(), raw)
        }.getOrNull() ?: return emptyMap()

        if (envelope.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return emptyMap()
        }

        return envelope.snapshotsByBase.entries
            .mapNotNull { (rawBase, snapshot) ->
                val base = rawBase.trim().uppercase(Locale.US)
                if (!isValidIsoCode(base) || snapshot.fetchedAtMs <= 0L) {
                    null
                } else {
                    val cleanRates = sanitizeRates(base, snapshot.rates)
                    if (cleanRates.isEmpty()) {
                        null
                    } else {
                        base to snapshot.copy(
                            baseCurrency = base,
                            rates = cleanRates,
                        )
                    }
                }
            }
            .toMap()
    }

    internal fun sanitizeRates(
        baseCurrency: String,
        rawRates: Map<String, String>,
    ): Map<String, String> {
        val result = linkedMapOf<String, String>()
        result[baseCurrency] = "1"
        rawRates.forEach { (rawCode, rawValue) ->
            val code = rawCode.trim().uppercase(Locale.US)
            if (isValidIsoCode(code)) {
                val decimal = parsePositiveDecimalString(rawValue)
                if (decimal != null) {
                    result[code] = decimal
                }
            }
        }
        return result
    }

    internal fun parsePositiveDecimalString(raw: String?): String? {
        val trimmed = raw?.trim() ?: return null
        if (trimmed.isEmpty() || trimmed.startsWith("-")) return null
        val bd = runCatching { BigDecimal(trimmed) }.getOrNull() ?: return null
        if (bd <= BigDecimal.ZERO) return null
        return bd.stripTrailingZeros().toPlainString().let { if (it == "-0") "0" else it }
    }

    private fun isValidIsoCode(code: String): Boolean =
        code.length == 3 && code.all { it in 'A'..'Z' }
}
