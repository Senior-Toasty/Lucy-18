# Lucy — Architecture Decisions, Conflicts & Open Questions

**Status:** Stage 0 Baseline  
**Purpose:** Record key architectural decisions (ADRs), trade-offs, documentation conflicts discovered during Stage 0 inspection, and unresolved product questions requiring project owner confirmation before Stage 1/Stage 3 business rules are frozen.

---

## Part 1: Architecture Decision Records (ADRs)

### ADR-001: Local-First Persistence (Room + DataStore) Over Cloud-First Backend
- **Context:** The original web/Capacitor app depended on a Supabase backend reported unreachable (`AUD-02`), relied on an unapplied `v2` migration (`AUD-01`), and suffered server-side security flaws (`AUD-03`).
- **Decision:** Use **Room (SQLite)** for relational financial/ledger data and **Jetpack DataStore** for preferences as the authoritative local store from launch. Defer cloud auth/sync to Stage 8 behind an abstract `SyncRepository`.
- **Alternatives Considered:** Immediate Supabase/Firebase backend integration. Rejected because core personal finance operations must work 100% offline with deterministic transactional integrity.
- **Trade-offs:** Multi-device sync is unavailable in v1; mitigated by complete SAF JSON export/import in Stage 7.

### ADR-002: Kotlin + Rust (`lucy-core`) Responsibility Split
- **Context:** Original financial math used JS `parseFloat` outside Goals (`AUD-10`, `AUD-11`), duplicated level/reward tables between TS and SQL (`AUD-20`), and lacked ledger edit/delete safety (`AUD-17`).
- **Decision:** Put all pure deterministic domain rules, money parsing/arithmetic, ledger planning, gamification formulas, and achievement evaluation in a pure Rust crate (`lucy-core`), while Kotlin owns Android UI, Room I/O, DataStore, ICU formatting, and scheduling.
- **Alternatives Considered:** Pure Kotlin domain module. Rejected per project mandate (`GEMINI.md` + `LUCY_REBUILD_ARCHITECTURE.md`) and because Rust provides `#![forbid(unsafe_code)]`, strict overflow checking, fast `proptest` suites, and portable golden-vector verification.
- **Trade-offs:** Adds `cargo-ndk` + UniFFI build complexity and requires ABI-specific `.so` packaging (`arm64-v8a`, `armeabi-v7a`, `x86_64`).

### ADR-003: UniFFI (Proc-Macro) vs. Hand-Written JNI
- **Context:** Kotlin must invoke `lucy-core` reliably without memory bugs or boilerplate drift.
- **Decision:** Use **UniFFI** (proc-macro style) with synchronous, coarse-grained record inputs/outputs.
- **Alternatives Considered:** Manual C-ABI + JNI wrappers. Rejected as error-prone, unsafe-heavy, and high maintenance for dozens of domain records/enums.
- **Trade-offs:** Binding generation depends on aligned UniFFI versions in `Cargo.toml` and Gradle; mitigated by pinning versions and smoke-testing FFI in Stage 2.

### ADR-004: Exact `i64` Integer Minor Units + ISO 4217 Exponents
- **Context:** Binary floating-point types cause rounding drift and fail `0.1 + 0.2` invariants (`AUD-10`, `AUD-11`).
- **Decision:** Represent money strictly as `Money { minor: i64, currency: Currency }` where `Currency` defines ISO code and minor-unit exponent (`0` for JPY/KRW, `2` for USD/EUR/ZAR/etc., `3` if needed). Store as SQLite `INTEGER`.
- **Alternatives Considered:** `BigDecimal` / `rust_decimal`. Minor-unit `i64` with explicit bounds (`<= 999_999_999_999_999` minor units) maps cleanly across Rust, UniFFI, Kotlin `Long`, and SQLite `INTEGER` with zero precision ambiguity.
- **Trade-offs:** Multi-currency FX conversion is out of scope unless explicitly added later; cross-goal totals require either a single profile currency or per-currency grouping (see Open Question Q9).

### ADR-005: Append-Only Ledger Pattern (`goal_entry` & `reward_event`)
- **Context:** Original daily claims, challenges, and goal edits modified cached columns non-atomically (`AUD-05`, `AUD-14`, `AUD-21`), enabling negative balances and duplicate/stale rewards.
- **Decision:** Persist `goal_entry` rows and `reward_event` rows (with `UNIQUE idempotency_key`) as the source of truth inside Room `@Transaction` blocks. Goal balances, total XP, level, and coin balances are derived from their ledgers (any cached column is strictly rewritten inside the same transaction).
- **Trade-offs:** Slightly more complex queries (`SUM`), mitigated by proper SQLite indexes on `(goal_id, occurred_at)` and `(local_date)`.

### ADR-006: Single `:app` Gradle Module + One `lucy-core` Crate
- **Context:** Early over-modularization slows iteration in a greenfield rebuild.
- **Decision:** Use one Android Gradle module (`:app`) organized by package-by-feature (`ui/<feature>`, `domain`, `data`, `core/rust`, `di`) plus one Rust crate (`lucy-core`).
- **Alternatives Considered:** Multi-module Gradle setup (`:core:domain`, `:feature:goals`, etc.). Deferred until build scale requires it.

### ADR-007: Local Calendar Dates + Timezone ID Storage
- **Context:** Original app mixed `Date.toISOString()` (UTC) and `date-fns` local dates (`AUD-28`), causing midnight claim/analytics mismatches.
- **Decision:** Kotlin supplies both `epoch_ms` (`Instant`) and user local `Date(y, m, d)` + IANA `timezone_id` to `lucy-core`, storing `local_date` and `timezone_id` on transactions and claims.

### ADR-008: Data-Driven `ThemeSpec` + Curated Complete Themes
- **Context:** Original app listed 160 theme IDs where ~106 had no CSS styling (`AUD-23`).
- **Decision:** Replace CSS overrides with typed Kotlin `ThemeSpec` definitions (Material 3 `ColorScheme` + Lucy outfit + particle config). Ship **only** themes that have complete, tested specs.

### ADR-009: Toolchain & CI Strategy for Ephemeral Sandbox
- **Context:** Stage 0 environment inspection confirmed the current AI Studio container is Linux `x86_64` with `node`, `npm`, `git`, `gcc`, `make`, `curl`, and `python3`, **but lacks** `rustc`/`cargo`/`rustup`, `cargo-ndk`, JDK 21, Gradle, and Android SDK/NDK.
- **Decision:** Keep Stage 0 strictly to architecture/documentation here. Execute Stage 1 (`cargo test`) and Stage 2+ (`./gradlew assembleDebug`) either in a local workstation or via **free GitHub Actions runners** (Ubuntu runner with `dtolnay/rust-toolchain`, `cargo-ndk`, Temurin JDK 21, and `android-actions/setup-android`), or by installing `rustup` in a persistent Rust-capable dev environment if permitted.

---

## Part 2: Documentation Conflicts Identified

| # | Conflict | Source A | Source B | Implication & Handling |
|---|---|---|---|---|
| **C-01** | **Stage vs. Phase Numbering & Grouping** | `LUCY_REBUILD_ARCHITECTURE.md` §K defines 12 Phases (`0–11`: Rust core -> Skeleton -> Profile -> Goals -> Transactions -> Gamification -> Dashboard -> Themes -> Challenges/Notifications -> Export -> Release). | Rebuild Prompt §8 defines 10 Stages (`0–9`: Stage 3 merges Profile + Transactions + Goals + Budgeting; Stage 4 is Dashboard/Analytics; Stage 5 is Gamification; Stage 7 includes Debt Tracking). | Roadmap (`docs/DEVELOPMENT_ROADMAP.md`) adopts the Prompt's Stage `0–9` sequence while preserving every Phase `0–11` technical exit criterion. |
| **C-02** | **Progress File Location** | `GEMINI.md` §15 specifies root-level `PROGRESS.md`. | Rebuild Prompt §11 specifies `"docs/PROGRESS.md"`. | Created `docs/PROGRESS.md` for Stage 0 per Prompt §11 and root-level `HANDOFF.md`. Flagged for owner to pick one canonical path so two progress files do not drift. |
| **C-03** | **Budgets & Debt Tracking Scope** | `LUCY_FEATURE_INVENTORY.md` & `LUCY_MIGRATION_CHECKLIST.md` mark Budgets (`F-20`) as `DECIDE`, and **Debt tracking does not appear anywhere** in the Project Bible (`F-01`–`F-40`). | Rebuild Prompt §8 includes "Budgeting" in Stage 3 (Core Financial) and "Debt tracking" in Stage 7 (Advanced). | Budgeting and Debt tracking are flagged as owner decisions before Stage 3 / Stage 7 implementation; undocumented features will not be invented without product rules. |
| **C-04** | **Achievement Count & Onboarding Badge** | `HANDOFF` cited 32 achievements; `Onboarding.tsx` (`F-04`) promises a `"New Friend"` achievement. | SQL seed (`LUCY_PROJECT_BIBLE.pdf` §E.7, `AUD-35`) actually contains **31** achievements and no `"New Friend"` badge. | **Resolved (ADR-013):** Canonical catalog is **31 achievements** (`12,025 XP`, `6,005 coins`). `"New Friend"` claim is absent from native Onboarding UI; onboarding grants `+100 coins` (`0 XP`) idempotently (`ADR-012`). |
| **C-05** | **Level Table & Title Mismatch (`AUD-20`)** | TypeScript `getLevelInfo` and SQL `calculate_level` / `get_level_title` disagree on titles at XP `5,000–5,999`, L25, and L50, and Level 10 spans `4,500–5,999` across two bands with no cap. | Architecture (`I.2`, `I.6`) mandates one canonical Rust level table and a decided cap. | **Resolved (ADR-010):** Adopted TS title progression across disjoint bands capped at **Level 100 (`"Financial Legend"`)** at `250,000+` XP (`lucy-core/src/levels.rs`). |
| **C-06** | **Secret Achievement Thresholds (`AUD-19`)** | `achievement_definitions` seed describes `big_spender` as `"over 10,000"` (`condition_value = 10000`) and `night_owl` as `2am` (`2`). | `AddTransactionSheet` fired `big_spender` at `>= 1,000` (including income) and shadowed `night_owl` behind `hour < 6`. | **Resolved (ADR-013):** `night_owl` = local hour `00..04`, `early_bird` = local hour `05..08`, `big_spender` = **expense-only** `>= 10,000` major units (`10_000 * 10^exponent`). |
| **C-07** | **Target Environment vs. Current Sandbox** | `GEMINI.md` & Prompt mandate Android-only Kotlin + Rust (`lucy-core`). | Current AI Studio container is a Node.js 22 web sandbox with no JDK, Gradle, Android SDK/NDK, Rust, or `.git` directory. | Stage 0 documentation is completed here; Stage 1/2 builds require Rust/Android tooling locally or via GitHub Actions CI. |

### ADR-010: Canonical Level Progression & Level 100 Cap (`AUD-20`, `X-01`)
- **Context:** Original TS and SQL implementations disagreed on level titles at band boundaries and gave Level 10 an accidental `1,500`-XP dual-band span (`4,500–5,999`) with no maximum level.
- **Decision:** Define a single authoritative table in `lucy-core/src/levels.rs` with strictly disjoint XP bands, TS titles, and a Level 100 cap:
  - `0..4,999` XP -> `500` XP/level -> L1–L10 (`"Coin Collector"`)
  - `5,000..19,999` XP -> `1,000` XP/level -> L11–L25 (`"Gem Hoarder"`)
  - `20,000..74,999` XP -> `2,200` XP/level -> L26–L50 (`"Savings Champion"`)
  - `75,000..249,999` XP -> `3,500` XP/level -> L51–L100 (`"Wealth Wizard"`)
  - `>= 250,000` XP -> capped at Level 100 (`"Financial Legend"`, `progress_bps = 10_000`, `is_max_level = true`). Negative `total_xp` clamps safely to `0`.

### ADR-011: Streak Freeze, Weekly Auto-Refill & One-Time Milestone Payouts (`AUD-05..08`, `X-02`)
- **Context:** Original daily claims were non-atomic, paid milestone rewards (`100`–`5,000` coins) every day inside the bracket (`AUD-07`), showed inert freeze indicators (`AUD-06`), and showed mismatched previews/duplicate modals (`AUD-08`).
- **Decision:** Move all streak math to `lucy-core/src/streak.rs` on strict local ISO calendar dates (`YYYY-MM-DD`):
  - Base daily reward climbs Days `1–6` (`(10c, 25xp)`..`(50c, 50xp)`) and plateaus at `(50c, 50xp)` for `day >= 7`.
  - Exact milestone days grant separate idempotent bonus events (`idempotency_key = "streak_milestone:<day>"`): D7 `(+100c, +100xp)`, D14 `(+250c, +200xp)`, D30 `(+1,000c, +500xp)`, D100 `(+5,000c, +2,000xp)`. Inert text labels (`"Mystery Box"`, etc.) are omitted.
  - Missing exactly one day (`days_diff == 2`) consumes `streak_freeze_available` and schedules `freeze_refilled_on = today + 7 days`; `evaluate_streak(state, today)` drives both Home, Rewards, and a single root `DailyRewardDialog` with live lapse detection (`effective_current_streak = 0` when unrecoverably lapsed).

### ADR-012: Anti-Farming Reward Policy & Ledger-Derived Economy (`AUD-15`, `F-24`, `X-18..20`)
- **Context:** Unbounded `+10` transaction XP and `+15` `0.01`-contribution XP allowed unlimited farming, while cached coin/XP columns drifted from actual history.
- **Decision:** Derive total XP, total coins, coins earned/spent, and daily XP progress strictly from `reward_event` (`UNIQUE idempotency_key`):
  - Onboarding starting bonus: `+100 coins` (`0 XP`, `idempotency_key = "onboarding:starting_bonus"`).
  - Transactions: `+10 XP` capped at `50 XP / local_date`; edits/deletes do not claw back XP, and persistence succeeds even when capped.
  - Goal contributions: non-completing `+15 XP` capped at `45 XP / local_date`, requiring `amount_minor >= 10^currency_exponent` (`1` major unit); withdrawals grant `0 XP`; first-time goal completion awards `+500 XP + 100 coins` once per goal (`goal.reward_granted = true` + `idempotency_key = "goal_complete:<goalId>"`).

### ADR-013: 31-Badge Achievement Catalog & Event-Driven Evaluator (`AUD-18`, `AUD-19`, `X-03`)
- **Context:** Original client checker suffered a 100-row cap, missing handlers (`night_owl`, `comeback_kid`, `big_spender` wrong threshold/type), and stale cached counters.
- **Decision:** Host the complete **31-badge catalog** (`8` Common, `7` Uncommon, `8` Rare, `6` Epic, `2` Legendary; `12,025 XP`, `6,005 coins`) in `lucy-core/src/achieve.rs`. Evaluate `StatsSnapshot` synchronously inside Room write transactions after transactions, goals, contributions, and daily claims. Mark the 3 budget badges (`first_budget`, `under_budget`, `frugal_master`) with `requires_budgets = true` and surface `"Requires Budgets (upcoming)"` honestly in the UI.

### ADR-014: Optional Firebase Authentication, Local-First Preservation & UID Isolation
- **Context:** Stage 8 introduces optional multi-device backup and sync without compromising Lucy's local-first offline reliability or mixing records across user accounts.
- **Decision:** Keep Room + DataStore as the primary source of truth regardless of auth state. `AuthRepository` supports Firebase email/password sign-up, sign-in, password reset, sign-out, and account deletion (`RecentLoginRequired` re-authentication). Signing out, switching UIDs, or deleting the cloud account cancels `CloudSyncWorker`, clears `sync_outbox` / `sync_metadata` / `sync_conflict` and sync cursors, and preserves all local financial and gamification data.
- **Trade-offs:** Signing into a different UID triggers a fresh sync baseline against that account rather than inheriting another user's sync metadata.

### ADR-015: Client-Side AES-256-GCM Encrypted Cloud Backups (`staging -> complete`)
- **Context:** Cloud backups must never expose plaintext financial records or overwrite valid backups on partial uploads or wrong passphrases.
- **Decision:** Encrypt JSON backups locally in `BackupCryptoManager` using AES-256-GCM (12-byte IV, AAD bound to `uid`, `backupId`, and envelope version, PBKDF2-HMAC-SHA256 `120_000` iterations with 16-byte salt, SHA-256 plaintext hash, plus optional Android Keystore wrapping). Upload to Firestore `/users/{uid}/backups/{backupId}` with `status = "staging"`, read back and verify decryption before promoting to `"complete"`, and validate passphrases and snapshots completely before mutating Room during restore.

### ADR-016: Offline-First Sync Outbox, Non-Negative Ledger Pull Validation & Manual Conflict Resolution
- **Context:** Offline edits, retries, and concurrent device changes cannot rely on blind last-write-wins overwrites or allow invalid goal balances.
- **Decision:** Record local Room mutations transactionally in `sync_outbox` (`MIGRATION_1_2`) only when cloud consent and sync are enabled. `CloudSyncRepository` pushes via optimistic version checks, retries transient failures with exponential backoff, validates incoming `goal_entry` ledgers for non-negative running balances before applying remote writes, and surfaces divergent writes as explicit `sync_conflict` items resolved by user choice (`KEEP_LOCAL` or `USE_CLOUD`). Strict `/firestore.rules` enforce owner-only access and schema checks.

### ADR-017: F-32 Goal Milestones in Rust (`lucy-core/src/milestones.rs`)
- **Context:** Goal milestones (`25%`, `50%`, `75%`, `100%`) must use exact integer math, avoid floating-point boundary drift, and avoid double-granting celebration events when users withdraw and re-contribute or edit goal targets.
- **Decision:** Evaluate milestone thresholds in `lucy-core` using `i128` cross-multiplication (`balance * 100 >= target * percent`), persist `goal_milestone` rows in Room (`v2`), separate `currently_reached` from monotonic `reward_granted` + `first_reached_at_ms`, and suppress archived goals.

### ADR-018: Stage 10 Theme Studio (`225` Themes, `15` Categories, `14` Procedural Animations)
- **Context:** Stage 10 requires >= 200 additional genuinely unique themes with distinct palettes, contrast verification, animations, search, categories, favorites, recents, and live preview without breaking `LucyMascot` or degrading Canvas frame times.
- **Decision:** Keep the `15` core themes in `ThemeCatalog.kt` and add `210` distinct themes in `ThemeCatalogExpanded.kt` (`225` total across `15` categories, >= 14 themes per category), each verified >= 4.5:1 WCAG AA contrast, paired with `ThemeAnimationConfig` across `14` procedural `ThemeAnimationStyle` renderers in `ThemeBackground.kt` honoring `LocalReducedMotion`. Extract a dedicated `ThemesRoute` -> `ThemesScreen` with search, category/light-dark/unlocked/favorites/recents filters, and an interactive Live Animated Preview modal while simplifying `SettingsScreen` into a compact summary card launcher.

### ADR-019: Expanded Deterministic Achievement Catalog (`241` Badges) Without Room Schema Bump
- **Context:** Stage 10 expands achievements by 200+ unique badges while preserving exact Rust ownership, deterministic evaluation, and existing Room `version = 2` database migrations.
- **Decision:** Author all `241` achievements (`54` Common, `49` Uncommon, `49` Rare, `45` Epic, `44` Legendary; `134,105 XP`, `67,040 coins`) in `lucy-core/src/achieve.rs` with `23` `AchievementConditionType` variants (time-hour logging, single-entry thresholds, category diversity, weekday/weekend activity, net cashflow, budget placeholders, cumulative XP/coins, etc.) and matching UniFFI bindings (`lucy_core.kt`). Compute the new `StatsSnapshot` metrics via read-only Room aggregate queries in `Daos.kt` without bumping `AppDatabase` version.

### ADR-020: Multi-Provider Firebase Auth & Server-Authoritative Full Unlock Entitlement
- **Context:** Stage 10 expands authentication to Google (Credential Manager), Apple (OAuthProvider), Phone OTP, and Email/Password, and adds a secure Full Unlock entitlement for the owner account without embedding personal emails or client-side bypasses in source code.
- **Decision:** Implement Google, Apple, Phone OTP, Email/Password sign-in, provider linking/unlinking, and multi-provider re-authentication deletion in `FirebaseGateways.kt`, `AuthCredentialHelper.kt`, `AuthRepository.kt`, and `CloudAccountViewModel.kt`. Implement `EntitlementRepository` verifying Firebase ID token custom claims (`fullUnlock == true`) or read-only Firestore `/users/{uid}/entitlement/status` (`allow write: if false` in `/firestore.rules`), managed externally via `scripts/grant-owner-entitlement.mjs --uid <UID>` and cached in DataStore strictly bound to `uid` for offline continuity.

### ADR-021: Dynamic Time-Based Greeting Refresh & Multi-Mode Adaptive App Icon
- **Context:** Dashboard greetings must update automatically across time-of-day, date, and timezone transitions while paused or foregrounded, and launcher icons must support light, dark (`drawable-night`), and Material You `<monochrome>` modes.
- **Decision:** Trigger `MainViewModel.refreshClockState()` from `MainActivity` on `Lifecycle.Event.ON_RESUME` and a `RECEIVER_NOT_EXPORTED` `BroadcastReceiver` listening for `ACTION_TIME_CHANGED`, `ACTION_DATE_CHANGED`, and `ACTION_TIMEZONE_CHANGED`. Provide adaptive launcher assets across `drawable`, `drawable-night`, `values`, `values-night`, and `mipmap-anydpi-v33`. Keep `LucyMascot.kt` untouched pending post-Stage 10 mascot selection.

---

## Part 3: Unresolved Product Questions Requiring Owner Decision

Decisions below combine `Q1–Q10` from `docs/audits/LUCY_AUDIT_REPORT.md` / Project Bible §L with Stage 0 prompt findings:

1. **Savings vs. Spending Model (`Q4` / `AUD-12`):** **Resolved in Stage 4** — Virtual Envelopes (`SavingsModel.VIRTUAL_ENVELOPE`).
2. **Canonical Level Table & Cap (`AUD-20` / `X-01`):** **Resolved in Stage 5 (ADR-010)** — TS titles, disjoint bands, Level 100 cap (`"Financial Legend"`).
3. **Economy Rebalance — Streaks, XP Caps & Bonuses (`AUD-06`, `AUD-07`, `AUD-15`):** **Resolved in Stage 5 (ADR-011, ADR-012)** — One-time streak milestones, `50c/50XP` plateau, 7-day auto-refill freeze, `50`/`45` daily XP caps, `>= 1` major unit contribution minimum.
4. **Achievement Repairs (`AUD-18`, `AUD-19`, `AUD-35`):** **Resolved in Stage 5 (ADR-013)** — 31 canonical badges (`12,025 XP` / `6,005 coins`), no `"New Friend"` onboarding promise, `night_owl` `00:00–04:59`, `early_bird` `05:00–08:59`, `big_spender` expense-only `>= 10,000 * 10^exponent`.
5. **Scope of `DECIDE` Features (`Q5`, Stage 3/7):** Confirm `KEEP` / `REDESIGN` / `DROP` for:
   - **Budgets (`F-20`)** (listed in Prompt Stage 3)
   - **Recurring transactions, tags, receipts (`F-19`)**
   - **Weekly challenges (`F-29`)**
   - **Power-ups & shop (`F-30`)** (keep only implemented boosts or implement all 6?)
   - **Debt tracking** (mentioned in Prompt Stage 7; not in Project Bible)
6. **Theme Set (`Q7` / `AUD-23`):** **Implemented in Stage 6 (`ADR-008`)** — Shipped a curated catalog of **15** complete, WCAG AA contrast-tested free themes across 5 categories (`ThemeCatalog.kt`, 4 starter themes in Onboarding) with zero stub IDs. Additional tested `ThemeSpec`s can be appended if desired.
7. **Currencies & Per-Goal Currency (`Q9` / `AUD-11`):** Confirm launch support for the 15 documented currencies with accurate ISO exponents (`0` decimals for `JPY`/`KRW`). Should goals use the profile's single active currency, or allow per-goal currencies?
8. **Mascot & Brand Assets (`Q10`):** **Implemented in Stage 6** — Native Compose Canvas `LucyMascot` supporting all 15 documented expressions and per-theme outfits/accessories (`ThemeCatalog.kt`), swappable later if external illustration/Lottie files are provided.
9. **Cloud Sync & Legacy Data (`Q1`, `Q2`, `Q8`):** **Resolved for Cloud in Stage 8 (`ADR-014`..`ADR-016`)** — Optional Firebase Auth, encrypted cloud backups, and offline-first sync added with explicit user consent while remaining 100% functional offline; legacy Supabase web-app import (`Q2`/`Q8`) remains out of scope unless requested.
10. **Progress File Canonical Path (`C-02`):** Keep `docs/PROGRESS.md` (Prompt §11) or root `PROGRESS.md` (`GEMINI.md` §15)?
