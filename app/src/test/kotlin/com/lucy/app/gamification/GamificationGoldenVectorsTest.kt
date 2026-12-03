package com.lucy.app.gamification

import com.lucy.app.core.error.AppResult
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.lucy_core.AchievementRarity
import uniffi.lucy_core.StreakState

@Serializable
private data class GoldenVectors(
    @SerialName("level_vectors") val levelVectors: List<LevelVector>,
    @SerialName("streak_day_payouts") val streakDayPayouts: List<StreakPayoutVector>,
    @SerialName("reward_policy") val rewardPolicy: RewardPolicyVector,
    @SerialName("achievement_invariants") val achievementInvariants: AchievementInvariantsVector,
)

@Serializable
private data class LevelVector(
    val xp: Long,
    val level: UInt,
    val title: String,
    @SerialName("xp_in_level") val xpInLevel: Long,
    @SerialName("xp_for_next_level") val xpForNextLevel: Long,
    @SerialName("progress_bps") val progressBps: UInt,
    @SerialName("is_max_level") val isMaxLevel: Boolean,
)

@Serializable
private data class StreakPayoutVector(
    val day: UInt,
    @SerialName("base_coins") val baseCoins: Long,
    @SerialName("base_xp") val baseXp: Long,
    @SerialName("milestone_coins") val milestoneCoins: Long,
    @SerialName("milestone_xp") val milestoneXp: Long,
)

@Serializable
private data class RewardPolicyVector(
    @SerialName("onboarding_coins") val onboardingCoins: Long,
    @SerialName("onboarding_xp") val onboardingXp: Long,
    @SerialName("txn_xp") val txnXp: Long,
    @SerialName("txn_daily_xp_cap") val txnDailyXpCap: Long,
    @SerialName("goal_contrib_xp") val goalContribXp: Long,
    @SerialName("goal_contrib_daily_xp_cap") val goalContribDailyXpCap: Long,
    @SerialName("goal_completion_xp") val goalCompletionXp: Long,
    @SerialName("goal_completion_coins") val goalCompletionCoins: Long,
)

@Serializable
private data class AchievementInvariantsVector(
    @SerialName("total_count") val totalCount: Int,
    val common: Int,
    val uncommon: Int,
    val rare: Int,
    val epic: Int,
    val legendary: Int,
    @SerialName("total_xp") val totalXp: Long,
    @SerialName("total_coins") val totalCoins: Long,
    @SerialName("budget_gated_codes") val budgetGatedCodes: List<String>,
    @SerialName("secret_codes") val secretCodes: List<String>,
)

class GamificationGoldenVectorsTest {
    private val client = FakeGamificationCoreClient()
    private val json = Json { ignoreUnknownKeys = true }

    private fun loadVectors(): GoldenVectors {
        val stream = requireNotNull(
            this::class.java.classLoader?.getResourceAsStream("golden_gamification_vectors.json"),
        ) { "Missing golden_gamification_vectors.json test resource" }
        val text = stream.bufferedReader().use { it.readText() }
        return json.decodeFromString(text)
    }

    @Test
    fun matchesSharedLevelGoldenVectors() {
        val vectors = loadVectors()
        for (v in vectors.levelVectors) {
            val actual = (client.levelInfo(v.xp) as AppResult.Success).data
            assertEquals("level for xp=${v.xp}", v.level, actual.level)
            assertEquals("title for xp=${v.xp}", v.title, actual.title)
            assertEquals("xpInLevel for xp=${v.xp}", v.xpInLevel, actual.xpInLevel)
            assertEquals("xpForNextLevel for xp=${v.xp}", v.xpForNextLevel, actual.xpForNextLevel)
            assertEquals("progressBps for xp=${v.xp}", v.progressBps, actual.progressBps)
            assertEquals("isMaxLevel for xp=${v.xp}", v.isMaxLevel, actual.isMaxLevel)
        }
    }

    @Test
    fun matchesSharedStreakPayoutsAndMilestoneGoldenVectors() {
        val vectors = loadVectors()
        for (v in vectors.streakDayPayouts) {
            val stateBefore = if (v.day <= 1u) {
                StreakState(0u, 0u, null, true, null)
            } else {
                StreakState(v.day - 1u, v.day - 1u, "2026-11-29", true, null)
            }
            val claim = (client.planDailyClaim(stateBefore, "2026-11-30") as AppResult.Success).data
            assertEquals("day=${v.day}", v.day, claim.newStreakDay)
            assertEquals("baseCoins day=${v.day}", v.baseCoins, claim.baseCoins)
            assertEquals("baseXp day=${v.day}", v.baseXp, claim.baseXp)
            assertEquals("milestoneCoins day=${v.day}", v.milestoneCoins, claim.milestoneCoins)
            assertEquals("milestoneXp day=${v.day}", v.milestoneXp, claim.milestoneXp)
        }
    }

    @Test
    fun matchesSharedRewardPolicyAndCatalogInvariants() {
        val vectors = loadVectors()
        val rp = vectors.rewardPolicy

        assertEquals(rp.txnDailyXpCap, GamificationRepository.TXN_DAILY_XP_CAP)
        assertEquals(rp.goalContribDailyXpCap, GamificationRepository.GOAL_CONTRIB_DAILY_XP_CAP)

        val onboard = (client.planOnboardingBonus("2026-11-30") as AppResult.Success).data
        assertEquals(rp.onboardingCoins, onboard.coins)
        assertEquals(rp.onboardingXp, onboard.xp)

        val txn = (client.planTransactionReward("t1", "2026-11-30", 0L) as AppResult.Success).data!!
        assertEquals(rp.txnXp, txn.xp)

        val contrib = (client.planGoalContributionReward("g1", "e1", 500L, 10_000L, "USD", false, false, "2026-11-30", 0L, 0u) as AppResult.Success).data.single()
        assertEquals(rp.goalContribXp, contrib.xp)

        val complete = (client.planGoalContributionReward("g1", "e2", 500L, 10_000L, "USD", true, false, "2026-11-30", 0L, 0u) as AppResult.Success).data.single()
        assertEquals(rp.goalCompletionXp, complete.xp)
        assertEquals(rp.goalCompletionCoins, complete.coins)

        // Micro-goal completion (< $10 target) falls back to regular contribution XP without completion jackpot
        val microComplete = (client.planGoalContributionReward("g-micro", "e3", 500L, 500L, "USD", true, false, "2026-11-30", 0L, 0u) as AppResult.Success).data.single()
        assertEquals("goal_contribution", microComplete.kind)
        assertEquals(rp.goalContribXp, microComplete.xp)
        assertEquals(0L, microComplete.coins)

        // Goal milestone payout parity
        val m75 = (client.planGoalMilestoneReward("g1", 75u, 10_000L, "USD", "2026-11-30", 0u) as AppResult.Success).data
        assertEquals(90L, m75.xp)
        assertEquals(45L, m75.coins)

        // Level-up coin reward is non-XP & idempotent
        val lvlRewards = (client.planLevelUpRewards(1u, 2u, "2026-11-30") as AppResult.Success).data.single()
        assertEquals(0L, lvlRewards.xp)
        assertEquals(10L, lvlRewards.coins)
        assertEquals("level_up:2", lvlRewards.idempotencyKey)

        val inv = vectors.achievementInvariants
        val catalog = (client.allAchievements() as AppResult.Success).data
        assertEquals(inv.totalCount, catalog.size)
        assertEquals(inv.common, catalog.count { it.rarity == AchievementRarity.COMMON })
        assertEquals(inv.uncommon, catalog.count { it.rarity == AchievementRarity.UNCOMMON })
        assertEquals(inv.rare, catalog.count { it.rarity == AchievementRarity.RARE })
        assertEquals(inv.epic, catalog.count { it.rarity == AchievementRarity.EPIC })
        assertEquals(inv.legendary, catalog.count { it.rarity == AchievementRarity.LEGENDARY })
        assertEquals(inv.totalXp, catalog.sumOf { it.xpReward })
        assertEquals(inv.totalCoins, catalog.sumOf { it.coinReward })
        assertEquals(inv.budgetGatedCodes.toSet(), catalog.filter { it.requiresBudgets }.map { it.code }.toSet())
        assertEquals(inv.secretCodes.toSet(), catalog.filter { it.isSecret }.map { it.code }.toSet())
        assertTrue(catalog.map { it.code }.distinct().size == inv.totalCount)
    }
}
