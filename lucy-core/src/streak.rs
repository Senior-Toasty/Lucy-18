use crate::date::{add_days, days_between, parse_iso_date};
use crate::errors::LucyError;
use crate::rewards::RewardEventPlan;

pub const FREEZE_REFILL_DAYS: i32 = 7;

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct StreakState {
    pub current: u32,
    pub longest: u32,
    pub last_claim_date: Option<String>,
    pub freeze_available: bool,
    pub freeze_refilled_on: Option<String>,
}

/// Single source of truth for both Home/Rewards preview and DailyRewardDialog (resolves AUD-08).
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct StreakEvaluation {
    pub effective_current_streak: u32,
    pub longest_streak: u32,
    pub effective_freeze_available: bool,
    pub freeze_refills_on: Option<String>,
    pub can_claim_today: bool,
    pub claimed_today: bool,
    pub preview_streak_day: u32,
    pub preview_coins: i64,
    pub preview_xp: i64,
    pub preview_milestone_coins: i64,
    pub preview_milestone_xp: i64,
    pub will_consume_freeze: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DailyClaimPlan {
    pub updated_state: StreakState,
    pub new_streak_day: u32,
    pub consumed_freeze: bool,
    pub base_coins: i64,
    pub base_xp: i64,
    pub milestone_coins: i64,
    pub milestone_xp: i64,
    pub reward_events: Vec<RewardEventPlan>,
}

/// Daily base payout escalates Days 1–6 and plateaus at 50 coins / 50 XP (ADR-011, AUD-07).
pub fn base_daily_reward(streak_day: u32) -> (i64, i64) {
    match streak_day {
        0 | 1 => (10, 25),
        2 => (15, 30),
        3 => (20, 35),
        4 => (25, 40),
        5 => (30, 45),
        _ => (50, 50),
    }
}

/// Exact one-time milestone bonus on streak days 7, 14, 30, and 100 (ADR-011, AUD-07).
pub fn milestone_bonus(streak_day: u32) -> (i64, i64) {
    match streak_day {
        7 => (100, 100),
        14 => (250, 200),
        30 => (1_000, 500),
        100 => (5_000, 2_000),
        _ => (0, 0),
    }
}

fn resolve_freeze(
    state: &StreakState,
    clean_today: &str,
) -> Result<(bool, Option<String>), LucyError> {
    if state.freeze_available {
        return Ok((true, None));
    }
    match &state.freeze_refilled_on {
        Some(refill_date) => {
            let clean_refill = parse_iso_date(refill_date)?.to_iso_string();
            if days_between(&clean_refill, clean_today)? >= 0 {
                Ok((true, None))
            } else {
                Ok((false, Some(clean_refill)))
            }
        }
        None => Ok((false, None)),
    }
}

/// Evaluates current streak liveness and next-claim preview without mutating state.
pub fn evaluate_streak(
    state: &StreakState,
    today_iso: &str,
) -> Result<StreakEvaluation, LucyError> {
    let clean_today = parse_iso_date(today_iso)?.to_iso_string();
    let (freeze_avail, refills_on) = resolve_freeze(state, &clean_today)?;

    let (effective_current, can_claim, claimed_today, next_day, will_consume_freeze) =
        match &state.last_claim_date {
            None => (0, true, false, 1, false),
            Some(last_date) => {
                let diff = days_between(last_date, &clean_today)?;
                if diff < 0 {
                    return Err(LucyError::ClaimDateBeforeLastClaim {
                        last_claim_date: last_date.clone(),
                        attempted_date: clean_today,
                    });
                } else if diff == 0 {
                    let cur = state.current.max(1);
                    (cur, false, true, cur, false)
                } else if diff == 1 {
                    (state.current, true, false, state.current + 1, false)
                } else if diff == 2 && freeze_avail && state.current > 0 {
                    (state.current, true, false, state.current + 1, true)
                } else {
                    (0, true, false, 1, false)
                }
            }
        };

    let (preview_coins, preview_xp) = base_daily_reward(next_day);
    let (preview_milestone_coins, preview_milestone_xp) = if can_claim {
        milestone_bonus(next_day)
    } else {
        (0, 0)
    };

    Ok(StreakEvaluation {
        effective_current_streak: effective_current,
        longest_streak: state.longest.max(effective_current),
        effective_freeze_available: freeze_avail,
        freeze_refills_on: refills_on,
        can_claim_today: can_claim,
        claimed_today,
        preview_streak_day: next_day,
        preview_coins,
        preview_xp,
        preview_milestone_coins,
        preview_milestone_xp,
        will_consume_freeze,
    })
}

/// Plans an atomic daily reward claim, rejecting same-day duplicates or clock regression.
pub fn plan_daily_claim(state: &StreakState, today_iso: &str) -> Result<DailyClaimPlan, LucyError> {
    let clean_today = parse_iso_date(today_iso)?.to_iso_string();
    let eval = evaluate_streak(state, &clean_today)?;

    if eval.claimed_today {
        return Err(LucyError::AlreadyClaimedToday {
            local_date: clean_today,
        });
    }

    let new_streak_day = eval.preview_streak_day;
    let new_longest = state.longest.max(new_streak_day);

    let (next_freeze_available, next_freeze_refilled_on) = if eval.will_consume_freeze {
        (false, Some(add_days(&clean_today, FREEZE_REFILL_DAYS)?))
    } else {
        (eval.effective_freeze_available, eval.freeze_refills_on)
    };

    let (base_coins, base_xp) = base_daily_reward(new_streak_day);
    let (milestone_coins, milestone_xp) = milestone_bonus(new_streak_day);

    let mut reward_events = vec![RewardEventPlan {
        kind: "daily_claim".to_string(),
        xp: base_xp,
        coins: base_coins,
        source_type: "daily_claim".to_string(),
        source_id: clean_today.clone(),
        local_date: clean_today.clone(),
        idempotency_key: format!("daily_claim:{clean_today}"),
    }];

    if milestone_coins > 0 || milestone_xp > 0 {
        reward_events.push(RewardEventPlan {
            kind: "streak_milestone".to_string(),
            xp: milestone_xp,
            coins: milestone_coins,
            source_type: "streak_milestone".to_string(),
            source_id: new_streak_day.to_string(),
            local_date: clean_today,
            idempotency_key: format!("streak_milestone:{new_streak_day}"),
        });
    }

    Ok(DailyClaimPlan {
        updated_state: StreakState {
            current: new_streak_day,
            longest: new_longest,
            last_claim_date: Some(parse_iso_date(today_iso)?.to_iso_string()),
            freeze_available: next_freeze_available,
            freeze_refilled_on: next_freeze_refilled_on,
        },
        new_streak_day,
        consumed_freeze: eval.will_consume_freeze,
        base_coins,
        base_xp,
        milestone_coins,
        milestone_xp,
        reward_events,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn default_state() -> StreakState {
        StreakState {
            current: 0,
            longest: 0,
            last_claim_date: None,
            freeze_available: true,
            freeze_refilled_on: None,
        }
    }

    #[test]
    fn consecutive_days_climb_plateau_and_grant_one_time_milestones() {
        let mut state = default_state();
        let mut date = "2026-01-01".to_string();
        let mut total_coins = 0_i64;

        for expected_day in 1_u32..=15 {
            let plan = plan_daily_claim(&state, &date).unwrap();
            assert_eq!(plan.new_streak_day, expected_day);
            for ev in &plan.reward_events {
                total_coins += ev.coins;
            }
            if expected_day == 7 {
                assert_eq!(plan.base_coins, 50);
                assert_eq!(plan.milestone_coins, 100);
                assert_eq!(plan.reward_events.len(), 2);
            } else if expected_day == 8 {
                assert_eq!(plan.base_coins, 50);
                assert_eq!(plan.milestone_coins, 0);
                assert_eq!(plan.reward_events.len(), 1);
            } else if expected_day == 14 {
                assert_eq!(plan.milestone_coins, 250);
                assert_eq!(plan.milestone_xp, 200);
            }
            state = plan.updated_state;
            date = add_days(&date, 1).unwrap();
        }
        // D1-6: 10+15+20+25+30+50 = 150; D7-15 (9 days * 50) = 450; milestones D7(100)+D14(250)=350 => 950
        assert_eq!(total_coins, 950);
    }

    #[test]
    fn freeze_saves_one_missed_day_and_refills_after_7_days() {
        let s1 = plan_daily_claim(&default_state(), "2026-11-01")
            .unwrap()
            .updated_state;
        // Miss Nov 2 -> claim on Nov 3 (diff == 2) -> consumes freeze, refills Nov 10
        let eval_nov3 = evaluate_streak(&s1, "2026-11-03").unwrap();
        assert_eq!(eval_nov3.effective_current_streak, 1);
        assert_eq!(eval_nov3.preview_streak_day, 2);
        assert!(eval_nov3.will_consume_freeze);

        let c2 = plan_daily_claim(&s1, "2026-11-03").unwrap();
        assert!(c2.consumed_freeze);
        assert_eq!(c2.new_streak_day, 2);
        assert!(!c2.updated_state.freeze_available);
        assert_eq!(
            c2.updated_state.freeze_refilled_on.as_deref(),
            Some("2026-11-10")
        );

        // Miss Nov 4 while freeze unavailable -> streak lapses to 0 on Nov 5
        let lapsed = evaluate_streak(&c2.updated_state, "2026-11-05").unwrap();
        assert_eq!(lapsed.effective_current_streak, 0);
        assert_eq!(lapsed.preview_streak_day, 1);
        assert!(!lapsed.will_consume_freeze);

        // Refills on Nov 10
        let state_nov9 = plan_daily_claim(
            &StreakState {
                current: 5,
                longest: 5,
                last_claim_date: Some("2026-11-09".to_string()),
                freeze_available: false,
                freeze_refilled_on: Some("2026-11-10".to_string()),
            },
            "2026-11-10",
        )
        .unwrap()
        .updated_state;
        assert!(state_nov9.freeze_available);
        assert_eq!(state_nov9.freeze_refilled_on, None);
    }

    #[test]
    fn rejects_same_day_duplicate_and_backward_clock() {
        let s1 = plan_daily_claim(&default_state(), "2026-11-29")
            .unwrap()
            .updated_state;
        assert!(matches!(
            plan_daily_claim(&s1, "2026-11-29"),
            Err(LucyError::AlreadyClaimedToday { .. })
        ));
        assert!(matches!(
            plan_daily_claim(&s1, "2026-11-28"),
            Err(LucyError::ClaimDateBeforeLastClaim { .. })
        ));
    }
}
