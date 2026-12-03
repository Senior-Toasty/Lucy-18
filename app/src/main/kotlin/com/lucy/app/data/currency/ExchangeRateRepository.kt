package com.lucy.app.data.currency

import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExchangeRateRepository @Inject constructor(
    private val networkClient: ExchangeRateNetworkClient,
    private val preferencesRepository: UserPreferencesRepository,
    private val lucyCoreClient: LucyCoreClient,
    private val connectivityObserver: ConnectivityObserver,
    private val clockProvider: ClockProvider,
) {
    private data class HistoryCacheKey(
        val baseCurrency: String,
        val targetCurrency: String,
        val range: HistoryRange,
        val endDateIso: String,
    )

    private data class CachedHistoryEntry(
        val fetchedAtMs: Long,
        val result: HistoricalSeriesResult.Available,
    )

    private val historyMutex = Mutex()
    private val historyCache = linkedMapOf<HistoryCacheKey, CachedHistoryEntry>()

    suspend fun loadRates(
        baseCurrency: String,
        forceRefresh: Boolean = false,
    ): ExchangeRateLoadResult {
        val base = baseCurrency.trim().uppercase(Locale.US)
        val supportedCheck = lucyCoreClient.currencyExponent(base)
        if (supportedCheck is AppResult.Failure) {
            return ExchangeRateLoadResult.Unavailable(
                baseCurrency = base,
                reason = supportedCheck.error.userMessage,
                isOffline = false,
            )
        }

        val nowMs = clockProvider.nowEpochMs()
        val cacheMap = preferencesRepository.fxRatesCacheFlow.first()
        val cachedDirect = cacheMap[base]
        val isOnline = connectivityObserver.isOnline()

        if (!forceRefresh && cachedDirect != null) {
            val ageMs = (nowMs - cachedDirect.fetchedAtMs).coerceAtLeast(0L)
            val providerUpdateDue = isOnline &&
                cachedDirect.nextUpdateAtMs != null &&
                nowMs >= cachedDirect.nextUpdateAtMs &&
                ageMs >= MIN_PROVIDER_REFRESH_INTERVAL_MS
            if (ageMs <= ExchangeRatesSnapshot.DEFAULT_FRESH_CACHE_WINDOW_MS && !providerUpdateDue) {
                return ExchangeRateLoadResult.Ready(
                    snapshot = cachedDirect.toDomainSnapshot(
                        freshness = if (isOnline) RateFreshnessState.CACHED else RateFreshnessState.OFFLINE_CACHED,
                        noticeMessage = if (!isOnline) {
                            "Offline: showing recently cached rates for $base."
                        } else {
                            null
                        },
                    ),
                )
            }
        }

        if (!isOnline) {
            return resolveOfflineOrFallbackSnapshot(
                base = base,
                cacheMap = cacheMap,
                nowMs = nowMs,
                failureReason = "No active internet connection.",
                preferOfflineLabel = true,
            )
        }

        val primaryResponse = networkClient.fetchLatestFromOpenErApi(base, nowMs)
        if (primaryResponse is ExchangeRateNetworkResponse.Success) {
            preferencesRepository.saveFxRatesSnapshot(primaryResponse.data)
            return ExchangeRateLoadResult.Ready(
                snapshot = primaryResponse.data.toDomainSnapshot(
                    freshness = RateFreshnessState.LIVE,
                    noticeMessage = null,
                ),
            )
        }

        val secondaryResponse = networkClient.fetchLatestFromFrankfurter(base, nowMs)
        if (secondaryResponse is ExchangeRateNetworkResponse.Success) {
            preferencesRepository.saveFxRatesSnapshot(secondaryResponse.data)
            return ExchangeRateLoadResult.Ready(
                snapshot = secondaryResponse.data.toDomainSnapshot(
                    freshness = RateFreshnessState.LIVE,
                    noticeMessage = "Primary feed unavailable; showing live ECB reference rates via Frankfurter.",
                ),
            )
        }

        val failureReason = describeFailure(primaryResponse, secondaryResponse)
        val isTimeoutOrOffline = (primaryResponse as? ExchangeRateNetworkResponse.NetworkFailure)?.isTimeoutOrOffline == true &&
            (secondaryResponse as? ExchangeRateNetworkResponse.NetworkFailure)?.isTimeoutOrOffline == true

        return resolveOfflineOrFallbackSnapshot(
            base = base,
            cacheMap = cacheMap,
            nowMs = nowMs,
            failureReason = failureReason,
            preferOfflineLabel = isTimeoutOrOffline,
        )
    }

    suspend fun loadHistoricalRates(
        baseCurrency: String,
        targetCurrency: String,
        range: HistoryRange,
        forceRefresh: Boolean = false,
    ): HistoricalSeriesResult {
        val base = baseCurrency.trim().uppercase(Locale.US)
        val target = targetCurrency.trim().uppercase(Locale.US)
        if (base == target) {
            return HistoricalSeriesResult.Unavailable(
                reason = "Select two different currencies to view rate movement.",
                unsupportedPair = false,
            )
        }

        val nowMs = clockProvider.nowEpochMs()
        val endDateIso = clockProvider.todayIsoLocalDate()
        val cacheKey = HistoryCacheKey(
            baseCurrency = base,
            targetCurrency = target,
            range = range,
            endDateIso = endDateIso,
        )

        if (!forceRefresh) {
            val cached = historyMutex.withLock {
                historyCache[cacheKey]?.takeIf { entry ->
                    val ageMs = nowMs - entry.fetchedAtMs
                    ageMs in 0L..DEFAULT_HISTORY_CACHE_WINDOW_MS
                }
            }
            if (cached != null) {
                return cached.result.copy(isCached = true)
            }
        }

        if (!connectivityObserver.isOnline()) {
            val staleCached = historyMutex.withLock {
                historyCache[cacheKey]
            }
            if (staleCached != null) {
                return staleCached.result.copy(isCached = true)
            }
            return HistoricalSeriesResult.Unavailable(
                reason = "Historical movement requires an active internet connection.",
                unsupportedPair = false,
            )
        }

        val startRes = lucyCoreClient.addDays(endDateIso, -range.lookbackDays.toInt())
        val startDateIso = (startRes as? AppResult.Success)?.data
            ?: return HistoricalSeriesResult.Unavailable("Unable to calculate date window.")

        return when (
            val resp = networkClient.fetchHistoryFromFrankfurter(
                baseCurrency = base,
                targetCurrency = target,
                startDateIso = startDateIso,
                endDateIso = endDateIso,
            )
        ) {
            is ExchangeRateNetworkResponse.Success -> {
                if (resp.data.size < 2) {
                    HistoricalSeriesResult.Unavailable(
                        reason = "Not enough historical observations for $base/$target in this range.",
                        unsupportedPair = true,
                    )
                } else {
                    val freshResult = HistoricalSeriesResult.Available(
                        baseCurrency = base,
                        targetCurrency = target,
                        range = range,
                        providerName = ExchangeRateJsonParser.FRANKFURTER_PROVIDER_NAME,
                        points = resp.data,
                        fetchedAtMs = nowMs,
                        isCached = false,
                    )
                    historyMutex.withLock {
                        historyCache[cacheKey] = CachedHistoryEntry(fetchedAtMs = nowMs, result = freshResult)
                        if (historyCache.size > MAX_HISTORY_CACHE_ENTRIES) {
                            val oldestKey = historyCache.entries
                                .minByOrNull { it.value.fetchedAtMs }
                                ?.key
                            if (oldestKey != null) {
                                historyCache.remove(oldestKey)
                            }
                        }
                    }
                    freshResult
                }
            }
            is ExchangeRateNetworkResponse.HttpError ->
                HistoricalSeriesResult.Unavailable(
                    reason = if (resp.unsupportedPair) {
                        "Historical data is unavailable for $base/$target from ECB reference feeds."
                    } else {
                        resp.message
                    },
                    unsupportedPair = resp.unsupportedPair,
                )
            is ExchangeRateNetworkResponse.NetworkFailure ->
                HistoricalSeriesResult.Unavailable(resp.message)
            is ExchangeRateNetworkResponse.InvalidPayload ->
                HistoricalSeriesResult.Unavailable(resp.message, unsupportedPair = true)
        }
    }

    private fun resolveOfflineOrFallbackSnapshot(
        base: String,
        cacheMap: Map<String, CachedExchangeRateSnapshot>,
        nowMs: Long,
        failureReason: String,
        preferOfflineLabel: Boolean,
    ): ExchangeRateLoadResult {
        val direct = cacheMap[base]
        if (direct != null) {
            val isStale = (nowMs - direct.fetchedAtMs) > ExchangeRatesSnapshot.DEFAULT_STALE_THRESHOLD_MS
            val state = when {
                isStale -> RateFreshnessState.STALE
                preferOfflineLabel -> RateFreshnessState.OFFLINE_CACHED
                else -> RateFreshnessState.CACHED
            }
            val notice = when (state) {
                RateFreshnessState.STALE ->
                    "Cached rates are over 24 hours old ($failureReason). Refresh when online for current rates."
                RateFreshnessState.OFFLINE_CACHED ->
                    "$failureReason Showing last cached rates for $base."
                else -> "$failureReason Showing cached rates for $base."
            }
            return ExchangeRateLoadResult.Ready(
                direct.toDomainSnapshot(freshness = state, noticeMessage = notice),
            )
        }

        val derived = deriveCrossSnapshotFromCache(base, cacheMap)
        if (derived != null) {
            val isStale = (nowMs - derived.fetchedAtMs) > ExchangeRatesSnapshot.DEFAULT_STALE_THRESHOLD_MS
            val state = when {
                isStale -> RateFreshnessState.STALE
                preferOfflineLabel -> RateFreshnessState.OFFLINE_CACHED
                else -> RateFreshnessState.CACHED
            }
            val sourceBase = derived.derivedFromBaseCurrency ?: "cached"
            val notice = if (isStale) {
                "Outdated rates derived offline from $sourceBase cache ($failureReason)."
            } else {
                "$failureReason Showing rates derived from cached $sourceBase rates."
            }
            return ExchangeRateLoadResult.Ready(
                derived.copy(freshness = state, noticeMessage = notice),
            )
        }

        return ExchangeRateLoadResult.Unavailable(
            baseCurrency = base,
            reason = "$failureReason No cached exchange rates are available for $base yet.",
            isOffline = preferOfflineLabel,
        )
    }

    private fun deriveCrossSnapshotFromCache(
        targetBase: String,
        cacheMap: Map<String, CachedExchangeRateSnapshot>,
    ): ExchangeRatesSnapshot? {
        val candidate = cacheMap.values
            .sortedByDescending { it.fetchedAtMs }
            .firstOrNull { snapshot -> snapshot.rates[targetBase] != null }
            ?: return null

        val baseToTargetRate = candidate.rates[targetBase] ?: return null
        val derivedRates = linkedMapOf<String, String>()
        derivedRates[targetBase] = "1"
        candidate.rates.forEach { (quoteCode, baseToQuoteRate) ->
            if (quoteCode != targetBase) {
                val cross = lucyCoreClient.deriveCrossRate(
                    baseToSourceRate = baseToTargetRate,
                    baseToTargetRate = baseToQuoteRate,
                )
                if (cross is AppResult.Success) {
                    derivedRates[quoteCode] = cross.data
                }
            }
        }
        if (derivedRates.size <= 1) return null

        return ExchangeRatesSnapshot(
            baseCurrency = targetBase,
            rates = derivedRates,
            providerName = candidate.providerName,
            providerAttributionUrl = candidate.providerAttributionUrl,
            providerUpdatedAtMs = candidate.providerUpdatedAtMs,
            fetchedAtMs = candidate.fetchedAtMs,
            freshness = RateFreshnessState.CACHED,
            isDerivedFromCrossRate = true,
            derivedFromBaseCurrency = candidate.baseCurrency,
            noticeMessage = null,
            nextUpdateAtMs = candidate.nextUpdateAtMs,
        )
    }

    private fun CachedExchangeRateSnapshot.toDomainSnapshot(
        freshness: RateFreshnessState,
        noticeMessage: String?,
    ): ExchangeRatesSnapshot = ExchangeRatesSnapshot(
        baseCurrency = baseCurrency,
        rates = rates,
        providerName = providerName,
        providerAttributionUrl = providerAttributionUrl,
        providerUpdatedAtMs = providerUpdatedAtMs,
        fetchedAtMs = fetchedAtMs,
        freshness = freshness,
        isDerivedFromCrossRate = false,
        derivedFromBaseCurrency = null,
        noticeMessage = noticeMessage,
        nextUpdateAtMs = nextUpdateAtMs,
    )

    private fun describeFailure(
        primary: ExchangeRateNetworkResponse<*>,
        secondary: ExchangeRateNetworkResponse<*>,
    ): String {
        val pMsg = responseMessage(primary)
        val sMsg = responseMessage(secondary)
        return pMsg ?: sMsg ?: "Unable to fetch exchange rates."
    }

    private fun responseMessage(resp: ExchangeRateNetworkResponse<*>): String? =
        when (resp) {
            is ExchangeRateNetworkResponse.HttpError -> resp.message
            is ExchangeRateNetworkResponse.NetworkFailure -> resp.message
            is ExchangeRateNetworkResponse.InvalidPayload -> resp.message
            is ExchangeRateNetworkResponse.Success -> null
        }

    companion object {
        private const val MIN_PROVIDER_REFRESH_INTERVAL_MS: Long = 15L * 60L * 1000L
        private const val DEFAULT_HISTORY_CACHE_WINDOW_MS: Long = 6L * 60L * 60L * 1000L
        private const val MAX_HISTORY_CACHE_ENTRIES: Int = 24
    }
}
