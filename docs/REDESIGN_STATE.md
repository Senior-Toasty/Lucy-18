# Lucy 2.0 — Native Redesign State

Last updated: 2026-12-06

Source of truth: `ux-audit/stitch_lucy_2.0_ux_redesign/stitch_lucy_2.0_ux_redesign (3)/stitch_lucy_2.0_ux_redesign/`
(design tokens, component reference, and per-screen `code.html` mockups).

This document records only work that is implemented and verified in the Kotlin/Compose
application. HTML mockups are reference material, not application code.

## Stack

- Kotlin + Jetpack Compose + Material 3 for every application screen.
- Existing Rust `lucy-core` module retained; JNI artifacts built by `scripts/build-rust.sh`.
- No WebView, HTML, CSS, JavaScript, React, Flutter, or duplicate web UI in the app.

## Design system

- `ui/theme/LucyType.kt`: Plus Jakarta Sans (headlines/titles), Inter (body/labels),
  JetBrains Mono (numeric values) with the design typography scale.
- `ui/theme/LucyTheme.kt`: light/dark tonal palettes derived from the Stitch tokens
  (surface containers, on-surface variants, outline, primary/secondary/tertiary, success).
- `ui/components/Lucy2Components.kt`: reusable native components:
  app shell header, card, screen header, icon button, chip, segmented control, section
  header, status pill, money text, primary/text buttons, progress bar, centered message.
- Shared page rhythm: 20dp page margin, 32dp section gap, 16dp card gap, 20dp card radius,
  14dp input/button radius, 48dp minimum touch targets.

## Responsive adaptation

- `ui/adaptive/LucyAdaptive.kt` provides native window-size classes, a
  `LocalLucyWindowSize` composition local, `LucyResponsiveContent` (centres content and caps
  readable width at 1200dp with edge padding on large windows) and `LucyAdaptiveTwoPane`
  (side-by-side columns above 720dp, stacked below).
- `ui/navigation/LucyNav.kt` keeps the existing bottom navigation on compact windows and
  switches to a Material 3 `NavigationRail` on medium/expanded windows. Both navigation
  surfaces reuse the same route catalog, selected-tab state and `bottom_nav_*` test tags.
- The Home dashboard (`Lucy2Home.kt`) pairs widget cards into two columns at 720dp+ while
  preserving the compact single-column order and every dashboard widget/state.
- Settings (`SettingsScreen.kt`) uses a two-pane layout at 720dp+: profile details,
  preferences and theme studio on the left; experience, help, privacy and about on the right.
  The compact layout keeps the same order in one scrollable column.
- All routes inside `LucyNav` are wrapped in `LucyResponsiveContent`, so screens without a
  dedicated multi-column layout still avoid stretched phone layouts on tablets/foldables.

## Screen implementation status

| Design screen | Native screen | Status |
| --- | --- | --- |
| `home_dashboard` | `ui/home/HomeScreen.kt`, `ui/home/Lucy2Home.kt` | Implemented: shell header, balance/cash-flow card, 7-day rhythm, companion check-in, active goal, recent activity, quick actions, dashboard edit entry and feedback. |
| `quick_add_transaction`, `i._edit_transaction` | `ui/components/AddEditTransactionSheet.kt` | Implemented: segmented expense/income, large amount field, currency/category/date fields, save/delete actions, real repository callbacks. |
| `transaction_history_filters` | `ui/transactions/TransactionsScreen.kt` | Implemented in Compose with Lucy 2.0 header, summary, search/filter controls, grouped ledger and empty state. |
| `financial_goals_milestones` | `ui/goals/GoalsScreen.kt` | Implemented with companion summary, total saved card, deadline card, filter/sort, goal cards, designed empty state and create/edit sheets. |
| `b_individual_goal_details` | `ui/goals/GoalDetailScreen.kt` | Implemented: hero, progress, contribute/withdraw sheets, contribution history, milestone guide, archive/delete footer with confirmation. |
| `j_goal_action_sheets` | `ui/components/GoalSheets.kt` | Implemented: Lucy 2.0 sheet header, amount input, quick amount chips, remaining/available guidance and live submit callbacks. |
| `lucy_companion_rewards` | `ui/rewards/RewardsScreen.kt` | Implemented: Lucy hero, companion guidance, wardrobe/palette/navigation entries, existing badges, missions, collections and stats. |
| `c_settings_preferences` | `ui/settings/SettingsScreen.kt` | Implemented: profile hero, profile details/currency, preferences, theme studio, experience/alerts, feedback/motion, help/tour, privacy/data and about sections using Lucy 2.0 components; two-pane on 720dp+. |
| `d_navigation_customisation` | `ui/settings/NavigationCustomizationScreen.kt` | Implemented native reorder/hide screen connected to the existing navigation configuration. |
| `e_theme_gallery_selection` | `ui/theme/ThemesScreen.kt`, `ui/theme/ThemeCatalog.kt` | Implemented native gallery with search, colour filters, favourites, custom themes and live preview; Lucy 2.0 typography and palettes wired in. |
| `personalisation_themes_navigation` | `ui/theme/ThemesScreen.kt`, `ui/settings/NavigationCustomizationScreen.kt` | Implemented as native theme and navigation customization screens with shared Lucy 2.0 styling. |
| `currency_exchange_rate_viewer` | `ui/currency/CurrencyExchangeScreen.kt` | Implemented: Lucy 2.0 header, rate status card, converter hero, picker sheets, watchlist, trend chart and disclaimer. |
| `a_analytics_cash_flow` | `ui/analytics/AnalyticsScreen.kt`, `ui/analytics/AnalyticsPresentation.kt` | Implemented: Lucy 2.0 header/hero, net cash flow, savings rate, cash-flow rhythm, spending-by-category and summary cards with loading/empty states. |
| `financial_insights_budgets` | `ui/analytics/AnalyticsScreen.kt` | Cash-flow, category insight and month-over-month portions implemented. Per-category budget limits are **not** implemented because the existing Room/Rust data model has no budget entity; no fake budget data was added. |
| `onboarding_account_access`, `onboarding_2_5` … `onboarding_5_5` | `ui/onboarding/OnboardingScreen.kt` | Implemented native five-step flow with welcome hero, profile, appearance, optional account and quick preview; existing auth callbacks preserved. |
| `g_cloud_account_sync` | `ui/cloud/CloudAccountScreen.kt` | Implemented: Lucy 2.0 header/hero, guest and signed-in states, consent, sync, conflicts and encrypted backup sections using the existing cloud repository. |
| `h_category_management` | `ui/components/CategoryManagerSheet.kt` | Implemented native category manager sheet with search, add/edit/delete and real callbacks. |
| `f_mascot_customisation_studio` | `ui/mascot/MascotCustomizationScreen.kt` | Implemented native studio with compact preview header, category chips, item grid and coin balance; `LucyMascot.kt` untouched. |
| `empty_loading_error_confirmation_states` | Shared Compose components and screens | Empty goals, analytics empty state, currency rate error/refresh states, loading indicators and destructive confirmation dialogs implemented. |

## Navigation

- Bottom navigation labels follow the design: Home, History, Insights, Goals, Lucy.
- Default tab order: Home → Transactions → Analytics → Goals → Rewards.
- Existing hidden/reorder customization and deep links are preserved.
- Screen headers use 48dp back/close touch targets and shared Lucy 2.0 spacing.

## Functionality preserved

- Firebase authentication and cloud account/sync flow.
- Room database, repositories, transactions, categories and goals.
- Financial calculations, savings pace, milestone logic and Rust `lucy-core` FFI.
- Existing callbacks, navigation routes, test tags and screen state handling.
- No mock data, placeholder screens or empty click handlers were introduced.

## Verification

Verified on 2026-12-05 in this workspace:

```bash
./gradlew :app:testDebugUnitTest        # BUILD SUCCESSFUL — 241 tests, 0 failures, 0 errors
./gradlew :app:lintDebug                # BUILD SUCCESSFUL
./gradlew :app:assembleDebug            # BUILD SUCCESSFUL
cd lucy-core && cargo fmt -- --check    # passed
cd lucy-core && cargo clippy --all-targets -- -D warnings  # passed
cd lucy-core && cargo test              # 56 tests passed, 0 failed
```

## Remaining limitations

- Per-category budget limits are not implemented because there is no budget entity or
  persistence layer in the current application architecture. The Insights screen therefore
  implements the cash-flow and category-analysis portions of the design without inventing
  budget records.
- Device/emulator visual QA is not available in this environment. Verification above is
  compile, unit/Compose test, lint, APK assembly and host Rust checks only.
- The 3-ABI `cargo ndk` packaging step in `scripts/build-rust.sh` was not run in this
  container; host `cargo test`, `cargo clippy` and `cargo fmt` passed. Android `assembleDebug`
  succeeded with the existing JNI artifacts/fallback configuration.
- New responsive coverage lives in `app/src/test/kotlin/com/lucy/app/ui/ResponsiveLayoutUiTest.kt`
  (stacked compact panes, split expanded panes, centred max-width content and expanded rail).
