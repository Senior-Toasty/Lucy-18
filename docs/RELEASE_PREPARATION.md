# Lucy — Release Preparation, Hardening & Stage 10 Firebase Guide

**Project:** Lucy (`com.lucy.app`)  
**Target Platform:** Android (`minSdk 24`, `targetSdk 36`, `compileSdk 36`) + Rust `lucy-core` (UniFFI / JNA)  
**Status:** Stages 9 & 10 Implemented & Configured (Comprehensive testing, Rust native rebuild, and release APK/AAB compilation begin next)

---

## 1. Stage 9 Hardening Summary

### A. Security & Privacy Hardening
- **Data Extraction & Backup Exclusion (`AndroidManifest.xml`, `res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml`):**
  - Excludes `root`, `file`, `database` (Room DBs), and `sharedpref` (DataStore/Keystore prefs) from Android Auto Backup and device-to-device transfer across API 24–30 (`android:fullBackupContent`) and API 31+ (`android:dataExtractionRules`). User portability happens strictly via explicit encrypted cloud backups or user-initiated SAF JSON export.
- **Network Security (`AndroidManifest.xml`, `res/xml/network_security_config.xml`):**
  - Disables cleartext HTTP globally (`cleartextTrafficPermitted="false"`) and trusts system CA certificates only (`<certificates src="system" />`).
- **Notification Intent Scoping (`core/notifications/LucyNotificationHelper.kt`):**
  - Binds the notification tap `launchIntent` explicitly to `context.packageName` with `PendingIntent.FLAG_IMMUTABLE` and switches notification icons from placeholder system drawables to `R.drawable.ic_notification_lucy`.
- **Cloud Backup Cryptography (`data/cloud/BackupCryptoManager.kt`):**
  - Enforces strict PBKDF2-HMAC-SHA256 iteration bounds (`100_000..1_000_000`) during decryption, validates salt (`16` bytes), IV (`12` bytes), non-empty ciphertext, and 64-character SHA-256 hex digest, safely handles malformed Base64 in `verifyDeviceWrappedKeyMatches`, and zeroizes `plaintextBytes` and derived `keyBytes` arrays in `finally` blocks.
- **Firestore Security Rules (`/firestore.rules`):**
  - Enforces strict `request.auth != null && request.auth.uid == userId` isolation, bounds `kdfIterations <= 1_000_000` and `schemaVersion <= 100`, enforces `entityKey == entityType + ':' + entityId` on sync documents, and enforces singleton document IDs (`'1'`) for `profile` and `streak_state`.
- **Account Session & Restore State Isolation (`data/cloud/AuthRepository.kt`, `ui/cloud/CloudAccountViewModel.kt`):**
  - Serializes `signOut`, `cleanupAfterAccountDeletion`, and UID switch handling under `sessionMutex`, cancels pending WorkManager sync work (`syncScheduler.cancelAllSyncWork()`) on UID switch, and clears in-memory restore preview/passphrase state on account deletion.
- **Firebase Client Config (`/app/google-services.json`):**
  - Provisioned `/app/google-services.json` for `com.lucy.app` (Firebase project `lucy-4a8b8`, project number `105919247407`). Notice: `google-services.json` contains Android client identifiers (not admin/service-account secrets); CI optionally overrides it from `GOOGLE_SERVICES_JSON_BASE64`.

### B. Financial & Ledger Integrity Hardening
- **Restore & Remote Pull Consistency (`data/backup/BackupSerializer.kt`, `data/cloud/CloudSyncRepository.kt`):**
  - Aligned transaction description ceiling to `200` characters matching Rust `MAX_DESCRIPTION_LEN`.
  - Replaced unchecked XP/coin accumulation in `BackupSerializer` with `Math.addExact(...)` catching overflow.
  - Added strict IANA/`UTC`/`GMT` timezone validation, `#RRGGBB` hex color validation, icon length limits (`<= 32`), and milestone timestamp ordering (`firstReachedAtMs <= lastReachedAtMs`).
  - Serialized `seedMissingLocalOutboxInTx()`, `syncNow()`, and `resolveConflict()` under `syncMutex` in `CloudSyncRepository`, hardened `SyncCodec.decodePayload` error handling, enforced `entityKey` / payload ID agreement on remote sync pulls, blocked currency mutation on goals with active ledger entries, and enforced non-negative coin balance / reward-event bounds on remote pulls.
- **Dispatcher Offloading (`data/backup/BackupRepository.kt`, `data/cloud/CloudBackupRepository.kt`):**
  - Offloaded JSON serialization/validation and PBKDF2/AES-GCM cryptographic work onto `Dispatchers.Default`.

### C. Performance & Memory Optimisation
- **Rust Metadata Caching (`core/rust/LucyCoreClient.kt`):**
  - `@Volatile` caching of immutable Rust outputs (`coreVersion`, `supportedCurrencies`, `allAchievements`, `goalMilestoneThresholds`) on first `AppResult.Success`.
- **Bounded Home Queries & Flow Deduplication (`data/local/Daos.kt`, `TransactionRepository.kt`, `MainViewModel.kt`, `AnalyticsViewModel.kt`, `GoalsViewModel.kt`, `TransactionsViewModel.kt`):**
  - Added `TransactionDao.observeRecent(limit)` and `observeTransactionCount()` so `MainViewModel` no longer observes the entire unbounded transaction table for the 3-item recent preview while keeping Room `version = 2` unchanged (`MIGRATION_1_2` intact).
  - Applied `.distinctUntilChanged()` on upstream Room/DataStore reactive flows to suppress redundant UI state recomputations.
- **Zero-Allocation Particle Loop (`ui/components/ThemeBackground.kt`):**
  - Added `ParticleEngine.stepInto(...)` using preallocated primitive `FloatArray` buffers and a reused `Path` (`rewind()`) inside `Canvas` while keeping `ParticleEngine.step(...)` API-compatible.

### D. Android Compatibility & Branding Assets
- Replaced placeholder launcher/notification icons with multi-mode adaptive & vector launcher assets supporting Light (`drawable/ic_launcher_background.xml`), Dark (`drawable-night/ic_launcher_background.xml`, `values-night/colors.xml`), and Material You `<monochrome>` (`drawable/ic_launcher_monochrome.xml`, `mipmap-anydpi-v33/ic_launcher{,_round}.xml`), plus API 24–32 `mipmap-anydpi-v{24,26}` and `ic_notification_lucy.xml`.
- Preserved `LucyMascot.kt` untouched pending post-Stage 10 replacement mascot selection.

### E. Stage 10 Expanded Auth & Server-Authoritative Entitlement
- **Providers (`FirebaseGateways.kt`, `AuthCredentialHelper.kt`, `AuthRepository.kt`):** Google Sign-In (AndroidX Credential Manager + `R.string.default_web_client_id`), Apple Sign-In (`OAuthProvider`), Phone OTP, Email/Password, linking/unlinking, and multi-provider re-authentication account deletion.
- **Full Unlock Entitlement (`EntitlementRepository.kt`, `/firestore.rules`, `scripts/grant-owner-entitlement.mjs`):** Zero hardcoded owner emails or client-side bypasses. Grants `FULL_UNLOCK` only when Firebase Auth custom claims (`fullUnlock == true`) or read-only Firestore `/users/{uid}/entitlement/status` (`allow read: if isOwner(userId); allow write: if false;`) confirms entitlement, with UID-bound DataStore offline cache.

---

## 2. Release Build, ProGuard/R8 & Signing Configuration

- **ProGuard / R8 (`app/build.gradle.kts`, `app/proguard-rules.pro`):**
  - `release` enables `isMinifyEnabled = true`, `isShrinkResources = true`, and `ndk { debugSymbolLevel = "SYMBOL_TABLE" }`.
  - Preserves JNA (`Structure`, `Callback`, `Native`), UniFFI bindings (`uniffi.lucy_core.**`), `kotlinx.serialization` serializers, Room entities/DAOs, WorkManager `ListenableWorker` constructors, and Hilt components.
  - Strips `android.util.Log.v/d/i` calls in release builds via `-assumenosideeffects` and sanitizes source attributes (`-renamesourcefileattribute Lucy`).
- **ABI & App Bundle Splits (`app/build.gradle.kts`):**
  - Filters native libraries to `arm64-v8a`, `armeabi-v7a`, and `x86_64`.
  - Configures AAB splits: `abi.enableSplit = true`, `density.enableSplit = true`, `language.enableSplit = false`.
- **Versioning & Release Signing (`app/build.gradle.kts`):**
  - `versionCode` defaults to `1` (overridable via `LUCY_VERSION_CODE` Gradle property or env var).
  - `versionName` defaults to `"1.0.0"` (overridable via `LUCY_VERSION_NAME` Gradle property or env var).
  - Signing config `"release"` is activated only when all four inputs exist without storing secrets in the repo:
    - `LUCY_KEYSTORE_PATH`
    - `LUCY_KEYSTORE_PASSWORD`
    - `LUCY_KEY_ALIAS`
    - `LUCY_KEY_PASSWORD`

---

## 3. Required GitHub Repository Secrets & Firebase Deployment

Before running a signed Play Store release build via `.github/workflows/android-release.yml`, configure the following repository secrets in GitHub Settings -> Secrets and variables -> Actions:

| Secret Name | Purpose |
|---|---|
| `LUCY_KEYSTORE_BASE64` | Base64-encoded release `.jks` / `.keystore` upload key file |
| `LUCY_KEYSTORE_PASSWORD` | Keystore password |
| `LUCY_KEY_ALIAS` | Signing key alias |
| `LUCY_KEY_PASSWORD` | Signing key password |
| `GOOGLE_SERVICES_JSON_BASE64` | Optional Base64 override for `app/google-services.json` |

### Keystore Generation & Secret Encoding (Owner Workstation)
```bash
keytool -genkeypair -v \
  -keystore lucy-release.jks \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -alias lucy-release

base64 -w 0 lucy-release.jks > lucy-release.jks.b64
```
Never commit `.jks`, `.keystore`, `.b64`, or private key files to Git.

### Firebase Console, Rules & Owner Entitlement Setup (Owner Environment)
1. **Enable Auth Providers in Firebase Console (`lucy-4a8b8` -> Authentication -> Sign-in method):**
   - Enable **Google**, **Apple**, **Phone**, and **Email/Password**.
   - Register debug and release **SHA-1 / SHA-256** fingerprints for Android package `com.lucy.app`, verify `default_web_client_id` in `app/google-services.json`, and configure Apple Service ID + OAuth redirect URI.
2. **Deploy Hardened Firestore Security Rules:**
   ```bash
   firebase deploy --only firestore:rules
   ```
3. **Grant Owner Full Unlock Entitlement (Server-Authoritative):**
   - **Recommended (No Google Cloud Console / WIF / JSON keys / Blaze):**
     After deploying `firestore.rules` and signing in once inside Lucy, copy your `UID` from Firebase Console -> Authentication -> Users, then in **Firebase Console -> Firestore Database -> Data** create document `/users/<FIREBASE_UID>/entitlement/status` with `active` (`boolean`: `true`) and `tier` (`string`: `"full_unlock"`). Tap **Verify Account Entitlement** in **Cloud & Sync**.
   - **Optional Admin SDK CLI (requires `GOOGLE_APPLICATION_CREDENTIALS`):**
     ```bash
     export GOOGLE_APPLICATION_CREDENTIALS=/path/to/service-account.json
     node scripts/grant-owner-entitlement.mjs --uid <FIREBASE_UID>
     ```

---

## 4. GitHub Actions Release Workflow & Rust Release Script

- **Script (`/scripts/build-rust-release.sh`):** Runs `cargo fmt --check`, `cargo clippy --all-targets -- -D warnings`, regenerates UniFFI Kotlin bindings, and builds release `liblucy_core.so` for `arm64-v8a`, `armeabi-v7a`, and `x86_64` via `cargo-ndk` (does not execute `cargo test`, which runs in the post-Stage 10 verification pass).
- **Workflow (`/.github/workflows/android-release.yml`):**
  - Triggers on `v*` tag pushes or `workflow_dispatch` (`version_name`, `version_code`, and `run_tests` defaulting to `false`).
  - Builds 3-ABI Rust release `.so` artifacts, decodes temporary keystore into `$RUNNER_TEMP` (cleaned up with `if: always()`), runs `./gradlew assembleRelease` and `./gradlew bundleRelease` sequentially, checks ZIP integrity and 3-ABI packaging across APK & AAB, inspects `aapt2 dump badging`, verifies signature via `apksigner verify` when signed, writes `SHA256SUMS.txt`, and uploads `Lucy-release-apk`, `Lucy-release-aab`, and `Lucy-proguard-mapping`.

---

## 5. Post-Stage 10 Verification Status (Container vs. Owner/CI Environment)

### Executed & Passed in Container
1. **Firestore Emulator Security Rules Verification:** `python3 scripts/verify-firestore-rules.py` — **Passed (`16/16` assertions)** against Cloud Firestore Emulator v1.22.0.
2. **Non-JNA Android Unit & Compose UI Tests:** `gradle --no-daemon --max-workers=2 --no-parallel testDebugUnitTest ...` (`22` non-JNA suites) — **Passed (`66/66` tests, `0` failed, `0` skipped)**.
3. **Release Lint & Unsigned APK/AAB Compilation:**
   - `gradle --no-daemon --max-workers=2 --no-parallel lintRelease --console=plain` — **Passed (`0` Fatal, `0` Errors, `73` Warnings, `5` Information)**.
   - `gradle --no-daemon --max-workers=2 --no-parallel assembleRelease bundleRelease --console=plain` — **Passed** (generated `app-release-unsigned.apk` and `app-release.aab` + R8 `mapping.txt`; note these container outputs are **unsigned** and lack `liblucy_core.so` due to missing `cargo`/NDK).

### Required in Owner / GitHub Actions Environment Before Store Release
1. **Rust Core Tests, Clippy & 3-ABI `.so` Rebuild (`lucy-core/src/achieve.rs` updated):** `bash ./scripts/build-rust.sh` (or run `android-release.yml` with `run_tests=true`).
2. **Full Android Test Suite (Including 11 JNA Tests):** `./gradlew --no-daemon --max-workers=2 --no-parallel testDebugUnitTest --console=plain` (after `build-rust.sh`).
3. **Firebase Console SHA & Provider Setup (`lucy-4a8b8` / `com.lucy.app`):**
   - Enable Email/Password, Google, Apple (Service ID + `https://lucy-4a8b8.firebaseapp.com/__/auth/handler`), and Phone OTP.
   - Register debug SHA-1/SHA-256 (`A4:A0:F2:CC:4C:63:C2:72:3A:AC:8B:66:07:19:F6:23:80:31:6C:F7` / `51:62:24:38:D1:C9:27:A1:5F:1A:55:29:C5:F3:60:E8:A5:43:B3:3F:4A:00:01:1C:46:19:A4:80:EF:06:9F:4D`) and release keystore SHA-1/SHA-256 so `app/google-services.json` includes Android `client_type: 1` OAuth client(s), then update `GOOGLE_SERVICES_JSON_BASE64` secret.
4. **Deploy Rules & Grant Owner Entitlement:**
   - Publish `/firestore.rules` in Firebase Console (Firestore Database -> Rules) or run `firebase deploy --only firestore:rules --project lucy-4a8b8`.
   - Create `/users/<FIREBASE_UID>/entitlement/status` (`active: true`, `tier: "full_unlock"`) in Firebase Console -> Firestore Database -> Data (or optionally run `node scripts/grant-owner-entitlement.mjs --uid <FIREBASE_UID>` with `GOOGLE_APPLICATION_CREDENTIALS`).
5. **Play Console Metadata & Device QA:**
   - Complete Data Safety form, Privacy Policy URL, store listing copy/screenshots, and target API 36 / Play App Signing enrollment.
   - Smoke-test the signed, 3-ABI CI release APK/AAB on physical Android devices (API 24+, API 33+ `POST_NOTIFICATIONS` and `<monochrome>` themed icon, light/dark modes, reduced motion, TalkBack, multi-provider Auth & entitlement refresh, offline-to-online sync, backup export/restore).
