package com.lucy.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.lucy.app.MainUiState
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.DashboardLayoutMode
import com.lucy.app.data.prefs.DashboardPreferencesConfig
import com.lucy.app.data.prefs.DashboardSpacing
import com.lucy.app.data.prefs.DashboardWidgetId
import com.lucy.app.data.prefs.DashboardWidgetPlacement
import com.lucy.app.data.prefs.DashboardWidgetSize
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.LucyTonalContainer
import com.lucy.app.ui.components.lucyAnimateSize
import com.lucy.app.ui.components.lucyPillChipColors
import com.lucy.app.ui.feedback.LocalLucyFeedback
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalReducedMotion
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    state: MainUiState.Ready,
    onOpenGoalDetail: (String) -> Unit,
    onOpenGoalsTab: () -> Unit,
    onOpenTransactionsTab: () -> Unit,
    onOpenAnalyticsTab: () -> Unit,
    onOpenRewardsTab: () -> Unit = {},
    onOpenDailyClaim: () -> Unit = {},
    onOpenAddTransaction: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onOpenThemes: () -> Unit = {},
    isEditMode: Boolean = false,
    onEditModeChange: (Boolean) -> Unit = {},
    onSaveDashboardConfig: suspend (DashboardPreferencesConfig) -> Unit = {},
    onResetDashboardConfig: suspend () -> Unit = {},
) {
    val callbacks = remember(
        onOpenGoalDetail,
        onOpenGoalsTab,
        onOpenTransactionsTab,
        onOpenAnalyticsTab,
        onOpenRewardsTab,
        onOpenDailyClaim,
        onOpenAddTransaction,
        onEditTransaction,
        onOpenThemes,
    ) {
        DashboardWidgetCallbacks(
            onOpenGoalDetail = onOpenGoalDetail,
            onOpenGoalsTab = onOpenGoalsTab,
            onOpenTransactionsTab = onOpenTransactionsTab,
            onOpenAnalyticsTab = onOpenAnalyticsTab,
            onOpenRewardsTab = onOpenRewardsTab,
            onOpenDailyClaim = onOpenDailyClaim,
            onOpenAddTransaction = onOpenAddTransaction,
            onEditTransaction = onEditTransaction,
            onOpenThemes = onOpenThemes,
        )
    }

    val ownerKey = state.activeDashboardOwnerUid
    var feedbackMessage by rememberSaveable(ownerKey) { mutableStateOf<String?>(null) }

    LaunchedEffect(isEditMode) {
        if (isEditMode) {
            feedbackMessage = null
        }
    }

    if (isEditMode) {
        HomeDashboardEditMode(
            state = state,
            callbacks = callbacks,
            onSave = { updated ->
                onSaveDashboardConfig(updated)
                feedbackMessage = "Dashboard layout saved."
                onEditModeChange(false)
            },
            onCancel = {
                onEditModeChange(false)
            },
            onResetPersisted = {
                onResetDashboardConfig()
                feedbackMessage = "Dashboard reset to default."
                onEditModeChange(false)
            },
        )
    } else {
        HomeDashboardViewMode(
            state = state,
            callbacks = callbacks,
            feedbackMessage = feedbackMessage,
            onDismissFeedback = { feedbackMessage = null },
            onEnterEditMode = { onEditModeChange(true) },
            onResetDefault = onResetDashboardConfig,
            onFeedback = { feedbackMessage = it },
        )
    }
}

@Composable
private fun HomeDashboardViewMode(
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
    feedbackMessage: String?,
    onDismissFeedback: () -> Unit,
    onEnterEditMode: () -> Unit,
    onResetDefault: suspend () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val feedback = LocalLucyFeedback.current
    val config = state.activeDashboardConfig
    val spacing = config.spacing

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_view"),
    ) {
        val isWideViewport = maxWidth >= 600.dp
        val rows = remember(config.widgets, config.layoutMode, isWideViewport) {
            buildDashboardRows(
                widgets = config.widgets,
                layoutMode = config.layoutMode,
                isWideViewport = isWideViewport,
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_dashboard_list"),
            contentPadding = PaddingValues(spacing.screenPaddingDp.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.itemGapDp.dp),
        ) {
            item(key = "home_dashboard_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Dashboard",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${config.widgets.size} active widgets · ${state.activeCurrency}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            feedback.playTap()
                            onEnterEditMode()
                        },
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("home_edit_dashboard_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Edit Dashboard",
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }

            if (feedbackMessage != null) {
                item(key = "home_dashboard_feedback") {
                    DashboardFeedbackBanner(
                        message = feedbackMessage,
                        onDismiss = onDismissFeedback,
                    )
                }
            }

            if (config.widgets.isEmpty()) {
                item(key = "home_dashboard_empty") {
                    DashboardEmptyStateCard(
                        onAddWidgets = {
                            feedback.playTap()
                            onEnterEditMode()
                        },
                        onRestoreDefault = {
                            scope.launch {
                                onResetDefault()
                                feedback.playSuccess()
                                onFeedback("Dashboard restored to default.")
                            }
                        },
                    )
                }
            } else {
                itemsIndexed(
                    items = rows,
                    key = { _, row -> row.joinToString("_") { it.id.storageKey } },
                ) { _, row ->
                    if (row.size == 1) {
                        DashboardWidgetContent(
                            placement = row.first(),
                            state = state,
                            callbacks = callbacks,
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.itemGapDp.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            row.forEach { placement ->
                                Box(modifier = Modifier.weight(1f)) {
                                    DashboardWidgetContent(
                                        placement = placement,
                                        state = state,
                                        callbacks = callbacks,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeDashboardEditMode(
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
    onSave: suspend (DashboardPreferencesConfig) -> Unit,
    onCancel: () -> Unit,
    onResetPersisted: suspend () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val feedback = LocalLucyFeedback.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val persistedConfig = state.activeDashboardConfig
    val ownerKey = state.activeDashboardOwnerUid

    var draftConfig by remember(ownerKey) { mutableStateOf(persistedConfig) }
    var lastSyncedPersisted by remember(ownerKey) { mutableStateOf(persistedConfig) }
    LaunchedEffect(persistedConfig, ownerKey) {
        if (persistedConfig != lastSyncedPersisted) {
            draftConfig = persistedConfig
            lastSyncedPersisted = persistedConfig
        }
    }
    var showAddPanel by rememberSaveable(ownerKey) { mutableStateOf(false) }
    var previewMode by rememberSaveable(ownerKey) { mutableStateOf(false) }
    var isSaving by rememberSaveable { mutableStateOf(false) }
    var editHint by remember(ownerKey) { mutableStateOf<String?>(null) }
    var selectedWidget by remember(ownerKey) { mutableStateOf<DashboardWidgetId?>(null) }
    val expandedPreviewWidgets = remember(ownerKey) { mutableStateMapOf<DashboardWidgetId, Boolean>() }

    val previewCallbacks = remember(ownerKey, feedback) {
        val onPreviewTap: () -> Unit = {
            feedback.playTap()
            editHint = "Preview only — tap Save to apply your layout before opening widgets."
        }
        DashboardWidgetCallbacks(
            onOpenGoalDetail = { onPreviewTap() },
            onOpenGoalsTab = onPreviewTap,
            onOpenTransactionsTab = onPreviewTap,
            onOpenAnalyticsTab = onPreviewTap,
            onOpenRewardsTab = onPreviewTap,
            onOpenDailyClaim = onPreviewTap,
            onOpenAddTransaction = onPreviewTap,
            onEditTransaction = { onPreviewTap() },
            onOpenThemes = onPreviewTap,
        )
    }

    var draggedWidget by remember { mutableStateOf<DashboardWidgetId?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val itemHeightsPx = remember { mutableStateMapOf<DashboardWidgetId, Float>() }
    val defaultItemHeightPx = with(density) { 128.dp.toPx() }
    val itemSpacingPx = with(density) { 8.dp.toPx() }
    val latestDraftConfig by rememberUpdatedState(draftConfig)

    val hasUnsavedChanges = remember(draftConfig, persistedConfig) { draftConfig != persistedConfig }
    val availableToAdd = remember(draftConfig) { draftConfig.availableToAdd() }

    BackHandler(enabled = !isSaving) {
        feedback.playTap()
        onCancel()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_edit_mode"),
    ) {
        val isWideViewport = maxWidth >= 600.dp
        val tonal = LocalLucyTonalColors.current
        val isDark = LocalDarkTheme.current
        val pillColors = lucyPillChipColors()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = LucyDimens.ScreenHorizontal, vertical = LucyDimens.ScreenVertical),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LucyHeroSurface(
                accentColor = MaterialTheme.colorScheme.secondary,
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .lucyAnimateSize()
                    .testTag("dashboard_edit_mode_banner"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Editing Dashboard",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = "${draftConfig.widgets.size} of ${DashboardWidgetId.entries.size} widgets · ${if (hasUnsavedChanges) "Unsaved changes" else "Matches saved layout"}",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            scope.launch {
                                isSaving = true
                                try {
                                    onSave(draftConfig)
                                    feedback.playSuccess()
                                } finally {
                                    isSaving = false
                                }
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("dashboard_edit_save_button"),
                    ) {
                        Text(if (isSaving) "Saving…" else "Save")
                    }

                    OutlinedButton(
                        onClick = {
                            feedback.playTap()
                            onCancel()
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("dashboard_edit_cancel_button"),
                    ) {
                        Text("Cancel")
                    }

                    OutlinedButton(
                        onClick = {
                            if (isSaving) return@OutlinedButton
                            feedback.playTap()
                            draftConfig = DashboardPreferencesConfig.DEFAULT
                            editHint = "Default arrangement loaded. Tap Save to apply, or Cancel to keep your previous layout."
                        },
                        enabled = !isSaving && !draftConfig.isDefault(),
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("dashboard_edit_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text("Reset Default", modifier = Modifier.padding(start = 4.dp))
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.16f),
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !previewMode,
                        onClick = {
                            feedback.playTap()
                            previewMode = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text("Customize") },
                        shape = CircleShape,
                        colors = pillColors,
                        border = null,
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("dashboard_editor_controls_tab"),
                    )
                    FilterChip(
                        selected = previewMode,
                        onClick = {
                            feedback.playTap()
                            previewMode = !previewMode
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(if (previewMode) "Previewing" else "Preview Layout") },
                        shape = CircleShape,
                        colors = pillColors,
                        border = null,
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("dashboard_preview_mode_toggle"),
                    )
                    FilledTonalButton(
                        onClick = {
                            feedback.playTap()
                            showAddPanel = !showAddPanel
                            if (previewMode && showAddPanel) {
                                previewMode = false
                            }
                        },
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("dashboard_open_add_widget"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (availableToAdd.isEmpty()) "Add Widget (All added)" else "Add Widget (${availableToAdd.size})",
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }

                if (editHint != null) {
                    Text(
                        text = editHint!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.testTag("dashboard_edit_hint"),
                    )
                }
            }

            val reducedMotion = LocalReducedMotion.current
            AnimatedVisibility(
                visible = showAddPanel,
                enter = if (reducedMotion) EnterTransition.None else fadeIn() + expandVertically(),
                exit = if (reducedMotion) ExitTransition.None else fadeOut() + shrinkVertically(),
            ) {
                LucyGroupedSection(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_add_widget_panel"),
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Available Widgets",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            TextButton(
                                onClick = {
                                    feedback.playTap()
                                    showAddPanel = false
                                },
                                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Close")
                            }
                        }

                        if (availableToAdd.isEmpty()) {
                            Text(
                                text = "All available widgets are already placed on your dashboard.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            availableToAdd.forEachIndexed { idx, widgetId ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = widgetId.icon(),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = widgetId.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = widgetId.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "Sizes: ${widgetId.supportedSizes.joinToString(", ") { it.label }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            feedback.playTap()
                                            draftConfig = draftConfig.addWidget(widgetId)
                                            editHint = "Added ${widgetId.title} to your draft."
                                        },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                            .testTag("dashboard_add_widget_${widgetId.storageKey}"),
                                    ) {
                                        Text("Add")
                                    }
                                }
                                if (idx < availableToAdd.lastIndex) {
                                    LucyHairlineDivider()
                                }
                            }
                        }
                    }
                }
            }

            if (previewMode) {
                DashboardLivePreviewSection(
                    state = state,
                    draftConfig = draftConfig,
                    callbacks = previewCallbacks,
                    isWideViewport = isWideViewport,
                    onExitPreview = {
                        feedback.playTap()
                        previewMode = false
                    },
                    onOpenAddWidget = {
                        feedback.playTap()
                        previewMode = false
                        showAddPanel = true
                    },
                    onRestoreDefaultDraft = {
                        feedback.playTap()
                        draftConfig = DashboardPreferencesConfig.DEFAULT
                        editHint = "Default arrangement loaded. Tap Save to apply, or Cancel to keep your previous layout."
                    },
                )
            } else {
                LucyGroupedSection(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_layout_controls"),
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Spacing & Columns",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Spacing",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            DashboardSpacing.entries.forEach { option ->
                                FilterChip(
                                    selected = draftConfig.spacing == option,
                                    onClick = {
                                        feedback.playTap()
                                        draftConfig = draftConfig.withSpacing(option)
                                        editHint = null
                                    },
                                    label = { Text(option.label) },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("dashboard_spacing_${option.storageKey}"),
                                )
                            }
                        }

                        Text(
                            text = "Columns",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            DashboardLayoutMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = draftConfig.layoutMode == mode,
                                    onClick = {
                                        feedback.playTap()
                                        draftConfig = draftConfig.withLayoutMode(mode)
                                        editHint = null
                                    },
                                    label = { Text(mode.label) },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("dashboard_layout_${mode.storageKey}"),
                                )
                            }
                        }
                        if (draftConfig.layoutMode == DashboardLayoutMode.ADAPTIVE_TWO_COLUMN && !isWideViewport) {
                            Text(
                                text = "Two-column grid automatically pairs widgets on wide screens (600dp+). Portrait phones stay single-column.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (draftConfig.widgets.isEmpty()) {
                    LucyGroupedSection(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_editor_empty_state"),
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "No widgets placed",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "You can save an empty dashboard, add widgets above, or restore the default arrangement.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        feedback.playTap()
                                        showAddPanel = true
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                ) {
                                    Text("Browse Widgets")
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (isSaving) return@OutlinedButton
                                        scope.launch {
                                            isSaving = true
                                            try {
                                                onResetPersisted()
                                                feedback.playSuccess()
                                            } finally {
                                                isSaving = false
                                            }
                                        }
                                    },
                                    enabled = !isSaving,
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                ) {
                                    Text("Restore Default Now")
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Placed Widgets (${draftConfig.widgets.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        LucyStatusTag(
                            text = "Drag or Move",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_editor_widget_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        draftConfig.widgets.forEachIndexed { index, placement ->
                            val widgetId = placement.id
                            key(widgetId) {
                                val isDragging = draggedWidget == widgetId
                                val isSelected = selectedWidget == widgetId || isDragging
                                val isCardPreviewExpanded = expandedPreviewWidgets[widgetId] == true
                                Surface(
                                    shape = RoundedCornerShape(LucyDimens.SectionRadius),
                                    color = when {
                                        isDragging -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                                        else -> tonal.cardElevated
                                    },
                                    border = if (isSelected) {
                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        null
                                    },
                                    shadowElevation = when {
                                        isDragging -> 6.dp
                                        !isDark -> 2.dp
                                        else -> 0.dp
                                    },
                                    tonalElevation = if (isDragging) 4.dp else 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .zIndex(if (isDragging) 1f else 0f)
                                        .graphicsLayer {
                                            if (isDragging) {
                                                translationY = dragOffsetY
                                                scaleX = 1.015f
                                                scaleY = 1.015f
                                            }
                                        }
                                        .onGloballyPositioned { coords ->
                                            itemHeightsPx[widgetId] = coords.size.height.toFloat()
                                        }
                                        .testTag("dashboard_editor_card_${widgetId.storageKey}"),
                                ) {
                                    val canMoveUp = draftConfig.canMoveUp(widgetId)
                                    val canMoveDown = draftConfig.canMoveDown(widgetId)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                            var lastDragRootY by remember { mutableFloatStateOf(Float.NaN) }
                                            val accessibilityActions = buildList {
                                                if (canMoveUp) {
                                                    add(
                                                        CustomAccessibilityAction("Move ${widgetId.title} up") {
                                                            feedback.playTap()
                                                            draftConfig = latestDraftConfig.moveWidgetBy(widgetId, -1)
                                                            selectedWidget = widgetId
                                                            val pos = draftConfig.widgets.indexOfFirst { it.id == widgetId } + 1
                                                            editHint = "Moved ${widgetId.title} to #$pos."
                                                            true
                                                        },
                                                    )
                                                }
                                                if (canMoveDown) {
                                                    add(
                                                        CustomAccessibilityAction("Move ${widgetId.title} down") {
                                                            feedback.playTap()
                                                            draftConfig = latestDraftConfig.moveWidgetBy(widgetId, 1)
                                                            selectedWidget = widgetId
                                                            val pos = draftConfig.widgets.indexOfFirst { it.id == widgetId } + 1
                                                            editHint = "Moved ${widgetId.title} to #$pos."
                                                            true
                                                        },
                                                    )
                                                }
                                            }
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                    .semantics(mergeDescendants = true) {
                                                        contentDescription = "Drag handle for ${widgetId.title}"
                                                        if (accessibilityActions.isNotEmpty()) {
                                                            customActions = accessibilityActions
                                                        }
                                                    }
                                                    .onGloballyPositioned { handleCoords = it }
                                                    .pointerInput(widgetId) {
                                                        detectVerticalDragGestures(
                                                            onDragStart = { startOffset ->
                                                                feedback.playTap()
                                                                draggedWidget = widgetId
                                                                selectedWidget = widgetId
                                                                dragOffsetY = 0f
                                                                editHint = null
                                                                lastDragRootY = handleCoords
                                                                    ?.takeIf { it.isAttached }
                                                                    ?.localToRoot(startOffset)
                                                                    ?.y
                                                                    ?: Float.NaN
                                                            },
                                                            onDragEnd = {
                                                                draggedWidget = null
                                                                dragOffsetY = 0f
                                                                lastDragRootY = Float.NaN
                                                            },
                                                            onDragCancel = {
                                                                draggedWidget = null
                                                                dragOffsetY = 0f
                                                                lastDragRootY = Float.NaN
                                                            },
                                                            onVerticalDrag = { change, dragAmount ->
                                                                change.consume()
                                                                val currentRootY = handleCoords
                                                                    ?.takeIf { it.isAttached }
                                                                    ?.localToRoot(change.position)
                                                                    ?.y
                                                                val deltaY = if (currentRootY != null && !lastDragRootY.isNaN()) {
                                                                    (currentRootY - lastDragRootY).also {
                                                                        lastDragRootY = currentRootY
                                                                    }
                                                                } else {
                                                                    if (currentRootY != null) {
                                                                        lastDragRootY = currentRootY
                                                                    }
                                                                    dragAmount
                                                                }
                                                                dragOffsetY += deltaY
                                                                var working = latestDraftConfig
                                                                var currentIdx = working.widgets.indexOfFirst { it.id == widgetId }
                                                                if (currentIdx < 0) return@detectVerticalDragGestures

                                                                while (dragOffsetY > 0f && currentIdx < working.widgets.lastIndex) {
                                                                    val nextId = working.widgets[currentIdx + 1].id
                                                                    val neighborHeight = itemHeightsPx[nextId] ?: defaultItemHeightPx
                                                                    val threshold = (neighborHeight + itemSpacingPx) * 0.55f
                                                                    if (dragOffsetY < threshold) break
                                                                    working = working.moveWidget(currentIdx, currentIdx + 1)
                                                                    draftConfig = working
                                                                    dragOffsetY -= (neighborHeight + itemSpacingPx)
                                                                    currentIdx += 1
                                                                    editHint = "Moved ${widgetId.title} to #${currentIdx + 1}."
                                                                }

                                                                while (dragOffsetY < 0f && currentIdx > 0) {
                                                                    val prevId = working.widgets[currentIdx - 1].id
                                                                    val neighborHeight = itemHeightsPx[prevId] ?: defaultItemHeightPx
                                                                    val threshold = (neighborHeight + itemSpacingPx) * 0.55f
                                                                    if (dragOffsetY > -threshold) break
                                                                    working = working.moveWidget(currentIdx, currentIdx - 1)
                                                                    draftConfig = working
                                                                    dragOffsetY += (neighborHeight + itemSpacingPx)
                                                                    currentIdx -= 1
                                                                    editHint = "Moved ${widgetId.title} to #${currentIdx + 1}."
                                                                }
                                                            },
                                                        )
                                                    }
                                                    .testTag("dashboard_drag_handle_${widgetId.storageKey}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DragHandle,
                                                    contentDescription = null,
                                                    tint = if (isSelected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                )
                                            }

                                            Icon(
                                                imageVector = widgetId.icon(),
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .padding(end = 8.dp)
                                                    .size(20.dp),
                                                tint = MaterialTheme.colorScheme.primary,
                                            )

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = widgetId.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "#${index + 1} · ${placement.size.label} · ${placement.style.label}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }

                                            IconButton(
                                                onClick = {
                                                    feedback.playTap()
                                                    val updated = draftConfig.moveWidgetBy(widgetId, -1)
                                                    draftConfig = updated
                                                    selectedWidget = widgetId
                                                    val pos = updated.widgets.indexOfFirst { it.id == widgetId } + 1
                                                    editHint = "Moved ${widgetId.title} up to #$pos."
                                                },
                                                enabled = canMoveUp,
                                                modifier = Modifier
                                                    .sizeIn(minWidth = LucyDimens.MinTouchTarget, minHeight = LucyDimens.MinTouchTarget)
                                                    .semantics {
                                                        contentDescription = "Move ${widgetId.title} up"
                                                    }
                                                    .testTag("dashboard_move_up_${widgetId.storageKey}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ArrowUpward,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }

                                            IconButton(
                                                onClick = {
                                                    feedback.playTap()
                                                    val updated = draftConfig.moveWidgetBy(widgetId, 1)
                                                    draftConfig = updated
                                                    selectedWidget = widgetId
                                                    val pos = updated.widgets.indexOfFirst { it.id == widgetId } + 1
                                                    editHint = "Moved ${widgetId.title} down to #$pos."
                                                },
                                                enabled = canMoveDown,
                                                modifier = Modifier
                                                    .sizeIn(minWidth = LucyDimens.MinTouchTarget, minHeight = LucyDimens.MinTouchTarget)
                                                    .semantics {
                                                        contentDescription = "Move ${widgetId.title} down"
                                                    }
                                                    .testTag("dashboard_move_down_${widgetId.storageKey}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ArrowDownward,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }

                                            IconButton(
                                                onClick = {
                                                    feedback.playTap()
                                                    if (draggedWidget == widgetId) {
                                                        draggedWidget = null
                                                        dragOffsetY = 0f
                                                    }
                                                    if (selectedWidget == widgetId) {
                                                        selectedWidget = null
                                                    }
                                                    draftConfig = draftConfig.removeWidget(widgetId)
                                                    editHint = "Removed ${widgetId.title}."
                                                },
                                                modifier = Modifier
                                                    .sizeIn(minWidth = LucyDimens.MinTouchTarget, minHeight = LucyDimens.MinTouchTarget)
                                                    .testTag("dashboard_remove_${widgetId.storageKey}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Remove ${widgetId.title}",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }

                                        if (widgetId.supportedSizes.size > 1 || widgetId.supportedStyles.size > 1) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                widgetId.supportedSizes.forEach { sizeOption ->
                                                    FilterChip(
                                                        selected = placement.size == sizeOption,
                                                        onClick = {
                                                            feedback.playTap()
                                                            draftConfig = draftConfig.resizeWidget(widgetId, sizeOption)
                                                            selectedWidget = widgetId
                                                            editHint = null
                                                        },
                                                        label = { Text(sizeOption.label) },
                                                        shape = CircleShape,
                                                        colors = pillColors,
                                                        border = null,
                                                        modifier = Modifier
                                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                                            .testTag(
                                                                "dashboard_size_${widgetId.storageKey}_${sizeOption.storageKey}",
                                                            ),
                                                    )
                                                }
                                                widgetId.supportedStyles.forEach { styleOption ->
                                                    FilterChip(
                                                        selected = placement.style == styleOption,
                                                        onClick = {
                                                            feedback.playTap()
                                                            draftConfig = draftConfig.setWidgetStyle(widgetId, styleOption)
                                                            selectedWidget = widgetId
                                                            editHint = null
                                                        },
                                                        label = { Text(styleOption.label) },
                                                        shape = CircleShape,
                                                        colors = pillColors,
                                                        border = null,
                                                        modifier = Modifier
                                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                                            .testTag(
                                                                "dashboard_style_${widgetId.storageKey}_${styleOption.storageKey}",
                                                            ),
                                                    )
                                                }
                                            }
                                        }

                                        TextButton(
                                            onClick = {
                                                feedback.playTap()
                                                expandedPreviewWidgets[widgetId] = !isCardPreviewExpanded
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                                .testTag("dashboard_card_preview_toggle_${widgetId.storageKey}"),
                                        ) {
                                            Icon(
                                                imageVector = if (isCardPreviewExpanded) {
                                                    Icons.Outlined.ExpandLess
                                                } else {
                                                    Icons.Outlined.ExpandMore
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = if (isCardPreviewExpanded) "Hide card preview" else "Preview card",
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(start = 4.dp),
                                            )
                                        }

                                        if (isCardPreviewExpanded) {
                                            LucyTonalContainer(
                                                containerColor = tonal.containerLow,
                                                shape = RoundedCornerShape(LucyDimens.TileRadius),
                                                contentPadding = PaddingValues(8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("dashboard_editor_preview_${widgetId.storageKey}"),
                                            ) {
                                                DashboardWidgetContent(
                                                    placement = placement,
                                                    state = state,
                                                    callbacks = previewCallbacks,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DashboardLivePreviewSection(
    state: MainUiState.Ready,
    draftConfig: DashboardPreferencesConfig,
    callbacks: DashboardWidgetCallbacks,
    isWideViewport: Boolean,
    onExitPreview: () -> Unit,
    onOpenAddWidget: () -> Unit,
    onRestoreDefaultDraft: () -> Unit,
) {
    val rows = remember(draftConfig.widgets, draftConfig.layoutMode, isWideViewport) {
        buildDashboardRows(
            widgets = draftConfig.widgets,
            layoutMode = draftConfig.layoutMode,
            isWideViewport = isWideViewport,
        )
    }
    val spacing = draftConfig.spacing
    val tonal = LocalLucyTonalColors.current

    Surface(
        shape = RoundedCornerShape(LucyDimens.SectionRadius),
        color = tonal.containerLow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_live_preview_container"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.screenPaddingDp.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.itemGapDp.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Live Layout Preview (${spacing.label} · ${draftConfig.layoutMode.label})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onExitPreview,
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Back to Controls")
                }
            }

            if (draftConfig.widgets.isEmpty()) {
                DashboardEmptyStateCard(
                    onAddWidgets = onOpenAddWidget,
                    onRestoreDefault = onRestoreDefaultDraft,
                )
            } else {
                rows.forEach { row ->
                    if (row.size == 1) {
                        DashboardWidgetContent(
                            placement = row.first(),
                            state = state,
                            callbacks = callbacks,
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.itemGapDp.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            row.forEach { placement ->
                                Box(modifier = Modifier.weight(1f)) {
                                    DashboardWidgetContent(
                                        placement = placement,
                                        state = state,
                                        callbacks = callbacks,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardEmptyStateCard(
    onAddWidgets: () -> Unit,
    onRestoreDefault: () -> Unit,
) {
    LucyGroupedSection(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_empty_state"),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Your dashboard is empty",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Add the financial and progress widgets you want to see here, or restore Lucy's default layout.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAddWidgets,
                    modifier = Modifier
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("dashboard_empty_add_button"),
                ) {
                    Text("Add Widgets")
                }
                OutlinedButton(
                    onClick = onRestoreDefault,
                    modifier = Modifier
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("dashboard_empty_reset_button"),
                ) {
                    Text("Restore Default")
                }
            }
        }
    }
}

@Composable
private fun DashboardFeedbackBanner(
    message: String,
    onDismiss: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(LucyDimens.TileRadius),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_feedback_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("dashboard_dismiss_feedback_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss feedback",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun canPairInTwoColumn(placement: DashboardWidgetPlacement): Boolean =
    placement.size != DashboardWidgetSize.EXPANDED &&
        placement.id != DashboardWidgetId.QUICK_ACTIONS

internal fun buildDashboardRows(
    widgets: List<DashboardWidgetPlacement>,
    layoutMode: DashboardLayoutMode,
    isWideViewport: Boolean,
): List<List<DashboardWidgetPlacement>> {
    if (widgets.isEmpty()) return emptyList()
    if (layoutMode != DashboardLayoutMode.ADAPTIVE_TWO_COLUMN || !isWideViewport) {
        return widgets.map { listOf(it) }
    }
    val rows = mutableListOf<List<DashboardWidgetPlacement>>()
    var pendingPair = mutableListOf<DashboardWidgetPlacement>()
    for (placement in widgets) {
        if (canPairInTwoColumn(placement)) {
            pendingPair.add(placement)
            if (pendingPair.size == 2) {
                rows.add(pendingPair.toList())
                pendingPair = mutableListOf()
            }
        } else {
            if (pendingPair.isNotEmpty()) {
                rows.add(pendingPair.toList())
                pendingPair = mutableListOf()
            }
            rows.add(listOf(placement))
        }
    }
    if (pendingPair.isNotEmpty()) {
        rows.add(pendingPair.toList())
    }
    return rows
}
