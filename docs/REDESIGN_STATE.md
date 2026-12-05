# Lucy 2.0 — Native Redesign State

Last updated: 2026-12-05

Source of truth: `ux-audit/stitch_lucy_2.0_ux_redesign/stitch_lucy_2.0_ux_redesign (3)/stitch_lucy_2.0_ux_redesign/`
(design tokens, component reference, and per-screen `code.html` mockups).

This document records only work that has been implemented and verified in the Kotlin/Compose
application. HTML mockups are reference material, not application code.

## Stack

- Kotlin + Jetpack Compose + Material 3 for every application screen.
- Existing Rust `lucy-core` module retained; JNI artifacts built by `scripts/build-rust.sh`.
- No WebView, HTML, CSS, JavaScript, React, Flutter, or duplicate web UI in the app.

## Design system

- `ui/theme/LucyType.kt`: Plus Jakarta Sans (headlines/titles), Inter (body/labels),
  JetBrains Mono (numeric values) with design typography scale.
- `ui/theme/LucyTheme.kt`: light/dark tonal palettes derived from the Stitch tokens
  (surface containers, on-surface variants, outline, primary/secondary/tertiary, success).
- `ui/components/Lucy2Components.kt`: reusable native components:
  app shell header, card, header, icon button, chip, segmented control, section header,
  status pill, money text, primary/text buttons, progress bar, centered message.

## Screen implementation status

| Design screen | Native screen | Status |
| --- | --- | --- |
| `home_dashboard` | `ui/home/HomeScreen.kt`, `ui/home/Lucy2Home.kt` | Implemented: shell header, balance/cash-flow card, 7-day rhythm, companion insight, active goal, recent activity, quick actions, dashboard edit entry and feedback. |
| `quick_add_transaction`, `i._edit_transaction` | `ui/components/AddEditTransactionSheet.kt` | Implemented: segmented expense/income, large amount field, currency/category/date fields, save/delete actions. |
| `transaction_history_filters` | `ui/transactions/TransactionsScreen.kt` | Implemented in Compose with Lucy 2.0 header, summary, search/filter controls, grouped ledger. |
| `financial_goals_milestones` | `ui/goals/GoalsScreen.kt` | Implemented with companion summary, total saved card, deadline card, filter/sort, goal cards, create/edit sheets. |
| `b_individual_goal_details` | `ui/goals/GoalDetailScreen.kt` | Implemented: hero, progress, contribute/withdraw, ledger, delete footer. |
| `lucy_companion_rewards` | `ui/rewards/RewardsScreen.kt` | Implemented: Lucy hero, try-asking prompts, mood, memories, boundaries, mascot entry, existing badges/missions/collections/stats. |
| `c_settings_preferences` | `ui/settings/SettingsScreen.kt` | Implemented: profile, appearance, currency, reminders, navigation, themes, data sections using Lucy 2.0 components. |
| `d_navigation_customisation` | `ui/settings/NavigationCustomizationScreen.kt` | Existing native implementation retained and connected to the new tab order/labels; Lucy 2.0 styling applied where components are shared. |
| `e_theme_gallery_selection` | `ui/theme/ThemesScreen.kt`, `ui/theme/ThemeCatalog.kt` | Existing native gallery retained; Lucy 2.0 typography/palette wiring and `LucyType` typography added. |
| `currency_exchange_rate_viewer` | `ui/currency/CurrencyExchangeScreen.kt` | Existing native converter retained; shares Lucy 2.0 theme and typography. |
| `a_analytics_cash_flow`, `financial_insights_budgets` | `ui/analytics/AnalyticsScreen.kt` | Implemented: Lucy 2.0 header/hero, cash-flow and category insight cards, empty/loading states. |
| `onboarding_*` | `ui/onboarding/OnboardingScreen.kt` | Existing native onboarding flow retained; shares Lucy 2.0 theme and typography. |
| `g_cloud_account_sync` | `ui/cloud/CloudAccountScreen.kt` | Existing native account/sync screen retained; shares Lucy 2.0 theme. |
| `h_category_management` | `ui/components/CategoryManagerSheet.kt` | Existing native category manager retained; shares Lucy 2.0 theme. |
| `f_mascot_customisation_studio` | `ui/mascot/MascotCustomizationScreen.kt` | Existing native studio retained; `LucyMascot.kt` untouched. |

## Navigation

- Bottom navigation labels follow the design: Home, History, Insights, Goals, Lucy.
- Default tab order: Home → Transactions → Analytics → Goals → Rewards.
- Existing hidden/reorder customization and deep links are preserved.

## Verification

Verified on 2026-12-05:

```bash
./gradlew :app:testDebugUnitTest       # BUILD SUCCESSFUL — 237 tests, 0 failures
./gradlew :app:compileDebugKotlin :app:lintDebug  # BUILD SUCCESSFUL
cargo test --manifest-path lucy-core/Cargo.toml --offline  # passed
```

Known external blockers: none.
