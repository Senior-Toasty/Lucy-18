package com.lucy.app.data.repository

import androidx.room.withTransaction
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.cloud.AuthSessionService
import com.lucy.app.data.cloud.NoOpAuthSessionService
import com.lucy.app.data.cloud.NoOpSyncOutboxRecorder
import com.lucy.app.data.cloud.SyncOutboxRecorder
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.local.RewardLedgerDao
import com.lucy.app.data.local.ShopInventoryDao
import com.lucy.app.data.local.ShopInventoryEntity
import com.lucy.app.ui.mascot.MascotCatalog
import com.lucy.app.ui.mascot.MascotCosmeticItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uniffi.lucy_core.CoinBalanceSummary
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ShopPurchaseOutcome(
    val item: MascotCosmeticItem,
    val inventoryEntry: ShopInventoryEntity,
    val balanceAfter: Long,
)

@Singleton
class ShopRepository @Inject constructor(
    private val db: AppDatabase,
    private val shopInventoryDao: ShopInventoryDao,
    private val rewardLedgerDao: RewardLedgerDao,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
    private val authSessionService: AuthSessionService = NoOpAuthSessionService,
    private val syncOutboxRecorder: SyncOutboxRecorder = NoOpSyncOutboxRecorder,
) {
    private val purchaseMutex = Mutex()

    fun observeInventory(): Flow<List<ShopInventoryEntity>> =
        shopInventoryDao.observeAll().distinctUntilChanged()

    fun observeOwnedItemIds(): Flow<Set<String>> =
        shopInventoryDao.observeOwnedItemIds()
            .map { ids -> ids.toSet() }
            .distinctUntilChanged()

    fun observeCoinBalanceSummary(): Flow<AppResult<CoinBalanceSummary>> =
        rewardLedgerDao.observeCoinDeltas()
            .distinctUntilChanged()
            .map { deltas -> lucyCoreClient.summarizeCoinLedger(deltas) }

    suspend fun getCoinBalanceSummary(): AppResult<CoinBalanceSummary> =
        try {
            lucyCoreClient.summarizeCoinLedger(rewardLedgerDao.getCoinDeltas())
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Unable to read coin ledger."))
        }

    suspend fun isItemOwned(itemId: String): Boolean =
        shopInventoryDao.getByItemId(itemId.trim()) != null

    suspend fun purchaseItem(itemId: String): AppResult<ShopPurchaseOutcome> =
        purchaseMutex.withLock {
            if (authSessionService.pendingAccountTransition.value != null) {
                return@withLock AppResult.Failure(
                    AppError.FinancialRule("Choose how to handle your current account data before buying shop items."),
                )
            }
            val normalizedId = itemId.trim()
            val catalogItem = MascotCatalog.shopItemOrNull(normalizedId)
                ?: return@withLock AppResult.Failure(
                    AppError.Validation("This shop item is no longer available."),
                )
            val priceCoins = catalogItem.priceCoins
                ?: return@withLock AppResult.Failure(
                    AppError.Validation("This item cannot be purchased with coins."),
                )

            val outcome = try {
                db.withTransaction {
                    if (authSessionService.pendingAccountTransition.value != null) {
                        throw ShopTransactionAbortException(
                            AppError.FinancialRule("Choose how to handle your current account data before buying shop items."),
                        )
                    }
                    val existingInventory = shopInventoryDao.getByItemId(catalogItem.id)
                    val idempotencyKey = "shop_purchase:${catalogItem.id}"
                    val existingDebit = rewardLedgerDao.existsByIdempotencyKey(idempotencyKey)
                    val alreadyOwned = existingInventory != null || existingDebit

                    val coinSummary = when (
                        val sumRes = lucyCoreClient.summarizeCoinLedger(rewardLedgerDao.getCoinDeltas())
                    ) {
                        is AppResult.Success -> sumRes.data
                        is AppResult.Failure -> throw ShopTransactionAbortException(sumRes.error)
                    }

                    val todayIso = clockProvider.todayIsoLocalDate()
                    val plan = when (
                        val planRes = lucyCoreClient.planCoinPurchase(
                            itemId = catalogItem.id,
                            priceCoins = priceCoins,
                            currentBalance = coinSummary.availableBalance,
                            alreadyOwned = alreadyOwned,
                            localDate = todayIso,
                        )
                    ) {
                        is AppResult.Success -> planRes.data
                        is AppResult.Failure -> throw ShopTransactionAbortException(planRes.error)
                    }

                    val nowMs = clockProvider.nowEpochMs()
                    val rewardEventId = UUID.randomUUID().toString()
                    val rewardEntity = RewardEventEntity(
                        id = rewardEventId,
                        kind = plan.rewardEvent.kind,
                        xp = plan.rewardEvent.xp,
                        coins = plan.rewardEvent.coins,
                        sourceType = plan.rewardEvent.sourceType,
                        sourceId = plan.rewardEvent.sourceId,
                        localDate = plan.rewardEvent.localDate,
                        idempotencyKey = plan.rewardEvent.idempotencyKey,
                        createdAtMs = nowMs,
                    )
                    val insertedRewardRow = rewardLedgerDao.insertRewardEvent(rewardEntity)
                    if (insertedRewardRow == -1L) {
                        throw ShopTransactionAbortException(
                            AppError.FinancialRule("You already own this item."),
                        )
                    }

                    val inventoryEntity = ShopInventoryEntity(
                        itemId = catalogItem.id,
                        category = catalogItem.category.name,
                        priceCoins = plan.priceCoins,
                        rewardEventId = rewardEventId,
                        purchasedAtMs = nowMs,
                    )
                    val insertedInventoryRow = shopInventoryDao.insertIgnore(inventoryEntity)
                    if (insertedInventoryRow == -1L) {
                        throw ShopTransactionAbortException(
                            AppError.FinancialRule("You already own this item."),
                        )
                    }

                    syncOutboxRecorder.recordRewardEventUpsertInTx(rewardEntity, nowMs)
                    syncOutboxRecorder.recordShopInventoryUpsertInTx(inventoryEntity, nowMs)

                    ShopPurchaseOutcome(
                        item = catalogItem,
                        inventoryEntry = inventoryEntity,
                        balanceAfter = plan.balanceAfter,
                    )
                }
            } catch (e: ShopTransactionAbortException) {
                return@withLock AppResult.Failure(e.appError)
            } catch (t: Throwable) {
                return@withLock AppResult.Failure(
                    AppError.Persistence(t.message ?: "Unable to complete shop purchase."),
                )
            }

            syncOutboxRecorder.notifyMutationCommitted()
            AppResult.Success(outcome)
        }

    private class ShopTransactionAbortException(val appError: AppError) : Exception(appError.userMessage)
}
