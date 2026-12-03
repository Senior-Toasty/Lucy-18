package com.lucy.app.data.repository

import androidx.room.withTransaction
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.cloud.NoOpSyncOutboxRecorder
import com.lucy.app.data.cloud.SyncOutboxRecorder
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.GoalDao
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.GoalMilestoneDao
import com.lucy.app.data.local.GoalMilestoneEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import uniffi.lucy_core.GoalEntry
import uniffi.lucy_core.GoalEntryKind
import uniffi.lucy_core.GoalMilestoneState
import uniffi.lucy_core.GoalState
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalSummary
import javax.inject.Inject
import javax.inject.Singleton

data class GoalWithSummary(
    val goal: GoalEntity,
    val summary: GoalSummary,
    val activeEntryCount: Int,
    val milestones: List<GoalMilestoneEntity> = emptyList(),
)

data class GoalDetailModel(
    val goal: GoalEntity,
    val summary: GoalSummary,
    val entries: List<GoalEntryEntity>,
    val milestones: List<GoalMilestoneEntity> = emptyList(),
)

data class GoalMutationOutcome(
    val summary: GoalSummary,
    val completedNow: Boolean,
)

@Singleton
class GoalRepository @Inject constructor(
    private val db: AppDatabase,
    private val goalDao: GoalDao,
    private val gamificationRepository: GamificationRepository,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
    private val goalMilestoneDao: GoalMilestoneDao = db.goalMilestoneDao(),
    private val syncOutboxRecorder: SyncOutboxRecorder = NoOpSyncOutboxRecorder,
) {
    fun observeGoalsWithSummaries(): Flow<AppResult<List<GoalWithSummary>>> =
        combine(
            goalDao.observeGoals(),
            goalDao.observeAllEntries(),
            goalMilestoneDao.observeAll(),
        ) { goals, allEntries, allMilestones ->
            val groupedEntries = allEntries.groupBy { it.goalId }
            val groupedMilestones = allMilestones.groupBy { it.goalId }
            val resultList = ArrayList<GoalWithSummary>(goals.size)
            for (goal in goals) {
                val entries = groupedEntries[goal.id].orEmpty()
                val summaryRes = lucyCoreClient.summarizeGoal(
                    goal = goal.toRustState(),
                    entries = entries.map { it.toRustEntry() },
                )
                when (summaryRes) {
                    is AppResult.Failure -> return@combine summaryRes
                    is AppResult.Success -> {
                        resultList += GoalWithSummary(
                            goal = goal,
                            summary = summaryRes.data,
                            activeEntryCount = entries.count { it.deletedAtMs == null },
                            milestones = groupedMilestones[goal.id].orEmpty().sortedBy { it.percent },
                        )
                    }
                }
            }
            AppResult.Success(resultList)
        }

    fun observeGoalDetail(goalId: String): Flow<AppResult<GoalDetailModel?>> =
        combine(
            goalDao.observeGoal(goalId),
            goalDao.observeEntriesForGoal(goalId),
            goalMilestoneDao.observeForGoal(goalId),
        ) { goal, allEntries, milestones ->
            if (goal == null) {
                return@combine AppResult.Success(null)
            }
            when (
                val summaryRes = lucyCoreClient.summarizeGoal(
                    goal = goal.toRustState(),
                    entries = allEntries.map { it.toRustEntry() },
                )
            ) {
                is AppResult.Failure -> summaryRes
                is AppResult.Success -> AppResult.Success(
                    GoalDetailModel(
                        goal = goal,
                        summary = summaryRes.data,
                        entries = allEntries.filter { it.deletedAtMs == null }
                            .sortedByDescending { it.occurredAtMs },
                        milestones = milestones.sortedBy { it.percent },
                    ),
                )
            }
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
    ): AppResult<GoalEntity> {
        val validated = when (
            val res = lucyCoreClient.validateGoalInputs(id, name, targetInput, currency)
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val cleanDescription = normalizeDescription(description)
            ?: if (!description.isNullOrBlank()) {
                return AppResult.Failure(
                    AppError.Validation("Description must be at most $MAX_DESCRIPTION_LEN characters."),
                )
            } else {
                null
            }

        val cleanDeadline = if (deadlineDate.isNullOrBlank()) {
            null
        } else {
            IsoDateValidator.normalizeAndValidate(deadlineDate)
                ?: return AppResult.Failure(
                    AppError.Validation("Deadline must be a valid YYYY-MM-DD calendar date."),
                )
        }

        val entity = GoalEntity(
            id = validated.id,
            name = validated.name,
            description = cleanDescription,
            targetMinor = validated.target.minor,
            currency = validated.target.currency,
            deadlineDate = cleanDeadline,
            icon = icon.trim().ifEmpty { "target" },
            color = colorHex.trim().ifEmpty { "#f59e0b" },
            archivedAtMs = null,
            completedAtMs = null,
            rewardGranted = false,
            createdAtMs = clockProvider.nowEpochMs(),
        )

        return try {
            val todayIso = clockProvider.todayIsoLocalDate()
            var celebrations: List<GamificationCelebration> = emptyList()
            db.withTransaction {
                if (goalDao.getGoal(entity.id) != null) {
                    throw DuplicateGoalException()
                }
                goalDao.insertGoal(entity)
                syncOutboxRecorder.recordGoalUpsertInTx(entity, entity.createdAtMs)
                evaluateAndPersistMilestonesInTx(
                    goal = entity,
                    entries = emptyList(),
                    nowMs = entity.createdAtMs,
                    localDate = todayIso,
                )
                celebrations = gamificationRepository.evaluateGoalCreationAchievementsInTx(
                    localDate = todayIso,
                    nowMs = entity.createdAtMs,
                )
            }
            syncOutboxRecorder.notifyMutationCommitted()
            gamificationRepository.enqueueCelebrations(celebrations)
            AppResult.Success(entity)
        } catch (_: DuplicateGoalException) {
            AppResult.Failure(AppError.FinancialRule("This goal already exists."))
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to create goal."))
        }
    }

    suspend fun updateGoal(
        goalId: String,
        name: String,
        description: String?,
        targetInput: String,
        deadlineDate: String?,
        icon: String,
        colorHex: String,
    ): AppResult<GoalEntity> {
        val existing = goalDao.getGoal(goalId)
            ?: return AppResult.Failure(AppError.Persistence("Goal could not be found."))

        val validated = when (
            val res = lucyCoreClient.validateGoalInputs(existing.id, name, targetInput, existing.currency)
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val cleanDescription = normalizeDescription(description)
            ?: if (!description.isNullOrBlank()) {
                return AppResult.Failure(
                    AppError.Validation("Description must be at most $MAX_DESCRIPTION_LEN characters."),
                )
            } else {
                null
            }

        val cleanDeadline = if (deadlineDate.isNullOrBlank()) {
            null
        } else {
            IsoDateValidator.normalizeAndValidate(deadlineDate)
                ?: return AppResult.Failure(
                    AppError.Validation("Deadline must be a valid YYYY-MM-DD calendar date."),
                )
        }

        val entries = goalDao.getEntriesForGoal(goalId)
        val candidate = existing.copy(
            name = validated.name,
            description = cleanDescription,
            targetMinor = validated.target.minor,
            deadlineDate = cleanDeadline,
            icon = icon.trim().ifEmpty { existing.icon },
            color = colorHex.trim().ifEmpty { existing.color },
        )

        val summary = when (
            val sumRes = lucyCoreClient.summarizeGoal(
                goal = candidate.toRustState(),
                entries = entries.map { it.toRustEntry() },
            )
        ) {
            is AppResult.Success -> sumRes.data
            is AppResult.Failure -> return sumRes
        }

        val nowMs = clockProvider.nowEpochMs()
        val todayIso = clockProvider.todayIsoLocalDate()
        val completedNow = existing.archivedAtMs == null &&
            existing.completedAtMs == null &&
            summary.status == GoalStatus.COMPLETED
        val updated = candidate.copy(
            completedAtMs = deriveCompletedAtMs(existing.completedAtMs, summary, nowMs),
        )

        return try {
            var celebrations: List<GamificationCelebration> = emptyList()
            var finalGoal = updated
            db.withTransaction {
                goalDao.updateGoal(updated)
                val rewardResult = if (existing.archivedAtMs == null) {
                    gamificationRepository.recordGoalCompletionIfEarnedInTx(
                        goalId = updated.id,
                        goalTargetMinor = updated.targetMinor,
                        currency = updated.currency,
                        completedNow = completedNow,
                        rewardAlreadyGranted = existing.rewardGranted,
                        localDate = todayIso,
                        nowMs = nowMs,
                    )
                } else {
                    GoalContributionRewardResult(false, emptyList())
                }
                finalGoal = updated.copy(
                    rewardGranted = existing.rewardGranted || rewardResult.grantedCompletionBonus,
                )
                if (finalGoal != updated) {
                    goalDao.updateGoal(finalGoal)
                }
                syncOutboxRecorder.recordGoalUpsertInTx(finalGoal, nowMs)
                val milestoneCelebrations = evaluateAndPersistMilestonesInTx(
                    goal = finalGoal,
                    entries = entries,
                    nowMs = nowMs,
                    localDate = todayIso,
                )
                celebrations = coalesceCelebrations(milestoneCelebrations + rewardResult.celebrations)
            }
            syncOutboxRecorder.notifyMutationCommitted()
            gamificationRepository.enqueueCelebrations(celebrations)
            AppResult.Success(finalGoal)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to update goal."))
        }
    }

    suspend fun archiveGoal(goalId: String): AppResult<Unit> {
        val existing = goalDao.getGoal(goalId)
            ?: return AppResult.Failure(AppError.Persistence("Goal could not be found."))
        if (existing.archivedAtMs != null) {
            return AppResult.Success(Unit)
        }
        val nowMs = clockProvider.nowEpochMs()
        val archived = existing.copy(archivedAtMs = nowMs)
        return try {
            db.withTransaction {
                goalDao.updateGoal(archived)
                syncOutboxRecorder.recordGoalUpsertInTx(archived, nowMs)
            }
            syncOutboxRecorder.notifyMutationCommitted()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to archive goal."))
        }
    }

    suspend fun restoreGoal(goalId: String): AppResult<Unit> {
        val existing = goalDao.getGoal(goalId)
            ?: return AppResult.Failure(AppError.Persistence("Goal could not be found."))
        val entries = goalDao.getEntriesForGoal(goalId)
        val unarchived = existing.copy(archivedAtMs = null)
        val summary = when (
            val sumRes = lucyCoreClient.summarizeGoal(
                goal = unarchived.toRustState(),
                entries = entries.map { it.toRustEntry() },
            )
        ) {
            is AppResult.Success -> sumRes.data
            is AppResult.Failure -> return sumRes
        }
        val nowMs = clockProvider.nowEpochMs()
        val todayIso = clockProvider.todayIsoLocalDate()
        val restored = unarchived.copy(
            completedAtMs = deriveCompletedAtMs(existing.completedAtMs, summary, nowMs),
        )
        return try {
            var celebrations: List<GamificationCelebration> = emptyList()
            db.withTransaction {
                goalDao.updateGoal(restored)
                syncOutboxRecorder.recordGoalUpsertInTx(restored, nowMs)
                celebrations = evaluateAndPersistMilestonesInTx(
                    goal = restored,
                    entries = entries,
                    nowMs = nowMs,
                    localDate = todayIso,
                )
            }
            syncOutboxRecorder.notifyMutationCommitted()
            gamificationRepository.enqueueCelebrations(celebrations)
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to restore goal."))
        }
    }

    suspend fun deleteGoal(goalId: String): AppResult<Unit> {
        val existing = goalDao.getGoal(goalId)
            ?: return AppResult.Failure(AppError.Persistence("Goal could not be found."))
        val nowMs = clockProvider.nowEpochMs()
        return try {
            db.withTransaction {
                val entries = goalDao.getEntriesForGoal(goalId)
                val milestones = goalMilestoneDao.getForGoal(goalId)
                goalMilestoneDao.deleteForGoal(goalId)
                goalDao.deleteEntriesForGoal(goalId)
                goalDao.deleteGoalById(goalId)

                for (milestone in milestones) {
                    syncOutboxRecorder.recordGoalMilestoneDeleteInTx(
                        id = milestone.id,
                        label = "${existing.name} (${milestone.percent}%)",
                        nowMs = nowMs,
                    )
                }
                for (entry in entries) {
                    syncOutboxRecorder.recordGoalEntryDeleteInTx(
                        id = entry.id,
                        label = existing.name,
                        nowMs = nowMs,
                    )
                }
                syncOutboxRecorder.recordGoalDeleteInTx(
                    id = existing.id,
                    name = existing.name,
                    nowMs = nowMs,
                )
            }
            syncOutboxRecorder.notifyMutationCommitted()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to delete goal."))
        }
    }

    suspend fun contributeToGoal(
        goalId: String,
        entryId: String,
        amountInput: String,
        note: String?,
    ): AppResult<GoalMutationOutcome> {
        val goal = goalDao.getGoal(goalId)
            ?: return AppResult.Failure(AppError.Persistence("Goal could not be found."))
        val entries = goalDao.getEntriesForGoal(goalId)
        val nowMs = clockProvider.nowEpochMs()

        val plan = when (
            val res = lucyCoreClient.planContribution(
                goal = goal.toRustState(),
                entries = entries.map { it.toRustEntry() },
                entryId = entryId,
                amountInput = amountInput,
                note = note,
                occurredAtMs = nowMs,
            )
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val addedRustEntry = plan.updatedEntries.firstOrNull { it.id == entryId }
            ?: return AppResult.Failure(AppError.Unexpected("Planned contribution entry missing."))

        val newEntity = GoalEntryEntity(
            id = addedRustEntry.id,
            goalId = goal.id,
            kind = "contribution",
            amountMinor = addedRustEntry.amountMinor,
            note = addedRustEntry.note,
            occurredAtMs = addedRustEntry.occurredAtMs,
            deletedAtMs = null,
        )

        return try {
            val todayIso = clockProvider.todayIsoLocalDate()
            var celebrations: List<GamificationCelebration> = emptyList()
            db.withTransaction {
                goalDao.insertEntry(newEntity)
                syncOutboxRecorder.recordGoalEntryUpsertInTx(newEntity, nowMs)
                val nextCompletedAt = deriveCompletedAtMs(goal.completedAtMs, plan.summary, nowMs)
                val preliminaryGoal = goal.copy(completedAtMs = nextCompletedAt)
                if (preliminaryGoal != goal) {
                    goalDao.updateGoal(preliminaryGoal)
                }
                val rewardResult = gamificationRepository.recordGoalContributionRewardsInTx(
                    goalId = goal.id,
                    entryId = newEntity.id,
                    amountMinor = newEntity.amountMinor,
                    goalTargetMinor = goal.targetMinor,
                    currency = goal.currency,
                    completedNow = plan.completedNow,
                    rewardAlreadyGranted = goal.rewardGranted,
                    localDate = todayIso,
                    nowMs = nowMs,
                )
                val finalGoal = preliminaryGoal.copy(
                    rewardGranted = goal.rewardGranted || rewardResult.grantedCompletionBonus,
                )
                if (finalGoal != preliminaryGoal) {
                    goalDao.updateGoal(finalGoal)
                }
                if (finalGoal != goal) {
                    syncOutboxRecorder.recordGoalUpsertInTx(finalGoal, nowMs)
                }
                val milestoneCelebrations = evaluateAndPersistMilestonesInTx(
                    goal = finalGoal,
                    entries = entries + newEntity,
                    nowMs = nowMs,
                    localDate = todayIso,
                )
                celebrations = coalesceCelebrations(milestoneCelebrations + rewardResult.celebrations)
            }
            syncOutboxRecorder.notifyMutationCommitted()
            gamificationRepository.enqueueCelebrations(celebrations)
            AppResult.Success(
                GoalMutationOutcome(
                    summary = plan.summary,
                    completedNow = plan.completedNow,
                ),
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to record contribution."))
        }
    }

    suspend fun withdrawFromGoal(
        goalId: String,
        entryId: String,
        amountInput: String,
        note: String?,
    ): AppResult<GoalMutationOutcome> {
        val goal = goalDao.getGoal(goalId)
            ?: return AppResult.Failure(AppError.Persistence("Goal could not be found."))
        val entries = goalDao.getEntriesForGoal(goalId)
        val nowMs = clockProvider.nowEpochMs()

        val plan = when (
            val res = lucyCoreClient.planWithdrawal(
                goal = goal.toRustState(),
                entries = entries.map { it.toRustEntry() },
                entryId = entryId,
                amountInput = amountInput,
                note = note,
                occurredAtMs = nowMs,
            )
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val addedRustEntry = plan.updatedEntries.firstOrNull { it.id == entryId }
            ?: return AppResult.Failure(AppError.Unexpected("Planned withdrawal entry missing."))

        val newEntity = GoalEntryEntity(
            id = addedRustEntry.id,
            goalId = goal.id,
            kind = "withdrawal",
            amountMinor = addedRustEntry.amountMinor,
            note = addedRustEntry.note,
            occurredAtMs = addedRustEntry.occurredAtMs,
            deletedAtMs = null,
        )

        return try {
            val todayIso = clockProvider.todayIsoLocalDate()
            db.withTransaction {
                goalDao.insertEntry(newEntity)
                syncOutboxRecorder.recordGoalEntryUpsertInTx(newEntity, nowMs)
                val updatedGoal = goal.copy(
                    completedAtMs = deriveCompletedAtMs(goal.completedAtMs, plan.summary, nowMs),
                )
                if (updatedGoal != goal) {
                    goalDao.updateGoal(updatedGoal)
                    syncOutboxRecorder.recordGoalUpsertInTx(updatedGoal, nowMs)
                }
                evaluateAndPersistMilestonesInTx(
                    goal = updatedGoal,
                    entries = entries + newEntity,
                    nowMs = nowMs,
                    localDate = todayIso,
                )
            }
            syncOutboxRecorder.notifyMutationCommitted()
            AppResult.Success(
                GoalMutationOutcome(
                    summary = plan.summary,
                    completedNow = plan.completedNow,
                ),
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to record withdrawal."))
        }
    }

    suspend fun editGoalEntry(
        goalId: String,
        entryId: String,
        newAmountInput: String,
        newNote: String?,
    ): AppResult<GoalMutationOutcome> {
        val goal = goalDao.getGoal(goalId)
            ?: return AppResult.Failure(AppError.Persistence("Goal could not be found."))
        val entries = goalDao.getEntriesForGoal(goalId)
        val existingEntry = entries.firstOrNull { it.id == entryId && it.deletedAtMs == null }
            ?: return AppResult.Failure(AppError.FinancialRule("That goal entry could not be found."))

        val plan = when (
            val res = lucyCoreClient.planEditEntry(
                goal = goal.toRustState(),
                entries = entries.map { it.toRustEntry() },
                entryId = entryId,
                newAmountInput = newAmountInput,
                newNote = newNote,
            )
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val plannedEntry = plan.updatedEntries.firstOrNull { it.id == entryId }
            ?: return AppResult.Failure(AppError.Unexpected("Planned edited entry missing."))
        val nowMs = clockProvider.nowEpochMs()
        val todayIso = clockProvider.todayIsoLocalDate()
        val editedEntry = existingEntry.copy(
            amountMinor = plannedEntry.amountMinor,
            note = plannedEntry.note,
        )
        val updatedEntriesList = entries.map { if (it.id == entryId) editedEntry else it }

        return try {
            var celebrations: List<GamificationCelebration> = emptyList()
            db.withTransaction {
                goalDao.updateEntry(editedEntry)
                syncOutboxRecorder.recordGoalEntryUpsertInTx(editedEntry, nowMs)
                val preliminaryGoal = goal.copy(
                    completedAtMs = deriveCompletedAtMs(goal.completedAtMs, plan.summary, nowMs),
                )
                val rewardResult = gamificationRepository.recordGoalCompletionIfEarnedInTx(
                    goalId = goal.id,
                    goalTargetMinor = goal.targetMinor,
                    currency = goal.currency,
                    completedNow = plan.completedNow,
                    rewardAlreadyGranted = goal.rewardGranted,
                    localDate = todayIso,
                    nowMs = nowMs,
                )
                val finalGoal = preliminaryGoal.copy(
                    rewardGranted = goal.rewardGranted || rewardResult.grantedCompletionBonus,
                )
                if (finalGoal != goal) {
                    goalDao.updateGoal(finalGoal)
                    syncOutboxRecorder.recordGoalUpsertInTx(finalGoal, nowMs)
                }
                val milestoneCelebrations = evaluateAndPersistMilestonesInTx(
                    goal = finalGoal,
                    entries = updatedEntriesList,
                    nowMs = nowMs,
                    localDate = todayIso,
                )
                celebrations = coalesceCelebrations(milestoneCelebrations + rewardResult.celebrations)
            }
            syncOutboxRecorder.notifyMutationCommitted()
            gamificationRepository.enqueueCelebrations(celebrations)
            AppResult.Success(
                GoalMutationOutcome(
                    summary = plan.summary,
                    completedNow = plan.completedNow,
                ),
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to update goal entry."))
        }
    }

    suspend fun deleteGoalEntry(
        goalId: String,
        entryId: String,
    ): AppResult<GoalMutationOutcome> {
        val goal = goalDao.getGoal(goalId)
            ?: return AppResult.Failure(AppError.Persistence("Goal could not be found."))
        val entries = goalDao.getEntriesForGoal(goalId)
        val targetEntry = entries.firstOrNull { it.id == entryId && it.deletedAtMs == null }
            ?: return AppResult.Failure(AppError.FinancialRule("That goal entry could not be found."))

        val plan = when (
            val res = lucyCoreClient.planDeleteEntry(
                goal = goal.toRustState(),
                entries = entries.map { it.toRustEntry() },
                entryId = entryId,
            )
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val nowMs = clockProvider.nowEpochMs()
        val todayIso = clockProvider.todayIsoLocalDate()
        val softDeletedEntry = targetEntry.copy(deletedAtMs = nowMs)
        val updatedEntriesList = entries.map { if (it.id == entryId) softDeletedEntry else it }

        return try {
            var celebrations: List<GamificationCelebration> = emptyList()
            db.withTransaction {
                goalDao.softDeleteEntry(entryId = entryId, deletedAtMs = nowMs)
                syncOutboxRecorder.recordGoalEntryUpsertInTx(softDeletedEntry, nowMs)
                val preliminaryGoal = goal.copy(
                    completedAtMs = deriveCompletedAtMs(goal.completedAtMs, plan.summary, nowMs),
                )
                val rewardResult = gamificationRepository.recordGoalCompletionIfEarnedInTx(
                    goalId = goal.id,
                    goalTargetMinor = goal.targetMinor,
                    currency = goal.currency,
                    completedNow = plan.completedNow,
                    rewardAlreadyGranted = goal.rewardGranted,
                    localDate = todayIso,
                    nowMs = nowMs,
                )
                val finalGoal = preliminaryGoal.copy(
                    rewardGranted = goal.rewardGranted || rewardResult.grantedCompletionBonus,
                )
                if (finalGoal != goal) {
                    goalDao.updateGoal(finalGoal)
                    syncOutboxRecorder.recordGoalUpsertInTx(finalGoal, nowMs)
                }
                val milestoneCelebrations = evaluateAndPersistMilestonesInTx(
                    goal = finalGoal,
                    entries = updatedEntriesList,
                    nowMs = nowMs,
                    localDate = todayIso,
                )
                celebrations = coalesceCelebrations(milestoneCelebrations + rewardResult.celebrations)
            }
            syncOutboxRecorder.notifyMutationCommitted()
            gamificationRepository.enqueueCelebrations(celebrations)
            AppResult.Success(
                GoalMutationOutcome(
                    summary = plan.summary,
                    completedNow = plan.completedNow,
                ),
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to delete goal entry."))
        }
    }

    private suspend fun evaluateAndPersistMilestonesInTx(
        goal: GoalEntity,
        entries: List<GoalEntryEntity>,
        nowMs: Long,
        localDate: String,
    ): List<GamificationCelebration> {
        val existingEntities = goalMilestoneDao.getForGoal(goal.id)
        val existingByPct = existingEntities.associateBy { it.percent }
        val existingStates = existingEntities.map {
            GoalMilestoneState(
                percent = it.percent.coerceIn(0, 255).toUByte(),
                currentlyReached = it.currentlyReached,
                rewardGranted = it.rewardGranted,
                firstReachedAtMs = it.firstReachedAtMs,
                lastReachedAtMs = it.lastReachedAtMs,
            )
        }
        val plan = when (
            val res = lucyCoreClient.evaluateGoalMilestones(
                goal = goal.toRustState(),
                entries = entries.map { it.toRustEntry() },
                existingStates = existingStates,
                nowMs = nowMs,
            )
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> throw IllegalStateException(res.error.userMessage)
        }

        val prevLevel = gamificationRepository.currentLevelInfoInTx()
        var anyNewMilestoneReward = false
        for (delta in plan.milestones) {
            val pct = delta.percent.toInt()
            val prev = existingByPct[pct]
            val rewardEventId = if (delta.newlyReached) {
                val insertedId = gamificationRepository.recordGoalMilestoneRewardInTx(
                    goalId = goal.id,
                    percent = pct,
                    targetMinor = goal.targetMinor,
                    currency = goal.currency,
                    localDate = localDate,
                    nowMs = nowMs,
                )
                if (insertedId != null) {
                    anyNewMilestoneReward = true
                }
                insertedId ?: prev?.rewardEventId
            } else {
                prev?.rewardEventId
            }

            val changed = prev == null ||
                prev.currentlyReached != delta.currentlyReached ||
                prev.rewardGranted != delta.rewardGranted ||
                prev.firstReachedAtMs != delta.firstReachedAtMs ||
                prev.lastReachedAtMs != delta.lastReachedAtMs ||
                prev.rewardEventId != rewardEventId

            if (changed) {
                val updatedEntity = GoalMilestoneEntity(
                    id = prev?.id ?: "${goal.id}:$pct",
                    goalId = goal.id,
                    percent = pct,
                    currentlyReached = delta.currentlyReached,
                    rewardGranted = delta.rewardGranted,
                    firstReachedAtMs = delta.firstReachedAtMs,
                    lastReachedAtMs = delta.lastReachedAtMs,
                    rewardEventId = rewardEventId,
                    updatedAtMs = nowMs,
                )
                goalMilestoneDao.upsert(updatedEntity)
                syncOutboxRecorder.recordGoalMilestoneUpsertInTx(updatedEntity, nowMs)
            }
        }

        val progressionCelebrations = if (anyNewMilestoneReward) {
            gamificationRepository.settleGoalMilestoneProgressionInTx(
                prevLevel = prevLevel,
                currency = goal.currency,
                localDate = localDate,
                nowMs = nowMs,
            )
        } else {
            emptyList()
        }

        if (plan.newlyReachedPercents.isEmpty()) {
            return progressionCelebrations
        }
        val crossed = plan.newlyReachedPercents.map { it.toInt() }.sorted()
        return listOf(
            GamificationCelebration.GoalMilestoneReached(
                goalId = goal.id,
                goalName = goal.name,
                milestonePercent = crossed.max(),
                crossedPercents = crossed,
                goalCurrency = goal.currency,
                balanceMinor = plan.summary.balanceMinor,
                targetMinor = goal.targetMinor,
            ),
        ) + progressionCelebrations
    }

    private fun coalesceCelebrations(items: List<GamificationCelebration>): List<GamificationCelebration> {
        val levelUps = items.filterIsInstance<GamificationCelebration.LevelUp>()
        if (levelUps.size <= 1) return items
        val merged = GamificationCelebration.LevelUp(
            previousLevel = levelUps.first().previousLevel,
            newLevel = levelUps.last().newLevel,
            newTitle = levelUps.last().newTitle,
            totalXp = levelUps.last().totalXp,
            coinsAwarded = levelUps.sumOf { it.coinsAwarded },
        )
        var emittedMerged = false
        return buildList {
            for (item in items) {
                if (item is GamificationCelebration.LevelUp) {
                    if (!emittedMerged) {
                        add(merged)
                        emittedMerged = true
                    }
                } else {
                    add(item)
                }
            }
        }
    }

    private fun deriveCompletedAtMs(
        previousCompletedAtMs: Long?,
        summary: GoalSummary,
        nowMs: Long,
    ): Long? =
        if (summary.balanceMinor >= summary.targetMinor) {
            previousCompletedAtMs ?: nowMs
        } else {
            null
        }

    private fun normalizeDescription(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (trimmed.length <= MAX_DESCRIPTION_LEN) trimmed else null
    }

    private class DuplicateGoalException : Exception()

    private companion object {
        const val MAX_DESCRIPTION_LEN = 300
    }
}

fun GoalEntity.toRustState(): GoalState = GoalState(
    id = id,
    name = name,
    targetMinor = targetMinor,
    currency = currency,
    archivedAtMs = archivedAtMs,
    rewardGranted = rewardGranted,
)

fun GoalEntryEntity.toRustEntry(): GoalEntry = GoalEntry(
    id = id,
    goalId = goalId,
    kind = if (kind == "withdrawal") GoalEntryKind.WITHDRAWAL else GoalEntryKind.CONTRIBUTION,
    amountMinor = amountMinor,
    note = note,
    occurredAtMs = occurredAtMs,
    deleted = deletedAtMs != null,
)
