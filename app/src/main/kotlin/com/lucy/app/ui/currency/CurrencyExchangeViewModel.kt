package com.lucy.app.ui.currency

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.cloud.AuthSessionService
import com.lucy.app.data.cloud.NoOpAuthSessionService
import com.lucy.app.data.currency.ExchangeRateLoadResult
import com.lucy.app.data.currency.ExchangeRateRepository
import com.lucy.app.data.currency.ExchangeRatesSnapshot
import com.lucy.app.data.currency.HistoricalSeriesResult
import com.lucy.app.data.currency.HistoryRange
import com.lucy.app.data.prefs.CurrencyPair
import com.lucy.app.data.prefs.CurrencyPreferencesConfig
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.prefs.resolveNavigationOwnerUid
import com.lucy.app.data.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uniffi.lucy_core.CurrencyInfo
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

sealed interface CurrencyRatesSectionState {
    data object Loading : CurrencyRatesSectionState
    data class Ready(val snapshot: ExchangeRatesSnapshot) : CurrencyRatesSectionState
    data class Unavailable(
        val baseCurrency: String,
        val reason: String,
        val isOffline: Boolean,
    ) : CurrencyRatesSectionState
}

sealed interface CurrencyHistorySectionState {
    data object Loading : CurrencyHistorySectionState
    data class Ready(val result: HistoricalSeriesResult.Available) : CurrencyHistorySectionState
    data class Unavailable(
        val reason: String,
        val unsupportedPair: Boolean = false,
    ) : CurrencyHistorySectionState
}

sealed interface ConversionOutputState {
    data object Empty : ConversionOutputState
    data class Valid(
        val sourceCurrency: String,
        val targetCurrency: String,
        val formattedSource: String,
        val formattedConverted: String,
        val unitRateDisplay: String,
        val inverseRateDisplay: String?,
        val effectiveRateDecimal: String,
        val isCrossRateDerived: Boolean,
    ) : ConversionOutputState
    data class Error(val message: String) : ConversionOutputState
    data object WaitingForRate : ConversionOutputState
}

data class CurrencyRateRowUi(
    val currency: CurrencyInfo,
    val unitRateDisplay: String,
    val sampleBaseFormatted: String,
    val sampleConvertedFormatted: String,
)

data class CurrencyExchangeUiState(
    val isLoading: Boolean = true,
    val currencies: List<CurrencyInfo> = emptyList(),
    val preferredBaseCurrency: String = CurrencyPreferencesConfig.DEFAULT_BASE_CURRENCY,
    val activeLedgerCurrency: String = CurrencyPreferencesConfig.DEFAULT_BASE_CURRENCY,
    val sourceCurrency: String = CurrencyPreferencesConfig.DEFAULT_BASE_CURRENCY,
    val targetCurrency: String = CurrencyPreferencesConfig.DEFAULT_TARGET_CURRENCY,
    val amountInput: String = "100",
    val recentPairs: List<CurrencyPair> = emptyList(),
    val watchlistCurrencies: List<String> = CurrencyPreferencesConfig.DEFAULT_WATCHLIST,
    val ratesState: CurrencyRatesSectionState = CurrencyRatesSectionState.Loading,
    val isRefreshing: Boolean = false,
    val conversionState: ConversionOutputState = ConversionOutputState.WaitingForRate,
    val historyRange: HistoryRange = HistoryRange.MONTH_1M,
    val historyState: CurrencyHistorySectionState = CurrencyHistorySectionState.Loading,
    val watchlistRows: List<CurrencyRateRowUi> = emptyList(),
    val timezoneId: String = "UTC",
    val ownerUid: String? = null,
)

private data class ActivePrefsContext(
    val ownerUid: String?,
    val config: CurrencyPreferencesConfig,
    val ledgerCurrency: String,
)

private data class RateFetchKey(
    val baseCurrency: String,
    val refreshEpoch: Int,
    val autoCheckEpoch: Int,
)

private data class HistoryFetchKey(
    val sourceCurrency: String,
    val targetCurrency: String,
    val range: HistoryRange,
    val refreshEpoch: Int,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CurrencyExchangeViewModel @Inject constructor(
    private val lucyCoreClient: LucyCoreClient,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val profileRepository: ProfileRepository,
    private val authSessionService: AuthSessionService = NoOpAuthSessionService,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val currencies: List<CurrencyInfo> =
        (lucyCoreClient.supportedCurrencies() as? AppResult.Success)?.data ?: emptyList()
    private val supportedCodes: Set<String> = currencies.map { it.code }.toSet()

    private val amountInputFlow = MutableStateFlow("100")
    private val historyRangeFlow = MutableStateFlow(HistoryRange.MONTH_1M)
    private val manualRefreshTrigger = MutableStateFlow(0)
    private val autoCheckTrigger = MutableStateFlow(0)
    private val isRefreshingFlow = MutableStateFlow(false)
    private val lastForceRatesEpoch = AtomicInteger(0)
    private val lastForceHistoryEpoch = AtomicInteger(0)
    @Volatile
    private var lastAutoCheckMs: Long = Long.MIN_VALUE
    @Volatile
    private var lastReadyRates: CurrencyRatesSectionState.Ready? = null

    private val activeContextFlow = combine(
        preferencesRepository.preferencesFlow,
        profileRepository.observeProfile(),
        authSessionService.authState,
        authSessionService.pendingAccountTransition,
    ) { prefs: UserPreferences, profile, authState, pendingTransition ->
        val ownerUid = resolveNavigationOwnerUid(
            authState = authState,
            pendingAccountTransition = pendingTransition,
            lastCloudAccountUid = prefs.lastCloudAccountUid,
        )
        val rawConfig = prefs.currencyConfigFor(ownerUid)
        val safeConfig = CurrencyPreferencesConfig.sanitized(
            preferredBaseCurrency = rawConfig.preferredBaseCurrency,
            sourceCurrency = rawConfig.sourceCurrency,
            targetCurrency = rawConfig.targetCurrency,
            watchlistCurrencies = rawConfig.watchlistCurrencies,
            recentPairs = rawConfig.recentPairs,
            supportedCodes = supportedCodes.takeIf { it.isNotEmpty() },
        )
        ActivePrefsContext(
            ownerUid = ownerUid,
            config = safeConfig,
            ledgerCurrency = profile?.currency ?: CurrencyPreferencesConfig.DEFAULT_BASE_CURRENCY,
        )
    }.distinctUntilChanged()

    private val ratesFlow = combine(
        activeContextFlow.map { it.config.preferredBaseCurrency }.distinctUntilChanged(),
        manualRefreshTrigger,
        autoCheckTrigger,
    ) { base, trigger, autoEpoch ->
        RateFetchKey(baseCurrency = base, refreshEpoch = trigger, autoCheckEpoch = autoEpoch)
    }.flatMapLatest { key ->
        flow {
            val prevConsumed = lastForceRatesEpoch.getAndUpdate { prev ->
                if (key.refreshEpoch > prev) key.refreshEpoch else prev
            }
            val shouldForceRefresh = key.refreshEpoch > prevConsumed
            val cachedForBase = lastReadyRates?.takeIf { it.snapshot.baseCurrency == key.baseCurrency }
            if (cachedForBase == null) {
                emit(CurrencyRatesSectionState.Loading)
            } else {
                emit(cachedForBase)
            }
            if (shouldForceRefresh) {
                isRefreshingFlow.value = true
            }
            val result = try {
                exchangeRateRepository.loadRates(
                    baseCurrency = key.baseCurrency,
                    forceRefresh = shouldForceRefresh,
                )
            } finally {
                isRefreshingFlow.value = false
            }
            val mapped = when (result) {
                is ExchangeRateLoadResult.Ready -> {
                    val ready = CurrencyRatesSectionState.Ready(result.snapshot)
                    lastReadyRates = ready
                    ready
                }
                is ExchangeRateLoadResult.Unavailable -> {
                    if (lastReadyRates?.snapshot?.baseCurrency == key.baseCurrency) {
                        lastReadyRates = null
                    }
                    CurrencyRatesSectionState.Unavailable(
                        baseCurrency = result.baseCurrency,
                        reason = result.reason,
                        isOffline = result.isOffline,
                    )
                }
            }
            emit(mapped)
        }
    }

    private val historyFlow = combine(
        activeContextFlow.map { it.config.sourceCurrency to it.config.targetCurrency }.distinctUntilChanged(),
        historyRangeFlow,
        manualRefreshTrigger,
    ) { (source, target), range, trigger ->
        HistoryFetchKey(
            sourceCurrency = source,
            targetCurrency = target,
            range = range,
            refreshEpoch = trigger,
        )
    }.flatMapLatest { key ->
        flow {
            val prevConsumed = lastForceHistoryEpoch.getAndUpdate { prev ->
                if (key.refreshEpoch > prev) key.refreshEpoch else prev
            }
            val shouldForceRefresh = key.refreshEpoch > prevConsumed
            emit(CurrencyHistorySectionState.Loading)
            val result = exchangeRateRepository.loadHistoricalRates(
                baseCurrency = key.sourceCurrency,
                targetCurrency = key.targetCurrency,
                range = key.range,
                forceRefresh = shouldForceRefresh,
            )
            emit(
                when (result) {
                    is HistoricalSeriesResult.Available -> CurrencyHistorySectionState.Ready(result)
                    is HistoricalSeriesResult.Unavailable -> CurrencyHistorySectionState.Unavailable(
                        reason = result.reason,
                        unsupportedPair = result.unsupportedPair,
                    )
                },
            )
        }
    }

    private val conversionInputFlow = combine(
        amountInputFlow,
        historyRangeFlow,
        isRefreshingFlow,
    ) { amount, range, refreshing ->
        Triple(amount, range, refreshing)
    }

    val uiState: StateFlow<CurrencyExchangeUiState> = combine(
        activeContextFlow,
        ratesFlow,
        historyFlow,
        conversionInputFlow,
    ) { ctx, ratesState, historyState, (amount, range, refreshing) ->
        val config = ctx.config
        val snapshot = (ratesState as? CurrencyRatesSectionState.Ready)?.snapshot

        val conversion = computeConversion(
            amountInput = amount,
            sourceCurrency = config.sourceCurrency,
            targetCurrency = config.targetCurrency,
            snapshot = snapshot,
        )
        val watchlistRows = buildWatchlistRows(
            baseCurrency = config.preferredBaseCurrency,
            watchlistCurrencies = config.watchlistCurrencies,
            snapshot = snapshot,
        )

        CurrencyExchangeUiState(
            isLoading = false,
            currencies = currencies,
            preferredBaseCurrency = config.preferredBaseCurrency,
            activeLedgerCurrency = ctx.ledgerCurrency,
            sourceCurrency = config.sourceCurrency,
            targetCurrency = config.targetCurrency,
            amountInput = amount,
            recentPairs = config.recentPairs,
            watchlistCurrencies = config.watchlistCurrencies,
            ratesState = ratesState,
            isRefreshing = refreshing,
            conversionState = conversion,
            historyRange = range,
            historyState = historyState,
            watchlistRows = watchlistRows,
            timezoneId = clockProvider.timezoneId(),
            ownerUid = ctx.ownerUid,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CurrencyExchangeUiState(
            isLoading = true,
            currencies = currencies,
            timezoneId = clockProvider.timezoneId(),
        ),
    )

    fun onAmountInputChange(newInput: String) {
        amountInputFlow.value = newInput
    }

    fun onClearAmount() {
        amountInputFlow.value = ""
    }

    fun onSelectHistoryRange(range: HistoryRange) {
        historyRangeFlow.value = range
    }

    fun refreshRates() {
        if (isRefreshingFlow.value) return
        lastAutoCheckMs = clockProvider.nowEpochMs()
        manualRefreshTrigger.value = manualRefreshTrigger.value + 1
    }

    fun refreshIfCacheExpired() {
        if (isRefreshingFlow.value) return
        val nowMs = clockProvider.nowEpochMs()
        val prev = lastAutoCheckMs
        if (prev != Long.MIN_VALUE && (nowMs - prev) in 0L until AUTO_REFRESH_CHECK_COOLDOWN_MS) {
            return
        }
        lastAutoCheckMs = nowMs
        autoCheckTrigger.value = autoCheckTrigger.value + 1
    }

    fun setPreferredBaseCurrency(code: String) {
        val clean = code.trim().uppercase()
        if (supportedCodes.isNotEmpty() && clean !in supportedCodes) return
        viewModelScope.launch {
            val (ownerUid, current) = currentOwnerAndConfig()
            val updatedWatchlist = current.watchlistCurrencies.filterNot { it == clean }
            val updated = CurrencyPreferencesConfig.sanitized(
                preferredBaseCurrency = clean,
                sourceCurrency = current.sourceCurrency,
                targetCurrency = current.targetCurrency,
                watchlistCurrencies = updatedWatchlist,
                recentPairs = current.recentPairs,
                supportedCodes = supportedCodes.takeIf { it.isNotEmpty() },
            )
            preferencesRepository.saveCurrencyConfig(ownerUid, updated)
        }
    }

    fun setSourceCurrency(code: String) {
        val clean = code.trim().uppercase()
        if (supportedCodes.isNotEmpty() && clean !in supportedCodes) return
        viewModelScope.launch {
            val (ownerUid, current) = currentOwnerAndConfig()
            val updated = current.recordPair(clean, current.targetCurrency).copy(
                sourceCurrency = clean,
            )
            preferencesRepository.saveCurrencyConfig(ownerUid, updated)
        }
    }

    fun setTargetCurrency(code: String) {
        val clean = code.trim().uppercase()
        if (supportedCodes.isNotEmpty() && clean !in supportedCodes) return
        viewModelScope.launch {
            val (ownerUid, current) = currentOwnerAndConfig()
            val updated = current.recordPair(current.sourceCurrency, clean).copy(
                targetCurrency = clean,
            )
            preferencesRepository.saveCurrencyConfig(ownerUid, updated)
        }
    }

    fun swapSourceAndTarget() {
        viewModelScope.launch {
            val (ownerUid, current) = currentOwnerAndConfig()
            val swappedFrom = current.targetCurrency
            val swappedTo = current.sourceCurrency
            val updated = current.recordPair(swappedFrom, swappedTo).copy(
                sourceCurrency = swappedFrom,
                targetCurrency = swappedTo,
            )
            preferencesRepository.saveCurrencyConfig(ownerUid, updated)
        }
    }

    fun selectRecentPair(pair: CurrencyPair) {
        if (supportedCodes.isNotEmpty() &&
            (pair.fromCode !in supportedCodes || pair.toCode !in supportedCodes)
        ) {
            return
        }
        viewModelScope.launch {
            val (ownerUid, current) = currentOwnerAndConfig()
            val updated = current.recordPair(pair.fromCode, pair.toCode)
            preferencesRepository.saveCurrencyConfig(ownerUid, updated)
        }
    }

    fun selectWatchlistComparison(quoteCode: String) {
        val clean = quoteCode.trim().uppercase()
        if (supportedCodes.isNotEmpty() && clean !in supportedCodes) return
        viewModelScope.launch {
            val (ownerUid, current) = currentOwnerAndConfig()
            val updated = current.recordPair(current.preferredBaseCurrency, clean)
            preferencesRepository.saveCurrencyConfig(ownerUid, updated)
        }
    }

    fun addWatchlistCurrency(code: String) {
        val clean = code.trim().uppercase()
        if (supportedCodes.isNotEmpty() && clean !in supportedCodes) return
        viewModelScope.launch {
            val (ownerUid, current) = currentOwnerAndConfig()
            if (clean == current.preferredBaseCurrency) return@launch
            val updatedList = (current.watchlistCurrencies + clean)
                .distinct()
                .take(CurrencyPreferencesConfig.MAX_WATCHLIST_CURRENCIES)
            val updated = current.copy(watchlistCurrencies = updatedList)
            preferencesRepository.saveCurrencyConfig(ownerUid, updated)
        }
    }

    fun removeWatchlistCurrency(code: String) {
        val clean = code.trim().uppercase()
        viewModelScope.launch {
            val (ownerUid, current) = currentOwnerAndConfig()
            val updated = current.copy(
                watchlistCurrencies = current.watchlistCurrencies.filterNot { it == clean },
            )
            preferencesRepository.saveCurrencyConfig(ownerUid, updated)
        }
    }

    private suspend fun currentOwnerAndConfig(): Pair<String?, CurrencyPreferencesConfig> {
        val authState = authSessionService.authState.first()
        val pendingTransition = authSessionService.pendingAccountTransition.first()
        val prefs = preferencesRepository.preferencesFlow.first()
        val ownerUid = resolveNavigationOwnerUid(
            authState = authState,
            pendingAccountTransition = pendingTransition,
            lastCloudAccountUid = prefs.lastCloudAccountUid,
        )
        val safe = CurrencyPreferencesConfig.sanitized(
            preferredBaseCurrency = prefs.currencyConfigFor(ownerUid).preferredBaseCurrency,
            sourceCurrency = prefs.currencyConfigFor(ownerUid).sourceCurrency,
            targetCurrency = prefs.currencyConfigFor(ownerUid).targetCurrency,
            watchlistCurrencies = prefs.currencyConfigFor(ownerUid).watchlistCurrencies,
            recentPairs = prefs.currencyConfigFor(ownerUid).recentPairs,
            supportedCodes = supportedCodes.takeIf { it.isNotEmpty() },
        )
        return ownerUid to safe
    }

    private fun computeConversion(
        amountInput: String,
        sourceCurrency: String,
        targetCurrency: String,
        snapshot: ExchangeRatesSnapshot?,
    ): ConversionOutputState {
        if (amountInput.isBlank()) {
            return ConversionOutputState.Empty
        }

        val resolvedRate = resolveEffectiveRate(
            sourceCurrency = sourceCurrency,
            targetCurrency = targetCurrency,
            snapshot = snapshot,
        ) ?: return ConversionOutputState.WaitingForRate

        val (effectiveRate, isCrossRate) = resolvedRate
        return when (
            val res = lucyCoreClient.convertMoney(
                amountInput = amountInput,
                fromCurrency = sourceCurrency,
                toCurrency = targetCurrency,
                rateDecimal = effectiveRate,
            )
        ) {
            is AppResult.Success -> {
                val data = res.data
                ConversionOutputState.Valid(
                    sourceCurrency = sourceCurrency,
                    targetCurrency = targetCurrency,
                    formattedSource = CurrencyFormatter.formatMinor(
                        minor = data.sourceAmount.minor,
                        currencyCode = sourceCurrency,
                        currencies = currencies,
                    ),
                    formattedConverted = CurrencyFormatter.formatMinor(
                        minor = data.targetAmount.minor,
                        currencyCode = targetCurrency,
                        currencies = currencies,
                    ),
                    unitRateDisplay = CurrencyFormatter.formatRateDisplay(data.rateDecimal),
                    inverseRateDisplay = CurrencyFormatter.formatRateDisplay(data.inverseRateDecimal),
                    effectiveRateDecimal = data.rateDecimal,
                    isCrossRateDerived = isCrossRate,
                )
            }
            is AppResult.Failure -> ConversionOutputState.Error(res.error.userMessage)
        }
    }

    private fun resolveEffectiveRate(
        sourceCurrency: String,
        targetCurrency: String,
        snapshot: ExchangeRatesSnapshot?,
    ): Pair<String, Boolean>? {
        if (sourceCurrency == targetCurrency) {
            return "1" to false
        }
        val activeSnapshot = snapshot ?: return null
        val snapshotBase = activeSnapshot.baseCurrency
        if (sourceCurrency == snapshotBase) {
            val direct = activeSnapshot.rateFor(targetCurrency) ?: return null
            return direct to activeSnapshot.isDerivedFromCrossRate
        }
        if (targetCurrency == snapshotBase) {
            val baseToSource = activeSnapshot.rateFor(sourceCurrency) ?: return null
            val inverseRes = lucyCoreClient.deriveCrossRate(
                baseToSourceRate = baseToSource,
                baseToTargetRate = "1",
            )
            return (inverseRes as? AppResult.Success)?.data?.let { it to true }
        }
        val baseToSource = activeSnapshot.rateFor(sourceCurrency) ?: return null
        val baseToTarget = activeSnapshot.rateFor(targetCurrency) ?: return null
        val crossRes = lucyCoreClient.deriveCrossRate(
            baseToSourceRate = baseToSource,
            baseToTargetRate = baseToTarget,
        )
        return (crossRes as? AppResult.Success)?.data?.let { it to true }
    }

    private fun buildWatchlistRows(
        baseCurrency: String,
        watchlistCurrencies: List<String>,
        snapshot: ExchangeRatesSnapshot?,
    ): List<CurrencyRateRowUi> {
        val activeSnapshot = snapshot ?: return emptyList()
        val infoMap = currencies.associateBy { it.code }
        val sampleBaseFormatted = CurrencyFormatter.formatMinor(
            minor = pow10Minor(100L, infoMap[baseCurrency]?.exponent?.toInt() ?: 2),
            currencyCode = baseCurrency,
            currencies = currencies,
        )
        return watchlistCurrencies.mapNotNull { quoteCode ->
            if (quoteCode == baseCurrency) return@mapNotNull null
            val currencyInfo = infoMap[quoteCode] ?: return@mapNotNull null
            val rate = activeSnapshot.rateFor(quoteCode) ?: return@mapNotNull null
            val sampleRes = lucyCoreClient.convertMoney(
                amountInput = "100",
                fromCurrency = baseCurrency,
                toCurrency = quoteCode,
                rateDecimal = rate,
            )
            val convertedSample = when (sampleRes) {
                is AppResult.Success -> CurrencyFormatter.formatMinor(
                    minor = sampleRes.data.targetAmount.minor,
                    currencyCode = quoteCode,
                    currencies = currencies,
                )
                is AppResult.Failure -> "—"
            }
            CurrencyRateRowUi(
                currency = currencyInfo,
                unitRateDisplay = CurrencyFormatter.formatRateDisplay(rate),
                sampleBaseFormatted = sampleBaseFormatted,
                sampleConvertedFormatted = convertedSample,
            )
        }
    }

    private fun pow10Minor(wholeUnits: Long, exponent: Int): Long {
        var result = wholeUnits
        repeat(exponent.coerceIn(0, 4)) {
            result *= 10L
        }
        return result
    }

    companion object {
        private const val AUTO_REFRESH_CHECK_COOLDOWN_MS: Long = 5L * 60L * 1000L
    }
}
