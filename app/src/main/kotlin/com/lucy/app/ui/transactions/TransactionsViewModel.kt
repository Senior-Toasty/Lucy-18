package com.lucy.app.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucy.app.core.analytics.FilteredTransactionsSummary
import com.lucy.app.core.analytics.TransactionGroup
import com.lucy.app.core.analytics.TransactionGroupingMode
import com.lucy.app.core.analytics.TransactionOrganizer
import com.lucy.app.core.analytics.TransactionPeriodFilter
import com.lucy.app.core.analytics.TransactionSortOption
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.repository.CategoryRepository
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.data.repository.TransactionRepository
import com.lucy.app.di.DefaultDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.TransactionKind
import javax.inject.Inject

enum class TransactionTypeFilter {
    ALL,
    INCOME,
    EXPENSE,
}

sealed interface TransactionsUiState {
    data object Loading : TransactionsUiState

    data class Ready(
        val activeCurrency: String,
        val todayIsoDate: String,
        val totals: CurrencyTransactionSummary,
        val distinctCurrencies: List<String>,
        val categories: List<CategoryEntity>,
        val allTransactionsCount: Int,
        val filteredTransactions: List<TransactionEntity>,
        val searchQuery: String,
        val typeFilter: TransactionTypeFilter,
        val selectedCategoryId: String?,
        val currencies: List<CurrencyInfo>,
        val periodFilter: TransactionPeriodFilter = TransactionPeriodFilter.ALL,
        val selectedCurrencyFilter: String? = null,
        val sortOption: TransactionSortOption = TransactionSortOption.DATE_NEWEST,
        val groupingMode: TransactionGroupingMode = TransactionGroupingMode.BY_DAY,
        val filteredSummary: FilteredTransactionsSummary = TransactionOrganizer.summarizeTransactions(
            filteredTransactions,
            activeCurrency,
        ),
        val groupedTransactions: List<TransactionGroup> = TransactionOrganizer.groupTransactions(
            transactions = filteredTransactions,
            mode = groupingMode,
            todayIsoDate = todayIsoDate,
            categoryById = categories.associateBy { it.id },
            activeCurrency = activeCurrency,
        ),
    ) : TransactionsUiState

    data class Error(val error: AppError) : TransactionsUiState
}

private data class TransactionsLedgerSnapshot(
    val activeCurrency: String,
    val totals: CurrencyTransactionSummary,
    val allTransactions: List<TransactionEntity>,
    val distinctCurrencies: List<String>,
    val categories: List<CategoryEntity>,
    val categoryById: Map<String, CategoryEntity>,
    val categoryNameById: Map<String, String>,
    val currencies: List<CurrencyInfo>?,
    val currenciesError: AppError?,
)

private data class TransactionOrganizationCriteria(
    val searchQuery: String,
    val typeFilter: TransactionTypeFilter,
    val selectedCategoryId: String?,
    val periodFilter: TransactionPeriodFilter,
    val selectedCurrencyFilter: String?,
    val sortOption: TransactionSortOption,
    val groupingMode: TransactionGroupingMode,
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    profileRepository: ProfileRepository,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
    @DefaultDispatcher computationDispatcher: CoroutineDispatcher,
) : ViewModel() {

    constructor(
        transactionRepository: TransactionRepository,
        categoryRepository: CategoryRepository,
        profileRepository: ProfileRepository,
        lucyCoreClient: LucyCoreClient,
        clockProvider: ClockProvider,
    ) : this(
        transactionRepository = transactionRepository,
        categoryRepository = categoryRepository,
        profileRepository = profileRepository,
        lucyCoreClient = lucyCoreClient,
        clockProvider = clockProvider,
        computationDispatcher = Dispatchers.Main.immediate,
    )

    private val searchQuery = MutableStateFlow("")
    private val typeFilter = MutableStateFlow(TransactionTypeFilter.ALL)
    private val selectedCategoryId = MutableStateFlow<String?>(null)
    private val periodFilter = MutableStateFlow(TransactionPeriodFilter.ALL)
    private val selectedCurrencyFilter = MutableStateFlow<String?>(null)
    private val sortOption = MutableStateFlow(TransactionSortOption.DATE_NEWEST)
    private val groupingMode = MutableStateFlow(TransactionGroupingMode.BY_DAY)

    private val activeCurrencyFlow = profileRepository.observeProfile()
        .map { it?.currency ?: "USD" }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val totalsFlow = activeCurrencyFlow.flatMapLatest { currency ->
        transactionRepository.observeTotalsForCurrency(currency)
    }.distinctUntilChanged()

    private val ledgerSnapshotFlow = combine(
        activeCurrencyFlow,
        totalsFlow,
        transactionRepository.observeTransactions().distinctUntilChanged(),
        transactionRepository.observeDistinctCurrencies().distinctUntilChanged(),
        categoryRepository.observeCategories().distinctUntilChanged(),
    ) { currency, totals, allTransactions, distinctCurrencies, categories ->
        val currenciesRes = lucyCoreClient.supportedCurrencies()
        TransactionsLedgerSnapshot(
            activeCurrency = currency,
            totals = totals,
            allTransactions = allTransactions,
            distinctCurrencies = distinctCurrencies,
            categories = categories,
            categoryById = categories.associateBy { it.id },
            categoryNameById = categories.associate { it.id to it.name },
            currencies = (currenciesRes as? AppResult.Success)?.data,
            currenciesError = (currenciesRes as? AppResult.Failure)?.error,
        )
    }.flowOn(computationDispatcher)

    private val filterCriteriaFlow = combine(
        searchQuery,
        typeFilter,
        selectedCategoryId,
        periodFilter,
        selectedCurrencyFilter,
    ) { query, type, catFilter, period, currencyFilter ->
        FilterTuple(query, type, catFilter, period, currencyFilter)
    }

    private val organizationCriteriaFlow = combine(
        filterCriteriaFlow,
        sortOption,
        groupingMode,
    ) { filters, sort, group ->
        TransactionOrganizationCriteria(
            searchQuery = filters.query,
            typeFilter = filters.type,
            selectedCategoryId = filters.catFilter,
            periodFilter = filters.period,
            selectedCurrencyFilter = filters.currencyFilter,
            sortOption = sort,
            groupingMode = group,
        )
    }

    val uiState: StateFlow<TransactionsUiState> = combine(
        ledgerSnapshotFlow,
        organizationCriteriaFlow,
    ) { ledger, criteria ->
        if (ledger.currenciesError != null || ledger.currencies == null) {
            return@combine TransactionsUiState.Error(
                ledger.currenciesError ?: AppError.Unexpected("Currencies unavailable"),
            )
        }
        val todayIso = clockProvider.todayIsoLocalDate()
        val effectiveCurrencyFilter = criteria.selectedCurrencyFilter?.takeIf { sel ->
            ledger.distinctCurrencies.any { it.equals(sel, ignoreCase = true) }
        }
        val effectiveCategoryFilter = criteria.selectedCategoryId?.takeIf { sel ->
            ledger.categoryById.containsKey(sel)
        }

        val filtered = TransactionOrganizer.filterAndSort(
            transactions = ledger.allTransactions,
            categoryNameById = ledger.categoryNameById,
            todayIsoDate = todayIso,
            searchQuery = criteria.searchQuery,
            typeFilter = criteria.typeFilter,
            selectedCategoryId = effectiveCategoryFilter,
            periodFilter = criteria.periodFilter,
            selectedCurrency = effectiveCurrencyFilter,
            sortOption = criteria.sortOption,
        )

        val filteredSummary = TransactionOrganizer.summarizeTransactions(
            transactions = filtered,
            activeCurrency = ledger.activeCurrency,
        )
        val grouped = TransactionOrganizer.groupTransactions(
            transactions = filtered,
            mode = criteria.groupingMode,
            todayIsoDate = todayIso,
            categoryById = ledger.categoryById,
            activeCurrency = ledger.activeCurrency,
        )

        TransactionsUiState.Ready(
            activeCurrency = ledger.activeCurrency,
            todayIsoDate = todayIso,
            totals = ledger.totals,
            distinctCurrencies = ledger.distinctCurrencies,
            categories = ledger.categories,
            allTransactionsCount = ledger.allTransactions.size,
            filteredTransactions = filtered,
            searchQuery = criteria.searchQuery,
            typeFilter = criteria.typeFilter,
            selectedCategoryId = effectiveCategoryFilter,
            currencies = ledger.currencies,
            periodFilter = criteria.periodFilter,
            selectedCurrencyFilter = effectiveCurrencyFilter,
            sortOption = criteria.sortOption,
            groupingMode = criteria.groupingMode,
            filteredSummary = filteredSummary,
            groupedTransactions = grouped,
        )
    }
        .flowOn(computationDispatcher)
        .catch { t ->
            emit(TransactionsUiState.Error(AppError.Persistence(t.message ?: "Unable to load transactions.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TransactionsUiState.Loading,
        )

    fun setSearchQuery(value: String) {
        searchQuery.value = value
    }

    fun setTypeFilter(value: TransactionTypeFilter) {
        typeFilter.value = value
    }

    fun toggleCategoryFilter(categoryId: String?) {
        selectedCategoryId.value = if (selectedCategoryId.value == categoryId) null else categoryId
    }

    fun setPeriodFilter(value: TransactionPeriodFilter) {
        periodFilter.value = value
    }

    fun toggleCurrencyFilter(currency: String?) {
        selectedCurrencyFilter.value = if (currency == null || selectedCurrencyFilter.value.equals(currency, ignoreCase = true)) {
            null
        } else {
            currency
        }
    }

    fun setSortOption(value: TransactionSortOption) {
        sortOption.value = value
    }

    fun setGroupingMode(value: TransactionGroupingMode) {
        groupingMode.value = value
    }

    fun clearFilters() {
        searchQuery.value = ""
        typeFilter.value = TransactionTypeFilter.ALL
        selectedCategoryId.value = null
        periodFilter.value = TransactionPeriodFilter.ALL
        selectedCurrencyFilter.value = null
        sortOption.value = TransactionSortOption.DATE_NEWEST
        groupingMode.value = TransactionGroupingMode.BY_DAY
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
}

private data class FilterTuple(
    val query: String,
    val type: TransactionTypeFilter,
    val catFilter: String?,
    val period: TransactionPeriodFilter,
    val currencyFilter: String?,
)
