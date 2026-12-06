package com.lucy.app.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.lucy.app.BuildConfig
import com.lucy.app.MainUiState
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.backup.BackupPreview
import com.lucy.app.data.backup.BackupSerializer
import com.lucy.app.data.cloud.AuthEmailValidator
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.DashboardWidgetId
import com.lucy.app.data.prefs.MotionPreference
import com.lucy.app.data.prefs.NavTabId
import com.lucy.app.data.prefs.ThemePreferencesConfig
import com.lucy.app.data.prefs.UserCustomTheme
import com.lucy.app.ui.adaptive.LucyAdaptiveTwoPane
import com.lucy.app.ui.components.CurrencyPickerSheet
import com.lucy.app.ui.components.Lucy2
import com.lucy.app.ui.components.Lucy2Card
import com.lucy.app.ui.components.Lucy2Header
import com.lucy.app.ui.components.Lucy2IconButton
import com.lucy.app.ui.components.Lucy2SectionHeader
import com.lucy.app.ui.components.Lucy2Segmented
import com.lucy.app.ui.components.LucyCustomizedMascot
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyFeedbackBanner
import com.lucy.app.ui.components.LucyGroupedActionRow
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyCustomizedMascot
import com.lucy.app.ui.components.LucyScreenHeader
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.ThemePreviewMiniCanvas
import com.lucy.app.ui.components.decimalPrecisionLabel
import com.lucy.app.ui.components.lucyPillChipColors
import com.lucy.app.ui.components.lucyTonalFieldColors
import com.lucy.app.ui.feedback.LocalLucyFeedback
import com.lucy.app.ui.navigation.NavigationTabCatalog
import com.lucy.app.ui.theme.AppearanceModeSelectorCard
import com.lucy.app.ui.theme.CustomAccentPickerCard
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalReducedMotion
import com.lucy.app.ui.theme.LocalThemeSpec
import com.lucy.app.ui.theme.ThemeCatalog
import com.lucy.app.ui.theme.ThemeSpec
import com.lucy.app.ui.theme.ThemeCustomizerDialog
import com.lucy.app.ui.theme.ThemeIntensityControl
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private data class ReminderTimeOption(
    val hour: Int,
    val label: String,
)

private val REMINDER_TIME_OPTIONS = listOf(
    ReminderTimeOption(9, "9:00 AM"),
    ReminderTimeOption(14, "2:00 PM"),
    ReminderTimeOption(19, "7:00 PM"),
    ReminderTimeOption(21, "9:00 PM"),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState.Ready,
    onUpdateProfile: suspend (displayName: String, currency: String) -> AppResult<ProfileEntity>,
    onOpenCategoryManager: () -> Unit,
    onSelectTheme: (String) -> Unit,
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
    onOpenCloudAccount: () -> Unit = {},
    onSignOutAccount: suspend () -> AppResult<Unit> = { AppResult.Success(Unit) },
    onOpenThemes: () -> Unit = {},
    onOpenMascotStudio: () -> Unit = {},
    onOpenNavigationSettings: () -> Unit = {},
    onOpenDashboardCustomization: () -> Unit = {},
    onOpenCurrencyViewer: () -> Unit = {},
    onOpenDestination: (NavTabId) -> Unit = {},
    onSetAppearanceMode: (AppearanceMode) -> Unit = {},
    onSetCustomThemeColor: (String?) -> Unit = {},
    onUpdateThemeConfig: ((ThemePreferencesConfig) -> Unit)? = null,
    onSaveCustomTheme: ((UserCustomTheme) -> Unit)? = null,
    onResetDefaultTheme: (() -> Unit)? = null,
    onReplayTutorial: () -> Unit = {},
    onResumeTutorial: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    showHeader: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val feedback = LocalLucyFeedback.current
    val reducedMotionActive = LocalReducedMotion.current
    val isDark = LocalDarkTheme.current
    val tonal = LocalLucyTonalColors.current
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()

    var displayName by rememberSaveable(state.profile?.displayName) {
        mutableStateOf(state.profile?.displayName ?: "")
    }
    var selectedCurrency by rememberSaveable(state.activeCurrency) {
        mutableStateOf(state.activeCurrency)
    }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showThemeCustomizer by rememberSaveable { mutableStateOf(false) }
    var statusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isError by rememberSaveable { mutableStateOf(false) }

    var pendingPermissionTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var notificationStatusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var notificationPermissionDenied by rememberSaveable { mutableStateOf(false) }

    var backupBusy by rememberSaveable { mutableStateOf(false) }
    var backupStatusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var backupStatusIsError by rememberSaveable { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var pendingRestorePreview by remember { mutableStateOf<BackupPreview?>(null) }
    var accountActionBusy by rememberSaveable { mutableStateOf(false) }
    var accountStatusMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var accountStatusIsError by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val target = pendingPermissionTarget
        pendingPermissionTarget = null
        if (granted) {
            notificationPermissionDenied = false
            notificationStatusMessage = "Notifications enabled."
            feedback.playSuccess()
            when (target) {
                "daily" -> onSetDailyReminderEnabled(true)
                "goal" -> onSetGoalReminderEnabled(true)
            }
        } else {
            notificationPermissionDenied = true
            notificationStatusMessage =
                "Notification permission is needed to deliver reminders. Enable it in system settings if you change your mind."
            feedback.playWarning()
        }
    }

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            backupBusy = true
            backupStatusMessage = null
            try {
                when (val exportRes = onExportBackupJson()) {
                    is AppResult.Failure -> {
                        feedback.playWarning()
                        backupStatusIsError = true
                        backupStatusMessage = exportRes.error.userMessage
                    }
                    is AppResult.Success -> {
                        val writeResult = withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver.openOutputStream(uri)?.use { stream ->
                                    stream.write(exportRes.data.toByteArray(Charsets.UTF_8))
                                    stream.flush()
                                } ?: error("Could not open selected destination file.")
                            }
                        }
                        if (writeResult.isSuccess) {
                            feedback.playSuccess()
                            backupStatusIsError = false
                            backupStatusMessage = "Backup saved (${state.transactionCount} transactions, ${state.goals.size} goals)."
                        } else {
                            feedback.playWarning()
                            backupStatusIsError = true
                            backupStatusMessage = writeResult.exceptionOrNull()?.message
                                ?: "Unable to write backup file."
                        }
                    }
                }
            } finally {
                backupBusy = false
            }
        }
    }

    val importDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            backupBusy = true
            backupStatusMessage = null
            try {
                val readResult = withContext(Dispatchers.IO) {
                    readUtf8WithCap(context, uri, BackupSerializer.MAX_BACKUP_BYTES)
                }
                val rawJson = readResult.getOrElse { err ->
                    feedback.playWarning()
                    backupStatusIsError = true
                    backupStatusMessage = err.message ?: "Unable to read selected file."
                    return@launch
                }
                when (val previewRes = onInspectBackupJson(rawJson)) {
                    is AppResult.Failure -> {
                        feedback.playWarning()
                        backupStatusIsError = true
                        backupStatusMessage = previewRes.error.userMessage
                    }
                    is AppResult.Success -> {
                        pendingRestoreJson = rawJson
                        pendingRestorePreview = previewRes.data
                    }
                }
            } finally {
                backupBusy = false
            }
        }
    }

    fun requestReminderToggle(target: String, desiredEnabled: Boolean) {
        if (!desiredEnabled) {
            notificationStatusMessage = null
            if (target == "daily") onSetDailyReminderEnabled(false) else onSetGoalReminderEnabled(false)
            return
        }
        val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED

        if (needsRuntimePermission) {
            pendingPermissionTarget = target
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationPermissionDenied = false
            notificationStatusMessage = null
            if (target == "daily") onSetDailyReminderEnabled(true) else onSetGoalReminderEnabled(true)
        }
    }

    val activeThemeConfig = state.effectiveThemeConfig()
    val activeTheme = ThemeCatalog.findOrDefault(
        activeThemeConfig.themeId,
        activeThemeConfig.customThemes,
    )
    val userLevel = state.levelInfo?.level?.toInt() ?: 1
    val isFullUnlock = state.entitlement.isFullUnlock
    val totalThemeCount = ThemeCatalog.themes.size + activeThemeConfig.customThemes.size
    val unlockedThemeCount = remember(userLevel, isFullUnlock, activeThemeConfig.customThemes) {
        ThemeCatalog.allThemes(activeThemeConfig.customThemes).count {
            ThemeCatalog.isThemeUnlocked(it, userLevel, isFullUnlock)
        }
    }
    val selectedCurrencyInfo = state.supportedCurrencies.firstOrNull { it.code == selectedCurrency }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(
            horizontal = LucyDimens.ScreenHorizontal,
            vertical = LucyDimens.ScreenVertical,
        ),
        verticalArrangement = Arrangement.spacedBy(LucyDimens.SectionGap),
    ) {
        if (!showHeader) {
            item {
                Text(
                    text = "Profile, appearance, customization & data",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (showHeader) {
            item {
                Lucy2Header(
                    title = "Settings",
                    subtitle = "Make Lucy feel like yours",
                    onBack = onBack,
                    actions = {
                        Lucy2IconButton(
                            icon = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = if (isDark) "Switch to light mode" else "Switch to dark mode",
                            onClick = {
                                onSetAppearanceMode(
                                    if (isDark) AppearanceMode.LIGHT else AppearanceMode.DARK,
                                )
                            },
                        )
                    },
                )
            }
        }

        item {
            val signedInUser = (state.authState as? CloudAuthState.SignedIn)?.user
            val accountEmail = signedInUser?.email ?: state.preferences.lastCloudAccountEmail
            val identity = accountEmail
                ?: signedInUser?.phoneNumber
                ?: signedInUser?.displayName
                ?: "Guest · Local-first"
            val syncLabel = when {
                signedInUser != null && state.preferences.cloudSyncEnabled -> "Synced"
                signedInUser != null -> "Sync paused"
                else -> "Local only"
            }
            Lucy2Card(
                modifier = Modifier
                    .clickable(onClick = onOpenCloudAccount)
                    .testTag("settings_profile_card"),
                contentPadding = PaddingValues(0.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = tonal.containerLow,
                        modifier = Modifier.size(58.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            LucyCustomizedMascot(
                                expression = LucyExpression.HAPPY,
                                themeId = activeTheme.id,
                                size = 54.dp,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = state.profile?.displayName ?: "Your profile",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = identity,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        LucyStatusTag(
                            text = "$syncLabel · Level $userLevel",
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open profile and cloud account",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        item {
            val navConfig = state.activeNavigationConfig
            val visibleTabs = navConfig.visibleTabs()
            val hiddenTabs = navConfig.hiddenTabs()
            val dashboardConfig = state.activeDashboardConfig
            LucyAdaptiveTwoPane(
                breakpoint = 720.dp,
                first = {
                    SettingsGroup(
                        title = "Profile details",
                        subtitle = "Your name and default ledger currency",
                        contentPadding = PaddingValues(LucyDimens.CardPadding),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SettingsNavRow(
                                icon = Icons.Filled.CurrencyExchange,
                                title = "Primary currency",
                                subtitle = "Applies to new entries",
                                value = selectedCurrencyInfo?.let {
                                    "${it.code} (${it.displaySymbol})"
                                } ?: selectedCurrency,
                                onClick = { showCurrencyPicker = true },
                                modifier = Modifier.testTag("settings_currency_picker_button"),
                            )
                            LucyHairlineDivider()
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = {
                                    displayName = it
                                    statusMessage = null
                                },
                                label = { Text("Display name") },
                                singleLine = true,
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                colors = lucyTonalFieldColors(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = selectedCurrencyInfo?.let {
                                    "Default ledger currency: ${it.code} · ${it.name} (${it.displaySymbol})"
                                } ?: "Default ledger currency: $selectedCurrency",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (statusMessage != null) {
                                LucyFeedbackBanner(
                                    message = statusMessage!!,
                                    isError = isError,
                                )
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        when (val res = onUpdateProfile(displayName, selectedCurrency)) {
                                            is AppResult.Success -> {
                                                feedback.playSuccess()
                                                isError = false
                                                statusMessage = "Profile saved."
                                            }
                                            is AppResult.Failure -> {
                                                feedback.playWarning()
                                                isError = true
                                                statusMessage = res.error.userMessage
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Save Profile")
                            }
                        }
                    }


                    SettingsGroup(
                        title = "Preferences",
                        subtitle = "Currency, appearance & navigation",
                    ) {
                        SettingsNavRow(
                            icon = Icons.Outlined.Palette,
                            title = "Appearance & themes",
                            subtitle = "Theme, colour intensity & surfaces",
                            value = activeTheme.name,
                            onClick = onOpenThemes,
                        )
                        LucyHairlineDivider(insetStart = 66.dp)
                        SettingsNavRow(
                            icon = Icons.Outlined.Navigation,
                            title = "Navigation tabs",
                            subtitle = "Customize Navigation",
                            value = "${visibleTabs.size} active",
                            onClick = onOpenNavigationSettings,
                            modifier = Modifier.testTag("open_navigation_settings_button"),
                        )
                        LucyHairlineDivider(insetStart = 66.dp)
                        SettingsNavRow(
                            icon = Icons.Outlined.Dashboard,
                            title = "Dashboard",
                            subtitle = "Customize Dashboard",
                            value = "${dashboardConfig.widgets.size} widgets",
                            onClick = onOpenDashboardCustomization,
                            modifier = Modifier.testTag("open_dashboard_customization_button"),
                        )
                        LucyHairlineDivider(insetStart = 66.dp)
                        SettingsNavRow(
                            icon = Icons.Outlined.Category,
                            title = "Manage Categories (${state.categories.size})",
                            subtitle = "Add, edit, or organize income and expense categories",
                            onClick = onOpenCategoryManager,
                        )
                        LucyHairlineDivider(insetStart = 66.dp)
                        SettingsNavRow(
                            icon = Icons.Filled.CurrencyExchange,
                            title = "Currency Converter & Exchange Rates",
                            subtitle = "Compare live & offline rates across supported currencies",
                            onClick = onOpenCurrencyViewer,
                            modifier = Modifier.testTag("open_currency_viewer_button"),
                        )
                        if (hiddenTabs.isNotEmpty()) {
                            LucyHairlineDivider(insetStart = 16.dp)
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Hidden Destinations",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    hiddenTabs.forEach { hiddenTab ->
                                        val meta = NavigationTabCatalog.metaFor(hiddenTab)
                                        AssistChip(
                                            onClick = {
                                                feedback.playTap()
                                                onOpenDestination(hiddenTab)
                                            },
                                            shape = CircleShape,
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = meta.icon,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                            label = { Text("Open ${meta.fallbackLabel}") },
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                                .testTag("settings_hidden_dest_${hiddenTab.storageKey}"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SettingsThemePreviewCard(
                        state = state,
                        activeTheme = activeTheme,
                        effectiveTheme = LocalThemeSpec.current,
                        customHex = activeThemeConfig.customPrimaryHex,
                        unlockedThemeCount = unlockedThemeCount,
                        totalThemeCount = totalThemeCount,
                        activeThemeConfig = activeThemeConfig,
                        onOpenThemes = onOpenThemes,
                        onOpenMascot = onOpenMascotStudio,
                        onCustomize = if (onUpdateThemeConfig != null || onSaveCustomTheme != null) {
                            { showThemeCustomizer = true }
                        } else {
                            null
                        },
                    )

                    AppearanceModeSelectorCard(
                        selectedMode = activeThemeConfig.appearanceMode,
                        onSelectMode = { mode ->
                            feedback.playTap()
                            onSetAppearanceMode(mode)
                        },
                    )

                    CustomAccentPickerCard(
                        customColorHex = activeThemeConfig.customPrimaryHex,
                        onSelectCustomColorHex = { hex ->
                            onSetCustomThemeColor(hex)
                        },
                    )

                    if (onUpdateThemeConfig != null) {
                        SettingsGroup(
                            title = "Theme intensity",
                            subtitle = "Tune the strength of Lucy's colour",
                            contentPadding = PaddingValues(LucyDimens.CardPadding),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeIntensityControl(
                                    intensity = activeThemeConfig.colorIntensity,
                                    onIntensityChange = { nextIntensity ->
                                        onUpdateThemeConfig(activeThemeConfig.copy(colorIntensity = nextIntensity))
                                    },
                                )
                                if (onResetDefaultTheme != null && !activeThemeConfig.isDefault()) {
                                    OutlinedButton(
                                        onClick = {
                                            feedback.playTap()
                                            onResetDefaultTheme()
                                        },
                                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                            .testTag("settings_restore_default_theme_button"),
                                    ) {
                                        Text("Restore Default Theme")
                                    }
                                }
                            }
                        }
                    }
                },
                second = {
                    SettingsGroup(
                        title = "Experience & alerts",
                        subtitle = "Gentle nudges, sound & motion",
                    ) {
                        SettingsToggleRow(
                            title = "Daily Check-In Reminder",
                            subtitle = "Nudge when today's streak check-in reward is still unclaimed",
                            checked = state.preferences.dailyReminderEnabled,
                            onCheckedChange = { enabled -> requestReminderToggle("daily", enabled) },
                            leadingIcon = Icons.Outlined.Notifications,
                        )
                        LucyHairlineDivider(insetStart = 66.dp)
                        SettingsToggleRow(
                            title = "Goal Deadline Nudges",
                            subtitle = "Remind when an active savings goal is due within 3 days or overdue",
                            checked = state.preferences.goalReminderEnabled,
                            onCheckedChange = { enabled -> requestReminderToggle("goal", enabled) },
                            leadingIcon = Icons.Outlined.Notifications,
                        )
                        if (state.preferences.dailyReminderEnabled || state.preferences.goalReminderEnabled) {
                            LucyHairlineDivider(insetStart = 16.dp)
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Preferred Reminder Time",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    REMINDER_TIME_OPTIONS.forEach { option ->
                                        FilterChip(
                                            selected = state.preferences.dailyReminderHour == option.hour,
                                            onClick = { onSetDailyReminderHour(option.hour) },
                                            shape = CircleShape,
                                            colors = lucyPillChipColors(),
                                            border = null,
                                            label = {
                                                Text(
                                                    text = option.label,
                                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                                )
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                        )
                                    }
                                }
                            }
                        }
                        if (notificationStatusMessage != null) {
                            LucyHairlineDivider(insetStart = 16.dp)
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LucyFeedbackBanner(
                                    message = notificationStatusMessage!!,
                                    isError = notificationPermissionDenied,
                                )
                                if (notificationPermissionDenied) {
                                    OutlinedButton(
                                        onClick = { openAppNotificationSettings(context) },
                                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                    ) {
                                        Text("Open Notification Settings")
                                    }
                                }
                            }
                        }
                    }

                    SettingsGroup(
                        title = "Feedback & motion",
                        subtitle = "Make interactions feel right",
                    ) {
                        SettingsToggleRow(
                            title = "Sound Effects",
                            subtitle = "Play subtle audio cues for saves and rewards",
                            checked = state.preferences.soundEnabled,
                            onCheckedChange = onSetSoundEnabled,
                            leadingIcon = Icons.Outlined.GraphicEq,
                        )
                        LucyHairlineDivider(insetStart = 66.dp)
                        SettingsToggleRow(
                            title = "Haptic Feedback",
                            subtitle = "Gentle tactile pulse on actions and check-ins",
                            checked = state.preferences.hapticsEnabled,
                            onCheckedChange = onSetHapticsEnabled,
                            leadingIcon = Icons.Outlined.Vibration,
                        )
                        LucyHairlineDivider(insetStart = 66.dp)
                        SettingsToggleRow(
                            title = "Ambient Particles",
                            subtitle = if (reducedMotionActive) {
                                "Motion is reduced — particles remain still when enabled"
                            } else {
                                "Show subtle theme particles behind screens"
                            },
                            checked = activeThemeConfig.particlesEnabled,
                            onCheckedChange = onSetParticlesEnabled,
                            leadingIcon = Icons.Outlined.AutoAwesome,
                        )
                        LucyHairlineDivider(insetStart = 16.dp)
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Reduce motion",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            MotionPreference.entries.forEach { pref ->
                                val label = when (pref) {
                                    MotionPreference.SYSTEM -> "System"
                                    MotionPreference.FULL -> "Full"
                                    MotionPreference.REDUCED -> "Reduced"
                                }
                                val description = when (pref) {
                                    MotionPreference.SYSTEM -> "Follow Android animator scale setting"
                                    MotionPreference.FULL -> "Enable mascot idle bob and ambient motion"
                                    MotionPreference.REDUCED -> "Disable idle bob and freeze particle drift"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .clip(RoundedCornerShape(LucyDimens.InputRadius))
                                        .clickable { onSetMotionPreference(pref) }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = state.preferences.motionPreference == pref,
                                        onClick = { onSetMotionPreference(pref) },
                                    )
                                    Column(modifier = Modifier.padding(start = 8.dp)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = description,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SettingsGroup(
                        title = "Help & tour",
                        subtitle = "Learn Lucy at your pace",
                        contentPadding = PaddingValues(LucyDimens.CardPadding),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Interactive Beginner Tour",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Walk through the Dashboard, navigation tabs, quick + entry, currencies, savings goals, themes, and game world on live app screens.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (state.preferences.tutorialPaused) {
                                Button(
                                    onClick = {
                                        feedback.playTap()
                                        onResumeTutorial()
                                    },
                                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("resume_tutorial_button"),
                                ) {
                                    Text("Resume Tutorial (Step ${state.preferences.tutorialStep + 1} of 8)")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    onReplayTutorial()
                                },
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .testTag("replay_tutorial_button"),
                            ) {
                                Text("Replay Tutorial")
                            }
                        }
                    }

                    SettingsGroup(
                        title = "Privacy & data",
                        subtitle = "Optional cloud backup, local control",
                    ) {
                        val signedInUser = (state.authState as? CloudAuthState.SignedIn)?.user
                        val accountEmail = signedInUser?.email ?: state.preferences.lastCloudAccountEmail
                        val hasCloudSession = signedInUser != null
                        val statusHeadline = when {
                            hasCloudSession && state.preferences.cloudSyncEnabled -> "Signed in · Cloud sync active"
                            hasCloudSession -> "Signed in · Sync paused"
                            else -> "Guest mode (Local only)"
                        }
                        SettingsNavRow(
                            icon = Icons.Outlined.Cloud,
                            title = "Backup & sync",
                            subtitle = statusHeadline,
                            value = accountEmail?.takeIf { it.isNotBlank() },
                            onClick = {
                                feedback.playTap()
                                onOpenCloudAccount()
                            },
                        )
                        LucyHairlineDivider(insetStart = 66.dp)
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val lastSyncSummary = state.preferences.lastCloudSyncAtMs?.let {
                                "Last synced ${DateLabelFormatter.formatTimestamp(it, state.timezoneId)}"
                            } ?: if (hasCloudSession) {
                                "Your local ledger stays primary while optional cloud backups and multi-device sync are available."
                            } else {
                                "You're using Lucy as a guest. All financial records stay on this device; sign in optionally for backups or sync."
                            }
                            Text(
                                text = lastSyncSummary,
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (hasCloudSession && !state.preferences.lastCloudSyncStatus.isNullOrBlank()) {
                                Text(
                                    text = "Sync status: ${state.preferences.lastCloudSyncStatus}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (accountStatusMessage != null) {
                                LucyFeedbackBanner(
                                    message = accountStatusMessage!!,
                                    isError = accountStatusIsError,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    onOpenCloudAccount()
                                },
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Manage Cloud & Sync")
                            }
                            if (accountEmail?.contains("@") == true) {
                                Text(
                                    text = "Valid email format",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (hasCloudSession) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            accountActionBusy = true
                                            accountStatusMessage = null
                                            when (val res = onSignOutAccount()) {
                                                is AppResult.Success -> {
                                                    feedback.playSuccess()
                                                    accountStatusIsError = false
                                                    accountStatusMessage = "Signed out. Switched back to guest mode with local data preserved."
                                                }
                                                is AppResult.Failure -> {
                                                    feedback.playWarning()
                                                    accountStatusIsError = true
                                                    accountStatusMessage = res.error.userMessage
                                                }
                                            }
                                            accountActionBusy = false
                                        }
                                    },
                                    enabled = !accountActionBusy,
                                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("settings_sign_out_button"),
                                ) {
                                    Text(if (accountActionBusy) "Signing Out…" else "Sign Out")
                                }
                            }
                        }
                        LucyHairlineDivider(insetStart = 16.dp)
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Data management",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Export or restore your full local ledger (transactions, goals, goal entries, categories, rewards, streaks, and preferences) as a JSON file.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = {
                                    exportDocumentLauncher.launch("lucy-backup-${state.todayIsoDate}.json")
                                },
                                enabled = !backupBusy,
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text(if (backupBusy) "Working…" else "Export Backup (JSON)")
                            }
                            OutlinedButton(
                                onClick = {
                                    importDocumentLauncher.launch(
                                        arrayOf("application/json", "text/plain", "application/octet-stream"),
                                    )
                                },
                                enabled = !backupBusy,
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Restore from Backup (JSON)")
                            }
                            if (backupStatusMessage != null) {
                                LucyFeedbackBanner(
                                    message = backupStatusMessage!!,
                                    isError = backupStatusIsError,
                                )
                            }
                        }
                    }

                    Lucy2Card(tonal = true) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Private by design",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Transactions, goals and balances are stored on this device. Cloud backup is optional and encrypted.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    SettingsGroup(
                        title = "About Lucy",
                        subtitle = "Version ${BuildConfig.VERSION_NAME} · Local-first Rust engine",
                        contentPadding = PaddingValues(LucyDimens.CardPadding),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Your money stays yours",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Transactions, goals and balances are stored on this device. Cloud backup is optional and encrypted.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} · Core ${state.coreVersion}",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
            )
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Made with care for everyday money habits.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val preview = pendingRestorePreview
    val rawJsonToRestore = pendingRestoreJson
    if (preview != null && rawJsonToRestore != null) {
        RestoreBackupConfirmationDialog(
            preview = preview,
            isBusy = backupBusy,
            onConfirm = {
                scope.launch {
                    backupBusy = true
                    try {
                        when (val res = onImportBackupJson(rawJsonToRestore)) {
                            is AppResult.Success -> {
                                feedback.playSuccess()
                                backupStatusIsError = false
                                backupStatusMessage =
                                    "Restored ${res.data.transactionCount} transactions, ${res.data.goalCount} goals, and ${res.data.rewardEventCount} reward events."
                                pendingRestoreJson = null
                                pendingRestorePreview = null
                            }
                            is AppResult.Failure -> {
                                feedback.playWarning()
                                backupStatusIsError = true
                                backupStatusMessage = res.error.userMessage
                                pendingRestoreJson = null
                                pendingRestorePreview = null
                            }
                        }
                    } finally {
                        backupBusy = false
                    }
                }
            },
            onDismiss = {
                if (!backupBusy) {
                    pendingRestoreJson = null
                    pendingRestorePreview = null
                }
            },
        )
    }

    if (showCurrencyPicker) {
        CurrencyPickerSheet(
            title = "Default Ledger Currency",
            subtitle = "Applies to new transactions and goals; existing records remain unchanged.",
            currencies = state.supportedCurrencies,
            selectedCode = selectedCurrency,
            onSelect = { info ->
                selectedCurrency = info.code
                statusMessage = null
                showCurrencyPicker = false
            },
            onDismiss = { showCurrencyPicker = false },
        )
    }

    if (showThemeCustomizer) {
        ThemeCustomizerDialog(
            baseConfig = activeThemeConfig,
            systemIsDark = systemDark,
            canSaveCustomTheme = onSaveCustomTheme != null,
            onApplyConfig = { nextConfig ->
                onUpdateThemeConfig?.invoke(nextConfig)
                showThemeCustomizer = false
            },
            onSaveCustomTheme = { customTheme, applyImmediately ->
                onSaveCustomTheme?.invoke(customTheme)
                if (applyImmediately) {
                    showThemeCustomizer = false
                }
            },
            onRestoreDefault = {
                if (onResetDefaultTheme != null) {
                    onResetDefaultTheme()
                } else {
                    onUpdateThemeConfig?.invoke(ThemePreferencesConfig.DEFAULT)
                }
                showThemeCustomizer = false
            },
            onDismiss = { showThemeCustomizer = false },
        )
    }
}

@Composable
fun RestoreBackupConfirmationDialog(
    preview: BackupPreview,
    isBusy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tonal = LocalLucyTonalColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tonal.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Restore local backup?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Restoring this backup will replace all current local records and preferences on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (preview.profileName != null) {
                    Text(
                        text = "Profile: ${preview.profileName} (${preview.profileCurrency ?: "USD"})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = "Transactions: ${preview.transactionCount} · Categories: ${preview.categoryCount}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                )
                Text(
                    text = "Goals: ${preview.goalCount} · Ledger entries: ${preview.goalEntryCount}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                )
                Text(
                    text = "Reward events: ${preview.rewardEventCount} · Badges: ${preview.achievementCount} · Claims: ${preview.dailyClaimCount}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                )
                if (preview.earliestTransactionDate != null && preview.latestTransactionDate != null) {
                    Text(
                        text = "Date range: ${preview.earliestTransactionDate} to ${preview.latestTransactionDate}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isBusy,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text(if (isBusy) "Restoring…" else "Replace & Restore")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Cancel")
            }
        },
    )
}

private fun readUtf8WithCap(context: Context, uri: Uri, maxBytes: Int): Result<String> = runCatching {
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) {
                error("Selected file exceeds maximum supported backup size (10 MB).")
            }
            out.write(buf, 0, n)
        }
        out.toByteArray().toString(Charsets.UTF_8)
    } ?: error("Could not open selected backup file.")
}

private fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: Throwable) {
        // Ignore if device lacks settings handler in isolated test environment.
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    subtitle: String? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Lucy2SectionHeader(title = title, subtitle = subtitle)
        Lucy2Card(contentPadding = contentPadding) {
            content()
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tonal = LocalLucyTonalColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.66f),
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsThemePreviewCard(
    state: MainUiState.Ready,
    activeTheme: ThemeSpec,
    effectiveTheme: ThemeSpec,
    customHex: String?,
    unlockedThemeCount: Int,
    totalThemeCount: Int,
    activeThemeConfig: ThemePreferencesConfig,
    onOpenThemes: () -> Unit,
    onOpenMascot: () -> Unit,
    onCustomize: (() -> Unit)?,
) {
    val tonal = LocalLucyTonalColors.current
    val isDark = LocalDarkTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Lucy2SectionHeader(
            title = "Theme studio",
            subtitle = "Colours, mascot & surfaces",
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(LucyDimens.HeroRadius),
            color = tonal.cardElevated,
            shadowElevation = if (isDark) 0.dp else 3.dp,
            tonalElevation = if (isDark) 2.dp else 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ThemePreviewMiniCanvas(
                    theme = effectiveTheme,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                )
                Column(
                    modifier = Modifier.padding(LucyDimens.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = tonal.containerLow,
                        ) {
                            Box(modifier = Modifier.padding(6.dp)) {
                                LucyCustomizedMascot(
                                    expression = LucyExpression.HAPPY,
                                    themeId = effectiveTheme.id,
                                    size = 48.dp,
                                    configOverride = state.activeMascotConfig,
                                    allowPreferredMoodOverride = true,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "Active: ${activeTheme.name}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${activeTheme.category.label} · ${if (effectiveTheme.isDark) "Dark" else "Light"} · ${activeTheme.animation.style.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (customHex != null) {
                                Text(
                                    text = "Custom accent: $customHex (${activeThemeConfig.appearanceMode.label})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = "$unlockedThemeCount / $totalThemeCount unlocked · ${activeThemeConfig.favoriteThemeIds.size} favorites",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Button(
                        onClick = onOpenThemes,
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("open_theme_studio_button"),
                    ) {
                        Text("Open Theme Studio ($totalThemeCount themes)")
                    }
                    OutlinedButton(
                        onClick = onOpenMascot,
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("open_mascot_studio_button"),
                    ) {
                        Text("Customize Mascot (Lucy Studio)")
                    }
                    if (onCustomize != null) {
                        OutlinedButton(
                            onClick = onCustomize,
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("settings_open_customizer_button"),
                        ) {
                            Text("Customize Colours & Surface")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    leadingIcon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.66f),
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
