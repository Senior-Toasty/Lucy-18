use std::collections::HashSet;

use crate::errors::LucyError;
use crate::ledger::{summarize_goal, GoalEntry, GoalState, GoalStatus};
use crate::money::{currency_info, ensure_within_bounds, MAX_MONEY_MINOR};
use crate::txn::TransactionTotals;

/// Parameterizes Q4 / AUD-12 savings model pending owner confirmation.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum SavingsModel {
    /// Goal balances are virtual envelopes shown separately from spendable balance (`income - expense`).
    VirtualEnvelope,
    /// Net goal savings (`total_saved_active + total_saved_archived`) are deducted from spendable balance.
    TransferFromSpendable,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct GoalWithEntries {
    pub goal: GoalState,
    pub entries: Vec<GoalEntry>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct OverallSavingsSummary {
    pub currency: String,
    pub total_saved_active_minor: i64,
    pub total_saved_archived_minor: i64,
    pub total_target_active_minor: i64,
    pub active_goals_count: u32,
    pub completed_goals_count: u32,
    pub archived_goals_count: u32,
    pub overall_progress_bps: u32,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct FinancialOverview {
    pub currency: String,
    pub model: SavingsModel,
    pub total_income_minor: i64,
    pub total_expense_minor: i64,
    pub spendable_balance_minor: i64,
    pub total_saved_active_minor: i64,
    pub total_saved_archived_minor: i64,
    pub net_cashflow_minor: i64,
    pub savings_rate_bps: i32,
}

/// Computes overall savings totals across goals while keeping archived funds distinct from active goals.
pub fn summarize_overall_savings(
    goals: &[GoalWithEntries],
    currency: &str,
) -> Result<OverallSavingsSummary, LucyError> {
    let expected_currency = currency_info(currency)?.code;
    let mut seen_goal_ids = HashSet::with_capacity(goals.len());

    let mut active_saved: i128 = 0;
    let mut archived_saved: i128 = 0;
    let mut active_target: i128 = 0;
    let mut active_count: u32 = 0;
    let mut completed_count: u32 = 0;
    let mut archived_count: u32 = 0;

    for item in goals {
        if item.goal.id.trim().is_empty() {
            return Err(LucyError::EmptyField {
                field: "goal.id".to_string(),
            });
        }
        if !seen_goal_ids.insert(item.goal.id.clone()) {
            return Err(LucyError::DuplicateEntryId {
                entry_id: item.goal.id.clone(),
            });
        }
        let g_curr = currency_info(&item.goal.currency)?.code;
        if g_curr != expected_currency {
            return Err(LucyError::CurrencyMismatch {
                expected: expected_currency,
                actual: g_curr,
            });
        }

        let summary = summarize_goal(&item.goal, &item.entries)?;
        match summary.status {
            GoalStatus::Archived => {
                archived_saved = archived_saved
                    .checked_add(i128::from(summary.balance_minor))
                    .ok_or(LucyError::ArithmeticOverflow)?;
                archived_count += 1;
            }
            GoalStatus::Active | GoalStatus::Completed => {
                active_saved = active_saved
                    .checked_add(i128::from(summary.balance_minor))
                    .ok_or(LucyError::ArithmeticOverflow)?;
                active_target = active_target
                    .checked_add(i128::from(summary.target_minor))
                    .ok_or(LucyError::ArithmeticOverflow)?;
                if summary.status == GoalStatus::Completed {
                    completed_count += 1;
                } else {
                    active_count += 1;
                }
            }
        }
    }

    let overall_progress_bps = if active_target > 0 {
        ((active_saved * 10_000) / active_target).clamp(0, 10_000) as u32
    } else {
        0
    };

    Ok(OverallSavingsSummary {
        currency: expected_currency,
        total_saved_active_minor: bounded(active_saved)?,
        total_saved_archived_minor: bounded(archived_saved)?,
        total_target_active_minor: bounded(active_target)?,
        active_goals_count: active_count,
        completed_goals_count: completed_count,
        archived_goals_count: archived_count,
        overall_progress_bps,
    })
}

/// Combines transaction totals and savings totals according to the selected `SavingsModel`.
pub fn calculate_financial_overview(
    txn_totals: &TransactionTotals,
    savings: &OverallSavingsSummary,
    model: SavingsModel,
) -> Result<FinancialOverview, LucyError> {
    let txn_curr = currency_info(&txn_totals.currency)?.code;
    let sav_curr = currency_info(&savings.currency)?.code;
    if txn_curr != sav_curr {
        return Err(LucyError::CurrencyMismatch {
            expected: txn_curr,
            actual: sav_curr,
        });
    }

    let income = i128::from(txn_totals.income_minor);
    let expense = i128::from(txn_totals.expense_minor);
    let total_saved = i128::from(savings.total_saved_active_minor)
        .checked_add(i128::from(savings.total_saved_archived_minor))
        .ok_or(LucyError::ArithmeticOverflow)?;

    let net_cashflow = income - expense;
    let spendable = match model {
        SavingsModel::VirtualEnvelope => net_cashflow,
        SavingsModel::TransferFromSpendable => net_cashflow - total_saved,
    };

    // Savings rate in basis points (100% = 10_000 bps; can be negative when overspending).
    let savings_rate_bps = if income > 0 {
        let numerator = match model {
            SavingsModel::VirtualEnvelope => total_saved.max(net_cashflow),
            SavingsModel::TransferFromSpendable => total_saved,
        };
        let bps = (numerator * 10_000) / income;
        bps.clamp(-100_000, 100_000) as i32
    } else {
        0
    };

    Ok(FinancialOverview {
        currency: txn_curr,
        model,
        total_income_minor: txn_totals.income_minor,
        total_expense_minor: txn_totals.expense_minor,
        spendable_balance_minor: bounded(spendable)?,
        total_saved_active_minor: savings.total_saved_active_minor,
        total_saved_archived_minor: savings.total_saved_archived_minor,
        net_cashflow_minor: bounded(net_cashflow)?,
        savings_rate_bps,
    })
}

fn bounded(value: i128) -> Result<i64, LucyError> {
    let v = i64::try_from(value).map_err(|_| LucyError::AmountOutOfBounds {
        max_minor: MAX_MONEY_MINOR,
    })?;
    ensure_within_bounds(v)?;
    Ok(v)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::ledger::plan_contribution;

    #[test]
    fn separates_active_and_archived_goal_savings() {
        let g1 = GoalState {
            id: "g1".to_string(),
            name: "Laptop".to_string(),
            target_minor: 100_000,
            currency: "USD".to_string(),
            archived_at_ms: None,
            reward_granted: false,
        };
        let e1 = plan_contribution(&g1, &[], "c1", "500.00", None, 100)
            .unwrap()
            .updated_entries;

        let g2 = GoalState {
            id: "g2".to_string(),
            name: "Old Trip".to_string(),
            target_minor: 50_000,
            currency: "USD".to_string(),
            archived_at_ms: Some(200),
            reward_granted: false,
        };
        let e2 = vec![GoalEntry {
            id: "c2".to_string(),
            goal_id: "g2".to_string(),
            kind: crate::ledger::GoalEntryKind::Contribution,
            amount_minor: 20_000,
            note: None,
            occurred_at_ms: 50,
            deleted: false,
        }];

        let summary = summarize_overall_savings(
            &[
                GoalWithEntries {
                    goal: g1,
                    entries: e1,
                },
                GoalWithEntries {
                    goal: g2,
                    entries: e2,
                },
            ],
            "USD",
        )
        .unwrap();

        assert_eq!(summary.total_saved_active_minor, 50_000);
        assert_eq!(summary.total_saved_archived_minor, 20_000);
        assert_eq!(summary.active_goals_count, 1);
        assert_eq!(summary.archived_goals_count, 1);
        assert_eq!(summary.overall_progress_bps, 5_000); // 50.00%
    }

    #[test]
    fn computes_overview_for_both_savings_models() {
        let txns = TransactionTotals {
            currency: "USD".to_string(),
            income_minor: 200_000,  // $2,000
            expense_minor: 120_000, // $1,200
            net_balance_minor: 80_000,
            count: 10,
        };
        let sav = OverallSavingsSummary {
            currency: "USD".to_string(),
            total_saved_active_minor: 50_000, // $500
            total_saved_archived_minor: 0,
            total_target_active_minor: 100_000,
            active_goals_count: 1,
            completed_goals_count: 0,
            archived_goals_count: 0,
            overall_progress_bps: 5_000,
        };

        let env = calculate_financial_overview(&txns, &sav, SavingsModel::VirtualEnvelope).unwrap();
        assert_eq!(env.spendable_balance_minor, 80_000);
        assert_eq!(env.total_saved_active_minor, 50_000);

        let xfer =
            calculate_financial_overview(&txns, &sav, SavingsModel::TransferFromSpendable).unwrap();
        assert_eq!(xfer.spendable_balance_minor, 30_000); // $800 - $500
        assert_eq!(xfer.savings_rate_bps, 2_500); // 500 / 2000 = 25.00%
    }
}
