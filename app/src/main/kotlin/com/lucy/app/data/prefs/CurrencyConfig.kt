package com.lucy.app.data.prefs

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

private val ISO_CURRENCY_REGEX = Regex("""^[A-Z]{3}$""")

fun normalizeIsoCurrencyCode(raw: String?): String? {
    val cleaned = raw?.trim()?.uppercase(Locale.US) ?: return null
    return cleaned.takeIf { ISO_CURRENCY_REGEX.matches(it) }
}

@Serializable
data class CurrencyPair(
    val fromCode: String,
    val toCode: String,
) {
    fun normalized(): CurrencyPair? {
        val from = normalizeIsoCurrencyCode(fromCode) ?: return null
        val to = normalizeIsoCurrencyCode(toCode) ?: return null
        return if (from == to) null else CurrencyPair(from, to)
    }
}

data class CurrencyPreferencesConfig(
    val preferredBaseCurrency: String = DEFAULT_BASE_CURRENCY,
    val sourceCurrency: String = DEFAULT_BASE_CURRENCY,
    val targetCurrency: String = DEFAULT_TARGET_CURRENCY,
    val watchlistCurrencies: List<String> = DEFAULT_WATCHLIST,
    val recentPairs: List<CurrencyPair> = emptyList(),
) {
    fun isDefault(): Boolean = this == DEFAULT

    fun recordPair(from: String, to: String): CurrencyPreferencesConfig {
        val pair = CurrencyPair(from, to).normalized() ?: return this
        val updatedRecents = (listOf(pair) + recentPairs.filter { it != pair })
            .take(MAX_RECENT_PAIRS)
        return sanitized(
            preferredBaseCurrency = preferredBaseCurrency,
            sourceCurrency = pair.fromCode,
            targetCurrency = pair.toCode,
            watchlistCurrencies = watchlistCurrencies,
            recentPairs = updatedRecents,
        )
    }

    companion object {
        const val DEFAULT_BASE_CURRENCY = "USD"
        const val DEFAULT_TARGET_CURRENCY = "EUR"
        const val MAX_WATCHLIST_CURRENCIES = 12
        const val MAX_RECENT_PAIRS = 6

        val DEFAULT_WATCHLIST: List<String> = listOf(
            "EUR",
            "GBP",
            "JPY",
            "ZAR",
            "CAD",
            "AUD",
            "CHF",
            "INR",
        )

        val DEFAULT: CurrencyPreferencesConfig = CurrencyPreferencesConfig(
            preferredBaseCurrency = DEFAULT_BASE_CURRENCY,
            sourceCurrency = DEFAULT_BASE_CURRENCY,
            targetCurrency = DEFAULT_TARGET_CURRENCY,
            watchlistCurrencies = DEFAULT_WATCHLIST,
            recentPairs = emptyList(),
        )

        fun sanitized(
            preferredBaseCurrency: String,
            sourceCurrency: String,
            targetCurrency: String,
            watchlistCurrencies: List<String>,
            recentPairs: List<CurrencyPair>,
            supportedCodes: Set<String>? = null,
        ): CurrencyPreferencesConfig {
            fun validOrFallback(raw: String, fallback: String): String {
                val norm = normalizeIsoCurrencyCode(raw) ?: return fallback
                if (supportedCodes != null && norm !in supportedCodes) return fallback
                return norm
            }

            val base = validOrFallback(preferredBaseCurrency, DEFAULT_BASE_CURRENCY)
            val source = validOrFallback(sourceCurrency, base)
            val fallbackTarget = if (source == DEFAULT_TARGET_CURRENCY) "GBP" else DEFAULT_TARGET_CURRENCY
            val target = validOrFallback(targetCurrency, fallbackTarget)

            val watchlist = watchlistCurrencies
                .mapNotNull { normalizeIsoCurrencyCode(it) }
                .filter { supportedCodes == null || it in supportedCodes }
                .distinct()
                .filterNot { it == base }
                .take(MAX_WATCHLIST_CURRENCIES)

            val recents = recentPairs
                .mapNotNull { it.normalized() }
                .filter { pair ->
                    supportedCodes == null ||
                        (pair.fromCode in supportedCodes && pair.toCode in supportedCodes)
                }
                .distinct()
                .take(MAX_RECENT_PAIRS)

            return CurrencyPreferencesConfig(
                preferredBaseCurrency = base,
                sourceCurrency = source,
                targetCurrency = target,
                watchlistCurrencies = watchlist,
                recentPairs = recents,
            )
        }
    }
}

@Serializable
private data class CurrencyConfigPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val preferredBaseCurrency: String = CurrencyPreferencesConfig.DEFAULT_BASE_CURRENCY,
    val sourceCurrency: String = CurrencyPreferencesConfig.DEFAULT_BASE_CURRENCY,
    val targetCurrency: String = CurrencyPreferencesConfig.DEFAULT_TARGET_CURRENCY,
    val watchlistCurrencies: List<String> = CurrencyPreferencesConfig.DEFAULT_WATCHLIST,
    val recentPairs: List<CurrencyPair> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
private data class ScopedCurrencyConfigsPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val accounts: Map<String, CurrencyConfigPayload> = emptyMap(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object CurrencyConfigCodec {
    private const val CURRENT_SCHEMA_VERSION = 1
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    fun encode(config: CurrencyPreferencesConfig): String {
        val safe = CurrencyPreferencesConfig.sanitized(
            preferredBaseCurrency = config.preferredBaseCurrency,
            sourceCurrency = config.sourceCurrency,
            targetCurrency = config.targetCurrency,
            watchlistCurrencies = config.watchlistCurrencies,
            recentPairs = config.recentPairs,
        )
        return json.encodeToString(toPayload(safe))
    }

    fun decodeOrDefault(raw: String?): CurrencyPreferencesConfig {
        if (raw.isNullOrBlank()) return CurrencyPreferencesConfig.DEFAULT
        val payload = runCatching {
            json.decodeFromString(CurrencyConfigPayload.serializer(), raw)
        }.getOrNull() ?: return CurrencyPreferencesConfig.DEFAULT
        return decodePayloadOrDefault(payload)
    }

    fun encodeAccountMap(configs: Map<String, CurrencyPreferencesConfig>): String {
        val cleanAccounts = configs.entries
            .mapNotNull { (uid, config) ->
                val cleanUid = uid.trim()
                if (cleanUid.isEmpty()) {
                    null
                } else {
                    val safe = CurrencyPreferencesConfig.sanitized(
                        preferredBaseCurrency = config.preferredBaseCurrency,
                        sourceCurrency = config.sourceCurrency,
                        targetCurrency = config.targetCurrency,
                        watchlistCurrencies = config.watchlistCurrencies,
                        recentPairs = config.recentPairs,
                    )
                    cleanUid to toPayload(safe)
                }
            }
            .toMap()
        return json.encodeToString(
            ScopedCurrencyConfigsPayload(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                accounts = cleanAccounts,
            ),
        )
    }

    fun decodeAccountMap(raw: String?): Map<String, CurrencyPreferencesConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        val payload = runCatching {
            json.decodeFromString(ScopedCurrencyConfigsPayload.serializer(), raw)
        }.getOrNull() ?: return emptyMap()

        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return emptyMap()
        }

        return payload.accounts.entries
            .mapNotNull { (uid, entryPayload) ->
                val cleanUid = uid.trim()
                if (cleanUid.isEmpty()) {
                    null
                } else {
                    cleanUid to decodePayloadOrDefault(entryPayload)
                }
            }
            .toMap()
    }

    private fun toPayload(config: CurrencyPreferencesConfig): CurrencyConfigPayload =
        CurrencyConfigPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            preferredBaseCurrency = config.preferredBaseCurrency,
            sourceCurrency = config.sourceCurrency,
            targetCurrency = config.targetCurrency,
            watchlistCurrencies = config.watchlistCurrencies,
            recentPairs = config.recentPairs,
        )

    private fun decodePayloadOrDefault(payload: CurrencyConfigPayload): CurrencyPreferencesConfig {
        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return CurrencyPreferencesConfig.DEFAULT
        }
        return CurrencyPreferencesConfig.sanitized(
            preferredBaseCurrency = payload.preferredBaseCurrency,
            sourceCurrency = payload.sourceCurrency,
            targetCurrency = payload.targetCurrency,
            watchlistCurrencies = payload.watchlistCurrencies,
            recentPairs = payload.recentPairs,
        )
    }
}
