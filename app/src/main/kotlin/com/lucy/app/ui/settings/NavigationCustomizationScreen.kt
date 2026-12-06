package com.lucy.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.prefs.NavTabId
import com.lucy.app.data.prefs.NavigationPreferencesConfig
import com.lucy.app.ui.components.Lucy2
import com.lucy.app.ui.components.Lucy2Card
import com.lucy.app.ui.components.Lucy2Header
import com.lucy.app.ui.components.Lucy2PrimaryButton
import com.lucy.app.ui.components.Lucy2SecondaryButton
import com.lucy.app.ui.components.Lucy2SectionHeader
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyFeedbackBanner
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.lucyAnimateSize
import com.lucy.app.ui.feedback.LocalLucyFeedback
import com.lucy.app.ui.navigation.NavigationTabCatalog
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucyTonalColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NavigationCustomizationScreen(
    persistedConfig: NavigationPreferencesConfig,
    ownerUid: String?,
    authState: CloudAuthState,
    fallbackAccountEmail: String?,
    onSaveConfig: suspend (NavigationPreferencesConfig) -> Unit,
    onResetConfig: suspend () -> Unit,
    onOpenDestination: (NavTabId) -> Unit,
    onNavigateBack: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val feedback = LocalLucyFeedback.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val tonal = LocalLucyTonalColors.current
    val isDark = LocalDarkTheme.current

    var draftConfig by remember(ownerUid) { mutableStateOf(persistedConfig) }
    var lastSyncedPersisted by remember(ownerUid) { mutableStateOf(persistedConfig) }
    var feedbackMessage by rememberSaveable(ownerUid) { mutableStateOf<String?>(null) }
    var moveFeedbackMessage by rememberSaveable(ownerUid) { mutableStateOf<String?>(null) }
    var selectedTab by rememberSaveable(ownerUid) { mutableStateOf<NavTabId?>(null) }
    var isSaving by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(persistedConfig, ownerUid) {
        if (persistedConfig != lastSyncedPersisted) {
            draftConfig = persistedConfig
            lastSyncedPersisted = persistedConfig
        }
    }

    var previewSelectedTab by remember(ownerUid) {
        mutableStateOf(draftConfig.visibleTabs().firstOrNull() ?: NavTabId.HOME)
    }
    LaunchedEffect(draftConfig) {
        val visible = draftConfig.visibleTabs()
        if (previewSelectedTab !in visible) {
            previewSelectedTab = visible.firstOrNull() ?: NavTabId.HOME
        }
    }

    var draggedTab by remember { mutableStateOf<NavTabId?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val itemHeightsPx = remember { mutableStateMapOf<NavTabId, Float>() }
    val defaultItemHeightPx = with(density) { 64.dp.toPx() }
    val itemSpacingPx = with(density) { 6.dp.toPx() }
    val latestDraftConfig by rememberUpdatedState(draftConfig)

    val hasUnsavedChanges = draftConfig != persistedConfig
    val visibleTabs = draftConfig.visibleTabs()
    val hiddenTabs = draftConfig.hiddenTabs()

    val signedInUser = (authState as? CloudAuthState.SignedIn)?.user
    val accountLabel = when {
        ownerUid != null -> signedInUser?.email ?: fallbackAccountEmail ?: "Signed-in account"
        else -> "Guest mode (Local only)"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = LucyDimens.ScreenHorizontal, vertical = LucyDimens.ScreenVertical)
            .testTag("navigation_customization_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Lucy2Header(
            title = "Navigation",
            subtitle = "Home stays pinned first so you always have a reliable anchor.",
            onClose = onNavigateBack,
        )

        Lucy2Card(
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .lucyAnimateSize()
                .testTag("nav_preview_card"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live preview",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Profile Scope: $accountLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LucyStatusTag(
                    text = "${visibleTabs.size} of ${NavTabId.entries.size} visible",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            Surface(
                shape = RoundedCornerShape(LucyDimens.SectionRadius),
                color = tonal.containerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nav_preview_bar"),
            ) {
                NavigationBar(
                    containerColor = tonal.cardElevated,
                    tonalElevation = 0.dp,
                ) {
                    visibleTabs.forEach { tab ->
                        val meta = NavigationTabCatalog.metaFor(tab)
                        val labelText = stringResource(meta.labelRes)
                        val isPreviewSelected = previewSelectedTab == tab
                        NavigationBarItem(
                            selected = isPreviewSelected,
                            onClick = {
                                feedback.playTap()
                                previewSelectedTab = tab
                                selectedTab = tab
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                            icon = {
                                Icon(
                                    imageVector = meta.icon,
                                    contentDescription = "Preview $labelText",
                                )
                            },
                            label = {
                                Text(
                                    text = labelText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.testTag("nav_preview_item_${tab.storageKey}"),
                        )
                    }
                }
            }

            if (hiddenTabs.isNotEmpty()) {
                Text(
                    text = "Hidden tabs (${hiddenTabs.size}) · Tap to restore:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    hiddenTabs.forEach { hiddenTab ->
                        val meta = NavigationTabCatalog.metaFor(hiddenTab)
                        val labelText = stringResource(meta.labelRes)
                        AssistChip(
                            onClick = {
                                feedback.playTap()
                                val restored = draftConfig.setTabVisibility(hiddenTab, visible = true)
                                draftConfig = restored
                                selectedTab = hiddenTab
                                previewSelectedTab = hiddenTab
                                val pos = restored.order.indexOf(hiddenTab) + 1
                                moveFeedbackMessage = "Restored $labelText at #$pos."
                                feedbackMessage = null
                            },
                            shape = CircleShape,
                            leadingIcon = {
                                Icon(
                                    imageVector = meta.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("Restore $labelText") },
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("nav_restore_chip_${hiddenTab.storageKey}"),
                        )
                    }
                }
            }
        }

        Lucy2SectionHeader(
            title = "Visible tabs",
            subtitle = "Drag handles or tap arrows to reorder. Switch off to hide tabs.",
            actionLabel = "Restore defaults",
            onAction = {
                scope.launch {
                    if (isSaving) return@launch
                    isSaving = true
                    try {
                        onResetConfig()
                        draftConfig = NavigationPreferencesConfig.DEFAULT
                        lastSyncedPersisted = NavigationPreferencesConfig.DEFAULT
                        selectedTab = null
                        moveFeedbackMessage = null
                        feedback.playTap()
                        feedbackMessage = "Navigation reset to default."
                    } finally {
                        isSaving = false
                    }
                }
            },
        )

        if (moveFeedbackMessage != null) {
            Surface(
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nav_move_feedback"),
            ) {
                Text(
                    text = moveFeedbackMessage!!,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("nav_destinations_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            draftConfig.order.forEachIndexed { index, tab ->
                key(tab) {
                    val meta = NavigationTabCatalog.metaFor(tab)
                    val labelText = stringResource(meta.labelRes)
                    val isVisible = draftConfig.isVisible(tab)
                    val isDragging = draggedTab == tab
                    val isSelected = selectedTab == tab || isDragging

                    Surface(
                        shape = RoundedCornerShape(LucyDimens.SectionRadius),
                        color = when {
                            isDragging -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            isSelected -> tonal.cardElevated
                            !isVisible -> tonal.containerLow
                            else -> tonal.cardElevated
                        },
                        border = if (isSelected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        shadowElevation = when {
                            isDragging -> 6.dp
                            isDark -> 0.dp
                            isVisible -> 2.dp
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
                                itemHeightsPx[tab] = coords.size.height.toFloat()
                            }
                            .semantics {
                                selected = isSelected
                            }
                            .testTag("nav_item_card_${tab.storageKey}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                            var lastDragRootY by remember { mutableFloatStateOf(Float.NaN) }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .sizeIn(
                                        minWidth = 40.dp,
                                        minHeight = LucyDimens.MinTouchTarget,
                                    )
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "Drag handle for $labelText"
                                    }
                                    .onGloballyPositioned { handleCoords = it }
                                    .pointerInput(tab) {
                                        detectVerticalDragGestures(
                                            onDragStart = { startOffset ->
                                                feedback.playTap()
                                                draggedTab = tab
                                                selectedTab = tab
                                                dragOffsetY = 0f
                                                lastDragRootY = handleCoords
                                                    ?.takeIf { it.isAttached }
                                                    ?.localToRoot(startOffset)
                                                    ?.y
                                                    ?: Float.NaN
                                            },
                                            onDragEnd = {
                                                draggedTab = null
                                                dragOffsetY = 0f
                                                lastDragRootY = Float.NaN
                                            },
                                            onDragCancel = {
                                                draggedTab = null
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
                                                var currentIdx = working.order.indexOf(tab)
                                                if (currentIdx < 0) return@detectVerticalDragGestures

                                                while (dragOffsetY > 0f && currentIdx < working.order.lastIndex) {
                                                    val nextTab = working.order[currentIdx + 1]
                                                    val neighborHeight = itemHeightsPx[nextTab] ?: defaultItemHeightPx
                                                    val threshold = (neighborHeight + itemSpacingPx) * 0.55f
                                                    if (dragOffsetY < threshold) break
                                                    working = working.moveTab(currentIdx, currentIdx + 1)
                                                    draftConfig = working
                                                    feedbackMessage = null
                                                    dragOffsetY -= (neighborHeight + itemSpacingPx)
                                                    currentIdx += 1
                                                    moveFeedbackMessage = "Moved $labelText to #${currentIdx + 1}."
                                                }

                                                while (dragOffsetY < 0f && currentIdx > 0) {
                                                    val prevTab = working.order[currentIdx - 1]
                                                    val neighborHeight = itemHeightsPx[prevTab] ?: defaultItemHeightPx
                                                    val threshold = (neighborHeight + itemSpacingPx) * 0.55f
                                                    if (dragOffsetY > -threshold) break
                                                    working = working.moveTab(currentIdx, currentIdx - 1)
                                                    draftConfig = working
                                                    feedbackMessage = null
                                                    dragOffsetY += (neighborHeight + itemSpacingPx)
                                                    currentIdx -= 1
                                                    moveFeedbackMessage = "Moved $labelText to #${currentIdx + 1}."
                                                }
                                            },
                                        )
                                    }
                                    .testTag("nav_drag_handle_${tab.storageKey}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DragIndicator,
                                    contentDescription = "Reorder $labelText",
                                    modifier = Modifier.size(20.dp),
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .clickable {
                                        feedback.playTap()
                                        selectedTab = tab
                                        if (isVisible) {
                                            previewSelectedTab = tab
                                        }
                                        moveFeedbackMessage = "Selected $labelText (#${index + 1})."
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isVisible) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.22f else 0.12f)
                                    } else {
                                        tonal.containerMid
                                    },
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .size(34.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = meta.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = if (isVisible) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = labelText,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (tab.isEssential) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = "Essential tab",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        } else if (!isVisible) {
                                            Icon(
                                                imageVector = Icons.Filled.VisibilityOff,
                                                contentDescription = "Hidden tab",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = when {
                                            tab.isEssential -> "Essential · Always visible"
                                            isVisible -> "#${index + 1} · Visible"
                                            else -> "#${index + 1} · Hidden"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isVisible) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    feedback.playTap()
                                    val updated = draftConfig.moveTabBy(tab, -1)
                                    draftConfig = updated
                                    selectedTab = tab
                                    val newPos = updated.order.indexOf(tab) + 1
                                    moveFeedbackMessage = "Moved $labelText up to #$newPos."
                                    feedbackMessage = null
                                },
                                enabled = draftConfig.canMoveUp(tab),
                                modifier = Modifier
                                    .sizeIn(minWidth = 36.dp, minHeight = LucyDimens.MinTouchTarget)
                                    .testTag("nav_move_up_${tab.storageKey}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowUpward,
                                    contentDescription = "Move $labelText up",
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            IconButton(
                                onClick = {
                                    feedback.playTap()
                                    val updated = draftConfig.moveTabBy(tab, 1)
                                    draftConfig = updated
                                    selectedTab = tab
                                    val newPos = updated.order.indexOf(tab) + 1
                                    moveFeedbackMessage = "Moved $labelText down to #$newPos."
                                    feedbackMessage = null
                                },
                                enabled = draftConfig.canMoveDown(tab),
                                modifier = Modifier
                                    .sizeIn(minWidth = 36.dp, minHeight = LucyDimens.MinTouchTarget)
                                    .testTag("nav_move_down_${tab.storageKey}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowDownward,
                                    contentDescription = "Move $labelText down",
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            if (!isVisible) {
                                IconButton(
                                    onClick = {
                                        feedback.playTap()
                                        onOpenDestination(tab)
                                    },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 36.dp, minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("nav_open_dest_${tab.storageKey}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = "Open $labelText",
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }

                            Switch(
                                checked = isVisible,
                                enabled = !tab.isEssential,
                                onCheckedChange = { checked ->
                                    feedback.playTap()
                                    draftConfig = draftConfig.setTabVisibility(tab, checked)
                                    selectedTab = tab
                                    moveFeedbackMessage = if (checked) {
                                        "$labelText shown in bottom bar."
                                    } else {
                                        "$labelText hidden — use Restore chip above to bring back."
                                    }
                                    feedbackMessage = null
                                },
                                modifier = Modifier
                                    .scale(0.84f)
                                    .semantics {
                                        contentDescription = if (tab.isEssential) {
                                            "$labelText visibility locked"
                                        } else if (isVisible) {
                                            "Hide $labelText tab"
                                        } else {
                                            "Show $labelText tab"
                                        }
                                    }
                                    .testTag("nav_visibility_switch_${tab.storageKey}"),
                            )
                        }
                    }
                }
            }
        }

        if (feedbackMessage != null) {
            LucyFeedbackBanner(
                message = feedbackMessage!!,
                isError = false,
                modifier = Modifier.testTag("nav_feedback_banner"),
            )
        } else if (hasUnsavedChanges) {
            Text(
                text = "You have unsaved navigation changes.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("nav_unsaved_hint"),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Lucy2PrimaryButton(
                label = if (isSaving) "Saving…" else "Save layout",
                onClick = {
                    if (isSaving) return@Lucy2PrimaryButton
                    scope.launch {
                        isSaving = true
                        try {
                            onSaveConfig(draftConfig)
                            lastSyncedPersisted = draftConfig
                            feedback.playSuccess()
                            moveFeedbackMessage = null
                            feedbackMessage = "Navigation preferences saved."
                        } finally {
                            isSaving = false
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nav_save_button"),
            )

            Lucy2SecondaryButton(
                label = "Restore defaults",
                icon = Icons.Filled.RestartAlt,
                onClick = {
                    if (isSaving) return@Lucy2SecondaryButton
                    scope.launch {
                        isSaving = true
                        try {
                            onResetConfig()
                            draftConfig = NavigationPreferencesConfig.DEFAULT
                            lastSyncedPersisted = NavigationPreferencesConfig.DEFAULT
                            selectedTab = null
                            moveFeedbackMessage = null
                            feedback.playTap()
                            feedbackMessage = "Navigation reset to default."
                        } finally {
                            isSaving = false
                        }
                    }
                },
                enabled = !isSaving && (!draftConfig.isDefault() || !persistedConfig.isDefault()),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nav_reset_button"),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
