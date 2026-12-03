use crate::errors::LucyError;
use crate::ledger::{summarize_goal, GoalEntry, GoalState, GoalSummary};

pub const GOAL_MILESTONE_PERCENTS: [u8; 4] = [25, 50, 75, 100];

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct GoalMilestoneState {
    pub percent: u8,
    pub currently_reached: bool,
    pub reward_granted: bool,
    pub first_reached_at_ms: Option<i64>,
    pub last_reached_at_ms: Option<i64>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct GoalMilestoneDelta {
    pub percent: u8,
    pub idempotency_key: String,
    pub currently_reached: bool,
    pub newly_reached: bool,
    pub reward_granted: bool,
    pub first_reached_at_ms: Option<i64>,
    pub last_reached_at_ms: Option<i64>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct GoalMilestonePlan {
    pub milestones: Vec<GoalMilestoneDelta>,
    pub newly_reached_percents: Vec<u8>,
    pub active_reached_percents: Vec<u8>,
    pub summary: GoalSummary,
}

pub fn milestone_thresholds() -> Vec<u8> {
    GOAL_MILESTONE_PERCENTS.to_vec()
}

pub fn milestone_idempotency_key(goal_id: &str, percent: u8) -> String {
    format!("goal_milestone:{}:{percent}", goal_id.trim())
}

/// Evaluates F-32 goal milestones (`25%, 50%, 75%, 100%`) using exact `i128` arithmetic
/// (`balance_minor * 100 >= target_minor * pct`) with zero floating-point math.
///
/// - Handles crossing multiple thresholds in a single deposit or edit.
/// - Sets `currently_reached = false` when balance drops below a threshold while preserving
///   `reward_granted = true` and `first_reached_at_ms` so re-crossing never double-rewards.
/// - Archived goals (`goal.archived_at_ms.is_some()`) never emit `newly_reached` events.
pub fn evaluate_goal_milestones(
    goal: &GoalState,
    entries: &[GoalEntry],
    existing_states: &[GoalMilestoneState],
    now_ms: i64,
) -> Result<GoalMilestonePlan, LucyError> {
    let clean_goal_id = goal.id.trim();
    if clean_goal_id.is_empty() {
        return Err(LucyError::EmptyField {
            field: "goal.id".to_string(),
        });
    }
    let summary = summarize_goal(goal, entries)?;
    let archived = goal.archived_at_ms.is_some();

    let mut deltas = Vec::with_capacity(GOAL_MILESTONE_PERCENTS.len());
    let mut newly_reached_percents = Vec::new();
    let mut active_reached_percents = Vec::new();

    for pct in GOAL_MILESTONE_PERCENTS {
        let prev = existing_states.iter().find(|s| s.percent == pct);
        let prev_currently = prev.map(|s| s.currently_reached).unwrap_or(false);
        let prev_rewarded = prev.map(|s| s.reward_granted).unwrap_or(false);
        let prev_first = prev.and_then(|s| s.first_reached_at_ms);
        let prev_last = prev.and_then(|s| s.last_reached_at_ms);

        let (
            currently_reached,
            newly_reached,
            reward_granted,
            first_reached_at_ms,
            last_reached_at_ms,
        ) = if archived {
            (prev_currently, false, prev_rewarded, prev_first, prev_last)
        } else {
            let lhs = i128::from(summary.balance_minor)
                .checked_mul(100)
                .ok_or(LucyError::ArithmeticOverflow)?;
            let rhs = i128::from(goal.target_minor)
                .checked_mul(i128::from(pct))
                .ok_or(LucyError::ArithmeticOverflow)?;
            let reached_now = lhs >= rhs;

            if reached_now {
                if !prev_rewarded {
                    newly_reached_percents.push(pct);
                    (
                        true,
                        true,
                        true,
                        Some(prev_first.unwrap_or(now_ms)),
                        Some(now_ms),
                    )
                } else {
                    let updated_last = if !prev_currently {
                        Some(now_ms)
                    } else {
                        prev_last.or(Some(now_ms))
                    };
                    (true, false, true, prev_first.or(Some(now_ms)), updated_last)
                }
            } else {
                (false, false, prev_rewarded, prev_first, prev_last)
            }
        };

        if currently_reached {
            active_reached_percents.push(pct);
        }

        deltas.push(GoalMilestoneDelta {
            percent: pct,
            idempotency_key: milestone_idempotency_key(clean_goal_id, pct),
            currently_reached,
            newly_reached,
            reward_granted,
            first_reached_at_ms,
            last_reached_at_ms,
        });
    }

    Ok(GoalMilestonePlan {
        milestones: deltas,
        newly_reached_percents,
        active_reached_percents,
        summary,
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::ledger::GoalEntryKind;

    fn sample_goal(target_minor: i64, archived_at_ms: Option<i64>) -> GoalState {
        GoalState {
            id: "goal-m1".to_string(),
            name: "Laptop".to_string(),
            target_minor,
            currency: "USD".to_string(),
            archived_at_ms,
            reward_granted: false,
        }
    }

    fn contrib(id: &str, amount_minor: i64, ts: i64) -> GoalEntry {
        GoalEntry {
            id: id.to_string(),
            goal_id: "goal-m1".to_string(),
            kind: GoalEntryKind::Contribution,
            amount_minor,
            note: None,
            occurred_at_ms: ts,
            deleted: false,
        }
    }

    fn withdraw(id: &str, amount_minor: i64, ts: i64) -> GoalEntry {
        GoalEntry {
            id: id.to_string(),
            goal_id: "goal-m1".to_string(),
            kind: GoalEntryKind::Withdrawal,
            amount_minor,
            note: None,
            occurred_at_ms: ts,
            deleted: false,
        }
    }

    fn to_states(deltas: &[GoalMilestoneDelta]) -> Vec<GoalMilestoneState> {
        deltas
            .iter()
            .map(|d| GoalMilestoneState {
                percent: d.percent,
                currently_reached: d.currently_reached,
                reward_granted: d.reward_granted,
                first_reached_at_ms: d.first_reached_at_ms,
                last_reached_at_ms: d.last_reached_at_ms,
            })
            .collect()
    }

    #[test]
    fn exact_integer_threshold_boundaries_and_multi_jump() {
        // Target = $100.01 (10_001 minor units). 25% of 10_001 = 2_500.25 -> 2_500 must NOT reach 25%, 2_501 MUST reach 25%.
        let goal = sample_goal(10_001, None);
        let below =
            evaluate_goal_milestones(&goal, &[contrib("c1", 2_500, 100)], &[], 100).unwrap();
        assert!(below.newly_reached_percents.is_empty());
        assert!(!below.milestones[0].currently_reached);

        let exact = evaluate_goal_milestones(
            &goal,
            &[contrib("c1", 2_500, 100), contrib("c2", 1, 200)],
            &to_states(&below.milestones),
            200,
        )
        .unwrap();
        assert_eq!(exact.newly_reached_percents, vec![25]);
        assert!(exact.milestones[0].reward_granted);

        // Single jump from 25% to 100% triggers [50, 75, 100] in ascending order
        let jump = evaluate_goal_milestones(
            &goal,
            &[
                contrib("c1", 2_500, 100),
                contrib("c2", 1, 200),
                contrib("c3", 7_500, 300),
            ],
            &to_states(&exact.milestones),
            300,
        )
        .unwrap();
        assert_eq!(jump.newly_reached_percents, vec![50, 75, 100]);
        assert_eq!(jump.active_reached_percents, vec![25, 50, 75, 100]);
        assert_eq!(
            jump.milestones[3].idempotency_key,
            "goal_milestone:goal-m1:100"
        );
    }

    #[test]
    fn withdrawal_clears_currently_reached_without_revoking_reward_or_regranting() {
        let goal = sample_goal(10_000, None);
        let p1 = evaluate_goal_milestones(&goal, &[contrib("c1", 8_000, 100)], &[], 100).unwrap();
        assert_eq!(p1.newly_reached_percents, vec![25, 50, 75]);

        // Withdraw $40 -> balance $40 (40%). 50% and 75% lose currently_reached, keep reward_granted = true
        let p2 = evaluate_goal_milestones(
            &goal,
            &[contrib("c1", 8_000, 100), withdraw("w1", 4_000, 200)],
            &to_states(&p1.milestones),
            200,
        )
        .unwrap();
        assert!(p2.newly_reached_percents.is_empty());
        assert_eq!(p2.active_reached_percents, vec![25]);
        assert!(!p2.milestones[1].currently_reached);
        assert!(p2.milestones[1].reward_granted);
        assert_eq!(p2.milestones[1].first_reached_at_ms, Some(100));

        // Deposit $60 -> balance $100 (100%). Only 100% is newly_reached; 50 & 75 are NOT re-granted!
        let p3 = evaluate_goal_milestones(
            &goal,
            &[
                contrib("c1", 8_000, 100),
                withdraw("w1", 4_000, 200),
                contrib("c2", 6_000, 300),
            ],
            &to_states(&p2.milestones),
            300,
        )
        .unwrap();
        assert_eq!(p3.newly_reached_percents, vec![100]);
        assert_eq!(p3.active_reached_percents, vec![25, 50, 75, 100]);
        assert_eq!(p3.milestones[1].first_reached_at_ms, Some(100));
        assert_eq!(p3.milestones[1].last_reached_at_ms, Some(300));
    }

    #[test]
    fn archived_goal_never_triggers_milestones() {
        let archived_goal = sample_goal(10_000, Some(999));
        let plan =
            evaluate_goal_milestones(&archived_goal, &[contrib("c1", 10_000, 100)], &[], 500)
                .unwrap();
        assert!(plan.newly_reached_percents.is_empty());
        assert!(plan.active_reached_percents.is_empty());
    }
}
