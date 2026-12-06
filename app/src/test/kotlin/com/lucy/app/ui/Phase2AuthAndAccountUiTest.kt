package com.lucy.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.lucy.app.MainUiState
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.cloud.AccountTransitionKind
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.EntitlementSource
import com.lucy.app.data.cloud.EntitlementState
import com.lucy.app.data.cloud.EntitlementTier
import com.lucy.app.data.cloud.PendingAccountTransition
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.ui.cloud.CloudAccountContent
import com.lucy.app.ui.cloud.CloudAccountUiState
import com.lucy.app.ui.navigation.LucyAppRoot
import com.lucy.app.ui.onboarding.OnboardingScreen
import com.lucy.app.ui.settings.SettingsScreen
import com.lucy.app.ui.theme.LucyTheme
import com.lucy.app.ui.theme.ThemesScreen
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
class Phase2AuthAndAccountUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleReadyState(
        onboardingDone: Boolean = true,
        profile: ProfileEntity? = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
        authState: CloudAuthState = CloudAuthState.SignedOut,
        entitlement: EntitlementState = EntitlementState(),
        preferences: UserPreferences = UserPreferences(onboardingDone = onboardingDone, themeId = "classic-lucy"),
    ): MainUiState.Ready = MainUiState.Ready(
        preferences = preferences,
        profile = profile,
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
        totalCoins = 100L,
        supportedCurrencies = listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")),
        coreVersion = "0.1.0",
        entitlement = entitlement,
        authState = authState,
    )

    private fun assertNoInternalEntitlementOrOwnerLabelsVisible() {
        composeRule.onAllNodes(hasText("Full Unlock", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Entitlement", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Owner", substring = true, ignoreCase = true)).assertCountEquals(0)
    }

    @Test
    fun settingsHidesEntitlementAndOwnerLabelsEvenWhenServerUnlocked() {
        val unlockedEntitlement = EntitlementState(
            uid = "uid_owner_secret",
            tier = EntitlementTier.FULL_UNLOCK,
            isFullUnlock = true,
            source = EntitlementSource.CUSTOM_CLAIMS,
            verifiedAtMs = 1_764_500_000_000L,
        )
        val signedInUser = CloudAuthUser(uid = "uid_owner_secret", email = "elena@lucy.test")

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                SettingsScreen(
                    state = sampleReadyState(
                        authState = CloudAuthState.SignedIn(signedInUser),
                        entitlement = unlockedEntitlement,
                        preferences = UserPreferences(
                            onboardingDone = true,
                            themeId = "classic-lucy",
                            lastCloudAccountUid = "uid_owner_secret",
                            lastCloudAccountEmail = "elena@lucy.test",
                        ),
                    ),
                    onUpdateProfile = { _, _ -> AppResult.Success(ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L)) },
                    onOpenCategoryManager = {},
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                )
            }
        }
        assertNoInternalEntitlementOrOwnerLabelsVisible()
    }

    @Test
    fun themesScreenHidesFullUnlockEntitlementAndOwnerLabels() {
        val unlockedEntitlement = EntitlementState(
            uid = "uid_owner_secret",
            tier = EntitlementTier.FULL_UNLOCK,
            isFullUnlock = true,
            source = EntitlementSource.CUSTOM_CLAIMS,
            verifiedAtMs = 1_764_500_000_000L,
        )
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                ThemesScreen(
                    activeThemeId = "classic-lucy",
                    favoriteThemeIds = emptySet(),
                    recentThemeIds = emptyList(),
                    userLevel = 1,
                    entitlement = unlockedEntitlement,
                    onSelectTheme = {},
                    onToggleFavorite = {},
                    onNavigateBack = {},
                )
            }
        }
        assertNoInternalEntitlementOrOwnerLabelsVisible()
    }

    @Test
    fun cloudAccountScreenHidesEntitlementAndOwnerLabels() {
        val signedInUser = CloudAuthUser(uid = "uid_owner_secret", email = "elena@lucy.test")
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                CloudAccountContent(
                    state = CloudAccountUiState(authState = CloudAuthState.SignedIn(signedInUser)),
                    onSignIn = { _, _ -> },
                    onSignUp = { _, _ -> },
                    onSendPasswordReset = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onReauthDelete = { _, _ -> },
                    onDismissReauthDelete = {},
                    onOpenConsentDialog = {},
                    onAcceptConsent = {},
                    onDismissConsent = {},
                    onRevokeConsent = {},
                    onSetCloudSyncEnabled = {},
                    onSetCloudBackupEnabled = {},
                    onSyncNow = {},
                    onResolveConflict = { _, _ -> },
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
        assertNoInternalEntitlementOrOwnerLabelsVisible()
    }

    @Test
    fun onboardingStep4SupportsEmailValidationAccountCreationAndNextToSummary() {
        var authState by mutableStateOf<CloudAuthState>(CloudAuthState.SignedOut)
        var signedUpEmail: String? = null
        var googleSignInCount = 0

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")),
                    categoryCount = 13,
                    authState = authState,
                    onSignUpWithEmail = { email, _ ->
                        signedUpEmail = email
                        val user = CloudAuthUser("uid_new", email, isNewUser = true)
                        authState = CloudAuthState.SignedIn(user)
                        AppResult.Success(user)
                    },
                    onSignInWithEmail = { _, _ ->
                        AppResult.Failure(AppError.Validation("Incorrect email or password."))
                    },
                    onSignInWithGoogle = {
                        googleSignInCount += 1
                        val user = CloudAuthUser("uid_g", "elena@google.test", isNewUser = false)
                        authState = CloudAuthState.SignedIn(user)
                        AppResult.Success(user)
                    },
                    onSignOutAccount = {
                        authState = CloudAuthState.SignedOut
                        AppResult.Success(Unit)
                    },
                    onComplete = { name, currency, theme ->
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        // Advance Step 1 -> Step 2A (Name) -> Step 2B (Currency) -> Step 3 -> Step 4
        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.onNodeWithTag("onboarding_name_input").performTextInput("Maya")
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()

        // Step 4 Optional Account
        composeRule.onNodeWithText("Step 4 of 5").assertIsDisplayed()
        composeRule.onNodeWithText("Optional Account & Sync").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_account_skip_button").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_google_button").performScrollTo().assertIsDisplayed()

        // Typing an invalid email must NOT show validation error while typing
        composeRule.onNodeWithTag("onboarding_account_email_input").performScrollTo().performTextInput("bad-email")
        composeRule.onAllNodes(hasText("Enter a valid email address (for example, name@example.com).")).assertCountEquals(0)

        // Losing focus (moving focus to password field) triggers validation error, and submit is blocked
        composeRule.onNodeWithTag("onboarding_account_password_input").performScrollTo().performClick()
        composeRule.onNodeWithText("Enter a valid email address (for example, name@example.com).").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_account_submit_button").performScrollTo().performClick()
        assertEquals(null, signedUpEmail)

        // While typing valid email, error clears immediately; submit validates and creates account cleanly
        composeRule.onNodeWithTag("onboarding_account_email_input").performScrollTo().performTextReplacement("maya@lucy.test")
        composeRule.onNodeWithTag("onboarding_account_password_input").performScrollTo().performTextInput("strongpass123")
        composeRule.onNodeWithTag("onboarding_account_submit_button").performScrollTo().performClick()

        assertEquals("maya@lucy.test", signedUpEmail)
        composeRule.onNodeWithTag("onboarding_account_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_account_signed_in_card").performScrollTo().assertIsDisplayed()
        assertNoInternalEntitlementOrOwnerLabelsVisible()

        // Next moves to Step 5 showing signed-in account in setup summary
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithText("You're All Set, Maya!").assertIsDisplayed()
        composeRule.onNodeWithText("Account: maya@lucy.test", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun returningUserWithSignedInAccountGoesStraightToDashboard() {
        val returningState = sampleReadyState(
            onboardingDone = true,
            authState = CloudAuthState.SignedIn(CloudAuthUser("uid_ret", "returning@lucy.test")),
            preferences = UserPreferences(
                onboardingDone = true,
                themeId = "classic-lucy",
                lastCloudAccountUid = "uid_ret",
                lastCloudAccountEmail = "returning@lucy.test",
            ),
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                LucyAppRoot(
                    uiState = returningState,
                    celebrationQueue = emptyList(),
                    showDailyRewardDialog = false,
                    isClaimingDailyReward = false,
                    dailyClaimError = null,
                    tutorialSessionActive = false,
                    onCompleteOnboarding = { _, _, _ -> AppResult.Success(returningState.profile!!) },
                    onUpdateProfile = { _, _ -> AppResult.Success(returningState.profile!!) },
                    onSelectTheme = {},
                    onSetMotionPreference = {},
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
                )
            }
        }

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasText("Total Saved (Active Goals)"))
        composeRule.onNodeWithText("Total Saved (Active Goals)").assertIsDisplayed()
        composeRule.onAllNodesWithTag("onboarding_get_started_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("tutorial_overlay_card").assertCountEquals(0)
    }

    @Test
    fun settingsDisplaysSignedInEmailValidityStatusAndDirectSignOutButton() {
        var signOutCount = 0
        val readyState = sampleReadyState(
            authState = CloudAuthState.SignedIn(CloudAuthUser("uid_set", "alex@lucy.test")),
            preferences = UserPreferences(
                onboardingDone = true,
                themeId = "classic-lucy",
                cloudSyncEnabled = true,
                lastCloudAccountUid = "uid_set",
                lastCloudAccountEmail = "alex@lucy.test",
            ),
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                SettingsScreen(
                    state = readyState,
                    onUpdateProfile = { _, _ -> AppResult.Success(readyState.profile!!) },
                    onOpenCategoryManager = {},
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onSignOutAccount = {
                        signOutCount += 1
                        AppResult.Success(Unit)
                    },
                )
            }
        }

        val list = composeRule.onNodeWithTag("settings_list")
        list.performScrollToNode(hasText("Manage Cloud & Sync"))
        composeRule.onNodeWithText("Signed in · Cloud sync active").assertIsDisplayed()
        composeRule.onNodeWithText("alex@lucy.test").assertIsDisplayed()
        composeRule.onNodeWithText("Valid email format").assertIsDisplayed()
        assertNoInternalEntitlementOrOwnerLabelsVisible()

        list.performScrollToNode(hasText("Sign Out"))
        composeRule.onNodeWithTag("settings_sign_out_button").performClick()
        assertEquals(1, signOutCount)
    }

    @Test
    fun cloudAccountScreenShowsInlineValidationAndPendingAccountTransitionControls() {
        var keptGuestData = false
        var clearedAndSwitched = false
        var cancelledSwitch = false

        val transition = PendingAccountTransition(
            kind = AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN,
            targetUid = "uid_existing",
            targetEmail = "existing@lucy.test",
            previousOwnerUid = null,
            localTransactionCount = 3,
            localGoalCount = 1,
            isNewAccount = false,
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                CloudAccountContent(
                    state = CloudAccountUiState(
                        authState = CloudAuthState.SignedIn(CloudAuthUser("uid_existing", "existing@lucy.test")),
                        pendingAccountTransition = transition,
                        preferences = UserPreferences(cloudConsentAccepted = true, cloudSyncEnabled = false),
                    ),
                    onSignIn = { _, _ -> },
                    onSignUp = { _, _ -> },
                    onSendPasswordReset = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onReauthDelete = { _, _ -> },
                    onDismissReauthDelete = {},
                    onOpenConsentDialog = {},
                    onAcceptConsent = {},
                    onDismissConsent = {},
                    onRevokeConsent = {},
                    onSetCloudSyncEnabled = {},
                    onSetCloudBackupEnabled = {},
                    onSyncNow = {},
                    onResolveConflict = { _, _ -> },
                    onCreateBackup = { _, _ -> },
                    onRefreshBackups = {},
                    onInspectBackupForRestore = { _, _ -> },
                    onConfirmRestoreBackup = {},
                    onDismissRestorePreview = {},
                    onDeleteBackup = {},
                    onDeleteAllBackups = {},
                    onConfirmKeepLocalData = { keptGuestData = true },
                    onConfirmSwitchCleanLedger = { clearedAndSwitched = true },
                    onCancelAccountSwitch = { cancelledSwitch = true },
                )
            }
        }

        // Transition card is displayed and Sync Now button is disabled until transition resolves
        composeRule.onNodeWithTag("cloud_account_transition_card").assertIsDisplayed()
        val list = composeRule.onNodeWithTag("cloud_account_list")
        list.performScrollToNode(hasText("Sync Now"))
        composeRule.onNodeWithText("Sync Now").assertIsNotEnabled()

        list.performScrollToNode(hasText("Keep Guest Data in This Account"))
        composeRule.onNodeWithTag("cloud_transition_keep_local_button").performClick()
        assertTrue(keptGuestData)
        composeRule.onNodeWithTag("cloud_transition_clear_local_button").performClick()
        assertTrue(clearedAndSwitched)
        composeRule.onNodeWithTag("cloud_transition_cancel_button").performClick()
        assertTrue(cancelledSwitch)
        assertNoInternalEntitlementOrOwnerLabelsVisible()
    }
}
