package com.lucy.app.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    ) : TransactionsUiState

    data class Error(val error: AppError) : TransactionsUiState
}

private data class TransactionsLedgerSnapshot(
    val activeCurrency: String,
    val totals: CurrencyTransactionSummary,
    val allTransactions: List<TransactionEntity>,
    val distinctCurrencies: List<String>,
    val categories: List<CategoryEntity>,
    val categoryNameById: Map<String, String>,
    val currencies: List<CurrencyInfo>?,
    val currenciesError: AppError?,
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
            categoryNameById = categories.associate { it.id to it.name },
            currencies = (currenciesRes as? AppResult.Success)?.data,
            currenciesError = (currenciesRes as? AppResult.Failure)?.error,
        )
    }.flowOn(computationDispatcher)

    private val filterCriteriaFlow = combine(
        searchQuery,
        typeFilter,
        selectedCategoryId,
    ) { query, type, catFilter -> Triple(query, type, catFilter) }

    val uiState: StateFlow<TransactionsUiState> = combine(
        ledgerSnapshotFlow,
        filterCriteriaFlow,
    ) { ledger, (query, type, catFilter) ->
        if (ledger.currenciesError != null || ledger.currencies == null) {
            return@combine TransactionsUiState.Error(
                ledger.currenciesError ?: AppError.Unexpected("Currencies unavailable"),
            )
        }
        val normalizedQuery = query.trim()

        val filtered = if (type == TransactionTypeFilter.ALL && catFilter == null && normalizedQuery.isEmpty()) {
            ledger.allTransactions
        } else {
            ledger.allTransactions.filter { txn ->
                val matchesType = when (type) {
                    TransactionTypeFilter.ALL -> true
                    TransactionTypeFilter.INCOME -> txn.kind == "income"
                    TransactionTypeFilter.EXPENSE -> txn.kind == "expense"
                }
                if (!matchesType) return@filter false
                val matchesCategory = catFilter == null || txn.categoryId == catFilter
                if (!matchesCategory) return@filter false
                normalizedQuery.isEmpty() ||
                    txn.description.contains(normalizedQuery, ignoreCase = true) ||
                    (txn.notes?.contains(normalizedQuery, ignoreCase = true) == true) ||
                    (txn.categoryId?.let { ledger.categoryNameById[it]?.contains(normalizedQuery, ignoreCase = true) } == true)
            }
        }

        TransactionsUiState.Ready(
            activeCurrency = ledger.activeCurrency,
            todayIsoDate = clockProvider.todayIsoLocalDate(),
            totals = ledger.totals,
            distinctCurrencies = ledger.distinctCurrencies,
            categories = ledger.categories,
            allTransactionsCount = ledger.allTransactions.size,
            filteredTransactions = filtered,
            searchQuery = query,
            typeFilter = type,
            selectedCategoryId = catFilter,
            currencies = ledger.currencies,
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

    fun clearFilters() {
        searchQuery.value = ""
        typeFilter.value = TransactionTypeFilter.ALL
        selectedCategoryId.value = null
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
