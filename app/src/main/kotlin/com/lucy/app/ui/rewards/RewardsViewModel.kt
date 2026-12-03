package com.lucy.app.ui.rewards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AchievementUnlockEntity
import com.lucy.app.data.local.CollectibleUnlockEntity
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.local.StreakStateEntity
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.di.DefaultDispatcher
import com.lucy.app.ui.mascot.MascotCatalog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uniffi.lucy_core.AchievementCollectionDefinition
import uniffi.lucy_core.AchievementDefinition
import uniffi.lucy_core.AchievementRarity
import uniffi.lucy_core.CollectibleDefinition
import uniffi.lucy_core.ConceptLessonDefinition
import uniffi.lucy_core.LessonCompletionPlan
import uniffi.lucy_core.LevelInfo
import uniffi.lucy_core.MissionDefinition
import uniffi.lucy_core.MissionStatus
import uniffi.lucy_core.StreakEvaluation
import javax.inject.Inject

enum class RewardsTab {
    BADGES,
    MISSIONS,
    COLLECTIONS,
    STATS,
}

enum class BadgeFilter(val label: String) {
    ALL("All"),
    UNLOCKED("Unlocked"),
    IN_PROGRESS("In Progress"),
    LOCKED("Locked"),
    SECRET("Secret"),
}

enum class CollectibleFilter(val label: String) {
    ALL("All"),
    UNLOCKED("Unlocked"),
    LOCKED("Locked"),
}

data class BadgeDisplayItem(
    val definition: AchievementDefinition,
    val unlockedAtMs: Long?,
    val displayName: String,
    val displayDescription: String,
    val displayIcon: String,
    val isMaskedSecret: Boolean,
    val requiresBudgetsNotice: Boolean,
    val category: BadgeCategory = BadgeCatalogMetadata.categoryFor(definition),
    val progress: BadgeProgress = BadgeProgress(0L, definition.conditionValue.coerceAtLeast(1L), 0f, ""),
) {
    val isUnlocked: Boolean get() = unlockedAtMs != null
}

data class CollectionMemberBadge(
    val code: String,
    val name: String,
    val icon: String,
    val isUnlocked: Boolean,
)

data class CollectionDisplayItem(
    val definition: AchievementCollectionDefinition,
    val unlockedBadgeCount: Int,
    val totalBadgeCount: Int,
    val isCompleted: Boolean,
    val memberBadges: List<CollectionMemberBadge>,
    val rewardCollectible: CollectibleDefinition?,
)

data class CollectibleDisplayItem(
    val definition: CollectibleDefinition,
    val isUnlocked: Boolean,
    val unlockedAtMs: Long?,
    val cosmeticName: String?,
)

private data class BadgeFilterCriteria(
    val tab: RewardsTab,
    val filter: BadgeFilter,
    val searchQuery: String,
    val category: BadgeCategory?,
    val rarity: AchievementRarity?,
    val collectibleFilter: CollectibleFilter,
)

private data class Phase10ProgressSignals(
    val missions: List<MissionStatus>,
    val completedLessonIds: Set<String>,
    val collectibleUnlocks: List<CollectibleUnlockEntity>,
)

private data class RewardsActionState(
    val busyMissionId: String?,
    val busyLessonId: String?,
    val feedbackMessage: String?,
    val errorMessage: String?,
)

sealed interface RewardsUiState {
    data object Loading : RewardsUiState

    data class Ready(
        val totalXp: Long,
        val totalCoins: Long,
        val coinsEarned: Long,
        val coinsSpent: Long,
        val todayTxnXp: Long,
        val todayTxnXpCap: Long,
        val todayGoalXp: Long,
        val todayGoalXpCap: Long,
        val levelInfo: LevelInfo,
        val streakEvaluation: StreakEvaluation,
        val badges: List<BadgeDisplayItem>,
        val unlockedCount: Int,
        val totalBadgesCount: Int,
        val selectedTab: RewardsTab,
        val selectedFilter: BadgeFilter,
        val searchQuery: String = "",
        val selectedCategory: BadgeCategory? = null,
        val selectedRarity: AchievementRarity? = null,
        val categoryCounts: Map<BadgeCategory, Pair<Int, Int>> = emptyMap(),
        val recentEvents: List<RewardEventEntity>,
        val todayIsoDate: String,
        val timezoneId: String,
        val missions: List<MissionStatus> = emptyList(),
        val missionDefinitionsById: Map<String, MissionDefinition> = emptyMap(),
        val claimableMissionsCount: Int = 0,
        val lessons: List<ConceptLessonDefinition> = emptyList(),
        val completedLessonIds: Set<String> = emptySet(),
        val collections: List<CollectionDisplayItem> = emptyList(),
        val collectibles: List<CollectibleDisplayItem> = emptyList(),
        val unlockedCollectiblesCount: Int = 0,
        val totalCollectiblesCount: Int = 0,
        val selectedCollectibleFilter: CollectibleFilter = CollectibleFilter.ALL,
        val busyMissionId: String? = null,
        val busyLessonId: String? = null,
        val actionFeedbackMessage: String? = null,
        val actionErrorMessage: String? = null,
    ) : RewardsUiState

    data class Error(val error: AppError) : RewardsUiState
}

@HiltViewModel
class RewardsViewModel @Inject constructor(
    private val gamificationRepository: GamificationRepository,
    private val profileRepository: ProfileRepository,
    private val clockProvider: ClockProvider,
    @DefaultDispatcher computationDispatcher: CoroutineDispatcher,
) : ViewModel() {

    constructor(
        gamificationRepository: GamificationRepository,
        profileRepository: ProfileRepository,
        clockProvider: ClockProvider,
    ) : this(
        gamificationRepository = gamificationRepository,
        profileRepository = profileRepository,
        clockProvider = clockProvider,
        computationDispatcher = Dispatchers.Main.immediate,
    )

    private val missionClaimMutex = Mutex()
    private val lessonMutex = Mutex()

    private val selectedTab = MutableStateFlow(RewardsTab.BADGES)
    private val selectedFilter = MutableStateFlow(BadgeFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<BadgeCategory?>(null)
    private val selectedRarity = MutableStateFlow<AchievementRarity?>(null)
    private val selectedCollectibleFilter = MutableStateFlow(CollectibleFilter.ALL)

    private val busyMissionId = MutableStateFlow<String?>(null)
    private val busyLessonId = MutableStateFlow<String?>(null)
    private val actionFeedbackMessage = MutableStateFlow<String?>(null)
    private val actionErrorMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            gamificationRepository.reconcileExistingCollectibles()
        }
    }

    private val filterCriteria = combine(
        combine(
            selectedTab,
            selectedFilter,
            searchQuery,
            selectedCategory,
            selectedRarity,
        ) { tab, filter, query, category, rarity ->
            Triple(tab to filter, query, category to rarity)
        },
        selectedCollectibleFilter,
    ) { badgeTuple, collectibleFilter ->
        BadgeFilterCriteria(
            tab = badgeTuple.first.first,
            filter = badgeTuple.first.second,
            searchQuery = badgeTuple.second,
            category = badgeTuple.third.first,
            rarity = badgeTuple.third.second,
            collectibleFilter = collectibleFilter,
        )
    }

    private val todayIso: String get() = clockProvider.todayIsoLocalDate()

    private data class IndexedBadgeItem(
        val item: BadgeDisplayItem,
        val nameLower: String,
        val descriptionLower: String,
        val categoryLabelLower: String,
    )

    private data class BaseRewardsData(
        val totalXp: Long,
        val totalCoins: Long,
        val coinsEarned: Long,
        val coinsSpent: Long,
        val todayTxnXp: Long,
        val todayGoalXp: Long,
        val levelInfo: LevelInfo,
        val streakEvaluation: StreakEvaluation,
        val allBadges: List<IndexedBadgeItem>,
        val unlockedCount: Int,
        val totalBadgesCount: Int,
        val categoryCounts: Map<BadgeCategory, Pair<Int, Int>>,
        val recentEvents: List<RewardEventEntity>,
        val todayIsoDate: String,
        val timezoneId: String,
        val unlockedCodes: Set<String>,
        val badgeByCode: Map<String, AchievementDefinition>,
    )

    private sealed interface BaseRewardsLoadState {
        data class Loaded(val data: BaseRewardsData) : BaseRewardsLoadState
        data class Failed(val error: AppError) : BaseRewardsLoadState
    }

    private val baseRewardsState = combine(
        gamificationRepository.observeTotalXp(),
        gamificationRepository.observeTotalCoins(),
        gamificationRepository.observeCoinsEarned(),
        gamificationRepository.observeCoinsSpent(),
        gamificationRepository.observeTodayTxnXp(todayIso),
        gamificationRepository.observeTodayGoalXp(todayIso),
        gamificationRepository.observeStreakState(),
        gamificationRepository.observeUnlockedAchievements(),
        gamificationRepository.observeRecentEvents(25),
        profileRepository.observeProfile(),
    ) { values ->
        val totalXp = values[0] as Long
        val totalCoins = values[1] as Long
        val coinsEarned = values[2] as Long
        val coinsSpent = values[3] as Long
        val todayTxnXp = values[4] as Long
        val todayGoalXp = values[5] as Long
        val streakState = values[6] as StreakStateEntity
        @Suppress("UNCHECKED_CAST")
        val unlocks = values[7] as List<AchievementUnlockEntity>
        @Suppress("UNCHECKED_CAST")
        val recentEvents = values[8] as List<RewardEventEntity>
        val profile = values[9] as com.lucy.app.data.local.ProfileEntity?

        val currentTodayIso = clockProvider.todayIsoLocalDate()
        val levelInfo = when (val res = gamificationRepository.levelInfoForXp(totalXp)) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return@combine BaseRewardsLoadState.Failed(res.error)
        }
        val streakEval = when (
            val res = gamificationRepository.evaluateStreakForDate(streakState, currentTodayIso)
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return@combine BaseRewardsLoadState.Failed(res.error)
        }
        val catalog = when (val res = gamificationRepository.allAchievements()) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return@combine BaseRewardsLoadState.Failed(res.error)
        }
        val snapshot = (gamificationRepository.currentStatsSnapshot() as? AppResult.Success)?.data
        val activeCurrency = (profile?.currency ?: snapshot?.currency ?: "USD").uppercase()
        val currencyExponent = when (activeCurrency) {
            "JPY", "KRW", "VND" -> 0
            "BHD", "IQD", "JOD", "KWD", "LYD", "OMR", "TND" -> 3
            else -> 2
        }

        val unlockByCode = unlocks.associateBy { it.code }
        val categoryBuckets = LinkedHashMap<BadgeCategory, IntArray>()
        val allBadges = catalog.map { def ->
            val unlockedAt = unlockByCode[def.code]?.unlockedAtMs
            val isUnlocked = unlockedAt != null
            val masked = def.isSecret && !isUnlocked
            val category = BadgeCatalogMetadata.categoryFor(def)
            val progress = BadgeCatalogMetadata.progressFor(
                def = def,
                snapshot = snapshot,
                levelInfo = levelInfo,
                currencyExponent = currencyExponent,
                isUnlocked = isUnlocked,
            )
            val displayName = if (masked) "???" else def.name
            val displayDescription = if (masked) {
                "Secret achievement — keep exploring Lucy to unlock!"
            } else {
                def.description
            }
            val counts = categoryBuckets.getOrPut(category) { IntArray(2) }
            if (isUnlocked) counts[0]++
            counts[1]++

            val badgeItem = BadgeDisplayItem(
                definition = def,
                unlockedAtMs = unlockedAt,
                displayName = displayName,
                displayDescription = displayDescription,
                displayIcon = if (masked) "❓" else def.icon,
                isMaskedSecret = masked,
                requiresBudgetsNotice = def.requiresBudgets,
                category = category,
                progress = progress,
            )
            IndexedBadgeItem(
                item = badgeItem,
                nameLower = displayName.lowercase(),
                descriptionLower = displayDescription.lowercase(),
                categoryLabelLower = category.label.lowercase(),
            )
        }

        val categoryCounts = categoryBuckets.mapValues { (_, counts) -> counts[0] to counts[1] }

        BaseRewardsLoadState.Loaded(
            BaseRewardsData(
                totalXp = totalXp,
                totalCoins = totalCoins,
                coinsEarned = coinsEarned,
                coinsSpent = coinsSpent,
                todayTxnXp = todayTxnXp,
                todayGoalXp = todayGoalXp,
                levelInfo = levelInfo,
                streakEvaluation = streakEval,
                allBadges = allBadges,
                unlockedCount = unlocks.size,
                totalBadgesCount = catalog.size,
                categoryCounts = categoryCounts,
                recentEvents = recentEvents,
                todayIsoDate = currentTodayIso,
                timezoneId = profile?.timezoneId ?: clockProvider.timezoneId(),
                unlockedCodes = unlockByCode.keys,
                badgeByCode = catalog.associateBy { it.code },
            ),
        )
    }.flowOn(computationDispatcher)

    private val phase10SignalsFlow = combine(
        gamificationRepository.observeMissionStatuses(),
        gamificationRepository.observeCompletedLessonIds(),
        gamificationRepository.observeCollectibleUnlocks(),
    ) { missions, completedLessons, collectibleUnlocks ->
        Phase10ProgressSignals(
            missions = missions,
            completedLessonIds = completedLessons,
            collectibleUnlocks = collectibleUnlocks,
        )
    }

    private val actionStateFlow = combine(
        busyMissionId,
        busyLessonId,
        actionFeedbackMessage,
        actionErrorMessage,
    ) { missionId, lessonId, feedback, error ->
        RewardsActionState(
            busyMissionId = missionId,
            busyLessonId = lessonId,
            feedbackMessage = feedback,
            errorMessage = error,
        )
    }

    val uiState: StateFlow<RewardsUiState> = combine(
        baseRewardsState,
        phase10SignalsFlow,
        filterCriteria,
        actionStateFlow,
    ) { loadState, phase10, criteria, actionState ->
        when (loadState) {
            is BaseRewardsLoadState.Failed -> RewardsUiState.Error(loadState.error)
            is BaseRewardsLoadState.Loaded -> {
                val data = loadState.data
                val trimmedQuery = criteria.searchQuery.trim().lowercase()
                val filteredBadges = ArrayList<BadgeDisplayItem>(data.allBadges.size)
                for (indexed in data.allBadges) {
                    val item = indexed.item
                    val matchesStatus = when (criteria.filter) {
                        BadgeFilter.ALL -> true
                        BadgeFilter.UNLOCKED -> item.isUnlocked
                        BadgeFilter.IN_PROGRESS -> !item.isUnlocked && item.progress.current > 0L
                        BadgeFilter.LOCKED -> !item.isUnlocked
                        BadgeFilter.SECRET -> item.definition.isSecret
                    }
                    if (!matchesStatus) continue
                    if (criteria.category != null && item.category != criteria.category) continue
                    if (criteria.rarity != null && item.definition.rarity != criteria.rarity) continue
                    if (trimmedQuery.isNotEmpty() &&
                        !indexed.nameLower.contains(trimmedQuery) &&
                        !indexed.descriptionLower.contains(trimmedQuery) &&
                        !indexed.categoryLabelLower.contains(trimmedQuery)
                    ) {
                        continue
                    }
                    filteredBadges.add(item)
                }

                val lessons = (gamificationRepository.allConceptLessons() as? AppResult.Success)?.data.orEmpty()
                val missionDefsById = (gamificationRepository.allMissions() as? AppResult.Success)
                    ?.data
                    ?.associateBy { it.id }
                    .orEmpty()
                val collectionDefs = (gamificationRepository.allCollections() as? AppResult.Success)?.data.orEmpty()
                val collectibleDefs = (gamificationRepository.allCollectibles() as? AppResult.Success)?.data.orEmpty()

                val collectiblesById = collectibleDefs.associateBy { it.id }
                val unlockedCollectiblesById = phase10.collectibleUnlocks.associateBy { it.collectibleId }

                val collections = collectionDefs.map { colDef ->
                    val members = colDef.memberCodes.map { code ->
                        val badge = data.badgeByCode[code]
                        val unlocked = code in data.unlockedCodes
                        val maskedSecret = badge?.isSecret == true && !unlocked
                        CollectionMemberBadge(
                            code = code,
                            name = when {
                                maskedSecret -> "???"
                                badge != null -> badge.name
                                else -> code
                            },
                            icon = when {
                                maskedSecret -> "❓"
                                badge != null -> badge.icon
                                else -> "🏅"
                            },
                            isUnlocked = unlocked,
                        )
                    }
                    val unlockedMembers = members.count { it.isUnlocked }
                    CollectionDisplayItem(
                        definition = colDef,
                        unlockedBadgeCount = unlockedMembers,
                        totalBadgeCount = members.size,
                        isCompleted = members.isNotEmpty() && unlockedMembers >= members.size,
                        memberBadges = members,
                        rewardCollectible = collectiblesById[colDef.collectibleId],
                    )
                }

                val allCollectiblesDisplay = collectibleDefs.map { def ->
                    val unlockEntity = unlockedCollectiblesById[def.id]
                    val cosmeticName = def.cosmeticItemId?.let { MascotCatalog.findItemOrNull(it)?.name }
                    CollectibleDisplayItem(
                        definition = def,
                        isUnlocked = unlockEntity != null,
                        unlockedAtMs = unlockEntity?.unlockedAtMs,
                        cosmeticName = cosmeticName,
                    )
                }
                val filteredCollectibles = when (criteria.collectibleFilter) {
                    CollectibleFilter.ALL -> allCollectiblesDisplay
                    CollectibleFilter.UNLOCKED -> allCollectiblesDisplay.filter { it.isUnlocked }
                    CollectibleFilter.LOCKED -> allCollectiblesDisplay.filterNot { it.isUnlocked }
                }

                val claimableCount = phase10.missions.count { it.isClaimable }

                RewardsUiState.Ready(
                    totalXp = data.totalXp,
                    totalCoins = data.totalCoins,
                    coinsEarned = data.coinsEarned,
                    coinsSpent = data.coinsSpent,
                    todayTxnXp = data.todayTxnXp,
                    todayTxnXpCap = GamificationRepository.TXN_DAILY_XP_CAP,
                    todayGoalXp = data.todayGoalXp,
                    todayGoalXpCap = GamificationRepository.GOAL_CONTRIB_DAILY_XP_CAP,
                    levelInfo = data.levelInfo,
                    streakEvaluation = data.streakEvaluation,
                    badges = filteredBadges,
                    unlockedCount = data.unlockedCount,
                    totalBadgesCount = data.totalBadgesCount,
                    selectedTab = criteria.tab,
                    selectedFilter = criteria.filter,
                    searchQuery = criteria.searchQuery,
                    selectedCategory = criteria.category,
                    selectedRarity = criteria.rarity,
                    categoryCounts = data.categoryCounts,
                    recentEvents = data.recentEvents,
                    todayIsoDate = data.todayIsoDate,
                    timezoneId = data.timezoneId,
                    missions = phase10.missions,
                    missionDefinitionsById = missionDefsById,
                    claimableMissionsCount = claimableCount,
                    lessons = lessons,
                    completedLessonIds = phase10.completedLessonIds,
                    collections = collections,
                    collectibles = filteredCollectibles,
                    unlockedCollectiblesCount = unlockedCollectiblesById.size,
                    totalCollectiblesCount = collectibleDefs.size,
                    selectedCollectibleFilter = criteria.collectibleFilter,
                    busyMissionId = actionState.busyMissionId,
                    busyLessonId = actionState.busyLessonId,
                    actionFeedbackMessage = actionState.feedbackMessage,
                    actionErrorMessage = actionState.errorMessage,
                )
            }
        }
    }
        .flowOn(computationDispatcher)
        .catch { t ->
            emit(RewardsUiState.Error(AppError.Persistence(t.message ?: "Unable to load rewards.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RewardsUiState.Loading,
        )

    fun selectTab(tab: RewardsTab) {
        selectedTab.value = tab
    }

    fun selectFilter(filter: BadgeFilter) {
        selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectCategory(category: BadgeCategory?) {
        selectedCategory.value = category
    }

    fun selectRarity(rarity: AchievementRarity?) {
        selectedRarity.value = rarity
    }

    fun selectCollectibleFilter(filter: CollectibleFilter) {
        selectedCollectibleFilter.value = filter
    }

    fun resetBadgeFilters() {
        searchQuery.value = ""
        selectedCategory.value = null
        selectedRarity.value = null
        selectedFilter.value = BadgeFilter.ALL
    }

    fun dismissActionMessages() {
        actionFeedbackMessage.value = null
        actionErrorMessage.value = null
    }

    fun claimMission(missionId: String) {
        viewModelScope.launch {
            if (!missionClaimMutex.tryLock()) return@launch
            try {
                busyMissionId.value = missionId
                actionErrorMessage.value = null
                when (val result = gamificationRepository.claimMissionStep(missionId)) {
                    is AppResult.Success -> {
                        val reward = result.data.rewardEvent
                        val parts = buildList {
                            if (reward.xp > 0L) add("+${reward.xp} XP")
                            if (reward.coins > 0L) add("+${reward.coins} coins")
                        }.joinToString(" · ")
                        actionFeedbackMessage.value = "Mission claimed ($parts)!"
                    }
                    is AppResult.Failure -> {
                        actionErrorMessage.value = result.error.userMessage
                    }
                }
            } finally {
                busyMissionId.value = null
                missionClaimMutex.unlock()
            }
        }
    }

    suspend fun completeLesson(
        lessonId: String,
        selectedOptionIndex: Int,
    ): AppResult<LessonCompletionPlan> = lessonMutex.withLock {
        busyLessonId.value = lessonId
        actionErrorMessage.value = null
        try {
            val result = gamificationRepository.completeConceptLesson(lessonId, selectedOptionIndex)
            if (result is AppResult.Success) {
                val reward = result.data.rewardEvent
                actionFeedbackMessage.value =
                    "Lesson completed (+${reward.xp} XP · +${reward.coins} coins)!"
            }
            result
        } finally {
            busyLessonId.value = null
        }
    }
}
