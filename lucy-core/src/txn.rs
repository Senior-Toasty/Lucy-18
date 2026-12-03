use std::collections::{BTreeMap, HashSet};

use crate::date::{parse_iso_date, validate_timezone_id};
use crate::errors::LucyError;
use crate::money::{
    currency_info, ensure_within_bounds, parse_positive_money, Money, MAX_MONEY_MINOR,
};

const MAX_DESCRIPTION_LEN: usize = 200;
const MAX_NOTES_LEN: usize = 1000;

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum TransactionKind {
    Income,
    Expense,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TransactionDraft {
    pub id: String,
    pub kind: TransactionKind,
    pub amount_input: String,
    pub currency: String,
    pub category_id: Option<String>,
    pub description: String,
    pub notes: Option<String>,
    pub local_date: String,
    pub timezone_id: String,
    pub created_at_ms: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TransactionRecord {
    pub id: String,
    pub kind: TransactionKind,
    pub amount: Money,
    pub category_id: Option<String>,
    pub description: String,
    pub notes: Option<String>,
    pub local_date: String,
    pub timezone_id: String,
    pub created_at_ms: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TransactionTotals {
    pub currency: String,
    pub income_minor: i64,
    pub expense_minor: i64,
    pub net_balance_minor: i64,
    pub count: u32,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CategoryTotal {
    pub category_id: Option<String>,
    pub total_minor: i64,
    pub count: u32,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DailySummary {
    pub local_date: String,
    pub income_minor: i64,
    pub expense_minor: i64,
    pub net_minor: i64,
}

/// Validates a transaction draft strictly before persistence (Invariants 1, 2, 7, 8).
pub fn validate_transaction(draft: &TransactionDraft) -> Result<TransactionRecord, LucyError> {
    let id = draft.id.trim().to_string();
    if id.is_empty() {
        return Err(LucyError::EmptyField {
            field: "id".to_string(),
        });
    }

    let amount = parse_positive_money(&draft.amount_input, &draft.currency)?;
    let parsed_date = parse_iso_date(&draft.local_date)?;
    let timezone_id = validate_timezone_id(&draft.timezone_id)?;

    let description = draft.description.trim().to_string();
    if description.chars().count() > MAX_DESCRIPTION_LEN {
        return Err(LucyError::FieldTooLong {
            field: "description".to_string(),
            max_len: MAX_DESCRIPTION_LEN as u32,
        });
    }

    let notes = draft
        .notes
        .as_ref()
        .map(|n| n.trim().to_string())
        .filter(|n| !n.is_empty());
    match notes.as_deref() {
        Some(n) if n.chars().count() > MAX_NOTES_LEN => {
            return Err(LucyError::FieldTooLong {
                field: "notes".to_string(),
                max_len: MAX_NOTES_LEN as u32,
            });
        }
        _ => {}
    }

    let category_id = draft
        .category_id
        .as_ref()
        .map(|c| c.trim().to_string())
        .filter(|c| !c.is_empty());

    Ok(TransactionRecord {
        id,
        kind: draft.kind,
        amount,
        category_id,
        description,
        notes,
        local_date: parsed_date.to_iso_string(),
        timezone_id,
        created_at_ms: draft.created_at_ms,
    })
}

/// Validates a persisted transaction record's invariants (positive amount, valid date/tz, unique IDs).
pub fn validate_transaction_set(
    records: &[TransactionRecord],
    currency: &str,
) -> Result<(), LucyError> {
    let expected_currency = currency_info(currency)?.code;
    let mut seen_ids = HashSet::with_capacity(records.len());

    for record in records {
        let id = record.id.trim();
        if id.is_empty() {
            return Err(LucyError::EmptyField {
                field: "id".to_string(),
            });
        }
        if !seen_ids.insert(id.to_string()) {
            return Err(LucyError::DuplicateTransactionId {
                txn_id: id.to_string(),
            });
        }
        let rec_curr = currency_info(&record.amount.currency)?.code;
        if rec_curr != expected_currency {
            return Err(LucyError::CurrencyMismatch {
                expected: expected_currency,
                actual: rec_curr,
            });
        }
        ensure_within_bounds(record.amount.minor)?;
        if record.amount.minor <= 0 {
            return Err(LucyError::NonPositiveAmount);
        }
        parse_iso_date(&record.local_date)?;
        validate_timezone_id(&record.timezone_id)?;
    }

    Ok(())
}

/// Computes income, expenses, and net balance over the **complete** supplied dataset (fixes AUD-09/AUD-11).
pub fn calculate_transaction_totals(
    records: &[TransactionRecord],
    currency: &str,
) -> Result<TransactionTotals, LucyError> {
    let expected_currency = currency_info(currency)?.code;
    validate_transaction_set(records, &expected_currency)?;

    let mut income_acc: i128 = 0;
    let mut expense_acc: i128 = 0;

    for record in records {
        match record.kind {
            TransactionKind::Income => {
                income_acc = income_acc
                    .checked_add(i128::from(record.amount.minor))
                    .ok_or(LucyError::ArithmeticOverflow)?;
            }
            TransactionKind::Expense => {
                expense_acc = expense_acc
                    .checked_add(i128::from(record.amount.minor))
                    .ok_or(LucyError::ArithmeticOverflow)?;
            }
        }
    }

    let income_minor = to_bounded_i64(income_acc)?;
    let expense_minor = to_bounded_i64(expense_acc)?;
    let net_balance_minor = to_bounded_i64(income_acc - expense_acc)?;
    let count = u32::try_from(records.len()).map_err(|_| LucyError::ArithmeticOverflow)?;

    Ok(TransactionTotals {
        currency: expected_currency,
        income_minor,
        expense_minor,
        net_balance_minor,
        count,
    })
}

/// Aggregates transactions by `category_id` for a given `TransactionKind`, sorted descending by total.
pub fn aggregate_by_category(
    records: &[TransactionRecord],
    kind: TransactionKind,
    currency: &str,
) -> Result<Vec<CategoryTotal>, LucyError> {
    let expected_currency = currency_info(currency)?.code;
    validate_transaction_set(records, &expected_currency)?;

    let mut buckets: BTreeMap<Option<String>, (i128, u32)> = BTreeMap::new();
    for record in records {
        if record.kind != kind {
            continue;
        }
        let entry = buckets.entry(record.category_id.clone()).or_insert((0, 0));
        entry.0 = entry
            .0
            .checked_add(i128::from(record.amount.minor))
            .ok_or(LucyError::ArithmeticOverflow)?;
        entry.1 = entry
            .1
            .checked_add(1)
            .ok_or(LucyError::ArithmeticOverflow)?;
    }

    let mut result = Vec::with_capacity(buckets.len());
    for (category_id, (sum, count)) in buckets {
        result.push(CategoryTotal {
            category_id,
            total_minor: to_bounded_i64(sum)?,
            count,
        });
    }
    result.sort_by(|a, b| {
        b.total_minor
            .cmp(&a.total_minor)
            .then_with(|| a.category_id.cmp(&b.category_id))
    });
    Ok(result)
}

/// Aggregates income, expense, and net per local calendar date, sorted chronologically ascending.
pub fn aggregate_by_day(
    records: &[TransactionRecord],
    currency: &str,
) -> Result<Vec<DailySummary>, LucyError> {
    let expected_currency = currency_info(currency)?.code;
    validate_transaction_set(records, &expected_currency)?;

    let mut days: BTreeMap<String, (i128, i128)> = BTreeMap::new();
    for record in records {
        let entry = days.entry(record.local_date.clone()).or_insert((0, 0));
        match record.kind {
            TransactionKind::Income => {
                entry.0 = entry
                    .0
                    .checked_add(i128::from(record.amount.minor))
                    .ok_or(LucyError::ArithmeticOverflow)?;
            }
            TransactionKind::Expense => {
                entry.1 = entry
                    .1
                    .checked_add(i128::from(record.amount.minor))
                    .ok_or(LucyError::ArithmeticOverflow)?;
            }
        }
    }

    let mut result = Vec::with_capacity(days.len());
    for (local_date, (inc, exp)) in days {
        result.push(DailySummary {
            local_date,
            income_minor: to_bounded_i64(inc)?,
            expense_minor: to_bounded_i64(exp)?,
            net_minor: to_bounded_i64(inc - exp)?,
        });
    }
    Ok(result)
}

fn to_bounded_i64(value: i128) -> Result<i64, LucyError> {
    let v = i64::try_from(value).map_err(|_| LucyError::AmountOutOfBounds {
        max_minor: MAX_MONEY_MINOR,
    })?;
    ensure_within_bounds(v)?;
    Ok(v)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample_draft(id: &str, kind: TransactionKind, amount: &str, date: &str) -> TransactionDraft {
        TransactionDraft {
            id: id.to_string(),
            kind,
            amount_input: amount.to_string(),
            currency: "USD".to_string(),
            category_id: Some("cat_food".to_string()),
            description: "Lunch".to_string(),
            notes: Some("  Taco Tuesday ".to_string()),
            local_date: date.to_string(),
            timezone_id: "America/Los_Angeles".to_string(),
            created_at_ms: 1_700_000_000_000,
        }
    }

    #[test]
    fn validates_and_normalizes_transaction_draft() {
        let rec = validate_transaction(&sample_draft(
            "txn-1",
            TransactionKind::Expense,
            "12.5",
            "2026-11-29",
        ))
        .unwrap();
        assert_eq!(rec.amount.minor, 1250);
        assert_eq!(rec.amount.currency, "USD");
        assert_eq!(rec.notes.as_deref(), Some("Taco Tuesday"));
    }

    #[test]
    fn rejects_invalid_transaction_inputs() {
        assert_eq!(
            validate_transaction(&sample_draft(
                "txn-1",
                TransactionKind::Expense,
                "0.00",
                "2026-11-29"
            )),
            Err(LucyError::NonPositiveAmount)
        );
        assert_eq!(
            validate_transaction(&sample_draft(
                "txn-1",
                TransactionKind::Expense,
                "-5.00",
                "2026-11-29"
            )),
            Err(LucyError::NegativeAmountNotAllowed)
        );
        assert!(matches!(
            validate_transaction(&sample_draft(
                "txn-1",
                TransactionKind::Expense,
                "10.005",
                "2026-11-29"
            )),
            Err(LucyError::TooManyDecimalPlaces { .. })
        ));
        assert!(matches!(
            validate_transaction(&sample_draft(
                "txn-1",
                TransactionKind::Expense,
                "10.00",
                "2026-02-29"
            )),
            Err(LucyError::InvalidLocalDate { .. })
        ));
    }

    #[test]
    fn aggregates_beyond_100_transactions_accurately() {
        let mut records = Vec::with_capacity(250);
        for i in 0..250 {
            let draft = TransactionDraft {
                id: format!("txn-{i}"),
                kind: if i % 5 == 0 {
                    TransactionKind::Income
                } else {
                    TransactionKind::Expense
                },
                amount_input: if i % 5 == 0 {
                    "100.00".to_string()
                } else {
                    "10.25".to_string()
                },
                currency: "USD".to_string(),
                category_id: Some(if i % 2 == 0 {
                    "groceries".to_string()
                } else {
                    "transport".to_string()
                }),
                description: format!("Item {i}"),
                notes: None,
                local_date: format!("2026-11-{:02}", (i % 28) + 1),
                timezone_id: "UTC".to_string(),
                created_at_ms: i64::from(i),
            };
            records.push(validate_transaction(&draft).unwrap());
        }

        let totals = calculate_transaction_totals(&records, "USD").unwrap();
        assert_eq!(totals.count, 250);
        assert_eq!(totals.income_minor, 50 * 10_000); // $5,000.00
        assert_eq!(totals.expense_minor, 200 * 1_025); // $2,050.00
        assert_eq!(totals.net_balance_minor, 295_000); // $2,950.00

        let by_cat = aggregate_by_category(&records, TransactionKind::Expense, "USD").unwrap();
        assert_eq!(by_cat.len(), 2);
        assert_eq!(by_cat[0].total_minor + by_cat[1].total_minor, 205_000);
    }

    #[test]
    fn rejects_duplicate_transaction_ids() {
        let rec1 = validate_transaction(&sample_draft(
            "dup-1",
            TransactionKind::Income,
            "50",
            "2026-11-29",
        ))
        .unwrap();
        let rec2 = validate_transaction(&sample_draft(
            "dup-1",
            TransactionKind::Expense,
            "10",
            "2026-11-29",
        ))
        .unwrap();
        assert!(matches!(
            calculate_transaction_totals(&[rec1, rec2], "USD"),
            Err(LucyError::DuplicateTransactionId { .. })
        ));
    }

    #[test]
    fn aggregates_by_day_chronologically() {
        let r1 = validate_transaction(&sample_draft(
            "1",
            TransactionKind::Income,
            "100.00",
            "2026-11-02",
        ))
        .unwrap();
        let r2 = validate_transaction(&sample_draft(
            "2",
            TransactionKind::Expense,
            "25.50",
            "2026-11-01",
        ))
        .unwrap();
        let r3 = validate_transaction(&sample_draft(
            "3",
            TransactionKind::Expense,
            "14.50",
            "2026-11-02",
        ))
        .unwrap();

        let daily = aggregate_by_day(&[r1, r2, r3], "USD").unwrap();
        assert_eq!(daily.len(), 2);
        assert_eq!(daily[0].local_date, "2026-11-01");
        assert_eq!(daily[0].net_minor, -2550);
        assert_eq!(daily[1].local_date, "2026-11-02");
        assert_eq!(daily[1].income_minor, 10000);
        assert_eq!(daily[1].expense_minor, 1450);
        assert_eq!(daily[1].net_minor, 8550);
    }
}
