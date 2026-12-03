package com.lucy.app.ui.goals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.lucy.app.core.analytics.GoalOrganizer
import com.lucy.app.core.analytics.GoalPaceEstimate
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.GoalDetailModel
import com.lucy.app.data.repository.GoalMutationOutcome
import com.lucy.app.data.repository.GoalRepository
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.ui.navigation.GoalDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import uniffi.lucy_core.CurrencyInfo
import javax.inject.Inject

sealed interface GoalDetailUiState {
    data object Loading : GoalDetailUiState

    data object NotFound : GoalDetailUiState

    data class Ready(
        val detail: GoalDetailModel,
        val todayIsoDate: String,
        val timezoneId: String,
        val currencies: List<CurrencyInfo>,
        val paceEstimate: GoalPaceEstimate? = null,
    ) : GoalDetailUiState

    data class Error(val error: AppError) : GoalDetailUiState
}

@HiltViewModel
class GoalDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val goalRepository: GoalRepository,
    private val gamificationRepository: GamificationRepository,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val route: GoalDetailRoute = savedStateHandle.toRoute()
    private val goalId: String = route.goalId

    suspend fun recordGoalReview() {
        gamificationRepository.recordGoalReviewed(goalId)
    }

    val uiState: StateFlow<GoalDetailUiState> = goalRepository.observeGoalDetail(goalId)
        .map { res ->
            val currenciesRes = lucyCoreClient.supportedCurrencies()
            if (currenciesRes is AppResult.Failure) {
                return@map GoalDetailUiState.Error(currenciesRes.error)
            }
            val currencies = (currenciesRes as AppResult.Success).data

            when (res) {
                is AppResult.Failure -> GoalDetailUiState.Error(res.error)
                is AppResult.Success -> {
                    val detail = res.data
                    if (detail == null) {
                        GoalDetailUiState.NotFound
                    } else {
                        val todayIso = clockProvider.todayIsoLocalDate()
                        val paceEstimate = GoalOrganizer.evaluateDeadlineAndPace(
                            item = GoalWithSummary(
                                goal = detail.goal,
                                summary = detail.summary,
                                activeEntryCount = detail.entries.size,
                                milestones = detail.milestones,
                            ),
                            todayIsoDate = todayIso,
                        )
                        GoalDetailUiState.Ready(
                            detail = detail,
                            todayIsoDate = todayIso,
                            timezoneId = clockProvider.timezoneId(),
                            currencies = currencies,
                            paceEstimate = paceEstimate,
                        )
                    }
                }
            }
        }
        .catch { t ->
            emit(GoalDetailUiState.Error(AppError.Persistence(t.message ?: "Unable to load goal details.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GoalDetailUiState.Loading,
        )

    suspend fun updateGoal(
        name: String,
        description: String?,
        targetInput: String,
        deadlineDate: String?,
        icon: String,
        colorHex: String,
    ): AppResult<GoalEntity> = goalRepository.updateGoal(
        goalId = goalId,
        name = name,
        description = description,
        targetInput = targetInput,
        deadlineDate = deadlineDate,
        icon = icon,
        colorHex = colorHex,
    )

    suspend fun archiveGoal(): AppResult<Unit> = goalRepository.archiveGoal(goalId)

    suspend fun restoreGoal(): AppResult<Unit> = goalRepository.restoreGoal(goalId)

    suspend fun deleteGoal(): AppResult<Unit> = goalRepository.deleteGoal(goalId)

    suspend fun contribute(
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
        entryId: String,
        amountInput: String,
        note: String?,
    ): AppResult<GoalMutationOutcome> = goalRepository.withdrawFromGoal(
        goalId = goalId,
        entryId = entryId,
        amountInput = amountInput,
        note = note,
    )

    suspend fun editEntry(
        entryId: String,
        newAmountInput: String,
        newNote: String?,
    ): AppResult<GoalMutationOutcome> = goalRepository.editGoalEntry(
        goalId = goalId,
        entryId = entryId,
        newAmountInput = newAmountInput,
        newNote = newNote,
    )

    suspend fun deleteEntry(entryId: String): AppResult<GoalMutationOutcome> =
        goalRepository.deleteGoalEntry(goalId = goalId, entryId = entryId)
}
