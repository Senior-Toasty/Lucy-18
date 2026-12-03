package com.lucy.app.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucy.app.core.analytics.GoalDeadlineUrgency
import com.lucy.app.core.analytics.GoalOrganizationFilter
import com.lucy.app.core.analytics.GoalOrganizer
import com.lucy.app.core.analytics.GoalPaceEstimate
import com.lucy.app.core.analytics.GoalSortOption
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.GoalDao
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.repository.GoalMutationOutcome
import com.lucy.app.data.repository.GoalRepository
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.data.repository.toRustEntry
import com.lucy.app.data.repository.toRustState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalWithEntries
import uniffi.lucy_core.OverallSavingsSummary
import javax.inject.Inject

sealed interface GoalsUiState {
    data object Loading : GoalsUiState

    data class Ready(
        val activeCurrency: String,
        val todayIsoDate: String,
        val overallSavings: OverallSavingsSummary?,
        val activeGoals: List<GoalWithSummary>,
        val completedGoals: List<GoalWithSummary>,
        val archivedGoals: List<GoalWithSummary>,
        val currencies: List<CurrencyInfo>,
        val searchQuery: String = "",
        val filter: GoalOrganizationFilter = GoalOrganizationFilter.ALL,
        val sortOption: GoalSortOption = GoalSortOption.RECENT,
        val totalGoalsCount: Int = activeGoals.size + completedGoals.size + archivedGoals.size,
        val upcomingDeadlineGoals: List<GoalWithSummary> = emptyList(),
        val overdueCount: Int = 0,
        val dueSoonCount: Int = 0,
        val paceByGoalId: Map<String, GoalPaceEstimate> = emptyMap(),
    ) : GoalsUiState

    data class Error(val error: AppError) : GoalsUiState
}

@HiltViewModel
class GoalsViewModel @Inject constructor(
    private val goalRepository: GoalRepository,
    goalDao: GoalDao,
    profileRepository: ProfileRepository,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val filter = MutableStateFlow(GoalOrganizationFilter.ALL)
    private val sortOption = MutableStateFlow(GoalSortOption.RECENT)

    private val organizationCriteriaFlow = combine(
        searchQuery,
        filter,
        sortOption,
    ) { query, selectedFilter, selectedSort ->
        Triple(query, selectedFilter, selectedSort)
    }

    val uiState: StateFlow<GoalsUiState> = combine(
        profileRepository.observeProfile().distinctUntilChanged(),
        goalRepository.observeGoalsWithSummaries().distinctUntilChanged(),
        goalDao.observeAllEntries().distinctUntilChanged(),
        organizationCriteriaFlow,
    ) { profile, goalsRes, allEntries, (query, selectedFilter, selectedSort) ->
        val activeCurrency = profile?.currency ?: "USD"
        val currenciesRes = lucyCoreClient.supportedCurrencies()
        if (currenciesRes is AppResult.Failure) {
            return@combine GoalsUiState.Error(currenciesRes.error)
        }
        val currencies = (currenciesRes as AppResult.Success).data

        when (goalsRes) {
            is AppResult.Failure -> GoalsUiState.Error(goalsRes.error)
            is AppResult.Success -> {
                val allGoals = goalsRes.data
                val todayIso = clockProvider.todayIsoLocalDate()
                val entriesByGoal = allEntries.groupBy { it.goalId }
                val sameCurrencyGoals = allGoals
                    .filter { it.goal.currency == activeCurrency }
                    .map { item ->
                        GoalWithEntries(
                            goal = item.goal.toRustState(),
                            entries = entriesByGoal[item.goal.id].orEmpty().map { it.toRustEntry() },
                        )
                    }
                val overallSummary = when (
                    val sumRes = lucyCoreClient.summarizeOverallSavings(sameCurrencyGoals, activeCurrency)
                ) {
                    is AppResult.Success -> sumRes.data
                    is AppResult.Failure -> null
                }

                val paceByGoalId = allGoals.associate { item ->
                    item.goal.id to GoalOrganizer.evaluateDeadlineAndPace(item, todayIso)
                }
                val upcomingDeadlines = GoalOrganizer.upcomingDeadlineGoals(allGoals, todayIso)
                val overdueCount = upcomingDeadlines.count {
                    paceByGoalId[it.goal.id]?.urgency == GoalDeadlineUrgency.OVERDUE
                }
                val dueSoonCount = upcomingDeadlines.count { item ->
                    val u = paceByGoalId[item.goal.id]?.urgency
                    u == GoalDeadlineUrgency.DUE_TODAY || u == GoalDeadlineUrgency.DUE_SOON
                }

                val organized = GoalOrganizer.organizeGoals(
                    goals = allGoals,
                    query = query,
                    filter = selectedFilter,
                    sortOption = selectedSort,
                    todayIsoDate = todayIso,
                )

                GoalsUiState.Ready(
                    activeCurrency = activeCurrency,
                    todayIsoDate = todayIso,
                    overallSavings = overallSummary,
                    activeGoals = organized.filter { it.summary.status == GoalStatus.ACTIVE },
                    completedGoals = organized.filter { it.summary.status == GoalStatus.COMPLETED },
                    archivedGoals = organized.filter { it.summary.status == GoalStatus.ARCHIVED },
                    currencies = currencies,
                    searchQuery = query,
                    filter = selectedFilter,
                    sortOption = selectedSort,
                    totalGoalsCount = allGoals.size,
                    upcomingDeadlineGoals = upcomingDeadlines,
                    overdueCount = overdueCount,
                    dueSoonCount = dueSoonCount,
                    paceByGoalId = paceByGoalId,
                )
            }
        }
    }
        .catch { t ->
            emit(GoalsUiState.Error(AppError.Persistence(t.message ?: "Unable to load savings goals.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GoalsUiState.Loading,
        )

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setFilter(selected: GoalOrganizationFilter) {
        filter.value = selected
    }

    fun setSortOption(selected: GoalSortOption) {
        sortOption.value = selected
    }

    fun clearFilters() {
        searchQuery.value = ""
        filter.value = GoalOrganizationFilter.ALL
        sortOption.value = GoalSortOption.RECENT
    }

    suspend fun createGoal(
        id: String,
        name: String,
        description: String?,
        targetInput: String,
        currency: String,
        deadlineDate: String?,
        icon: String,
        colorHex: String,
    ): AppResult<GoalEntity> = goalRepository.createGoal(
        id = id,
        name = name,
        description = description,
        targetInput = targetInput,
        currency = currency,
        deadlineDate = deadlineDate,
        icon = icon,
        colorHex = colorHex,
    )

    suspend fun contribute(
        goalId: String,
        entryId: String,
        amountInput: String,
        note: String?,
    ): AppResult<GoalMutationOutcome> = goalRepository.contributeToGoal(
        goalId = goalId,
        entryId = entryId,
        amountInput = amountInput,
        note = note,
    )

    suspend fun withdraw(
        goalId: String,
        entryId: String,
        amountInput: String,
        note: String?,
    ): AppResult<GoalMutationOutcome> = goalRepository.withdrawFromGoal(
        goalId = goalId,
        entryId = entryId,
        amountInput = amountInput,
        note = note,
    )

    suspend fun restoreGoal(goalId: String): AppResult<Unit> =
        goalRepository.restoreGoal(goalId)

    suspend fun deleteGoal(goalId: String): AppResult<Unit> =
        goalRepository.deleteGoal(goalId)
}
