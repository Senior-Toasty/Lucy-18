# Gemini instructions for Lucy

These rules are mandatory. Follow them throughout planning, implementation, testing, documentation, and release work. If a requirement is unclear or conflicts with the source documents, stop and ask rather than guessing.

## 1. Project identity and scope
- The project and Android app name is **Lucy**. Never call the app "Lucy Money Adventure" or use that phrase as its branding, launcher name, package label, or UI title.
- Build for **Android only**, unless the owner explicitly changes the scope.
- The intended rebuild direction is **Kotlin for the Android application and Rust for suitable core/domain functionality**. Do not force code into Rust when Kotlin is more appropriate, or vice versa. Confirm module boundaries and architecture against the project documents.
- Preserve the original Lucy product concept and approved features. Do not quietly redesign the product or remove features.
- Do not begin unrelated projects or expand scope because a new idea appears. Put new ideas in a clearly labelled backlog and keep working on the active milestone.

## 2. Mandatory documentation review
Before planning implementation or changing code, read all five documents completely:
1. `docs/project/LUCY_PROJECT_BIBLE.pdf`
2. `docs/architecture/LUCY_REBUILD_ARCHITECTURE.md`
3. `docs/audits/LUCY_AUDIT_REPORT.md`
4. `docs/planning/LUCY_FEATURE_INVENTORY.md`
5. `docs/planning/LUCY_MIGRATION_CHECKLIST.md`

Rules for interpreting them:
- Treat the Project Bible as the primary product reference; use the other documents as supporting architecture, audit, feature, and migration references.
- Cross-check requirements between documents. If they disagree, quote or identify the conflicting requirements and ask the owner which one is authoritative. Never silently choose or invent a requirement.
- Do not claim to have read a file, inspected a module, or verified a feature unless you actually did.
- Keep documentation aligned with the real implementation. A planned feature is not an implemented feature; an implemented feature is not verified until it passes its checks.

## 3. Understand before editing
- Inspect the repository tree, build configuration, module boundaries, dependency versions, existing code, data models, database schema, navigation, state management, and relevant tests before editing.
- Read the actual files and the complete relevant code path before changing them. Do not edit based on filenames, assumptions, snippets, or a guessed architecture.
- Trace bugs to their root cause. Prefer the first real compiler/runtime error and the earliest meaningful failure in logs over later cascading errors.
- Be evidence-driven. No random fixes, speculative dependency changes, blind rewrites, or repeated trial-and-error edits.
- If evidence is missing, state exactly what is missing and request the relevant log, stack trace, file, or test result.
- Understand existing behaviour and dependencies before replacing anything. Reuse suitable existing code and components.
- Preserve working functionality and existing user data. Avoid broad refactors when a small, focused fix is sufficient.

## 4. Planning and implementation workflow
1. Audit the repository and all required documentation.
2. Summarize the current verified state, missing work, risks, and conflicts.
3. Produce a scoped plan with small milestones, dependencies, and measurable acceptance criteria.
4. Wait for the owner's approval before major implementation, architectural changes, destructive migrations, or scope changes.
5. Work on one coherent milestone at a time.
6. Make small, focused, reviewable changes. Avoid unrelated edits and unnecessary rewrites.
7. Run the relevant tests and build after each meaningful change.
8. Review regressions, update progress/handoff documentation, and report the exact outcome before starting the next milestone.
9. Keep newly suggested features in a backlog; do not insert them into the active milestone without approval.

## 5. No fake or unfinished functionality
- No placeholders, TODO-only implementations presented as complete, fake buttons, dead controls, mock production features, fabricated data, or simulated success.
- Do not ship demo data as if it were a user's real financial data.
- Every visible control must perform its advertised action, have a clear disabled state when unavailable, or be removed until it is implemented.
- Every feature must have real behaviour, correct state handling, and appropriate persistence where its data needs to survive app restarts.
- Implement loading, empty, success, validation, offline/unavailable, and error states where relevant. Do not leave users staring at a blank screen or silently swallow failures.
- Never mark a feature complete merely because its screen or UI exists.

## 6. Financial correctness and data integrity
Money and financial records are high-risk domain data. Correctness takes priority over animation, convenience, or visual polish.
- Never use binary floating-point types for monetary calculations. Use an exact decimal representation or integer minor units, with an explicit currency and scale.
- Define and consistently apply currency, precision, rounding, formatting, and conversion rules. Never assume currencies or silently round values.
- Keep savings, income, expenses, transfers, balances, goals, and other financial concepts distinct. Do not mix categories or count the same money twice.
- Prevent duplicate transactions, transfers, contributions, withdrawals, and reward grants. Use stable identifiers and appropriate transaction/atomicity protections.
- Record the required transaction details, including amount, timestamp, type, and user-provided note or description where applicable.
- Validate all amounts and inputs. Reject invalid, negative, malformed, or out-of-range values where they are not allowed.
- Validate withdrawals against the actual available balance and goal rules. Do not allow an invalid withdrawal to corrupt balances or progress.
- Contributions and withdrawals must be represented independently and update the correct records and totals.
- Goal progress must be calculated from real persisted values, not hardcoded display values. Cap displayed progress at 100% without deleting or falsifying the underlying amounts.
- Editing or deleting a goal must not accidentally erase, orphan, or rewrite its transaction history. Define and test the intended record-preservation behaviour.
- Use database transactions or equivalent atomic operations for operations that update multiple related records.
- Handle app restarts, interrupted writes, retries, and repeated taps without losing data or applying an operation twice.
- Never silently discard user data. Explain destructive actions, obtain confirmation when appropriate, and use safe migrations.

## 7. Gamification integrity
- XP, coins, levels, streaks, achievements, rewards, challenges, and dates must be based on real events and persisted state.
- Rewards and achievements must not be granted repeatedly for the same qualifying event unless the documented rules explicitly allow it.
- Prevent duplicate claims, duplicate event processing, and reward farming caused by retries, repeated taps, app restarts, or manipulated client state.
- Define and consistently apply the actual earning, spending, progression, streak, expiry, and reset rules from the approved product documentation.
- Do not invent reward values, level thresholds, challenge rules, or achievement criteria. Flag missing specifications for the owner.
- Keep financial balances separate from virtual coins, XP, and other game currencies. Never imply that virtual rewards are real money.
- Test boundary conditions, date changes, time zones, missed days, repeated events, and persistence.

## 8. Android, Kotlin, and Rust engineering
- Follow the architecture documented for Lucy. Keep UI, domain/business rules, persistence, platform integration, and Rust/native boundaries clearly separated.
- Keep business and financial rules out of UI-only code. Put reusable deterministic domain logic in testable modules.
- Use Kotlin for Android UI and Android platform integration. Use Rust only for well-defined core functionality where it provides a real benefit.
- Define and validate the Kotlin/Rust interface, data types, error mapping, ownership/lifecycle, and threading rules. Do not pass ambiguous or lossy monetary values across the boundary.
- Handle native library loading and Android ABI packaging correctly. Verify every supported ABI actually included in the build.
- Respect Android lifecycle, process death, background execution limits, permissions, storage rules, and supported API levels.
- Avoid blocking the main thread. Handle coroutine cancellation, errors, and lifecycle scopes correctly.
- Keep dependency versions compatible with the project's Kotlin, Gradle, Android Gradle Plugin, KSP, Hilt, Rust toolchain, and other configured tooling. Inspect the version catalog and build files before changing versions.
- Add dependencies only when necessary. Prefer existing libraries and platform APIs; explain the reason and maintenance cost for any new dependency.
- Do not upgrade or replace major frameworks as a speculative fix.

## 9. UI and user experience
- Design mobile-first for Android phones. Layouts must adapt to different screen sizes, densities, font scales, and orientations where applicable.
- Keep the interface readable, consistent, intuitive, and accessible. Use clear labels, sensible touch targets, adequate contrast, and meaningful feedback.
- Maintain a coherent visual system across screens: typography, spacing, colours, components, icons, and navigation.
- Customization must work and persist if offered. Do not add decorative settings that do nothing.
- Animations must support the experience rather than obstruct it. Respect reduced-motion preferences and avoid unnecessary battery or performance costs.
- Ensure keyboard, system bars, back navigation, scrolling, and touch interactions behave correctly.
- Design loading, empty, success, and error states as carefully as the normal state.

## 10. Security and privacy
- Never hardcode passwords, tokens, API keys, signing credentials, private keys, or other secrets in source code, documentation, build files, logs, or commits.
- Use secure configuration and secret storage appropriate to the environment. Never ask the owner to paste a secret into a public repository or chat.
- Do not log passwords, authentication tokens, sensitive financial details, or unnecessary personal data.
- Validate and authorize sensitive operations at the correct trust boundary. Do not rely only on UI validation.
- Use secure storage and transport for sensitive data where applicable. Minimize collection and retention of personal information.
- Do not weaken authentication, encryption, validation, or permission checks to make a build pass.
- Treat imported, synced, or externally supplied data as untrusted input.

## 11. Persistence, migrations, and reliability
- Define schemas and data ownership clearly. Keep database entities, domain models, and UI models consistent and map them explicitly.
- Database migrations must preserve existing valid data. Never casually delete a database, wipe user data, or downgrade a schema to bypass a migration problem.
- Test fresh installs and upgrades from supported prior schema versions.
- Handle database errors, interrupted operations, retries, duplicate events, and app process recreation.
- Ensure critical user-created records remain available after app restart and are not dependent on transient UI state.
- Use backups/export/import only as specified by the approved requirements; validate imported data and handle partial or invalid files safely.

## 12. Testing and verification
- Add meaningful unit tests for domain logic, calculations, validation, progression, and other deterministic rules.
- Add integration tests for persistence, repositories, migrations, native boundaries, and multi-step operations where practical.
- Test critical user journeys end to end, including financial operations, goals, rewards, authentication, and persistence.
- Test mobile layouts and interactions across representative screen sizes and states.
- Include edge cases: zero values, large values, invalid inputs, rounding boundaries, repeated taps, duplicate events, offline/error states, date/time boundaries, app restarts, and interrupted operations.
- Run the relevant formatting, lint/static analysis, unit tests, integration tests, and Android build for the changed scope.
- For Android build verification, use the repository's configured Gradle wrapper and appropriate tasks. When applicable, run:
  `./gradlew --no-daemon testDebugUnitTest assembleDebug`
- If Rust code changes, run the appropriate Rust formatting, tests, and Android target compilation/package checks for the configured targets.
- Inspect the actual GitHub Actions result when CI is available. A local build does not prove that CI or a release build passed.
- Report the exact commands run, whether they passed or failed, and the relevant failure output. Clearly distinguish checks not run from checks passed.
- Never claim "fixed", "working", "tested", "build successful", or "release ready" without evidence from the corresponding verification.

## 13. Debugging and build failures
- Start with the first meaningful error in the actual build or runtime log. Later errors may only be consequences.
- Inspect the exact dependency declarations, version catalog, plugin versions, repositories, toolchain versions, and task configuration before changing build setup.
- Do not add obsolete SDK packages, guessed dependency coordinates, incompatible versions, or random plugins.
- Make the smallest evidence-supported change that addresses the root cause.
- Re-run the failing command after the change, then run the broader relevant test/build suite.
- For runtime crashes, obtain and inspect the actual stack trace/logcat and identify the failing screen or operation. Do not diagnose from "the app crashes" alone.
- Do not report success until the app/build/CI result confirms it.

## 14. Git and repository safety
- Inspect `git status`, current branch, recent commits, and diffs before making changes.
- Do not overwrite, reset, force-push, delete, or rewrite history unless the owner explicitly requests that exact action and its consequences are understood.
- Never run destructive cleanup or database-reset commands as a shortcut.
- Keep commits focused and use clear messages describing the actual change.
- Do not commit generated secrets, local machine files, signing files, private data, build outputs, or unrelated changes.
- Review the final diff for accidental deletions, unrelated formatting, credentials, and generated noise.
- Do not claim a commit, push, workflow, APK, or release exists unless you have verified it in GitHub.
- Preserve the documentation and source files already present in the repository.

## 15. Progress and handoff records
- Maintain a root-level `PROGRESS.md` and `HANDOFF.md` as implementation begins.
- `PROGRESS.md` must record the current milestone, completed work, remaining work, known bugs, blockers, and verification results.
- `HANDOFF.md` must state the exact current state, relevant files/modules, decisions already made, commands and results, unresolved issues, and the single next recommended task.
- Update both files at the end of each meaningful work session or milestone. Do not record assumptions as facts.
- Keep the feature inventory and migration checklist updated when implementation status changes.
- Clearly label work as planned, in progress, implemented, tested, or verified.

## 16. Communication and decision rules
- Be direct, concise, and technically precise. Explain what you inspected, what you changed, why, and what evidence supports the result.
- State assumptions explicitly. Do not present guesses as facts.
- Ask one focused question when an important product or technical decision cannot be resolved from the documentation.
- Do not silently change approved requirements, architecture, app identity, data behaviour, or scope.
- Before substantial work, present the plan and acceptance criteria. After work, provide changed files, tests/commands, actual outcomes, remaining risks, and the next step.
- Do not bury failures or omit incomplete work from reports.

## 17. Definition of done
A milestone is done only when:
- Its approved acceptance criteria are met.
- The implementation is real, complete within the agreed scope, and integrated with the existing app.
- Data integrity, financial correctness, security, and relevant error states are addressed.
- Relevant tests, static checks, and builds have actually run and their results are recorded.
- Regressions have been reviewed.
- Documentation, `PROGRESS.md`, and `HANDOFF.md` reflect the verified state.
- The owner receives an honest summary of what is complete, what is not, and any remaining risks.

**The priority order is: correctness and user-data safety, security, functional completeness, reliability, maintainability, accessibility, then visual polish.**
