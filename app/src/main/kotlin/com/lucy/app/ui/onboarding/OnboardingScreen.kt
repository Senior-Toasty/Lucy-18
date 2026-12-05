package com.lucy.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
import com.lucy.app.ui.components.LucyInfoNotice
import com.lucy.app.ui.components.LucyMascot
import com.lucy.app.ui.components.LucyMotion
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.ThemeBackground
import com.lucy.app.ui.components.ThemePreviewMiniCanvas
import com.lucy.app.ui.components.decimalPrecisionLabel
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

private enum class PersonalizeSubstep {
    NAME,
    CURRENCY,
}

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
    val shortTitle: String,
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val expression: LucyExpression,
)

private val ONBOARDING_GUIDE_STOPS = listOf(
    OnboardingGuideStop(
        shortTitle = "1. Dashboard",
        title = "Dashboard & Companion",
        summary = "Your Home view greets you by time of day, surfaces your active-goal progress, and tracks your daily streak and XP.",
        icon = Icons.Outlined.Home,
        expression = LucyExpression.WAVING,
    ),
    OnboardingGuideStop(
        shortTitle = "2. Custom Nav",
        title = "Bottom Navigation & Settings",
        summary = "Jump between Home, Transactions, Goals, Insights, and Rewards in one tap. Settings is always available in the top bar.",
        icon = Icons.Outlined.Tune,
        expression = LucyExpression.HAPPY,
    ),
    OnboardingGuideStop(
        shortTitle = "3. Quick Ledger",
        title = "Quick + Entry & Ledger",
        summary = "Tap + on any main tab to log income or expenses with categories, notes, and timestamps—saved immediately on-device.",
        icon = Icons.AutoMirrored.Outlined.ReceiptLong,
        expression = LucyExpression.PROUD,
    ),
    OnboardingGuideStop(
        shortTitle = "4. Currencies",
        title = "Multi-Currency Precision",
        summary = "Every entry and savings goal keeps its exact native currency using decimal-safe calculations.",
        icon = Icons.Outlined.CurrencyExchange,
        expression = LucyExpression.THINKING,
    ),
    OnboardingGuideStop(
        shortTitle = "5. Goals",
        title = "Savings Goals & Milestones",
        summary = "Organize dedicated savings goals, record deposits or withdrawals separately, and celebrate 25%, 50%, 75%, and 100% milestones.",
        icon = Icons.Outlined.Flag,
        expression = LucyExpression.DETERMINED,
    ),
    OnboardingGuideStop(
        shortTitle = "6. Themes",
        title = "225 Themes & Custom Colours",
        summary = "Open Settings -> Theme Studio anytime to search colours, switch Light/Dark/System mode, or fine-tune a custom accent.",
        icon = Icons.Outlined.Palette,
        expression = LucyExpression.LOVING,
    ),
    OnboardingGuideStop(
        shortTitle = "7. Expressions",
        title = "Lucy Mascot Expressions",
        summary = "Lucy reacts across 15 expressions as your momentum, streaks, and savings milestones evolve.",
        icon = Icons.Outlined.Mood,
        expression = LucyExpression.COOL,
    ),
    OnboardingGuideStop(
        shortTitle = "8. XP & Coins",
        title = "Game World: Streaks, XP, Coins & Badges",
        summary = "Claim daily check-ins, level up with XP, earn virtual coins (separate from real money), and unlock 250 achievement badges.",
        icon = Icons.Outlined.AutoAwesome,
        expression = LucyExpression.CELEBRATING,
    ),
)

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
    val focusManager = LocalFocusManager.current
    val systemDark = isSystemInDarkTheme()
    val reducedMotion = LocalReducedMotion.current

    var step by rememberSaveable { mutableIntStateOf(initialStep.coerceIn(0, UserPreferences.MAX_ONBOARDING_STEP)) }
    var personalizeSubstep by rememberSaveable { mutableStateOf(PersonalizeSubstep.NAME) }
    var displayName by rememberSaveable { mutableStateOf(initialName) }
    var selectedCurrency by rememberSaveable { mutableStateOf(initialCurrency) }
    var currencySearchQuery by rememberSaveable { mutableStateOf("") }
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

    val scrollState = rememberScrollState()
    LaunchedEffect(step, personalizeSubstep) {
        scrollState.scrollTo(0)
    }

    fun moveToStep(
        nextStep: Int,
        substepOverride: PersonalizeSubstep? = null,
    ) {
        val clamped = nextStep.coerceIn(0, UserPreferences.MAX_ONBOARDING_STEP)
        if (clamped == 1) {
            personalizeSubstep = substepOverride ?: if (step > 1) {
                PersonalizeSubstep.CURRENCY
            } else {
                PersonalizeSubstep.NAME
            }
        }
        step = clamped
        onStepChanged(clamped)
    }

    fun handleBackAction() {
        if (isSubmitting || (step == 3 && isAuthBusy)) return
        focusManager.clearFocus()
        errorMessage = null
        feedback.playTap()
        when {
            step == 1 && personalizeSubstep == PersonalizeSubstep.CURRENCY -> {
                personalizeSubstep = PersonalizeSubstep.NAME
            }
            step == 2 -> {
                moveToStep(1, substepOverride = PersonalizeSubstep.CURRENCY)
            }
            step > 0 -> {
                moveToStep(step - 1)
            }
        }
    }

    fun advanceFromNameStep(skipIfBlankOrInvalid: Boolean = false) {
        val trimmed = displayName.trim()
        if (!skipIfBlankOrInvalid && trimmed.length > 50) {
            feedback.playWarning()
            errorMessage = "Name must be at most 50 characters."
            return
        }
        if (skipIfBlankOrInvalid && trimmed.length > 50) {
            displayName = ""
            onPreferredNameChanged("")
        } else {
            onPreferredNameChanged(trimmed)
        }
        focusManager.clearFocus()
        feedback.playTap()
        errorMessage = null
        personalizeSubstep = PersonalizeSubstep.CURRENCY
    }

    BackHandler(enabled = step > 0) {
        handleBackAction()
    }

    fun submitSkip() {
        if (isSubmitting) return
        focusManager.clearFocus()
        isSubmitting = true
        errorMessage = null
        scope.launch {
            val safeName = displayName.trim().takeIf { it.length <= 50 }.orEmpty()
            val res = onSkip(safeName, selectedCurrency, selectedTheme)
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
        focusManager.clearFocus()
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

    val stageSubtitle = when {
        step == 0 -> "Welcome"
        step == 1 && personalizeSubstep == PersonalizeSubstep.NAME -> "Your Name"
        step == 1 && personalizeSubstep == PersonalizeSubstep.CURRENCY -> "Currency"
        step == 2 -> "Appearance"
        step == 3 -> "Optional"
        else -> "Ready"
    }

    val progressFraction = when {
        step == 0 -> 0.20f
        step == 1 && personalizeSubstep == PersonalizeSubstep.NAME -> 0.30f
        step == 1 && personalizeSubstep == PersonalizeSubstep.CURRENCY -> 0.45f
        step == 2 -> 0.60f
        step == 3 -> 0.80f
        else -> 1.00f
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
                    OnboardingTopHeader(
                        step = step,
                        stageSubtitle = stageSubtitle,
                        progressFraction = progressFraction,
                        isBusy = isSubmitting || (step == 3 && isAuthBusy),
                        textBtnColors = textBtnColors,
                        onBack = ::handleBackAction,
                        onSkipSetup = {
                            feedback.playTap()
                            submitSkip()
                        },
                    )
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
                            .verticalScroll(scrollState),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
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
                                        substep = personalizeSubstep,
                                        displayName = displayName,
                                        onDisplayNameChange = {
                                            displayName = it
                                            errorMessage = null
                                            onPreferredNameChanged(it)
                                        },
                                        onAdvanceFromName = { advanceFromNameStep(skipIfBlankOrInvalid = false) },
                                        onSkipName = { advanceFromNameStep(skipIfBlankOrInvalid = true) },
                                        themeId = selectedTheme,
                                        currencies = currencies,
                                        selectedCurrency = selectedCurrency,
                                        currencySearchQuery = currencySearchQuery,
                                        onCurrencySearchChange = { currencySearchQuery = it },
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
                                        textBtnColors = textBtnColors,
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
                                        currencies = currencies,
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

                    OnboardingBottomDock(
                        step = step,
                        personalizeSubstep = personalizeSubstep,
                        isSubmitting = isSubmitting,
                        isAuthBusy = isAuthBusy,
                        isSignedInReady = signedInUser != null && pendingAccountTransition == null,
                        outlinedBtnColors = outlinedBtnColors,
                        onSkipSetup = {
                            feedback.playTap()
                            submitSkip()
                        },
                        onGetStarted = {
                            feedback.playTap()
                            errorMessage = null
                            moveToStep(1, substepOverride = PersonalizeSubstep.NAME)
                        },
                        onBack = ::handleBackAction,
                        onNext = {
                            when {
                                step == 1 && personalizeSubstep == PersonalizeSubstep.NAME -> {
                                    advanceFromNameStep(skipIfBlankOrInvalid = false)
                                }
                                step == 1 && personalizeSubstep == PersonalizeSubstep.CURRENCY -> {
                                    focusManager.clearFocus()
                                    feedback.playTap()
                                    errorMessage = null
                                    moveToStep(2)
                                }
                                step == 2 -> {
                                    focusManager.clearFocus()
                                    feedback.playTap()
                                    errorMessage = null
                                    moveToStep(3)
                                }
                                step == 3 -> {
                                    focusManager.clearFocus()
                                    feedback.playTap()
                                    errorMessage = null
                                    accountErrorMessage = null
                                    moveToStep(4)
                                }
                            }
                        },
                        onContinueAsGuest = {
                            focusManager.clearFocus()
                            feedback.playTap()
                            errorMessage = null
                            accountErrorMessage = null
                            moveToStep(4)
                        },
                        onFinish = { launchTutorial ->
                            submitComplete(launchLiveTutorial = launchTutorial)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingTopHeader(
    step: Int,
    stageSubtitle: String,
    progressFraction: Float,
    isBusy: Boolean,
    textBtnColors: androidx.compose.material3.ButtonColors,
    onBack: () -> Unit,
    onSkipSetup: () -> Unit,
) {
    val isDark = LocalDarkTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LucyDimens.ScreenHorizontal, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (step == 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Savings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.72f),
                        ) {
                            IconButton(
                                onClick = onBack,
                                enabled = !isBusy,
                                modifier = Modifier
                                    .defaultMinSize(
                                        minWidth = LucyDimens.MinTouchTarget,
                                        minHeight = LucyDimens.MinTouchTarget,
                                    )
                                    .testTag("onboarding_top_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Previous step",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        if (step == 0) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Step ${step + 1} of 5",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "· $stageSubtitle",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (step < 4) {
                    TextButton(
                        onClick = onSkipSetup,
                        enabled = !isBusy,
                        colors = textBtnColors,
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("onboarding_skip_button"),
                    ) {
                        Text("Skip")
                    }
                }
            }

            val percentInt = (progressFraction * 100f).toInt()
            LucyAnimatedProgressBar(
                progress = progressFraction,
                height = 6.dp,
                modifier = Modifier
                    .semantics {
                        contentDescription = "Onboarding progress $percentInt percent"
                    }
                    .testTag("onboarding_progress_bar"),
            )
        }
        LucyHairlineDivider()
    }
}

@Composable
private fun OnboardingBottomDock(
    step: Int,
    personalizeSubstep: PersonalizeSubstep,
    isSubmitting: Boolean,
    isAuthBusy: Boolean,
    isSignedInReady: Boolean,
    outlinedBtnColors: androidx.compose.material3.ButtonColors,
    onSkipSetup: () -> Unit,
    onGetStarted: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onFinish: (Boolean) -> Unit,
) {
    val ctaShape = RoundedCornerShape(14.dp)
    when (step) {
        0 -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onSkipSetup,
                    enabled = !isSubmitting,
                    colors = outlinedBtnColors,
                    shape = ctaShape,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("onboarding_skip_setup_button"),
                ) {
                    Text(
                        text = "Skip Setup",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    onClick = onGetStarted,
                    enabled = !isSubmitting,
                    shape = ctaShape,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(52.dp)
                        .testTag("onboarding_get_started_button"),
                ) {
                    Text(
                        text = "Let's begin",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        1, 2 -> {
            val primaryLabel = when {
                step == 1 && personalizeSubstep == PersonalizeSubstep.NAME -> "Continue"
                step == 1 && personalizeSubstep == PersonalizeSubstep.CURRENCY -> "Continue"
                else -> "Continue"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onBack,
                    enabled = !isSubmitting,
                    colors = outlinedBtnColors,
                    shape = ctaShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("onboarding_back_button"),
                ) {
                    Text("Back")
                }
                Button(
                    onClick = onNext,
                    enabled = !isSubmitting,
                    shape = ctaShape,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(52.dp)
                        .testTag("onboarding_next_button"),
                ) {
                    Text(primaryLabel)
                }
            }
        }

        3 -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onBack,
                    enabled = !isSubmitting && !isAuthBusy,
                    colors = outlinedBtnColors,
                    shape = ctaShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("onboarding_back_button"),
                ) {
                    Text("Back")
                }
                if (isSignedInReady) {
                    Button(
                        onClick = onNext,
                        enabled = !isSubmitting && !isAuthBusy,
                        shape = ctaShape,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .testTag("onboarding_next_button"),
                    ) {
                        Text("Continue")
                    }
                } else {
                    Button(
                        onClick = onContinueAsGuest,
                        enabled = !isSubmitting && !isAuthBusy,
                        shape = ctaShape,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .testTag("onboarding_account_skip_button"),
                    ) {
                        Text(
                            text = "Continue as Guest",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                    onClick = { onFinish(false) },
                    enabled = !isSubmitting,
                    shape = ctaShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("onboarding_finish_button"),
                ) {
                    Text("Open Lucy")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        enabled = !isSubmitting,
                        colors = outlinedBtnColors,
                        shape = ctaShape,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("onboarding_back_button"),
                    ) {
                        Text("Back")
                    }
                    OutlinedButton(
                        onClick = { onFinish(true) },
                        enabled = !isSubmitting,
                        colors = outlinedBtnColors,
                        shape = ctaShape,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1.7f)
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("onboarding_start_tutorial_button"),
                    ) {
                        Text(
                            text = "Finish & Open Live App Tour",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
    LucyHeroSurface(
        contentPadding = PaddingValues(18.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary),
                )
                Text(
                    text = "Hi! I'm Lucy, your money companion",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f),
                modifier = Modifier.size(92.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    LucyMascot(
                        expression = LucyExpression.WAVING,
                        themeId = themeId,
                        size = 82.dp,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Money made calm.",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Welcome to Lucy",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Your money, minus the noise. An offline-ready companion built for everyday habits.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf("No spreadsheets", "Private by default", "Built for habits").forEach { label ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
        }
    }

    LucyGroupedSection {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Personal Finance Tools",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Log income and expenses across $currencyCount currencies, organize $categoryCount categories, grow savings goals, and view honest analytics on-device.",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LucyHairlineDivider(insetStart = 68.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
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
}

@Composable
private fun OnboardingPersonalizeStep(
    substep: PersonalizeSubstep,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    onAdvanceFromName: () -> Unit,
    onSkipName: () -> Unit,
    themeId: String,
    currencies: List<CurrencyInfo>,
    selectedCurrency: String,
    currencySearchQuery: String,
    onCurrencySearchChange: (String) -> Unit,
    onSelectCurrency: (String) -> Unit,
    soundEnabled: Boolean,
    onToggleSound: (Boolean) -> Unit,
    hapticsEnabled: Boolean,
    onToggleHaptics: (Boolean) -> Unit,
    particlesEnabled: Boolean,
    onToggleParticles: (Boolean) -> Unit,
    textBtnColors: androidx.compose.material3.ButtonColors,
) {
    val enterDurationMs = LucyMotion.duration(LucyMotion.MEDIUM_MS)
    val exitDurationMs = LucyMotion.duration(LucyMotion.FAST_MS)

    AnimatedContent(
        targetState = substep,
        transitionSpec = {
            if (enterDurationMs == 0) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val movingForward = targetState == PersonalizeSubstep.CURRENCY
                val enter = fadeIn(
                    animationSpec = tween(durationMillis = enterDurationMs, easing = FastOutSlowInEasing),
                ) + slideInHorizontally(
                    animationSpec = tween(durationMillis = enterDurationMs, easing = FastOutSlowInEasing),
                ) { width -> if (movingForward) width / 8 else -width / 8 }
                val exit = fadeOut(
                    animationSpec = tween(durationMillis = exitDurationMs, easing = FastOutSlowInEasing),
                ) + slideOutHorizontally(
                    animationSpec = tween(durationMillis = exitDurationMs, easing = FastOutSlowInEasing),
                ) { width -> if (movingForward) -width / 8 else width / 8 }
                enter togetherWith exit
            }
        },
        label = "personalizeSubstepTransition",
    ) { activeSubstep ->
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (activeSubstep) {
                PersonalizeSubstep.NAME -> OnboardingNameSubstep(
                    displayName = displayName,
                    onDisplayNameChange = onDisplayNameChange,
                    onAdvanceFromName = onAdvanceFromName,
                    onSkipName = onSkipName,
                    themeId = themeId,
                    textBtnColors = textBtnColors,
                )

                PersonalizeSubstep.CURRENCY -> OnboardingCurrencySubstep(
                    displayName = displayName,
                    currencies = currencies,
                    selectedCurrency = selectedCurrency,
                    currencySearchQuery = currencySearchQuery,
                    onCurrencySearchChange = onCurrencySearchChange,
                    onSelectCurrency = onSelectCurrency,
                    soundEnabled = soundEnabled,
                    onToggleSound = onToggleSound,
                    hapticsEnabled = hapticsEnabled,
                    onToggleHaptics = onToggleHaptics,
                    particlesEnabled = particlesEnabled,
                    onToggleParticles = onToggleParticles,
                )
            }
        }
    }
}

@Composable
private fun OnboardingNameSubstep(
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    onAdvanceFromName: () -> Unit,
    onSkipName: () -> Unit,
    themeId: String,
    textBtnColors: androidx.compose.material3.ButtonColors,
) {
    val trimmedLength = displayName.trim().length
    val isTooLong = trimmedLength > 50
    val previewName = displayName.trim().ifEmpty { "Friend" }

    LucyHeroSurface(
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
                modifier = Modifier.size(70.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    LucyMascot(
                        expression = LucyExpression.HAPPY,
                        themeId = themeId,
                        size = 62.dp,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "What should Lucy call you?",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Add a first name or nickname so your dashboard greetings and check-ins feel personal. You can skip this or change it anytime in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = displayName,
                onValueChange = { raw ->
                    val hasNewline = raw.contains('\n') || raw.contains('\r')
                    val sanitized = raw.replace("\r", "").replace("\n", "")
                    onDisplayNameChange(sanitized)
                    if (hasNewline) {
                        onAdvanceFromName()
                    }
                },
                label = { Text("Preferred name or nickname") },
                placeholder = { Text("Defaults to Friend if left blank") },
                singleLine = true,
                isError = isTooLong,
                trailingIcon = {
                    if (displayName.isNotEmpty()) {
                        IconButton(
                            onClick = { onDisplayNameChange("") },
                            modifier = Modifier
                                .defaultMinSize(
                                    minWidth = LucyDimens.MinTouchTarget,
                                    minHeight = LucyDimens.MinTouchTarget,
                                )
                                .testTag("onboarding_name_clear_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear name",
                            )
                        }
                    }
                },
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (isTooLong) {
                                "Please keep your name under 50 characters."
                            } else {
                                "Greetings will address you as \"$previewName\"."
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "$trimmedLength/50",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { onAdvanceFromName() },
                    onDone = { onAdvanceFromName() },
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown &&
                            (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                        ) {
                            onAdvanceFromName()
                            true
                        } else {
                            false
                        }
                    }
                    .testTag("onboarding_name_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onSkipName,
                    colors = textBtnColors,
                    modifier = Modifier
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("onboarding_name_skip_button"),
                ) {
                    Text("Skip for now")
                }
            }
        }
    }
}

@Composable
private fun OnboardingCurrencySubstep(
    displayName: String,
    currencies: List<CurrencyInfo>,
    selectedCurrency: String,
    currencySearchQuery: String,
    onCurrencySearchChange: (String) -> Unit,
    onSelectCurrency: (String) -> Unit,
    soundEnabled: Boolean,
    onToggleSound: (Boolean) -> Unit,
    hapticsEnabled: Boolean,
    onToggleHaptics: (Boolean) -> Unit,
    particlesEnabled: Boolean,
    onToggleParticles: (Boolean) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val friendlyName = displayName.trim().ifEmpty { "Friend" }
    val selectedInfo = remember(currencies, selectedCurrency) {
        currencies.firstOrNull { it.code.equals(selectedCurrency, ignoreCase = true) }
    }
    val filteredCurrencies = remember(currencies, currencySearchQuery) {
        filterCurrencies(currencies, currencySearchQuery)
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Choose your primary currency",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Nice to meet you, $friendlyName. Pick your main currency for summaries and defaults across ${currencies.size} supported currencies.",
            style = MaterialTheme.typography.bodyMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    LucyHeroSurface(
        modifier = Modifier.testTag("onboarding_selected_currency_card"),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .widthIn(min = 52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = selectedInfo?.displaySymbol ?: selectedCurrency,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = selectedInfo?.name ?: selectedCurrency,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${selectedInfo?.code ?: selectedCurrency} · ${decimalPrecisionLabel(selectedInfo?.exponent?.toInt() ?: 2)}",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LucyStatusTag(
                text = "Selected",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }

    OutlinedTextField(
        value = currencySearchQuery,
        onValueChange = onCurrencySearchChange,
        label = { Text("Search currency (${currencies.size} supported)") },
        placeholder = { Text("Search name, ISO code, or symbol (e.g. Euro, JPY, €)") },
        leadingIcon = {
            Icon(imageVector = Icons.Filled.Search, contentDescription = null)
        },
        trailingIcon = {
            if (currencySearchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { onCurrencySearchChange("") },
                    modifier = Modifier
                        .defaultMinSize(
                            minWidth = LucyDimens.MinTouchTarget,
                            minHeight = LucyDimens.MinTouchTarget,
                        )
                        .testTag("onboarding_currency_search_clear"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear currency search",
                    )
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_currency_search"),
    )

    Text(
        text = "Showing ${filteredCurrencies.size} of ${currencies.size} currencies",
        style = MaterialTheme.typography.labelMedium.tabular(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("onboarding_currency_count_label"),
    )

    if (filteredCurrencies.isEmpty()) {
        LucyGroupedSection(
            modifier = Modifier.testTag("onboarding_currency_empty_state"),
            contentPadding = PaddingValues(18.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "No currencies match \"$currencySearchQuery\".",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Try a country name, 3-letter ISO code, or symbol like € or ¥.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { onCurrencySearchChange("") },
                    modifier = Modifier
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("onboarding_currency_clear_empty"),
                ) {
                    Text("Clear Search")
                }
            }
        }
    } else {
        val isDark = LocalDarkTheme.current
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            filteredCurrencies.forEach { info ->
                val selected = selectedCurrency.equals(info.code, ignoreCase = true)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onSelectCurrency(info.code) },
                        )
                        .testTag("onboarding_currency_option_${info.code}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.56f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.78f else 0.92f)
                    },
                    border = if (selected) {
                        BorderStroke(1.8.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = info.displaySymbol,
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${info.code} · ${info.name}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = decimalPrecisionLabel(info.exponent.toInt()),
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        RadioButton(
                            selected = selected,
                            onClick = null,
                        )
                    }
                }
            }
        }
    }

    LucyGroupedSection {
        Text(
            text = "Comfort Preferences",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
        )
        OnboardingSwitchRow(
            label = "Sound Effects",
            icon = Icons.AutoMirrored.Outlined.VolumeUp,
            checked = soundEnabled,
            onCheckedChange = onToggleSound,
        )
        LucyHairlineDivider(insetStart = 50.dp)
        OnboardingSwitchRow(
            label = "Haptic Feedback",
            icon = Icons.Outlined.Vibration,
            checked = hapticsEnabled,
            onCheckedChange = onToggleHaptics,
        )
        LucyHairlineDivider(insetStart = 50.dp)
        OnboardingSwitchRow(
            label = "Ambient Theme Particles",
            icon = Icons.Outlined.AutoAwesome,
            checked = particlesEnabled,
            onCheckedChange = onToggleParticles,
        )
    }
}

@Composable
private fun OnboardingSwitchRow(
    label: String,
    icon: ImageVector,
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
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
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
            modifier = Modifier.size(62.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                LucyMascot(
                    expression = LucyExpression.HAPPY,
                    themeId = selectedThemeId,
                    size = 56.dp,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Choose Your Look",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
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
        shape = RoundedCornerShape(14.dp),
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Sample Theme Surface",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = previewSpec.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "$2,480.50",
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = previewSpec.colorScheme.onSurface,
                                )
                            }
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
    var showPassword by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Keep Lucy safe.",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Optional Account & Sync",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "Back up your data with a private account. Everything still works offline, and you can skip this for now.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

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
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("onboarding_google_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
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
                    shape = RoundedCornerShape(14.dp),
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
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassword = !showPassword },
                            modifier = Modifier.defaultMinSize(
                                minWidth = LucyDimens.MinTouchTarget,
                                minHeight = LucyDimens.MinTouchTarget,
                            ),
                        ) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_account_password_input"),
                )

                Button(
                    onClick = onSubmitEmailAuth,
                    enabled = !isAuthBusy,
                    shape = RoundedCornerShape(14.dp),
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

        LucyInfoNotice(
            message = "Local data stays private on-device in Guest mode. If you sign in later, you choose whether to keep or separate existing records.",
        )
    }
}

@Composable
private fun OnboardingGuideOverviewStep(
    displayName: String,
    selectedCurrency: String,
    currencies: List<CurrencyInfo>,
    previewSpec: ThemeSpec,
    customColorHex: String?,
    signedInEmail: String?,
    isSignedIn: Boolean,
    guideIndex: Int,
    onSelectGuideIndex: (Int) -> Unit,
) {
    val safeIndex = guideIndex.coerceIn(0, ONBOARDING_GUIDE_STOPS.lastIndex)
    val stop = ONBOARDING_GUIDE_STOPS[safeIndex]
    val isDark = LocalDarkTheme.current
    val currencySymbol = remember(currencies, selectedCurrency) {
        currencies.firstOrNull { it.code.equals(selectedCurrency, ignoreCase = true) }?.displaySymbol
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "You're All Set, $displayName!",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Tap any of the 8 highlights below to preview Lucy before you jump in. You can replay the live tour anytime in Settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    LucyHeroSurface(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Quick App Preview · ${safeIndex + 1} of ${ONBOARDING_GUIDE_STOPS.size}",
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(end = 8.dp),
            )
            LucyStatusTag(
                text = stop.shortTitle,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(68.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    LucyMascot(
                        expression = stop.expression,
                        themeId = previewSpec.id,
                        size = 58.dp,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stop.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stop.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LucyHairlineDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                onClick = { onSelectGuideIndex(safeIndex - 1) },
                enabled = safeIndex > 0,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Previous Tip")
            }
            TextButton(
                onClick = {
                    onSelectGuideIndex(
                        if (safeIndex < ONBOARDING_GUIDE_STOPS.lastIndex) safeIndex + 1 else 0,
                    )
                },
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text(if (safeIndex < ONBOARDING_GUIDE_STOPS.lastIndex) "Next Tip" else "Restart Tips")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ONBOARDING_GUIDE_STOPS.chunked(2).forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEachIndexed { colIdx, item ->
                    val idx = rowIdx * 2 + colIdx
                    val selected = idx == safeIndex
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .clip(RoundedCornerShape(12.dp))
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onSelectGuideIndex(idx) },
                            )
                            .testTag("onboarding_guide_stop_$idx"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.45f else 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.78f else 0.90f)
                        },
                        border = if (selected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = item.shortTitle,
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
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
            val currencyLabel = if (currencySymbol != null) {
                "$selectedCurrency ($currencySymbol)"
            } else {
                selectedCurrency
            }
            Text(
                text = "Name: $displayName · Currency: $currencyLabel · Look: $lookSummary (${if (previewSpec.isDark) "Dark" else "Light"}) · Account: $accountSummary",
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
            .clip(RoundedCornerShape(12.dp))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(12.dp),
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
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RadioButton(selected = selected, onClick = null)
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
