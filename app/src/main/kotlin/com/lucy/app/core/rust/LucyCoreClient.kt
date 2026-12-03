package com.lucy.app.core.rust

import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import uniffi.lucy_core.AchievementCollectionDefinition
import uniffi.lucy_core.AchievementDefinition
import uniffi.lucy_core.AchievementUnlockPlan
import uniffi.lucy_core.CategoryTotal
import uniffi.lucy_core.CoinBalanceSummary
import uniffi.lucy_core.CoinPurchasePlan
import uniffi.lucy_core.CollectibleDefinition
import uniffi.lucy_core.CollectibleUnlockPlan
import uniffi.lucy_core.ConceptLessonDefinition
import uniffi.lucy_core.CurrencyConversionResult
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.DailyClaimPlan
import uniffi.lucy_core.DailySummary
import uniffi.lucy_core.FinancialOverview
import uniffi.lucy_core.GoalEntry
import uniffi.lucy_core.GoalMilestonePlan
import uniffi.lucy_core.GoalMilestoneState
import uniffi.lucy_core.GoalMutationPlan
import uniffi.lucy_core.GoalState
import uniffi.lucy_core.GoalSummary
import uniffi.lucy_core.GoalWithEntries
import uniffi.lucy_core.LessonCompletionPlan
import uniffi.lucy_core.LevelInfo
import uniffi.lucy_core.LucyException
import uniffi.lucy_core.MissionClaimPlan
import uniffi.lucy_core.MissionDefinition
import uniffi.lucy_core.MissionEvaluationInput
import uniffi.lucy_core.MissionStatus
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
import uniffi.lucy_core.ffiAchievementCategoryLabel
import uniffi.lucy_core.ffiAddDays
import uniffi.lucy_core.ffiAggregateByCategory
import uniffi.lucy_core.ffiAggregateByDay
import uniffi.lucy_core.ffiAllAchievements
import uniffi.lucy_core.ffiAllCollectibles
import uniffi.lucy_core.ffiAllCollections
import uniffi.lucy_core.ffiAllConceptLessons
import uniffi.lucy_core.ffiAllMissions
import uniffi.lucy_core.ffiCalculateFinancialOverview
import uniffi.lucy_core.ffiCalculateTransactionTotals
import uniffi.lucy_core.ffiCheckedAdd
import uniffi.lucy_core.ffiCheckedSub
import uniffi.lucy_core.ffiConvertMoney
import uniffi.lucy_core.ffiCurrencyExponent
import uniffi.lucy_core.ffiDaysBetween
import uniffi.lucy_core.ffiDeriveCrossRate
import uniffi.lucy_core.ffiEvaluateAchievements
import uniffi.lucy_core.ffiEvaluateCollectibles
import uniffi.lucy_core.ffiEvaluateGoalMilestones
import uniffi.lucy_core.ffiEvaluateMissions
import uniffi.lucy_core.ffiEvaluateStreak
import uniffi.lucy_core.ffiFormatPlainDecimal
import uniffi.lucy_core.ffiGoalMilestoneThresholds
import uniffi.lucy_core.ffiIsoWeekKey
import uniffi.lucy_core.ffiLevelInfo
import uniffi.lucy_core.ffiParseMoney
import uniffi.lucy_core.ffiParsePositiveMoney
import uniffi.lucy_core.ffiPlanCoinPurchase
import uniffi.lucy_core.ffiPlanContribution
import uniffi.lucy_core.ffiPlanDailyClaim
import uniffi.lucy_core.ffiPlanDeleteEntry
import uniffi.lucy_core.ffiPlanEditEntry
import uniffi.lucy_core.ffiPlanGoalCompletionReward
import uniffi.lucy_core.ffiPlanGoalContributionReward
import uniffi.lucy_core.ffiPlanGoalMilestoneReward
import uniffi.lucy_core.ffiPlanLessonCompletion
import uniffi.lucy_core.ffiPlanLevelUpRewards
import uniffi.lucy_core.ffiPlanMissionClaim
import uniffi.lucy_core.ffiPlanOnboardingBonus
import uniffi.lucy_core.ffiPlanTransactionReward
import uniffi.lucy_core.ffiPlanWithdrawal
import uniffi.lucy_core.ffiSummarizeCoinLedger
import uniffi.lucy_core.ffiSummarizeGoal
import uniffi.lucy_core.ffiSummarizeOverallSavings
import uniffi.lucy_core.ffiSupportedCurrencies
import uniffi.lucy_core.ffiValidateGoalInputs
import uniffi.lucy_core.ffiValidateTransaction
import uniffi.lucy_core.lucyCoreVersion
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Kotlin boundary facade over the Rust `lucy-core` library.
 * Keeps UniFFI/JNA calls isolated from Compose UI and Room DAOs.
 */
interface LucyCoreClient {
    fun coreVersion(): AppResult<String>
    fun supportedCurrencies(): AppResult<List<CurrencyInfo>>
    fun currencyExponent(code: String): AppResult<Int>
    fun parseMoney(input: String, currencyCode: String): AppResult<Money>
    fun parsePositiveMoney(input: String, currencyCode: String): AppResult<Money>
    fun formatPlainDecimal(money: Money): AppResult<String>
    fun checkedAdd(a: Money, b: Money): AppResult<Money>
    fun checkedSub(a: Money, b: Money): AppResult<Money>
    fun convertMoney(
        amountInput: String,
        fromCurrency: String,
        toCurrency: String,
        rateDecimal: String,
    ): AppResult<CurrencyConversionResult>
    fun deriveCrossRate(
        baseToSourceRate: String,
        baseToTargetRate: String,
    ): AppResult<String>
    fun validateTransaction(draft: TransactionDraft): AppResult<TransactionRecord>
    fun calculateTransactionTotals(
        records: List<TransactionRecord>,
        currency: String,
    ): AppResult<TransactionTotals>

    fun aggregateByCategory(
        records: List<TransactionRecord>,
        kind: TransactionKind,
        currency: String,
    ): AppResult<List<CategoryTotal>>

    fun aggregateByDay(
        records: List<TransactionRecord>,
        currency: String,
    ): AppResult<List<DailySummary>>

    fun validateGoalInputs(
        id: String,
        name: String,
        targetInput: String,
        currency: String,
    ): AppResult<ValidatedGoalInputs>

    fun summarizeGoal(goal: GoalState, entries: List<GoalEntry>): AppResult<GoalSummary>

    fun planContribution(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
        amountInput: String,
        note: String?,
        occurredAtMs: Long,
    ): AppResult<GoalMutationPlan>

    fun planWithdrawal(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
        amountInput: String,
        note: String?,
        occurredAtMs: Long,
    ): AppResult<GoalMutationPlan>

    fun planEditEntry(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
        newAmountInput: String,
        newNote: String?,
    ): AppResult<GoalMutationPlan>

    fun planDeleteEntry(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
    ): AppResult<GoalMutationPlan>

    fun summarizeOverallSavings(
        goals: List<GoalWithEntries>,
        currency: String,
    ): AppResult<OverallSavingsSummary>

    fun calculateFinancialOverview(
        txnTotals: TransactionTotals,
        savings: OverallSavingsSummary,
        model: SavingsModel,
    ): AppResult<FinancialOverview>

    fun levelInfo(totalXp: Long): AppResult<LevelInfo>

    fun allAchievements(): AppResult<List<AchievementDefinition>>

    fun planOnboardingBonus(localDate: String): AppResult<RewardEventPlan>

    fun planTransactionReward(
        txnId: String,
        localDate: String,
        xpEarnedTodayFromTxns: Long,
    ): AppResult<RewardEventPlan?>

    fun planGoalContributionReward(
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
    ): AppResult<List<RewardEventPlan>>

    fun planGoalMilestoneReward(
        goalId: String,
        percent: UByte,
        targetMinor: Long,
        currency: String,
        localDate: String,
        milestoneRewardsToday: UInt,
    ): AppResult<RewardEventPlan>

    fun planGoalCompletionReward(
        goalId: String,
        targetMinor: Long,
        currency: String,
        completedNow: Boolean,
        rewardAlreadyGranted: Boolean,
        localDate: String,
        completionRewardsToday: UInt,
    ): AppResult<RewardEventPlan?>

    fun planLevelUpRewards(
        fromLevel: UInt,
        toLevel: UInt,
        localDate: String,
    ): AppResult<List<RewardEventPlan>>

    fun evaluateStreak(state: StreakState, todayIso: String): AppResult<StreakEvaluation>

    fun planDailyClaim(state: StreakState, todayIso: String): AppResult<DailyClaimPlan>

    fun evaluateAchievements(
        snapshot: StatsSnapshot,
        unlockedCodes: List<String>,
    ): AppResult<List<AchievementUnlockPlan>>

    fun goalMilestoneThresholds(): AppResult<List<UByte>>

    fun evaluateGoalMilestones(
        goal: GoalState,
        entries: List<GoalEntry>,
        existingStates: List<GoalMilestoneState>,
        nowMs: Long,
    ): AppResult<GoalMilestonePlan>

    fun daysBetween(fromIso: String, toIso: String): AppResult<Long>

    fun addDays(isoDate: String, deltaDays: Int): AppResult<String>

    fun summarizeCoinLedger(coinDeltas: List<Long>): AppResult<CoinBalanceSummary>

    fun planCoinPurchase(
        itemId: String,
        priceCoins: Long,
        currentBalance: Long,
        alreadyOwned: Boolean,
        localDate: String,
    ): AppResult<CoinPurchasePlan>

    fun isoWeekKey(localDate: String): AppResult<String>

    fun allMissions(): AppResult<List<MissionDefinition>>

    fun evaluateMissions(
        input: MissionEvaluationInput,
        claimedKeys: List<String>,
    ): AppResult<List<MissionStatus>>

    fun planMissionClaim(
        missionId: String,
        input: MissionEvaluationInput,
        claimedKeys: List<String>,
    ): AppResult<MissionClaimPlan>

    fun allConceptLessons(): AppResult<List<ConceptLessonDefinition>>

    fun planLessonCompletion(
        lessonId: String,
        selectedOptionIndex: UInt,
        localDate: String,
        completedLessonIds: List<String>,
    ): AppResult<LessonCompletionPlan>

    fun achievementCategoryLabel(code: String): AppResult<String>

    fun allCollections(): AppResult<List<AchievementCollectionDefinition>>

    fun allCollectibles(): AppResult<List<CollectibleDefinition>>

    fun evaluateCollectibles(
        unlockedBadgeCodes: List<String>,
        currentLevel: UInt,
        claimedMissionKeys: List<String>,
        unlockedCollectibleIds: List<String>,
        localDate: String,
    ): AppResult<List<CollectibleUnlockPlan>>
}

@Singleton
class NativeLucyCoreClient @Inject constructor() : LucyCoreClient {
    @Volatile
    private var cachedCoreVersion: String? = null

    @Volatile
    private var cachedSupportedCurrencies: List<CurrencyInfo>? = null

    @Volatile
    private var cachedAchievements: List<AchievementDefinition>? = null

    @Volatile
    private var cachedMilestoneThresholds: List<UByte>? = null

    @Volatile
    private var cachedMissions: List<MissionDefinition>? = null

    @Volatile
    private var cachedLessons: List<ConceptLessonDefinition>? = null

    @Volatile
    private var cachedCollections: List<AchievementCollectionDefinition>? = null

    @Volatile
    private var cachedCollectibles: List<CollectibleDefinition>? = null

    override fun coreVersion(): AppResult<String> {
        cachedCoreVersion?.let { return AppResult.Success(it) }
        return guard { lucyCoreVersion() }.also { res ->
            if (res is AppResult.Success) cachedCoreVersion = res.data
        }
    }

    override fun supportedCurrencies(): AppResult<List<CurrencyInfo>> {
        cachedSupportedCurrencies?.let { return AppResult.Success(it) }
        return guard { ffiSupportedCurrencies() }.also { res ->
            if (res is AppResult.Success) cachedSupportedCurrencies = res.data
        }
    }

    override fun currencyExponent(code: String): AppResult<Int> =
        guard { ffiCurrencyExponent(code).toInt() }

    override fun parseMoney(input: String, currencyCode: String): AppResult<Money> =
        guard { ffiParseMoney(input, currencyCode) }

    override fun parsePositiveMoney(input: String, currencyCode: String): AppResult<Money> =
        guard { ffiParsePositiveMoney(input, currencyCode) }

    override fun formatPlainDecimal(money: Money): AppResult<String> =
        guard { ffiFormatPlainDecimal(money) }

    override fun checkedAdd(a: Money, b: Money): AppResult<Money> =
        guard { ffiCheckedAdd(a, b) }

    override fun checkedSub(a: Money, b: Money): AppResult<Money> =
        guard { ffiCheckedSub(a, b) }

    override fun convertMoney(
        amountInput: String,
        fromCurrency: String,
        toCurrency: String,
        rateDecimal: String,
    ): AppResult<CurrencyConversionResult> =
        guard { ffiConvertMoney(amountInput, fromCurrency, toCurrency, rateDecimal) }

    override fun deriveCrossRate(
        baseToSourceRate: String,
        baseToTargetRate: String,
    ): AppResult<String> =
        guard { ffiDeriveCrossRate(baseToSourceRate, baseToTargetRate) }

    override fun validateTransaction(draft: TransactionDraft): AppResult<TransactionRecord> =
        guard { ffiValidateTransaction(draft) }

    override fun calculateTransactionTotals(
        records: List<TransactionRecord>,
        currency: String,
    ): AppResult<TransactionTotals> =
        guard { ffiCalculateTransactionTotals(records, currency) }

    override fun aggregateByCategory(
        records: List<TransactionRecord>,
        kind: TransactionKind,
        currency: String,
    ): AppResult<List<CategoryTotal>> =
        guard { ffiAggregateByCategory(records, kind, currency) }

    override fun aggregateByDay(
        records: List<TransactionRecord>,
        currency: String,
    ): AppResult<List<DailySummary>> =
        guard { ffiAggregateByDay(records, currency) }

    override fun validateGoalInputs(
        id: String,
        name: String,
        targetInput: String,
        currency: String,
    ): AppResult<ValidatedGoalInputs> =
        guard { ffiValidateGoalInputs(id, name, targetInput, currency) }

    override fun summarizeGoal(goal: GoalState, entries: List<GoalEntry>): AppResult<GoalSummary> =
        guard { ffiSummarizeGoal(goal, entries) }

    override fun planContribution(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
        amountInput: String,
        note: String?,
        occurredAtMs: Long,
    ): AppResult<GoalMutationPlan> =
        guard { ffiPlanContribution(goal, entries, entryId, amountInput, note, occurredAtMs) }

    override fun planWithdrawal(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
        amountInput: String,
        note: String?,
        occurredAtMs: Long,
    ): AppResult<GoalMutationPlan> =
        guard { ffiPlanWithdrawal(goal, entries, entryId, amountInput, note, occurredAtMs) }

    override fun planEditEntry(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
        newAmountInput: String,
        newNote: String?,
    ): AppResult<GoalMutationPlan> =
        guard { ffiPlanEditEntry(goal, entries, entryId, newAmountInput, newNote) }

    override fun planDeleteEntry(
        goal: GoalState,
        entries: List<GoalEntry>,
        entryId: String,
    ): AppResult<GoalMutationPlan> =
        guard { ffiPlanDeleteEntry(goal, entries, entryId) }

    override fun summarizeOverallSavings(
        goals: List<GoalWithEntries>,
        currency: String,
    ): AppResult<OverallSavingsSummary> =
        guard { ffiSummarizeOverallSavings(goals, currency) }

    override fun calculateFinancialOverview(
        txnTotals: TransactionTotals,
        savings: OverallSavingsSummary,
        model: SavingsModel,
    ): AppResult<FinancialOverview> =
        guard { ffiCalculateFinancialOverview(txnTotals, savings, model) }

    override fun levelInfo(totalXp: Long): AppResult<LevelInfo> =
        guard { ffiLevelInfo(totalXp) }

    override fun allAchievements(): AppResult<List<AchievementDefinition>> {
        cachedAchievements?.let { return AppResult.Success(it) }
        return guard { ffiAllAchievements() }.also { res ->
            if (res is AppResult.Success) cachedAchievements = res.data
        }
    }

    override fun planOnboardingBonus(localDate: String): AppResult<RewardEventPlan> =
        guard { ffiPlanOnboardingBonus(localDate) }

    override fun planTransactionReward(
        txnId: String,
        localDate: String,
        xpEarnedTodayFromTxns: Long,
    ): AppResult<RewardEventPlan?> =
        guard { ffiPlanTransactionReward(txnId, localDate, xpEarnedTodayFromTxns) }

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
    ): AppResult<List<RewardEventPlan>> = guard {
        ffiPlanGoalContributionReward(
            goalId,
            entryId,
            amountMinor,
            goalTargetMinor,
            currency,
            completedNow,
            rewardAlreadyGranted,
            localDate,
            xpEarnedTodayFromGoalContribs,
            completionRewardsToday,
        )
    }

    override fun planGoalMilestoneReward(
        goalId: String,
        percent: UByte,
        targetMinor: Long,
        currency: String,
        localDate: String,
        milestoneRewardsToday: UInt,
    ): AppResult<RewardEventPlan> = guard {
        ffiPlanGoalMilestoneReward(
            goalId,
            percent,
            targetMinor,
            currency,
            localDate,
            milestoneRewardsToday,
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
    ): AppResult<RewardEventPlan?> = guard {
        ffiPlanGoalCompletionReward(
            goalId,
            targetMinor,
            currency,
            completedNow,
            rewardAlreadyGranted,
            localDate,
            completionRewardsToday,
        )
    }

    override fun planLevelUpRewards(
        fromLevel: UInt,
        toLevel: UInt,
        localDate: String,
    ): AppResult<List<RewardEventPlan>> = guard {
        ffiPlanLevelUpRewards(fromLevel, toLevel, localDate)
    }

    override fun evaluateStreak(state: StreakState, todayIso: String): AppResult<StreakEvaluation> =
        guard { ffiEvaluateStreak(state, todayIso) }

    override fun planDailyClaim(state: StreakState, todayIso: String): AppResult<DailyClaimPlan> =
        guard { ffiPlanDailyClaim(state, todayIso) }

    override fun evaluateAchievements(
        snapshot: StatsSnapshot,
        unlockedCodes: List<String>,
    ): AppResult<List<AchievementUnlockPlan>> =
        guard { ffiEvaluateAchievements(snapshot, unlockedCodes) }

    override fun goalMilestoneThresholds(): AppResult<List<UByte>> {
        cachedMilestoneThresholds?.let { return AppResult.Success(it) }
        return guard { ffiGoalMilestoneThresholds().map { it.toUByte() } }.also { res ->
            if (res is AppResult.Success) cachedMilestoneThresholds = res.data
        }
    }

    override fun evaluateGoalMilestones(
        goal: GoalState,
        entries: List<GoalEntry>,
        existingStates: List<GoalMilestoneState>,
        nowMs: Long,
    ): AppResult<GoalMilestonePlan> =
        guard { ffiEvaluateGoalMilestones(goal, entries, existingStates, nowMs) }

    override fun daysBetween(fromIso: String, toIso: String): AppResult<Long> =
        guard { ffiDaysBetween(fromIso, toIso) }

    override fun addDays(isoDate: String, deltaDays: Int): AppResult<String> =
        guard { ffiAddDays(isoDate, deltaDays) }

    override fun summarizeCoinLedger(coinDeltas: List<Long>): AppResult<CoinBalanceSummary> =
        guard { ffiSummarizeCoinLedger(coinDeltas) }

    override fun planCoinPurchase(
        itemId: String,
        priceCoins: Long,
        currentBalance: Long,
        alreadyOwned: Boolean,
        localDate: String,
    ): AppResult<CoinPurchasePlan> =
        guard { ffiPlanCoinPurchase(itemId, priceCoins, currentBalance, alreadyOwned, localDate) }

    override fun isoWeekKey(localDate: String): AppResult<String> =
        guard { ffiIsoWeekKey(localDate) }

    override fun allMissions(): AppResult<List<MissionDefinition>> {
        cachedMissions?.let { return AppResult.Success(it) }
        return guard { ffiAllMissions() }.also { res ->
            if (res is AppResult.Success) cachedMissions = res.data
        }
    }

    override fun evaluateMissions(
        input: MissionEvaluationInput,
        claimedKeys: List<String>,
    ): AppResult<List<MissionStatus>> =
        guard { ffiEvaluateMissions(input, claimedKeys) }

    override fun planMissionClaim(
        missionId: String,
        input: MissionEvaluationInput,
        claimedKeys: List<String>,
    ): AppResult<MissionClaimPlan> =
        guard { ffiPlanMissionClaim(missionId, input, claimedKeys) }

    override fun allConceptLessons(): AppResult<List<ConceptLessonDefinition>> {
        cachedLessons?.let { return AppResult.Success(it) }
        return guard { ffiAllConceptLessons() }.also { res ->
            if (res is AppResult.Success) cachedLessons = res.data
        }
    }

    override fun planLessonCompletion(
        lessonId: String,
        selectedOptionIndex: UInt,
        localDate: String,
        completedLessonIds: List<String>,
    ): AppResult<LessonCompletionPlan> =
        guard { ffiPlanLessonCompletion(lessonId, selectedOptionIndex, localDate, completedLessonIds) }

    override fun achievementCategoryLabel(code: String): AppResult<String> =
        guard { ffiAchievementCategoryLabel(code) }

    override fun allCollections(): AppResult<List<AchievementCollectionDefinition>> {
        cachedCollections?.let { return AppResult.Success(it) }
        return guard { ffiAllCollections() }.also { res ->
            if (res is AppResult.Success) cachedCollections = res.data
        }
    }

    override fun allCollectibles(): AppResult<List<CollectibleDefinition>> {
        cachedCollectibles?.let { return AppResult.Success(it) }
        return guard { ffiAllCollectibles() }.also { res ->
            if (res is AppResult.Success) cachedCollectibles = res.data
        }
    }

    override fun evaluateCollectibles(
        unlockedBadgeCodes: List<String>,
        currentLevel: UInt,
        claimedMissionKeys: List<String>,
        unlockedCollectibleIds: List<String>,
        localDate: String,
    ): AppResult<List<CollectibleUnlockPlan>> =
        guard {
            ffiEvaluateCollectibles(
                unlockedBadgeCodes,
                currentLevel,
                claimedMissionKeys,
                unlockedCollectibleIds,
                localDate,
            )
        }

    private inline fun <T> guard(block: () -> T): AppResult<T> =
        try {
            AppResult.Success(block())
        } catch (e: LucyException) {
            AppResult.Failure(LucyErrorMapper.toAppError(e))
        } catch (e: UnsatisfiedLinkError) {
            AppResult.Failure(
                AppError.NativeBridge("Financial core library failed to load: ${e.message ?: "missing binary"}"),
            )
        } catch (e: Throwable) {
            AppResult.Failure(
                AppError.Unexpected(e.message ?: "Unexpected error in financial core"),
            )
        }
}

object LucyErrorMapper {
    fun toAppError(error: LucyException): AppError =
        when (error) {
            is LucyException.EmptyField ->
                AppError.Validation("Please fill in ${error.field}.")
            is LucyException.FieldTooLong ->
                AppError.Validation("${error.field} must be at most ${error.maxLen} characters.")
            is LucyException.UnsupportedCurrency ->
                AppError.Validation("Currency ${error.code} is not supported.")
            is LucyException.CurrencyMismatch ->
                AppError.FinancialRule("Currency mismatch: expected ${error.expected}, got ${error.actual}.")
            is LucyException.InvalidMoneyFormat ->
                AppError.Validation("Enter a valid numeric amount.")
            is LucyException.TooManyDecimalPlaces ->
                if (error.maxDecimals.toInt() == 0) {
                    AppError.Validation("${error.currency} does not support decimal places.")
                } else {
                    AppError.Validation("${error.currency} allows at most ${error.maxDecimals} decimal places.")
                }
            is LucyException.NonPositiveAmount ->
                AppError.Validation("Amount must be greater than zero.")
            is LucyException.NegativeAmountNotAllowed ->
                AppError.Validation("Negative amounts are not allowed.")
            is LucyException.AmountOutOfBounds ->
                AppError.Validation("Amount exceeds the maximum supported value.")
            is LucyException.ArithmeticOverflow ->
                AppError.FinancialRule("Calculation exceeded supported numeric range.")
            is LucyException.GoalArchived ->
                AppError.FinancialRule("Archived goals cannot be modified.")
            is LucyException.InvalidTargetAmount ->
                AppError.Validation("Goal target must be greater than zero.")
            is LucyException.InsufficientGoalBalance ->
                AppError.FinancialRule("Insufficient goal balance for this withdrawal.")
            is LucyException.NegativeRunningBalance ->
                AppError.FinancialRule("This change would make the goal balance negative at an earlier entry.")
            is LucyException.EntryNotFound ->
                AppError.FinancialRule("That goal entry could not be found.")
            is LucyException.DuplicateEntryId ->
                AppError.FinancialRule("Duplicate goal entry detected.")
            is LucyException.DuplicateTransactionId ->
                AppError.FinancialRule("Duplicate transaction detected.")
            is LucyException.InvalidLocalDate ->
                AppError.Validation("Enter a valid calendar date (YYYY-MM-DD).")
            is LucyException.InvalidTimezoneId ->
                AppError.Validation("Invalid timezone identifier.")
            is LucyException.InvalidGoalIdMismatch ->
                AppError.FinancialRule("Entry does not belong to the selected goal.")
            is LucyException.AlreadyClaimedToday ->
                AppError.FinancialRule("Daily reward already claimed for ${error.localDate}.")
            is LucyException.ClaimDateBeforeLastClaim ->
                AppError.FinancialRule(
                    "Claim date (${error.attemptedDate}) cannot be earlier than your last claim (${error.lastClaimDate}).",
                )
            is LucyException.InvalidHourOfDay ->
                AppError.Validation("Hour of day must be between 0 and 23.")
            is LucyException.InvalidRewardAmount ->
                AppError.FinancialRule("Reward tally cannot be negative.")
            is LucyException.InvalidExchangeRate ->
                AppError.Validation("Exchange rate '${error.rate}' is not valid.")
            is LucyException.InvalidShopItem ->
                AppError.Validation("This shop item is no longer available.")
            is LucyException.ItemAlreadyOwned ->
                AppError.FinancialRule("You already own this item.")
            is LucyException.InsufficientCoins ->
                AppError.FinancialRule(
                    "Not enough Lucy coins (need ${error.required}, have ${error.available}).",
                )
            is LucyException.InvalidMission ->
                AppError.Validation("That mission could not be found.")
            is LucyException.MissionNotReady ->
                AppError.FinancialRule("Keep going — complete the mission target before claiming its reward.")
            is LucyException.MissionAlreadyClaimed ->
                AppError.FinancialRule("This mission reward step has already been claimed.")
            is LucyException.InvalidLesson ->
                AppError.Validation("That lesson could not be found.")
            is LucyException.LessonAlreadyCompleted ->
                AppError.FinancialRule("You have already completed this lesson and earned its reward.")
            is LucyException.LessonAnswerIncorrect ->
                AppError.Validation("Not quite right — review the takeaway and try another answer!")
            is LucyException.InvalidCollectible ->
                AppError.Validation("That collectible item is not recognized.")
        }
}
