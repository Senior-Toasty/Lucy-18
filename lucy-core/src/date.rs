use crate::errors::LucyError;

const MAX_TIMEZONE_LEN: usize = 64;

/// Plain local calendar date without clock or timezone side effects.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord)]
pub struct LocalDate {
    pub year: i32,
    pub month: u8,
    pub day: u8,
}

impl LocalDate {
    pub fn to_iso_string(&self) -> String {
        format!("{:04}-{:02}-{:02}", self.year, self.month, self.day)
    }
}

pub fn is_leap_year(year: i32) -> bool {
    (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
}

pub fn days_in_month(year: i32, month: u8) -> Option<u8> {
    match month {
        1 | 3 | 5 | 7 | 8 | 10 | 12 => Some(31),
        4 | 6 | 9 | 11 => Some(30),
        2 => Some(if is_leap_year(year) { 29 } else { 28 }),
        _ => None,
    }
}

/// Validates an ISO-8601 `YYYY-MM-DD` calendar date strictly.
pub fn parse_iso_date(input: &str) -> Result<LocalDate, LucyError> {
    let trimmed = input.trim();
    let parts: Vec<&str> = trimmed.split('-').collect();
    if parts.len() != 3 || parts[0].len() != 4 || parts[1].len() != 2 || parts[2].len() != 2 {
        return Err(LucyError::InvalidLocalDate {
            date: input.to_string(),
        });
    }
    if !parts.iter().all(|p| p.bytes().all(|b| b.is_ascii_digit())) {
        return Err(LucyError::InvalidLocalDate {
            date: input.to_string(),
        });
    }

    let year: i32 = parts[0].parse().map_err(|_| LucyError::InvalidLocalDate {
        date: input.to_string(),
    })?;
    let month: u8 = parts[1].parse().map_err(|_| LucyError::InvalidLocalDate {
        date: input.to_string(),
    })?;
    let day: u8 = parts[2].parse().map_err(|_| LucyError::InvalidLocalDate {
        date: input.to_string(),
    })?;

    if !(1900..=9999).contains(&year) {
        return Err(LucyError::InvalidLocalDate {
            date: input.to_string(),
        });
    }

    let max_day = days_in_month(year, month).ok_or_else(|| LucyError::InvalidLocalDate {
        date: input.to_string(),
    })?;
    if day == 0 || day > max_day {
        return Err(LucyError::InvalidLocalDate {
            date: input.to_string(),
        });
    }

    Ok(LocalDate { year, month, day })
}

/// Validates a non-empty IANA timezone identifier (e.g. `Africa/Johannesburg`, `UTC`, `America/Los_Angeles`).
pub fn validate_timezone_id(input: &str) -> Result<String, LucyError> {
    let trimmed = input.trim();
    if trimmed.is_empty()
        || trimmed.len() > MAX_TIMEZONE_LEN
        || !trimmed
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || matches!(b, b'/' | b'_' | b'-' | b'+'))
    {
        return Err(LucyError::InvalidTimezoneId {
            timezone_id: input.to_string(),
        });
    }
    Ok(trimmed.to_string())
}

/// Converts a `LocalDate` to days since Unix epoch (1970-01-01) using Howard Hinnant's civil algorithm.
pub fn to_days_since_epoch(date: LocalDate) -> i64 {
    let y = i64::from(date.year) - i64::from(date.month <= 2);
    let era = if y >= 0 { y } else { y - 399 } / 400;
    let yoe = y - era * 400; // [0, 399]
    let m = i64::from(date.month);
    let d = i64::from(date.day);
    let doy = (153 * (if m > 2 { m - 3 } else { m + 9 }) + 2) / 5 + d - 1; // [0, 365]
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy; // [0, 146096]
    era * 146_097 + doe - 719_468
}

/// Converts days since Unix epoch back to a `LocalDate`, enforcing the supported year range (1900..=9999).
pub fn from_days_since_epoch(days: i64) -> Result<LocalDate, LucyError> {
    let z = days
        .checked_add(719_468)
        .ok_or(LucyError::ArithmeticOverflow)?;
    let era = if z >= 0 { z } else { z - 146_096 } / 146_097;
    let doe = z - era * 146_097; // [0, 146096]
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365; // [0, 399]
    let y = yoe + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100); // [0, 365]
    let mp = (5 * doy + 2) / 153; // [0, 11]
    let d = doy - (153 * mp + 2) / 5 + 1; // [1, 31]
    let m = if mp < 10 { mp + 3 } else { mp - 9 }; // [1, 12]
    let year_i64 = y + i64::from(m <= 2);
    if !(1900..=9999).contains(&year_i64) {
        return Err(LucyError::InvalidLocalDate {
            date: format!("{year_i64:04}-{m:02}-{d:02}"),
        });
    }
    Ok(LocalDate {
        year: year_i64 as i32,
        month: m as u8,
        day: d as u8,
    })
}

/// Returns `(to_iso - from_iso)` in whole calendar days (`> 0` when `to_iso` is after `from_iso`).
pub fn days_between(from_iso: &str, to_iso: &str) -> Result<i64, LucyError> {
    let from = parse_iso_date(from_iso)?;
    let to = parse_iso_date(to_iso)?;
    Ok(to_days_since_epoch(to) - to_days_since_epoch(from))
}

/// Adds `delta_days` calendar days to `iso_date` and returns a formatted `YYYY-MM-DD` string.
pub fn add_days(iso_date: &str, delta_days: i32) -> Result<String, LucyError> {
    let date = parse_iso_date(iso_date)?;
    let shifted = to_days_since_epoch(date)
        .checked_add(i64::from(delta_days))
        .ok_or(LucyError::ArithmeticOverflow)?;
    Ok(from_days_since_epoch(shifted)?.to_iso_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn validates_leap_years_and_month_lengths() {
        assert_eq!(
            parse_iso_date("2024-02-29").unwrap(),
            LocalDate {
                year: 2024,
                month: 2,
                day: 29
            }
        );
        assert!(matches!(
            parse_iso_date("2023-02-29"),
            Err(LucyError::InvalidLocalDate { .. })
        ));
        assert!(matches!(
            parse_iso_date("2000-02-29"),
            Ok(LocalDate {
                year: 2000,
                month: 2,
                day: 29
            })
        ));
        assert!(matches!(
            parse_iso_date("1900-02-29"),
            Err(LucyError::InvalidLocalDate { .. })
        ));
        assert!(matches!(
            parse_iso_date("2026-04-31"),
            Err(LucyError::InvalidLocalDate { .. })
        ));
        assert!(matches!(
            parse_iso_date("2026-13-01"),
            Err(LucyError::InvalidLocalDate { .. })
        ));
    }

    #[test]
    fn validates_timezone_identifiers() {
        assert_eq!(
            validate_timezone_id("  America/Los_Angeles ").unwrap(),
            "America/Los_Angeles"
        );
        assert_eq!(validate_timezone_id("UTC").unwrap(), "UTC");
        assert!(matches!(
            validate_timezone_id(""),
            Err(LucyError::InvalidTimezoneId { .. })
        ));
        assert!(matches!(
            validate_timezone_id("America/New York"),
            Err(LucyError::InvalidTimezoneId { .. })
        ));
    }

    #[test]
    fn civil_date_arithmetic_handles_leap_days_and_year_boundaries() {
        assert_eq!(
            to_days_since_epoch(parse_iso_date("1970-01-01").unwrap()),
            0
        );
        assert_eq!(days_between("2024-02-28", "2024-03-01").unwrap(), 2);
        assert_eq!(days_between("2023-02-28", "2023-03-01").unwrap(), 1);
        assert_eq!(days_between("2026-12-01", "2026-11-30").unwrap(), -1);
        assert_eq!(add_days("2024-02-28", 1).unwrap(), "2024-02-29");
        assert_eq!(add_days("2023-02-28", 1).unwrap(), "2023-03-01");
        assert_eq!(add_days("2026-12-31", 1).unwrap(), "2027-01-01");
        assert_eq!(add_days("2026-01-01", -1).unwrap(), "2025-12-31");
        assert_eq!(add_days("2026-11-29", 7).unwrap(), "2026-12-06");
    }
}
