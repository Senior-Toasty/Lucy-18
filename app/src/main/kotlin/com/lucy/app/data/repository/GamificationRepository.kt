package com.lucy.app.data.repository

import androidx.room.withTransaction
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.cloud.NoOpSyncOutboxRecorder
import com.lucy.app.data.cloud.SyncOutboxRecorder
import com.lucy.app.data.local.AchievementDao
import com.lucy.app.data.local.AchievementUnlockEntity
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.CollectibleUnlockDao
import com.lucy.app.data.local.CollectibleUnlockEntity
import com.lucy.app.data.local.DailyClaimDao
import com.lucy.app.data.local.DailyClaimEntity
import com.lucy.app.data.local.GamificationActionDao
import com.lucy.app.data.local.GamificationActionEntity
import com.lucy.app.data.local.GoalDao
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.MissionClaimDao
import com.lucy.app.data.local.MissionClaimEntity
import com.lucy.app.data.local.ProfileDao
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.local.RewardLedgerDao
import com.lucy.app.data.local.StreakStateDao
import com.lucy.app.data.local.StreakStateEntity
import com.lucy.app.data.local.TransactionDao
import com.lucy.app.data.local.TransactionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import uniffi.lucy_core.AchievementCollectionDefinition
import uniffi.lucy_core.AchievementDefinition
import uniffi.lucy_core.CollectibleDefinition
import uniffi.lucy_core.ConceptLessonDefinition
import uniffi.lucy_core.DailyClaimPlan
import uniffi.lucy_core.GoalWithEntries
import uniffi.lucy_core.LessonCompletionPlan
import uniffi.lucy_core.LevelInfo
import uniffi.lucy_core.MissionClaimPlan
import uniffi.lucy_core.MissionEvaluationInput
import uniffi.lucy_core.MissionStatus
import uniffi.lucy_core.RewardEventPlan
import uniffi.lucy_core.StatsSnapshot
import uniffi.lucy_core.StreakEvaluation
import uniffi.lucy_core.StreakState
import java.util.TimeZone
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface GamificationCelebration {
    data class DailyClaim(
        val streakDay: Int,
        val baseCoins: Long,
        val baseXp: Long,
        val milestoneCoins: Long,
        val milestoneXp: Long,
        val consumedFreeze: Boolean,
    ) : GamificationCelebration

    data class LevelUp(
        val previousLevel: Int,
        val newLevel: Int,
        val newTitle: String,
        val totalXp: Long,
        val coinsAwarded: Long = 0L,
    ) : GamificationCelebration

    data class AchievementUnlocked(
        val achievement: AchievementDefinition,
    ) : GamificationCelebration

    data class GoalMilestoneReached(
        val goalId: String,
        val goalName: String,
        val milestonePercent: Int,
        val crossedPercents: List<Int>,
        val goalCurrency: String,
        val balanceMinor: Long,
        val targetMinor: Long,
    ) : GamificationCelebration

    data class MissionClaimed(
        val missionId: String,
        val missionTitle: String,
        val cadenceCode: String,
        val stepNumber: Int,
        val totalSteps: Int,
        val xpAwarded: Long,
        val coinsAwarded: Long,
    ) : GamificationCelebration

    data class LessonCompleted(
        val lessonId: String,
        val lessonTitle: String,
        val topic: String,
        val xpAwarded: Long,
        val coinsAwarded: Long,
    ) : GamificationCelebration

    data class CollectibleUnlocked(
        val collectible: CollectibleDefinition,
    ) : GamificationCelebration
}

data class DailyClaimOutcome(
    val plan: DailyClaimPlan,
    val unlockedAchievements: List<AchievementDefinition>,
    val levelUp: GamificationCelebration.LevelUp?,
)

data class GoalContributionRewardResult(
    val grantedCompletionBonus: Boolean,
    val celebrations: List<GamificationCelebration>,
)

@Singleton
class GamificationRepository @Inject constructor(
    private val db: AppDatabase,
    private val rewardLedgerDao: RewardLedgerDao,
    private val achievementDao: AchievementDao,
    private val dailyClaimDao: DailyClaimDao,
    private val streakStateDao: StreakStateDao,
    private val profileDao: ProfileDao,
    private val transactionDao: TransactionDao,
    private val goalDao: GoalDao,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
    private val syncOutboxRecorder: SyncOutboxRecorder = NoOpSyncOutboxRecorder,
) {
    private val _celebrationQueue = MutableStateFlow<List<GamificationCelebration>>(emptyList())
    val celebrationQueue: StateFlow<List<GamificationCelebration>> = _celebrationQueue.asStateFlow()

    @Volatile
    private var cachedCatalog: List<AchievementDefinition>? = null

    private val missionClaimDao: MissionClaimDao
        get() = db.missionClaimDao()

    private val gamificationActionDao: GamificationActionDao
        get() = db.gamificationActionDao()

    private val collectibleUnlockDao: CollectibleUnlockDao
        get() = db.collectibleUnlockDao()

    fun observeTotalXp(): Flow<Long> = rewardLedgerDao.observeTotalXp()

    fun observeTotalCoins(): Flow<Long> = rewardLedgerDao.observeTotalCoins()

    fun observeCoinsEarned(): Flow<Long> = rewardLedgerDao.observeCoinsEarned()

    fun observeCoinsSpent(): Flow<Long> = rewardLedgerDao.observeCoinsSpent()

    fun observeTodayTxnXp(localDate: String): Flow<Long> =
        rewardLedgerDao.observeXpEarnedOnDateBySource(localDate, SOURCE_TXN)

    fun observeTodayGoalXp(localDate: String): Flow<Long> =
        rewardLedgerDao.observeXpEarnedOnDateBySource(localDate, SOURCE_GOAL_CONTRIB)

    fun observeRecentEvents(limit: Int = 25): Flow<List<RewardEventEntity>> =
        rewardLedgerDao.observeRecentEvents(limit)

    fun observeUnlockedAchievements(): Flow<List<AchievementUnlockEntity>> =
        achievementDao.observeAll()

    fun observeStreakState(): Flow<StreakStateEntity> =
        streakStateDao.observe().map { it ?: defaultStreakEntity() }

    fun observeCompletedLessonIds(): Flow<Set<String>> =
        gamificationActionDao.observeAll().map { actions ->
            actions
                .asSequence()
                .filter { it.actionType == ACTION_LESSON_COMPLETED }
                .map { it.targetId }
                .toSet()
        }

    fun observeCollectibleUnlocks(): Flow<List<CollectibleUnlockEntity>> =
        collectibleUnlockDao.observeAll()

    fun observeUnlockedCollectibleIds(): Flow<Set<String>> =
        collectibleUnlockDao.observeUnlockedIds().map { it.toSet() }

    fun observeMissionStatuses(): Flow<List<MissionStatus>> {
        val ledgerSignals = combine(
            transactionDao.observeAll(),
            goalDao.observeGoals(),
            goalDao.observeAllEntries(),
            dailyClaimDao.observeAll(),
        ) { txns, goals, entries, dailyClaims ->
            MissionLedgerSignals(txns, goals, entries, dailyClaims)
        }
        val gamificationSignals = combine(
            missionClaimDao.observeClaimKeys(),
            gamificationActionDao.observeAll(),
            rewardLedgerDao.observeTotalXp(),
        ) { claimKeys, actions, totalXp ->
            MissionGamificationSignals(claimKeys, actions, totalXp)
        }
        return combine(ledgerSignals, gamificationSignals) { ledger, gam ->
            val todayIso = clockProvider.todayIsoLocalDate()
            val timezoneId = safeTimezoneId(clockProvider.timezoneId())
            val input = buildMissionEvaluationInputFromData(
                todayIso = todayIso,
                timezoneId = timezoneId,
                txns = ledger.txns,
                goals = ledger.goals,
                entries = ledger.entries,
                dailyClaims = ledger.dailyClaims,
                actions = gam.actions,
                totalXp = gam.totalXp,
            )
            when (val res = lucyCoreClient.evaluateMissions(input, gam.claimKeys)) {
                is AppResult.Success -> res.data
                is AppResult.Failure -> emptyList()
            }
        }
    }

    fun allAchievements(): AppResult<List<AchievementDefinition>> {
        cachedCatalog?.let { return AppResult.Success(it) }
        return when (val res = lucyCoreClient.allAchievements()) {
            is AppResult.Success -> {
                cachedCatalog = res.data
                res
            }
            is AppResult.Failure -> res
        }
    }

    fun allMissions(): AppResult<List<uniffi.lucy_core.MissionDefinition>> =
        lucyCoreClient.allMissions()

    fun allConceptLessons(): AppResult<List<ConceptLessonDefinition>> =
        lucyCoreClient.allConceptLessons()

    fun allCollections(): AppResult<List<AchievementCollectionDefinition>> =
        lucyCoreClient.allCollections()

    fun allCollectibles(): AppResult<List<CollectibleDefinition>> =
        lucyCoreClient.allCollectibles()

    fun achievementCategoryLabel(code: String): String =
        when (val res = lucyCoreClient.achievementCategoryLabel(code)) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> "General"
        }

    fun levelInfoForXp(totalXp: Long): AppResult<LevelInfo> =
        lucyCoreClient.levelInfo(totalXp)

    fun evaluateStreakForDate(
        entity: StreakStateEntity,
        todayIso: String,
    ): AppResult<StreakEvaluation> =
        lucyCoreClient.evaluateStreak(entity.toRustState(), todayIso)

    suspend fun currentStatsSnapshot(): AppResult<StatsSnapshot> =
        try {
            val todayIso = clockProvider.todayIsoLocalDate()
            val profileCurrency = profileDao.getProfile()?.currency ?: "USD"
            AppResult.Success(
                buildStatsSnapshotInTx(
                    currency = profileCurrency,
                    localDate = todayIso,
                    overrideCurrentStreak = null,
                    localHour = null,
                    txnAmountMinor = null,
                    txnIsExpense = false,
                    previousNetCashflowMinor = null,
                    newNetCashflowMinor = null,
                ),
            )
        } catch (e: GamificationBridgeException) {
            AppResult.Failure(e.appError)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to read achievement stats."))
        }

    fun enqueueCelebrations(items: List<GamificationCelebration>) {
        if (items.isEmpty()) return
        _celebrationQueue.update { current -> current + items }
    }

    fun dismissCurrentCelebration() {
        _celebrationQueue.update { current ->
            if (current.isEmpty()) emptyList() else current.drop(1)
        }
    }

    /**
     * Must be invoked inside caller's `db.withTransaction`.
     */
    suspend fun recordOnboardingBonusInTx(
        localDate: String,
        nowMs: Long,
    ): List<GamificationCelebration> {
        val plan = when (val res = lucyCoreClient.planOnboardingBonus(localDate)) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> throw GamificationBridgeException(res.error)
        }
        insertPlanIfNewInTx(plan, nowMs)
        return emptyList()
    }

    /**
     * Must be invoked inside caller's `db.withTransaction`.
     * Caller should pass [enqueueCelebrations] only after the transaction commits.
     */
    suspend fun recordTransactionRewardsInTx(
        txnId: String,
        localDate: String,
        nowMs: Long,
        currency: String,
        localHour: Int,
        isExpense: Boolean,
        amountMinor: Long,
        previousNetCashflowMinor: Long?,
        newNetCashflowMinor: Long?,
    ): List<GamificationCelebration> {
        val prevTotalXp = rewardLedgerDao.getTotalXp()
        val prevLevel = requireLevelInfo(prevTotalXp)

        val xpToday = rewardLedgerDao.getXpEarnedOnDateBySource(localDate, SOURCE_TXN)
        val plan = when (val res = lucyCoreClient.planTransactionReward(txnId, localDate, xpToday)) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> throw GamificationBridgeException(res.error)
        }
        if (plan != null) {
            insertPlanIfNewInTx(plan, nowMs)
        }

        val profileCurrency = profileDao.getProfile()?.currency ?: currency
        val sameCurrency = currency.equals(profileCurrency, ignoreCase = true)
        val settled = settleProgressionAfterMutationInTx(
            initialLevel = prevLevel,
            localDate = localDate,
            nowMs = nowMs,
        ) {
            buildStatsSnapshotInTx(
                currency = profileCurrency,
                localDate = localDate,
                overrideCurrentStreak = null,
                localHour = localHour.coerceIn(0, 23).toUByte(),
                txnAmountMinor = if (sameCurrency) amountMinor else null,
                txnIsExpense = sameCurrency && isExpense,
                previousNetCashflowMinor = if (sameCurrency) previousNetCashflowMinor else null,
                newNetCashflowMinor = if (sameCurrency) newNetCashflowMinor else null,
            )
        }

        return buildCelebrations(
            dailyClaim = null,
            prevLevel = prevLevel,
            newLevel = settled.finalLevel,
            newTotalXp = settled.finalTotalXp,
            levelUpCoinsAwarded = settled.levelUpCoinsAwarded,
            unlockedAchievements = settled.unlockedAchievements,
            unlockedCollectibles = settled.unlockedCollectibles,
        )
    }

    /**
     * Records an idempotent organized-transaction action (`categoryId` non-null and not `"cat_other"`)
     * inside caller's active database transaction.
     */
    suspend fun recordOrganizedTransactionInTx(
        txnId: String,
        nowMs: Long,
    ) {
        val actionDate = clockProvider.todayIsoLocalDate()
        val weekKey = when (val wk = lucyCoreClient.isoWeekKey(actionDate)) {
            is AppResult.Success -> wk.data
            is AppResult.Failure -> throw GamificationBridgeException(wk.error)
        }
        val entity = GamificationActionEntity(
            actionKey = "txn_org:$txnId",
            actionType = ACTION_TXN_ORGANIZED,
            targetId = txnId,
            localDate = actionDate,
            weekKey = weekKey,
            createdAtMs = nowMs,
        )
        if (gamificationActionDao.insertIgnore(entity) != -1L) {
            syncOutboxRecorder.recordGamificationActionUpsertInTx(entity, nowMs)
        }
    }

    suspend fun reconcileProgressionInTx(
        localDate: String,
        nowMs: Long,
    ): List<GamificationCelebration> {
        val prevLevel = requireLevelInfo(rewardLedgerDao.getTotalXp())
        val profileCurrency = profileDao.getProfile()?.currency ?: "USD"
        val settled = settleProgressionAfterMutationInTx(
            initialLevel = prevLevel,
            localDate = localDate,
            nowMs = nowMs,
        ) {
            buildStatsSnapshotInTx(
                currency = profileCurrency,
                localDate = localDate,
                overrideCurrentStreak = null,
                localHour = null,
                txnAmountMinor = null,
                txnIsExpense = false,
                previousNetCashflowMinor = null,
                newNetCashflowMinor = null,
            )
        }
        return buildCelebrations(
            dailyClaim = null,
            prevLevel = prevLevel,
            newLevel = settled.finalLevel,
            newTotalXp = settled.finalTotalXp,
            levelUpCoinsAwarded = settled.levelUpCoinsAwarded,
            unlockedAchievements = settled.unlockedAchievements,
            unlockedCollectibles = settled.unlockedCollectibles,
        )
    }

    suspend fun reconcileExistingCollectibles(): AppResult<List<CollectibleDefinition>> {
        val todayIso = clockProvider.todayIsoLocalDate()
        val nowMs = clockProvider.nowEpochMs()
        return try {
            var celebrationsToEmit: List<GamificationCelebration> = emptyList()
            var newlyUnlockedCollectibles: List<CollectibleDefinition> = emptyList()
            db.withTransaction {
                val prevLevel = requireLevelInfo(rewardLedgerDao.getTotalXp())
                val profileCurrency = profileDao.getProfile()?.currency ?: "USD"
                val settled = settleProgressionAfterMutationInTx(
                    initialLevel = prevLevel,
                    localDate = todayIso,
                    nowMs = nowMs,
                ) {
                    buildStatsSnapshotInTx(
                        currency = profileCurrency,
                        localDate = todayIso,
                        overrideCurrentStreak = null,
                        localHour = null,
                        txnAmountMinor = null,
                        txnIsExpense = false,
                        previousNetCashflowMinor = null,
                        newNetCashflowMinor = null,
                    )
                }
                newlyUnlockedCollectibles = settled.unlockedCollectibles
                celebrationsToEmit = buildCelebrations(
                    dailyClaim = null,
                    prevLevel = prevLevel,
                    newLevel = settled.finalLevel,
                    newTotalXp = settled.finalTotalXp,
                    levelUpCoinsAwarded = settled.levelUpCoinsAwarded,
                    unlockedAchievements = settled.unlockedAchievements,
                    unlockedCollectibles = settled.unlockedCollectibles,
                )
            }
            if (celebrationsToEmit.isNotEmpty()) {
                syncOutboxRecorder.notifyMutationCommitted()
                enqueueCelebrations(celebrationsToEmit)
            }
            AppResult.Success(newlyUnlockedCollectibles)
        } catch (e: GamificationBridgeException) {
            AppResult.Failure(e.appError)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to reconcile collectibles."))
        }
    }

    suspend fun recordGoalReviewed(goalId: String): AppResult<Unit> {
        val cleanGoalId = goalId.trim()
        if (cleanGoalId.isEmpty()) return AppResult.Success(Unit)
        val todayIso = clockProvider.todayIsoLocalDate()
        val nowMs = clockProvider.nowEpochMs()
        return try {
            var inserted = false
            db.withTransaction {
                val weekKey = when (val wk = lucyCoreClient.isoWeekKey(todayIso)) {
                    is AppResult.Success -> wk.data
                    is AppResult.Failure -> throw GamificationBridgeException(wk.error)
                }
                val actionKey = "goal_review:$cleanGoalId:$todayIso"
                val entity = GamificationActionEntity(
                    actionKey = actionKey,
                    actionType = ACTION_GOAL_REVIEWED,
                    targetId = cleanGoalId,
                    localDate = todayIso,
                    weekKey = weekKey,
                    createdAtMs = nowMs,
                )
                if (gamificationActionDao.insertIgnore(entity) != -1L) {
                    syncOutboxRecorder.recordGamificationActionUpsertInTx(entity, nowMs)
                    inserted = true
                }
            }
            if (inserted) {
                syncOutboxRecorder.notifyMutationCommitted()
            }
            AppResult.Success(Unit)
        } catch (e: GamificationBridgeException) {
            AppResult.Failure(e.appError)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to record goal review."))
        }
    }

    suspend fun completeConceptLesson(
        lessonId: String,
        selectedOptionIndex: Int,
    ): AppResult<LessonCompletionPlan> {
        val todayIso = clockProvider.todayIsoLocalDate()
        val nowMs = clockProvider.nowEpochMs()
        if (selectedOptionIndex < 0) {
            return AppResult.Failure(AppError.Validation("Select an answer option first."))
        }
        return try {
            var planOut: LessonCompletionPlan? = null
            var celebrationsToEmit: List<GamificationCelebration> = emptyList()
            db.withTransaction {
                val prevLevel = requireLevelInfo(rewardLedgerDao.getTotalXp())
                val completedLessonIds = gamificationActionDao.getCompletedLessonIds()
                val plan = when (
                    val res = lucyCoreClient.planLessonCompletion(
                        lessonId = lessonId,
                        selectedOptionIndex = selectedOptionIndex.toUInt(),
                        localDate = todayIso,
                        completedLessonIds = completedLessonIds,
                    )
                ) {
                    is AppResult.Success -> res.data
                    is AppResult.Failure -> throw GamificationBridgeException(res.error)
                }
                val actionEntity = GamificationActionEntity(
                    actionKey = plan.actionKey,
                    actionType = ACTION_LESSON_COMPLETED,
                    targetId = plan.lessonId,
                    localDate = plan.rewardEvent.localDate,
                    weekKey = plan.weekKey,
                    createdAtMs = nowMs,
                )
                if (gamificationActionDao.insertIgnore(actionEntity) == -1L) {
                    throw GamificationBridgeException(
                        AppError.FinancialRule("You have already completed this lesson and earned its reward."),
                    )
                }
                syncOutboxRecorder.recordGamificationActionUpsertInTx(actionEntity, nowMs)
                val insertedRewardId = insertPlanIfNewInTx(plan.rewardEvent, nowMs)
                    ?: throw GamificationBridgeException(
                        AppError.FinancialRule("Lesson reward has already been claimed."),
                    )
                require(insertedRewardId.isNotEmpty())

                val profileCurrency = profileDao.getProfile()?.currency ?: "USD"
                val settled = settleProgressionAfterMutationInTx(
                    initialLevel = prevLevel,
                    localDate = todayIso,
                    nowMs = nowMs,
                ) {
                    buildStatsSnapshotInTx(
                        currency = profileCurrency,
                        localDate = todayIso,
                        overrideCurrentStreak = null,
                        localHour = null,
                        txnAmountMinor = null,
                        txnIsExpense = false,
                        previousNetCashflowMinor = null,
                        newNetCashflowMinor = null,
                    )
                }

                val lessonDef = (lucyCoreClient.allConceptLessons() as? AppResult.Success)
                    ?.data
                    ?.firstOrNull { it.id == plan.lessonId }
                val lessonCeleb = GamificationCelebration.LessonCompleted(
                    lessonId = plan.lessonId,
                    lessonTitle = lessonDef?.title ?: "Concept Lesson",
                    topic = lessonDef?.topic ?: "Finance",
                    xpAwarded = plan.rewardEvent.xp,
                    coinsAwarded = plan.rewardEvent.coins,
                )
                celebrationsToEmit = buildCelebrations(
                    dailyClaim = null,
                    lessonCompleted = lessonCeleb,
                    prevLevel = prevLevel,
                    newLevel = settled.finalLevel,
                    newTotalXp = settled.finalTotalXp,
                    levelUpCoinsAwarded = settled.levelUpCoinsAwarded,
                    unlockedAchievements = settled.unlockedAchievements,
                    unlockedCollectibles = settled.unlockedCollectibles,
                )
                planOut = plan
            }
            syncOutboxRecorder.notifyMutationCommitted()
            enqueueCelebrations(celebrationsToEmit)
            AppResult.Success(planOut!!)
        } catch (e: GamificationBridgeException) {
            AppResult.Failure(e.appError)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to complete lesson."))
        }
    }

    suspend fun claimMissionStep(missionId: String): AppResult<MissionClaimPlan> {
        val todayIso = clockProvider.todayIsoLocalDate()
        val nowMs = clockProvider.nowEpochMs()
        return try {
            var claimPlanOut: MissionClaimPlan? = null
            var celebrationsToEmit: List<GamificationCelebration> = emptyList()
            db.withTransaction {
                val prevLevel = requireLevelInfo(rewardLedgerDao.getTotalXp())
                val claimedKeys = missionClaimDao.getClaimKeys()
                val input = buildMissionEvaluationInputInTx(todayIso)
                val claimPlan = when (
                    val res = lucyCoreClient.planMissionClaim(missionId, input, claimedKeys)
                ) {
                    is AppResult.Success -> res.data
                    is AppResult.Failure -> throw GamificationBridgeException(res.error)
                }

                val rewardId = insertPlanIfNewInTx(claimPlan.rewardEvent, nowMs)
                    ?: throw GamificationBridgeException(
                        AppError.FinancialRule("This mission reward step has already been claimed."),
                    )

                val claimEntity = MissionClaimEntity(
                    claimKey = claimPlan.claimKey,
                    missionId = claimPlan.missionId,
                    cadence = claimPlan.cadenceCode,
                    periodKey = claimPlan.periodKey,
                    stepIndex = claimPlan.stepIndex.toInt(),
                    rewardEventId = rewardId,
                    claimedAtMs = nowMs,
                )
                if (missionClaimDao.insertIgnore(claimEntity) == -1L) {
                    throw GamificationBridgeException(
                        AppError.FinancialRule("This mission reward step has already been claimed."),
                    )
                }
                syncOutboxRecorder.recordMissionClaimUpsertInTx(claimEntity, nowMs)

                val profileCurrency = profileDao.getProfile()?.currency ?: "USD"
                val settled = settleProgressionAfterMutationInTx(
                    initialLevel = prevLevel,
                    localDate = todayIso,
                    nowMs = nowMs,
                ) {
                    buildStatsSnapshotInTx(
                        currency = profileCurrency,
                        localDate = todayIso,
                        overrideCurrentStreak = null,
                        localHour = null,
                        txnAmountMinor = null,
                        txnIsExpense = false,
                        previousNetCashflowMinor = null,
                        newNetCashflowMinor = null,
                    )
                }

                val missionDef = (lucyCoreClient.allMissions() as? AppResult.Success)
                    ?.data
                    ?.firstOrNull { it.id == claimPlan.missionId }
                val missionCeleb = GamificationCelebration.MissionClaimed(
                    missionId = claimPlan.missionId,
                    missionTitle = missionDef?.title ?: "Mission Complete",
                    cadenceCode = claimPlan.cadenceCode,
                    stepNumber = claimPlan.stepIndex.toInt() + 1,
                    totalSteps = missionDef?.steps?.size ?: 1,
                    xpAwarded = claimPlan.rewardEvent.xp,
                    coinsAwarded = claimPlan.rewardEvent.coins,
                )
                celebrationsToEmit = buildCelebrations(
                    dailyClaim = null,
                    missionClaimed = missionCeleb,
                    prevLevel = prevLevel,
                    newLevel = settled.finalLevel,
                    newTotalXp = settled.finalTotalXp,
                    levelUpCoinsAwarded = settled.levelUpCoinsAwarded,
                    unlockedAchievements = settled.unlockedAchievements,
                    unlockedCollectibles = settled.unlockedCollectibles,
                )
                claimPlanOut = claimPlan
            }
            syncOutboxRecorder.notifyMutationCommitted()
            enqueueCelebrations(celebrationsToEmit)
            AppResult.Success(claimPlanOut!!)
        } catch (e: GamificationBridgeException) {
            AppResult.Failure(e.appError)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to claim mission reward."))
        }
    }

    /**
     * Must be invoked inside caller's `db.withTransaction` after inserting a goal.
     */
    suspend fun evaluateGoalCreationAchievementsInTx(
        localDate: String,
        nowMs: Long,
    ): List<GamificationCelebration> {
        val prevTotalXp = rewardLedgerDao.getTotalXp()
        val prevLevel = requireLevelInfo(prevTotalXp)
        val profileCurrency = profileDao.getProfile()?.currency ?: "USD"

        val settled = settleProgressionAfterMutationInTx(
            initialLevel = prevLevel,
            localDate = localDate,
            nowMs = nowMs,
        ) {
            buildStatsSnapshotInTx(
                currency = profileCurrency,
                localDate = localDate,
                overrideCurrentStreak = null,
                localHour = null,
                txnAmountMinor = null,
                txnIsExpense = false,
                previousNetCashflowMinor = null,
                newNetCashflowMinor = null,
            )
        }

        return buildCelebrations(
            dailyClaim = null,
            prevLevel = prevLevel,
            newLevel = settled.finalLevel,
            newTotalXp = settled.finalTotalXp,
            levelUpCoinsAwarded = settled.levelUpCoinsAwarded,
            unlockedAchievements = settled.unlockedAchievements,
            unlockedCollectibles = settled.unlockedCollectibles,
        )
    }

    /**
     * Must be invoked inside caller's `db.withTransaction` after inserting the contribution entry
     * and updating goal completion state.
     */
    suspend fun recordGoalContributionRewardsInTx(
        goalId: String,
        entryId: String,
        amountMinor: Long,
        goalTargetMinor: Long,
        currency: String,
        completedNow: Boolean,
        rewardAlreadyGranted: Boolean,
        localDate: String,
        nowMs: Long,
    ): GoalContributionRewardResult {
        val prevTotalXp = rewardLedgerDao.getTotalXp()
        val prevLevel = requireLevelInfo(prevTotalXp)
        val xpToday = rewardLedgerDao.getXpEarnedOnDateBySource(localDate, SOURCE_GOAL_CONTRIB)
        val completionsToday = rewardLedgerDao.getEventCountOnDateByKind(localDate, KIND_GOAL_COMPLETED)
            .coerceAtLeast(0).toUInt()

        val plans = when (
            val res = lucyCoreClient.planGoalContributionReward(
                goalId = goalId,
                entryId = entryId,
                amountMinor = amountMinor,
                goalTargetMinor = goalTargetMinor,
                currency = currency,
                completedNow = completedNow,
                rewardAlreadyGranted = rewardAlreadyGranted,
                localDate = localDate,
                xpEarnedTodayFromGoalContribs = xpToday,
                completionRewardsToday = completionsToday,
            )
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> throw GamificationBridgeException(res.error)
        }

        var grantedCompletion = false
        for (plan in plans) {
            val insertedId = insertPlanIfNewInTx(plan, nowMs)
            if (insertedId != null && plan.kind == KIND_GOAL_COMPLETED) {
                grantedCompletion = true
            }
        }

        val profileCurrency = profileDao.getProfile()?.currency ?: currency
        val settled = settleProgressionAfterMutationInTx(
            initialLevel = prevLevel,
            localDate = localDate,
            nowMs = nowMs,
        ) {
            buildStatsSnapshotInTx(
                currency = profileCurrency,
                localDate = localDate,
                overrideCurrentStreak = null,
                localHour = null,
                txnAmountMinor = null,
                txnIsExpense = false,
                previousNetCashflowMinor = null,
                newNetCashflowMinor = null,
            )
        }

        val celebrations = buildCelebrations(
            dailyClaim = null,
            prevLevel = prevLevel,
            newLevel = settled.finalLevel,
            newTotalXp = settled.finalTotalXp,
            levelUpCoinsAwarded = settled.levelUpCoinsAwarded,
            unlockedAchievements = settled.unlockedAchievements,
            unlockedCollectibles = settled.unlockedCollectibles,
        )

        return GoalContributionRewardResult(
            grantedCompletionBonus = grantedCompletion,
            celebrations = celebrations,
        )
    }

    /**
     * Evaluates goal completion bonus + achievements after goal target edits or entry edits/restores
     * that cross 100% completion without using `contributeToGoal`.
     */
    suspend fun recordGoalCompletionIfEarnedInTx(
        goalId: String,
        goalTargetMinor: Long,
        currency: String,
        completedNow: Boolean,
        rewardAlreadyGranted: Boolean,
        localDate: String,
        nowMs: Long,
    ): GoalContributionRewardResult {
        val prevTotalXp = rewardLedgerDao.getTotalXp()
        val prevLevel = requireLevelInfo(prevTotalXp)
        val completionsToday = rewardLedgerDao.getEventCountOnDateByKind(localDate, KIND_GOAL_COMPLETED)
            .coerceAtLeast(0).toUInt()
        val completionPlan = when (
            val res = lucyCoreClient.planGoalCompletionReward(
                goalId = goalId,
                targetMinor = goalTargetMinor,
                currency = currency,
                completedNow = completedNow,
                rewardAlreadyGranted = rewardAlreadyGranted,
                localDate = localDate,
                completionRewardsToday = completionsToday,
            )
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> throw GamificationBridgeException(res.error)
        }
        val grantedCompletion = if (completionPlan != null) {
            insertPlanIfNewInTx(completionPlan, nowMs) != null
        } else {
            false
        }

        val profileCurrency = profileDao.getProfile()?.currency ?: currency
        val settled = settleProgressionAfterMutationInTx(
            initialLevel = prevLevel,
            localDate = localDate,
            nowMs = nowMs,
        ) {
            buildStatsSnapshotInTx(
                currency = profileCurrency,
                localDate = localDate,
                overrideCurrentStreak = null,
                localHour = null,
                txnAmountMinor = null,
                txnIsExpense = false,
                previousNetCashflowMinor = null,
                newNetCashflowMinor = null,
            )
        }

        return GoalContributionRewardResult(
            grantedCompletionBonus = grantedCompletion,
            celebrations = buildCelebrations(
                dailyClaim = null,
                prevLevel = prevLevel,
                newLevel = settled.finalLevel,
                newTotalXp = settled.finalTotalXp,
                levelUpCoinsAwarded = settled.levelUpCoinsAwarded,
                unlockedAchievements = settled.unlockedAchievements,
                unlockedCollectibles = settled.unlockedCollectibles,
            ),
        )
    }

    /**
     * Records an idempotent goal milestone reward event planned by Rust inside an active Room transaction.
     */
    suspend fun recordGoalMilestoneRewardInTx(
        goalId: String,
        percent: Int,
        targetMinor: Long,
        currency: String,
        localDate: String,
        nowMs: Long,
    ): String? {
        val rewardedToday = rewardLedgerDao.getRewardedMilestoneCountOnDate(localDate)
            .coerceAtLeast(0).toUInt()
        val plan = when (
            val res = lucyCoreClient.planGoalMilestoneReward(
                goalId = goalId,
                percent = percent.coerceIn(0, 255).toUByte(),
                targetMinor = targetMinor,
                currency = currency,
                localDate = localDate,
                milestoneRewardsToday = rewardedToday,
            )
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> throw GamificationBridgeException(res.error)
        }
        return insertPlanIfNewInTx(plan, nowMs)
    }

    suspend fun currentLevelInfoInTx(): LevelInfo =
        requireLevelInfo(rewardLedgerDao.getTotalXp())

    suspend fun settleGoalMilestoneProgressionInTx(
        prevLevel: LevelInfo,
        currency: String,
        localDate: String,
        nowMs: Long,
    ): List<GamificationCelebration> {
        val profileCurrency = profileDao.getProfile()?.currency ?: currency
        val settled = settleProgressionAfterMutationInTx(
            initialLevel = prevLevel,
            localDate = localDate,
            nowMs = nowMs,
        ) {
            buildStatsSnapshotInTx(
                currency = profileCurrency,
                localDate = localDate,
                overrideCurrentStreak = null,
                localHour = null,
                txnAmountMinor = null,
                txnIsExpense = false,
                previousNetCashflowMinor = null,
                newNetCashflowMinor = null,
            )
        }
        return buildCelebrations(
            dailyClaim = null,
            prevLevel = prevLevel,
            newLevel = settled.finalLevel,
            newTotalXp = settled.finalTotalXp,
            levelUpCoinsAwarded = settled.levelUpCoinsAwarded,
            unlockedAchievements = settled.unlockedAchievements,
            unlockedCollectibles = settled.unlockedCollectibles,
        )
    }

    suspend fun claimDailyReward(): AppResult<DailyClaimOutcome> {
        val todayIso = clockProvider.todayIsoLocalDate()
        val nowMs = clockProvider.nowEpochMs()

        return try {
            var outcome: DailyClaimOutcome? = null
            var celebrationsToEmit: List<GamificationCelebration> = emptyList()

            db.withTransaction {
                if (dailyClaimDao.getByDate(todayIso) != null) {
                    throw GamificationBridgeException(
                        AppError.FinancialRule("Daily reward already claimed for $todayIso."),
                    )
                }

                val prevTotalXp = rewardLedgerDao.getTotalXp()
                val prevLevel = requireLevelInfo(prevTotalXp)

                val currentState = (streakStateDao.get() ?: defaultStreakEntity()).toRustState()
                val claimPlan = when (val res = lucyCoreClient.planDailyClaim(currentState, todayIso)) {
                    is AppResult.Success -> res.data
                    is AppResult.Failure -> throw GamificationBridgeException(res.error)
                }

                var primaryEventId: String? = null
                for (plan in claimPlan.rewardEvents) {
                    val insertedId = insertPlanIfNewInTx(plan, nowMs)
                    if (plan.kind == KIND_DAILY_CLAIM && insertedId != null) {
                        primaryEventId = insertedId
                    } else if (primaryEventId == null && insertedId != null) {
                        primaryEventId = insertedId
                    }
                }
                val resolvedEventId = primaryEventId
                    ?: throw GamificationBridgeException(
                        AppError.FinancialRule("Daily reward already claimed for $todayIso."),
                    )

                val dailyEntity = DailyClaimEntity(
                    localDate = todayIso,
                    streakDay = claimPlan.newStreakDay.toInt(),
                    rewardEventId = resolvedEventId,
                )
                dailyClaimDao.insert(dailyEntity)
                syncOutboxRecorder.recordDailyClaimUpsertInTx(dailyEntity, nowMs)

                val streakEntity = claimPlan.updatedState.toEntity()
                streakStateDao.upsert(streakEntity)
                syncOutboxRecorder.recordStreakStateUpsertInTx(streakEntity, nowMs)

                val profileCurrency = profileDao.getProfile()?.currency ?: "USD"
                val settled = settleProgressionAfterMutationInTx(
                    initialLevel = prevLevel,
                    localDate = todayIso,
                    nowMs = nowMs,
                ) {
                    buildStatsSnapshotInTx(
                        currency = profileCurrency,
                        localDate = todayIso,
                        overrideCurrentStreak = claimPlan.newStreakDay,
                        localHour = null,
                        txnAmountMinor = null,
                        txnIsExpense = false,
                        previousNetCashflowMinor = null,
                        newNetCashflowMinor = null,
                    )
                }

                val dailyCelebration = GamificationCelebration.DailyClaim(
                    streakDay = claimPlan.newStreakDay.toInt(),
                    baseCoins = claimPlan.baseCoins,
                    baseXp = claimPlan.baseXp,
                    milestoneCoins = claimPlan.milestoneCoins,
                    milestoneXp = claimPlan.milestoneXp,
                    consumedFreeze = claimPlan.consumedFreeze,
                )
                celebrationsToEmit = buildCelebrations(
                    dailyClaim = dailyCelebration,
                    prevLevel = prevLevel,
                    newLevel = settled.finalLevel,
                    newTotalXp = settled.finalTotalXp,
                    levelUpCoinsAwarded = settled.levelUpCoinsAwarded,
                    unlockedAchievements = settled.unlockedAchievements,
                    unlockedCollectibles = settled.unlockedCollectibles,
                )
                val levelUpCelebration = celebrationsToEmit
                    .filterIsInstance<GamificationCelebration.LevelUp>()
                    .firstOrNull()

                outcome = DailyClaimOutcome(
                    plan = claimPlan,
                    unlockedAchievements = settled.unlockedAchievements,
                    levelUp = levelUpCelebration,
                )
            }

            syncOutboxRecorder.notifyMutationCommitted()
            enqueueCelebrations(celebrationsToEmit)
            AppResult.Success(outcome!!)
        } catch (e: GamificationBridgeException) {
            AppResult.Failure(e.appError)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to claim daily reward."))
        }
    }

    private suspend fun insertPlanIfNewInTx(
        plan: RewardEventPlan,
        nowMs: Long,
    ): String? {
        val id = UUID.randomUUID().toString()
        val entity = RewardEventEntity(
            id = id,
            kind = plan.kind,
            xp = plan.xp,
            coins = plan.coins,
            sourceType = plan.sourceType,
            sourceId = plan.sourceId,
            localDate = plan.localDate,
            idempotencyKey = plan.idempotencyKey,
            createdAtMs = nowMs,
        )
        val insertedRow = rewardLedgerDao.insertRewardEvent(entity)
        return if (insertedRow != -1L) {
            syncOutboxRecorder.recordRewardEventUpsertInTx(entity, nowMs)
            id
        } else {
            null
        }
    }

    private suspend fun buildStatsSnapshotInTx(
        currency: String,
        localDate: String,
        overrideCurrentStreak: UInt?,
        localHour: UByte?,
        txnAmountMinor: Long?,
        txnIsExpense: Boolean,
        previousNetCashflowMinor: Long?,
        newNetCashflowMinor: Long?,
    ): StatsSnapshot {
        val txnsCount = transactionDao.getCount().coerceAtLeast(0L).toULong()
        val goals = goalDao.getGoals()
        val allEntries = goalDao.getAllEntries()
        val entriesByGoal = allEntries.groupBy { it.goalId }
        val sameCurrencyGoals = goals
            .filter { it.currency.equals(currency, ignoreCase = true) }
            .map { goal ->
                GoalWithEntries(
                    goal = goal.toRustState(),
                    entries = entriesByGoal[goal.id].orEmpty().map { it.toRustEntry() },
                )
            }
        val overallSavings = when (
            val sumRes = lucyCoreClient.summarizeOverallSavings(sameCurrencyGoals, currency)
        ) {
            is AppResult.Success -> sumRes.data
            is AppResult.Failure -> throw GamificationBridgeException(sumRes.error)
        }

        val streakEntity = streakStateDao.get() ?: defaultStreakEntity()
        val currentStreak = overrideCurrentStreak ?: run {
            when (val evalRes = lucyCoreClient.evaluateStreak(streakEntity.toRustState(), localDate)) {
                is AppResult.Success -> evalRes.data.effectiveCurrentStreak
                is AppResult.Failure -> 0u
            }
        }

        val goalsCompleted = goals.count { it.completedAtMs != null || it.rewardGranted }.toUInt()
        val totalXp = rewardLedgerDao.getTotalXp()
        val incomeCount = transactionDao.getIncomeCount().coerceAtLeast(0L).toULong()
        val expenseCount = transactionDao.getExpenseCount().coerceAtLeast(0L).toULong()
        val distinctTxnDays = transactionDao.getDistinctTxnDays().coerceAtLeast(0).toUInt()
        val distinctCategoriesUsed = transactionDao.getDistinctCategoriesUsed().coerceAtLeast(0).toUInt()
        val categoriesTotal = db.categoryDao().getCount().coerceAtLeast(0).toUInt()
        val contributionsCount = goalDao.getContributionCount().coerceAtLeast(0L).toULong()
        val totalIncomeMinor = transactionDao.getTotalIncomeByCurrency(currency)
        val totalExpenseMinor = transactionDao.getTotalExpenseByCurrency(currency)
        val longestStreak = maxOf(
            streakEntity.longest.coerceAtLeast(0).toUInt(),
            currentStreak,
        )
        val dailyClaimsTotal = dailyClaimDao.getCount().coerceAtLeast(0).toUInt()
        val totalCoinsEarned = rewardLedgerDao.getTotalCoinsEarned().coerceAtLeast(0L)

        return StatsSnapshot(
            currency = currency,
            transactionsCount = txnsCount,
            totalSavedActiveMinor = overallSavings.totalSavedActiveMinor,
            currentStreak = currentStreak,
            goalsCreated = goals.size.toUInt(),
            goalsCompleted = goalsCompleted,
            budgetsCreated = 0u,
            budgetMonthsUnder = 0u,
            totalXp = totalXp,
            localHour = localHour,
            txnAmountMinor = txnAmountMinor,
            txnIsExpense = txnIsExpense,
            previousNetCashflowMinor = previousNetCashflowMinor,
            newNetCashflowMinor = newNetCashflowMinor,
            incomeCount = incomeCount,
            expenseCount = expenseCount,
            distinctTxnDays = distinctTxnDays,
            distinctCategoriesUsed = distinctCategoriesUsed,
            categoriesTotal = categoriesTotal,
            contributionsCount = contributionsCount,
            totalIncomeMinor = totalIncomeMinor,
            totalExpenseMinor = totalExpenseMinor,
            longestStreak = longestStreak,
            dailyClaimsTotal = dailyClaimsTotal,
            totalCoinsEarned = totalCoinsEarned,
        )
    }

    private suspend fun evaluateAndInsertAchievementsInTx(
        snapshot: StatsSnapshot,
        nowMs: Long,
        localDate: String,
    ): List<AchievementDefinition> {
        val unlockedCodes = achievementDao.getUnlockedCodes()
        val unlockPlans = when (val res = lucyCoreClient.evaluateAchievements(snapshot, unlockedCodes)) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> throw GamificationBridgeException(res.error)
        }
        if (unlockPlans.isEmpty()) return emptyList()

        val newlyUnlocked = mutableListOf<AchievementDefinition>()
        for (plan in unlockPlans) {
            val unlockEntity = AchievementUnlockEntity(
                code = plan.achievement.code,
                unlockedAtMs = nowMs,
            )
            val row = achievementDao.insertIgnore(unlockEntity)
            if (row != -1L) {
                syncOutboxRecorder.recordAchievementUnlockUpsertInTx(unlockEntity, nowMs)
                insertPlanIfNewInTx(
                    RewardEventPlan(
                        kind = KIND_ACHIEVEMENT_UNLOCKED,
                        xp = plan.achievement.xpReward,
                        coins = plan.achievement.coinReward,
                        sourceType = SOURCE_ACHIEVEMENT,
                        sourceId = plan.achievement.code,
                        localDate = localDate,
                        idempotencyKey = plan.idempotencyKey,
                    ),
                    nowMs = nowMs,
                )
                newlyUnlocked += plan.achievement
            }
        }
        return newlyUnlocked
    }

    private fun safeTimezoneId(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed == "UTC") return "UTC"
        if (trimmed.isNotEmpty() && trimmed in TimeZone.getAvailableIDs()) return trimmed
        return TimeZone.getDefault().id
    }

    private suspend fun buildMissionEvaluationInputInTx(todayIso: String): MissionEvaluationInput {
        val timezoneId = safeTimezoneId(clockProvider.timezoneId())
        return buildMissionEvaluationInputFromData(
            todayIso = todayIso,
            timezoneId = timezoneId,
            txns = transactionDao.getAll(),
            goals = goalDao.getGoals(),
            entries = goalDao.getAllEntries(),
            dailyClaims = dailyClaimDao.getAll(),
            actions = gamificationActionDao.getAll(),
            totalXp = rewardLedgerDao.getTotalXp(),
        )
    }

    private fun buildMissionEvaluationInputFromData(
        todayIso: String,
        timezoneId: String,
        txns: List<TransactionEntity>,
        goals: List<GoalEntity>,
        entries: List<GoalEntryEntity>,
        dailyClaims: List<DailyClaimEntity>,
        actions: List<GamificationActionEntity>,
        totalXp: Long,
    ): MissionEvaluationInput {
        val weekKey = when (val wk = lucyCoreClient.isoWeekKey(todayIso)) {
            is AppResult.Success -> wk.data
            is AppResult.Failure -> "1970-W01"
        }
        val (weekStartIso, weekEndIso) = IsoDateValidator.isoWeekBounds(todayIso) ?: (todayIso to todayIso)

        val activeContributions = entries.filter { it.kind == "contribution" && it.deletedAtMs == null }
        var contribToday = 0L
        var contribWeek = 0L
        for (contrib in activeContributions) {
            val localDateStr = IsoDateValidator.epochMsToIsoDate(contrib.occurredAtMs, timezoneId)
            if (localDateStr == todayIso) contribToday++
            if (localDateStr in weekStartIso..weekEndIso) contribWeek++
        }

        val actionOrgLifetime = actions.count { it.actionType == ACTION_TXN_ORGANIZED }.toLong()
        val legacyOrgLifetime = txns.count { it.categoryId != null && it.categoryId != "cat_other" }.toLong()
        val orgToday = actions.count { it.actionType == ACTION_TXN_ORGANIZED && it.localDate == todayIso }.toLong()
        val goalsReviewedToday = actions.count { it.actionType == ACTION_GOAL_REVIEWED && it.localDate == todayIso }.toLong()
        val goalsReviewedLifetime = actions.count { it.actionType == ACTION_GOAL_REVIEWED }.toLong()
        val lessonsCompleted = actions.count { it.actionType == ACTION_LESSON_COMPLETED }.toLong()
        val distinctCategoriesUsed = txns.mapNotNull { it.categoryId }.toHashSet().size.toLong()
        val levelNow = requireLevelInfo(totalXp).level

        return MissionEvaluationInput(
            localDate = todayIso,
            weekKey = weekKey,
            transactionsCount = txns.size.toULong(),
            transactionsToday = txns.count { it.localDate == todayIso }.toULong(),
            transactionsWeek = txns.count { it.localDate in weekStartIso..weekEndIso }.toULong(),
            organizedTransactionsLifetime = maxOf(actionOrgLifetime, legacyOrgLifetime).toULong(),
            organizedTransactionsToday = orgToday.toULong(),
            goalsCreated = goals.size.toULong(),
            goalsCompleted = goals.count { it.completedAtMs != null || it.rewardGranted }.toULong(),
            goalsReviewedToday = goalsReviewedToday.toULong(),
            goalsReviewedLifetime = goalsReviewedLifetime.toULong(),
            goalContributionsLifetime = activeContributions.size.toULong(),
            goalContributionsToday = contribToday.toULong(),
            goalContributionsWeek = contribWeek.toULong(),
            dailyClaimsLifetime = dailyClaims.size.toULong(),
            dailyClaimsToday = dailyClaims.count { it.localDate == todayIso }.toULong(),
            dailyClaimsWeek = dailyClaims.count { it.localDate in weekStartIso..weekEndIso }.toULong(),
            lessonsCompletedLifetime = lessonsCompleted.toULong(),
            distinctCategoriesUsed = distinctCategoriesUsed.toULong(),
            level = levelNow,
        )
    }

    private suspend fun evaluateAndInsertCollectiblesInTx(
        currentLevel: UInt,
        localDate: String,
        nowMs: Long,
    ): List<CollectibleDefinition> {
        val unlockedBadgeCodes = achievementDao.getUnlockedCodes()
        val claimedMissionKeys = missionClaimDao.getClaimKeys()
        val existingCollectibleIds = collectibleUnlockDao.getUnlockedIds()
        val unlockPlans = when (
            val res = lucyCoreClient.evaluateCollectibles(
                unlockedBadgeCodes = unlockedBadgeCodes,
                currentLevel = currentLevel,
                claimedMissionKeys = claimedMissionKeys,
                unlockedCollectibleIds = existingCollectibleIds,
                localDate = localDate,
            )
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> throw GamificationBridgeException(res.error)
        }
        if (unlockPlans.isEmpty()) return emptyList()

        val newlyUnlocked = mutableListOf<CollectibleDefinition>()
        for (plan in unlockPlans) {
            val insertedRewardId = insertPlanIfNewInTx(plan.rewardEvent, nowMs)
            val entity = CollectibleUnlockEntity(
                collectibleId = plan.collectible.id,
                collectionId = plan.collectible.collectionId,
                sourceType = plan.collectible.sourceTypeCode,
                sourceId = plan.collectible.sourceId,
                rewardEventId = insertedRewardId,
                unlockedAtMs = nowMs,
            )
            if (collectibleUnlockDao.insertIgnore(entity) != -1L) {
                syncOutboxRecorder.recordCollectibleUnlockUpsertInTx(entity, nowMs)
                newlyUnlocked += plan.collectible
            }
        }
        return newlyUnlocked
    }

    private data class SettledProgression(
        val unlockedAchievements: List<AchievementDefinition>,
        val unlockedCollectibles: List<CollectibleDefinition>,
        val levelUpCoinsAwarded: Long,
        val finalLevel: LevelInfo,
        val finalTotalXp: Long,
    )

    private data class MissionLedgerSignals(
        val txns: List<TransactionEntity>,
        val goals: List<GoalEntity>,
        val entries: List<GoalEntryEntity>,
        val dailyClaims: List<DailyClaimEntity>,
    )

    private data class MissionGamificationSignals(
        val claimKeys: List<String>,
        val actions: List<GamificationActionEntity>,
        val totalXp: Long,
    )

    private suspend fun settleProgressionAfterMutationInTx(
        initialLevel: LevelInfo,
        localDate: String,
        nowMs: Long,
        snapshotBuilder: suspend () -> StatsSnapshot,
    ): SettledProgression {
        var currentLevel = initialLevel
        var levelCoinsAwarded = 0L
        val unlockedAll = mutableListOf<AchievementDefinition>()
        val unlockedCollectiblesAll = mutableListOf<CollectibleDefinition>()

        repeat(MAX_SETTLE_PASSES) {
            val xpNow = rewardLedgerDao.getTotalXp()
            val levelNow = requireLevelInfo(xpNow)
            if (levelNow.level > currentLevel.level) {
                val levelPlans = when (
                    val res = lucyCoreClient.planLevelUpRewards(currentLevel.level, levelNow.level, localDate)
                ) {
                    is AppResult.Success -> res.data
                    is AppResult.Failure -> throw GamificationBridgeException(res.error)
                }
                for (plan in levelPlans) {
                    if (insertPlanIfNewInTx(plan, nowMs) != null) {
                        levelCoinsAwarded += plan.coins
                    }
                }
                currentLevel = levelNow
            }

            val snapshot = snapshotBuilder()
            val newlyUnlockedAchievements = evaluateAndInsertAchievementsInTx(snapshot, nowMs, localDate)
            val newlyUnlockedCollectibles = evaluateAndInsertCollectiblesInTx(
                currentLevel = currentLevel.level,
                localDate = localDate,
                nowMs = nowMs,
            )

            unlockedAll += newlyUnlockedAchievements
            unlockedCollectiblesAll += newlyUnlockedCollectibles

            if (newlyUnlockedAchievements.isEmpty() && newlyUnlockedCollectibles.isEmpty()) {
                val finalTotalXp = rewardLedgerDao.getTotalXp()
                val finalLevel = requireLevelInfo(finalTotalXp)
                return SettledProgression(
                    unlockedAchievements = unlockedAll,
                    unlockedCollectibles = unlockedCollectiblesAll,
                    levelUpCoinsAwarded = levelCoinsAwarded,
                    finalLevel = finalLevel,
                    finalTotalXp = finalTotalXp,
                )
            }
        }

        val finalTotalXp = rewardLedgerDao.getTotalXp()
        val finalLevel = requireLevelInfo(finalTotalXp)
        return SettledProgression(
            unlockedAchievements = unlockedAll,
            unlockedCollectibles = unlockedCollectiblesAll,
            levelUpCoinsAwarded = levelCoinsAwarded,
            finalLevel = finalLevel,
            finalTotalXp = finalTotalXp,
        )
    }

    private fun requireLevelInfo(totalXp: Long): LevelInfo =
        when (val res = lucyCoreClient.levelInfo(totalXp)) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> throw GamificationBridgeException(res.error)
        }

    private fun buildCelebrations(
        dailyClaim: GamificationCelebration.DailyClaim?,
        missionClaimed: GamificationCelebration.MissionClaimed? = null,
        lessonCompleted: GamificationCelebration.LessonCompleted? = null,
        prevLevel: LevelInfo,
        newLevel: LevelInfo,
        newTotalXp: Long,
        levelUpCoinsAwarded: Long,
        unlockedAchievements: List<AchievementDefinition>,
        unlockedCollectibles: List<CollectibleDefinition> = emptyList(),
    ): List<GamificationCelebration> {
        val list = mutableListOf<GamificationCelebration>()
        if (dailyClaim != null) {
            list += dailyClaim
        }
        if (missionClaimed != null) {
            list += missionClaimed
        }
        if (lessonCompleted != null) {
            list += lessonCompleted
        }
        if (newLevel.level > prevLevel.level) {
            list += GamificationCelebration.LevelUp(
                previousLevel = prevLevel.level.toInt(),
                newLevel = newLevel.level.toInt(),
                newTitle = newLevel.title,
                totalXp = newTotalXp,
                coinsAwarded = levelUpCoinsAwarded,
            )
        }
        unlockedAchievements.forEach { badge ->
            list += GamificationCelebration.AchievementUnlocked(badge)
        }
        unlockedCollectibles.forEach { collectible ->
            list += GamificationCelebration.CollectibleUnlocked(collectible)
        }
        return list
    }

    private class GamificationBridgeException(val appError: AppError) : Exception(appError.userMessage)

    companion object {
        const val SOURCE_TXN = "txn"
        const val SOURCE_GOAL_CONTRIB = "goal_contribution"
        const val SOURCE_GOAL_MILESTONE = "goal_milestone"
        const val SOURCE_ACHIEVEMENT = "achievement"
        const val ACTION_TXN_ORGANIZED = "txn_organized"
        const val ACTION_GOAL_REVIEWED = "goal_reviewed"
        const val ACTION_LESSON_COMPLETED = "lesson_completed"
        const val KIND_DAILY_CLAIM = "daily_claim"
        const val KIND_GOAL_COMPLETED = "goal_completed"
        const val KIND_GOAL_MILESTONE = "goal_milestone"
        const val KIND_LEVEL_UP = "level_up"
        const val KIND_ACHIEVEMENT_UNLOCKED = "achievement_unlocked"
        const val TXN_DAILY_XP_CAP = 50L
        const val GOAL_CONTRIB_DAILY_XP_CAP = 45L
        private const val MAX_SETTLE_PASSES = 12

        fun defaultStreakEntity(): StreakStateEntity = StreakStateEntity(
            id = 1,
            current = 0,
            longest = 0,
            lastClaimDate = null,
            freezeAvailable = true,
            freezeRefilledOn = null,
        )
    }
}

fun StreakStateEntity.toRustState(): StreakState = StreakState(
    current = current.coerceAtLeast(0).toUInt(),
    longest = longest.coerceAtLeast(0).toUInt(),
    lastClaimDate = lastClaimDate,
    freezeAvailable = freezeAvailable,
    freezeRefilledOn = freezeRefilledOn,
)

fun StreakState.toEntity(): StreakStateEntity = StreakStateEntity(
    id = 1,
    current = current.toInt(),
    longest = longest.toInt(),
    lastClaimDate = lastClaimDate,
    freezeAvailable = freezeAvailable,
    freezeRefilledOn = freezeRefilledOn,
)
