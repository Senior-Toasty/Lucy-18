# Lucy — Android Rebuild Development Roadmap

**Status:** Stage 10 Implemented (Comprehensive Testing & Release Verification Begin Next)  
**Structure:** Aligned with the 11-Stage Rebuild Plan (Stages 0–10) and cross-mapped to the 12 Phases (0–11) in `docs/architecture/LUCY_REBUILD_ARCHITECTURE.md`.

---

## Stage & Phase Mapping Overview

| Prompt Stage | Equivalent Rebuild Architecture Phase(s) | Milestone | Gate / Dependency |
|---|---|---|---|
| **Stage 0** | Phase 0 (Baseline & Decisions) | M0: Architecture Baseline | Must complete before Stage 1 |
| **Stage 1** | Phase 1 (Rust Core `lucy-core`) | M1a: Verified Financial Core | Requires Stage 0 + Rust toolchain + Q4/AUD-20 decisions |
| **Stage 2** | Phase 2 + partial Phase 3 (Android Skeleton) | M1b: Walking Skeleton (APK + UniFFI) | Requires Stage 1 API shape + JDK 21 / Android SDK / NDK |
| **Stage 3** | Phase 3, 4, 5 (+ Budgeting if confirmed) | M2: Core Financial MVP | Requires Stage 1 + Stage 2 |
| **Stage 4** | Phase 7 (Dashboard & Analytics) | M2+: Savings-First Insights | Requires Stage 3 |
| **Stage 5** | Phase 6 + partial Phase 9 (Gamification) | M3: Gamified MVP | Requires Stage 1, 3, 4 |
| **Stage 6** | Phase 8 (Visual Identity, Themes, Mascot) | M4a: Visual & UX Parity | Requires Stage 2, 5 |
| **Stage 7** | Phase 9 (Notifications/Challenges) + Phase 10 (Export/Import) | M4b: Feature Complete Local App | Requires Stage 3–6 + Q5 decisions |
| **Stage 8** | Phase 11 optional cloud scope (I.8) | Optional Cloud Sync | Requires verified local parity + Q1 decision |
| **Stage 9** | Phase 11 (Hardening & Release) | M5: Production Release | Requires all prior in-scope stages |
| **Stage 10** | Post-Release UX & Feature Expansion | M6: Personalisation & Multi-Provider Auth | Implemented; comprehensive testing begins next |

---

## Stage 0: Complete Inspection and Architecture (CURRENT)
- **Objective:** Audit repository, read all mandatory docs, inspect environment/tooling, document target architecture, roadmap, conflicts, and ADRs.
- **Deliverables:** `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT_ROADMAP.md`, `docs/ARCHITECTURE_DECISIONS.md`, `docs/PROGRESS.md`, `HANDOFF.md`.
- **Acceptance Criteria:**
  - All 5 mandatory documents, `GEMINI.md`, and `README.md` read completely.
  - Available vs. missing tooling verified via command output.
  - All documentation conflicts and open product questions (`Q1–Q10` + prompt conflicts) recorded without guessing.
  - Zero premature UI or Stage 1 code written before Stage 0 completion.

## Stage 1: Rust Financial Foundation (`lucy-core`)
- **Objective:** Implement and exhaustively test pure Rust domain logic before any Android UI/persistence depends on it.
- **Scope:**
  - `money`: `i64` minor units, 15+ ISO 4217 currencies with exact exponents (0/2/3 decimals), strict parsing, checked arithmetic, overflow bounds.
  - `ledger`: goal entry sequence evaluation, `balance`, `progress` (clamped), `remaining`, `plan_contribution`, `plan_withdrawal`, `plan_edit`, `plan_delete` (rejecting negative running balances at any point in history), archive guards.
  - `txn`: transaction validation, category/day aggregate helpers.
  - `levels`, `rewards`, `streak`, `achieve` (31+ rules), `challenge`, `powerup`, `budget`, `errors`.
  - Golden vector JSON generator for FFI parity testing.
- **Dependencies:** Stage 0 complete; owner sign-off on Q4 (savings model), AUD-20 (canonical level table), AUD-06/07 (streak/milestone economy).
- **Acceptance Criteria:**
  - `#![forbid(unsafe_code)]`, zero floating-point money math.
  - `cargo test` passes 100% unit + `proptest` property tests covering zero, negative, overflow, decimal precision, duplicate idempotency, and boundary cases.
  - Golden vectors committed.

## Stage 2: Android Foundation
- **Objective:** Establish a compiling, testable Kotlin + Compose + Hilt + Room + DataStore + UniFFI Android skeleton.
- **Scope:**
  - Gradle Kotlin DSL project (`compileSdk 36`, `targetSdk 36`, `minSdk 24`), version catalog (`libs.versions.toml`).
  - `cargo-ndk` / `rust-android-gradle` integration producing `liblucy_core.so` for `arm64-v8a`, `armeabi-v7a`, `x86_64`.
  - `AppDatabase` (Room with `exportSchema = true`), `MigrationTestHelper`, DataStore Preferences, Hilt modules, Navigation Compose shell, Material 3 `LucyTheme`, and `LucyCore` UniFFI smoke test.
- **Dependencies:** Stage 1 API shape; JDK 21, Android SDK 36, Android NDK, `cargo-ndk`.
- **Acceptance Criteria:**
  - `./gradlew --no-daemon testDebugUnitTest assembleDebug` succeeds.
  - FFI round-trip and golden-vector parity tests pass on JVM/emulator.

## Stage 3: Core Financial Functionality
- **Objective:** Deliver reliable, offline-first personal finance tracking and savings goals.
- **Scope:**
  - Onboarding wizard (name, currency, initial theme; resolving F-04 `"New Friend"` discrepancy) & local Profile.
  - Transactions: add, edit, delete, search, filter, full scrollable category picker (`UNIQUE(name)` seeding of 13 default categories), uncapped Room SQL totals (`>100` rows verified).
  - Savings Goals: CRUD, archive/restore via `archived_at`, animated `CircularProgress`, contribute & withdraw with notes, editable/deletable `goal_entry` ledger with non-negative invariant, completion re-evaluation on target edits.
  - Budgeting: category budgets CRUD and period math (pending Q5 owner confirmation).
- **Dependencies:** Stage 1, Stage 2.
- **Acceptance Criteria:**
  - All 11 financial invariants in `docs/ARCHITECTURE.md` pass DAO + use-case + UI tests.
  - Data survives process death and app restarts; duplicate taps/retries produce zero duplicate rows.

## Stage 4: Dashboard and Analytics
- **Objective:** Build the savings-first Home Dashboard and full-dataset Analytics screens.
- **Scope:**
  - Savings-first Dashboard (Lucy greeting/expression, total saved + active goals preview, spendable balance per Q4 model, recent activity, empty/loading/error states).
  - Analytics: savings rate, average daily spend (over actual period days, not hardcoded 30), category spending donut, 7-day / selectable period bars using local dates & complete Room SQL aggregates.
- **Dependencies:** Stage 3.
- **Acceptance Criteria:**
  - Dashboard and Analytics numbers match Room SQL queries on datasets exceeding 500 transactions.
  - All date boundaries verified across non-UTC timezones.

## Stage 5: Gamification
- **Objective:** Rebuild Lucy's RPG progression backed by an auditable, idempotent `reward_event` ledger.
- **Scope:**
  - Append-only `reward_event` ledger; derived XP, level, and coin balances (never conflated with real money).
  - Daily reward claim (single modal, atomic `@Transaction`, accurate preview, timezone-aware streak + weekly freeze, one-time milestone rewards).
  - Event-driven Achievement evaluator (all 31+ badges reachable, `night_owl` & `big_spender` fixed).
  - Level-up and achievement celebration queues.
- **Dependencies:** Stage 1, Stage 3, Stage 4.
- **Acceptance Criteria:**
  - Golden-vector parity proven between Rust and Kotlin.
  - Anti-farming caps, daily claim idempotency, and zero duplicate reward grants verified by tests.

## Stage 6: Visual Identity and Experience
- **Objective:** Preserve Lucy's playful personality with accessible, performant native Compose UI.
- **Scope:**
  - Data-driven `ThemeSpec` engine covering the curated working theme set (e.g., all 54 complete themes with full palettes & effect configs; zero inert themes).
  - Compose Canvas particle background effects and `LucyMascot` (15 expressions, theme hoodie outfits).
  - Functional motion/celebration/sound/haptics settings persisted in DataStore; strict `ANIMATOR_DURATION_SCALE` reduced-motion compliance.
- **Dependencies:** Stage 2, Stage 5.
- **Acceptance Criteria:**
  - Every selectable theme renders distinct verified tokens; Roborazzi screenshot tests pass across light/dark/themed and reduced-motion states.

## Stage 7: Advanced Functionality
- **Objective:** Implement confirmed optional/advanced features and complete local data portability.
- **Scope:**
  - Complete JSON export & untrusted-input-validated JSON import via Android SAF (including `goal_entry`, `reward_event`, categories, achievements, streaks).
  - WorkManager local notifications (daily streak reminder, goal deadline nudges) with `POST_NOTIFICATIONS` permission flow (API 33+).
  - Weekly challenges & Power-up shop (only implemented items shipped) and/or Recurring transactions & Debt tracking—**strictly gated on owner Q5/Stage 7 scope confirmation**.
- **Dependencies:** Stages 3–6 and owner decisions on `DECIDE` items.
- **Acceptance Criteria:**
  - Lossless export/import round-trip verified by tests.
  - No inert controls or unimplemented shop items exposed in UI.

## Stage 8: Cloud Functionality (Optional / Deferred)
- **Objective:** Optional multi-device sync, authentication, and encrypted backups—only after local-first app reaches full parity.
- **Scope:** Evaluate and design `SyncRepository`, server-side auth/RLS (`auth.uid()` enforcement fixing `AUD-03`), conflict resolution, tombstones, and encrypted backup security review.
- **Dependencies:** Stage 7 parity + explicit owner decision on Q1.
- **Acceptance Criteria:** Security and data-integrity design reviewed and approved before coding; offline local operations remain functional when disconnected.

## Stage 9: Hardening and Release (Implemented — Verification Postponed Until After Stage 10)
- **Objective:** Production readiness, security/integrity hardening, performance optimisation, and signed Android release automation.
- **Scope:**
  - Security & integrity hardening (`data_extraction_rules.xml`, `backup_rules.xml`, `network_security_config.xml`, scoped notification intents, PBKDF2/key zeroization, `firestore.rules` hardening, mutex-serialized auth & sync reconciliation, `BackupSerializer` bounds, `Dispatchers.Default` offload).
  - Performance optimisations (cached immutable Rust metadata, bounded home recent-transaction query, `.distinctUntilChanged()` flow deduplication, zero-allocation particle stepping).
  - Adaptive launcher & notification icons, hardened `proguard-rules.pro`, 3-ABI `app/build.gradle.kts` release/AAB/signing config, `scripts/build-rust-release.sh`, `.github/workflows/android-release.yml`, and `docs/RELEASE_PREPARATION.md`.
- **Dependencies:** Stages 0–8 complete; Stage 10 follows next.
- **Acceptance Criteria (Postponed Until After Stage 10):**
  - All parity checklist items verified; full Rust/Firestore/Android regression suite passes after Stage 10.
  - Signed release APK/AAB builds cleanly in CI and passes release verification matrix.

## Stage 10: Final UX Transformation, Personalisation and Feature Expansion (Implemented — Verification Next)
- **Objective:** Transform Lucy into a polished, personalisable native Android app with 200+ themes, 200+ badges, expanded Firebase Auth providers, server-authoritative entitlement, adaptive icons, and dynamic greetings while preserving `LucyMascot` for future selection.
- **Scope:**
  - Dedicated Theme Studio (`ThemesRoute` -> `ThemesScreen`) with `225` unique WCAG AA themes (`15` categories, Light/Dark, `14` Canvas `ThemeAnimationStyle` renderers, Search/Favorites/Recents/Unlocked filters, Live Animated Preview), plus simplified `SettingsScreen`, `HomeScreen` quick actions, and `TransactionsScreen` clear-filters recovery.
  - `241` deterministic achievements in `lucy-core/src/achieve.rs` across `10` categories + read-only Room aggregate queries (`v2` schema preserved).
  - Google (Credential Manager), Apple, Phone OTP, and Email/Password Firebase Auth + server-authoritative `EntitlementRepository` + `scripts/grant-owner-entitlement.mjs`.
  - Light/Dark/Material You monochrome adaptive app icons and `ON_RESUME` / system time-date-timezone greeting refresh.
- **Acceptance Criteria (Post-Stage 10 Verification):**
  - Run `build-rust.sh`, `verify-firestore-rules.py`, full `testDebugUnitTest`, `lintRelease`, signed `assembleRelease`/`bundleRelease`, and physical device QA.
