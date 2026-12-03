use lucy_core::errors::LucyError;
use lucy_core::ledger::{
    plan_contribution, plan_delete_entry, plan_edit_entry, plan_withdrawal, summarize_goal,
    validate_goal_inputs, GoalEntryKind, GoalState, GoalStatus,
};
use lucy_core::money::{
    checked_add, checked_sub, currency_exponent, format_plain_decimal, parse_money,
    parse_positive_money, sum_money, supported_currencies, Money, MAX_MONEY_MINOR,
};
use lucy_core::savings::{
    calculate_financial_overview, summarize_overall_savings, GoalWithEntries, SavingsModel,
};
use lucy_core::txn::{
    aggregate_by_category, aggregate_by_day, calculate_transaction_totals, validate_transaction,
    TransactionDraft, TransactionKind,
};

#[test]
fn currency_precision_and_formatting_across_all_50_currencies() {
    let currencies = supported_currencies();
    assert_eq!(currencies.len(), 50);

    for c in &currencies {
        match c.exponent {
            0 => {
                assert_eq!(currency_exponent(&c.code).unwrap(), 0);
                let parsed = parse_positive_money("12345", &c.code).unwrap();
                assert_eq!(parsed.minor, 12345);
                assert_eq!(format_plain_decimal(&parsed).unwrap(), "12345");
                assert!(matches!(
                    parse_positive_money("12.34", &c.code),
                    Err(LucyError::TooManyDecimalPlaces {
                        max_decimals: 0,
                        ..
                    })
                ));
            }
            3 => {
                assert_eq!(currency_exponent(&c.code).unwrap(), 3);
                let parsed = parse_positive_money("12.345", &c.code).unwrap();
                assert_eq!(parsed.minor, 12345);
                assert_eq!(format_plain_decimal(&parsed).unwrap(), "12.345");
                assert!(matches!(
                    parse_positive_money("12.3456", &c.code),
                    Err(LucyError::TooManyDecimalPlaces {
                        max_decimals: 3,
                        ..
                    })
                ));
            }
            _ => {
                assert_eq!(currency_exponent(&c.code).unwrap(), 2);
                let parsed = parse_positive_money("12.34", &c.code).unwrap();
                assert_eq!(parsed.minor, 1234);
                assert_eq!(format_plain_decimal(&parsed).unwrap(), "12.34");
                assert!(matches!(
                    parse_positive_money("12.345", &c.code),
                    Err(LucyError::TooManyDecimalPlaces {
                        max_decimals: 2,
                        ..
                    })
                ));
            }
        }
    }

    let fx = lucy_core::fx::convert_money_with_rate("100.00", "USD", "KWD", "0.3065").unwrap();
    assert_eq!(fx.target_amount.minor, 30_650);
    assert_eq!(fx.target_plain_decimal, "30.650");
    assert_eq!(
        lucy_core::fx::derive_cross_rate_decimal("0.80", "1.60").unwrap(),
        "2"
    );
}

#[test]
fn boundary_zero_negative_and_max_money_values() {
    assert_eq!(parse_money("0", "USD").unwrap().minor, 0);
    assert_eq!(parse_money("-0.00", "USD").unwrap().minor, 0);
    assert_eq!(
        parse_positive_money("0", "USD"),
        Err(LucyError::NonPositiveAmount)
    );
    assert_eq!(
        parse_positive_money("-0.01", "USD"),
        Err(LucyError::NegativeAmountNotAllowed)
    );

    let max = Money::new(MAX_MONEY_MINOR, "USD").unwrap();
    let min = Money::new(-MAX_MONEY_MINOR, "USD").unwrap();
    assert_eq!(checked_add(&max, &min).unwrap().minor, 0);
    assert!(matches!(
        checked_sub(&min, &Money::new(1, "USD").unwrap()),
        Err(LucyError::AmountOutOfBounds { .. })
    ));
    assert!(matches!(
        sum_money(&[max.clone(), max], "USD"),
        Err(LucyError::AmountOutOfBounds { .. })
    ));
}

#[test]
fn end_to_end_savings_goal_and_transaction_workflow_invariants() {
    let (goal_id, goal_name, target) =
        validate_goal_inputs("goal-emergency", "  Emergency Fund ", "1000.00", "USD").unwrap();
    let mut goal = GoalState {
        id: goal_id,
        name: goal_name,
        target_minor: target.minor,
        currency: target.currency,
        archived_at_ms: None,
        reward_granted: false,
    };

    // Initial summary
    let s0 = summarize_goal(&goal, &[]).unwrap();
    assert_eq!(s0.balance_minor, 0);
    assert_eq!(s0.remaining_minor, 100_000);
    assert_eq!(s0.progress_percent, 0);
    assert_eq!(s0.status, GoalStatus::Active);

    // Invalid contribution must fail cleanly
    assert_eq!(
        plan_contribution(&goal, &[], "e0", "0.00", None, 100),
        Err(LucyError::NonPositiveAmount)
    );

    // Valid contributions reach target and mark completed_now once
    let p1 = plan_contribution(&goal, &[], "e1", "600.00", Some("Bonus".into()), 100).unwrap();
    assert!(!p1.completed_now);
    assert_eq!(p1.summary.progress_percent, 60);

    let p2 = plan_contribution(&goal, &p1.updated_entries, "e2", "450.00", None, 200).unwrap();
    assert!(p2.completed_now);
    assert_eq!(p2.summary.status, GoalStatus::Completed);
    assert_eq!(p2.summary.progress_percent, 100);
    assert!(p2.summary.is_overfunded);
    assert_eq!(p2.summary.overfunded_minor, 5_000);
    goal.reward_granted = true;

    // Duplicate entry id rejected
    assert!(matches!(
        plan_contribution(&goal, &p2.updated_entries, "e2", "10.00", None, 250),
        Err(LucyError::DuplicateEntryId { .. })
    ));

    // Withdrawal drops below target -> back to Active, reward stays granted
    let p3 = plan_withdrawal(&goal, &p2.updated_entries, "e3", "200.00", None, 300).unwrap();
    assert_eq!(p3.summary.balance_minor, 85_000);
    assert_eq!(p3.summary.status, GoalStatus::Active);

    // Edit e1 down to $200 would break balance at e3? At t=100 (+200), t=200 (+450 -> 650), t=300 (-200 -> 450) -> valid!
    let p4 = plan_edit_entry(
        &goal,
        &p3.updated_entries,
        "e1",
        "200.00",
        Some("Adjusted".into()),
    )
    .unwrap();
    assert_eq!(p4.summary.balance_minor, 45_000);

    // Delete e2 ($450) after e1=$200 and e3=-$200 -> valid (0 at t=300), then deleting e1 MUST fail (-200 at t=300)!
    let p5 = plan_delete_entry(&goal, &p4.updated_entries, "e2").unwrap();
    assert_eq!(p5.summary.balance_minor, 0);
    assert!(matches!(
        plan_delete_entry(&goal, &p5.updated_entries, "e1"),
        Err(LucyError::NegativeRunningBalance {
            balance_after_minor: -20_000,
            ..
        })
    ));

    // Cross-goal & transaction overview
    let txns = vec![
        validate_transaction(&TransactionDraft {
            id: "t1".into(),
            kind: TransactionKind::Income,
            amount_input: "3000.00".into(),
            currency: "USD".into(),
            category_id: Some("salary".into()),
            description: "Monthly salary".into(),
            notes: None,
            local_date: "2026-11-01".into(),
            timezone_id: "UTC".into(),
            created_at_ms: 1,
        })
        .unwrap(),
        validate_transaction(&TransactionDraft {
            id: "t2".into(),
            kind: TransactionKind::Expense,
            amount_input: "1200.00".into(),
            currency: "USD".into(),
            category_id: Some("rent".into()),
            description: "Rent".into(),
            notes: None,
            local_date: "2026-11-02".into(),
            timezone_id: "UTC".into(),
            created_at_ms: 2,
        })
        .unwrap(),
    ];

    let txn_totals = calculate_transaction_totals(&txns, "USD").unwrap();
    let cats = aggregate_by_category(&txns, TransactionKind::Expense, "USD").unwrap();
    let days = aggregate_by_day(&txns, "USD").unwrap();
    assert_eq!(cats.len(), 1);
    assert_eq!(days.len(), 2);

    let savings_summary = summarize_overall_savings(
        &[GoalWithEntries {
            goal,
            entries: p4.updated_entries,
        }],
        "USD",
    )
    .unwrap();
    assert_eq!(savings_summary.total_saved_active_minor, 45_000);

    let overview = calculate_financial_overview(
        &txn_totals,
        &savings_summary,
        SavingsModel::TransferFromSpendable,
    )
    .unwrap();
    assert_eq!(overview.spendable_balance_minor, 135_000); // $3000 - $1200 - $450 = $1350
    assert_eq!(overview.savings_rate_bps, 1_500); // $450 / $3000 = 15.00%

    // Sanity check: entries count unchanged on non-deleted items
    assert_eq!(
        p5.updated_entries
            .iter()
            .filter(|e| !e.deleted && e.kind == GoalEntryKind::Contribution)
            .count(),
        1
    );
}
