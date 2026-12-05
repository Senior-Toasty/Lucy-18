# Lucy UI Redesign State

Branch: `ui-redesign`
Base: `main`
Safety branch: `test`

| Screen | Status | Notes |
| --- | --- | --- |
| Onboarding | DONE | `OnboardingScreen.kt`: refined the 5-step header/progress treatment, moved progress to a restrained 4dp track, reused the shared input-radius token for dock actions, and inherited the refreshed tonal surfaces, typography and light/dark palette. Existing Skip, Back, auth, currency and persistence flows preserved. CI intentionally not run per owner instruction. |
| Home / Dashboard | DONE | `HomeScreen.kt` now uses the shared editorial screen header with a compact Edit action; dashboard widgets inherit the updated hero accent rail, hairline card borders, reduced elevation, metric tile and spacing system. Dashboard editing, widget data and per-account layout persistence preserved. CI intentionally not run. |
| Transactions | DONE | `TransactionsScreen.kt`: added a dedicated search/refinement heading and replaced the three independent type chips with the shared 48dp segmented control; period, currency, category, sort and grouping filters remain real and state-backed. Cashflow summary and currency-safe totals preserved. CI intentionally not run. |
| Goals / Savings | DONE | `GoalsScreen.kt`: added a clear organisation heading above search/filter/sort controls; goal summaries, deadline context, progress, milestones and real ledger actions retained. Shared hero/card hierarchy refreshed. CI intentionally not run. |
| Currency | DONE | `CurrencyExchangeScreen.kt`: added an editorial page header and reframed the converter as the primary quick-conversion task; shared accent hero, tonal input and thin card treatment applied. Live rates, cached/offline disclosures, pair swapping, history and watchlist preserved. CI intentionally not run. |
| Analytics | DONE | `AnalyticsScreen.kt`: added an explicit At a glance heading to the KPI group and strengthened hierarchy around period cashflow; real totals, currency-safe comparisons, charts and companion navigation preserved. Shared hero and metric treatments refreshed. CI intentionally not run. |
| Settings | DONE | `SettingsScreen.kt` uses the refreshed shared editorial header, thin grouped sections, compact 40dp icon wells, 48dp actions, 4/8dp spacing and unified 8/12/16/20/28dp shape scale. Profile, reminders, backup/restore, account isolation and preferences preserved. CI intentionally not run. |
| Theme Studio | DONE | `ThemesScreen.kt` inherits the refreshed accent-led active-theme hero, outlined tonal sections, unified shape scale and typography hierarchy; theme search, filters, favorites, draft/live preview, apply/reset and customizer behavior preserved. CI intentionally not run. |
| Mascot Studio | DONE | `MascotCustomizationScreen.kt`: renamed the pinned preview heading to Mascot Studio and applied the refreshed accent-led hero, thinner tonal cards, unified shape and spacing system. Preview, category/access filters, locked-item rules, coin confirmation and persistence preserved; `LucyMascot.kt` untouched. CI intentionally not run. |
