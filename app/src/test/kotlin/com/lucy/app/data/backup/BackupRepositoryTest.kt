package com.lucy.app.data.backup

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AchievementUnlockEntity
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.CollectibleUnlockEntity
import com.lucy.app.data.local.DailyClaimEntity
import com.lucy.app.data.local.GamificationActionEntity
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.MissionClaimEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.local.StreakStateEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.MotionPreference
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupRepositoryTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var repo: BackupRepository

    private val fixedClock = object : ClockProvider {
        override fun nowEpochMs(): Long = 1_764_590_400_000L
        override fun todayIsoLocalDate(): String = "2026-12-01"
        override fun timezoneId(): String = "Asia/Tokyo"
        override fun currentHourOfDay(): Int = 10
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(
                scope = TestScope(UnconfinedTestDispatcher()),
                produceFile = { tmpFolder.newFile("backup_prefs.preferences_pb") },
            ),
        )
        repo = BackupRepository(
            db = db,
            profileDao = db.profileDao(),
            categoryDao = db.categoryDao(),
            goalDao = db.goalDao(),
            transactionDao = db.transactionDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            preferencesRepository = prefsRepo,
            lucyCoreClient = FakeGamificationCoreClient(),
            clockProvider = fixedClock,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun losslessRoundTripPreservesAllNineTablesZeroDecimalCurrenciesAndPreferences() = runTest {
        val profile = ProfileEntity(
            id = 1,
            displayName = "Aiko",
            currency = "JPY",
            timezoneId = "Asia/Tokyo",
            themeId = "sakura-blossom",
            createdAtMs = 1_700_000_000_000L,
        )
        val customCat = CategoryEntity(
            id = "cat_matcha",
            name = "Matcha",
            icon = "🍵",
            color = "#10b981",
            isDefault = false,
            sortOrder = 99,
        )
        val goal = GoalEntity(
            id = "goal_trip",
            name = "Kyoto Trip",
            description = "Spring rail & stay",
            targetMinor = 50_000L, // ¥50,000 (0-decimal JPY)
            currency = "JPY",
            deadlineDate = "2026-12-20",
            icon = "plane",
            color = "#3b82f6",
            archivedAtMs = null,
            completedAtMs = null,
            rewardGranted = false,
            createdAtMs = 1_700_000_100_000L,
        )
        val contrib = GoalEntryEntity(
            id = "ge_1",
            goalId = "goal_trip",
            kind = "contribution",
            amountMinor = 20_000L,
            note = "Bonus allocation",
            occurredAtMs = 1_700_000_200_000L,
            deletedAtMs = null,
        )
        val withdrawal = GoalEntryEntity(
            id = "ge_2",
            goalId = "goal_trip",
            kind = "withdrawal",
            amountMinor = 5_000L,
            note = "Ticket deposit",
            occurredAtMs = 1_700_000_300_000L,
            deletedAtMs = null,
        )
        val txn = TransactionEntity(
            id = "txn_1",
            kind = "expense",
            amountMinor = 650L,
            currency = "JPY",
            categoryId = "cat_matcha",
            description = "Iced matcha",
            notes = "Kyoto station",
            localDate = "2026-12-01",
            timezoneId = "Asia/Tokyo",
            createdAtMs = 1_700_000_400_000L,
        )
        val reward = RewardEventEntity(
            id = "rew_1",
            kind = "daily_claim",
            xp = 30L,
            coins = 15L,
            sourceType = "daily_claim",
            sourceId = "2026-12-01",
            localDate = "2026-12-01",
            idempotencyKey = "daily_claim:2026-12-01",
            createdAtMs = 1_700_000_500_000L,
        )
        val unlock = AchievementUnlockEntity(
            code = "first_step",
            unlockedAtMs = 1_700_000_600_000L,
        )
        val claim = DailyClaimEntity(
            localDate = "2026-12-01",
            streakDay = 2,
            rewardEventId = "rew_1",
        )
        val streak = StreakStateEntity(
            id = 1,
            current = 2,
            longest = 5,
            lastClaimDate = "2026-12-01",
            freezeAvailable = false,
            freezeRefilledOn = "2026-12-07",
        )
        val prefs = UserPreferences(
            onboardingDone = true,
            themeId = "sakura-blossom",
            appearanceMode = AppearanceMode.DARK,
            customThemeColorHex = "#E95D8D",
            tutorialDone = true,
            motionPreference = MotionPreference.REDUCED,
            soundEnabled = false,
            hapticsEnabled = true,
            particlesEnabled = false,
            dailyReminderEnabled = true,
            dailyReminderHour = 21,
            goalReminderEnabled = true,
        )

        val missionReward = RewardEventEntity(
            id = "rew_mission_1",
            kind = "mission_claim",
            xp = 40L,
            coins = 25L,
            sourceType = "mission_intro",
            sourceId = "intro_first_entry",
            localDate = "2026-12-01",
            idempotencyKey = "mission_claim:intro_first_entry:lifetime:0",
            createdAtMs = 1_700_000_700_000L,
        )
        val missionClaim = MissionClaimEntity(
            claimKey = "intro_first_entry:lifetime:0",
            missionId = "intro_first_entry",
            cadence = "INTRO",
            periodKey = "lifetime",
            stepIndex = 0,
            rewardEventId = "rew_mission_1",
            claimedAtMs = 1_700_000_700_000L,
        )
        val gamificationAction = GamificationActionEntity(
            actionKey = "lesson:lesson_50_30_20",
            actionType = "lesson_completed",
            targetId = "lesson_50_30_20",
            localDate = "2026-12-01",
            weekKey = "2026-W49",
            createdAtMs = 1_700_000_750_000L,
        )
        val collectibleReward = RewardEventEntity(
            id = "rew_col_1",
            kind = "collectible_unlocked",
            xp = 50L,
            coins = 25L,
            sourceType = "collection",
            sourceId = "col_starter_compass",
            localDate = "2026-12-01",
            idempotencyKey = "collectible:col_starter_compass",
            createdAtMs = 1_700_000_800_000L,
        )
        val collectibleUnlock = CollectibleUnlockEntity(
            collectibleId = "col_starter_compass",
            collectionId = "col_starter_essentials",
            sourceType = "collection",
            sourceId = "col_starter_essentials",
            rewardEventId = "rew_col_1",
            unlockedAtMs = 1_700_000_800_000L,
        )

        db.profileDao().upsert(profile)
        db.categoryDao().insert(customCat)
        db.goalDao().insertGoal(goal)
        db.goalDao().insertEntry(contrib)
        db.goalDao().insertEntry(withdrawal)
        db.transactionDao().insert(txn)
        db.rewardLedgerDao().insertRewardEvent(reward)
        db.rewardLedgerDao().insertRewardEvent(missionReward)
        db.rewardLedgerDao().insertRewardEvent(collectibleReward)
        db.achievementDao().insertIgnore(unlock)
        db.dailyClaimDao().insert(claim)
        db.streakStateDao().upsert(streak)
        db.missionClaimDao().insertIgnore(missionClaim)
        db.gamificationActionDao().insertIgnore(gamificationAction)
        db.collectibleUnlockDao().insertIgnore(collectibleUnlock)
        prefsRepo.restorePreferences(prefs)

        val exportRes = repo.exportBackupJson()
        assertTrue(exportRes is AppResult.Success)
        val json = (exportRes as AppResult.Success).data

        // Mutate database and preferences to completely different values before restore
        db.goalDao().deleteAllEntries()
        db.goalDao().deleteAllGoals()
        db.transactionDao().deleteAll()
        db.categoryDao().deleteAll()
        db.missionClaimDao().deleteAll()
        db.gamificationActionDao().deleteAll()
        db.collectibleUnlockDao().deleteAll()
        db.rewardLedgerDao().deleteAll()
        db.achievementDao().deleteAll()
        db.dailyClaimDao().deleteAll()
        db.streakStateDao().deleteAll()
        db.profileDao().upsert(profile.copy(displayName = "Other", currency = "USD", themeId = "classic-lucy"))
        prefsRepo.restorePreferences(UserPreferences(onboardingDone = false, themeId = "classic-lucy"))

        val inspectRes = repo.inspectBackupJson(json)
        assertTrue(inspectRes is AppResult.Success)
        val preview = (inspectRes as AppResult.Success).data
        assertEquals("Aiko", preview.profileName)
        assertEquals("JPY", preview.profileCurrency)
        assertEquals(14, preview.categoryCount) // 13 seeded + 1 custom
        assertEquals(1, preview.goalCount)
        assertEquals(2, preview.goalEntryCount)
        assertEquals(1, preview.transactionCount)
        assertEquals(3, preview.rewardEventCount)
        assertEquals(1, preview.achievementCount)
        assertEquals(1, preview.dailyClaimCount)
        assertEquals(1, preview.missionClaimCount)
        assertEquals(1, preview.collectibleCount)

        val importRes = repo.importBackupJson(json)
        assertTrue(importRes is AppResult.Success)

        assertEquals(profile, db.profileDao().getProfile())
        assertEquals(14, db.categoryDao().getAll().size)
        assertEquals(customCat, db.categoryDao().getById("cat_matcha"))
        assertEquals(listOf(goal), db.goalDao().getGoals())
        assertEquals(listOf(contrib, withdrawal), db.goalDao().getAllEntries())
        assertEquals(listOf(txn), db.transactionDao().getAll())
        assertEquals(listOf(reward, missionReward, collectibleReward), db.rewardLedgerDao().getAllEvents())
        assertEquals(listOf(unlock), db.achievementDao().getAll())
        assertEquals(listOf(claim), db.dailyClaimDao().getAll())
        assertEquals(streak, db.streakStateDao().get())
        assertEquals(listOf(missionClaim), db.missionClaimDao().getAll())
        assertEquals(listOf(gamificationAction), db.gamificationActionDao().getAll())
        assertEquals(listOf(collectibleUnlock), db.collectibleUnlockDao().getAll())
        assertEquals(prefs, prefsRepo.preferencesFlow.first())
    }

    @Test
    fun rejectsMalformedOrInvariantViolatingBackupsWithoutCorruptingExistingData() = runTest {
        val existingProfile = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 10L)
        db.profileDao().upsert(existingProfile)
        db.transactionDao().insert(
            TransactionEntity(
                id = "keep_txn",
                kind = "income",
                amountMinor = 5_000L,
                currency = "USD",
                categoryId = "cat_salary",
                description = "Payday",
                notes = null,
                localDate = "2026-12-01",
                timezoneId = "UTC",
                createdAtMs = 20L,
            ),
        )
        val validJson = (repo.exportBackupJson() as AppResult.Success).data

        val malformedCases = listOf(
            "" to "empty",
            "{not json" to "syntax",
            validJson.replace("\"lucy_backup\"", "\"other_app\"") to "format",
            validJson.replace("\"schema_version\": 1", "\"schema_version\": 99") to "schema",
            validJson.replace("\"amount_minor\": 5000", "\"amount_minor\": -100") to "negative_amount",
            validJson.replace("\"amount_minor\": 5000", "\"amount_minor\": 50.25") to "float_amount",
            validJson.replace("\"currency\": \"USD\"", "\"currency\": \"XYZ\"") to "unsupported_currency",
            validJson.replace("\"local_date\": \"2026-12-01\"", "\"local_date\": \"2026-02-30\"") to "invalid_date",
            validJson.replace("\"category_id\": \"cat_salary\"", "\"category_id\": \"cat_missing\"") to "orphan_category",
        )

        for ((badJson, label) in malformedCases) {
            val res = repo.importBackupJson(badJson)
            assertTrue("Expected failure for $label", res is AppResult.Failure)
            assertEquals(existingProfile, db.profileDao().getProfile())
            assertEquals(1, db.transactionDao().getAll().size)
        }

        // Also verify goal ledger going negative mid-sequence is rejected cleanly
        val negativeGoalLedgerJson = """
            {
              "format": "lucy_backup",
              "schema_version": 1,
              "app_version": "0.1.0",
              "exported_at_ms": 1700000000000,
              "timezone_id": "UTC",
              "goals": [
                {
                  "id": "g1",
                  "name": "Reserve",
                  "target_minor": 1000,
                  "currency": "USD",
                  "icon": "target",
                  "color": "#f59e0b",
                  "created_at_ms": 100
                }
              ],
              "goal_entries": [
                {
                  "id": "e1",
                  "goal_id": "g1",
                  "kind": "withdrawal",
                  "amount_minor": 500,
                  "occurred_at_ms": 200
                },
                {
                  "id": "e2",
                  "goal_id": "g1",
                  "kind": "contribution",
                  "amount_minor": 1000,
                  "occurred_at_ms": 300
                }
              ]
            }
        """.trimIndent()

        val negativeRes = repo.importBackupJson(negativeGoalLedgerJson)
        assertTrue(negativeRes is AppResult.Failure)
        assertTrue((negativeRes as AppResult.Failure).error is AppError.FinancialRule)
        assertEquals(existingProfile, db.profileDao().getProfile())
        assertEquals(1, db.transactionDao().getAll().size)

        val invalidPhase10Backups = listOf(
            "invalid_cadence" to """
                {
                  "format": "lucy_backup",
                  "schema_version": 1,
                  "app_version": "0.1.0",
                  "exported_at_ms": 1700000000000,
                  "timezone_id": "UTC",
                  "reward_events": [
                    {
                      "id": "rew_mc_bad",
                      "kind": "mission_claim",
                      "xp": 30,
                      "coins": 15,
                      "source_type": "mission_intro",
                      "source_id": "intro_first_entry",
                      "local_date": "2026-12-01",
                      "idempotency_key": "mission_claim:bad_key",
                      "created_at_ms": 100
                    }
                  ],
                  "mission_claims": [
                    {
                      "claim_key": "bad_key",
                      "mission_id": "intro_first_entry",
                      "cadence": "INVALID",
                      "period_key": "lifetime",
                      "step_index": 0,
                      "reward_event_id": "rew_mc_bad",
                      "claimed_at_ms": 100
                    }
                  ]
                }
            """.trimIndent(),
            "invalid_week_key" to """
                {
                  "format": "lucy_backup",
                  "schema_version": 1,
                  "app_version": "0.1.0",
                  "exported_at_ms": 1700000000000,
                  "timezone_id": "UTC",
                  "gamification_actions": [
                    {
                      "action_key": "lesson:lesson_50_30_20",
                      "action_type": "lesson_completed",
                      "target_id": "lesson_50_30_20",
                      "local_date": "2026-12-01",
                      "week_key": "bad",
                      "created_at_ms": 100
                    }
                  ]
                }
            """.trimIndent(),
            "invalid_collectible_source_type" to """
                {
                  "format": "lucy_backup",
                  "schema_version": 1,
                  "app_version": "0.1.0",
                  "exported_at_ms": 1700000000000,
                  "timezone_id": "UTC",
                  "collectible_unlocks": [
                    {
                      "collectible_id": "col_starter_compass",
                      "collection_id": "col_starter_essentials",
                      "source_type": "bad",
                      "source_id": "col_starter_essentials",
                      "unlocked_at_ms": 100
                    }
                  ]
                }
            """.trimIndent(),
        )
        for ((label, badPhase10Json) in invalidPhase10Backups) {
            val phase10Res = repo.importBackupJson(badPhase10Json)
            assertTrue("Expected failure for $label", phase10Res is AppResult.Failure)
            assertEquals(existingProfile, db.profileDao().getProfile())
            assertEquals(1, db.transactionDao().getAll().size)
        }
    }

    @Test
    fun legacyBackupWithoutPhase1PreferenceKeysRestoresCleanlyWithOnboardingDoneTrue() = runTest {
        val legacyJson = """
            {
              "format": "lucy_backup",
              "schema_version": 1,
              "app_version": "0.1.0",
              "exported_at_ms": 1700000000000,
              "timezone_id": "UTC",
              "profile": {
                "display_name": "Sam",
                "currency": "USD",
                "timezone_id": "UTC",
                "theme_id": "classic-lucy",
                "created_at_ms": 1700000000000
              },
              "preferences": {
                "theme_id": "classic-lucy",
                "motion_preference": "system"
              }
            }
        """.trimIndent()

        val res = repo.importBackupJson(legacyJson)
        assertTrue(res is AppResult.Success)
        val restored = prefsRepo.preferencesFlow.first()
        assertTrue(restored.onboardingDone)
        assertEquals(AppearanceMode.SYSTEM, restored.appearanceMode)
        assertEquals(null, restored.customThemeColorHex)
        assertEquals(false, restored.tutorialDone)
    }
}
