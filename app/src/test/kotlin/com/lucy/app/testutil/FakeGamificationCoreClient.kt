package com.lucy.app.testutil

import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import uniffi.lucy_core.AchievementCollectionDefinition
import uniffi.lucy_core.AchievementConditionType
import uniffi.lucy_core.AchievementDefinition
import uniffi.lucy_core.AchievementRarity
import uniffi.lucy_core.AchievementUnlockPlan
import uniffi.lucy_core.CategoryTotal
import uniffi.lucy_core.CoinBalanceSummary
import uniffi.lucy_core.CoinPurchasePlan
import uniffi.lucy_core.CollectibleDefinition
import uniffi.lucy_core.CollectibleRarity
import uniffi.lucy_core.CollectibleSourceType
import uniffi.lucy_core.CollectibleUnlockPlan
import uniffi.lucy_core.ConceptLessonDefinition
import uniffi.lucy_core.CurrencyConversionResult
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.DailyClaimPlan
import uniffi.lucy_core.DailySummary
import uniffi.lucy_core.FinancialOverview
import uniffi.lucy_core.GoalEntry
import uniffi.lucy_core.GoalEntryKind
import uniffi.lucy_core.GoalMilestoneDelta
import uniffi.lucy_core.GoalMilestonePlan
import uniffi.lucy_core.GoalMilestoneState
import uniffi.lucy_core.GoalMutationPlan
import uniffi.lucy_core.GoalState
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalSummary
import uniffi.lucy_core.GoalWithEntries
import uniffi.lucy_core.LessonCompletionPlan
import uniffi.lucy_core.LevelInfo
import uniffi.lucy_core.MissionCadence
import uniffi.lucy_core.MissionClaimPlan
import uniffi.lucy_core.MissionDefinition
import uniffi.lucy_core.MissionEvaluationInput
import uniffi.lucy_core.MissionStatus
import uniffi.lucy_core.MissionStep
import uniffi.lucy_core.Money
import uniffi.lucy_core.OverallSavingsSummary
import uniffi.lucy_core.RewardEventPlan
import uniffi.lucy_core.SavingsModel
import uniffi.lucy_core.StatsSnapshot
import uniffi.lucy_core.StreakEvaluation
import uniffi.lucy_core.StreakState
import uniffi.lucy_core.TransactionDraft
import uniffi.lucy_core.TransactionKind
import uniffi.lucy_core.TransactionRecord
import uniffi.lucy_core.TransactionTotals
import uniffi.lucy_core.ValidatedGoalInputs
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.pow

/**
 * Deterministic JVM test double mirroring `lucy-core` exact integer/decimal math,
 * goal ledger validation, and Stage 5 gamification rules without needing the native `.so`.
 */
open class FakeGamificationCoreClient(
    private val failCore: Boolean = false,
) : LucyCoreClient {

    override fun coreVersion(): AppResult<String> =
        if (failCore) AppResult.Failure(AppError.NativeBridge("missing")) else AppResult.Success("0.1.0")

    override fun supportedCurrencies(): AppResult<List<CurrencyInfo>> =
        if (failCore) AppResult.Failure(AppError.NativeBridge("missing")) else AppResult.Success(CURRENCIES)

    override fun currencyExponent(code: String): AppResult<Int> {
        val info = CURRENCIES.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
            ?: return AppResult.Failure(AppError.Validation("Unsupported currency: $code"))
        return AppResult.Success(info.exponent.toInt())
    }

    override fun parseMoney(input: String, currencyCode: String): AppResult<Money> {
        val normCode = currencyCode.trim().uppercase(Locale.US)
        val exp = (currencyExponent(normCode) as? AppResult.Success)?.data
            ?: return AppResult.Failure(AppError.Validation("Unsupported currency: $currencyCode"))
        val trimmed = input.trim().replace(",", "")
        if (trimmed.isEmpty()) return AppResult.Failure(AppError.Validation("Enter an amount."))
        return try {
            val bd = BigDecimal(trimmed)
            if (bd.scale() > exp) {
                return AppResult.Failure(AppError.Validation("Too many decimal places for $normCode"))
            }
            val scaled = bd.movePointRight(exp).longValueExact()
            AppResult.Success(Money(minor = scaled, currency = normCode))
        } catch (_: Throwable) {
            AppResult.Failure(AppError.Validation("Invalid amount: $input"))
        }
    }

    override fun parsePositiveMoney(input: String, currencyCode: String): AppResult<Money> {
        val parsed = parseMoney(input, currencyCode)
        if (parsed is AppResult.Failure) return parsed
        val money = (parsed as AppResult.Success).data
        if (money.minor <= 0L) {
            return AppResult.Failure(AppError.Validation("Amount must be greater than zero."))
        }
        return AppResult.Success(money)
    }

    override fun formatPlainDecimal(money: Money): AppResult<String> {
        val exp = (currencyExponent(money.currency) as? AppResult.Success)?.data ?: 2
        val bd = BigDecimal.valueOf(money.minor, exp)
        return AppResult.Success(bd.toPlainString())
    }

    override fun checkedAdd(a: Money, b: Money): AppResult<Money> {
        if (a.currency != b.currency) return AppResult.Failure(AppError.FinancialRule("Currency mismatch"))
        return AppResult.Success(a.copy(minor = a.minor + b.minor))
    }

    override fun checkedSub(a: Money, b: Money): AppResult<Money> {
        if (a.currency != b.currency) return AppResult.Failure(AppError.FinancialRule("Currency mismatch"))
        return AppResult.Success(a.copy(minor = a.minor - b.minor))
    }

    override fun convertMoney(
        amountInput: String,
        fromCurrency: String,
        toCurrency: String,
        rateDecimal: String,
    ): AppResult<CurrencyConversionResult> {
        val fromCode = fromCurrency.trim().uppercase(Locale.US)
        val toCode = toCurrency.trim().uppercase(Locale.US)
        val toExp = (currencyExponent(toCode) as? AppResult.Success)?.data
            ?: return AppResult.Failure(AppError.Validation("Unsupported currency: $toCurrency"))
        val parsedAmount = parseMoney(amountInput, fromCode)
        if (parsedAmount is AppResult.Failure) return parsedAmount
        val sourceMoney = (parsedAmount as AppResult.Success).data
        if (sourceMoney.minor < 0L) {
            return AppResult.Failure(AppError.Validation("Negative amounts are not allowed."))
        }
        val parsedRate = parsePositiveDecimalRate(rateDecimal)
            ?: return AppResult.Failure(AppError.Validation("Exchange rate '$rateDecimal' is not valid."))
        val effectiveRate = if (fromCode == toCode && parsedRate.compareTo(BigDecimal.ONE) == 0) {
            BigDecimal.ONE
        } else {
            parsedRate
        }

        val sourcePlain = (formatPlainDecimal(sourceMoney) as AppResult.Success).data
        val sourceMajor = BigDecimal(sourcePlain)
        val convertedMajor = sourceMajor.multiply(effectiveRate)
            .setScale(toExp, RoundingMode.HALF_UP)
        val targetMinor = try {
            convertedMajor.movePointRight(toExp).longValueExact()
        } catch (_: Throwable) {
            return AppResult.Failure(AppError.Validation("Amount exceeds the maximum supported value."))
        }
        val targetMoney = Money(minor = targetMinor, currency = toCode)
        val targetPlain = (formatPlainDecimal(targetMoney) as AppResult.Success).data
        val inverseRate = BigDecimal.ONE
            .divide(effectiveRate, 8, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
            .let { if (it == "-0") "0" else it }

        return AppResult.Success(
            CurrencyConversionResult(
                sourceAmount = sourceMoney,
                targetAmount = targetMoney,
                sourcePlainDecimal = sourcePlain,
                targetPlainDecimal = targetPlain,
                rateDecimal = effectiveRate.stripTrailingZeros().toPlainString(),
                inverseRateDecimal = inverseRate,
            ),
        )
    }

    override fun deriveCrossRate(
        baseToSourceRate: String,
        baseToTargetRate: String,
    ): AppResult<String> {
        val src = parsePositiveDecimalRate(baseToSourceRate)
            ?: return AppResult.Failure(AppError.Validation("Exchange rate '$baseToSourceRate' is not valid."))
        val tgt = parsePositiveDecimalRate(baseToTargetRate)
            ?: return AppResult.Failure(AppError.Validation("Exchange rate '$baseToTargetRate' is not valid."))
        val cross = tgt.divide(src, 10, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        if (cross <= BigDecimal.ZERO) {
            return AppResult.Failure(AppError.Validation("Derived cross-rate is not positive."))
        }
        return AppResult.Success(cross.toPlainString())
    }

    private fun parsePositiveDecimalRate(rateInput: String): BigDecimal? {
        val trimmed = rateInput.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("-")) return null
        val normalized = trimmed.removePrefix("+")
        if (!Regex("""^\d+(?:\.\d+)?$""").matches(normalized)) return null
        val bd = runCatching { BigDecimal(normalized) }.getOrNull() ?: return null
        if (bd <= BigDecimal.ZERO) return null
        val rounded = bd.setScale(12, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (rounded <= BigDecimal.ZERO) null else rounded
    }

    override fun validateTransaction(draft: TransactionDraft): AppResult<TransactionRecord> {
        val moneyRes = parsePositiveMoney(draft.amountInput, draft.currency)
        if (moneyRes is AppResult.Failure) return moneyRes
        val money = (moneyRes as AppResult.Success).data
        return AppResult.Success(
            TransactionRecord(
                id = draft.id,
                kind = draft.kind,
                amount = money,
                categoryId = draft.categoryId,
                description = draft.description.trim(),
                notes = draft.notes?.trim()?.ifEmpty { null },
                localDate = draft.localDate,
                timezoneId = draft.timezoneId,
                createdAtMs = draft.createdAtMs,
            ),
        )
    }

    override fun calculateTransactionTotals(
        records: List<TransactionRecord>,
        currency: String,
    ): AppResult<TransactionTotals> {
        var income = 0L
        var expense = 0L
        var count = 0
        for (r in records) {
            if (!r.amount.currency.equals(currency, ignoreCase = true)) continue
            count++
            if (r.kind == TransactionKind.INCOME) income += r.amount.minor else expense += r.amount.minor
        }
        return AppResult.Success(TransactionTotals(currency, income, expense, income - expense, count.toUInt()))
    }

    override fun aggregateByCategory(
        records: List<TransactionRecord>,
        kind: TransactionKind,
        currency: String,
    ): AppResult<List<CategoryTotal>> {
        val map = linkedMapOf<String?, Pair<Long, Int>>()
        for (r in records) {
            if (r.kind != kind || !r.amount.currency.equals(currency, ignoreCase = true)) continue
            val prev = map[r.categoryId] ?: (0L to 0)
            map[r.categoryId] = (prev.first + r.amount.minor) to (prev.second + 1)
        }
        return AppResult.Success(
            map.entries.map { (id, p) -> CategoryTotal(id, p.first, p.second.toUInt()) },
        )
    }

    override fun aggregateByDay(
        records: List<TransactionRecord>,
        currency: String,
    ): AppResult<List<DailySummary>> {
        val map = linkedMapOf<String, Pair<Long, Long>>()
        for (r in records) {
            if (!r.amount.currency.equals(currency, ignoreCase = true)) continue
            val prev = map[r.localDate] ?: (0L to 0L)
            map[r.localDate] = if (r.kind == TransactionKind.INCOME) {
                (prev.first + r.amount.minor) to prev.second
            } else {
                prev.first to (prev.second + r.amount.minor)
            }
        }
        return AppResult.Success(
            map.entries.map { (d, p) -> DailySummary(d, p.first, p.second, p.first - p.second) },
        )
    }

    override fun validateGoalInputs(
        id: String,
        name: String,
        targetInput: String,
        currency: String,
    ): AppResult<ValidatedGoalInputs> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return AppResult.Failure(AppError.Validation("Goal name is required"))
        val moneyRes = parsePositiveMoney(targetInput, currency)
        if (moneyRes is AppResult.Failure) return moneyRes
        val money = (moneyRes as AppResult.Success).data
        return AppResult.Success(ValidatedGoalInputs(id.trim(), cleanName, money))
    }

    override fun summarizeGoal(goal: GoalState, entries: List<GoalEntry>): AppResult<GoalSummary> {
        var balance = 0L
        val sorted = entries.filterNot { it.deleted }.sortedBy { it.occurredAtMs }
        for (e in sorted) {
            balance += if (e.kind == GoalEntryKind.CONTRIBUTION) e.amountMinor else -e.amountMinor
            if (balance < 0L) {
                return AppResult.Failure(AppError.FinancialRule("Goal running balance cannot become negative"))
            }
        }
        val remaining = (goal.targetMinor - balance).coerceAtLeast(0L)
        val rawPct = if (goal.targetMinor > 0L) ((balance * 100L) / goal.targetMinor).coerceIn(0L, 100L) else 100L
        val rawBps = if (goal.targetMinor > 0L) ((balance * 10_000L) / goal.targetMinor).coerceIn(0L, 10_000L) else 10_000L
        val status = when {
            goal.archivedAtMs != null -> GoalStatus.ARCHIVED
            balance >= goal.targetMinor -> GoalStatus.COMPLETED
            else -> GoalStatus.ACTIVE
        }
        return AppResult.Success(
            GoalSummary(
                balanceMinor = balance,
                targetMinor = goal.targetMinor,
                remainingMinor = remaining,
                progressPercent = rawPct.toUByte(),
                progressBps = rawBps.toUInt(),
                status = status,
                isOverfunded = balance > goal.targetMinor,
                overfundedMinor = (balance - goal.targetMinor).coerceAtLeast(0L),
            ),
        )
    }

    override fun planContribution(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
        amountInput: String,
        note: String?,
        occurredAtMs: Long,
    ): AppResult<GoalMutationPlan> {
        if (goal.archivedAtMs != null) return AppResult.Failure(AppError.FinancialRule("Goal is archived"))
        val prevSummary = (summarizeGoal(goal, entries) as? AppResult.Success)?.data
            ?: return AppResult.Failure(AppError.FinancialRule("Invalid ledger"))
        val money = (parsePositiveMoney(amountInput, goal.currency) as? AppResult.Success)?.data
            ?: return parsePositiveMoney(amountInput, goal.currency) as AppResult.Failure
        val updated = entries + GoalEntry(
            id = entryId,
            goalId = goal.id,
            kind = GoalEntryKind.CONTRIBUTION,
            amountMinor = money.minor,
            note = note,
            occurredAtMs = occurredAtMs,
            deleted = false,
        )
        val nextSummary = (summarizeGoal(goal, updated) as AppResult.Success).data
        return AppResult.Success(
            GoalMutationPlan(
                updatedEntries = updated,
                summary = nextSummary,
                completedNow = prevSummary.status != GoalStatus.COMPLETED && nextSummary.status == GoalStatus.COMPLETED,
            ),
        )
    }

    override fun planWithdrawal(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
        amountInput: String,
        note: String?,
        occurredAtMs: Long,
    ): AppResult<GoalMutationPlan> {
        if (goal.archivedAtMs != null) return AppResult.Failure(AppError.FinancialRule("Goal is archived"))
        val prevSummary = (summarizeGoal(goal, entries) as? AppResult.Success)?.data
            ?: return AppResult.Failure(AppError.FinancialRule("Invalid ledger"))
        val money = (parsePositiveMoney(amountInput, goal.currency) as? AppResult.Success)?.data
            ?: return parsePositiveMoney(amountInput, goal.currency) as AppResult.Failure
        if (money.minor > prevSummary.balanceMinor) {
            return AppResult.Failure(AppError.FinancialRule("Insufficient goal balance"))
        }
        val updated = entries + GoalEntry(
            id = entryId,
            goalId = goal.id,
            kind = GoalEntryKind.WITHDRAWAL,
            amountMinor = money.minor,
            note = note,
            occurredAtMs = occurredAtMs,
            deleted = false,
        )
        val nextSummary = (summarizeGoal(goal, updated) as AppResult.Success).data
        return AppResult.Success(
            GoalMutationPlan(
                updatedEntries = updated,
                summary = nextSummary,
                completedNow = false,
            ),
        )
    }

    override fun planEditEntry(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
        newAmountInput: String,
        newNote: String?,
    ): AppResult<GoalMutationPlan> {
        val money = (parsePositiveMoney(newAmountInput, goal.currency) as? AppResult.Success)?.data
            ?: return parsePositiveMoney(newAmountInput, goal.currency) as AppResult.Failure
        val updated = entries.map { if (it.id == entryId) it.copy(amountMinor = money.minor, note = newNote) else it }
        val nextSummary = summarizeGoal(goal, updated)
        if (nextSummary is AppResult.Failure) return nextSummary
        val prevSummary = (summarizeGoal(goal, entries) as AppResult.Success).data
        val sumData = (nextSummary as AppResult.Success).data
        return AppResult.Success(
            GoalMutationPlan(
                updatedEntries = updated,
                summary = sumData,
                completedNow = prevSummary.status != GoalStatus.COMPLETED && sumData.status == GoalStatus.COMPLETED,
            ),
        )
    }

    override fun planDeleteEntry(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
    ): AppResult<GoalMutationPlan> {
        val updated = entries.filterNot { it.id == entryId }
        val nextSummary = summarizeGoal(goal, updated)
        if (nextSummary is AppResult.Failure) return nextSummary
        val prevSummary = (summarizeGoal(goal, entries) as AppResult.Success).data
        val sumData = (nextSummary as AppResult.Success).data
        return AppResult.Success(
            GoalMutationPlan(
                updatedEntries = updated,
                summary = sumData,
                completedNow = prevSummary.status != GoalStatus.COMPLETED && sumData.status == GoalStatus.COMPLETED,
            ),
        )
    }

    override fun summarizeOverallSavings(
        goals: List<GoalWithEntries>,
        currency: String,
    ): AppResult<OverallSavingsSummary> {
        var activeSaved = 0L
        var archivedSaved = 0L
        var activeTarget = 0L
        var activeCount = 0u
        var completedCount = 0u
        var archivedCount = 0u
        for (item in goals) {
            if (!item.goal.currency.equals(currency, ignoreCase = true)) continue
            val sum = (summarizeGoal(item.goal, item.entries) as? AppResult.Success)?.data ?: continue
            when (sum.status) {
                GoalStatus.ARCHIVED -> {
                    archivedSaved += sum.balanceMinor
                    archivedCount++
                }
                GoalStatus.COMPLETED -> {
                    activeSaved += sum.balanceMinor
                    activeTarget += sum.targetMinor
                    completedCount++
                }
                GoalStatus.ACTIVE -> {
                    activeSaved += sum.balanceMinor
                    activeTarget += sum.targetMinor
                    activeCount++
                }
            }
        }
        val bps = if (activeTarget > 0L) ((activeSaved * 10_000L) / activeTarget).coerceIn(0L, 10_000L) else 0L
        return AppResult.Success(
            OverallSavingsSummary(
                currency = currency,
                totalSavedActiveMinor = activeSaved,
                totalSavedArchivedMinor = archivedSaved,
                totalTargetActiveMinor = activeTarget,
                activeGoalsCount = activeCount,
                completedGoalsCount = completedCount,
                archivedGoalsCount = archivedCount,
                overallProgressBps = bps.toUInt(),
            ),
        )
    }

    override fun calculateFinancialOverview(
        txnTotals: TransactionTotals,
        savings: OverallSavingsSummary,
        model: SavingsModel,
    ): AppResult<FinancialOverview> {
        val totalSaved = savings.totalSavedActiveMinor + savings.totalSavedArchivedMinor
        val netCashflow = txnTotals.netBalanceMinor
        val spendable = if (model == SavingsModel.TRANSFER_FROM_SPENDABLE) {
            netCashflow - totalSaved
        } else {
            netCashflow
        }
        val savingsRateBps = if (txnTotals.incomeMinor > 0L) {
            val numerator = if (model == SavingsModel.VIRTUAL_ENVELOPE) {
                maxOf(totalSaved, netCashflow)
            } else {
                totalSaved
            }
            ((numerator * 10_000L) / txnTotals.incomeMinor).coerceIn(-100_000L, 100_000L).toInt()
        } else {
            0
        }
        return AppResult.Success(
            FinancialOverview(
                currency = txnTotals.currency,
                model = model,
                totalIncomeMinor = txnTotals.incomeMinor,
                totalExpenseMinor = txnTotals.expenseMinor,
                spendableBalanceMinor = spendable,
                totalSavedActiveMinor = savings.totalSavedActiveMinor,
                totalSavedArchivedMinor = savings.totalSavedArchivedMinor,
                netCashflowMinor = netCashflow,
                savingsRateBps = savingsRateBps,
            ),
        )
    }

    // --- Stage 5 exact Rust parity ---

    override fun levelInfo(totalXp: Long): AppResult<LevelInfo> =
        AppResult.Success(computeLevelInfo(totalXp))

    override fun allAchievements(): AppResult<List<AchievementDefinition>> =
        AppResult.Success(CATALOG)

    override fun planOnboardingBonus(localDate: String): AppResult<RewardEventPlan> =
        AppResult.Success(
            RewardEventPlan(
                kind = "onboarding_bonus",
                xp = 0L,
                coins = 100L,
                sourceType = "onboarding",
                sourceId = "profile_1",
                localDate = LocalDate.parse(localDate).toString(),
                idempotencyKey = "onboarding:starting_bonus",
            ),
        )

    override fun planTransactionReward(
        txnId: String,
        localDate: String,
        xpEarnedTodayFromTxns: Long,
    ): AppResult<RewardEventPlan?> {
        val cleanId = txnId.trim()
        if (cleanId.isEmpty()) return AppResult.Failure(AppError.Validation("txn_id empty"))
        if (xpEarnedTodayFromTxns < 0L) return AppResult.Failure(AppError.Validation("negative xp"))
        val cleanDate = LocalDate.parse(localDate).toString()
        val remaining = (50L - xpEarnedTodayFromTxns).coerceAtLeast(0L)
        val granted = minOf(10L, remaining)
        if (granted <= 0L) return AppResult.Success(null)
        return AppResult.Success(
            RewardEventPlan(
                kind = "transaction_logged",
                xp = granted,
                coins = 0L,
                sourceType = "txn",
                sourceId = cleanId,
                localDate = cleanDate,
                idempotencyKey = "txn_xp:$cleanId",
            ),
        )
    }

    override fun planGoalContributionReward(
        goalId: String,
        entryId: String,
        amountMinor: Long,
        goalTargetMinor: Long,
        currency: String,
        completedNow: Boolean,
        rewardAlreadyGranted: Boolean,
        localDate: String,
        xpEarnedTodayFromGoalContribs: Long,
        completionRewardsToday: UInt,
    ): AppResult<List<RewardEventPlan>> {
        val cleanGoalId = goalId.trim()
        if (cleanGoalId.isEmpty()) return AppResult.Failure(AppError.Validation("goal_id empty"))
        val cleanEntryId = entryId.trim()
        if (cleanEntryId.isEmpty()) return AppResult.Failure(AppError.Validation("entry_id empty"))
        if (amountMinor <= 0L) return AppResult.Failure(AppError.Validation("Amount must be positive"))
        if (xpEarnedTodayFromGoalContribs < 0L) return AppResult.Failure(AppError.Validation("negative xp"))

        val completionRes = planGoalCompletionReward(
            goalId = cleanGoalId,
            targetMinor = goalTargetMinor,
            currency = currency,
            completedNow = completedNow,
            rewardAlreadyGranted = rewardAlreadyGranted,
            localDate = localDate,
            completionRewardsToday = completionRewardsToday,
        )
        if (completionRes is AppResult.Failure) return completionRes
        val completionPlan = (completionRes as AppResult.Success).data
        if (completionPlan != null) {
            return AppResult.Success(listOf(completionPlan))
        }

        val exp = (currencyExponent(currency) as? AppResult.Success)?.data
            ?: return AppResult.Failure(AppError.Validation("Unsupported currency"))
        val minMeaningful = 10.0.pow(exp.toDouble()).toLong()
        val cleanDate = LocalDate.parse(localDate).toString()

        if (amountMinor < minMeaningful) return AppResult.Success(emptyList())
        val remaining = (45L - xpEarnedTodayFromGoalContribs).coerceAtLeast(0L)
        val granted = minOf(15L, remaining)
        if (granted <= 0L) return AppResult.Success(emptyList())
        return AppResult.Success(
            listOf(
                RewardEventPlan(
                    kind = "goal_contribution",
                    xp = granted,
                    coins = 0L,
                    sourceType = "goal_contribution",
                    sourceId = cleanEntryId,
                    localDate = cleanDate,
                    idempotencyKey = "goal_contrib_xp:$cleanEntryId",
                ),
            ),
        )
    }

    override fun planGoalMilestoneReward(
        goalId: String,
        percent: UByte,
        targetMinor: Long,
        currency: String,
        localDate: String,
        milestoneRewardsToday: UInt,
    ): AppResult<RewardEventPlan> {
        val cleanGoalId = goalId.trim()
        if (cleanGoalId.isEmpty()) return AppResult.Failure(AppError.Validation("goal_id empty"))
        val exp = (currencyExponent(currency) as? AppResult.Success)?.data
            ?: return AppResult.Failure(AppError.Validation("Unsupported currency"))
        val minTarget = 10L * 10.0.pow(exp.toDouble()).toLong()
        val cleanDate = LocalDate.parse(localDate).toString()
        val (xp, coins) = if (targetMinor >= minTarget && milestoneRewardsToday < 12u) {
            when (percent.toInt()) {
                25 -> 35L to 15L
                50 -> 60L to 30L
                75 -> 90L to 45L
                100 -> 50L to 25L
                else -> 0L to 0L
            }
        } else {
            0L to 0L
        }
        return AppResult.Success(
            RewardEventPlan(
                kind = "goal_milestone",
                xp = xp,
                coins = coins,
                sourceType = "goal_milestone",
                sourceId = "$cleanGoalId:$percent",
                localDate = cleanDate,
                idempotencyKey = "goal_milestone:$cleanGoalId:$percent",
            ),
        )
    }

    override fun planGoalCompletionReward(
        goalId: String,
        targetMinor: Long,
        currency: String,
        completedNow: Boolean,
        rewardAlreadyGranted: Boolean,
        localDate: String,
        completionRewardsToday: UInt,
    ): AppResult<RewardEventPlan?> {
        val cleanGoalId = goalId.trim()
        if (cleanGoalId.isEmpty()) return AppResult.Failure(AppError.Validation("goal_id empty"))
        val exp = (currencyExponent(currency) as? AppResult.Success)?.data
            ?: return AppResult.Failure(AppError.Validation("Unsupported currency"))
        val minTarget = 10L * 10.0.pow(exp.toDouble()).toLong()
        val cleanDate = LocalDate.parse(localDate).toString()
        if (!completedNow || rewardAlreadyGranted || targetMinor < minTarget || completionRewardsToday >= 3u) {
            return AppResult.Success(null)
        }
        return AppResult.Success(
            RewardEventPlan(
                kind = "goal_completed",
                xp = 500L,
                coins = 100L,
                sourceType = "goal",
                sourceId = cleanGoalId,
                localDate = cleanDate,
                idempotencyKey = "goal_complete:$cleanGoalId",
            ),
        )
    }

    override fun planLevelUpRewards(
        fromLevel: UInt,
        toLevel: UInt,
        localDate: String,
    ): AppResult<List<RewardEventPlan>> {
        val cleanDate = LocalDate.parse(localDate).toString()
        val clampedFrom = maxOf(fromLevel, 1u)
        val clampedTo = minOf(toLevel, 1_000u)
        if (clampedTo <= clampedFrom) return AppResult.Success(emptyList())
        val plans = mutableListOf<RewardEventPlan>()
        for (lvl in (clampedFrom.toInt() + 1)..clampedTo.toInt()) {
            val coins = coinsForLevel(lvl.toUInt())
            if (coins > 0L) {
                plans += RewardEventPlan(
                    kind = "level_up",
                    xp = 0L,
                    coins = coins,
                    sourceType = "level_up",
                    sourceId = lvl.toString(),
                    localDate = cleanDate,
                    idempotencyKey = "level_up:$lvl",
                )
            }
        }
        return AppResult.Success(plans)
    }

    override fun evaluateStreak(state: StreakState, todayIso: String): AppResult<StreakEvaluation> =
        try {
            val cleanToday = LocalDate.parse(todayIso)
            val (freezeAvail, refillsOn) = resolveFreeze(state, cleanToday)
            val lastClaim = state.lastClaimDate?.let { LocalDate.parse(it) }

            val tuple = when (lastClaim) {
                null -> EvalTuple(0u, true, false, 1u, false)
                else -> {
                    val diff = ChronoUnit.DAYS.between(lastClaim, cleanToday)
                    when {
                        diff < 0 -> return AppResult.Failure(
                            AppError.FinancialRule("Claim date cannot precede last claim date"),
                        )
                        diff == 0L -> {
                            val cur = maxOf(state.current, 1u)
                            EvalTuple(cur, false, true, cur, false)
                        }
                        diff == 1L -> EvalTuple(state.current, true, false, state.current + 1u, false)
                        diff == 2L && freezeAvail && state.current > 0u ->
                            EvalTuple(state.current, true, false, state.current + 1u, true)
                        else -> EvalTuple(0u, true, false, 1u, false)
                    }
                }
            }

            val (baseC, baseXp) = baseDailyReward(tuple.nextDay)
            val (mC, mXp) = if (tuple.canClaim) milestoneBonus(tuple.nextDay) else (0L to 0L)

            AppResult.Success(
                StreakEvaluation(
                    effectiveCurrentStreak = tuple.effectiveCurrent,
                    longestStreak = maxOf(state.longest, tuple.effectiveCurrent),
                    effectiveFreezeAvailable = freezeAvail,
                    freezeRefillsOn = refillsOn,
                    canClaimToday = tuple.canClaim,
                    claimedToday = tuple.claimedToday,
                    previewStreakDay = tuple.nextDay,
                    previewCoins = baseC,
                    previewXp = baseXp,
                    previewMilestoneCoins = mC,
                    previewMilestoneXp = mXp,
                    willConsumeFreeze = tuple.willConsumeFreeze,
                ),
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Validation(t.message ?: "Invalid date"))
        }

    override fun planDailyClaim(state: StreakState, todayIso: String): AppResult<DailyClaimPlan> {
        val evalRes = evaluateStreak(state, todayIso)
        if (evalRes is AppResult.Failure) return evalRes
        val eval = (evalRes as AppResult.Success).data
        if (eval.claimedToday) {
            return AppResult.Failure(AppError.FinancialRule("Daily reward already claimed today"))
        }
        val cleanToday = LocalDate.parse(todayIso)
        val cleanTodayStr = cleanToday.toString()
        val newDay = eval.previewStreakDay
        val newLongest = maxOf(state.longest, newDay)
        val (nextFreezeAvail, nextRefillOn) = if (eval.willConsumeFreeze) {
            false to cleanToday.plusDays(7).toString()
        } else {
            eval.effectiveFreezeAvailable to eval.freezeRefillsOn
        }
        val (baseC, baseXp) = baseDailyReward(newDay)
        val (mC, mXp) = milestoneBonus(newDay)
        val events = mutableListOf(
            RewardEventPlan(
                kind = "daily_claim",
                xp = baseXp,
                coins = baseC,
                sourceType = "daily_claim",
                sourceId = cleanTodayStr,
                localDate = cleanTodayStr,
                idempotencyKey = "daily_claim:$cleanTodayStr",
            ),
        )
        if (mC > 0L || mXp > 0L) {
            events += RewardEventPlan(
                kind = "streak_milestone",
                xp = mXp,
                coins = mC,
                sourceType = "streak_milestone",
                sourceId = newDay.toString(),
                localDate = cleanTodayStr,
                idempotencyKey = "streak_milestone:$newDay",
            )
        }
        return AppResult.Success(
            DailyClaimPlan(
                updatedState = StreakState(
                    current = newDay,
                    longest = newLongest,
                    lastClaimDate = cleanTodayStr,
                    freezeAvailable = nextFreezeAvail,
                    freezeRefilledOn = nextRefillOn,
                ),
                newStreakDay = newDay,
                consumedFreeze = eval.willConsumeFreeze,
                baseCoins = baseC,
                baseXp = baseXp,
                milestoneCoins = mC,
                milestoneXp = mXp,
                rewardEvents = events,
            ),
        )
    }

    override fun evaluateAchievements(
        snapshot: StatsSnapshot,
        unlockedCodes: List<String>,
    ): AppResult<List<AchievementUnlockPlan>> {
        val hour = snapshot.localHour?.toInt()
        if (hour != null && hour >= 24) {
            return AppResult.Failure(AppError.Validation("Invalid hour"))
        }
        val exp = (currencyExponent(snapshot.currency) as? AppResult.Success)?.data
            ?: return AppResult.Failure(AppError.Validation("Unsupported currency"))
        val scale = 10.0.pow(exp.toDouble()).toLong()
        val unlockedSet = unlockedCodes.toMutableSet()
        val newlyUnlocked = mutableListOf<AchievementUnlockPlan>()
        var effectiveXp = snapshot.totalXp
        var effectiveCoinsEarned = snapshot.totalCoinsEarned

        while (true) {
            var unlockedPass = false
            val currentLevel = computeLevelInfo(effectiveXp).level
            for (def in CATALOG) {
                if (unlockedSet.contains(def.code)) continue
                val satisfied = when (def.conditionType) {
                    AchievementConditionType.TRANSACTIONS_COUNT ->
                        snapshot.transactionsCount >= def.conditionValue.toULong()
                    AchievementConditionType.SAVINGS_TOTAL ->
                        snapshot.totalSavedActiveMinor >= def.conditionValue * scale
                    AchievementConditionType.STREAK_DAYS ->
                        snapshot.currentStreak >= def.conditionValue.toUInt()
                    AchievementConditionType.GOALS_CREATED ->
                        snapshot.goalsCreated >= def.conditionValue.toUInt()
                    AchievementConditionType.GOALS_COMPLETED ->
                        snapshot.goalsCompleted >= def.conditionValue.toUInt()
                    AchievementConditionType.BUDGETS_CREATED ->
                        snapshot.budgetsCreated >= def.conditionValue.toUInt()
                    AchievementConditionType.BUDGET_MONTHS_UNDER ->
                        snapshot.budgetMonthsUnder >= def.conditionValue.toUInt()
                    AchievementConditionType.LEVEL_REACHED ->
                        currentLevel >= def.conditionValue.toUInt()
                    AchievementConditionType.TIME_LOGGED -> when {
                        hour == null -> false
                        def.code == "night_owl" -> hour in 0..4
                        def.code == "early_bird" -> hour in 5..8
                        def.code == "dawn_patrol" -> hour in 5..6
                        def.code == "morning_brew" -> hour in 9..11
                        def.code == "lunch_ledger" -> hour in 12..13
                        def.code == "afternoon_focus" -> hour in 14..16
                        def.code == "high_tea_entry" -> hour == 15
                        def.code == "golden_hour" -> hour in 17..18
                        def.code == "twilight_tracker" -> hour in 19..20
                        def.code == "late_evening" -> hour in 21..23
                        def.code == "midnight_auditor" -> hour == 0
                        else -> false
                    }
                    AchievementConditionType.SINGLE_TRANSACTION ->
                        snapshot.txnIsExpense && (snapshot.txnAmountMinor ?: -1L) >= def.conditionValue * scale
                    AchievementConditionType.BALANCE_RECOVERY -> {
                        val prev = snapshot.previousNetCashflowMinor
                        val next = snapshot.newNetCashflowMinor
                        prev != null && next != null && prev < 0L && next >= 0L
                    }
                    AchievementConditionType.INCOME_COUNT ->
                        snapshot.incomeCount >= def.conditionValue.toULong()
                    AchievementConditionType.EXPENSE_COUNT ->
                        if (def.code == "balanced_flow_pair") {
                            snapshot.incomeCount >= 1uL && snapshot.expenseCount >= 1uL
                        } else {
                            snapshot.expenseCount >= def.conditionValue.toULong()
                        }
                    AchievementConditionType.DISTINCT_TXN_DAYS ->
                        snapshot.distinctTxnDays >= def.conditionValue.toUInt()
                    AchievementConditionType.DISTINCT_CATEGORIES_USED ->
                        snapshot.distinctCategoriesUsed >= def.conditionValue.toUInt()
                    AchievementConditionType.CATEGORIES_TOTAL ->
                        snapshot.categoriesTotal >= def.conditionValue.toUInt()
                    AchievementConditionType.CONTRIBUTIONS_COUNT ->
                        snapshot.contributionsCount >= def.conditionValue.toULong()
                    AchievementConditionType.TOTAL_INCOME_MINOR ->
                        snapshot.totalIncomeMinor >= def.conditionValue * scale
                    AchievementConditionType.TOTAL_EXPENSE_MINOR ->
                        snapshot.totalExpenseMinor >= def.conditionValue * scale
                    AchievementConditionType.LONGEST_STREAK_DAYS ->
                        snapshot.longestStreak >= def.conditionValue.toUInt()
                    AchievementConditionType.DAILY_CLAIMS_TOTAL ->
                        snapshot.dailyClaimsTotal >= def.conditionValue.toUInt()
                    AchievementConditionType.TOTAL_COINS_EARNED ->
                        effectiveCoinsEarned >= def.conditionValue
                    AchievementConditionType.SINGLE_INCOME ->
                        !snapshot.txnIsExpense && (snapshot.txnAmountMinor ?: -1L) >= def.conditionValue * scale
                }
                if (satisfied) {
                    unlockedSet += def.code
                    effectiveXp += def.xpReward
                    effectiveCoinsEarned += def.coinReward
                    newlyUnlocked += AchievementUnlockPlan(def, "achievement:${def.code}")
                    unlockedPass = true
                }
            }
            if (!unlockedPass) break
        }
        return AppResult.Success(newlyUnlocked)
    }

    override fun goalMilestoneThresholds(): AppResult<List<UByte>> =
        AppResult.Success(listOf(25u, 50u, 75u, 100u))

    override fun evaluateGoalMilestones(
        goal: GoalState,
        entries: List<GoalEntry>,
        existingStates: List<GoalMilestoneState>,
        nowMs: Long,
    ): AppResult<GoalMilestonePlan> {
        val cleanId = goal.id.trim()
        if (cleanId.isEmpty()) return AppResult.Failure(AppError.Validation("Please fill in goal.id."))
        val sumRes = summarizeGoal(goal, entries)
        if (sumRes is AppResult.Failure) return sumRes
        val summary = (sumRes as AppResult.Success).data
        val archived = goal.archivedAtMs != null

        val deltas = mutableListOf<GoalMilestoneDelta>()
        val newly = mutableListOf<UByte>()
        val active = mutableListOf<UByte>()

        val lhs = BigInteger.valueOf(summary.balanceMinor).multiply(BigInteger.valueOf(100L))
        for (pctInt in listOf(25, 50, 75, 100)) {
            val pct = pctInt.toUByte()
            val prev = existingStates.firstOrNull { it.percent == pct }
            val prevCurr = prev?.currentlyReached ?: false
            val prevRewarded = prev?.rewardGranted ?: false
            val prevFirst = prev?.firstReachedAtMs
            val prevLast = prev?.lastReachedAtMs

            val tuple = if (archived) {
                MilestoneTuple(prevCurr, false, prevRewarded, prevFirst, prevLast)
            } else {
                val rhs = BigInteger.valueOf(goal.targetMinor).multiply(BigInteger.valueOf(pctInt.toLong()))
                val reached = lhs >= rhs
                if (reached) {
                    if (!prevRewarded) {
                        newly += pct
                        MilestoneTuple(true, true, true, prevFirst ?: nowMs, nowMs)
                    } else {
                        MilestoneTuple(true, false, true, prevFirst ?: nowMs, if (!prevCurr) nowMs else prevLast ?: nowMs)
                    }
                } else {
                    MilestoneTuple(false, false, prevRewarded, prevFirst, prevLast)
                }
            }
            if (tuple.currentlyReached) active += pct
            deltas += GoalMilestoneDelta(
                percent = pct,
                idempotencyKey = "goal_milestone:$cleanId:$pctInt",
                currentlyReached = tuple.currentlyReached,
                newlyReached = tuple.newlyReached,
                rewardGranted = tuple.rewardGranted,
                firstReachedAtMs = tuple.firstReachedAtMs,
                lastReachedAtMs = tuple.lastReachedAtMs,
            )
        }
        return AppResult.Success(
            GoalMilestonePlan(
                milestones = deltas,
                newlyReachedPercents = newly.map { it.toByte() }.toByteArray(),
                activeReachedPercents = active.map { it.toByte() }.toByteArray(),
                summary = summary,
            ),
        )
    }

    private data class MilestoneTuple(
        val currentlyReached: Boolean,
        val newlyReached: Boolean,
        val rewardGranted: Boolean,
        val firstReachedAtMs: Long?,
        val lastReachedAtMs: Long?,
    )

    override fun daysBetween(fromIso: String, toIso: String): AppResult<Long> =
        AppResult.Success(ChronoUnit.DAYS.between(LocalDate.parse(fromIso), LocalDate.parse(toIso)))

    override fun addDays(isoDate: String, deltaDays: Int): AppResult<String> =
        AppResult.Success(LocalDate.parse(isoDate).plusDays(deltaDays.toLong()).toString())

    override fun summarizeCoinLedger(coinDeltas: List<Long>): AppResult<CoinBalanceSummary> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        var earned = 0L
        var spent = 0L
        var available = 0L
        for (delta in coinDeltas) {
            available = try {
                Math.addExact(available, delta)
            } catch (_: ArithmeticException) {
                return AppResult.Failure(AppError.FinancialRule("Calculation exceeded supported numeric range."))
            }
            if (delta > 0L) {
                earned = try {
                    Math.addExact(earned, delta)
                } catch (_: ArithmeticException) {
                    return AppResult.Failure(AppError.FinancialRule("Calculation exceeded supported numeric range."))
                }
            } else if (delta < 0L) {
                val absSpend = try {
                    Math.negateExact(delta)
                } catch (_: ArithmeticException) {
                    return AppResult.Failure(AppError.FinancialRule("Calculation exceeded supported numeric range."))
                }
                spent = try {
                    Math.addExact(spent, absSpend)
                } catch (_: ArithmeticException) {
                    return AppResult.Failure(AppError.FinancialRule("Calculation exceeded supported numeric range."))
                }
            }
        }
        if (available < 0L) {
            return AppResult.Failure(AppError.FinancialRule("Reward tally cannot be negative."))
        }
        return AppResult.Success(
            CoinBalanceSummary(
                earnedCoins = earned,
                spentCoins = spent,
                availableBalance = available,
            ),
        )
    }

    override fun planCoinPurchase(
        itemId: String,
        priceCoins: Long,
        currentBalance: Long,
        alreadyOwned: Boolean,
        localDate: String,
    ): AppResult<CoinPurchasePlan> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        val cleanId = itemId.trim()
        if (cleanId.isEmpty() || cleanId.length > 64 || priceCoins <= 0L) {
            return AppResult.Failure(AppError.Validation("This shop item is no longer available."))
        }
        if (currentBalance < 0L) {
            return AppResult.Failure(AppError.FinancialRule("Reward tally cannot be negative."))
        }
        val cleanDate = runCatching { LocalDate.parse(localDate.trim()).toString() }.getOrNull()
            ?: return AppResult.Failure(AppError.Validation("Enter a valid calendar date (YYYY-MM-DD)."))
        if (alreadyOwned) {
            return AppResult.Failure(AppError.FinancialRule("You already own this item."))
        }
        val balanceAfter = try {
            Math.subtractExact(currentBalance, priceCoins)
        } catch (_: ArithmeticException) {
            return AppResult.Failure(AppError.FinancialRule("Calculation exceeded supported numeric range."))
        }
        if (balanceAfter < 0L) {
            return AppResult.Failure(
                AppError.FinancialRule("Not enough Lucy coins (need $priceCoins, have $currentBalance)."),
            )
        }
        val debit = try {
            Math.negateExact(priceCoins)
        } catch (_: ArithmeticException) {
            return AppResult.Failure(AppError.FinancialRule("Calculation exceeded supported numeric range."))
        }
        return AppResult.Success(
            CoinPurchasePlan(
                itemId = cleanId,
                priceCoins = priceCoins,
                balanceBefore = currentBalance,
                balanceAfter = balanceAfter,
                rewardEvent = RewardEventPlan(
                    kind = "shop_purchase",
                    xp = 0L,
                    coins = debit,
                    sourceType = "shop_item",
                    sourceId = cleanId,
                    localDate = cleanDate,
                    idempotencyKey = "shop_purchase:$cleanId",
                ),
            ),
        )
    }

    private fun resolveFreeze(state: StreakState, today: LocalDate): Pair<Boolean, String?> {
        if (state.freezeAvailable) return true to null
        val refillStr = state.freezeRefilledOn ?: return false to null
        val refillDate = LocalDate.parse(refillStr)
        return if (!today.isBefore(refillDate)) true to null else false to refillDate.toString()
    }

    private data class EvalTuple(
        val effectiveCurrent: UInt,
        val canClaim: Boolean,
        val claimedToday: Boolean,
        val nextDay: UInt,
        val willConsumeFreeze: Boolean,
    )

    companion object {
        val CURRENCIES = listOf(
            CurrencyInfo("USD", 2u, "US$", "US Dollar"),
            CurrencyInfo("EUR", 2u, "€", "Euro"),
            CurrencyInfo("GBP", 2u, "£", "British Pound"),
            CurrencyInfo("JPY", 0u, "JP¥", "Japanese Yen"),
            CurrencyInfo("ZAR", 2u, "R", "South African Rand"),
            CurrencyInfo("INR", 2u, "₹", "Indian Rupee"),
            CurrencyInfo("AUD", 2u, "A$", "Australian Dollar"),
            CurrencyInfo("CAD", 2u, "CA$", "Canadian Dollar"),
            CurrencyInfo("CHF", 2u, "CHF", "Swiss Franc"),
            CurrencyInfo("CNY", 2u, "CN¥", "Chinese Yuan"),
            CurrencyInfo("BRL", 2u, "R$", "Brazilian Real"),
            CurrencyInfo("MXN", 2u, "MX$", "Mexican Peso"),
            CurrencyInfo("KRW", 0u, "₩", "South Korean Won"),
            CurrencyInfo("SGD", 2u, "S$", "Singapore Dollar"),
            CurrencyInfo("NZD", 2u, "NZ$", "New Zealand Dollar"),
            CurrencyInfo("AED", 2u, "AED", "UAE Dirham"),
            CurrencyInfo("ARS", 2u, "ARS$", "Argentine Peso"),
            CurrencyInfo("BHD", 3u, "BD", "Bahraini Dinar"),
            CurrencyInfo("CLP", 0u, "CLP$", "Chilean Peso"),
            CurrencyInfo("COP", 2u, "COL$", "Colombian Peso"),
            CurrencyInfo("CZK", 2u, "Kč", "Czech Koruna"),
            CurrencyInfo("DKK", 2u, "kr", "Danish Krone"),
            CurrencyInfo("EGP", 2u, "E£", "Egyptian Pound"),
            CurrencyInfo("GHS", 2u, "GH₵", "Ghanaian Cedi"),
            CurrencyInfo("HKD", 2u, "HK$", "Hong Kong Dollar"),
            CurrencyInfo("HUF", 2u, "Ft", "Hungarian Forint"),
            CurrencyInfo("IDR", 2u, "Rp", "Indonesian Rupiah"),
            CurrencyInfo("ILS", 2u, "₪", "Israeli New Shekel"),
            CurrencyInfo("ISK", 0u, "ISK", "Icelandic Króna"),
            CurrencyInfo("JOD", 3u, "JD", "Jordanian Dinar"),
            CurrencyInfo("KES", 2u, "KSh", "Kenyan Shilling"),
            CurrencyInfo("KWD", 3u, "KD", "Kuwaiti Dinar"),
            CurrencyInfo("MAD", 2u, "MAD", "Moroccan Dirham"),
            CurrencyInfo("MYR", 2u, "RM", "Malaysian Ringgit"),
            CurrencyInfo("NGN", 2u, "₦", "Nigerian Naira"),
            CurrencyInfo("NOK", 2u, "kr", "Norwegian Krone"),
            CurrencyInfo("OMR", 3u, "OMR", "Omani Rial"),
            CurrencyInfo("PEN", 2u, "S/", "Peruvian Sol"),
            CurrencyInfo("PHP", 2u, "₱", "Philippine Peso"),
            CurrencyInfo("PLN", 2u, "zł", "Polish Złoty"),
            CurrencyInfo("PYG", 0u, "₲", "Paraguayan Guaraní"),
            CurrencyInfo("RON", 2u, "lei", "Romanian Leu"),
            CurrencyInfo("SAR", 2u, "SAR", "Saudi Riyal"),
            CurrencyInfo("SEK", 2u, "kr", "Swedish Krona"),
            CurrencyInfo("THB", 2u, "฿", "Thai Baht"),
            CurrencyInfo("TND", 3u, "DT", "Tunisian Dinar"),
            CurrencyInfo("TRY", 2u, "₺", "Turkish Lira"),
            CurrencyInfo("TWD", 2u, "NT$", "New Taiwan Dollar"),
            CurrencyInfo("UGX", 0u, "USh", "Ugandan Shilling"),
            CurrencyInfo("VND", 0u, "₫", "Vietnamese Đồng"),
        )

        fun computeLevelInfo(totalXp: Long): LevelInfo {
            val xp = totalXp.coerceAtLeast(0L)
            if (xp >= 21_350_000L) {
                return LevelInfo(
                    level = 1_000u,
                    title = "Financial Legend",
                    totalXp = xp,
                    currentLevelFloorXp = 21_350_000L,
                    nextLevelXp = 21_350_000L,
                    xpInLevel = 0L,
                    xpForNextLevel = 0L,
                    progressBps = 10_000u,
                    isMaxLevel = true,
                )
            }
            val (baseLevel, bandStart, step, title) = when {
                xp < 5_000L -> Quad(1u, 0L, 500L, "Coin Collector")
                xp < 20_000L -> Quad(11u, 5_000L, 1_000L, "Gem Hoarder")
                xp < 75_000L -> Quad(26u, 20_000L, 2_200L, "Savings Champion")
                xp < 250_000L -> Quad(51u, 75_000L, 3_500L, "Wealth Wizard")
                xp < 800_000L -> Quad(101u, 250_000L, 5_500L, "Treasury Warden")
                xp < 2_150_000L -> Quad(201u, 800_000L, 9_000L, "Prosperity Tactician")
                xp < 4_250_000L -> Quad(351u, 2_150_000L, 14_000L, "Fortune Architect")
                xp < 8_650_000L -> Quad(501u, 4_250_000L, 22_000L, "Ledger Sovereign")
                xp < 13_900_000L -> Quad(701u, 8_650_000L, 35_000L, "Grand Steward")
                else -> Quad(851u, 13_900_000L, 50_000L, "Apex Paragon")
            }
            val offset = (xp - bandStart) / step
            val level = baseLevel + offset.toUInt()
            val floorXp = bandStart + offset * step
            val nextXp = floorXp + step
            val xpInLevel = xp - floorXp
            val progressBps = ((xpInLevel * 10_000L) / step).toUInt()
            return LevelInfo(
                level = level,
                title = title,
                totalXp = xp,
                currentLevelFloorXp = floorXp,
                nextLevelXp = nextXp,
                xpInLevel = xpInLevel,
                xpForNextLevel = step,
                progressBps = progressBps,
                isMaxLevel = false,
            )
        }

        fun coinsForLevel(level: UInt): Long {
            val lvl = level.toInt()
            if (lvl <= 1 || lvl > 1_000) return 0L
            return when {
                lvl == 1_000 -> 2_500L
                lvl % 500 == 0 -> 1_000L
                lvl % 100 == 0 -> 400L
                lvl % 50 == 0 -> 200L
                lvl % 25 == 0 -> 100L
                lvl % 10 == 0 -> 50L
                lvl % 5 == 0 -> 25L
                else -> 10L + ((lvl.toLong() - 1L) / 50L) * 5L
            }
        }

        fun baseDailyReward(streakDay: UInt): Pair<Long, Long> = when (streakDay.toInt()) {
            0, 1 -> 10L to 25L
            2 -> 15L to 30L
            3 -> 20L to 35L
            4 -> 25L to 40L
            5 -> 30L to 45L
            else -> 50L to 50L
        }

        fun milestoneBonus(streakDay: UInt): Pair<Long, Long> = when (streakDay.toInt()) {
            7 -> 100L to 100L
            14 -> 250L to 200L
            30 -> 1_000L to 500L
            100 -> 5_000L to 2_000L
            else -> 0L to 0L
        }

        private data class Quad(val a: UInt, val b: Long, val c: Long, val d: String)

        val CATALOG: List<AchievementDefinition> = listOf(
            AchievementDefinition("first_step", "First Step", "Log your first transaction", "👣", AchievementRarity.COMMON, 25, 10, AchievementConditionType.TRANSACTIONS_COUNT, 1, false, false),
            AchievementDefinition("getting_started", "Getting Started", "Log 10 transactions", "📝", AchievementRarity.COMMON, 50, 25, AchievementConditionType.TRANSACTIONS_COUNT, 10, false, false),
            AchievementDefinition("budget_tracker", "Budget Tracker", "Log 50 transactions", "📊", AchievementRarity.UNCOMMON, 150, 75, AchievementConditionType.TRANSACTIONS_COUNT, 50, false, false),
            AchievementDefinition("money_mindful", "Money Mindful", "Log 100 transactions", "🧠", AchievementRarity.RARE, 300, 150, AchievementConditionType.TRANSACTIONS_COUNT, 100, false, false),
            AchievementDefinition("accountant_mode", "Accountant Mode", "Log 500 transactions", "🧮", AchievementRarity.EPIC, 600, 300, AchievementConditionType.TRANSACTIONS_COUNT, 500, false, false),
            AchievementDefinition("finance_master", "Finance Master", "Log 1,000 transactions", "👑", AchievementRarity.LEGENDARY, 1250, 625, AchievementConditionType.TRANSACTIONS_COUNT, 1000, false, false),
            AchievementDefinition("penny_pincher", "Penny Pincher", "Save 100 across your active goals", "🪙", AchievementRarity.COMMON, 50, 25, AchievementConditionType.SAVINGS_TOTAL, 100, false, false),
            AchievementDefinition("piggy_bank", "Piggy Bank Pro", "Save 1,000 across your active goals", "🐷", AchievementRarity.UNCOMMON, 150, 75, AchievementConditionType.SAVINGS_TOTAL, 1000, false, false),
            AchievementDefinition("nest_egg", "Nest Egg", "Save 5,000 across your active goals", "🥚", AchievementRarity.RARE, 300, 150, AchievementConditionType.SAVINGS_TOTAL, 5000, false, false),
            AchievementDefinition("vault_keeper", "Vault Keeper", "Save 10,000 across your active goals", "🏦", AchievementRarity.EPIC, 600, 300, AchievementConditionType.SAVINGS_TOTAL, 10000, false, false),
            AchievementDefinition("wealth_builder", "Wealth Builder", "Save 50,000 across your active goals", "💎", AchievementRarity.LEGENDARY, 1250, 625, AchievementConditionType.SAVINGS_TOTAL, 50000, false, false),
            AchievementDefinition("week_warrior", "Week Warrior", "Maintain a 7-day daily claim streak", "🔥", AchievementRarity.COMMON, 100, 50, AchievementConditionType.STREAK_DAYS, 7, false, false),
            AchievementDefinition("fortnight_focus", "Fortnight Focus", "Maintain a 14-day daily claim streak", "⚡", AchievementRarity.UNCOMMON, 200, 100, AchievementConditionType.STREAK_DAYS, 14, false, false),
            AchievementDefinition("monthly_master", "Monthly Master", "Maintain a 30-day daily claim streak", "🌟", AchievementRarity.RARE, 400, 200, AchievementConditionType.STREAK_DAYS, 30, false, false),
            AchievementDefinition("quarterly_champ", "Quarterly Champion", "Maintain a 90-day daily claim streak", "🏅", AchievementRarity.EPIC, 750, 375, AchievementConditionType.STREAK_DAYS, 90, false, false),
            AchievementDefinition("year_legend", "Year-Round Legend", "Maintain a 365-day daily claim streak", "🏆", AchievementRarity.EPIC, 1200, 600, AchievementConditionType.STREAK_DAYS, 365, false, false),
            AchievementDefinition("goal_getter", "Goal Getter", "Create your first savings goal", "🎯", AchievementRarity.COMMON, 50, 25, AchievementConditionType.GOALS_CREATED, 1, false, false),
            AchievementDefinition("goal_crusher", "Goal Crusher", "Complete your first savings goal", "💪", AchievementRarity.UNCOMMON, 150, 75, AchievementConditionType.GOALS_COMPLETED, 1, false, false),
            AchievementDefinition("ambitious", "Ambitious Saver", "Complete 5 savings goals", "🚀", AchievementRarity.RARE, 400, 200, AchievementConditionType.GOALS_COMPLETED, 5, false, false),
            AchievementDefinition("dream_achiever", "Dream Achiever", "Complete 10 savings goals", "✨", AchievementRarity.EPIC, 750, 375, AchievementConditionType.GOALS_COMPLETED, 10, false, false),
            AchievementDefinition("first_budget", "Budget Beginner", "Create your first monthly budget", "📋", AchievementRarity.COMMON, 50, 25, AchievementConditionType.BUDGETS_CREATED, 1, false, true),
            AchievementDefinition("under_budget", "Under Budget", "Stay under budget for 1 month", "🛡️", AchievementRarity.UNCOMMON, 150, 75, AchievementConditionType.BUDGET_MONTHS_UNDER, 1, false, true),
            AchievementDefinition("frugal_master", "Frugal Master", "Stay under budget for 6 months", "🎖️", AchievementRarity.RARE, 500, 250, AchievementConditionType.BUDGET_MONTHS_UNDER, 6, false, true),
            AchievementDefinition("rising_star", "Rising Star", "Reach Level 10", "⭐", AchievementRarity.COMMON, 100, 50, AchievementConditionType.LEVEL_REACHED, 10, false, false),
            AchievementDefinition("skilled_saver", "Skilled Saver", "Reach Level 25", "💫", AchievementRarity.UNCOMMON, 250, 125, AchievementConditionType.LEVEL_REACHED, 25, false, false),
            AchievementDefinition("veteran", "Veteran", "Reach Level 50", "🎗️", AchievementRarity.RARE, 500, 250, AchievementConditionType.LEVEL_REACHED, 50, false, false),
            AchievementDefinition("century_club", "Century Club", "Reach Level 100", "💯", AchievementRarity.EPIC, 1000, 500, AchievementConditionType.LEVEL_REACHED, 100, false, false),
            AchievementDefinition("early_bird", "Early Bird", "Log a transaction between 5am and 9am", "🐦", AchievementRarity.COMMON, 100, 50, AchievementConditionType.TIME_LOGGED, 6, true, false),
            AchievementDefinition("night_owl", "Night Owl", "Log a transaction between midnight and 5am", "🦉", AchievementRarity.UNCOMMON, 150, 70, AchievementConditionType.TIME_LOGGED, 2, true, false),
            AchievementDefinition("big_spender", "Big Spender", "Log a single expense of 10,000 or more", "💸", AchievementRarity.RARE, 250, 125, AchievementConditionType.SINGLE_TRANSACTION, 10000, true, false),
            AchievementDefinition("comeback_kid", "Comeback Kid", "Recover from a negative net cashflow back to zero or positive", "🔄", AchievementRarity.RARE, 250, 125, AchievementConditionType.BALANCE_RECOVERY, 1, true, false),
            AchievementDefinition("coin_jar_start", "Coin Jar Starter", "Save 25 across your active goals", "🫙", AchievementRarity.COMMON, 25, 15, AchievementConditionType.SAVINGS_TOTAL, 25, false, false),
            AchievementDefinition("copper_stash", "Copper Stash", "Save 50 across your active goals", "🥉", AchievementRarity.COMMON, 40, 20, AchievementConditionType.SAVINGS_TOTAL, 50, false, false),
            AchievementDefinition("silver_cushion", "Silver Cushion", "Save 250 across your active goals", "🥈", AchievementRarity.COMMON, 75, 35, AchievementConditionType.SAVINGS_TOTAL, 250, false, false),
            AchievementDefinition("half_k_haven", "Half-K Haven", "Save 500 across your active goals", "🛟", AchievementRarity.UNCOMMON, 100, 50, AchievementConditionType.SAVINGS_TOTAL, 500, false, false),
            AchievementDefinition("rainy_day_ready", "Rainy Day Ready", "Save 750 across your active goals", "☂️", AchievementRarity.UNCOMMON, 125, 65, AchievementConditionType.SAVINGS_TOTAL, 750, false, false),
            AchievementDefinition("emerald_reserve", "Emerald Reserve", "Save 2,000 across your active goals", "💚", AchievementRarity.UNCOMMON, 180, 90, AchievementConditionType.SAVINGS_TOTAL, 2000, false, false),
            AchievementDefinition("golden_harbor", "Golden Harbor", "Save 3,000 across your active goals", "⚓", AchievementRarity.RARE, 240, 120, AchievementConditionType.SAVINGS_TOTAL, 3000, false, false),
            AchievementDefinition("safety_net_pro", "Safety Net Pro", "Save 7,500 across your active goals", "🕸️", AchievementRarity.RARE, 360, 180, AchievementConditionType.SAVINGS_TOTAL, 7500, false, false),
            AchievementDefinition("fortress_fund", "Fortress Fund", "Save 15,000 across your active goals", "🏰", AchievementRarity.EPIC, 650, 325, AchievementConditionType.SAVINGS_TOTAL, 15000, false, false),
            AchievementDefinition("quarter_lac_vault", "Quarter-Century Vault", "Save 25,000 across your active goals", "🔐", AchievementRarity.EPIC, 800, 400, AchievementConditionType.SAVINGS_TOTAL, 25000, false, false),
            AchievementDefinition("horizon_fund", "Horizon Fund", "Save 35,000 across your active goals", "🌅", AchievementRarity.EPIC, 950, 475, AchievementConditionType.SAVINGS_TOTAL, 35000, false, false),
            AchievementDefinition("beacon_reserve", "Beacon Reserve", "Save 75,000 across your active goals", "🗼", AchievementRarity.LEGENDARY, 1400, 700, AchievementConditionType.SAVINGS_TOTAL, 75000, false, false),
            AchievementDefinition("centurion_stash", "Centurion Stash", "Save 100,000 across your active goals", "🏛️", AchievementRarity.LEGENDARY, 1600, 800, AchievementConditionType.SAVINGS_TOTAL, 100000, false, false),
            AchievementDefinition("emerald_crown_vault", "Emerald Crown Vault", "Save 250,000 across your active goals", "👑", AchievementRarity.LEGENDARY, 2000, 1000, AchievementConditionType.SAVINGS_TOTAL, 250000, false, false),
            AchievementDefinition("sovereign_reserve", "Sovereign Reserve", "Save 500,000 across your active goals", "🦅", AchievementRarity.LEGENDARY, 2500, 1250, AchievementConditionType.SAVINGS_TOTAL, 500000, false, false),
            AchievementDefinition("treasury_apex", "Treasury Apex", "Save 1,000,000 across your active goals", "🌌", AchievementRarity.LEGENDARY, 3500, 1750, AchievementConditionType.SAVINGS_TOTAL, 1000000, false, false),
            AchievementDefinition("deposit_spark", "Deposit Spark", "Make your first goal contribution", "➕", AchievementRarity.COMMON, 30, 15, AchievementConditionType.CONTRIBUTIONS_COUNT, 1, false, false),
            AchievementDefinition("steady_feeder", "Steady Feeder", "Make 5 goal contributions", "🌱", AchievementRarity.COMMON, 60, 30, AchievementConditionType.CONTRIBUTIONS_COUNT, 5, false, false),
            AchievementDefinition("compound_habit", "Compound Habit", "Make 25 goal contributions", "🌿", AchievementRarity.UNCOMMON, 160, 80, AchievementConditionType.CONTRIBUTIONS_COUNT, 25, false, false),
            AchievementDefinition("vault_regular", "Vault Regular", "Make 50 goal contributions", "🌳", AchievementRarity.RARE, 280, 140, AchievementConditionType.CONTRIBUTIONS_COUNT, 50, false, false),
            AchievementDefinition("two_day_rhythm", "Two-Day Rhythm", "Log transactions on 2 distinct days", "📆", AchievementRarity.COMMON, 30, 15, AchievementConditionType.DISTINCT_TXN_DAYS, 2, false, false),
            AchievementDefinition("three_day_cadence", "Three-Day Cadence", "Log transactions on 3 distinct days", "🗓️", AchievementRarity.COMMON, 45, 25, AchievementConditionType.DISTINCT_TXN_DAYS, 3, false, false),
            AchievementDefinition("five_day_focus", "Five-Day Focus", "Log transactions on 5 distinct days", "⏱️", AchievementRarity.COMMON, 65, 35, AchievementConditionType.DISTINCT_TXN_DAYS, 5, false, false),
            AchievementDefinition("full_week_ledger", "Full Week Ledger", "Log transactions on 7 distinct days", "📅", AchievementRarity.COMMON, 90, 45, AchievementConditionType.DISTINCT_TXN_DAYS, 7, false, false),
            AchievementDefinition("ten_day_habit", "Ten-Day Habit", "Log transactions on 10 distinct days", "🧭", AchievementRarity.UNCOMMON, 120, 60, AchievementConditionType.DISTINCT_TXN_DAYS, 10, false, false),
            AchievementDefinition("two_week_keeper", "Two-Week Keeper", "Log transactions on 14 distinct days", "🕰️", AchievementRarity.UNCOMMON, 150, 75, AchievementConditionType.DISTINCT_TXN_DAYS, 14, false, false),
            AchievementDefinition("three_week_builder", "Three-Week Builder", "Log transactions on 21 distinct days", "🧱", AchievementRarity.UNCOMMON, 210, 105, AchievementConditionType.DISTINCT_TXN_DAYS, 21, false, false),
            AchievementDefinition("month_of_clarity", "Month of Clarity", "Log transactions on 30 distinct days", "🔮", AchievementRarity.RARE, 300, 150, AchievementConditionType.DISTINCT_TXN_DAYS, 30, false, false),
            AchievementDefinition("forty_five_steady", "Forty-Five Steady", "Log transactions on 45 distinct days", "📐", AchievementRarity.RARE, 380, 190, AchievementConditionType.DISTINCT_TXN_DAYS, 45, false, false),
            AchievementDefinition("two_month_anchor", "Two-Month Anchor", "Log transactions on 60 distinct days", "🪨", AchievementRarity.RARE, 460, 230, AchievementConditionType.DISTINCT_TXN_DAYS, 60, false, false),
            AchievementDefinition("seventy_five_pulse", "Seventy-Five Pulse", "Log transactions on 75 distinct days", "💓", AchievementRarity.RARE, 540, 270, AchievementConditionType.DISTINCT_TXN_DAYS, 75, false, false),
            AchievementDefinition("quarter_year_chronicler", "Quarter Chronicler", "Log transactions on 90 distinct days", "📓", AchievementRarity.EPIC, 650, 325, AchievementConditionType.DISTINCT_TXN_DAYS, 90, false, false),
            AchievementDefinition("four_month_flow", "Four-Month Flow", "Log transactions on 120 distinct days", "🌊", AchievementRarity.EPIC, 780, 390, AchievementConditionType.DISTINCT_TXN_DAYS, 120, false, false),
            AchievementDefinition("five_month_craft", "Five-Month Craft", "Log transactions on 150 distinct days", "🛠️", AchievementRarity.EPIC, 900, 450, AchievementConditionType.DISTINCT_TXN_DAYS, 150, false, false),
            AchievementDefinition("half_year_historian", "Half-Year Historian", "Log transactions on 180 distinct days", "📜", AchievementRarity.EPIC, 1050, 525, AchievementConditionType.DISTINCT_TXN_DAYS, 180, false, false),
            AchievementDefinition("eight_month_anchor", "Eight-Month Guardian", "Log transactions on 240 distinct days", "🛡️", AchievementRarity.LEGENDARY, 1250, 625, AchievementConditionType.DISTINCT_TXN_DAYS, 240, false, false),
            AchievementDefinition("three_hundred_days", "Three Hundred Days", "Log transactions on 300 distinct days", "🌞", AchievementRarity.LEGENDARY, 1500, 750, AchievementConditionType.DISTINCT_TXN_DAYS, 300, false, false),
            AchievementDefinition("solar_year_ledger", "Solar Year Ledger", "Log transactions on 365 distinct days", "🌍", AchievementRarity.LEGENDARY, 1800, 900, AchievementConditionType.DISTINCT_TXN_DAYS, 365, false, false),
            AchievementDefinition("five_hundred_days", "Five Hundred Mornings", "Log transactions on 500 distinct days", "🏔️", AchievementRarity.LEGENDARY, 2200, 1100, AchievementConditionType.DISTINCT_TXN_DAYS, 500, false, false),
            AchievementDefinition("two_year_chronicler", "Two-Year Chronicler", "Log transactions on 730 distinct days", "⏳", AchievementRarity.LEGENDARY, 2800, 1400, AchievementConditionType.DISTINCT_TXN_DAYS, 730, false, false),
            AchievementDefinition("millennium_days", "Thousand-Day Steward", "Log transactions on 1,000 distinct days", "🌠", AchievementRarity.LEGENDARY, 3500, 1750, AchievementConditionType.DISTINCT_TXN_DAYS, 1000, false, false),
            AchievementDefinition("balanced_flow_pair", "First Income & Expense", "Log at least 1 income and 1 expense", "⚖️", AchievementRarity.COMMON, 40, 20, AchievementConditionType.EXPENSE_COUNT, 1, false, false),
            AchievementDefinition("goal_planner", "Goal Planner", "Create 2 savings goals", "🗺️", AchievementRarity.COMMON, 70, 35, AchievementConditionType.GOALS_CREATED, 2, false, false),
            AchievementDefinition("goal_trio", "Goal Trio", "Create 3 savings goals", "🎲", AchievementRarity.COMMON, 95, 50, AchievementConditionType.GOALS_CREATED, 3, false, false),
            AchievementDefinition("bucket_list_five", "Five Horizons", "Create 5 savings goals", "🖐️", AchievementRarity.UNCOMMON, 140, 70, AchievementConditionType.GOALS_CREATED, 5, false, false),
            AchievementDefinition("blueprint_ten", "Blueprint Ten", "Create 10 savings goals", "📐", AchievementRarity.RARE, 260, 130, AchievementConditionType.GOALS_CREATED, 10, false, false),
            AchievementDefinition("vision_fifteen", "Vision Fifteen", "Create 15 savings goals", "🔭", AchievementRarity.RARE, 360, 180, AchievementConditionType.GOALS_CREATED, 15, false, false),
            AchievementDefinition("goal_architect_25", "Goal Architect", "Create 25 savings goals", "🏗️", AchievementRarity.EPIC, 550, 275, AchievementConditionType.GOALS_CREATED, 25, false, false),
            AchievementDefinition("double_victory", "Double Victory", "Complete 2 savings goals", "✌️", AchievementRarity.UNCOMMON, 200, 100, AchievementConditionType.GOALS_COMPLETED, 2, false, false),
            AchievementDefinition("hat_trick_saver", "Hat Trick Saver", "Complete 3 savings goals", "🎩", AchievementRarity.UNCOMMON, 275, 140, AchievementConditionType.GOALS_COMPLETED, 3, false, false),
            AchievementDefinition("seven_summits", "Seven Summits", "Complete 7 savings goals", "⛰️", AchievementRarity.RARE, 520, 260, AchievementConditionType.GOALS_COMPLETED, 7, false, false),
            AchievementDefinition("dozen_dreams", "Dozen Dreams", "Complete 12 savings goals", "🌟", AchievementRarity.EPIC, 850, 425, AchievementConditionType.GOALS_COMPLETED, 12, false, false),
            AchievementDefinition("fifteen_finishes", "Fifteen Finishes", "Complete 15 savings goals", "🏁", AchievementRarity.EPIC, 1050, 525, AchievementConditionType.GOALS_COMPLETED, 15, false, false),
            AchievementDefinition("twenty_triumphs", "Twenty Triumphs", "Complete 20 savings goals", "🏅", AchievementRarity.LEGENDARY, 1400, 700, AchievementConditionType.GOALS_COMPLETED, 20, false, false),
            AchievementDefinition("twenty_five_wins", "Silver Jubilee Wins", "Complete 25 savings goals", "🥂", AchievementRarity.LEGENDARY, 1750, 875, AchievementConditionType.GOALS_COMPLETED, 25, false, false),
            AchievementDefinition("fifty_milestones", "Fifty Completed Dreams", "Complete 50 savings goals", "🎆", AchievementRarity.LEGENDARY, 2800, 1400, AchievementConditionType.GOALS_COMPLETED, 50, false, false),
            AchievementDefinition("top_up_ten", "Top-Up Ten", "Make 10 goal contributions", "📥", AchievementRarity.COMMON, 80, 40, AchievementConditionType.CONTRIBUTIONS_COUNT, 10, false, false),
            AchievementDefinition("goal_engine_15", "Goal Engine", "Make 15 goal contributions", "⚙️", AchievementRarity.UNCOMMON, 110, 55, AchievementConditionType.CONTRIBUTIONS_COUNT, 15, false, false),
            AchievementDefinition("goal_sprinter_75", "Goal Sprinter", "Make 75 goal contributions", "🏃", AchievementRarity.RARE, 360, 180, AchievementConditionType.CONTRIBUTIONS_COUNT, 75, false, false),
            AchievementDefinition("hundred_deposits", "Hundred Deposits", "Make 100 goal contributions", "💯", AchievementRarity.RARE, 450, 225, AchievementConditionType.CONTRIBUTIONS_COUNT, 100, false, false),
            AchievementDefinition("deposit_150", "Dedicated Saver", "Make 150 goal contributions", "🧱", AchievementRarity.EPIC, 600, 300, AchievementConditionType.CONTRIBUTIONS_COUNT, 150, false, false),
            AchievementDefinition("deposit_250", "Vault Builder", "Make 250 goal contributions", "🏦", AchievementRarity.EPIC, 850, 425, AchievementConditionType.CONTRIBUTIONS_COUNT, 250, false, false),
            AchievementDefinition("deposit_350", "Treasury Feeder", "Make 350 goal contributions", "💎", AchievementRarity.LEGENDARY, 1150, 575, AchievementConditionType.CONTRIBUTIONS_COUNT, 350, false, false),
            AchievementDefinition("deposit_500", "Five Hundred Boosts", "Make 500 goal contributions", "🚀", AchievementRarity.LEGENDARY, 1500, 750, AchievementConditionType.CONTRIBUTIONS_COUNT, 500, false, false),
            AchievementDefinition("five_entries", "High Five Ledger", "Log 5 transactions", "🖐️", AchievementRarity.COMMON, 35, 15, AchievementConditionType.TRANSACTIONS_COUNT, 5, false, false),
            AchievementDefinition("twenty_five_entries", "Quarter-Hundred Log", "Log 25 transactions", "📒", AchievementRarity.COMMON, 90, 45, AchievementConditionType.TRANSACTIONS_COUNT, 25, false, false),
            AchievementDefinition("seventy_five_entries", "Steady Bookkeeper", "Log 75 transactions", "📑", AchievementRarity.UNCOMMON, 210, 105, AchievementConditionType.TRANSACTIONS_COUNT, 75, false, false),
            AchievementDefinition("one_fifty_entries", "Ledger Regular", "Log 150 transactions", "🗂️", AchievementRarity.RARE, 340, 170, AchievementConditionType.TRANSACTIONS_COUNT, 150, false, false),
            AchievementDefinition("two_fifty_entries", "Quarter-K Chronicler", "Log 250 transactions", "📚", AchievementRarity.RARE, 420, 210, AchievementConditionType.TRANSACTIONS_COUNT, 250, false, false),
            AchievementDefinition("three_fifty_entries", "Three-Fifty Keeper", "Log 350 transactions", "🧾", AchievementRarity.EPIC, 500, 250, AchievementConditionType.TRANSACTIONS_COUNT, 350, false, false),
            AchievementDefinition("seven_fifty_entries", "Archive Maestro", "Log 750 transactions", "🗃️", AchievementRarity.EPIC, 850, 425, AchievementConditionType.TRANSACTIONS_COUNT, 750, false, false),
            AchievementDefinition("fifteen_hundred_entries", "Grand Archivist", "Log 1,500 transactions", "🏛️", AchievementRarity.LEGENDARY, 1500, 750, AchievementConditionType.TRANSACTIONS_COUNT, 1500, false, false),
            AchievementDefinition("two_thousand_entries", "Dual-Millennium Log", "Log 2,000 transactions", "💠", AchievementRarity.LEGENDARY, 1900, 950, AchievementConditionType.TRANSACTIONS_COUNT, 2000, false, false),
            AchievementDefinition("two_five_hundred_entries", "Supreme Ledger", "Log 2,500 transactions", "🛸", AchievementRarity.LEGENDARY, 2400, 1200, AchievementConditionType.TRANSACTIONS_COUNT, 2500, false, false),
            AchievementDefinition("first_paycheck", "First Inflow", "Log your first income transaction", "💵", AchievementRarity.COMMON, 30, 15, AchievementConditionType.INCOME_COUNT, 1, false, false),
            AchievementDefinition("five_incomes", "Payday Rhythm", "Log 5 income transactions", "💳", AchievementRarity.COMMON, 65, 30, AchievementConditionType.INCOME_COUNT, 5, false, false),
            AchievementDefinition("fifteen_incomes", "Reliable Earner", "Log 15 income transactions", "💼", AchievementRarity.UNCOMMON, 120, 60, AchievementConditionType.INCOME_COUNT, 15, false, false),
            AchievementDefinition("thirty_incomes", "Steady Stream", "Log 30 income transactions", "🌊", AchievementRarity.RARE, 220, 110, AchievementConditionType.INCOME_COUNT, 30, false, false),
            AchievementDefinition("fifty_incomes", "Fifty Paydays", "Log 50 income transactions", "🏦", AchievementRarity.RARE, 320, 160, AchievementConditionType.INCOME_COUNT, 50, false, false),
            AchievementDefinition("hundred_incomes", "Hundred Inflows", "Log 100 income transactions", "🪙", AchievementRarity.EPIC, 520, 260, AchievementConditionType.INCOME_COUNT, 100, false, false),
            AchievementDefinition("two_fifty_incomes", "Prosperity Engine", "Log 250 income transactions", "🌟", AchievementRarity.LEGENDARY, 950, 475, AchievementConditionType.INCOME_COUNT, 250, false, false),
            AchievementDefinition("ten_expenses", "Receipt Collector", "Log 10 expense transactions", "🧾", AchievementRarity.COMMON, 45, 20, AchievementConditionType.EXPENSE_COUNT, 10, false, false),
            AchievementDefinition("twenty_five_expenses", "Spending Spotter", "Log 25 expense transactions", "🔍", AchievementRarity.COMMON, 80, 40, AchievementConditionType.EXPENSE_COUNT, 25, false, false),
            AchievementDefinition("fifty_expenses", "Expense Tracker", "Log 50 expense transactions", "🛒", AchievementRarity.UNCOMMON, 140, 70, AchievementConditionType.EXPENSE_COUNT, 50, false, false),
            AchievementDefinition("hundred_expenses", "Centurion Spender Log", "Log 100 expense transactions", "📋", AchievementRarity.RARE, 240, 120, AchievementConditionType.EXPENSE_COUNT, 100, false, false),
            AchievementDefinition("two_fifty_expenses", "Audit Ready", "Log 250 expense transactions", "🛡️", AchievementRarity.EPIC, 450, 225, AchievementConditionType.EXPENSE_COUNT, 250, false, false),
            AchievementDefinition("five_hundred_expenses", "Receipt Titan", "Log 500 expense transactions", "🏛️", AchievementRarity.EPIC, 750, 375, AchievementConditionType.EXPENSE_COUNT, 500, false, false),
            AchievementDefinition("income_1k", "First Thousand Earned", "Record 1,000 in total tracked income", "💹", AchievementRarity.COMMON, 80, 40, AchievementConditionType.TOTAL_INCOME_MINOR, 1000, false, false),
            AchievementDefinition("income_10k", "Ten-K Milestone", "Record 10,000 in total tracked income", "📈", AchievementRarity.UNCOMMON, 220, 110, AchievementConditionType.TOTAL_INCOME_MINOR, 10000, false, false),
            AchievementDefinition("income_50k", "Fifty-K Inflow", "Record 50,000 in total tracked income", "🏦", AchievementRarity.RARE, 480, 240, AchievementConditionType.TOTAL_INCOME_MINOR, 50000, false, false),
            AchievementDefinition("income_100k", "Six-Figure Ledger", "Record 100,000 in total tracked income", "👑", AchievementRarity.EPIC, 850, 425, AchievementConditionType.TOTAL_INCOME_MINOR, 100000, false, false),
            AchievementDefinition("expense_10k_logged", "Ten-K Outflow Audited", "Track 10,000 in total expenses accurately", "🧮", AchievementRarity.UNCOMMON, 180, 90, AchievementConditionType.TOTAL_EXPENSE_MINOR, 10000, false, false),
            AchievementDefinition("level_2", "First Promotion", "Reach Level 2", "🌱", AchievementRarity.COMMON, 25, 15, AchievementConditionType.LEVEL_REACHED, 2, false, false),
            AchievementDefinition("level_5", "Apprentice Saver", "Reach Level 5", "🪴", AchievementRarity.COMMON, 60, 30, AchievementConditionType.LEVEL_REACHED, 5, false, false),
            AchievementDefinition("level_15", "Momentum Builder", "Reach Level 15", "🔥", AchievementRarity.UNCOMMON, 140, 70, AchievementConditionType.LEVEL_REACHED, 15, false, false),
            AchievementDefinition("level_20", "Twentieth Tier", "Reach Level 20", "🏅", AchievementRarity.UNCOMMON, 200, 100, AchievementConditionType.LEVEL_REACHED, 20, false, false),
            AchievementDefinition("level_30", "Seasoned Planner", "Reach Level 30", "🧭", AchievementRarity.RARE, 320, 160, AchievementConditionType.LEVEL_REACHED, 30, false, false),
            AchievementDefinition("level_40", "Fortieth Crest", "Reach Level 40", "🛡️", AchievementRarity.RARE, 420, 210, AchievementConditionType.LEVEL_REACHED, 40, false, false),
            AchievementDefinition("level_60", "Diamond Tier", "Reach Level 60", "💎", AchievementRarity.EPIC, 650, 325, AchievementConditionType.LEVEL_REACHED, 60, false, false),
            AchievementDefinition("level_75", "Three-Quarter Peak", "Reach Level 75", "🏔️", AchievementRarity.EPIC, 800, 400, AchievementConditionType.LEVEL_REACHED, 75, false, false),
            AchievementDefinition("level_80", "Eighty Ascent", "Reach Level 80", "🦅", AchievementRarity.EPIC, 900, 450, AchievementConditionType.LEVEL_REACHED, 80, false, false),
            AchievementDefinition("level_90", "Apex Approach", "Reach Level 90", "🌠", AchievementRarity.LEGENDARY, 1000, 500, AchievementConditionType.LEVEL_REACHED, 90, false, false),
            AchievementDefinition("level_125", "Beyond Century", "Reach Level 125", "🚀", AchievementRarity.LEGENDARY, 1500, 750, AchievementConditionType.LEVEL_REACHED, 125, false, false),
            AchievementDefinition("level_150", "Grand Paragon", "Reach Level 150", "👑", AchievementRarity.LEGENDARY, 1850, 900, AchievementConditionType.LEVEL_REACHED, 150, false, false),
            AchievementDefinition("level_200", "Bicentennial Saver", "Reach Level 200", "🌌", AchievementRarity.LEGENDARY, 2400, 1200, AchievementConditionType.LEVEL_REACHED, 200, false, false),
            AchievementDefinition("level_250", "Quarter-Millennium", "Reach Level 250", "🥉", AchievementRarity.EPIC, 2800, 900, AchievementConditionType.LEVEL_REACHED, 250, false, false),
            AchievementDefinition("level_300", "Three-Hundred Ascent", "Reach Level 300", "🥈", AchievementRarity.EPIC, 3400, 1100, AchievementConditionType.LEVEL_REACHED, 300, false, false),
            AchievementDefinition("level_400", "Four-Hundred Crest", "Reach Level 400", "🧭", AchievementRarity.LEGENDARY, 4500, 1500, AchievementConditionType.LEVEL_REACHED, 400, false, false),
            AchievementDefinition("level_500", "Halfway to Legend", "Reach Level 500", "🏛️", AchievementRarity.LEGENDARY, 6000, 2000, AchievementConditionType.LEVEL_REACHED, 500, false, false),
            AchievementDefinition("level_600", "Six-Hundred Sovereign", "Reach Level 600", "🛡️", AchievementRarity.LEGENDARY, 7500, 2500, AchievementConditionType.LEVEL_REACHED, 600, false, false),
            AchievementDefinition("level_750", "Three-Quarter Titan", "Reach Level 750", "🏔️", AchievementRarity.LEGENDARY, 10000, 3200, AchievementConditionType.LEVEL_REACHED, 750, false, false),
            AchievementDefinition("level_850", "Grand Steward Tier", "Reach Level 850", "👑", AchievementRarity.LEGENDARY, 13000, 4200, AchievementConditionType.LEVEL_REACHED, 850, false, false),
            AchievementDefinition("level_950", "Apex Horizon", "Reach Level 950", "☄️", AchievementRarity.LEGENDARY, 17000, 5600, AchievementConditionType.LEVEL_REACHED, 950, false, false),
            AchievementDefinition("level_1000", "Grand Millennium", "Reach the pinnacle at Level 1,000", "🌌", AchievementRarity.LEGENDARY, 25000, 10000, AchievementConditionType.LEVEL_REACHED, 1000, false, false),
            AchievementDefinition("coins_250", "Coin Pocket", "Earn 250 cumulative Lucy coins", "🪙", AchievementRarity.COMMON, 40, 20, AchievementConditionType.TOTAL_COINS_EARNED, 250, false, false),
            AchievementDefinition("coins_1000", "Coin Purse", "Earn 1,000 cumulative Lucy coins", "💰", AchievementRarity.UNCOMMON, 120, 60, AchievementConditionType.TOTAL_COINS_EARNED, 1000, false, false),
            AchievementDefinition("coins_2500", "Silver Pouch", "Earn 2,500 cumulative Lucy coins", "🎒", AchievementRarity.RARE, 240, 120, AchievementConditionType.TOTAL_COINS_EARNED, 2500, false, false),
            AchievementDefinition("coins_5000", "Gold Chest", "Earn 5,000 cumulative Lucy coins", "🧰", AchievementRarity.RARE, 400, 200, AchievementConditionType.TOTAL_COINS_EARNED, 5000, false, false),
            AchievementDefinition("coins_10000", "Royal Treasury", "Earn 10,000 cumulative Lucy coins", "🏰", AchievementRarity.EPIC, 650, 325, AchievementConditionType.TOTAL_COINS_EARNED, 10000, false, false),
            AchievementDefinition("coins_25000", "Dragon Hoard", "Earn 25,000 cumulative Lucy coins", "🐉", AchievementRarity.LEGENDARY, 1100, 550, AchievementConditionType.TOTAL_COINS_EARNED, 25000, false, false),
            AchievementDefinition("coins_50000", "Midas Vault", "Earn 50,000 cumulative Lucy coins", "✨", AchievementRarity.LEGENDARY, 1800, 900, AchievementConditionType.TOTAL_COINS_EARNED, 50000, false, false),
            AchievementDefinition("first_categorized", "First Label", "Categorize a transaction in your ledger", "🏷️", AchievementRarity.COMMON, 25, 10, AchievementConditionType.DISTINCT_CATEGORIES_USED, 1, false, false),
            AchievementDefinition("dual_lens", "Dual Lens", "Use 2 distinct spending/income categories", "👓", AchievementRarity.COMMON, 40, 20, AchievementConditionType.DISTINCT_CATEGORIES_USED, 2, false, false),
            AchievementDefinition("triple_lens", "Triple Lens", "Use 3 distinct categories in transactions", "🔺", AchievementRarity.COMMON, 60, 30, AchievementConditionType.DISTINCT_CATEGORIES_USED, 3, false, false),
            AchievementDefinition("five_pillars", "Five Pillars", "Use 5 distinct categories in transactions", "🏛️", AchievementRarity.UNCOMMON, 100, 50, AchievementConditionType.DISTINCT_CATEGORIES_USED, 5, false, false),
            AchievementDefinition("full_spectrum", "Full Spectrum", "Use 8 distinct categories in transactions", "🌈", AchievementRarity.RARE, 180, 90, AchievementConditionType.DISTINCT_CATEGORIES_USED, 8, false, false),
            AchievementDefinition("budget_trio", "Budget Trio", "Create 3 monthly budgets", "📘", AchievementRarity.UNCOMMON, 120, 60, AchievementConditionType.BUDGETS_CREATED, 3, false, true),
            AchievementDefinition("budget_five", "Budget Five", "Create 5 monthly budgets", "📗", AchievementRarity.RARE, 220, 110, AchievementConditionType.BUDGETS_CREATED, 5, false, true),
            AchievementDefinition("budget_ten", "Master Planner", "Create 10 monthly budgets", "📙", AchievementRarity.EPIC, 400, 200, AchievementConditionType.BUDGETS_CREATED, 10, false, true),
            AchievementDefinition("under_budget_2", "Two-Month Discipline", "Stay under budget for 2 months", "🧭", AchievementRarity.UNCOMMON, 200, 100, AchievementConditionType.BUDGET_MONTHS_UNDER, 2, false, true),
            AchievementDefinition("under_budget_3", "Quarter Under Cap", "Stay under budget for 3 months", "🛡️", AchievementRarity.RARE, 300, 150, AchievementConditionType.BUDGET_MONTHS_UNDER, 3, false, true),
            AchievementDefinition("under_budget_12", "Annual Budget Champion", "Stay under budget for 12 months", "🏆", AchievementRarity.EPIC, 900, 450, AchievementConditionType.BUDGET_MONTHS_UNDER, 12, false, true),
            AchievementDefinition("under_budget_24", "Two-Year Steward", "Stay under budget for 24 months", "👑", AchievementRarity.LEGENDARY, 1600, 800, AchievementConditionType.BUDGET_MONTHS_UNDER, 24, false, true),
            AchievementDefinition("expense_1k_tracked", "One-K Outflow Mapped", "Track 1,000 in expenses cleanly", "🗺️", AchievementRarity.COMMON, 60, 30, AchievementConditionType.TOTAL_EXPENSE_MINOR, 1000, false, false),
            AchievementDefinition("expense_5k_tracked", "Five-K Outflow Mapped", "Track 5,000 in expenses cleanly", "📊", AchievementRarity.UNCOMMON, 120, 60, AchievementConditionType.TOTAL_EXPENSE_MINOR, 5000, false, false),
            AchievementDefinition("expense_50k_tracked", "Fifty-K Ledger Clarity", "Track 50,000 in expenses cleanly", "🧮", AchievementRarity.RARE, 350, 175, AchievementConditionType.TOTAL_EXPENSE_MINOR, 50000, false, false),
            AchievementDefinition("expense_100k_tracked", "Hundred-K Clarity", "Track 100,000 in expenses cleanly", "📘", AchievementRarity.EPIC, 600, 300, AchievementConditionType.TOTAL_EXPENSE_MINOR, 100000, false, false),
            AchievementDefinition("income_5k_tracked", "Five-K Earner", "Record 5,000 in total tracked income", "💵", AchievementRarity.COMMON, 130, 65, AchievementConditionType.TOTAL_INCOME_MINOR, 5000, false, false),
            AchievementDefinition("income_25k_tracked", "Twenty-Five-K Earner", "Record 25,000 in total tracked income", "💎", AchievementRarity.RARE, 340, 170, AchievementConditionType.TOTAL_INCOME_MINOR, 25000, false, false),
            AchievementDefinition("peak_streak_3", "First Spark Peak", "Achieve a longest streak of 3 days", "✨", AchievementRarity.COMMON, 40, 20, AchievementConditionType.LONGEST_STREAK_DAYS, 3, false, false),
            AchievementDefinition("peak_streak_5", "Five-Day Best", "Achieve a longest streak of 5 days", "🔥", AchievementRarity.COMMON, 60, 30, AchievementConditionType.LONGEST_STREAK_DAYS, 5, false, false),
            AchievementDefinition("peak_streak_10", "Double-Digit Best", "Achieve a longest streak of 10 days", "⚡", AchievementRarity.UNCOMMON, 110, 55, AchievementConditionType.LONGEST_STREAK_DAYS, 10, false, false),
            AchievementDefinition("peak_streak_21", "Habit Formed", "Achieve a longest streak of 21 days", "🌱", AchievementRarity.UNCOMMON, 220, 110, AchievementConditionType.LONGEST_STREAK_DAYS, 21, false, false),
            AchievementDefinition("peak_streak_45", "Forty-Five Peak", "Achieve a longest streak of 45 days", "🌟", AchievementRarity.RARE, 360, 180, AchievementConditionType.LONGEST_STREAK_DAYS, 45, false, false),
            AchievementDefinition("peak_streak_60", "Two-Month Peak", "Achieve a longest streak of 60 days", "🏅", AchievementRarity.RARE, 480, 240, AchievementConditionType.LONGEST_STREAK_DAYS, 60, false, false),
            AchievementDefinition("peak_streak_120", "Four-Month Titan", "Achieve a longest streak of 120 days", "🦁", AchievementRarity.EPIC, 780, 390, AchievementConditionType.LONGEST_STREAK_DAYS, 120, false, false),
            AchievementDefinition("peak_streak_180", "Half-Year Summit", "Achieve a longest streak of 180 days", "⛰️", AchievementRarity.EPIC, 980, 490, AchievementConditionType.LONGEST_STREAK_DAYS, 180, false, false),
            AchievementDefinition("peak_streak_270", "Three-Quarter Streak Peak", "Achieve a longest streak of 270 days", "👑", AchievementRarity.LEGENDARY, 1300, 650, AchievementConditionType.LONGEST_STREAK_DAYS, 270, false, false),
            AchievementDefinition("peak_streak_500", "Eternal Flame", "Achieve a longest streak of 500 days", "☄️", AchievementRarity.LEGENDARY, 2000, 1000, AchievementConditionType.LONGEST_STREAK_DAYS, 500, false, false),
            AchievementDefinition("lifetime_claims_10", "Ten Check-Ins", "Complete 10 total daily check-ins", "☑️", AchievementRarity.COMMON, 75, 35, AchievementConditionType.DAILY_CLAIMS_TOTAL, 10, false, false),
            AchievementDefinition("lifetime_claims_25", "Twenty-Five Check-Ins", "Complete 25 total daily check-ins", "🎟️", AchievementRarity.UNCOMMON, 140, 70, AchievementConditionType.DAILY_CLAIMS_TOTAL, 25, false, false),
            AchievementDefinition("lifetime_claims_50", "Fifty Check-Ins", "Complete 50 total daily check-ins", "🎖️", AchievementRarity.UNCOMMON, 240, 120, AchievementConditionType.DAILY_CLAIMS_TOTAL, 50, false, false),
            AchievementDefinition("lifetime_claims_100", "Century Check-In", "Complete 100 total daily check-ins", "💯", AchievementRarity.RARE, 450, 225, AchievementConditionType.DAILY_CLAIMS_TOTAL, 100, false, false),
            AchievementDefinition("lifetime_claims_150", "One-Fifty Check-Ins", "Complete 150 total daily check-ins", "📅", AchievementRarity.EPIC, 620, 310, AchievementConditionType.DAILY_CLAIMS_TOTAL, 150, false, false),
            AchievementDefinition("lifetime_claims_200", "Two Hundred Mornings", "Complete 200 total daily check-ins", "🌅", AchievementRarity.EPIC, 780, 390, AchievementConditionType.DAILY_CLAIMS_TOTAL, 200, false, false),
            AchievementDefinition("lifetime_claims_300", "Three Hundred Check-Ins", "Complete 300 total daily check-ins", "🌞", AchievementRarity.LEGENDARY, 1100, 550, AchievementConditionType.DAILY_CLAIMS_TOTAL, 300, false, false),
            AchievementDefinition("lifetime_claims_365", "Year of Check-Ins", "Complete 365 total daily check-ins", "🏆", AchievementRarity.LEGENDARY, 1400, 700, AchievementConditionType.DAILY_CLAIMS_TOTAL, 365, false, false),
            AchievementDefinition("lifetime_claims_500", "Five Hundred Check-Ins", "Complete 500 total daily check-ins", "🌌", AchievementRarity.LEGENDARY, 1900, 950, AchievementConditionType.DAILY_CLAIMS_TOTAL, 500, false, false),
            AchievementDefinition("lifetime_claims_730", "Two-Year Devotion", "Complete 730 total daily check-ins", "💫", AchievementRarity.LEGENDARY, 2600, 1300, AchievementConditionType.DAILY_CLAIMS_TOTAL, 730, false, false),
            AchievementDefinition("custom_cat_1", "Personal Organizer", "Create your first custom category (14+ total)", "🏷️", AchievementRarity.COMMON, 50, 25, AchievementConditionType.CATEGORIES_TOTAL, 14, false, false),
            AchievementDefinition("custom_cat_2", "Folder Crafter", "Maintain 15 total categories", "📁", AchievementRarity.COMMON, 75, 35, AchievementConditionType.CATEGORIES_TOTAL, 15, false, false),
            AchievementDefinition("custom_cat_3", "Taxonomy Builder", "Maintain 16 total categories", "🗂️", AchievementRarity.UNCOMMON, 100, 50, AchievementConditionType.CATEGORIES_TOTAL, 16, false, false),
            AchievementDefinition("custom_cat_4", "Granular Budgeter", "Maintain 17 total categories", "🗃️", AchievementRarity.UNCOMMON, 130, 65, AchievementConditionType.CATEGORIES_TOTAL, 17, false, false),
            AchievementDefinition("custom_cat_6", "Curated Ledger", "Maintain 19 total categories", "📋", AchievementRarity.RARE, 180, 90, AchievementConditionType.CATEGORIES_TOTAL, 19, false, false),
            AchievementDefinition("custom_cat_8", "Precision Index", "Maintain 21 total categories", "🧭", AchievementRarity.RARE, 240, 120, AchievementConditionType.CATEGORIES_TOTAL, 21, false, false),
            AchievementDefinition("custom_cat_10", "Category Studio", "Maintain 23 total categories", "🎨", AchievementRarity.EPIC, 320, 160, AchievementConditionType.CATEGORIES_TOTAL, 23, false, false),
            AchievementDefinition("custom_cat_12", "Twenty-Five Tag System", "Maintain 25 total categories", "🏛️", AchievementRarity.EPIC, 420, 210, AchievementConditionType.CATEGORIES_TOTAL, 25, false, false),
            AchievementDefinition("custom_cat_17", "Archivist Grid", "Maintain 30 total categories", "📚", AchievementRarity.LEGENDARY, 650, 325, AchievementConditionType.CATEGORIES_TOTAL, 30, false, false),
            AchievementDefinition("custom_cat_22", "Master Classifier", "Maintain 35 total categories", "👑", AchievementRarity.LEGENDARY, 900, 450, AchievementConditionType.CATEGORIES_TOTAL, 35, false, false),
            AchievementDefinition("cat_used_4", "Four-Way Split", "Use 4 distinct categories in transactions", "💠", AchievementRarity.COMMON, 75, 35, AchievementConditionType.DISTINCT_CATEGORIES_USED, 4, false, false),
            AchievementDefinition("cat_used_6", "Six-Slice Pie", "Use 6 distinct categories in transactions", "🥧", AchievementRarity.UNCOMMON, 125, 65, AchievementConditionType.DISTINCT_CATEGORIES_USED, 6, false, false),
            AchievementDefinition("cat_used_7", "Seven Streams", "Use 7 distinct categories in transactions", "🌈", AchievementRarity.UNCOMMON, 155, 75, AchievementConditionType.DISTINCT_CATEGORIES_USED, 7, false, false),
            AchievementDefinition("cat_used_9", "Nine Domains", "Use 9 distinct categories in transactions", "🧩", AchievementRarity.RARE, 220, 110, AchievementConditionType.DISTINCT_CATEGORIES_USED, 9, false, false),
            AchievementDefinition("cat_used_10", "Decathlon Organizer", "Use 10 distinct categories in transactions", "🏅", AchievementRarity.RARE, 260, 130, AchievementConditionType.DISTINCT_CATEGORIES_USED, 10, false, false),
            AchievementDefinition("cat_used_12", "Dozen Channels", "Use 12 distinct categories in transactions", "🗂️", AchievementRarity.EPIC, 340, 170, AchievementConditionType.DISTINCT_CATEGORIES_USED, 12, false, false),
            AchievementDefinition("cat_used_14", "Fourteen Tags Active", "Use 14 distinct categories in transactions", "🏷️", AchievementRarity.EPIC, 420, 210, AchievementConditionType.DISTINCT_CATEGORIES_USED, 14, false, false),
            AchievementDefinition("cat_used_16", "Sixteen Lenses", "Use 16 distinct categories in transactions", "🔭", AchievementRarity.EPIC, 520, 260, AchievementConditionType.DISTINCT_CATEGORIES_USED, 16, false, false),
            AchievementDefinition("cat_used_18", "Eighteen Insights", "Use 18 distinct categories in transactions", "🧠", AchievementRarity.LEGENDARY, 680, 340, AchievementConditionType.DISTINCT_CATEGORIES_USED, 18, false, false),
            AchievementDefinition("cat_used_20", "Omnibus Tracker", "Use 20 distinct categories in transactions", "🌐", AchievementRarity.LEGENDARY, 850, 425, AchievementConditionType.DISTINCT_CATEGORIES_USED, 20, false, false),
            AchievementDefinition("first_checkin", "Day One Present", "Complete your very first daily check-in", "☀️", AchievementRarity.COMMON, 25, 15, AchievementConditionType.DAILY_CLAIMS_TOTAL, 1, false, false),
            AchievementDefinition("checkin_three", "Three Mornings", "Complete 3 daily check-ins", "🌤️", AchievementRarity.COMMON, 40, 20, AchievementConditionType.DAILY_CLAIMS_TOTAL, 3, false, false),
            AchievementDefinition("checkin_five", "Five Check-Ins", "Complete 5 daily check-ins", "🖐️", AchievementRarity.COMMON, 55, 30, AchievementConditionType.DAILY_CLAIMS_TOTAL, 5, false, false),
            AchievementDefinition("checkin_seven", "First Seven Claims", "Complete 7 daily check-ins", "🗓️", AchievementRarity.COMMON, 70, 35, AchievementConditionType.DAILY_CLAIMS_TOTAL, 7, false, false),
            AchievementDefinition("checkin_fourteen", "Two Weeks Logged In", "Complete 14 daily check-ins", "⚡", AchievementRarity.UNCOMMON, 100, 50, AchievementConditionType.DAILY_CLAIMS_TOTAL, 14, false, false),
            AchievementDefinition("checkin_thirty", "Thirty Visits", "Complete 30 daily check-ins", "🌟", AchievementRarity.UNCOMMON, 180, 90, AchievementConditionType.DAILY_CLAIMS_TOTAL, 30, false, false),
            AchievementDefinition("checkin_forty_five", "Forty-Five Check-Ins", "Complete 45 daily check-ins", "🧭", AchievementRarity.RARE, 240, 120, AchievementConditionType.DAILY_CLAIMS_TOTAL, 45, false, false),
            AchievementDefinition("checkin_sixty", "Sixty Visits", "Complete 60 daily check-ins", "🔥", AchievementRarity.RARE, 310, 155, AchievementConditionType.DAILY_CLAIMS_TOTAL, 60, false, false),
            AchievementDefinition("checkin_seventy_five", "Seventy-Five Check-Ins", "Complete 75 daily check-ins", "💎", AchievementRarity.RARE, 380, 190, AchievementConditionType.DAILY_CLAIMS_TOTAL, 75, false, false),
            AchievementDefinition("checkin_ninety", "Quarter-Year Regular", "Complete 90 daily check-ins", "🏅", AchievementRarity.EPIC, 480, 240, AchievementConditionType.DAILY_CLAIMS_TOTAL, 90, false, false),
            AchievementDefinition("streak_3", "Three-Day Spark", "Maintain a 3-day active streak", "🕯️", AchievementRarity.COMMON, 45, 25, AchievementConditionType.STREAK_DAYS, 3, false, false),
            AchievementDefinition("streak_5", "Five-Day Momentum", "Maintain a 5-day active streak", "🔥", AchievementRarity.COMMON, 70, 35, AchievementConditionType.STREAK_DAYS, 5, false, false),
            AchievementDefinition("streak_10", "Ten-Day Surge", "Maintain a 10-day active streak", "🚀", AchievementRarity.UNCOMMON, 140, 70, AchievementConditionType.STREAK_DAYS, 10, false, false),
            AchievementDefinition("streak_21", "Twenty-One Day Ritual", "Maintain a 21-day active streak", "🌿", AchievementRarity.UNCOMMON, 260, 130, AchievementConditionType.STREAK_DAYS, 21, false, false),
            AchievementDefinition("streak_45", "Forty-Five Day Flame", "Maintain a 45-day active streak", "🔆", AchievementRarity.RARE, 500, 250, AchievementConditionType.STREAK_DAYS, 45, false, false),
            AchievementDefinition("streak_60", "Two-Month Beacon", "Maintain a 60-day active streak", "🗼", AchievementRarity.RARE, 600, 300, AchievementConditionType.STREAK_DAYS, 60, false, false),
            AchievementDefinition("streak_120", "Four-Month Blaze", "Maintain a 120-day active streak", "🌋", AchievementRarity.EPIC, 850, 425, AchievementConditionType.STREAK_DAYS, 120, false, false),
            AchievementDefinition("streak_180", "Half-Year Torch", "Maintain a 180-day active streak", "🏟️", AchievementRarity.EPIC, 1000, 500, AchievementConditionType.STREAK_DAYS, 180, false, false),
            AchievementDefinition("streak_270", "Three-Quarter Star", "Maintain a 270-day active streak", "🌠", AchievementRarity.LEGENDARY, 1400, 700, AchievementConditionType.STREAK_DAYS, 270, false, false),
            AchievementDefinition("streak_500", "Five-Hundred Day Phoenix", "Maintain a 500-day active streak", "🦅", AchievementRarity.LEGENDARY, 2400, 1200, AchievementConditionType.STREAK_DAYS, 500, false, false),
            AchievementDefinition("dawn_patrol", "Dawn Patrol", "Log a transaction right around dawn (5am–6am)", "🌅", AchievementRarity.COMMON, 90, 45, AchievementConditionType.TIME_LOGGED, 5, true, false),
            AchievementDefinition("morning_brew", "Morning Brew", "Log a transaction during morning hours (9am–11am)", "☕", AchievementRarity.COMMON, 75, 35, AchievementConditionType.TIME_LOGGED, 9, true, false),
            AchievementDefinition("lunch_ledger", "Lunch Ledger", "Log a transaction during lunch hours (12pm–1pm)", "🥪", AchievementRarity.COMMON, 75, 35, AchievementConditionType.TIME_LOGGED, 12, true, false),
            AchievementDefinition("afternoon_focus", "Afternoon Focus", "Log a transaction in mid-afternoon (2pm–4pm)", "🌤️", AchievementRarity.COMMON, 75, 35, AchievementConditionType.TIME_LOGGED, 14, true, false),
            AchievementDefinition("golden_hour", "Golden Hour Saver", "Log a transaction during golden hour (5pm–6pm)", "🌇", AchievementRarity.UNCOMMON, 110, 55, AchievementConditionType.TIME_LOGGED, 17, true, false),
            AchievementDefinition("twilight_tracker", "Twilight Tracker", "Log a transaction at twilight (7pm–8pm)", "🌆", AchievementRarity.UNCOMMON, 110, 55, AchievementConditionType.TIME_LOGGED, 19, true, false),
            AchievementDefinition("late_evening", "Late Evening Check", "Log a transaction between 9pm and 11pm", "🌙", AchievementRarity.UNCOMMON, 120, 60, AchievementConditionType.TIME_LOGGED, 21, true, false),
            AchievementDefinition("midnight_auditor", "Midnight Auditor", "Log a transaction right at midnight (12am hour)", "🕛", AchievementRarity.RARE, 200, 100, AchievementConditionType.TIME_LOGGED, 0, true, false),
            AchievementDefinition("high_tea_entry", "Afternoon Tea", "Log a transaction in the 3pm hour", "🫖", AchievementRarity.UNCOMMON, 110, 55, AchievementConditionType.TIME_LOGGED, 15, true, false),
            AchievementDefinition("windfall_hundred", "Hundred Windfall", "Log a single income of 100 or more", "💵", AchievementRarity.COMMON, 60, 30, AchievementConditionType.SINGLE_INCOME, 100, true, false),
            AchievementDefinition("windfall_five_hundred", "Bonus Boost", "Log a single income of 500 or more", "🎁", AchievementRarity.UNCOMMON, 130, 65, AchievementConditionType.SINGLE_INCOME, 500, true, false),
            AchievementDefinition("windfall_thousand", "Payday Surge", "Log a single income of 1,000 or more", "💰", AchievementRarity.UNCOMMON, 190, 95, AchievementConditionType.SINGLE_INCOME, 1000, true, false),
            AchievementDefinition("windfall_five_thousand", "Major Payday", "Log a single income of 5,000 or more", "🏦", AchievementRarity.RARE, 320, 160, AchievementConditionType.SINGLE_INCOME, 5000, true, false),
            AchievementDefinition("windfall_ten_thousand", "Jackpot Inflow", "Log a single income of 10,000 or more", "💎", AchievementRarity.EPIC, 550, 275, AchievementConditionType.SINGLE_INCOME, 10000, true, false),
            AchievementDefinition("windfall_twenty_five_k", "Sovereign Windfall", "Log a single income of 25,000 or more", "👑", AchievementRarity.LEGENDARY, 950, 475, AchievementConditionType.SINGLE_INCOME, 25000, true, false),
            AchievementDefinition("notable_outlay_500", "Major Purchase", "Log a single expense of 500 or more", "🛍️", AchievementRarity.COMMON, 75, 35, AchievementConditionType.SINGLE_TRANSACTION, 500, true, false),
            AchievementDefinition("notable_outlay_2500", "Milestone Expense", "Log a single expense of 2,500 or more", "🧾", AchievementRarity.UNCOMMON, 150, 75, AchievementConditionType.SINGLE_TRANSACTION, 2500, true, false),
            AchievementDefinition("notable_outlay_25000", "Titan Outlay", "Log a single expense of 25,000 or more", "🌋", AchievementRarity.EPIC, 450, 225, AchievementConditionType.SINGLE_TRANSACTION, 25000, true, false),
            AchievementDefinition("super_earner_250k", "Quarter-Million Earner", "Record 250,000 in total tracked income", "🌠", AchievementRarity.LEGENDARY, 1500, 750, AchievementConditionType.TOTAL_INCOME_MINOR, 250000, false, false),
            AchievementDefinition("super_earner_500k", "Half-Million Earner", "Record 500,000 in total tracked income", "🏆", AchievementRarity.LEGENDARY, 2200, 1100, AchievementConditionType.TOTAL_INCOME_MINOR, 500000, false, false),
        )
    }

    override fun isoWeekKey(localDate: String): AppResult<String> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        val parsed = runCatching { LocalDate.parse(localDate.trim()) }.getOrNull()
            ?: return AppResult.Failure(AppError.Validation("Enter a valid calendar date (YYYY-MM-DD)."))
        val weekYear = parsed.get(WeekFields.ISO.weekBasedYear())
        val weekNum = parsed.get(WeekFields.ISO.weekOfWeekBasedYear())
        return AppResult.Success(String.format(Locale.US, "%04d-W%02d", weekYear, weekNum))
    }

    override fun allMissions(): AppResult<List<MissionDefinition>> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        return AppResult.Success(MISSION_DEFINITIONS)
    }

    override fun evaluateMissions(
        input: MissionEvaluationInput,
        claimedKeys: List<String>,
    ): AppResult<List<MissionStatus>> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        val cleanDate = runCatching { LocalDate.parse(input.localDate.trim()).toString() }.getOrNull()
            ?: return AppResult.Failure(AppError.Validation("Enter a valid calendar date (YYYY-MM-DD)."))
        val weekKey = (isoWeekKey(cleanDate) as? AppResult.Success)?.data
            ?: return AppResult.Failure(AppError.Validation("Invalid date"))
        val claimedSet = claimedKeys.toHashSet()
        val statuses = MISSION_DEFINITIONS.map { def ->
            val periodKey = when (def.cadence) {
                MissionCadence.INTRO, MissionCadence.CHALLENGE -> "lifetime"
                MissionCadence.DAILY -> cleanDate
                MissionCadence.WEEKLY -> weekKey
            }
            val currentVal = missionProgressValue(def.id, input)
            var claimedCount = 0u
            var firstUnclaimed: Pair<UInt, MissionStep>? = null
            def.steps.forEachIndexed { idx, step ->
                val stepIdx = idx.toUInt()
                val key = "${def.id}:$periodKey:$stepIdx"
                if (key in claimedSet) {
                    claimedCount += 1u
                } else if (firstUnclaimed == null) {
                    firstUnclaimed = stepIdx to step
                }
            }
            val allClaimed = firstUnclaimed == null
            val displayIdx = firstUnclaimed?.first ?: (def.steps.size - 1).toUInt()
            val activeStep = firstUnclaimed?.second ?: def.steps.last()
            val nextClaimIdx = firstUnclaimed?.let { (stepIdx, st) ->
                if (currentVal >= st.target) stepIdx else null
            }
            MissionStatus(
                id = def.id,
                cadence = def.cadence,
                cadenceCode = when (def.cadence) {
                    MissionCadence.INTRO -> "INTRO"
                    MissionCadence.DAILY -> "DAILY"
                    MissionCadence.WEEKLY -> "WEEKLY"
                    MissionCadence.CHALLENGE -> "CHALLENGE"
                },
                title = def.title,
                description = def.description,
                icon = def.icon,
                periodKey = periodKey,
                currentValue = currentVal,
                targetValue = activeStep.target,
                currentStepIndex = displayIdx,
                totalSteps = def.steps.size.toUInt(),
                claimedStepsCount = claimedCount,
                nextClaimStepIndex = nextClaimIdx,
                nextRewardXp = activeStep.xpReward,
                nextRewardCoins = activeStep.coinReward,
                isCompleted = currentVal >= activeStep.target,
                isClaimable = nextClaimIdx != null,
                allStepsClaimed = allClaimed,
            )
        }
        return AppResult.Success(statuses)
    }

    override fun planMissionClaim(
        missionId: String,
        input: MissionEvaluationInput,
        claimedKeys: List<String>,
    ): AppResult<MissionClaimPlan> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        val cleanId = missionId.trim()
        if (cleanId.isEmpty()) return AppResult.Failure(AppError.Validation("Please fill in mission_id."))
        val cleanDate = runCatching { LocalDate.parse(input.localDate.trim()).toString() }.getOrNull()
            ?: return AppResult.Failure(AppError.Validation("Enter a valid calendar date (YYYY-MM-DD)."))
        val weekKey = (isoWeekKey(cleanDate) as AppResult.Success).data
        val def = MISSION_DEFINITIONS.firstOrNull { it.id == cleanId }
            ?: return AppResult.Failure(AppError.Validation("That mission could not be found."))
        val periodKey = when (def.cadence) {
            MissionCadence.INTRO, MissionCadence.CHALLENGE -> "lifetime"
            MissionCadence.DAILY -> cleanDate
            MissionCadence.WEEKLY -> weekKey
        }
        val currentVal = missionProgressValue(def.id, input)
        val claimedSet = claimedKeys.toHashSet()
        var nextIdx: UInt? = null
        var nextStep: MissionStep? = null
        def.steps.forEachIndexed { idx, step ->
            val stepIdx = idx.toUInt()
            val key = "${def.id}:$periodKey:$stepIdx"
            if (nextIdx == null && key !in claimedSet) {
                nextIdx = stepIdx
                nextStep = step
            }
        }
        val stepIndex = nextIdx
            ?: return AppResult.Failure(AppError.FinancialRule("This mission reward step has already been claimed."))
        val step = nextStep!!
        if (currentVal < step.target) {
            return AppResult.Failure(AppError.FinancialRule("Keep going — complete the mission target before claiming its reward."))
        }
        val claimKey = "${def.id}:$periodKey:$stepIndex"
        val cadenceCode = when (def.cadence) {
            MissionCadence.INTRO -> "INTRO"
            MissionCadence.DAILY -> "DAILY"
            MissionCadence.WEEKLY -> "WEEKLY"
            MissionCadence.CHALLENGE -> "CHALLENGE"
        }
        val sourceType = when (def.cadence) {
            MissionCadence.INTRO -> "mission_intro"
            MissionCadence.DAILY -> "mission_daily"
            MissionCadence.WEEKLY -> "mission_weekly"
            MissionCadence.CHALLENGE -> "mission_challenge"
        }
        return AppResult.Success(
            MissionClaimPlan(
                missionId = def.id,
                cadence = def.cadence,
                cadenceCode = cadenceCode,
                periodKey = periodKey,
                stepIndex = stepIndex,
                claimKey = claimKey,
                rewardEvent = RewardEventPlan(
                    kind = "mission_claim",
                    xp = step.xpReward,
                    coins = step.coinReward,
                    sourceType = sourceType,
                    sourceId = def.id,
                    localDate = cleanDate,
                    idempotencyKey = "mission_claim:$claimKey",
                ),
            ),
        )
    }

    override fun allConceptLessons(): AppResult<List<ConceptLessonDefinition>> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        return AppResult.Success(CONCEPT_LESSONS)
    }

    override fun planLessonCompletion(
        lessonId: String,
        selectedOptionIndex: UInt,
        localDate: String,
        completedLessonIds: List<String>,
    ): AppResult<LessonCompletionPlan> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        val cleanId = lessonId.trim()
        if (cleanId.isEmpty()) return AppResult.Failure(AppError.Validation("Please fill in lesson_id."))
        val cleanDate = runCatching { LocalDate.parse(localDate.trim()).toString() }.getOrNull()
            ?: return AppResult.Failure(AppError.Validation("Enter a valid calendar date (YYYY-MM-DD)."))
        val weekKey = (isoWeekKey(cleanDate) as AppResult.Success).data
        val lesson = CONCEPT_LESSONS.firstOrNull { it.id == cleanId }
            ?: return AppResult.Failure(AppError.Validation("That lesson could not be found."))
        if (cleanId in completedLessonIds) {
            return AppResult.Failure(AppError.FinancialRule("You have already completed this lesson and earned its reward."))
        }
        if (selectedOptionIndex != lesson.correctOptionIndex) {
            return AppResult.Failure(AppError.Validation("Not quite right — review the takeaway and try another answer!"))
        }
        return AppResult.Success(
            LessonCompletionPlan(
                lessonId = lesson.id,
                weekKey = weekKey,
                actionKey = "lesson:${lesson.id}",
                rewardEvent = RewardEventPlan(
                    kind = "lesson_completed",
                    xp = lesson.xpReward,
                    coins = lesson.coinReward,
                    sourceType = "lesson",
                    sourceId = lesson.id,
                    localDate = cleanDate,
                    idempotencyKey = "lesson_reward:${lesson.id}",
                ),
            ),
        )
    }

    override fun achievementCategoryLabel(code: String): AppResult<String> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        val label = when (code) {
            "coin_jar_start", "copper_stash", "silver_cushion", "half_k_haven",
            "rainy_day_ready", "emerald_reserve", "golden_harbor", "safety_net_pro",
            "fortress_fund", "quarter_lac_vault", "horizon_fund", "beacon_reserve",
            "centurion_stash", "emerald_crown_vault", "sovereign_reserve", "treasury_apex",
            "deposit_spark", "steady_feeder", "compound_habit", "vault_regular",
            "penny_pincher", "piggy_bank", "nest_egg", "vault_keeper", "wealth_builder",
            -> "Saving"
            "first_checkin", "checkin_three", "checkin_five", "checkin_seven",
            "checkin_fourteen", "checkin_thirty", "checkin_forty_five", "checkin_sixty",
            "checkin_seventy_five", "checkin_ninety", "streak_3", "streak_5", "streak_10",
            "streak_21", "streak_45", "streak_60", "streak_120", "streak_180", "streak_270",
            "streak_500", "week_warrior", "fortnight_focus", "monthly_master",
            "quarterly_champ", "year_legend", "peak_streak_3", "peak_streak_5",
            "peak_streak_10", "peak_streak_21", "peak_streak_45", "peak_streak_60",
            "peak_streak_120", "peak_streak_180", "peak_streak_270", "peak_streak_500",
            "lifetime_claims_10", "lifetime_claims_25", "lifetime_claims_50",
            "lifetime_claims_100", "lifetime_claims_150", "lifetime_claims_200",
            "lifetime_claims_300", "lifetime_claims_365", "lifetime_claims_500",
            "lifetime_claims_730",
            -> "Streaks & Daily"
            "goal_getter", "goal_crusher", "ambitious", "dream_achiever", "goal_planner",
            "goal_trio", "bucket_list_five", "blueprint_ten", "vision_fifteen",
            "goal_architect_25", "double_victory", "hat_trick_saver", "seven_summits",
            "dozen_dreams", "fifteen_finishes", "twenty_triumphs", "twenty_five_wins",
            "fifty_milestones", "top_up_ten", "goal_engine_15", "goal_sprinter_75",
            "hundred_deposits", "deposit_150", "deposit_250", "deposit_350",
            "deposit_500",
            -> "Goals"
            "first_step", "getting_started", "budget_tracker", "money_mindful",
            "accountant_mode", "finance_master", "five_entries", "twenty_five_entries",
            "seventy_five_entries", "one_fifty_entries", "two_fifty_entries",
            "three_fifty_entries", "seven_fifty_entries", "fifteen_hundred_entries",
            "two_thousand_entries", "two_five_hundred_entries", "first_paycheck",
            "five_incomes", "fifteen_incomes", "thirty_incomes", "fifty_incomes",
            "hundred_incomes", "two_fifty_incomes", "ten_expenses", "twenty_five_expenses",
            "fifty_expenses", "hundred_expenses", "two_fifty_expenses",
            "five_hundred_expenses", "income_1k", "income_10k", "income_50k",
            "income_100k", "expense_10k_logged", "two_day_rhythm", "three_day_cadence",
            "five_day_focus", "full_week_ledger", "ten_day_habit", "two_week_keeper",
            "three_week_builder", "month_of_clarity", "forty_five_steady",
            "two_month_anchor", "seventy_five_pulse", "quarter_year_chronicler",
            "four_month_flow", "five_month_craft", "half_year_historian",
            "eight_month_anchor", "three_hundred_days", "solar_year_ledger",
            "five_hundred_days", "two_year_chronicler", "millennium_days",
            "balanced_flow_pair", "super_earner_250k", "super_earner_500k",
            -> "Transactions & Consistency"
            "first_categorized", "dual_lens", "triple_lens", "five_pillars",
            "full_spectrum", "custom_cat_1", "custom_cat_2", "custom_cat_3",
            "custom_cat_4", "custom_cat_6", "custom_cat_8", "custom_cat_10",
            "custom_cat_12", "custom_cat_17", "custom_cat_22", "cat_used_4",
            "cat_used_6", "cat_used_7", "cat_used_9", "cat_used_10", "cat_used_12",
            "cat_used_14", "cat_used_16", "cat_used_18", "cat_used_20",
            "first_budget", "under_budget", "frugal_master", "budget_trio",
            "budget_five", "budget_ten", "under_budget_2", "under_budget_3",
            "under_budget_12", "under_budget_24", "expense_1k_tracked",
            "expense_5k_tracked", "expense_50k_tracked", "expense_100k_tracked",
            "income_5k_tracked", "income_25k_tracked",
            -> "Organization & Planning"
            "level_2", "level_5", "rising_star", "level_15", "level_20",
            "skilled_saver", "level_30", "level_40", "veteran", "level_60",
            "level_75", "level_80", "level_90", "century_club", "level_125",
            "level_150", "level_200", "level_250", "level_300", "level_400",
            "level_500", "level_600", "level_750", "level_850", "level_950",
            "level_1000", "coins_250", "coins_1000", "coins_2500", "coins_5000",
            "coins_10000", "coins_25000", "coins_50000",
            -> "Levels & Treasury"
            else -> "Secrets & Moments"
        }
        return AppResult.Success(label)
    }

    override fun allCollections(): AppResult<List<AchievementCollectionDefinition>> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        return AppResult.Success(COLLECTIONS)
    }

    override fun allCollectibles(): AppResult<List<CollectibleDefinition>> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        return AppResult.Success(COLLECTIBLES)
    }

    override fun evaluateCollectibles(
        unlockedBadgeCodes: List<String>,
        currentLevel: UInt,
        claimedMissionKeys: List<String>,
        unlockedCollectibleIds: List<String>,
        localDate: String,
    ): AppResult<List<CollectibleUnlockPlan>> {
        if (failCore) return AppResult.Failure(AppError.NativeBridge("missing"))
        val cleanDate = runCatching { LocalDate.parse(localDate.trim()).toString() }.getOrNull()
            ?: return AppResult.Failure(AppError.Validation("Enter a valid calendar date (YYYY-MM-DD)."))
        val badgeSet = unlockedBadgeCodes.toHashSet()
        val missionKeySet = claimedMissionKeys.toHashSet()
        val existingSet = unlockedCollectibleIds.toHashSet()
        val completedCollectionIds = COLLECTIONS
            .filter { col -> col.memberCodes.all { it in badgeSet } }
            .map { it.id }
            .toHashSet()

        val plans = COLLECTIBLES.mapNotNull { item ->
            if (item.id in existingSet) return@mapNotNull null
            val satisfied = when (item.sourceType) {
                CollectibleSourceType.COLLECTION -> item.sourceId in completedCollectionIds
                CollectibleSourceType.LEVEL -> (item.sourceId.toUIntOrNull() ?: UInt.MAX_VALUE) <= currentLevel
                CollectibleSourceType.MISSION_CHALLENGE -> item.sourceId in missionKeySet
                CollectibleSourceType.ACHIEVEMENT -> item.sourceId in badgeSet
            }
            if (!satisfied) return@mapNotNull null
            CollectibleUnlockPlan(
                collectible = item,
                rewardEvent = RewardEventPlan(
                    kind = "collectible_unlocked",
                    xp = item.xpReward,
                    coins = item.coinReward,
                    sourceType = item.sourceTypeCode,
                    sourceId = item.id,
                    localDate = cleanDate,
                    idempotencyKey = "collectible:${item.id}",
                ),
            )
        }
        return AppResult.Success(plans)
    }

    private fun missionProgressValue(missionId: String, input: MissionEvaluationInput): ULong = when (missionId) {
        "intro_first_entry" -> input.transactionsCount
        "intro_first_goal" -> input.goalsCreated
        "intro_first_lesson" -> input.lessonsCompletedLifetime
        "daily_log_entry" -> input.transactionsToday
        "daily_organize_txns" -> input.organizedTransactionsToday
        "daily_review_goal" -> input.goalsReviewedToday + input.goalContributionsToday
        "weekly_checkins_3" -> input.dailyClaimsWeek
        "weekly_goal_boosts_2" -> input.goalContributionsWeek
        "weekly_log_txns_5" -> input.transactionsWeek
        "challenge_ledger_master" -> input.transactionsCount
        "challenge_goal_builder" -> input.goalContributionsLifetime
        "challenge_organizer" -> input.organizedTransactionsLifetime
        "challenge_wisdom_seeker" -> input.lessonsCompletedLifetime
        "challenge_daily_devotion" -> input.dailyClaimsLifetime
        else -> 0uL
    }

    private val MISSION_DEFINITIONS = listOf(
            MissionDefinition("intro_first_entry", MissionCadence.INTRO, "First Ledger Entry", "Log your very first income or expense transaction", "📝", listOf(MissionStep(1uL, 40L, 25L))),
            MissionDefinition("intro_first_goal", MissionCadence.INTRO, "Set Your First Goal", "Create a savings goal to give your money clear direction", "🎯", listOf(MissionStep(1uL, 50L, 30L))),
            MissionDefinition("intro_first_lesson", MissionCadence.INTRO, "First Money Lesson", "Complete one short financial concept lesson and quiz", "📘", listOf(MissionStep(1uL, 45L, 25L))),
            MissionDefinition("daily_log_entry", MissionCadence.DAILY, "Daily Money Note", "Log at least 1 transaction today", "✍️", listOf(MissionStep(1uL, 30L, 15L))),
            MissionDefinition("daily_organize_txns", MissionCadence.DAILY, "Tidy Categories", "Categorize 2 transactions with specific categories today", "🏷️", listOf(MissionStep(2uL, 40L, 20L))),
            MissionDefinition("daily_review_goal", MissionCadence.DAILY, "Goal Check-In", "Review a savings goal detail page or add a contribution today", "🔍", listOf(MissionStep(1uL, 35L, 20L))),
            MissionDefinition("weekly_checkins_3", MissionCadence.WEEKLY, "Steady Check-In Week", "Complete 3 daily check-ins during this ISO week", "📅", listOf(MissionStep(3uL, 110L, 60L))),
            MissionDefinition("weekly_goal_boosts_2", MissionCadence.WEEKLY, "Weekly Savings Boost", "Make 2 goal contributions during this ISO week", "🌱", listOf(MissionStep(2uL, 130L, 70L))),
            MissionDefinition("weekly_log_txns_5", MissionCadence.WEEKLY, "Weekly Ledger Rhythm", "Log 5 transactions during this ISO week", "📊", listOf(MissionStep(5uL, 120L, 65L))),
            MissionDefinition(
                "challenge_ledger_master",
                MissionCadence.CHALLENGE,
                "Ledger Chronicler",
                "Build lasting clarity across 10, 50, 150, and 500 transactions",
                "📚",
                listOf(
                    MissionStep(10uL, 120L, 60L),
                    MissionStep(50uL, 300L, 150L),
                    MissionStep(150uL, 600L, 300L),
                    MissionStep(500uL, 1200L, 600L),
                ),
            ),
            MissionDefinition(
                "challenge_goal_builder",
                MissionCadence.CHALLENGE,
                "Vault Builder",
                "Grow your dreams through 3, 10, 25, and 50 goal contributions",
                "🏦",
                listOf(
                    MissionStep(3uL, 100L, 50L),
                    MissionStep(10uL, 250L, 125L),
                    MissionStep(25uL, 500L, 250L),
                    MissionStep(50uL, 900L, 450L),
                ),
            ),
            MissionDefinition(
                "challenge_organizer",
                MissionCadence.CHALLENGE,
                "Clarity Keeper",
                "Categorize 5, 20, 50, and 100 transactions cleanly",
                "🗂️",
                listOf(
                    MissionStep(5uL, 90L, 45L),
                    MissionStep(20uL, 220L, 110L),
                    MissionStep(50uL, 420L, 210L),
                    MissionStep(100uL, 800L, 400L),
                ),
            ),
            MissionDefinition(
                "challenge_wisdom_seeker",
                MissionCadence.CHALLENGE,
                "Money Scholar",
                "Master 1, 3, and all 6 financial concept lessons",
                "🎓",
                listOf(
                    MissionStep(1uL, 60L, 30L),
                    MissionStep(3uL, 180L, 90L),
                    MissionStep(6uL, 450L, 250L),
                ),
            ),
            MissionDefinition(
                "challenge_daily_devotion",
                MissionCadence.CHALLENGE,
                "Unbroken Rhythm",
                "Complete 7, 30, 90, and 180 total check-ins at your own pace",
                "🕯️",
                listOf(
                    MissionStep(7uL, 150L, 75L),
                    MissionStep(30uL, 400L, 200L),
                    MissionStep(90uL, 850L, 425L),
                    MissionStep(180uL, 1600L, 800L),
                ),
            ),
        )

        private val CONCEPT_LESSONS = listOf(
            ConceptLessonDefinition(
                id = "lesson_50_30_20",
                title = "The 50 / 30 / 20 Framework",
                topic = "Budgeting",
                summary = "Divide after-tax income into 50% essentials (housing, groceries, utilities), 30% flexible lifestyle choices, and 20% savings or debt repayment so priorities stay balanced.",
                keyTakeaway = "Give every dollar a clear job before spending so saving is automatic rather than an afterthought.",
                quizQuestion = "In the classic 50 / 30 / 20 guideline, what share of net income is targeted toward savings and future goals?",
                options = listOf("5% — only spare change", "20% — dedicated savings & debt paydown", "70% — all discretionary cash"),
                correctOptionIndex = 1u,
                xpReward = 60L,
                coinReward = 30L,
            ),
            ConceptLessonDefinition(
                id = "lesson_emergency_fund",
                title = "Your Safety Net Buffer",
                topic = "Saving",
                summary = "An emergency fund sits in accessible savings reserved strictly for surprises like medical bills, urgent repairs, or sudden income gaps—keeping your long-term goals safe from derailment.",
                keyTakeaway = "Start with a modest 1-month essentials target, then steadily grow toward 3–6 months.",
                quizQuestion = "What is the primary purpose of an emergency fund?",
                options = listOf(
                    "Funding impulse weekend shopping",
                    "Covering unexpected essential expenses without taking on high-cost debt",
                    "Locking money where you cannot access it for 30 years",
                ),
                correctOptionIndex = 1u,
                xpReward = 70L,
                coinReward = 35L,
            ),
            ConceptLessonDefinition(
                id = "lesson_pay_yourself_first",
                title = "Pay Yourself First",
                topic = "Habits",
                summary = "Instead of saving whatever happens to be left at month-end, move your planned goal contribution as soon as income arrives and budget calmly from the remainder.",
                keyTakeaway = "Even small payday transfers compound reliably when done first rather than last.",
                quizQuestion = "When does 'Pay Yourself First' move money toward your savings goals?",
                options = listOf(
                    "Right after income arrives, before discretionary spending",
                    "Only on the last day of the year",
                    "Only after buying all non-essential wants",
                ),
                correctOptionIndex = 0u,
                xpReward = 65L,
                coinReward = 35L,
            ),
            ConceptLessonDefinition(
                id = "lesson_needs_vs_wants",
                title = "Needs vs. Wants Audit",
                topic = "Clarity",
                summary = "Distinguishing essential baseline expenses from optional lifestyle upgrades reveals where small weekly adjustments unlock major goal momentum without feeling deprived.",
                keyTakeaway = "Tagging transactions accurately turns vague guesswork into clear monthly choices.",
                quizQuestion = "Which expense is typically a flexible want rather than a baseline need?",
                options = listOf(
                    "Essential utilities like electricity and water",
                    "Streaming subscriptions and dining delivery upgrades",
                    "Required basic groceries",
                ),
                correctOptionIndex = 1u,
                xpReward = 60L,
                coinReward = 30L,
            ),
            ConceptLessonDefinition(
                id = "lesson_sinking_funds",
                title = "Sinking Funds for Planned Costs",
                topic = "Planning",
                summary = "Predictable annual or seasonal expenses—like car maintenance, travel, gifts, or renewals—aren't emergencies. Setting aside small monthly amounts inside dedicated goals smooths out spikes.",
                keyTakeaway = "Break big upcoming bills into calm monthly mini-targets inside Lucy goals.",
                quizQuestion = "How does a sinking fund prevent budget surprises?",
                options = listOf(
                    "It ignores annual bills until the due date",
                    "It sets aside small regular amounts ahead of known future expenses",
                    "It borrows from next month's rent",
                ),
                correctOptionIndex = 1u,
                xpReward = 75L,
                coinReward = 40L,
            ),
            ConceptLessonDefinition(
                id = "lesson_compound_growth",
                title = "Small Consistent Gains",
                topic = "Long-Term",
                summary = "Consistency beats occasional bursts. Steady contributions build momentum over time, and interest earned on previous interest creates a snowball effect on long-term wealth.",
                keyTakeaway = "Taking breaks is okay—returning to steady habits creates lasting compound progress.",
                quizQuestion = "What drives compounding over multiple years?",
                options = listOf(
                    "Skipping every month except one big guess",
                    "Consistent contributions plus returns earned on prior accumulated returns",
                    "Resetting all progress whenever a single day is missed",
                ),
                correctOptionIndex = 1u,
                xpReward = 80L,
                coinReward = 45L,
            ),
        )

        private val COLLECTIONS = listOf(
            AchievementCollectionDefinition("col_starter_essentials", "Starter Essentials", "Take your first steps across logging, saving, goals, and categories.", "🧭", "Saving", listOf("first_step", "first_checkin", "goal_getter", "deposit_spark", "first_categorized"), "col_starter_compass", 50L, 25L),
            AchievementCollectionDefinition("col_steady_saver", "Steady Saver", "Grow your active goal reserves from your very first coin jar to a full nest egg.", "🏦", "Saving", listOf("coin_jar_start", "penny_pincher", "piggy_bank", "nest_egg"), "col_steady_vault_key", 120L, 60L),
            AchievementCollectionDefinition("col_streak_keeper", "Streak Keeper", "Show up gently and consistently from 3 days to a full month milestone.", "🔥", "Streaks & Daily", listOf("streak_3", "week_warrior", "fortnight_focus", "monthly_master"), "col_streak_hourglass", 200L, 100L),
            AchievementCollectionDefinition("col_goal_finisher", "Goal Finisher", "Turn savings intentions into completed milestones again and again.", "🏆", "Goals", listOf("goal_crusher", "double_victory", "hat_trick_saver", "ambitious"), "col_finisher_seal", 220L, 110L),
            AchievementCollectionDefinition("col_ledger_analyst", "Ledger Analyst", "Capture clear financial records from 10 to 100 transactions.", "📊", "Transactions & Consistency", listOf("getting_started", "twenty_five_entries", "budget_tracker", "money_mindful"), "col_ledger_quill", 180L, 90L),
            AchievementCollectionDefinition("col_organized_budgeter", "Organized Budgeter", "Bring crisp clarity to your cashflow with diverse spending and income categories.", "🏷️", "Organization & Planning", listOf("dual_lens", "triple_lens", "five_pillars", "full_spectrum"), "col_clarity_prism", 140L, 70L),
            AchievementCollectionDefinition("col_rising_explorer", "Rising Explorer", "Ascend through Lucy's foundational experience tiers up to Level 25.", "⭐", "Levels & Treasury", listOf("level_2", "level_5", "rising_star", "skilled_saver"), "col_rising_compass", 200L, 100L),
            AchievementCollectionDefinition("col_secret_hunter", "Secret Hunter", "Uncover hidden time-of-day and resilience achievements off the beaten path.", "🏮", "Secrets & Moments", listOf("early_bird", "night_owl", "midnight_auditor", "comeback_kid"), "col_secret_lantern", 300L, 150L),
        )

        private val COLLECTIBLES = listOf(
            CollectibleDefinition("col_starter_compass", "Starter Brass Compass", "Unlocked by completing the Starter Essentials collection.", "🧭", CollectibleRarity.COMMON, CollectibleSourceType.COLLECTION, "collection", "col_starter_essentials", "col_starter_essentials", "Every lasting savings journey starts with a simple sense of direction.", 50L, 25L, null, "world_town_square", "Town Square Guildhall"),
            CollectibleDefinition("col_steady_vault_key", "Brass Vault Key", "Unlocked by completing the Steady Saver collection.", "🗝️", CollectibleRarity.UNCOMMON, CollectibleSourceType.COLLECTION, "collection", "col_steady_saver", "col_steady_saver", "A heavy heirloom key forged as your reserve grows from coins to safety.", 120L, 60L, null, "world_savings_harbor", "Savings Harbor"),
            CollectibleDefinition("col_streak_hourglass", "Ember Hourglass", "Unlocked by completing the Streak Keeper collection.", "⏳", CollectibleRarity.RARE, CollectibleSourceType.COLLECTION, "collection", "col_streak_keeper", "col_streak_keeper", "Marks calm, patient momentum—always ready to turn again when you return.", 200L, 100L, null, null, null),
            CollectibleDefinition("col_finisher_seal", "Dream Finisher Seal", "Unlocked by completing the Goal Finisher collection.", "🏅", CollectibleRarity.RARE, CollectibleSourceType.COLLECTION, "collection", "col_goal_finisher", "col_goal_finisher", "Stamped onto plans that crossed all the way from wish to accomplished reality.", 220L, 110L, null, "world_dream_pavilion", "Dream Pavilion"),
            CollectibleDefinition("col_ledger_quill", "Archivist Quill", "Unlocked by completing the Ledger Analyst collection.", "🪶", CollectibleRarity.RARE, CollectibleSourceType.COLLECTION, "collection", "col_ledger_analyst", "col_ledger_analyst", "Kept crisp through a hundred real-world entries recorded cleanly.", 180L, 90L, null, "world_ledger_hall", "Archivist Ledger Hall"),
            CollectibleDefinition("col_clarity_prism", "Clarity Prism", "Unlocked by completing the Organized Budgeter collection.", "🔮", CollectibleRarity.UNCOMMON, CollectibleSourceType.COLLECTION, "collection", "col_organized_budgeter", "col_organized_budgeter", "Splits daily spending into clear, honest beams of insight.", 140L, 70L, null, null, null),
            CollectibleDefinition("col_rising_compass", "Explorer's Medallion", "Unlocked by completing the Rising Explorer collection.", "🪙", CollectibleRarity.RARE, CollectibleSourceType.COLLECTION, "collection", "col_rising_explorer", "col_rising_explorer", "Awards Lucy's Mint & Silver Explorer Medallion in the Wardrobe!", 200L, 100L, "acc_explorer_medallion", "world_observatory", "Horizon Observatory"),
            CollectibleDefinition("col_secret_lantern", "Lantern of Secrets", "Unlocked by completing the Secret Hunter collection.", "🏮", CollectibleRarity.EPIC, CollectibleSourceType.COLLECTION, "collection", "col_secret_hunter", "col_secret_hunter", "Unlocks the Golden Observatory night backdrop in Lucy's Wardrobe.", 300L, 150L, "env_observatory_sky", "world_hidden_atelier", "Secret Atelier"),
            CollectibleDefinition("lvl_15_badge_crest", "Momentum Crest", "Earned upon reaching Experience Level 15.", "🔰", CollectibleRarity.UNCOMMON, CollectibleSourceType.LEVEL, "level", "15", null, "Worn by savers whose small habits have settled into real confidence.", 100L, 50L, null, null, null),
            CollectibleDefinition("lvl_50_veteran_medal", "Veteran Laurel Seal", "Earned upon reaching Experience Level 50.", "🎖️", CollectibleRarity.RARE, CollectibleSourceType.LEVEL, "level", "50", null, "Fifty tiers of thoughtful tracking, steady saving, and resilient choices.", 350L, 175L, null, null, null),
            CollectibleDefinition("lvl_100_century_crown", "Century Vault Emblem", "Earned upon ascending to Experience Level 100.", "🏛️", CollectibleRarity.EPIC, CollectibleSourceType.LEVEL, "level", "100", null, "Grants founding access to the Century Vault district in Lucy World.", 750L, 375L, null, "world_golden_vault", "Century Vault"),
            CollectibleDefinition("col_ledger_tome", "Grand Chronicler Tome", "Complete every tier of the Ledger Chronicler challenge (500 transactions).", "📕", CollectibleRarity.EPIC, CollectibleSourceType.MISSION_CHALLENGE, "mission_challenge", "challenge_ledger_master:lifetime:3", null, "Bound from five hundred honest ledger notes written over time.", 500L, 250L, null, null, null),
            CollectibleDefinition("col_wisdom_scroll", "Money Scholar's Scroll", "Master all 6 financial concept lessons in the Money Scholar challenge.", "📜", CollectibleRarity.RARE, CollectibleSourceType.MISSION_CHALLENGE, "mission_challenge", "challenge_wisdom_seeker:lifetime:2", null, "Unlocks the Sapphire Scholar Beret for Lucy's wardrobe!", 250L, 125L, "hat_scholar_beret", "world_scholar_study", "Scholar's Study"),
            CollectibleDefinition("col_year_legend_trophy", "Sovereign Solar Trophy", "Unlock the Year-Round Legend achievement (365-day streak milestone).", "☀️", CollectibleRarity.LEGENDARY, CollectibleSourceType.ACHIEVEMENT, "achievement", "year_legend", null, "Unlocks the Sovereign Ember Hoodie outfit and the Solar Summit monument.", 800L, 400L, "outfit_sovereign_ember", "world_solar_summit", "Solar Summit"),
        )
}
