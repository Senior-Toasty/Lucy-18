# Lucy — Coin Economy & Shop Rules (Phase 9)

**Scope:** Defines how Coins are earned, ledger-accounted, and spent in Lucy's Mascot Studio & Shop. Coins are strictly an in-app gamification currency with **no real-money value**, never mixed with monetary balances (`txn`, `goal`, `goal_entry`).

---

## 1. How Coins Are Earned (Existing Authoritative Sources Only)

All positive coin grants flow exclusively through Rust `lucy-core` planners into Room's append-only `reward_event` ledger (`UNIQUE(idempotency_key)`):

| Source | Rule | Coins Awarded | Idempotency Key |
| --- | --- | --- | --- |
| **Welcome Starting Bonus** | Granted once per local ledger on onboarding completion | `+100` | `onboarding:starting_bonus` |
| **Daily Check-In** | Once per calendar date (`day 1 -> 5+`: `10 / 15 / 20 / 25 / 30 / 50`) | `+10` to `+50` | `daily_claim:<YYYY-MM-DD>` |
| **Streak Milestones** | One-time streak milestones at Day 7, 14, 30, 100 | `+100` / `+250` / `+1,000` / `+5,000` | `streak_milestone:<days>` |
| **Goal Completion** | Granted strictly once when an active goal reaches 100% | `+100` | `goal_complete:<goal_id>` |
| **Achievement Unlocks** | Granted once per badge unlocked across the catalog | Per badge definition | `achievement:<badge_code>` |

### Deliberate Anti-Abuse & Ethics Boundaries
- **No coins for transaction logging or individual deposits:** Logging transactions and incremental goal deposits award XP only (with daily XP caps). Users cannot earn coins by creating frivolous expenses, churning transfers, or inflating spending.
- **No daily login punishment, fake urgency, or countdown sales:** Every shop item has a fixed, permanent coin price defined in `MascotCatalog`. Missing a day never expires coins, never resets inventory, and never deletes owned cosmetics (plus the weekly Streak Freeze protects streaks without pressuring users).
- **No real-money purchases:** There is no cash-to-coin conversion, IAP, or pay-to-unlock flow.

---

## 2. Authoritative Balance & Ledger Accounting

1. **Append-Only Ledger (`reward_event`):**
   - Total Earned Coins = `SUM(CASE WHEN coins > 0 THEN coins ELSE 0 END)` — badge achievement progress (`TOTAL_COINS_EARNED`) reads earned coins only, so **spending coins in the Shop never regresses achievement progress**.
   - Total Spent Coins = `SUM(CASE WHEN coins < 0 THEN -coins ELSE 0 END)`.
   - Available Spendable Balance = `SUM(coins)` = `Total Earned - Total Spent`.
   - `lucy-core::shop::summarize_coin_ledger` and `plan_coin_purchase` enforce checked `i64` arithmetic and guarantee balances never become negative (`InsufficientCoins`).

2. **Atomic Purchase Transaction (`ShopRepository` + `lucy-core`):**
   - Shop purchases run under an in-process mutex and a single Room `db.withTransaction`:
     1. Reject while `PendingAccountTransition` is active (prevents cross-account / guest leakage).
     2. Resolve fixed catalog item (`MascotCatalog.shopItemOrNull`) — prices never come from UI arguments.
     3. Read authoritative Room `currentBalance` and check `shop_inventory` ownership.
     4. Call `LucyCoreClient.planCoinPurchase(...)` (Rust validates positive price, non-owned status, non-negative balance, overflow, and generates deterministic `"shop_purchase:<item_id>"` debit event).
     5. Insert `RewardEventEntity` (`coins = -price`, `xp = 0`, `kind = "shop_purchase"`, `source_type = "shop_item"`, `source_id = item.id`) and `ShopInventoryEntity` in the same Room transaction; enqueue outbox sync if active.
     6. Retries / double-taps hitting an already-owned item or existing `"shop_purchase:<item_id>"` row never charge twice.

3. **Account & Guest Isolation:**
   - Local purchases are stored in Room (`shop_inventory` + `reward_event`) and scoped cleanly to the active ledger (`AuthRepository.confirmSwitchToCleanAccountLedger` wipes both tables together; local encrypted/JSON backups export and cross-validate `shop_inventory` alongside `reward_event`).

---

## 3. Coin-Exclusive Catalog & Pricing Tiers

Starter cosmetics remain free (`Starter`); Phase 8 level/streak/badge cosmetics keep their earned progression unlocks; Coin Shop exclusively sells **coin-only** cosmetics that `LucyCustomizedMascot` renders visibly:

| Tier | Typical Price | Examples |
| --- | --- | --- |
| **Entry Accessories & Hairstyles** | `80 – 120` coins | Coin Medallion, Chestnut Bob Hair, Ruby Cat-Eye Frames, Artist Beret *(reachable immediately with the +100 Welcome Bonus or 2 days of check-ins)* |
| **Signature Hairstyles, Headwear & Animations** | `140 – 220` coins | Golden Space Buns, Rose Twin Tails, Cozy Bunny Ears, Cheerful Bounce, Orbit Sparkle |
| **Collector Outfits, Accessories & Animations** | `240 – 380` coins | Royal Mint Hoodie, Cosmic Velvet Hoodie, Goldleaf Collector Hoodie, Collector Cape, Sparkle Wings, Golden Shimmer, Golden Coin Halo |
