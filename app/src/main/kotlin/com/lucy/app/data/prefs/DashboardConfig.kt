package com.lucy.app.data.prefs

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class DashboardWidgetSize(
    val storageKey: String,
    val label: String,
) {
    COMPACT("compact", "Compact"),
    MEDIUM("medium", "Medium"),
    EXPANDED("expanded", "Expanded");

    companion object {
        fun fromStorageOrNull(raw: String?): DashboardWidgetSize? {
            val cleaned = raw?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.storageKey == cleaned }
        }
    }
}

enum class DashboardWidgetStyle(
    val storageKey: String,
    val label: String,
) {
    STANDARD("standard", "Standard"),
    COMPACT_STRIP("compact_strip", "Minimal"),
    CARDS("cards", "Cards"),
    SPLIT("split", "Split"),
    DETAILED("detailed", "Detailed"),
    DONUT_CHART("donut_chart", "Donut Chart"),
    BAR_LIST("bar_list", "Category Bars"),
    CHART_AND_GOALS("chart_and_goals", "Chart & Goals"),
    ACTIVITY_LIST("activity_list", "Goal Activity");

    companion object {
        fun fromStorageOrNull(raw: String?): DashboardWidgetStyle? {
            val cleaned = raw?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.storageKey == cleaned }
        }
    }
}

enum class DashboardSpacing(
    val storageKey: String,
    val label: String,
    val itemGapDp: Int,
    val screenPaddingDp: Int,
) {
    COMPACT("compact", "Compact", itemGapDp = 8, screenPaddingDp = 12),
    STANDARD("standard", "Standard", itemGapDp = 14, screenPaddingDp = 16),
    COMFORTABLE("comfortable", "Comfortable", itemGapDp = 20, screenPaddingDp = 20);

    companion object {
        fun fromStorageOrDefault(raw: String?): DashboardSpacing {
            val cleaned = raw?.trim()?.lowercase() ?: return STANDARD
            return entries.firstOrNull { it.storageKey == cleaned } ?: STANDARD
        }
    }
}

enum class DashboardLayoutMode(
    val storageKey: String,
    val label: String,
    val description: String,
) {
    SINGLE_COLUMN(
        storageKey = "single_column",
        label = "Single Column",
        description = "Full-width widgets stacked vertically",
    ),
    ADAPTIVE_TWO_COLUMN(
        storageKey = "adaptive_grid",
        label = "Two-Column Grid",
        description = "Pairs compact and medium widgets side-by-side on wide screens",
    );

    companion object {
        fun fromStorageOrDefault(raw: String?): DashboardLayoutMode {
            val cleaned = raw?.trim()?.lowercase() ?: return SINGLE_COLUMN
            return entries.firstOrNull { it.storageKey == cleaned } ?: SINGLE_COLUMN
        }
    }
}

enum class DashboardWidgetId(
    val storageKey: String,
    val title: String,
    val description: String,
    val supportedSizes: List<DashboardWidgetSize>,
    val defaultSize: DashboardWidgetSize,
    val supportedStyles: List<DashboardWidgetStyle>,
    val defaultStyle: DashboardWidgetStyle,
) {
    LUCY_COMPANION(
        storageKey = "lucy_companion",
        title = "Lucy Companion",
        description = "Time-of-day greeting, date, and live insight based on your ledger.",
        supportedSizes = listOf(DashboardWidgetSize.COMPACT, DashboardWidgetSize.MEDIUM),
        defaultSize = DashboardWidgetSize.MEDIUM,
        supportedStyles = listOf(DashboardWidgetStyle.STANDARD, DashboardWidgetStyle.COMPACT_STRIP),
        defaultStyle = DashboardWidgetStyle.STANDARD,
    ),
    QUICK_ACTIONS(
        storageKey = "quick_actions",
        title = "Quick Actions",
        description = "One-tap shortcuts to log entries, open goals, themes, or insights.",
        supportedSizes = listOf(DashboardWidgetSize.COMPACT, DashboardWidgetSize.MEDIUM),
        defaultSize = DashboardWidgetSize.COMPACT,
        supportedStyles = listOf(DashboardWidgetStyle.STANDARD, DashboardWidgetStyle.CARDS),
        defaultStyle = DashboardWidgetStyle.STANDARD,
    ),
    GAMIFICATION_PROGRESS(
        storageKey = "gamification_progress",
        title = "Streak, Coins & XP",
        description = "Daily check-in streak, coin balance, level XP progress, and daily claim.",
        supportedSizes = listOf(
            DashboardWidgetSize.COMPACT,
            DashboardWidgetSize.MEDIUM,
            DashboardWidgetSize.EXPANDED,
        ),
        defaultSize = DashboardWidgetSize.MEDIUM,
        supportedStyles = listOf(DashboardWidgetStyle.STANDARD, DashboardWidgetStyle.COMPACT_STRIP),
        defaultStyle = DashboardWidgetStyle.STANDARD,
    ),
    SAVINGS_GOALS(
        storageKey = "savings_goals",
        title = "Savings Goals",
        description = "Total saved across active goals, upcoming deadlines, and goal progress.",
        supportedSizes = listOf(
            DashboardWidgetSize.COMPACT,
            DashboardWidgetSize.MEDIUM,
            DashboardWidgetSize.EXPANDED,
        ),
        defaultSize = DashboardWidgetSize.EXPANDED,
        supportedStyles = listOf(DashboardWidgetStyle.STANDARD, DashboardWidgetStyle.CARDS),
        defaultStyle = DashboardWidgetStyle.STANDARD,
    ),
    ACCOUNT_BALANCE(
        storageKey = "account_balance",
        title = "Account Balance",
        description = "Spendable balance, net cashflow, and virtual savings envelope overview.",
        supportedSizes = listOf(
            DashboardWidgetSize.COMPACT,
            DashboardWidgetSize.MEDIUM,
            DashboardWidgetSize.EXPANDED,
        ),
        defaultSize = DashboardWidgetSize.MEDIUM,
        supportedStyles = listOf(DashboardWidgetStyle.STANDARD, DashboardWidgetStyle.SPLIT),
        defaultStyle = DashboardWidgetStyle.STANDARD,
    ),
    INCOME_OVERVIEW(
        storageKey = "income_overview",
        title = "Income Overview",
        description = "This month's income, recorded totals, and monthly savings rate.",
        supportedSizes = listOf(
            DashboardWidgetSize.COMPACT,
            DashboardWidgetSize.MEDIUM,
            DashboardWidgetSize.EXPANDED,
        ),
        defaultSize = DashboardWidgetSize.MEDIUM,
        supportedStyles = listOf(DashboardWidgetStyle.STANDARD, DashboardWidgetStyle.DETAILED),
        defaultStyle = DashboardWidgetStyle.STANDARD,
    ),
    EXPENSE_OVERVIEW(
        storageKey = "expense_overview",
        title = "Expense Overview",
        description = "This month's spending, daily average spend, and top expense category.",
        supportedSizes = listOf(
            DashboardWidgetSize.COMPACT,
            DashboardWidgetSize.MEDIUM,
            DashboardWidgetSize.EXPANDED,
        ),
        defaultSize = DashboardWidgetSize.MEDIUM,
        supportedStyles = listOf(DashboardWidgetStyle.STANDARD, DashboardWidgetStyle.DETAILED),
        defaultStyle = DashboardWidgetStyle.STANDARD,
    ),
    SPENDING_CATEGORIES(
        storageKey = "spending_categories",
        title = "Spending Categories",
        description = "Monthly expense breakdown across categories as donut chart or ranked bars.",
        supportedSizes = listOf(
            DashboardWidgetSize.COMPACT,
            DashboardWidgetSize.MEDIUM,
            DashboardWidgetSize.EXPANDED,
        ),
        defaultSize = DashboardWidgetSize.MEDIUM,
        supportedStyles = listOf(DashboardWidgetStyle.DONUT_CHART, DashboardWidgetStyle.BAR_LIST),
        defaultStyle = DashboardWidgetStyle.DONUT_CHART,
    ),
    FINANCIAL_ACTIVITY(
        storageKey = "financial_activity",
        title = "Financial Activity",
        description = "7-day cashflow chart and recent savings goal ledger contributions.",
        supportedSizes = listOf(
            DashboardWidgetSize.COMPACT,
            DashboardWidgetSize.MEDIUM,
            DashboardWidgetSize.EXPANDED,
        ),
        defaultSize = DashboardWidgetSize.MEDIUM,
        supportedStyles = listOf(DashboardWidgetStyle.CHART_AND_GOALS, DashboardWidgetStyle.ACTIVITY_LIST),
        defaultStyle = DashboardWidgetStyle.ACTIVITY_LIST,
    ),
    RECENT_TRANSACTIONS(
        storageKey = "recent_transactions",
        title = "Recent Transactions",
        description = "Latest income and expense records with quick tap-to-edit.",
        supportedSizes = listOf(
            DashboardWidgetSize.COMPACT,
            DashboardWidgetSize.MEDIUM,
            DashboardWidgetSize.EXPANDED,
        ),
        defaultSize = DashboardWidgetSize.MEDIUM,
        supportedStyles = listOf(DashboardWidgetStyle.STANDARD, DashboardWidgetStyle.DETAILED),
        defaultStyle = DashboardWidgetStyle.STANDARD,
    );

    fun sanitizeSize(candidate: DashboardWidgetSize?): DashboardWidgetSize =
        if (candidate != null && candidate in supportedSizes) candidate else defaultSize

    fun sanitizeStyle(candidate: DashboardWidgetStyle?): DashboardWidgetStyle =
        if (candidate != null && candidate in supportedStyles) candidate else defaultStyle

    companion object {
        fun fromStorageOrNull(raw: String?): DashboardWidgetId? {
            val cleaned = raw?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.storageKey == cleaned }
        }
    }
}

data class DashboardWidgetPlacement(
    val id: DashboardWidgetId,
    val size: DashboardWidgetSize = id.defaultSize,
    val style: DashboardWidgetStyle = id.defaultStyle,
) {
    init {
        require(size in id.supportedSizes) {
            "Widget ${id.storageKey} does not support size $size."
        }
        require(style in id.supportedStyles) {
            "Widget ${id.storageKey} does not support style $style."
        }
    }
}

data class DashboardPreferencesConfig(
    val widgets: List<DashboardWidgetPlacement> = DEFAULT_WIDGETS,
    val spacing: DashboardSpacing = DashboardSpacing.STANDARD,
    val layoutMode: DashboardLayoutMode = DashboardLayoutMode.SINGLE_COLUMN,
) {
    init {
        require(widgets.map { it.id }.toSet().size == widgets.size) {
            "Dashboard widgets must not contain duplicate widget IDs."
        }
    }

    fun contains(id: DashboardWidgetId): Boolean = widgets.any { it.id == id }

    fun availableToAdd(): List<DashboardWidgetId> {
        val placed = widgets.mapTo(mutableSetOf()) { it.id }
        return DashboardWidgetId.entries.filter { it !in placed }
    }

    fun canMoveUp(id: DashboardWidgetId): Boolean =
        widgets.indexOfFirst { it.id == id } > 0

    fun canMoveDown(id: DashboardWidgetId): Boolean {
        val idx = widgets.indexOfFirst { it.id == id }
        return idx in 0 until widgets.lastIndex
    }

    fun addWidget(id: DashboardWidgetId): DashboardPreferencesConfig {
        if (contains(id)) return this
        return sanitized(
            widgets = widgets + DashboardWidgetPlacement(
                id = id,
                size = id.defaultSize,
                style = id.defaultStyle,
            ),
            spacing = spacing,
            layoutMode = layoutMode,
        )
    }

    fun removeWidget(id: DashboardWidgetId): DashboardPreferencesConfig {
        if (!contains(id)) return this
        return sanitized(
            widgets = widgets.filterNot { it.id == id },
            spacing = spacing,
            layoutMode = layoutMode,
        )
    }

    fun moveWidget(fromIndex: Int, toIndex: Int): DashboardPreferencesConfig {
        if (fromIndex !in widgets.indices || toIndex !in widgets.indices || fromIndex == toIndex) {
            return this
        }
        val mutable = widgets.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return sanitized(widgets = mutable, spacing = spacing, layoutMode = layoutMode)
    }

    fun moveWidgetBy(id: DashboardWidgetId, delta: Int): DashboardPreferencesConfig {
        val from = widgets.indexOfFirst { it.id == id }
        if (from < 0) return this
        val target = (from + delta).coerceIn(0, widgets.lastIndex)
        return moveWidget(from, target)
    }

    fun resizeWidget(
        id: DashboardWidgetId,
        newSize: DashboardWidgetSize,
    ): DashboardPreferencesConfig {
        if (newSize !in id.supportedSizes) return this
        var changed = false
        val updated = widgets.map { item ->
            if (item.id == id && item.size != newSize) {
                changed = true
                item.copy(size = newSize)
            } else {
                item
            }
        }
        return if (!changed) this else sanitized(widgets = updated, spacing = spacing, layoutMode = layoutMode)
    }

    fun setWidgetStyle(
        id: DashboardWidgetId,
        newStyle: DashboardWidgetStyle,
    ): DashboardPreferencesConfig {
        if (newStyle !in id.supportedStyles) return this
        var changed = false
        val updated = widgets.map { item ->
            if (item.id == id && item.style != newStyle) {
                changed = true
                item.copy(style = newStyle)
            } else {
                item
            }
        }
        return if (!changed) this else sanitized(widgets = updated, spacing = spacing, layoutMode = layoutMode)
    }

    fun withSpacing(newSpacing: DashboardSpacing): DashboardPreferencesConfig =
        if (spacing == newSpacing) this else copy(spacing = newSpacing)

    fun withLayoutMode(newMode: DashboardLayoutMode): DashboardPreferencesConfig =
        if (layoutMode == newMode) this else copy(layoutMode = newMode)

    fun isDefault(): Boolean = this == DEFAULT

    companion object {
        val DEFAULT_WIDGETS: List<DashboardWidgetPlacement> = listOf(
            DashboardWidgetPlacement(
                id = DashboardWidgetId.LUCY_COMPANION,
                size = DashboardWidgetSize.MEDIUM,
                style = DashboardWidgetStyle.STANDARD,
            ),
            DashboardWidgetPlacement(
                id = DashboardWidgetId.QUICK_ACTIONS,
                size = DashboardWidgetSize.COMPACT,
                style = DashboardWidgetStyle.STANDARD,
            ),
            DashboardWidgetPlacement(
                id = DashboardWidgetId.GAMIFICATION_PROGRESS,
                size = DashboardWidgetSize.MEDIUM,
                style = DashboardWidgetStyle.STANDARD,
            ),
            DashboardWidgetPlacement(
                id = DashboardWidgetId.SAVINGS_GOALS,
                size = DashboardWidgetSize.EXPANDED,
                style = DashboardWidgetStyle.STANDARD,
            ),
            DashboardWidgetPlacement(
                id = DashboardWidgetId.ACCOUNT_BALANCE,
                size = DashboardWidgetSize.MEDIUM,
                style = DashboardWidgetStyle.STANDARD,
            ),
            DashboardWidgetPlacement(
                id = DashboardWidgetId.FINANCIAL_ACTIVITY,
                size = DashboardWidgetSize.MEDIUM,
                style = DashboardWidgetStyle.ACTIVITY_LIST,
            ),
            DashboardWidgetPlacement(
                id = DashboardWidgetId.RECENT_TRANSACTIONS,
                size = DashboardWidgetSize.MEDIUM,
                style = DashboardWidgetStyle.STANDARD,
            ),
        )

        val DEFAULT: DashboardPreferencesConfig = DashboardPreferencesConfig(
            widgets = DEFAULT_WIDGETS,
            spacing = DashboardSpacing.STANDARD,
            layoutMode = DashboardLayoutMode.SINGLE_COLUMN,
        )

        fun sanitized(
            widgets: List<DashboardWidgetPlacement>,
            spacing: DashboardSpacing = DashboardSpacing.STANDARD,
            layoutMode: DashboardLayoutMode = DashboardLayoutMode.SINGLE_COLUMN,
        ): DashboardPreferencesConfig {
            val seen = mutableSetOf<DashboardWidgetId>()
            val cleaned = buildList {
                widgets.forEach { placement ->
                    if (seen.add(placement.id)) {
                        add(
                            DashboardWidgetPlacement(
                                id = placement.id,
                                size = placement.id.sanitizeSize(placement.size),
                                style = placement.id.sanitizeStyle(placement.style),
                            ),
                        )
                    }
                }
            }
            return DashboardPreferencesConfig(
                widgets = cleaned,
                spacing = spacing,
                layoutMode = layoutMode,
            )
        }
    }
}

@Serializable
private data class DashboardWidgetPayload(
    val id: String = "",
    val size: String? = null,
    val style: String? = null,
)

@Serializable
private data class DashboardConfigPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val widgets: List<DashboardWidgetPayload> = emptyList(),
    val spacing: String = DashboardSpacing.STANDARD.storageKey,
    val layoutMode: String = DashboardLayoutMode.SINGLE_COLUMN.storageKey,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
private data class ScopedDashboardConfigsPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val accounts: Map<String, DashboardConfigPayload> = emptyMap(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object DashboardConfigCodec {
    private const val CURRENT_SCHEMA_VERSION = 1
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    fun encode(config: DashboardPreferencesConfig): String {
        return json.encodeToString(toPayload(config))
    }

    fun decodeOrDefault(raw: String?): DashboardPreferencesConfig {
        if (raw.isNullOrBlank()) return DashboardPreferencesConfig.DEFAULT
        val payload = runCatching {
            json.decodeFromString(DashboardConfigPayload.serializer(), raw)
        }.getOrNull() ?: return DashboardPreferencesConfig.DEFAULT

        return decodePayloadOrDefault(payload)
    }

    fun encodeAccountMap(configs: Map<String, DashboardPreferencesConfig>): String {
        val cleanAccounts = configs.entries
            .mapNotNull { (uid, config) ->
                val cleanUid = uid.trim()
                if (cleanUid.isEmpty()) {
                    null
                } else {
                    cleanUid to toPayload(config)
                }
            }
            .toMap()
        return json.encodeToString(
            ScopedDashboardConfigsPayload(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                accounts = cleanAccounts,
            ),
        )
    }

    fun decodeAccountMap(raw: String?): Map<String, DashboardPreferencesConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        val payload = runCatching {
            json.decodeFromString(ScopedDashboardConfigsPayload.serializer(), raw)
        }.getOrNull() ?: return emptyMap()

        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return emptyMap()
        }

        return payload.accounts.entries
            .mapNotNull { (uid, entryPayload) ->
                val cleanUid = uid.trim()
                if (cleanUid.isEmpty()) {
                    null
                } else {
                    cleanUid to decodePayloadOrDefault(entryPayload)
                }
            }
            .toMap()
    }

    private fun toPayload(config: DashboardPreferencesConfig): DashboardConfigPayload {
        val safe = DashboardPreferencesConfig.sanitized(
            widgets = config.widgets,
            spacing = config.spacing,
            layoutMode = config.layoutMode,
        )
        return DashboardConfigPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            widgets = safe.widgets.map {
                DashboardWidgetPayload(
                    id = it.id.storageKey,
                    size = it.size.storageKey,
                    style = it.style.storageKey,
                )
            },
            spacing = safe.spacing.storageKey,
            layoutMode = safe.layoutMode.storageKey,
        )
    }

    private fun decodePayloadOrDefault(payload: DashboardConfigPayload): DashboardPreferencesConfig {
        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return DashboardPreferencesConfig.DEFAULT
        }
        val spacing = DashboardSpacing.fromStorageOrDefault(payload.spacing)
        val layoutMode = DashboardLayoutMode.fromStorageOrDefault(payload.layoutMode)

        if (payload.widgets.isEmpty()) {
            return DashboardPreferencesConfig(
                widgets = emptyList(),
                spacing = spacing,
                layoutMode = layoutMode,
            )
        }

        val seen = mutableSetOf<DashboardWidgetId>()
        val decodedWidgets = payload.widgets.mapNotNull { rawItem ->
            val widgetId = DashboardWidgetId.fromStorageOrNull(rawItem.id) ?: return@mapNotNull null
            if (!seen.add(widgetId)) return@mapNotNull null
            DashboardWidgetPlacement(
                id = widgetId,
                size = widgetId.sanitizeSize(DashboardWidgetSize.fromStorageOrNull(rawItem.size)),
                style = widgetId.sanitizeStyle(DashboardWidgetStyle.fromStorageOrNull(rawItem.style)),
            )
        }

        // If a non-empty config contained only unknown/obsolete widget IDs, fall back safely to DEFAULT.
        if (decodedWidgets.isEmpty()) {
            return DashboardPreferencesConfig.DEFAULT
        }

        return DashboardPreferencesConfig.sanitized(
            widgets = decodedWidgets,
            spacing = spacing,
            layoutMode = layoutMode,
        )
    }
}
