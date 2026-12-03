#![forbid(unsafe_code)]

pub mod achieve;
pub mod collections;
pub mod date;
pub mod errors;
pub mod ffi;
pub mod fx;
pub mod ledger;
pub mod levels;
pub mod milestones;
pub mod missions;
pub mod money;
pub mod rewards;
pub mod savings;
pub mod shop;
pub mod streak;
pub mod txn;

uniffi::setup_scaffolding!();

#[cfg(test)]
mod invariant_tests {
    use crate::errors::LucyError;
    use crate::ledger::{
        plan_contribution, plan_delete_entry, plan_edit_entry, plan_withdrawal, summarize_goal,
        validate_goal_inputs, GoalEntryKind, GoalState, GoalStatus,
    };
    use crate::money::{format_plain_decimal, parse_positive_money, MAX_MONEY_MINOR};
    use crate::txn::{
        calculate_transaction_totals, validate_transaction, TransactionDraft, TransactionKind,
    };

    #[test]
    fn invariant_balance_always_equals_contributions_minus_withdrawals() {
        let (_, _, target) = validate_goal_inputs("g-inv", "House", "5000.00", "ZAR").unwrap();
        let goal = GoalState {
            id: "g-inv".to_string(),
            name: "House".to_string(),
            target_minor: target.minor,
            currency: target.currency,
            archived_at_ms: None,
            reward_granted: false,
        };

        let mut entries = Vec::new();
        for i in 1..=20 {
            let plan =
                plan_contribution(&goal, &entries, &format!("c-{i}"), "150.25", None, i * 1000)
                    .unwrap();
            entries = plan.updated_entries;
        }
        for i in 1..=5 {
            let plan = plan_withdrawal(
                &goal,
                &entries,
                &format!("w-{i}"),
                "50.10",
                None,
                50_000 + i * 1000,
            )
            .unwrap();
            entries = plan.updated_entries;
        }

        let summary = summarize_goal(&goal, &entries).unwrap();
        let expected_contrib: i64 = entries
            .iter()
            .filter(|e| !e.deleted && e.kind == GoalEntryKind::Contribution)
            .map(|e| e.amount_minor)
            .sum();
        let expected_withdraw: i64 = entries
            .iter()
            .filter(|e| !e.deleted && e.kind == GoalEntryKind::Withdrawal)
            .map(|e| e.amount_minor)
            .sum();

        assert_eq!(summary.balance_minor, expected_contrib - expected_withdraw);
        assert_eq!(summary.balance_minor, 275_450); // R2,754.50
        assert_eq!(summary.status, GoalStatus::Active);
    }

    #[test]
    fn invariant_invalid_operations_never_mutate_or_bypass_bounds() {
        let max_jpy = parse_positive_money("999999999999999", "JPY").unwrap();
        assert_eq!(max_jpy.minor, MAX_MONEY_MINOR);
        assert_eq!(format_plain_decimal(&max_jpy).unwrap(), "999999999999999");

        // Zero-decimal currency rejects fractional input
        assert!(matches!(
            parse_positive_money("100.00", "JPY"),
            Err(LucyError::TooManyDecimalPlaces { .. })
        ));

        // Transaction editing/deleting consistency: updating a set changes derived totals exactly
        let t1 = validate_transaction(&TransactionDraft {
            id: "t1".to_string(),
            kind: TransactionKind::Income,
            amount_input: "1000".to_string(),
            currency: "JPY".to_string(),
            category_id: Some("salary".to_string()),
            description: "Pay".to_string(),
            notes: None,
            local_date: "2026-11-29".to_string(),
            timezone_id: "Asia/Tokyo".to_string(),
            created_at_ms: 1,
        })
        .unwrap();
        let t2 = validate_transaction(&TransactionDraft {
            id: "t2".to_string(),
            kind: TransactionKind::Expense,
            amount_input: "250".to_string(),
            currency: "JPY".to_string(),
            category_id: Some("food".to_string()),
            description: "Ramen".to_string(),
            notes: None,
            local_date: "2026-11-29".to_string(),
            timezone_id: "Asia/Tokyo".to_string(),
            created_at_ms: 2,
        })
        .unwrap();

        let before = calculate_transaction_totals(&[t1.clone(), t2], "JPY").unwrap();
        assert_eq!(before.net_balance_minor, 750);

        // Delete t2 -> net balance must reflect removal
        let after_delete = calculate_transaction_totals(&[t1], "JPY").unwrap();
        assert_eq!(after_delete.net_balance_minor, 1000);
    }

    #[test]
    fn invariant_edit_and_delete_preserve_historical_non_negativity() {
        let goal = GoalState {
            id: "g".to_string(),
            name: "Car".to_string(),
            target_minor: 10_000,
            currency: "USD".to_string(),
            archived_at_ms: None,
            reward_granted: false,
        };
        let p1 = plan_contribution(&goal, &[], "c1", "50.00", None, 10).unwrap();
        let p2 = plan_withdrawal(&goal, &p1.updated_entries, "w1", "50.00", None, 20).unwrap();
        assert_eq!(p2.summary.balance_minor, 0);

        assert!(matches!(
            plan_delete_entry(&goal, &p2.updated_entries, "c1"),
            Err(LucyError::NegativeRunningBalance { .. })
        ));
        assert!(matches!(
            plan_edit_entry(&goal, &p2.updated_entries, "c1", "49.99", None),
            Err(LucyError::NegativeRunningBalance { .. })
        ));
    }
}
