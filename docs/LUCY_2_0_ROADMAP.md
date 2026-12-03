# LUCY 2.0 — Development Roadmap

**Status:** Proposed roadmap  
**Project:** Existing Lucy Android application  
**Platform:** Native Android using Kotlin, Jetpack Compose and Rust  
**Repository:** https://github.com/Senior-Toasty/Lucy-5  
**World presentation:** 2.5D (see Phase 11.6)  
**Primary objective:** Turn Lucy into a polished, intelligent, customizable finance companion with a genuinely engaging game experience, useful financial tools and a much clearer first-time experience.

> **Development principle:** Build on the existing Lucy project. Do not restart it. Preserve working functionality unless a change is deliberate, documented and tested.

---

## 1. Development approach

The phases below are ordered from **easiest to hardest**, based on expected implementation complexity and dependencies. Repository inspection may change the order where the existing architecture requires it.

Each phase must be integrated with the systems it depends on. Do not build isolated screens or disconnected features.

### Required engineering rules

1. Inspect the existing implementation before changing anything.
2. Read only the documentation and source files relevant to the task.
3. Preserve existing functionality unless it is deliberately improved.
4. Do not use placeholders, fake data or pretend functionality.
5. Implement real functionality and test it.
6. Keep Lucy native Android: Kotlin, Jetpack Compose and Rust.
7. Keep business rules in one authoritative place. Do not duplicate calculations across Kotlin and Rust.
8. Update `PROGRESS.md` and `HANDOFF.md` after every completed phase.
9. Test continuously, not only at the end.
10. Never modify `LucyMascot.kt` unless the existing restriction is explicitly reviewed and the user authorizes the change.
11. Review database migrations and backward compatibility before changing persisted data.
12. Do not claim a phase or CI run is complete until the relevant checks actually pass.
13. Every feature must connect to the wider Lucy experience where relevant.
14. Keep financial information private and secure. Any consequential action must be clear to the user and require confirmation where appropriate.
15. Make onboarding skippable where appropriate, and allow users to revisit guidance later.

---

# 2. Phases — easiest to hardest

## Phase 1: First-launch onboarding and personalization

**Goal:** Make Lucy understandable and personal from the very first screen.

### 1.1 Welcome and introduction
- Create a polished first-launch welcome screen.
- Briefly explain what Lucy does.
- Explain that Lucy combines personal finance tools with a game-like experience.
- Give users a clear way to continue or skip optional setup steps.

### 1.2 First-ever theme selection
This happens during the initial startup flow, before the user reaches the main dashboard.

- Let users search for a colour by name.
- Support descriptive colour names such as:
  - Soft pink
  - Baby pink
  - Blush pink
  - Dusty rose
  - Cherry red
  - Baby blue
  - Powder blue
  - Navy blue
  - Lavender
  - Lilac
  - Sage green
  - Mint green
  - Emerald
  - Cream
  - Ivory
  - Beige
  - Champagne
  - Charcoal
  - Graphite
- Search must understand related shades and synonyms, not only exact theme names.
- Show matching colour swatches and theme previews.
- Allow users to preview a theme before applying it.
- Include a custom colour option where technically practical.
- Let users change their selection later in Settings.
- Save the selected preference so it persists after restarting the app.

### 1.3 Appearance preferences
- Offer Light mode, Dark mode and Follow system.
- Ensure the chosen colour works with the selected appearance mode.
- Preview the interface before confirming.
- Make it possible to skip and use a sensible default.

### 1.4 Interactive beginner tutorial
- Add a first-time guided tutorial after the initial setup.
- Explain the dashboard, navigation, transactions, currencies, goals, themes, mascot and game features.
- Use short, contextual explanations rather than a wall of instructions.
- Let users skip, pause, replay or revisit the tutorial.
- Use real screens and real functionality in the tutorial. Do not use fake demonstration data as if it were the user's information.
- Introduce features progressively so a first-time user is not overwhelmed.

### Completion criteria
- A first-time user can choose a colour, understand the basic interface and reach the dashboard.
- Skipping optional steps works.
- Preferences persist.
- The tutorial can be replayed.
- Existing users are not forced through first-launch onboarding again.

---

## Phase 2: Account system and authentication

**Goal:** Make account setup reliable without forcing users to create an account.

- Fix Google sign-in and account creation.
- Move optional account setup into first launch.
- Add a clear Skip button.
- Allow guest use without an account.
- Show the signed-in email address.
- Validate email format and explain errors clearly.
- Explain when an account already exists without exposing another user's private information.
- Improve authentication error messages.
- Preserve user data when a guest later creates or signs into an account, where supported and safe.
- Handle sign-out, account switching and failed authentication reliably.
- Keep entitlement and Owner status completely hidden from normal users.
- Never weaken server-side entitlement security to simplify onboarding.

### Completion criteria
- Google sign-in and account creation work.
- Guest use works.
- Account switching does not leak or mix user data.
- Authentication errors are understandable.
- Entitlement and Owner status are not exposed in ordinary user-facing screens.

---

## Phase 3: Navigation customization

**Goal:** Let users organize Lucy around the features they actually use.

- Allow users to hide unused navigation tabs.
- Allow users to reorder tabs.
- Keep essential destinations accessible.
- Add a clear navigation management section in Settings.
- Provide a sensible default layout and a reset option.
- Ensure navigation customization works across supported screen sizes.
- Ensure tutorial guidance and deep links still work when tabs are reordered or hidden.

### Completion criteria
- Navigation changes persist.
- Users cannot accidentally hide themselves from essential settings or recovery routes.
- Every destination remains reachable.

---

## Phase 4: Currency expansion and exchange-rate viewer

**Goal:** Make Lucy's currency tools genuinely useful.

### 4.1 Currency support
- Add more world currencies.
- Improve currency selection and search.
- Use correct currency symbols, codes, decimal precision and locale-aware formatting.
- Allow users to choose a preferred display currency.
- Keep stored financial values and conversions precise.

### 4.2 Currency conversion
- Use reliable exchange-rate data from a suitable provider.
- Display the rate source and the time it was last updated.
- Handle unavailable providers and network errors.
- Cache the latest valid rates for offline use.
- Clearly identify stale or unavailable rates.
- Do not silently present old rates as live rates.

### 4.3 Exchange-rate viewer
Add a dedicated exchange-rate screen or panel where users can:
- Choose a base currency.
- Choose one or more currencies to compare.
- Search currencies by name or code.
- View the current available exchange rate.
- Convert an entered amount.
- See when the rate was last updated.
- View historical exchange-rate movement when the selected provider supplies reliable historical data.
- View a simple historical chart with selectable time ranges where supported.
- Understand that displayed exchange rates may differ from the final rate charged by a bank or payment provider.

### Completion criteria
- Currency formatting is correct.
- Conversion calculations are accurate and tested.
- Rate timestamps and stale-data warnings are visible.
- Offline behaviour is clear.
- Historical charts only appear when backed by real historical data.

---

## Phase 5: Google Stitch UI redesign

**Goal:** Give Lucy a cleaner, more coherent visual identity.

- Use the user's Google Stitch designs as the visual reference.
- Translate the designs into native Jetpack Compose.
- Do not turn Lucy into a website or embed a web app as a substitute for native screens.
- Remove unnecessary clutter.
- Improve navigation and visual hierarchy.
- Improve spacing, typography, component consistency and readability.
- Make layouts responsive across supported phone sizes.
- Preserve existing functionality.
- Include appropriate loading, empty, error and offline states.
- Apply the new design system consistently across the application.

### Completion criteria
- Redesigned screens use real application data and actions.
- Existing features remain available.
- Layouts work across supported screen sizes.
- No screen is merely a static mock-up.

---

## Phase 6: Theme system 2.0

**Goal:** Build a searchable, extensive theme system rather than limiting users to a few basic colour categories.

### 6.1 Search and colour discovery
- Search themes by colour name, shade, family and synonym.
- Include many colour families and variations, not just black, white, blue, purple and green.
- Include descriptive shades such as:
  - Pink: soft pink, baby pink, blush, dusty rose, pastel pink, hot pink, rose and cherry pink.
  - Red: cherry red, crimson, burgundy, wine and coral red.
  - Blue: baby blue, powder blue, sky blue, ice blue, royal blue, navy and midnight blue.
  - Purple: lavender, lilac, mauve, violet, plum and deep purple.
  - Green: sage, mint, seafoam, olive, forest green and emerald.
  - Yellow and orange: butter yellow, pastel yellow, lemon, peach, apricot, amber and burnt orange.
  - Neutrals: cream, ivory, beige, sand, taupe, stone, charcoal, graphite, silver and warm grey.
  - Metallic-inspired palettes: champagne, gold, rose gold and bronze.
- Support synonyms and related terms so a search such as `baby pink` can also return closely related shades.
- Provide category browsing as well as search.
- Include pastel, muted, vibrant, neutral, dark, monochrome, gradient, nature-inspired and other useful collections.

### 6.2 Theme previews and application
- Show clear previews before applying a theme.
- Preview important screens and components, not only a single colour swatch.
- Support light, dark and system appearance modes.
- Add smooth theme transitions.
- Add theme-specific transitions where practical and accessible.
- Keep text contrast and accessibility readable.
- Allow users to favourite themes and return to recently used themes, if supported by the design.

### 6.3 Integration
- Connect themes to the mascot and its accessories.
- Allow compatible mascot glasses or items to influence the theme where that feature is equipped and enabled.
- Connect theme effects to the game world and customization system.
- Avoid creating a second, competing theme engine.

### Completion criteria
- Search returns relevant shades and synonyms.
- Theme previews accurately represent the applied theme.
- Themes work in light, dark and system modes.
- Theme changes do not break screen readability or navigation.

---

## Phase 7: Lucy mascot customization

**Goal:** Make the mascot a meaningful, expressive part of the experience.

- Add more outfits and clothing styles.
- Add different shirts, hoodies and other clothing.
- Add hairstyles.
- Add glasses and accessories.
- Add Lucy-themed glasses that can influence the app's theme when equipped.
- Add more expressions and poses.
- Add reactions to meaningful user activities.
- Add dancing and other animations.
- Support outfit customization through the shop and unlock system.
- Ensure equipped items appear consistently across the app and game world.
- Define item compatibility, ownership and unlock requirements centrally.

### Completion criteria
- Inventory, equipped items and mascot rendering stay synchronized.
- Items cannot be equipped unless owned and compatible.
- Theme-linked accessories work correctly.
- Existing mascot functionality is preserved.

---

## Phase 8: Animations and sound

**Goal:** Make Lucy feel responsive, lively and polished.

- Add consistent animations throughout the app.
- Add animated interactions and transitions.
- Add achievement celebration animations.
- Add small achievement sound effects.
- Add theme-specific animations where appropriate.
- Add mascot reactions to user activities.
- Add idle, thinking, waving, dancing, sleeping and celebration states where supported by the mascot design.
- Add sound controls.
- Add animation accessibility settings, including reduced motion.
- Respect Android system animation and accessibility preferences.
- Avoid animations that delay important actions or make the app harder to use.
- Apply reduced-motion settings to the 2.5D world: camera movement, character walking, ambient animation and transitions between locations must have calmer alternatives.

### Completion criteria
- Animations remain smooth on supported devices.
- Sound can be disabled.
- Reduced-motion settings are respected.
- Animations do not interfere with navigation or financial tasks.

---

## Phase 9: Coin economy and shop

**Goal:** Give coins a useful, understandable purpose in Lucy's game experience.

- Define how coins are earned.
- Introduce a proper coin shop.
- Add coin-exclusive outfits.
- Add hairstyles, glasses and accessories.
- Add unlockable animations and other cosmetics.
- Make coins useful beyond simply accumulating them.
- Show clear item prices and purchase confirmations.
- Prevent duplicate purchases and accidental spending.
- Keep purchase and inventory state persistent.
- Make the economy fair and understandable.
- Do not reward unnecessary spending, risky financial behaviour or excessive app usage.

### Completion criteria
- Coin balances are authoritative and cannot be manipulated by changing the UI.
- Purchases are recorded reliably.
- Duplicate and accidental purchases are prevented.
- Purchased items appear in inventory and can be equipped.

---

## Phase 10: Gamification and progression rebalance

**Goal:** Turn Lucy into a genuinely game-like experience, not just a finance app with XP counters.

### 10.1 Core progression
- Maximum level: 1,000.
- Rebalance XP requirements.
- Make progression meaningful and increasingly challenging.
- Rework achievement rewards.
- Improve milestone rewards.
- Make coins and experience meaningful.
- Prevent repetitive activities from becoming an easy progression exploit.

### 10.2 Missions and challenges
- Add daily, weekly and longer-term missions.
- Add multi-step challenges.
- Add beginner-friendly introductory missions.
- Connect missions to useful actions such as organizing transactions, reviewing goals or learning about a financial concept.
- Provide clear progress tracking and rewards.
- Avoid punishing users for missing a day or taking a break.

### 10.3 Achievements and collections
- Add achievement categories and milestone collections.
- Add collectible items and displayable rewards.
- Add progress toward achievements.
- Connect achievements to XP, coins, cosmetics and game-world unlocks.
- Make achievement conditions meaningful and resistant to exploits.

### Completion criteria
- XP, levels, missions, achievements and coins use consistent rules.
- Progress is saved reliably.
- Rewards connect to the shop, inventory and customization systems.
- Progression encourages healthy financial habits rather than unnecessary app usage.

---

## Phase 11: Game world and adventure experience

**Goal:** Give Lucy a real game identity and a world users can explore and develop.

This phase expands the gamification system into a connected game experience.

### 11.1 World and exploration
- Create a personal game world for the user.
- Add unlockable locations, areas and buildings.
- Let progression unlock new parts of the world.
- Add visual changes as the user's world develops.
- Keep exploration connected to meaningful progression.
- Present the world in 2.5D (see 11.6).

### 11.2 Story and characters
- Introduce a light, welcoming storyline.
- Add non-player characters (NPCs) who introduce features and offer quests.
- Add story chapters and side quests.
- Add collectibles and special events where practical.
- Make story content understandable and optional.

### 11.3 Personal space
- Let users unlock and decorate a personal home or space.
- Add furniture and decorative collectibles.
- Allow users to display achievements and selected rewards.
- Connect decorations to the shop, missions and progression.
- Render the personal home in the same 2.5D style as the wider world, with furniture and decorations placed on a grid (see 11.6).

### 11.4 Mini-games
- Add optional mini-games such as puzzles, memory games, quizzes and budgeting challenges.
- Keep mini-games short and accessible.
- Make educational or financial mini-games use accurate information.
- Ensure rewards are balanced and cannot be exploited through repetition.

### 11.5 Integration with finance
- Connect game progression to healthy, meaningful financial actions.
- Examples include reviewing a goal, recording or categorizing transactions, learning a financial concept or completing a personal planning task.
- Never reward spending more money, taking financial risks or making unnecessary purchases.
- Do not make essential financial functionality dependent on game progression.

### 11.6 2.5D world specification
The Lucy world is presented as a **2.5D** world: a fixed-angle, isometric or oblique-style view built from layered 2D art with depth ordering, rather than a free-camera 3D engine or a flat top-down map. Locations, buildings, the personal home, NPCs, collectibles and the mascot all share this presentation so the world feels like one place.

**Visual and spatial rules**
- Use a single, consistent projection and camera angle across the entire world, the personal home and any interior spaces.
- Depth sorting must be correct: characters, furniture, buildings and objects must overlap each other believably as the player moves.
- Locations are built on a defined tile or grid system so that movement, collision, interaction points and home placement are predictable.
- Support interiors (buildings, the home) and exteriors (town, garden, recreation area) in the same visual style.
- The world visually evolves as the player progresses, as required in 11.1.
- Follow the existing visual identity, theme system and mascot architecture. Do not create a second competing theme engine; world colours must respond to the theme system where practical.

**Movement and interaction**
- Provide touch-first movement, such as tap-to-move and/or an on-screen control, chosen after testing on real devices.
- Interactive buildings, NPCs and collectibles must have clear, reachable interaction points and visible interaction prompts.
- Movement must never block access to essential features. Provide a non-spatial way to reach every location and key game feature, such as a menu or list, for accessibility and convenience.
- Camera behaviour must be smooth, predictable and must not cause motion discomfort. Respect reduced-motion settings (Phase 8).

**Home placement**
- Furniture and decorations are placed on a grid with rotation where the art supports it.
- Placement rules (valid cells, overlap, ownership and unlock requirements) are validated by the authoritative game rules and not only by the UI.
- Placement layouts must persist reliably and survive app restarts, offline use and synchronization.

**Technical requirements**
- Inspect the repository (https://github.com/Senior-Toasty/Lucy-5) before choosing a rendering approach. Prefer a solution that fits the existing Kotlin and Jetpack Compose architecture, for example Compose Canvas or an equivalent native approach.
- Do not add a large third-party game engine, embed a web view or rewrite the application around a new engine unless the audit documents a clear justification and the user approves it.
- Keep rendering, camera and animation in Kotlin. Keep authoritative rules (unlock conditions, collectible ownership, placement validity, reward grants) in the shared domain layer. Do not duplicate these rules between Kotlin and Rust.
- Art assets must be consistent in style, resolution-independent or provided at suitable densities, and sized so the app remains within reasonable memory and APK size limits.
- Performance targets must be defined and tested on real, lower-end Android devices as well as modern ones: smooth movement, no excessive memory growth and acceptable battery use. Do not animate everything constantly.
- Handle different screen sizes, aspect ratios and orientations safely.
- Provide screen-reader labels and accessible alternatives for spatial interactions.

### Completion criteria
- The game world, story, missions, coins, XP, achievements, shop and mascot are connected.
- Game features are optional and do not obstruct finance features.
- Progress is saved and restored reliably.
- Rewards cannot be farmed through trivial repeated actions.
- The world, personal home and interiors render consistently in 2.5D with correct depth ordering.
- Every location and key game feature can be reached without relying solely on spatial navigation.
- Home placement is validated, saved and restored reliably.
- The 2.5D world runs smoothly on target devices, including lower-end hardware, and respects reduced-motion settings.

---

## Phase 12: Goals and practical financial intelligence

**Goal:** Make Lucy useful beyond its appearance and game features.

### 12.1 Goals
- Allow users to delete goals.
- Improve goal organization.
- Improve goal progress and milestone tracking.
- Highlight upcoming goals and deadlines.
- Keep goal information synchronized with the user's actual recorded data.

### 12.2 Financial organization
- Improve transaction sorting.
- Add useful filters and grouping.
- Improve financial summaries.
- Surface useful spending patterns.
- Help users identify financial trends.
- Make financial information easier to understand.

### 12.3 Intelligent companion
- Provide insights based on actual recorded information.
- Explain trends and upcoming goals.
- Offer useful, cautious recommendations.
- Clearly distinguish recorded facts from estimates or suggestions.
- Protect private financial information.
- Require confirmation before consequential actions.
- Never invent transactions, balances or financial history.

### Completion criteria
- Insights are based on real user data.
- Calculations are tested.
- Suggestions are understandable and non-coercive.
- Users remain in control of their financial decisions.

---

## Phase 13: Final integration, quality assurance and release

**Goal:** Verify the complete Lucy experience and prepare a reliable APK.

### Integration testing
- Test onboarding with account creation and guest use.
- Test initial theme selection and saved preferences.
- Test tutorial navigation and replay.
- Test themes with mascot customization.
- Test theme-linked accessories.
- Test navigation customization with all screens.
- Test currency conversions and exchange-rate caching.
- Test coin purchases with inventory.
- Test coins with achievements and missions.
- Test achievements with XP and levels.
- Test game-world unlocks with progression.
- Test 2.5D world rendering, depth sorting, movement, collision and interaction points.
- Test home furniture placement, persistence and validation.
- Test the non-spatial navigation alternative for locations and game features.
- Test goals with financial insights.
- Test account switching and data persistence.

### Stability and security
- Test database migrations.
- Test offline behaviour.
- Test authentication.
- Test entitlement verification.
- Check permissions and security rules.
- Check performance and memory usage.
- Check accessibility and reduced-motion behaviour, including the 2.5D world.
- Check 2.5D world performance, memory usage and battery impact on lower-end devices.
- Fix crashes and regressions.

### Build and release
- Run Rust tests.
- Run Kotlin tests.
- Run Android lint checks.
- Run integration tests.
- Run the complete CI pipeline.
- Generate the APK only after the required CI and build checks pass.
- Install the APK on a real Android device.
- Test the installed application.
- Fix remaining issues before release.

### Completion criteria
- All required checks pass.
- No critical known regressions remain.
- The APK installs and launches on the target device.
- Core finance, onboarding, customization and game systems work together.

---

# 3. Technology responsibility guide

The existing architecture must be inspected before implementation. This is the intended separation, not permission to rewrite working systems unnecessarily.

## Rust — shared domain logic
Use Rust for deterministic, platform-independent business rules such as:
- Financial calculations and validation.
- Currency conversion calculations using rates supplied by the Kotlin layer.
- Goal progress calculations.
- XP and level progression rules.
- Achievement conditions.
- Coin economy and purchase validation.
- Item ownership and compatibility rules.
- World unlock conditions, collectible ownership and home placement validation.
- Transaction sorting, filtering and aggregation where shared domain logic is appropriate.
- Deterministic financial insights.

## Kotlin — Android and application integration
Use Kotlin for Android-specific and presentation responsibilities such as:
- Jetpack Compose screens and navigation.
- First-launch onboarding and tutorial presentation.
- Google/Firebase authentication.
- Theme rendering, previews and transitions.
- Mascot rendering and animations.
- 2.5D world rendering, camera, movement input and animation (approach to be decided after repository inspection; see Phase 11.6).
- Sound and Android accessibility integration.
- Network access and exchange-rate provider integration.
- Local persistence, Room and DataStore.
- Offline caching and background work.
- Android notifications and platform integrations.

## Integration boundary
- Keep the existing Kotlin-to-Rust bridge and inspect it before changing it.
- Kotlin should retrieve external exchange rates and provide validated rate data to Rust for calculations.
- Rust should own shared progression and economy rules; Kotlin should display their results.
- Firebase, Room, Android APIs and network providers should remain behind appropriate Kotlin repositories or services.
- Do not duplicate authoritative rules in both languages.

---

# 4. Development priorities

The phases are ordered by expected difficulty, but the actual implementation sequence must respect repository dependencies.

| Priority | Area | Reason |
|---|---|---|
| Foundational | Onboarding and personalization | Establishes the first-time experience |
| Foundational | Authentication | Provides reliable guest and account flows |
| Lower | Navigation customization | Relatively contained feature |
| Medium | Currency and exchange-rate viewer | Requires provider, precision and caching |
| Medium | UI redesign | Depends on Stitch designs and existing feature mapping |
| Medium–High | Theme system | Must work across the whole application |
| Medium–High | Mascot customization | Requires inventory and rendering integration |
| Medium–High | Animations and sound | Depends on stable UI and mascot systems |
| High | Coin economy and shop | Requires secure, consistent purchase rules |
| High | Gamification progression | Connects XP, achievements, coins and missions |
| Very High | Game world and adventure (2.5D) | Integrates most game systems and adds a 2.5D rendering, movement and placement layer |
| Very High | Financial intelligence | Requires trustworthy data and careful calculations |
| Final | Integration, testing and APK | Verifies the complete application |

---

# 5. Living roadmap rule

**Every new feature discussed for Lucy must be added to this roadmap before or when it is accepted for development.**

When a new feature is added:
1. Place it in the most appropriate phase.
2. Identify what existing systems it depends on.
3. Identify what other systems it must integrate with.
4. Add clear implementation tasks and completion criteria.
5. Update this file and the relevant project progress documentation.
6. Do not silently remove previously agreed requirements.

The roadmap is a living plan. New ideas should be added deliberately without derailing work already in progress.

---

# 6. Overall definition of Lucy 2.0

Lucy 2.0 is a native Android personal finance companion with:
- A clear, beginner-friendly first-launch experience.
- Searchable colour-based personalization from the very first startup.
- Reliable accounts and guest access.
- A clean, customizable interface.
- Broad currency support and an exchange-rate viewer.
- A searchable, extensive theme library.
- A customizable mascot.
- A useful coin economy and shop.
- A real game experience with missions, progression, 2.5D exploration, story, collectibles and mini-games.
- Practical financial goals, organization and intelligence.
- Secure data handling, reliable performance and a tested installable APK.

**The final product should feel like a polished finance app and a cozy adventure game working together, without either side weakening the usefulness of the other.**
