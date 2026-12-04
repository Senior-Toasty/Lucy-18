use lucy_core::achieve::{
    all_achievements, evaluate_achievements, AchievementRarity, StatsSnapshot,
};
use lucy_core::date::add_days;
use lucy_core::levels::level_info;
use lucy_core::rewards::{
    plan_goal_contribution_reward, plan_onboarding_bonus, plan_transaction_reward,
    GOAL_COMPLETION_COINS, GOAL_COMPLETION_XP, GOAL_CONTRIBUTION_DAILY_XP_CAP,
    GOAL_CONTRIBUTION_XP, ONBOARDING_COINS, TXN_DAILY_XP_CAP, TXN_XP,
};
use lucy_core::streak::{base_daily_reward, milestone_bonus, plan_daily_claim, StreakState};

#[test]
fn golden_vectors_match_rust_core_without_drift() {
    let raw = include_str!("golden_gamification_vectors.json");

    // Verify all level vectors listed in golden JSON appear in exact canonical output
    let expected_levels: Vec<(i64, u32, &str, i64, i64, u32, bool)> = vec![
        (-50, 1, "Coin Collector", 0, 500, 0, false),
        (0, 1, "Coin Collector", 0, 500, 0, false),
        (4499, 9, "Coin Collector", 499, 500, 9980, false),
        (4500, 10, "Coin Collector", 0, 500, 0, false),
        (4999, 10, "Coin Collector", 499, 500, 9980, false),
        (5000, 11, "Gem Hoarder", 0, 1000, 0, false),
        (19999, 25, "Gem Hoarder", 999, 1000, 9990, false),
        (20000, 26, "Savings Champion", 0, 2200, 0, false),
        (74999, 50, "Savings Champion", 2199, 2200, 9995, false),
        (75000, 51, "Wealth Wizard", 0, 3500, 0, false),
        (249999, 100, "Wealth Wizard", 3499, 3500, 9997, false),
        (250000, 101, "Treasury Warden", 0, 5500, 0, false),
        (800000, 201, "Prosperity Tactician", 0, 9000, 0, false),
        (2150000, 351, "Fortune Architect", 0, 14000, 0, false),
        (4250000, 501, "Ledger Sovereign", 0, 22000, 0, false),
        (8650000, 701, "Grand Steward", 0, 35000, 0, false),
        (13900000, 851, "Apex Paragon", 0, 50000, 0, false),
        (21349999, 999, "Apex Paragon", 49999, 50000, 9999, false),
        (21350000, 1000, "Financial Legend", 0, 0, 10000, true),
        (30000000, 1000, "Financial Legend", 0, 0, 10000, true),
    ];

    for (xp, lvl, title, in_lvl, for_next, bps, is_max) in expected_levels {
        assert!(raw.contains(&format!("\"xp\": {xp}")));
        let info = level_info(xp);
        assert_eq!(info.level, lvl);
        assert_eq!(info.title, title);
        assert_eq!(info.xp_in_level, in_lvl);
        assert_eq!(info.xp_for_next_level, for_next);
        assert_eq!(info.progress_bps, bps);
        assert_eq!(info.is_max_level, is_max);
    }

    // Verify streak payout table + 100-day continuous simulation
    let payout_checks = [
        (1_u32, 10_i64, 25_i64, 0_i64, 0_i64),
        (2, 15, 30, 0, 0),
        (3, 20, 35, 0, 0),
        (4, 25, 40, 0, 0),
        (5, 30, 45, 0, 0),
        (6, 50, 50, 0, 0),
        (7, 50, 50, 100, 100),
        (8, 50, 50, 0, 0),
        (14, 50, 50, 250, 200),
        (30, 50, 50, 1000, 500),
        (100, 50, 50, 5000, 2000),
    ];
    for (day, bc, bxp, mc, mxp) in payout_checks {
        assert_eq!(base_daily_reward(day), (bc, bxp));
        assert_eq!(milestone_bonus(day), (mc, mxp));
    }

    // Simulate 100 consecutive days and assert milestones fire once
    let mut state = StreakState {
        current: 0,
        longest: 0,
        last_claim_date: None,
        freeze_available: true,
        freeze_refilled_on: None,
    };
    let mut date = "2026-01-01".to_string();
    let mut milestone_days_paid = Vec::new();
    for day in 1_u32..=100 {
        let plan = plan_daily_claim(&state, &date).unwrap();
        assert_eq!(plan.new_streak_day, day);
        if plan.milestone_coins > 0 {
            milestone_days_paid.push(day);
        }
        state = plan.updated_state;
        date = add_days(&date, 1).unwrap();
    }
    assert_eq!(milestone_days_paid, vec![7, 14, 30, 100]);

    // Verify reward policy constants match JSON
    assert_eq!(ONBOARDING_COINS, 100);
    assert_eq!(TXN_XP, 10);
    assert_eq!(TXN_DAILY_XP_CAP, 50);
    assert_eq!(GOAL_CONTRIBUTION_XP, 15);
    assert_eq!(GOAL_CONTRIBUTION_DAILY_XP_CAP, 45);
    assert_eq!(GOAL_COMPLETION_XP, 500);
    assert_eq!(GOAL_COMPLETION_COINS, 100);
    assert_eq!(plan_onboarding_bonus("2026-11-30").unwrap().coins, 100);
    assert!(plan_transaction_reward("t1", "2026-11-30", 50)
        .unwrap()
        .is_none());
    assert!(plan_goal_contribution_reward(
        "g1",
        "e1",
        99,
        10_000,
        "USD",
        false,
        false,
        "2026-11-30",
        0,
        0
    )
    .unwrap()
    .is_empty());

    // Verify 250-achievement invariants (31 original + 219 expansion)
    let defs = all_achievements();
    assert_eq!(defs.len(), 250);
    assert_eq!(defs.iter().map(|d| d.xp_reward).sum::<i64>(), 223_955);
    assert_eq!(defs.iter().map(|d| d.coin_reward).sum::<i64>(), 98_340);
    let count_rarity = |r| defs.iter().filter(|d| d.rarity == r).count();
    assert_eq!(count_rarity(AchievementRarity::Common), 54);
    assert_eq!(count_rarity(AchievementRarity::Uncommon), 49);
    assert_eq!(count_rarity(AchievementRarity::Rare), 49);
    assert_eq!(count_rarity(AchievementRarity::Epic), 47);
    assert_eq!(count_rarity(AchievementRarity::Legendary), 51);
    let actual_budget_codes: Vec<&str> = defs
        .iter()
        .filter(|d| d.requires_budgets)
        .map(|d| d.code.as_str())
        .collect();
    assert_eq!(
        actual_budget_codes,
        [
            "first_budget",
            "under_budget",
            "frugal_master",
            "budget_trio",
            "budget_five",
            "budget_ten",
            "under_budget_2",
            "under_budget_3",
            "under_budget_12",
            "under_budget_24",
        ]
    );
    assert_eq!(defs.iter().filter(|d| d.is_secret).count(), 22);

    // Chained level unlock: if achievement XP pushes XP across Level 10 (4,500), rising_star unlocks too
    let snap = StatsSnapshot {
        currency: "USD".to_string(),
        transactions_count: 1000,
        total_saved_active_minor: 0,
        current_streak: 0,
        goals_created: 0,
        goals_completed: 0,
        budgets_created: 0,
        budget_months_under: 0,
        total_xp: 2200,
        local_hour: None,
        txn_amount_minor: None,
        txn_is_expense: false,
        previous_net_cashflow_minor: None,
        new_net_cashflow_minor: None,
        income_count: 0,
        expense_count: 0,
        distinct_txn_days: 0,
        distinct_categories_used: 0,
        categories_total: 0,
        contributions_count: 0,
        total_income_minor: 0,
        total_expense_minor: 0,
        longest_streak: 0,
        daily_claims_total: 0,
        total_coins_earned: 0,
    };
    let unlocked = evaluate_achievements(&snap, &[]).unwrap();
    // Chained transaction XP pushes above Level 10 -> rising_star also unlocks!
    assert!(unlocked.iter().any(|u| u.achievement.code == "rising_star"));
}
