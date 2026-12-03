use crate::errors::LucyError;
use crate::levels::level_info;
use crate::money::currency_exponent;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, uniffi::Enum)]
pub enum AchievementRarity {
    Common,
    Uncommon,
    Rare,
    Epic,
    Legendary,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum AchievementConditionType {
    TransactionsCount,
    SavingsTotal,
    StreakDays,
    GoalsCreated,
    GoalsCompleted,
    BudgetsCreated,
    BudgetMonthsUnder,
    LevelReached,
    TimeLogged,
    SingleTransaction,
    BalanceRecovery,
    IncomeCount,
    ExpenseCount,
    DistinctTxnDays,
    DistinctCategoriesUsed,
    CategoriesTotal,
    ContributionsCount,
    TotalIncomeMinor,
    TotalExpenseMinor,
    LongestStreakDays,
    DailyClaimsTotal,
    TotalCoinsEarned,
    SingleIncome,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct AchievementDefinition {
    pub code: String,
    pub name: String,
    pub description: String,
    pub icon: String,
    pub rarity: AchievementRarity,
    pub xp_reward: i64,
    pub coin_reward: i64,
    pub condition_type: AchievementConditionType,
    pub condition_value: i64,
    pub is_secret: bool,
    pub requires_budgets: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct StatsSnapshot {
    pub currency: String,
    pub transactions_count: u64,
    pub total_saved_active_minor: i64,
    pub current_streak: u32,
    pub goals_created: u32,
    pub goals_completed: u32,
    pub budgets_created: u32,
    pub budget_months_under: u32,
    pub total_xp: i64,
    pub local_hour: Option<u8>,
    pub txn_amount_minor: Option<i64>,
    pub txn_is_expense: bool,
    pub previous_net_cashflow_minor: Option<i64>,
    pub new_net_cashflow_minor: Option<i64>,
    pub income_count: u64,
    pub expense_count: u64,
    pub distinct_txn_days: u32,
    pub distinct_categories_used: u32,
    pub categories_total: u32,
    pub contributions_count: u64,
    pub total_income_minor: i64,
    pub total_expense_minor: i64,
    pub longest_streak: u32,
    pub daily_claims_total: u32,
    pub total_coins_earned: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct AchievementUnlockPlan {
    pub achievement: AchievementDefinition,
    pub idempotency_key: String,
}

#[allow(clippy::too_many_arguments)]
fn def(
    code: &str,
    name: &str,
    description: &str,
    icon: StringOrStr,
    rarity: AchievementRarity,
    xp_reward: i64,
    coin_reward: i64,
    condition_type: AchievementConditionType,
    condition_value: i64,
    is_secret: bool,
    requires_budgets: bool,
) -> AchievementDefinition {
    AchievementDefinition {
        code: code.to_string(),
        name: name.to_string(),
        description: description.to_string(),
        icon: icon.to_string(),
        rarity,
        xp_reward,
        coin_reward,
        condition_type,
        condition_value,
        is_secret,
        requires_budgets,
    }
}

type StringOrStr = &'static str;

/// Complete 250-badge catalog:
/// - First 31 badges preserve Bible §E.7 exact codes, thresholds, XP, and coins.
/// - Additional 219 unique badges span Saving, Consistency, Goals, Transactions,
///   Personal Milestones (up to Level 1,000), Learning, Long-Term Progress, Organisation, Daily Engagement, and Secrets.
#[rustfmt::skip]
pub fn all_achievements() -> Vec<AchievementDefinition> {
    use AchievementConditionType as C;
    use AchievementRarity as R;
    vec![
        // ==========================================
        // ORIGINAL 31 BADGES (Bible §E.7 — PRESERVED)
        // ==========================================
        def("first_step", "First Step", "Log your first transaction", "👣", R::Common, 25, 10, C::TransactionsCount, 1, false, false),
        def("getting_started", "Getting Started", "Log 10 transactions", "📝", R::Common, 50, 25, C::TransactionsCount, 10, false, false),
        def("budget_tracker", "Budget Tracker", "Log 50 transactions", "📊", R::Uncommon, 150, 75, C::TransactionsCount, 50, false, false),
        def("money_mindful", "Money Mindful", "Log 100 transactions", "🧠", R::Rare, 300, 150, C::TransactionsCount, 100, false, false),
        def("accountant_mode", "Accountant Mode", "Log 500 transactions", "🧮", R::Epic, 600, 300, C::TransactionsCount, 500, false, false),
        def("finance_master", "Finance Master", "Log 1,000 transactions", "👑", R::Legendary, 1250, 625, C::TransactionsCount, 1000, false, false),

        def("penny_pincher", "Penny Pincher", "Save 100 across your active goals", "🪙", R::Common, 50, 25, C::SavingsTotal, 100, false, false),
        def("piggy_bank", "Piggy Bank Pro", "Save 1,000 across your active goals", "🐷", R::Uncommon, 150, 75, C::SavingsTotal, 1000, false, false),
        def("nest_egg", "Nest Egg", "Save 5,000 across your active goals", "🥚", R::Rare, 300, 150, C::SavingsTotal, 5000, false, false),
        def("vault_keeper", "Vault Keeper", "Save 10,000 across your active goals", "🏦", R::Epic, 600, 300, C::SavingsTotal, 10000, false, false),
        def("wealth_builder", "Wealth Builder", "Save 50,000 across your active goals", "💎", R::Legendary, 1250, 625, C::SavingsTotal, 50000, false, false),

        def("week_warrior", "Week Warrior", "Maintain a 7-day daily claim streak", "🔥", R::Common, 100, 50, C::StreakDays, 7, false, false),
        def("fortnight_focus", "Fortnight Focus", "Maintain a 14-day daily claim streak", "⚡", R::Uncommon, 200, 100, C::StreakDays, 14, false, false),
        def("monthly_master", "Monthly Master", "Maintain a 30-day daily claim streak", "🌟", R::Rare, 400, 200, C::StreakDays, 30, false, false),
        def("quarterly_champ", "Quarterly Champion", "Maintain a 90-day daily claim streak", "🏅", R::Epic, 750, 375, C::StreakDays, 90, false, false),
        def("year_legend", "Year-Round Legend", "Maintain a 365-day daily claim streak", "🏆", R::Epic, 1200, 600, C::StreakDays, 365, false, false),

        def("goal_getter", "Goal Getter", "Create your first savings goal", "🎯", R::Common, 50, 25, C::GoalsCreated, 1, false, false),
        def("goal_crusher", "Goal Crusher", "Complete your first savings goal", "💪", R::Uncommon, 150, 75, C::GoalsCompleted, 1, false, false),
        def("ambitious", "Ambitious Saver", "Complete 5 savings goals", "🚀", R::Rare, 400, 200, C::GoalsCompleted, 5, false, false),
        def("dream_achiever", "Dream Achiever", "Complete 10 savings goals", "✨", R::Epic, 750, 375, C::GoalsCompleted, 10, false, false),

        def("first_budget", "Budget Beginner", "Create your first monthly budget", "📋", R::Common, 50, 25, C::BudgetsCreated, 1, false, true),
        def("under_budget", "Under Budget", "Stay under budget for 1 month", "🛡️", R::Uncommon, 150, 75, C::BudgetMonthsUnder, 1, false, true),
        def("frugal_master", "Frugal Master", "Stay under budget for 6 months", "🎖️", R::Rare, 500, 250, C::BudgetMonthsUnder, 6, false, true),

        def("rising_star", "Rising Star", "Reach Level 10", "⭐", R::Common, 100, 50, C::LevelReached, 10, false, false),
        def("skilled_saver", "Skilled Saver", "Reach Level 25", "💫", R::Uncommon, 250, 125, C::LevelReached, 25, false, false),
        def("veteran", "Veteran", "Reach Level 50", "🎗️", R::Rare, 500, 250, C::LevelReached, 50, false, false),
        def("century_club", "Century Club", "Reach Level 100", "💯", R::Epic, 1000, 500, C::LevelReached, 100, false, false),

        def("early_bird", "Early Bird", "Log a transaction between 5am and 9am", "🐦", R::Common, 100, 50, C::TimeLogged, 6, true, false),
        def("night_owl", "Night Owl", "Log a transaction between midnight and 5am", "🦉", R::Uncommon, 150, 70, C::TimeLogged, 2, true, false),
        def("big_spender", "Big Spender", "Log a single expense of 10,000 or more", "💸", R::Rare, 250, 125, C::SingleTransaction, 10000, true, false),
        def("comeback_kid", "Comeback Kid", "Recover from a negative net cashflow back to zero or positive", "🔄", R::Rare, 250, 125, C::BalanceRecovery, 1, true, false),

        // ==========================================
        // STAGE 10 EXPANSION — 210 UNIQUE BADGES
        // ==========================================

        // 1. SAVING (20 new)
        def("coin_jar_start", "Coin Jar Starter", "Save 25 across your active goals", "🫙", R::Common, 25, 15, C::SavingsTotal, 25, false, false),
        def("copper_stash", "Copper Stash", "Save 50 across your active goals", "🥉", R::Common, 40, 20, C::SavingsTotal, 50, false, false),
        def("silver_cushion", "Silver Cushion", "Save 250 across your active goals", "🥈", R::Common, 75, 35, C::SavingsTotal, 250, false, false),
        def("half_k_haven", "Half-K Haven", "Save 500 across your active goals", "🛟", R::Uncommon, 100, 50, C::SavingsTotal, 500, false, false),
        def("rainy_day_ready", "Rainy Day Ready", "Save 750 across your active goals", "☂️", R::Uncommon, 125, 65, C::SavingsTotal, 750, false, false),
        def("emerald_reserve", "Emerald Reserve", "Save 2,000 across your active goals", "💚", R::Uncommon, 180, 90, C::SavingsTotal, 2000, false, false),
        def("golden_harbor", "Golden Harbor", "Save 3,000 across your active goals", "⚓", R::Rare, 240, 120, C::SavingsTotal, 3000, false, false),
        def("safety_net_pro", "Safety Net Pro", "Save 7,500 across your active goals", "🕸️", R::Rare, 360, 180, C::SavingsTotal, 7500, false, false),
        def("fortress_fund", "Fortress Fund", "Save 15,000 across your active goals", "🏰", R::Epic, 650, 325, C::SavingsTotal, 15000, false, false),
        def("quarter_lac_vault", "Quarter-Century Vault", "Save 25,000 across your active goals", "🔐", R::Epic, 800, 400, C::SavingsTotal, 25000, false, false),
        def("horizon_fund", "Horizon Fund", "Save 35,000 across your active goals", "🌅", R::Epic, 950, 475, C::SavingsTotal, 35000, false, false),
        def("beacon_reserve", "Beacon Reserve", "Save 75,000 across your active goals", "🗼", R::Legendary, 1400, 700, C::SavingsTotal, 75000, false, false),
        def("centurion_stash", "Centurion Stash", "Save 100,000 across your active goals", "🏛️", R::Legendary, 1600, 800, C::SavingsTotal, 100000, false, false),
        def("emerald_crown_vault", "Emerald Crown Vault", "Save 250,000 across your active goals", "👑", R::Legendary, 2000, 1000, C::SavingsTotal, 250000, false, false),
        def("sovereign_reserve", "Sovereign Reserve", "Save 500,000 across your active goals", "🦅", R::Legendary, 2500, 1250, C::SavingsTotal, 500000, false, false),
        def("treasury_apex", "Treasury Apex", "Save 1,000,000 across your active goals", "🌌", R::Legendary, 3500, 1750, C::SavingsTotal, 1000000, false, false),
        def("deposit_spark", "Deposit Spark", "Make your first goal contribution", "➕", R::Common, 30, 15, C::ContributionsCount, 1, false, false),
        def("steady_feeder", "Steady Feeder", "Make 5 goal contributions", "🌱", R::Common, 60, 30, C::ContributionsCount, 5, false, false),
        def("compound_habit", "Compound Habit", "Make 25 goal contributions", "🌿", R::Uncommon, 160, 80, C::ContributionsCount, 25, false, false),
        def("vault_regular", "Vault Regular", "Make 50 goal contributions", "🌳", R::Rare, 280, 140, C::ContributionsCount, 50, false, false),

        // 2. FINANCIAL CONSISTENCY (22 new)
        def("two_day_rhythm", "Two-Day Rhythm", "Log transactions on 2 distinct days", "📆", R::Common, 30, 15, C::DistinctTxnDays, 2, false, false),
        def("three_day_cadence", "Three-Day Cadence", "Log transactions on 3 distinct days", "🗓️", R::Common, 45, 25, C::DistinctTxnDays, 3, false, false),
        def("five_day_focus", "Five-Day Focus", "Log transactions on 5 distinct days", "⏱️", R::Common, 65, 35, C::DistinctTxnDays, 5, false, false),
        def("full_week_ledger", "Full Week Ledger", "Log transactions on 7 distinct days", "📅", R::Common, 90, 45, C::DistinctTxnDays, 7, false, false),
        def("ten_day_habit", "Ten-Day Habit", "Log transactions on 10 distinct days", "🧭", R::Uncommon, 120, 60, C::DistinctTxnDays, 10, false, false),
        def("two_week_keeper", "Two-Week Keeper", "Log transactions on 14 distinct days", "🕰️", R::Uncommon, 150, 75, C::DistinctTxnDays, 14, false, false),
        def("three_week_builder", "Three-Week Builder", "Log transactions on 21 distinct days", "🧱", R::Uncommon, 210, 105, C::DistinctTxnDays, 21, false, false),
        def("month_of_clarity", "Month of Clarity", "Log transactions on 30 distinct days", "🔮", R::Rare, 300, 150, C::DistinctTxnDays, 30, false, false),
        def("forty_five_steady", "Forty-Five Steady", "Log transactions on 45 distinct days", "📐", R::Rare, 380, 190, C::DistinctTxnDays, 45, false, false),
        def("two_month_anchor", "Two-Month Anchor", "Log transactions on 60 distinct days", "🪨", R::Rare, 460, 230, C::DistinctTxnDays, 60, false, false),
        def("seventy_five_pulse", "Seventy-Five Pulse", "Log transactions on 75 distinct days", "💓", R::Rare, 540, 270, C::DistinctTxnDays, 75, false, false),
        def("quarter_year_chronicler", "Quarter Chronicler", "Log transactions on 90 distinct days", "📓", R::Epic, 650, 325, C::DistinctTxnDays, 90, false, false),
        def("four_month_flow", "Four-Month Flow", "Log transactions on 120 distinct days", "🌊", R::Epic, 780, 390, C::DistinctTxnDays, 120, false, false),
        def("five_month_craft", "Five-Month Craft", "Log transactions on 150 distinct days", "🛠️", R::Epic, 900, 450, C::DistinctTxnDays, 150, false, false),
        def("half_year_historian", "Half-Year Historian", "Log transactions on 180 distinct days", "📜", R::Epic, 1050, 525, C::DistinctTxnDays, 180, false, false),
        def("eight_month_anchor", "Eight-Month Guardian", "Log transactions on 240 distinct days", "🛡️", R::Legendary, 1250, 625, C::DistinctTxnDays, 240, false, false),
        def("three_hundred_days", "Three Hundred Days", "Log transactions on 300 distinct days", "🌞", R::Legendary, 1500, 750, C::DistinctTxnDays, 300, false, false),
        def("solar_year_ledger", "Solar Year Ledger", "Log transactions on 365 distinct days", "🌍", R::Legendary, 1800, 900, C::DistinctTxnDays, 365, false, false),
        def("five_hundred_days", "Five Hundred Mornings", "Log transactions on 500 distinct days", "🏔️", R::Legendary, 2200, 1100, C::DistinctTxnDays, 500, false, false),
        def("two_year_chronicler", "Two-Year Chronicler", "Log transactions on 730 distinct days", "⏳", R::Legendary, 2800, 1400, C::DistinctTxnDays, 730, false, false),
        def("millennium_days", "Thousand-Day Steward", "Log transactions on 1,000 distinct days", "🌠", R::Legendary, 3500, 1750, C::DistinctTxnDays, 1000, false, false),
        def("balanced_flow_pair", "First Income & Expense", "Log at least 1 income and 1 expense", "⚖️", R::Common, 40, 20, C::ExpenseCount, 1, false, false),

        // 3. GOAL PROGRESSION (22 new)
        def("goal_planner", "Goal Planner", "Create 2 savings goals", "🗺️", R::Common, 70, 35, C::GoalsCreated, 2, false, false),
        def("goal_trio", "Goal Trio", "Create 3 savings goals", "🎲", R::Common, 95, 50, C::GoalsCreated, 3, false, false),
        def("bucket_list_five", "Five Horizons", "Create 5 savings goals", "🖐️", R::Uncommon, 140, 70, C::GoalsCreated, 5, false, false),
        def("blueprint_ten", "Blueprint Ten", "Create 10 savings goals", "📐", R::Rare, 260, 130, C::GoalsCreated, 10, false, false),
        def("vision_fifteen", "Vision Fifteen", "Create 15 savings goals", "🔭", R::Rare, 360, 180, C::GoalsCreated, 15, false, false),
        def("goal_architect_25", "Goal Architect", "Create 25 savings goals", "🏗️", R::Epic, 550, 275, C::GoalsCreated, 25, false, false),
        def("double_victory", "Double Victory", "Complete 2 savings goals", "✌️", R::Uncommon, 200, 100, C::GoalsCompleted, 2, false, false),
        def("hat_trick_saver", "Hat Trick Saver", "Complete 3 savings goals", "🎩", R::Uncommon, 275, 140, C::GoalsCompleted, 3, false, false),
        def("seven_summits", "Seven Summits", "Complete 7 savings goals", "⛰️", R::Rare, 520, 260, C::GoalsCompleted, 7, false, false),
        def("dozen_dreams", "Dozen Dreams", "Complete 12 savings goals", "🌟", R::Epic, 850, 425, C::GoalsCompleted, 12, false, false),
        def("fifteen_finishes", "Fifteen Finishes", "Complete 15 savings goals", "🏁", R::Epic, 1050, 525, C::GoalsCompleted, 15, false, false),
        def("twenty_triumphs", "Twenty Triumphs", "Complete 20 savings goals", "🏅", R::Legendary, 1400, 700, C::GoalsCompleted, 20, false, false),
        def("twenty_five_wins", "Silver Jubilee Wins", "Complete 25 savings goals", "🥂", R::Legendary, 1750, 875, C::GoalsCompleted, 25, false, false),
        def("fifty_milestones", "Fifty Completed Dreams", "Complete 50 savings goals", "🎆", R::Legendary, 2800, 1400, C::GoalsCompleted, 50, false, false),
        def("top_up_ten", "Top-Up Ten", "Make 10 goal contributions", "📥", R::Common, 80, 40, C::ContributionsCount, 10, false, false),
        def("goal_engine_15", "Goal Engine", "Make 15 goal contributions", "⚙️", R::Uncommon, 110, 55, C::ContributionsCount, 15, false, false),
        def("goal_sprinter_75", "Goal Sprinter", "Make 75 goal contributions", "🏃", R::Rare, 360, 180, C::ContributionsCount, 75, false, false),
        def("hundred_deposits", "Hundred Deposits", "Make 100 goal contributions", "💯", R::Rare, 450, 225, C::ContributionsCount, 100, false, false),
        def("deposit_150", "Dedicated Saver", "Make 150 goal contributions", "🧱", R::Epic, 600, 300, C::ContributionsCount, 150, false, false),
        def("deposit_250", "Vault Builder", "Make 250 goal contributions", "🏦", R::Epic, 850, 425, C::ContributionsCount, 250, false, false),
        def("deposit_350", "Treasury Feeder", "Make 350 goal contributions", "💎", R::Legendary, 1150, 575, C::ContributionsCount, 350, false, false),
        def("deposit_500", "Five Hundred Boosts", "Make 500 goal contributions", "🚀", R::Legendary, 1500, 750, C::ContributionsCount, 500, false, false),

        // 4. TRANSACTION MANAGEMENT (28 new)
        def("five_entries", "High Five Ledger", "Log 5 transactions", "🖐️", R::Common, 35, 15, C::TransactionsCount, 5, false, false),
        def("twenty_five_entries", "Quarter-Hundred Log", "Log 25 transactions", "📒", R::Common, 90, 45, C::TransactionsCount, 25, false, false),
        def("seventy_five_entries", "Steady Bookkeeper", "Log 75 transactions", "📑", R::Uncommon, 210, 105, C::TransactionsCount, 75, false, false),
        def("one_fifty_entries", "Ledger Regular", "Log 150 transactions", "🗂️", R::Rare, 340, 170, C::TransactionsCount, 150, false, false),
        def("two_fifty_entries", "Quarter-K Chronicler", "Log 250 transactions", "📚", R::Rare, 420, 210, C::TransactionsCount, 250, false, false),
        def("three_fifty_entries", "Three-Fifty Keeper", "Log 350 transactions", "🧾", R::Epic, 500, 250, C::TransactionsCount, 350, false, false),
        def("seven_fifty_entries", "Archive Maestro", "Log 750 transactions", "🗃️", R::Epic, 850, 425, C::TransactionsCount, 750, false, false),
        def("fifteen_hundred_entries", "Grand Archivist", "Log 1,500 transactions", "🏛️", R::Legendary, 1500, 750, C::TransactionsCount, 1500, false, false),
        def("two_thousand_entries", "Dual-Millennium Log", "Log 2,000 transactions", "💠", R::Legendary, 1900, 950, C::TransactionsCount, 2000, false, false),
        def("two_five_hundred_entries", "Supreme Ledger", "Log 2,500 transactions", "🛸", R::Legendary, 2400, 1200, C::TransactionsCount, 2500, false, false),

        def("first_paycheck", "First Inflow", "Log your first income transaction", "💵", R::Common, 30, 15, C::IncomeCount, 1, false, false),
        def("five_incomes", "Payday Rhythm", "Log 5 income transactions", "💳", R::Common, 65, 30, C::IncomeCount, 5, false, false),
        def("fifteen_incomes", "Reliable Earner", "Log 15 income transactions", "💼", R::Uncommon, 120, 60, C::IncomeCount, 15, false, false),
        def("thirty_incomes", "Steady Stream", "Log 30 income transactions", "🌊", R::Rare, 220, 110, C::IncomeCount, 30, false, false),
        def("fifty_incomes", "Fifty Paydays", "Log 50 income transactions", "🏦", R::Rare, 320, 160, C::IncomeCount, 50, false, false),
        def("hundred_incomes", "Hundred Inflows", "Log 100 income transactions", "🪙", R::Epic, 520, 260, C::IncomeCount, 100, false, false),
        def("two_fifty_incomes", "Prosperity Engine", "Log 250 income transactions", "🌟", R::Legendary, 950, 475, C::IncomeCount, 250, false, false),

        def("ten_expenses", "Receipt Collector", "Log 10 expense transactions", "🧾", R::Common, 45, 20, C::ExpenseCount, 10, false, false),
        def("twenty_five_expenses", "Spending Spotter", "Log 25 expense transactions", "🔍", R::Common, 80, 40, C::ExpenseCount, 25, false, false),
        def("fifty_expenses", "Expense Tracker", "Log 50 expense transactions", "🛒", R::Uncommon, 140, 70, C::ExpenseCount, 50, false, false),
        def("hundred_expenses", "Centurion Spender Log", "Log 100 expense transactions", "📋", R::Rare, 240, 120, C::ExpenseCount, 100, false, false),
        def("two_fifty_expenses", "Audit Ready", "Log 250 expense transactions", "🛡️", R::Epic, 450, 225, C::ExpenseCount, 250, false, false),
        def("five_hundred_expenses", "Receipt Titan", "Log 500 expense transactions", "🏛️", R::Epic, 750, 375, C::ExpenseCount, 500, false, false),

        def("income_1k", "First Thousand Earned", "Record 1,000 in total tracked income", "💹", R::Common, 80, 40, C::TotalIncomeMinor, 1000, false, false),
        def("income_10k", "Ten-K Milestone", "Record 10,000 in total tracked income", "📈", R::Uncommon, 220, 110, C::TotalIncomeMinor, 10000, false, false),
        def("income_50k", "Fifty-K Inflow", "Record 50,000 in total tracked income", "🏦", R::Rare, 480, 240, C::TotalIncomeMinor, 50000, false, false),
        def("income_100k", "Six-Figure Ledger", "Record 100,000 in total tracked income", "👑", R::Epic, 850, 425, C::TotalIncomeMinor, 100000, false, false),
        def("expense_10k_logged", "Ten-K Outflow Audited", "Track 10,000 in total expenses accurately", "🧮", R::Uncommon, 180, 90, C::TotalExpenseMinor, 10000, false, false),

        // 5. PERSONAL MILESTONES (20 new)
        def("level_2", "First Promotion", "Reach Level 2", "🌱", R::Common, 25, 15, C::LevelReached, 2, false, false),
        def("level_5", "Apprentice Saver", "Reach Level 5", "🪴", R::Common, 60, 30, C::LevelReached, 5, false, false),
        def("level_15", "Momentum Builder", "Reach Level 15", "🔥", R::Uncommon, 140, 70, C::LevelReached, 15, false, false),
        def("level_20", "Twentieth Tier", "Reach Level 20", "🏅", R::Uncommon, 200, 100, C::LevelReached, 20, false, false),
        def("level_30", "Seasoned Planner", "Reach Level 30", "🧭", R::Rare, 320, 160, C::LevelReached, 30, false, false),
        def("level_40", "Fortieth Crest", "Reach Level 40", "🛡️", R::Rare, 420, 210, C::LevelReached, 40, false, false),
        def("level_60", "Diamond Tier", "Reach Level 60", "💎", R::Epic, 650, 325, C::LevelReached, 60, false, false),
        def("level_75", "Three-Quarter Peak", "Reach Level 75", "🏔️", R::Epic, 800, 400, C::LevelReached, 75, false, false),
        def("level_80", "Eighty Ascent", "Reach Level 80", "🦅", R::Epic, 900, 450, C::LevelReached, 80, false, false),
        def("level_90", "Apex Approach", "Reach Level 90", "🌠", R::Legendary, 1000, 500, C::LevelReached, 90, false, false),
        def("level_125", "Beyond Century", "Reach Level 125", "🚀", R::Legendary, 1500, 750, C::LevelReached, 125, false, false),
        def("level_150", "Grand Paragon", "Reach Level 150", "👑", R::Legendary, 1850, 900, C::LevelReached, 150, false, false),
        def("level_200", "Bicentennial Saver", "Reach Level 200", "🌌", R::Legendary, 2400, 1200, C::LevelReached, 200, false, false),
        def("level_250", "Quarter-Millennium", "Reach Level 250", "🥉", R::Epic, 2800, 900, C::LevelReached, 250, false, false),
        def("level_300", "Three-Hundred Ascent", "Reach Level 300", "🥈", R::Epic, 3400, 1100, C::LevelReached, 300, false, false),
        def("level_400", "Four-Hundred Crest", "Reach Level 400", "🧭", R::Legendary, 4500, 1500, C::LevelReached, 400, false, false),
        def("level_500", "Halfway to Legend", "Reach Level 500", "🏛️", R::Legendary, 6000, 2000, C::LevelReached, 500, false, false),
        def("level_600", "Six-Hundred Sovereign", "Reach Level 600", "🛡️", R::Legendary, 7500, 2500, C::LevelReached, 600, false, false),
        def("level_750", "Three-Quarter Titan", "Reach Level 750", "🏔️", R::Legendary, 10000, 3200, C::LevelReached, 750, false, false),
        def("level_850", "Grand Steward Tier", "Reach Level 850", "👑", R::Legendary, 13000, 4200, C::LevelReached, 850, false, false),
        def("level_950", "Apex Horizon", "Reach Level 950", "☄️", R::Legendary, 17000, 5600, C::LevelReached, 950, false, false),
        def("level_1000", "Grand Millennium", "Reach the pinnacle at Level 1,000", "🌌", R::Legendary, 25000, 10000, C::LevelReached, 1000, false, false),
        def("coins_250", "Coin Pocket", "Earn 250 cumulative Lucy coins", "🪙", R::Common, 40, 20, C::TotalCoinsEarned, 250, false, false),
        def("coins_1000", "Coin Purse", "Earn 1,000 cumulative Lucy coins", "💰", R::Uncommon, 120, 60, C::TotalCoinsEarned, 1000, false, false),
        def("coins_2500", "Silver Pouch", "Earn 2,500 cumulative Lucy coins", "🎒", R::Rare, 240, 120, C::TotalCoinsEarned, 2500, false, false),
        def("coins_5000", "Gold Chest", "Earn 5,000 cumulative Lucy coins", "🧰", R::Rare, 400, 200, C::TotalCoinsEarned, 5000, false, false),
        def("coins_10000", "Royal Treasury", "Earn 10,000 cumulative Lucy coins", "🏰", R::Epic, 650, 325, C::TotalCoinsEarned, 10000, false, false),
        def("coins_25000", "Dragon Hoard", "Earn 25,000 cumulative Lucy coins", "🐉", R::Legendary, 1100, 550, C::TotalCoinsEarned, 25000, false, false),
        def("coins_50000", "Midas Vault", "Earn 50,000 cumulative Lucy coins", "✨", R::Legendary, 1800, 900, C::TotalCoinsEarned, 50000, false, false),

        // 6. LEARNING & DISCIPLINE (18 new)
        def("first_categorized", "First Label", "Categorize a transaction in your ledger", "🏷️", R::Common, 25, 10, C::DistinctCategoriesUsed, 1, false, false),
        def("dual_lens", "Dual Lens", "Use 2 distinct spending/income categories", "👓", R::Common, 40, 20, C::DistinctCategoriesUsed, 2, false, false),
        def("triple_lens", "Triple Lens", "Use 3 distinct categories in transactions", "🔺", R::Common, 60, 30, C::DistinctCategoriesUsed, 3, false, false),
        def("five_pillars", "Five Pillars", "Use 5 distinct categories in transactions", "🏛️", R::Uncommon, 100, 50, C::DistinctCategoriesUsed, 5, false, false),
        def("full_spectrum", "Full Spectrum", "Use 8 distinct categories in transactions", "🌈", R::Rare, 180, 90, C::DistinctCategoriesUsed, 8, false, false),
        def("budget_trio", "Budget Trio", "Create 3 monthly budgets", "📘", R::Uncommon, 120, 60, C::BudgetsCreated, 3, false, true),
        def("budget_five", "Budget Five", "Create 5 monthly budgets", "📗", R::Rare, 220, 110, C::BudgetsCreated, 5, false, true),
        def("budget_ten", "Master Planner", "Create 10 monthly budgets", "📙", R::Epic, 400, 200, C::BudgetsCreated, 10, false, true),
        def("under_budget_2", "Two-Month Discipline", "Stay under budget for 2 months", "🧭", R::Uncommon, 200, 100, C::BudgetMonthsUnder, 2, false, true),
        def("under_budget_3", "Quarter Under Cap", "Stay under budget for 3 months", "🛡️", R::Rare, 300, 150, C::BudgetMonthsUnder, 3, false, true),
        def("under_budget_12", "Annual Budget Champion", "Stay under budget for 12 months", "🏆", R::Epic, 900, 450, C::BudgetMonthsUnder, 12, false, true),
        def("under_budget_24", "Two-Year Steward", "Stay under budget for 24 months", "👑", R::Legendary, 1600, 800, C::BudgetMonthsUnder, 24, false, true),
        def("expense_1k_tracked", "One-K Outflow Mapped", "Track 1,000 in expenses cleanly", "🗺️", R::Common, 60, 30, C::TotalExpenseMinor, 1000, false, false),
        def("expense_5k_tracked", "Five-K Outflow Mapped", "Track 5,000 in expenses cleanly", "📊", R::Uncommon, 120, 60, C::TotalExpenseMinor, 5000, false, false),
        def("expense_50k_tracked", "Fifty-K Ledger Clarity", "Track 50,000 in expenses cleanly", "🧮", R::Rare, 350, 175, C::TotalExpenseMinor, 50000, false, false),
        def("expense_100k_tracked", "Hundred-K Clarity", "Track 100,000 in expenses cleanly", "📘", R::Epic, 600, 300, C::TotalExpenseMinor, 100000, false, false),
        def("income_5k_tracked", "Five-K Earner", "Record 5,000 in total tracked income", "💵", R::Common, 130, 65, C::TotalIncomeMinor, 5000, false, false),
        def("income_25k_tracked", "Twenty-Five-K Earner", "Record 25,000 in total tracked income", "💎", R::Rare, 340, 170, C::TotalIncomeMinor, 25000, false, false),

        // 7. LONG-TERM PROGRESS (20 new)
        def("peak_streak_3", "First Spark Peak", "Achieve a longest streak of 3 days", "✨", R::Common, 40, 20, C::LongestStreakDays, 3, false, false),
        def("peak_streak_5", "Five-Day Best", "Achieve a longest streak of 5 days", "🔥", R::Common, 60, 30, C::LongestStreakDays, 5, false, false),
        def("peak_streak_10", "Double-Digit Best", "Achieve a longest streak of 10 days", "⚡", R::Uncommon, 110, 55, C::LongestStreakDays, 10, false, false),
        def("peak_streak_21", "Habit Formed", "Achieve a longest streak of 21 days", "🌱", R::Uncommon, 220, 110, C::LongestStreakDays, 21, false, false),
        def("peak_streak_45", "Forty-Five Peak", "Achieve a longest streak of 45 days", "🌟", R::Rare, 360, 180, C::LongestStreakDays, 45, false, false),
        def("peak_streak_60", "Two-Month Peak", "Achieve a longest streak of 60 days", "🏅", R::Rare, 480, 240, C::LongestStreakDays, 60, false, false),
        def("peak_streak_120", "Four-Month Titan", "Achieve a longest streak of 120 days", "🦁", R::Epic, 780, 390, C::LongestStreakDays, 120, false, false),
        def("peak_streak_180", "Half-Year Summit", "Achieve a longest streak of 180 days", "⛰️", R::Epic, 980, 490, C::LongestStreakDays, 180, false, false),
        def("peak_streak_270", "Three-Quarter Streak Peak", "Achieve a longest streak of 270 days", "👑", R::Legendary, 1300, 650, C::LongestStreakDays, 270, false, false),
        def("peak_streak_500", "Eternal Flame", "Achieve a longest streak of 500 days", "☄️", R::Legendary, 2000, 1000, C::LongestStreakDays, 500, false, false),
        def("lifetime_claims_10", "Ten Check-Ins", "Complete 10 total daily check-ins", "☑️", R::Common, 75, 35, C::DailyClaimsTotal, 10, false, false),
        def("lifetime_claims_25", "Twenty-Five Check-Ins", "Complete 25 total daily check-ins", "🎟️", R::Uncommon, 140, 70, C::DailyClaimsTotal, 25, false, false),
        def("lifetime_claims_50", "Fifty Check-Ins", "Complete 50 total daily check-ins", "🎖️", R::Uncommon, 240, 120, C::DailyClaimsTotal, 50, false, false),
        def("lifetime_claims_100", "Century Check-In", "Complete 100 total daily check-ins", "💯", R::Rare, 450, 225, C::DailyClaimsTotal, 100, false, false),
        def("lifetime_claims_150", "One-Fifty Check-Ins", "Complete 150 total daily check-ins", "📅", R::Epic, 620, 310, C::DailyClaimsTotal, 150, false, false),
        def("lifetime_claims_200", "Two Hundred Mornings", "Complete 200 total daily check-ins", "🌅", R::Epic, 780, 390, C::DailyClaimsTotal, 200, false, false),
        def("lifetime_claims_300", "Three Hundred Check-Ins", "Complete 300 total daily check-ins", "🌞", R::Legendary, 1100, 550, C::DailyClaimsTotal, 300, false, false),
        def("lifetime_claims_365", "Year of Check-Ins", "Complete 365 total daily check-ins", "🏆", R::Legendary, 1400, 700, C::DailyClaimsTotal, 365, false, false),
        def("lifetime_claims_500", "Five Hundred Check-Ins", "Complete 500 total daily check-ins", "🌌", R::Legendary, 1900, 950, C::DailyClaimsTotal, 500, false, false),
        def("lifetime_claims_730", "Two-Year Devotion", "Complete 730 total daily check-ins", "💫", R::Legendary, 2600, 1300, C::DailyClaimsTotal, 730, false, false),

        // 8. ORGANISATION (20 new — custom categories above 13 seeded defaults + distinct categories used)
        def("custom_cat_1", "Personal Organizer", "Create your first custom category (14+ total)", "🏷️", R::Common, 50, 25, C::CategoriesTotal, 14, false, false),
        def("custom_cat_2", "Folder Crafter", "Maintain 15 total categories", "📁", R::Common, 75, 35, C::CategoriesTotal, 15, false, false),
        def("custom_cat_3", "Taxonomy Builder", "Maintain 16 total categories", "🗂️", R::Uncommon, 100, 50, C::CategoriesTotal, 16, false, false),
        def("custom_cat_4", "Granular Budgeter", "Maintain 17 total categories", "🗃️", R::Uncommon, 130, 65, C::CategoriesTotal, 17, false, false),
        def("custom_cat_6", "Curated Ledger", "Maintain 19 total categories", "📋", R::Rare, 180, 90, C::CategoriesTotal, 19, false, false),
        def("custom_cat_8", "Precision Index", "Maintain 21 total categories", "🧭", R::Rare, 240, 120, C::CategoriesTotal, 21, false, false),
        def("custom_cat_10", "Category Studio", "Maintain 23 total categories", "🎨", R::Epic, 320, 160, C::CategoriesTotal, 23, false, false),
        def("custom_cat_12", "Twenty-Five Tag System", "Maintain 25 total categories", "🏛️", R::Epic, 420, 210, C::CategoriesTotal, 25, false, false),
        def("custom_cat_17", "Archivist Grid", "Maintain 30 total categories", "📚", R::Legendary, 650, 325, C::CategoriesTotal, 30, false, false),
        def("custom_cat_22", "Master Classifier", "Maintain 35 total categories", "👑", R::Legendary, 900, 450, C::CategoriesTotal, 35, false, false),

        def("cat_used_4", "Four-Way Split", "Use 4 distinct categories in transactions", "💠", R::Common, 75, 35, C::DistinctCategoriesUsed, 4, false, false),
        def("cat_used_6", "Six-Slice Pie", "Use 6 distinct categories in transactions", "🥧", R::Uncommon, 125, 65, C::DistinctCategoriesUsed, 6, false, false),
        def("cat_used_7", "Seven Streams", "Use 7 distinct categories in transactions", "🌈", R::Uncommon, 155, 75, C::DistinctCategoriesUsed, 7, false, false),
        def("cat_used_9", "Nine Domains", "Use 9 distinct categories in transactions", "🧩", R::Rare, 220, 110, C::DistinctCategoriesUsed, 9, false, false),
        def("cat_used_10", "Decathlon Organizer", "Use 10 distinct categories in transactions", "🏅", R::Rare, 260, 130, C::DistinctCategoriesUsed, 10, false, false),
        def("cat_used_12", "Dozen Channels", "Use 12 distinct categories in transactions", "🗂️", R::Epic, 340, 170, C::DistinctCategoriesUsed, 12, false, false),
        def("cat_used_14", "Fourteen Tags Active", "Use 14 distinct categories in transactions", "🏷️", R::Epic, 420, 210, C::DistinctCategoriesUsed, 14, false, false),
        def("cat_used_16", "Sixteen Lenses", "Use 16 distinct categories in transactions", "🔭", R::Epic, 520, 260, C::DistinctCategoriesUsed, 16, false, false),
        def("cat_used_18", "Eighteen Insights", "Use 18 distinct categories in transactions", "🧠", R::Legendary, 680, 340, C::DistinctCategoriesUsed, 18, false, false),
        def("cat_used_20", "Omnibus Tracker", "Use 20 distinct categories in transactions", "🌐", R::Legendary, 850, 425, C::DistinctCategoriesUsed, 20, false, false),

        // 9. DAILY ENGAGEMENT (20 new)
        def("first_checkin", "Day One Present", "Complete your very first daily check-in", "☀️", R::Common, 25, 15, C::DailyClaimsTotal, 1, false, false),
        def("checkin_three", "Three Mornings", "Complete 3 daily check-ins", "🌤️", R::Common, 40, 20, C::DailyClaimsTotal, 3, false, false),
        def("checkin_five", "Five Check-Ins", "Complete 5 daily check-ins", "🖐️", R::Common, 55, 30, C::DailyClaimsTotal, 5, false, false),
        def("checkin_seven", "First Seven Claims", "Complete 7 daily check-ins", "🗓️", R::Common, 70, 35, C::DailyClaimsTotal, 7, false, false),
        def("checkin_fourteen", "Two Weeks Logged In", "Complete 14 daily check-ins", "⚡", R::Uncommon, 100, 50, C::DailyClaimsTotal, 14, false, false),
        def("checkin_thirty", "Thirty Visits", "Complete 30 daily check-ins", "🌟", R::Uncommon, 180, 90, C::DailyClaimsTotal, 30, false, false),
        def("checkin_forty_five", "Forty-Five Check-Ins", "Complete 45 daily check-ins", "🧭", R::Rare, 240, 120, C::DailyClaimsTotal, 45, false, false),
        def("checkin_sixty", "Sixty Visits", "Complete 60 daily check-ins", "🔥", R::Rare, 310, 155, C::DailyClaimsTotal, 60, false, false),
        def("checkin_seventy_five", "Seventy-Five Check-Ins", "Complete 75 daily check-ins", "💎", R::Rare, 380, 190, C::DailyClaimsTotal, 75, false, false),
        def("checkin_ninety", "Quarter-Year Regular", "Complete 90 daily check-ins", "🏅", R::Epic, 480, 240, C::DailyClaimsTotal, 90, false, false),
        def("streak_3", "Three-Day Spark", "Maintain a 3-day active streak", "🕯️", R::Common, 45, 25, C::StreakDays, 3, false, false),
        def("streak_5", "Five-Day Momentum", "Maintain a 5-day active streak", "🔥", R::Common, 70, 35, C::StreakDays, 5, false, false),
        def("streak_10", "Ten-Day Surge", "Maintain a 10-day active streak", "🚀", R::Uncommon, 140, 70, C::StreakDays, 10, false, false),
        def("streak_21", "Twenty-One Day Ritual", "Maintain a 21-day active streak", "🌿", R::Uncommon, 260, 130, C::StreakDays, 21, false, false),
        def("streak_45", "Forty-Five Day Flame", "Maintain a 45-day active streak", "🔆", R::Rare, 500, 250, C::StreakDays, 45, false, false),
        def("streak_60", "Two-Month Beacon", "Maintain a 60-day active streak", "🗼", R::Rare, 600, 300, C::StreakDays, 60, false, false),
        def("streak_120", "Four-Month Blaze", "Maintain a 120-day active streak", "🌋", R::Epic, 850, 425, C::StreakDays, 120, false, false),
        def("streak_180", "Half-Year Torch", "Maintain a 180-day active streak", "🏟️", R::Epic, 1000, 500, C::StreakDays, 180, false, false),
        def("streak_270", "Three-Quarter Star", "Maintain a 270-day active streak", "🌠", R::Legendary, 1400, 700, C::StreakDays, 270, false, false),
        def("streak_500", "Five-Hundred Day Phoenix", "Maintain a 500-day active streak", "🦅", R::Legendary, 2400, 1200, C::StreakDays, 500, false, false),

        // 10. SPECIAL ACHIEVEMENTS & SECRETS (20 new — carefully bounded so night_owl hour=2 stays isolated!)
        def("dawn_patrol", "Dawn Patrol", "Log a transaction right around dawn (5am–6am)", "🌅", R::Common, 90, 45, C::TimeLogged, 5, true, false),
        def("morning_brew", "Morning Brew", "Log a transaction during morning hours (9am–11am)", "☕", R::Common, 75, 35, C::TimeLogged, 9, true, false),
        def("lunch_ledger", "Lunch Ledger", "Log a transaction during lunch hours (12pm–1pm)", "🥪", R::Common, 75, 35, C::TimeLogged, 12, true, false),
        def("afternoon_focus", "Afternoon Focus", "Log a transaction in mid-afternoon (2pm–4pm)", "🌤️", R::Common, 75, 35, C::TimeLogged, 14, true, false),
        def("golden_hour", "Golden Hour Saver", "Log a transaction during golden hour (5pm–6pm)", "🌇", R::Uncommon, 110, 55, C::TimeLogged, 17, true, false),
        def("twilight_tracker", "Twilight Tracker", "Log a transaction at twilight (7pm–8pm)", "🌆", R::Uncommon, 110, 55, C::TimeLogged, 19, true, false),
        def("late_evening", "Late Evening Check", "Log a transaction between 9pm and 11pm", "🌙", R::Uncommon, 120, 60, C::TimeLogged, 21, true, false),
        def("midnight_auditor", "Midnight Auditor", "Log a transaction right at midnight (12am hour)", "🕛", R::Rare, 200, 100, C::TimeLogged, 0, true, false),
        def("high_tea_entry", "Afternoon Tea", "Log a transaction in the 3pm hour", "🫖", R::Uncommon, 110, 55, C::TimeLogged, 15, true, false),
        def("windfall_hundred", "Hundred Windfall", "Log a single income of 100 or more", "💵", R::Common, 60, 30, C::SingleIncome, 100, true, false),
        def("windfall_five_hundred", "Bonus Boost", "Log a single income of 500 or more", "🎁", R::Uncommon, 130, 65, C::SingleIncome, 500, true, false),
        def("windfall_thousand", "Payday Surge", "Log a single income of 1,000 or more", "💰", R::Uncommon, 190, 95, C::SingleIncome, 1000, true, false),
        def("windfall_five_thousand", "Major Payday", "Log a single income of 5,000 or more", "🏦", R::Rare, 320, 160, C::SingleIncome, 5000, true, false),
        def("windfall_ten_thousand", "Jackpot Inflow", "Log a single income of 10,000 or more", "💎", R::Epic, 550, 275, C::SingleIncome, 10000, true, false),
        def("windfall_twenty_five_k", "Sovereign Windfall", "Log a single income of 25,000 or more", "👑", R::Legendary, 950, 475, C::SingleIncome, 25000, true, false),
        def("notable_outlay_500", "Major Purchase", "Log a single expense of 500 or more", "🛍️", R::Common, 75, 35, C::SingleTransaction, 500, true, false),
        def("notable_outlay_2500", "Milestone Expense", "Log a single expense of 2,500 or more", "🧾", R::Uncommon, 150, 75, C::SingleTransaction, 2500, true, false),
        def("notable_outlay_25000", "Titan Outlay", "Log a single expense of 25,000 or more", "🌋", R::Epic, 450, 225, C::SingleTransaction, 25000, true, false),
        def("super_earner_250k", "Quarter-Million Earner", "Record 250,000 in total tracked income", "🌠", R::Legendary, 1500, 750, C::TotalIncomeMinor, 250000, false, false),
        def("super_earner_500k", "Half-Million Earner", "Record 500,000 in total tracked income", "🏆", R::Legendary, 2200, 1100, C::TotalIncomeMinor, 500000, false, false),
    ]
}

/// Evaluates all 250 achievement rules against `snapshot`, skipping any already-unlocked code.
/// Re-evaluates level-based and coin-based achievements automatically if newly unlocked badges push totals across a threshold.
pub fn evaluate_achievements(
    snapshot: &StatsSnapshot,
    unlocked_codes: &[String],
) -> Result<Vec<AchievementUnlockPlan>, LucyError> {
    match snapshot.local_hour {
        Some(hour) if hour >= 24 => return Err(LucyError::InvalidHourOfDay { hour }),
        _ => {}
    }

    let exp = currency_exponent(&snapshot.currency)?;
    let currency_scale = 10_i64
        .checked_pow(u32::from(exp))
        .ok_or(LucyError::ArithmeticOverflow)?;

    let defs = all_achievements();
    let mut unlocked_set: std::collections::HashSet<String> =
        unlocked_codes.iter().cloned().collect();
    let mut newly_unlocked = Vec::new();
    let mut effective_xp = snapshot.total_xp;
    let mut effective_coins_earned = snapshot.total_coins_earned;

    loop {
        let mut unlocked_this_pass = false;
        let current_level = level_info(effective_xp).level;

        for def in &defs {
            if unlocked_set.contains(&def.code) {
                continue;
            }
            let satisfied = match def.condition_type {
                AchievementConditionType::TransactionsCount => {
                    snapshot.transactions_count >= (def.condition_value as u64)
                }
                AchievementConditionType::SavingsTotal => {
                    let threshold_minor = def.condition_value.saturating_mul(currency_scale);
                    snapshot.total_saved_active_minor >= threshold_minor
                }
                AchievementConditionType::StreakDays => {
                    snapshot.current_streak >= (def.condition_value as u32)
                }
                AchievementConditionType::GoalsCreated => {
                    snapshot.goals_created >= (def.condition_value as u32)
                }
                AchievementConditionType::GoalsCompleted => {
                    snapshot.goals_completed >= (def.condition_value as u32)
                }
                AchievementConditionType::BudgetsCreated => {
                    snapshot.budgets_created >= (def.condition_value as u32)
                }
                AchievementConditionType::BudgetMonthsUnder => {
                    snapshot.budget_months_under >= (def.condition_value as u32)
                }
                AchievementConditionType::LevelReached => {
                    current_level >= (def.condition_value as u32)
                }
                AchievementConditionType::TimeLogged => match snapshot.local_hour {
                    Some(h) => match def.code.as_str() {
                        "night_owl" => (0..=4).contains(&h),
                        "early_bird" => (5..=8).contains(&h),
                        "dawn_patrol" => (5..=6).contains(&h),
                        "morning_brew" => (9..=11).contains(&h),
                        "lunch_ledger" => (12..=13).contains(&h),
                        "afternoon_focus" => (14..=16).contains(&h),
                        "high_tea_entry" => h == 15,
                        "golden_hour" => (17..=18).contains(&h),
                        "twilight_tracker" => (19..=20).contains(&h),
                        "late_evening" => (21..=23).contains(&h),
                        "midnight_auditor" => h == 0,
                        _ => false,
                    },
                    None => false,
                },
                AchievementConditionType::SingleTransaction => {
                    let threshold_minor = def.condition_value.saturating_mul(currency_scale);
                    snapshot.txn_is_expense
                        && snapshot
                            .txn_amount_minor
                            .is_some_and(|amt| amt >= threshold_minor)
                }
                AchievementConditionType::BalanceRecovery => matches!(
                    (
                        snapshot.previous_net_cashflow_minor,
                        snapshot.new_net_cashflow_minor
                    ),
                    (Some(prev), Some(next)) if prev < 0 && next >= 0
                ),
                AchievementConditionType::IncomeCount => {
                    snapshot.income_count >= (def.condition_value as u64)
                }
                AchievementConditionType::ExpenseCount => {
                    if def.code == "balanced_flow_pair" {
                        snapshot.income_count >= 1 && snapshot.expense_count >= 1
                    } else {
                        snapshot.expense_count >= (def.condition_value as u64)
                    }
                }
                AchievementConditionType::DistinctTxnDays => {
                    snapshot.distinct_txn_days >= (def.condition_value as u32)
                }
                AchievementConditionType::DistinctCategoriesUsed => {
                    snapshot.distinct_categories_used >= (def.condition_value as u32)
                }
                AchievementConditionType::CategoriesTotal => {
                    snapshot.categories_total >= (def.condition_value as u32)
                }
                AchievementConditionType::ContributionsCount => {
                    snapshot.contributions_count >= (def.condition_value as u64)
                }
                AchievementConditionType::TotalIncomeMinor => {
                    let threshold_minor = def.condition_value.saturating_mul(currency_scale);
                    snapshot.total_income_minor >= threshold_minor
                }
                AchievementConditionType::TotalExpenseMinor => {
                    let threshold_minor = def.condition_value.saturating_mul(currency_scale);
                    snapshot.total_expense_minor >= threshold_minor
                }
                AchievementConditionType::LongestStreakDays => {
                    snapshot.longest_streak >= (def.condition_value as u32)
                }
                AchievementConditionType::DailyClaimsTotal => {
                    snapshot.daily_claims_total >= (def.condition_value as u32)
                }
                AchievementConditionType::TotalCoinsEarned => {
                    effective_coins_earned >= def.condition_value
                }
                AchievementConditionType::SingleIncome => {
                    let threshold_minor = def.condition_value.saturating_mul(currency_scale);
                    !snapshot.txn_is_expense
                        && snapshot
                            .txn_amount_minor
                            .is_some_and(|amt| amt >= threshold_minor)
                }
            };

            if satisfied {
                unlocked_set.insert(def.code.clone());
                effective_xp = effective_xp.saturating_add(def.xp_reward);
                effective_coins_earned = effective_coins_earned.saturating_add(def.coin_reward);
                newly_unlocked.push(AchievementUnlockPlan {
                    achievement: def.clone(),
                    idempotency_key: format!("achievement:{}", def.code),
                });
                unlocked_this_pass = true;
            }
        }

        if !unlocked_this_pass {
            break;
        }
    }

    Ok(newly_unlocked)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::HashSet;

    fn base_snapshot(currency: &str) -> StatsSnapshot {
        StatsSnapshot {
            currency: currency.to_string(),
            transactions_count: 0,
            total_saved_active_minor: 0,
            current_streak: 0,
            goals_created: 0,
            goals_completed: 0,
            budgets_created: 0,
            budget_months_under: 0,
            total_xp: 0,
            local_hour: None,
            txn_amount_minor: None,
            txn_is_expense: false,
            previous_net_cashflow_minor: None,
            new_net_cashflow_minor: None,
            income_count: 0,
            expense_count: 0,
            distinct_txn_days: 0,
            distinct_categories_used: 0,
            categories_total: 0,
            contributions_count: 0,
            total_income_minor: 0,
            total_expense_minor: 0,
            longest_streak: 0,
            daily_claims_total: 0,
            total_coins_earned: 0,
        }
    }

    #[test]
    fn catalog_satisfies_stage10_expanded_invariants() {
        let defs = all_achievements();
        assert_eq!(defs.len(), 250);

        let unique_codes: HashSet<&str> = defs.iter().map(|d| d.code.as_str()).collect();
        assert_eq!(unique_codes.len(), 250);

        let unique_names: HashSet<&str> = defs.iter().map(|d| d.name.as_str()).collect();
        assert_eq!(unique_names.len(), 250);

        assert!(defs.iter().all(|d| d.xp_reward > 0 && d.coin_reward > 0));
    }

    #[test]
    fn secret_achievements_and_high_count_badges_work_accurately() {
        let mut night = base_snapshot("USD");
        night.local_hour = Some(2);
        let res_night = evaluate_achievements(&night, &[]).unwrap();
        assert_eq!(res_night.len(), 1);
        assert_eq!(res_night[0].achievement.code, "night_owl");

        let mut morning = base_snapshot("USD");
        morning.local_hour = Some(6);
        let res_morning = evaluate_achievements(&morning, &[]).unwrap();
        assert!(res_morning
            .iter()
            .any(|u| u.achievement.code == "early_bird"));
        assert!(res_morning
            .iter()
            .any(|u| u.achievement.code == "dawn_patrol"));
        assert!(!res_morning
            .iter()
            .any(|u| u.achievement.code == "night_owl"));

        let mut income_big = base_snapshot("USD");
        income_big.txn_amount_minor = Some(1_000_000);
        income_big.txn_is_expense = false;
        let income_unlocks = evaluate_achievements(&income_big, &[]).unwrap();
        assert!(income_unlocks
            .iter()
            .all(|u| u.achievement.code != "big_spender"));
        assert!(income_unlocks
            .iter()
            .any(|u| u.achievement.code == "windfall_ten_thousand"));

        let mut jpy_expense = base_snapshot("JPY");
        jpy_expense.txn_amount_minor = Some(10_000);
        jpy_expense.txn_is_expense = true;
        let jpy_unlocks = evaluate_achievements(&jpy_expense, &[]).unwrap();
        assert!(jpy_unlocks
            .iter()
            .any(|u| u.achievement.code == "big_spender"));

        let mut recovery = base_snapshot("USD");
        recovery.previous_net_cashflow_minor = Some(-500);
        recovery.new_net_cashflow_minor = Some(0);
        let recovery_unlocks = evaluate_achievements(&recovery, &[]).unwrap();
        assert!(recovery_unlocks
            .iter()
            .any(|u| u.achievement.code == "comeback_kid"));
    }
}
