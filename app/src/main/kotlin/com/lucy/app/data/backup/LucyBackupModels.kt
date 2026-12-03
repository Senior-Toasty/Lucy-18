package com.lucy.app.data.backup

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
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.UserPreferences
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LucyBackupDocument(
    val format: String = SUPPORTED_FORMAT,
    @SerialName("schema_version") val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    @SerialName("app_version") val appVersion: String,
    @SerialName("exported_at_ms") val exportedAtMs: Long,
    @SerialName("timezone_id") val timezoneId: String,
    val preferences: BackupPreferences? = null,
    val profile: BackupProfile? = null,
    val categories: List<BackupCategory> = emptyList(),
    val goals: List<BackupGoal> = emptyList(),
    @SerialName("goal_entries") val goalEntries: List<BackupGoalEntry> = emptyList(),
    @SerialName("goal_milestones") val goalMilestones: List<BackupGoalMilestone> = emptyList(),
    val transactions: List<BackupTransaction> = emptyList(),
    @SerialName("reward_events") val rewardEvents: List<BackupRewardEvent> = emptyList(),
    @SerialName("achievement_unlocks") val achievementUnlocks: List<BackupAchievementUnlock> = emptyList(),
    @SerialName("daily_claims") val dailyClaims: List<BackupDailyClaim> = emptyList(),
    @SerialName("streak_state") val streakState: BackupStreakState? = null,
    @SerialName("shop_inventory") val shopInventory: List<BackupShopInventoryItem> = emptyList(),
    @SerialName("mission_claims") val missionClaims: List<BackupMissionClaim> = emptyList(),
    @SerialName("gamification_actions") val gamificationActions: List<BackupGamificationAction> = emptyList(),
    @SerialName("collectible_unlocks") val collectibleUnlocks: List<BackupCollectibleUnlock> = emptyList(),
) {
    companion object {
        const val SUPPORTED_FORMAT = "lucy_backup"
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class BackupPreferences(
    @SerialName("theme_id") val themeId: String,
    @SerialName("appearance_mode") val appearanceMode: String = "system",
    @SerialName("custom_theme_color_hex") val customThemeColorHex: String? = null,
    @SerialName("tutorial_done") val tutorialDone: Boolean = false,
    @SerialName("motion_preference") val motionPreference: String,
    @SerialName("sound_enabled") val soundEnabled: Boolean = true,
    @SerialName("haptics_enabled") val hapticsEnabled: Boolean = true,
    @SerialName("particles_enabled") val particlesEnabled: Boolean = true,
    @SerialName("daily_reminder_enabled") val dailyReminderEnabled: Boolean = false,
    @SerialName("daily_reminder_hour") val dailyReminderHour: Int = UserPreferences.DEFAULT_REMINDER_HOUR,
    @SerialName("goal_reminder_enabled") val goalReminderEnabled: Boolean = false,
)

@Serializable
data class BackupProfile(
    @SerialName("display_name") val displayName: String,
    val currency: String,
    @SerialName("timezone_id") val timezoneId: String,
    @SerialName("theme_id") val themeId: String,
    @SerialName("created_at_ms") val createdAtMs: Long,
)

@Serializable
data class BackupCategory(
    val id: String,
    val name: String,
    val icon: String,
    val color: String,
    @SerialName("is_default") val isDefault: Boolean,
    @SerialName("sort_order") val sortOrder: Int,
)

@Serializable
data class BackupGoal(
    val id: String,
    val name: String,
    val description: String? = null,
    @SerialName("target_minor") val targetMinor: Long,
    val currency: String,
    @SerialName("deadline_date") val deadlineDate: String? = null,
    val icon: String,
    val color: String,
    @SerialName("archived_at_ms") val archivedAtMs: Long? = null,
    @SerialName("completed_at_ms") val completedAtMs: Long? = null,
    @SerialName("reward_granted") val rewardGranted: Boolean = false,
    @SerialName("created_at_ms") val createdAtMs: Long,
)

@Serializable
data class BackupGoalEntry(
    val id: String,
    @SerialName("goal_id") val goalId: String,
    val kind: String,
    @SerialName("amount_minor") val amountMinor: Long,
    val note: String? = null,
    @SerialName("occurred_at_ms") val occurredAtMs: Long,
    @SerialName("deleted_at_ms") val deletedAtMs: Long? = null,
)

@Serializable
data class BackupGoalMilestone(
    val id: String,
    @SerialName("goal_id") val goalId: String,
    val percent: Int,
    @SerialName("currently_reached") val currentlyReached: Boolean,
    @SerialName("reward_granted") val rewardGranted: Boolean,
    @SerialName("first_reached_at_ms") val firstReachedAtMs: Long? = null,
    @SerialName("last_reached_at_ms") val lastReachedAtMs: Long? = null,
    @SerialName("reward_event_id") val rewardEventId: String? = null,
    @SerialName("updated_at_ms") val updatedAtMs: Long,
)

@Serializable
data class BackupTransaction(
    val id: String,
    val kind: String,
    @SerialName("amount_minor") val amountMinor: Long,
    val currency: String,
    @SerialName("category_id") val categoryId: String? = null,
    val description: String,
    val notes: String? = null,
    @SerialName("local_date") val localDate: String,
    @SerialName("timezone_id") val timezoneId: String,
    @SerialName("created_at_ms") val createdAtMs: Long,
)

@Serializable
data class BackupRewardEvent(
    val id: String,
    val kind: String,
    val xp: Long,
    val coins: Long,
    @SerialName("source_type") val sourceType: String,
    @SerialName("source_id") val sourceId: String,
    @SerialName("local_date") val localDate: String,
    @SerialName("idempotency_key") val idempotencyKey: String,
    @SerialName("created_at_ms") val createdAtMs: Long,
)

@Serializable
data class BackupAchievementUnlock(
    val code: String,
    @SerialName("unlocked_at_ms") val unlockedAtMs: Long,
)

@Serializable
data class BackupDailyClaim(
    @SerialName("local_date") val localDate: String,
    @SerialName("streak_day") val streakDay: Int,
    @SerialName("reward_event_id") val rewardEventId: String,
)

@Serializable
data class BackupStreakState(
    val current: Int,
    val longest: Int,
    @SerialName("last_claim_date") val lastClaimDate: String? = null,
    @SerialName("freeze_available") val freezeAvailable: Boolean = true,
    @SerialName("freeze_refilled_on") val freezeRefilledOn: String? = null,
)

@Serializable
data class BackupShopInventoryItem(
    @SerialName("item_id") val itemId: String,
    val category: String,
    @SerialName("price_coins") val priceCoins: Long,
    @SerialName("reward_event_id") val rewardEventId: String,
    @SerialName("purchased_at_ms") val purchasedAtMs: Long,
)

@Serializable
data class BackupMissionClaim(
    @SerialName("claim_key") val claimKey: String,
    @SerialName("mission_id") val missionId: String,
    val cadence: String,
    @SerialName("period_key") val periodKey: String,
    @SerialName("step_index") val stepIndex: Int,
    @SerialName("reward_event_id") val rewardEventId: String,
    @SerialName("claimed_at_ms") val claimedAtMs: Long,
)

@Serializable
data class BackupGamificationAction(
    @SerialName("action_key") val actionKey: String,
    @SerialName("action_type") val actionType: String,
    @SerialName("target_id") val targetId: String,
    @SerialName("local_date") val localDate: String,
    @SerialName("week_key") val weekKey: String,
    @SerialName("created_at_ms") val createdAtMs: Long,
)

@Serializable
data class BackupCollectibleUnlock(
    @SerialName("collectible_id") val collectibleId: String,
    @SerialName("collection_id") val collectionId: String? = null,
    @SerialName("source_type") val sourceType: String,
    @SerialName("source_id") val sourceId: String,
    @SerialName("reward_event_id") val rewardEventId: String? = null,
    @SerialName("unlocked_at_ms") val unlockedAtMs: Long,
)

data class BackupPreview(
    val schemaVersion: Int,
    val exportedAtMs: Long,
    val profileName: String?,
    val profileCurrency: String?,
    val categoryCount: Int,
    val goalCount: Int,
    val goalEntryCount: Int,
    val transactionCount: Int,
    val rewardEventCount: Int,
    val achievementCount: Int,
    val dailyClaimCount: Int,
    val earliestTransactionDate: String?,
    val latestTransactionDate: String?,
    val shopInventoryCount: Int = 0,
    val missionClaimCount: Int = 0,
    val collectibleCount: Int = 0,
)

data class ValidatedBackup(
    val preview: BackupPreview,
    val preferences: UserPreferences?,
    val profile: ProfileEntity?,
    val categories: List<CategoryEntity>,
    val goals: List<GoalEntity>,
    val goalEntries: List<GoalEntryEntity>,
    val goalMilestones: List<GoalMilestoneEntity>,
    val transactions: List<TransactionEntity>,
    val rewardEvents: List<RewardEventEntity>,
    val achievementUnlocks: List<AchievementUnlockEntity>,
    val dailyClaims: List<DailyClaimEntity>,
    val streakState: StreakStateEntity?,
    val shopInventory: List<ShopInventoryEntity> = emptyList(),
    val missionClaims: List<MissionClaimEntity> = emptyList(),
    val gamificationActions: List<GamificationActionEntity> = emptyList(),
    val collectibleUnlocks: List<CollectibleUnlockEntity> = emptyList(),
)

