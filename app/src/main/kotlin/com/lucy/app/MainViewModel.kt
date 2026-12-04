package com.lucy.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucy.app.core.analytics.AnalyticsCalculator
import com.lucy.app.core.analytics.AnalyticsPeriod
import com.lucy.app.core.analytics.AnalyticsSnapshot
import com.lucy.app.core.analytics.FinancialCompanionBrief
import com.lucy.app.core.analytics.FinancialCompanionEngine
import com.lucy.app.core.analytics.GoalOrganizer
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.notifications.ReminderScheduler
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.backup.BackupPreview
import com.lucy.app.data.backup.BackupRepository
import com.lucy.app.data.cloud.AuthSessionService
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.EntitlementService
import com.lucy.app.data.cloud.EntitlementState
import com.lucy.app.data.cloud.NoOpAuthSessionService
import com.lucy.app.data.cloud.NoOpEntitlementService
import com.lucy.app.data.cloud.PendingAccountTransition
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.GoalDao
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.RewardLedgerDao
import com.lucy.app.data.local.StreakStateEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.DashboardPreferencesConfig
import com.lucy.app.data.prefs.MascotPreferencesConfig
import com.lucy.app.data.prefs.MotionPreference
import com.lucy.app.data.prefs.NavigationPreferencesConfig
import com.lucy.app.data.prefs.ThemePreferencesConfig
import com.lucy.app.data.prefs.UserCustomTheme
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.prefs.normalizeThemeHexOrNull
import com.lucy.app.data.prefs.resolveNavigationOwnerUid
import com.lucy.app.data.repository.CategoryRepository
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.data.repository.GamificationCelebration
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.GoalRepository
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.data.repository.ShopPurchaseOutcome
import com.lucy.app.data.repository.ShopRepository
import com.lucy.app.data.repository.TransactionRepository
import com.lucy.app.data.repository.toRustEntry
import com.lucy.app.data.repository.toRustState
import com.lucy.app.ui.mascot.MascotCatalog
import com.lucy.app.ui.mascot.MascotProgressionContext
import com.lucy.app.ui.theme.ThemeCatalog
import dagger.hilt.android.lifecycle.HiltViewModel
import com.lucy.app.di.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uniffi.lucy_core.CoinBalanceSummary
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.FinancialOverview
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalWithEntries
import uniffi.lucy_core.LevelInfo
import uniffi.lucy_core.OverallSavingsSummary
import uniffi.lucy_core.SavingsModel
import uniffi.lucy_core.StreakEvaluation
import uniffi.lucy_core.TransactionKind
import uniffi.lucy_core.TransactionTotals
import javax.inject.Inject

data class RecentGoalActivityItem(
    val entry: GoalEntryEntity,
    val goalName: String,
    val goalCurrency: String,
    val goalIcon: String,
    val goalColor: String,
)

sealed interface MainUiState {
    data object Loading : MainUiState

    data class Ready(
        val preferences: UserPreferences,
        val profile: ProfileEntity?,
        val activeCurrency: String,
        val todayIsoDate: String,
        val hourOfDay: Int,
        val timezoneId: String,
        val categories: List<CategoryEntity>,
        val recentTransactions: List<TransactionEntity>,
        val transactionCount: Int,
        val currencyTotals: CurrencyTransactionSummary,
        val financialOverview: FinancialOverview?,
        val goals: List<GoalWithSummary>,
        val upcomingDeadlineGoals: List<GoalWithSummary>,
        val recentGoalEntries: List<RecentGoalActivityItem>,
        val overallSavings: OverallSavingsSummary?,
        val totalXp: Long,
        val totalCoins: Long,
        val levelInfo: LevelInfo? = null,
        val streakEvaluation: StreakEvaluation? = null,
        val supportedCurrencies: List<CurrencyInfo>,
        val coreVersion: String,
        val entitlement: EntitlementState = EntitlementState(),
        val authState: CloudAuthState = CloudAuthState.SignedOut,
        val pendingAccountTransition: PendingAccountTransition? = null,
        val activeNavigationOwnerUid: String? = null,
        val activeNavigationConfig: NavigationPreferencesConfig = NavigationPreferencesConfig.DEFAULT,
        val dashboardAnalytics: AnalyticsSnapshot? = null,
        val activeDashboardOwnerUid: String? = null,
        val activeDashboardConfig: DashboardPreferencesConfig = DashboardPreferencesConfig.DEFAULT,
        val activeThemeOwnerUid: String? = null,
        val activeThemeConfig: ThemePreferencesConfig = ThemePreferencesConfig.DEFAULT,
        val unlockedBadgeCodes: Set<String> = emptySet(),
        val ownedShopItemIds: Set<String> = emptySet(),
        val unlockedCollectibleIds: Set<String> = emptySet(),
        val claimableMissionsCount: Int = 0,
        val featuredMissionSummary: String? = null,
        val activeMascotOwnerUid: String? = null,
        val activeMascotConfig: MascotPreferencesConfig = MascotPreferencesConfig.DEFAULT,
        val companionBrief: FinancialCompanionBrief? = null,
    ) : MainUiState {
        fun effectiveThemeConfig(): ThemePreferencesConfig =
            if (!activeThemeConfig.isDefault() || activeThemeOwnerUid != null) {
                activeThemeConfig
            } else {
                preferences.themeConfigFor(null)
            }

        fun mascotProgressionContext(): MascotProgressionContext = MascotProgressionContext(
            userLevel = levelInfo?.level?.toInt() ?: 1,
            longestStreakDays = streakEvaluation?.longestStreak?.toInt() ?: 0,
            unlockedBadgeCodes = unlockedBadgeCodes,
            ownedShopItemIds = ownedShopItemIds,
            unlockedCollectibleIds = unlockedCollectibleIds,
        )
    }

    data class Error(val error: AppError) : MainUiState
}

private data class CoreLedgerSnapshot(
    val profile: ProfileEntity?,
    val categories: List<CategoryEntity>,
    val recentTransactions: List<TransactionEntity>,
    val transactionCount: Int,
    val windowTransactions: List<TransactionEntity>,
    val distinctCurrencies: List<String>,
    val totals: CurrencyTransactionSummary,
)

private data class GoalsAndRewardsSnapshot(
    val goalsResult: AppResult<List<GoalWithSummary>>,
    val allGoalEntries: List<GoalEntryEntity>,
    val totalXp: Long,
    val coinSummaryResult: AppResult<CoinBalanceSummary>,
    val streakState: StreakStateEntity,
    val unlockedBadgeCodes: Set<String>,
    val ownedShopItemIds: Set<String>,
    val unlockedCollectibleIds: Set<String>,
    val claimableMissionsCount: Int,
    val featuredMissionSummary: String?,
)

private data class HeavyLedgerComputed(
    val profile: ProfileEntity?,
    val activeCurrency: String,
    val todayIsoDate: String,
    val hourOfDay: Int,
    val timezoneId: String,
    val categories: List<CategoryEntity>,
    val recentTransactions: List<TransactionEntity>,
    val transactionCount: Int,
    val currencyTotals: CurrencyTransactionSummary,
    val financialOverview: FinancialOverview?,
    val goals: List<GoalWithSummary>,
    val upcomingDeadlineGoals: List<GoalWithSummary>,
    val recentGoalEntries: List<RecentGoalActivityItem>,
    val overallSavings: OverallSavingsSummary?,
    val totalXp: Long,
    val totalCoins: Long,
    val levelInfo: LevelInfo?,
    val streakEvaluation: StreakEvaluation?,
    val supportedCurrencies: List<CurrencyInfo>,
    val coreVersion: String,
    val dashboardAnalytics: AnalyticsSnapshot?,
    val unlockedBadgeCodes: Set<String>,
    val ownedShopItemIds: Set<String>,
    val unlockedCollectibleIds: Set<String>,
    val claimableMissionsCount: Int,
    val featuredMissionSummary: String?,
    val otherCurrencies: List<String>,
)

private sealed interface HeavyLedgerResult {
    data class Success(val data: HeavyLedgerComputed) : HeavyLedgerResult
    data class Failure(val error: AppError) : HeavyLedgerResult
}

@HiltViewModel
class MainViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val profileRepository: ProfileRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val goalRepository: GoalRepository,
    private val gamificationRepository: GamificationRepository,
    private val shopRepository: ShopRepository,
    private val backupRepository: BackupRepository,
    private val reminderScheduler: ReminderScheduler,
    goalDao: GoalDao,
    rewardLedgerDao: RewardLedgerDao,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
    private val entitlementService: EntitlementService = NoOpEntitlementService,
    private val authSessionService: AuthSessionService = NoOpAuthSessionService,
    @DefaultDispatcher private val computationDispatcher: CoroutineDispatcher,
) : ViewModel() {

    constructor(
        preferencesRepository: UserPreferencesRepository,
        profileRepository: ProfileRepository,
        categoryRepository: CategoryRepository,
        transactionRepository: TransactionRepository,
        goalRepository: GoalRepository,
        gamificationRepository: GamificationRepository,
        shopRepository: ShopRepository,
        backupRepository: BackupRepository,
        reminderScheduler: ReminderScheduler,
        goalDao: GoalDao,
        rewardLedgerDao: RewardLedgerDao,
        lucyCoreClient: LucyCoreClient,
        clockProvider: ClockProvider,
        entitlementService: EntitlementService = NoOpEntitlementService,
        authSessionService: AuthSessionService = NoOpAuthSessionService,
    ) : this(
        preferencesRepository = preferencesRepository,
        profileRepository = profileRepository,
        categoryRepository = categoryRepository,
        transactionRepository = transactionRepository,
        goalRepository = goalRepository,
        gamificationRepository = gamificationRepository,
        shopRepository = shopRepository,
        backupRepository = backupRepository,
        reminderScheduler = reminderScheduler,
        goalDao = goalDao,
        rewardLedgerDao = rewardLedgerDao,
        lucyCoreClient = lucyCoreClient,
        clockProvider = clockProvider,
        entitlementService = entitlementService,
        authSessionService = authSessionService,
        computationDispatcher = Dispatchers.Main.immediate,
    )

    private val coreCheckTick = MutableStateFlow(0)
    private val clockRefreshTick = MutableStateFlow(0)
    private val themeMutationMutex = Mutex()
    private val mascotMutationMutex = Mutex()
    private val shopPurchaseMutex = Mutex()
    private val _showDailyRewardDialog = MutableStateFlow(false)
    val showDailyRewardDialog: StateFlow<Boolean> = _showDailyRewardDialog.asStateFlow()

    private val _isClaimingDailyReward = MutableStateFlow(false)
    val isClaimingDailyReward: StateFlow<Boolean> = _isClaimingDailyReward.asStateFlow()

    private val _dailyClaimError = MutableStateFlow<String?>(null)
    val dailyClaimError: StateFlow<String?> = _dailyClaimError.asStateFlow()

    /**
     * Never auto-triggered on returning users or as an unsolicited Dashboard banner;
     * activated only when explicitly started from onboarding opt-in or Settings "Replay Tutorial".
     */
    private val _tutorialSessionActive = MutableStateFlow(false)
    val tutorialSessionActive: StateFlow<Boolean> = _tutorialSessionActive.asStateFlow()

    val celebrationQueue: StateFlow<List<GamificationCelebration>> =
        gamificationRepository.celebrationQueue

    private val activeCurrencyFlow = profileRepository.observeProfile()
        .map { it?.currency ?: "USD" }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val totalsFlow = activeCurrencyFlow.flatMapLatest { currency ->
        transactionRepository.observeTotalsForCurrency(currency)
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dashboardWindowTxnsFlow = clockRefreshTick
        .map {
            val today = IsoDateValidator.normalizeAndValidate(clockProvider.todayIsoLocalDate())
                ?: "2026-01-01"
            val monthRange = AnalyticsCalculator.computePeriodRange(
                period = AnalyticsPeriod.THIS_MONTH,
                todayIso = today,
                earliestTxnIso = null,
            )
            val prevMonthRange = AnalyticsCalculator.computePreviousPeriodRange(
                period = AnalyticsPeriod.THIS_MONTH,
                currentRange = monthRange,
            )
            val sevenDaysAgo = IsoDateValidator.shiftIsoDate(today, -6) ?: monthRange.startIso
            minOf(prevMonthRange?.startIso ?: monthRange.startIso, sevenDaysAgo)
        }
        .distinctUntilChanged()
        .flatMapLatest { startIso ->
            transactionRepository.observeTransactionsFromDate(startIso)
        }
        .distinctUntilChanged()

    private val ledgerSnapshotFlow = combine(
        profileRepository.observeProfile().distinctUntilChanged(),
        categoryRepository.observeCategories().distinctUntilChanged(),
        combine(
            transactionRepository.observeRecentTransactions(RECENT_TXN_LIMIT).distinctUntilChanged(),
            transactionRepository.observeTransactionCount().distinctUntilChanged(),
            dashboardWindowTxnsFlow,
            transactionRepository.observeDistinctCurrencies().distinctUntilChanged(),
        ) { recent, count, windowTxns, distinctCurrencies ->
            listOf(recent, count, windowTxns, distinctCurrencies)
        },
        totalsFlow,
    ) { profile, categories, txnBundle, totals ->
        @Suppress("UNCHECKED_CAST")
        CoreLedgerSnapshot(
            profile = profile,
            categories = categories,
            recentTransactions = txnBundle[0] as List<TransactionEntity>,
            transactionCount = txnBundle[1] as Int,
            windowTransactions = txnBundle[2] as List<TransactionEntity>,
            distinctCurrencies = txnBundle[3] as List<String>,
            totals = totals,
        )
    }.distinctUntilChanged()

    private val goalsAndRewardsFlow = combine(
        goalRepository.observeGoalsWithSummaries().distinctUntilChanged(),
        goalDao.observeAllEntries().distinctUntilChanged(),
        combine(
            rewardLedgerDao.observeTotalXp().distinctUntilChanged(),
            shopRepository.observeCoinBalanceSummary().distinctUntilChanged(),
        ) { totalXp, coinSummaryRes -> totalXp to coinSummaryRes },
        combine(
            gamificationRepository.observeStreakState().distinctUntilChanged(),
            gamificationRepository.observeMissionStatuses().distinctUntilChanged(),
        ) { streakState, missions -> streakState to missions },
        combine(
            gamificationRepository.observeUnlockedAchievements()
                .map { unlocks -> unlocks.map { it.code }.toSet() }
                .distinctUntilChanged(),
            shopRepository.observeOwnedItemIds().distinctUntilChanged(),
            gamificationRepository.observeUnlockedCollectibleIds().distinctUntilChanged(),
        ) { badgeCodes, ownedShopItemIds, collectibleIds ->
            Triple(badgeCodes, ownedShopItemIds, collectibleIds)
        },
    ) { goalsResult, entries, xpAndCoins, streakAndMissions, unlockTriple ->
        val missions = streakAndMissions.second
        val claimableCount = missions.count { it.isClaimable }
        val nextMission = missions.firstOrNull { it.isClaimable } ?: missions.firstOrNull { !it.allStepsClaimed }
        val missionSummary = when {
            claimableCount > 0 ->
                "$claimableCount mission reward${if (claimableCount == 1) "" else "s"} ready to claim"
            nextMission != null ->
                "${nextMission.icon} ${nextMission.title} · ${nextMission.currentValue}/${nextMission.targetValue}"
            else -> null
        }
        GoalsAndRewardsSnapshot(
            goalsResult = goalsResult,
            allGoalEntries = entries,
            totalXp = xpAndCoins.first,
            coinSummaryResult = xpAndCoins.second,
            streakState = streakAndMissions.first,
            unlockedBadgeCodes = unlockTriple.first,
            ownedShopItemIds = unlockTriple.second,
            unlockedCollectibleIds = unlockTriple.third,
            claimableMissionsCount = claimableCount,
            featuredMissionSummary = missionSummary,
        )
    }.distinctUntilChanged()

    private val coreMetadataFlow = coreCheckTick.map {
        val versionRes = lucyCoreClient.coreVersion()
        if (versionRes is AppResult.Failure) {
            return@map AppResult.Failure(versionRes.error)
        }
        val currenciesRes = lucyCoreClient.supportedCurrencies()
        if (currenciesRes is AppResult.Failure) {
            return@map AppResult.Failure(currenciesRes.error)
        }
        AppResult.Success((versionRes as AppResult.Success).data to (currenciesRes as AppResult.Success).data)
    }.flowOn(computationDispatcher)

    private val heavyLedgerFlow = combine(
        ledgerSnapshotFlow,
        goalsAndRewardsFlow,
        coreMetadataFlow,
        clockRefreshTick,
    ) { ledger, goalsAndRewards, coreMetaRes, _ ->
        val (coreVersion, supportedCurrencies) = when (coreMetaRes) {
            is AppResult.Success -> coreMetaRes.data
            is AppResult.Failure -> return@combine HeavyLedgerResult.Failure(coreMetaRes.error)
        }

        val activeCurrency = ledger.profile?.currency ?: "USD"
        val goals = when (val gRes = goalsAndRewards.goalsResult) {
            is AppResult.Success -> gRes.data
            is AppResult.Failure -> return@combine HeavyLedgerResult.Failure(gRes.error)
        }
        val coinSummary = when (val cRes = goalsAndRewards.coinSummaryResult) {
            is AppResult.Success -> cRes.data
            is AppResult.Failure -> return@combine HeavyLedgerResult.Failure(cRes.error)
        }

        val entriesByGoal = goalsAndRewards.allGoalEntries.groupBy { it.goalId }
        val sameCurrencyGoals = goals
            .filter { it.goal.currency == activeCurrency }
            .map { item ->
                GoalWithEntries(
                    goal = item.goal.toRustState(),
                    entries = entriesByGoal[item.goal.id].orEmpty().map { it.toRustEntry() },
                )
            }
        val overallSavings = when (
            val sumRes = lucyCoreClient.summarizeOverallSavings(sameCurrencyGoals, activeCurrency)
        ) {
            is AppResult.Success -> sumRes.data
            is AppResult.Failure -> null
        }

        val financialOverview = if (overallSavings != null) {
            val txnTotals = TransactionTotals(
                currency = activeCurrency,
                incomeMinor = ledger.totals.incomeMinor,
                expenseMinor = ledger.totals.expenseMinor,
                netBalanceMinor = ledger.totals.netMinor,
                count = ledger.totals.count.coerceAtLeast(0).toUInt(),
            )
            when (
                val overviewRes = lucyCoreClient.calculateFinancialOverview(
                    txnTotals = txnTotals,
                    savings = overallSavings,
                    model = SavingsModel.VIRTUAL_ENVELOPE,
                )
            ) {
                is AppResult.Success -> overviewRes.data
                is AppResult.Failure -> null
            }
        } else {
            null
        }

        val goalsById = goals.associateBy { it.goal.id }
        val recentGoalEntries = goalsAndRewards.allGoalEntries
            .asSequence()
            .filter { it.deletedAtMs == null }
            .sortedByDescending { it.occurredAtMs }
            .mapNotNull { entry ->
                val goal = goalsById[entry.goalId]?.goal ?: return@mapNotNull null
                RecentGoalActivityItem(
                    entry = entry,
                    goalName = goal.name,
                    goalCurrency = goal.currency,
                    goalIcon = goal.icon,
                    goalColor = goal.color,
                )
            }
            .take(3)
            .toList()

        val todayIso = clockProvider.todayIsoLocalDate()
        val timezoneId = clockProvider.timezoneId()
        val upcomingDeadlineGoals = GoalOrganizer.upcomingDeadlineGoals(
            goals = goals,
            todayIsoDate = todayIso,
            limit = 5,
        )
        val levelInfo = (lucyCoreClient.levelInfo(goalsAndRewards.totalXp) as? AppResult.Success)?.data
        val streakEvaluation = (
            lucyCoreClient.evaluateStreak(
                goalsAndRewards.streakState.toRustState(),
                todayIso,
            ) as? AppResult.Success
        )?.data

        val dashboardAnalytics = (
            AnalyticsCalculator.calculate(
                period = AnalyticsPeriod.THIS_MONTH,
                todayIso = todayIso,
                timezoneId = timezoneId,
                activeCurrency = activeCurrency,
                allTransactions = ledger.windowTransactions,
                categories = ledger.categories,
                goals = goals.map { it.goal },
                goalEntries = goalsAndRewards.allGoalEntries,
                lucyCoreClient = lucyCoreClient,
            ) as? AppResult.Success
        )?.data

        HeavyLedgerResult.Success(
            HeavyLedgerComputed(
                profile = ledger.profile,
                activeCurrency = activeCurrency,
                todayIsoDate = todayIso,
                hourOfDay = clockProvider.currentHourOfDay(),
                timezoneId = timezoneId,
                categories = ledger.categories,
                recentTransactions = ledger.recentTransactions,
                transactionCount = ledger.transactionCount,
                currencyTotals = ledger.totals,
                financialOverview = financialOverview,
                goals = goals,
                upcomingDeadlineGoals = upcomingDeadlineGoals,
                recentGoalEntries = recentGoalEntries,
                overallSavings = overallSavings,
                totalXp = goalsAndRewards.totalXp,
                totalCoins = coinSummary.availableBalance,
                levelInfo = levelInfo,
                streakEvaluation = streakEvaluation,
                supportedCurrencies = supportedCurrencies,
                coreVersion = coreVersion,
                dashboardAnalytics = dashboardAnalytics,
                unlockedBadgeCodes = goalsAndRewards.unlockedBadgeCodes,
                ownedShopItemIds = goalsAndRewards.ownedShopItemIds,
                unlockedCollectibleIds = goalsAndRewards.unlockedCollectibleIds,
                claimableMissionsCount = goalsAndRewards.claimableMissionsCount,
                featuredMissionSummary = goalsAndRewards.featuredMissionSummary,
                otherCurrencies = ledger.distinctCurrencies.filter { it != activeCurrency },
            ),
        )
    }.flowOn(computationDispatcher)

    private val cloudStateFlow = combine(
        entitlementService.entitlementState,
        authSessionService.authState,
        authSessionService.pendingAccountTransition,
    ) { entitlement, authState, pendingTransition ->
        Triple(entitlement, authState, pendingTransition)
    }

    val uiState: StateFlow<MainUiState> = combine(
        heavyLedgerFlow,
        preferencesRepository.preferencesFlow.distinctUntilChanged(),
        cloudStateFlow,
    ) { heavyResult, preferences, cloudTuple ->
        when (heavyResult) {
            is HeavyLedgerResult.Failure -> MainUiState.Error(heavyResult.error)
            is HeavyLedgerResult.Success -> {
                val heavy = heavyResult.data
                val (entitlement, authState, pendingAccountTransition) = cloudTuple
                val activeNavOwnerUid = resolveNavigationOwnerUid(
                    authState = authState,
                    pendingAccountTransition = pendingAccountTransition,
                    lastCloudAccountUid = preferences.lastCloudAccountUid,
                )
                val activeNavConfig = preferences.navigationConfigFor(activeNavOwnerUid)
                val activeDashboardConfig = preferences.dashboardConfigFor(activeNavOwnerUid)
                val activeThemeConfig = preferences.themeConfigFor(activeNavOwnerUid)
                val mascotProgression = MascotProgressionContext(
                    userLevel = heavy.levelInfo?.level?.toInt() ?: 1,
                    longestStreakDays = heavy.streakEvaluation?.longestStreak?.toInt() ?: 0,
                    unlockedBadgeCodes = heavy.unlockedBadgeCodes,
                    ownedShopItemIds = heavy.ownedShopItemIds,
                    unlockedCollectibleIds = heavy.unlockedCollectibleIds,
                )
                val activeMascotConfig = MascotCatalog.sanitizeForProgression(
                    config = preferences.mascotConfigFor(activeNavOwnerUid),
                    progression = mascotProgression,
                )

                val displayName = heavy.profile?.displayName?.takeIf { it.isNotBlank() }
                    ?: preferences.preferredName.takeIf { it.isNotBlank() }
                    ?: "Friend"
                val companionBrief = FinancialCompanionEngine.buildBrief(
                    hourOfDay = heavy.hourOfDay,
                    displayName = displayName,
                    todayIsoDate = heavy.todayIsoDate,
                    snapshot = heavy.dashboardAnalytics,
                    goals = heavy.goals,
                    upcomingDeadlineGoals = heavy.upcomingDeadlineGoals,
                    currencies = heavy.supportedCurrencies,
                    otherCurrencies = heavy.otherCurrencies,
                    effectiveStreak = heavy.streakEvaluation?.effectiveCurrentStreak?.toInt() ?: 0,
                )

                MainUiState.Ready(
                    preferences = preferences,
                    profile = heavy.profile,
                    activeCurrency = heavy.activeCurrency,
                    todayIsoDate = heavy.todayIsoDate,
                    hourOfDay = heavy.hourOfDay,
                    timezoneId = heavy.timezoneId,
                    categories = heavy.categories,
                    recentTransactions = heavy.recentTransactions,
                    transactionCount = heavy.transactionCount,
                    currencyTotals = heavy.currencyTotals,
                    financialOverview = heavy.financialOverview,
                    goals = heavy.goals,
                    upcomingDeadlineGoals = heavy.upcomingDeadlineGoals,
                    recentGoalEntries = heavy.recentGoalEntries,
                    overallSavings = heavy.overallSavings,
                    totalXp = heavy.totalXp,
                    totalCoins = heavy.totalCoins,
                    levelInfo = heavy.levelInfo,
                    streakEvaluation = heavy.streakEvaluation,
                    supportedCurrencies = heavy.supportedCurrencies,
                    coreVersion = heavy.coreVersion,
                    entitlement = entitlement,
                    authState = authState,
                    pendingAccountTransition = pendingAccountTransition,
                    activeNavigationOwnerUid = activeNavOwnerUid,
                    activeNavigationConfig = activeNavConfig,
                    dashboardAnalytics = heavy.dashboardAnalytics,
                    activeDashboardOwnerUid = activeNavOwnerUid,
                    activeDashboardConfig = activeDashboardConfig,
                    activeThemeOwnerUid = activeNavOwnerUid,
                    activeThemeConfig = activeThemeConfig,
                    unlockedBadgeCodes = heavy.unlockedBadgeCodes,
                    ownedShopItemIds = heavy.ownedShopItemIds,
                    unlockedCollectibleIds = heavy.unlockedCollectibleIds,
                    claimableMissionsCount = heavy.claimableMissionsCount,
                    featuredMissionSummary = heavy.featuredMissionSummary,
                    activeMascotOwnerUid = activeNavOwnerUid,
                    activeMascotConfig = activeMascotConfig,
                    companionBrief = companionBrief,
                )
            }
        }
    }
        .catch { throwable ->
            emit(
                MainUiState.Error(
                    AppError.Persistence(throwable.message ?: "Unable to open local storage"),
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MainUiState.Loading,
        )

    private suspend fun currentScopedOwnerUid(): String? {
        val lastUid = preferencesRepository.preferencesFlow.first().lastCloudAccountUid
        return resolveNavigationOwnerUid(
            authState = authSessionService.authState.value,
            pendingAccountTransition = authSessionService.pendingAccountTransition.value,
            lastCloudAccountUid = lastUid,
        )
    }

    suspend fun completeOnboarding(
        displayName: String,
        currency: String,
        themeId: String,
    ): AppResult<ProfileEntity> {
        val result = profileRepository.completeOnboarding(displayName, currency, themeId)
        if (result is AppResult.Success) {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                preferencesRepository.updateThemeConfig(ownerUid) { current ->
                    current.withRecordedRecent(result.data.themeId)
                }
            }
        }
        return result
    }

    suspend fun skipOnboarding(
        displayName: String = "",
        currency: String = "USD",
        themeId: String = ThemeCatalog.DEFAULT_THEME_ID,
    ): AppResult<ProfileEntity> {
        val result = profileRepository.skipOnboarding(displayName, currency, themeId)
        if (result is AppResult.Success) {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                preferencesRepository.updateThemeConfig(ownerUid) { current ->
                    current.withRecordedRecent(result.data.themeId)
                }
            }
        }
        return result
    }

    fun setOnboardingStep(step: Int) {
        viewModelScope.launch {
            preferencesRepository.setOnboardingStep(step)
        }
    }

    fun setPreferredName(name: String) {
        viewModelScope.launch {
            preferencesRepository.setPreferredName(name)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        currency: String,
    ): AppResult<ProfileEntity> =
        profileRepository.updateProfile(displayName, currency)

    fun selectTheme(themeId: String) {
        viewModelScope.launch {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                val prefs = preferencesRepository.preferencesFlow.first()
                val currentConfig = prefs.themeConfigFor(ownerUid)
                val spec = ThemeCatalog.findOrDefault(themeId, currentConfig.customThemes)
                val ready = uiState.value as? MainUiState.Ready
                val userLevel = ready?.levelInfo?.level?.toInt() ?: 1
                val isFullUnlock = ready?.entitlement?.isFullUnlock
                    ?: entitlementService.entitlementState.value.isFullUnlock
                if (ThemeCatalog.isThemeUnlocked(spec, userLevel = userLevel, isFullUnlock = isFullUnlock)) {
                    preferencesRepository.updateThemeConfig(ownerUid) { current ->
                        current
                            .withRecordedRecent(spec.id)
                            .copy(
                                customPrimaryHex = null,
                                customAccentHex = null,
                                customBackgroundHex = null,
                                customSurfaceHex = null,
                                colorIntensity = ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY,
                            )
                    }
                    if (ownerUid == null && !spec.id.startsWith("custom-")) {
                        profileRepository.setThemeId(spec.id, syncLegacyPreferences = false)
                    }
                }
            }
        }
    }

    fun previewOnboardingTheme(themeId: String) {
        viewModelScope.launch {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                val prefs = preferencesRepository.preferencesFlow.first()
                val spec = ThemeCatalog.findOrDefault(themeId, prefs.themeConfigFor(ownerUid).customThemes)
                preferencesRepository.updateThemeConfig(ownerUid) { current ->
                    current.withRecordedRecent(spec.id)
                }
            }
        }
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        viewModelScope.launch {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                preferencesRepository.updateThemeConfig(ownerUid) { current ->
                    current.copy(appearanceMode = mode)
                }
            }
        }
    }

    fun setCustomThemeColor(hex: String?) {
        viewModelScope.launch {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                val normalized = normalizeThemeHexOrNull(hex)
                preferencesRepository.updateThemeConfig(ownerUid) { current ->
                    current.copy(customPrimaryHex = normalized)
                }
            }
        }
    }

    fun updateThemeConfig(config: ThemePreferencesConfig) {
        viewModelScope.launch {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                preferencesRepository.saveThemeConfig(ownerUid, config)
                if (ownerUid == null && !config.themeId.startsWith("custom-")) {
                    profileRepository.setThemeId(config.themeId, syncLegacyPreferences = false)
                }
            }
        }
    }

    fun saveCustomTheme(customTheme: UserCustomTheme) {
        viewModelScope.launch {
            themeMutationMutex.withLock {
                val clean = UserCustomTheme.sanitizedOrNull(customTheme) ?: return@withLock
                val ownerUid = currentScopedOwnerUid()
                preferencesRepository.updateThemeConfig(ownerUid) { current ->
                    val remaining = current.customThemes.filterNot { it.id == clean.id }
                    val updatedList = (listOf(clean) + remaining).take(ThemePreferencesConfig.MAX_CUSTOM_THEMES)
                    current
                        .copy(
                            customThemes = updatedList,
                            appearanceMode = if (clean.isDarkDefault) AppearanceMode.DARK else AppearanceMode.LIGHT,
                            customPrimaryHex = null,
                            customAccentHex = null,
                            customBackgroundHex = null,
                            customSurfaceHex = null,
                            colorIntensity = ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY,
                        )
                        .withRecordedRecent(clean.id)
                }
            }
        }
    }

    fun deleteCustomTheme(customThemeId: String) {
        viewModelScope.launch {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                preferencesRepository.updateThemeConfig(ownerUid) { current ->
                    val updatedList = current.customThemes.filterNot { it.id == customThemeId }
                    val updatedFavs = current.favoriteThemeIds - customThemeId
                    val updatedRecents = current.recentThemeIds.filterNot { it == customThemeId }
                    val nextThemeId = if (current.themeId == customThemeId) {
                        ThemePreferencesConfig.DEFAULT_THEME_ID
                    } else {
                        current.themeId
                    }
                    current.copy(
                        themeId = nextThemeId,
                        customThemes = updatedList,
                        favoriteThemeIds = updatedFavs,
                        recentThemeIds = updatedRecents,
                    )
                }
            }
        }
    }

    fun resetThemeToDefault() {
        viewModelScope.launch {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                preferencesRepository.resetThemeConfig(ownerUid)
                if (ownerUid == null) {
                    profileRepository.setThemeId(
                        ThemePreferencesConfig.DEFAULT_THEME_ID,
                        syncLegacyPreferences = false,
                    )
                }
            }
        }
    }

    suspend fun saveNavigationConfig(config: NavigationPreferencesConfig) {
        val lastUid = preferencesRepository.preferencesFlow.first().lastCloudAccountUid
        val ownerUid = resolveNavigationOwnerUid(
            authState = authSessionService.authState.value,
            pendingAccountTransition = authSessionService.pendingAccountTransition.value,
            lastCloudAccountUid = lastUid,
        )
        preferencesRepository.saveNavigationConfig(ownerUid, config)
    }

    suspend fun resetNavigationConfig() {
        val lastUid = preferencesRepository.preferencesFlow.first().lastCloudAccountUid
        val ownerUid = resolveNavigationOwnerUid(
            authState = authSessionService.authState.value,
            pendingAccountTransition = authSessionService.pendingAccountTransition.value,
            lastCloudAccountUid = lastUid,
        )
        preferencesRepository.resetNavigationConfig(ownerUid)
    }

    suspend fun saveDashboardConfig(config: DashboardPreferencesConfig) {
        val lastUid = preferencesRepository.preferencesFlow.first().lastCloudAccountUid
        val ownerUid = resolveNavigationOwnerUid(
            authState = authSessionService.authState.value,
            pendingAccountTransition = authSessionService.pendingAccountTransition.value,
            lastCloudAccountUid = lastUid,
        )
        preferencesRepository.saveDashboardConfig(ownerUid, config)
    }

    suspend fun resetDashboardConfig() {
        val lastUid = preferencesRepository.preferencesFlow.first().lastCloudAccountUid
        val ownerUid = resolveNavigationOwnerUid(
            authState = authSessionService.authState.value,
            pendingAccountTransition = authSessionService.pendingAccountTransition.value,
            lastCloudAccountUid = lastUid,
        )
        preferencesRepository.resetDashboardConfig(ownerUid)
    }

    suspend fun saveMascotConfig(config: MascotPreferencesConfig): AppResult<MascotPreferencesConfig> =
        mascotMutationMutex.withLock {
            val ownerUid = currentScopedOwnerUid()
            val ready = uiState.value as? MainUiState.Ready
            val progression = if (ready != null) {
                ready.mascotProgressionContext()
            } else {
                val totalXp = gamificationRepository.observeTotalXp().first()
                val level = (lucyCoreClient.levelInfo(totalXp) as? AppResult.Success)?.data?.level?.toInt() ?: 1
                val streakEntity = gamificationRepository.observeStreakState().first()
                val eval = (lucyCoreClient.evaluateStreak(
                    streakEntity.toRustState(),
                    clockProvider.todayIsoLocalDate(),
                ) as? AppResult.Success)?.data
                val badges = gamificationRepository.observeUnlockedAchievements().first().map { it.code }.toSet()
                val ownedShop = shopRepository.observeOwnedItemIds().first()
                val collectibles = gamificationRepository.observeUnlockedCollectibleIds().first()
                MascotProgressionContext(
                    userLevel = level,
                    longestStreakDays = eval?.longestStreak?.toInt() ?: streakEntity.longest,
                    unlockedBadgeCodes = badges,
                    ownedShopItemIds = ownedShop,
                    unlockedCollectibleIds = collectibles,
                )
            }
            val normalized = MascotCatalog.normalizeCompatibility(config)
            val lockedItems = MascotCatalog.lockedPreviewItems(normalized, progression)
            if (lockedItems.isNotEmpty()) {
                val firstLocked = lockedItems.first()
                return@withLock AppResult.Failure(
                    AppError.Validation(
                        "${firstLocked.name} is still locked (${firstLocked.unlockRequirement.label()}).",
                    ),
                )
            }
            val safeConfig = MascotCatalog.sanitizeForProgression(normalized, progression)
            preferencesRepository.saveMascotConfig(ownerUid, safeConfig)
            AppResult.Success(safeConfig)
        }

    suspend fun resetMascotConfig(): AppResult<Unit> = mascotMutationMutex.withLock {
        val ownerUid = currentScopedOwnerUid()
        preferencesRepository.resetMascotConfig(ownerUid)
        AppResult.Success(Unit)
    }

    suspend fun purchaseShopItem(itemId: String): AppResult<ShopPurchaseOutcome> =
        shopPurchaseMutex.withLock {
            shopRepository.purchaseItem(itemId)
        }

    suspend fun signInWithEmail(email: String, password: String): AppResult<CloudAuthUser> {
        val res = authSessionService.signIn(email, password)
        if (res is AppResult.Success) {
            entitlementService.refreshEntitlement(forceTokenRefresh = true)
        }
        return res
    }

    suspend fun signUpWithEmail(email: String, password: String): AppResult<CloudAuthUser> {
        val res = authSessionService.signUp(email, password)
        if (res is AppResult.Success) {
            entitlementService.refreshEntitlement(forceTokenRefresh = true)
        }
        return res
    }

    suspend fun signInWithGoogleIdToken(idToken: String): AppResult<CloudAuthUser> {
        val res = authSessionService.signInWithGoogleIdToken(idToken)
        if (res is AppResult.Success) {
            entitlementService.refreshEntitlement(forceTokenRefresh = true)
        }
        return res
    }

    suspend fun sendPasswordReset(email: String): AppResult<Unit> =
        authSessionService.sendPasswordReset(email)

    suspend fun signOutAccount(): AppResult<Unit> =
        authSessionService.signOut()

    suspend fun confirmKeepLocalDataForSignedInAccount(): AppResult<Unit> =
        authSessionService.confirmKeepLocalDataForSignedInAccount()

    suspend fun confirmSwitchToCleanAccountLedger(): AppResult<Unit> =
        authSessionService.confirmSwitchToCleanAccountLedger()

    suspend fun cancelAccountSwitchAndSignOut(): AppResult<Unit> =
        authSessionService.cancelAccountSwitchAndSignOut()

    fun startTutorial(fromBeginning: Boolean = true) {
        viewModelScope.launch {
            val current = (uiState.value as? MainUiState.Ready)?.preferences
            val startStep = if (fromBeginning) {
                0
            } else {
                (current?.tutorialStep ?: 0).coerceIn(0, UserPreferences.MAX_TUTORIAL_STEP)
            }
            preferencesRepository.setTutorialState(
                done = current?.tutorialDone ?: false,
                step = startStep,
                paused = false,
            )
            _tutorialSessionActive.value = true
        }
    }

    fun setTutorialStep(step: Int) {
        val clamped = step.coerceIn(0, UserPreferences.MAX_TUTORIAL_STEP)
        viewModelScope.launch {
            val done = (uiState.value as? MainUiState.Ready)?.preferences?.tutorialDone ?: false
            preferencesRepository.setTutorialState(
                done = done,
                step = clamped,
                paused = false,
            )
        }
    }

    fun pauseTutorial(step: Int) {
        val clamped = step.coerceIn(0, UserPreferences.MAX_TUTORIAL_STEP)
        _tutorialSessionActive.value = false
        viewModelScope.launch {
            preferencesRepository.setTutorialState(
                done = false,
                step = clamped,
                paused = true,
            )
        }
    }

    fun finishOrSkipTutorial() {
        _tutorialSessionActive.value = false
        viewModelScope.launch {
            preferencesRepository.setTutorialState(
                done = true,
                step = 0,
                paused = false,
            )
        }
    }

    fun toggleFavoriteTheme(themeId: String) {
        viewModelScope.launch {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                preferencesRepository.updateThemeConfig(ownerUid) { current ->
                    val nextFavorites = if (themeId in current.favoriteThemeIds) {
                        current.favoriteThemeIds - themeId
                    } else {
                        current.favoriteThemeIds + themeId
                    }
                    current.copy(favoriteThemeIds = nextFavorites)
                }
            }
        }
    }

    fun refreshClockState() {
        clockRefreshTick.value += 1
    }

    fun setMotionPreference(preference: MotionPreference) {
        viewModelScope.launch {
            profileRepository.setMotionPreference(preference)
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            profileRepository.setSoundEnabled(enabled)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            profileRepository.setHapticsEnabled(enabled)
        }
    }

    fun setParticlesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themeMutationMutex.withLock {
                val ownerUid = currentScopedOwnerUid()
                preferencesRepository.updateThemeConfig(ownerUid) { current ->
                    current.copy(particlesEnabled = enabled)
                }
            }
        }
    }

    fun setDailyReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDailyReminderEnabled(enabled)
            reminderScheduler.syncSchedule(preferencesRepository.preferencesFlow.first())
        }
    }

    fun setGoalReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setGoalReminderEnabled(enabled)
            reminderScheduler.syncSchedule(preferencesRepository.preferencesFlow.first())
        }
    }

    fun setDailyReminderHour(hour: Int) {
        viewModelScope.launch {
            preferencesRepository.setDailyReminderHour(hour)
            reminderScheduler.syncSchedule(preferencesRepository.preferencesFlow.first())
        }
    }

    suspend fun exportBackupJson(): AppResult<String> =
        backupRepository.exportBackupJson()

    suspend fun inspectBackupJson(rawJson: String): AppResult<BackupPreview> =
        backupRepository.inspectBackupJson(rawJson)

    suspend fun importBackupJson(rawJson: String): AppResult<BackupPreview> =
        when (val res = backupRepository.importBackupJson(rawJson)) {
            is AppResult.Success -> {
                reminderScheduler.syncSchedule(res.data.restoredPreferences)
                AppResult.Success(res.data.preview)
            }
            is AppResult.Failure -> res
        }

    suspend fun addTransaction(
        id: String,
        kind: TransactionKind,
        amountInput: String,
        currency: String,
        categoryId: String?,
        description: String,
        notes: String?,
        localDate: String,
    ): AppResult<TransactionEntity> = transactionRepository.addTransaction(
        id = id,
        kind = kind,
        amountInput = amountInput,
        currency = currency,
        categoryId = categoryId,
        description = description,
        notes = notes,
        localDate = localDate,
    )

    suspend fun updateTransaction(
        id: String,
        kind: TransactionKind,
        amountInput: String,
        currency: String,
        categoryId: String?,
        description: String,
        notes: String?,
        localDate: String,
    ): AppResult<TransactionEntity> = transactionRepository.updateTransaction(
        id = id,
        kind = kind,
        amountInput = amountInput,
        currency = currency,
        categoryId = categoryId,
        description = description,
        notes = notes,
        localDate = localDate,
    )

    suspend fun deleteTransaction(id: String): AppResult<Unit> =
        transactionRepository.deleteTransaction(id)

    suspend fun createCategory(name: String, icon: String, colorHex: String) =
        categoryRepository.createCategory(name, icon, colorHex)

    suspend fun updateCategory(id: String, name: String, icon: String, colorHex: String) =
        categoryRepository.updateCategory(id, name, icon, colorHex)

    suspend fun deleteCategory(id: String) =
        categoryRepository.deleteCategory(id)

    fun openDailyRewardDialog() {
        _dailyClaimError.value = null
        _showDailyRewardDialog.value = true
    }

    fun dismissDailyRewardDialog() {
        if (!_isClaimingDailyReward.value) {
            _dailyClaimError.value = null
            _showDailyRewardDialog.value = false
        }
    }

    fun claimDailyReward() {
        if (_isClaimingDailyReward.value) return
        _dailyClaimError.value = null
        _isClaimingDailyReward.value = true
        viewModelScope.launch {
            try {
                when (val res = gamificationRepository.claimDailyReward()) {
                    is AppResult.Success -> {
                        _showDailyRewardDialog.value = false
                    }
                    is AppResult.Failure -> {
                        _dailyClaimError.value = res.error.userMessage
                    }
                }
            } finally {
                _isClaimingDailyReward.value = false
            }
        }
    }

    fun dismissCurrentCelebration() {
        gamificationRepository.dismissCurrentCelebration()
    }

    fun retryInitialization() {
        coreCheckTick.value += 1
    }

    private companion object {
        const val RECENT_TXN_LIMIT = 5
    }
}
