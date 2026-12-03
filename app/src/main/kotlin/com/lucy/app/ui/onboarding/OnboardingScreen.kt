package com.lucy.app.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lucy.app.R
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.cloud.AccountTransitionKind
import com.lucy.app.data.cloud.AuthEmailValidator
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.PendingAccountTransition
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.ui.components.LucyAnimatedProgressBar
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyFeedbackBanner
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyMascot
import com.lucy.app.ui.components.LucyMotion
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.ThemeBackground
import com.lucy.app.ui.components.ThemePreviewMiniCanvas
import com.lucy.app.ui.components.filterCurrencies
import com.lucy.app.ui.feedback.LocalLucyFeedback
import com.lucy.app.ui.theme.AppearanceModeSelectorCard
import com.lucy.app.ui.theme.CustomAccentPickerCard
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalReducedMotion
import com.lucy.app.ui.theme.LucyTheme
import com.lucy.app.ui.theme.ThemeCatalog
import com.lucy.app.ui.theme.ThemeColorSearch
import com.lucy.app.ui.theme.ThemePaletteBuilder
import com.lucy.app.ui.theme.ThemeSpec
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.launch
import uniffi.lucy_core.CurrencyInfo

private val ONBOARDING_QUICK_SHADE_LABELS = setOf(
    "Soft pink",
    "Baby blue",
    "Lavender",
    "Sage green",
    "Charcoal",
)

private val ONBOARDING_QUICK_SHADE_CHIPS = ThemeColorSearch.quickShadeChips
    .filter { it.label in ONBOARDING_QUICK_SHADE_LABELS }
    .take(5)

private val ONBOARDING_CUSTOM_PRESETS = listOf(
    "Soft pink" to "#E95D8D",
    "Baby blue" to "#2B9BC8",
    "Lavender" to "#8B5CF6",
    "Sage green" to "#3A725E",
    "Charcoal" to "#334155",
)

private data class OnboardingGuideStop(
    val title: String,
    val summary: String,
)

private val ONBOARDING_GUIDE_STOPS = listOf(
    OnboardingGuideStop(
        title = "Dashboard & Companion",
        summary = "Your Home view greets you by time of day, surfaces your active-goal progress, and tracks your daily streak and XP.",
    ),
    OnboardingGuideStop(
        title = "Bottom Navigation & Settings",
        summary = "Jump between Home, Transactions, Goals, Insights, and Rewards in one tap. Settings is always available in the top bar.",
    ),
    OnboardingGuideStop(
        title = "Quick + Entry & Ledger",
        summary = "Tap + on any main tab to log income or expenses with categories, notes, and timestamps—saved immediately on-device.",
    ),
    OnboardingGuideStop(
        title = "Multi-Currency Precision",
        summary = "Every entry and savings goal keeps its exact native currency using decimal-safe calculations.",
    ),
    OnboardingGuideStop(
        title = "Savings Goals & Milestones",
        summary = "Organize dedicated savings goals, record deposits or withdrawals separately, and celebrate 25%, 50%, 75%, and 100% milestones.",
    ),
    OnboardingGuideStop(
        title = "225 Themes & Custom Colours",
        summary = "Open Settings -> Theme Studio anytime to search colours, switch Light/Dark/System mode, or fine-tune a custom accent.",
    ),
    OnboardingGuideStop(
        title = "Lucy Mascot Expressions",
        summary = "Lucy reacts across 15 expressions as your momentum, streaks, and savings milestones evolve.",
    ),
    OnboardingGuideStop(
        title = "Game World: Streaks, XP, Coins & Badges",
        summary = "Claim daily check-ins, level up with XP, earn virtual coins (separate from real money), and unlock 250 achievement badges.",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    initialName: String,
    initialCurrency: String,
    initialThemeId: String,
    currencies: List<CurrencyInfo>,
    categoryCount: Int,
    initialStep: Int = 0,
    initialAppearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    initialCustomColorHex: String? = null,
    initialSoundEnabled: Boolean = true,
    initialHapticsEnabled: Boolean = true,
    particlesEnabled: Boolean = true,
    authState: CloudAuthState = CloudAuthState.SignedOut,
    pendingAccountTransition: PendingAccountTransition? = null,
    onSignInWithEmail: suspend (String, String) -> AppResult<CloudAuthUser> = { _, _ ->
        AppResult.Failure(AppError.Unexpected("Account sign-in unavailable."))
    },
    onSignUpWithEmail: suspend (String, String) -> AppResult<CloudAuthUser> = { _, _ ->
        AppResult.Failure(AppError.Unexpected("Account creation unavailable."))
    },
    onSignInWithGoogle: suspend () -> AppResult<CloudAuthUser> = {
        AppResult.Failure(AppError.Unexpected("Google Sign-In unavailable."))
    },
    onSendPasswordReset: suspend (String) -> AppResult<Unit> = { _ ->
        AppResult.Failure(AppError.Unexpected("Password reset unavailable."))
    },
    onSignOutAccount: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) },
    onConfirmKeepLocalDataForAccount: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) },
    onConfirmSwitchToCleanAccountLedger: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) },
    onCancelAccountSwitchAndSignOut: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) },
    onStepChanged: (Int) -> Unit = {},
    onPreferredNameChanged: (String) -> Unit = {},
    onSelectThemePreview: (String) -> Unit = {},
    onSelectAppearanceMode: (AppearanceMode) -> Unit = {},
    onSelectCustomColor: (String?) -> Unit = {},
    onSetSoundEnabled: (Boolean) -> Unit = {},
    onSetHapticsEnabled: (Boolean) -> Unit = {},
    onSetParticlesEnabled: (Boolean) -> Unit = {},
    onComplete: suspend (displayName: String, currency: String, themeId: String) -> AppResult<ProfileEntity>,
    onSkip: suspend (displayName: String, currency: String, themeId: String) -> AppResult<ProfileEntity> = { name, currency, theme ->
        onComplete(name.trim().ifEmpty { "Friend" }, currency, theme)
    },
    onCompleteAndStartTutorial: suspend (displayName: String, currency: String, themeId: String) -> AppResult<ProfileEntity> = onComplete,
) {
    val scope = rememberCoroutineScope()
    val feedback = LocalLucyFeedback.current
    val systemDark = isSystemInDarkTheme()
    val reducedMotion = LocalReducedMotion.current

    var step by rememberSaveable { mutableIntStateOf(initialStep.coerceIn(0, UserPreferences.MAX_ONBOARDING_STEP)) }
    var displayName by rememberSaveable { mutableStateOf(initialName) }
    var selectedCurrency by rememberSaveable { mutableStateOf(initialCurrency) }
    var selectedTheme by rememberSaveable { mutableStateOf(ThemeCatalog.findOrDefault(initialThemeId).id) }
    var selectedAppearanceName by rememberSaveable { mutableStateOf(initialAppearanceMode.name) }
    var customColorHex by rememberSaveable { mutableStateOf(UserPreferences.normalizeHexOrNull(initialCustomColorHex)) }
    var colorSearchQuery by rememberSaveable { mutableStateOf("") }
    var soundEnabled by rememberSaveable { mutableStateOf(initialSoundEnabled) }
    var hapticsEnabled by rememberSaveable { mutableStateOf(initialHapticsEnabled) }
    var localParticlesEnabled by rememberSaveable { mutableStateOf(particlesEnabled) }
    var guideStopIndex by rememberSaveable { mutableIntStateOf(0) }
    var isCreateAccountMode by rememberSaveable { mutableStateOf(true) }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var emailValidationVisible by rememberSaveable { mutableStateOf(false) }
    var emailWasFocused by remember { mutableStateOf(false) }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var isAuthBusy by remember { mutableStateOf(false) }
    var accountStatusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var accountErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val signedInUser = (authState as? CloudAuthState.SignedIn)?.user

    val selectedAppearanceMode = AppearanceMode.entries.firstOrNull { it.name == selectedAppearanceName }
        ?: AppearanceMode.SYSTEM
    val isFirstScreen = step == 0
    val screenAppearanceMode = if (isFirstScreen) AppearanceMode.LIGHT else selectedAppearanceMode
    val screenSystemDark = if (isFirstScreen) false else systemDark
    val targetIsDark = when (selectedAppearanceMode) {
        AppearanceMode.DARK -> true
        AppearanceMode.LIGHT -> false
        AppearanceMode.SYSTEM -> systemDark
    }
    val previewSpec = remember(selectedTheme, selectedAppearanceMode, systemDark, customColorHex) {
        ThemeCatalog.resolveEffectiveTheme(
            themeId = selectedTheme,
            appearanceMode = selectedAppearanceMode,
            systemIsDark = systemDark,
            customColorHex = customColorHex,
        )
    }

    val matchingThemes = remember(colorSearchQuery, targetIsDark) {
        ThemeCatalog.onboardingSearchThemes(
            query = colorSearchQuery,
            targetIsDark = targetIsDark,
            limit = 5,
        )
    }

    fun moveToStep(nextStep: Int) {
        val clamped = nextStep.coerceIn(0, UserPreferences.MAX_ONBOARDING_STEP)
        step = clamped
        onStepChanged(clamped)
    }

    fun submitSkip() {
        if (isSubmitting) return
        isSubmitting = true
        errorMessage = null
        scope.launch {
            val res = onSkip(displayName.trim(), selectedCurrency, selectedTheme)
            isSubmitting = false
            when (res) {
                is AppResult.Success -> feedback.playSuccess()
                is AppResult.Failure -> {
                    feedback.playWarning()
                    errorMessage = res.error.userMessage
                }
            }
        }
    }

    fun submitComplete(launchLiveTutorial: Boolean) {
        if (isSubmitting) return
        val trimmedName = displayName.trim()
        if (trimmedName.length > 50) {
            feedback.playWarning()
            errorMessage = "Name must be at most 50 characters."
            return
        }
        val effectiveName = trimmedName.ifEmpty { "Friend" }
        isSubmitting = true
        errorMessage = null
        scope.launch {
            val res = if (launchLiveTutorial) {
                onCompleteAndStartTutorial(effectiveName, selectedCurrency, selectedTheme)
            } else {
                onComplete(effectiveName, selectedCurrency, selectedTheme)
            }
            isSubmitting = false
            when (res) {
                is AppResult.Success -> feedback.playSuccess()
                is AppResult.Failure -> {
                    feedback.playWarning()
                    errorMessage = res.error.userMessage
                }
            }
        }
    }

    LucyTheme(
        themeId = selectedTheme,
        appearanceMode = screenAppearanceMode,
        systemIsDark = screenSystemDark,
        customColorHex = customColorHex,
        reducedMotion = reducedMotion,
    ) {
        val screenColorScheme = MaterialTheme.colorScheme
        val screenIsDark = LocalDarkTheme.current
        val accessibleButtonInk = remember(screenColorScheme.primary, screenColorScheme.surface, screenIsDark) {
            ThemePaletteBuilder.ensureContrast(
                candidateFg = screenColorScheme.primary,
                bg = screenColorScheme.surface,
                preferLight = screenIsDark,
                minRatio = 4.5,
            )
        }
        val textBtnColors = ButtonDefaults.textButtonColors(contentColor = accessibleButtonInk)
        val outlinedBtnColors = ButtonDefaults.outlinedButtonColors(contentColor = accessibleButtonInk)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            ThemeBackground(particlesEnabled = localParticlesEnabled)

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
                topBar = {
                    Column {
                        CenterAlignedTopAppBar(
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            ),
                            title = {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            actions = {
                                TextButton(
                                    onClick = {
                                        feedback.playTap()
                                        submitSkip()
                                    },
                                    enabled = !isSubmitting,
                                    colors = textBtnColors,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("onboarding_skip_button"),
                                ) {
                                    Text("Skip")
                                }
                            },
                        )
                        LucyHairlineDivider()
                    }
                },
            ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .padding(horizontal = LucyDimens.ScreenHorizontal, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Step ${step + 1} of 5",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LucyAnimatedProgressBar(
                            progress = (step + 1) / 5f,
                            height = 7.dp,
                        )
                    }

                    val stepAnimMs = LucyMotion.duration(LucyMotion.FAST_MS)
                    AnimatedContent(
                        targetState = step,
                        transitionSpec = {
                            if (stepAnimMs == 0) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                fadeIn(tween(stepAnimMs)) togetherWith fadeOut(tween(stepAnimMs))
                            }
                        },
                        label = "onboardingStepTransition",
                    ) { activeStep ->
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            when (activeStep) {
                                0 -> OnboardingWelcomeStep(
                                    themeId = selectedTheme,
                                    currencyCount = currencies.size,
                                    categoryCount = categoryCount,
                                )

                                1 -> OnboardingPersonalizeStep(
                                    displayName = displayName,
                                    onDisplayNameChange = {
                                        displayName = it
                                        errorMessage = null
                                        onPreferredNameChanged(it)
                                    },
                                    currencies = currencies,
                                    selectedCurrency = selectedCurrency,
                                    onSelectCurrency = { code ->
                                        feedback.playTap()
                                        selectedCurrency = code
                                    },
                                    soundEnabled = soundEnabled,
                                    onToggleSound = {
                                        soundEnabled = it
                                        onSetSoundEnabled(it)
                                    },
                                    hapticsEnabled = hapticsEnabled,
                                    onToggleHaptics = {
                                        hapticsEnabled = it
                                        onSetHapticsEnabled(it)
                                    },
                                    particlesEnabled = localParticlesEnabled,
                                    onToggleParticles = {
                                        localParticlesEnabled = it
                                        onSetParticlesEnabled(it)
                                    },
                                )

                                2 -> OnboardingThemeAndAppearanceStep(
                                    selectedThemeId = selectedTheme,
                                    selectedAppearanceMode = selectedAppearanceMode,
                                    systemDark = systemDark,
                                    customColorHex = customColorHex,
                                    colorSearchQuery = colorSearchQuery,
                                    matchingThemes = matchingThemes,
                                    previewSpec = previewSpec,
                                    reducedMotion = reducedMotion,
                                    onQueryChange = { colorSearchQuery = it },
                                    onSelectAppearance = { mode ->
                                        feedback.playTap()
                                        selectedAppearanceName = mode.name
                                        onSelectAppearanceMode(mode)
                                    },
                                    onSelectCustomColor = { hex ->
                                        customColorHex = UserPreferences.normalizeHexOrNull(hex)
                                        onSelectCustomColor(customColorHex)
                                    },
                                    onSelectTheme = { spec ->
                                        feedback.playTap()
                                        selectedTheme = spec.id
                                        customColorHex = null
                                        onSelectCustomColor(null)
                                        onSelectThemePreview(spec.id)
                                    },
                                )

                                3 -> OnboardingOptionalAccountStep(
                                    signedInUser = signedInUser,
                                    pendingTransition = pendingAccountTransition,
                                    isCreateAccountMode = isCreateAccountMode,
                                    emailInput = emailInput,
                                    emailValidationVisible = emailValidationVisible,
                                    passwordInput = passwordInput,
                                    isAuthBusy = isAuthBusy,
                                    statusMessage = accountStatusMessage,
                                    errorMessage = accountErrorMessage,
                                    onToggleMode = { createMode ->
                                        feedback.playTap()
                                        isCreateAccountMode = createMode
                                        accountErrorMessage = null
                                        accountStatusMessage = null
                                    },
                                    onEmailChange = { next ->
                                        emailInput = next
                                        emailValidationVisible = false
                                        accountErrorMessage = null
                                    },
                                    onEmailFocusChanged = { focused ->
                                        if (focused) {
                                            emailWasFocused = true
                                        } else if (emailWasFocused) {
                                            emailWasFocused = false
                                            if (AuthEmailValidator.normalize(emailInput).isNotEmpty()) {
                                                emailValidationVisible = true
                                            }
                                        }
                                    },
                                    onPasswordChange = { next ->
                                        passwordInput = next
                                        accountErrorMessage = null
                                    },
                                    onSubmitEmailAuth = {
                                        emailValidationVisible = true
                                        val cleanEmail = AuthEmailValidator.normalize(emailInput)
                                        val emailErr = AuthEmailValidator.validationErrorOrNull(cleanEmail)
                                        if (emailErr != null) {
                                            feedback.playWarning()
                                            accountErrorMessage = emailErr
                                        } else {
                                            scope.launch {
                                                isAuthBusy = true
                                                accountErrorMessage = null
                                                accountStatusMessage = null
                                                val res = if (isCreateAccountMode) {
                                                    onSignUpWithEmail(cleanEmail, passwordInput)
                                                } else {
                                                    onSignInWithEmail(cleanEmail, passwordInput)
                                                }
                                                isAuthBusy = false
                                                when (res) {
                                                    is AppResult.Success -> {
                                                        feedback.playSuccess()
                                                        passwordInput = ""
                                                        accountStatusMessage = if (res.data.isNewUser || isCreateAccountMode) {
                                                            "Account created for ${res.data.email ?: "your account"}."
                                                        } else {
                                                            "Signed in as ${res.data.email ?: "your account"}."
                                                        }
                                                    }
                                                    is AppResult.Failure -> {
                                                        feedback.playWarning()
                                                        accountErrorMessage = res.error.userMessage
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    onGoogleSignIn = {
                                        scope.launch {
                                            isAuthBusy = true
                                            accountErrorMessage = null
                                            accountStatusMessage = null
                                            when (val res = onSignInWithGoogle()) {
                                                is AppResult.Success -> {
                                                    feedback.playSuccess()
                                                    accountStatusMessage = if (res.data.isNewUser) {
                                                        "Google account registered (${res.data.email ?: res.data.displayName ?: "connected"})."
                                                    } else {
                                                        "Signed in with Google (${res.data.email ?: res.data.displayName ?: "connected"})."
                                                    }
                                                }
                                                is AppResult.Failure -> {
                                                    feedback.playWarning()
                                                    accountErrorMessage = res.error.userMessage
                                                }
                                            }
                                            isAuthBusy = false
                                        }
                                    },
                                    onSendPasswordReset = {
                                        emailValidationVisible = true
                                        val cleanEmail = AuthEmailValidator.normalize(emailInput)
                                        val emailErr = AuthEmailValidator.validationErrorOrNull(cleanEmail)
                                        if (emailErr != null) {
                                            feedback.playWarning()
                                            accountErrorMessage = emailErr
                                        } else {
                                            scope.launch {
                                                isAuthBusy = true
                                                accountErrorMessage = null
                                                accountStatusMessage = null
                                                when (val res = onSendPasswordReset(cleanEmail)) {
                                                    is AppResult.Success -> {
                                                        feedback.playSuccess()
                                                        accountStatusMessage = "Password reset instructions sent if an account exists for that email."
                                                    }
                                                    is AppResult.Failure -> {
                                                        feedback.playWarning()
                                                        accountErrorMessage = res.error.userMessage
                                                    }
                                                }
                                                isAuthBusy = false
                                            }
                                        }
                                    },
                                    onSignOut = {
                                        scope.launch {
                                            isAuthBusy = true
                                            accountErrorMessage = null
                                            accountStatusMessage = null
                                            when (val res = onSignOutAccount()) {
                                                is AppResult.Success -> {
                                                    feedback.playTap()
                                                    accountStatusMessage = "Switched back to Guest mode (local only)."
                                                }
                                                is AppResult.Failure -> {
                                                    feedback.playWarning()
                                                    accountErrorMessage = res.error.userMessage
                                                }
                                            }
                                            isAuthBusy = false
                                        }
                                    },
                                    onKeepLocalData = {
                                        scope.launch {
                                            isAuthBusy = true
                                            when (val res = onConfirmKeepLocalDataForAccount()) {
                                                is AppResult.Success -> {
                                                    feedback.playSuccess()
                                                    accountStatusMessage = "Local setup linked to your signed-in account."
                                                }
                                                is AppResult.Failure -> {
                                                    feedback.playWarning()
                                                    accountErrorMessage = res.error.userMessage
                                                }
                                            }
                                            isAuthBusy = false
                                        }
                                    },
                                    onUseCleanLedger = {
                                        scope.launch {
                                            isAuthBusy = true
                                            when (val res = onConfirmSwitchToCleanAccountLedger()) {
                                                is AppResult.Success -> {
                                                    feedback.playSuccess()
                                                    accountStatusMessage = "Started with a clean ledger for this account."
                                                }
                                                is AppResult.Failure -> {
                                                    feedback.playWarning()
                                                    accountErrorMessage = res.error.userMessage
                                                }
                                            }
                                            isAuthBusy = false
                                        }
                                    },
                                    onCancelTransition = {
                                        scope.launch {
                                            isAuthBusy = true
                                            onCancelAccountSwitchAndSignOut()
                                            isAuthBusy = false
                                            accountStatusMessage = "Continuing in Guest mode (local only)."
                                        }
                                    },
                                )

                                else -> OnboardingGuideOverviewStep(
                                    displayName = displayName.trim().ifEmpty { "Friend" },
                                    selectedCurrency = selectedCurrency,
                                    previewSpec = previewSpec,
                                    customColorHex = customColorHex,
                                    signedInEmail = signedInUser?.email ?: signedInUser?.displayName,
                                    isSignedIn = signedInUser != null,
                                    guideIndex = guideStopIndex,
                                    onSelectGuideIndex = {
                                        feedback.playTap()
                                        guideStopIndex = it.coerceIn(0, ONBOARDING_GUIDE_STOPS.lastIndex)
                                    },
                                )
                            }
                        }
                    }

                    if (errorMessage != null) {
                        LucyFeedbackBanner(
                            message = errorMessage!!,
                            isError = true,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (step) {
                    0 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    submitSkip()
                                },
                                enabled = !isSubmitting,
                                colors = outlinedBtnColors,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("onboarding_skip_setup_button"),
                            ) {
                                Text("Skip Setup")
                            }
                            Button(
                                onClick = {
                                    feedback.playTap()
                                    errorMessage = null
                                    moveToStep(1)
                                },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(52.dp)
                                    .testTag("onboarding_get_started_button"),
                            ) {
                                Text("Get Started")
                            }
                        }
                    }

                    1, 2 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    errorMessage = null
                                    moveToStep(step - 1)
                                },
                                enabled = !isSubmitting,
                                colors = outlinedBtnColors,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                            ) {
                                Text("Back")
                            }
                            Button(
                                onClick = {
                                    if (step == 1 && displayName.trim().length > 50) {
                                        feedback.playWarning()
                                        errorMessage = "Name must be at most 50 characters."
                                    } else {
                                        if (step == 1) {
                                            onPreferredNameChanged(displayName.trim())
                                        }
                                        feedback.playTap()
                                        errorMessage = null
                                        moveToStep(step + 1)
                                    }
                                },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(52.dp)
                                    .testTag("onboarding_next_button"),
                            ) {
                                Text("Next")
                            }
                        }
                    }

                    3 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    errorMessage = null
                                    moveToStep(2)
                                },
                                enabled = !isSubmitting && !isAuthBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                            ) {
                                Text("Back")
                            }
                            if (signedInUser != null && pendingAccountTransition == null) {
                                Button(
                                    onClick = {
                                        feedback.playTap()
                                        errorMessage = null
                                        moveToStep(4)
                                    },
                                    enabled = !isSubmitting && !isAuthBusy,
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .height(52.dp)
                                        .testTag("onboarding_next_button"),
                                ) {
                                    Text("Next")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        feedback.playTap()
                                        errorMessage = null
                                        accountErrorMessage = null
                                        moveToStep(4)
                                    },
                                    enabled = !isSubmitting && !isAuthBusy,
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .height(52.dp)
                                        .testTag("onboarding_account_skip_button"),
                                ) {
                                    Text("Continue as Guest")
                                }
                            }
                        }
                    }

                    else -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { submitComplete(launchLiveTutorial = false) },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("onboarding_finish_button"),
                            ) {
                                Text("Start Using Lucy")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        feedback.playTap()
                                        moveToStep(3)
                                    },
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                ) {
                                    Text("Back")
                                }
                                OutlinedButton(
                                    onClick = { submitComplete(launchLiveTutorial = true) },
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .weight(1.6f)
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("onboarding_start_tutorial_button"),
                                ) {
                                    Text("Finish & Open Live App Tour")
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun OnboardingWelcomeStep(
    themeId: String,
    currencyCount: Int,
    categoryCount: Int,
) {
    LucyHeroSurface {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            LucyMascot(
                expression = LucyExpression.WAVING,
                themeId = themeId,
                size = 78.dp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Welcome to Lucy",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Your friendly, offline-ready personal finance companion with a playful companion world.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    LucyGroupedSection {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Personal Finance Tools",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Log income and expenses across $currencyCount currencies, organize $categoryCount categories, grow savings goals, and view clean analytics right on your device.",
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LucyHairlineDivider(insetStart = 16.dp)
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Playful Game World",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Keep daily streaks alive, earn XP and virtual coins for consistent money habits, unlock badges, and style Lucy across ${ThemeCatalog.themes.size} themes.",
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnboardingPersonalizeStep(
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    currencies: List<CurrencyInfo>,
    selectedCurrency: String,
    onSelectCurrency: (String) -> Unit,
    soundEnabled: Boolean,
    onToggleSound: (Boolean) -> Unit,
    hapticsEnabled: Boolean,
    onToggleHaptics: (Boolean) -> Unit,
    particlesEnabled: Boolean,
    onToggleParticles: (Boolean) -> Unit,
) {
    Text(
        text = "Make Lucy Yours",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )
    Text(
        text = "Set your nickname, primary currency, and comfort toggles—every preference can be changed later in Settings.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    OutlinedTextField(
        value = displayName,
        onValueChange = onDisplayNameChange,
        label = { Text("What should Lucy call you?") },
        placeholder = { Text("Defaults to Friend if left blank") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_name_input"),
    )

    var currencySearchQuery by rememberSaveable { mutableStateOf("") }
    val filteredCurrencies = remember(currencies, currencySearchQuery) {
        filterCurrencies(currencies, currencySearchQuery)
    }

    LucySectionHeader(title = "Primary Currency")

    OutlinedTextField(
        value = currencySearchQuery,
        onValueChange = { currencySearchQuery = it },
        label = { Text("Search currency (${currencies.size} supported)") },
        placeholder = { Text("Search ISO code, name, or symbol") },
        leadingIcon = {
            Icon(imageVector = Icons.Filled.Search, contentDescription = null)
        },
        trailingIcon = {
            if (currencySearchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { currencySearchQuery = "" },
                    modifier = Modifier.defaultMinSize(
                        minWidth = LucyDimens.MinTouchTarget,
                        minHeight = LucyDimens.MinTouchTarget,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear currency search",
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_currency_search"),
    )

    if (filteredCurrencies.isEmpty()) {
        LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
            Text(
                text = "No currencies match \"$currencySearchQuery\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        val isDark = LocalDarkTheme.current
        filteredCurrencies.forEach { info ->
            val selected = selectedCurrency == info.code
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(RoundedCornerShape(LucyDimens.TileRadius))
                    .clickable { onSelectCurrency(info.code) },
                shape = RoundedCornerShape(LucyDimens.TileRadius),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.56f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.78f else 0.90f)
                },
                border = if (selected) {
                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                } else {
                    BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant)
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = { onSelectCurrency(info.code) },
                    )
                    Column(modifier = Modifier.padding(start = 6.dp)) {
                        Text(
                            text = "${info.code} · ${info.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${info.displaySymbol} · ${info.exponent.toInt()} decimal places",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    LucyGroupedSection {
        Text(
            text = "Basic Preferences",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        )
        OnboardingSwitchRow("Sound Effects", soundEnabled, onToggleSound)
        LucyHairlineDivider(insetStart = 16.dp)
        OnboardingSwitchRow("Haptic Feedback", hapticsEnabled, onToggleHaptics)
        LucyHairlineDivider(insetStart = 16.dp)
        OnboardingSwitchRow("Ambient Theme Particles", particlesEnabled, onToggleParticles)
    }
}

@Composable
private fun OnboardingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun OnboardingThemeAndAppearanceStep(
    selectedThemeId: String,
    selectedAppearanceMode: AppearanceMode,
    systemDark: Boolean,
    customColorHex: String?,
    colorSearchQuery: String,
    matchingThemes: List<ThemeSpec>,
    previewSpec: ThemeSpec,
    reducedMotion: Boolean,
    onQueryChange: (String) -> Unit,
    onSelectAppearance: (AppearanceMode) -> Unit,
    onSelectCustomColor: (String?) -> Unit,
    onSelectTheme: (ThemeSpec) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LucyMascot(
            expression = LucyExpression.HAPPY,
            themeId = selectedThemeId,
            size = 58.dp,
        )
        Column {
            Text(
                text = "Choose Your Look",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Search colours by shade, pick Light or Dark, and preview live.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    AppearanceModeSelectorCard(
        selectedMode = selectedAppearanceMode,
        onSelectMode = onSelectAppearance,
    )

    OutlinedTextField(
        value = colorSearchQuery,
        onValueChange = onQueryChange,
        label = { Text("Search by colour or mood") },
        placeholder = { Text("e.g. baby pink, sage green, navy blue, charcoal") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (colorSearchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.defaultMinSize(
                        minWidth = LucyDimens.MinTouchTarget,
                        minHeight = LucyDimens.MinTouchTarget,
                    ),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear colour search")
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_color_search_input"),
    )

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_color_chips_row"),
    ) {
        items(ONBOARDING_QUICK_SHADE_CHIPS, key = { it.label }) { chip ->
            val selected = colorSearchQuery.equals(chip.query, ignoreCase = true)
            FilterChip(
                selected = selected,
                onClick = {
                    onQueryChange(if (selected) "" else chip.query)
                },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(chip.swatch)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                    )
                },
                label = { Text(chip.label) },
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            )
        }
    }

    // Live UI preview in selected appearance mode & accent colour before confirming
    LucyTheme(
        themeId = selectedThemeId,
        appearanceMode = selectedAppearanceMode,
        systemIsDark = systemDark,
        customColorHex = customColorHex,
        reducedMotion = reducedMotion,
    ) {
        Surface(
            shape = RoundedCornerShape(LucyDimens.HeroRadius),
            color = previewSpec.colorScheme.background,
            contentColor = previewSpec.colorScheme.onBackground,
            border = BorderStroke(0.85.dp, previewSpec.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_live_preview_card"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ThemePreviewMiniCanvas(
                    theme = previewSpec,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                )
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = previewSpec.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Preview: ${previewSpec.name}" +
                                    (if (customColorHex != null) " ($customColorHex)" else ""),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = previewSpec.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        LucyStatusTag(
                            text = if (previewSpec.isDark) "Dark" else "Light",
                            containerColor = previewSpec.colorScheme.primaryContainer,
                            contentColor = previewSpec.colorScheme.onPrimaryContainer,
                        )
                    }

                    Surface(
                        color = previewSpec.colorScheme.surface,
                        contentColor = previewSpec.colorScheme.onSurface,
                        shape = RoundedCornerShape(LucyDimens.TileRadius),
                        border = BorderStroke(0.85.dp, previewSpec.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Sample Theme Surface",
                                style = MaterialTheme.typography.labelMedium,
                                color = previewSpec.colorScheme.onSurfaceVariant,
                            )
                            LucyAnimatedProgressBar(
                                progress = 0.65f,
                                color = previewSpec.colorScheme.primary,
                                trackColor = previewSpec.colorScheme.surfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Primary Accent",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = previewSpec.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = previewSpec.animation.style.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = previewSpec.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    LucySectionHeader(
        title = if (colorSearchQuery.isBlank()) {
            "Starter Themes"
        } else {
            "Matching Themes (${matchingThemes.size})"
        },
    )

    if (matchingThemes.isEmpty()) {
        LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "No matching unlocked theme name—try a colour chip above or blend a custom accent below!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Show Starter Themes")
                }
            }
        }
    } else {
        matchingThemes.forEach { spec ->
            OnboardingThemeOption(
                spec = spec,
                selected = selectedThemeId == spec.id && customColorHex == null,
                onClick = { onSelectTheme(spec) },
            )
        }
    }

    CustomAccentPickerCard(
        customColorHex = customColorHex,
        onSelectCustomColorHex = onSelectCustomColor,
        presets = ONBOARDING_CUSTOM_PRESETS,
        collapsibleSliders = true,
    )
}

@Composable
private fun OnboardingOptionalAccountStep(
    signedInUser: CloudAuthUser?,
    pendingTransition: PendingAccountTransition?,
    isCreateAccountMode: Boolean,
    emailInput: String,
    emailValidationVisible: Boolean,
    passwordInput: String,
    isAuthBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onToggleMode: (Boolean) -> Unit,
    onEmailChange: (String) -> Unit,
    onEmailFocusChanged: (Boolean) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmitEmailAuth: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onSendPasswordReset: () -> Unit,
    onSignOut: () -> Unit,
    onKeepLocalData: () -> Unit,
    onUseCleanLedger: () -> Unit,
    onCancelTransition: () -> Unit,
) {
    val cleanEmail = AuthEmailValidator.normalize(emailInput)
    val emailFormatError = if (emailValidationVisible) {
        AuthEmailValidator.validationErrorOrNull(cleanEmail)
    } else {
        null
    }
    val emailValid = emailValidationVisible && cleanEmail.isNotEmpty() && AuthEmailValidator.isValid(cleanEmail)

    Text(
        text = "Optional Account & Sync",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )
    Text(
        text = "Create an account or sign in for optional cloud backup and sync—or continue as a Guest and explore Lucy completely offline.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (!statusMessage.isNullOrBlank()) {
        LucyFeedbackBanner(
            message = statusMessage,
            isError = false,
            modifier = Modifier.testTag("onboarding_account_status_card"),
        )
    }

    if (!errorMessage.isNullOrBlank()) {
        LucyFeedbackBanner(
            message = errorMessage,
            isError = true,
            modifier = Modifier.testTag("onboarding_account_error_card"),
        )
    }

    if (pendingTransition != null) {
        LucyHeroSurface(
            accentColor = MaterialTheme.colorScheme.secondary,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.testTag("onboarding_account_transition_card"),
        ) {
            Text(
                text = if (pendingTransition.kind == AccountTransitionKind.CROSS_ACCOUNT_SWITCH_REQUIRED) {
                    "Previous account data found on this device"
                } else {
                    "Local Guest data found on this device"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = "Detected ${pendingTransition.localTransactionCount} transaction(s) and ${pendingTransition.localGoalCount} goal(s). Choose how to continue without mixing accounts:",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (pendingTransition.kind == AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN) {
                Button(
                    onClick = onKeepLocalData,
                    enabled = !isAuthBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Keep Guest Data in This Account")
                }
            }
            OutlinedButton(
                onClick = onUseCleanLedger,
                enabled = !isAuthBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text(
                    if (pendingTransition.kind == AccountTransitionKind.CROSS_ACCOUNT_SWITCH_REQUIRED) {
                        "Clear Previous Cache & Switch"
                    } else {
                        "Clear Guest Data & Start Fresh"
                    },
                )
            }
            TextButton(
                onClick = onCancelTransition,
                enabled = !isAuthBusy,
                modifier = Modifier
                    .align(Alignment.End)
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Sign Out & Keep Current Device Data")
            }
        }
    } else if (signedInUser != null) {
        val accountEmail = signedInUser.email
        val hasValidSignedInEmail = accountEmail != null && AuthEmailValidator.isValid(accountEmail)
        LucyHeroSurface(
            accentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("onboarding_account_signed_in_card"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudDone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = if (signedInUser.isNewUser) "Account created" else "Signed in",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = accountEmail ?: signedInUser.displayName ?: "Connected account",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (accountEmail != null) {
                        LucyStatusTag(
                            text = if (hasValidSignedInEmail) {
                                "Email format valid"
                            } else {
                                "Email format needs review"
                            },
                            containerColor = if (hasValidSignedInEmail) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            contentColor = if (hasValidSignedInEmail) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                        )
                    }
                }
            }
            Text(
                text = "You can enable encrypted cloud backups or sync anytime in Settings -> Cloud & Sync.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onSignOut,
                enabled = !isAuthBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                    .testTag("onboarding_account_sign_out_button"),
            ) {
                Text("Sign Out & Switch to Guest")
            }
        }
    } else {
        LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Currently browsing in Guest mode (local only)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                OutlinedButton(
                    onClick = onGoogleSignIn,
                    enabled = !isAuthBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("onboarding_google_button"),
                ) {
                    Text("Continue with Google")
                }

                LucyHairlineDivider()

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isCreateAccountMode,
                        onClick = { onToggleMode(true) },
                        label = { Text("Create Account") },
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("onboarding_account_mode_create"),
                    )
                    FilterChip(
                        selected = !isCreateAccountMode,
                        onClick = { onToggleMode(false) },
                        label = { Text("Sign In") },
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("onboarding_account_mode_signin"),
                    )
                }

                OutlinedTextField(
                    value = emailInput,
                    onValueChange = onEmailChange,
                    label = { Text("Email address") },
                    singleLine = true,
                    enabled = !isAuthBusy,
                    isError = emailFormatError != null,
                    supportingText = {
                        when {
                            emailFormatError != null -> Text(emailFormatError)
                            emailValid -> Text("Valid email format")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onEmailFocusChanged(it.isFocused) }
                        .testTag("onboarding_account_email_input"),
                )

                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = onPasswordChange,
                    label = { Text("Password") },
                    supportingText = {
                        if (isCreateAccountMode) {
                            Text("At least 8 characters")
                        }
                    },
                    singleLine = true,
                    enabled = !isAuthBusy,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_account_password_input"),
                )

                Button(
                    onClick = onSubmitEmailAuth,
                    enabled = !isAuthBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("onboarding_account_submit_button"),
                ) {
                    if (isAuthBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(if (isCreateAccountMode) "Create Account" else "Sign In")
                    }
                }

                if (!isCreateAccountMode) {
                    TextButton(
                        onClick = onSendPasswordReset,
                        enabled = !isAuthBusy,
                        modifier = Modifier
                            .align(Alignment.End)
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("onboarding_account_reset_button"),
                    ) {
                        Text("Forgot Password?")
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingGuideOverviewStep(
    displayName: String,
    selectedCurrency: String,
    previewSpec: ThemeSpec,
    customColorHex: String?,
    signedInEmail: String?,
    isSignedIn: Boolean,
    guideIndex: Int,
    onSelectGuideIndex: (Int) -> Unit,
) {
    val stop = ONBOARDING_GUIDE_STOPS[guideIndex.coerceIn(0, ONBOARDING_GUIDE_STOPS.lastIndex)]

    Text(
        text = "You're All Set, $displayName!",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )
    Text(
        text = "Here is a quick look at Lucy's workspace before you jump in. You can replay the live tour anytime in Settings.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    LucyHeroSurface {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Quick App Preview · ${guideIndex + 1} of ${ONBOARDING_GUIDE_STOPS.size}",
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stop.title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stop.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stop.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LucyHairlineDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                onClick = { onSelectGuideIndex(guideIndex - 1) },
                enabled = guideIndex > 0,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Previous Tip")
            }
            TextButton(
                onClick = {
                    onSelectGuideIndex(
                        if (guideIndex < ONBOARDING_GUIDE_STOPS.lastIndex) guideIndex + 1 else 0,
                    )
                },
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text(if (guideIndex < ONBOARDING_GUIDE_STOPS.lastIndex) "Next Tip" else "Restart Tips")
            }
        }
    }

    LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Setup Summary",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            val lookSummary = if (customColorHex != null) {
                "${previewSpec.name} + Custom $customColorHex"
            } else {
                previewSpec.name
            }
            val accountSummary = if (isSignedIn) {
                signedInEmail ?: "Signed in"
            } else {
                "Guest (Local only)"
            }
            Text(
                text = "Name: $displayName · Currency: $selectedCurrency · Look: $lookSummary (${if (previewSpec.isDark) "Dark" else "Light"}) · Account: $accountSummary",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnboardingThemeOption(
    spec: ThemeSpec,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val isDark = LocalDarkTheme.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
            .clip(RoundedCornerShape(LucyDimens.TileRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(LucyDimens.TileRadius),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.56f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.78f else 0.90f)
        },
        border = if (selected) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant)
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${spec.subtitle} · ${if (spec.isDark) "Dark" else "Light"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ThemeSwatchDot(spec.colorScheme.primary)
                ThemeSwatchDot(spec.outfit.hoodie)
                ThemeSwatchDot(spec.colorScheme.background)
            }
        }
    }
}

@Composable
private fun ThemeSwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape),
    )
}

