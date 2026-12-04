/// Canonical progression level metadata derived solely from total XP (ADR-010, AUD-20).
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct LevelInfo {
    pub level: u32,
    pub title: String,
    pub total_xp: i64,
    pub current_level_floor_xp: i64,
    pub next_level_xp: i64,
    pub xp_in_level: i64,
    pub xp_for_next_level: i64,
    pub progress_bps: u32,
    pub is_max_level: bool,
}

use crate::date::parse_iso_date;
use crate::errors::LucyError;
use crate::rewards::RewardEventPlan;

pub const MAX_LEVEL: u32 = 1_000;
pub const MAX_LEVEL_XP: i64 = 21_350_000;

/// Computes canonical level, title, and intra-level progress from `total_xp`.
///
/// Bands (strictly disjoint, preserving L1–100 floors cleanly while scaling to Level 1,000):
/// - `0 .. 4,999`: `500` XP/level -> Levels 1..10 (`"Coin Collector"`)
/// - `5,000 .. 19,999`: `1,000` XP/level -> Levels 11..25 (`"Gem Hoarder"`)
/// - `20,000 .. 74,999`: `2,200` XP/level -> Levels 26..50 (`"Savings Champion"`)
/// - `75,000 .. 249,999`: `3,500` XP/level -> Levels 51..100 (`"Wealth Wizard"`)
/// - `250,000 .. 799,999`: `5,500` XP/level -> Levels 101..200 (`"Treasury Warden"`)
/// - `800,000 .. 2,149,999`: `9,000` XP/level -> Levels 201..350 (`"Prosperity Tactician"`)
/// - `2,150,000 .. 4,249,999`: `14,000` XP/level -> Levels 351..500 (`"Fortune Architect"`)
/// - `4,250,000 .. 8,649,999`: `22,000` XP/level -> Levels 501..700 (`"Ledger Sovereign"`)
/// - `8,650,000 .. 13,899,999`: `35,000` XP/level -> Levels 701..850 (`"Grand Steward"`)
/// - `13,900,000 .. 21,349,999`: `50,000` XP/level -> Levels 851..999 (`"Apex Paragon"`)
/// - `>= 21,350,000`: capped at Level 1,000 (`"Financial Legend"`, `is_max_level = true`)
pub fn level_info(total_xp: i64) -> LevelInfo {
    let xp = total_xp.max(0);

    if xp >= MAX_LEVEL_XP {
        return LevelInfo {
            level: MAX_LEVEL,
            title: "Financial Legend".to_string(),
            total_xp: xp,
            current_level_floor_xp: MAX_LEVEL_XP,
            next_level_xp: MAX_LEVEL_XP,
            xp_in_level: 0,
            xp_for_next_level: 0,
            progress_bps: 10_000,
            is_max_level: true,
        };
    }

    let (base_level, band_start, step, title) = if xp < 5_000 {
        (1_u32, 0_i64, 500_i64, "Coin Collector")
    } else if xp < 20_000 {
        (11_u32, 5_000_i64, 1_000_i64, "Gem Hoarder")
    } else if xp < 75_000 {
        (26_u32, 20_000_i64, 2_200_i64, "Savings Champion")
    } else if xp < 250_000 {
        (51_u32, 75_000_i64, 3_500_i64, "Wealth Wizard")
    } else if xp < 800_000 {
        (101_u32, 250_000_i64, 5_500_i64, "Treasury Warden")
    } else if xp < 2_150_000 {
        (201_u32, 800_000_i64, 9_000_i64, "Prosperity Tactician")
    } else if xp < 4_250_000 {
        (351_u32, 2_150_000_i64, 14_000_i64, "Fortune Architect")
    } else if xp < 8_650_000 {
        (501_u32, 4_250_000_i64, 22_000_i64, "Ledger Sovereign")
    } else if xp < 13_900_000 {
        (701_u32, 8_650_000_i64, 35_000_i64, "Grand Steward")
    } else {
        (851_u32, 13_900_000_i64, 50_000_i64, "Apex Paragon")
    };

    let offset = (xp - band_start) / step;
    let level = base_level + (offset as u32);
    let floor_xp = band_start + offset * step;
    let next_xp = floor_xp + step;
    let xp_in_level = xp - floor_xp;
    let progress_bps = ((xp_in_level * 10_000) / step) as u32;

    LevelInfo {
        level,
        title: title.to_string(),
        total_xp: xp,
        current_level_floor_xp: floor_xp,
        next_level_xp: next_xp,
        xp_in_level,
        xp_for_next_level: step,
        progress_bps,
        is_max_level: false,
    }
}

/// Canonical one-time coin bonus awarded on reaching `level` (`2..=1,000`).
/// Never grants XP to avoid self-feeding progression loops.
pub fn coins_for_level(level: u32) -> i64 {
    if level <= 1 || level > MAX_LEVEL {
        return 0;
    }
    if level == MAX_LEVEL {
        2_500
    } else if level.is_multiple_of(500) {
        1_000
    } else if level.is_multiple_of(100) {
        400
    } else if level.is_multiple_of(50) {
        200
    } else if level.is_multiple_of(25) {
        100
    } else if level.is_multiple_of(10) {
        50
    } else if level.is_multiple_of(5) {
        25
    } else {
        10 + ((i64::from(level) - 1) / 50) * 5
    }
}

/// Plans idempotent level-up coin grants for crossing from `from_level` to `to_level`.
pub fn plan_level_up_rewards(
    from_level: u32,
    to_level: u32,
    local_date: &str,
) -> Result<Vec<RewardEventPlan>, LucyError> {
    let clean_date = parse_iso_date(local_date)?.to_iso_string();
    let clamped_from = from_level.max(1);
    let clamped_to = to_level.min(MAX_LEVEL);
    if clamped_to <= clamped_from {
        return Ok(Vec::new());
    }

    let mut plans = Vec::new();
    for lvl in (clamped_from + 1)..=clamped_to {
        let coins = coins_for_level(lvl);
        if coins > 0 {
            plans.push(RewardEventPlan {
                kind: "level_up".to_string(),
                xp: 0,
                coins,
                source_type: "level_up".to_string(),
                source_id: lvl.to_string(),
                local_date: clean_date.clone(),
                idempotency_key: format!("level_up:{lvl}"),
            });
        }
    }
    Ok(plans)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn level_bands_are_disjoint_and_monotone_to_1000() {
        assert_eq!(level_info(-50).level, 1);
        assert_eq!(level_info(-50).total_xp, 0);

        let l1 = level_info(0);
        assert_eq!(l1.level, 1);
        assert_eq!(l1.title, "Coin Collector");
        assert_eq!(l1.next_level_xp, 500);
        assert_eq!(l1.progress_bps, 0);

        let l10_start = level_info(4_500);
        assert_eq!(l10_start.level, 10);
        assert_eq!(l10_start.xp_in_level, 0);

        let l11 = level_info(5_000);
        assert_eq!(l11.level, 11);
        assert_eq!(l11.title, "Gem Hoarder");

        let l26 = level_info(20_000);
        assert_eq!(l26.level, 26);
        assert_eq!(l26.title, "Savings Champion");

        let l51 = level_info(75_000);
        assert_eq!(l51.level, 51);
        assert_eq!(l51.title, "Wealth Wizard");

        let l100_pre = level_info(249_999);
        assert_eq!(l100_pre.level, 100);
        assert_eq!(l100_pre.title, "Wealth Wizard");
        assert!(!l100_pre.is_max_level);

        let l101 = level_info(250_000);
        assert_eq!(l101.level, 101);
        assert_eq!(l101.title, "Treasury Warden");
        assert_eq!(l101.xp_for_next_level, 5_500);
        assert!(!l101.is_max_level);

        let l201 = level_info(800_000);
        assert_eq!(l201.level, 201);
        assert_eq!(l201.title, "Prosperity Tactician");
        assert_eq!(l201.xp_for_next_level, 9_000);

        let l351 = level_info(2_150_000);
        assert_eq!(l351.level, 351);
        assert_eq!(l351.title, "Fortune Architect");
        assert_eq!(l351.xp_for_next_level, 14_000);

        let l501 = level_info(4_250_000);
        assert_eq!(l501.level, 501);
        assert_eq!(l501.title, "Ledger Sovereign");
        assert_eq!(l501.xp_for_next_level, 22_000);

        let l701 = level_info(8_650_000);
        assert_eq!(l701.level, 701);
        assert_eq!(l701.title, "Grand Steward");
        assert_eq!(l701.xp_for_next_level, 35_000);

        let l851 = level_info(13_900_000);
        assert_eq!(l851.level, 851);
        assert_eq!(l851.title, "Apex Paragon");
        assert_eq!(l851.xp_for_next_level, 50_000);

        let l999_end = level_info(21_349_999);
        assert_eq!(l999_end.level, 999);
        assert_eq!(l999_end.title, "Apex Paragon");
        assert!(!l999_end.is_max_level);

        let max = level_info(21_350_000);
        assert_eq!(max.level, 1_000);
        assert_eq!(max.title, "Financial Legend");
        assert!(max.is_max_level);
        assert_eq!(max.progress_bps, 10_000);

        let above_max = level_info(50_000_000);
        assert_eq!(above_max.level, 1_000);
        assert!(above_max.is_max_level);

        // Monotonicity sweep across every 25,000 XP + all band boundaries
        let mut prev_level = 1_u32;
        for xp in (0..=22_000_000_i64).step_by(25_000) {
            let info = level_info(xp);
            assert!(info.level >= prev_level);
            assert!(info.level <= MAX_LEVEL);
            prev_level = info.level;
        }
    }

    #[test]
    fn level_up_coin_plans_are_idempotent_and_never_grant_xp() {
        assert!(plan_level_up_rewards(1, 1, "2026-12-01")
            .unwrap()
            .is_empty());
        let plans = plan_level_up_rewards(1, 5, "2026-12-01").unwrap();
        assert_eq!(plans.len(), 4);
        assert!(plans.iter().all(|p| p.xp == 0 && p.kind == "level_up"));
        assert_eq!(plans[0].coins, 10);
        assert_eq!(plans[0].idempotency_key, "level_up:2");
        assert_eq!(plans[3].coins, 25);
        assert_eq!(plans[3].idempotency_key, "level_up:5");
        assert_eq!(coins_for_level(100), 400);
        assert_eq!(coins_for_level(500), 1_000);
        assert_eq!(coins_for_level(1_000), 2_500);
    }
}
