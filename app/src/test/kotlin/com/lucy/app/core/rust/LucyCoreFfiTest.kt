package com.lucy.app.core.rust

import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.lucy_core.GoalMilestoneState
import uniffi.lucy_core.GoalState
import uniffi.lucy_core.StatsSnapshot
import uniffi.lucy_core.StreakState
import uniffi.lucy_core.TransactionDraft
import uniffi.lucy_core.TransactionKind

class LucyCoreFfiTest {
    private val client = NativeLucyCoreClient()

    @Test
    fun loadsNativeLibraryAndExposes50Currencies() {
        val version = client.coreVersion()
        assertTrue(version is AppResult.Success && version.data == "0.1.0")

        val currencies = client.supportedCurrencies()
        assertTrue(currencies is AppResult.Success)
        val list = (currencies as AppResult.Success).data
        assertEquals(50, list.size)
        assertTrue(list.any { it.code == "ZAR" && it.exponent.toInt() == 2 })
        assertTrue(list.any { it.code == "JPY" && it.exponent.toInt() == 0 })
        assertTrue(list.any { it.code == "VND" && it.exponent.toInt() == 0 })
        assertTrue(list.any { it.code == "KWD" && it.exponent.toInt() == 3 })
    }

    @Test
    fun parsesExactMinorUnitsAndMapsValidationErrors() {
        val usd = client.parsePositiveMoney("125.50", "USD")
        assertTrue(usd is AppResult.Success)
        assertEquals(12_550L, (usd as AppResult.Success).data.minor)

        val jpyDecimal = client.parsePositiveMoney("100.00", "JPY")
        assertTrue(jpyDecimal is AppResult.Failure)
        assertTrue((jpyDecimal as AppResult.Failure).error is AppError.Validation)

        val negative = client.parsePositiveMoney("-5.00", "USD")
        assertTrue(negative is AppResult.Failure)
        assertTrue((negative as AppResult.Failure).error is AppError.Validation)
    }

    @Test
    fun validatesTransactionsAndAggregatesTotals() {
        val t1 = (client.validateTransaction(
            TransactionDraft(
                id = "t1",
                kind = TransactionKind.INCOME,
                amountInput = "1000.00",
                currency = "USD",
                categoryId = "cat_salary",
                description = "Payday",
                notes = null,
                localDate = "2026-11-29",
                timezoneId = "America/Los_Angeles",
                createdAtMs = 1_000L,
            ),
        ) as AppResult.Success).data

        val t2 = (client.validateTransaction(
            TransactionDraft(
                id = "t2",
                kind = TransactionKind.EXPENSE,
                amountInput = "245.55",
                currency = "USD",
                categoryId = "cat_food",
                description = "Groceries",
                notes = null,
                localDate = "2026-11-29",
                timezoneId = "America/Los_Angeles",
                createdAtMs = 2_000L,
            ),
        ) as AppResult.Success).data

        val totals = client.calculateTransactionTotals(listOf(t1, t2), "USD") as AppResult.Success
        assertEquals(100_000L, totals.data.incomeMinor)
        assertEquals(24_555L, totals.data.expenseMinor)
        assertEquals(75_445L, totals.data.netBalanceMinor)
    }

    @Test
    fun enforcesNonNegativeHistoricalRunningBalanceAcrossFfi() {
        val goal = GoalState(
            id = "g1",
            name = "Emergency Fund",
            targetMinor = 50_000L,
            currency = "USD",
            archivedAtMs = null,
            rewardGranted = false,
        )

        val p1 = client.planContribution(goal, emptyList(), "c1", "50.00", null, 1000L)
            as AppResult.Success
        val p2 = client.planWithdrawal(goal, p1.data.updatedEntries, "w1", "50.00", null, 2000L)
            as AppResult.Success
        assertEquals(0L, p2.data.summary.balanceMinor)

        val invalidDelete = client.planDeleteEntry(goal, p2.data.updatedEntries, "c1")
        assertTrue(invalidDelete is AppResult.Failure)
        assertTrue((invalidDelete as AppResult.Failure).error is AppError.FinancialRule)
    }

    @Test
    fun verifiesStage5LevelsCatalogStreaksAndRewardsAcrossFfi() {
        val lvl101 = (client.levelInfo(250_000L) as AppResult.Success).data
        assertEquals(101u, lvl101.level)
        assertEquals("Treasury Warden", lvl101.title)
        assertFalse(lvl101.isMaxLevel)

        val maxLvl = (client.levelInfo(21_350_000L) as AppResult.Success).data
        assertEquals(1_000u, maxLvl.level)
        assertEquals("Financial Legend", maxLvl.title)
        assertTrue(maxLvl.isMaxLevel)

        val catalog = (client.allAchievements() as AppResult.Success).data
        assertEquals(250, catalog.size)
        assertEquals(223_955L, catalog.sumOf { it.xpReward })
        assertEquals(98_340L, catalog.sumOf { it.coinReward })

        val onboard = (client.planOnboardingBonus("2026-11-30") as AppResult.Success).data
        assertEquals(100L, onboard.coins)
        assertEquals(0L, onboard.xp)

        val txnCapped = (client.planTransactionReward("t6", "2026-11-30", 50L) as AppResult.Success).data
        assertTrue(txnCapped == null)

        val goalComplete = (client.planGoalContributionReward(
            goalId = "g1",
            entryId = "e1",
            amountMinor = 500L,
            goalTargetMinor = 10_000L,
            currency = "USD",
            completedNow = true,
            rewardAlreadyGranted = false,
            localDate = "2026-11-30",
            xpEarnedTodayFromGoalContribs = 45L,
            completionRewardsToday = 0u,
        ) as AppResult.Success).data
        assertEquals(1, goalComplete.size)
        assertEquals(500L, goalComplete[0].xp)
        assertEquals(100L, goalComplete[0].coins)

        val milestone50 = (client.planGoalMilestoneReward(
            goalId = "g1",
            percent = 50u,
            targetMinor = 10_000L,
            currency = "USD",
            localDate = "2026-11-30",
            milestoneRewardsToday = 0u,
        ) as AppResult.Success).data
        assertEquals(60L, milestone50.xp)
        assertEquals(30L, milestone50.coins)

        val levelUps = (client.planLevelUpRewards(1u, 3u, "2026-11-30") as AppResult.Success).data
        assertEquals(2, levelUps.size)
        assertTrue(levelUps.all { it.xp == 0L && it.coins > 0L })

        val stateD6 = StreakState(
            current = 6u,
            longest = 6u,
            lastClaimDate = "2026-11-28",
            freezeAvailable = true,
            freezeRefilledOn = null,
        )
        // Skipping 2026-11-29 consumes freeze and hits Day 7 milestone on 2026-11-30
        val claimD7 = (client.planDailyClaim(stateD6, "2026-11-30") as AppResult.Success).data
        assertTrue(claimD7.consumedFreeze)
        assertEquals(7u, claimD7.newStreakDay)
        assertEquals(50L, claimD7.baseCoins)
        assertEquals(100L, claimD7.milestoneCoins)
        assertFalse(claimD7.updatedState.freezeAvailable)
        assertEquals("2026-12-07", claimD7.updatedState.freezeRefilledOn)

        val unlockNight = (client.evaluateAchievements(
            StatsSnapshot(
                currency = "USD",
                transactionsCount = 1uL,
                totalSavedActiveMinor = 0L,
                currentStreak = 7u,
                goalsCreated = 0u,
                goalsCompleted = 0u,
                budgetsCreated = 0u,
                budgetMonthsUnder = 0u,
                totalXp = 0L,
                localHour = 2u,
                txnAmountMinor = 1_000_000L,
                txnIsExpense = true,
                previousNetCashflowMinor = -100L,
                newNetCashflowMinor = 100L,
                incomeCount = 0uL,
                expenseCount = 0uL,
                distinctTxnDays = 0u,
                distinctCategoriesUsed = 0u,
                categoriesTotal = 0u,
                contributionsCount = 0uL,
                totalIncomeMinor = 0L,
                totalExpenseMinor = 0L,
                longestStreak = 7u,
                dailyClaimsTotal = 0u,
                totalCoinsEarned = 0L,
            ),
            emptyList(),
        ) as AppResult.Success).data
        val unlockedCodes = unlockNight.map { it.achievement.code }.toSet()
        assertTrue("first_step" in unlockedCodes)
        assertTrue("week_warrior" in unlockedCodes)
        assertTrue("night_owl" in unlockedCodes)
        assertTrue("big_spender" in unlockedCodes)
        assertTrue("comeback_kid" in unlockedCodes)
    }

    @Test
    fun verifiesGoalMilestonesBoundariesMultiJumpAndNonRegrantAcrossFfi() {
        val thresholds = (client.goalMilestoneThresholds() as AppResult.Success).data
        assertEquals(listOf<UByte>(25u, 50u, 75u, 100u), thresholds)

        val goal = GoalState(
            id = "goal-ffi-m",
            name = "Emergency",
            targetMinor = 10_001L,
            currency = "USD",
            archivedAtMs = null,
            rewardGranted = false,
        )

        val pBelow = client.planContribution(goal, emptyList(), "c1", "25.00", null, 1_000L) as AppResult.Success
        val mBelow = (client.evaluateGoalMilestones(goal, pBelow.data.updatedEntries, emptyList(), 1_000L) as AppResult.Success).data
        assertTrue(mBelow.newlyReachedPercents.isEmpty())

        val pExact = client.planContribution(goal, pBelow.data.updatedEntries, "c2", "0.01", null, 2_000L) as AppResult.Success
        val existingAfterBelow = mBelow.milestones.map {
            GoalMilestoneState(it.percent, it.currentlyReached, it.rewardGranted, it.firstReachedAtMs, it.lastReachedAtMs)
        }
        val mExact = (client.evaluateGoalMilestones(goal, pExact.data.updatedEntries, existingAfterBelow, 2_000L) as AppResult.Success).data
        assertEquals(listOf<UByte>(25u), mExact.newlyReachedPercents.map { it.toUByte() })

        val pJump = client.planContribution(goal, pExact.data.updatedEntries, "c3", "75.00", null, 3_000L) as AppResult.Success
        val existingAfterExact = mExact.milestones.map {
            GoalMilestoneState(it.percent, it.currentlyReached, it.rewardGranted, it.firstReachedAtMs, it.lastReachedAtMs)
        }
        val mJump = (client.evaluateGoalMilestones(goal, pJump.data.updatedEntries, existingAfterExact, 3_000L) as AppResult.Success).data
        assertEquals(listOf<UByte>(50u, 75u, 100u), mJump.newlyReachedPercents.map { it.toUByte() })
        assertEquals(listOf<UByte>(25u, 50u, 75u, 100u), mJump.activeReachedPercents.map { it.toUByte() })

        val pWithdraw = client.planWithdrawal(goal, pJump.data.updatedEntries, "w1", "60.00", null, 4_000L) as AppResult.Success
        val existingAfterJump = mJump.milestones.map {
            GoalMilestoneState(it.percent, it.currentlyReached, it.rewardGranted, it.firstReachedAtMs, it.lastReachedAtMs)
        }
        val mWithdraw = (client.evaluateGoalMilestones(goal, pWithdraw.data.updatedEntries, existingAfterJump, 4_000L) as AppResult.Success).data
        assertEquals(listOf<UByte>(25u), mWithdraw.activeReachedPercents.map { it.toUByte() })
        assertTrue(mWithdraw.milestones.all { it.rewardGranted })

        val pRefill = client.planContribution(goal, pWithdraw.data.updatedEntries, "c4", "60.00", null, 5_000L) as AppResult.Success
        val existingAfterWithdraw = mWithdraw.milestones.map {
            GoalMilestoneState(it.percent, it.currentlyReached, it.rewardGranted, it.firstReachedAtMs, it.lastReachedAtMs)
        }
        val mRefill = (client.evaluateGoalMilestones(goal, pRefill.data.updatedEntries, existingAfterWithdraw, 5_000L) as AppResult.Success).data
        assertTrue(mRefill.newlyReachedPercents.isEmpty())
        assertEquals(listOf<UByte>(25u, 50u, 75u, 100u), mRefill.activeReachedPercents.map { it.toUByte() })
    }

    @Test
    fun convertsMoneyAcrossDecimalsAndDerivesCrossRatesAcrossFfi() {
        val kwdParsed = client.parsePositiveMoney("1.250", "KWD")
        assertTrue(kwdParsed is AppResult.Success)
        assertEquals(1_250L, (kwdParsed as AppResult.Success).data.minor)

        val usdToJpy = (client.convertMoney("10.00", "USD", "JPY", "154.555") as AppResult.Success).data
        assertEquals(1_000L, usdToJpy.sourceAmount.minor)
        assertEquals(1_546L, usdToJpy.targetAmount.minor)
        assertEquals("1546", usdToJpy.targetPlainDecimal)

        val jpyToKwd = (client.convertMoney("1000", "JPY", "KWD", "0.002015") as AppResult.Success).data
        assertEquals(2_015L, jpyToKwd.targetAmount.minor)
        assertEquals("2.015", jpyToKwd.targetPlainDecimal)

        val invalidRate = client.convertMoney("10.00", "USD", "EUR", "-0.5")
        assertTrue(invalidRate is AppResult.Failure)
        assertTrue((invalidRate as AppResult.Failure).error is AppError.Validation)

        val cross = (client.deriveCrossRate("0.80", "0.96") as AppResult.Success).data
        assertEquals("1.2", cross)
    }

    @Test
    fun verifiesPhase10MissionsLessonsCollectionsAndCollectiblesAcrossFfi() {
        val weekKey = (client.isoWeekKey("2026-11-30") as AppResult.Success).data
        assertEquals("2026-W49", weekKey)

        val missions = (client.allMissions() as AppResult.Success).data
        assertEquals(14, missions.size)

        val lessons = (client.allConceptLessons() as AppResult.Success).data
        assertEquals(6, lessons.size)

        val collections = (client.allCollections() as AppResult.Success).data
        assertEquals(8, collections.size)

        val collectibles = (client.allCollectibles() as AppResult.Success).data
        assertEquals(14, collectibles.size)

        val catLabel = (client.achievementCategoryLabel("first_step") as AppResult.Success).data
        assertEquals("Transactions & Consistency", catLabel)

        val wrongLesson = client.planLessonCompletion("lesson_50_30_20", 0u, "2026-11-30", emptyList())
        assertTrue(wrongLesson is AppResult.Failure)

        val lessonPlan = (client.planLessonCompletion("lesson_50_30_20", 1u, "2026-11-30", emptyList()) as AppResult.Success).data
        assertEquals("lesson:lesson_50_30_20", lessonPlan.actionKey)

        val colPlans = (client.evaluateCollectibles(
            unlockedBadgeCodes = listOf("first_step", "first_checkin", "goal_getter", "deposit_spark", "first_categorized"),
            currentLevel = 15u,
            claimedMissionKeys = emptyList(),
            unlockedCollectibleIds = emptyList(),
            localDate = "2026-11-30",
        ) as AppResult.Success).data
        val unlockedIds = colPlans.map { it.collectible.id }.toSet()
        assertTrue("col_starter_compass" in unlockedIds)
        assertTrue("lvl_15_badge_crest" in unlockedIds)
    }
}
