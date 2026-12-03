package com.lucy.app.data.repository

import androidx.room.withTransaction
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.cloud.NoOpSyncOutboxRecorder
import com.lucy.app.data.cloud.SyncOutboxRecorder
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.CategoryDao
import com.lucy.app.data.local.CurrencyTotalsTuple
import com.lucy.app.data.local.TransactionDao
import com.lucy.app.data.local.TransactionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import uniffi.lucy_core.TransactionDraft
import uniffi.lucy_core.TransactionKind
import javax.inject.Inject
import javax.inject.Singleton

data class CurrencyTransactionSummary(
    val currency: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val netMinor: Long,
    val count: Int,
)

@Singleton
class TransactionRepository @Inject constructor(
    private val db: AppDatabase,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val gamificationRepository: GamificationRepository,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
    private val syncOutboxRecorder: SyncOutboxRecorder = NoOpSyncOutboxRecorder,
) {
    fun observeTransactions(): Flow<List<TransactionEntity>> = transactionDao.observeAll()

    fun observeRecentTransactions(limit: Int): Flow<List<TransactionEntity>> =
        transactionDao.observeRecent(limit)

    fun observeTransactionsFromDate(startIso: String): Flow<List<TransactionEntity>> =
        transactionDao.observeFromDate(startIso)

    fun observeTransactionCount(): Flow<Int> = transactionDao.observeCount()

    fun observeTransaction(id: String): Flow<TransactionEntity?> = transactionDao.observeById(id)

    fun observeTotalsForCurrency(currency: String): Flow<CurrencyTransactionSummary> =
        transactionDao.observeTotalsByCurrency(currency).map { tuple: CurrencyTotalsTuple ->
            CurrencyTransactionSummary(
                currency = currency,
                incomeMinor = tuple.incomeMinor,
                expenseMinor = tuple.expenseMinor,
                netMinor = tuple.incomeMinor - tuple.expenseMinor,
                count = tuple.txnCount,
            )
        }

    fun observeDistinctCurrencies(): Flow<List<String>> = transactionDao.observeDistinctCurrencies()

    suspend fun addTransaction(
        id: String,
        kind: TransactionKind,
        amountInput: String,
        currency: String,
        categoryId: String?,
        description: String,
        notes: String?,
        localDate: String,
    ): AppResult<TransactionEntity> {
        val nowMs = clockProvider.nowEpochMs()
        val timezoneId = clockProvider.timezoneId()

        val draft = TransactionDraft(
            id = id,
            kind = kind,
            amountInput = amountInput,
            currency = currency,
            categoryId = categoryId,
            description = description,
            notes = notes,
            localDate = localDate,
            timezoneId = timezoneId,
            createdAtMs = nowMs,
        )

        val validated = when (val res = lucyCoreClient.validateTransaction(draft)) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val resolvedCategoryId = validated.categoryId?.let { catId ->
            categoryDao.getById(catId)?.id
                ?: return AppResult.Failure(AppError.Validation("Selected category no longer exists."))
        }

        val entity = TransactionEntity(
            id = validated.id,
            kind = kindToStorage(validated.kind),
            amountMinor = validated.amount.minor,
            currency = validated.amount.currency,
            categoryId = resolvedCategoryId,
            description = validated.description,
            notes = validated.notes,
            localDate = validated.localDate,
            timezoneId = validated.timezoneId,
            createdAtMs = validated.createdAtMs,
        )

        val localHour = clockProvider.currentHourOfDay()
        val isExpense = validated.kind == TransactionKind.EXPENSE

        return try {
            var celebrations: List<GamificationCelebration> = emptyList()
            db.withTransaction {
                if (transactionDao.getById(entity.id) != null) {
                    throw DuplicateTransactionException()
                }
                val prevTuple = transactionDao.getTotalsTupleByCurrency(entity.currency)
                val prevNet = if (prevTuple.txnCount > 0) {
                    prevTuple.incomeMinor - prevTuple.expenseMinor
                } else {
                    null
                }
                val newNet = if (prevNet != null) {
                    if (isExpense) prevNet - entity.amountMinor else prevNet + entity.amountMinor
                } else {
                    null
                }
                transactionDao.insert(entity)
                syncOutboxRecorder.recordTransactionUpsertInTx(entity, nowMs)
                if (resolvedCategoryId != null && resolvedCategoryId != "cat_other") {
                    gamificationRepository.recordOrganizedTransactionInTx(
                        txnId = entity.id,
                        nowMs = nowMs,
                    )
                }
                celebrations = gamificationRepository.recordTransactionRewardsInTx(
                    txnId = entity.id,
                    localDate = entity.localDate,
                    nowMs = nowMs,
                    currency = entity.currency,
                    localHour = localHour,
                    isExpense = isExpense,
                    amountMinor = entity.amountMinor,
                    previousNetCashflowMinor = prevNet,
                    newNetCashflowMinor = newNet,
                )
            }
            syncOutboxRecorder.notifyMutationCommitted()
            gamificationRepository.enqueueCelebrations(celebrations)
            AppResult.Success(entity)
        } catch (_: DuplicateTransactionException) {
            AppResult.Failure(AppError.FinancialRule("This transaction was already saved."))
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to save transaction."))
        }
    }

    suspend fun updateTransaction(
        id: String,
        kind: TransactionKind,
        amountInput: String,
        currency: String,
        categoryId: String?,
        description: String,
        notes: String?,
        localDate: String,
    ): AppResult<TransactionEntity> {
        val existing = transactionDao.getById(id)
            ?: return AppResult.Failure(AppError.Persistence("Transaction could not be found."))

        val draft = TransactionDraft(
            id = id,
            kind = kind,
            amountInput = amountInput,
            currency = currency,
            categoryId = categoryId,
            description = description,
            notes = notes,
            localDate = localDate,
            timezoneId = existing.timezoneId,
            createdAtMs = existing.createdAtMs,
        )

        val validated = when (val res = lucyCoreClient.validateTransaction(draft)) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val resolvedCategoryId = validated.categoryId?.let { catId ->
            categoryDao.getById(catId)?.id
                ?: return AppResult.Failure(AppError.Validation("Selected category no longer exists."))
        }

        val updated = existing.copy(
            kind = kindToStorage(validated.kind),
            amountMinor = validated.amount.minor,
            currency = validated.amount.currency,
            categoryId = resolvedCategoryId,
            description = validated.description,
            notes = validated.notes,
            localDate = validated.localDate,
        )

        val nowMs = clockProvider.nowEpochMs()
        return try {
            var celebrations: List<GamificationCelebration> = emptyList()
            db.withTransaction {
                transactionDao.update(updated)
                syncOutboxRecorder.recordTransactionUpsertInTx(updated, nowMs)
                if (resolvedCategoryId != null && resolvedCategoryId != "cat_other") {
                    gamificationRepository.recordOrganizedTransactionInTx(
                        txnId = updated.id,
                        nowMs = nowMs,
                    )
                    celebrations = gamificationRepository.reconcileProgressionInTx(
                        localDate = clockProvider.todayIsoLocalDate(),
                        nowMs = nowMs,
                    )
                }
            }
            syncOutboxRecorder.notifyMutationCommitted()
            gamificationRepository.enqueueCelebrations(celebrations)
            AppResult.Success(updated)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to update transaction."))
        }
    }

    suspend fun deleteTransaction(id: String): AppResult<Unit> {
        val nowMs = clockProvider.nowEpochMs()
        return try {
            var deleted = 0
            db.withTransaction {
                val existing = transactionDao.getById(id)
                deleted = transactionDao.deleteById(id)
                if (deleted > 0 && existing != null) {
                    syncOutboxRecorder.recordTransactionDeleteInTx(id, existing.description, nowMs)
                }
            }
            if (deleted == 0) {
                AppResult.Failure(AppError.Persistence("Transaction could not be found."))
            } else {
                syncOutboxRecorder.notifyMutationCommitted()
                AppResult.Success(Unit)
            }
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to delete transaction."))
        }
    }

    private fun kindToStorage(kind: TransactionKind): String =
        when (kind) {
            TransactionKind.INCOME -> "income"
            TransactionKind.EXPENSE -> "expense"
        }

    private class DuplicateTransactionException : Exception()
}
