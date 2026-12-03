package com.lucy.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.lucy.app.MainUiState
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.CloudBackupSummary
import com.lucy.app.data.cloud.ConflictResolutionChoice
import com.lucy.app.data.local.GoalMilestoneEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.SyncConflictEntity
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.data.repository.GamificationCelebration
import com.lucy.app.ui.cloud.CloudAccountContent
import com.lucy.app.ui.cloud.CloudAccountUiState
import com.lucy.app.ui.components.GoalMilestoneCelebrationDialog
import com.lucy.app.ui.components.GoalMilestonesDetailCard
import com.lucy.app.ui.components.GoalMilestonesStrip
import com.lucy.app.ui.settings.SettingsScreen
import com.lucy.app.ui.theme.LucyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.CurrencyInfo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class Stage8UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun milestoneStripDetailCardAndCelebrationDialogDisplayAllStates() {
        val milestones = listOf(
            GoalMilestoneEntity("g1:25", "g1", 25, currentlyReached = true, rewardGranted = true, firstReachedAtMs = 1_700_000_000_000L, lastReachedAtMs = 1_700_000_000_000L, rewardEventId = "r1", updatedAtMs = 1_700_000_000_000L),
            GoalMilestoneEntity("g1:50", "g1", 50, currentlyReached = false, rewardGranted = true, firstReachedAtMs = 1_700_000_000_000L, lastReachedAtMs = 1_700_000_000_000L, rewardEventId = "r2", updatedAtMs = 1_700_000_000_000L),
            GoalMilestoneEntity("g1:75", "g1", 75, currentlyReached = false, rewardGranted = false, firstReachedAtMs = null, lastReachedAtMs = null, rewardEventId = null, updatedAtMs = 1_700_000_000_000L),
            GoalMilestoneEntity("g1:100", "g1", 100, currentlyReached = false, rewardGranted = false, firstReachedAtMs = null, lastReachedAtMs = null, rewardEventId = null, updatedAtMs = 1_700_000_000_000L),
        )
        var dismissed = false

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                Column {
                    GoalMilestonesStrip(milestones = milestones, accentColor = Color(0xFF10B981))
                    GoalMilestonesDetailCard(
                        milestones = milestones,
                        accentColor = Color(0xFF10B981),
                        progressBps = 3500,
                        timezoneId = "UTC",
                    )
                    GoalMilestoneCelebrationDialog(
                        celebration = GamificationCelebration.GoalMilestoneReached(
                            goalId = "g1",
                            goalName = "Emergency Fund",
                            milestonePercent = 50,
                            crossedPercents = listOf(25, 50),
                            goalCurrency = "USD",
                            balanceMinor = 5_000L,
                            targetMinor = 10_000L,
                        ),
                        themeId = "classic-lucy",
                        currencies = listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")),
                        onDismiss = { dismissed = true },
                    )
                }
            }
        }

        composeRule.onAllNodesWithContentDescription("25% milestone reached").assertCountEquals(2)
        composeRule.onAllNodesWithContentDescription("50% milestone previously reached").assertCountEquals(2)
        composeRule.onAllNodesWithContentDescription("75% milestone locked").assertCountEquals(2)
        composeRule.onNodeWithText("Goal Milestones").assertIsDisplayed()
        composeRule.onNodeWithText("1 / 4 reached (35%)").assertIsDisplayed()
        composeRule.onNodeWithText("50% Goal Milestone!").assertIsDisplayed()
        composeRule.onNodeWithText("Keep Saving!").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun settingsScreenExposesCloudCardNavigation() {
        var openedCloud = false
        val state = MainUiState.Ready(
            preferences = UserPreferences(onboardingDone = true, themeId = "classic-lucy"),
            profile = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
            activeCurrency = "USD",
            todayIsoDate = "2026-12-01",
            hourOfDay = 10,
            timezoneId = "UTC",
            categories = emptyList(),
            recentTransactions = emptyList(),
            transactionCount = 0,
            currencyTotals = CurrencyTransactionSummary("USD", 0L, 0L, 0L, 0),
            financialOverview = null,
            goals = emptyList(),
            upcomingDeadlineGoals = emptyList(),
            recentGoalEntries = emptyList(),
            overallSavings = null,
            totalXp = 0L,
            totalCoins = 0L,
            supportedCurrencies = listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")),
            coreVersion = "0.1.0",
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                SettingsScreen(
                    state = state,
                    onUpdateProfile = { _, _ -> AppResult.Success(state.profile!!) },
                    onOpenCategoryManager = {},
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onOpenCloudAccount = { openedCloud = true },
                )
            }
        }

        val list = composeRule.onNodeWithTag("settings_list")
        list.performScrollToNode(hasText("Manage Cloud & Sync"))
        composeRule.onNodeWithText("Guest mode (Local only)").assertIsDisplayed()
        composeRule.onNodeWithText("Manage Cloud & Sync").performClick()
        assertTrue(openedCloud)
    }

    @Test
    fun cloudAccountScreenSupportsConsentAuthSyncConflictsAndBackups() {
        var consentAccepted = false
        var resolvedChoice: ConflictResolutionChoice? = null
        var syncNowClicked = false

        val conflict = SyncConflictEntity(
            id = "goal:g1",
            entityType = "goal",
            entityId = "g1",
            displayLabel = "Goal: Emergency",
            localJson = "{}",
            remoteJson = "{}",
            localUpdatedAtMs = 1_700_000_000_000L,
            remoteUpdatedAtMs = 1_700_000_010_000L,
            remoteVersion = 3L,
            reason = "Modified both locally and in the cloud.",
            detectedAtMs = 1_700_000_010_000L,
        )
        val state = CloudAccountUiState(
            authState = CloudAuthState.SignedIn(CloudAuthUser("uid_1", "sam@lucy.test")),
            preferences = UserPreferences(
                cloudConsentAccepted = true,
                cloudConsentTimestampMs = 1_700_000_000_000L,
                cloudConsentVersion = 1,
                cloudSyncEnabled = true,
                cloudBackupEnabled = true,
                lastCloudSyncStatus = "Conflict (1)",
            ),
            pendingOutboxCount = 2,
            conflicts = listOf(conflict),
            backups = listOf(
                CloudBackupSummary("bkp_1", 1_700_000_000_000L, "0.1.0", 1, 3, 12, 4096, "PASSPHRASE"),
            ),
            showConsentDialog = true,
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                CloudAccountContent(
                    state = state,
                    onSignIn = { _, _ -> },
                    onSignUp = { _, _ -> },
                    onSendPasswordReset = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onReauthDelete = { _, _ -> },
                    onDismissReauthDelete = {},
                    onOpenConsentDialog = {},
                    onAcceptConsent = { consentAccepted = true },
                    onDismissConsent = {},
                    onRevokeConsent = {},
                    onSetCloudSyncEnabled = {},
                    onSetCloudBackupEnabled = {},
                    onSyncNow = { syncNowClicked = true },
                    onResolveConflict = { _, choice -> resolvedChoice = choice },
                    onCreateBackup = { _, _ -> },
                    onRefreshBackups = {},
                    onInspectBackupForRestore = { _, _ -> },
                    onConfirmRestoreBackup = {},
                    onDismissRestorePreview = {},
                    onDeleteBackup = {},
                    onDeleteAllBackups = {},
                )
            }
        }

        // Consent modal visible first
        composeRule.onNodeWithText("Cloud Storage & Privacy Consent").assertIsDisplayed()
        composeRule.onNodeWithText("Keep Accepted").performClick()
        assertTrue(consentAccepted)

        // Signed-in status, sync button, conflicts, and backup card interactive
        composeRule.onNodeWithText("sam@lucy.test").assertIsDisplayed()
        val list = composeRule.onNodeWithTag("cloud_account_list")
        list.performScrollToNode(hasText("Sync / Retry Now (2)"))
        composeRule.onNodeWithText("Sync / Retry Now (2)").performClick()
        assertTrue(syncNowClicked)

        list.performScrollToNode(hasText("Goal: Emergency"))
        composeRule.onNodeWithText("Keep Local").performClick()
        assertEquals(ConflictResolutionChoice.KEEP_LOCAL, resolvedChoice)

        list.performScrollToNode(hasText("12 txns · 3 goals · 4 KB"))
        composeRule.onNodeWithText("12 txns · 3 goals · 4 KB").assertIsDisplayed()
    }
}
