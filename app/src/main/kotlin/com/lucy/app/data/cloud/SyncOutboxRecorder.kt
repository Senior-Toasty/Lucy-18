package com.lucy.app.data.cloud

import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AchievementUnlockEntity
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.CollectibleUnlockEntity
import com.lucy.app.data.local.DailyClaimEntity
import com.lucy.app.data.local.GamificationActionEntity
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.GoalMilestoneEntity
import com.lucy.app.data.local.MissionClaimEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.local.ShopInventoryEntity
import com.lucy.app.data.local.StreakStateEntity
import com.lucy.app.data.local.SyncDao
import com.lucy.app.data.local.SyncMetadataEntity
import com.lucy.app.data.local.SyncOutboxEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records persistent Room outbox operations inside domain write transactions when cloud sync
 * is consented and enabled. Keeping recording transactionally coupled ensures offline mutations
 * survive process death and synchronize reliably once connectivity returns.
 */
interface SyncOutboxRecorder {
    suspend fun recordProfileUpsertInTx(entity: ProfileEntity, nowMs: Long)
    suspend fun recordCategoryUpsertInTx(entity: CategoryEntity, nowMs: Long)
    suspend fun recordCategoryDeleteInTx(id: String, displayName: String, nowMs: Long)
    suspend fun recordGoalUpsertInTx(entity: GoalEntity, nowMs: Long)
    suspend fun recordGoalDeleteInTx(id: String, name: String, nowMs: Long)
    suspend fun recordGoalEntryUpsertInTx(entity: GoalEntryEntity, nowMs: Long)
    suspend fun recordGoalEntryDeleteInTx(id: String, label: String, nowMs: Long)
    suspend fun recordGoalMilestoneUpsertInTx(entity: GoalMilestoneEntity, nowMs: Long)
    suspend fun recordGoalMilestoneDeleteInTx(id: String, label: String, nowMs: Long)
    suspend fun recordTransactionUpsertInTx(entity: TransactionEntity, nowMs: Long)
    suspend fun recordTransactionDeleteInTx(id: String, description: String, nowMs: Long)
    suspend fun recordRewardEventUpsertInTx(entity: RewardEventEntity, nowMs: Long)
    suspend fun recordAchievementUnlockUpsertInTx(entity: AchievementUnlockEntity, nowMs: Long)
    suspend fun recordDailyClaimUpsertInTx(entity: DailyClaimEntity, nowMs: Long)
    suspend fun recordStreakStateUpsertInTx(entity: StreakStateEntity, nowMs: Long)
    suspend fun recordShopInventoryUpsertInTx(entity: ShopInventoryEntity, nowMs: Long)
    suspend fun recordMissionClaimUpsertInTx(entity: MissionClaimEntity, nowMs: Long)
    suspend fun recordGamificationActionUpsertInTx(entity: GamificationActionEntity, nowMs: Long)
    suspend fun recordCollectibleUnlockUpsertInTx(entity: CollectibleUnlockEntity, nowMs: Long)
    fun notifyMutationCommitted()
}

object NoOpSyncOutboxRecorder : SyncOutboxRecorder {
    override suspend fun recordProfileUpsertInTx(entity: ProfileEntity, nowMs: Long) = Unit
    override suspend fun recordCategoryUpsertInTx(entity: CategoryEntity, nowMs: Long) = Unit
    override suspend fun recordCategoryDeleteInTx(id: String, displayName: String, nowMs: Long) = Unit
    override suspend fun recordGoalUpsertInTx(entity: GoalEntity, nowMs: Long) = Unit
    override suspend fun recordGoalDeleteInTx(id: String, name: String, nowMs: Long) = Unit
    override suspend fun recordGoalEntryUpsertInTx(entity: GoalEntryEntity, nowMs: Long) = Unit
    override suspend fun recordGoalEntryDeleteInTx(id: String, label: String, nowMs: Long) = Unit
    override suspend fun recordGoalMilestoneUpsertInTx(entity: GoalMilestoneEntity, nowMs: Long) = Unit
    override suspend fun recordGoalMilestoneDeleteInTx(id: String, label: String, nowMs: Long) = Unit
    override suspend fun recordTransactionUpsertInTx(entity: TransactionEntity, nowMs: Long) = Unit
    override suspend fun recordTransactionDeleteInTx(id: String, description: String, nowMs: Long) = Unit
    override suspend fun recordRewardEventUpsertInTx(entity: RewardEventEntity, nowMs: Long) = Unit
    override suspend fun recordAchievementUnlockUpsertInTx(entity: AchievementUnlockEntity, nowMs: Long) = Unit
    override suspend fun recordDailyClaimUpsertInTx(entity: DailyClaimEntity, nowMs: Long) = Unit
    override suspend fun recordStreakStateUpsertInTx(entity: StreakStateEntity, nowMs: Long) = Unit
    override suspend fun recordShopInventoryUpsertInTx(entity: ShopInventoryEntity, nowMs: Long) = Unit
    override suspend fun recordMissionClaimUpsertInTx(entity: MissionClaimEntity, nowMs: Long) = Unit
    override suspend fun recordGamificationActionUpsertInTx(entity: GamificationActionEntity, nowMs: Long) = Unit
    override suspend fun recordCollectibleUnlockUpsertInTx(entity: CollectibleUnlockEntity, nowMs: Long) = Unit
    override fun notifyMutationCommitted() = Unit
}

@Singleton
class RoomSyncOutboxRecorder @Inject constructor(
    private val syncDao: SyncDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val syncScheduler: CloudSyncScheduler,
    private val clockProvider: ClockProvider,
) : SyncOutboxRecorder {

    private suspend fun isSyncRecordingActive(): Boolean {
        val prefs = preferencesRepository.preferencesFlow.first()
        val activeUid = prefs.lastCloudAccountUid?.takeIf { it.isNotBlank() } ?: return false
        if (!prefs.cloudConsentAccepted || !prefs.cloudSyncEnabled) return false
        val localOwner = prefs.localLedgerOwnerUid
        return localOwner == null || localOwner == activeUid
    }

    override suspend fun recordProfileUpsertInTx(entity: ProfileEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.PROFILE,
            entityId = "1",
            payload = SyncCodec.profilePayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordCategoryUpsertInTx(entity: CategoryEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.CATEGORY,
            entityId = entity.id,
            payload = SyncCodec.categoryPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordCategoryDeleteInTx(id: String, displayName: String, nowMs: Long) {
        enqueueDeleteIfEnabled(
            type = SyncEntityType.CATEGORY,
            entityId = id,
            displayLabel = "Category: $displayName",
            nowMs = nowMs,
        )
    }

    override suspend fun recordGoalUpsertInTx(entity: GoalEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.GOAL,
            entityId = entity.id,
            payload = SyncCodec.goalPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordGoalDeleteInTx(id: String, name: String, nowMs: Long) {
        enqueueDeleteIfEnabled(
            type = SyncEntityType.GOAL,
            entityId = id,
            displayLabel = "Goal: $name",
            nowMs = nowMs,
        )
    }

    override suspend fun recordGoalEntryUpsertInTx(entity: GoalEntryEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.GOAL_ENTRY,
            entityId = entity.id,
            payload = SyncCodec.goalEntryPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordGoalEntryDeleteInTx(id: String, label: String, nowMs: Long) {
        enqueueDeleteIfEnabled(
            type = SyncEntityType.GOAL_ENTRY,
            entityId = id,
            displayLabel = "Goal Entry: $label",
            nowMs = nowMs,
        )
    }

    override suspend fun recordGoalMilestoneUpsertInTx(entity: GoalMilestoneEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.GOAL_MILESTONE,
            entityId = entity.id,
            payload = SyncCodec.goalMilestonePayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordGoalMilestoneDeleteInTx(id: String, label: String, nowMs: Long) {
        enqueueDeleteIfEnabled(
            type = SyncEntityType.GOAL_MILESTONE,
            entityId = id,
            displayLabel = "Goal Milestone: $label",
            nowMs = nowMs,
        )
    }

    override suspend fun recordTransactionUpsertInTx(entity: TransactionEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.TRANSACTION,
            entityId = entity.id,
            payload = SyncCodec.transactionPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordTransactionDeleteInTx(id: String, description: String, nowMs: Long) {
        enqueueDeleteIfEnabled(
            type = SyncEntityType.TRANSACTION,
            entityId = id,
            displayLabel = "Transaction: $description",
            nowMs = nowMs,
        )
    }

    override suspend fun recordRewardEventUpsertInTx(entity: RewardEventEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.REWARD_EVENT,
            entityId = entity.id,
            payload = SyncCodec.rewardEventPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordAchievementUnlockUpsertInTx(entity: AchievementUnlockEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.ACHIEVEMENT_UNLOCK,
            entityId = entity.code,
            payload = SyncCodec.achievementUnlockPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordDailyClaimUpsertInTx(entity: DailyClaimEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.DAILY_CLAIM,
            entityId = entity.localDate,
            payload = SyncCodec.dailyClaimPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordStreakStateUpsertInTx(entity: StreakStateEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.STREAK_STATE,
            entityId = "1",
            payload = SyncCodec.streakStatePayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordShopInventoryUpsertInTx(entity: ShopInventoryEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.SHOP_INVENTORY,
            entityId = entity.itemId,
            payload = SyncCodec.shopInventoryPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordMissionClaimUpsertInTx(entity: MissionClaimEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.MISSION_CLAIM,
            entityId = entity.claimKey,
            payload = SyncCodec.missionClaimPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordGamificationActionUpsertInTx(entity: GamificationActionEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.GAMIFICATION_ACTION,
            entityId = entity.actionKey,
            payload = SyncCodec.gamificationActionPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override suspend fun recordCollectibleUnlockUpsertInTx(entity: CollectibleUnlockEntity, nowMs: Long) {
        enqueuePayloadIfEnabled(
            type = SyncEntityType.COLLECTIBLE_UNLOCK,
            entityId = entity.collectibleId,
            payload = SyncCodec.collectibleUnlockPayload(entity, nowMs),
            nowMs = nowMs,
        )
    }

    override fun notifyMutationCommitted() {
        syncScheduler.enqueueImmediateSync()
    }

    private suspend fun enqueuePayloadIfEnabled(
        type: SyncEntityType,
        entityId: String,
        payload: SyncPayloadDto,
        nowMs: Long,
    ) {
        if (!isSyncRecordingActive()) return
        val key = SyncEntityType.entityKey(type, entityId)
        val existingMeta = syncDao.getMetadata(key)
        val baseVersion = existingMeta?.remoteVersion ?: 0L
        val payloadJson = SyncCodec.encodePayload(payload)
        val payloadHash = SyncCodec.contentHash(payload)

        // Coalesce unpushed ops for the same entity so rapid edits push only latest authoritative state.
        syncDao.deleteOutboxForEntity(type.storageKey, entityId)
        syncDao.upsertOutbox(
            SyncOutboxEntity(
                opId = UUID.randomUUID().toString(),
                entityType = type.storageKey,
                entityId = entityId,
                operation = SyncOperation.UPSERT.storageValue,
                payloadJson = payloadJson,
                payloadHash = payloadHash,
                baseVersion = baseVersion,
                createdAtMs = nowMs,
                attemptCount = 0,
                lastError = null,
                nextRetryAtMs = nowMs,
                status = SyncOutboxStatus.PENDING.storageValue,
            ),
        )
    }

    private suspend fun enqueueDeleteIfEnabled(
        type: SyncEntityType,
        entityId: String,
        displayLabel: String,
        nowMs: Long,
    ) {
        if (!isSyncRecordingActive()) return
        val key = SyncEntityType.entityKey(type, entityId)
        val existingMeta = syncDao.getMetadata(key)
        val baseVersion = existingMeta?.remoteVersion ?: 0L
        val prefs = preferencesRepository.preferencesFlow.first()
        val payload = SyncCodec.deletePayload(type, entityId, displayLabel, nowMs)
        val payloadJson = SyncCodec.encodePayload(payload)
        val payloadHash = SyncCodec.contentHash(payload)

        syncDao.upsertMetadata(
            SyncMetadataEntity(
                entityKey = key,
                entityType = type.storageKey,
                entityId = entityId,
                remoteVersion = baseVersion,
                lastSyncedHash = existingMeta?.lastSyncedHash,
                lastSyncedAtMs = existingMeta?.lastSyncedAtMs,
                deletedTombstoneAtMs = nowMs,
                accountUid = prefs.lastCloudAccountUid,
            ),
        )
        syncDao.deleteOutboxForEntity(type.storageKey, entityId)
        syncDao.upsertOutbox(
            SyncOutboxEntity(
                opId = UUID.randomUUID().toString(),
                entityType = type.storageKey,
                entityId = entityId,
                operation = SyncOperation.DELETE.storageValue,
                payloadJson = payloadJson,
                payloadHash = payloadHash,
                baseVersion = baseVersion,
                createdAtMs = nowMs,
                attemptCount = 0,
                lastError = null,
                nextRetryAtMs = nowMs,
                status = SyncOutboxStatus.PENDING.storageValue,
            ),
        )
    }
}
