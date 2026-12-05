# Lucy 2.0 — Native Android UI Redesign State

Tracks every discovered screen, modal sheet, dialog, and shared UI component against the Stitch 2.0 Playful Minimalism design system (`ux-audit/stitch_lucy_2.0_ux_redesign/`) and `navigation_interaction_map.md`.

Statuses: `TODO` | `IN PROGRESS` | `DONE` | `BLOCKED`

> **Verification Note:** Local environment only has 32-bit Java 8 JRE (`C:\Program Files (x86)\Java\jre1.8.0_513`) and no Android SDK (`ANDROID_HOME` unset), so Gradle compilation and unit/UI tests must run in CI or a JDK 17+ / Android SDK workstation.

| # | Surface / Screen | Kotlin File(s) | Stitch 2.0 Reference | Status | Notes |
|---|---|---|---|---|---|
| 1 | Design System & Theme Tokens | `LucyTheme.kt`, `LucyDesignSystem.kt`, `ThemeBackground.kt` | `lucy_2.0_design_system.md`, `extension_component_reference/code.html` | DONE | `LucyTonalColors`, `LucyShapes`, `LucyTypography`, `LucyHeroSurface`, `LucyGroupedSection`, `LucyTonalContainer`, `lucyTonalFieldColors`, `lucyPillChipColors`, `LucySegmentedSwitch`, `LucyStatusTag`, `LucyHairlineDivider`, `LucyMetricTile`, `LucyFeedbackBanner`, `LucyInfoNotice`, `LucyAnimatedProgressBar`, `LucyCompanionPanel`, `LucyGroupedActionRow` |
| 2 | App Shell, Top Bar, Bottom Nav & FAB | `LucyNav.kt`, `NavigationTabCatalog.kt` | `home_dashboard/code.html`, `navigation_interaction_map.md` | DONE | Tonal canvas, pill-indicator bottom nav, hairline dividers, 48dp top-bar icon buttons, reduced-motion transitions |
| 3 | Loading, Empty & Error States | `LucyStateView.kt` | `empty_loading_error_confirmation_states/code.html` | DONE | Stitch loading skeleton, concerned error card, waving empty state card (`LucyMascot.kt` untouched) |
| 4 | Onboarding Flow (Steps 1–5) | `OnboardingScreen.kt` | `onboarding_account_access/`, `onboarding_2_5_*/`, `onboarding_3_5_*/`, `onboarding_4_5_*/`, `onboarding_5_5_*/` | DONE | Updated root background to `LocalLucyTonalColors.current.canvas`, applied `lucyTonalFieldColors()` to all 5 `OutlinedTextField`s, and applied `CircleShape` + `lucyPillChipColors()` + `border = null` to all 3 `FilterChip`s |
| 5 | Home / Dashboard & Widgets | `HomeScreen.kt`, `DashboardWidgets.kt` | `home_dashboard/code.html` | DONE | Replaced raw `HorizontalDivider` in edit panel with `LucyHairlineDivider()`; widgets use `LucyHeroSurface`, `LucyGroupedSection`, `LucyMetricTile`, `LucyCompanionPanel` |
| 6 | Transactions History & Filters | `TransactionsScreen.kt` | `transaction_history_filters/code.html` | DONE | Uses `LucyScreenHeader`, `lucyTonalFieldColors()`, `lucyPillChipColors()`, `LucyGroupedSection`, `LucyHairlineDivider()`, `LucyMetricTile` |
| 7 | Add / Edit Transaction Sheet | `AddEditTransactionSheet.kt` | `quick_add_transaction/code.html`, `i._edit_transaction/code.html` | DONE | Styled `ModalBottomSheet`, `LucySegmentedSwitch`, `lucyTonalFieldColors()`, `lucyPillChipColors()`, delete confirmation `AlertDialog` |
| 8 | Category Management Sheet | `CategoryManagerSheet.kt` | `h._category_management/code.html` | DONE | Searchable list, `lucyTonalFieldColors()`, `LucyGroupedSection`, create/edit/delete dialogs |
| 9 | Financial Goals & Milestones | `GoalsScreen.kt` | `financial_goals_milestones/code.html` | DONE | `LucyHeroSurface`, `lucyTonalFieldColors()`, `lucyPillChipColors()`, `CircularProgressRing`, `LucyAnimatedProgressBar`, `GoalMilestonesStrip` |
| 10 | Individual Goal Details | `GoalDetailScreen.kt` | `b._individual_goal_details/code.html` | DONE | `GoalDetailContent`, progress ring, pace/urgency tags, `GoalMilestonesDetailCard`, ledger history, footer delete confirmation |
| 11 | Goal Action Sheets | `GoalSheets.kt` | `j._goal_action_sheets/code.html` | DONE | Create/Edit Goal, Contribute/Withdraw, Edit Goal Entry `ModalBottomSheet`s with Stitch tonal styling |
| 12 | Analytics & Financial Insights | `AnalyticsScreen.kt`, `AnalyticsCharts.kt`, `CompanionBriefSection.kt` | `financial_insights_budgets/code.html`, `a._analytics_cash_flow/code.html` | DONE | Period pill chips, cashflow & donut charts, `LucyCompanionPanel`, multi-currency summary |
| 13 | Currency & Exchange Rate Viewer | `CurrencyExchangeScreen.kt`, `CurrencyPickerSheet.kt` | `currency_exchange_rate_viewer/code.html` | DONE | Converter hero, rate list, historical chart, offline/stale tags, searchable `CurrencyPickerSheet` |
| 14 | Lucy Companion & Rewards | `RewardsScreen.kt`, `GamificationComponents.kt` | `lucy_companion_rewards/code.html` | DONE | Replaced raw `Card` in `DailyRewardDialog` with Stitch tonal `Surface`; 4-pill tab switcher, missions/lessons, badges, collections, celebration dialogs |
| 15 | Mascot Customisation Studio | `MascotCustomizationScreen.kt`, `LucyCustomizedMascot.kt` | `f._mascot_customisation_studio/code.html` | DONE | Live preview, pose chips, category tabs, coin shop flow (`LucyMascot.kt` untouched) |
| 16 | Settings & Preferences | `SettingsScreen.kt` | `c._settings_preferences/code.html` | DONE | Profile card, `LucyGroupedSection` + `LucyGroupedActionRow`, switches, backup/restore |
| 17 | Navigation Customisation | `NavigationCustomizationScreen.kt` | `d._navigation_customisation/code.html` | DONE | Live bottom-bar preview, reorderable rows, hidden-tab chips |
| 18 | Theme Gallery & Studio | `ThemesScreen.kt`, `AppearanceControls.kt` | `e._theme_gallery_selection/code.html`, `personalisation_themes_navigation/code.html` | DONE | Replaced raw `HorizontalDivider` in live preview with `LucyHairlineDivider()`; customizer, color search chips, gallery grid |
| 19 | Cloud Account & Sync | `CloudAccountScreen.kt` | `g._cloud_account_sync/code.html` | DONE | Signed-in vs Guest states, sync controls, account transition & deletion dialogs |
| 20 | Interactive Tutorial Overlay | `LucyTutorialOverlay.kt` | `navigation_interaction_map.md` | DONE | Tonal step card, `LucyAnimatedProgressBar`, `>= 48.dp` pause/skip/next controls |
