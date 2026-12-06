package com.lucy.app.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import com.lucy.app.ui.adaptive.LucyResponsiveContent
import com.lucy.app.ui.adaptive.LucyWindowSize
import com.lucy.app.ui.adaptive.LocalLucyWindowSize
import com.lucy.app.ui.adaptive.ProvideLucyWindowSize
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalMascotConfig
import com.lucy.app.ui.theme.LocalReducedMotion
import com.lucy.app.MainUiState
import com.lucy.app.R
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.backup.BackupPreview
import com.lucy.app.data.cloud.AuthCredentialHelper
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.PendingAccountTransition
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.DashboardPreferencesConfig
import com.lucy.app.data.prefs.MascotPreferencesConfig
import com.lucy.app.data.prefs.MotionPreference
import com.lucy.app.data.prefs.NavigationPreferencesConfig
import com.lucy.app.data.prefs.ThemePreferencesConfig
import com.lucy.app.data.prefs.UserCustomTheme
import com.lucy.app.data.repository.GamificationCelebration
import com.lucy.app.data.repository.ShopPurchaseOutcome
import com.lucy.app.ui.analytics.AnalyticsScreen
import com.lucy.app.ui.cloud.CloudAccountScreen
import com.lucy.app.ui.components.AchievementUnlockDialog
import com.lucy.app.ui.components.AddEditTransactionSheet
import com.lucy.app.ui.components.CategoryManagerSheet
import com.lucy.app.ui.components.CollectibleUnlockDialog
import com.lucy.app.ui.components.DailyClaimSummaryDialog
import com.lucy.app.ui.components.DailyRewardDialog
import com.lucy.app.ui.components.GoalMilestoneCelebrationDialog
import com.lucy.app.ui.components.LessonCompletedCelebrationDialog
import com.lucy.app.ui.components.LevelUpCelebrationDialog
import com.lucy.app.ui.components.LucyErrorState
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.components.MissionClaimCelebrationDialog
import com.lucy.app.ui.components.ThemeBackground
import com.lucy.app.ui.currency.CurrencyExchangeScreen
import com.lucy.app.ui.feedback.LocalLucyFeedback
import com.lucy.app.ui.goals.GoalDetailScreen
import com.lucy.app.ui.goals.GoalsScreen
import com.lucy.app.ui.home.HomeScreen
import com.lucy.app.ui.mascot.MascotCustomizationScreen
import com.lucy.app.ui.onboarding.OnboardingScreen
import com.lucy.app.ui.rewards.RewardsScreen
import com.lucy.app.ui.settings.NavigationCustomizationScreen
import com.lucy.app.ui.settings.SettingsScreen
import com.lucy.app.ui.theme.ThemesScreen
import com.lucy.app.ui.transactions.TransactionsScreen
import com.lucy.app.ui.tutorial.LucyTutorialOverlay
import com.lucy.app.ui.tutorial.LucyTutorialSteps
import uniffi.lucy_core.TransactionKind

data class LucyDestinationSlots(
    val transactions: (@Composable (onOpenAddTransaction: () -> Unit) -> Unit)? = null,
    val goals: (@Composable (onOpenGoalDetail: (String) -> Unit) -> Unit)? = null,
    val goalsWithCreate: (@Composable (onOpenGoalDetail: (String) -> Unit, showCreateGoalSheet: Boolean, onDismissCreateGoalSheet: () -> Unit) -> Unit)? = null,
    val goalDetail: (@Composable (goalId: String, onNavigateBack: () -> Unit) -> Unit)? = null,
    val analytics: (@Composable (onOpenAddTransaction: () -> Unit) -> Unit)? = null,
    val rewards: (@Composable (onOpenDailyClaim: () -> Unit) -> Unit)? = null,
    val cloudAccount: (@Composable () -> Unit)? = null,
    val currencyExchange: (@Composable () -> Unit)? = null,
)

@Composable
fun LucyAppRoot(
    uiState: MainUiState,
    celebrationQueue: List<GamificationCelebration>,
    showDailyRewardDialog: Boolean,
    isClaimingDailyReward: Boolean,
    dailyClaimError: String?,
    tutorialSessionActive: Boolean = false,
    livePreviewThemeConfig: ThemePreferencesConfig? = null,
    onLivePreviewThemeConfigChange: (ThemePreferencesConfig?) -> Unit = {},
    onCompleteOnboarding: suspend (String, String, String) -> AppResult<ProfileEntity>,
    onSkipOnboarding: suspend (String, String, String) -> AppResult<ProfileEntity> = { name, currency, theme ->
        onCompleteOnboarding(name.ifBlank { "Friend" }, currency, theme)
    },
    onSetOnboardingStep: (Int) -> Unit = {},
    onSetPreferredName: (String) -> Unit = {},
    onPreviewOnboardingTheme: (String) -> Unit = {},
    onSetAppearanceMode: (AppearanceMode) -> Unit = {},
    onSetCustomThemeColor: (String?) -> Unit = {},
    onUpdateThemeConfig: (ThemePreferencesConfig) -> Unit = {},
    onSaveCustomTheme: (UserCustomTheme) -> Unit = {},
    onDeleteCustomTheme: (String) -> Unit = {},
    onResetDefaultTheme: () -> Unit = {},
    onSignInWithEmail: suspend (String, String) -> AppResult<CloudAuthUser> = { _, _ ->
        AppResult.Failure(AppError.Unexpected("Account sign-in unavailable."))
    },
    onSignUpWithEmail: suspend (String, String) -> AppResult<CloudAuthUser> = { _, _ ->
        AppResult.Failure(AppError.Unexpected("Account creation unavailable."))
    },
    onSignInWithGoogleIdToken: suspend (String) -> AppResult<CloudAuthUser> = { _ ->
        AppResult.Failure(AppError.Unexpected("Google Sign-In unavailable."))
    },
    onSendPasswordReset: suspend (String) -> AppResult<Unit> = { _ ->
        AppResult.Failure(AppError.Unexpected("Password reset unavailable."))
    },
    onSignOutAccount: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) },
    onConfirmKeepLocalDataForAccount: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) },
    onConfirmSwitchToCleanAccountLedger: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) },
    onCancelAccountSwitchAndSignOut: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) },
    onStartTutorial: (Boolean) -> Unit = {},
    onSetTutorialStep: (Int) -> Unit = {},
    onPauseTutorial: (Int) -> Unit = {},
    onFinishOrSkipTutorial: () -> Unit = {},
    onUpdateProfile: suspend (String, String) -> AppResult<ProfileEntity>,
    onSelectTheme: (String) -> Unit,
    onToggleFavoriteTheme: (String) -> Unit = {},
    onSetMotionPreference: (MotionPreference) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit = {},
    onSetHapticsEnabled: (Boolean) -> Unit = {},
    onSetParticlesEnabled: (Boolean) -> Unit = {},
    onSetDailyReminderEnabled: (Boolean) -> Unit = {},
    onSetGoalReminderEnabled: (Boolean) -> Unit = {},
    onSetDailyReminderHour: (Int) -> Unit = {},
    onExportBackupJson: suspend () -> AppResult<String> = {
        AppResult.Failure(AppError.Unexpected("Backup export unavailable."))
    },
    onInspectBackupJson: suspend (String) -> AppResult<BackupPreview> = {
        AppResult.Failure(AppError.Unexpected("Backup restore unavailable."))
    },
    onImportBackupJson: suspend (String) -> AppResult<BackupPreview> = {
        AppResult.Failure(AppError.Unexpected("Backup restore unavailable."))
    },
    onAddTransaction: suspend (
        id: String,
        kind: TransactionKind,
        amountInput: String,
        currency: String,
        categoryId: String?,
        description: String,
        notes: String?,
        localDate: String,
    ) -> AppResult<TransactionEntity>,
    onUpdateTransaction: suspend (
        id: String,
        kind: TransactionKind,
        amountInput: String,
        currency: String,
        categoryId: String?,
        description: String,
        notes: String?,
        localDate: String,
    ) -> AppResult<TransactionEntity>,
    onDeleteTransaction: suspend (String) -> AppResult<Unit>,
    onCreateCategory: suspend (String, String, String) -> AppResult<CategoryEntity>,
    onUpdateCategory: suspend (String, String, String, String) -> AppResult<CategoryEntity>,
    onDeleteCategory: suspend (String) -> AppResult<Unit>,
    onOpenDailyRewardDialog: () -> Unit,
    onDismissDailyRewardDialog: () -> Unit,
    onClaimDailyReward: () -> Unit,
    onDismissCurrentCelebration: () -> Unit,
    onRetryInitialization: () -> Unit,
    onSaveNavigationConfig: suspend (NavigationPreferencesConfig) -> Unit = {},
    onResetNavigationConfig: suspend () -> Unit = {},
    onSaveDashboardConfig: suspend (DashboardPreferencesConfig) -> Unit = {},
    onResetDashboardConfig: suspend () -> Unit = {},
    onSaveMascotConfig: suspend (MascotPreferencesConfig) -> AppResult<MascotPreferencesConfig> = {
        AppResult.Success(it)
    },
    onResetMascotConfig: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) },
    onPurchaseShopItem: suspend (String) -> AppResult<ShopPurchaseOutcome> = {
        AppResult.Failure(AppError.Unexpected("Coin Shop unavailable."))
    },
    pendingDeepLinkUri: Uri? = null,
    onDeepLinkConsumed: () -> Unit = {},
    destinationSlots: LucyDestinationSlots = LucyDestinationSlots(),
) {
    when (uiState) {
        MainUiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                LucyLoadingState(message = stringResource(R.string.lucy_msg_loading))
            }
        }

        is MainUiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                LucyErrorState(
                    title = stringResource(R.string.app_name),
                    message = uiState.error.userMessage,
                    actionLabel = "Retry",
                    onAction = onRetryInitialization,
                )
            }
        }

        is MainUiState.Ready -> {
            // Returning/existing users (onboardingDone or pre-existing profile) go straight to Dashboard.
            val showOnboarding = !uiState.preferences.onboardingDone && uiState.profile == null
            if (showOnboarding) {
                val context = LocalContext.current
                val activity = remember(context) { context.findActivityOrNull() }
                val themeCfg = uiState.effectiveThemeConfig()
                OnboardingScreen(
                    initialName = uiState.profile?.displayName?.takeIf { it.isNotBlank() }
                        ?: uiState.preferences.preferredName,
                    initialCurrency = uiState.activeCurrency,
                    initialThemeId = themeCfg.themeId,
                    currencies = uiState.supportedCurrencies,
                    categoryCount = uiState.categories.size,
                    initialStep = uiState.preferences.onboardingStep,
                    initialAppearanceMode = themeCfg.appearanceMode,
                    initialCustomColorHex = themeCfg.customPrimaryHex,
                    initialSoundEnabled = uiState.preferences.soundEnabled,
                    initialHapticsEnabled = uiState.preferences.hapticsEnabled,
                    particlesEnabled = themeCfg.particlesEnabled,
                    authState = uiState.authState,
                    pendingAccountTransition = uiState.pendingAccountTransition,
                    onSignInWithEmail = onSignInWithEmail,
                    onSignUpWithEmail = onSignUpWithEmail,
                    onSignInWithGoogle = {
                        val hostActivity = activity
                            ?: return@OnboardingScreen AppResult.Failure(
                                AppError.Validation("Google Sign-In requires an active screen context."),
                            )
                        when (val tokenRes = AuthCredentialHelper.fetchGoogleIdToken(hostActivity)) {
                            is AppResult.Success -> onSignInWithGoogleIdToken(tokenRes.data)
                            is AppResult.Failure -> tokenRes
                        }
                    },
                    onSendPasswordReset = onSendPasswordReset,
                    onSignOutAccount = onSignOutAccount,
                    onConfirmKeepLocalDataForAccount = onConfirmKeepLocalDataForAccount,
                    onConfirmSwitchToCleanAccountLedger = onConfirmSwitchToCleanAccountLedger,
                    onCancelAccountSwitchAndSignOut = onCancelAccountSwitchAndSignOut,
                    onStepChanged = onSetOnboardingStep,
                    onPreferredNameChanged = onSetPreferredName,
                    onSelectThemePreview = onPreviewOnboardingTheme,
                    onSelectAppearanceMode = onSetAppearanceMode,
                    onSelectCustomColor = onSetCustomThemeColor,
                    onSetSoundEnabled = onSetSoundEnabled,
                    onSetHapticsEnabled = onSetHapticsEnabled,
                    onSetParticlesEnabled = onSetParticlesEnabled,
                    onComplete = onCompleteOnboarding,
                    onSkip = onSkipOnboarding,
                    onCompleteAndStartTutorial = { name, currency, theme ->
                        onCompleteOnboarding(name, currency, theme).also { result ->
                            if (result is AppResult.Success) {
                                onStartTutorial(true)
                            }
                        }
                    },
                )
            } else {
                LucyMainShell(
                    state = uiState,
                    celebrationQueue = celebrationQueue,
                    showDailyRewardDialog = showDailyRewardDialog,
                    isClaimingDailyReward = isClaimingDailyReward,
                    dailyClaimError = dailyClaimError,
                    tutorialSessionActive = tutorialSessionActive,
                    livePreviewThemeConfig = livePreviewThemeConfig,
                    onLivePreviewThemeConfigChange = onLivePreviewThemeConfigChange,
                    onSetAppearanceMode = onSetAppearanceMode,
                    onSetCustomThemeColor = onSetCustomThemeColor,
                    onUpdateThemeConfig = onUpdateThemeConfig,
                    onSaveCustomTheme = onSaveCustomTheme,
                    onDeleteCustomTheme = onDeleteCustomTheme,
                    onResetDefaultTheme = onResetDefaultTheme,
                    onSignOutAccount = onSignOutAccount,
                    onStartTutorial = onStartTutorial,
                    onSetTutorialStep = onSetTutorialStep,
                    onPauseTutorial = onPauseTutorial,
                    onFinishOrSkipTutorial = onFinishOrSkipTutorial,
                    onUpdateProfile = onUpdateProfile,
                    onSelectTheme = onSelectTheme,
                    onToggleFavoriteTheme = onToggleFavoriteTheme,
                    onSetMotionPreference = onSetMotionPreference,
                    onSetSoundEnabled = onSetSoundEnabled,
                    onSetHapticsEnabled = onSetHapticsEnabled,
                    onSetParticlesEnabled = onSetParticlesEnabled,
                    onSetDailyReminderEnabled = onSetDailyReminderEnabled,
                    onSetGoalReminderEnabled = onSetGoalReminderEnabled,
                    onSetDailyReminderHour = onSetDailyReminderHour,
                    onExportBackupJson = onExportBackupJson,
                    onInspectBackupJson = onInspectBackupJson,
                    onImportBackupJson = onImportBackupJson,
                    onAddTransaction = onAddTransaction,
                    onUpdateTransaction = onUpdateTransaction,
                    onDeleteTransaction = onDeleteTransaction,
                    onCreateCategory = onCreateCategory,
                    onUpdateCategory = onUpdateCategory,
                    onDeleteCategory = onDeleteCategory,
                    onOpenDailyRewardDialog = onOpenDailyRewardDialog,
                    onDismissDailyRewardDialog = onDismissDailyRewardDialog,
                    onClaimDailyReward = onClaimDailyReward,
                    onDismissCurrentCelebration = onDismissCurrentCelebration,
                    onSaveNavigationConfig = onSaveNavigationConfig,
                    onResetNavigationConfig = onResetNavigationConfig,
                    onSaveDashboardConfig = onSaveDashboardConfig,
                    onResetDashboardConfig = onResetDashboardConfig,
                    onSaveMascotConfig = onSaveMascotConfig,
                    onResetMascotConfig = onResetMascotConfig,
                    onPurchaseShopItem = onPurchaseShopItem,
                    pendingDeepLinkUri = pendingDeepLinkUri,
                    onDeepLinkConsumed = onDeepLinkConsumed,
                    destinationSlots = destinationSlots,
                )
            }
        }
    }
}

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LucyMainShell(
    state: MainUiState.Ready,
    celebrationQueue: List<GamificationCelebration>,
    showDailyRewardDialog: Boolean,
    isClaimingDailyReward: Boolean,
    dailyClaimError: String?,
    tutorialSessionActive: Boolean,
    livePreviewThemeConfig: ThemePreferencesConfig?,
    onLivePreviewThemeConfigChange: (ThemePreferencesConfig?) -> Unit,
    onSetAppearanceMode: (AppearanceMode) -> Unit,
    onSetCustomThemeColor: (String?) -> Unit,
    onUpdateThemeConfig: (ThemePreferencesConfig) -> Unit,
    onSaveCustomTheme: (UserCustomTheme) -> Unit,
    onDeleteCustomTheme: (String) -> Unit,
    onResetDefaultTheme: () -> Unit,
    onSignOutAccount: suspend () -> AppResult<Unit>,
    onStartTutorial: (Boolean) -> Unit,
    onSetTutorialStep: (Int) -> Unit,
    onPauseTutorial: (Int) -> Unit,
    onFinishOrSkipTutorial: () -> Unit,
    onUpdateProfile: suspend (String, String) -> AppResult<ProfileEntity>,
    onSelectTheme: (String) -> Unit,
    onToggleFavoriteTheme: (String) -> Unit,
    onSetMotionPreference: (MotionPreference) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetHapticsEnabled: (Boolean) -> Unit,
    onSetParticlesEnabled: (Boolean) -> Unit,
    onSetDailyReminderEnabled: (Boolean) -> Unit,
    onSetGoalReminderEnabled: (Boolean) -> Unit,
    onSetDailyReminderHour: (Int) -> Unit,
    onExportBackupJson: suspend () -> AppResult<String>,
    onInspectBackupJson: suspend (String) -> AppResult<BackupPreview>,
    onImportBackupJson: suspend (String) -> AppResult<BackupPreview>,
    onAddTransaction: suspend (
        id: String,
        kind: TransactionKind,
        amountInput: String,
        currency: String,
        categoryId: String?,
        description: String,
        notes: String?,
        localDate: String,
    ) -> AppResult<TransactionEntity>,
    onUpdateTransaction: suspend (
        id: String,
        kind: TransactionKind,
        amountInput: String,
        currency: String,
        categoryId: String?,
        description: String,
        notes: String?,
        localDate: String,
    ) -> AppResult<TransactionEntity>,
    onDeleteTransaction: suspend (String) -> AppResult<Unit>,
    onCreateCategory: suspend (String, String, String) -> AppResult<CategoryEntity>,
    onUpdateCategory: suspend (String, String, String, String) -> AppResult<CategoryEntity>,
    onDeleteCategory: suspend (String) -> AppResult<Unit>,
    onOpenDailyRewardDialog: () -> Unit,
    onDismissDailyRewardDialog: () -> Unit,
    onClaimDailyReward: () -> Unit,
    onDismissCurrentCelebration: () -> Unit,
    onSaveNavigationConfig: suspend (NavigationPreferencesConfig) -> Unit,
    onResetNavigationConfig: suspend () -> Unit,
    onSaveDashboardConfig: suspend (DashboardPreferencesConfig) -> Unit,
    onResetDashboardConfig: suspend () -> Unit,
    onSaveMascotConfig: suspend (MascotPreferencesConfig) -> AppResult<MascotPreferencesConfig>,
    onResetMascotConfig: suspend () -> AppResult<Unit>,
    onPurchaseShopItem: suspend (String) -> AppResult<ShopPurchaseOutcome>,
    pendingDeepLinkUri: Uri?,
    onDeepLinkConsumed: () -> Unit,
    destinationSlots: LucyDestinationSlots,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isHome = currentDestination?.hasRoute<HomeRoute>() == true
    val isGoals = currentDestination?.hasRoute<GoalsRoute>() == true
    val isSettings = currentDestination?.hasRoute<SettingsRoute>() == true
    val isNavigationSettings = currentDestination?.hasRoute<NavigationSettingsRoute>() == true
    val isThemes = currentDestination?.hasRoute<ThemesRoute>() == true
    val isMascotStudio = currentDestination?.hasRoute<MascotStudioRoute>() == true
    val isGoalDetail = currentDestination?.hasRoute<GoalDetailRoute>() == true
    val isCloudAccount = currentDestination?.hasRoute<CloudAccountRoute>() == true
    val isCurrencyExchange = currentDestination?.hasRoute<CurrencyExchangeRoute>() == true
    val isTopLevel = !isSettings && !isNavigationSettings && !isThemes && !isMascotStudio &&
        !isGoalDetail && !isCloudAccount && !isCurrencyExchange
    val feedback = LocalLucyFeedback.current

    var showAddTransactionSheet by rememberSaveable { mutableStateOf(false) }
    var showCreateGoalSheet by rememberSaveable { mutableStateOf(false) }
    var editingHomeTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var showCategoryManager by rememberSaveable { mutableStateOf(false) }
    var homeEditMode by rememberSaveable { mutableStateOf(false) }
    var wasOnHome by remember { mutableStateOf(isHome) }

    LaunchedEffect(isGoals) {
        if (!isGoals) {
            showCreateGoalSheet = false
        }
    }
    LaunchedEffect(isHome) {
        if (!isHome && wasOnHome) {
            homeEditMode = false
        }
        wasOnHome = isHome
    }
    LaunchedEffect(state.activeDashboardOwnerUid) {
        homeEditMode = false
    }
    LaunchedEffect(tutorialSessionActive) {
        if (tutorialSessionActive) {
            homeEditMode = false
        }
    }

    val activeCelebration = celebrationQueue.firstOrNull()
    LaunchedEffect(activeCelebration) {
        if (activeCelebration != null) {
            feedback.playCelebration()
        }
    }

    val isNavGraphReady = currentDestination != null

    fun navigateTopLevel(
        route: Any,
        saveCurrentState: Boolean = isTopLevel,
    ) {
        val startDest = runCatching { navController.graph.findStartDestination().id }.getOrNull() ?: return
        feedback.playTap()
        navController.navigate(route) {
            popUpTo(startDest) {
                saveState = saveCurrentState
            }
            launchSingleTop = true
            restoreState = route != HomeRoute
        }
    }

    LaunchedEffect(pendingDeepLinkUri, isNavGraphReady) {
        if (!isNavGraphReady) return@LaunchedEffect
        val deepLink = pendingDeepLinkUri ?: return@LaunchedEffect
        runCatching {
            navController.navigate(deepLink)
        }
        onDeepLinkConsumed()
    }

    LaunchedEffect(tutorialSessionActive, state.preferences.tutorialStep, isNavGraphReady) {
        if (!isNavGraphReady || !tutorialSessionActive) return@LaunchedEffect
        val targetRoute = LucyTutorialSteps.stepAt(state.preferences.tutorialStep).targetRoute
        navigateTopLevel(targetRoute)
    }

    LaunchedEffect(isThemes) {
        if (!isThemes) {
            onLivePreviewThemeConfigChange(null)
        }
    }

    val activeThemeConfig = state.effectiveThemeConfig()
    val visualThemeConfig = livePreviewThemeConfig ?: activeThemeConfig
    val tonal = com.lucy.app.ui.theme.LocalLucyTonalColors.current
    val isDarkTheme = LocalDarkTheme.current

    CompositionLocalProvider(LocalMascotConfig provides state.activeMascotConfig) {
        ProvideLucyWindowSize {
            val windowSize = LocalLucyWindowSize.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tonal.canvas),
            ) {
                ThemeBackground(particlesEnabled = visualThemeConfig.particlesEnabled)

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
                    topBar = {
                        val barColors = TopAppBarDefaults.topAppBarColors(
                            containerColor = tonal.canvas.copy(alpha = 0.96f),
                        )
                        if (isThemes) {
                            // ThemesScreen provides its own custom Theme Studio TopAppBar
                        } else if (isSettings || isNavigationSettings || isMascotStudio || isGoalDetail || isCloudAccount || isCurrencyExchange) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                TopAppBar(
                                    colors = barColors,
                                    title = {
                                        Text(
                                            text = when {
                                                isSettings -> "Settings"
                                                isNavigationSettings -> "Customize Navigation"
                                                isMascotStudio -> "Mascot Studio"
                                                isCloudAccount -> "Cloud & Sync"
                                                isCurrencyExchange -> "Currency & Rates"
                                                else -> "Goal Details"
                                            },
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    },
                                    navigationIcon = {
                                        IconButton(
                                            onClick = {
                                                feedback.playTap()
                                                navController.popBackStack()
                                            },
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .testTag("top_bar_back_button"),
                                        ) {
                                            Surface(
                                                shape = androidx.compose.foundation.shape.CircleShape,
                                                color = tonal.containerLow,
                                                modifier = Modifier.size(36.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = "Back",
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                        }
                                    }
                                },
                            )
                            LucyHairlineDivider()
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TopAppBar(
                                colors = barColors,
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "L",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                )
                                            }
                                        }
                                        Column {
                                            Text(
                                                text = stringResource(R.string.app_name),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = {
                                            feedback.playTap()
                                            navController.navigate(CurrencyExchangeRoute)
                                        },
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("top_bar_currency_button"),
                                    ) {
                                        Surface(
                                            shape = androidx.compose.foundation.shape.CircleShape,
                                            color = tonal.containerLow,
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.CurrencyExchange,
                                                    contentDescription = "Currency & Rates",
                                                    modifier = Modifier.size(19.dp),
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            feedback.playTap()
                                            navController.navigate(SettingsRoute)
                                        },
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .then(
                                                if (tutorialSessionActive && state.preferences.tutorialStep == 7) {
                                                    Modifier.border(
                                                        2.dp,
                                                        MaterialTheme.colorScheme.primary,
                                                        androidx.compose.foundation.shape.CircleShape,
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .testTag("top_bar_settings_button"),
                                    ) {
                                        Surface(
                                            shape = androidx.compose.foundation.shape.CircleShape,
                                            color = tonal.containerLow,
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Settings,
                                                    contentDescription = "Settings",
                                                    modifier = Modifier.size(19.dp),
                                                )
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                },
                floatingActionButton = {
                    if (isTopLevel && !(isHome && homeEditMode)) {
                        FloatingActionButton(
                            onClick = {
                                feedback.playTap()
                                if (isGoals) {
                                    showCreateGoalSheet = true
                                } else {
                                    showAddTransactionSheet = true
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                            modifier = Modifier
                                .then(
                                    if (tutorialSessionActive && state.preferences.tutorialStep == 2) {
                                        Modifier.border(
                                            2.5.dp,
                                            MaterialTheme.colorScheme.tertiary,
                                            RoundedCornerShape(16.dp),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .testTag("main_add_fab"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(
                                    if (isGoals) R.string.nav_add_goal_action else R.string.nav_add_action,
                                ),
                            )
                        }
                    }
                },
                bottomBar = {
                    if (isTopLevel && windowSize == LucyWindowSize.COMPACT) {
                        val visibleTabs = remember(state.activeNavigationConfig) {
                            state.activeNavigationConfig.visibleTabs().map { NavigationTabCatalog.metaFor(it) }
                        }
                        Surface(
                            color = tonal.cardElevated,
                            shadowElevation = if (tonal.isDark) 0.dp else 8.dp,
                            tonalElevation = if (tonal.isDark) 2.dp else 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (tutorialSessionActive && state.preferences.tutorialStep == 1) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                LucyHairlineDivider()
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp,
                                    modifier = Modifier.testTag("main_bottom_navigation_bar"),
                                ) {
                                    visibleTabs.forEach { tab ->
                                        val selected = when (tab.route) {
                                            HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                                            TransactionsRoute -> currentDestination?.hasRoute<TransactionsRoute>() == true
                                            GoalsRoute -> currentDestination?.hasRoute<GoalsRoute>() == true
                                            AnalyticsRoute -> currentDestination?.hasRoute<AnalyticsRoute>() == true
                                            RewardsRoute -> currentDestination?.hasRoute<RewardsRoute>() == true
                                            else -> false
                                        }
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTopLevel(tab.route) },
                                            colors = NavigationBarItemDefaults.colors(
                                                indicatorColor = MaterialTheme.colorScheme.primary.copy(
                                                    alpha = if (tonal.isDark) 0.22f else 0.14f,
                                                ),
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            ),
                                            icon = {
                                                Icon(
                                                    imageVector = tab.icon,
                                                    contentDescription = stringResource(tab.labelRes),
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(tab.labelRes),
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                )
                                            },
                                            modifier = Modifier.testTag("bottom_nav_${tab.id.storageKey}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                val reducedMotion = LocalReducedMotion.current
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isTopLevel && windowSize != LucyWindowSize.COMPACT) {
                        LucyAdaptiveNavigationRail(
                            tabs = state.activeNavigationConfig.visibleTabs().map { NavigationTabCatalog.metaFor(it) },
                            currentDestination = currentDestination,
                            onSelect = { route -> navigateTopLevel(route) },
                        )
                    }
                    LucyResponsiveContent(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute,
                            modifier = Modifier.fillMaxSize(),
                            enterTransition = {
                                if (reducedMotion) {
                                    EnterTransition.None
                                } else {
                                    fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 20 }
                                }
                            },
                            exitTransition = {
                                if (reducedMotion) {
                                    ExitTransition.None
                                } else {
                                    fadeOut(tween(140, easing = FastOutSlowInEasing))
                                }
                            },
                            popEnterTransition = {
                                if (reducedMotion) {
                                    EnterTransition.None
                                } else {
                                    fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 20 }
                                }
                            },
                            popExitTransition = {
                                if (reducedMotion) {
                                    ExitTransition.None
                                } else {
                                    fadeOut(tween(140, easing = FastOutSlowInEasing)) +
                                        slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { it / 18 }
                                }
                            },
                        ) {
                            composable<HomeRoute>(
                                deepLinks = listOf(
                                    navDeepLink<HomeRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/home",
                                    ),
                                ),
                            ) {
                                HomeScreen(
                                    state = state,
                                    onOpenGoalDetail = { goalId ->
                                        feedback.playTap()
                                        navController.navigate(GoalDetailRoute(goalId))
                                    },
                                    onOpenGoalsTab = { navigateTopLevel(GoalsRoute) },
                                    onOpenTransactionsTab = { navigateTopLevel(TransactionsRoute) },
                                    onOpenAnalyticsTab = { navigateTopLevel(AnalyticsRoute) },
                                    onOpenRewardsTab = { navigateTopLevel(RewardsRoute) },
                                    onOpenDailyClaim = {
                                        feedback.playTap()
                                        onOpenDailyRewardDialog()
                                    },
                                    onOpenAddTransaction = {
                                        feedback.playTap()
                                        showAddTransactionSheet = true
                                    },
                                    onEditTransaction = { txn ->
                                        feedback.playTap()
                                        editingHomeTransaction = txn
                                    },
                                    onOpenThemes = {
                                        feedback.playTap()
                                        navController.navigate(ThemesRoute)
                                    },
                                    onOpenCurrency = {
                                        feedback.playTap()
                                        navController.navigate(CurrencyExchangeRoute)
                                    },
                                    onOpenSettings = {
                                        feedback.playTap()
                                        navController.navigate(SettingsRoute)
                                    },
                                    onToggleTheme = {
                                        feedback.playTap()
                                        onSetAppearanceMode(
                                            if (isDarkTheme) AppearanceMode.LIGHT else AppearanceMode.DARK,
                                        )
                                    },
                                    isEditMode = homeEditMode,
                                    onEditModeChange = { homeEditMode = it },
                                    onSaveDashboardConfig = onSaveDashboardConfig,
                                    onResetDashboardConfig = onResetDashboardConfig,
                                )
                            }
                            composable<TransactionsRoute>(
                                deepLinks = listOf(
                                    navDeepLink<TransactionsRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/transactions",
                                    ),
                                ),
                            ) {
                                val onOpenAdd: () -> Unit = {
                                    feedback.playTap()
                                    showAddTransactionSheet = true
                                }
                                if (destinationSlots.transactions != null) {
                                    destinationSlots.transactions.invoke(onOpenAdd)
                                } else {
                                    TransactionsScreen(
                                        onOpenAddTransaction = onOpenAdd,
                                        shellState = state,
                                        onOpenCurrency = {
                                            feedback.playTap()
                                            navController.navigate(CurrencyExchangeRoute)
                                        },
                                        onOpenSettings = {
                                            feedback.playTap()
                                            navController.navigate(SettingsRoute)
                                        },
                                        onToggleTheme = {
                                            feedback.playTap()
                                            onSetAppearanceMode(
                                                if (isDarkTheme) AppearanceMode.LIGHT else AppearanceMode.DARK,
                                            )
                                        },
                                    )
                                }
                            }
                            composable<GoalsRoute>(
                                deepLinks = listOf(
                                    navDeepLink<GoalsRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/goals",
                                    ),
                                ),
                            ) {
                                val onOpenDetail: (String) -> Unit = { goalId ->
                                    feedback.playTap()
                                    navController.navigate(GoalDetailRoute(goalId))
                                }
                                if (destinationSlots.goalsWithCreate != null) {
                                    destinationSlots.goalsWithCreate.invoke(
                                        onOpenDetail,
                                        showCreateGoalSheet,
                                    ) { showCreateGoalSheet = false }
                                } else if (destinationSlots.goals != null) {
                                    destinationSlots.goals.invoke(onOpenDetail)
                                } else {
                                    GoalsScreen(
                                        onOpenGoalDetail = onOpenDetail,
                                        showCreateGoalSheet = showCreateGoalSheet,
                                        onDismissCreateGoalSheet = { showCreateGoalSheet = false },
                                        shellState = state,
                                        onOpenCurrency = {
                                            feedback.playTap()
                                            navController.navigate(CurrencyExchangeRoute)
                                        },
                                        onOpenSettings = {
                                            feedback.playTap()
                                            navController.navigate(SettingsRoute)
                                        },
                                        onToggleTheme = {
                                            feedback.playTap()
                                            onSetAppearanceMode(
                                                if (isDarkTheme) AppearanceMode.LIGHT else AppearanceMode.DARK,
                                            )
                                        },
                                    )
                                }
                            }
                            composable<GoalDetailRoute>(
                                deepLinks = listOf(
                                    navDeepLink<GoalDetailRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/goal",
                                    ),
                                ),
                            ) { entry ->
                                val onBack: () -> Unit = { navController.popBackStack() }
                                if (destinationSlots.goalDetail != null) {
                                    val route = entry.toRoute<GoalDetailRoute>()
                                    destinationSlots.goalDetail.invoke(route.goalId, onBack)
                                } else {
                                    GoalDetailScreen(onNavigateBack = onBack)
                                }
                            }
                            composable<AnalyticsRoute>(
                                deepLinks = listOf(
                                    navDeepLink<AnalyticsRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/analytics",
                                    ),
                                ),
                            ) {
                                val onOpenAdd: () -> Unit = {
                                    feedback.playTap()
                                    showAddTransactionSheet = true
                                }
                                if (destinationSlots.analytics != null) {
                                    destinationSlots.analytics.invoke(onOpenAdd)
                                } else {
                                    AnalyticsScreen(
                                        onOpenAddTransaction = onOpenAdd,
                                        onOpenCurrencyViewer = {
                                            feedback.playTap()
                                            navController.navigate(CurrencyExchangeRoute)
                                        },
                                        onOpenGoals = { navigateTopLevel(GoalsRoute) },
                                        onOpenGoalDetail = { goalId ->
                                            feedback.playTap()
                                            navController.navigate(GoalDetailRoute(goalId))
                                        },
                                        onOpenTransactions = { navigateTopLevel(TransactionsRoute) },
                                        shellState = state,
                                        onOpenSettings = {
                                            feedback.playTap()
                                            navController.navigate(SettingsRoute)
                                        },
                                        onToggleTheme = {
                                            feedback.playTap()
                                            onSetAppearanceMode(
                                                if (isDarkTheme) AppearanceMode.LIGHT else AppearanceMode.DARK,
                                            )
                                        },
                                    )
                                }
                            }
                            composable<RewardsRoute>(
                                deepLinks = listOf(
                                    navDeepLink<RewardsRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/rewards",
                                    ),
                                ),
                            ) {
                                val onOpenClaim: () -> Unit = {
                                    feedback.playTap()
                                    onOpenDailyRewardDialog()
                                }
                                if (destinationSlots.rewards != null) {
                                    destinationSlots.rewards.invoke(onOpenClaim)
                                } else {
                                    RewardsScreen(
                                        onOpenDailyClaim = onOpenClaim,
                                        onOpenMascotStudio = {
                                            feedback.playTap()
                                            navController.navigate(MascotStudioRoute)
                                        },
                                        shellState = state,
                                        onOpenCurrency = {
                                            feedback.playTap()
                                            navController.navigate(CurrencyExchangeRoute)
                                        },
                                        onOpenSettings = {
                                            feedback.playTap()
                                            navController.navigate(SettingsRoute)
                                        },
                                        onToggleTheme = {
                                            feedback.playTap()
                                            onSetAppearanceMode(
                                                if (isDarkTheme) AppearanceMode.LIGHT else AppearanceMode.DARK,
                                            )
                                        },
                                        onOpenAnalytics = { navigateTopLevel(AnalyticsRoute) },
                                        onOpenGoals = { navigateTopLevel(GoalsRoute) },
                                        onOpenTransactions = { navigateTopLevel(TransactionsRoute) },
                                    )
                                }
                            }
                            composable<SettingsRoute>(
                                deepLinks = listOf(
                                    navDeepLink<SettingsRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/settings",
                                    ),
                                ),
                            ) {
                                SettingsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onUpdateProfile = onUpdateProfile,
                                    onOpenCategoryManager = {
                                        feedback.playTap()
                                        showCategoryManager = true
                                    },
                                    onSelectTheme = { themeId ->
                                        feedback.playTap()
                                        onSelectTheme(themeId)
                                    },
                                    onSetMotionPreference = { pref ->
                                        feedback.playTap()
                                        onSetMotionPreference(pref)
                                    },
                                    onSetSoundEnabled = { enabled ->
                                        onSetSoundEnabled(enabled)
                                    },
                                    onSetHapticsEnabled = { enabled ->
                                        onSetHapticsEnabled(enabled)
                                    },
                                    onSetParticlesEnabled = { enabled ->
                                        feedback.playTap()
                                        onSetParticlesEnabled(enabled)
                                    },
                                    onSetDailyReminderEnabled = { enabled ->
                                        feedback.playTap()
                                        onSetDailyReminderEnabled(enabled)
                                    },
                                    onSetGoalReminderEnabled = { enabled ->
                                        feedback.playTap()
                                        onSetGoalReminderEnabled(enabled)
                                    },
                                    onSetDailyReminderHour = { hour ->
                                        feedback.playTap()
                                        onSetDailyReminderHour(hour)
                                    },
                                    onExportBackupJson = onExportBackupJson,
                                    onInspectBackupJson = onInspectBackupJson,
                                    onImportBackupJson = onImportBackupJson,
                                    onOpenCloudAccount = {
                                        feedback.playTap()
                                        navController.navigate(CloudAccountRoute)
                                    },
                                    onSignOutAccount = onSignOutAccount,
                                    onOpenThemes = {
                                        feedback.playTap()
                                        navController.navigate(ThemesRoute)
                                    },
                                    onOpenMascotStudio = {
                                        feedback.playTap()
                                        navController.navigate(MascotStudioRoute)
                                    },
                                    onOpenNavigationSettings = {
                                        navController.navigate(NavigationSettingsRoute)
                                    },
                                    onOpenDashboardCustomization = {
                                        feedback.playTap()
                                        homeEditMode = true
                                        navigateTopLevel(HomeRoute)
                                    },
                                    onOpenCurrencyViewer = {
                                        feedback.playTap()
                                        navController.navigate(CurrencyExchangeRoute)
                                    },
                                    onOpenDestination = { tabId ->
                                        navigateTopLevel(NavigationTabCatalog.metaFor(tabId).route)
                                    },
                                    onSetAppearanceMode = onSetAppearanceMode,
                                    onSetCustomThemeColor = onSetCustomThemeColor,
                                    onUpdateThemeConfig = onUpdateThemeConfig,
                                    onSaveCustomTheme = onSaveCustomTheme,
                                    onResetDefaultTheme = onResetDefaultTheme,
                                    onReplayTutorial = {
                                        navigateTopLevel(HomeRoute)
                                        onStartTutorial(true)
                                    },
                                    onResumeTutorial = {
                                        val target = LucyTutorialSteps.stepAt(state.preferences.tutorialStep).targetRoute
                                        navigateTopLevel(target)
                                        onStartTutorial(false)
                                    },
                                    showHeader = false,
                                )
                            }
                            composable<MascotStudioRoute>(
                                deepLinks = listOf(
                                    navDeepLink<MascotStudioRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/mascot",
                                    ),
                                ),
                            ) {
                                MascotCustomizationScreen(
                                    persistedConfig = state.activeMascotConfig,
                                    progression = state.mascotProgressionContext(),
                                    coinBalance = state.totalCoins,
                                    isPendingAccountTransition = state.pendingAccountTransition != null,
                                    onSaveConfig = onSaveMascotConfig,
                                    onResetConfig = onResetMascotConfig,
                                    onPurchaseItem = onPurchaseShopItem,
                                    onNavigateBack = {
                                        feedback.playTap()
                                        navController.popBackStack()
                                    },
                                )
                            }
                            composable<NavigationSettingsRoute>(
                                deepLinks = listOf(
                                    navDeepLink<NavigationSettingsRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/settings/navigation",
                                    ),
                                ),
                            ) {
                                val signedInUser = (state.authState as? CloudAuthState.SignedIn)?.user
                                NavigationCustomizationScreen(
                                    persistedConfig = state.activeNavigationConfig,
                                    ownerUid = state.activeNavigationOwnerUid,
                                    authState = state.authState,
                                    fallbackAccountEmail = signedInUser?.email ?: state.preferences.lastCloudAccountEmail,
                                    onSaveConfig = onSaveNavigationConfig,
                                    onResetConfig = onResetNavigationConfig,
                                    onOpenDestination = { tabId ->
                                        navigateTopLevel(NavigationTabCatalog.metaFor(tabId).route)
                                    },
                                    onNavigateBack = { navController.popBackStack() },
                                )
                            }
                            composable<ThemesRoute>(
                                deepLinks = listOf(
                                    navDeepLink<ThemesRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/themes",
                                    ),
                                ),
                            ) {
                                ThemesScreen(
                                    activeThemeId = activeThemeConfig.themeId,
                                    favoriteThemeIds = activeThemeConfig.favoriteThemeIds,
                                    recentThemeIds = activeThemeConfig.recentThemeIds,
                                    userLevel = state.levelInfo?.level?.toInt() ?: 1,
                                    entitlement = state.entitlement,
                                    customColorHex = activeThemeConfig.customPrimaryHex,
                                    onClearCustomColor = { onSetCustomThemeColor(null) },
                                    themeConfig = activeThemeConfig,
                                    onUpdateThemeConfig = onUpdateThemeConfig,
                                    onSaveCustomTheme = onSaveCustomTheme,
                                    onDeleteCustomTheme = onDeleteCustomTheme,
                                    onResetDefaultTheme = onResetDefaultTheme,
                                    onLivePreviewConfigChange = onLivePreviewThemeConfigChange,
                                    onSelectTheme = { themeId ->
                                        feedback.playTap()
                                        onSelectTheme(themeId)
                                    },
                                    onToggleFavorite = { themeId ->
                                        feedback.playTap()
                                        onToggleFavoriteTheme(themeId)
                                    },
                                    onNavigateBack = {
                                        feedback.playTap()
                                        navController.popBackStack()
                                    },
                                )
                            }
                            composable<CloudAccountRoute>(
                                deepLinks = listOf(
                                    navDeepLink<CloudAccountRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/cloud",
                                    ),
                                ),
                            ) {
                                if (destinationSlots.cloudAccount != null) {
                                    destinationSlots.cloudAccount.invoke()
                                } else {
                                    CloudAccountScreen(showHeader = false)
                                }
                            }
                            composable<CurrencyExchangeRoute>(
                                deepLinks = listOf(
                                    navDeepLink<CurrencyExchangeRoute>(
                                        basePath = "${NavigationTabCatalog.DEEP_LINK_BASE_URI}/currency",
                                    ),
                                ),
                            ) {
                                if (destinationSlots.currencyExchange != null) {
                                    destinationSlots.currencyExchange.invoke()
                                } else {
                                    CurrencyExchangeScreen(onNavigateBack = { navController.popBackStack() })
                                }
                            }
                        }
                    }
                }
            }

            var showTutorialCompletedBanner by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(tutorialSessionActive) {
                if (tutorialSessionActive) {
                    showTutorialCompletedBanner = false
                }
            }

            if (tutorialSessionActive) {
                LucyTutorialOverlay(
                    currentStep = state.preferences.tutorialStep,
                    onStepChange = { nextStep ->
                        feedback.playTap()
                        onSetTutorialStep(nextStep)
                    },
                    onPause = { stepAtPause ->
                        feedback.playTap()
                        onPauseTutorial(stepAtPause)
                    },
                    onFinishOrSkip = {
                        feedback.playSuccess()
                        onFinishOrSkipTutorial()
                    },
                    onComplete = {
                        feedback.playSuccess()
                        showTutorialCompletedBanner = true
                        onFinishOrSkipTutorial()
                    },
                )
            } else if (showTutorialCompletedBanner) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 16.dp, end = 16.dp, bottom = 92.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(LucyDimens.SectionRadius),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        tonalElevation = 4.dp,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tutorial_completed_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "App tour completed! Replay anytime in Settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            androidx.compose.material3.TextButton(
                                onClick = { showTutorialCompletedBanner = false },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("tutorial_completed_dismiss"),
                            ) {
                                Text("OK")
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showAddTransactionSheet) {
        AddEditTransactionSheet(
            existing = null,
            defaultCurrency = state.activeCurrency,
            todayIsoDate = state.todayIsoDate,
            currencies = state.supportedCurrencies,
            categories = state.categories,
            onSave = { id, kind, amountInput, currency, categoryId, description, notes, localDate ->
                onAddTransaction(id, kind, amountInput, currency, categoryId, description, notes, localDate).also { res ->
                    if (res is AppResult.Success) feedback.playSuccess()
                }
            },
            onDelete = null,
            onOpenCategoryManager = { showCategoryManager = true },
            onDismiss = { showAddTransactionSheet = false },
        )
    }

    if (editingHomeTransaction != null) {
        AddEditTransactionSheet(
            existing = editingHomeTransaction,
            defaultCurrency = state.activeCurrency,
            todayIsoDate = state.todayIsoDate,
            currencies = state.supportedCurrencies,
            categories = state.categories,
            onSave = { id, kind, amountInput, currency, categoryId, description, notes, localDate ->
                onUpdateTransaction(id, kind, amountInput, currency, categoryId, description, notes, localDate).also { res ->
                    if (res is AppResult.Success) feedback.playSuccess()
                }
            },
            onDelete = onDeleteTransaction,
            onOpenCategoryManager = { showCategoryManager = true },
            onDismiss = { editingHomeTransaction = null },
        )
    }

    if (showCategoryManager) {
        CategoryManagerSheet(
            categories = state.categories,
            onCreateCategory = onCreateCategory,
            onUpdateCategory = onUpdateCategory,
            onDeleteCategory = onDeleteCategory,
            onDismiss = { showCategoryManager = false },
        )
    }

    if (showDailyRewardDialog && state.streakEvaluation != null) {
        DailyRewardDialog(
            evaluation = state.streakEvaluation,
            isClaiming = isClaimingDailyReward,
            errorMessage = dailyClaimError,
            onClaim = onClaimDailyReward,
            onDismiss = onDismissDailyRewardDialog,
        )
    } else if (activeCelebration != null) {
        when (activeCelebration) {
            is GamificationCelebration.DailyClaim -> DailyClaimSummaryDialog(
                celebration = activeCelebration,
                themeId = activeThemeConfig.themeId,
                onDismiss = onDismissCurrentCelebration,
            )

            is GamificationCelebration.LevelUp -> LevelUpCelebrationDialog(
                celebration = activeCelebration,
                themeId = activeThemeConfig.themeId,
                onDismiss = onDismissCurrentCelebration,
            )

            is GamificationCelebration.AchievementUnlocked -> AchievementUnlockDialog(
                celebration = activeCelebration,
                onDismiss = onDismissCurrentCelebration,
            )

            is GamificationCelebration.GoalMilestoneReached -> GoalMilestoneCelebrationDialog(
                celebration = activeCelebration,
                themeId = activeThemeConfig.themeId,
                currencies = state.supportedCurrencies,
                onDismiss = onDismissCurrentCelebration,
            )

            is GamificationCelebration.MissionClaimed -> MissionClaimCelebrationDialog(
                celebration = activeCelebration,
                themeId = activeThemeConfig.themeId,
                onDismiss = onDismissCurrentCelebration,
            )

            is GamificationCelebration.LessonCompleted -> LessonCompletedCelebrationDialog(
                celebration = activeCelebration,
                themeId = activeThemeConfig.themeId,
                onDismiss = onDismissCurrentCelebration,
            )

            is GamificationCelebration.CollectibleUnlocked -> CollectibleUnlockDialog(
                celebration = activeCelebration,
                onDismiss = onDismissCurrentCelebration,
            )
        }
    }
}

@Composable
internal fun LucyAdaptiveNavigationRail(
    tabs: List<TopLevelDestinationMeta>,
    currentDestination: NavDestination?,
    onSelect: (Any) -> Unit,
) {
    val tonal = LocalLucyTonalColors.current
    val windowSize = LocalLucyWindowSize.current
    NavigationRail(
        modifier = Modifier
            .fillMaxHeight()
            .testTag("adaptive_navigation_rail"),
        containerColor = tonal.cardElevated,
        header = {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "L",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        },
    ) {
        tabs.forEach { tab ->
            val selected = when (tab.route) {
                HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                TransactionsRoute -> currentDestination?.hasRoute<TransactionsRoute>() == true
                GoalsRoute -> currentDestination?.hasRoute<GoalsRoute>() == true
                AnalyticsRoute -> currentDestination?.hasRoute<AnalyticsRoute>() == true
                RewardsRoute -> currentDestination?.hasRoute<RewardsRoute>() == true
                else -> false
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab.route) },
                colors = NavigationRailItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(
                        alpha = if (tonal.isDark) 0.22f else 0.14f,
                    ),
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = stringResource(tab.labelRes),
                    )
                },
                label = {
                    if (windowSize == LucyWindowSize.EXPANDED) {
                        Text(
                            text = stringResource(tab.labelRes),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                },
                modifier = Modifier.testTag("bottom_nav_${tab.id.storageKey}"),
            )
        }
    }
}
