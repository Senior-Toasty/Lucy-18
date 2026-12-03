package com.lucy.app.data.backup

import androidx.room.withTransaction
import com.lucy.app.BuildConfig
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.cloud.NoOpSyncOutboxRecorder
import com.lucy.app.data.cloud.SyncOutboxRecorder
import com.lucy.app.data.local.AchievementDao
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.CategoryDao
import com.lucy.app.data.local.CollectibleUnlockDao
import com.lucy.app.data.local.DailyClaimDao
import com.lucy.app.data.local.GamificationActionDao
import com.lucy.app.data.local.GoalDao
import com.lucy.app.data.local.GoalMilestoneDao
import com.lucy.app.data.local.MissionClaimDao
import com.lucy.app.data.local.ProfileDao
import com.lucy.app.data.local.RewardLedgerDao
import com.lucy.app.data.local.ShopInventoryDao
import com.lucy.app.data.local.StreakStateDao
import com.lucy.app.data.local.SyncDao
import com.lucy.app.data.local.TransactionDao
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class BackupRestoreOutcome(
    val preview: BackupPreview,
    val restoredPreferences: UserPreferences,
)

@Singleton
class BackupRepository @Inject constructor(
    private val db: AppDatabase,
    private val profileDao: ProfileDao,
    private val categoryDao: CategoryDao,
    private val goalDao: GoalDao,
    private val transactionDao: TransactionDao,
    private val rewardLedgerDao: RewardLedgerDao,
    private val achievementDao: AchievementDao,
    private val dailyClaimDao: DailyClaimDao,
    private val streakStateDao: StreakStateDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
    private val goalMilestoneDao: GoalMilestoneDao = db.goalMilestoneDao(),
    private val syncDao: SyncDao = db.syncDao(),
    private val syncOutboxRecorder: SyncOutboxRecorder = NoOpSyncOutboxRecorder,
    private val shopInventoryDao: ShopInventoryDao = db.shopInventoryDao(),
    private val missionClaimDao: MissionClaimDao = db.missionClaimDao(),
    private val gamificationActionDao: GamificationActionDao = db.gamificationActionDao(),
    private val collectibleUnlockDao: CollectibleUnlockDao = db.collectibleUnlockDao(),
) {
    suspend fun exportBackupJson(): AppResult<String> {
        return try {
            val prefs = preferencesRepository.preferencesFlow.first()
            val document = db.withTransaction {
                val profile = profileDao.getProfile()
                val categories = categoryDao.getAll()
                val goals = goalDao.getGoals()
                val entries = goalDao.getAllEntries()
                val milestones = goalMilestoneDao.getAll()
                val txns = transactionDao.getAll()
                val rewards = rewardLedgerDao.getAllEvents()
                val unlocks = achievementDao.getAll()
                val claims = dailyClaimDao.getAll()
                val streak = streakStateDao.get()
                val shopInventory = shopInventoryDao.getAll()
                val missionClaims = missionClaimDao.getAll()
                val actions = gamificationActionDao.getAll()
                val collectibles = collectibleUnlockDao.getAll()

                LucyBackupDocument(
                    appVersion = BuildConfig.VERSION_NAME,
                    exportedAtMs = clockProvider.nowEpochMs(),
                    timezoneId = clockProvider.timezoneId(),
                    preferences = BackupPreferences(
                        themeId = prefs.themeId,
                        appearanceMode = prefs.appearanceMode.storageValue,
                        customThemeColorHex = prefs.customThemeColorHex,
                        tutorialDone = prefs.tutorialDone,
                        motionPreference = prefs.motionPreference.storageValue,
                        soundEnabled = prefs.soundEnabled,
                        hapticsEnabled = prefs.hapticsEnabled,
                        particlesEnabled = prefs.particlesEnabled,
                        dailyReminderEnabled = prefs.dailyReminderEnabled,
                        dailyReminderHour = prefs.dailyReminderHour,
                        goalReminderEnabled = prefs.goalReminderEnabled,
                    ),
                    profile = profile?.let {
                        BackupProfile(
                            displayName = it.displayName,
                            currency = it.currency,
                            timezoneId = it.timezoneId,
                            themeId = it.themeId,
                            createdAtMs = it.createdAtMs,
                        )
                    },
                    categories = categories.map {
                        BackupCategory(
                            id = it.id,
                            name = it.name,
                            icon = it.icon,
                            color = it.color,
                            isDefault = it.isDefault,
                            sortOrder = it.sortOrder,
                        )
                    },
                    goals = goals.map {
                        BackupGoal(
                            id = it.id,
                            name = it.name,
                            description = it.description,
                            targetMinor = it.targetMinor,
                            currency = it.currency,
                            deadlineDate = it.deadlineDate,
                            icon = it.icon,
                            color = it.color,
                            archivedAtMs = it.archivedAtMs,
                            completedAtMs = it.completedAtMs,
                            rewardGranted = it.rewardGranted,
                            createdAtMs = it.createdAtMs,
                        )
                    },
                    goalEntries = entries.map {
                        BackupGoalEntry(
                            id = it.id,
                            goalId = it.goalId,
                            kind = it.kind,
                            amountMinor = it.amountMinor,
                            note = it.note,
                            occurredAtMs = it.occurredAtMs,
                            deletedAtMs = it.deletedAtMs,
                        )
                    },
                    goalMilestones = milestones.map {
                        BackupGoalMilestone(
                            id = it.id,
                            goalId = it.goalId,
                            percent = it.percent,
                            currentlyReached = it.currentlyReached,
                            rewardGranted = it.rewardGranted,
                            firstReachedAtMs = it.firstReachedAtMs,
                            lastReachedAtMs = it.lastReachedAtMs,
                            rewardEventId = it.rewardEventId,
                            updatedAtMs = it.updatedAtMs,
                        )
                    },
                    transactions = txns.map {
                        BackupTransaction(
                            id = it.id,
                            kind = it.kind,
                            amountMinor = it.amountMinor,
                            currency = it.currency,
                            categoryId = it.categoryId,
                            description = it.description,
                            notes = it.notes,
                            localDate = it.localDate,
                            timezoneId = it.timezoneId,
                            createdAtMs = it.createdAtMs,
                        )
                    },
                    rewardEvents = rewards.map {
                        BackupRewardEvent(
                            id = it.id,
                            kind = it.kind,
                            xp = it.xp,
                            coins = it.coins,
                            sourceType = it.sourceType,
                            sourceId = it.sourceId,
                            localDate = it.localDate,
                            idempotencyKey = it.idempotencyKey,
                            createdAtMs = it.createdAtMs,
                        )
                    },
                    achievementUnlocks = unlocks.map {
                        BackupAchievementUnlock(
                            code = it.code,
                            unlockedAtMs = it.unlockedAtMs,
                        )
                    },
                    dailyClaims = claims.map {
                        BackupDailyClaim(
                            localDate = it.localDate,
                            streakDay = it.streakDay,
                            rewardEventId = it.rewardEventId,
                        )
                    },
                    streakState = streak?.let {
                        BackupStreakState(
                            current = it.current,
                            longest = it.longest,
                            lastClaimDate = it.lastClaimDate,
                            freezeAvailable = it.freezeAvailable,
                            freezeRefilledOn = it.freezeRefilledOn,
                        )
                    },
                    shopInventory = shopInventory.map {
                        BackupShopInventoryItem(
                            itemId = it.itemId,
                            category = it.category,
                            priceCoins = it.priceCoins,
                            rewardEventId = it.rewardEventId,
                            purchasedAtMs = it.purchasedAtMs,
                        )
                    },
                    missionClaims = missionClaims.map {
                        BackupMissionClaim(
                            claimKey = it.claimKey,
                            missionId = it.missionId,
                            cadence = it.cadence,
                            periodKey = it.periodKey,
                            stepIndex = it.stepIndex,
                            rewardEventId = it.rewardEventId,
                            claimedAtMs = it.claimedAtMs,
                        )
                    },
                    gamificationActions = actions.map {
                        BackupGamificationAction(
                            actionKey = it.actionKey,
                            actionType = it.actionType,
                            targetId = it.targetId,
                            localDate = it.localDate,
                            weekKey = it.weekKey,
                            createdAtMs = it.createdAtMs,
                        )
                    },
                    collectibleUnlocks = collectibles.map {
                        BackupCollectibleUnlock(
                            collectibleId = it.collectibleId,
                            collectionId = it.collectionId,
                            sourceType = it.sourceType,
                            sourceId = it.sourceId,
                            rewardEventId = it.rewardEventId,
                            unlockedAtMs = it.unlockedAtMs,
                        )
                    },
                )
            }
            val encoded = withContext(Dispatchers.Default) {
                BackupSerializer.encode(document)
            }
            AppResult.Success(encoded)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to export local backup."))
        }
    }

    suspend fun inspectBackupJson(rawJson: String): AppResult<BackupPreview> {
        val supported = when (val res = lucyCoreClient.supportedCurrencies()) {
            is AppResult.Success -> res.data.map { it.code }.toSet()
            is AppResult.Failure -> return res
        }
        return when (
            val validated = withContext(Dispatchers.Default) {
                BackupSerializer.validateAndPrepareRestore(rawJson, supported)
            }
        ) {
            is AppResult.Success -> AppResult.Success(validated.data.preview)
            is AppResult.Failure -> validated
        }
    }

    suspend fun importBackupJson(rawJson: String): AppResult<BackupRestoreOutcome> {
        val supported = when (val res = lucyCoreClient.supportedCurrencies()) {
            is AppResult.Success -> res.data.map { it.code }.toSet()
            is AppResult.Failure -> return res
        }
        val validated = when (
            val parsed = withContext(Dispatchers.Default) {
                BackupSerializer.validateAndPrepareRestore(rawJson, supported)
            }
        ) {
            is AppResult.Success -> parsed.data
            is AppResult.Failure -> return parsed
        }

        val nowMs = clockProvider.nowEpochMs()
        return try {
            db.withTransaction {
                // Delete child tables before parents to satisfy foreign-key RESTRICT/CASCADE constraints
                goalMilestoneDao.deleteAll()
                goalDao.deleteAllEntries()
                goalDao.deleteAllGoals()
                transactionDao.deleteAll()
                categoryDao.deleteAll()
                rewardLedgerDao.deleteAll()
                achievementDao.deleteAll()
                dailyClaimDao.deleteAll()
                streakStateDao.deleteAll()
                shopInventoryDao.deleteAll()
                missionClaimDao.deleteAll()
                gamificationActionDao.deleteAll()
                collectibleUnlockDao.deleteAll()
                profileDao.deleteAll()
                syncDao.clearOutbox()
                syncDao.clearAllConflicts()

                if (validated.profile != null) {
                    profileDao.upsert(validated.profile)
                    syncOutboxRecorder.recordProfileUpsertInTx(validated.profile, nowMs)
                }
                if (validated.categories.isNotEmpty()) {
                    categoryDao.insertAll(validated.categories)
                    validated.categories.forEach { syncOutboxRecorder.recordCategoryUpsertInTx(it, nowMs) }
                }
                if (validated.goals.isNotEmpty()) {
                    goalDao.insertGoals(validated.goals)
                    validated.goals.forEach { syncOutboxRecorder.recordGoalUpsertInTx(it, nowMs) }
                }
                if (validated.goalEntries.isNotEmpty()) {
                    goalDao.insertEntries(validated.goalEntries)
                    validated.goalEntries.forEach { syncOutboxRecorder.recordGoalEntryUpsertInTx(it, nowMs) }
                }
                if (validated.goalMilestones.isNotEmpty()) {
                    goalMilestoneDao.upsertAll(validated.goalMilestones)
                    validated.goalMilestones.forEach { syncOutboxRecorder.recordGoalMilestoneUpsertInTx(it, nowMs) }
                }
                if (validated.transactions.isNotEmpty()) {
                    transactionDao.insertAll(validated.transactions)
                    validated.transactions.forEach { syncOutboxRecorder.recordTransactionUpsertInTx(it, nowMs) }
                }
                if (validated.rewardEvents.isNotEmpty()) {
                    rewardLedgerDao.insertAll(validated.rewardEvents)
                    validated.rewardEvents.forEach { syncOutboxRecorder.recordRewardEventUpsertInTx(it, nowMs) }
                }
                if (validated.achievementUnlocks.isNotEmpty()) {
                    achievementDao.insertAll(validated.achievementUnlocks)
                    validated.achievementUnlocks.forEach { syncOutboxRecorder.recordAchievementUnlockUpsertInTx(it, nowMs) }
                }
                if (validated.dailyClaims.isNotEmpty()) {
                    dailyClaimDao.insertAll(validated.dailyClaims)
                    validated.dailyClaims.forEach { syncOutboxRecorder.recordDailyClaimUpsertInTx(it, nowMs) }
                }
                if (validated.streakState != null) {
                    streakStateDao.upsert(validated.streakState)
                    syncOutboxRecorder.recordStreakStateUpsertInTx(validated.streakState, nowMs)
                }
                if (validated.shopInventory.isNotEmpty()) {
                    shopInventoryDao.insertAll(validated.shopInventory)
                    validated.shopInventory.forEach { syncOutboxRecorder.recordShopInventoryUpsertInTx(it, nowMs) }
                }
                if (validated.missionClaims.isNotEmpty()) {
                    missionClaimDao.insertAll(validated.missionClaims)
                    validated.missionClaims.forEach { syncOutboxRecorder.recordMissionClaimUpsertInTx(it, nowMs) }
                }
                if (validated.gamificationActions.isNotEmpty()) {
                    gamificationActionDao.insertAll(validated.gamificationActions)
                    validated.gamificationActions.forEach { syncOutboxRecorder.recordGamificationActionUpsertInTx(it, nowMs) }
                }
                if (validated.collectibleUnlocks.isNotEmpty()) {
                    collectibleUnlockDao.insertAll(validated.collectibleUnlocks)
                    validated.collectibleUnlocks.forEach { syncOutboxRecorder.recordCollectibleUnlockUpsertInTx(it, nowMs) }
                }
            }

            syncOutboxRecorder.notifyMutationCommitted()

            val currentPrefs = preferencesRepository.preferencesFlow.first()
            val targetPrefs = (validated.preferences ?: currentPrefs).copy(
                onboardingDone = validated.profile != null,
                themeId = validated.profile?.themeId ?: validated.preferences?.themeId ?: currentPrefs.themeId,
                guestNavigationConfig = currentPrefs.guestNavigationConfig,
                accountNavigationConfigs = currentPrefs.accountNavigationConfigs,
                guestDashboardConfig = currentPrefs.guestDashboardConfig,
                accountDashboardConfigs = currentPrefs.accountDashboardConfigs,
                guestCurrencyConfig = currentPrefs.guestCurrencyConfig,
                accountCurrencyConfigs = currentPrefs.accountCurrencyConfigs,
                guestThemeConfig = currentPrefs.guestThemeConfig,
                accountThemeConfigs = currentPrefs.accountThemeConfigs,
                guestMascotConfig = currentPrefs.guestMascotConfig,
                accountMascotConfigs = currentPrefs.accountMascotConfigs,
            )
            preferencesRepository.restorePreferences(targetPrefs)

            AppResult.Success(
                BackupRestoreOutcome(
                    preview = validated.preview,
                    restoredPreferences = preferencesRepository.preferencesFlow.first(),
                ),
            )
        } catch (t: Throwable) {
            AppResult.Failure(
                AppError.Persistence(t.message ?: "Unable to restore backup. Existing data was preserved."),
            )
        }
    }
}
