package com.lucy.app.data.prefs

import com.lucy.app.ui.home.buildDashboardRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardConfigTest {

    @Test
    fun defaultConfigurationContainsGenuineDefaultLayoutAndSupportsAddingRemainingWidgets() {
        val defaultConfig = DashboardPreferencesConfig.DEFAULT
        assertTrue(defaultConfig.isDefault())
        assertEquals(7, defaultConfig.widgets.size)
        assertEquals(DashboardSpacing.STANDARD, defaultConfig.spacing)
        assertEquals(DashboardLayoutMode.SINGLE_COLUMN, defaultConfig.layoutMode)

        val remaining = defaultConfig.availableToAdd()
        assertEquals(
            listOf(
                DashboardWidgetId.INCOME_OVERVIEW,
                DashboardWidgetId.EXPENSE_OVERVIEW,
                DashboardWidgetId.SPENDING_CATEGORIES,
            ),
            remaining,
        )

        var updated = defaultConfig
        remaining.forEach { updated = updated.addWidget(it) }
        assertEquals(DashboardWidgetId.entries.size, updated.widgets.size)
        assertTrue(updated.availableToAdd().isEmpty())

        // Adding an already-present widget is idempotent and does not duplicate
        val afterDuplicateAdd = updated.addWidget(DashboardWidgetId.INCOME_OVERVIEW)
        assertEquals(updated, afterDuplicateAdd)
    }

    @Test
    fun removingReorderingResizingAndRestylingRespectWidgetConstraints() {
        var config = DashboardPreferencesConfig.DEFAULT
            .addWidget(DashboardWidgetId.INCOME_OVERVIEW)

        // Move INCOME_OVERVIEW up by 1 and test boundary helpers
        val incomeIndexBefore = config.widgets.indexOfFirst { it.id == DashboardWidgetId.INCOME_OVERVIEW }
        assertEquals(7, incomeIndexBefore)
        assertFalse(config.canMoveUp(DashboardWidgetId.LUCY_COMPANION))
        assertFalse(config.canMoveDown(DashboardWidgetId.INCOME_OVERVIEW))
        assertTrue(config.canMoveUp(DashboardWidgetId.INCOME_OVERVIEW))

        config = config.moveWidgetBy(DashboardWidgetId.INCOME_OVERVIEW, -2)
        assertEquals(5, config.widgets.indexOfFirst { it.id == DashboardWidgetId.INCOME_OVERVIEW })

        // Resize supported widget (INCOME_OVERVIEW supports EXPANDED)
        config = config.resizeWidget(DashboardWidgetId.INCOME_OVERVIEW, DashboardWidgetSize.EXPANDED)
        assertEquals(
            DashboardWidgetSize.EXPANDED,
            config.widgets.first { it.id == DashboardWidgetId.INCOME_OVERVIEW }.size,
        )

        // Attempt unsupported EXPANDED resize on LUCY_COMPANION / QUICK_ACTIONS -> safely ignored
        val beforeInvalidResize = config
        config = config.resizeWidget(DashboardWidgetId.LUCY_COMPANION, DashboardWidgetSize.EXPANDED)
        config = config.resizeWidget(DashboardWidgetId.QUICK_ACTIONS, DashboardWidgetSize.EXPANDED)
        assertEquals(beforeInvalidResize, config)

        // Style changes work when supported and ignore unsupported styles
        config = config.setWidgetStyle(DashboardWidgetId.INCOME_OVERVIEW, DashboardWidgetStyle.DETAILED)
        assertEquals(
            DashboardWidgetStyle.DETAILED,
            config.widgets.first { it.id == DashboardWidgetId.INCOME_OVERVIEW }.style,
        )
        val afterUnsupportedStyle = config.setWidgetStyle(
            DashboardWidgetId.INCOME_OVERVIEW,
            DashboardWidgetStyle.DONUT_CHART,
        )
        assertEquals(config, afterUnsupportedStyle)

        // Removing all widgets produces an explicit valid empty dashboard
        var empty = config
        DashboardWidgetId.entries.forEach { empty = empty.removeWidget(it) }
        assertTrue(empty.widgets.isEmpty())
        assertEquals(DashboardWidgetId.entries.size, empty.availableToAdd().size)
    }

    @Test
    fun spacingAndTwoColumnLayoutPairEligibleWidgetsOnWideScreensOnly() {
        val widgets = listOf(
            DashboardWidgetPlacement(DashboardWidgetId.LUCY_COMPANION, DashboardWidgetSize.COMPACT),
            DashboardWidgetPlacement(DashboardWidgetId.QUICK_ACTIONS, DashboardWidgetSize.COMPACT),
            DashboardWidgetPlacement(DashboardWidgetId.ACCOUNT_BALANCE, DashboardWidgetSize.MEDIUM),
            DashboardWidgetPlacement(DashboardWidgetId.INCOME_OVERVIEW, DashboardWidgetSize.MEDIUM),
            DashboardWidgetPlacement(DashboardWidgetId.SAVINGS_GOALS, DashboardWidgetSize.EXPANDED),
            DashboardWidgetPlacement(DashboardWidgetId.EXPENSE_OVERVIEW, DashboardWidgetSize.COMPACT),
        )

        val wideRows = buildDashboardRows(
            widgets = widgets,
            layoutMode = DashboardLayoutMode.ADAPTIVE_TWO_COLUMN,
            isWideViewport = true,
        )
        // LUCY_COMPANION stays alone before QUICK_ACTIONS (QUICK_ACTIONS never pairs)
        // ACCOUNT_BALANCE + INCOME_OVERVIEW pair together
        // SAVINGS_GOALS (EXPANDED) spans full row
        // EXPENSE_OVERVIEW finishes as a 1-item row
        assertEquals(5, wideRows.size)
        assertEquals(listOf(DashboardWidgetId.LUCY_COMPANION), wideRows[0].map { it.id })
        assertEquals(listOf(DashboardWidgetId.QUICK_ACTIONS), wideRows[1].map { it.id })
        assertEquals(
            listOf(DashboardWidgetId.ACCOUNT_BALANCE, DashboardWidgetId.INCOME_OVERVIEW),
            wideRows[2].map { it.id },
        )
        assertEquals(listOf(DashboardWidgetId.SAVINGS_GOALS), wideRows[3].map { it.id })
        assertEquals(listOf(DashboardWidgetId.EXPENSE_OVERVIEW), wideRows[4].map { it.id })

        val portraitRows = buildDashboardRows(
            widgets = widgets,
            layoutMode = DashboardLayoutMode.ADAPTIVE_TWO_COLUMN,
            isWideViewport = false,
        )
        assertEquals(6, portraitRows.size)
    }

    @Test
    fun codecRoundTripPreservesCustomLayoutsAndExplicitEmptyDashboard() {
        val custom = DashboardPreferencesConfig(
            widgets = listOf(
                DashboardWidgetPlacement(
                    id = DashboardWidgetId.SPENDING_CATEGORIES,
                    size = DashboardWidgetSize.EXPANDED,
                    style = DashboardWidgetStyle.BAR_LIST,
                ),
                DashboardWidgetPlacement(
                    id = DashboardWidgetId.ACCOUNT_BALANCE,
                    size = DashboardWidgetSize.COMPACT,
                    style = DashboardWidgetStyle.SPLIT,
                ),
            ),
            spacing = DashboardSpacing.COMFORTABLE,
            layoutMode = DashboardLayoutMode.ADAPTIVE_TWO_COLUMN,
        )

        val encoded = DashboardConfigCodec.encode(custom)
        val decoded = DashboardConfigCodec.decodeOrDefault(encoded)
        assertEquals(custom, decoded)

        val empty = DashboardPreferencesConfig(
            widgets = emptyList(),
            spacing = DashboardSpacing.COMPACT,
            layoutMode = DashboardLayoutMode.SINGLE_COLUMN,
        )
        val decodedEmpty = DashboardConfigCodec.decodeOrDefault(DashboardConfigCodec.encode(empty))
        assertEquals(empty, decodedEmpty)

        val accountMap = mapOf(
            "uid_alice" to custom,
            "uid_bob" to empty,
        )
        val decodedMap = DashboardConfigCodec.decodeAccountMap(
            DashboardConfigCodec.encodeAccountMap(accountMap),
        )
        assertEquals(accountMap, decodedMap)
    }

    @Test
    fun corruptOutdatedOrInvalidConfigurationsFallBackSafelyToDefaults() {
        assertEquals(DashboardPreferencesConfig.DEFAULT, DashboardConfigCodec.decodeOrDefault(null))
        assertEquals(DashboardPreferencesConfig.DEFAULT, DashboardConfigCodec.decodeOrDefault("   "))
        assertEquals(DashboardPreferencesConfig.DEFAULT, DashboardConfigCodec.decodeOrDefault("{not_json"))
        assertEquals(
            DashboardPreferencesConfig.DEFAULT,
            DashboardConfigCodec.decodeOrDefault("""{"schemaVersion":99,"widgets":[]}"""),
        )
        assertEquals(
            DashboardPreferencesConfig.DEFAULT,
            DashboardConfigCodec.decodeOrDefault("""{"schemaVersion":0,"widgets":[]}"""),
        )

        // Non-empty array of only unknown widgets falls back safely to DEFAULT
        val onlyUnknown = DashboardConfigCodec.decodeOrDefault(
            """{"schemaVersion":1,"widgets":[{"id":"future_widget_xyz","size":"expanded","style":"neon"}]}""",
        )
        assertEquals(DashboardPreferencesConfig.DEFAULT, onlyUnknown)

        // Mixed valid + unknown + invalid size/style clamps cleanly without crashing
        val mixed = DashboardConfigCodec.decodeOrDefault(
            """{
                "schemaVersion": 1,
                "spacing": "unknown_spacing",
                "layoutMode": "future_grid",
                "widgets": [
                    {"id": "unknown_x", "size": "compact", "style": "standard"},
                    {"id": "lucy_companion", "size": "expanded", "style": "donut_chart"},
                    {"id": "income_overview", "size": "compact", "style": "detailed"},
                    {"id": "income_overview", "size": "expanded", "style": "standard"}
                ]
            }""",
        )
        assertEquals(DashboardSpacing.STANDARD, mixed.spacing)
        assertEquals(DashboardLayoutMode.SINGLE_COLUMN, mixed.layoutMode)
        assertEquals(2, mixed.widgets.size)
        // LUCY_COMPANION unsupported expanded/donut_chart coerced to defaults (MEDIUM/STANDARD)
        assertEquals(DashboardWidgetId.LUCY_COMPANION, mixed.widgets[0].id)
        assertEquals(DashboardWidgetSize.MEDIUM, mixed.widgets[0].size)
        assertEquals(DashboardWidgetStyle.STANDARD, mixed.widgets[0].style)
        // Duplicate INCOME_OVERVIEW ignored; first valid preserved
        assertEquals(DashboardWidgetId.INCOME_OVERVIEW, mixed.widgets[1].id)
        assertEquals(DashboardWidgetSize.COMPACT, mixed.widgets[1].size)
        assertEquals(DashboardWidgetStyle.DETAILED, mixed.widgets[1].style)

        assertTrue(DashboardConfigCodec.decodeAccountMap("{corrupt").isEmpty())
    }

    @Test
    fun boundaryMovesSingleColumnWideViewportAndAllSupportedWidgetSizesStylesRoundTrip() {
        val base = DashboardPreferencesConfig.DEFAULT
        assertEquals(base, base.moveWidget(-1, 0))
        assertEquals(base, base.moveWidget(0, 99))
        assertEquals(base, base.moveWidget(2, 2))
        assertEquals(base, base.moveWidgetBy(DashboardWidgetId.SPENDING_CATEGORIES, -1))
        assertTrue(
            buildDashboardRows(
                widgets = emptyList(),
                layoutMode = DashboardLayoutMode.ADAPTIVE_TWO_COLUMN,
                isWideViewport = true,
            ).isEmpty(),
        )

        val singleColRows = buildDashboardRows(
            widgets = listOf(
                DashboardWidgetPlacement(DashboardWidgetId.ACCOUNT_BALANCE, DashboardWidgetSize.COMPACT),
                DashboardWidgetPlacement(DashboardWidgetId.INCOME_OVERVIEW, DashboardWidgetSize.MEDIUM),
            ),
            layoutMode = DashboardLayoutMode.SINGLE_COLUMN,
            isWideViewport = true,
        )
        assertEquals(2, singleColRows.size)

        // Verify every widget supports all its declared sizes and styles and survives codec round-trip
        DashboardWidgetId.entries.forEach { widgetId ->
            widgetId.supportedSizes.forEach { size ->
                widgetId.supportedStyles.forEach { style ->
                    val single = DashboardPreferencesConfig(
                        widgets = listOf(DashboardWidgetPlacement(widgetId, size, style)),
                        spacing = DashboardSpacing.COMPACT,
                        layoutMode = DashboardLayoutMode.ADAPTIVE_TWO_COLUMN,
                    )
                    val restored = DashboardConfigCodec.decodeOrDefault(DashboardConfigCodec.encode(single))
                    assertEquals(single, restored)
                }
            }
        }
    }
}
