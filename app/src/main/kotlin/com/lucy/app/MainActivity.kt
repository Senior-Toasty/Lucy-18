package com.lucy.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.data.prefs.MotionPreference
import com.lucy.app.ui.feedback.LocalLucyFeedback
import com.lucy.app.ui.feedback.rememberLucyFeedbackController
import com.lucy.app.ui.navigation.LucyAppRoot
import com.lucy.app.ui.theme.LucyTheme
import com.lucy.app.ui.theme.ThemeCatalog
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var pendingDeepLinkUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLinkUri = extractDeepLinkUri(intent)
        setContent {
            val viewModel: MainViewModel = hiltViewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val celebrationQueue by viewModel.celebrationQueue.collectAsStateWithLifecycle()
            val showDailyRewardDialog by viewModel.showDailyRewardDialog.collectAsStateWithLifecycle()
            val isClaimingDailyReward by viewModel.isClaimingDailyReward.collectAsStateWithLifecycle()
            val dailyClaimError by viewModel.dailyClaimError.collectAsStateWithLifecycle()
            val tutorialSessionActive by viewModel.tutorialSessionActive.collectAsStateWithLifecycle()
            val context = LocalContext.current
            val systemDark = isSystemInDarkTheme()

            val activeThemeConfig = (uiState as? MainUiState.Ready)?.effectiveThemeConfig()
            val activeThemeOwnerUid = (uiState as? MainUiState.Ready)?.activeThemeOwnerUid
            var livePreviewThemeConfig by remember {
                mutableStateOf<com.lucy.app.data.prefs.ThemePreferencesConfig?>(null)
            }
            DisposableEffect(activeThemeOwnerUid) {
                livePreviewThemeConfig = null
                onDispose {}
            }
            val displayedThemeConfig = livePreviewThemeConfig ?: activeThemeConfig
            val activeTheme = if (displayedThemeConfig != null) {
                ThemeCatalog.resolveEffectiveTheme(
                    config = displayedThemeConfig,
                    systemIsDark = systemDark,
                )
            } else {
                ThemeCatalog.resolveEffectiveTheme(
                    themeId = if (systemDark) "midnight-indigo" else ThemeCatalog.DEFAULT_THEME_ID,
                    appearanceMode = com.lucy.app.data.prefs.AppearanceMode.SYSTEM,
                    systemIsDark = systemDark,
                )
            }
            val reducedMotion = when (val current = uiState) {
                is MainUiState.Ready -> when (current.preferences.motionPreference) {
                    MotionPreference.REDUCED -> true
                    MotionPreference.FULL -> false
                    MotionPreference.SYSTEM -> isSystemAnimatorDisabled(context)
                }
                else -> isSystemAnimatorDisabled(context)
            }
            val soundEnabled = (uiState as? MainUiState.Ready)?.preferences?.soundEnabled ?: true
            val hapticsEnabled = (uiState as? MainUiState.Ready)?.preferences?.hapticsEnabled ?: true
            val feedbackController = rememberLucyFeedbackController(
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
            )

            DisposableEffect(activeTheme.isDark) {
                val barStyle = if (activeTheme.isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
                onDispose {}
            }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                viewModel.refreshClockState()
            }

            DisposableEffect(context) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        viewModel.refreshClockState()
                    }
                }
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_DATE_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                }
                ContextCompat.registerReceiver(
                    context,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                onDispose {
                    runCatching { context.unregisterReceiver(receiver) }
                }
            }

            LucyTheme(
                themeId = activeTheme.id,
                appearanceMode = displayedThemeConfig?.appearanceMode ?: com.lucy.app.data.prefs.AppearanceMode.SYSTEM,
                systemIsDark = systemDark,
                customColorHex = displayedThemeConfig?.customPrimaryHex,
                themeConfig = displayedThemeConfig,
                mascotConfig = (uiState as? MainUiState.Ready)?.activeMascotConfig,
                reducedMotion = reducedMotion,
            ) {
                CompositionLocalProvider(LocalLucyFeedback provides feedbackController) {
                    LucyAppRoot(
                        uiState = uiState,
                        celebrationQueue = celebrationQueue,
                        showDailyRewardDialog = showDailyRewardDialog,
                        isClaimingDailyReward = isClaimingDailyReward,
                        dailyClaimError = dailyClaimError,
                        tutorialSessionActive = tutorialSessionActive,
                        livePreviewThemeConfig = livePreviewThemeConfig,
                        onLivePreviewThemeConfigChange = { livePreviewThemeConfig = it },
                        onCompleteOnboarding = viewModel::completeOnboarding,
                        onSkipOnboarding = viewModel::skipOnboarding,
                        onSetOnboardingStep = viewModel::setOnboardingStep,
                        onSetPreferredName = viewModel::setPreferredName,
                        onPreviewOnboardingTheme = viewModel::previewOnboardingTheme,
                        onSetAppearanceMode = viewModel::setAppearanceMode,
                        onSetCustomThemeColor = viewModel::setCustomThemeColor,
                        onUpdateThemeConfig = viewModel::updateThemeConfig,
                        onSaveCustomTheme = viewModel::saveCustomTheme,
                        onDeleteCustomTheme = viewModel::deleteCustomTheme,
                        onResetDefaultTheme = viewModel::resetThemeToDefault,
                        onSignInWithEmail = viewModel::signInWithEmail,
                        onSignUpWithEmail = viewModel::signUpWithEmail,
                        onSignInWithGoogleIdToken = viewModel::signInWithGoogleIdToken,
                        onSendPasswordReset = viewModel::sendPasswordReset,
                        onSignOutAccount = viewModel::signOutAccount,
                        onConfirmKeepLocalDataForAccount = viewModel::confirmKeepLocalDataForSignedInAccount,
                        onConfirmSwitchToCleanAccountLedger = viewModel::confirmSwitchToCleanAccountLedger,
                        onCancelAccountSwitchAndSignOut = viewModel::cancelAccountSwitchAndSignOut,
                        onStartTutorial = viewModel::startTutorial,
                        onSetTutorialStep = viewModel::setTutorialStep,
                        onPauseTutorial = viewModel::pauseTutorial,
                        onFinishOrSkipTutorial = viewModel::finishOrSkipTutorial,
                        onUpdateProfile = viewModel::updateProfile,
                        onSelectTheme = viewModel::selectTheme,
                        onToggleFavoriteTheme = viewModel::toggleFavoriteTheme,
                        onSetMotionPreference = viewModel::setMotionPreference,
                        onSetSoundEnabled = viewModel::setSoundEnabled,
                        onSetHapticsEnabled = viewModel::setHapticsEnabled,
                        onSetParticlesEnabled = viewModel::setParticlesEnabled,
                        onSetDailyReminderEnabled = viewModel::setDailyReminderEnabled,
                        onSetGoalReminderEnabled = viewModel::setGoalReminderEnabled,
                        onSetDailyReminderHour = viewModel::setDailyReminderHour,
                        onExportBackupJson = viewModel::exportBackupJson,
                        onInspectBackupJson = viewModel::inspectBackupJson,
                        onImportBackupJson = viewModel::importBackupJson,
                        onAddTransaction = viewModel::addTransaction,
                        onUpdateTransaction = viewModel::updateTransaction,
                        onDeleteTransaction = viewModel::deleteTransaction,
                        onCreateCategory = viewModel::createCategory,
                        onUpdateCategory = viewModel::updateCategory,
                        onDeleteCategory = viewModel::deleteCategory,
                        onOpenDailyRewardDialog = viewModel::openDailyRewardDialog,
                        onDismissDailyRewardDialog = viewModel::dismissDailyRewardDialog,
                        onClaimDailyReward = viewModel::claimDailyReward,
                        onDismissCurrentCelebration = viewModel::dismissCurrentCelebration,
                        onRetryInitialization = viewModel::retryInitialization,
                        onSaveNavigationConfig = viewModel::saveNavigationConfig,
                        onResetNavigationConfig = viewModel::resetNavigationConfig,
                        onSaveDashboardConfig = viewModel::saveDashboardConfig,
                        onResetDashboardConfig = viewModel::resetDashboardConfig,
                        onSaveMascotConfig = viewModel::saveMascotConfig,
                        onResetMascotConfig = viewModel::resetMascotConfig,
                        onPurchaseShopItem = viewModel::purchaseShopItem,
                        pendingDeepLinkUri = pendingDeepLinkUri,
                        onDeepLinkConsumed = { pendingDeepLinkUri = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLinkUri(intent)?.let { uri ->
            pendingDeepLinkUri = uri
        }
    }

    private fun extractDeepLinkUri(intent: Intent?): Uri? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val data = intent.data ?: return null
        return data.takeIf { it.scheme == "lucy" }
    }

    private fun isSystemAnimatorDisabled(context: android.content.Context): Boolean =
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        } catch (_: Throwable) {
            false
        }
}
