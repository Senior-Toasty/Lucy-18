package com.lucy.app.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.repository.GamificationCelebration
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import com.lucy.app.ui.components.CollectibleUnlockDialog
import com.lucy.app.ui.components.LessonCompletedCelebrationDialog
import com.lucy.app.ui.components.MissionClaimCelebrationDialog
import com.lucy.app.ui.rewards.CollectibleDisplayItem
import com.lucy.app.ui.rewards.CollectibleFilter
import com.lucy.app.ui.rewards.CollectionDisplayItem
import com.lucy.app.ui.rewards.CollectionMemberBadge
import com.lucy.app.ui.rewards.RewardsContent
import com.lucy.app.ui.rewards.RewardsTab
import com.lucy.app.ui.rewards.RewardsUiState
import com.lucy.app.ui.rewards.BadgeFilter
import com.lucy.app.ui.theme.LucyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.MissionEvaluationInput
import uniffi.lucy_core.StreakState

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h568dp")
class Phase10GamificationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val coreClient = FakeGamificationCoreClient()

    private fun buildReadyState(tab: RewardsTab): RewardsUiState.Ready {
        val levelInfo = (coreClient.levelInfo(400L) as AppResult.Success).data
        val streakEvaluation = (
            coreClient.evaluateStreak(
                StreakState(
                    current = 2u,
                    longest = 4u,
                    lastClaimDate = "2026-11-30",
                    freezeAvailable = true,
                    freezeRefilledOn = null,
                ),
                "2026-12-01",
            ) as AppResult.Success
        ).data

        val missionDefs = (coreClient.allMissions() as AppResult.Success).data
        val missionStatuses = (
            coreClient.evaluateMissions(
                MissionEvaluationInput(
                    localDate = "2026-12-01",
                    weekKey = "2026-W49",
                    transactionsCount = 1uL,
                    transactionsToday = 1uL,
                    transactionsWeek = 1uL,
                    organizedTransactionsLifetime = 0uL,
                    organizedTransactionsToday = 0uL,
                    goalsCreated = 1uL,
                    goalsCompleted = 0uL,
                    goalsReviewedToday = 0uL,
                    goalsReviewedLifetime = 0uL,
                    goalContributionsLifetime = 0uL,
                    goalContributionsToday = 0uL,
                    goalContributionsWeek = 0uL,
                    dailyClaimsLifetime = 1uL,
                    dailyClaimsToday = 1uL,
                    dailyClaimsWeek = 1uL,
                    lessonsCompletedLifetime = 0uL,
                    distinctCategoriesUsed = 1uL,
                    level = 2u,
                ),
                claimedKeys = emptyList(),
            ) as AppResult.Success
        ).data

        val lessons = (coreClient.allConceptLessons() as AppResult.Success).data
        val collectionsDefs = (coreClient.allCollections() as AppResult.Success).data
        val collectiblesDefs = (coreClient.allCollectibles() as AppResult.Success).data
        val firstCollection = collectionsDefs.first()
        val firstCollectible = collectiblesDefs.first { it.id == firstCollection.collectibleId }

        return RewardsUiState.Ready(
            totalXp = 400L,
            totalCoins = 160L,
            coinsEarned = 180L,
            coinsSpent = 20L,
            todayTxnXp = 10L,
            todayTxnXpCap = GamificationRepository.TXN_DAILY_XP_CAP,
            todayGoalXp = 0L,
            todayGoalXpCap = GamificationRepository.GOAL_CONTRIB_DAILY_XP_CAP,
            levelInfo = levelInfo,
            streakEvaluation = streakEvaluation,
            badges = emptyList(),
            unlockedCount = 2,
            totalBadgesCount = 250,
            selectedTab = tab,
            selectedFilter = BadgeFilter.ALL,
            recentEvents = emptyList(),
            todayIsoDate = "2026-12-01",
            timezoneId = "UTC",
            missions = missionStatuses,
            missionDefinitionsById = missionDefs.associateBy { it.id },
            claimableMissionsCount = missionStatuses.count { it.isClaimable },
            lessons = lessons,
            completedLessonIds = emptySet(),
            collections = listOf(
                CollectionDisplayItem(
                    definition = firstCollection,
                    unlockedBadgeCount = 2,
                    totalBadgeCount = firstCollection.memberCodes.size,
                    isCompleted = false,
                    memberBadges = firstCollection.memberCodes.mapIndexed { idx, code ->
                        CollectionMemberBadge(
                            code = code,
                            name = code.replace('_', ' '),
                            icon = "🏅",
                            isUnlocked = idx < 2,
                        )
                    },
                    rewardCollectible = firstCollectible,
                ),
            ),
            collectibles = listOf(
                CollectibleDisplayItem(
                    definition = firstCollectible,
                    isUnlocked = true,
                    unlockedAtMs = 1_764_590_400_000L,
                    cosmeticName = "Explorer's Medallion",
                ),
                CollectibleDisplayItem(
                    definition = collectiblesDefs.last(),
                    isUnlocked = false,
                    unlockedAtMs = null,
                    cosmeticName = null,
                ),
            ),
            unlockedCollectiblesCount = 1,
            totalCollectiblesCount = 14,
            selectedCollectibleFilter = CollectibleFilter.ALL,
        )
    }

    @Test
    fun missionsTabRendersCalmGuidanceClaimableRewardAndInteractiveLessonQuizOnCompactPhone() {
        var claimedMissionId: String? = null
        var submittedOption: Int? = null
        val state = buildReadyState(RewardsTab.MISSIONS)

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                RewardsContent(
                    state = state,
                    onSelectTab = {},
                    onSelectFilter = {},
                    onSearchQueryChange = {},
                    onSelectCategory = {},
                    onSelectRarity = {},
                    onResetFilters = {},
                    onOpenDailyClaim = {},
                    onClaimMission = { claimedMissionId = it },
                    onCompleteLesson = { _, optionIndex ->
                        submittedOption = optionIndex
                        if (optionIndex == 1) {
                            AppResult.Success(
                                (coreClient.planLessonCompletion("lesson_50_30_20", 1u, "2026-12-01", emptyList()) as AppResult.Success).data,
                            )
                        } else {
                            AppResult.Failure(AppError.Validation("Not quite right — try again!"))
                        }
                    },
                )
            }
        }

        // Compact tabs remain visible with >=48dp height
        composeRule.onNodeWithTag("rewards_list").performScrollToNode(hasTestTag("rewards_tab_badges"))
        composeRule.onNodeWithTag("rewards_tab_badges").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("rewards_tab_missions").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("rewards_tab_collections").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("rewards_tab_stats").assertIsDisplayed().assertHeightIsAtLeast(48.dp)

        // Zero-punishment note and beginner mission claim button
        composeRule.onNodeWithTag("rewards_list").performScrollToNode(hasText("Go at your own pace"))
        composeRule.onNodeWithText("Go at your own pace").assertIsDisplayed()

        composeRule.onNodeWithTag("rewards_list").performScrollToNode(hasText("First Ledger Entry"))
        composeRule.onNodeWithTag("mission_claim_intro_first_entry")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals("intro_first_entry", claimedMissionId)

        // Open interactive concept lesson quiz, try wrong answer then submit correct answer
        composeRule.onNodeWithTag("rewards_list").performScrollToNode(hasText("The 50 / 30 / 20 Framework"))
        composeRule.onNodeWithTag("lesson_open_lesson_50_30_20")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.onNodeWithTag("lesson_option_lesson_50_30_20_0").performClick()
        composeRule.onNodeWithTag("lesson_submit_lesson_50_30_20").performClick()
        composeRule.waitForIdle()
        assertEquals(0, submittedOption)
        composeRule.onNodeWithText("Not quite right — try again!").assertIsDisplayed()

        composeRule.onNodeWithTag("lesson_option_lesson_50_30_20_1").performClick()
        composeRule.onNodeWithTag("lesson_submit_lesson_50_30_20").performClick()
        composeRule.waitForIdle()
        assertEquals(1, submittedOption)
    }

    @Test
    fun collectionsTabRendersMilestoneSetsCollectiblesAndFiltersOnCompactPhone() {
        var selectedFilter: CollectibleFilter? = null
        val state = buildReadyState(RewardsTab.COLLECTIONS)

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                RewardsContent(
                    state = state,
                    onSelectTab = {},
                    onSelectFilter = {},
                    onSearchQueryChange = {},
                    onSelectCategory = {},
                    onSelectRarity = {},
                    onResetFilters = {},
                    onOpenDailyClaim = {},
                    onSelectCollectibleFilter = { selectedFilter = it },
                )
            }
        }

        composeRule.onNodeWithTag("rewards_list").performScrollToNode(hasText("Starter Essentials"))
        composeRule.onNodeWithText("Starter Essentials").assertIsDisplayed()
        composeRule.onNodeWithText("2/5").assertIsDisplayed()

        composeRule.onNodeWithTag("rewards_list").performScrollToNode(hasText("Collectible Showcase"))
        composeRule.onNodeWithText("Unlocked").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(CollectibleFilter.UNLOCKED, selectedFilter)

        composeRule.onNodeWithTag("rewards_list").performScrollToNode(hasText("Starter Brass Compass"))
        composeRule.onNodeWithText("Starter Brass Compass").assertIsDisplayed()
        composeRule.onNodeWithText("Wardrobe: Explorer's Medallion").assertIsDisplayed()
        composeRule.onNodeWithText("Lucy World: Town Square Guildhall").assertIsDisplayed()
    }

    @Test
    fun phase10CelebrationDialogsRenderCleanly() {
        val collectiblesDefs = (coreClient.allCollectibles() as AppResult.Success).data
        val scrollCollectible = collectiblesDefs.first { it.id == "col_wisdom_scroll" }

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                MissionClaimCelebrationDialog(
                    celebration = GamificationCelebration.MissionClaimed(
                        missionId = "challenge_wisdom_seeker",
                        missionTitle = "Money Scholar",
                        cadenceCode = "CHALLENGE",
                        stepNumber = 3,
                        totalSteps = 3,
                        xpAwarded = 450L,
                        coinsAwarded = 250L,
                    ),
                    themeId = "classic-lucy",
                    onDismiss = {},
                )
                LessonCompletedCelebrationDialog(
                    celebration = GamificationCelebration.LessonCompleted(
                        lessonId = "lesson_50_30_20",
                        lessonTitle = "The 50 / 30 / 20 Framework",
                        topic = "Budgeting",
                        xpAwarded = 60L,
                        coinsAwarded = 30L,
                    ),
                    themeId = "classic-lucy",
                    onDismiss = {},
                )
                CollectibleUnlockDialog(
                    celebration = GamificationCelebration.CollectibleUnlocked(scrollCollectible),
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Mission Complete!").assertIsDisplayed()
        composeRule.onNodeWithText("Challenge · Step 3 of 3").assertIsDisplayed()
        composeRule.onNodeWithText("Concept Mastered!").assertIsDisplayed()
        composeRule.onNodeWithText("Collectible Unlocked!").assertIsDisplayed()
        composeRule.onNodeWithText("Money Scholar's Scroll").assertIsDisplayed()
        composeRule.onNodeWithText("Mascot Wardrobe: Scholar's Cobalt Beret").assertIsDisplayed()
        composeRule.onNodeWithText("Lucy World Ready: Scholar's Study").assertIsDisplayed()
    }
}
