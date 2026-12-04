# Lucy 2.0 — Navigation & Interaction Map

This document maps how the 10 new screens and bottom sheets connect to the existing Lucy 2.0 screens across all 8 logical groups.

## Primary App Shell (5-Tab Bottom Navigation)
Users can reorder or hide optional tabs in **D. Navigation Customisation** (`screens/navigation-customisation/NavigationCustomisation.html`); **Home** remains pinned first.

1. **Home** (`HomeDashboard.html`)
   - Tap any recent transaction → **I. Edit Transaction** (`screens/transaction-edit/TransactionEdit.html`)
   - Tap "+ Add" / quick action → `AddTransaction.html`
   - Tap currency chip → `CurrencyManager.html`
   - Tap profile / gear → **C. Settings** (`screens/settings/Settings.html`)
2. **History** (`TransactionHistory.html`)
   - Tap any transaction row → **I. Edit Transaction** (`screens/transaction-edit/TransactionEdit.html`)
3. **Insights** (`FinancialInsights.html` / **A. Analytics**)
   - Tap "View detailed analytics" or period breakdown → **A. Analytics & Cash Flow** (`screens/analytics/Analytics.html`)
   - Supports period switching (`7D / 1M / 3M / 1Y`), currency switching, Loading skeleton, and Empty state.
4. **Goals** (`FinancialGoals.html`)
   - Tap any goal card → **B. Individual Goal Details** (`screens/goal-details/GoalDetails.html`)
   - Tap "+ New goal" → **J. Goal Action Sheets (Create)** (`screens/goal-sheets/GoalSheets.html`)
   - Inside **B. Individual Goal Details** → opens **J. Goal Action Sheets** for *Edit*, *Contribute*, *Withdraw*, *Archive*, and *Delete* confirmations.
5. **Lucy** (`LucyCompanion.html`)
   - Tap "Customise Lucy" → **F. Mascot Customisation Studio** (`screens/mascot-studio/MascotStudio.html`)

## Settings & Account Management Flows
Entry from **Home** header or **Lucy** tab → **C. Settings** (`screens/settings/Settings.html`):
- **Profile & Sync row** → **G. Cloud Account & Sync** (`screens/cloud-account/CloudAccount.html`)
  - Displays Google signed-in state vs Guest local-only mode, manual sync, recovery guidance, and permanent account deletion confirmation.
- **Appearance & themes row** → **E. Theme Gallery & Selection** (`screens/theme-selection/ThemeSelection.html`)
  - Live mini-app preview, Light / Dark / System appearance, curated themes, and custom accent picker with AA contrast badge.
- **Navigation tabs row** → **D. Navigation Customisation** (`screens/navigation-customisation/NavigationCustomisation.html`)
- **Categories** (from Transaction Edit or Settings → Data management) → **H. Category Management** (`screens/category-management/CategoryManagement.html`)

## Logical Group Summary
- **Analytics:** `FinancialInsights.html` + `screens/analytics/Analytics.html`
- **Goal details & actions:** `FinancialGoals.html` + `screens/goal-details/GoalDetails.html` + `screens/goal-sheets/GoalSheets.html`
- **Settings & account:** `screens/settings/Settings.html` + `screens/cloud-account/CloudAccount.html`
- **Navigation customisation:** `screens/navigation-customisation/NavigationCustomisation.html`
- **Themes:** `screens/theme-selection/ThemeSelection.html`
- **Mascot studio:** `LucyCompanion.html` + `screens/mascot-studio/MascotStudio.html`
- **Category management:** `screens/category-management/CategoryManagement.html`
- **Transaction editing:** `AddTransaction.html` + `screens/transaction-edit/TransactionEdit.html`
