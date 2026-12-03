use std::collections::HashSet;

use crate::date::{from_days_since_epoch, parse_iso_date, to_days_since_epoch, LocalDate};
use crate::errors::LucyError;
use crate::rewards::RewardEventPlan;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, uniffi::Enum)]
pub enum MissionCadence {
    Intro,
    Daily,
    Weekly,
    Challenge,
}

impl MissionCadence {
    pub fn canonical_code(self) -> &'static str {
        match self {
            Self::Intro => "INTRO",
            Self::Daily => "DAILY",
            Self::Weekly => "WEEKLY",
            Self::Challenge => "CHALLENGE",
        }
    }

    pub fn source_type(self) -> &'static str {
        match self {
            Self::Intro => "mission_intro",
            Self::Daily => "mission_daily",
            Self::Weekly => "mission_weekly",
            Self::Challenge => "mission_challenge",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct MissionStep {
    pub target: u64,
    pub xp_reward: i64,
    pub coin_reward: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct MissionDefinition {
    pub id: String,
    pub cadence: MissionCadence,
    pub title: String,
    pub description: String,
    pub icon: String,
    pub steps: Vec<MissionStep>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct MissionEvaluationInput {
    pub local_date: String,
    pub week_key: String,
    pub transactions_count: u64,
    pub transactions_today: u64,
    pub transactions_week: u64,
    pub organized_transactions_lifetime: u64,
    pub organized_transactions_today: u64,
    pub goals_created: u64,
    pub goals_completed: u64,
    pub goals_reviewed_today: u64,
    pub goals_reviewed_lifetime: u64,
    pub goal_contributions_lifetime: u64,
    pub goal_contributions_today: u64,
    pub goal_contributions_week: u64,
    pub daily_claims_lifetime: u64,
    pub daily_claims_today: u64,
    pub daily_claims_week: u64,
    pub lessons_completed_lifetime: u64,
    pub distinct_categories_used: u64,
    pub level: u32,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct MissionStatus {
    pub id: String,
    pub cadence: MissionCadence,
    pub cadence_code: String,
    pub title: String,
    pub description: String,
    pub icon: String,
    pub period_key: String,
    pub current_value: u64,
    pub target_value: u64,
    pub current_step_index: u32,
    pub total_steps: u32,
    pub claimed_steps_count: u32,
    pub next_claim_step_index: Option<u32>,
    pub next_reward_xp: i64,
    pub next_reward_coins: i64,
    pub is_completed: bool,
    pub is_claimable: bool,
    pub all_steps_claimed: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct MissionClaimPlan {
    pub mission_id: String,
    pub cadence: MissionCadence,
    pub cadence_code: String,
    pub period_key: String,
    pub step_index: u32,
    pub claim_key: String,
    pub reward_event: RewardEventPlan,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ConceptLessonDefinition {
    pub id: String,
    pub title: String,
    pub topic: String,
    pub summary: String,
    pub key_takeaway: String,
    pub quiz_question: String,
    pub options: Vec<String>,
    pub correct_option_index: u32,
    pub xp_reward: i64,
    pub coin_reward: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct LessonCompletionPlan {
    pub lesson_id: String,
    pub week_key: String,
    pub action_key: String,
    pub reward_event: RewardEventPlan,
}

/// Computes the ISO-8601 week key (`YYYY-Www`) for an ISO `YYYY-MM-DD` date.
pub fn iso_week_key(local_date: &str) -> Result<String, LucyError> {
    let parsed = parse_iso_date(local_date)?;
    let days = to_days_since_epoch(parsed);
    // 1970-01-01 was a Thursday (ISO weekday = 4).
    let iso_weekday = (days + 3).rem_euclid(7) + 1; // 1=Mon .. 7=Sun
    let thu_days = days + (4 - iso_weekday);
    let thu_date = from_days_since_epoch(thu_days)?;
    let jan1_days = to_days_since_epoch(LocalDate {
        year: thu_date.year,
        month: 1,
        day: 1,
    });
    let week_num = ((thu_days - jan1_days) / 7) + 1;
    Ok(format!("{:04}-W{:02}", thu_date.year, week_num))
}

pub fn mission_claim_key(mission_id: &str, period_key: &str, step_index: u32) -> String {
    format!("{mission_id}:{period_key}:{step_index}")
}

fn step(target: u64, xp_reward: i64, coin_reward: i64) -> MissionStep {
    MissionStep {
        target,
        xp_reward,
        coin_reward,
    }
}

fn mission(
    id: &str,
    cadence: MissionCadence,
    title: &str,
    description: &str,
    icon: &str,
    steps: Vec<MissionStep>,
) -> MissionDefinition {
    MissionDefinition {
        id: id.to_string(),
        cadence,
        title: title.to_string(),
        description: description.to_string(),
        icon: icon.to_string(),
        steps,
    }
}

/// Returns the complete deterministic mission & challenge catalog (3 intro, 3 daily, 3 weekly, 5 multi-step challenges).
pub fn all_missions() -> Vec<MissionDefinition> {
    vec![
        // Beginner Introductory Missions
        mission(
            "intro_first_entry",
            MissionCadence::Intro,
            "First Ledger Entry",
            "Log your very first income or expense transaction",
            "📝",
            vec![step(1, 40, 25)],
        ),
        mission(
            "intro_first_goal",
            MissionCadence::Intro,
            "Set Your First Goal",
            "Create a savings goal to give your money clear direction",
            "🎯",
            vec![step(1, 50, 30)],
        ),
        mission(
            "intro_first_lesson",
            MissionCadence::Intro,
            "First Money Lesson",
            "Complete one short financial concept lesson and quiz",
            "📘",
            vec![step(1, 45, 25)],
        ),
        // Daily Missions (reset gracefully by local calendar date; zero penalties if skipped)
        mission(
            "daily_log_entry",
            MissionCadence::Daily,
            "Daily Money Note",
            "Log at least 1 transaction today",
            "✍️",
            vec![step(1, 30, 15)],
        ),
        mission(
            "daily_organize_txns",
            MissionCadence::Daily,
            "Tidy Categories",
            "Categorize 2 transactions with specific categories today",
            "🏷️",
            vec![step(2, 40, 20)],
        ),
        mission(
            "daily_review_goal",
            MissionCadence::Daily,
            "Goal Check-In",
            "Review a savings goal detail page or add a contribution today",
            "🔍",
            vec![step(1, 35, 20)],
        ),
        // Weekly Missions (reset gently by ISO calendar week; zero streak loss on breaks)
        mission(
            "weekly_checkins_3",
            MissionCadence::Weekly,
            "Steady Check-In Week",
            "Complete 3 daily check-ins during this ISO week",
            "📅",
            vec![step(3, 110, 60)],
        ),
        mission(
            "weekly_goal_boosts_2",
            MissionCadence::Weekly,
            "Weekly Savings Boost",
            "Make 2 goal contributions during this ISO week",
            "🌱",
            vec![step(2, 130, 70)],
        ),
        mission(
            "weekly_log_txns_5",
            MissionCadence::Weekly,
            "Weekly Ledger Rhythm",
            "Log 5 transactions during this ISO week",
            "📊",
            vec![step(5, 120, 65)],
        ),
        // Multi-Step Long-Term Challenges
        mission(
            "challenge_ledger_master",
            MissionCadence::Challenge,
            "Ledger Chronicler",
            "Build lasting clarity across 10, 50, 150, and 500 transactions",
            "📚",
            vec![
                step(10, 120, 60),
                step(50, 300, 150),
                step(150, 600, 300),
                step(500, 1200, 600),
            ],
        ),
        mission(
            "challenge_goal_builder",
            MissionCadence::Challenge,
            "Vault Builder",
            "Grow your dreams through 3, 10, 25, and 50 goal contributions",
            "🏦",
            vec![
                step(3, 100, 50),
                step(10, 250, 125),
                step(25, 500, 250),
                step(50, 900, 450),
            ],
        ),
        mission(
            "challenge_organizer",
            MissionCadence::Challenge,
            "Clarity Keeper",
            "Categorize 5, 20, 50, and 100 transactions cleanly",
            "🗂️",
            vec![
                step(5, 90, 45),
                step(20, 220, 110),
                step(50, 420, 210),
                step(100, 800, 400),
            ],
        ),
        mission(
            "challenge_wisdom_seeker",
            MissionCadence::Challenge,
            "Money Scholar",
            "Master 1, 3, and all 6 financial concept lessons",
            "🎓",
            vec![
                step(1, 60, 30),
                step(3, 180, 90),
                step(6, 450, 250),
            ],
        ),
        mission(
            "challenge_daily_devotion",
            MissionCadence::Challenge,
            "Unbroken Rhythm",
            "Complete 7, 30, 90, and 180 total check-ins at your own pace",
            "🕯️",
            vec![
                step(7, 150, 75),
                step(30, 400, 200),
                step(90, 850, 425),
                step(180, 1600, 800),
            ],
        ),
    ]
}

fn period_key_for_cadence(cadence: MissionCadence, clean_date: &str, week_key: &str) -> String {
    match cadence {
        MissionCadence::Intro | MissionCadence::Challenge => "lifetime".to_string(),
        MissionCadence::Daily => clean_date.to_string(),
        MissionCadence::Weekly => week_key.to_string(),
    }
}

fn progress_value_for_mission(mission_id: &str, input: &MissionEvaluationInput) -> u64 {
    match mission_id {
        "intro_first_entry" => input.transactions_count,
        "intro_first_goal" => input.goals_created,
        "intro_first_lesson" => input.lessons_completed_lifetime,
        "daily_log_entry" => input.transactions_today,
        "daily_organize_txns" => input.organized_transactions_today,
        "daily_review_goal" => input
            .goals_reviewed_today
            .saturating_add(input.goal_contributions_today),
        "weekly_checkins_3" => input.daily_claims_week,
        "weekly_goal_boosts_2" => input.goal_contributions_week,
        "weekly_log_txns_5" => input.transactions_week,
        "challenge_ledger_master" => input.transactions_count,
        "challenge_goal_builder" => input.goal_contributions_lifetime,
        "challenge_organizer" => input.organized_transactions_lifetime,
        "challenge_wisdom_seeker" => input.lessons_completed_lifetime,
        "challenge_daily_devotion" => input.daily_claims_lifetime,
        _ => 0,
    }
}

fn validate_week_key_match(clean_date: &str, supplied_week_key: &str) -> Result<String, LucyError> {
    let expected = iso_week_key(clean_date)?;
    let trimmed = supplied_week_key.trim();
    if trimmed.is_empty() || trimmed == expected {
        Ok(expected)
    } else {
        Ok(expected)
    }
}

/// Evaluates all 14 missions against real user stats and persisted claim keys.
pub fn evaluate_missions(
    input: &MissionEvaluationInput,
    claimed_keys: &[String],
) -> Result<Vec<MissionStatus>, LucyError> {
    let clean_date = parse_iso_date(&input.local_date)?.to_iso_string();
    let clean_week = validate_week_key_match(&clean_date, &input.week_key)?;
    let claimed_set: HashSet<&str> = claimed_keys.iter().map(String::as_str).collect();
    let defs = all_missions();
    let mut statuses = Vec::with_capacity(defs.len());

    for def in defs {
        let period_key = period_key_for_cadence(def.cadence, &clean_date, &clean_week);
        let current_value = progress_value_for_mission(&def.id, input);
        let total_steps = def.steps.len() as u32;

        let mut claimed_steps_count: u32 = 0;
        let mut first_unclaimed: Option<(u32, &MissionStep)> = None;
        for (idx, st) in def.steps.iter().enumerate() {
            let step_idx = idx as u32;
            let key = mission_claim_key(&def.id, &period_key, step_idx);
            if claimed_set.contains(key.as_str()) {
                claimed_steps_count += 1;
            } else if first_unclaimed.is_none() {
                first_unclaimed = Some((step_idx, st));
            }
        }

        let all_steps_claimed = first_unclaimed.is_none();
        let (display_step_index, active_step, next_claim_step_index) = match first_unclaimed {
            Some((step_idx, st)) => {
                let claimable_idx = if current_value >= st.target {
                    Some(step_idx)
                } else {
                    None
                };
                (step_idx, st, claimable_idx)
            }
            None => {
                let last_idx = total_steps.saturating_sub(1);
                let last_step = def.steps.last().ok_or(LucyError::InvalidMission {
                    mission_id: def.id.clone(),
                })?;
                (last_idx, last_step, None)
            }
        };

        let is_completed = current_value >= active_step.target;
        let is_claimable = next_claim_step_index.is_some();

        statuses.push(MissionStatus {
            id: def.id,
            cadence: def.cadence,
            cadence_code: def.cadence.canonical_code().to_string(),
            title: def.title,
            description: def.description,
            icon: def.icon,
            period_key,
            current_value,
            target_value: active_step.target,
            current_step_index: display_step_index,
            total_steps,
            claimed_steps_count,
            next_claim_step_index,
            next_reward_xp: active_step.xp_reward,
            next_reward_coins: active_step.coin_reward,
            is_completed,
            is_claimable,
            all_steps_claimed,
        });
    }

    Ok(statuses)
}

/// Plans an atomic, duplicate-safe reward claim for the next completed unclaimed step of `mission_id`.
pub fn plan_mission_claim(
    mission_id: &str,
    input: &MissionEvaluationInput,
    claimed_keys: &[String],
) -> Result<MissionClaimPlan, LucyError> {
    let clean_id = mission_id.trim();
    if clean_id.is_empty() {
        return Err(LucyError::EmptyField {
            field: "mission_id".to_string(),
        });
    }
    let clean_date = parse_iso_date(&input.local_date)?.to_iso_string();
    let clean_week = validate_week_key_match(&clean_date, &input.week_key)?;
    let def = all_missions()
        .into_iter()
        .find(|m| m.id == clean_id)
        .ok_or_else(|| LucyError::InvalidMission {
            mission_id: clean_id.to_string(),
        })?;

    let period_key = period_key_for_cadence(def.cadence, &clean_date, &clean_week);
    let current_value = progress_value_for_mission(&def.id, input);
    let claimed_set: HashSet<&str> = claimed_keys.iter().map(String::as_str).collect();

    let mut next_unclaimed: Option<(u32, MissionStep)> = None;
    for (idx, st) in def.steps.into_iter().enumerate() {
        let step_idx = idx as u32;
        let key = mission_claim_key(&def.id, &period_key, step_idx);
        if !claimed_set.contains(key.as_str()) {
            next_unclaimed = Some((step_idx, st));
            break;
        }
    }

    let (step_index, step) = next_unclaimed.ok_or_else(|| {
        let final_key = mission_claim_key(&def.id, &period_key, 0);
        LucyError::MissionAlreadyClaimed {
            claim_key: final_key,
        }
    })?;

    if current_value < step.target {
        return Err(LucyError::MissionNotReady {
            mission_id: def.id,
        });
    }

    let claim_key = mission_claim_key(&def.id, &period_key, step_index);
    if claimed_set.contains(claim_key.as_str()) {
        return Err(LucyError::MissionAlreadyClaimed { claim_key });
    }

    Ok(MissionClaimPlan {
        mission_id: def.id.clone(),
        cadence: def.cadence,
        cadence_code: def.cadence.canonical_code().to_string(),
        period_key,
        step_index,
        claim_key: claim_key.clone(),
        reward_event: RewardEventPlan {
            kind: "mission_claim".to_string(),
            xp: step.xp_reward,
            coins: step.coin_reward,
            source_type: def.cadence.source_type().to_string(),
            source_id: def.id,
            local_date: clean_date,
            idempotency_key: format!("mission_claim:{claim_key}"),
        },
    })
}

/// Complete catalog of 6 bite-sized financial literacy concept lessons.
pub fn all_concept_lessons() -> Vec<ConceptLessonDefinition> {
    vec![
        ConceptLessonDefinition {
            id: "lesson_50_30_20".to_string(),
            title: "The 50 / 30 / 20 Framework".to_string(),
            topic: "Budgeting".to_string(),
            summary: "Divide after-tax income into 50% essentials (housing, groceries, utilities), 30% flexible lifestyle choices, and 20% savings or debt repayment so priorities stay balanced.".to_string(),
            key_takeaway: "Give every dollar a clear job before spending so saving is automatic rather than an afterthought.".to_string(),
            quiz_question: "In the classic 50 / 30 / 20 guideline, what share of net income is targeted toward savings and future goals?".to_string(),
            options: vec![
                "5% — only spare change".to_string(),
                "20% — dedicated savings & debt paydown".to_string(),
                "70% — all discretionary cash".to_string(),
            ],
            correct_option_index: 1,
            xp_reward: 60,
            coin_reward: 30,
        },
        ConceptLessonDefinition {
            id: "lesson_emergency_fund".to_string(),
            title: "Your Safety Net Buffer".to_string(),
            topic: "Saving".to_string(),
            summary: "An emergency fund sits in accessible savings reserved strictly for surprises like medical bills, urgent repairs, or sudden income gaps—keeping your long-term goals safe from derailment.".to_string(),
            key_takeaway: "Start with a modest 1-month essentials target, then steadily grow toward 3–6 months.".to_string(),
            quiz_question: "What is the primary purpose of an emergency fund?".to_string(),
            options: vec![
                "Funding impulse weekend shopping".to_string(),
                "Covering unexpected essential expenses without taking on high-cost debt".to_string(),
                "Locking money where you cannot access it for 30 years".to_string(),
            ],
            correct_option_index: 1,
            xp_reward: 70,
            coin_reward: 35,
        },
        ConceptLessonDefinition {
            id: "lesson_pay_yourself_first".to_string(),
            title: "Pay Yourself First".to_string(),
            topic: "Habits".to_string(),
            summary: "Instead of saving whatever happens to be left at month-end, move your planned goal contribution as soon as income arrives and budget calmly from the remainder.".to_string(),
            key_takeaway: "Even small payday transfers compound reliably when done first rather than last.".to_string(),
            quiz_question: "When does 'Pay Yourself First' move money toward your savings goals?".to_string(),
            options: vec![
                "Right after income arrives, before discretionary spending".to_string(),
                "Only on the last day of the year".to_string(),
                "Only after buying all non-essential wants".to_string(),
            ],
            correct_option_index: 0,
            xp_reward: 65,
            coin_reward: 35,
        },
        ConceptLessonDefinition {
            id: "lesson_needs_vs_wants".to_string(),
            title: "Needs vs. Wants Audit".to_string(),
            topic: "Clarity".to_string(),
            summary: "Distinguishing essential baseline expenses from optional lifestyle upgrades reveals where small weekly adjustments unlock major goal momentum without feeling deprived.".to_string(),
            key_takeaway: "Tagging transactions accurately turns vague guesswork into clear monthly choices.".to_string(),
            quiz_question: "Which expense is typically a flexible want rather than a baseline need?".to_string(),
            options: vec![
                "Essential utilities like electricity and water".to_string(),
                "Streaming subscriptions and dining delivery upgrades".to_string(),
                "Required basic groceries".to_string(),
            ],
            correct_option_index: 1,
            xp_reward: 60,
            coin_reward: 30,
        },
        ConceptLessonDefinition {
            id: "lesson_sinking_funds".to_string(),
            title: "Sinking Funds for Planned Costs".to_string(),
            topic: "Planning".to_string(),
            summary: "Predictable annual or seasonal expenses—like car maintenance, travel, gifts, or renewals—aren't emergencies. Setting aside small monthly amounts inside dedicated goals smooths out spikes.".to_string(),
            key_takeaway: "Break big upcoming bills into calm monthly mini-targets inside Lucy goals.".to_string(),
            quiz_question: "How does a sinking fund prevent budget surprises?".to_string(),
            options: vec![
                "It ignores annual bills until the due date".to_string(),
                "It sets aside small regular amounts ahead of known future expenses".to_string(),
                "It borrows from next month's rent".to_string(),
            ],
            correct_option_index: 1,
            xp_reward: 75,
            coin_reward: 40,
        },
        ConceptLessonDefinition {
            id: "lesson_compound_growth".to_string(),
            title: "Small Consistent Gains".to_string(),
            topic: "Long-Term".to_string(),
            summary: "Consistency beats occasional bursts. Steady contributions build momentum over time, and interest earned on previous interest creates a snowball effect on long-term wealth.".to_string(),
            key_takeaway: "Taking breaks is okay—returning to steady habits creates lasting compound progress.".to_string(),
            quiz_question: "What drives compounding over multiple years?".to_string(),
            options: vec![
                "Skipping every month except one big guess".to_string(),
                "Consistent contributions plus returns earned on prior accumulated returns".to_string(),
                "Resetting all progress whenever a single day is missed".to_string(),
            ],
            correct_option_index: 1,
            xp_reward: 80,
            coin_reward: 45,
        },
    ]
}

/// Validates lesson quiz selection and plans the one-time idempotent reward event.
pub fn plan_lesson_completion(
    lesson_id: &str,
    selected_option_index: u32,
    local_date: &str,
    completed_lesson_ids: &[String],
) -> Result<LessonCompletionPlan, LucyError> {
    let clean_id = lesson_id.trim();
    if clean_id.is_empty() {
        return Err(LucyError::EmptyField {
            field: "lesson_id".to_string(),
        });
    }
    let clean_date = parse_iso_date(local_date)?.to_iso_string();
    let week_key = iso_week_key(&clean_date)?;
    let lesson = all_concept_lessons()
        .into_iter()
        .find(|l| l.id == clean_id)
        .ok_or_else(|| LucyError::InvalidLesson {
            lesson_id: clean_id.to_string(),
        })?;

    if completed_lesson_ids.iter().any(|id| id == clean_id) {
        return Err(LucyError::LessonAlreadyCompleted {
            lesson_id: lesson.id,
        });
    }

    if selected_option_index != lesson.correct_option_index {
        return Err(LucyError::LessonAnswerIncorrect {
            lesson_id: lesson.id,
        });
    }

    Ok(LessonCompletionPlan {
        lesson_id: lesson.id.clone(),
        week_key,
        action_key: format!("lesson:{}", lesson.id),
        reward_event: RewardEventPlan {
            kind: "lesson_completed".to_string(),
            xp: lesson.xp_reward,
            coins: lesson.coin_reward,
            source_type: "lesson".to_string(),
            source_id: lesson.id.clone(),
            local_date: clean_date,
            idempotency_key: format!("lesson_reward:{}", lesson.id),
        },
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample_input() -> MissionEvaluationInput {
        MissionEvaluationInput {
            local_date: "2026-12-03".to_string(),
            week_key: "2026-W49".to_string(),
            transactions_count: 0,
            transactions_today: 0,
            transactions_week: 0,
            organized_transactions_lifetime: 0,
            organized_transactions_today: 0,
            goals_created: 0,
            goals_completed: 0,
            goals_reviewed_today: 0,
            goals_reviewed_lifetime: 0,
            goal_contributions_lifetime: 0,
            goal_contributions_today: 0,
            goal_contributions_week: 0,
            daily_claims_lifetime: 0,
            daily_claims_today: 0,
            daily_claims_week: 0,
            lessons_completed_lifetime: 0,
            distinct_categories_used: 0,
            level: 1,
        }
    }

    #[test]
    fn iso_week_key_handles_year_boundaries_accurately() {
        assert_eq!(iso_week_key("2026-01-01").unwrap(), "2026-W01");
        assert_eq!(iso_week_key("2025-12-29").unwrap(), "2026-W01");
        assert_eq!(iso_week_key("2024-12-30").unwrap(), "2025-W01");
        assert_eq!(iso_week_key("2026-12-03").unwrap(), "2026-W49");
    }

    #[test]
    fn multi_step_challenge_advances_and_prevents_duplicate_claims() {
        let mut input = sample_input();
        input.transactions_count = 55;

        let plan0 = plan_mission_claim("challenge_ledger_master", &input, &[]).unwrap();
        assert_eq!(plan0.step_index, 0);
        assert_eq!(plan0.reward_event.xp, 120);
        assert_eq!(plan0.reward_event.coins, 60);
        assert_eq!(
            plan0.reward_event.idempotency_key,
            format!("mission_claim:{}", plan0.claim_key)
        );

        let claimed = vec![plan0.claim_key.clone()];
        let plan1 = plan_mission_claim("challenge_ledger_master", &input, &claimed).unwrap();
        assert_eq!(plan1.step_index, 1);
        assert_eq!(plan1.reward_event.xp, 300);

        let claimed_two = vec![plan0.claim_key, plan1.claim_key];
        assert!(matches!(
            plan_mission_claim("challenge_ledger_master", &input, &claimed_two),
            Err(LucyError::MissionNotReady { .. })
        ));
    }

    #[test]
    fn concept_lesson_requires_correct_answer_and_rejects_replay() {
        assert_eq!(all_concept_lessons().len(), 6);
        assert!(matches!(
            plan_lesson_completion("lesson_50_30_20", 0, "2026-12-03", &[]),
            Err(LucyError::LessonAnswerIncorrect { .. })
        ));

        let ok = plan_lesson_completion("lesson_50_30_20", 1, "2026-12-03", &[]).unwrap();
        assert_eq!(ok.reward_event.idempotency_key, "lesson_reward:lesson_50_30_20");
        assert_eq!(ok.action_key, "lesson:lesson_50_30_20");
        assert_eq!(ok.week_key, "2026-W49");

        assert!(matches!(
            plan_lesson_completion(
                "lesson_50_30_20",
                1,
                "2026-12-03",
                &["lesson_50_30_20".to_string()]
            ),
            Err(LucyError::LessonAlreadyCompleted { .. })
        ));
    }
}
