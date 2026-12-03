# Lucy Migration and Feature-Parity Checklist

_Generated 2026-11-29 from the Lucy Project Bible data set. Static analysis only; see LUCY_PROJECT_BIBLE.pdf for method and limits._

Legend: PRESERVE (keep as is), IMPROVE (keep intent, fix defects), REBUILD (re-design natively), DECIDE (owner decision needed before build), EXCLUDE (deliberately dropped). Tick each box when the native build satisfies the acceptance note.

## Authentication & onboarding

- [x] **F-01 Multi-provider sign-up & linking** - DECIDE (original: PARTIAL). Native: Stage 8/10 optional Firebase Auth supporting Google (Credential Manager), Apple OAuth, Phone OTP, Email/Password, linking/unlinking, and server-authoritative Full Unlock (`EntitlementRepository`).
- [x] **F-02 Multi-provider sign-in and session persistence** - DECIDE (original: VERIFIED). Native: Optional Firebase Auth session persistence + UID-scoped offline entitlement fallback (`Stage8CloudRepositoriesTest`, `EntitlementRepositoryTest`).
- [x] **F-03 Sign-out and route protection** - REBUILD (original: PARTIAL). Native: Safe Firebase sign-out & multi-provider re-auth deletion clearing sync cursors/outbox/entitlement cache while preserving local data (`Stage8CloudRepositoriesTest`, `EntitlementRepositoryTest`).
- [x] **F-04 Onboarding wizard** - PRESERVE (original: PARTIAL). Native: Kotlin: Compose onboarding pager; DataStore + profile row; idempotent +100 coin bonus; false 'New Friend' promise removed (`ADR-012`/`ADR-013`).
- [x] **F-05 Profile creation trigger** - REBUILD (original: VERIFIED). Native: Kotlin: Room profile & streak initialization persisted locally across restarts.

## Dashboard

- [x] **F-06 Home dashboard** - REBUILD (original: PARTIAL). Native: Kotlin UI; DAO aggregates; Rust `level_info` + `evaluate_streak`; savings-first layout + progression strip + dynamic time-based greeting (`ON_RESUME` + time/date/tz broadcast refresh) + 1-row quick actions (`DynamicGreetingClockTest`).

## Savings goals

- [ ] **F-07 Create goal** - PRESERVE (original: VERIFIED). Native: Kotlin UI + Room; Rust money::parse and goal validation.
- [ ] **F-08 Edit goal** - IMPROVE (original: PARTIAL). Native: Kotlin UI; Rust re-derives completion after edit.
- [ ] **F-09 Archive / restore goal** - IMPROVE (original: PARTIAL). Native: Kotlin: archived_at; Rust ignores archived goals in plans.
- [ ] **F-10 Goal list & circular progress** - PRESERVE (original: VERIFIED). Native: Kotlin Compose CircularProgress; Rust progress()/remaining().

## Contributions & withdrawals

- [ ] **F-11 Add contribution** - PRESERVE (original: PARTIAL). Native: Rust plan_contribution -> Kotlin Room @Transaction; reward events.
- [ ] **F-12 Withdraw from goal** - PRESERVE (original: PARTIAL). Native: Rust plan_withdrawal; Kotlin persists; completed goals can withdraw.
- [ ] **F-13 Goal history (ledger view)** - IMPROVE (original: PARTIAL). Native: Kotlin UI + DAO Flow; Rust plan_edit/plan_delete with non-negative check; notes field.

## Savings progress

- [ ] **F-14 Savings total / progress across goals** - REBUILD (original: INCOMPLETE). Native: Kotlin DAO SUM + Rust totals; chosen savings model (AUD-12).

## Transactions

- [ ] **F-15 Add transaction (income/expense)** - PRESERVE (original: PARTIAL). Native: Kotlin UI; Rust txn::validate; reward via policy with caps.
- [ ] **F-16 Transaction history, search, filter** - PRESERVE (original: PARTIAL). Native: Kotlin Room paging + SQL SUM; no 100 cap.
- [ ] **F-17 Edit / delete transaction** - IMPROVE (original: INCOMPLETE). Native: Kotlin UI + DAO; define reward-reversal policy.
- [ ] **F-18 Categories** - PRESERVE (original: PARTIAL). Native: Kotlin DAO; UNIQUE(name); full scrollable picker; category management UI.
- [ ] **F-19 Recurring, tags, receipts** - DECIDE (original: INCOMPLETE). Native: DECIDE; if kept, recurring generation in Rust + WorkManager.

## Budgets

- [ ] **F-20 Budgets and budget alerts** - DECIDE (original: INCOMPLETE). Native: DECIDE; if kept, Rust budget module + CRUD UI.

## Analytics & statistics

- [x] **F-21 Analytics page** - REBUILD (original: PARTIAL). Native: Kotlin Canvas charts + actual-period day counts + full-dataset Room/Rust aggregates (`AnalyticsCalculatorTest`, `AnalyticsViewModelTest`).

## Settings

- [x] **F-22 JSON data export** - PRESERVE (original: PARTIAL). Native: Kotlin SAF `CreateDocument` JSON export of all 9 Room tables + DataStore preferences (`BackupRepositoryTest`, `MainViewModelTest`).
- [x] **F-36 Settings screen** - IMPROVE (original: PARTIAL). Native: Kotlin Settings screen on DataStore; compact Theme & Outfit Studio summary launcher, cloud entitlement indicator, sound, haptics, particles, and motion switches (`VisualExperienceUiTest`).

## Gamification

- [x] **F-23 XP and levels** - PRESERVE (original: PARTIAL). Native: Rust `levels.rs` (single canonical L1–L100 table, `ADR-010`); Kotlin renders.
- [x] **F-24 Coins and economy** - REBUILD (original: PARTIAL). Native: Rust `rewards.rs` + append-only `reward_event` ledger (`ADR-012`); derived totals, earned/spent tracking.
- [x] **F-25 Daily reward claim** - PRESERVE (original: PARTIAL). Native: Rust `plan_daily_claim`; Kotlin single Room `@Transaction`; single root modal (`ADR-011`).
- [x] **F-26 Streaks and streak freeze** - REBUILD (original: PARTIAL). Native: Rust `streak.rs` (freeze + 7-day auto-refill, local ISO dates); Kotlin supplies date/tz (`ADR-011`).
- [x] **F-27 Achievements and badges** - PRESERVE (original: PARTIAL). Native: Rust `evaluate_achievements` over `StatsSnapshot` (`241` badges across `10` categories, `23` condition types, search/filter/progress bars/detail modal, `ADR-013`/`ADR-019`).
- [x] **F-28 Secret achievements** - IMPROVE (original: PARTIAL). Native: `22` Rust secret badge rules (`early_bird`, `night_owl`, `big_spender`, `comeback_kid`, time-of-day & windfall milestones) + masked `"???"` UI when locked (`ADR-013`/`ADR-019`).
- [ ] **F-29 Weekly challenges** - DECIDE (original: INCOMPLETE). Native: DECIDE; if kept, Rust challenge::generate/update_progress + Kotlin UI.
- [ ] **F-30 Power-ups and shop** - DECIDE (original: PARTIAL). Native: DECIDE; Rust powerup effects; Kotlin shop UI; atomic purchase.
- [x] **F-31 Level-up and achievement celebrations** - PRESERVE (original: PARTIAL). Native: Kotlin sequential root `celebrationQueue` dialogs driven by `GamificationRepository` outcomes.
- [x] **F-32 Milestones (goal milestones)** - REBUILD (original: INCOMPLETE). Native: Rust exact `i128` milestone evaluator (`milestones.rs`, 25/50/75/100%) + Room `goal_milestone` table (`v2`) + non-clobbering tracking + sequential `GoalMilestoneCelebrationDialog` (`GoalMilestoneRepositoryTest`, `Stage8UiTest`).
- [x] **F-33 Lucy mascot** - REBUILD (original: PARTIAL). Native: Compose Canvas `LucyMascot` with all 15 expressions + per-theme outfits/accessories (`ThemeCatalogTest`, `VisualExperienceUiTest`; preserved untouched in Stage 10).

## Themes & customisation

- [x] **F-34 Theme catalogue and application** - REBUILD (original: PARTIAL). Native: `ThemeCatalog` + `ThemeCatalogExpanded` (`225` WCAG AA `ThemeSpec`s across `15` categories; `ThemesScreen` with search, Favorites, Recents, Light/Dark, Unlocked/Premium filters & Live Preview, `ADR-018`).
- [x] **F-35 Backgrounds, particles and effects** - REBUILD (original: PARTIAL). Native: `ParticleEngine` + Canvas `ThemeBackground` with `14` procedural `ThemeAnimationStyle` renderers honoring `LocalReducedMotion` and `particlesEnabled`.

## Currency formatting

- [ ] **F-37 Currency handling** - REBUILD (original: PARTIAL). Native: Rust exponent table; Kotlin ICU formatting.

## Notifications & integrations

- [x] **F-38 Notifications** - REBUILD (original: INCOMPLETE). Native: Kotlin WorkManager `ReminderWorker` + API 26+ channels + API 33+ `POST_NOTIFICATIONS` permission flow + `LucyNotificationPlanner` (`NotificationPlannerTest`, `VisualExperienceUiTest`).

## Platform

- [x] **F-39 Android wrapper (Capacitor)** - EXCLUDE (original: PARTIAL). Native: EXCLUDED: Capacitor shell replaced by native app.
- [ ] **F-40 CI/CD and tests** - REBUILD (original: PARTIAL). Native: `android-ci.yml` + Stage 9 `android-release.yml` / `build-rust-release.sh` + secret-backed release signing configured; post-Stage 10 test & release verification postponed until after Stage 10.

## Cross-cutting details that must not be lost

- [x] **X-01** Level table: 500/1000/2200/3500 XP bands, five titles capped at L100 - PRESERVE. Rust `levels.rs` (`ADR-010`).
- [x] **X-02** Daily reward table days 1-6, 7, 14, 30, 100 - IMPROVE. Rust `streak.rs`; one-time milestone bonuses, capped plateau (`ADR-011`).
- [x] **X-03** 241 achievement definitions (rarity, XP, coins, secret flag) - IMPROVE. Expanded from 31 to `241` deterministic rules in Rust `achieve.rs` (`ADR-013`, `ADR-019`).
- [x] **X-04** Rarity tiers common/uncommon/rare/epic/legendary and colours - PRESERVE. Compose `RarityColors` + `LocalDarkTheme`.
- [ ] **X-05** 6 power-up definitions and prices - DECIDE. Keep only implemented ones
- [x] **X-06** 13 default categories with icons and colours - PRESERVE. Seeded in Room callback (`AppDatabaseTest`).
- [x] **X-07** 15 currencies (USD EUR GBP JPY ZAR INR AUD CAD CHF CNY BRL MXN KRW SGD NZD) - IMPROVE. Exact exponents; unambiguous formatting (`CurrencyFormatterTest`).
- [x] **X-08** Goal icon set (12) and colour set (6) - PRESERVE. Compose `GoalStyleCatalog`.
- [x] **X-09** Streak flame tiers at 3/7/14/30/100 days - PRESERVE. Compose `StreakFlameBadge`.
- [x] **X-10** 15 Lucy expressions and per-theme hoodie colours - PRESERVE. `LucyMascot` + `LucyOutfitColors` in `ThemeCatalog` (`VisualExperienceUiTest`).
- [x] **X-11** Theme categories (`15`) and expanded theme studio (`225` themes) - REBUILD. Expanded `ThemeCatalog` + `ThemeCatalogExpanded` to `225` unique WCAG AA themes across `15` categories (`ADR-008`, `ADR-018`, `ThemeCatalogTest`).
- [x] **X-12** Reduced-motion support - PRESERVE. `MotionPreference` (`System`/`Full`/`Reduced`) + `ANIMATOR_DURATION_SCALE` honored in mascot, progress rings, dialogs, and `ParticleEngine`.
- [x] **X-13** Safe-area / edge-to-edge handling - PRESERVE. `enableEdgeToEdge()` + synced `SystemBarStyle` + `ScaffoldDefaults.contentWindowInsets` + `imePadding()`.
- [x] **X-14** Empty/loading/error/success states with Lucy - PRESERVE. `LucyLoadingState`, `LucyErrorState`, `LucyEmptyStateCard`, and `LucyFeedback`.
- [x] **X-15** Lucy messages (welcome, streak, budget, goal, level, achievement, morning, evening) - PRESERVE. `LucyDashboardAdvisor` + `strings.xml`.
- [x] **X-16** JSON export of user data - IMPROVE. Lossless 9-table + preferences JSON export & untrusted-input-validated atomic import (`BackupRepositoryTest`).
- [x] **X-17** Daily reward modal and claim confirmation - PRESERVE. Compose root `DailyRewardDialog` + `DailyClaimSummaryDialog`.
- [x] **X-18** Goal completion reward (goal XP 500 + 100 coins, once) - PRESERVE. Idempotent `reward_event` (`GamificationRepositoryTest`).
- [x] **X-19** Contribution XP (15) per contribution - IMPROVE. 45 XP/day cap and `>= 1` major-unit minimum (`ADR-012`).
- [x] **X-20** Transaction XP (10) - IMPROVE. 50 XP/day cap; no clawback on edit/delete (`ADR-012`).

## Summary counts

| Parity action | Features |
|---|---|
| PRESERVE | 13 |
| IMPROVE | 6 |
| REBUILD | 14 |
| DECIDE | 6 |
| EXCLUDE | 1 |
