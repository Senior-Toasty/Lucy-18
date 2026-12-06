package com.lucy.app.ui

import android.net.Uri
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.lucy.app.MainUiState
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.NavTabId
import com.lucy.app.data.prefs.NavigationPreferencesConfig
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.data.repository.GoalMutationOutcome
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.ui.goals.GoalsContent
import com.lucy.app.ui.goals.GoalsUiState
import com.lucy.app.ui.navigation.LucyAppRoot
import com.lucy.app.ui.navigation.LucyDestinationSlots
import com.lucy.app.ui.navigation.NavigationTabCatalog
import com.lucy.app.ui.settings.NavigationCustomizationScreen
import com.lucy.app.ui.theme.LucyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalSummary

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class Phase3NavigationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleReadyState(
        authState: CloudAuthState = CloudAuthState.SignedOut,
        ownerUid: String? = null,
        navConfig: NavigationPreferencesConfig = NavigationPreferencesConfig.DEFAULT,
        preferences: UserPreferences = UserPreferences(onboardingDone = true, themeId = "classic-lucy"),
        goals: List<GoalWithSummary> = emptyList(),
    ): MainUiState.Ready = MainUiState.Ready(
        preferences = preferences,
        profile = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
        activeCurrency = "USD",
        todayIsoDate = "2026-12-02",
        hourOfDay = 11,
        timezoneId = "UTC",
        categories = emptyList(),
        recentTransactions = emptyList(),
        transactionCount = 0,
        currencyTotals = CurrencyTransactionSummary("USD", 0L, 0L, 0L, 0),
        financialOverview = null,
        goals = goals,
        upcomingDeadlineGoals = emptyList(),
        recentGoalEntries = emptyList(),
        overallSavings = null,
        totalXp = 0L,
        totalCoins = 100L,
        supportedCurrencies = listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")),
        coreVersion = "0.1.0",
        authState = authState,
        activeNavigationOwnerUid = ownerUid,
        activeNavigationConfig = navConfig,
    )

    private val testDestinationSlots = LucyDestinationSlots(
        transactions = { Text("Stub Transactions Destination", modifier = Modifier.testTag("dest_transactions")) },
        goals = { onOpenGoalDetail ->
            Column(modifier = Modifier.testTag("dest_goals")) {
                Text("Stub Goals Destination")
                Button(
                    onClick = { onOpenGoalDetail("goal_42") },
                    modifier = Modifier.testTag("open_goal_42_button"),
                ) {
                    Text("Open Goal 42")
                }
            }
        },
        goalDetail = { goalId, _ ->
            Text("Goal Detail: $goalId", modifier = Modifier.testTag("dest_goal_detail"))
        },
        analytics = { Text("Stub Analytics Destination", modifier = Modifier.testTag("dest_analytics")) },
        rewards = { Text("Stub Rewards Destination", modifier = Modifier.testTag("dest_rewards")) },
        cloudAccount = { Text("Stub Cloud Destination", modifier = Modifier.testTag("dest_cloud")) },
    )

    private fun assertNoInternalLabels() {
        composeRule.onAllNodes(hasText("Full Unlock", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Entitlement", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Owner", substring = true, ignoreCase = true)).assertCountEquals(0)
    }

    @Test
    fun customizationScreenSupportsHideRestoreDragAndAccessibleReorderPreviewResetAndSaveFeedback() {
        var persistedConfig by mutableStateOf(NavigationPreferencesConfig.DEFAULT)
        var resetCalled = false

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                NavigationCustomizationScreen(
                    persistedConfig = persistedConfig,
                    ownerUid = null,
                    authState = CloudAuthState.SignedOut,
                    fallbackAccountEmail = null,
                    onSaveConfig = { persistedConfig = it },
                    onResetConfig = {
                        resetCalled = true
                        persistedConfig = NavigationPreferencesConfig.DEFAULT
                    },
                    onOpenDestination = {},
                )
            }
        }

        // Essential Home tab cannot be hidden
        composeRule.onNodeWithTag("nav_visibility_switch_home").assertIsNotEnabled()
        composeRule.onNodeWithText("Essential · Always visible").assertIsDisplayed()
        assertNoInternalLabels()

        // Hide Rewards & Analytics -> preview immediately updates to 3 of 5 visible and shows Restore chips
        composeRule.onNodeWithTag("nav_visibility_switch_rewards").performScrollTo().performClick()
        composeRule.onNodeWithTag("nav_visibility_switch_analytics").performScrollTo().performClick()
        composeRule.onNodeWithText("3 of 5 visible").assertIsDisplayed()
        composeRule.onAllNodesWithTag("nav_preview_item_rewards").assertCountEquals(0)
        composeRule.onAllNodesWithTag("nav_preview_item_analytics").assertCountEquals(0)
        composeRule.onNodeWithTag("nav_restore_chip_rewards").assertExists()

        // Restore Analytics using the preview restore chip
        composeRule.onNodeWithTag("nav_restore_chip_analytics").performScrollTo().performClick()
        composeRule.onNodeWithText("4 of 5 visible").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_preview_item_analytics").assertExists()

        // Drag Goals handle upward cleanly (plus verify Up button moves Goals ahead of Transactions)
        composeRule.onNodeWithTag("nav_drag_handle_goals").performScrollTo().performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 220f, durationMillis = 250L)
        }
        composeRule.onNodeWithTag("nav_move_up_analytics")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag("nav_move_up_analytics")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag("nav_move_feedback").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("nav_item_card_analytics").assertIsSelected()
        composeRule.onNode(hasText("Moved Insights up to #", substring = true)).performScrollTo().assertIsDisplayed()

        // Save layout and verify clear save feedback banner
        composeRule.onNodeWithTag("nav_save_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("nav_feedback_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Navigation preferences saved.").assertIsDisplayed()
        assertFalse(persistedConfig.isVisible(NavTabId.REWARDS))
        assertTrue(persistedConfig.isVisible(NavTabId.ANALYTICS))

        // Check preview item order reflects Analytics before Transactions after saving
        composeRule.onNodeWithTag("nav_preview_bar").performScrollTo()
        val analyticsNode = composeRule.onNodeWithTag("nav_preview_item_analytics").fetchSemanticsNode()
        val transactionsNode = composeRule.onNodeWithTag("nav_preview_item_transactions").fetchSemanticsNode()
        val analyticsBounds = analyticsNode.boundsInRoot.left
        val transactionsBounds = transactionsNode.boundsInRoot.left
        assertTrue("Expected analyticsLeft ($analyticsBounds) < transactionsLeft ($transactionsBounds), order=${persistedConfig.order}", analyticsBounds < transactionsBounds)

        // Reset to default restores all 5 tabs and default order with clear feedback
        composeRule.onNodeWithTag("nav_reset_button").performScrollTo().performClick()
        assertTrue(resetCalled)
        assertEquals(NavigationPreferencesConfig.DEFAULT, persistedConfig)
        composeRule.onNodeWithText("Navigation reset to default.").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_preview_card").performScrollTo()
        composeRule.onNodeWithText("5 of 5 visible").assertIsDisplayed()
    }

    @Test
    fun appRootHidesReordersTabsAllowsReachingEveryDestinationSupportsBackAndDeepLinks() {
        var currentConfig by mutableStateOf(NavigationPreferencesConfig.DEFAULT)
        var pendingUri by mutableStateOf<Uri?>(null)
        var backDispatcher: OnBackPressedDispatcher? = null

        composeRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                LucyAppRoot(
                    uiState = sampleReadyState(navConfig = currentConfig),
                    celebrationQueue = emptyList(),
                    showDailyRewardDialog = false,
                    isClaimingDailyReward = false,
                    dailyClaimError = null,
                    tutorialSessionActive = false,
                    onCompleteOnboarding = { _, _, _ -> error("unused") },
                    onUpdateProfile = { _, _ -> error("unused") },
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onAddTransaction = { id, kind, _, currencyCode, categoryId, desc, notes, date ->
                        AppResult.Success(
                            TransactionEntity(
                                id = id,
                                kind = if (kind == uniffi.lucy_core.TransactionKind.INCOME) "income" else "expense",
                                amountMinor = 1_000L,
                                currency = currencyCode,
                                categoryId = categoryId,
                                description = desc,
                                notes = notes,
                                localDate = date,
                                timezoneId = "UTC",
                                createdAtMs = 1L,
                            ),
                        )
                    },
                    onUpdateTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onDeleteTransaction = { error("unused") },
                    onCreateCategory = { _, _, _ -> error("unused") },
                    onUpdateCategory = { _, _, _, _ -> error("unused") },
                    onDeleteCategory = { error("unused") },
                    onOpenDailyRewardDialog = {},
                    onDismissDailyRewardDialog = {},
                    onClaimDailyReward = {},
                    onDismissCurrentCelebration = {},
                    onRetryInitialization = {},
                    onSaveNavigationConfig = { currentConfig = it },
                    onResetNavigationConfig = { currentConfig = NavigationPreferencesConfig.DEFAULT },
                    pendingDeepLinkUri = pendingUri,
                    onDeepLinkConsumed = { pendingUri = null },
                    destinationSlots = testDestinationSlots,
                )
            }
        }

        // Open Settings via top bar -> open Navigation customization -> hide Goals & Rewards, move Analytics before Transactions
        composeRule.onNodeWithTag("top_bar_settings_button").performClick()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasText("Customize Navigation"))
        composeRule.onNodeWithTag("open_navigation_settings_button").performClick()

        composeRule.onNodeWithTag("nav_visibility_switch_goals").performScrollTo().performClick()
        composeRule.onNodeWithTag("nav_visibility_switch_rewards").performScrollTo().performClick()
        // Move Analytics up once so it sits right after Home
        composeRule.onNodeWithTag("nav_move_up_analytics").performScrollTo().performClick()
        composeRule.onNodeWithTag("nav_save_button").performScrollTo().performClick()
        composeRule.onNodeWithText("Navigation preferences saved.").assertIsDisplayed()

        // Navigate Back from NavigationCustomizationScreen -> SettingsScreen -> verifies hidden destination quick access
        composeRule.onNodeWithTag("top_bar_back_button").performClick()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasText("Open Goals"))
        composeRule.onNodeWithTag("settings_hidden_dest_goals").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_hidden_dest_rewards").assertIsDisplayed()

        // Open hidden Goals destination directly from Settings quick-access chip
        composeRule.onNodeWithTag("settings_hidden_dest_goals").performClick()
        composeRule.onNodeWithTag("dest_goals").assertIsDisplayed()

        // Navigate into GoalDetailRoute from hidden Goals and back out cleanly
        composeRule.onNodeWithTag("open_goal_42_button").performClick()
        composeRule.onNodeWithTag("dest_goal_detail").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_back_button").performClick()
        composeRule.onNodeWithTag("dest_goals").assertIsDisplayed()

        // Bottom bar reflects exact custom visibility & order: Home, Analytics, Transactions (no Goals or Rewards)
        composeRule.onAllNodesWithTag("bottom_nav_goals").assertCountEquals(0)
        composeRule.onAllNodesWithTag("bottom_nav_rewards").assertCountEquals(0)
        val homeLeft = composeRule.onNodeWithTag("bottom_nav_home").fetchSemanticsNode().boundsInRoot.left
        val analyticsLeft = composeRule.onNodeWithTag("bottom_nav_analytics").fetchSemanticsNode().boundsInRoot.left
        val txnLeft = composeRule.onNodeWithTag("bottom_nav_transactions").fetchSemanticsNode().boundsInRoot.left
        assertTrue(homeLeft < analyticsLeft && analyticsLeft < txnLeft)

        // Tap visible reordered tabs to confirm every visible destination works
        composeRule.onNodeWithTag("bottom_nav_analytics").performClick()
        composeRule.onNodeWithTag("dest_analytics").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_transactions").performClick()
        composeRule.onNodeWithTag("dest_transactions").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_home").performClick()
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasText("Total Saved (Active Goals)"))
        composeRule.onNodeWithText("Total Saved (Active Goals)").assertIsDisplayed()

        // Deep link directly to a HIDDEN destination (Rewards) and then another deep link (GoalDetail)
        pendingUri = Uri.parse("${NavigationTabCatalog.DEEP_LINK_BASE_URI}/rewards")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dest_rewards").assertIsDisplayed()

        pendingUri = Uri.parse("${NavigationTabCatalog.DEEP_LINK_BASE_URI}/goal/dl_99")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Goal Detail: dl_99").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_back_button").performClick()

        // Deep link directly into NavigationSettings works and pops cleanly via system Back
        pendingUri = Uri.parse("${NavigationTabCatalog.DEEP_LINK_BASE_URI}/settings/navigation")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("navigation_customization_screen").assertIsDisplayed()
        composeRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dest_rewards").assertIsDisplayed()

        // System Back from Settings -> NavigationSettings pops cleanly to Settings then Home
        composeRule.onNodeWithTag("top_bar_settings_button").performClick()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasText("Customize Navigation"))
        composeRule.onNodeWithTag("open_navigation_settings_button").performClick()
        composeRule.onNodeWithTag("navigation_customization_screen").assertIsDisplayed()
        composeRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list").assertIsDisplayed()
        composeRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dest_rewards").assertIsDisplayed()

        // Open Themes & Cloud routes via Settings
        composeRule.onNodeWithTag("top_bar_settings_button").performClick()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasText("Manage Cloud & Sync"))
        composeRule.onNodeWithText("Manage Cloud & Sync").performClick()
        composeRule.onNodeWithTag("dest_cloud").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_back_button").performClick()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasText("Open Theme Studio (225 themes)"))
        composeRule.onNodeWithTag("open_theme_studio_button").performClick()
        composeRule.onNodeWithTag("themes_search_input").assertIsDisplayed()
    }

    @Test
    fun phase1TutorialAndPhase2AccountIsolationRemainCompatibleWithCustomNavigation() {
        val guestConfig = NavigationPreferencesConfig.DEFAULT.setTabVisibility(NavTabId.GOALS, false)
        val signedInConfig = NavigationPreferencesConfig.DEFAULT
            .setTabVisibility(NavTabId.REWARDS, false)
            .moveTab(fromIndex = 3, toIndex = 1)

        var activeOwnerUid by mutableStateOf<String?>(null)
        var activeAuth by mutableStateOf<CloudAuthState>(CloudAuthState.SignedOut)
        var tutorialActive by mutableStateOf(true)
        var tutorialStep by mutableStateOf(0)

        composeRule.setContent {
            val activeNav = if (activeOwnerUid == "uid_elena") signedInConfig else guestConfig
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                LucyAppRoot(
                    uiState = sampleReadyState(
                        authState = activeAuth,
                        ownerUid = activeOwnerUid,
                        navConfig = activeNav,
                        preferences = UserPreferences(
                            onboardingDone = true,
                            themeId = "classic-lucy",
                            tutorialStep = tutorialStep,
                            lastCloudAccountUid = activeOwnerUid,
                            lastCloudAccountEmail = if (activeOwnerUid != null) "elena@lucy.test" else null,
                        ),
                    ),
                    celebrationQueue = emptyList(),
                    showDailyRewardDialog = false,
                    isClaimingDailyReward = false,
                    dailyClaimError = null,
                    tutorialSessionActive = tutorialActive,
                    onCompleteOnboarding = { _, _, _ -> error("unused") },
                    onUpdateProfile = { _, _ -> error("unused") },
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onSetTutorialStep = { tutorialStep = it },
                    onFinishOrSkipTutorial = { tutorialActive = false },
                    onAddTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onUpdateTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onDeleteTransaction = { error("unused") },
                    onCreateCategory = { _, _, _ -> error("unused") },
                    onUpdateCategory = { _, _, _, _ -> error("unused") },
                    onDeleteCategory = { error("unused") },
                    onOpenDailyRewardDialog = {},
                    onDismissDailyRewardDialog = {},
                    onClaimDailyReward = {},
                    onDismissCurrentCelebration = {},
                    onRetryInitialization = {},
                    destinationSlots = testDestinationSlots,
                )
            }
        }

        // Phase 1 compatibility: walkthrough reaches hidden Goals tab (step 4) and hidden/visible tabs cleanly
        composeRule.onNodeWithTag("tutorial_overlay_card", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("App Tour · Step 1 of 8").assertIsDisplayed()
        repeat(4) {
            composeRule.onNodeWithTag("tutorial_next_button").performClick()
        }
        composeRule.onNodeWithText("Savings Goals & Milestones").assertIsDisplayed()
        composeRule.onNodeWithTag("dest_goals").assertIsDisplayed()
        composeRule.onNodeWithTag("tutorial_skip_button").performClick()

        // Guest sees Guest navigation (Goals hidden, Rewards visible)
        composeRule.onAllNodesWithTag("bottom_nav_goals").assertCountEquals(0)
        composeRule.onNodeWithTag("bottom_nav_rewards").assertExists()

        // Phase 2 compatibility: switching to signed-in account switches navigation cleanly (Rewards hidden, Goals visible)
        activeOwnerUid = "uid_elena"
        activeAuth = CloudAuthState.SignedIn(CloudAuthUser("uid_elena", "elena@lucy.test"))
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("bottom_nav_rewards").assertCountEquals(0)
        composeRule.onNodeWithTag("bottom_nav_goals").assertExists()

        // Signing out restores Guest layout cleanly without leaking signed-in config
        activeOwnerUid = null
        activeAuth = CloudAuthState.SignedOut
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("bottom_nav_goals").assertCountEquals(0)
        composeRule.onNodeWithTag("bottom_nav_rewards").assertExists()
    }

    @Test
    fun stage3GoalsFabOpensGoalSheetTransactionsNeverOpensAnalyticsAndGoalsManageWorks() {
        var activeGoals by mutableStateOf<List<GoalWithSummary>>(emptyList())
        var addTxnCalled by mutableStateOf(false)
        val currency = CurrencyInfo("USD", 2u, "US$", "US Dollar")
        var backDispatcher: OnBackPressedDispatcher? = null

        composeRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                LucyAppRoot(
                    uiState = sampleReadyState(goals = activeGoals),
                    celebrationQueue = emptyList(),
                    showDailyRewardDialog = false,
                    isClaimingDailyReward = false,
                    dailyClaimError = null,
                    tutorialSessionActive = false,
                    onCompleteOnboarding = { _, _, _ -> error("unused") },
                    onUpdateProfile = { _, _ -> error("unused") },
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onAddTransaction = { id, kind, _, curr, catId, desc, notes, localDate ->
                        addTxnCalled = true
                        AppResult.Success(
                            TransactionEntity(
                                id = id,
                                kind = kind.name,
                                amountMinor = 1_000L,
                                currency = curr,
                                categoryId = catId,
                                description = desc,
                                notes = notes,
                                localDate = localDate,
                                timezoneId = "UTC",
                                createdAtMs = 1L,
                            ),
                        )
                    },
                    onUpdateTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onDeleteTransaction = { error("unused") },
                    onCreateCategory = { _, _, _ -> error("unused") },
                    onUpdateCategory = { _, _, _, _ -> error("unused") },
                    onDeleteCategory = { error("unused") },
                    onOpenDailyRewardDialog = {},
                    onDismissDailyRewardDialog = {},
                    onClaimDailyReward = {},
                    onDismissCurrentCelebration = {},
                    onRetryInitialization = {},
                    destinationSlots = testDestinationSlots.copy(
                        goalsWithCreate = { onOpenGoalDetail, showCreateGoalSheet, onDismissCreateGoalSheet ->
                            GoalsContent(
                                uiState = GoalsUiState.Ready(
                                    activeCurrency = "USD",
                                    todayIsoDate = "2026-12-02",
                                    overallSavings = null,
                                    activeGoals = activeGoals,
                                    completedGoals = emptyList(),
                                    archivedGoals = emptyList(),
                                    currencies = listOf(currency),
                                ),
                                onOpenGoalDetail = onOpenGoalDetail,
                                showCreateGoalSheet = showCreateGoalSheet,
                                onDismissCreateGoalSheet = onDismissCreateGoalSheet,
                                onCreateGoal = { id, name, desc, _, curr, deadline, icon, color ->
                                    val entity = GoalEntity(
                                        id = id,
                                        name = name,
                                        description = desc,
                                        targetMinor = 50_000L,
                                        currency = curr,
                                        deadlineDate = deadline,
                                        icon = icon,
                                        color = color,
                                        archivedAtMs = null,
                                        completedAtMs = null,
                                        rewardGranted = false,
                                        createdAtMs = 1L,
                                    )
                                    activeGoals = listOf(
                                        GoalWithSummary(
                                            goal = entity,
                                            summary = GoalSummary(
                                                balanceMinor = 0L,
                                                targetMinor = 50_000L,
                                                remainingMinor = 50_000L,
                                                progressBps = 0u,
                                                progressPercent = 0u,
                                                isOverfunded = false,
                                                overfundedMinor = 0L,
                                                status = GoalStatus.ACTIVE,
                                            ),
                                            milestones = emptyList(),
                                            activeEntryCount = 0,
                                        ),
                                    )
                                    AppResult.Success(entity)
                                },
                                onContribute = { goalId, _, _, _ ->
                                    val existing = activeGoals.first { it.goal.id == goalId }
                                    val updated = existing.copy(
                                        summary = existing.summary.copy(
                                            balanceMinor = 10_000L,
                                            remainingMinor = 40_000L,
                                            progressBps = 2_000u,
                                            progressPercent = 20u,
                                        ),
                                        activeEntryCount = existing.activeEntryCount + 1,
                                    )
                                    activeGoals = listOf(updated)
                                    AppResult.Success(GoalMutationOutcome(updated.summary, completedNow = false))
                                },
                                onWithdraw = { _, _, _, _ -> error("unused") },
                                onRestoreGoal = { AppResult.Success(Unit) },
                            )
                        },
                    ),
                )
            }
        }

        // 1. Tapping Transactions from Home's Recent Transactions "See all" opens Transactions, not Analytics.
        composeRule.onNodeWithTag("home_dashboard_list").performScrollToNode(hasText("Recent Transactions (0)"))
        composeRule.onNodeWithTag("home_recent_see_all")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithTag("dest_transactions").assertIsDisplayed()
        composeRule.onAllNodesWithTag("dest_analytics").assertCountEquals(0)

        // 2. Bottom nav Transactions opens Transactions, and Bottom nav Analytics opens Analytics.
        composeRule.onNodeWithTag("bottom_nav_home").performClick()
        composeRule.onNodeWithTag("bottom_nav_transactions").performClick()
        composeRule.onNodeWithTag("dest_transactions").assertIsDisplayed()
        composeRule.onAllNodesWithTag("dest_analytics").assertCountEquals(0)

        composeRule.onNodeWithTag("bottom_nav_analytics").performClick()
        composeRule.onNodeWithTag("dest_analytics").assertIsDisplayed()
        composeRule.onAllNodesWithTag("dest_transactions").assertCountEquals(0)

        // 3. On Transactions tab, global + FAB opens Add Transaction sheet (never New Savings Goal).
        composeRule.onNodeWithTag("bottom_nav_transactions").performClick()
        composeRule.onNodeWithTag("main_add_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add Transaction").assertIsDisplayed()
        composeRule.onAllNodes(hasText("New Savings Goal")).assertCountEquals(0)
        composeRule.onNodeWithTag("txn_amount_input").performTextInput("10")
        composeRule.onNodeWithText("Save Transaction").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(timeoutMillis = 3_000L) { addTxnCalled }
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasText("Add Transaction")).assertCountEquals(0)

        // 4. On Goals tab, duplicate "New Goal" header button and "Create First Goal" empty CTA are removed;
        // global + FAB opens CreateEditGoalSheet and creates + views + manages goal cleanly.
        composeRule.onNodeWithTag("bottom_nav_goals").performClick()
        composeRule.onNodeWithText("Financial goals").assertIsDisplayed()
        composeRule.onAllNodes(hasText("New Goal")).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Create First Goal")).assertCountEquals(0)

        composeRule.onNodeWithContentDescription("Add savings goal").assertExists()
        composeRule.onNodeWithTag("main_add_fab").performClick()
        composeRule.onNodeWithText("New Savings Goal").assertIsDisplayed()
        composeRule.onAllNodes(hasText("Add Transaction")).assertCountEquals(0)

        composeRule.onNodeWithText("Goal name").performTextInput("Emergency Fund")
        composeRule.onNodeWithText("Target amount (US$ · USD)").performTextInput("500")
        composeRule.onNodeWithText("Create Goal").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodes(hasText("New Savings Goal")).fetchSemanticsNodes().isEmpty()
        }

        composeRule.onNodeWithTag("goals_lazy_column")
            .performScrollToNode(hasText("Emergency Fund"))
        composeRule.onNodeWithText("Emergency Fund").assertIsDisplayed()
        composeRule.onNodeWithTag("goals_lazy_column").performScrollToNode(hasTestTag("goal_quick_add"))
        composeRule.onAllNodesWithTag("goal_quick_add")[0].performClick()
        composeRule.onNodeWithText("Contribute to Emergency Fund").assertIsDisplayed()
        composeRule.onNodeWithTag("goal_amount_input").performTextInput("100")
        composeRule.onNodeWithText("Add Contribution").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodes(hasText("Contribute to Emergency Fund")).fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("goals_lazy_column")
            .performScrollToNode(hasText("20%", substring = true))
        composeRule.onNodeWithText("20%", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("goals_lazy_column").performScrollToNode(hasText("Emergency Fund"))
        composeRule.onNodeWithText("Emergency Fund").performClick()
        composeRule.onNodeWithTag("dest_goal_detail").assertIsDisplayed()
    }
}
