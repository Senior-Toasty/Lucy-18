use crate::date::parse_iso_date;
use crate::errors::LucyError;
use crate::money::currency_exponent;

pub const ONBOARDING_COINS: i64 = 100;
pub const TXN_XP: i64 = 10;
pub const TXN_DAILY_XP_CAP: i64 = 50;
pub const GOAL_CONTRIBUTION_XP: i64 = 15;
pub const GOAL_CONTRIBUTION_DAILY_XP_CAP: i64 = 45;
pub const GOAL_COMPLETION_XP: i64 = 500;
pub const GOAL_COMPLETION_COINS: i64 = 100;
pub const GOAL_MIN_REWARDABLE_TARGET_MAJOR: i64 = 10;
pub const GOAL_COMPLETION_DAILY_REWARD_CAP: u32 = 3;
pub const GOAL_MILESTONE_DAILY_REWARD_CAP: u32 = 12;

/// Single reward ledger entry planned deterministically by `lucy-core`.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RewardEventPlan {
    pub kind: String,
    pub xp: i64,
    pub coins: i64,
    pub source_type: String,
    pub source_id: String,
    pub local_date: String,
    pub idempotency_key: String,
}

pub fn min_rewardable_goal_target_minor(currency: &str) -> Result<i64, LucyError> {
    let exp = currency_exponent(currency)?;
    let scale = 10_i64
        .checked_pow(u32::from(exp))
        .ok_or(LucyError::ArithmeticOverflow)?;
    GOAL_MIN_REWARDABLE_TARGET_MAJOR
        .checked_mul(scale)
        .ok_or(LucyError::ArithmeticOverflow)
}

/// Canonical payout `(xp, coins)` for crossing goal milestone `percent` (`25`, `50`, `75`, `100`).
pub fn goal_milestone_reward_amounts(percent: u8) -> (i64, i64) {
    match percent {
        25 => (35, 15),
        50 => (60, 30),
        75 => (90, 45),
        100 => (50, 25),
        _ => (0, 0),
    }
}

/// Computes the idempotent onboarding starting bonus (+100 coins, 0 XP).
pub fn plan_onboarding_bonus(local_date: &str) -> Result<RewardEventPlan, LucyError> {
    let clean_date = parse_iso_date(local_date)?.to_iso_string();
    Ok(RewardEventPlan {
        kind: "onboarding_bonus".to_string(),
        xp: 0,
        coins: ONBOARDING_COINS,
        source_type: "onboarding".to_string(),
        source_id: "profile_1".to_string(),
        local_date: clean_date,
        idempotency_key: "onboarding:starting_bonus".to_string(),
    })
}

/// Plans XP for logging a transaction (`+10 XP` up to `50 XP / local_date`, `0` coins).
/// Returns `None` when the daily transaction XP cap has already been reached.
pub fn plan_transaction_reward(
    txn_id: &str,
    local_date: &str,
    xp_earned_today_from_txns: i64,
) -> Result<Option<RewardEventPlan>, LucyError> {
    let clean_id = txn_id.trim();
    if clean_id.is_empty() {
        return Err(LucyError::EmptyField {
            field: "txn_id".to_string(),
        });
    }
    if xp_earned_today_from_txns < 0 {
        return Err(LucyError::InvalidRewardAmount);
    }
    let clean_date = parse_iso_date(local_date)?.to_iso_string();

    let remaining = (TXN_DAILY_XP_CAP - xp_earned_today_from_txns).max(0);
    let granted_xp = TXN_XP.min(remaining);
    if granted_xp <= 0 {
        return Ok(None);
    }

    Ok(Some(RewardEventPlan {
        kind: "transaction_logged".to_string(),
        xp: granted_xp,
        coins: 0,
        source_type: "txn".to_string(),
        source_id: clean_id.to_string(),
        local_date: clean_date,
        idempotency_key: format!("txn_xp:{clean_id}"),
    }))
}

/// Plans the goal milestone reward event (always emits a deterministic audit event with
/// `idempotency_key = "goal_milestone:<goal_id>:<percent>"`; XP & coins are granted only when
/// goal `target_minor >= 10 major units` and `milestone_rewards_today < GOAL_MILESTONE_DAILY_REWARD_CAP`).
pub fn plan_goal_milestone_reward(
    goal_id: &str,
    percent: u8,
    target_minor: i64,
    currency: &str,
    local_date: &str,
    milestone_rewards_today: u32,
) -> Result<RewardEventPlan, LucyError> {
    let clean_goal_id = goal_id.trim();
    if clean_goal_id.is_empty() {
        return Err(LucyError::EmptyField {
            field: "goal_id".to_string(),
        });
    }
    let clean_date = parse_iso_date(local_date)?.to_iso_string();
    let min_target = min_rewardable_goal_target_minor(currency)?;
    let (xp, coins) = if target_minor >= min_target
        && milestone_rewards_today < GOAL_MILESTONE_DAILY_REWARD_CAP
    {
        goal_milestone_reward_amounts(percent)
    } else {
        (0, 0)
    };

    Ok(RewardEventPlan {
        kind: "goal_milestone".to_string(),
        xp,
        coins,
        source_type: "goal_milestone".to_string(),
        source_id: format!("{clean_goal_id}:{percent}"),
        local_date: clean_date,
        idempotency_key: format!("goal_milestone:{clean_goal_id}:{percent}"),
    })
}

/// Plans one-time goal completion bonus (`+500 XP, +100 coins`), guarded against
/// micro-goal farming (`target_minor < 10 major units`) and daily completion caps (`3/day`).
pub fn plan_goal_completion_reward(
    goal_id: &str,
    target_minor: i64,
    currency: &str,
    completed_now: bool,
    reward_already_granted: bool,
    local_date: &str,
    completion_rewards_today: u32,
) -> Result<Option<RewardEventPlan>, LucyError> {
    let clean_goal_id = goal_id.trim();
    if clean_goal_id.is_empty() {
        return Err(LucyError::EmptyField {
            field: "goal_id".to_string(),
        });
    }
    let clean_date = parse_iso_date(local_date)?.to_iso_string();
    let min_target = min_rewardable_goal_target_minor(currency)?;
    if !completed_now
        || reward_already_granted
        || target_minor < min_target
        || completion_rewards_today >= GOAL_COMPLETION_DAILY_REWARD_CAP
    {
        return Ok(None);
    }

    Ok(Some(RewardEventPlan {
        kind: "goal_completed".to_string(),
        xp: GOAL_COMPLETION_XP,
        coins: GOAL_COMPLETION_COINS,
        source_type: "goal".to_string(),
        source_id: clean_goal_id.to_string(),
        local_date: clean_date,
        idempotency_key: format!("goal_complete:{clean_goal_id}"),
    }))
}

/// Plans XP/coin rewards for a goal contribution (ADR-012, Phase 10 anti-exploit).
///
/// - Completing contributions award `+500 XP` and `+100 coins` **strictly once** per goal
///   when `completed_now && !reward_already_granted && target_minor >= 10 major units && completion_rewards_today < 3`.
/// - Non-completing contributions (or capped/micro completions) require `amount_minor >= 1 major unit`
///   and award `+15 XP` capped at `45 XP / local_date`.
#[allow(clippy::too_many_arguments)]
pub fn plan_goal_contribution_reward(
    goal_id: &str,
    entry_id: &str,
    amount_minor: i64,
    goal_target_minor: i64,
    currency: &str,
    completed_now: bool,
    reward_already_granted: bool,
    local_date: &str,
    xp_earned_today_from_goal_contribs: i64,
    completion_rewards_today: u32,
) -> Result<Vec<RewardEventPlan>, LucyError> {
    let clean_goal_id = goal_id.trim();
    if clean_goal_id.is_empty() {
        return Err(LucyError::EmptyField {
            field: "goal_id".to_string(),
        });
    }
    let clean_entry_id = entry_id.trim();
    if clean_entry_id.is_empty() {
        return Err(LucyError::EmptyField {
            field: "entry_id".to_string(),
        });
    }
    if amount_minor <= 0 {
        return Err(LucyError::NonPositiveAmount);
    }
    if xp_earned_today_from_goal_contribs < 0 {
        return Err(LucyError::InvalidRewardAmount);
    }

    if let Some(completion_plan) = plan_goal_completion_reward(
        clean_goal_id,
        goal_target_minor,
        currency,
        completed_now,
        reward_already_granted,
        local_date,
        completion_rewards_today,
    )? {
        return Ok(vec![completion_plan]);
    }

    let clean_date = parse_iso_date(local_date)?.to_iso_string();
    let exp = currency_exponent(currency)?;
    let min_meaningful_minor = 10_i64
        .checked_pow(u32::from(exp))
        .ok_or(LucyError::ArithmeticOverflow)?;

    if amount_minor < min_meaningful_minor {
        return Ok(Vec::new());
    }

    let remaining = (GOAL_CONTRIBUTION_DAILY_XP_CAP - xp_earned_today_from_goal_contribs).max(0);
    let granted_xp = GOAL_CONTRIBUTION_XP.min(remaining);
    if granted_xp <= 0 {
        return Ok(Vec::new());
    }

    Ok(vec![RewardEventPlan {
        kind: "goal_contribution".to_string(),
        xp: granted_xp,
        coins: 0,
        source_type: "goal_contribution".to_string(),
        source_id: clean_entry_id.to_string(),
        local_date: clean_date,
        idempotency_key: format!("goal_contrib_xp:{clean_entry_id}"),
    }])
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn onboarding_bonus_is_idempotent_100_coins() {
        let plan = plan_onboarding_bonus("2026-11-30").unwrap();
        assert_eq!(plan.coins, 100);
        assert_eq!(plan.xp, 0);
        assert_eq!(plan.idempotency_key, "onboarding:starting_bonus");
    }

    #[test]
    fn transaction_xp_enforces_daily_50_xp_cap() {
        let p1 = plan_transaction_reward("t1", "2026-11-30", 0)
            .unwrap()
            .unwrap();
        assert_eq!(p1.xp, 10);
        assert_eq!(p1.coins, 0);

        let p5 = plan_transaction_reward("t5", "2026-11-30", 40)
            .unwrap()
            .unwrap();
        assert_eq!(p5.xp, 10);

        let p6 = plan_transaction_reward("t6", "2026-11-30", 50).unwrap();
        assert!(p6.is_none());
    }

    #[test]
    fn goal_contribution_enforces_minimum_cap_micro_goal_guard_and_one_time_completion() {
        // $0.50 USD is below 1.00 USD (100 minor units) -> 0 XP
        let tiny = plan_goal_contribution_reward(
            "g1",
            "e1",
            50,
            10_000,
            "USD",
            false,
            false,
            "2026-11-30",
            0,
            0,
        )
        .unwrap();
        assert!(tiny.is_empty());

        // Micro-goal ($1.00 target < $10.00 min rewardable target) never grants completion bonus
        let micro_complete = plan_goal_contribution_reward(
            "g-micro",
            "e-micro",
            100,
            100,
            "USD",
            true,
            false,
            "2026-11-30",
            0,
            0,
        )
        .unwrap();
        assert_eq!(micro_complete.len(), 1);
        assert_eq!(micro_complete[0].kind, "goal_contribution");
        assert_eq!(micro_complete[0].xp, 15);
        assert_eq!(micro_complete[0].coins, 0);

        // Daily completion cap (3/day) suppresses 4th completion bonus
        let capped_complete = plan_goal_contribution_reward(
            "g-cap",
            "e-cap",
            10_000,
            10_000,
            "USD",
            true,
            false,
            "2026-11-30",
            0,
            3,
        )
        .unwrap();
        assert_eq!(capped_complete[0].kind, "goal_contribution");

        // 1 JPY has exponent 0 -> min meaningful = 1 minor unit
        let jpy = plan_goal_contribution_reward(
            "g1",
            "e2",
            1,
            1_000,
            "JPY",
            false,
            false,
            "2026-11-30",
            0,
            0,
        )
        .unwrap();
        assert_eq!(jpy.len(), 1);
        assert_eq!(jpy[0].xp, 15);

        // Daily cap 45 XP
        let capped = plan_goal_contribution_reward(
            "g1",
            "e3",
            500,
            10_000,
            "USD",
            false,
            false,
            "2026-11-30",
            45,
            0,
        )
        .unwrap();
        assert!(capped.is_empty());

        // First completion on >= $10 goal pays 500 XP + 100 coins regardless of daily contribution cap
        let first_complete = plan_goal_contribution_reward(
            "g1",
            "e4",
            500,
            10_000,
            "USD",
            true,
            false,
            "2026-11-30",
            45,
            0,
        )
        .unwrap();
        assert_eq!(first_complete.len(), 1);
        assert_eq!(first_complete[0].xp, 500);
        assert_eq!(first_complete[0].coins, 100);
        assert_eq!(first_complete[0].idempotency_key, "goal_complete:g1");

        // Re-completion after withdrawal when reward already granted falls back to normal contribution rule
        let re_complete = plan_goal_contribution_reward(
            "g1",
            "e5",
            500,
            10_000,
            "USD",
            true,
            true,
            "2026-11-30",
            0,
            0,
        )
        .unwrap();
        assert_eq!(re_complete.len(), 1);
        assert_eq!(re_complete[0].xp, 15);
        assert_eq!(re_complete[0].coins, 0);
    }

    #[test]
    fn goal_milestone_rewards_grant_tiered_payouts_with_anti_exploit_guards() {
        let m25 = plan_goal_milestone_reward("g1", 25, 10_000, "USD", "2026-11-30", 0).unwrap();
        assert_eq!((m25.xp, m25.coins), (35, 15));
        let m50 = plan_goal_milestone_reward("g1", 50, 10_000, "USD", "2026-11-30", 0).unwrap();
        assert_eq!((m50.xp, m50.coins), (60, 30));
        let m75 = plan_goal_milestone_reward("g1", 75, 10_000, "USD", "2026-11-30", 0).unwrap();
        assert_eq!((m75.xp, m75.coins), (90, 45));
        let m100 = plan_goal_milestone_reward("g1", 100, 10_000, "USD", "2026-11-30", 0).unwrap();
        assert_eq!((m100.xp, m100.coins), (50, 25));

        // Micro goal (< $10.00) or daily milestone cap (>= 12) yields 0 XP/coins audit event
        let micro = plan_goal_milestone_reward("g2", 50, 999, "USD", "2026-11-30", 0).unwrap();
        assert_eq!((micro.xp, micro.coins), (0, 0));
        let capped = plan_goal_milestone_reward("g3", 75, 10_000, "USD", "2026-11-30", 12).unwrap();
        assert_eq!((capped.xp, capped.coins), (0, 0));
    }
}
