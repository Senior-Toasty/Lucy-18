package com.lucy.app.ui.rewards

import uniffi.lucy_core.AchievementConditionType
import uniffi.lucy_core.AchievementDefinition
import uniffi.lucy_core.LevelInfo
import uniffi.lucy_core.StatsSnapshot
import kotlin.math.pow

enum class BadgeCategory(val label: String) {
    SAVING("Saving"),
    CONSISTENCY("Consistency"),
    GOALS("Goals"),
    TRANSACTIONS("Transactions"),
    MILESTONES("Milestones"),
    LEARNING("Learning"),
    LONG_TERM("Long-Term"),
    ORGANISATION("Organisation"),
    DAILY_ENGAGEMENT("Daily"),
    SPECIAL("Special"),
}

data class BadgeProgress(
    val current: Long,
    val target: Long,
    val fraction: Float,
    val label: String,
)

object BadgeCatalogMetadata {

    fun categoryFor(def: AchievementDefinition): BadgeCategory {
        if (def.isSecret) return BadgeCategory.SPECIAL
        return when (def.code) {
            "balanced_flow_pair" -> BadgeCategory.CONSISTENCY
            "income_5k_tracked", "income_25k_tracked" -> BadgeCategory.LEARNING
            "super_earner_250k", "super_earner_500k" -> BadgeCategory.SPECIAL
            else -> when (def.conditionType) {
                AchievementConditionType.SAVINGS_TOTAL -> BadgeCategory.SAVING
                AchievementConditionType.DISTINCT_TXN_DAYS -> BadgeCategory.CONSISTENCY
                AchievementConditionType.GOALS_CREATED,
                AchievementConditionType.GOALS_COMPLETED -> BadgeCategory.GOALS
                AchievementConditionType.CONTRIBUTIONS_COUNT -> when (def.code) {
                    "deposit_spark", "steady_feeder", "compound_habit", "vault_regular" -> BadgeCategory.SAVING
                    else -> BadgeCategory.GOALS
                }
                AchievementConditionType.TRANSACTIONS_COUNT,
                AchievementConditionType.INCOME_COUNT,
                AchievementConditionType.EXPENSE_COUNT,
                AchievementConditionType.TOTAL_INCOME_MINOR -> BadgeCategory.TRANSACTIONS
                AchievementConditionType.LEVEL_REACHED,
                AchievementConditionType.TOTAL_COINS_EARNED -> BadgeCategory.MILESTONES
                AchievementConditionType.BUDGETS_CREATED,
                AchievementConditionType.BUDGET_MONTHS_UNDER,
                AchievementConditionType.TOTAL_EXPENSE_MINOR -> BadgeCategory.LEARNING
                AchievementConditionType.DISTINCT_CATEGORIES_USED -> when (def.code) {
                    "first_categorized", "dual_lens", "triple_lens", "five_pillars", "full_spectrum" -> BadgeCategory.LEARNING
                    else -> BadgeCategory.ORGANISATION
                }
                AchievementConditionType.CATEGORIES_TOTAL -> BadgeCategory.ORGANISATION
                AchievementConditionType.LONGEST_STREAK_DAYS -> BadgeCategory.LONG_TERM
                AchievementConditionType.DAILY_CLAIMS_TOTAL -> when {
                    def.code.startsWith("lifetime_claims_") -> BadgeCategory.LONG_TERM
                    else -> BadgeCategory.DAILY_ENGAGEMENT
                }
                AchievementConditionType.STREAK_DAYS -> when (def.code) {
                    "quarterly_champ", "year_legend" -> BadgeCategory.LONG_TERM
                    else -> BadgeCategory.DAILY_ENGAGEMENT
                }
                AchievementConditionType.TIME_LOGGED,
                AchievementConditionType.SINGLE_TRANSACTION,
                AchievementConditionType.SINGLE_INCOME,
                AchievementConditionType.BALANCE_RECOVERY -> BadgeCategory.SPECIAL
            }
        }
    }

    fun progressFor(
        def: AchievementDefinition,
        snapshot: StatsSnapshot?,
        levelInfo: LevelInfo,
        currencyExponent: Int,
        isUnlocked: Boolean,
    ): BadgeProgress {
        if (isUnlocked) {
            val target = def.conditionValue.coerceAtLeast(1L)
            return BadgeProgress(
                current = target,
                target = target,
                fraction = 1f,
                label = "Completed",
            )
        }
        if (snapshot == null) {
            return BadgeProgress(0L, def.conditionValue.coerceAtLeast(1L), 0f, "0 / ${def.conditionValue}")
        }

        val scale = 10.0.pow(currencyExponent.coerceIn(0, 6)).toLong().coerceAtLeast(1L)
        val target = def.conditionValue.coerceAtLeast(1L)

        val current: Long = when (def.conditionType) {
            AchievementConditionType.TRANSACTIONS_COUNT -> snapshot.transactionsCount.toLong()
            AchievementConditionType.SAVINGS_TOTAL -> (snapshot.totalSavedActiveMinor / scale).coerceAtLeast(0L)
            AchievementConditionType.STREAK_DAYS -> snapshot.currentStreak.toLong()
            AchievementConditionType.GOALS_CREATED -> snapshot.goalsCreated.toLong()
            AchievementConditionType.GOALS_COMPLETED -> snapshot.goalsCompleted.toLong()
            AchievementConditionType.BUDGETS_CREATED -> snapshot.budgetsCreated.toLong()
            AchievementConditionType.BUDGET_MONTHS_UNDER -> snapshot.budgetMonthsUnder.toLong()
            AchievementConditionType.LEVEL_REACHED -> levelInfo.level.toLong()
            AchievementConditionType.INCOME_COUNT -> snapshot.incomeCount.toLong()
            AchievementConditionType.EXPENSE_COUNT -> {
                if (def.code == "balanced_flow_pair") {
                    ((if (snapshot.incomeCount >= 1uL) 1L else 0L) + if (snapshot.expenseCount >= 1uL) 1L else 0L)
                } else {
                    snapshot.expenseCount.toLong()
                }
            }
            AchievementConditionType.DISTINCT_TXN_DAYS -> snapshot.distinctTxnDays.toLong()
            AchievementConditionType.DISTINCT_CATEGORIES_USED -> snapshot.distinctCategoriesUsed.toLong()
            AchievementConditionType.CATEGORIES_TOTAL -> snapshot.categoriesTotal.toLong()
            AchievementConditionType.CONTRIBUTIONS_COUNT -> snapshot.contributionsCount.toLong()
            AchievementConditionType.TOTAL_INCOME_MINOR -> (snapshot.totalIncomeMinor / scale).coerceAtLeast(0L)
            AchievementConditionType.TOTAL_EXPENSE_MINOR -> (snapshot.totalExpenseMinor / scale).coerceAtLeast(0L)
            AchievementConditionType.LONGEST_STREAK_DAYS -> snapshot.longestStreak.toLong()
            AchievementConditionType.DAILY_CLAIMS_TOTAL -> snapshot.dailyClaimsTotal.toLong()
            AchievementConditionType.TOTAL_COINS_EARNED -> snapshot.totalCoinsEarned
            AchievementConditionType.TIME_LOGGED,
            AchievementConditionType.SINGLE_TRANSACTION,
            AchievementConditionType.SINGLE_INCOME,
            AchievementConditionType.BALANCE_RECOVERY -> 0L
        }

        val effectiveTarget = if (def.code == "balanced_flow_pair") 2L else target
        val clamped = current.coerceIn(0L, effectiveTarget)
        val fraction = if (effectiveTarget > 0L) {
            (clamped.toFloat() / effectiveTarget.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val label = when {
            def.isSecret -> "Hidden milestone"
            def.requiresBudgets -> "Requires Budgets (upcoming)"
            else -> "$clamped / $effectiveTarget"
        }
        return BadgeProgress(
            current = clamped,
            target = effectiveTarget,
            fraction = fraction,
            label = label,
        )
    }
}
