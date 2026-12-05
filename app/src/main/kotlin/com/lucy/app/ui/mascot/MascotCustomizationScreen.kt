package com.lucy.app.ui.mascot

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.prefs.MascotConfigCodec
import com.lucy.app.data.prefs.MascotPreferencesConfig
import com.lucy.app.data.repository.ShopPurchaseOutcome
import com.lucy.app.ui.components.CoinBalanceChip
import com.lucy.app.ui.components.LucyCustomizedMascot
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyFeedbackBanner
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyInfoNotice
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.LucyScreenHeader
import com.lucy.app.ui.components.MascotItemMiniPreviewCanvas
import com.lucy.app.ui.components.formatWholeNumber
import com.lucy.app.ui.components.lucyAnimateSize
import com.lucy.app.ui.components.lucyPillChipColors
import com.lucy.app.ui.feedback.LocalLucyFeedback
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalThemeSpec
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.launch

private val STUDIO_PREVIEW_POSES = listOf(
    LucyExpression.HAPPY to "Happy",
    LucyExpression.WAVING to "Waving",
    LucyExpression.EXCITED to "Excited",
    LucyExpression.THINKING to "Thinking",
    LucyExpression.CELEBRATING to "Party",
)

enum class MascotAccessFilter(val label: String) {
    ALL("All"),
    OWNED("Owned"),
    SHOP("Coin Shop"),
}

@Composable
fun MascotCustomizationScreen(
    persistedConfig: MascotPreferencesConfig,
    progression: MascotProgressionContext,
    onSaveConfig: suspend (MascotPreferencesConfig) -> AppResult<MascotPreferencesConfig>,
    onResetConfig: suspend () -> AppResult<Unit>,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    coinBalance: Long = 0L,
    onPurchaseItem: suspend (String) -> AppResult<ShopPurchaseOutcome> = {
        AppResult.Failure(AppError.Unexpected("Coin Shop unavailable."))
    },
    isPendingAccountTransition: Boolean = false,
) {
    val activeTheme = LocalThemeSpec.current
    val isDark = LocalDarkTheme.current
    val feedback = LocalLucyFeedback.current
    val scope = rememberCoroutineScope()

    val sanitizedPersisted = remember(persistedConfig, progression) {
        MascotCatalog.sanitizeForProgression(persistedConfig, progression)
    }

    var draftJson by rememberSaveable {
        mutableStateOf(MascotConfigCodec.encode(sanitizedPersisted))
    }
    var lastSyncedPersistedJson by rememberSaveable {
        mutableStateOf(MascotConfigCodec.encode(sanitizedPersisted))
    }
    LaunchedEffect(sanitizedPersisted) {
        val encoded = MascotConfigCodec.encode(sanitizedPersisted)
        if (encoded != lastSyncedPersistedJson) {
            draftJson = encoded
            lastSyncedPersistedJson = encoded
        }
    }

    val draftConfig = remember(draftJson) {
        MascotCatalog.normalizeCompatibility(MascotConfigCodec.decodeOrDefault(draftJson))
    }

    fun updateDraft(next: MascotPreferencesConfig) {
        draftJson = MascotConfigCodec.encode(MascotCatalog.normalizeCompatibility(next))
    }

    var selectedCategoryName by rememberSaveable {
        mutableStateOf(MascotCosmeticCategory.OUTFITS.name)
    }
    val selectedCategory = MascotCosmeticCategory.entries
        .firstOrNull { it.name == selectedCategoryName }
        ?: MascotCosmeticCategory.OUTFITS

    var selectedAccessFilterName by rememberSaveable {
        mutableStateOf(MascotAccessFilter.ALL.name)
    }
    val selectedAccessFilter = MascotAccessFilter.entries
        .firstOrNull { it.name == selectedAccessFilterName }
        ?: MascotAccessFilter.ALL

    var stagePreviewPoseName by rememberSaveable { mutableStateOf(LucyExpression.HAPPY.name) }
    val stagePreviewPose = LucyExpression.entries
        .firstOrNull { it.name == stagePreviewPoseName }
        ?: LucyExpression.HAPPY

    var compatibilityMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var feedbackMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var feedbackIsError by rememberSaveable { mutableStateOf(false) }
    var isSaving by rememberSaveable { mutableStateOf(false) }
    var pendingPurchaseItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var isPurchasing by rememberSaveable { mutableStateOf(false) }
    val pendingPurchaseItem = pendingPurchaseItemId?.let { MascotCatalog.shopItemOrNull(it) }

    val lockedDraftItems = remember(draftConfig, progression) {
        MascotCatalog.lockedPreviewItems(draftConfig, progression)
    }
    val hasUnsavedChanges = draftConfig != sanitizedPersisted
    val canResetToDefault = !draftConfig.isDefault() || !sanitizedPersisted.isDefault()
    val unlockedCount = remember(progression) { MascotCatalog.unlockedCount(progression) }
    val totalCount = MascotCatalog.allItems.size

    val resolvedPreview = remember(draftConfig, activeTheme, stagePreviewPose) {
        MascotCatalog.resolveLook(
            config = draftConfig,
            activeTheme = activeTheme,
            contextualExpression = stagePreviewPose,
            allowPreferredMoodOverride = true,
        )
    }
    val categoryItems = remember(selectedCategory, selectedAccessFilter, progression) {
        MascotCatalog.itemsForCategory(selectedCategory).filter { item ->
            when (selectedAccessFilter) {
                MascotAccessFilter.ALL -> true
                MascotAccessFilter.OWNED -> MascotCatalog.isUnlocked(item, progression)
                MascotAccessFilter.SHOP -> item.isShopItem
            }
        }
    }
    val itemsListState = rememberLazyListState()
    LaunchedEffect(selectedCategoryName, selectedAccessFilterName) {
        itemsListState.scrollToItem(0)
    }
    LaunchedEffect(selectedCategoryName, draftConfig.eyewearId == "eyewear_prism_glasses") {
        if (selectedCategory == MascotCosmeticCategory.EYEWEAR &&
            draftConfig.eyewearId == "eyewear_prism_glasses"
        ) {
            itemsListState.scrollToItem(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("mascot_studio_screen"),
    ) {
        LucyScreenHeader(
            title = "Mascot Studio",
            subtitle = "Preview and personalise Lucy's look",
            modifier = Modifier.padding(
                horizontal = LucyDimens.ScreenHorizontal,
                vertical = 8.dp,
            ),
        )

        // Pinned Compact Live Preview + Accessible Category Navigation (stays visible while list scrolls)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = LucyDimens.ScreenHorizontal,
                    end = LucyDimens.ScreenHorizontal,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LucyHeroSurface(
                modifier = Modifier.testTag("mascot_pinned_preview"),
                accentColor = resolvedPreview.primaryAccent,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isCompactWidth = maxWidth < 340.dp
                    val previewSize = if (isCompactWidth) 68.dp else 80.dp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(LucyDimens.HeroRadius),
                            color = LocalLucyTonalColors.current.containerLow,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(4.dp)
                                    .testTag("mascot_live_preview"),
                                contentAlignment = Alignment.Center,
                            ) {
                                LucyCustomizedMascot(
                                    expression = stagePreviewPose,
                                    themeId = activeTheme.id,
                                    size = previewSize,
                                    configOverride = draftConfig,
                                    allowPreferredMoodOverride = true,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Lucy Look",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                when {
                                    lockedDraftItems.isNotEmpty() -> LucyStatusTag(
                                        text = "Locked Preview",
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    hasUnsavedChanges -> LucyStatusTag(
                                        text = "Previewing",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    else -> LucyStatusTag(
                                        text = "Equipped",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }

                            val lookSummary = buildList {
                                add(resolvedPreview.outfitItem.name)
                                add(resolvedPreview.environmentItem.name)
                                if (draftConfig.hairstyleId != MascotPreferencesConfig.DEFAULT_HAIRSTYLE_ID) {
                                    add(resolvedPreview.hairstyleItem.name)
                                }
                                if (draftConfig.hatId != MascotPreferencesConfig.DEFAULT_HAT_ID) {
                                    add(resolvedPreview.hatItem.name)
                                }
                                if (draftConfig.eyewearId != MascotPreferencesConfig.DEFAULT_EYEWEAR_ID) {
                                    add(resolvedPreview.eyewearItem.name)
                                }
                                if (draftConfig.accessoryId != MascotPreferencesConfig.DEFAULT_ACCESSORY_ID &&
                                    draftConfig.accessoryId != "acc_none"
                                ) {
                                    add(resolvedPreview.accessoryItem.name)
                                }
                                if (draftConfig.animationId != MascotPreferencesConfig.DEFAULT_ANIMATION_ID) {
                                    add(resolvedPreview.animationItem.name)
                                }
                            }.joinToString(" · ")

                            Text(
                                text = lookSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "$unlockedCount/$totalCount · Lv. ${progression.userLevel}",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                CoinBalanceChip(
                                    coins = coinBalance,
                                    modifier = Modifier.testTag("mascot_coin_balance_chip"),
                                )
                            }
                        }
                    }
                }

                // Compact pose strip when Auto mood is active
                if (draftConfig.preferredExpressionOrNull() == null) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(STUDIO_PREVIEW_POSES, key = { it.first.name }) { (pose, label) ->
                            FilterChip(
                                selected = stagePreviewPose == pose,
                                onClick = {
                                    feedback.playTap()
                                    stagePreviewPoseName = pose.name
                                },
                                shape = CircleShape,
                                colors = lucyPillChipColors(),
                                border = null,
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .testTag("mascot_preview_pose_${pose.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // Accessible Pinned Category Navigation Tabs
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Mascot cosmetic categories" }
                    .testTag("mascot_category_row"),
            ) {
                items(MascotCosmeticCategory.entries, key = { it.name }) { category ->
                    val isSelected = selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            feedback.playTap()
                            selectedCategoryName = category.name
                            compatibilityMessage = null
                        },
                        shape = CircleShape,
                        colors = lucyPillChipColors(),
                        border = null,
                        label = {
                            Text(
                                text = category.label,
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .semantics {
                                role = Role.Tab
                                selected = isSelected
                                contentDescription = "${category.label} category"
                            }
                            .testTag("mascot_category_${category.name.lowercase()}"),
                    )
                }
            }

            // Compact Access Filter Row (All / Owned / Coin Shop)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Cosmetic availability filter" }
                    .testTag("mascot_filter_row"),
            ) {
                items(MascotAccessFilter.entries, key = { it.name }) { accessFilter ->
                    val isSelected = selectedAccessFilter == accessFilter
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            feedback.playTap()
                            selectedAccessFilterName = accessFilter.name
                        },
                        shape = CircleShape,
                        colors = lucyPillChipColors(),
                        border = null,
                        label = {
                            Text(
                                text = accessFilter.label,
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("mascot_filter_${accessFilter.name.lowercase()}"),
                    )
                }
            }

            // Compatibility notice pinned below category tabs so users always see why an item swapped
            if (compatibilityMessage != null || resolvedPreview.compatibilityNotes.isNotEmpty()) {
                val text = compatibilityMessage
                    ?: resolvedPreview.compatibilityNotes.joinToString(" ")
                LucyInfoNotice(
                    message = text,
                    icon = Icons.Outlined.Visibility,
                    modifier = Modifier.testTag("mascot_compat_banner"),
                )
            }
        }

        LucyHairlineDivider()

        // Independently Scrollable Cosmetic Items List
        LazyColumn(
            state = itemsListState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("mascot_items_list"),
            contentPadding = PaddingValues(
                horizontal = LucyDimens.ScreenHorizontal,
                vertical = 8.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Locked preview warning banner
            if (lockedDraftItems.isNotEmpty()) {
                item {
                    val lockedSummary = lockedDraftItems.joinToString(" · ") {
                        "${it.name} (${it.unlockRequirement.label()})"
                    }
                    LucyFeedbackBanner(
                        message = "Previewing locked look: $lockedSummary. Unlock it first or pick an owned item to apply.",
                        isError = true,
                        modifier = Modifier.testTag("mascot_lock_banner"),
                    )
                }
            }

            if (feedbackMessage != null) {
                item {
                    LucyFeedbackBanner(
                        message = feedbackMessage!!,
                        isError = feedbackIsError,
                        onDismiss = { feedbackMessage = null },
                        modifier = Modifier.testTag("mascot_feedback_banner"),
                    )
                }
            }

            // Optional Theme-Link control for Theme Prism Glasses
            if (selectedCategory == MascotCosmeticCategory.EYEWEAR &&
                draftConfig.eyewearId == "eyewear_prism_glasses"
            ) {
                item {
                    LucyGroupedSection(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Sync Glasses with App Theme",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Matches Prism Glasses directly to ${activeTheme.name}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Switch(
                                checked = draftConfig.syncEyewearWithTheme,
                                onCheckedChange = { enabled ->
                                    feedback.playTap()
                                    updateDraft(draftConfig.copy(syncEyewearWithTheme = enabled))
                                },
                                modifier = Modifier.testTag("mascot_sync_theme_switch"),
                            )
                        }
                    }
                }
            }

            // Category Items List
            if (categoryItems.isEmpty()) {
                item {
                    LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "No ${selectedAccessFilter.label.lowercase()} items in ${selectedCategory.label}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    selectedAccessFilterName = MascotAccessFilter.ALL.name
                                },
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .testTag("mascot_filter_reset_empty"),
                            ) {
                                Text("Show All ${selectedCategory.label}")
                            }
                        }
                    }
                }
            } else {
                items(categoryItems, key = { it.id }) { item ->
                    val isUnlocked = MascotCatalog.isUnlocked(item, progression)
                    val isSelectedInDraft = isItemSelectedInConfig(item, draftConfig)
                    val isEquippedSaved = isUnlocked && isItemSelectedInConfig(item, sanitizedPersisted)

                    MascotCosmeticItemCard(
                        item = item,
                        activeTheme = activeTheme,
                        isUnlocked = isUnlocked,
                        isSelectedInDraft = isSelectedInDraft,
                        isEquippedSaved = isEquippedSaved,
                        coinBalance = coinBalance,
                        isPurchaseBusy = isPurchasing || isPendingAccountTransition,
                        onClick = {
                            feedback.playTap()
                            feedbackMessage = null
                            val result = MascotCatalog.applyItemDraft(
                                current = draftConfig,
                                item = item,
                                allowLocked = true,
                            )
                            updateDraft(result.updatedConfig)
                            compatibilityMessage = result.compatibilityNotice
                        },
                        onBuyClick = {
                            if (!isPurchasing && !isPendingAccountTransition && item.isShopItem && !isUnlocked) {
                                feedback.playTap()
                                feedbackMessage = null
                                pendingPurchaseItemId = item.id
                            }
                        },
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        // Pinned Responsive Single-Row Bottom Action Bar (320dp+ safe)
        Surface(
            color = LocalLucyTonalColors.current.cardElevated,
            tonalElevation = if (isDark) 2.dp else 0.dp,
            shadowElevation = if (isDark) 0.dp else 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .lucyAnimateSize(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LucyHairlineDivider()
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    val isNarrow = maxWidth < 360.dp
                    val onApplyClick: () -> Unit = {
                        scope.launch {
                            isSaving = true
                            feedbackMessage = null
                            when (val res = onSaveConfig(draftConfig)) {
                                is AppResult.Success -> {
                                    feedback.playSuccess()
                                    feedbackIsError = false
                                    feedbackMessage = "Mascot look applied!"
                                    val savedJson = MascotConfigCodec.encode(res.data)
                                    draftJson = savedJson
                                    lastSyncedPersistedJson = savedJson
                                }
                                is AppResult.Failure -> {
                                    feedback.playWarning()
                                    feedbackIsError = true
                                    feedbackMessage = res.error.userMessage
                                }
                            }
                            isSaving = false
                        }
                    }
                    val onResetClick: () -> Unit = {
                        scope.launch {
                            isSaving = true
                            feedbackMessage = null
                            when (val res = onResetConfig()) {
                                is AppResult.Success -> {
                                    feedback.playTap()
                                    feedbackIsError = false
                                    feedbackMessage = "Reset to default Lucy look."
                                    val defaultJson = MascotConfigCodec.encode(MascotPreferencesConfig.DEFAULT)
                                    draftJson = defaultJson
                                    lastSyncedPersistedJson = defaultJson
                                    compatibilityMessage = null
                                }
                                is AppResult.Failure -> {
                                    feedback.playWarning()
                                    feedbackIsError = true
                                    feedbackMessage = res.error.userMessage
                                }
                            }
                            isSaving = false
                        }
                    }
                    val onCancelClick: () -> Unit = {
                        feedback.playTap()
                        if (hasUnsavedChanges) {
                            draftJson = MascotConfigCodec.encode(sanitizedPersisted)
                            compatibilityMessage = null
                            feedbackMessage = null
                        } else {
                            onNavigateBack()
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (canResetToDefault) {
                            if (isNarrow) {
                                OutlinedButton(
                                    onClick = onResetClick,
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .defaultMinSize(
                                            minWidth = LucyDimens.MinTouchTarget,
                                            minHeight = LucyDimens.MinTouchTarget,
                                        )
                                        .testTag("mascot_reset_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.RestartAlt,
                                        contentDescription = "Reset Default",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                TextButton(
                                    onClick = onResetClick,
                                    enabled = !isSaving,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("mascot_reset_button"),
                                ) {
                                    Text("Reset", maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onCancelClick,
                            enabled = !isSaving,
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            contentPadding = PaddingValues(horizontal = if (isNarrow) 12.dp else 16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("mascot_cancel_button"),
                        ) {
                            Text(
                                text = if (hasUnsavedChanges) "Cancel" else "Close",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Button(
                            onClick = onApplyClick,
                            enabled = hasUnsavedChanges && lockedDraftItems.isEmpty() && !isSaving,
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            contentPadding = PaddingValues(horizontal = if (isNarrow) 12.dp else 16.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("mascot_apply_button"),
                        ) {
                            Text(
                                text = if (isSaving) "Applying…" else "Apply",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    if (pendingPurchaseItem != null) {
        val price = pendingPurchaseItem.priceCoins ?: 0L
        val balanceAfter = coinBalance - price
        val canAfford = balanceAfter >= 0L
        val semantic = LocalLucySemanticColors.current

        AlertDialog(
            onDismissRequest = {
                if (!isPurchasing) {
                    pendingPurchaseItemId = null
                }
            },
            modifier = Modifier.testTag("shop_purchase_dialog"),
            title = {
                Text(
                    text = "Confirm Purchase",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            color = LocalLucyTonalColors.current.containerLow,
                        ) {
                            Box(
                                modifier = Modifier.padding(4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                MascotItemMiniPreviewCanvas(
                                    item = pendingPurchaseItem,
                                    activeTheme = activeTheme,
                                    size = 48.dp,
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = pendingPurchaseItem.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = pendingPurchaseItem.category.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    LucyGroupedSection(contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Price", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${formatWholeNumber(price)} coins",
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.coins,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Current balance", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${formatWholeNumber(coinBalance)} coins",
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                )
                            }
                            LucyHairlineDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Balance after purchase",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${formatWholeNumber(balanceAfter)} coins",
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = if (canAfford) semantic.income else MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    if (!canAfford) {
                        Text(
                            text = "You need ${formatWholeNumber(price - coinBalance)} more coins to buy this item.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!isPurchasing && canAfford && !isPendingAccountTransition) {
                            scope.launch {
                                isPurchasing = true
                                feedbackMessage = null
                                when (val res = onPurchaseItem(pendingPurchaseItem.id)) {
                                    is AppResult.Success -> {
                                        feedback.playSuccess()
                                        feedbackIsError = false
                                        val outcome = res.data
                                        feedbackMessage =
                                            "Purchased ${outcome.item.name}! Remaining balance: ${formatWholeNumber(outcome.balanceAfter)} coins."
                                        val applied = MascotCatalog.applyItemDraft(
                                            current = draftConfig,
                                            item = outcome.item,
                                            allowLocked = true,
                                        )
                                        updateDraft(applied.updatedConfig)
                                        compatibilityMessage = applied.compatibilityNotice
                                        pendingPurchaseItemId = null
                                    }
                                    is AppResult.Failure -> {
                                        feedback.playWarning()
                                        feedbackIsError = true
                                        feedbackMessage = res.error.userMessage
                                        pendingPurchaseItemId = null
                                    }
                                }
                                isPurchasing = false
                            }
                        }
                    },
                    enabled = canAfford && !isPurchasing && !isPendingAccountTransition,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    modifier = Modifier
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("shop_confirm_purchase_button"),
                ) {
                    Text(if (isPurchasing) "Buying…" else "Confirm Purchase")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        feedback.playTap()
                        pendingPurchaseItemId = null
                    },
                    enabled = !isPurchasing,
                    modifier = Modifier
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("shop_cancel_purchase_button"),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

private fun isItemSelectedInConfig(
    item: MascotCosmeticItem,
    config: MascotPreferencesConfig,
): Boolean = when (item.category) {
    MascotCosmeticCategory.OUTFITS -> config.outfitId == item.id
    MascotCosmeticCategory.HAIRSTYLES -> config.hairstyleId == item.id
    MascotCosmeticCategory.HEADWEAR -> config.hatId == item.id
    MascotCosmeticCategory.EYEWEAR -> config.eyewearId == item.id
    MascotCosmeticCategory.ACCESSORIES -> config.accessoryId == item.id
    MascotCosmeticCategory.ENVIRONMENTS -> config.environmentId == item.id
    MascotCosmeticCategory.ANIMATIONS -> config.animationId == item.id
    MascotCosmeticCategory.EXPRESSIONS -> MascotCatalog.expressionItemId(config.preferredExpressionOrNull()) == item.id
}

@Composable
private fun MascotCosmeticItemCard(
    item: MascotCosmeticItem,
    activeTheme: com.lucy.app.ui.theme.ThemeSpec,
    isUnlocked: Boolean,
    isSelectedInDraft: Boolean,
    isEquippedSaved: Boolean,
    coinBalance: Long,
    isPurchaseBusy: Boolean,
    onClick: () -> Unit,
    onBuyClick: () -> Unit,
) {
    val isDark = LocalDarkTheme.current
    val tonal = LocalLucyTonalColors.current
    val semantic = LocalLucySemanticColors.current
    val shopPrice = (item.unlockRequirement as? MascotUnlockRequirement.CoinShopUnlock)?.priceCoins
    val canAffordShop = shopPrice != null && coinBalance >= shopPrice
    val effectiveEquippedSaved = isUnlocked && isEquippedSaved
    val highlightBorder = when {
        isSelectedInDraft && !isUnlocked -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
        isSelectedInDraft -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        effectiveEquippedSaved -> BorderStroke(1.2.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f))
        else -> null
    }
    val containerColor = when {
        isSelectedInDraft && !isUnlocked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.24f)
        isSelectedInDraft -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.34f else 0.42f)
        else -> tonal.cardElevated
    }

    val statusLabel = when {
        !isUnlocked && shopPrice != null -> "${formatWholeNumber(shopPrice)} coins"
        !isUnlocked && isSelectedInDraft -> "Previewing (Locked)"
        !isUnlocked -> "Locked"
        effectiveEquippedSaved && isSelectedInDraft -> "Equipped"
        isSelectedInDraft -> "Previewing"
        effectiveEquippedSaved -> "Currently Equipped"
        item.unlockRequirement is MascotUnlockRequirement.Starter -> "Starter"
        shopPrice != null -> "Owned"
        else -> "Unlocked"
    }

    val detailText = when {
        !isUnlocked && shopPrice != null && !canAffordShop ->
            "Need ${formatWholeNumber(shopPrice - coinBalance)} more coins · ${item.description}"
        !isUnlocked ->
            "${item.unlockRequirement.label()} · ${item.description}"
        shopPrice != null ->
            "Owned · ${item.description}"
        else ->
            item.description
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(LucyDimens.InputRadius))
            .clickable(onClick = onClick)
            .semantics {
                stateDescription = statusLabel
            }
            .testTag("mascot_item_${item.id}"),
        shape = RoundedCornerShape(LucyDimens.InputRadius),
        color = containerColor,
        shadowElevation = if (isDark) 0.dp else 1.5.dp,
        border = highlightBorder,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(LucyDimens.TileRadius),
                color = tonal.containerLow,
            ) {
                Box(
                    modifier = Modifier.padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MascotItemMiniPreviewCanvas(
                        item = item,
                        activeTheme = activeTheme,
                        size = 40.dp,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    LucyStatusTag(
                        text = statusLabel,
                        containerColor = when {
                            !isUnlocked && shopPrice != null && canAffordShop -> semantic.coins.copy(alpha = 0.20f)
                            !isUnlocked && isSelectedInDraft -> MaterialTheme.colorScheme.errorContainer
                            !isUnlocked -> MaterialTheme.colorScheme.surfaceVariant
                            effectiveEquippedSaved && isSelectedInDraft -> MaterialTheme.colorScheme.primaryContainer
                            isSelectedInDraft -> MaterialTheme.colorScheme.primary
                            effectiveEquippedSaved -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                        },
                        contentColor = when {
                            !isUnlocked && shopPrice != null && canAffordShop -> MaterialTheme.colorScheme.onSurface
                            !isUnlocked && isSelectedInDraft -> MaterialTheme.colorScheme.onErrorContainer
                            !isUnlocked -> MaterialTheme.colorScheme.onSurfaceVariant
                            effectiveEquippedSaved && isSelectedInDraft -> MaterialTheme.colorScheme.onPrimaryContainer
                            isSelectedInDraft -> MaterialTheme.colorScheme.onPrimary
                            effectiveEquippedSaved -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    if (!isUnlocked) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    } else if (effectiveEquippedSaved && isSelectedInDraft) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Equipped",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!isUnlocked && shopPrice != null) {
                Button(
                    onClick = onBuyClick,
                    enabled = canAffordShop && !isPurchaseBusy,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minWidth = LucyDimens.MinTouchTarget, minHeight = LucyDimens.MinTouchTarget)
                        .testTag("mascot_buy_${item.id}"),
                ) {
                    Text(
                        text = if (canAffordShop) "Buy" else "Need ${formatWholeNumber(shopPrice - coinBalance)}",
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
