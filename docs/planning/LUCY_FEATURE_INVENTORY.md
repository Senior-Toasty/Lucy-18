# Lucy Feature Inventory

_Generated 2026-11-29 from the Lucy Project Bible data set. Static analysis only; see LUCY_PROJECT_BIBLE.pdf for method and limits._

Status vocabulary: VERIFIED / PARTIAL / INCOMPLETE / UNKNOWN (static reading; nothing executed). Parity: PRESERVE / IMPROVE / REBUILD / DECIDE / EXCLUDE.

## Summary

| Status | Count |
|---|---|
| VERIFIED | 4 |
| PARTIAL | 29 |
| INCOMPLETE | 7 |
| UNKNOWN | 0 |
| Total | 40 |

## Index

| ID | Feature | Status | Parity | Issues |
|---|---|---|---|---|
| F-01 | Email/password sign-up | PARTIAL | DECIDE | AUD-26 |
| F-02 | Email/password sign-in and session persistence | VERIFIED | DECIDE | AUD-26, AUD-32 |
| F-03 | Sign-out and route protection | PARTIAL | REBUILD | AUD-26 |
| F-04 | Onboarding wizard | PARTIAL | PRESERVE | AUD-23, AUD-35 |
| F-05 | Profile creation trigger | VERIFIED | REBUILD | AUD-06 |
| F-06 | Home dashboard | PARTIAL | REBUILD | AUD-09, AUD-11, AUD-12 |
| F-07 | Create goal | VERIFIED | PRESERVE | AUD-18 |
| F-08 | Edit goal | PARTIAL | IMPROVE | AUD-14 |
| F-09 | Archive / restore goal | PARTIAL | IMPROVE | AUD-13 |
| F-10 | Goal list & circular progress | VERIFIED | PRESERVE | AUD-14 |
| F-11 | Add contribution | PARTIAL | PRESERVE | AUD-04, AUD-15, AUD-16 |
| F-12 | Withdraw from goal | PARTIAL | PRESERVE | AUD-13, AUD-16 |
| F-13 | Goal history (ledger view) | PARTIAL | IMPROVE | AUD-17 |
| F-14 | Savings total / progress across goals | INCOMPLETE | REBUILD | AUD-12, AUD-18 |
| F-15 | Add transaction (income/expense) | PARTIAL | PRESERVE | AUD-10, AUD-28, AUD-36, AUD-37 |
| F-16 | Transaction history, search, filter | PARTIAL | PRESERVE | AUD-09, AUD-28 |
| F-17 | Edit / delete transaction | INCOMPLETE | IMPROVE | AUD-36 |
| F-18 | Categories | PARTIAL | PRESERVE | AUD-37 |
| F-19 | Recurring, tags, receipts | INCOMPLETE | DECIDE | - |
| F-20 | Budgets and budget alerts | INCOMPLETE | DECIDE | AUD-18, AUD-25 |
| F-21 | Analytics page | PARTIAL | REBUILD | AUD-09, AUD-12, AUD-28 |
| F-22 | JSON data export | PARTIAL | PRESERVE | AUD-27 |
| F-23 | XP and levels | PARTIAL | PRESERVE | AUD-05, AUD-20 |
| F-24 | Coins and economy | PARTIAL | REBUILD | AUD-07, AUD-22 |
| F-25 | Daily reward claim | PARTIAL | PRESERVE | AUD-05, AUD-07, AUD-08 |
| F-26 | Streaks and streak freeze | PARTIAL | REBUILD | AUD-06 |
| F-27 | Achievements and badges | PARTIAL | PRESERVE | AUD-18 |
| F-28 | Secret achievements | PARTIAL | IMPROVE | AUD-19 |
| F-29 | Weekly challenges | INCOMPLETE | DECIDE | AUD-21 |
| F-30 | Power-ups and shop | PARTIAL | DECIDE | AUD-22 |
| F-31 | Level-up and achievement celebrations | PARTIAL | PRESERVE | AUD-24 |
| F-32 | Milestones (goal milestones) | INCOMPLETE | REBUILD | AUD-24 |
| F-33 | Lucy mascot | PARTIAL | REBUILD | AUD-24 |
| F-34 | Theme catalogue and application | PARTIAL | REBUILD | AUD-23 |
| F-35 | Backgrounds, particles and effects | PARTIAL | REBUILD | AUD-24, AUD-32 |
| F-36 | Settings screen | PARTIAL | IMPROVE | AUD-27 |
| F-37 | Currency handling | PARTIAL | REBUILD | AUD-11 |
| F-38 | Notifications | INCOMPLETE | REBUILD | AUD-27 |
| F-39 | Android wrapper (Capacitor) | PARTIAL | EXCLUDE | AUD-29, AUD-30, AUD-39 |
| F-40 | CI/CD and tests | PARTIAL | REBUILD | AUD-29, AUD-34 |

## Authentication & onboarding

### F-01 Email/password sign-up

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: DECIDE |
| Purpose | Create a Supabase account; profile row is created by a DB trigger. |
| User experience | Auth page toggles login/sign-up; sign-up asks display name, email, password (show/hide). Toast, then navigates to /onboarding. |
| Existing implementation | useAuth.signUp -> supabase.auth.signUp with emailRedirectTo = window.location.origin and user metadata display_name. Zod schema: email valid, password >= 6, displayName >= 2 (optional). |
| Source files | src/pages/Auth.tsx; src/hooks/useAuth.ts; supabase/migrations/20260126161648 (handle_new_user trigger) |
| Data dependencies | auth.users, profiles |
| Business rules | Password min 6. Duplicate email message matched by substring 'already registered'. |
| Bugs / limitations | Navigates to /onboarding even if e-mail confirmation is required and no session exists. Redirect URL is the WebView origin (not a deep link) so confirmation links cannot return into the Capacitor app. No password reset, no social login, no account deletion. Related: AUD-26 |

### F-02 Email/password sign-in and session persistence

| Field | Detail |
|---|---|
| Status | VERIFIED  /  Parity: DECIDE |
| Purpose | Authenticate returning users and keep them signed in. |
| User experience | Login form; on success toast 'Welcome back' and navigate to '/'. Session survives restarts. |
| Existing implementation | supabase.auth.signInWithPassword; client created with localStorage storage, persistSession, autoRefreshToken. |
| Source files | src/hooks/useAuth.ts; src/integrations/supabase/client.ts |
| Data dependencies | auth session (localStorage) |
| Business rules | Error text 'Invalid login' mapped to a friendly message. |
| Bugs / limitations | Each component calling useAuth (directly or via useProfile, useGoals, ...) opens its own onAuthStateChange subscription and getSession call. Related: AUD-26, AUD-32 |

### F-03 Sign-out and route protection

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: REBUILD |
| Purpose | Leave the session; keep unauthenticated users out of app screens. |
| User experience | Settings 'Log Out' button. Every page redirects to /auth when unauthenticated (visible flash of skeleton possible). |
| Existing implementation | Settings.handleLogout calls supabase.auth.signOut then navigate('/auth'). Protection is a per-page useEffect; there is no route guard component. useAuth.signOut exists but is unused by Settings. |
| Source files | src/pages/Settings.tsx; each page in src/pages/*.tsx |
| Data dependencies | auth session |
| Business rules | Redirect when !loading && !isAuthenticated. |
| Bugs / limitations | No error boundary, no central guard; duplicate sign-out implementations. Related: AUD-26 |

### F-04 Onboarding wizard

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Collect name, currency and starting theme; mark onboarding complete. |
| User experience | 5 steps (Welcome, Name, Currency, Theme, Ready) with progress dots. Theme step offers only the 4 'Core' themes. Final screen promises '+100 Coins starting bonus' and a 'New Friend' achievement. |
| Existing implementation | updateProfile({display_name, currency, theme, onboarding_completed:true}); sets documentElement.className directly. Dashboard redirects to /onboarding while onboarding_completed is false. |
| Source files | src/pages/Onboarding.tsx; src/pages/Dashboard.tsx |
| Data dependencies | profiles |
| Business rules | 100 coins is the column default at profile creation (not an onboarding event). No 'New Friend' achievement exists in the 31 seeded definitions. |
| Bugs / limitations | Promised achievement does not exist (false promise). No goal-setting step although the original plan listed 'initial goal setting'. Theme applied by overwriting the whole className, discarding any other root classes. Related: AUD-23, AUD-35 |

### F-05 Profile creation trigger

| Field | Detail |
|---|---|
| Status | VERIFIED  /  Parity: REBUILD |
| Purpose | Guarantee one profile per user with default gamification state. |
| User experience | Invisible. |
| Existing implementation | Postgres trigger on auth.users insert -> handle_new_user() inserts profiles(user_id, display_name = metadata or e-mail prefix). Defaults: xp 0, level 1, coins 100, streak 0, currency USD, theme classic-lucy, timezone UTC, streak_freeze_available true. |
| Source files | supabase/migrations/20260126161648_*.sql |
| Data dependencies | profiles |
| Business rules | One profile per user (UNIQUE user_id). |
| Bugs / limitations | profiles.timezone is never read by the client. Related: AUD-06 |

## Dashboard

### F-06 Home dashboard

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: REBUILD |
| Purpose | At-a-glance status: greeting, Lucy message, level, balance, goals, recent activity. |
| User experience | Mascot + greeting by hour; streak and coin chips; settings button; daily-reward banner when claimable; Lucy message; level/XP card; Income/Expense cards; Current Balance; up to 2 active goals; 3 recent transactions; empty state. |
| Existing implementation | Composes useProfile, useTransactions, useBudgets, useGoals, useCategories, useDailyRewards, useAchievementChecker. Seeds default categories when none exist; runs achievement check when profile loaded and transactions.length > 0. |
| Source files | src/pages/Dashboard.tsx |
| Data dependencies | profiles, transactions(100), goals, budgets, categories, daily_rewards |
| Business rules | Lucy expression: over budget -> concerned; streak >= 7 -> celebrating; balance > 0 -> happy; else thinking. Message priority: streak > over budget > near budget > welcome. |
| Bugs / limitations | Not savings-first (product direction in HANDOFF): leads with income/expense/balance. Totals computed from the 100-row cap with Number().toLocaleString(). Goal progress here is not clamped and divides by target (NaN/Infinity if 0). No recent contributions, no deadlines, no total saved. Related: AUD-09, AUD-11, AUD-12 |

## Savings goals

### F-07 Create goal

| Field | Detail |
|---|---|
| Status | VERIFIED  /  Parity: PRESERVE |
| Purpose | Define a savings target. |
| User experience | Bottom sheet: name, optional description, target amount (type=number, 2 decimals), optional deadline, 12 icons, 6 colours. |
| Existing implementation | parseMoneyToCents(target) must be > 0; insert into goals via useGoals.addGoal with target_amount = cents/100 (a JS float). |
| Source files | src/pages/Goals.tsx; src/hooks/useGoals.ts; src/lib/money.ts |
| Data dependencies | goals |
| Business rules | Name required (trimmed); target > 0, max 2 decimals (rejects 1.005). |
| Bugs / limitations | Goal-created achievement counts archived goals. No per-goal settings, categories or milestone configuration. Related: AUD-18 |

### F-08 Edit goal

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: IMPROVE |
| Purpose | Change name, description, target, deadline, icon, colour. |
| User experience | Same sheet pre-filled ('Edit Goal'); available on Active and Completed cards. |
| Existing implementation | useGoals.updateGoal performs a direct UPDATE on goals (RLS permits any column). |
| Source files | src/pages/Goals.tsx; src/hooks/useGoals.ts |
| Data dependencies | goals |
| Business rules | Same validation as create. |
| Bugs / limitations | Changing the target does not recompute status; a goal can sit 'active' while balance >= target (or 'completed' while below a raised target) until the next ledger RPC. completion_reward_granted is never reset. Related: AUD-14 |

### F-09 Archive / restore goal

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: IMPROVE |
| Purpose | Retire a goal without deleting its ledger. |
| User experience | Archive button on Active/Completed cards; 'Archived' section with Restore. |
| Existing implementation | setGoalStatus sets status='cancelled' / 'active' (direct UPDATE). Hard delete is not offered; ledger FK is ON DELETE CASCADE in applied schema and RESTRICT in the pending migration. |
| Source files | src/pages/Goals.tsx; src/hooks/useGoals.ts |
| Data dependencies | goals.status |
| Business rules | Archived goals keep contributions. |
| Bugs / limitations | The pending migration's RPCs gate on goals.archived_at, which the client never sets. Archived ('cancelled') goals can still receive ledger entries by RPC and recompute_goal_balance will overwrite status. Restore sets 'active' regardless of balance. Related: AUD-13 |

### F-10 Goal list & circular progress

| Field | Detail |
|---|---|
| Status | VERIFIED  /  Parity: PRESERVE |
| Purpose | Show progress per goal. |
| User experience | Sections Active / Completed / Archived. Each active card: animated SVG ring (88px) with icon, %, remaining amount; 'x of y'; deadline; thin colour bar. |
| Existing implementation | progressPercent(currentCents, targetCents) clamped 0-100; CircularProgress uses framer-motion stroke-dashoffset and useReducedMotion; role=progressbar with aria values. |
| Source files | src/components/goals/CircularProgress.tsx; src/pages/Goals.tsx; src/lib/money.ts |
| Data dependencies | goals.current_amount (cached), goals.target_amount |
| Business rules | Display clamped to 100%; overfunding stays in the stored balance; remaining = max(0, target - current). |
| Bugs / limitations | Completed card prints the target as 'saved', not the real balance. Deadline is display-only (no overdue state, no reminders, no pace projection). Related: AUD-14 |

## Contributions & withdrawals

### F-11 Add contribution

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Record money added to a goal; reward the user. |
| User experience | 'Add Contribution' sheet: amount input, 'x remaining'. Toast shows XP (and coins on completion). |
| Existing implementation | rpc contribute_to_goal(p_goal_id, p_amount, p_note): validates amount, locks goal row, inserts ledger row, recompute_goal_balance, rewards via award_profile_rewards. Requires pending migration v2. |
| Source files | src/pages/Goals.tsx; src/hooks/useGoals.ts; supabase/migrations/20261128120000_goal_ledger_v2.sql |
| Data dependencies | goals, goal_contributions, profiles |
| Business rules | Amount > 0, <= 2 decimals. Non-completing contribution = +15 XP, 0 coins. Completing contribution (first time only) = goal.xp_reward (default 500) + 100 coins and goals_completed +1. |
| Bugs / limitations | UI never sends a note. No cap on the 15 XP award, so contribute/withdraw loops farm XP. Not available for completed goals. SQL upper bound 999999999999999.99 exceeds numeric(15,2). Related: AUD-04, AUD-15, AUD-16 |

### F-12 Withdraw from goal

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Take money back out of a goal. |
| User experience | 'Withdraw' sheet with available balance, red confirm button; client rejects amounts above the cached balance. |
| Existing implementation | rpc withdraw_from_goal validates against the ledger SUM (contributions minus withdrawals, excluding is_deleted), inserts a 'withdrawal' row, recomputes. Requires migration v2. |
| Source files | src/pages/Goals.tsx; src/hooks/useGoals.ts; migration v2 |
| Data dependencies | goals, goal_contributions |
| Business rules | Cannot exceed ledger balance. Completed goals show no withdraw control; a withdrawal flips status back to 'active'. |
| Bugs / limitations | Notes never captured; no XP deducted; no reward reversal if a completed goal is drained. Related: AUD-13, AUD-16 |

### F-13 Goal history (ledger view)

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: IMPROVE |
| Purpose | Show contributions and withdrawals for a goal. |
| User experience | 'History' bottom sheet with loading skeleton, error and empty states; +/- amount, note, timestamp. |
| Existing implementation | useGoalContributions reads goal_contributions and filters is_deleted client side. |
| Source files | src/components/goals/GoalHistorySheet.tsx; src/hooks/useGoalContributions.ts |
| Data dependencies | goal_contributions |
| Business rules | Read-only. |
| Bugs / limitations | RPCs update_goal_contribution / delete_goal_contribution exist but have no hook or UI. Edit/delete can drive the balance negative (no check). Related: AUD-17 |

## Savings progress

### F-14 Savings total / progress across goals

| Field | Detail |
|---|---|
| Status | INCOMPLETE  /  Parity: REBUILD |
| Purpose | Show how much the user has saved overall. |
| User experience | No dedicated screen. Sum of goal balances is used internally only by the achievement checker. |
| Existing implementation | useAchievementChecker sums fromDbAmount(goal.current_amount) across all goals (including archived). |
| Source files | src/hooks/useAchievementChecker.ts |
| Data dependencies | goals |
| Business rules | Definition of 'total saved' is implicit. |
| Bugs / limitations | No lifetime counter; savings and spending are not separated; Analytics savings rate ignores goals. Related: AUD-12, AUD-18 |

## Transactions

### F-15 Add transaction (income/expense)

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Log income or expenses and earn XP. |
| User experience | Global '+' FAB in bottom nav opens a sheet: type toggle, amount, description, category grid, date, notes. |
| Existing implementation | parseFloat(amount) > 0; insert into transactions; then addXp(10 x 2x-XP multiplier); then special-achievement and general checks. |
| Source files | src/components/transactions/AddTransactionSheet.tsx; src/hooks/useTransactions.ts; src/components/layout/BottomNav.tsx |
| Data dependencies | transactions, categories, profiles, user_powerups |
| Business rules | Base 10 XP per transaction, no daily cap; date defaults to the UTC date string. |
| Bugs / limitations | Uses parseFloat (no 2-dp validation); currency symbol hard-coded to R for ZAR else $; only first 8 categories alphabetically are selectable (Salary, Shopping, Transportation, Investment, Other are hidden); XP award is a separate call after insert; tags/recurring/receipt fields unreachable. Related: AUD-10, AUD-28, AUD-36, AUD-37 |

### F-16 Transaction history, search, filter

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Browse past transactions. |
| User experience | Income/Expense summary cards, search box, All/Income/Expense chips, list grouped by date with Today/Yesterday labels, empty state. |
| Existing implementation | useTransactions loads latest 100 by transaction_date, joined with categories; filtering is client-side by description/category name. |
| Source files | src/pages/Transactions.tsx; src/hooks/useTransactions.ts |
| Data dependencies | transactions(100), categories |
| Business rules | Totals come from the capped list. |
| Bugs / limitations | No pagination; summaries and analytics become wrong beyond 100 rows; no edit/delete UI although hooks exist; Today/Yesterday use UTC date strings. Related: AUD-09, AUD-28 |

### F-17 Edit / delete transaction

| Field | Detail |
|---|---|
| Status | INCOMPLETE  /  Parity: IMPROVE |
| Purpose | Correct mistakes. |
| User experience | Not reachable. |
| Existing implementation | updateTransaction and deleteTransaction mutations exist in useTransactions with no caller. |
| Source files | src/hooks/useTransactions.ts |
| Data dependencies | transactions |
| Business rules | - |
| Bugs / limitations | Users cannot fix a wrong entry. Related: AUD-36 |

### F-18 Categories

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Classify transactions. |
| User experience | 13 default categories (emoji icon + colour) auto-seeded; picker shows 8. |
| Existing implementation | useCategories.initializeCategories inserts DEFAULT_CATEGORIES when the user has none; add/update/delete mutations exist but no UI. |
| Source files | src/hooks/useCategories.ts; src/lib/constants.ts (DEFAULT_CATEGORIES) |
| Data dependencies | categories |
| Business rules | Seeding is check-then-insert with no unique constraint on (user_id,name). |
| Bugs / limitations | Possible duplicate seeding; no category management UI. Related: AUD-37 |

### F-19 Recurring, tags, receipts

| Field | Detail |
|---|---|
| Status | INCOMPLETE  /  Parity: DECIDE |
| Purpose | Schema supports is_recurring, recurring_frequency, tags[], receipt_url. |
| User experience | No UI. |
| Existing implementation | Columns exist in transactions and TransactionInput; nothing reads or writes them in the UI. |
| Source files | supabase/migrations/20260126161648_*.sql; src/hooks/useTransactions.ts |
| Data dependencies | transactions |
| Business rules | - |
| Bugs / limitations | Planned in .lovable/plan.md; never built. |

## Budgets

### F-20 Budgets and budget alerts

| Field | Detail |
|---|---|
| Status | INCOMPLETE  /  Parity: DECIDE |
| Purpose | Per-category monthly spend limits with threshold alerts. |
| User experience | No budget screen. Dashboard only reads near/over budget counts for Lucy's mood/message. |
| Existing implementation | useBudgets computes current-month spend per category_id and percentage (clamped to 100). useBudgetAlerts (toasts, de-duplicated with localStorage keys) is never mounted. No create/edit UI. |
| Source files | src/hooks/useBudgets.ts; src/hooks/useBudgetAlerts.ts |
| Data dependencies | budgets, transactions |
| Business rules | alert_threshold default 80; period ignored (always calendar month); rollover columns unused; budgets without category always show spent 0. |
| Bugs / limitations | A user can never create a budget, so 'budgets_created', 'under_budget', 'frugal_master' achievements, budget_boss challenge and Lucy's budget messages are unreachable. Related: AUD-18, AUD-25 |

## Analytics & statistics

### F-21 Analytics page

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: REBUILD |
| Purpose | Overview of spending patterns. |
| User experience | Savings Rate and Avg Daily cards; donut 'Spending by Category' (top 6) with legend; 'Last 7 Days' income/expense bars; Lucy insight text by savings-rate band; empty state. |
| Existing implementation | All computed in the page from the 100 cached transactions with JS floats. savingsRate = (income-expenses)/income; avgDaily = totalExpenses/30. |
| Source files | src/pages/Analytics.tsx; recharts |
| Data dependencies | transactions(100), categories |
| Business rules | Insight bands: >=20% amazing, >=10 good, >=0 breaking even, else overspending. |
| Bugs / limitations | 'Savings rate' ignores goal contributions; avg daily divides by a fixed 30; last-7-days uses UTC date strings; no month/period selector; capped data. Related: AUD-09, AUD-12, AUD-28 |

## Settings

### F-22 JSON data export

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Let users download their data. |
| User experience | Settings > 'Export All Data' downloads lucy-finance-export-<date>.json. |
| Existing implementation | Fetches transactions, budgets, goals and the profile and triggers a Blob download. |
| Source files | src/pages/Settings.tsx |
| Data dependencies | profiles, transactions, budgets, goals |
| Business rules | - |
| Bugs / limitations | Omits goal_contributions (the ledger), categories, achievements, daily rewards, powerups, challenges. Blob-download behaviour inside a Capacitor WebView is unverified. Related: AUD-27 |

### F-36 Settings screen

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: IMPROVE |
| Purpose | Profile, currency, notifications, links, export, logout. |
| User experience | Profile card (name, e-mail read-only, level/XP/coins), currency select (15), 4 notification switches, links to /rewards (twice), export, save, logout, 'Lucy Finance v1.0.0'. |
| Existing implementation | Local state; 'Save Changes' persists only display_name and currency. |
| Source files | src/pages/Settings.tsx |
| Data dependencies | profiles |
| Business rules | - |
| Bugs / limitations | Notification switches are local state and do nothing; both quick links go to /rewards; version string hard-coded; no password change, delete account, theme or motion settings. Related: AUD-27 |

## Gamification

### F-23 XP and levels

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Progression meter. |
| User experience | Level badge, title and progress bar on Dashboard, Rewards (XpProgressBar), Settings. |
| Existing implementation | getLevelInfo(xp) in constants; SQL calculate_level mirrors it. Bands: <5000 xp: 500/level (L1-10); <20000: 1000/level; <75000: 2200/level; <250000: 3500/level; else 10000/level. profiles.level is cached but the UI recomputes from xp. |
| Source files | src/lib/constants.ts; src/hooks/useProfile.ts; src/components/gamification/XpProgressBar.tsx; SQL calculate_level, get_level_title |
| Data dependencies | profiles.xp, profiles.level |
| Business rules | Level 10 spans 4500-5999 XP (two bands overlap); no level cap; titles differ between TS and SQL at 5000-5999, 20000+, 75000+. |
| Bugs / limitations | profiles.level goes stale after daily-reward claims (direct UPDATE does not recompute). Related: AUD-05, AUD-20 |

### F-24 Coins and economy

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: REBUILD |
| Purpose | Soft currency earned by play and spent in the shop. |
| User experience | Coin chip on Dashboard; balance in Rewards, Settings. |
| Existing implementation | profiles.coins integer (default 100). Earned via daily rewards, achievements, goal completion, challenges. Spent via spend_coins RPC in shop. |
| Source files | src/components/gamification/CoinBalance.tsx; src/hooks/useProfile.ts; migration v2 (spend_coins) |
| Data dependencies | profiles.coins, profiles.total_coins_earned (v2) |
| Business rules | spend_coins is a conditional UPDATE (coins >= amount). |
| Bugs / limitations | Rewards 'Stats' tab labels the current balance 'Total Coins Earned'. Streak rewards inflate the economy (1000-5000 coins/day). Related: AUD-07, AUD-22 |

### F-25 Daily reward claim

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Daily login bonus escalating with streak. |
| User experience | GamificationProvider auto-opens a modal 1s after load when claimable; Dashboard banner and Rewards card also open it; claim animation shows coins/XP/bonus. |
| Existing implementation | useDailyRewards.claimDailyReward: reads cached profile, computes new streak, INSERTs daily_rewards (UNIQUE user_id+claim_date), then UPDATEs profiles (streak, longest, last_active_date, coins+, xp+). |
| Source files | src/hooks/useDailyRewards.ts; src/contexts/GamificationContext.tsx; src/components/gamification/DailyRewardModal.tsx; src/pages/Rewards.tsx; src/lib/constants.ts |
| Data dependencies | daily_rewards, profiles |
| Business rules | One claim per local calendar day; reward = getStreakReward(newStreak). |
| Bugs / limitations | Non-atomic read-modify-write; level/total counters not updated; preview uses current_streak+1 in the modal but current_streak on the Rewards card; two modal instances can overlap on /rewards; bonuses are text only. Related: AUD-05, AUD-07, AUD-08 |

### F-26 Streaks and streak freeze

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: REBUILD |
| Purpose | Reward consecutive daily engagement. |
| User experience | StreakDisplay flame grows through tiers (3/7/14/30/100 days); shows best streak and a freeze indicator. |
| Existing implementation | Streak = consecutive local days with a claim: diff 1 day -> +1; larger gap -> reset to 1. Only a claim advances it (not transactions). |
| Source files | src/hooks/useDailyRewards.ts; src/components/gamification/StreakDisplay.tsx |
| Data dependencies | profiles.current_streak, longest_streak, last_active_date, streak_freeze_available |
| Business rules | No lapse detection until the next claim, so the UI can display a dead streak. |
| Bugs / limitations | streak_freeze_available is shown but never consumed, reset or purchasable. profiles.timezone unused. Related: AUD-06 |

### F-27 Achievements and badges

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Unlockable badges with rarity and rewards. |
| User experience | Rewards > Badges tab: unlocked / locked / secret ('???') groups with rarity colours and a progress bar; toast on unlock. |
| Existing implementation | 31 rows seeded in achievement_definitions. useAchievementChecker iterates definitions client-side and calls unlock_achievement RPC (insert + reward atomically; migration v2). |
| Source files | src/hooks/useAchievements.ts; src/hooks/useAchievementChecker.ts; src/components/rewards/AchievementsTab.tsx; src/components/gamification/PremiumAchievementToast.tsx |
| Data dependencies | achievement_definitions, user_achievements |
| Business rules | Handled condition types: transactions_count, streak_days, level_reached, goals_created, goals_completed, budgets_created, savings_total/total_saved. Not handled in bulk: budget_months_under, balance_recovery, time_logged, single_transaction, coins_earned. |
| Bugs / limitations | transactions_500/1000 unreachable (100-row cap); budget achievements unreachable (no budget UI); comeback_kid has no trigger; Dashboard check only runs when transactions exist. Related: AUD-18 |

### F-28 Secret achievements

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: IMPROVE |
| Purpose | Hidden badges: night_owl, early_bird, big_spender, comeback_kid. |
| User experience | Shown as '???' until unlocked. |
| Existing implementation | AddTransactionSheet calls checkSpecialAchievement by device hour and amount. |
| Source files | src/components/transactions/AddTransactionSheet.tsx |
| Data dependencies | user_achievements |
| Business rules | hour<6 -> early_bird else hour<5 -> night_owl; amount >= 1000 -> big_spender. |
| Bugs / limitations | night_owl is shadowed (unreachable) and described as '2am'; big_spender fires at 1,000 though described as 10,000 and also for income. Related: AUD-19 |

### F-29 Weekly challenges

| Field | Detail |
|---|---|
| Status | INCOMPLETE  /  Parity: DECIDE |
| Purpose | Time-boxed goals with coin/XP rewards. |
| User experience | Challenges page: header trophy count, Active list with progress bar/days left/claim, completed list, empty state ('New challenges appear every week'). |
| Existing implementation | 8 CHALLENGE_DEFINITIONS in constants; table weekly_challenges stores instances; useChallenges can read, claim (flag + 2 reward calls) and set progress. Nothing creates rows or evaluates progress. |
| Source files | src/pages/Challenges.tsx; src/hooks/useChallenges.ts; src/lib/constants.ts; migration 20260128144825 |
| Data dependencies | weekly_challenges |
| Business rules | Definitions hard-code '$' amounts (50/100); types: no_expense, category_limit, income_goal, transaction_count, under_all_budgets, goal_contribution, streak, early_transaction. |
| Bugs / limitations | Screen is permanently empty; claim is not a guarded update and rewards are not atomic with it. Related: AUD-21 |

### F-30 Power-ups and shop

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: DECIDE |
| Purpose | Spend coins on temporary boosts. |
| User experience | Rewards > Shop: 6 power-ups grid, owned counts, Activate, active timers. |
| Existing implementation | usePowerups: purchase = insert/increment user_powerups then spendCoins; activate = update is_active/active_until/quantity; helpers getXpMultiplier/getCoinMultiplier. |
| Source files | src/hooks/usePowerups.ts; src/components/rewards/ShopTab.tsx; seeded powerup_definitions |
| Data dependencies | powerup_definitions, user_powerups, profiles.coins |
| Business rules | Seeded: 2x_xp(100c,1h,x2), budget_shield(150c,168h), lucky_day(50c,24h,x1.25), coin_magnet(75c,72h,x1.5), time_warp(300c), crystal_ball(200c). |
| Bugs / limitations | Inventory is granted before coins are spent (free item if spend fails). Only 2x_xp is applied (transaction XP). Others are inert; GamificationContext xpMultiplier/coinMultiplier are hard-coded 1. Related: AUD-22 |

### F-31 Level-up and achievement celebrations

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: PRESERVE |
| Purpose | Celebrate progress. |
| User experience | Full-screen level-up toast with coin rain; achievement toast auto-dismisses after 5s; queue for multiple unlocks. |
| Existing implementation | GamificationProvider detects level change from profile.xp and shows PremiumLevelUpToast; achievement queue shows PremiumAchievementToast. |
| Source files | src/contexts/GamificationContext.tsx; src/components/gamification/Premium*Toast.tsx |
| Data dependencies | profiles.xp |
| Business rules | Level-up compares getLevelInfo(xp).level to previous. |
| Bugs / limitations | Unused duplicates exist (AchievementToast, LevelUpToast). CelebrationOverlay (ThemeContext.triggerCelebration) is mounted but nothing triggers it. Related: AUD-24 |

### F-32 Milestones (goal milestones)

| Field | Detail |
|---|---|
| Status | INCOMPLETE  /  Parity: REBUILD |
| Purpose | Celebrate 25/50/75/100% of a goal. |
| User experience | None. Only completion is rewarded (toast). |
| Existing implementation | No milestone table, thresholds or triggers exist. Product docs list them as future work. |
| Source files | - |
| Data dependencies | - |
| Business rules | - |
| Bugs / limitations | Brief requires milestone celebrations; absent. Related: AUD-24 |

### F-33 Lucy mascot

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: REBUILD |
| Purpose | Friendly emoji-based mascot reacting to state. |
| User experience | Circle avatar with emoji face (15 expressions), hoodie colour per theme (10 outfits), blush and sparkle effects. |
| Existing implementation | LucyMascot renders emoji + CSS; AnimatedLucy is an unused richer variant. |
| Source files | src/components/lucy/LucyMascot.tsx; src/components/lucy/AnimatedLucy.tsx; src/lib/constants.ts |
| Data dependencies | profiles.theme |
| Business rules | Outfit lookup falls back to classic-lucy. |
| Bugs / limitations | No illustrated asset; AnimatedLucy is dead code. Related: AUD-24 |

## Themes & customisation

### F-34 Theme catalogue and application

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: REBUILD |
| Purpose | Personalise the look. |
| User experience | Rewards > Themes: category chips, tap to apply, 'All Free!'. Onboarding offers 4 core themes. |
| Existing implementation | THEMES array of 160 ids (15 categories, cost 0). Theme = CSS class 'theme-<id>' on <html> with HSL variable overrides in index.css. ThemeProvider syncs profile.theme and sets glow/blur variables. |
| Source files | src/lib/constants.ts; src/index.css; src/contexts/ThemeContext.tsx; src/hooks/useUserThemes.ts; src/components/rewards/ThemesTab.tsx |
| Data dependencies | profiles.theme, user_themes (unused) |
| Business rules | 54 of 160 ids have CSS (approx.; counted by CSS selector presence); 20 have effect configs; purchase code path is dead (cost 0). |
| Bugs / limitations | 106 themes silently do nothing; three separate code paths apply themes inconsistently (classic-lucy wipes root classes in one path). Related: AUD-23 |

### F-35 Backgrounds, particles and effects

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: REBUILD |
| Purpose | Atmosphere per theme. |
| User experience | Fixed full-screen layer with particles (coins, stars, sakura, bubbles, snow, hearts, neon, gold) and background animations. |
| Existing implementation | ThemeBackground mounted once in App.tsx; effect config per theme from ThemeContext; prefers-reduced-motion skips particles and shortens CSS animations. |
| Source files | src/components/effects/ThemeBackground.tsx; src/components/effects/ParticleSystem.tsx; src/index.css |
| Data dependencies | profiles.theme |
| Business rules | Reduced-motion honoured via CSS media query and component checks. |
| Bugs / limitations | No user-facing intensity, sound, haptics or celebration-level settings. GlassCard, ImmersiveCard, LiquidProgress unused. Related: AUD-24, AUD-32 |

## Currency formatting

### F-37 Currency handling

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: REBUILD |
| Purpose | Display amounts in the user's currency. |
| User experience | Goals use Intl currency formatting; Dashboard/Transactions/Analytics show symbol + toLocaleString(). |
| Existing implementation | 15 currencies in CURRENCIES; formatCents(cents, code, locale) in money.ts used only by Goals and GoalHistory. |
| Source files | src/lib/money.ts; src/lib/constants.ts; pages/*.tsx |
| Data dependencies | profiles.currency |
| Business rules | Two decimals always. |
| Bugs / limitations | Inconsistent formatting; symbol collisions (¥ for JPY and CNY, $ for USD and MXN); JPY/KRW should have 0 decimals; no currency-per-goal. Related: AUD-11 |

## Notifications & integrations

### F-38 Notifications

| Field | Detail |
|---|---|
| Status | INCOMPLETE  /  Parity: REBUILD |
| Purpose | Reminders and alerts. |
| User experience | In-app toasts only. |
| Existing implementation | NOTIFICATION_TYPES constants exist; no Capacitor plugin, no POST_NOTIFICATIONS permission, no scheduling. Budget toasts depend on an unused hook. |
| Source files | src/lib/constants.ts; android/app/src/main/AndroidManifest.xml; Settings.tsx |
| Data dependencies | - |
| Business rules | - |
| Bugs / limitations | Entire feature missing. Related: AUD-27 |

## Platform

### F-39 Android wrapper (Capacitor)

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: EXCLUDE |
| Purpose | Ship the web app as an APK. |
| User experience | WebView app 'Lucy Money Adventure', appId com.lucy.lovable801. |
| Existing implementation | Capacitor 8; MainActivity extends BridgeActivity; minSdk 24, compile/target 36; INTERNET permission only; no Capacitor plugins used by web code. |
| Source files | capacitor.config.ts; android/** |
| Data dependencies | - |
| Business rules | - |
| Bugs / limitations | allowBackup=true; static versionCode 1; no signing config; debug CI build reported passing in repo docs (not re-run). Related: AUD-29, AUD-30, AUD-39 |

### F-40 CI/CD and tests

| Field | Detail |
|---|---|
| Status | PARTIAL  /  Parity: REBUILD |
| Purpose | Automated builds and tests. |
| User experience | GitHub Actions: PR check, debug APK, release. |
| Existing implementation | pr-check (lint, build, cap sync, assembleDebug); build-android (debug APK artifact); release (broken task name and paths). Vitest: 11 money tests + 1 placeholder. |
| Source files | .github/**; src/test/*.ts; vitest.config.ts |
| Data dependencies | - |
| Business rules | - |
| Bugs / limitations | Release workflow cannot succeed; lint has pre-existing errors per repo docs; no tests for hooks/gamification. Related: AUD-29, AUD-34 |
