use std::collections::HashSet;

use crate::errors::LucyError;
use crate::money::{
    currency_info, ensure_within_bounds, parse_positive_money, Money, MAX_MONEY_MINOR,
};

const MAX_GOAL_NAME_LEN: usize = 80;
const MAX_NOTE_LEN: usize = 500;

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum GoalEntryKind {
    Contribution,
    Withdrawal,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum GoalStatus {
    Active,
    Completed,
    Archived,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct GoalState {
    pub id: String,
    pub name: String,
    pub target_minor: i64,
    pub currency: String,
    pub archived_at_ms: Option<i64>,
    pub reward_granted: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct GoalEntry {
    pub id: String,
    pub goal_id: String,
    pub kind: GoalEntryKind,
    pub amount_minor: i64,
    pub note: Option<String>,
    pub occurred_at_ms: i64,
    pub deleted: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct GoalSummary {
    pub balance_minor: i64,
    pub target_minor: i64,
    pub remaining_minor: i64,
    pub progress_percent: u8,
    pub progress_bps: u32,
    pub status: GoalStatus,
    pub is_overfunded: bool,
    pub overfunded_minor: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct GoalMutationPlan {
    pub updated_entries: Vec<GoalEntry>,
    pub summary: GoalSummary,
    pub completed_now: bool,
}

/// Validates goal creation/edit fields and returns the exact target `Money`.
pub fn validate_goal_inputs(
    id: &str,
    name: &str,
    target_input: &str,
    currency: &str,
) -> Result<(String, String, Money), LucyError> {
    let trimmed_id = id.trim().to_string();
    if trimmed_id.is_empty() {
        return Err(LucyError::EmptyField {
            field: "id".to_string(),
        });
    }
    let trimmed_name = name.trim().to_string();
    if trimmed_name.is_empty() {
        return Err(LucyError::EmptyField {
            field: "name".to_string(),
        });
    }
    if trimmed_name.chars().count() > MAX_GOAL_NAME_LEN {
        return Err(LucyError::FieldTooLong {
            field: "name".to_string(),
            max_len: MAX_GOAL_NAME_LEN as u32,
        });
    }
    let target = parse_positive_money(target_input, currency).map_err(|err| match err {
        LucyError::NonPositiveAmount | LucyError::NegativeAmountNotAllowed => {
            LucyError::InvalidTargetAmount
        }
        other => other,
    })?;
    Ok((trimmed_id, trimmed_name, target))
}

/// Validates chronological running balance across all non-deleted entries for a goal.
/// Fixes AUD-17: ensures no edit or deletion can leave a negative balance at any historical step.
pub fn validate_running_balance(goal_id: &str, entries: &[GoalEntry]) -> Result<i64, LucyError> {
    let mut seen_ids = HashSet::with_capacity(entries.len());
    let mut active: Vec<&GoalEntry> = Vec::with_capacity(entries.len());

    for entry in entries {
        if entry.goal_id != goal_id {
            return Err(LucyError::InvalidGoalIdMismatch {
                expected_goal_id: goal_id.to_string(),
                actual_goal_id: entry.goal_id.clone(),
            });
        }
        if entry.id.trim().is_empty() {
            return Err(LucyError::EmptyField {
                field: "entry.id".to_string(),
            });
        }
        if !seen_ids.insert(entry.id.clone()) {
            return Err(LucyError::DuplicateEntryId {
                entry_id: entry.id.clone(),
            });
        }
        ensure_within_bounds(entry.amount_minor)?;
        if entry.amount_minor <= 0 {
            return Err(LucyError::NonPositiveAmount);
        }
        if !entry.deleted {
            active.push(entry);
        }
    }

    active.sort_by(|a, b| {
        a.occurred_at_ms
            .cmp(&b.occurred_at_ms)
            .then_with(|| a.id.cmp(&b.id))
    });

    let mut running: i128 = 0;
    for entry in active {
        match entry.kind {
            GoalEntryKind::Contribution => {
                running = running
                    .checked_add(i128::from(entry.amount_minor))
                    .ok_or(LucyError::ArithmeticOverflow)?;
            }
            GoalEntryKind::Withdrawal => {
                running = running
                    .checked_sub(i128::from(entry.amount_minor))
                    .ok_or(LucyError::ArithmeticOverflow)?;
            }
        }
        if running < 0 {
            let bal = i64::try_from(running).unwrap_or(i64::MIN);
            return Err(LucyError::NegativeRunningBalance {
                entry_id: entry.id.clone(),
                balance_after_minor: bal,
            });
        }
        if running > i128::from(MAX_MONEY_MINOR) {
            return Err(LucyError::AmountOutOfBounds {
                max_minor: MAX_MONEY_MINOR,
            });
        }
    }

    i64::try_from(running).map_err(|_| LucyError::AmountOutOfBounds {
        max_minor: MAX_MONEY_MINOR,
    })
}

/// Computes derived `GoalSummary` from the ledger entries (fixes AUD-13 & AUD-14).
pub fn summarize_goal(goal: &GoalState, entries: &[GoalEntry]) -> Result<GoalSummary, LucyError> {
    currency_info(&goal.currency)?;
    ensure_within_bounds(goal.target_minor)?;
    if goal.target_minor <= 0 {
        return Err(LucyError::InvalidTargetAmount);
    }

    let balance_minor = validate_running_balance(&goal.id, entries)?;
    let remaining_minor = (goal.target_minor - balance_minor).max(0);
    let is_overfunded = balance_minor > goal.target_minor;
    let overfunded_minor = (balance_minor - goal.target_minor).max(0);

    // Exact integer basis points clamped to [0, 10_000] (no floating-point arithmetic).
    let raw_bps = (i128::from(balance_minor) * 10_000) / i128::from(goal.target_minor);
    let progress_bps = raw_bps.clamp(0, 10_000) as u32;
    let progress_percent = (progress_bps / 100) as u8;

    let status = if goal.archived_at_ms.is_some() {
        GoalStatus::Archived
    } else if balance_minor >= goal.target_minor {
        GoalStatus::Completed
    } else {
        GoalStatus::Active
    };

    Ok(GoalSummary {
        balance_minor,
        target_minor: goal.target_minor,
        remaining_minor,
        progress_percent,
        progress_bps,
        status,
        is_overfunded,
        overfunded_minor,
    })
}

/// Plans a validated contribution to an active/completed non-archived goal.
pub fn plan_contribution(
    goal: &GoalState,
    entries: &[GoalEntry],
    entry_id: &str,
    amount_input: &str,
    note: Option<String>,
    occurred_at_ms: i64,
) -> Result<GoalMutationPlan, LucyError> {
    if goal.archived_at_ms.is_some() {
        return Err(LucyError::GoalArchived);
    }
    let clean_entry_id = clean_non_empty_id(entry_id, "entry_id")?;
    let previous = summarize_goal(goal, entries)?;
    let amount = parse_positive_money(amount_input, &goal.currency)?;
    let clean_note = normalize_note(note)?;

    let new_entry = GoalEntry {
        id: clean_entry_id,
        goal_id: goal.id.clone(),
        kind: GoalEntryKind::Contribution,
        amount_minor: amount.minor,
        note: clean_note,
        occurred_at_ms,
        deleted: false,
    };

    let mut updated = entries.to_vec();
    updated.push(new_entry);
    let summary = summarize_goal(goal, &updated)?;
    let completed_now = previous.balance_minor < goal.target_minor
        && summary.balance_minor >= goal.target_minor
        && !goal.reward_granted;

    Ok(GoalMutationPlan {
        updated_entries: updated,
        summary,
        completed_now,
    })
}

/// Plans a validated withdrawal from a non-archived goal, ensuring balance never drops below zero.
pub fn plan_withdrawal(
    goal: &GoalState,
    entries: &[GoalEntry],
    entry_id: &str,
    amount_input: &str,
    note: Option<String>,
    occurred_at_ms: i64,
) -> Result<GoalMutationPlan, LucyError> {
    if goal.archived_at_ms.is_some() {
        return Err(LucyError::GoalArchived);
    }
    let clean_entry_id = clean_non_empty_id(entry_id, "entry_id")?;
    let previous = summarize_goal(goal, entries)?;
    let amount = parse_positive_money(amount_input, &goal.currency)?;
    if amount.minor > previous.balance_minor {
        return Err(LucyError::InsufficientGoalBalance {
            available_minor: previous.balance_minor,
            requested_minor: amount.minor,
        });
    }
    let clean_note = normalize_note(note)?;

    let new_entry = GoalEntry {
        id: clean_entry_id,
        goal_id: goal.id.clone(),
        kind: GoalEntryKind::Withdrawal,
        amount_minor: amount.minor,
        note: clean_note,
        occurred_at_ms,
        deleted: false,
    };

    let mut updated = entries.to_vec();
    updated.push(new_entry);
    let summary = summarize_goal(goal, &updated)?;

    Ok(GoalMutationPlan {
        updated_entries: updated,
        summary,
        completed_now: false,
    })
}

/// Plans editing an existing ledger entry while preserving non-negative running balance across history.
pub fn plan_edit_entry(
    goal: &GoalState,
    entries: &[GoalEntry],
    entry_id: &str,
    new_amount_input: &str,
    new_note: Option<String>,
) -> Result<GoalMutationPlan, LucyError> {
    if goal.archived_at_ms.is_some() {
        return Err(LucyError::GoalArchived);
    }
    let clean_entry_id = clean_non_empty_id(entry_id, "entry_id")?;
    let previous = summarize_goal(goal, entries)?;
    let new_amount = parse_positive_money(new_amount_input, &goal.currency)?;
    let clean_note = normalize_note(new_note)?;

    let mut updated = entries.to_vec();
    let target = updated
        .iter_mut()
        .find(|e| e.id == clean_entry_id && !e.deleted)
        .ok_or(LucyError::EntryNotFound {
            entry_id: clean_entry_id,
        })?;
    target.amount_minor = new_amount.minor;
    target.note = clean_note;

    let summary = summarize_goal(goal, &updated)?;
    let completed_now = previous.balance_minor < goal.target_minor
        && summary.balance_minor >= goal.target_minor
        && !goal.reward_granted;

    Ok(GoalMutationPlan {
        updated_entries: updated,
        summary,
        completed_now,
    })
}

/// Plans soft-deleting a ledger entry while preserving non-negative running balance across history.
pub fn plan_delete_entry(
    goal: &GoalState,
    entries: &[GoalEntry],
    entry_id: &str,
) -> Result<GoalMutationPlan, LucyError> {
    if goal.archived_at_ms.is_some() {
        return Err(LucyError::GoalArchived);
    }
    let clean_entry_id = clean_non_empty_id(entry_id, "entry_id")?;
    summarize_goal(goal, entries)?;

    let mut updated = entries.to_vec();
    let target = updated
        .iter_mut()
        .find(|e| e.id == clean_entry_id && !e.deleted)
        .ok_or(LucyError::EntryNotFound {
            entry_id: clean_entry_id,
        })?;
    target.deleted = true;

    let summary = summarize_goal(goal, &updated)?;
    Ok(GoalMutationPlan {
        updated_entries: updated,
        summary,
        completed_now: false,
    })
}

fn clean_non_empty_id(value: &str, field: &str) -> Result<String, LucyError> {
    let trimmed = value.trim().to_string();
    if trimmed.is_empty() {
        return Err(LucyError::EmptyField {
            field: field.to_string(),
        });
    }
    Ok(trimmed)
}

fn normalize_note(note: Option<String>) -> Result<Option<String>, LucyError> {
    let clean = note.map(|n| n.trim().to_string()).filter(|n| !n.is_empty());
    match clean.as_deref() {
        Some(text) if text.chars().count() > MAX_NOTE_LEN => {
            return Err(LucyError::FieldTooLong {
                field: "note".to_string(),
                max_len: MAX_NOTE_LEN as u32,
            });
        }
        _ => {}
    }
    Ok(clean)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn test_goal(target_minor: i64) -> GoalState {
        GoalState {
            id: "goal-1".to_string(),
            name: "Emergency Fund".to_string(),
            target_minor,
            currency: "USD".to_string(),
            archived_at_ms: None,
            reward_granted: false,
        }
    }

    #[test]
    fn goal_lifecycle_contribute_complete_overfund_and_withdraw() {
        let mut goal = test_goal(10_000); // $100.00
        let mut entries = Vec::new();

        // Contribute $60.00
        let p1 = plan_contribution(
            &goal,
            &entries,
            "e-1",
            "60.00",
            Some(" Paycheck ".to_string()),
            1000,
        )
        .unwrap();
        assert!(!p1.completed_now);
        assert_eq!(p1.summary.balance_minor, 6_000);
        assert_eq!(p1.summary.remaining_minor, 4_000);
        assert_eq!(p1.summary.progress_percent, 60);
        assert_eq!(p1.summary.status, GoalStatus::Active);
        assert_eq!(p1.updated_entries[0].note.as_deref(), Some("Paycheck"));
        entries = p1.updated_entries;

        // Contribute $50.00 -> completes and overfunds ($110.00 of $100.00)
        let p2 = plan_contribution(&goal, &entries, "e-2", "50.00", None, 2000).unwrap();
        assert!(p2.completed_now);
        assert_eq!(p2.summary.balance_minor, 11_000);
        assert_eq!(p2.summary.remaining_minor, 0);
        assert_eq!(p2.summary.progress_percent, 100);
        assert!(p2.summary.is_overfunded);
        assert_eq!(p2.summary.overfunded_minor, 1_000);
        assert_eq!(p2.summary.status, GoalStatus::Completed);
        entries = p2.updated_entries;
        goal.reward_granted = true;

        // Withdraw $20.00 -> returns to Active ($90.00)
        let p3 = plan_withdrawal(&goal, &entries, "e-3", "20.00", None, 3000).unwrap();
        assert!(!p3.completed_now);
        assert_eq!(p3.summary.balance_minor, 9_000);
        assert_eq!(p3.summary.remaining_minor, 1_000);
        assert_eq!(p3.summary.status, GoalStatus::Active);
        entries = p3.updated_entries;

        // Re-completing does NOT trigger completion reward twice
        let p4 = plan_contribution(&goal, &entries, "e-4", "10.00", None, 4000).unwrap();
        assert!(!p4.completed_now);
        assert_eq!(p4.summary.status, GoalStatus::Completed);
    }

    #[test]
    fn prevents_duplicate_entry_id_and_excess_withdrawal() {
        let goal = test_goal(5_000);
        let p1 = plan_contribution(&goal, &[], "e-1", "25.00", None, 1000).unwrap();

        assert!(matches!(
            plan_contribution(&goal, &p1.updated_entries, "e-1", "10.00", None, 2000),
            Err(LucyError::DuplicateEntryId { .. })
        ));

        assert!(matches!(
            plan_withdrawal(&goal, &p1.updated_entries, "e-2", "30.00", None, 2000),
            Err(LucyError::InsufficientGoalBalance {
                available_minor: 2_500,
                requested_minor: 3_000
            })
        ));
    }

    #[test]
    fn rejects_edit_or_delete_that_breaks_chronological_non_negative_balance() {
        let goal = test_goal(10_000);
        let p1 = plan_contribution(&goal, &[], "c-1", "50.00", None, 1000).unwrap();
        let p2 = plan_withdrawal(&goal, &p1.updated_entries, "w-1", "40.00", None, 2000).unwrap();
        let p3 = plan_contribution(&goal, &p2.updated_entries, "c-2", "50.00", None, 3000).unwrap();
        // Ending balance is 60.00, BUT deleting c-1 would make balance -40.00 at t=2000!
        assert!(matches!(
            plan_delete_entry(&goal, &p3.updated_entries, "c-1"),
            Err(LucyError::NegativeRunningBalance {
                balance_after_minor: -4_000,
                ..
            })
        ));
        // Editing c-1 down to $30.00 would also fail at t=2000 (-10.00)
        assert!(matches!(
            plan_edit_entry(&goal, &p3.updated_entries, "c-1", "30.00", None),
            Err(LucyError::NegativeRunningBalance {
                balance_after_minor: -1_000,
                ..
            })
        ));
        // Editing c-1 down to $40.00 leaves 0.00 at t=2000 and 50.00 at end -> allowed!
        let p4 = plan_edit_entry(&goal, &p3.updated_entries, "c-1", "40.00", None).unwrap();
        assert_eq!(p4.summary.balance_minor, 5_000);
    }

    #[test]
    fn archived_goals_reject_all_ledger_mutations_and_target_edit_rederives_status() {
        let mut goal = test_goal(5_000);
        let p1 = plan_contribution(&goal, &[], "c-1", "50.00", None, 1000).unwrap();
        assert_eq!(p1.summary.status, GoalStatus::Completed);

        // Raising target re-derives Active (AUD-14)
        goal.target_minor = 8_000;
        let raised = summarize_goal(&goal, &p1.updated_entries).unwrap();
        assert_eq!(raised.status, GoalStatus::Active);
        assert_eq!(raised.remaining_minor, 3_000);

        // Archiving blocks contributions/withdrawals (AUD-13)
        goal.archived_at_ms = Some(9999);
        assert_eq!(
            summarize_goal(&goal, &p1.updated_entries).unwrap().status,
            GoalStatus::Archived
        );
        assert_eq!(
            plan_contribution(&goal, &p1.updated_entries, "c-2", "10.00", None, 2000),
            Err(LucyError::GoalArchived)
        );
        assert_eq!(
            plan_withdrawal(&goal, &p1.updated_entries, "w-1", "10.00", None, 2000),
            Err(LucyError::GoalArchived)
        );
    }
}
