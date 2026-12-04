use crate::date::parse_iso_date;
use crate::errors::LucyError;
use crate::rewards::RewardEventPlan;

const MAX_SHOP_ITEM_ID_LEN: usize = 64;

/// Authoritative coin ledger summary derived strictly from append-only `reward_event.coins` deltas.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CoinBalanceSummary {
    pub earned_coins: i64,
    pub spent_coins: i64,
    pub available_balance: i64,
}

/// Authoritative deterministic coin purchase plan returned by `lucy-core`.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CoinPurchasePlan {
    pub item_id: String,
    pub price_coins: i64,
    pub balance_before: i64,
    pub balance_after: i64,
    pub reward_event: RewardEventPlan,
}

/// Computes authoritative earned, spent, and available balance from append-only `reward_event.coins` deltas.
pub fn summarize_coin_ledger(coin_deltas: &[i64]) -> Result<CoinBalanceSummary, LucyError> {
    let mut earned: i64 = 0;
    let mut spent: i64 = 0;
    let mut available: i64 = 0;

    for &delta in coin_deltas {
        available = available
            .checked_add(delta)
            .ok_or(LucyError::ArithmeticOverflow)?;
        if delta > 0 {
            earned = earned
                .checked_add(delta)
                .ok_or(LucyError::ArithmeticOverflow)?;
        } else if delta < 0 {
            let abs_spend = delta.checked_neg().ok_or(LucyError::ArithmeticOverflow)?;
            spent = spent
                .checked_add(abs_spend)
                .ok_or(LucyError::ArithmeticOverflow)?;
        }
    }

    if available < 0 {
        return Err(LucyError::InvalidRewardAmount);
    }

    Ok(CoinBalanceSummary {
        earned_coins: earned,
        spent_coins: spent,
        available_balance: available,
    })
}

/// Validates and plans an idempotent, non-negative-balance coin shop purchase.
pub fn plan_coin_purchase(
    item_id: &str,
    price_coins: i64,
    current_balance: i64,
    already_owned: bool,
    local_date: &str,
) -> Result<CoinPurchasePlan, LucyError> {
    let clean_id = item_id.trim();
    if clean_id.is_empty() || clean_id.len() > MAX_SHOP_ITEM_ID_LEN {
        return Err(LucyError::InvalidShopItem {
            item_id: item_id.to_string(),
        });
    }
    if price_coins <= 0 {
        return Err(LucyError::InvalidShopItem {
            item_id: clean_id.to_string(),
        });
    }
    if current_balance < 0 {
        return Err(LucyError::InvalidRewardAmount);
    }
    let clean_date = parse_iso_date(local_date)?.to_iso_string();

    if already_owned {
        return Err(LucyError::ItemAlreadyOwned {
            item_id: clean_id.to_string(),
        });
    }

    let balance_after = current_balance
        .checked_sub(price_coins)
        .ok_or(LucyError::ArithmeticOverflow)?;
    if balance_after < 0 {
        return Err(LucyError::InsufficientCoins {
            available: current_balance,
            required: price_coins,
        });
    }

    let debit_coins = price_coins
        .checked_neg()
        .ok_or(LucyError::ArithmeticOverflow)?;

    Ok(CoinPurchasePlan {
        item_id: clean_id.to_string(),
        price_coins,
        balance_before: current_balance,
        balance_after,
        reward_event: RewardEventPlan {
            kind: "shop_purchase".to_string(),
            xp: 0,
            coins: debit_coins,
            source_type: "shop_item".to_string(),
            source_id: clean_id.to_string(),
            local_date: clean_date,
            idempotency_key: format!("shop_purchase:{clean_id}"),
        },
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn summarize_coin_ledger_tracks_earned_spent_and_available() {
        let summary = summarize_coin_ledger(&[100, 15, -80, 100, -40]).unwrap();
        assert_eq!(summary.earned_coins, 215);
        assert_eq!(summary.spent_coins, 120);
        assert_eq!(summary.available_balance, 95);
    }

    #[test]
    fn summarize_coin_ledger_rejects_negative_net_balance_and_overflow() {
        assert!(matches!(
            summarize_coin_ledger(&[50, -80]),
            Err(LucyError::InvalidRewardAmount)
        ));
        assert!(matches!(
            summarize_coin_ledger(&[i64::MAX, 1]),
            Err(LucyError::ArithmeticOverflow)
        ));
    }

    #[test]
    fn plan_coin_purchase_enforces_ownership_balance_and_idempotency() {
        let plan = plan_coin_purchase("hair_chestnut_bob", 80, 100, false, "2026-12-03").unwrap();
        assert_eq!(plan.balance_before, 100);
        assert_eq!(plan.balance_after, 20);
        assert_eq!(plan.reward_event.kind, "shop_purchase");
        assert_eq!(plan.reward_event.xp, 0);
        assert_eq!(plan.reward_event.coins, -80);
        assert_eq!(
            plan.reward_event.idempotency_key,
            "shop_purchase:hair_chestnut_bob"
        );

        // Duplicate ownership is always rejected
        assert!(matches!(
            plan_coin_purchase("hair_chestnut_bob", 80, 100, true, "2026-12-03"),
            Err(LucyError::ItemAlreadyOwned { .. })
        ));

        // Insufficient balance cannot go negative
        assert!(matches!(
            plan_coin_purchase("outfit_royal_mint", 240, 100, false, "2026-12-03"),
            Err(LucyError::InsufficientCoins {
                available: 100,
                required: 240
            })
        ));

        // Non-positive price or blank id is rejected
        assert!(matches!(
            plan_coin_purchase("", 80, 100, false, "2026-12-03"),
            Err(LucyError::InvalidShopItem { .. })
        ));
        assert!(matches!(
            plan_coin_purchase("hair_chestnut_bob", 0, 100, false, "2026-12-03"),
            Err(LucyError::InvalidShopItem { .. })
        ));
    }
}
