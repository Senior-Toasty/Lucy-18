use crate::achieve::{
    all_achievements, evaluate_achievements, AchievementDefinition, AchievementUnlockPlan,
    StatsSnapshot,
};
use crate::collections::{
    achievement_category_label, all_collectibles, all_collections, evaluate_collectibles,
    AchievementCollectionDefinition, CollectibleDefinition, CollectibleUnlockPlan,
};
use crate::date::{add_days, days_between};
use crate::errors::LucyError;
use crate::fx::{convert_money_with_rate, derive_cross_rate_decimal, CurrencyConversionResult};
use crate::ledger::{
    plan_contribution, plan_delete_entry, plan_edit_entry, plan_withdrawal, summarize_goal,
    validate_goal_inputs, GoalEntry, GoalMutationPlan, GoalState, GoalSummary,
};
use crate::levels::{level_info, plan_level_up_rewards, LevelInfo};
use crate::milestones::{
    evaluate_goal_milestones, milestone_thresholds, GoalMilestonePlan, GoalMilestoneState,
};
use crate::missions::{
    all_concept_lessons, all_missions, evaluate_missions, iso_week_key, plan_lesson_completion,
    plan_mission_claim, ConceptLessonDefinition, LessonCompletionPlan, MissionClaimPlan,
    MissionDefinition, MissionEvaluationInput, MissionStatus,
};
use crate::money::{
    checked_add, checked_sub, currency_exponent, format_plain_decimal, parse_money,
    parse_positive_money, supported_currencies, CurrencyInfo, Money,
};
use crate::rewards::{
    plan_goal_completion_reward, plan_goal_contribution_reward, plan_goal_milestone_reward,
    plan_onboarding_bonus, plan_transaction_reward, RewardEventPlan,
};
use crate::savings::{
    calculate_financial_overview, summarize_overall_savings, FinancialOverview, GoalWithEntries,
    OverallSavingsSummary, SavingsModel,
};
use crate::shop::{
    plan_coin_purchase, summarize_coin_ledger, CoinBalanceSummary, CoinPurchasePlan,
};
use crate::streak::{
    evaluate_streak, plan_daily_claim, DailyClaimPlan, StreakEvaluation, StreakState,
};
use crate::txn::{
    aggregate_by_category, aggregate_by_day, calculate_transaction_totals, validate_transaction,
    CategoryTotal, DailySummary, TransactionDraft, TransactionKind, TransactionRecord,
    TransactionTotals,
};

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ValidatedGoalInputs {
    pub id: String,
    pub name: String,
    pub target: Money,
}

#[uniffi::export]
pub fn lucy_core_version() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

#[uniffi::export]
pub fn ffi_supported_currencies() -> Vec<CurrencyInfo> {
    supported_currencies()
}

#[uniffi::export]
pub fn ffi_currency_exponent(code: String) -> Result<u8, LucyError> {
    currency_exponent(&code)
}

#[uniffi::export]
pub fn ffi_parse_money(input: String, currency_code: String) -> Result<Money, LucyError> {
    parse_money(&input, &currency_code)
}

#[uniffi::export]
pub fn ffi_parse_positive_money(input: String, currency_code: String) -> Result<Money, LucyError> {
    parse_positive_money(&input, &currency_code)
}

#[uniffi::export]
pub fn ffi_format_plain_decimal(money: Money) -> Result<String, LucyError> {
    format_plain_decimal(&money)
}

#[uniffi::export]
pub fn ffi_checked_add(a: Money, b: Money) -> Result<Money, LucyError> {
    checked_add(&a, &b)
}

#[uniffi::export]
pub fn ffi_checked_sub(a: Money, b: Money) -> Result<Money, LucyError> {
    checked_sub(&a, &b)
}

#[uniffi::export]
pub fn ffi_validate_transaction(draft: TransactionDraft) -> Result<TransactionRecord, LucyError> {
    validate_transaction(&draft)
}

#[uniffi::export]
pub fn ffi_calculate_transaction_totals(
    records: Vec<TransactionRecord>,
    currency: String,
) -> Result<TransactionTotals, LucyError> {
    calculate_transaction_totals(&records, &currency)
}

#[uniffi::export]
pub fn ffi_aggregate_by_category(
    records: Vec<TransactionRecord>,
    kind: TransactionKind,
    currency: String,
) -> Result<Vec<CategoryTotal>, LucyError> {
    aggregate_by_category(&records, kind, &currency)
}

#[uniffi::export]
pub fn ffi_aggregate_by_day(
    records: Vec<TransactionRecord>,
    currency: String,
) -> Result<Vec<DailySummary>, LucyError> {
    aggregate_by_day(&records, &currency)
}

#[uniffi::export]
pub fn ffi_validate_goal_inputs(
    id: String,
    name: String,
    target_input: String,
    currency: String,
) -> Result<ValidatedGoalInputs, LucyError> {
    let (clean_id, clean_name, target) =
        validate_goal_inputs(&id, &name, &target_input, &currency)?;
    Ok(ValidatedGoalInputs {
        id: clean_id,
        name: clean_name,
        target,
    })
}

#[uniffi::export]
pub fn ffi_summarize_goal(
    goal: GoalState,
    entries: Vec<GoalEntry>,
) -> Result<GoalSummary, LucyError> {
    summarize_goal(&goal, &entries)
}

#[uniffi::export]
pub fn ffi_plan_contribution(
    goal: GoalState,
    entries: Vec<GoalEntry>,
    entry_id: String,
    amount_input: String,
    note: Option<String>,
    occurred_at_ms: i64,
) -> Result<GoalMutationPlan, LucyError> {
    plan_contribution(
        &goal,
        &entries,
        &entry_id,
        &amount_input,
        note,
        occurred_at_ms,
    )
}

#[uniffi::export]
pub fn ffi_plan_withdrawal(
    goal: GoalState,
    entries: Vec<GoalEntry>,
    entry_id: String,
    amount_input: String,
    note: Option<String>,
    occurred_at_ms: i64,
) -> Result<GoalMutationPlan, LucyError> {
    plan_withdrawal(
        &goal,
        &entries,
        &entry_id,
        &amount_input,
        note,
        occurred_at_ms,
    )
}

#[uniffi::export]
pub fn ffi_plan_edit_entry(
    goal: GoalState,
    entries: Vec<GoalEntry>,
    entry_id: String,
    new_amount_input: String,
    new_note: Option<String>,
) -> Result<GoalMutationPlan, LucyError> {
    plan_edit_entry(&goal, &entries, &entry_id, &new_amount_input, new_note)
}

#[uniffi::export]
pub fn ffi_plan_delete_entry(
    goal: GoalState,
    entries: Vec<GoalEntry>,
    entry_id: String,
) -> Result<GoalMutationPlan, LucyError> {
    plan_delete_entry(&goal, &entries, &entry_id)
}

#[uniffi::export]
pub fn ffi_summarize_overall_savings(
    goals: Vec<GoalWithEntries>,
    currency: String,
) -> Result<OverallSavingsSummary, LucyError> {
    summarize_overall_savings(&goals, &currency)
}

#[uniffi::export]
pub fn ffi_calculate_financial_overview(
    txn_totals: TransactionTotals,
    savings: OverallSavingsSummary,
    model: SavingsModel,
) -> Result<FinancialOverview, LucyError> {
    calculate_financial_overview(&txn_totals, &savings, model)
}

#[uniffi::export]
pub fn ffi_level_info(total_xp: i64) -> LevelInfo {
    level_info(total_xp)
}

#[uniffi::export]
pub fn ffi_all_achievements() -> Vec<AchievementDefinition> {
    all_achievements()
}

#[uniffi::export]
pub fn ffi_plan_onboarding_bonus(local_date: String) -> Result<RewardEventPlan, LucyError> {
    plan_onboarding_bonus(&local_date)
}

#[uniffi::export]
pub fn ffi_plan_transaction_reward(
    txn_id: String,
    local_date: String,
    xp_earned_today_from_txns: i64,
) -> Result<Option<RewardEventPlan>, LucyError> {
    plan_transaction_reward(&txn_id, &local_date, xp_earned_today_from_txns)
}

#[uniffi::export]
#[allow(clippy::too_many_arguments)]
pub fn ffi_plan_goal_contribution_reward(
    goal_id: String,
    entry_id: String,
    amount_minor: i64,
    goal_target_minor: i64,
    currency: String,
    completed_now: bool,
    reward_already_granted: bool,
    local_date: String,
    xp_earned_today_from_goal_contribs: i64,
    completion_rewards_today: u32,
) -> Result<Vec<RewardEventPlan>, LucyError> {
    plan_goal_contribution_reward(
        &goal_id,
        &entry_id,
        amount_minor,
        goal_target_minor,
        &currency,
        completed_now,
        reward_already_granted,
        &local_date,
        xp_earned_today_from_goal_contribs,
        completion_rewards_today,
    )
}

#[uniffi::export]
pub fn ffi_plan_goal_milestone_reward(
    goal_id: String,
    percent: u8,
    target_minor: i64,
    currency: String,
    local_date: String,
    milestone_rewards_today: u32,
) -> Result<RewardEventPlan, LucyError> {
    plan_goal_milestone_reward(
        &goal_id,
        percent,
        target_minor,
        &currency,
        &local_date,
        milestone_rewards_today,
    )
}

#[uniffi::export]
pub fn ffi_plan_goal_completion_reward(
    goal_id: String,
    target_minor: i64,
    currency: String,
    completed_now: bool,
    reward_already_granted: bool,
    local_date: String,
    completion_rewards_today: u32,
) -> Result<Option<RewardEventPlan>, LucyError> {
    plan_goal_completion_reward(
        &goal_id,
        target_minor,
        &currency,
        completed_now,
        reward_already_granted,
        &local_date,
        completion_rewards_today,
    )
}

#[uniffi::export]
pub fn ffi_plan_level_up_rewards(
    from_level: u32,
    to_level: u32,
    local_date: String,
) -> Result<Vec<RewardEventPlan>, LucyError> {
    plan_level_up_rewards(from_level, to_level, &local_date)
}

#[uniffi::export]
pub fn ffi_evaluate_streak(
    state: StreakState,
    today_iso: String,
) -> Result<StreakEvaluation, LucyError> {
    evaluate_streak(&state, &today_iso)
}

#[uniffi::export]
pub fn ffi_plan_daily_claim(
    state: StreakState,
    today_iso: String,
) -> Result<DailyClaimPlan, LucyError> {
    plan_daily_claim(&state, &today_iso)
}

#[uniffi::export]
pub fn ffi_evaluate_achievements(
    snapshot: StatsSnapshot,
    unlocked_codes: Vec<String>,
) -> Result<Vec<AchievementUnlockPlan>, LucyError> {
    evaluate_achievements(&snapshot, &unlocked_codes)
}

#[uniffi::export]
pub fn ffi_goal_milestone_thresholds() -> Vec<u8> {
    milestone_thresholds()
}

#[uniffi::export]
pub fn ffi_evaluate_goal_milestones(
    goal: GoalState,
    entries: Vec<GoalEntry>,
    existing_states: Vec<GoalMilestoneState>,
    now_ms: i64,
) -> Result<GoalMilestonePlan, LucyError> {
    evaluate_goal_milestones(&goal, &entries, &existing_states, now_ms)
}

#[uniffi::export]
pub fn ffi_days_between(from_iso: String, to_iso: String) -> Result<i64, LucyError> {
    days_between(&from_iso, &to_iso)
}

#[uniffi::export]
pub fn ffi_add_days(iso_date: String, delta_days: i32) -> Result<String, LucyError> {
    add_days(&iso_date, delta_days)
}

#[uniffi::export]
pub fn ffi_convert_money(
    amount_input: String,
    from_currency: String,
    to_currency: String,
    rate_decimal: String,
) -> Result<CurrencyConversionResult, LucyError> {
    convert_money_with_rate(&amount_input, &from_currency, &to_currency, &rate_decimal)
}

#[uniffi::export]
pub fn ffi_derive_cross_rate(
    base_to_source_rate: String,
    base_to_target_rate: String,
) -> Result<String, LucyError> {
    derive_cross_rate_decimal(&base_to_source_rate, &base_to_target_rate)
}

#[uniffi::export]
pub fn ffi_summarize_coin_ledger(coin_deltas: Vec<i64>) -> Result<CoinBalanceSummary, LucyError> {
    summarize_coin_ledger(&coin_deltas)
}

#[uniffi::export]
pub fn ffi_plan_coin_purchase(
    item_id: String,
    price_coins: i64,
    current_balance: i64,
    already_owned: bool,
    local_date: String,
) -> Result<CoinPurchasePlan, LucyError> {
    plan_coin_purchase(
        &item_id,
        price_coins,
        current_balance,
        already_owned,
        &local_date,
    )
}

#[uniffi::export]
pub fn ffi_iso_week_key(local_date: String) -> Result<String, LucyError> {
    iso_week_key(&local_date)
}

#[uniffi::export]
pub fn ffi_all_missions() -> Vec<MissionDefinition> {
    all_missions()
}

#[uniffi::export]
pub fn ffi_evaluate_missions(
    input: MissionEvaluationInput,
    claimed_keys: Vec<String>,
) -> Result<Vec<MissionStatus>, LucyError> {
    evaluate_missions(&input, &claimed_keys)
}

#[uniffi::export]
pub fn ffi_plan_mission_claim(
    mission_id: String,
    input: MissionEvaluationInput,
    claimed_keys: Vec<String>,
) -> Result<MissionClaimPlan, LucyError> {
    plan_mission_claim(&mission_id, &input, &claimed_keys)
}

#[uniffi::export]
pub fn ffi_all_concept_lessons() -> Vec<ConceptLessonDefinition> {
    all_concept_lessons()
}

#[uniffi::export]
pub fn ffi_plan_lesson_completion(
    lesson_id: String,
    selected_option_index: u32,
    local_date: String,
    completed_lesson_ids: Vec<String>,
) -> Result<LessonCompletionPlan, LucyError> {
    plan_lesson_completion(
        &lesson_id,
        selected_option_index,
        &local_date,
        &completed_lesson_ids,
    )
}

#[uniffi::export]
pub fn ffi_achievement_category_label(code: String) -> String {
    achievement_category_label(&code)
}

#[uniffi::export]
pub fn ffi_all_collections() -> Vec<AchievementCollectionDefinition> {
    all_collections()
}

#[uniffi::export]
pub fn ffi_all_collectibles() -> Vec<CollectibleDefinition> {
    all_collectibles()
}

#[uniffi::export]
pub fn ffi_evaluate_collectibles(
    unlocked_badge_codes: Vec<String>,
    current_level: u32,
    claimed_mission_keys: Vec<String>,
    unlocked_collectible_ids: Vec<String>,
    local_date: String,
) -> Result<Vec<CollectibleUnlockPlan>, LucyError> {
    evaluate_collectibles(
        &unlocked_badge_codes,
        current_level,
        &claimed_mission_keys,
        &unlocked_collectible_ids,
        &local_date,
    )
}
