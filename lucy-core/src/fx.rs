use crate::errors::LucyError;
use crate::money::{
    currency_info, ensure_within_bounds, format_plain_decimal, parse_money, Money, MAX_MONEY_MINOR,
};

const MAX_RATE_SCALE: u32 = 12;
const CROSS_RATE_DECIMALS: u32 = 10;
const INVERSE_RATE_DECIMALS: u32 = 8;

/// Result of converting a monetary amount between two supported ISO 4217 currencies using exact integer math.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CurrencyConversionResult {
    pub source_amount: Money,
    pub target_amount: Money,
    pub source_plain_decimal: String,
    pub target_plain_decimal: String,
    pub rate_decimal: String,
    pub inverse_rate_decimal: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
struct ParsedDecimalRate {
    numerator: i128,
    scale: u32,
    canonical: String,
}

fn parse_decimal_rate(rate_input: &str) -> Result<ParsedDecimalRate, LucyError> {
    let trimmed = rate_input.trim();
    if trimmed.is_empty() {
        return Err(LucyError::InvalidExchangeRate {
            rate: rate_input.to_string(),
        });
    }
    let unsigned = trimmed.strip_prefix('+').unwrap_or(trimmed);
    if unsigned.is_empty() || unsigned.starts_with('-') {
        return Err(LucyError::InvalidExchangeRate {
            rate: rate_input.to_string(),
        });
    }

    let (whole_raw, frac_raw) = match unsigned.split_once('.') {
        Some((w, f)) => {
            if w.is_empty()
                || f.is_empty()
                || f.contains('.')
                || !w.bytes().all(|b| b.is_ascii_digit())
                || !f.bytes().all(|b| b.is_ascii_digit())
            {
                return Err(LucyError::InvalidExchangeRate {
                    rate: rate_input.to_string(),
                });
            }
            (w, f)
        }
        None => {
            if !unsigned.bytes().all(|b| b.is_ascii_digit()) {
                return Err(LucyError::InvalidExchangeRate {
                    rate: rate_input.to_string(),
                });
            }
            (unsigned, "")
        }
    };

    // Strip leading zeros on whole and trailing zeros on frac.
    let whole_trimmed = whole_raw.trim_start_matches('0');
    let frac_trimmed = frac_raw.trim_end_matches('0');

    // Keep up to MAX_RATE_SCALE fractional digits (round half-up if provider gave extra precision).
    let mut digits_scaled: i128 = 0;
    for b in whole_trimmed.bytes() {
        digits_scaled = digits_scaled
            .checked_mul(10)
            .and_then(|v| v.checked_add(i128::from(b - b'0')))
            .ok_or_else(|| LucyError::InvalidExchangeRate {
                rate: rate_input.to_string(),
            })?;
    }

    let take_len = frac_trimmed
        .len()
        .min(usize::try_from(MAX_RATE_SCALE).unwrap_or(12));
    let scale = u32::try_from(take_len).unwrap_or(MAX_RATE_SCALE);
    for b in frac_trimmed.bytes().take(take_len) {
        digits_scaled = digits_scaled
            .checked_mul(10)
            .and_then(|v| v.checked_add(i128::from(b - b'0')))
            .ok_or_else(|| LucyError::InvalidExchangeRate {
                rate: rate_input.to_string(),
            })?;
    }

    if frac_trimmed.len() > take_len {
        let next_digit = frac_trimmed.as_bytes()[take_len] - b'0';
        if next_digit >= 5 {
            digits_scaled =
                digits_scaled
                    .checked_add(1)
                    .ok_or_else(|| LucyError::InvalidExchangeRate {
                        rate: rate_input.to_string(),
                    })?;
        }
    }

    // Limit total magnitude so subsequent minor-unit multiplication stays inside i128.
    if digits_scaled <= 0 || digits_scaled > 1_000_000_000_000_000_000_i128 {
        return Err(LucyError::InvalidExchangeRate {
            rate: rate_input.to_string(),
        });
    }

    let (norm_num, norm_scale) = reduce_trailing_zeros(digits_scaled, scale);
    let canonical = format_scaled_i128(norm_num, norm_scale);
    Ok(ParsedDecimalRate {
        numerator: norm_num,
        scale: norm_scale,
        canonical,
    })
}

fn reduce_trailing_zeros(mut num: i128, mut scale: u32) -> (i128, u32) {
    while scale > 0 && num % 10 == 0 {
        num /= 10;
        scale -= 1;
    }
    (num, scale)
}

fn pow10_i128(exp: u32) -> Result<i128, LucyError> {
    if exp > 38 {
        return Err(LucyError::ArithmeticOverflow);
    }
    10_i128
        .checked_pow(exp)
        .ok_or(LucyError::ArithmeticOverflow)
}

fn div_round_half_up(numerator: i128, denominator: i128) -> Result<i128, LucyError> {
    if denominator <= 0 {
        return Err(LucyError::ArithmeticOverflow);
    }
    let quot = numerator / denominator;
    let rem = numerator % denominator;
    let doubled_rem = rem.checked_mul(2).ok_or(LucyError::ArithmeticOverflow)?;
    if doubled_rem >= denominator {
        quot.checked_add(1).ok_or(LucyError::ArithmeticOverflow)
    } else {
        Ok(quot)
    }
}

fn format_scaled_i128(value: i128, scale: u32) -> String {
    if scale == 0 {
        return value.to_string();
    }
    let denom = 10_i128.pow(scale);
    let whole = value / denom;
    let frac = value % denom;
    if frac == 0 {
        return whole.to_string();
    }
    let width = usize::try_from(scale).unwrap_or(0);
    let frac_padded = format!("{frac:0width$}");
    let trimmed_frac = frac_padded.trim_end_matches('0');
    format!("{whole}.{trimmed_frac}")
}

/// Converts a human-entered non-negative monetary amount from `from_currency` to `to_currency`
/// using exact integer (`i128`) arithmetic with HALF_UP rounding to `to_currency` minor units.
pub fn convert_money_with_rate(
    amount_input: &str,
    from_currency: &str,
    to_currency: &str,
    rate_decimal: &str,
) -> Result<CurrencyConversionResult, LucyError> {
    let from_info = currency_info(from_currency)?;
    let to_info = currency_info(to_currency)?;
    let parsed_rate = parse_decimal_rate(rate_decimal)?;

    let source_money = parse_money(amount_input, &from_info.code)?;
    if source_money.minor < 0 {
        return Err(LucyError::NegativeAmountNotAllowed);
    }

    let effective_rate = if from_info.code == to_info.code && parsed_rate.canonical == "1" {
        ParsedDecimalRate {
            numerator: 1,
            scale: 0,
            canonical: "1".to_string(),
        }
    } else {
        parsed_rate
    };

    let target_exp = u32::from(to_info.exponent);
    let from_exp = u32::from(from_info.exponent);

    let target_scale_pow = pow10_i128(target_exp)?;
    let denom_exp = from_exp
        .checked_add(effective_rate.scale)
        .ok_or(LucyError::ArithmeticOverflow)?;
    let denominator = pow10_i128(denom_exp)?;

    let numerator = i128::from(source_money.minor)
        .checked_mul(effective_rate.numerator)
        .and_then(|v| v.checked_mul(target_scale_pow))
        .ok_or(LucyError::AmountOutOfBounds {
            max_minor: MAX_MONEY_MINOR,
        })?;

    let target_minor_i128 = div_round_half_up(numerator, denominator)?;
    let target_minor =
        i64::try_from(target_minor_i128).map_err(|_| LucyError::AmountOutOfBounds {
            max_minor: MAX_MONEY_MINOR,
        })?;
    ensure_within_bounds(target_minor)?;

    let target_money = Money::new(target_minor, &to_info.code)?;
    let source_plain_decimal = format_plain_decimal(&source_money)?;
    let target_plain_decimal = format_plain_decimal(&target_money)?;

    let inverse_num = pow10_i128(effective_rate.scale + INVERSE_RATE_DECIMALS)?;
    let inverse_scaled = div_round_half_up(inverse_num, effective_rate.numerator)?;
    let (inv_norm, inv_scale) = reduce_trailing_zeros(inverse_scaled, INVERSE_RATE_DECIMALS);
    let inverse_rate_decimal = format_scaled_i128(inv_norm, inv_scale);

    Ok(CurrencyConversionResult {
        source_amount: source_money,
        target_amount: target_money,
        source_plain_decimal,
        target_plain_decimal,
        rate_decimal: effective_rate.canonical,
        inverse_rate_decimal,
    })
}

/// Derives an exact cross-rate `source -> target` from two quotes against a common `base` currency:
/// `cross_rate = base_to_target / base_to_source`.
pub fn derive_cross_rate_decimal(
    base_to_source_rate: &str,
    base_to_target_rate: &str,
) -> Result<String, LucyError> {
    let source_rate = parse_decimal_rate(base_to_source_rate)?;
    let target_rate = parse_decimal_rate(base_to_target_rate)?;

    let scale_pow = pow10_i128(source_rate.scale + CROSS_RATE_DECIMALS)?;
    let numerator = target_rate
        .numerator
        .checked_mul(scale_pow)
        .ok_or(LucyError::ArithmeticOverflow)?;
    let denom_pow = pow10_i128(target_rate.scale)?;
    let denominator = source_rate
        .numerator
        .checked_mul(denom_pow)
        .ok_or(LucyError::ArithmeticOverflow)?;

    let cross_scaled = div_round_half_up(numerator, denominator)?;
    if cross_scaled <= 0 {
        return Err(LucyError::InvalidExchangeRate {
            rate: format!("{base_to_target_rate}/{base_to_source_rate}"),
        });
    }
    let (norm_num, norm_scale) = reduce_trailing_zeros(cross_scaled, CROSS_RATE_DECIMALS);
    Ok(format_scaled_i128(norm_num, norm_scale))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn converts_across_two_zero_and_three_decimal_currencies_precisely() {
        // USD -> EUR with exact rate
        let res = convert_money_with_rate("100.00", "USD", "EUR", "0.9250").unwrap();
        assert_eq!(res.source_amount.minor, 10_000);
        assert_eq!(res.target_amount.minor, 9_250);
        assert_eq!(res.target_plain_decimal, "92.50");
        assert_eq!(res.rate_decimal, "0.925");

        // USD -> JPY (2 decimals -> 0 decimals, half-up rounding)
        let jpy = convert_money_with_rate("10.00", "USD", "JPY", "154.555").unwrap();
        assert_eq!(jpy.target_amount.minor, 1_546);
        assert_eq!(jpy.target_plain_decimal, "1546");

        // JPY -> KWD (0 decimals -> 3 decimals)
        let kwd = convert_money_with_rate("1000", "JPY", "KWD", "0.002015").unwrap();
        assert_eq!(kwd.target_amount.minor, 2_015);
        assert_eq!(kwd.target_plain_decimal, "2.015");

        // KWD -> USD (3 decimals -> 2 decimals)
        let kwd_to_usd = convert_money_with_rate("2.500", "KWD", "USD", "3.255").unwrap();
        assert_eq!(kwd_to_usd.target_amount.minor, 814); // 2.500 * 3.255 = 8.1375 -> 8.14
        assert_eq!(kwd_to_usd.target_plain_decimal, "8.14");
    }

    #[test]
    fn converts_zero_and_rejects_negative_or_invalid_rates() {
        let zero = convert_money_with_rate("0.00", "USD", "ZAR", "18.50").unwrap();
        assert_eq!(zero.target_amount.minor, 0);
        assert_eq!(zero.target_plain_decimal, "0.00");

        assert_eq!(
            convert_money_with_rate("-5.00", "USD", "EUR", "0.92"),
            Err(LucyError::NegativeAmountNotAllowed)
        );
        assert!(matches!(
            convert_money_with_rate("10.00", "USD", "EUR", "0"),
            Err(LucyError::InvalidExchangeRate { .. })
        ));
        assert!(matches!(
            convert_money_with_rate("10.00", "USD", "EUR", "-1.2"),
            Err(LucyError::InvalidExchangeRate { .. })
        ));
        assert!(matches!(
            convert_money_with_rate("10.00", "USD", "EUR", "NaN"),
            Err(LucyError::InvalidExchangeRate { .. })
        ));
    }

    #[test]
    fn derives_exact_cross_rates() {
        // Base USD: 1 USD = 0.90 EUR, 1 USD = 18.00 ZAR -> 1 EUR = 20 ZAR
        let cross = derive_cross_rate_decimal("0.90", "18.00").unwrap();
        assert_eq!(cross, "20");

        // Base USD: 1 USD = 0.80 GBP, 1 USD = 0.96 EUR -> 1 GBP = 1.2 EUR
        let gbp_eur = derive_cross_rate_decimal("0.80", "0.96").unwrap();
        assert_eq!(gbp_eur, "1.2");
    }
}
