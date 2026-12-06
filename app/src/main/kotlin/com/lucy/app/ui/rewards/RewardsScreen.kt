package com.lucy.app.ui.rewards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.core.analytics.LucyDashboardAdvisor
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.MainUiState
import com.lucy.app.ui.components.CoinBalanceChip
import com.lucy.app.ui.components.Lucy2
import com.lucy.app.ui.components.Lucy2AppShellHeader
import com.lucy.app.ui.components.Lucy2Card
import com.lucy.app.ui.components.Lucy2Chip
import com.lucy.app.ui.components.Lucy2PrimaryButton
import com.lucy.app.ui.components.Lucy2SecondaryButton
import com.lucy.app.ui.components.Lucy2SectionHeader
import com.lucy.app.ui.components.Lucy2StatusPill
import com.lucy.app.ui.components.Lucy2TextButton
import com.lucy.app.ui.components.LucyAnimatedProgressBar
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyErrorState
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.components.LucyCustomizedMascot
import com.lucy.app.ui.components.LucyMetricTile
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.StreakFlameBadge
import com.lucy.app.ui.components.XpProgressCard
import com.lucy.app.ui.components.formatWholeNumber
import com.lucy.app.ui.components.lucyPillChipColors
import com.lucy.app.ui.components.lucyTonalFieldColors
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalThemeSpec
import com.lucy.app.ui.theme.RarityColors
import com.lucy.app.ui.theme.ThemePaletteBuilder
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.launch
import uniffi.lucy_core.AchievementRarity
import uniffi.lucy_core.CollectibleRarity
import uniffi.lucy_core.ConceptLessonDefinition
import uniffi.lucy_core.LessonCompletionPlan
import uniffi.lucy_core.MissionCadence
import uniffi.lucy_core.MissionDefinition
import uniffi.lucy_core.MissionStatus

@Composable
fun RewardsScreen(
    onOpenDailyClaim: () -> Unit,
    onOpenMascotStudio: (() -> Unit)? = null,
    shellState: MainUiState.Ready? = null,
    onOpenCurrency: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenTransactions: () -> Unit = {},
    viewModel: RewardsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    when (val state = uiState) {
        RewardsUiState.Loading -> {
            LucyLoadingState(message = "Loading rewards & badges…")
        }

        is RewardsUiState.Error -> {
            LucyErrorState(
                message = state.error.userMessage,
                actionLabel = null,
            )
        }

        is RewardsUiState.Ready -> {
            RewardsContent(
                state = state,
                onSelectTab = viewModel::selectTab,
                onSelectFilter = viewModel::selectFilter,
                onSearchQueryChange = viewModel::setSearchQuery,
                onSelectCategory = viewModel::selectCategory,
                onSelectRarity = viewModel::selectRarity,
                onResetFilters = viewModel::resetBadgeFilters,
                onOpenDailyClaim = onOpenDailyClaim,
                onOpenMascotStudio = onOpenMascotStudio,
                onSelectCollectibleFilter = viewModel::selectCollectibleFilter,
                onClaimMission = viewModel::claimMission,
                onCompleteLesson = viewModel::completeLesson,
                onDismissActionMessages = viewModel::dismissActionMessages,
                shellState = shellState,
                onOpenCurrency = onOpenCurrency,
                onOpenSettings = onOpenSettings,
                onToggleTheme = onToggleTheme,
                onOpenAnalytics = onOpenAnalytics,
                onOpenGoals = onOpenGoals,
                onOpenTransactions = onOpenTransactions,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun RewardsContent(
    state: RewardsUiState.Ready,
    onSelectTab: (RewardsTab) -> Unit,
    onSelectFilter: (BadgeFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (BadgeCategory?) -> Unit,
    onSelectRarity: (AchievementRarity?) -> Unit,
    onResetFilters: () -> Unit,
    onOpenDailyClaim: () -> Unit,
    onOpenMascotStudio: (() -> Unit)? = null,
    onSelectCollectibleFilter: (CollectibleFilter) -> Unit = {},
    onClaimMission: (String) -> Unit = {},
    onCompleteLesson: suspend (lessonId: String, selectedOptionIndex: Int) -> AppResult<LessonCompletionPlan> = { _, _ ->
        AppResult.Failure(AppError.Validation("Lesson handler unavailable"))
    },
    onDismissActionMessages: () -> Unit = {},
    shellState: MainUiState.Ready? = null,
    onOpenCurrency: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenTransactions: () -> Unit = {},
) {
    val streak = state.streakEvaluation
    val semantic = LocalLucySemanticColors.current
    val tonal = LocalLucyTonalColors.current
    val isDark = LocalDarkTheme.current
    val pillColors = lucyPillChipColors()
    var inspectedBadge by remember { mutableStateOf<BadgeDisplayItem?>(null) }
    var activeLesson by remember { mutableStateOf<ConceptLessonDefinition?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("rewards_list"),
        contentPadding = PaddingValues(
            horizontal = LucyDimens.ScreenHorizontal,
            vertical = LucyDimens.ScreenVertical,
        ),
        verticalArrangement = Arrangement.spacedBy(LucyDimens.SectionGap),
    ) {
        if (shellState != null) {
            item(key = "lucy_shell_header") {
                Lucy2AppShellHeader(
                    greeting = shellState.companionBrief?.greeting
                        ?: greetingFor(shellState.hourOfDay, shellState.profile?.displayName),
                    level = shellState.levelInfo?.level?.toInt() ?: 1,
                    coins = shellState.totalCoins,
                    currency = shellState.activeCurrency,
                    expression = shellState.companionBrief?.expression ?: LucyExpression.HAPPY,
                    onProfileClick = onOpenSettings,
                    onCurrencyClick = onOpenCurrency,
                    onToggleTheme = onToggleTheme,
                )
            }
        }

        item(key = "lucy_hero") {
            val activeThemeId = LocalThemeSpec.current.id
            val headerExpression = remember(streak.effectiveCurrentStreak, streak.canClaimToday, state.unlockedCount) {
                LucyDashboardAdvisor.expressionForRewardsHeader(
                    streakDays = streak.effectiveCurrentStreak.toInt(),
                    canClaimToday = streak.canClaimToday,
                    unlockedCount = state.unlockedCount,
                )
            }
            Lucy2Card(contentPadding = PaddingValues(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(shape = CircleShape, color = tonal.containerLow, modifier = Modifier.size(72.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                LucyCustomizedMascot(
                                    expression = headerExpression,
                                    themeId = activeThemeId,
                                    size = 64.dp,
                                    allowPreferredMoodOverride = true,
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Lucy",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Level ${state.levelInfo.level} · ${state.levelInfo.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Lucy2StatusPill(
                        text = "Ready to help",
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Lucy2StatusPill(
                        text = "${state.totalCoins} coins",
                        containerColor = tonal.containerLow,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Lucy2StatusPill(
                        text = "${streak.effectiveCurrentStreak.toInt()}-day streak",
                        containerColor = tonal.containerLow,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "lucy_try_asking") {
            Lucy2Card(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Try asking",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                SuggestionRow("How much did I spend this month?", onOpenAnalytics)
                SuggestionRow("Am I on track for my goals?", onOpenGoals)
                SuggestionRow("Where did my money go recently?", onOpenTransactions)
            }
        }

        item(key = "lucy_mood") {
            Lucy2Card(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("How I'm feeling", style = MaterialTheme.typography.titleMedium)
                    Lucy2TextButton(
                        label = "Customize",
                        onClick = { onOpenMascotStudio?.invoke() },
                        enabled = onOpenMascotStudio != null,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Happy", "Curious", "Calm", "Proud").forEach { mood ->
                        Lucy2Chip(
                            label = mood,
                            selected = mood == "Happy",
                            onClick = { onOpenMascotStudio?.invoke() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item(key = "lucy_memories") {
            val briefItems = shellState?.companionBrief?.items.orEmpty().take(3)
            Lucy2Card(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Recent memories", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "On-device",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (briefItems.isEmpty()) {
                    Text(
                        text = "Nothing recorded yet. Your transactions and goal updates will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    briefItems.forEachIndexed { index, item ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(tonal.hairline.copy(alpha = 0.4f)),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .padding(top = 4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = item.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Everything is kept on this device.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "lucy_boundaries") {
            Lucy2Card(tonal = true, contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "\u201CI can explain what your recorded numbers show. I will never move money, and I will never pretend to know something you haven't logged.\u201D",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Lucy's boundaries",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (onOpenMascotStudio != null) {
            item {
                LucyGroupedSection(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = "Mascot Cosmetics",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Preview styles, unlock rewards & spend coins on new looks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenMascotStudio,
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("rewards_open_mascot_studio_button"),
                        ) {
                            Text("Mascot Studio")
                        }
                    }
                }
            }
        }

        item {
            XpProgressCard(levelInfo = state.levelInfo, compact = true)
        }

        // Streak & Daily Check-In Hero Surface
        item {
            LucyHeroSurface(
                accentColor = semantic.xp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Daily Check-In & Streak",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    LucyStatusTag(
                        text = "Best: ${streak.longestStreak}d",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                StreakFlameBadge(
                    streakDays = streak.effectiveCurrentStreak.toInt(),
                    freezeAvailable = streak.effectiveFreezeAvailable,
                    freezeRefillsOn = streak.freezeRefillsOn,
                    showFreezeStatus = true,
                )

                if (streak.canClaimToday) {
                    val previewTotalCoins = streak.previewCoins + streak.previewMilestoneCoins
                    val previewTotalXp = streak.previewXp + streak.previewMilestoneXp
                    Text(
                        text = "Day ${streak.previewStreakDay} ready: +${formatWholeNumber(previewTotalCoins)} coins · +${formatWholeNumber(previewTotalXp)} XP",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onOpenDailyClaim,
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Claim Daily Reward")
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenDailyClaim,
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Claimed Today · View Streak")
                    }
                }
            }
        }

        // Tabs: Badges / Missions / Collections / Stats
        item {
            val missionLabel = if (state.claimableMissionsCount > 0) {
                "Missions (${state.claimableMissionsCount})"
            } else {
                "Missions"
            }
            val selectedTabColor = ThemePaletteBuilder.ensureContrast(
                MaterialTheme.colorScheme.primary,
                tonal.cardElevated,
                preferLight = isDark,
                minRatio = 4.5,
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                color = tonal.containerLow,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val tabSpecs = listOf(
                        Triple(
                            RewardsTab.BADGES,
                            "rewards_tab_badges",
                            Pair("Badges (${state.unlockedCount}/${state.totalBadgesCount})", 1.05f),
                        ),
                        Triple(
                            RewardsTab.MISSIONS,
                            "rewards_tab_missions",
                            Pair(missionLabel, 0.95f),
                        ),
                        Triple(
                            RewardsTab.COLLECTIONS,
                            "rewards_tab_collections",
                            Pair("Collections", 1.15f),
                        ),
                        Triple(
                            RewardsTab.STATS,
                            "rewards_tab_stats",
                            Pair("Stats", 0.85f),
                        ),
                    )
                    tabSpecs.forEach { (tab, tag, labelAndWeight) ->
                        val (label, weight) = labelAndWeight
                        val isSelected = state.selectedTab == tab
                        Surface(
                            modifier = Modifier
                                .weight(weight)
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .clip(RoundedCornerShape(LucyDimens.TileRadius))
                                .semantics {
                                    role = Role.Tab
                                    selected = isSelected
                                }
                                .testTag(tag)
                                .clickable { onSelectTab(tab) },
                            shape = RoundedCornerShape(LucyDimens.TileRadius),
                            color = if (isSelected) tonal.cardElevated else Color.Transparent,
                            shadowElevation = if (isSelected && !isDark) 1.5.dp else 0.dp,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = if (tab == RewardsTab.COLLECTIONS) {
                                        MaterialTheme.typography.labelSmall
                                    } else {
                                        MaterialTheme.typography.labelMedium.tabular()
                                    },
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        selectedTabColor
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = if (tab == RewardsTab.COLLECTIONS || tab == RewardsTab.STATS) 1 else 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        val actionFeedback = state.actionFeedbackMessage
        val actionError = state.actionErrorMessage
        if (!actionFeedback.isNullOrBlank() || !actionError.isNullOrBlank()) {
            item(key = "rewards_action_banner") {
                val isError = !actionError.isNullOrBlank()
                LucyGroupedSection(
                    containerColor = if (isError) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                    } else {
                        semantic.income.copy(alpha = 0.14f)
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = actionError ?: actionFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                        TextButton(
                            onClick = onDismissActionMessages,
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }

        when (state.selectedTab) {
            RewardsTab.BADGES -> {
            item(key = "badge_filter_panel") {
                val hasActiveBadgeFilters = state.searchQuery.isNotBlank() ||
                    state.selectedFilter != BadgeFilter.ALL ||
                    state.selectedCategory != null ||
                    state.selectedRarity != null
                LucyGroupedSection(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search ${state.totalBadgesCount} badges by name or milestone") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.defaultMinSize(
                                            minWidth = LucyDimens.MinTouchTarget,
                                            minHeight = LucyDimens.MinTouchTarget,
                                        ),
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            colors = lucyTonalFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("badges_search_input"),
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(BadgeFilter.entries, key = { it.name }) { filter ->
                                FilterChip(
                                    selected = state.selectedFilter == filter,
                                    onClick = { onSelectFilter(filter) },
                                    label = { Text(filter.label) },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                )
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item(key = "cat_all") {
                                FilterChip(
                                    selected = state.selectedCategory == null,
                                    onClick = { onSelectCategory(null) },
                                    label = { Text("All Categories") },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                )
                            }
                            items(BadgeCategory.entries, key = { it.name }) { category ->
                                val counts = state.categoryCounts[category]
                                val suffix = if (counts != null) " (${counts.first}/${counts.second})" else ""
                                FilterChip(
                                    selected = state.selectedCategory == category,
                                    onClick = {
                                        onSelectCategory(if (state.selectedCategory == category) null else category)
                                    },
                                    label = {
                                        Text(
                                            text = "${category.label}$suffix",
                                            style = MaterialTheme.typography.labelLarge.tabular(),
                                        )
                                    },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                )
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item(key = "rarity_all") {
                                FilterChip(
                                    selected = state.selectedRarity == null,
                                    onClick = { onSelectRarity(null) },
                                    label = { Text("All Rarities") },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                )
                            }
                            items(AchievementRarity.entries, key = { it.name }) { rarity ->
                                val label = rarity.name.lowercase().replaceFirstChar { it.uppercase() }
                                FilterChip(
                                    selected = state.selectedRarity == rarity,
                                    onClick = {
                                        onSelectRarity(if (state.selectedRarity == rarity) null else rarity)
                                    },
                                    label = { Text(label) },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Showing ${state.badges.size} of ${state.totalBadgesCount} badges",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (hasActiveBadgeFilters) {
                                TextButton(
                                    onClick = onResetFilters,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                ) {
                                    Text("Reset")
                                }
                            }
                        }
                    }
                }
            }

            if (state.badges.isEmpty()) {
                item {
                    LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "No badges match these filters yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = onResetFilters,
                                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Reset Filters")
                            }
                        }
                    }
                }
            } else {
                items(state.badges, key = { it.definition.code }) { badge ->
                    BadgeCard(
                        item = badge,
                        timezoneId = state.timezoneId,
                        onClick = { inspectedBadge = badge },
                    )
                }
            }
        }

            RewardsTab.MISSIONS -> {
                item(key = "missions_no_penalty_note") {
                    LucyGroupedSection(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Go at your own pace",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "No punishment for missed days or breaks — your streaks can pause safely, and earned XP, coins, and milestones stay yours forever.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                val missionSections = listOf(
                    MissionCadence.INTRO to "Beginner Missions",
                    MissionCadence.DAILY to "Daily Missions",
                    MissionCadence.WEEKLY to "Weekly Missions",
                    MissionCadence.CHALLENGE to "Multi-Step Challenges",
                )

                if (state.missions.isEmpty()) {
                    item(key = "missions_empty") {
                        LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                            Text(
                                text = "No missions loaded yet. Keep logging transactions and goals to build momentum!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    missionSections.forEach { (cadence, sectionTitle) ->
                        val cadenceMissions = state.missions.filter { it.cadence == cadence }
                        if (cadenceMissions.isNotEmpty()) {
                            item(key = "mission_header_${cadence.name}") {
                                val doneCount = cadenceMissions.count { it.allStepsClaimed }
                                LucySectionHeader(
                                    title = sectionTitle,
                                    subtitle = "$doneCount / ${cadenceMissions.size} completed",
                                )
                            }
                            items(cadenceMissions, key = { it.id }) { status ->
                                MissionCard(
                                    status = status,
                                    definition = state.missionDefinitionsById[status.id],
                                    isBusy = state.busyMissionId == status.id,
                                    onClaim = { onClaimMission(status.id) },
                                )
                            }
                        }
                    }
                }

                if (state.lessons.isNotEmpty()) {
                    item(key = "lessons_header") {
                        LucySectionHeader(
                            title = "Financial Concept Lessons",
                            subtitle = "${state.completedLessonIds.size} / ${state.lessons.size} completed",
                        )
                    }
                    items(state.lessons, key = { it.id }) { lesson ->
                        ConceptLessonCard(
                            lesson = lesson,
                            isCompleted = lesson.id in state.completedLessonIds,
                            onOpen = { activeLesson = lesson },
                        )
                    }
                }
            }

            RewardsTab.COLLECTIONS -> {
                item(key = "collections_overview") {
                    LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Collections & Collectibles",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${state.unlockedCollectiblesCount} of ${state.totalCollectiblesCount} collectibles unlocked",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val completedCols = state.collections.count { it.isCompleted }
                            LucyStatusTag(
                                text = "$completedCols / ${state.collections.size} sets",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                if (state.collections.isNotEmpty()) {
                    item(key = "collections_header") {
                        LucySectionHeader(
                            title = "Milestone Collections",
                            subtitle = "Complete badge sets to unlock exclusive collectibles & rewards",
                        )
                    }
                    items(state.collections, key = { it.definition.id }) { col ->
                        MilestoneCollectionCard(item = col)
                    }
                }

                item(key = "collectibles_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LucySectionHeader(
                            title = "Collectible Showcase",
                            subtitle = "${state.unlockedCollectiblesCount} / ${state.totalCollectiblesCount} collected",
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CollectibleFilter.entries, key = { it.name }) { filter ->
                                FilterChip(
                                    selected = state.selectedCollectibleFilter == filter,
                                    onClick = { onSelectCollectibleFilter(filter) },
                                    label = { Text(filter.label) },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                )
                            }
                        }
                    }
                }

                if (state.collectibles.isEmpty()) {
                    item(key = "collectibles_empty") {
                        LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                            Text(
                                text = "No collectibles match this filter yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(state.collectibles, key = { it.definition.id }) { collectible ->
                        CollectibleShowcaseCard(
                            item = collectible,
                            timezoneId = state.timezoneId,
                        )
                    }
                }
            }

            RewardsTab.STATS -> {
            // Stats Tab
            item {
                LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Coin Economy",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LucyMetricTile(
                                label = "Current",
                                value = "${formatWholeNumber(state.totalCoins)} coins",
                                valueColor = semantic.coins,
                                modifier = Modifier.weight(1f),
                            )
                            LucyMetricTile(
                                label = "Earned",
                                value = "+${formatWholeNumber(state.coinsEarned)}",
                                valueColor = semantic.income,
                                modifier = Modifier.weight(1f),
                            )
                            LucyMetricTile(
                                label = "Spent",
                                value = formatWholeNumber(state.coinsSpent),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            item {
                LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Daily XP Caps (${state.todayIsoDate})",
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                        DailyCapRow(
                            label = "Transaction XP today",
                            earned = state.todayTxnXp,
                            cap = state.todayTxnXpCap,
                        )
                        DailyCapRow(
                            label = "Goal contribution XP today",
                            earned = state.todayGoalXp,
                            cap = state.todayGoalXpCap,
                        )
                    }
                }
            }

            item {
                LucySectionHeader(
                    title = "Recent Reward History",
                    subtitle = if (state.recentEvents.isNotEmpty()) "${state.recentEvents.size} recent events" else null,
                )
            }

            if (state.recentEvents.isEmpty()) {
                item {
                    LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                        Text(
                            text = "No rewards recorded yet. Claim your daily reward or add a transaction to earn XP!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                item {
                    LucyGroupedSection {
                        state.recentEvents.forEachIndexed { index, event ->
                            RewardEventRow(event = event, timezoneId = state.timezoneId)
                            if (index < state.recentEvents.lastIndex) {
                                LucyHairlineDivider(insetStart = 14.dp)
                            }
                        }
                    }
                }
            }
            }
        }
    }

    val badgeDialogTarget = inspectedBadge
    if (badgeDialogTarget != null) {
        BadgeDetailDialog(
            item = badgeDialogTarget,
            timezoneId = state.timezoneId,
            onDismiss = { inspectedBadge = null },
        )
    }

    val lessonTarget = activeLesson
    if (lessonTarget != null) {
        ConceptLessonQuizDialog(
            lesson = lessonTarget,
            isCompleted = lessonTarget.id in state.completedLessonIds,
            isBusy = state.busyLessonId == lessonTarget.id,
            onCompleteLesson = onCompleteLesson,
            onDismiss = { activeLesson = null },
        )
    }
}

@Composable
private fun BadgeCard(
    item: BadgeDisplayItem,
    timezoneId: String,
    onClick: () -> Unit,
) {
    val palette = RarityColors.palette(item.definition.rarity, darkTheme = LocalDarkTheme.current)
    val contentAlpha = if (item.isUnlocked) 1f else 0.80f
    val semantic = LocalLucySemanticColors.current

    LucyGroupedSection(
        modifier = Modifier.alpha(contentAlpha),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(palette.container, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = item.displayIcon, fontSize = 20.sp)
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    LucyStatusTag(
                        text = palette.label,
                        containerColor = palette.container,
                        contentColor = palette.onContainer,
                    )
                }
                Text(
                    text = "${item.category.label} · ${item.displayDescription}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!item.isUnlocked && !item.isMaskedSecret && !item.requiresBudgetsNotice && item.progress.target > 1L) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        LucyAnimatedProgressBar(
                            progress = item.progress.fraction,
                            color = MaterialTheme.colorScheme.primary,
                            height = 6.dp,
                        )
                        Text(
                            text = item.progress.label,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "+${formatWholeNumber(item.definition.xpReward)} XP · +${formatWholeNumber(item.definition.coinReward)} coins",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = semantic.xp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (item.unlockedAtMs != null) {
                        Text(
                            text = "· Unlocked ${DateLabelFormatter.formatTimestamp(item.unlockedAtMs, timezoneId)}",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = semantic.income,
                        )
                    } else if (item.requiresBudgetsNotice) {
                        Text(
                            text = "· Requires Budgets (upcoming)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeDetailDialog(
    item: BadgeDisplayItem,
    timezoneId: String,
    onDismiss: () -> Unit,
) {
    val palette = RarityColors.palette(item.definition.rarity, darkTheme = LocalDarkTheme.current)
    val semantic = LocalLucySemanticColors.current
    val tonal = LocalLucyTonalColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tonal.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(palette.container, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = item.displayIcon, fontSize = 22.sp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(text = item.displayName, style = MaterialTheme.typography.titleLarge)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.category.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LucyStatusTag(
                            text = palette.label,
                            containerColor = palette.container,
                            contentColor = palette.onContainer,
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = item.displayDescription, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "Reward: +${formatWholeNumber(item.definition.xpReward)} XP · +${formatWholeNumber(item.definition.coinReward)} coins",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = semantic.xp,
                )
                if (item.unlockedAtMs != null) {
                    Text(
                        text = "Unlocked ${DateLabelFormatter.formatTimestamp(item.unlockedAtMs, timezoneId)}",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = semantic.income,
                    )
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                    LucyAnimatedProgressBar(
                        progress = item.progress.fraction,
                        height = 8.dp,
                    )
                    Text(
                        text = "Progress: ${item.progress.label}",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Done")
            }
        },
    )
}

@Composable
private fun DailyCapRow(label: String, earned: Long, cap: Long) {
    val progress = if (cap > 0L) (earned.toFloat() / cap.toFloat()).coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "$earned / $cap XP",
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.SemiBold,
            )
        }
        LucyAnimatedProgressBar(
            progress = progress,
            height = 7.dp,
        )
    }
}

@Composable
private fun RewardEventRow(
    event: RewardEventEntity,
    timezoneId: String,
) {
    val semantic = LocalLucySemanticColors.current
    val label = when (event.kind) {
        "onboarding_bonus" -> "Welcome Starting Bonus"
        "daily_claim" -> "Daily Check-In"
        "streak_milestone" -> "Streak Milestone (${event.sourceId}d)"
        "transaction_logged" -> "Transaction Logged"
        "goal_contribution" -> "Goal Contribution"
        "goal_milestone" -> {
            val pct = event.sourceId.substringAfterLast(':', "")
            if (pct.isNotEmpty()) "Goal Milestone ($pct%)" else "Goal Milestone"
        }
        "goal_completed" -> "Goal Completed"
        "level_up" -> "Level ${event.sourceId} Bonus"
        "achievement_unlocked" -> "Badge Unlocked (${event.sourceId})"
        "mission_claim" -> "Mission Reward"
        "lesson_completed" -> "Concept Lesson Mastered"
        "collectible_unlocked" -> "Collectible Unlocked"
        "shop_purchase" -> {
            val itemName = com.lucy.app.ui.mascot.MascotCatalog.shopItemOrNull(event.sourceId)?.name
            if (itemName != null) "Mascot Shop · $itemName" else "Mascot Shop Purchase"
        }
        else -> event.kind
    }
    val parts = buildList {
        if (event.xp != 0L) add("+${formatWholeNumber(event.xp)} XP")
        if (event.coins != 0L) {
            val prefix = if (event.coins > 0L) "+" else ""
            add("$prefix${formatWholeNumber(event.coins)} coins")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = DateLabelFormatter.formatTimestamp(event.createdAtMs, timezoneId),
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = parts.joinToString(" · "),
            style = MaterialTheme.typography.labelMedium.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = semantic.xp,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MissionCard(
    status: MissionStatus,
    definition: MissionDefinition?,
    isBusy: Boolean,
    onClaim: () -> Unit,
) {
    val semantic = LocalLucySemanticColors.current
    val current = status.currentValue.toLong().coerceAtLeast(0L)
    val target = status.targetValue.toLong().coerceAtLeast(1L)
    val fraction = (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    val totalSteps = status.totalSteps.toInt().coerceAtLeast(1)
    val claimedSteps = status.claimedStepsCount.toInt().coerceIn(0, totalSteps)

    LucyGroupedSection(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mission_card_${status.id}"),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            if (status.allStepsClaimed) {
                                semantic.income.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            },
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = status.icon, fontSize = 20.sp)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = status.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = status.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (totalSteps > 1) {
                    LucyStatusTag(
                        text = if (status.allStepsClaimed) {
                            "$totalSteps/$totalSteps"
                        } else {
                            "Step ${(status.currentStepIndex.toInt() + 1).coerceAtMost(totalSteps)}/$totalSteps"
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (totalSteps > 1 && definition != null && definition.steps.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    definition.steps.forEachIndexed { idx, step ->
                        val stepClaimed = idx < claimedSteps
                        val stepReady = status.nextClaimStepIndex?.toInt() == idx
                        val chipColor = when {
                            stepClaimed -> semantic.income.copy(alpha = 0.16f)
                            stepReady -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        }
                        val textColor = when {
                            stepClaimed -> semantic.income
                            stepReady -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val prefix = when {
                            stepClaimed -> "✓ "
                            stepReady -> "★ "
                            else -> ""
                        }
                        Surface(
                            shape = RoundedCornerShape(LucyDimens.TagRadius),
                            color = chipColor,
                        ) {
                            Text(
                                text = "$prefix${step.target}",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = textColor,
                            )
                        }
                    }
                }
            }

            LucyAnimatedProgressBar(
                progress = fraction,
                color = if (status.allStepsClaimed || status.isClaimable) {
                    semantic.income
                } else {
                    MaterialTheme.colorScheme.primary
                },
                height = 7.dp,
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${formatWholeNumber(current)} / ${formatWholeNumber(target)}",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!status.allStepsClaimed && (status.nextRewardXp > 0L || status.nextRewardCoins > 0L)) {
                        val rewardParts = buildList {
                            if (status.nextRewardXp > 0L) add("+${formatWholeNumber(status.nextRewardXp)} XP")
                            if (status.nextRewardCoins > 0L) add("+${formatWholeNumber(status.nextRewardCoins)} coins")
                        }.joinToString(" · ")
                        Text(
                            text = "Reward: $rewardParts",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.xp,
                        )
                    }
                }

                when {
                    status.isClaimable -> Button(
                        onClick = onClaim,
                        enabled = !isBusy,
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("mission_claim_${status.id}"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text("Claim Reward")
                        }
                    }

                    status.allStepsClaimed -> LucyStatusTag(
                        text = "Completed",
                        containerColor = semantic.income.copy(alpha = 0.16f),
                        contentColor = semantic.income,
                    )

                    else -> LucyStatusTag(
                        text = "In Progress",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConceptLessonCard(
    lesson: ConceptLessonDefinition,
    isCompleted: Boolean,
    onOpen: () -> Unit,
) {
    val semantic = LocalLucySemanticColors.current
    LucyGroupedSection(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lesson_card_${lesson.id}"),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LucyStatusTag(
                    text = lesson.topic,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                if (isCompleted) {
                    LucyStatusTag(
                        text = "Completed ✓",
                        containerColor = semantic.income.copy(alpha = 0.16f),
                        contentColor = semantic.income,
                    )
                } else {
                    Text(
                        text = "+${formatWholeNumber(lesson.xpReward)} XP · +${formatWholeNumber(lesson.coinReward)} coins",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = semantic.xp,
                    )
                }
            }

            Text(
                text = lesson.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = lesson.keyTakeaway,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                OutlinedButton(
                    onClick = onOpen,
                    modifier = Modifier
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("lesson_open_${lesson.id}"),
                ) {
                    Text(if (isCompleted) "Review Concept" else "Learn & Quiz")
                }
            }
        }
    }
}

@Composable
private fun ConceptLessonQuizDialog(
    lesson: ConceptLessonDefinition,
    isCompleted: Boolean,
    isBusy: Boolean,
    onCompleteLesson: suspend (lessonId: String, selectedOptionIndex: Int) -> AppResult<LessonCompletionPlan>,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var selectedOption by remember(lesson.id) {
        mutableIntStateOf(if (isCompleted) lesson.correctOptionIndex.toInt() else -1)
    }
    var quizError by remember(lesson.id) { mutableStateOf<String?>(null) }

    val tonal = LocalLucyTonalColors.current
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = tonal.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LucyStatusTag(
                    text = lesson.topic,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = lesson.title,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = lesson.summary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                LucyGroupedSection(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    contentPadding = PaddingValues(10.dp),
                ) {
                    Text(
                        text = "Key takeaway: ${lesson.keyTakeaway}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (!isCompleted) {
                    Text(
                        text = lesson.quizQuestion,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        lesson.options.forEachIndexed { idx, optionText ->
                            val isSelected = selectedOption == idx
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .clickable(enabled = !isBusy) {
                                        selectedOption = idx
                                        quizError = null
                                    }
                                    .testTag("lesson_option_${lesson.id}_$idx"),
                                shape = RoundedCornerShape(LucyDimens.TileRadius),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    LocalLucyTonalColors.current.containerLow
                                },
                                border = if (isSelected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = null,
                                    )
                                    Text(
                                        text = optionText,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                    if (!quizError.isNullOrBlank()) {
                        Text(
                            text = quizError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    Text(
                        text = "You already completed this lesson and earned +${formatWholeNumber(lesson.xpReward)} XP · +${formatWholeNumber(lesson.coinReward)} coins.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalLucySemanticColors.current.income,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        confirmButton = {
            if (isCompleted) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Done")
                }
            } else {
                Button(
                    onClick = {
                        scope.launch {
                            when (val res = onCompleteLesson(lesson.id, selectedOption)) {
                                is AppResult.Success -> onDismiss()
                                is AppResult.Failure -> quizError = res.error.userMessage
                            }
                        }
                    },
                    enabled = selectedOption >= 0 && !isBusy,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    modifier = Modifier
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("lesson_submit_${lesson.id}"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Submit Answer")
                    }
                }
            }
        },
        dismissButton = {
            if (!isCompleted) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Cancel")
                }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MilestoneCollectionCard(item: CollectionDisplayItem) {
    val semantic = LocalLucySemanticColors.current
    val def = item.definition
    val total = item.totalBadgeCount.coerceAtLeast(1)
    val fraction = (item.unlockedBadgeCount.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    LucyGroupedSection(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("collection_card_${def.id}"),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            if (item.isCompleted) {
                                semantic.income.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                            },
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = def.icon, fontSize = 20.sp)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = def.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = def.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LucyStatusTag(
                    text = "${item.unlockedBadgeCount}/${item.totalBadgeCount}",
                    containerColor = if (item.isCompleted) {
                        semantic.income.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (item.isCompleted) {
                        semantic.income
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            LucyAnimatedProgressBar(
                progress = fraction,
                color = if (item.isCompleted) semantic.income else MaterialTheme.colorScheme.primary,
                height = 7.dp,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item.memberBadges.forEach { member ->
                    Surface(
                        shape = RoundedCornerShape(LucyDimens.TagRadius),
                        color = if (member.isUnlocked) {
                            semantic.income.copy(alpha = 0.15f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                    ) {
                        Text(
                            text = if (member.isUnlocked) {
                                "✓ ${member.icon} ${member.name}"
                            } else {
                                "${member.icon} ${member.name}"
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (member.isUnlocked) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (member.isUnlocked) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }

            item.rewardCollectible?.let { reward ->
                Text(
                    text = "Set Reward: ${reward.icon} ${reward.name} (+${formatWholeNumber(reward.xpReward)} XP · +${formatWholeNumber(reward.coinReward)} coins)",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = semantic.xp,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollectibleShowcaseCard(
    item: CollectibleDisplayItem,
    timezoneId: String,
) {
    val def = item.definition
    val badgeRarity = when (def.rarity) {
        CollectibleRarity.COMMON -> AchievementRarity.COMMON
        CollectibleRarity.UNCOMMON -> AchievementRarity.UNCOMMON
        CollectibleRarity.RARE -> AchievementRarity.RARE
        CollectibleRarity.EPIC -> AchievementRarity.EPIC
        CollectibleRarity.LEGENDARY -> AchievementRarity.LEGENDARY
    }
    val palette = RarityColors.palette(badgeRarity, darkTheme = LocalDarkTheme.current)
    val semantic = LocalLucySemanticColors.current

    LucyGroupedSection(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isUnlocked) 1f else 0.78f)
            .testTag("collectible_card_${def.id}"),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(palette.container, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = def.icon, fontSize = 22.sp)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = def.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        LucyStatusTag(
                            text = palette.label,
                            containerColor = palette.container,
                            contentColor = palette.onContainer,
                        )
                    }
                    Text(
                        text = def.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = def.lore,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.unlockedAtMs != null) {
                    LucyStatusTag(
                        text = "Unlocked ${DateLabelFormatter.formatTimestamp(item.unlockedAtMs, timezoneId)}",
                        containerColor = semantic.income.copy(alpha = 0.15f),
                        contentColor = semantic.income,
                    )
                } else {
                    LucyStatusTag(
                        text = "Locked",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (def.xpReward > 0L || def.coinReward > 0L) {
                    LucyStatusTag(
                        text = "+${formatWholeNumber(def.xpReward)} XP · +${formatWholeNumber(def.coinReward)} coins",
                        containerColor = semantic.xp.copy(alpha = 0.14f),
                        contentColor = semantic.xp,
                    )
                }

                if (!item.cosmeticName.isNullOrBlank()) {
                    LucyStatusTag(
                        text = "Wardrobe: ${item.cosmeticName}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                val worldName = def.worldAreaName
                if (!worldName.isNullOrBlank()) {
                    LucyStatusTag(
                        text = "Lucy World: $worldName",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}



@Composable
private fun SuggestionRow(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Lucy2.TouchTarget)
            .clip(RoundedCornerShape(Lucy2.RadiusInput))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

private fun greetingFor(hour: Int, name: String?): String = buildString {
    append(
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        },
    )
    val trimmed = name?.trim().orEmpty()
    if (trimmed.isNotEmpty()) append(", $trimmed")
}
