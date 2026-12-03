use core::fmt;

/// Explicit domain and validation errors returned by `lucy-core`.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Error)]
pub enum LucyError {
    EmptyField {
        field: String,
    },
    FieldTooLong {
        field: String,
        max_len: u32,
    },
    UnsupportedCurrency {
        code: String,
    },
    CurrencyMismatch {
        expected: String,
        actual: String,
    },
    InvalidMoneyFormat {
        input: String,
    },
    TooManyDecimalPlaces {
        currency: String,
        max_decimals: u8,
    },
    NonPositiveAmount,
    NegativeAmountNotAllowed,
    AmountOutOfBounds {
        max_minor: i64,
    },
    ArithmeticOverflow,
    GoalArchived,
    InvalidTargetAmount,
    InsufficientGoalBalance {
        available_minor: i64,
        requested_minor: i64,
    },
    NegativeRunningBalance {
        entry_id: String,
        balance_after_minor: i64,
    },
    EntryNotFound {
        entry_id: String,
    },
    DuplicateEntryId {
        entry_id: String,
    },
    DuplicateTransactionId {
        txn_id: String,
    },
    InvalidLocalDate {
        date: String,
    },
    InvalidTimezoneId {
        timezone_id: String,
    },
    InvalidGoalIdMismatch {
        expected_goal_id: String,
        actual_goal_id: String,
    },
    AlreadyClaimedToday {
        local_date: String,
    },
    ClaimDateBeforeLastClaim {
        last_claim_date: String,
        attempted_date: String,
    },
    InvalidHourOfDay {
        hour: u8,
    },
    InvalidRewardAmount,
    InvalidExchangeRate {
        rate: String,
    },
    InvalidShopItem {
        item_id: String,
    },
    ItemAlreadyOwned {
        item_id: String,
    },
    InsufficientCoins {
        available: i64,
        required: i64,
    },
    InvalidMission {
        mission_id: String,
    },
    MissionNotReady {
        mission_id: String,
    },
    MissionAlreadyClaimed {
        claim_key: String,
    },
    InvalidLesson {
        lesson_id: String,
    },
    LessonAlreadyCompleted {
        lesson_id: String,
    },
    LessonAnswerIncorrect {
        lesson_id: String,
    },
    InvalidCollectible {
        collectible_id: String,
    },
}

impl fmt::Display for LucyError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::EmptyField { field } => write!(f, "Field '{field}' must not be empty"),
            Self::FieldTooLong { field, max_len } => {
                write!(f, "Field '{field}' exceeds maximum length of {max_len}")
            }
            Self::UnsupportedCurrency { code } => write!(f, "Unsupported currency code: {code}"),
            Self::CurrencyMismatch { expected, actual } => {
                write!(f, "Currency mismatch: expected {expected}, got {actual}")
            }
            Self::InvalidMoneyFormat { input } => write!(f, "Invalid money format: '{input}'"),
            Self::TooManyDecimalPlaces {
                currency,
                max_decimals,
            } => write!(
                f,
                "Too many decimal places for {currency}: maximum allowed is {max_decimals}"
            ),
            Self::NonPositiveAmount => write!(f, "Amount must be greater than zero"),
            Self::NegativeAmountNotAllowed => write!(f, "Negative amount is not allowed"),
            Self::AmountOutOfBounds { max_minor } => {
                write!(f, "Amount exceeds maximum supported minor units ({max_minor})")
            }
            Self::ArithmeticOverflow => write!(f, "Monetary arithmetic overflow"),
            Self::GoalArchived => write!(f, "Cannot modify entries on an archived goal"),
            Self::InvalidTargetAmount => write!(f, "Goal target amount must be greater than zero"),
            Self::InsufficientGoalBalance {
                available_minor,
                requested_minor,
            } => write!(
                f,
                "Insufficient goal balance: available {available_minor}, requested {requested_minor}"
            ),
            Self::NegativeRunningBalance {
                entry_id,
                balance_after_minor,
            } => write!(
                f,
                "Operation would leave negative running balance ({balance_after_minor}) at entry '{entry_id}'"
            ),
            Self::EntryNotFound { entry_id } => write!(f, "Goal entry '{entry_id}' not found"),
            Self::DuplicateEntryId { entry_id } => {
                write!(f, "Duplicate goal entry id '{entry_id}'")
            }
            Self::DuplicateTransactionId { txn_id } => {
                write!(f, "Duplicate transaction id '{txn_id}'")
            }
            Self::InvalidLocalDate { date } => {
                write!(f, "Invalid local calendar date (expected YYYY-MM-DD): '{date}'")
            }
            Self::InvalidTimezoneId { timezone_id } => {
                write!(f, "Invalid IANA timezone id: '{timezone_id}'")
            }
            Self::InvalidGoalIdMismatch {
                expected_goal_id,
                actual_goal_id,
            } => write!(
                f,
                "Entry belongs to goal '{actual_goal_id}', expected '{expected_goal_id}'"
            ),
            Self::AlreadyClaimedToday { local_date } => {
                write!(f, "Daily reward already claimed for {local_date}")
            }
            Self::ClaimDateBeforeLastClaim {
                last_claim_date,
                attempted_date,
            } => write!(
                f,
                "Claim date '{attempted_date}' is before last claim date '{last_claim_date}'"
            ),
            Self::InvalidHourOfDay { hour } => {
                write!(f, "Invalid local hour of day: {hour} (expected 0..23)")
            }
            Self::InvalidRewardAmount => write!(f, "Invalid negative reward tally or amount"),
            Self::InvalidExchangeRate { rate } => write!(f, "Invalid exchange rate: '{rate}'"),
            Self::InvalidShopItem { item_id } => write!(f, "Invalid shop item: '{item_id}'"),
            Self::ItemAlreadyOwned { item_id } => write!(f, "Shop item '{item_id}' is already owned"),
            Self::InsufficientCoins {
                available,
                required,
            } => write!(
                f,
                "Insufficient coins: available {available}, required {required}"
            ),
            Self::InvalidMission { mission_id } => {
                write!(f, "Unknown mission '{mission_id}'")
            }
            Self::MissionNotReady { mission_id } => {
                write!(f, "Mission '{mission_id}' has not reached its next target yet")
            }
            Self::MissionAlreadyClaimed { claim_key } => {
                write!(f, "Mission reward '{claim_key}' has already been claimed")
            }
            Self::InvalidLesson { lesson_id } => {
                write!(f, "Unknown financial concept lesson '{lesson_id}'")
            }
            Self::LessonAlreadyCompleted { lesson_id } => {
                write!(f, "Lesson '{lesson_id}' has already been completed")
            }
            Self::LessonAnswerIncorrect { lesson_id } => {
                write!(f, "Selected quiz answer is incorrect for lesson '{lesson_id}'")
            }
            Self::InvalidCollectible { collectible_id } => {
                write!(f, "Unknown collectible '{collectible_id}'")
            }
        }
    }
}

impl std::error::Error for LucyError {}
