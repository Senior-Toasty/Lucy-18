# Lucy UI Redesign State

Branch: `ui-redesign`
Base: `main`
Safety branch: `test`

| Screen | Status | Notes |
| --- | --- | --- |
| Onboarding | DONE | `OnboardingScreen.kt`: aligned onboarding spacing to 4/8dp increments and radii to the shared 12/16/20dp scale; standardised primary controls to 48dp minimum; retained the tested welcome Skip action and existing flow/persistence. Verified by Lucy Android CI run #24 (Rust/native build, Android tests, lint, debug APK, JNA/Robolectric suite verification, and supporting script tests all passed). |
| Home / Dashboard | DONE | Reviewed native dashboard view/edit modes; existing compact hero, 4/8dp rhythm, shared tonal surfaces, 48dp controls, reduced-motion-aware transitions, live preview and per-account persisted layout retained. CI intentionally not run per owner instruction. |
| Transactions | DONE | Normalized remaining micro-spacing to the 4dp grid (chip label, summary groups, transaction group header, row padding and title/detail gap); retained real filters, grouping, currency-safe summaries, edit actions and 48dp row target. CI intentionally not run per owner instruction. |
| Goals / Savings | DONE | Normalized remaining 2dp/6dp vertical rhythm to the 4dp grid; retained real goal search/filter/sort, deadline and pace context, progress/milestone data, detail navigation and confirmed delete/contribute/withdraw actions. CI intentionally not run per owner instruction. |
| Currency | DONE | Normalized section, recent-pair, chart/status and watchlist spacing to the 4dp grid; retained live conversion, pair selection, refresh/freshness states, historical ranges, watchlist and offline/cached disclosures. CI intentionally not run per owner instruction. |
| Analytics | DONE | Aligned analytics header, metric groups, chart labels and trends section spacing to the 4dp grid; retained period filters, real currency-safe totals/comparisons, charts, financial companion facts and navigation callbacks. CI intentionally not run per owner instruction. |
| Settings | DONE | Normalized remaining row, group and hidden-tab spacing to the 4dp grid; brought the restore dialog radius into the shared 8/12/16/20dp scale; preserved existing settings actions, backup/restore, account, notification and preference behavior. CI intentionally not run per owner instruction. |
| Theme Studio | DONE | Normalized Theme Studio's remaining spacing and content padding to the 4dp grid and corrected the 10dp/28dp custom radii to the shared 8/12/16/20dp scale; preserved theme search, filters, favorites, live previews, customizer and apply/reset behavior. CI intentionally not run per owner instruction. |
| Mascot Studio | DONE | Normalized mascot preview, category tabs, cosmetic rows and confirmation-dialog spacing to the 4dp grid; retained pinned preview, accessible tabs, locked-item states, coin balance/purchase confirmation and existing cosmetic persistence. `LucyMascot.kt` untouched. CI intentionally not run per owner instruction. |
