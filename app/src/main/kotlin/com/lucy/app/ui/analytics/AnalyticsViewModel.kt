package com.lucy.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucy.app.core.analytics.AnalyticsCalculator
import com.lucy.app.core.analytics.AnalyticsPeriod
import com.lucy.app.core.analytics.AnalyticsSnapshot
import com.lucy.app.core.analytics.FinancialCompanionBrief
import com.lucy.app.core.analytics.FinancialCompanionEngine
import com.lucy.app.core.analytics.GoalOrganizer
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.GoalDao
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.repository.CategoryRepository
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.data.repository.TransactionRepository
import com.lucy.app.data.repository.toRustEntry
import com.lucy.app.data.repository.toRustState
import com.lucy.app.di.DefaultDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import uniffi.lucy_core.CurrencyInfo
import javax.inject.Inject

sealed interface AnalyticsUiState {
    data object Loading : AnalyticsUiState

    data class Ready(
        val snapshot: AnalyticsSnapshot,
        val themeId: String,
        val currencies: List<CurrencyInfo>,
        val otherCurrencies: List<String>,
        val companionBrief: FinancialCompanionBrief? = null,
    ) : AnalyticsUiState

    data class Error(val error: AppError) : AnalyticsUiState
}

private data class AnalyticsLedgerData(
    val transactions: List<TransactionEntity>,
    val distinctCurrencies: List<String>,
    val categories: List<CategoryEntity>,
    val goals: List<GoalEntity>,
    val goalEntries: List<GoalEntryEntity>,
)

private sealed interface AnalyticsComputeResult {
    data class Ready(
        val snapshot: AnalyticsSnapshot,
        val currencies: List<CurrencyInfo>,
        val otherCurrencies: List<String>,
        val profileName: String?,
        val todayIso: String,
        val hourOfDay: Int,
        val goalSummaries: List<GoalWithSummary>,
        val upcomingDeadlineGoals: List<GoalWithSummary>,
    ) : AnalyticsComputeResult

    data class Failure(val error: AppError) : AnalyticsComputeResult
}

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    profileRepository: ProfileRepository,
    preferencesRepository: UserPreferencesRepository,
    transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
    goalDao: GoalDao,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
    @DefaultDispatcher computationDispatcher: CoroutineDispatcher,
) : ViewModel() {

    constructor(
        profileRepository: ProfileRepository,
        preferencesRepository: UserPreferencesRepository,
        transactionRepository: TransactionRepository,
        categoryRepository: CategoryRepository,
        goalDao: GoalDao,
        lucyCoreClient: LucyCoreClient,
        clockProvider: ClockProvider,
    ) : this(
        profileRepository = profileRepository,
        preferencesRepository = preferencesRepository,
        transactionRepository = transactionRepository,
        categoryRepository = categoryRepository,
        goalDao = goalDao,
        lucyCoreClient = lucyCoreClient,
        clockProvider = clockProvider,
        computationDispatcher = Dispatchers.Main.immediate,
    )

    private val selectedPeriod = MutableStateFlow(AnalyticsPeriod.THIS_MONTH)
    private val refreshTick = MutableStateFlow(0)

    private val ledgerDataFlow = combine(
        transactionRepository.observeTransactions().distinctUntilChanged(),
        transactionRepository.observeDistinctCurrencies().distinctUntilChanged(),
        categoryRepository.observeCategories().distinctUntilChanged(),
        goalDao.observeGoals().distinctUntilChanged(),
        goalDao.observeAllEntries().distinctUntilChanged(),
    ) { transactions, distinctCurrencies, categories, goals, goalEntries ->
        AnalyticsLedgerData(
            transactions = transactions,
            distinctCurrencies = distinctCurrencies,
            categories = categories,
            goals = goals,
            goalEntries = goalEntries,
        )
    }.distinctUntilChanged()

    private val computedAnalyticsFlow = combine(
        profileRepository.observeProfile().distinctUntilChanged(),
        ledgerDataFlow,
        selectedPeriod,
        refreshTick,
    ) { profile, ledger, period, _ ->
        val currenciesRes = lucyCoreClient.supportedCurrencies()
        if (currenciesRes is AppResult.Failure) {
            return@combine AnalyticsComputeResult.Failure(currenciesRes.error)
        }
        val activeCurrency = profile?.currency ?: "USD"
        val todayIso = clockProvider.todayIsoLocalDate()
        val hourOfDay = clockProvider.currentHourOfDay()
        val snapshotRes = AnalyticsCalculator.calculate(
            period = period,
            todayIso = todayIso,
            timezoneId = clockProvider.timezoneId(),
            activeCurrency = activeCurrency,
            allTransactions = ledger.transactions,
            categories = ledger.categories,
            goals = ledger.goals,
            goalEntries = ledger.goalEntries,
            lucyCoreClient = lucyCoreClient,
        )
        when (snapshotRes) {
            is AppResult.Failure -> AnalyticsComputeResult.Failure(snapshotRes.error)
            is AppResult.Success -> {
                val entriesByGoal = ledger.goalEntries.groupBy { it.goalId }
                val goalSummaries = ledger.goals.mapNotNull { goal ->
                    val entries = entriesByGoal[goal.id].orEmpty()
                    val sumRes = lucyCoreClient.summarizeGoal(
                        goal = goal.toRustState(),
                        entries = entries.map { it.toRustEntry() },
                    )
                    (sumRes as? AppResult.Success)?.data?.let { summary ->
                        GoalWithSummary(
                            goal = goal,
                            summary = summary,
                            activeEntryCount = entries.count { it.deletedAtMs == null },
                        )
                    }
                }
                val upcomingDeadlineGoals = GoalOrganizer.upcomingDeadlineGoals(
                    goals = goalSummaries,
                    todayIsoDate = todayIso,
                    limit = 5,
                )
                AnalyticsComputeResult.Ready(
                    snapshot = snapshotRes.data,
                    currencies = (currenciesRes as AppResult.Success).data,
                    otherCurrencies = ledger.distinctCurrencies.filter { it != activeCurrency },
                    profileName = profile?.displayName,
                    todayIso = todayIso,
                    hourOfDay = hourOfDay,
                    goalSummaries = goalSummaries,
                    upcomingDeadlineGoals = upcomingDeadlineGoals,
                )
            }
        }
    }.flowOn(computationDispatcher)

    private val prefsFlow = preferencesRepository.preferencesFlow
        .map { it.themeId to it.preferredName }
        .distinctUntilChanged()

    val uiState: StateFlow<AnalyticsUiState> = combine(
        computedAnalyticsFlow,
        prefsFlow,
    ) { computed, (themeId, preferredName) ->
        when (computed) {
            is AnalyticsComputeResult.Failure -> AnalyticsUiState.Error(computed.error)
            is AnalyticsComputeResult.Ready -> {
                val displayName = computed.profileName?.takeIf { it.isNotBlank() }
                    ?: preferredName.takeIf { it.isNotBlank() }
                    ?: "Friend"
                val companionBrief = FinancialCompanionEngine.buildBrief(
                    hourOfDay = computed.hourOfDay,
                    displayName = displayName,
                    todayIsoDate = computed.todayIso,
                    snapshot = computed.snapshot,
                    goals = computed.goalSummaries,
                    upcomingDeadlineGoals = computed.upcomingDeadlineGoals,
                    currencies = computed.currencies,
                    otherCurrencies = computed.otherCurrencies,
                )
                AnalyticsUiState.Ready(
                    snapshot = computed.snapshot,
                    themeId = themeId,
                    currencies = computed.currencies,
                    otherCurrencies = computed.otherCurrencies,
                    companionBrief = companionBrief,
                )
            }
        }
    }
        .catch { t ->
            emit(
                AnalyticsUiState.Error(
                    AppError.Persistence(t.message ?: "Unable to compute analytics."),
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AnalyticsUiState.Loading,
        )

    fun selectPeriod(period: AnalyticsPeriod) {
        selectedPeriod.value = period
    }

    fun retry() {
        refreshTick.value += 1
    }
}
