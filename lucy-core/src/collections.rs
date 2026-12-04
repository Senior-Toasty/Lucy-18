use std::collections::HashSet;

use crate::date::parse_iso_date;
use crate::errors::LucyError;
use crate::rewards::RewardEventPlan;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, uniffi::Enum)]
pub enum CollectibleRarity {
    Common,
    Uncommon,
    Rare,
    Epic,
    Legendary,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, uniffi::Enum)]
pub enum CollectibleSourceType {
    Collection,
    Level,
    MissionChallenge,
    Achievement,
}

impl CollectibleSourceType {
    pub fn canonical_code(self) -> &'static str {
        match self {
            Self::Collection => "collection",
            Self::Level => "level",
            Self::MissionChallenge => "mission_challenge",
            Self::Achievement => "achievement",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct AchievementCollectionDefinition {
    pub id: String,
    pub name: String,
    pub description: String,
    pub icon: String,
    pub category_label: String,
    pub member_codes: Vec<String>,
    pub collectible_id: String,
    pub bonus_xp: i64,
    pub bonus_coins: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CollectibleDefinition {
    pub id: String,
    pub name: String,
    pub description: String,
    pub icon: String,
    pub rarity: CollectibleRarity,
    pub source_type: CollectibleSourceType,
    pub source_type_code: String,
    pub source_id: String,
    pub collection_id: Option<String>,
    pub lore: String,
    pub xp_reward: i64,
    pub coin_reward: i64,
    pub cosmetic_item_id: Option<String>,
    pub world_hook_id: Option<String>,
    pub world_area_name: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct CollectibleUnlockPlan {
    pub collectible: CollectibleDefinition,
    pub reward_event: RewardEventPlan,
}

/// Canonical display category label for every badge code in `lucy-core::achieve`.
pub fn achievement_category_label(code: &str) -> String {
    match code {
        "coin_jar_start"
        | "copper_stash"
        | "silver_cushion"
        | "half_k_haven"
        | "rainy_day_ready"
        | "emerald_reserve"
        | "golden_harbor"
        | "safety_net_pro"
        | "fortress_fund"
        | "quarter_lac_vault"
        | "horizon_fund"
        | "beacon_reserve"
        | "centurion_stash"
        | "emerald_crown_vault"
        | "sovereign_reserve"
        | "treasury_apex"
        | "deposit_spark"
        | "steady_feeder"
        | "compound_habit"
        | "vault_regular"
        | "penny_pincher"
        | "piggy_bank"
        | "nest_egg"
        | "vault_keeper"
        | "wealth_builder" => "Saving".to_string(),
        "first_checkin"
        | "checkin_three"
        | "checkin_five"
        | "checkin_seven"
        | "checkin_fourteen"
        | "checkin_thirty"
        | "checkin_forty_five"
        | "checkin_sixty"
        | "checkin_seventy_five"
        | "checkin_ninety"
        | "streak_3"
        | "streak_5"
        | "streak_10"
        | "streak_21"
        | "streak_45"
        | "streak_60"
        | "streak_120"
        | "streak_180"
        | "streak_270"
        | "streak_500"
        | "week_warrior"
        | "fortnight_focus"
        | "monthly_master"
        | "quarterly_champ"
        | "year_legend"
        | "peak_streak_3"
        | "peak_streak_5"
        | "peak_streak_10"
        | "peak_streak_21"
        | "peak_streak_45"
        | "peak_streak_60"
        | "peak_streak_120"
        | "peak_streak_180"
        | "peak_streak_270"
        | "peak_streak_500"
        | "lifetime_claims_10"
        | "lifetime_claims_25"
        | "lifetime_claims_50"
        | "lifetime_claims_100"
        | "lifetime_claims_150"
        | "lifetime_claims_200"
        | "lifetime_claims_300"
        | "lifetime_claims_365"
        | "lifetime_claims_500"
        | "lifetime_claims_730" => "Streaks & Daily".to_string(),
        "goal_getter" | "goal_crusher" | "ambitious" | "dream_achiever" | "goal_planner"
        | "goal_trio" | "bucket_list_five" | "blueprint_ten" | "vision_fifteen"
        | "goal_architect_25" | "double_victory" | "hat_trick_saver" | "seven_summits"
        | "dozen_dreams" | "fifteen_finishes" | "twenty_triumphs" | "twenty_five_wins"
        | "fifty_milestones" | "top_up_ten" | "goal_engine_15" | "goal_sprinter_75"
        | "hundred_deposits" | "deposit_150" | "deposit_250" | "deposit_350" | "deposit_500" => {
            "Goals".to_string()
        }
        "first_step"
        | "getting_started"
        | "budget_tracker"
        | "money_mindful"
        | "accountant_mode"
        | "finance_master"
        | "five_entries"
        | "twenty_five_entries"
        | "seventy_five_entries"
        | "one_fifty_entries"
        | "two_fifty_entries"
        | "three_fifty_entries"
        | "seven_fifty_entries"
        | "fifteen_hundred_entries"
        | "two_thousand_entries"
        | "two_five_hundred_entries"
        | "first_paycheck"
        | "five_incomes"
        | "fifteen_incomes"
        | "thirty_incomes"
        | "fifty_incomes"
        | "hundred_incomes"
        | "two_fifty_incomes"
        | "ten_expenses"
        | "twenty_five_expenses"
        | "fifty_expenses"
        | "hundred_expenses"
        | "two_fifty_expenses"
        | "five_hundred_expenses"
        | "income_1k"
        | "income_10k"
        | "income_50k"
        | "income_100k"
        | "expense_10k_logged"
        | "two_day_rhythm"
        | "three_day_cadence"
        | "five_day_focus"
        | "full_week_ledger"
        | "ten_day_habit"
        | "two_week_keeper"
        | "three_week_builder"
        | "month_of_clarity"
        | "forty_five_steady"
        | "two_month_anchor"
        | "seventy_five_pulse"
        | "quarter_year_chronicler"
        | "four_month_flow"
        | "five_month_craft"
        | "half_year_historian"
        | "eight_month_anchor"
        | "three_hundred_days"
        | "solar_year_ledger"
        | "five_hundred_days"
        | "two_year_chronicler"
        | "millennium_days"
        | "balanced_flow_pair"
        | "super_earner_250k"
        | "super_earner_500k" => "Transactions & Consistency".to_string(),
        "first_categorized"
        | "dual_lens"
        | "triple_lens"
        | "five_pillars"
        | "full_spectrum"
        | "custom_cat_1"
        | "custom_cat_2"
        | "custom_cat_3"
        | "custom_cat_4"
        | "custom_cat_6"
        | "custom_cat_8"
        | "custom_cat_10"
        | "custom_cat_12"
        | "custom_cat_17"
        | "custom_cat_22"
        | "cat_used_4"
        | "cat_used_6"
        | "cat_used_7"
        | "cat_used_9"
        | "cat_used_10"
        | "cat_used_12"
        | "cat_used_14"
        | "cat_used_16"
        | "cat_used_18"
        | "cat_used_20"
        | "first_budget"
        | "under_budget"
        | "frugal_master"
        | "budget_trio"
        | "budget_five"
        | "budget_ten"
        | "under_budget_2"
        | "under_budget_3"
        | "under_budget_12"
        | "under_budget_24"
        | "expense_1k_tracked"
        | "expense_5k_tracked"
        | "expense_50k_tracked"
        | "expense_100k_tracked"
        | "income_5k_tracked"
        | "income_25k_tracked" => "Organization & Planning".to_string(),
        "level_2" | "level_5" | "rising_star" | "level_15" | "level_20" | "skilled_saver"
        | "level_30" | "level_40" | "veteran" | "level_60" | "level_75" | "level_80"
        | "level_90" | "century_club" | "level_125" | "level_150" | "level_200" | "level_250"
        | "level_300" | "level_400" | "level_500" | "level_600" | "level_750" | "level_850"
        | "level_950" | "level_1000" | "coins_250" | "coins_1000" | "coins_2500" | "coins_5000"
        | "coins_10000" | "coins_25000" | "coins_50000" => "Levels & Treasury".to_string(),
        _ => "Secrets & Moments".to_string(),
    }
}

#[allow(clippy::too_many_arguments)]
fn collection(
    id: &str,
    name: &str,
    description: &str,
    icon: &str,
    category_label: &str,
    member_codes: &[&str],
    collectible_id: &str,
    bonus_xp: i64,
    bonus_coins: i64,
) -> AchievementCollectionDefinition {
    AchievementCollectionDefinition {
        id: id.to_string(),
        name: name.to_string(),
        description: description.to_string(),
        icon: icon.to_string(),
        category_label: category_label.to_string(),
        member_codes: member_codes.iter().map(|c| (*c).to_string()).collect(),
        collectible_id: collectible_id.to_string(),
        bonus_xp,
        bonus_coins,
    }
}

/// Complete catalog of 8 themed milestone achievement collections.
pub fn all_collections() -> Vec<AchievementCollectionDefinition> {
    vec![
        collection(
            "col_starter_essentials",
            "Starter Essentials",
            "Take your first steps across logging, saving, goals, and categories.",
            "🧭",
            "Saving",
            &[
                "first_step",
                "first_checkin",
                "goal_getter",
                "deposit_spark",
                "first_categorized",
            ],
            "col_starter_compass",
            50,
            25,
        ),
        collection(
            "col_steady_saver",
            "Steady Saver",
            "Grow your active goal reserves from your very first coin jar to a full nest egg.",
            "🏦",
            "Saving",
            &["coin_jar_start", "penny_pincher", "piggy_bank", "nest_egg"],
            "col_steady_vault_key",
            120,
            60,
        ),
        collection(
            "col_streak_keeper",
            "Streak Keeper",
            "Show up gently and consistently from 3 days to a full month milestone.",
            "🔥",
            "Streaks & Daily",
            &[
                "streak_3",
                "week_warrior",
                "fortnight_focus",
                "monthly_master",
            ],
            "col_streak_hourglass",
            200,
            100,
        ),
        collection(
            "col_goal_finisher",
            "Goal Finisher",
            "Turn savings intentions into completed milestones again and again.",
            "🏆",
            "Goals",
            &[
                "goal_crusher",
                "double_victory",
                "hat_trick_saver",
                "ambitious",
            ],
            "col_finisher_seal",
            220,
            110,
        ),
        collection(
            "col_ledger_analyst",
            "Ledger Analyst",
            "Capture clear financial records from 10 to 100 transactions.",
            "📊",
            "Transactions & Consistency",
            &[
                "getting_started",
                "twenty_five_entries",
                "budget_tracker",
                "money_mindful",
            ],
            "col_ledger_quill",
            180,
            90,
        ),
        collection(
            "col_organized_budgeter",
            "Organized Budgeter",
            "Bring crisp clarity to your cashflow with diverse spending and income categories.",
            "🏷️",
            "Organization & Planning",
            &["dual_lens", "triple_lens", "five_pillars", "full_spectrum"],
            "col_clarity_prism",
            140,
            70,
        ),
        collection(
            "col_rising_explorer",
            "Rising Explorer",
            "Ascend through Lucy's foundational experience tiers up to Level 25.",
            "⭐",
            "Levels & Treasury",
            &["level_2", "level_5", "rising_star", "skilled_saver"],
            "col_rising_compass",
            200,
            100,
        ),
        collection(
            "col_secret_hunter",
            "Secret Hunter",
            "Uncover hidden time-of-day and resilience achievements off the beaten path.",
            "🏮",
            "Secrets & Moments",
            &[
                "early_bird",
                "night_owl",
                "midnight_auditor",
                "comeback_kid",
            ],
            "col_secret_lantern",
            300,
            150,
        ),
    ]
}

#[allow(clippy::too_many_arguments)]
fn collectible(
    id: &str,
    name: &str,
    description: &str,
    icon: &str,
    rarity: CollectibleRarity,
    source_type: CollectibleSourceType,
    source_id: &str,
    collection_id: Option<&str>,
    lore: &str,
    xp_reward: i64,
    coin_reward: i64,
    cosmetic_item_id: Option<&str>,
    world_hook_id: Option<&str>,
    world_area_name: Option<&str>,
) -> CollectibleDefinition {
    CollectibleDefinition {
        id: id.to_string(),
        name: name.to_string(),
        description: description.to_string(),
        icon: icon.to_string(),
        rarity,
        source_type,
        source_type_code: source_type.canonical_code().to_string(),
        source_id: source_id.to_string(),
        collection_id: collection_id.map(str::to_string),
        lore: lore.to_string(),
        xp_reward,
        coin_reward,
        cosmetic_item_id: cosmetic_item_id.map(str::to_string),
        world_hook_id: world_hook_id.map(str::to_string),
        world_area_name: world_area_name.map(str::to_string),
    }
}

/// Complete catalog of 14 collectibles earned from collections, levels, challenges, and milestone achievements.
pub fn all_collectibles() -> Vec<CollectibleDefinition> {
    vec![
        collectible(
            "col_starter_compass",
            "Starter Brass Compass",
            "Unlocked by completing the Starter Essentials collection.",
            "🧭",
            CollectibleRarity::Common,
            CollectibleSourceType::Collection,
            "col_starter_essentials",
            Some("col_starter_essentials"),
            "Every lasting savings journey starts with a simple sense of direction.",
            50,
            25,
            None,
            Some("world_town_square"),
            Some("Town Square Guildhall"),
        ),
        collectible(
            "col_steady_vault_key",
            "Brass Vault Key",
            "Unlocked by completing the Steady Saver collection.",
            "🗝️",
            CollectibleRarity::Uncommon,
            CollectibleSourceType::Collection,
            "col_steady_saver",
            Some("col_steady_saver"),
            "A heavy heirloom key forged as your reserve grows from coins to safety.",
            120,
            60,
            None,
            Some("world_savings_harbor"),
            Some("Savings Harbor"),
        ),
        collectible(
            "col_streak_hourglass",
            "Ember Hourglass",
            "Unlocked by completing the Streak Keeper collection.",
            "⏳",
            CollectibleRarity::Rare,
            CollectibleSourceType::Collection,
            "col_streak_keeper",
            Some("col_streak_keeper"),
            "Marks calm, patient momentum—always ready to turn again when you return.",
            200,
            100,
            None,
            None,
            None,
        ),
        collectible(
            "col_finisher_seal",
            "Dream Finisher Seal",
            "Unlocked by completing the Goal Finisher collection.",
            "🏅",
            CollectibleRarity::Rare,
            CollectibleSourceType::Collection,
            "col_goal_finisher",
            Some("col_goal_finisher"),
            "Stamped onto plans that crossed all the way from wish to accomplished reality.",
            220,
            110,
            None,
            Some("world_dream_pavilion"),
            Some("Dream Pavilion"),
        ),
        collectible(
            "col_ledger_quill",
            "Archivist Quill",
            "Unlocked by completing the Ledger Analyst collection.",
            "🪶",
            CollectibleRarity::Rare,
            CollectibleSourceType::Collection,
            "col_ledger_analyst",
            Some("col_ledger_analyst"),
            "Kept crisp through a hundred real-world entries recorded cleanly.",
            180,
            90,
            None,
            Some("world_ledger_hall"),
            Some("Archivist Ledger Hall"),
        ),
        collectible(
            "col_clarity_prism",
            "Clarity Prism",
            "Unlocked by completing the Organized Budgeter collection.",
            "🔮",
            CollectibleRarity::Uncommon,
            CollectibleSourceType::Collection,
            "col_organized_budgeter",
            Some("col_organized_budgeter"),
            "Splits daily spending into clear, honest beams of insight.",
            140,
            70,
            None,
            None,
            None,
        ),
        collectible(
            "col_rising_compass",
            "Explorer's Medallion",
            "Unlocked by completing the Rising Explorer collection.",
            "🪙",
            CollectibleRarity::Rare,
            CollectibleSourceType::Collection,
            "col_rising_explorer",
            Some("col_rising_explorer"),
            "Awards Lucy's Mint & Silver Explorer Medallion in the Wardrobe!",
            200,
            100,
            Some("acc_explorer_medallion"),
            Some("world_observatory"),
            Some("Horizon Observatory"),
        ),
        collectible(
            "col_secret_lantern",
            "Lantern of Secrets",
            "Unlocked by completing the Secret Hunter collection.",
            "🏮",
            CollectibleRarity::Epic,
            CollectibleSourceType::Collection,
            "col_secret_hunter",
            Some("col_secret_hunter"),
            "Unlocks the Golden Observatory night backdrop in Lucy's Wardrobe.",
            300,
            150,
            Some("env_observatory_sky"),
            Some("world_hidden_atelier"),
            Some("Secret Atelier"),
        ),
        collectible(
            "lvl_15_badge_crest",
            "Momentum Crest",
            "Earned upon reaching Experience Level 15.",
            "🔰",
            CollectibleRarity::Uncommon,
            CollectibleSourceType::Level,
            "15",
            None,
            "Worn by savers whose small habits have settled into real confidence.",
            100,
            50,
            None,
            None,
            None,
        ),
        collectible(
            "lvl_50_veteran_medal",
            "Veteran Laurel Seal",
            "Earned upon reaching Experience Level 50.",
            "🎖️",
            CollectibleRarity::Rare,
            CollectibleSourceType::Level,
            "50",
            None,
            "Fifty tiers of thoughtful tracking, steady saving, and resilient choices.",
            350,
            175,
            None,
            None,
            None,
        ),
        collectible(
            "lvl_100_century_crown",
            "Century Vault Emblem",
            "Earned upon ascending to Experience Level 100.",
            "🏛️",
            CollectibleRarity::Epic,
            CollectibleSourceType::Level,
            "100",
            None,
            "Grants founding access to the Century Vault district in Lucy World.",
            750,
            375,
            None,
            Some("world_golden_vault"),
            Some("Century Vault"),
        ),
        collectible(
            "col_ledger_tome",
            "Grand Chronicler Tome",
            "Complete every tier of the Ledger Chronicler challenge (500 transactions).",
            "📕",
            CollectibleRarity::Epic,
            CollectibleSourceType::MissionChallenge,
            "challenge_ledger_master:lifetime:3",
            None,
            "Bound from five hundred honest ledger notes written over time.",
            500,
            250,
            None,
            None,
            None,
        ),
        collectible(
            "col_wisdom_scroll",
            "Money Scholar's Scroll",
            "Master all 6 financial concept lessons in the Money Scholar challenge.",
            "📜",
            CollectibleRarity::Rare,
            CollectibleSourceType::MissionChallenge,
            "challenge_wisdom_seeker:lifetime:2",
            None,
            "Unlocks the Sapphire Scholar Beret for Lucy's wardrobe!",
            250,
            125,
            Some("hat_scholar_beret"),
            Some("world_scholar_study"),
            Some("Scholar's Study"),
        ),
        collectible(
            "col_year_legend_trophy",
            "Sovereign Solar Trophy",
            "Unlock the Year-Round Legend achievement (365-day streak milestone).",
            "☀️",
            CollectibleRarity::Legendary,
            CollectibleSourceType::Achievement,
            "year_legend",
            None,
            "Unlocks the Sovereign Ember Hoodie outfit and the Solar Summit monument.",
            800,
            400,
            Some("outfit_sovereign_ember"),
            Some("world_solar_summit"),
            Some("Solar Summit"),
        ),
    ]
}

/// Evaluates newly earned collectibles and emits atomic reward events with `idempotency_key = "collectible:<id>"`.
pub fn evaluate_collectibles(
    unlocked_badge_codes: &[String],
    current_level: u32,
    claimed_mission_keys: &[String],
    unlocked_collectible_ids: &[String],
    local_date: &str,
) -> Result<Vec<CollectibleUnlockPlan>, LucyError> {
    let clean_date = parse_iso_date(local_date)?.to_iso_string();
    let badges: HashSet<&str> = unlocked_badge_codes.iter().map(String::as_str).collect();
    let mission_keys: HashSet<&str> = claimed_mission_keys.iter().map(String::as_str).collect();
    let existing_collectibles: HashSet<&str> = unlocked_collectible_ids
        .iter()
        .map(String::as_str)
        .collect();

    let collections = all_collections();
    let completed_collections: HashSet<&str> = collections
        .iter()
        .filter(|col| {
            col.member_codes
                .iter()
                .all(|code| badges.contains(code.as_str()))
        })
        .map(|col| col.id.as_str())
        .collect();

    let mut unlocked = Vec::new();
    for item in all_collectibles() {
        if existing_collectibles.contains(item.id.as_str()) {
            continue;
        }
        let satisfied = match item.source_type {
            CollectibleSourceType::Collection => {
                completed_collections.contains(item.source_id.as_str())
            }
            CollectibleSourceType::Level => item
                .source_id
                .parse::<u32>()
                .map(|req| current_level >= req)
                .unwrap_or(false),
            CollectibleSourceType::MissionChallenge => {
                mission_keys.contains(item.source_id.as_str())
            }
            CollectibleSourceType::Achievement => badges.contains(item.source_id.as_str()),
        };

        if satisfied {
            unlocked.push(CollectibleUnlockPlan {
                reward_event: RewardEventPlan {
                    kind: "collectible_unlocked".to_string(),
                    xp: item.xp_reward,
                    coins: item.coin_reward,
                    source_type: item.source_type.canonical_code().to_string(),
                    source_id: item.id.clone(),
                    local_date: clean_date.clone(),
                    idempotency_key: format!("collectible:{}", item.id),
                },
                collectible: item,
            });
        }
    }

    Ok(unlocked)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::achieve::all_achievements;

    #[test]
    fn every_collection_member_exists_in_achievement_catalog() {
        let codes: HashSet<String> = all_achievements().into_iter().map(|a| a.code).collect();
        for col in all_collections() {
            assert!(
                !col.member_codes.is_empty(),
                "Collection {} must have members",
                col.id
            );
            for member in &col.member_codes {
                assert!(
                    codes.contains(member),
                    "Collection {} references missing badge code {}",
                    col.id,
                    member
                );
            }
        }
    }

    #[test]
    fn collectible_catalog_constraints_match_backup_and_sync_bounds() {
        let defs = all_collectibles();
        assert_eq!(defs.len(), 14);
        let mut ids = HashSet::new();
        for col in &defs {
            assert!(ids.insert(col.id.clone()));
            assert!(col.id.len() <= 64);
            assert!(col.source_id.len() <= 64);
            if let Some(cid) = &col.collection_id {
                assert!(cid.len() <= 64);
            }
            assert!(matches!(
                col.source_type_code.as_str(),
                "collection" | "level" | "mission_challenge" | "achievement"
            ));
        }
    }

    #[test]
    fn evaluate_collectibles_grants_once_and_skips_owned() {
        let starter_badges = vec![
            "first_step".to_string(),
            "first_checkin".to_string(),
            "goal_getter".to_string(),
            "deposit_spark".to_string(),
            "first_categorized".to_string(),
        ];
        let plans = evaluate_collectibles(&starter_badges, 15, &[], &[], "2026-12-03").unwrap();
        assert_eq!(plans.len(), 2);
        let ids: HashSet<String> = plans.iter().map(|p| p.collectible.id.clone()).collect();
        assert!(ids.contains("col_starter_compass"));
        assert!(ids.contains("lvl_15_badge_crest"));
        assert_eq!(
            plans[0].reward_event.idempotency_key,
            format!("collectible:{}", plans[0].collectible.id)
        );

        let after = evaluate_collectibles(
            &starter_badges,
            15,
            &[],
            &[
                "col_starter_compass".to_string(),
                "lvl_15_badge_crest".to_string(),
            ],
            "2026-12-03",
        )
        .unwrap();
        assert!(after.is_empty());
    }
}
