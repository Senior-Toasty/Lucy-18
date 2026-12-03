package com.lucy.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "display_name") val displayName: String,
    val currency: String,
    @ColumnInfo(name = "timezone_id") val timezoneId: String,
    @ColumnInfo(name = "theme_id") val themeId: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
)

@Entity(
    tableName = "category",
    indices = [Index(value = ["name"], unique = true)],
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String,
    val color: String,
    @ColumnInfo(name = "is_default") val isDefault: Boolean,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
)

@Entity(tableName = "goal")
data class GoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String?,
    @ColumnInfo(name = "target_minor") val targetMinor: Long,
    val currency: String,
    @ColumnInfo(name = "deadline_date") val deadlineDate: String?,
    val icon: String,
    val color: String,
    @ColumnInfo(name = "archived_at_ms") val archivedAtMs: Long?,
    @ColumnInfo(name = "completed_at_ms") val completedAtMs: Long?,
    @ColumnInfo(name = "reward_granted") val rewardGranted: Boolean,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
)

@Entity(
    tableName = "goal_entry",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["goal_id", "occurred_at_ms"])],
)
data class GoalEntryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "goal_id") val goalId: String,
    val kind: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val note: String?,
    @ColumnInfo(name = "occurred_at_ms") val occurredAtMs: Long,
    @ColumnInfo(name = "deleted_at_ms") val deletedAtMs: Long?,
)

@Entity(
    tableName = "txn",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["local_date"]),
        Index(value = ["category_id"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val kind: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val currency: String,
    @ColumnInfo(name = "category_id") val categoryId: String?,
    val description: String,
    val notes: String?,
    @ColumnInfo(name = "local_date") val localDate: String,
    @ColumnInfo(name = "timezone_id") val timezoneId: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
)

@Entity(
    tableName = "reward_event",
    indices = [
        Index(value = ["idempotency_key"], unique = true),
        Index(value = ["local_date"]),
    ],
)
data class RewardEventEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val xp: Long,
    val coins: Long,
    @ColumnInfo(name = "source_type") val sourceType: String,
    @ColumnInfo(name = "source_id") val sourceId: String,
    @ColumnInfo(name = "local_date") val localDate: String,
    @ColumnInfo(name = "idempotency_key") val idempotencyKey: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
)

@Entity(tableName = "achievement_unlock")
data class AchievementUnlockEntity(
    @PrimaryKey val code: String,
    @ColumnInfo(name = "unlocked_at_ms") val unlockedAtMs: Long,
)

@Entity(tableName = "daily_claim")
data class DailyClaimEntity(
    @PrimaryKey @ColumnInfo(name = "local_date") val localDate: String,
    @ColumnInfo(name = "streak_day") val streakDay: Int,
    @ColumnInfo(name = "reward_event_id") val rewardEventId: String,
)

@Entity(tableName = "streak_state")
data class StreakStateEntity(
    @PrimaryKey val id: Int = 1,
    val current: Int,
    val longest: Int,
    @ColumnInfo(name = "last_claim_date") val lastClaimDate: String?,
    @ColumnInfo(name = "freeze_available") val freezeAvailable: Boolean,
    @ColumnInfo(name = "freeze_refilled_on") val freezeRefilledOn: String?,
)

@Entity(
    tableName = "goal_milestone",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["goal_id", "percent"], unique = true)],
)
data class GoalMilestoneEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "goal_id") val goalId: String,
    val percent: Int,
    @ColumnInfo(name = "currently_reached") val currentlyReached: Boolean,
    @ColumnInfo(name = "reward_granted") val rewardGranted: Boolean,
    @ColumnInfo(name = "first_reached_at_ms") val firstReachedAtMs: Long?,
    @ColumnInfo(name = "last_reached_at_ms") val lastReachedAtMs: Long?,
    @ColumnInfo(name = "reward_event_id") val rewardEventId: String?,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long,
)

@Entity(
    tableName = "sync_outbox",
    indices = [
        Index(value = ["status", "next_retry_at_ms"]),
        Index(value = ["entity_type", "entity_id"]),
    ],
)
data class SyncOutboxEntity(
    @PrimaryKey @ColumnInfo(name = "op_id") val opId: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    val operation: String,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "payload_hash") val payloadHash: String,
    @ColumnInfo(name = "base_version") val baseVersion: Long,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
    @ColumnInfo(name = "attempt_count") val attemptCount: Int,
    @ColumnInfo(name = "last_error") val lastError: String?,
    @ColumnInfo(name = "next_retry_at_ms") val nextRetryAtMs: Long,
    val status: String,
)

@Entity(
    tableName = "sync_metadata",
    indices = [Index(value = ["entity_type", "deleted_tombstone_at_ms"])],
)
data class SyncMetadataEntity(
    @PrimaryKey @ColumnInfo(name = "entity_key") val entityKey: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    @ColumnInfo(name = "remote_version") val remoteVersion: Long,
    @ColumnInfo(name = "last_synced_hash") val lastSyncedHash: String?,
    @ColumnInfo(name = "last_synced_at_ms") val lastSyncedAtMs: Long?,
    @ColumnInfo(name = "deleted_tombstone_at_ms") val deletedTombstoneAtMs: Long?,
    @ColumnInfo(name = "account_uid") val accountUid: String?,
)

@Entity(tableName = "sync_conflict")
data class SyncConflictEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    @ColumnInfo(name = "display_label") val displayLabel: String,
    @ColumnInfo(name = "local_json") val localJson: String,
    @ColumnInfo(name = "remote_json") val remoteJson: String,
    @ColumnInfo(name = "local_updated_at_ms") val localUpdatedAtMs: Long,
    @ColumnInfo(name = "remote_updated_at_ms") val remoteUpdatedAtMs: Long,
    @ColumnInfo(name = "remote_version") val remoteVersion: Long,
    val reason: String,
    @ColumnInfo(name = "detected_at_ms") val detectedAtMs: Long,
)

@Entity(
    tableName = "shop_inventory",
    indices = [Index(value = ["reward_event_id"], unique = true)],
)
data class ShopInventoryEntity(
    @PrimaryKey @ColumnInfo(name = "item_id") val itemId: String,
    val category: String,
    @ColumnInfo(name = "price_coins") val priceCoins: Long,
    @ColumnInfo(name = "reward_event_id") val rewardEventId: String,
    @ColumnInfo(name = "purchased_at_ms") val purchasedAtMs: Long,
)

@Entity(
    tableName = "mission_claim",
    indices = [
        Index(value = ["reward_event_id"], unique = true),
        Index(value = ["mission_id", "period_key"]),
    ],
)
data class MissionClaimEntity(
    @PrimaryKey @ColumnInfo(name = "claim_key") val claimKey: String,
    @ColumnInfo(name = "mission_id") val missionId: String,
    val cadence: String,
    @ColumnInfo(name = "period_key") val periodKey: String,
    @ColumnInfo(name = "step_index") val stepIndex: Int,
    @ColumnInfo(name = "reward_event_id") val rewardEventId: String,
    @ColumnInfo(name = "claimed_at_ms") val claimedAtMs: Long,
)

@Entity(
    tableName = "gamification_action",
    indices = [
        Index(value = ["action_type", "local_date"]),
        Index(value = ["action_type", "week_key"]),
    ],
)
data class GamificationActionEntity(
    @PrimaryKey @ColumnInfo(name = "action_key") val actionKey: String,
    @ColumnInfo(name = "action_type") val actionType: String,
    @ColumnInfo(name = "target_id") val targetId: String,
    @ColumnInfo(name = "local_date") val localDate: String,
    @ColumnInfo(name = "week_key") val weekKey: String,
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long,
)

@Entity(
    tableName = "collectible_unlock",
    indices = [
        Index(value = ["reward_event_id"], unique = true),
        Index(value = ["collection_id"]),
    ],
)
data class CollectibleUnlockEntity(
    @PrimaryKey @ColumnInfo(name = "collectible_id") val collectibleId: String,
    @ColumnInfo(name = "collection_id") val collectionId: String?,
    @ColumnInfo(name = "source_type") val sourceType: String,
    @ColumnInfo(name = "source_id") val sourceId: String,
    @ColumnInfo(name = "reward_event_id") val rewardEventId: String?,
    @ColumnInfo(name = "unlocked_at_ms") val unlockedAtMs: Long,
)

