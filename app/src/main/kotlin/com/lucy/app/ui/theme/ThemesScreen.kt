package com.lucy.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.data.cloud.EntitlementState
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.ThemePreferencesConfig
import com.lucy.app.data.prefs.UserCustomTheme
import com.lucy.app.ui.components.LucyAnimatedProgressBar
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyCustomizedMascot
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.ThemeBackground
import com.lucy.app.ui.components.ThemePreviewMiniCanvas
import com.lucy.app.ui.components.lucyPillChipColors
import com.lucy.app.ui.components.lucyTonalFieldColors
import java.util.Locale

private enum class ThemePolarityFilter(val label: String, val darkFlag: Boolean?) {
    ALL("All Modes", null),
    LIGHT("Light", false),
    DARK("Dark", true),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemesScreen(
    activeThemeId: String,
    favoriteThemeIds: Set<String>,
    recentThemeIds: List<String>,
    userLevel: Int,
    entitlement: EntitlementState,
    onSelectTheme: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onNavigateBack: () -> Unit,
    customColorHex: String? = null,
    onClearCustomColor: () -> Unit = {},
    themeConfig: ThemePreferencesConfig? = null,
    onUpdateThemeConfig: ((ThemePreferencesConfig) -> Unit)? = null,
    onSaveCustomTheme: ((UserCustomTheme) -> Unit)? = null,
    onDeleteCustomTheme: ((String) -> Unit)? = null,
    onResetDefaultTheme: (() -> Unit)? = null,
    onLivePreviewConfigChange: ((ThemePreferencesConfig?) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val isFullUnlock = entitlement.isFullUnlock
    val systemDark = isSystemInDarkTheme()
    val reducedMotion = LocalReducedMotion.current
    val effectiveConfig = themeConfig ?: ThemePreferencesConfig(
        themeId = activeThemeId,
        customPrimaryHex = customColorHex,
        favoriteThemeIds = favoriteThemeIds,
        recentThemeIds = recentThemeIds,
    )
    val customSpecs = remember(effectiveConfig.customThemes) {
        ThemeCatalog.customSpecsFor(effectiveConfig.customThemes)
    }
    val allAvailableThemes = remember(customSpecs) {
        if (customSpecs.isEmpty()) ThemeCatalog.themes else customSpecs + ThemeCatalog.themes
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var polarityName by rememberSaveable { mutableStateOf(ThemePolarityFilter.ALL.name) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var accessFilterName by rememberSaveable { mutableStateOf(ThemeAccessFilter.ALL.name) }
    var selectedDominantColorName by rememberSaveable { mutableStateOf<String?>(null) }
    var customOnly by rememberSaveable { mutableStateOf(false) }
    var previewThemeId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCustomizerDialog by rememberSaveable { mutableStateOf(false) }

    // Transient draft + Live Preview state: strictly isolated from persisted preferences until Apply.
    var draftConfig by remember(effectiveConfig) { mutableStateOf(effectiveConfig) }
    var livePreviewEnabled by remember { mutableStateOf(false) }
    var studioFeedbackMessage by remember { mutableStateOf<String?>(null) }
    val hasPendingDraft = draftConfig != effectiveConfig

    fun disableLivePreview() {
        if (livePreviewEnabled) {
            livePreviewEnabled = false
        }
        onLivePreviewConfigChange?.invoke(null)
    }

    DisposableEffect(Unit) {
        onDispose {
            livePreviewEnabled = false
            onLivePreviewConfigChange?.invoke(null)
        }
    }

    LaunchedEffect(livePreviewEnabled, draftConfig) {
        onLivePreviewConfigChange?.invoke(if (livePreviewEnabled) draftConfig else null)
    }

    val selectedCategory = selectedCategoryName?.let { name ->
        ThemeCategory.entries.firstOrNull { it.name == name }
    }
    val polarityFilter = ThemePolarityFilter.entries.firstOrNull { it.name == polarityName }
        ?: ThemePolarityFilter.ALL
    val accessFilter = ThemeAccessFilter.entries.firstOrNull { it.name == accessFilterName }
        ?: ThemeAccessFilter.ALL
    val selectedDominantColor = selectedDominantColorName?.let { name ->
        DominantColorFamily.entries.firstOrNull { it.name == name }
    }

    val hasActiveFilters = searchQuery.isNotBlank() ||
        selectedCategory != null ||
        polarityFilter != ThemePolarityFilter.ALL ||
        favoritesOnly ||
        accessFilter != ThemeAccessFilter.ALL ||
        selectedDominantColor != null ||
        customOnly

    fun clearAllFilters() {
        searchQuery = ""
        selectedCategoryName = null
        polarityName = ThemePolarityFilter.ALL.name
        favoritesOnly = false
        accessFilterName = ThemeAccessFilter.ALL.name
        selectedDominantColorName = null
        customOnly = false
    }

    val activeTheme = remember(activeThemeId, effectiveConfig.customThemes) {
        ThemeCatalog.findOrDefault(activeThemeId, effectiveConfig.customThemes)
    }
    val draftTheme = remember(draftConfig.themeId, draftConfig.customThemes) {
        ThemeCatalog.findOrDefault(draftConfig.themeId, draftConfig.customThemes)
    }
    val recentThemes = remember(recentThemeIds, effectiveConfig.customThemes) {
        recentThemeIds.mapNotNull { id ->
            if (ThemeCatalog.isKnownTheme(id, effectiveConfig.customThemes)) {
                ThemeCatalog.findOrDefault(id, effectiveConfig.customThemes)
            } else {
                null
            }
        }
    }

    val filteredThemes = remember(
        searchQuery,
        selectedCategory,
        polarityFilter,
        favoritesOnly,
        favoriteThemeIds,
        accessFilter,
        userLevel,
        isFullUnlock,
        selectedDominantColor,
        customOnly,
        customSpecs,
    ) {
        ThemeCatalog.filterThemes(
            query = searchQuery,
            category = selectedCategory,
            polarityDark = polarityFilter.darkFlag,
            favoritesOnly = favoritesOnly,
            favoriteIds = favoriteThemeIds,
            accessFilter = accessFilter,
            userLevel = userLevel,
            isFullUnlock = isFullUnlock,
            dominantColor = selectedDominantColor,
            customOnly = customOnly,
            customThemes = customSpecs,
        )
    }

    val studioContent: @Composable () -> Unit = {
        Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = {
                        Column {
                            Text(
                                text = "Theme Studio",
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${filteredThemes.size} of ${allAvailableThemes.size} themes",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.defaultMinSize(
                                minWidth = LucyDimens.MinTouchTarget,
                                minHeight = LucyDimens.MinTouchTarget,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                            )
                        }
                    },
                    actions = {
                        if (onUpdateThemeConfig != null || onSaveCustomTheme != null) {
                            IconButton(
                                onClick = { showCustomizerDialog = true },
                                modifier = Modifier
                                    .defaultMinSize(
                                        minWidth = LucyDimens.MinTouchTarget,
                                        minHeight = LucyDimens.MinTouchTarget,
                                    )
                                    .testTag("top_bar_customize_theme_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = "Customize colours & appearance",
                                )
                            }
                        }
                    },
                )
                LucyHairlineDivider()
            }
        },
        modifier = modifier,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("themes_studio_list"),
            contentPadding = PaddingValues(
                horizontal = LucyDimens.ScreenHorizontal,
                vertical = 8.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                ActiveThemeBannerCard(
                    savedTheme = activeTheme,
                    savedConfig = effectiveConfig,
                    draftTheme = draftTheme,
                    draftConfig = draftConfig,
                    hasPendingDraft = hasPendingDraft,
                    livePreviewEnabled = livePreviewEnabled,
                    statusMessage = studioFeedbackMessage,
                    isFavorite = favoriteThemeIds.contains(activeTheme.id),
                    onToggleFavorite = { onToggleFavorite(activeTheme.id) },
                    onStageAppearanceMode = { nextMode ->
                        studioFeedbackMessage = null
                        draftConfig = draftConfig.copy(appearanceMode = nextMode)
                    },
                    onStageCustomColor = { nextHex ->
                        studioFeedbackMessage = null
                        disableLivePreview()
                        draftConfig = draftConfig.copy(customPrimaryHex = nextHex)
                    },
                    onClearSavedCustomColor = {
                        studioFeedbackMessage = null
                        disableLivePreview()
                        draftConfig = draftConfig.copy(customPrimaryHex = null)
                        onClearCustomColor()
                    },
                    onApplyStudioDraft = {
                        val committed = draftConfig.withRecordedRecent(draftConfig.themeId)
                        if (onUpdateThemeConfig != null) {
                            onUpdateThemeConfig(committed)
                        } else {
                            onSelectTheme(committed.themeId)
                        }
                        draftConfig = committed
                        disableLivePreview()
                        studioFeedbackMessage = "Applied ${draftTheme.name}."
                    },
                    onToggleLivePreview = { enabled ->
                        studioFeedbackMessage = null
                        livePreviewEnabled = enabled
                        if (!enabled) {
                            onLivePreviewConfigChange?.invoke(null)
                        }
                    },
                    onPreview = { previewThemeId = draftTheme.id },
                    onCustomize = if (onUpdateThemeConfig != null || onSaveCustomTheme != null) {
                        { showCustomizerDialog = true }
                    } else {
                        null
                    },
                    onResetDefault = if (onResetDefaultTheme != null) {
                        {
                            disableLivePreview()
                            studioFeedbackMessage = "Restored Classic Lucy."
                            onResetDefaultTheme()
                        }
                    } else {
                        null
                    },
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by name, shade (pink blue), or style") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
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
                        .testTag("themes_search_input"),
                )
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dominant_color_filter_row"),
                ) {
                    items(DominantColorFamily.entries, key = { it.name }) { family ->
                        val selected = selectedDominantColor == family
                        FilterChip(
                            selected = selected,
                            onClick = {
                                disableLivePreview()
                                selectedDominantColorName = if (selected) null else family.name
                            },
                            shape = CircleShape,
                            colors = lucyPillChipColors(),
                            border = null,
                            leadingIcon = { SwatchDot(family.swatch) },
                            label = { Text(family.label) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("dominant_color_chip_${family.name.lowercase(Locale.US)}"),
                        )
                    }
                }
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ThemePolarityFilter.entries.forEach { option ->
                        FilterChip(
                            selected = polarityFilter == option,
                            onClick = { polarityName = option.name },
                            shape = CircleShape,
                            colors = lucyPillChipColors(),
                            border = null,
                            label = { Text(option.label) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("polarity_chip_${option.name.lowercase(Locale.US)}"),
                        )
                    }
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        shape = CircleShape,
                        colors = lucyPillChipColors(),
                        border = null,
                        leadingIcon = {
                            Icon(
                                imageVector = if (favoritesOnly) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = {
                            Text(
                                text = "Favorites (${favoriteThemeIds.size})",
                                style = MaterialTheme.typography.labelLarge.tabular(),
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("themes_favorites_chip"),
                    )
                    if (customSpecs.isNotEmpty()) {
                        FilterChip(
                            selected = customOnly,
                            onClick = { customOnly = !customOnly },
                            shape = CircleShape,
                            colors = lucyPillChipColors(),
                            border = null,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Palette,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = "My Custom (${customSpecs.size})",
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("themes_custom_only_chip"),
                        )
                    }
                    ThemeAccessFilter.entries.forEach { access ->
                        FilterChip(
                            selected = accessFilter == access,
                            onClick = { accessFilterName = access.name },
                            shape = CircleShape,
                            colors = lucyPillChipColors(),
                            border = null,
                            label = { Text(access.label) },
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        )
                    }
                }
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_category_chips"),
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategoryName = null },
                            shape = CircleShape,
                            colors = lucyPillChipColors(),
                            border = null,
                            label = {
                                Text(
                                    text = "All (${allAvailableThemes.size})",
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                )
                            },
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        )
                    }
                    items(ThemeCategory.entries, key = { it.name }) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategoryName = category.name },
                            shape = CircleShape,
                            colors = lucyPillChipColors(),
                            border = null,
                            label = { Text(category.label) },
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        )
                    }
                }
            }

            if (hasActiveFilters) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Showing ${filteredThemes.size} matching themes",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = ::clearAllFilters,
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("themes_clear_filters_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear Filters")
                        }
                    }
                }
            }

            if (recentThemes.isNotEmpty() && !hasActiveFilters) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LucySectionHeader(title = "Recently Used")
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(recentThemes, key = { "recent-${it.id}" }) { theme ->
                                val unlocked = ThemeCatalog.isThemeUnlocked(theme, userLevel, isFullUnlock)
                                RecentThemeMiniCard(
                                    theme = theme,
                                    isActive = theme.id == activeTheme.id,
                                    unlocked = unlocked,
                                    onClick = {
                                        if (unlocked) onSelectTheme(theme.id) else previewThemeId = theme.id
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (filteredThemes.isEmpty()) {
                item {
                    LucyGroupedSection(contentPadding = PaddingValues(24.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "No themes match your filters",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Try clearing search or switching colour, category, mode, or favorites.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = ::clearAllFilters,
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .testTag("themes_empty_reset_filters_button"),
                            ) {
                                Text("Reset Filters")
                            }
                        }
                    }
                }
            } else {
                items(filteredThemes, key = { it.id }) { spec ->
                    val unlocked = ThemeCatalog.isThemeUnlocked(spec, userLevel, isFullUnlock)
                    val isCustomCreated = spec.id.startsWith("custom-")
                    ThemeStudioRowCard(
                        spec = spec,
                        isActive = spec.id == activeTheme.id,
                        isFavorite = favoriteThemeIds.contains(spec.id),
                        unlocked = unlocked,
                        isCustomTheme = isCustomCreated,
                        onApply = {
                            if (unlocked) {
                                disableLivePreview()
                                studioFeedbackMessage = "Applied ${spec.name}."
                                onSelectTheme(spec.id)
                            } else {
                                previewThemeId = spec.id
                            }
                        },
                        onPreview = { previewThemeId = spec.id },
                        onToggleFavorite = { onToggleFavorite(spec.id) },
                        onDeleteCustomTheme = if (isCustomCreated && onDeleteCustomTheme != null) {
                            { onDeleteCustomTheme(spec.id) }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
    }

    if (livePreviewEnabled) {
        LucyTheme(
            themeConfig = draftConfig,
            systemIsDark = systemDark,
            reducedMotion = reducedMotion,
        ) {
            studioContent()
        }
    } else {
        studioContent()
    }

    val previewTarget = previewThemeId?.let {
        ThemeCatalog.findOrDefault(it, effectiveConfig.customThemes)
    }
    if (previewTarget != null) {
        val unlocked = ThemeCatalog.isThemeUnlocked(previewTarget, userLevel, isFullUnlock)
        val initialVariantDark = when (effectiveConfig.appearanceMode) {
            AppearanceMode.LIGHT -> false
            AppearanceMode.DARK -> true
            AppearanceMode.SYSTEM -> previewTarget.isDark
        }
        ThemeLivePreviewDialog(
            theme = previewTarget,
            initialDarkVariant = initialVariantDark,
            isActive = previewTarget.id == activeTheme.id &&
                !effectiveConfig.hasCustomOverrides(),
            isFavorite = favoriteThemeIds.contains(previewTarget.id),
            unlocked = unlocked,
            userLevel = userLevel,
            onToggleFavorite = { onToggleFavorite(previewTarget.id) },
            onLivePreviewVariant = { enabled, darkVariant ->
                if (enabled) {
                    val mode = if (darkVariant) AppearanceMode.DARK else AppearanceMode.LIGHT
                    val previewCfg = effectiveConfig
                        .copy(
                            themeId = previewTarget.id,
                            appearanceMode = mode,
                            customPrimaryHex = null,
                            customAccentHex = null,
                            customBackgroundHex = null,
                            customSurfaceHex = null,
                            colorIntensity = ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY,
                        )
                    onLivePreviewConfigChange?.invoke(previewCfg)
                } else {
                    onLivePreviewConfigChange?.invoke(if (livePreviewEnabled) draftConfig else null)
                }
            },
            onApply = { chosenDarkVariant ->
                if (unlocked) {
                    if (onUpdateThemeConfig != null) {
                        val nextMode = if (chosenDarkVariant) AppearanceMode.DARK else AppearanceMode.LIGHT
                        onUpdateThemeConfig(
                            effectiveConfig
                                .withRecordedRecent(previewTarget.id)
                                .copy(
                                    appearanceMode = if (chosenDarkVariant == previewTarget.isDark &&
                                        effectiveConfig.appearanceMode == AppearanceMode.SYSTEM
                                    ) {
                                        AppearanceMode.SYSTEM
                                    } else {
                                        nextMode
                                    },
                                    customPrimaryHex = null,
                                    customAccentHex = null,
                                    customBackgroundHex = null,
                                    customSurfaceHex = null,
                                    colorIntensity = ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY,
                                ),
                        )
                    } else {
                        onSelectTheme(previewTarget.id)
                    }
                    disableLivePreview()
                    previewThemeId = null
                }
            },
            onDismiss = {
                onLivePreviewConfigChange?.invoke(if (livePreviewEnabled) draftConfig else null)
                previewThemeId = null
            },
        )
    }

    if (showCustomizerDialog) {
        ThemeCustomizerDialog(
            baseConfig = draftConfig,
            systemIsDark = systemDark,
            canSaveCustomTheme = onSaveCustomTheme != null,
            onLivePreviewChange = { previewDraft ->
                if (previewDraft != null) {
                    onLivePreviewConfigChange?.invoke(previewDraft)
                } else {
                    onLivePreviewConfigChange?.invoke(if (livePreviewEnabled) draftConfig else null)
                }
            },
            onApplyConfig = { nextConfig ->
                if (onUpdateThemeConfig != null) {
                    onUpdateThemeConfig(nextConfig)
                } else {
                    onSelectTheme(nextConfig.themeId)
                }
                disableLivePreview()
                showCustomizerDialog = false
            },
            onSaveCustomTheme = { customTheme, applyImmediately ->
                onSaveCustomTheme?.invoke(customTheme)
                if (applyImmediately) {
                    disableLivePreview()
                    showCustomizerDialog = false
                }
            },
            onRestoreDefault = {
                if (onResetDefaultTheme != null) {
                    onResetDefaultTheme()
                } else if (onUpdateThemeConfig != null) {
                    onUpdateThemeConfig(ThemePreferencesConfig.DEFAULT)
                } else {
                    onSelectTheme(ThemeCatalog.DEFAULT_THEME_ID)
                }
                disableLivePreview()
                showCustomizerDialog = false
            },
            onDismiss = {
                onLivePreviewConfigChange?.invoke(if (livePreviewEnabled) draftConfig else null)
                showCustomizerDialog = false
            },
        )
    }
}

private val StudioQuickAccentSwatches = listOf(
    "Soft Pink" to "#E95D8D",
    "Baby Blue" to "#2B9BC8",
    "Mint Green" to "#10B981",
    "Lavender" to "#8B5CF6",
    "Champagne" to "#B08942",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveThemeBannerCard(
    savedTheme: ThemeSpec,
    savedConfig: ThemePreferencesConfig,
    draftTheme: ThemeSpec,
    draftConfig: ThemePreferencesConfig,
    hasPendingDraft: Boolean,
    livePreviewEnabled: Boolean,
    statusMessage: String?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onStageAppearanceMode: (AppearanceMode) -> Unit,
    onStageCustomColor: (String?) -> Unit,
    onClearSavedCustomColor: () -> Unit,
    onApplyStudioDraft: () -> Unit,
    onToggleLivePreview: (Boolean) -> Unit,
    onPreview: () -> Unit,
    onCustomize: (() -> Unit)?,
    onResetDefault: (() -> Unit)?,
) {
    val activeHex = draftConfig.customPrimaryHex
    val hasSavedOrDraftOverrides = activeHex != null ||
        savedConfig.customPrimaryHex != null ||
        draftConfig.customAccentHex != null ||
        draftConfig.customBackgroundHex != null ||
        draftConfig.customSurfaceHex != null ||
        kotlin.math.abs(draftConfig.colorIntensity - ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY) > 0.01f

    LucyHeroSurface(
        accentColor = if (livePreviewEnabled) draftTheme.colorScheme.primary else savedTheme.colorScheme.primary,
        contentPadding = PaddingValues(10.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = LocalLucyTonalColors.current.containerLow,
                ) {
                    Box(modifier = Modifier.padding(4.dp)) {
                        LucyCustomizedMascot(
                            expression = LucyExpression.HAPPY,
                            themeId = if (livePreviewEnabled) draftTheme.id else savedTheme.id,
                            size = 42.dp,
                            allowPreferredMoodOverride = true,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (hasPendingDraft) {
                                "Draft: ${draftTheme.name}"
                            } else {
                                "Active: ${savedTheme.name}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (hasPendingDraft || livePreviewEnabled) {
                            LucyStatusTag(
                                text = if (livePreviewEnabled) "Previewing" else "Unapplied",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                    Text(
                        text = if (hasPendingDraft) {
                            "Saved: ${savedTheme.name} · ${savedConfig.appearanceMode.label}"
                        } else {
                            "${savedTheme.category.label} · ${savedConfig.appearanceMode.label} · ${savedTheme.animation.style.label}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.defaultMinSize(
                        minWidth = LucyDimens.MinTouchTarget,
                        minHeight = LucyDimens.MinTouchTarget,
                    ),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove ${savedTheme.name} from favorites" else "Add ${savedTheme.name} to favorites",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Combined Appearance Mode & Quick Accent Tint strip on one slim scrollable row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppearanceMode.entries.forEach { mode ->
                    FilterChip(
                        selected = draftConfig.appearanceMode == mode,
                        onClick = { onStageAppearanceMode(mode) },
                        shape = CircleShape,
                        colors = lucyPillChipColors(),
                        border = null,
                        label = {
                            Text(
                                text = if (mode == AppearanceMode.SYSTEM) "Auto" else mode.label,
                                maxLines = 1,
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("studio_mode_${mode.storageValue}"),
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
                StudioQuickAccentSwatches.forEach { (label, hex) ->
                    val swatchColor = ThemeColorSearch.parseHexColorOrNull(hex)
                        ?: MaterialTheme.colorScheme.primary
                    val isSelected = activeHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(width = 38.dp, height = LucyDimens.MinTouchTarget)
                            .clip(CircleShape)
                            .clickable { onStageCustomColor(if (isSelected) null else hex) }
                            .semantics { contentDescription = "Quick tint $label" }
                            .testTag("studio_color_${label.lowercase(Locale.US).replace(' ', '_')}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
                if (activeHex != null || savedConfig.customPrimaryHex != null) {
                    TextButton(
                        onClick = onClearSavedCustomColor,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("studio_clear_color_button"),
                    ) {
                        Text("Clear")
                    }
                }
            }

            // Preview / Customize / Apply Theme on a single action row, with Live Preview directly below Apply
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPreview,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("inspect_active_theme_button"),
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preview", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (onCustomize != null) {
                    OutlinedButton(
                        onClick = onCustomize,
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("open_theme_customizer_button"),
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Customize", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Button(
                    onClick = onApplyStudioDraft,
                    enabled = hasPendingDraft || livePreviewEnabled,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("theme_studio_apply_button"),
                ) {
                    Text(
                        text = if (hasPendingDraft) "Apply Theme" else "Applied",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                color = if (livePreviewEnabled) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
                } else {
                    LocalLucyTonalColors.current.containerLow
                },
                border = if (livePreviewEnabled) {
                    BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                    .clip(RoundedCornerShape(LucyDimens.InputRadius))
                    .clickable { onToggleLivePreview(!livePreviewEnabled) }
                    .testTag("theme_studio_live_preview_row"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = "Live Preview",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (livePreviewEnabled) {
                                "Previewing unsaved look — tap Apply Theme to save"
                            } else {
                                "Try staged theme & colour before saving"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Switch(
                        checked = livePreviewEnabled,
                        onCheckedChange = onToggleLivePreview,
                        modifier = Modifier.testTag("theme_studio_live_preview_switch"),
                    )
                }
            }
        }

        if (statusMessage != null) {
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("theme_studio_feedback_text"),
            )
        }

        if (onResetDefault != null && (hasSavedOrDraftOverrides || !savedConfig.isDefault())) {
            TextButton(
                onClick = onResetDefault,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                    .testTag("banner_restore_default_button"),
            ) {
                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Restore Default Theme")
            }
        }
    }
}

@Composable
private fun RecentThemeMiniCard(
    theme: ThemeSpec,
    isActive: Boolean,
    unlocked: Boolean,
    onClick: () -> Unit,
) {
    val isDark = LocalDarkTheme.current
    val tonal = LocalLucyTonalColors.current
    Surface(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(LucyDimens.InputRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(LucyDimens.InputRadius),
        color = tonal.cardElevated,
        shadowElevation = if (isDark) 0.dp else 2.dp,
        border = if (isActive) {
            BorderStroke(1.8.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                ThemePreviewMiniCanvas(
                    theme = theme,
                    modifier = Modifier.fillMaxSize(),
                )
                if (!unlocked) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Locked",
                        tint = theme.colorScheme.onBackground,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(16.dp),
                    )
                }
            }
            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = theme.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isActive) "Active" else theme.category.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ThemeStudioRowCard(
    spec: ThemeSpec,
    isActive: Boolean,
    isFavorite: Boolean,
    unlocked: Boolean,
    isCustomTheme: Boolean = false,
    onApply: () -> Unit,
    onPreview: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDeleteCustomTheme: (() -> Unit)? = null,
) {
    val isDark = LocalDarkTheme.current
    val tonal = LocalLucyTonalColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LucyDimens.SectionRadius))
            .clickable(role = Role.Button, onClick = onPreview)
            .semantics {
                contentDescription = "${spec.name} theme, ${spec.category.label}, ${if (spec.isDark) "dark" else "light"}, ${spec.animation.style.label}"
            }
            .testTag("theme_card_${spec.id}"),
        shape = RoundedCornerShape(LucyDimens.SectionRadius),
        color = tonal.cardElevated,
        shadowElevation = if (isDark) 0.dp else 2.dp,
        border = if (isActive) {
            BorderStroke(1.8.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
            ) {
                ThemePreviewMiniCanvas(
                    theme = spec,
                    modifier = Modifier.fillMaxSize(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = spec.colorScheme.surface.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(LucyDimens.TagRadius),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SwatchDot(spec.colorScheme.primary)
                            SwatchDot(spec.colorScheme.secondary)
                            SwatchDot(spec.colorScheme.background)
                            SwatchDot(spec.colorScheme.surface)
                            Text(
                                text = spec.animation.style.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = spec.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Surface(
                        color = spec.colorScheme.primaryContainer.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(LucyDimens.TagRadius),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            when {
                                isActive -> {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = spec.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = spec.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                isCustomTheme -> {
                                    Text(
                                        text = "Custom",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = spec.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                !unlocked -> {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = spec.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Lvl ${spec.requiredLevel}",
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = spec.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                spec.isPremium -> {
                                    Text(
                                        text = "Unlocked",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = spec.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "Starter",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = spec.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${spec.name} · ${if (spec.isDark) "Dark" else "Light"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${spec.category.label} · ${spec.subtitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (onDeleteCustomTheme != null && !isActive) {
                    IconButton(
                        onClick = onDeleteCustomTheme,
                        modifier = Modifier
                            .defaultMinSize(
                                minWidth = LucyDimens.MinTouchTarget,
                                minHeight = LucyDimens.MinTouchTarget,
                            )
                            .testTag("delete_custom_theme_${spec.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete ${spec.name}",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.defaultMinSize(
                        minWidth = LucyDimens.MinTouchTarget,
                        minHeight = LucyDimens.MinTouchTarget,
                    ),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove ${spec.name} from favorites" else "Favorite ${spec.name}",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (unlocked && !isActive) {
                    OutlinedButton(
                        onClick = onApply,
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Apply")
                    }
                } else {
                    TextButton(
                        onClick = onPreview,
                        modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Preview")
                    }
                }
            }
        }
    }
}

@Composable
private fun SwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape),
    )
}

@Composable
private fun ThemeLivePreviewDialog(
    theme: ThemeSpec,
    initialDarkVariant: Boolean,
    isActive: Boolean,
    isFavorite: Boolean,
    unlocked: Boolean,
    userLevel: Int,
    onToggleFavorite: () -> Unit,
    onLivePreviewVariant: (enabled: Boolean, darkVariant: Boolean) -> Unit = { _, _ -> },
    onApply: (chosenDarkVariant: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var previewDarkVariant by remember(theme.id, initialDarkVariant) {
        mutableStateOf(initialDarkVariant)
    }
    var appWideLivePreview by remember(theme.id) { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            appWideLivePreview = false
            onLivePreviewVariant(false, previewDarkVariant)
        }
    }

    LaunchedEffect(appWideLivePreview, previewDarkVariant) {
        onLivePreviewVariant(appWideLivePreview, previewDarkVariant)
    }

    val previewTheme = remember(theme, previewDarkVariant) {
        if (theme.isDark == previewDarkVariant) {
            theme
        } else {
            ThemePaletteBuilder.adaptSpec(theme, targetIsDark = previewDarkVariant)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalThemeSpec provides previewTheme,
            LocalLucySemanticColors provides previewTheme.semanticColors,
            LocalDarkTheme provides previewTheme.isDark,
        ) {
            MaterialTheme(colorScheme = previewTheme.colorScheme) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .clip(RoundedCornerShape(28.dp))
                        .testTag("theme_live_preview_dialog"),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    tonalElevation = 6.dp,
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        ThemeBackground(
                            particlesEnabled = true,
                            themeOverride = previewTheme,
                            modifier = Modifier.matchParentSize(),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = previewTheme.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = "${previewTheme.category.label} · ${if (previewTheme.isDark) "Dark" else "Light"} · ${previewTheme.animation.style.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = onToggleFavorite,
                                    modifier = Modifier.defaultMinSize(
                                        minWidth = LucyDimens.MinTouchTarget,
                                        minHeight = LucyDimens.MinTouchTarget,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            // Light / Dark variant switcher inside preview
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Preview Variant",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                FilterChip(
                                    selected = !previewDarkVariant,
                                    onClick = { previewDarkVariant = false },
                                    shape = CircleShape,
                                    colors = lucyPillChipColors(),
                                    border = null,
                                    label = { Text("Light") },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("preview_variant_light"),
                                )
                                FilterChip(
                                    selected = previewDarkVariant,
                                    onClick = { previewDarkVariant = true },
                                    shape = CircleShape,
                                    colors = lucyPillChipColors(),
                                    border = null,
                                    label = { Text("Dark") },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("preview_variant_dark"),
                                )
                            }

                            // Representative live Lucy UI components rendered with target theme system
                            ThemePreviewComponentsCard(previewTheme = previewTheme)

                            if (!unlocked) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    shape = RoundedCornerShape(LucyDimens.TileRadius),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Filled.Lock, contentDescription = null)
                                        Text(
                                            text = "Reach Level ${previewTheme.requiredLevel} (currently Level $userLevel) to unlock and apply this theme.",
                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                            .testTag("preview_cancel_button"),
                                    ) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = { onApply(previewDarkVariant) },
                                        enabled = unlocked && (!isActive || previewDarkVariant != initialDarkVariant),
                                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                            .testTag("preview_apply_button"),
                                    ) {
                                        Text(
                                            when {
                                                isActive && previewDarkVariant == initialDarkVariant -> "Active"
                                                !unlocked -> "Level ${previewTheme.requiredLevel}"
                                                else -> "Apply Theme"
                                            },
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { appWideLivePreview = !appWideLivePreview },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Live Preview App",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Switch(
                                        checked = appWideLivePreview,
                                        onCheckedChange = { appWideLivePreview = it },
                                        modifier = Modifier.testTag("preview_dialog_live_preview_switch"),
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
private fun ThemePreviewComponentsCard(
    previewTheme: ThemeSpec,
) {
    val semantic = LocalLucySemanticColors.current
    val tonal = LocalLucyTonalColors.current
    val isDark = LocalDarkTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Dashboard Balance & Transactions card
        Surface(
            color = tonal.cardElevated,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(LucyDimens.SectionRadius),
            shadowElevation = if (isDark) 0.dp else 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LucyCustomizedMascot(
                        expression = LucyExpression.HAPPY,
                        themeId = previewTheme.id,
                        size = 52.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sample Net Balance",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$2,480.00",
                            style = MaterialTheme.typography.titleLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    LucyStatusTag(
                        text = "Lvl 4 · Streak",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                HorizontalDivider(
                    thickness = 0.65.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "+$3,120 Income",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = semantic.income,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "-$640 Expenses",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = semantic.expense,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                LucyAnimatedProgressBar(
                    progress = 0.72f,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LucyStatusTag(
                        text = "Goal 72%",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    LucyStatusTag(
                        text = "Budget Alert",
                        containerColor = semantic.warning.copy(alpha = 0.14f),
                        contentColor = semantic.warning,
                    )
                    LucyStatusTag(
                        text = "Error Sample",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {},
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Quick Add")
                    }
                    OutlinedButton(
                        onClick = {},
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Goals")
                    }
                }
            }
        }

        // Sample Navigation Bar preview strip
        Surface(
            color = tonal.cardElevated,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(LucyDimens.InputRadius),
            shadowElevation = if (isDark) 0.dp else 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                ) {
                    Text(
                        text = "Home",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = "Wallet",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Goals",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Rewards",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeCustomizerDialog(
    baseConfig: ThemePreferencesConfig,
    systemIsDark: Boolean,
    canSaveCustomTheme: Boolean,
    onApplyConfig: (ThemePreferencesConfig) -> Unit,
    onSaveCustomTheme: (UserCustomTheme, applyImmediately: Boolean) -> Unit,
    onRestoreDefault: () -> Unit,
    onDismiss: () -> Unit,
    onLivePreviewChange: (ThemePreferencesConfig?) -> Unit = {},
) {
    var draftModeName by rememberSaveable { mutableStateOf(baseConfig.appearanceMode.name) }
    var draftPrimaryHex by rememberSaveable { mutableStateOf(baseConfig.customPrimaryHex) }
    var draftAccentHex by rememberSaveable { mutableStateOf(baseConfig.customAccentHex) }
    var draftBackgroundHex by rememberSaveable { mutableStateOf(baseConfig.customBackgroundHex) }
    var draftSurfaceHex by rememberSaveable { mutableStateOf(baseConfig.customSurfaceHex) }
    var draftIntensity by rememberSaveable { mutableFloatStateOf(baseConfig.colorIntensity) }
    var draftParticles by rememberSaveable { mutableStateOf(baseConfig.particlesEnabled) }
    var customThemeName by rememberSaveable { mutableStateOf("") }
    var customizerLivePreviewEnabled by remember { mutableStateOf(false) }

    val draftMode = AppearanceMode.entries.firstOrNull { it.name == draftModeName } ?: AppearanceMode.SYSTEM
    val draftConfig = remember(
        baseConfig,
        draftMode,
        draftPrimaryHex,
        draftAccentHex,
        draftBackgroundHex,
        draftSurfaceHex,
        draftIntensity,
        draftParticles,
    ) {
        baseConfig.copy(
            appearanceMode = draftMode,
            customPrimaryHex = draftPrimaryHex,
            customAccentHex = draftAccentHex,
            customBackgroundHex = draftBackgroundHex,
            customSurfaceHex = draftSurfaceHex,
            colorIntensity = draftIntensity,
            particlesEnabled = draftParticles,
        )
    }
    val previewSpec = remember(draftConfig, systemIsDark) {
        ThemeCatalog.resolveEffectiveTheme(draftConfig, systemIsDark = systemIsDark)
    }

    DisposableEffect(Unit) {
        onDispose {
            customizerLivePreviewEnabled = false
            onLivePreviewChange(null)
        }
    }

    LaunchedEffect(customizerLivePreviewEnabled, draftConfig) {
        onLivePreviewChange(if (customizerLivePreviewEnabled) draftConfig else null)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 760.dp)
                .clip(RoundedCornerShape(28.dp))
                .testTag("theme_customizer_dialog"),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Customize Theme",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Real-time contrast protection keeps every text readable.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(
                            minWidth = LucyDimens.MinTouchTarget,
                            minHeight = LucyDimens.MinTouchTarget,
                        ),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close customizer")
                    }
                }

                // Live interactive preview wrapped inside resolved draft theme
                LucyTheme(themeConfig = draftConfig, systemIsDark = systemIsDark, reducedMotion = true) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(LucyDimens.SectionRadius),
                        shadowElevation = if (systemIsDark) 0.dp else 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customizer_live_preview"),
                    ) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            ThemePreviewComponentsCard(previewTheme = previewSpec)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Appearance Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppearanceMode.entries.forEach { mode ->
                            FilterChip(
                                selected = draftMode == mode,
                                onClick = { draftModeName = mode.name },
                                shape = CircleShape,
                                colors = lucyPillChipColors(),
                                border = null,
                                label = { Text(mode.label) },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .testTag("customizer_mode_${mode.storageValue}"),
                            )
                        }
                    }

                    LucyHairlineDivider()

                    ThemeRoleSwatchPicker(
                        title = "Primary Colour",
                        selectedHex = draftPrimaryHex,
                        options = AccentSwatchOptions,
                        roleTagPrefix = "customizer_primary",
                        onSelectHex = {
                            customizerLivePreviewEnabled = false
                            draftPrimaryHex = it
                        },
                    )

                    ThemeRoleSwatchPicker(
                        title = "Accent Colour",
                        selectedHex = draftAccentHex,
                        options = AccentSwatchOptions,
                        roleTagPrefix = "customizer_accent",
                        onSelectHex = {
                            customizerLivePreviewEnabled = false
                            draftAccentHex = it
                        },
                    )

                    ThemeRoleSwatchPicker(
                        title = "Background Tone",
                        selectedHex = draftBackgroundHex,
                        options = BackgroundSwatchOptions,
                        roleTagPrefix = "customizer_bg",
                        onSelectHex = {
                            customizerLivePreviewEnabled = false
                            draftBackgroundHex = it
                        },
                    )

                    ThemeRoleSwatchPicker(
                        title = "Surface Tone",
                        selectedHex = draftSurfaceHex,
                        options = SurfaceSwatchOptions,
                        roleTagPrefix = "customizer_surface",
                        onSelectHex = {
                            customizerLivePreviewEnabled = false
                            draftSurfaceHex = it
                        },
                    )

                    LucyHairlineDivider()

                    ThemeIntensityControl(
                        intensity = draftIntensity,
                        onIntensityChange = { draftIntensity = it },
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .clickable { draftParticles = !draftParticles },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Ambient Particles",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Switch(
                            checked = draftParticles,
                            onCheckedChange = { draftParticles = it },
                            modifier = Modifier.testTag("customizer_particles_switch"),
                        )
                    }

                    if (canSaveCustomTheme) {
                        LucyHairlineDivider()
                        Text(
                            text = "Save as Reusable Custom Theme",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OutlinedTextField(
                            value = customThemeName,
                            onValueChange = { customThemeName = it.take(UserCustomTheme.MAX_NAME_LENGTH) },
                            label = { Text("Custom theme name") },
                            placeholder = { Text("e.g., Sunset Velvet") },
                            singleLine = true,
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            colors = lucyTonalFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_theme_name_input"),
                        )
                        OutlinedButton(
                            onClick = {
                                val resolvedName = customThemeName.trim().ifEmpty { "My Custom Theme" }
                                val primaryHex = draftPrimaryHex
                                    ?: ThemeColorSearch.toHexString(previewSpec.colorScheme.primary)
                                val accentHex = draftAccentHex
                                    ?: ThemeColorSearch.toHexString(previewSpec.colorScheme.secondary)
                                val slug = resolvedName.lowercase(Locale.US)
                                    .replace(Regex("""[^a-z0-9]+"""), "-")
                                    .trim('-')
                                    .ifEmpty { "custom" }
                                val created = UserCustomTheme(
                                    id = "custom-$slug-${System.currentTimeMillis() % 100000}",
                                    name = resolvedName,
                                    isDarkDefault = previewSpec.isDark,
                                    primaryHex = primaryHex,
                                    accentHex = accentHex,
                                    backgroundHex = draftBackgroundHex,
                                    surfaceHex = draftSurfaceHex,
                                    colorIntensity = draftIntensity,
                                    animationStyleName = previewSpec.animation.style.name,
                                    particleStyleName = previewSpec.particles.style.name,
                                )
                                customizerLivePreviewEnabled = false
                                onLivePreviewChange(null)
                                onSaveCustomTheme(created, true)
                            },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("save_custom_theme_button"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save & Apply Custom Theme")
                        }
                    }
                }

                LucyHairlineDivider()

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            onClick = {
                                customizerLivePreviewEnabled = false
                                onLivePreviewChange(null)
                                onRestoreDefault()
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("customizer_restore_default_button"),
                        ) {
                            Text("Restore Default")
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                customizerLivePreviewEnabled = false
                                onLivePreviewChange(null)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("customizer_cancel_button"),
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                customizerLivePreviewEnabled = false
                                onLivePreviewChange(null)
                                onApplyConfig(draftConfig)
                            },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("customizer_apply_button"),
                        ) {
                            Text("Apply")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { customizerLivePreviewEnabled = !customizerLivePreviewEnabled },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Live Preview",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Switch(
                            checked = customizerLivePreviewEnabled,
                            onCheckedChange = { customizerLivePreviewEnabled = it },
                            modifier = Modifier.testTag("customizer_live_preview_switch"),
                        )
                    }
                }
            }
        }
    }
}

