# Lucy — Target Android Architecture (Kotlin + Rust)

**Status:** Stage 0 Specification (Design Only — Implementation Not Yet Started)  
**Target Platform:** Android only (`minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`)  
**Primary References:** `docs/project/LUCY_PROJECT_BIBLE.pdf`, `docs/architecture/LUCY_REBUILD_ARCHITECTURE.md`, `GEMINI.md`

---

## 1. Architectural Principles

1. **Local-First & Offline-Capable:** Room (SQLite) and Jetpack DataStore are the single source of truth on-device. Every core financial and gamification workflow works offline from first launch without a network connection or backend account.
2. **Strict Separation of Rules vs. Platform:**
   - **Rust (`lucy-core`)** owns all deterministic domain logic, exact monetary arithmetic, currency rules, transaction/ledger validation, balance/progress calculations, level/streak/reward policies, achievement evaluation, challenge logic, and budget/power-up math. Rust performs **no I/O, no system clock reads, no threading, no database access, and no UI**.
   - **Kotlin (`:app`)** owns Jetpack Compose UI, Navigation, ViewModels, Hilt DI, Room persistence, DataStore preferences, system clock/timezone acquisition, ICU locale formatting, WorkManager notifications, SAF export/import, and optional future cloud sync.
3. **Coarse-Grained Synchronous FFI Boundary:** Kotlin supplies plain input records plus explicit `Date`/`Instant` values to `lucy-core` via **UniFFI** and receives plain decision records or typed `LucyError` results. No callbacks, async futures, or shared mutable pointers cross the FFI boundary.
4. **Accuracy Before Appearance:** Financial correctness, atomicity, and invariants take precedence over visual polish. Real money (`Money`) is strictly separated from virtual currencies (`xp`, `coins`).
5. **Simplicity & Modularity:** Start with a single Android application module (`:app`) organized by feature package, paired with one Rust library crate (`lucy-core`). Avoid premature multi-module Gradle overhead until build times or ownership boundaries justify it.

---

## 2. Repository & Module Structure

```text
Lucy/
├── app/                              # Android Gradle application module (:app)
│   ├── schemas/                      # Exported Room schema JSONs (for MigrationTestHelper)
│   └── src/
│       ├── main/
│       │   ├── kotlin/com/lucy/app/
│       │   │   ├── LucyApplication.kt
│       │   │   ├── core/
│       │   │   │   ├── rust/         # Generated UniFFI bindings + LucyCore facade
│       │   │   │   └── time/         # Clock & TimeZone provider abstraction
│       │   │   ├── di/               # Hilt modules (Database, DataStore, Core, Time)
│       │   │   ├── data/
│       │   │   │   ├── local/        # Room AppDatabase, Entities, DAOs, TypeConverters
│       │   │   │   ├── prefs/        # DataStore Preferences repository
│       │   │   │   └── repository/   # Repositories wrapping @Transaction persistence
│       │   │   ├── domain/           # Thin use cases: load -> lucy-core -> @Transaction persist
│       │   │   ├── ui/
│       │   │   │   ├── theme/        # Material 3 LucyTheme, ThemeSpec registry, rarity tokens
│       │   │   │   ├── components/   # CircularProgress, LucyMascot, XpBar, StreakFlame, CoinChip, BottomNav
│       │   │   │   ├── navigation/   # Type-safe Navigation Compose routes + AppScaffold
│       │   │   │   ├── onboarding/
│       │   │   │   ├── dashboard/
│       │   │   │   ├── goals/
│       │   │   │   ├── transactions/
│       │   │   │   ├── budgets/      # Subject to owner scope confirmation (Q5)
│       │   │   │   ├── analytics/
│       │   │   │   ├── rewards/      # Badges, Themes, Shop, Stats, Challenges
│       │   │   │   └── settings/
│       │   │   └── worker/           # WorkManager reminders & notification channels
│       │   └── jniLibs/              # Built .so libraries (arm64-v8a, armeabi-v7a, x86_64)
│       └── test/                     # JVM unit tests, DAO tests (Robolectric/in-memory), golden vector tests
├── lucy-core/                        # Pure Rust domain & financial library crate
│   ├── Cargo.toml                    # crate-type = ["cdylib", "staticlib", "rlib"]
│   └── src/
│       ├── lib.rs                    # UniFFI scaffolding & public API exports
│       ├── money.rs                  # Money(i64 minor, Currency), strict parsing, checked arithmetic
│       ├── ledger.rs                 # Goal ledger evaluation, contribute/withdraw/edit/delete planning
│       ├── txn.rs                    # Transaction validation, totals, category/day aggregates
│       ├── levels.rs                 # Canonical level table, titles, progression
│       ├── rewards.rs                # RewardPolicy, daily XP caps, idempotency keys, anti-farming
│       ├── streak.rs                 # Timezone-aware local date streak rules, milestone payouts, freeze
│       ├── achieve.rs                # 31+ achievement definitions & pure StatsSnapshot evaluator
│       ├── challenge.rs              # Deterministic weekly challenge generation & progress
│       ├── powerup.rs                # Power-up multiplier & duration rules
│       ├── budget.rs                 # Budget period boundaries, spend %, rollover math
│       └── errors.rs                 # LucyError enum (#[derive(uniffi::Error)])
├── docs/                             # Project Bible, audit, architecture, roadmap, progress
├── GEMINI.md
├── HANDOFF.md
└── README.md
```

---

## 3. Kotlin–Rust Boundary (`lucy-core` via UniFFI)

### 3.1 Interop Mechanism
- **UniFFI (proc-macro mode)** generates Kotlin bindings from Rust `#[uniffi::export]`, `#[derive(uniffi::Record)]`, `#[derive(uniffi::Enum)]`, and `#[derive(uniffi::Error)]` annotations.
- Native shared libraries (`liblucy_core.so`) are compiled for Android ABIs `arm64-v8a`, `armeabi-v7a`, and `x86_64` via `cargo-ndk` (driven by a Gradle build task or `rust-android-gradle`).
- Release builds optimize for size and safety: `opt-level = "z"`, `lto = true`, `panic = "abort"`, `#![forbid(unsafe_code)]` in `lucy-core`.

### 3.2 Responsibility Matrix

| Concern | Owner | Notes |
|---|---|---|
| `Money` type (`i64` minor units + ISO currency), strict decimal string parsing, bounds, checked math | **Rust** | Rejects >2 decimals (or >0 for 0-decimal currencies like JPY/KRW); no binary floats |
| Display formatting (locale grouping, currency symbol/code) | **Kotlin** | Uses `java.text.NumberFormat` / Android ICU with minor-unit exponent from Rust |
| Goal ledger (`balance`, `progress`, `remaining`, `plan_contribution`, `plan_withdrawal`, `plan_edit`, `plan_delete`) | **Rust** | Validates non-negative running balance across entire entry sequence |
| Transaction validation & in-memory aggregations | **Rust** (rules) / **Kotlin** (Room SQL `SUM`/`COUNT` for large datasets) | Eliminates the original 100-row cap (`AUD-09`) |
| XP/level table, reward policies, daily caps, anti-farming | **Rust** | Single source of truth exported to Kotlin |
| Streak calculation, local-date arithmetic, weekly freeze | **Rust** | Kotlin passes device/user `LocalDate(y, m, d)` and timezone ID |
| Achievement evaluation (31+ rules) | **Rust** | Pure evaluation over `StatsSnapshot` + already-unlocked codes |
| Room persistence, migrations, DataStore, WorkManager, Compose UI, SAF export/import | **Kotlin** | Rust never touches disk, network, or Android APIs |

### 3.3 Thin Use-Case Execution Pattern
Every mutating domain flow in Kotlin follows a strict three-step pattern:
1. **Load:** Repository/use case reads current state from Room + current `Instant`/`LocalDate` from `ClockProvider` (on `Dispatchers.IO`).
2. **Decide:** Call synchronous pure function on `LucyCore` (e.g., `planContribution(...)`, `validateAndPlanTransaction(...)`, `claimDailyReward(...)`).
3. **Persist Atomically:** Inside a single Room `database.withTransaction { ... }`, write the ledger entry/record, append any `reward_event` rows (guarded by `UNIQUE idempotency_key`), update cached columns if any, and return the domain outcome to the ViewModel for UI feedback.

---

## 4. Financial Domain Architecture & Invariants

### 4.1 Monetary Representation
- **Exact Integer Minor Units:** All monetary values are stored and calculated as signed 64-bit integers (`i64` in Rust, `Long` / SQLite `INTEGER` in Kotlin/Room) paired with an explicit ISO 4217 `currency_code` and `exponent` (e.g., `USD`/`ZAR`/`EUR` = 2; `JPY`/`KRW` = 0; `BHD`/`KWD` = 3 if added).
- **Strict Parsing:** User string input is parsed strictly in Rust according to the currency's exponent—no silent rounding, no `Double`/`Float` parsing (`parseFloat` is strictly forbidden).
- **Checked Arithmetic & Bounds:** All additions, subtractions, and accumulations use `checked_add`/`checked_sub` bounded to prevent overflow (`MAX_MONEY_MINOR` aligned across Rust and SQLite).

### 4.2 Mandatory Financial Invariants
1. **Pre-save validation:** Every transaction or goal entry is validated by `lucy-core` before any persistence write.
2. **Invalid operations are no-ops:** Rejected inputs return `LucyError` and never mutate balances or records.
3. **Edit consistency:** Editing a transaction or goal entry recomputes derived balances/totals from the full valid dataset.
4. **Delete consistency:** Deleting (or soft-deleting) a transaction or goal entry updates derived balances and rejects goal ledger edits/deletes that would cause a negative running balance at any point in history (`AUD-17`).
5. **Idempotency / De-duplication:** Mutating operations and reward grants carry stable client-generated UUIDs and idempotency keys so repeated taps, retries, or process restarts cannot double-apply an operation.
6. **Transaction atomicity:** Multi-table updates (e.g., transaction + reward event, or goal contribution + cached balance + completion flag + reward events) execute inside a single Room `@Transaction`.
7. **Currency precision:** Zero-decimal currencies (`JPY`, `KRW`) disallow fractional input and display 0 decimal places.
8. **Historical accuracy:** Historical entries preserve their amount, currency, local calendar date, timezone ID, and timestamp (`occurred_at`). Editing/archiving a goal never deletes or rewrites its `goal_entry` ledger (`AUD-13`, `AUD-14`).
9. **True ledger-based goal progress:** Goal balance = `SUM(contributions) - SUM(withdrawals)` over non-deleted entries; completion = `balance >= target_minor`; UI progress percentage is clamped `[0, 100]` without mutating underlying overfunded amounts.
10. **Uncapped analytics:** Dashboard totals and Analytics charts compute over the **complete** persisted dataset using SQL aggregates (`SUM`, `COUNT`, `GROUP BY`) rather than a truncated query list (`AUD-09`).
11. **Restart durability:** All committed financial records are immediately persisted to SQLite/Room and survive process death and app restarts.

---

## 5. Data Persistence & Database Design (Room + DataStore)

### 5.1 Room SQLite Schema Direction
All monetary columns use `INTEGER` (`Long` minor units) + ISO currency text. Dates use explicit ISO local date strings (`YYYY-MM-DD`) plus `timezone_id` alongside UTC epoch milliseconds (`created_at`, `occurred_at`).

| Table | Purpose & Key Columns | Integrity Constraints |
|---|---|---|
| `profile` | Single local profile (`id = 1`, `display_name`, `currency`, `timezone_id`, `theme_id`, `onboarding_completed`, `created_at`) | Single row enforced |
| `goal` | Savings goals (`id`, `name`, `description`, `target_minor`, `currency`, `deadline_date`, `icon`, `color`, `archived_at`, `completed_at`, `reward_granted`, `created_at`) | Status derived from `archived_at` + ledger balance |
| `goal_entry` | Append/soft-delete ledger (`id`, `goal_id`, `kind` [`CONTRIBUTION`\|`WITHDRAWAL`], `amount_minor`, `note`, `occurred_at`, `deleted_at`) | FK `goal_id` `ON DELETE RESTRICT`; indexed `(goal_id, occurred_at)` |
| `txn` | Income & expense records (`id`, `kind`, `amount_minor`, `currency`, `category_id`, `description`, `notes`, `local_date`, `timezone_id`, `created_at`, `updated_at`) | FK `category_id` `ON DELETE SET NULL`; indexed `(local_date)`, `(category_id)` |
| `category` | Transaction categories (`id`, `name`, `icon`, `color`, `is_default`, `sort_order`) | `UNIQUE(name)`; seeded atomically on DB creation |
| `budget` | Category budgets (`id`, `category_id`, `amount_minor`, `period`, `alert_threshold`, `rollover_enabled`, `start_date`) | FK `category_id` `ON DELETE CASCADE`; kept pending Q5 confirmation |
| `reward_event` | Append-only gamification ledger (`id`, `kind`, `xp`, `coins`, `source_type`, `source_id`, `local_date`, `idempotency_key`, `created_at`) | `UNIQUE(idempotency_key)`; total XP/coins derived via `SUM` |
| `achievement_unlock` | Unlocked achievement codes (`code` PK, `unlocked_at`) | Written inside same `@Transaction` as `reward_event` |
| `daily_claim` | Daily reward claims (`local_date` PK, `streak_day`, `reward_event_id`) | Prevents double-claims per local calendar date |
| `streak_state` | Streak state (`id = 1`, `current`, `longest`, `last_claim_date`, `freeze_available`, `freeze_refilled_on`) | Updated atomically with `daily_claim` |
| `challenge_instance` | Weekly challenges (`id`, `def_id`, `week_id`, `start_date`, `end_date`, `progress`, `target`, `completed_at`, `claimed_at`) | Subject to Q5 confirmation |
| `powerup_inventory` | Owned/active power-ups (`def_id` PK, `quantity`, `active_until`) | Subject to Q5 confirmation |

### 5.2 DataStore Preferences
Stores non-relational user preferences: `onboarding_done`, `theme_id`, `motion_level` (Full / Reduced / System), `celebration_intensity`, `sound_enabled`, `haptics_enabled`, notification toggles/reminder times, and display formatting options. Every visible settings control must map to persisted DataStore state and real behavior (zero placebo switches, fixing `AUD-27`).

### 5.3 Migrations
- `exportSchema = true` committed under `app/schemas/`.
- Every schema version increment requires an explicit Room `Migration` tested with `MigrationTestHelper` (covering fresh install + upgrade paths). Destructive fallback migrations are forbidden in release builds.

---

## 6. Navigation & Presentation Architecture

- **UI Framework:** Jetpack Compose + Material 3 (`LucyTheme`).
- **State Management:** Unidirectional Data Flow (UDF). Each screen has a `@HiltViewModel` exposing `StateFlow<UiState>` (combining Room `Flow`s and domain state) and handling explicit user intent methods.
- **Navigation Compose (Type-Safe Routes):**
  - Start destination determined by `onboarding_done` (`Onboarding` vs `Home`).
  - Persistent bottom navigation bar with 5 destinations (`Home`, `Transactions`, `Goals`, `Analytics`, `Rewards`) and a raised center `+` FAB launching the Add Transaction modal bottom sheet.
  - Secondary routes: `GoalDetail(goalId)`, `Challenges`, `Budgets` (if confirmed), `Settings`.
- **Theming & Visual Identity:** Data-driven `ThemeSpec` objects (Material 3 color schemes, rarity tokens, Lucy outfit hoodie colors, particle & background effect specs) replacing the web CSS class system. Only complete themes with full token definitions are shipped (`AUD-23`).
- **Accessibility & Motion:** Minimum 48dp touch targets, TalkBack content descriptions on rings/amounts/charts, dynamic system font scaling (no scaling lock), and strict adherence to `Settings.Global.ANIMATOR_DURATION_SCALE` plus the user's in-app reduced-motion setting.

---

## 7. Dependency Injection & Error Handling

- **Hilt:** `@HiltAndroidApp` in `LucyApplication`, `@HiltViewModel` per screen, `@Singleton` modules providing `AppDatabase` + DAOs, `DataStore<Preferences>`, `LucyCore` wrapper, and `ClockProvider`.
- **Error Handling:**
  - `lucy-core` returns `Result<T, LucyError>` where `LucyError` enumerates validation errors (e.g., `InvalidAmount`, `PrecisionExceeded`, `InsufficientGoalBalance`, `NegativeRunningBalance`, `GoalArchived`, `AlreadyClaimedToday`, `InsufficientCoins`).
  - Repositories and use cases wrap domain + persistence calls in typed `AppResult<T>` outcomes; UI renders inline field validation errors, non-blocking snackbars/banners, and dedicated loading/empty/error states (never blank screens or swallowed exceptions).

---

## 8. Security & Privacy Boundaries

- **Data Protection:** `android:allowBackup="false"` (or explicit encrypted backup exclusion rules), `usesCleartextTraffic="false"`, and zero sensitive financial values or personal identifiers in Logcat (`BuildConfig.DEBUG` logs strictly sanitized).
- **Untrusted Input Boundary:** Imported JSON backup files (Stage 7) and any future cloud sync payloads (Stage 8) are treated as untrusted input—validated structurally in Kotlin and semantically/numerically in `lucy-core` before any transactional write.
- **Encryption Honesty:** Room SQLite is local app-private sandbox storage; **we do not claim database-at-rest encryption** unless SQLCipher + Android Keystore key wrapping is explicitly implemented, verified, and documented in a future stage.
- **Secrets Hygiene:** No API keys, signing passwords, or tokens committed in source control. Release signing uses CI secrets/environment injection.
- **Future Cloud Auth (Stage 8):** Deferred until local-first parity is verified; any future auth tokens must reside in Android Keystore-backed storage and server economy rules must enforce caller identity (`AUD-03`).

---

## 9. Testing Strategy

1. **Rust (`lucy-core`):**
   - `cargo test` unit tests for every module: zero, negative, overflow, precision boundaries, 0/2/3-decimal currencies, ledger edits/deletes, idempotency, caps, streak/timezone boundaries, and all 31+ achievement rules.
   - Property-based tests (`proptest`) verifying invariants across arbitrary operation sequences.
   - **Golden Vectors:** Deterministic JSON test vectors committed in-repo and consumed by Kotlin tests to prove FFI parity.
2. **Android / Kotlin:**
   - JVM unit tests (ViewModels, use cases with fake/real `LucyCore`).
   - Room in-memory DAO tests & `MigrationTestHelper` upgrade tests.
   - Large-dataset aggregate tests (`> 100` transactions) verifying uncapped totals (`AUD-09`).
   - Compose UI tests for critical financial journeys (create goal, contribute, withdraw, edit ledger, add/edit/delete transaction, restart persistence).
   - Roborazzi screenshot tests for theme/layout/accessibility verification.
3. **CI Pipeline:** GitHub Actions running `cargo test`, `cargo-ndk` ABI builds, `./gradlew --no-daemon testDebugUnitTest assembleDebug`, and lint/ktlint checks.
