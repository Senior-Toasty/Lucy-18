# Lucy Rebuild Architecture - Kotlin + Rust (Android only)

_Generated 2026-11-29; section I of the Project Bible followed by the roadmap._

## Native rebuild specification (Kotlin + Rust, Android only)

## I.1 Guiding decisions

1. **Local-first.** Room is the single source of truth; the app works offline from first launch. This resolves the dead-backend blocker (B-01) without a server and removes the AUD-03 class of trust problems. Cloud auth/sync is an optional, late phase (I.8) and is flagged as an owner decision (Q1).
2. **Rust owns rules, Kotlin owns everything else.** Rust is a pure library: no I/O, no clock, no threads, no database, no UI. Kotlin supplies data and the current instant/date and persists what Rust decides.
3. **Coarse FFI boundary.** A few functions taking and returning plain records (UniFFI). No callbacks, no async across the boundary.
4. **Avoid unnecessary complexity.** One Gradle app module plus one Rust crate; package-by-feature inside the module; no multi-module build until needed; Hilt for DI; no custom FFI glue.

(Diagram: see Figure 4 in LUCY_PROJECT_BIBLE.pdf; layers: Compose UI -> ViewModels -> use cases -> repositories (Room, DataStore) with a pure Rust core behind a UniFFI boundary.)

## I.2 Responsibility split

| Concern | Kotlin | Rust (`lucy-core`) |
|---|---|---|
| Money type, parsing, validation, currency exponents | Calls | **Owns** (`Money(i64 minor units, Currency)`, strict parse, 0/2/3 decimal currencies) |
| Display formatting (symbols, grouping, locale) | **Owns** (`NumberFormat`/ICU) | Provides minor-unit exponent only |
| Goal ledger: balance, progress, remaining, contribute/withdraw validation, completion detection, non-negative invariant | Persists rows | **Owns** (pure functions on an entries slice) |
| Transaction validation, totals, aggregates by category/day | SQL `SUM` for large sets; supplies rows | Validation and in-memory aggregation helpers |
| XP, level table, titles, progress to next level | Renders | **Owns** (one generated table; fixes AUD-20) |
| Reward policy: XP per action, caps, coin grants, anti-farming | Persists reward events | **Owns** |
| Streak and daily-reward eligibility, freeze | Provides local date and timezone id | **Owns** (date arithmetic on plain `(y,m,d)`) |
| Achievement evaluation | Builds a `StatsSnapshot` | **Owns** (all 31 rules, deterministic) |
| Challenge generation and progress | Persists instances | **Owns** (deterministic by week id) |
| Power-up effects | Persists inventory | **Owns** multiplier maths |
| Budgets (if kept): period boundaries, spend %, rollover | Supplies transactions | **Owns** |
| Persistence (Room), preferences (DataStore), migrations | **Owns** | - |
| UI, theming, animation, navigation, haptics, sound | **Owns** | - |
| Notifications, scheduling (WorkManager), permissions | **Owns** | Computes "what is due" if needed |
| Import/export (JSON), legacy migration | File I/O | Validation/normalisation of imported amounts |
| Cloud sync/auth (optional) | **Owns** | - |

## I.3 Kotlin architecture

* **Gradle/SDK**: Kotlin 2.x, AGP 8.x, minSdk 24 (matches current), target/compile 36, Compose BOM, Material 3.
* **Layers** (inside `:app`): `ui/<feature>` (screen + ViewModel + UiState), `domain` (use cases; thin), `data` (Room entities/DAOs, repositories, DataStore), `core/rust` (generated UniFFI bindings + `LucyCore` facade), `di` (Hilt modules).
* **Pattern**: unidirectional data flow; ViewModel exposes `StateFlow<UiState>`; actions are method calls or sealed intents. A use case follows *load -> decide (Rust) -> persist in one Room `@Transaction`*, e.g. `ContributeToGoal`: read goal + entries, call `core.planContribution(...)`, insert ledger entry, reward events and updated cache inside one transaction, return the outcome for celebration UI.
* **Jetpack Compose UI**: Material 3 with a custom `LucyTheme` fed by a token set (colour roles, shapes, particle/animation config) loaded from a `ThemeSpec` (data, not CSS). Screens map 1:1 to section C.3. Reusable: `CircularProgress` (Canvas arc, `animateFloatAsState`, respects `Settings.Global.ANIMATOR_DURATION_SCALE`/own motion setting), `LucyMascot` (vector/Lottie later), `XpBar`, `StreakFlame`, `CoinChip`, `RewardToast`, `BottomSheet` forms.
* **Navigation**: Navigation Compose with type-safe routes; bottom bar with centre FAB opening a modal bottom sheet; routes Home, Transactions, Goals(+GoalDetail), Analytics, Rewards(+Challenges), Settings, Onboarding.
* **Room**: entities in I.5; DAOs return `Flow`; migrations tested with `MigrationTestHelper`; export schema JSON.
* **DataStore (Preferences/Proto)**: onboarding_done, display name, currency, theme id, motion level, celebration intensity, sound/haptics, notification toggles and times, number-format options. (Display name/currency may also live in the profile row; pick one owner.)
* **DI**: Hilt (`@HiltViewModel`, modules for DB, DataStore, `LucyCore`, `Clock`).
* **Background work**: WorkManager periodic work for streak/daily reminders and goal-deadline nudges; `POST_NOTIFICATIONS` runtime permission (API 33+); notification channels (reminders, goals, achievements); exact timing not required.
* **Authentication integration**: none in v1 (local profile). If cloud is retained: Supabase Kotlin SDK (Auth + Postgrest) behind a `SyncRepository` interface; Credential Manager for sign-in; deep-link intent filter for e-mail confirmation; server-side RLS and reward functions redesigned (AUD-03).
* **Security**: `allowBackup=false` (or encrypted backup rules), no cleartext traffic, R8 enabled for release, signing config via CI secrets, Keystore-backed storage if tokens exist later.
* **Accessibility/i18n**: TalkBack semantics on progress and amounts, 48 dp targets, font scaling (remove the current `user-scalable=no` mistake), string resources, `Locale`-aware money formatting.

## I.4 Rust architecture

Crate `lucy-core` (edition 2021; `crate-type = ["cdylib","staticlib"]` plus `rlib` for tests). Modules:

```
money      Money{minor:i64, currency}, Currency{code, exponent}, parse(), checked_add/sub, bounds
ledger     Entry{id,kind,amount,at,deleted}, balance(), plan_contribution(), plan_withdrawal(),
           plan_edit(), plan_delete(), progress(), remaining(), completion(), validate_nonnegative()
txn        validate_transaction(), totals(), by_category(), by_day()
levels     LEVELS table, level_for_xp(), title_for_level(), progress_in_level()
rewards    RewardPolicy, xp_for(action), caps(day), RewardEvent{kind,xp,coins,key}
streak     StreakState, claim_eligibility(local_date, last_claim, tz), next_streak(), reward_for_day(), freeze
achieve    AchievementDef (data), StatsSnapshot, evaluate(snapshot, unlocked) -> Vec<Unlock>
challenge  week_id(), generate(week, seed), update_progress(events), claim()
powerup    effect(multipliers), activate(), is_active(now)
budget     period_bounds(), spend_pct(), rollover()
errors     LucyError (enum, #[uniffi::Error])
```

Design rules: all functions are total and deterministic; time and dates are *arguments* (`Date{y,m,d}`, `Instant{epoch_ms}`); no `unsafe`; amounts are `i64` minor units with checked arithmetic and an explicit upper bound; constants (levels, rewards, achievement definitions) are data in Rust, exported to Kotlin through UniFFI so there is a single source of truth. Property tests (`proptest`) assert invariants: `balance = sum(contrib) - sum(withdraw)`, never negative after any accepted plan, level is monotone in XP, streak never decreases without a gap, rewards respect caps.

### FFI choice

Use **UniFFI** (proc-macro style, `#[uniffi::export]`, `#[derive(uniffi::Record, uniffi::Enum, uniffi::Error)]`) to generate Kotlin bindings; build `.so` for `arm64-v8a`, `armeabi-v7a`, `x86_64` with `cargo-ndk` driven from a Gradle task (or the `org.mozilla.rust-android-gradle` plugin). Hand-written JNI is not recommended: more code, more unsafe, no benefit at this boundary. Binary size is kept small with `opt-level="z"`, LTO and `panic="abort"` (map panics to errors in tests, never expected in release).

### Example contract (illustrative signatures, not implementation)

```
fn plan_contribution(goal: GoalState, entries: Vec<Entry>, amount: Money, at: Instant,
                     today: Date, policy: RewardPolicy, rewards_today: RewardTally)
    -> Result<ContributionPlan, LucyError>
// ContributionPlan { entry: Entry, new_balance: Money, completed_now: bool, status: GoalStatus,
//                    reward_events: Vec<RewardEvent> }
fn evaluate_achievements(s: StatsSnapshot, unlocked: Vec<String>) -> Vec<AchievementUnlock>
fn claim_daily(state: StreakState, today: Date, tz_ok: bool) -> Result<DailyClaim, LucyError>
fn level_info(total_xp: i64) -> LevelInfo   // level, title, xp_in_level, xp_for_next
```

## I.5 Room schema (proposed)

All money is `INTEGER` minor units plus an ISO currency code. Single-row `profile`.

| Table | Key columns |
|---|---|
| `profile` | id=1, display_name, currency, timezone_id, theme_id, created_at |
| `goal` | id, name, description, target_minor, currency, deadline_date, icon, color, archived_at, completed_at, reward_granted, created_at |
| `goal_entry` | id, goal_id FK (RESTRICT), kind (CONTRIBUTION/WITHDRAWAL), amount_minor, note, occurred_at, deleted_at |
| `txn` | id, kind, amount_minor, currency, category_id, description, notes, local_date, created_at |
| `category` | id, name, icon, color, is_default, sort; UNIQUE(name) |
| `budget` | id, category_id, amount_minor, period, alert_threshold, rollover (only if kept) |
| `reward_event` | id, kind, xp, coins, source_type, source_id, local_date, idempotency_key UNIQUE, created_at |
| `achievement_unlock` | code PK, unlocked_at |
| `daily_claim` | local_date PK, streak_day, reward_event_id |
| `streak_state` | id=1, current, longest, last_claim_date, freeze_available, freeze_refilled_on |
| `challenge_instance` | id, def_id, week_id, start_date, end_date, progress, target, completed_at, claimed_at |
| `powerup_inventory` | def_id PK, quantity, active_until |
| `theme_unlock` | theme_id PK (only if paid themes return) |

Derived (never stored as truth): goal balance, total XP/coins (SUM of `reward_event`), level. A cached balance column may be kept but is rewritten from the ledger in the same transaction. Indexes: `goal_entry(goal_id, occurred_at)`, `txn(local_date)`, `txn(category_id)`, `reward_event(local_date)`.

## I.6 Corrected business rules to adopt (each deviates from the original deliberately)

* Money is exact integer minor units end to end; currency exponent aware (JPY/KRW 0 decimals).
* Goal status derived from balance; archive = nullable timestamp; completion reward once via idempotency key; ledger edits/deletes validated non-negative.
* Rewards only via `reward_event`; caps per day for XP-granting actions; contribution XP requires a minimum meaningful amount; no XP for withdrawal churn.
* Streak milestone bonuses are one-time on the milestone day; daily base reward grows to a capped plateau; freeze implemented (consume on a single missed day, refill weekly) or removed.
* One dates service: local calendar date + timezone id stored with each claim/transaction.
* One level table; titles generated from it; decide cap.
* Savings model decided up front (AUD-12): recommended - goal money is a virtual envelope shown separately from spendable balance, and contributions optionally create a "transfer" record excluded from expense analytics.

## I.7 Testing strategy

Rust: unit + property tests; **golden vectors** (JSON) for levels, streaks, ledger sequences and achievements shared with Kotlin instrumented tests to prove the FFI returns identical results. Kotlin: DAO tests (in-memory Room), migration tests, ViewModel tests with fake `LucyCore`, Compose UI tests for key flows, screenshot tests (Paparazzi/Roborazzi) to create the screenshots missing today.

## I.8 Optional cloud phase

If the owner wants accounts and multi-device: add Supabase auth + a sync table per entity with `updated_at`, tombstones and client-generated UUIDs; run economy rules *only* on the device and treat server data as backup (no competitive economy), or move reward functions server-side with `auth.uid()`-only signatures and revoked public execute. Do not start this phase before the local app reaches parity.

## Rebuild roadmap

Implementation is **not** started by this document. Phases are ordered by dependency; each has exit criteria that must hold before the next phase relies on it.

| # | Phase | Scope | Depends on | Tests required | Completion criteria |
|---|---|---|---|---|---|
| 0 | Decisions and baseline | Answer open questions Q1-Q10; choose savings model; decide keep/drop for budgets, recurring, challenges, power-ups, theme count; capture real screenshots of the web app for reference; freeze the parity checklist | - | - | Signed-off checklist (every item PRESERVE/IMPROVE/REBUILD/EXCLUDE) |
| 1 | Rust core | `money`, `ledger`, `levels`, `rewards`, `streak`, `achieve` (31 rules), `challenge`, `powerup`; golden vectors exported | 0 | unit + property tests, 100% of listed rules covered, vectors reviewed | `cargo test` green; invariants hold; vectors committed |
| 2 | Android skeleton | Gradle project, Hilt, Room (empty schema + migration test), DataStore, Compose theme/tokens, Navigation shell, UniFFI build in CI, `LucyCore` smoke call | 1 (API shape) | CI builds debug APK; instrumented smoke test calls Rust | APK installs; FFI round-trip proven on arm64 and x86_64 |
| 3 | Profile, onboarding, settings | Local profile, onboarding (name, currency, theme), settings persistence (DataStore), currency list, formatting | 2 | ViewModel + DataStore tests | Settings survive restart; no placebo toggles |
| 4 | Goals and ledger (core feature) | Goal CRUD, archive/restore, contribute, withdraw, history with notes, edit/delete entries, circular progress, completion detection | 1, 2, 3 | DAO tests, ledger property tests via FFI, UI tests for create/contribute/withdraw/complete | Balance always equals ledger; overfunding handled; screenshots captured |
| 5 | Transactions and categories | Add/edit/delete, category management (all categories selectable), list with paging, search/filter, DB aggregates | 2, 3 | DAO and aggregate tests (>100 rows), date/timezone tests | Totals correct beyond 100 rows |
| 6 | Gamification engine | `reward_event` ledger, XP/levels, coins, daily claim, streak/freeze, achievements pipeline (event-driven), level-up and achievement UI | 1, 4, 5 | Golden-vector parity, anti-farming tests, idempotency tests | All 24 reachable + repaired achievements unlockable in tests |
| 7 | Dashboard and analytics | Savings-first dashboard, analytics from DB aggregates, savings vs spending per chosen model | 4, 5, 6 | Calculation tests, UI tests | Numbers match DAO totals |
| 8 | Theming and customisation | Theme engine with data-driven `ThemeSpec`, curated theme set (>= the 54 working originals or a decided number), particles/effects, motion/sound/haptics/celebration settings, mascot | 3, 6 | Visual regression (screenshots), reduced-motion tests | No theme without a full spec; settings persisted |
| 9 | Challenges, power-ups, notifications | Challenge generation/progress/claim, shop, WorkManager reminders, permission flow | 6, 8 | Worker tests, time-travel tests | Challenges non-empty and completable; notifications on API 24-36 |
| 10 | Import/export and legacy migration | JSON export of all tables, import, optional import from the old app's JSON export | 4, 5, 6 | Round-trip tests | Export/import is lossless including the ledger |
| 11 | Hardening and release | Accessibility audit, performance profiling, R8, signing, versioning, Play assets, crash reporting decision, optional cloud sync if approved | all | Full regression, device matrix, baseline profiles | Release candidate signed; parity checklist 100% resolved |

Milestones: M1 end of phase 2 (walking skeleton with Rust), M2 end of phase 4 (savings core usable), M3 end of phase 6 (gamified MVP), M4 end of phase 9 (feature parity), M5 phase 11 (release).

Cross-cutting requirements: every phase updates the parity checklist; no phase adds network dependencies before phase 11; no feature is shipped as a visible control unless it works (the main lesson from the original: 106 inert themes, inert notification switches, empty challenges).
