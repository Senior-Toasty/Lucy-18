# Lucy Audit Report

_Generated 2026-11-29 from the Lucy Project Bible data set. Static analysis only; see LUCY_PROJECT_BIBLE.pdf for method and limits._

## Executive summary

* Scope: 40 features catalogued, 39 issues recorded (Critical: 3, High: 12, Medium: 18, Low: 6), 4 SQL migrations, 13 tables, 9 routed screens.
* Feature status (static reading): VERIFIED 4, PARTIAL 29, INCOMPLETE 7, UNKNOWN 0.
* The most important findings: (1) the client depends on a SQL migration documented as unapplied and the backend is reported dead (AUD-01, AUD-02); (2) the "atomic" reward/ledger design is not enforced server-side (AUD-03); (3) money is only safe inside Goals - transactions, dashboard and analytics use floats and a 100-row cap (AUD-09 to AUD-11); (4) the savings-first promise is only partly delivered (AUD-12); (5) several visible features are inert: 106 of 160 themes, challenges, notification switches, five of six power-ups, seven of 31 achievements.
* What is solid and worth preserving: the money library and its tests, the circular progress component, the ledger concept, the level/streak/achievement catalogue, the theme token approach and the reduced-motion handling.
* Verification limits: nothing was executed; no screenshots exist; the live backend and git history were unavailable. See "Parts not inspected".


## Issue index

| ID | Severity | Confidence | Area | Title |
|---|---|---|---|---|
| AUD-01 | Critical | CONFIRMED | Backend/Schema | Client at HEAD requires a migration that is documented as unapplied |
| AUD-02 | Critical | CONFIRMED | Backend | Configured Supabase project is reported unreachable (not re-verified) |
| AUD-03 | Critical | CONFIRMED | Security | Reward function is callable for any user id; economy tables are client-writable |
| AUD-04 | High | CONFIRMED | Financial correctness | SQL amount ceiling exceeds numeric(15,2) |
| AUD-05 | High | CONFIRMED | Gamification integrity | Daily reward claim is a non-atomic read-modify-write that bypasses the reward function |
| AUD-06 | Medium | CONFIRMED | Gamification logic | Streak rules are incomplete |
| AUD-07 | High | CONFIRMED | Economy | Streak reward table pays milestone amounts every day; bonuses are text only |
| AUD-08 | Medium | CONFIRMED | Gamification UX | Daily reward preview inconsistent; duplicate modals |
| AUD-09 | High | CONFIRMED | Financial correctness | Transaction list capped at 100 rows; totals, analytics and achievements derive from it |
| AUD-10 | High | CONFIRMED | Financial correctness | Transaction amounts bypass the money library |
| AUD-11 | Medium | CONFIRMED | Financial correctness | Inconsistent money display and float aggregation |
| AUD-12 | High | CONFIRMED | Product/Domain | Savings and spending are not separated |
| AUD-13 | High | CONFIRMED | Financial correctness | Archive state and ledger functions disagree |
| AUD-14 | Medium | CONFIRMED | Financial correctness | Editing a goal does not re-evaluate completion |
| AUD-15 | High | CONFIRMED | Economy | Unbounded XP farming via contributions and transactions |
| AUD-16 | Low | CONFIRMED | Feature gap | Contribution/withdrawal notes are never captured |
| AUD-17 | High | CONFIRMED | Financial correctness | Ledger edit/delete can create negative balances; no UI |
| AUD-18 | Medium | CONFIRMED | Gamification logic | Achievement evaluation gaps and mis-wires |
| AUD-19 | Medium | CONFIRMED | Gamification logic | Secret achievement conditions wrong |
| AUD-20 | Medium | CONFIRMED | Gamification logic | Level table anomalies and title mismatch between TypeScript and SQL |
| AUD-21 | High | CONFIRMED | Feature completeness | Challenges can never start, progress or be claimed safely |
| AUD-22 | High | CONFIRMED | Economy | Shop purchase order and unimplemented power-ups |
| AUD-23 | Medium | CONFIRMED | Customisation | Theme catalogue overstates what exists |
| AUD-24 | Low | CONFIRMED | Technical debt | Dead and duplicate UI code |
| AUD-25 | Medium | CONFIRMED | Feature completeness | Budgets have no UI and limited logic |
| AUD-26 | Medium | CONFIRMED | Authentication | Auth flow gaps |
| AUD-27 | Medium | CONFIRMED | Settings/Notifications | Settings promises do nothing; export incomplete |
| AUD-28 | Medium | CONFIRMED | Dates/time zones | Mixed UTC and local day handling |
| AUD-29 | High | CONFIRMED | CI/CD | Release workflow cannot work; secret name mismatch |
| AUD-30 | Medium | CONFIRMED | Security/Privacy | Hygiene issues |
| AUD-31 | Medium | CONFIRMED | Code quality | TypeScript strictness disabled |
| AUD-32 | Medium | SUSPECTED | Performance | Redundant queries and always-on effects |
| AUD-33 | Low | CONFIRMED | Dependencies | Unused dependencies |
| AUD-34 | Medium | CONFIRMED | Testing | Test coverage is minimal |
| AUD-35 | Low | CONFIRMED | Documentation | Repo docs disagree with the code in places |
| AUD-36 | Medium | CONFIRMED | Transactions | Transaction + XP are separate calls; no edit/delete; no earning cap |
| AUD-37 | Medium | CONFIRMED | Transactions | Category picker hides categories; seeding can duplicate |
| AUD-38 | Low | CONFIRMED | Content | Challenge text hard-codes currency |
| AUD-39 | Low | CONFIRMED | Android | Android project is a stock Capacitor shell |

## Confirmed issues

### AUD-01 Client at HEAD requires a migration that is documented as unapplied

| Field | Detail |
|---|---|
| Severity / confidence | Critical / CONFIRMED |
| Area | Backend/Schema |
| Evidence | useProfile.awardRewards, spendCoins, useGoals.contributeToGoal/withdrawFromGoal and useAchievementChecker.unlock call RPCs (award_profile_rewards, spend_coins, contribute_to_goal, withdraw_from_goal, unlock_achievement) defined only in supabase/migrations/20261128120000_goal_ledger_v2.sql, whose header says 'prepared, not yet applied'. src/integrations/supabase/types.ts was hand-extended to match. |
| Impact | Against a database with only the first three migrations, every XP award (transactions, challenges), coin spend (shop), goal contribution/withdrawal and achievement unlock fails. Whether the live DB has v2 is UNKNOWN. |
| Recommended fix | Apply v2 (or replace with local logic) before any release; regenerate types from the real schema. |
| Repo notes ref | B-03, B-08, B-12 |

### AUD-02 Configured Supabase project is reported unreachable (not re-verified)

| Field | Detail |
|---|---|
| Severity / confidence | Critical / CONFIRMED |
| Area | Backend |
| Evidence | HANDOFF.md section 11 / PROGRESS.md B-01 state that the project host in .env returns NXDOMAIN. The inspection environment had no network access, so this could not be re-tested. |
| Impact | End-to-end behaviour of every feature is therefore unverified by anyone in the record; all statuses in this bible are static-analysis statuses. |
| Recommended fix | Owner decision: new backend vs local-first (this bible recommends local-first for the native rebuild). |
| Repo notes ref | B-01 |

### AUD-03 Reward function is callable for any user id; economy tables are client-writable

| Field | Detail |
|---|---|
| Severity / confidence | Critical / CONFIRMED |
| Area | Security |
| Evidence | award_profile_rewards(p_user_id, p_xp, p_coins, p_goal_completion) is SECURITY DEFINER, takes a caller-supplied user id, has no auth.uid() check and no REVOKE from PUBLIC; useProfile passes p_user_id from the client. RLS on profiles has an unrestricted UPDATE policy (any column incl. xp, coins, level); user_achievements has a self-INSERT policy; goals and goal_contributions have FOR ALL policies; weekly_challenges has an unrestricted UPDATE. |
| Impact | Any authenticated user can grant XP/coins to any account or edit their own balances, ledger rows, achievements and challenge state directly via PostgREST. The 'atomic RPC' design does not enforce anything server-side. |
| Recommended fix | If a server is kept: drop client-writable policies on economy columns, derive rewards inside SECURITY DEFINER functions from auth.uid() only, revoke PUBLIC execute. In a local-first app this becomes a data-integrity (not security) concern. |
| Repo notes ref | B-08 |

### AUD-04 SQL amount ceiling exceeds numeric(15,2)

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Financial correctness |
| Evidence | contribute_to_goal / withdraw_from_goal / update_goal_contribution reject p_amount > 999999999999999.99 (15 integer digits) but columns are DECIMAL(15,2) (13 integer digits, max 9,999,999,999,999.99). The client constant MAX_MONEY_CENTS = 999_999_999_999_999 cents is correct. |
| Impact | Values between 10 trillion and 1 quadrillion pass validation and fail with a numeric overflow instead of a clean error. Cached current_amount can also overflow when summing. |
| Recommended fix | Use 9999999999999.99 (or a far lower product limit). |

### AUD-05 Daily reward claim is a non-atomic read-modify-write that bypasses the reward function

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Gamification integrity |
| Evidence | useDailyRewards.claimDailyReward inserts the daily_rewards row, then UPDATEs profiles with coins: profile.coins + reward.coins and xp: profile.xp + reward.xp using the cached profile. It does not call award_profile_rewards and does not touch level, total_xp_earned or total_coins_earned. |
| Impact | Concurrent awards (e.g. a transaction XP RPC in flight) can be overwritten; if the profile UPDATE fails after the INSERT, the day is consumed with no reward; profiles.level goes stale and level-based achievements read the stale value. |
| Recommended fix | Single transactional claim function that checks eligibility, computes the streak and applies rewards. |
| Repo notes ref | B-08 |

### AUD-06 Streak rules are incomplete

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Gamification logic |
| Evidence | Streak only changes on a daily-reward claim; branch daysDiff === 0 is unreachable because a same-day claim is rejected earlier; gap > 1 day resets to 1; streak_freeze_available is shown but never consumed or reset; dates use the device-local day while profiles.timezone is never read. |
| Impact | UI can show a streak that has already lapsed; promised 'free weekly freeze' (plan) does not exist; travelling across time zones can double-claim or skip. |
| Recommended fix | Define streak on a stored local-date string per user timezone; implement freeze consumption and weekly refill or delete the feature. |

### AUD-07 Streak reward table pays milestone amounts every day; bonuses are text only

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Economy |
| Evidence | getStreakReward uses streak >= milestone. Days 7-13 pay 100 coins/100 XP and label 'Mystery Box' each day; 14-29 pay 250/200; 30-99 pay 1000/500; 100+ pay 5000/2000 every day. 'Mystery Box', 'Rare Power-up', 'Legendary Theme' and 'Centurion Badge' are stored in daily_rewards.bonus_reward but never granted. |
| Impact | Rapid coin inflation (a 100-day streak yields >100,000 coins) and advertised bonuses never arrive. |
| Recommended fix | Pay milestone bonuses once on the exact milestone day; grant or remove the named items. |

### AUD-08 Daily reward preview inconsistent; duplicate modals

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Gamification UX |
| Evidence | DailyRewardModal previews getStreakReward(current_streak + 1) even if the streak has lapsed (claim would reset to 1). Rewards.tsx card previews getStreakReward(current_streak) (no +1). GamificationProvider renders a global DailyRewardModal that auto-opens after 1 s when claimable AND Rewards.tsx renders its own. |
| Impact | Displayed reward can differ from the granted reward; two overlays may stack on /rewards (suspected visually, confirmed structurally). |
| Recommended fix | One source of truth computed by the same function as the claim. |
| Repo notes ref | B-13 |

### AUD-09 Transaction list capped at 100 rows; totals, analytics and achievements derive from it

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Financial correctness |
| Evidence | useTransactions .limit(100); totalIncome/totalExpenses/balance reduce over that array; Analytics and Dashboard use them; transactions_count achievements compare transactions.length. |
| Impact | Income, expenses, balance, charts and savings rate become wrong after 100 transactions; 'Accountant Mode' (500) and 'Finance Master' (1000) can never unlock. |
| Recommended fix | Aggregate in the database/DAO (SUM/COUNT), paginate the list. |
| Repo notes ref | B-06 |

### AUD-10 Transaction amounts bypass the money library

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Financial correctness |
| Evidence | AddTransactionSheet uses parseFloat(amount) and sends a JS number; input is type=number without step; no 2-decimal rule; currency prefix hard-coded to 'R' for ZAR else '$'. |
| Impact | Amounts such as 10.005 are stored/rounded by Postgres silently; wrong currency symbol for 13 of 15 currencies. |
| Recommended fix | Parse with parseMoneyToCents (or the Rust core) everywhere; format by currency code. |
| Repo notes ref | B-05 |

### AUD-11 Inconsistent money display and float aggregation

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Financial correctness |
| Evidence | Dashboard, Transactions, Analytics use Number(x).toLocaleString() with a symbol from CURRENCIES; sums are float reductions; Dashboard goal progress = current/target*100 unclamped and NaN/Infinity for target 0; CURRENCIES has ambiguous symbols (JPY/CNY both ¥, USD/MXN both $). |
| Impact | Rounding drift, wrong decimals for zero-decimal currencies, progress bars >100%. |
| Recommended fix | One formatter keyed by ISO 4217 minor-unit exponent. |
| Repo notes ref | B-05 |

### AUD-12 Savings and spending are not separated

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Product/Domain |
| Evidence | goal_contributions never creates or links to a transaction; Dashboard balance = income - expenses; Analytics savings rate = (income - expenses)/income. |
| Impact | The savings-first promise is not reflected in headline numbers; money moved to goals is invisible to the balance. |
| Recommended fix | Define a single money model: either contributions are transfers out of 'available' or goals are a separate virtual envelope; document and test it. |
| Repo notes ref | B-07 |

### AUD-13 Archive state and ledger functions disagree

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Financial correctness |
| Evidence | Client archives with status='cancelled' (useGoals.setGoalStatus). v2 RPCs guard with archived_at IS NULL, which the client never sets, and recompute_goal_balance rewrites status to 'active' or 'completed' from the balance. |
| Impact | Archived goals can still accept contributions/withdrawals via RPC and silently return to the Active list; restore ignores balance >= target. |
| Recommended fix | One archive representation (nullable archived_at), status derived not stored. |

### AUD-14 Editing a goal does not re-evaluate completion

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Financial correctness |
| Evidence | updateGoal performs a direct UPDATE of target_amount; status and completion_reward_granted change only inside recompute/contribute. UI Completed cards print the target as the saved amount. |
| Impact | Inconsistent states: balance >= target but 'active', or 'completed' after raising the target. |
| Recommended fix | Derive completion from (balance >= target) at read time; reward once with an idempotency key. |

### AUD-15 Unbounded XP farming via contributions and transactions

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Economy |
| Evidence | contribute_to_goal awards a fixed 15 XP for every non-completing contribution (min 0.01) with no cap or cooldown; withdraw has no reversal; each transaction awards 10 XP with no cap. Goal completion reward is guarded by completion_reward_granted but coin amount 100 and XP 15 are hard-coded in SQL while constants.ts holds a second copy. |
| Impact | Contribute/withdraw loops generate unlimited XP and level-ups; economy values live in two places. |
| Recommended fix | Daily XP caps, minimum meaningful amounts, idempotent reward ledger; single constants source. |

### AUD-16 Contribution/withdrawal notes are never captured

| Field | Detail |
|---|---|
| Severity / confidence | Low / CONFIRMED |
| Area | Feature gap |
| Evidence | Goals.tsx calls contributeToGoal/withdrawFromGoal with goalId and amount only; p_note is always null. |
| Impact | History shows 'No note' for every entry. |
| Recommended fix | Add note field. |

### AUD-17 Ledger edit/delete can create negative balances; no UI

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Financial correctness |
| Evidence | update_goal_contribution and delete_goal_contribution recompute the SUM without checking the result is >= 0 and without regard to later withdrawals. No hook or screen calls them. |
| Impact | If wired up as-is, deleting an early contribution could leave a negative goal balance. |
| Recommended fix | Validate non-negative running balance after every mutation (Rust ledger function). |

### AUD-18 Achievement evaluation gaps and mis-wires

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Gamification logic |
| Evidence | useAchievementChecker: no handler for budget_months_under, balance_recovery, coins_earned (stub), time_logged, single_transaction in bulk; goals_created counts archived goals; savings_total sums cached goal balances including archived/cancelled goals; level_reached reads cached profile.level; Dashboard triggers the check only when transactions.length > 0 and only on [profile, categories.length] changes; no check after a contribution; sequential awaited RPCs per achievement. |
| Impact | Goal-only users never receive goal achievements until they log a transaction or claim a daily reward; multiple badges unreachable. |
| Recommended fix | Event-driven evaluation (after each domain event) over a snapshot, in one pure function. |
| Repo notes ref | B-09, B-10, B-11 |

### AUD-19 Secret achievement conditions wrong

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Gamification logic |
| Evidence | AddTransactionSheet: if hour < 6 -> early_bird else if hour < 5 -> night_owl (second branch unreachable). night_owl description says 2am. big_spender triggers at amount >= 1000 while the seed says 'over 10,000'; applies to income as well as expenses. |
| Impact | night_owl cannot unlock; big_spender unlocks 10x too easily. |
| Recommended fix | Define windows/thresholds in one table and test. |
| Repo notes ref | B-11 |

### AUD-20 Level table anomalies and title mismatch between TypeScript and SQL

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Gamification logic |
| Evidence | Computed from constants.ts getLevelInfo vs SQL calculate_level/get_level_title: numeric levels agree; level 10 covers XP 4500-5999 (two bands); titles differ for XP 5000-5999 (TS Gem Hoarder vs SQL Coin Collector, level 10), at level 25 (TS Savings Champion vs SQL Gem Hoarder) and level 50 (TS Wealth Wizard vs SQL Savings Champion). No level cap. |
| Impact | Title shown in UI may differ from what SQL would report; level-10 band is 1500 XP wide. |
| Recommended fix | Single generated level table; decide level cap. |

### AUD-21 Challenges can never start, progress or be claimed safely

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Feature completeness |
| Evidence | No code inserts weekly_challenges rows or evaluates progress; useChallenges.claimReward updates reward_claimed without checking its current value and then awards XP and coins in two further calls; progress/is_completed can be set directly by the client. |
| Impact | Challenges page is permanently empty; if rows were inserted manually, rewards could be double-claimed on retry. |
| Recommended fix | Generate challenges deterministically per week; progress evaluator in the domain layer; claim as one transaction. |
| Repo notes ref | B-14 |

### AUD-22 Shop purchase order and unimplemented power-ups

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | Economy |
| Evidence | usePowerups.purchasePowerup writes inventory first and calls spend_coins afterwards; affordability uses cached profile.coins. Only 2x_xp is consumed (AddTransactionSheet); coin_magnet/lucky_day multipliers, budget_shield, time_warp, crystal_ball have no effect; GamificationContext xpMultiplier = 1 constant; lucky_day is described as 25% chance but modelled as a 1.25 multiplier. |
| Impact | Power-ups can be obtained without payment if the spend fails; five of six power-ups do nothing. |
| Recommended fix | Purchase in one transaction; implement or remove each power-up. |

### AUD-23 Theme catalogue overstates what exists

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Customisation |
| Evidence | THEMES lists 160 ids with cost 0 and UI says 'All Free!'; ~54 ids have CSS selectors in index.css; 20 have ThemeContext effect configs. useUserThemes.isThemeUnlocked always returns true; user_themes table unused. Theme application exists in three places (ThemeContext.applyThemeClass, useUserThemes.applyTheme, Onboarding.handleComplete); applyTheme for classic-lucy sets className = '' (removing every root class) whereas ThemeContext adds theme-classic-lucy. |
| Impact | Selecting 106 themes changes nothing; inconsistent root class handling can drop other classes. |
| Recommended fix | Ship only complete themes; one theme engine; data-driven theme tokens. |
| Repo notes ref | B-17 |

### AUD-24 Dead and duplicate UI code

| Field | Detail |
|---|---|
| Severity / confidence | Low / CONFIRMED |
| Area | Technical debt |
| Evidence | No importers found for: ImmersiveCard, GlassCard, LiquidProgress, AnimatedLucy, AchievementToast, LevelUpToast, PremiumXpBar (only caller of triggerCelebration), pages/Index.tsx, useBudgetAlerts. CelebrationOverlay is mounted but cannot fire. |
| Impact | Bundle weight, confusion about the real implementation. |
| Recommended fix | Delete; port only the live behaviour. |

### AUD-25 Budgets have no UI and limited logic

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Feature completeness |
| Evidence | useBudgets exposes add/update/delete but no screen calls them; spend is summed only for the calendar month regardless of period; percentage is clamped to 100 so over-budget amount is lost; rollover columns unused; budgets with null category_id show spent 0. |
| Impact | Budget achievements, budget_boss challenge and Lucy budget messages are unreachable. |
| Recommended fix | Decide keep/drop; if kept, build CRUD and period maths in the domain core. |

### AUD-26 Auth flow gaps

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Authentication |
| Evidence | signUp passes emailRedirectTo = window.location.origin (WebView origin; no deep-link intent filters in AndroidManifest); Auth.tsx navigates to /onboarding after signUp without checking for a session; useAuth is instantiated by every hook that needs the user (one auth listener per instance); no password reset; Settings has its own sign-out. |
| Impact | E-mail confirmation (if enabled) strands the user on onboarding without a session. |
| Recommended fix | Single AuthProvider; handle 'confirm e-mail' state; deep links if cloud auth is kept. |
| Repo notes ref | B-24 |

### AUD-27 Settings promises do nothing; export incomplete

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Settings/Notifications |
| Evidence | Notification switches are React state only; no scheduler, plugin or permission exists; both quick links route to /rewards; export omits goal_contributions and other tables; version label 'v1.0.0' is hard-coded (package.json 0.0.0, Android versionName 1.0). |
| Impact | Users believe reminders are on; ledger history is lost on export. |
| Recommended fix | Persist preferences, implement or remove, export every table. |
| Repo notes ref | B-21 |

### AUD-28 Mixed UTC and local day handling

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Dates/time zones |
| Evidence | AddTransactionSheet and useTransactions default the date to new Date().toISOString().split('T')[0] (UTC); Analytics last-7-days and Transactions Today/Yesterday also use UTC strings; useDailyRewards uses date-fns format(new Date(), 'yyyy-MM-dd') (local); profiles.timezone ignored. |
| Impact | Users east/west of UTC get the wrong 'today' near midnight; claims and transactions can disagree about the day. |
| Recommended fix | Store a local calendar date plus timezone and use one date service. |

### AUD-29 Release workflow cannot work; secret name mismatch

| Field | Detail |
|---|---|
| Severity / confidence | High / CONFIRMED |
| Area | CI/CD |
| Evidence | release.yml runs './gradlew assembleDevDebug--no-daemon' (missing space; task does not exist, no flavors) and uploads from apk/prod/release; keystore is restored but app/build.gradle has no signingConfig; scripts/increment-version.js uses 'import ... assert {type:"json"}' (parse error in the repo's ESLint; syntax removed in newer Node/V8 - SUSPECTED for Node 22) and only edits package.json, not Android versionCode/versionName. build-android.yml exports VITE_SUPABASE_ANON_KEY while code reads VITE_SUPABASE_PUBLISHABLE_KEY. The debug build reportedly passes (per HANDOFF) - not re-run. |
| Impact | No signed release APK can be produced; CI secret is ignored (the committed .env supplies values). |
| Recommended fix | Fix flavors/signing; single version source; align env names. |
| Repo notes ref | B-22 |

### AUD-30 Hygiene issues

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Security/Privacy |
| Evidence | .env (URL, project id, anon key) is committed (acceptable by Supabase design but should be excluded); AndroidManifest allowBackup=true with session in WebView localStorage; no network-security-config; Google Fonts are fetched from the CDN at runtime (privacy, offline failure); viewport meta sets user-scalable=no (accessibility); index.html og:image points to lovable.dev; .roxum_source.json leaks a local device path; android/app/android/gradle.properties and gradle.properties.save are stray files with a codespace SDK path. |
| Impact | Minor privacy/accessibility and repository cleanliness issues. |
| Recommended fix | Clean before any publication. |
| Repo notes ref | B-23 |

### AUD-31 TypeScript strictness disabled

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Code quality |
| Evidence | tsconfig.json: strictNullChecks false, noImplicitAny false; tsconfig.app.json strict false. |
| Impact | Null/undefined errors are not caught by the compiler. |
| Recommended fix | Use Kotlin null-safety + Rust types in the rebuild. |

### AUD-33 Unused dependencies

| Field | Detail |
|---|---|
| Severity / confidence | Low / CONFIRMED |
| Area | Dependencies |
| Evidence | No imports outside src/components/ui for: next-themes, react-hook-form, @hookform/resolvers, embla-carousel-react, input-otp, react-day-picker, react-resizable-panels, cmdk, vaul; those packages exist only for shadcn files that no page imports. No source file imports @capacitor/core, so the native bridge is unused. lovable-tagger is a dev-only vendor plugin. |
| Impact | Larger install and attack surface. |
| Recommended fix | Not applicable to the native rebuild. |

### AUD-34 Test coverage is minimal

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Testing |
| Evidence | src/test: money.test.ts (11 tests) and example.test.ts (expect(true).toBe(true)); Android contains only the Capacitor placeholder tests (package com.getcapacitor.myapp). Repo docs report 12 passing tests (not re-run here). |
| Impact | No tests for hooks, levels, streaks, achievements, ledger RPCs or UI. |
| Recommended fix | Test-first Rust core with golden vectors. |
| Repo notes ref | B-26 |

### AUD-35 Repo docs disagree with the code in places

| Field | Detail |
|---|---|
| Severity / confidence | Low / CONFIRMED |
| Area | Documentation |
| Evidence | HANDOFF says 32 seeded achievements; the seed contains 31 (counted). Onboarding promises a 'New Friend' achievement that does not exist. HANDOFF section 6 labels useBudgets mutations as unused UI (true) but PROGRESS section 3 marks budgets as foundation 'to preserve'. HANDOFF says weekly_challenges is 'never created' (true). |
| Impact | Readers can over-trust the handoff. |
| Recommended fix | Treat this bible as authoritative; re-verify on rebuild. |

### AUD-36 Transaction + XP are separate calls; no edit/delete; no earning cap

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Transactions |
| Evidence | AddTransactionSheet awaits addTransaction then addXp; a failure of the second leaves an XP-less transaction; transactions.xp_earned column (default 10) does not reflect the multiplier; updateTransaction/deleteTransaction have no UI. |
| Impact | Inconsistent XP history; mistakes cannot be corrected. |
| Recommended fix | Single operation returning the reward; edit/delete with reward reversal policy. |

### AUD-37 Category picker hides categories; seeding can duplicate

| Field | Detail |
|---|---|
| Severity / confidence | Medium / CONFIRMED |
| Area | Transactions |
| Evidence | useCategories orders by name and AddTransactionSheet shows slice(0, 8): Bills & Utilities, Education, Entertainment, Food & Dining, Freelance, Gift, Groceries, Healthcare. Investment, Other, Salary, Shopping and Transportation are not selectable (Salary is the main income category). initializeCategories is check-then-insert from a Dashboard effect with no UNIQUE(user_id,name) - a double effect run could insert 26 rows (SUSPECTED). |
| Impact | Users cannot categorise as Salary/Shopping/Transportation; possible duplicate categories. |
| Recommended fix | Scrollable full list; unique constraint. |

### AUD-38 Challenge text hard-codes currency

| Field | Detail |
|---|---|
| Severity / confidence | Low / CONFIRMED |
| Area | Content |
| Evidence | CHALLENGE_DEFINITIONS descriptions embed '$50', '$100', '$50' regardless of profile currency; targets are plain numbers without currency scaling. |
| Impact | Wrong for non-USD users. |
| Recommended fix | Parameterise by currency. |

### AUD-39 Android project is a stock Capacitor shell

| Field | Detail |
|---|---|
| Severity / confidence | Low / CONFIRMED |
| Area | Android |
| Evidence | Fixed versionCode 1 / versionName 1.0; minifyEnabled false; no signingConfigs; INTERNET is the only permission; manifest has no notification permission or deep links; unit-test stubs under com.getcapacitor.myapp. |
| Impact | Not production ready as a native app. |
| Recommended fix | Rebuilt natively. |

## Suspected issues (need a runtime check)

### AUD-32 Redundant queries and always-on effects

| Field | Detail |
|---|---|
| Severity / confidence | Medium / SUSPECTED |
| Area | Performance |
| Evidence | GamificationProvider (root) instantiates useProfile, useDailyRewards, useAchievementChecker (which also loads transactions, goals, budgets, achievements) on every route including /auth. Every AppLayout also mounts AddTransactionSheet (5 hooks). Each hook calls useAuth (separate subscription). QueryClient has default options. Full-screen particle layer on every page. Vite build >500 kB chunk warning per repo notes. |
| Impact | Extra network/CPU/battery use on mid-range phones; cannot be measured statically. |
| Recommended fix | Profile on device; share a single auth/session provider. |
| Repo notes ref | B-24 |

## Unresolved questions

1. Q1. Backend: does the owner want a new cloud backend, or a fully local-first app? (B-01 is unresolved in the repo.)
2. Q2. Was the v2 ledger migration ever applied anywhere? The repo says no; the live state is unknown.
3. Q3. Who is the intended user? No document states an audience or age range; this bible only infers 'general mobile consumers' from copy and tone.
4. Q4. Should 'savings' be a transfer out of spendable balance, or a virtual envelope? (AUD-12)
5. Q5. Should budgets, recurring transactions, challenges and power-ups be kept, redesigned, or dropped? Each has data layers but no working UI/logic.
6. Q6. Is real-money integration (bank sync) in scope? Nothing in the repo implies it.
7. Q7. Are the 160 theme names a design target, or should only the 54 with CSS (or a smaller curated set) be rebuilt?
8. Q8. Is there existing production user data that must be migrated? None can be assessed from the repo.
9. Q9. Which locales/currencies must be supported at launch (minor-unit exponents differ)?
10. Q10. Are screenshots/brand assets (Lucy illustration) available outside the repo? The repo contains only emoji-based mascot art and default Capacitor launcher/splash images.

## Parts not inspected

- No running application: dependencies are not installed (no node_modules) and the sandbox had no network, so the app, tests, lint, tsc and builds were NOT executed. Test/lint/build results quoted from PROGRESS.md/HANDOFF.md are attributed to those files and are unverified here.
- Live Supabase project and any deployed data: unreachable (and reported dead). Database state, applied migrations, auth settings and RLS in production are unknown.
- Screenshots: none could be captured (see UI chapter). No screenshots exist in the repository.
- Git history: the zip contains no .git directory; commit hashes cited in HANDOFF/PROGRESS (e.g. 56db995, 2af38a0) could not be checked. The GitHub URL in the task brief was not fetched.
- src/components/ui/*: 49 shadcn/Radix wrapper files were catalogued but not read line by line (generated code).
- src/index.css: 2,187 lines of theme CSS inspected structurally (variables, theme selectors, keyframes, reduced-motion) but individual theme palettes were not reviewed one by one; only a sample of primary colours was extracted.
- Visual-effect components (ParticleSystem, ThemeBackground, CelebrationEffects, LiquidProgress, ImmersiveCard, GlassCard, AnimatedLucy, LucyMascot internals, Premium toasts) were skimmed for structure, timings and wiring rather than every animation parameter.
- package-lock.json and bun.lockb (two lockfiles present) were not analysed; exact resolved versions are therefore not listed - only the semver ranges in package.json.
- Binary Android assets (launcher icons, splash PNGs) were listed, not viewed.
