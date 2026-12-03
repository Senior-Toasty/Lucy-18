use crate::errors::LucyError;

/// Maximum supported monetary magnitude in minor units (`9,999,999,999,999.99` for 2-decimal currencies).
/// Aligned with SQL `DECIMAL(15,2)` / `NUMERIC(15,2)` bounds (fixes AUD-04).
pub const MAX_MONEY_MINOR: i64 = 999_999_999_999_999;

/// Metadata for a supported ISO 4217 currency.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CurrencyInfo {
    pub code: String,
    pub exponent: u8,
    pub display_symbol: String,
    pub name: String,
}

/// Exact monetary value stored in integer minor units paired with an ISO 4217 currency code.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct Money {
    pub minor: i64,
    pub currency: String,
}

impl Money {
    pub fn new(minor: i64, currency_code: &str) -> Result<Self, LucyError> {
        let info = currency_info(currency_code)?;
        ensure_within_bounds(minor)?;
        Ok(Self {
            minor,
            currency: info.code,
        })
    }

    pub fn zero(currency_code: &str) -> Result<Self, LucyError> {
        Self::new(0, currency_code)
    }
}

/// Returns all 50 ISO 4217 currencies supported by Lucy (including 0-, 2-, and 3-decimal precisions).
pub fn supported_currencies() -> Vec<CurrencyInfo> {
    vec![
        info("USD", 2, "US$", "US Dollar"),
        info("EUR", 2, "€", "Euro"),
        info("GBP", 2, "£", "British Pound"),
        info("JPY", 0, "JP¥", "Japanese Yen"),
        info("ZAR", 2, "R", "South African Rand"),
        info("INR", 2, "₹", "Indian Rupee"),
        info("AUD", 2, "A$", "Australian Dollar"),
        info("CAD", 2, "CA$", "Canadian Dollar"),
        info("CHF", 2, "CHF", "Swiss Franc"),
        info("CNY", 2, "CN¥", "Chinese Yuan"),
        info("BRL", 2, "R$", "Brazilian Real"),
        info("MXN", 2, "MX$", "Mexican Peso"),
        info("KRW", 0, "₩", "South Korean Won"),
        info("SGD", 2, "S$", "Singapore Dollar"),
        info("NZD", 2, "NZ$", "New Zealand Dollar"),
        info("AED", 2, "AED", "UAE Dirham"),
        info("ARS", 2, "ARS$", "Argentine Peso"),
        info("BHD", 3, "BD", "Bahraini Dinar"),
        info("CLP", 0, "CLP$", "Chilean Peso"),
        info("COP", 2, "COL$", "Colombian Peso"),
        info("CZK", 2, "Kč", "Czech Koruna"),
        info("DKK", 2, "kr", "Danish Krone"),
        info("EGP", 2, "E£", "Egyptian Pound"),
        info("GHS", 2, "GH₵", "Ghanaian Cedi"),
        info("HKD", 2, "HK$", "Hong Kong Dollar"),
        info("HUF", 2, "Ft", "Hungarian Forint"),
        info("IDR", 2, "Rp", "Indonesian Rupiah"),
        info("ILS", 2, "₪", "Israeli New Shekel"),
        info("ISK", 0, "ISK", "Icelandic Króna"),
        info("JOD", 3, "JD", "Jordanian Dinar"),
        info("KES", 2, "KSh", "Kenyan Shilling"),
        info("KWD", 3, "KD", "Kuwaiti Dinar"),
        info("MAD", 2, "MAD", "Moroccan Dirham"),
        info("MYR", 2, "RM", "Malaysian Ringgit"),
        info("NGN", 2, "₦", "Nigerian Naira"),
        info("NOK", 2, "kr", "Norwegian Krone"),
        info("OMR", 3, "OMR", "Omani Rial"),
        info("PEN", 2, "S/", "Peruvian Sol"),
        info("PHP", 2, "₱", "Philippine Peso"),
        info("PLN", 2, "zł", "Polish Złoty"),
        info("PYG", 0, "₲", "Paraguayan Guaraní"),
        info("RON", 2, "lei", "Romanian Leu"),
        info("SAR", 2, "SAR", "Saudi Riyal"),
        info("SEK", 2, "kr", "Swedish Krona"),
        info("THB", 2, "฿", "Thai Baht"),
        info("TND", 3, "DT", "Tunisian Dinar"),
        info("TRY", 2, "₺", "Turkish Lira"),
        info("TWD", 2, "NT$", "New Taiwan Dollar"),
        info("UGX", 0, "USh", "Ugandan Shilling"),
        info("VND", 0, "₫", "Vietnamese Đồng"),
    ]
}

fn info(code: &str, exponent: u8, display_symbol: &str, name: &str) -> CurrencyInfo {
    CurrencyInfo {
        code: code.to_string(),
        exponent,
        display_symbol: display_symbol.to_string(),
        name: name.to_string(),
    }
}

/// Looks up metadata for an ISO 4217 currency code (case-insensitive on input, normalized uppercase).
pub fn currency_info(code: &str) -> Result<CurrencyInfo, LucyError> {
    let normalized = code.trim().to_ascii_uppercase();
    if normalized.is_empty() {
        return Err(LucyError::EmptyField {
            field: "currency".to_string(),
        });
    }
    supported_currencies()
        .into_iter()
        .find(|c| c.code == normalized)
        .ok_or(LucyError::UnsupportedCurrency { code: normalized })
}

/// Returns the minor-unit exponent (`0` or `2`) for a supported currency.
pub fn currency_exponent(code: &str) -> Result<u8, LucyError> {
    Ok(currency_info(code)?.exponent)
}

pub fn ensure_within_bounds(minor: i64) -> Result<(), LucyError> {
    if minor == i64::MIN || minor.abs() > MAX_MONEY_MINOR {
        return Err(LucyError::AmountOutOfBounds {
            max_minor: MAX_MONEY_MINOR,
        });
    }
    Ok(())
}

/// Strictly parses a human-entered decimal string into exact integer minor units.
///
/// Rules:
/// - Trims surrounding whitespace.
/// - Allows optional leading `+` or `-`.
/// - Requires at least one ASCII digit before any decimal separator (`10`, `10.5`, `0.50` valid; `.50`, `10.` invalid).
/// - Rejects grouping commas, whitespace inside numbers, scientific notation, and non-ASCII digits.
/// - For `exponent == 0` (`JPY`, `KRW`), rejects any decimal point.
/// - For `exponent > 0`, rejects more than `exponent` fractional digits (never silently rounds).
/// - Rejects values outside `[-MAX_MONEY_MINOR, MAX_MONEY_MINOR]`.
pub fn parse_money(input: &str, currency_code: &str) -> Result<Money, LucyError> {
    let info = currency_info(currency_code)?;
    let trimmed = input.trim();
    if trimmed.is_empty() {
        return Err(LucyError::InvalidMoneyFormat {
            input: input.to_string(),
        });
    }

    let (is_negative, unsigned) = if let Some(rest) = trimmed.strip_prefix('-') {
        (true, rest)
    } else if let Some(rest) = trimmed.strip_prefix('+') {
        (false, rest)
    } else {
        (false, trimmed)
    };

    if unsigned.is_empty() {
        return Err(LucyError::InvalidMoneyFormat {
            input: input.to_string(),
        });
    }

    let (whole_str, frac_str) = match unsigned.split_once('.') {
        Some((whole, frac)) => {
            if frac.contains('.') || whole.is_empty() || frac.is_empty() {
                return Err(LucyError::InvalidMoneyFormat {
                    input: input.to_string(),
                });
            }
            if !whole.bytes().all(|b| b.is_ascii_digit())
                || !frac.bytes().all(|b| b.is_ascii_digit())
            {
                return Err(LucyError::InvalidMoneyFormat {
                    input: input.to_string(),
                });
            }
            if info.exponent == 0 || frac.len() > usize::from(info.exponent) {
                return Err(LucyError::TooManyDecimalPlaces {
                    currency: info.code,
                    max_decimals: info.exponent,
                });
            }
            (whole, Some(frac))
        }
        None => {
            if !unsigned.bytes().all(|b| b.is_ascii_digit()) {
                return Err(LucyError::InvalidMoneyFormat {
                    input: input.to_string(),
                });
            }
            (unsigned, None)
        }
    };

    let scale = 10_i64.pow(u32::from(info.exponent));
    let mut magnitude: i64 = 0;

    for b in whole_str.bytes() {
        let digit = i64::from(b - b'0');
        magnitude = magnitude
            .checked_mul(10)
            .and_then(|v| v.checked_add(digit))
            .ok_or(LucyError::AmountOutOfBounds {
                max_minor: MAX_MONEY_MINOR,
            })?;
        if magnitude > MAX_MONEY_MINOR {
            return Err(LucyError::AmountOutOfBounds {
                max_minor: MAX_MONEY_MINOR,
            });
        }
    }

    magnitude = magnitude
        .checked_mul(scale)
        .ok_or(LucyError::AmountOutOfBounds {
            max_minor: MAX_MONEY_MINOR,
        })?;

    if let Some(frac) = frac_str {
        let mut frac_minor: i64 = 0;
        for b in frac.bytes() {
            let digit = i64::from(b - b'0');
            frac_minor = frac_minor * 10 + digit;
        }
        let pad_pow = u32::from(info.exponent) - (frac.len() as u32);
        frac_minor *= 10_i64.pow(pad_pow);
        magnitude = magnitude
            .checked_add(frac_minor)
            .ok_or(LucyError::AmountOutOfBounds {
                max_minor: MAX_MONEY_MINOR,
            })?;
    }

    let signed = if is_negative && magnitude != 0 {
        -magnitude
    } else {
        magnitude
    };

    ensure_within_bounds(signed)?;
    Ok(Money {
        minor: signed,
        currency: info.code,
    })
}

/// Parses a monetary string and requires the value to be strictly positive (`minor > 0`).
pub fn parse_positive_money(input: &str, currency_code: &str) -> Result<Money, LucyError> {
    let parsed = parse_money(input, currency_code)?;
    if parsed.minor < 0 {
        return Err(LucyError::NegativeAmountNotAllowed);
    }
    if parsed.minor == 0 {
        return Err(LucyError::NonPositiveAmount);
    }
    Ok(parsed)
}

/// Formats a `Money` value as an unambiguous plain decimal string without locale grouping.
pub fn format_plain_decimal(money: &Money) -> Result<String, LucyError> {
    let info = currency_info(&money.currency)?;
    ensure_within_bounds(money.minor)?;
    let sign = if money.minor < 0 { "-" } else { "" };
    let abs_minor = money.minor.abs();

    if info.exponent == 0 {
        return Ok(format!("{sign}{abs_minor}"));
    }

    let scale = 10_i64.pow(u32::from(info.exponent));
    let whole = abs_minor / scale;
    let frac = abs_minor % scale;
    let width = usize::from(info.exponent);
    Ok(format!("{sign}{whole}.{frac:0width$}"))
}

pub fn checked_add(a: &Money, b: &Money) -> Result<Money, LucyError> {
    let info_a = currency_info(&a.currency)?;
    let info_b = currency_info(&b.currency)?;
    if info_a.code != info_b.code {
        return Err(LucyError::CurrencyMismatch {
            expected: info_a.code,
            actual: info_b.code,
        });
    }
    let sum = a
        .minor
        .checked_add(b.minor)
        .ok_or(LucyError::ArithmeticOverflow)?;
    ensure_within_bounds(sum)?;
    Ok(Money {
        minor: sum,
        currency: info_a.code,
    })
}

pub fn checked_sub(a: &Money, b: &Money) -> Result<Money, LucyError> {
    let info_a = currency_info(&a.currency)?;
    let info_b = currency_info(&b.currency)?;
    if info_a.code != info_b.code {
        return Err(LucyError::CurrencyMismatch {
            expected: info_a.code,
            actual: info_b.code,
        });
    }
    let diff = a
        .minor
        .checked_sub(b.minor)
        .ok_or(LucyError::ArithmeticOverflow)?;
    ensure_within_bounds(diff)?;
    Ok(Money {
        minor: diff,
        currency: info_a.code,
    })
}

pub fn sum_money(items: &[Money], currency_code: &str) -> Result<Money, LucyError> {
    let info = currency_info(currency_code)?;
    let mut acc: i128 = 0;
    for item in items {
        let item_info = currency_info(&item.currency)?;
        if item_info.code != info.code {
            return Err(LucyError::CurrencyMismatch {
                expected: info.code,
                actual: item_info.code,
            });
        }
        ensure_within_bounds(item.minor)?;
        acc = acc
            .checked_add(i128::from(item.minor))
            .ok_or(LucyError::ArithmeticOverflow)?;
    }
    let acc_i64 = i64::try_from(acc).map_err(|_| LucyError::AmountOutOfBounds {
        max_minor: MAX_MONEY_MINOR,
    })?;
    ensure_within_bounds(acc_i64)?;
    Ok(Money {
        minor: acc_i64,
        currency: info.code,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn supports_all_50_documented_currencies_with_correct_exponents() {
        let currencies = supported_currencies();
        assert_eq!(currencies.len(), 50);
        assert_eq!(currency_exponent("USD").unwrap(), 2);
        assert_eq!(currency_exponent("ZAR").unwrap(), 2);
        assert_eq!(currency_exponent("JPY").unwrap(), 0);
        assert_eq!(currency_exponent("krw").unwrap(), 0);
        assert_eq!(currency_exponent("VND").unwrap(), 0);
        assert_eq!(currency_exponent("KWD").unwrap(), 3);
        assert_eq!(currency_exponent("BHD").unwrap(), 3);
        assert_eq!(currency_exponent("OMR").unwrap(), 3);
    }

    #[test]
    fn three_decimal_currency_parses_and_formats_strictly() {
        let kwd = parse_positive_money("12.345", "KWD").unwrap();
        assert_eq!(kwd.minor, 12_345);
        assert_eq!(format_plain_decimal(&kwd).unwrap(), "12.345");

        let sub = parse_positive_money("0.005", "BHD").unwrap();
        assert_eq!(sub.minor, 5);
        assert_eq!(format_plain_decimal(&sub).unwrap(), "0.005");

        assert!(matches!(
            parse_positive_money("1.2345", "KWD"),
            Err(LucyError::TooManyDecimalPlaces {
                max_decimals: 3,
                ..
            })
        ));
    }

    #[test]
    fn parses_two_decimal_currencies_strictly() {
        assert_eq!(parse_money("123.45", "USD").unwrap().minor, 12345);
        assert_eq!(parse_money("10.5", "USD").unwrap().minor, 1050);
        assert_eq!(parse_money("  0.05 ", "ZAR").unwrap().minor, 5);
        assert_eq!(parse_money("-0.00", "USD").unwrap().minor, 0);
        assert_eq!(parse_money("-42.10", "EUR").unwrap().minor, -4210);
        assert_eq!(parse_money("+7", "GBP").unwrap().minor, 700);
    }

    #[test]
    fn rejects_over_precision_and_malformed_inputs() {
        assert!(matches!(
            parse_money("10.005", "USD"),
            Err(LucyError::TooManyDecimalPlaces {
                max_decimals: 2,
                ..
            })
        ));
        assert!(matches!(
            parse_money("100.5", "JPY"),
            Err(LucyError::TooManyDecimalPlaces {
                max_decimals: 0,
                ..
            })
        ));
        assert!(matches!(
            parse_money(".50", "USD"),
            Err(LucyError::InvalidMoneyFormat { .. })
        ));
        assert!(matches!(
            parse_money("10.", "USD"),
            Err(LucyError::InvalidMoneyFormat { .. })
        ));
        assert!(matches!(
            parse_money("1,000.00", "USD"),
            Err(LucyError::InvalidMoneyFormat { .. })
        ));
        assert!(matches!(
            parse_money("1e5", "USD"),
            Err(LucyError::InvalidMoneyFormat { .. })
        ));
        assert!(matches!(
            parse_money("", "USD"),
            Err(LucyError::InvalidMoneyFormat { .. })
        ));
    }

    #[test]
    fn zero_decimal_currency_parses_and_formats_without_decimals() {
        let yen = parse_positive_money("1500", "JPY").unwrap();
        assert_eq!(yen.minor, 1500);
        assert_eq!(format_plain_decimal(&yen).unwrap(), "1500");
    }

    #[test]
    fn enforces_max_bounds_and_checked_arithmetic() {
        let max = parse_money("9999999999999.99", "USD").unwrap();
        assert_eq!(max.minor, MAX_MONEY_MINOR);

        assert!(matches!(
            parse_money("10000000000000.00", "USD"),
            Err(LucyError::AmountOutOfBounds { .. })
        ));

        let penny = parse_money("0.01", "USD").unwrap();
        assert!(matches!(
            checked_add(&max, &penny),
            Err(LucyError::AmountOutOfBounds { .. })
        ));
    }

    #[test]
    fn rejects_zero_and_negative_in_positive_parser() {
        assert_eq!(
            parse_positive_money("0.00", "USD"),
            Err(LucyError::NonPositiveAmount)
        );
        assert_eq!(
            parse_positive_money("-1.00", "USD"),
            Err(LucyError::NegativeAmountNotAllowed)
        );
    }

    #[test]
    fn detects_currency_mismatch_in_arithmetic() {
        let usd = Money::new(100, "USD").unwrap();
        let zar = Money::new(100, "ZAR").unwrap();
        assert!(matches!(
            checked_add(&usd, &zar),
            Err(LucyError::CurrencyMismatch { .. })
        ));
        assert!(matches!(
            sum_money(&[usd, zar], "USD"),
            Err(LucyError::CurrencyMismatch { .. })
        ));
    }

    #[test]
    fn formats_negative_sub_unit_amounts_correctly() {
        let m = Money::new(-5, "USD").unwrap();
        assert_eq!(format_plain_decimal(&m).unwrap(), "-0.05");
    }
}
