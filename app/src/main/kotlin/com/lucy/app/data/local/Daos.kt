package com.lucy.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CurrencyTotalsTuple(
    @ColumnInfo(name = "income_minor") val incomeMinor: Long,
    @ColumnInfo(name = "expense_minor") val expenseMinor: Long,
    @ColumnInfo(name = "txn_count") val txnCount: Int,
)

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observeProfile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun getProfile(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)

    @Query("DELETE FROM profile")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category ORDER BY sort_order ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category ORDER BY sort_order ASC, name ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM category WHERE id = :id")
    suspend fun getById(id: String): CategoryEntity?

    @Query("SELECT * FROM category WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByNameIgnoreCase(name: String): CategoryEntity?

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM category")
    suspend fun getMaxSortOrder(): Int

    @Query("SELECT COUNT(*) FROM category")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM category WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM category")
    suspend fun deleteAll()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goal ORDER BY created_at_ms DESC")
    fun observeGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal ORDER BY created_at_ms DESC")
    suspend fun getGoals(): List<GoalEntity>

    @Query("SELECT * FROM goal WHERE id = :goalId")
    fun observeGoal(goalId: String): Flow<GoalEntity?>

    @Query("SELECT * FROM goal WHERE id = :goalId")
    suspend fun getGoal(goalId: String): GoalEntity?

    @Query("SELECT * FROM goal_entry ORDER BY occurred_at_ms ASC, id ASC")
    fun observeAllEntries(): Flow<List<GoalEntryEntity>>

    @Query("SELECT * FROM goal_entry ORDER BY occurred_at_ms ASC, id ASC")
    suspend fun getAllEntries(): List<GoalEntryEntity>

    @Query("SELECT * FROM goal_entry WHERE goal_id = :goalId ORDER BY occurred_at_ms ASC, id ASC")
    fun observeEntriesForGoal(goalId: String): Flow<List<GoalEntryEntity>>

    @Query("SELECT * FROM goal_entry WHERE goal_id = :goalId ORDER BY occurred_at_ms ASC, id ASC")
    suspend fun getEntriesForGoal(goalId: String): List<GoalEntryEntity>

    @Query("SELECT * FROM goal_entry WHERE id = :entryId")
    suspend fun getEntry(entryId: String): GoalEntryEntity?

    @Query("SELECT COUNT(*) FROM goal_entry WHERE kind = 'contribution' AND deleted_at_ms IS NULL")
    suspend fun getContributionCount(): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGoal(goal: GoalEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGoals(goals: List<GoalEntity>)

    @Update
    suspend fun updateGoal(goal: GoalEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: GoalEntryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntries(entries: List<GoalEntryEntity>)

    @Update
    suspend fun updateEntry(entry: GoalEntryEntity)

    @Query("UPDATE goal_entry SET deleted_at_ms = :deletedAtMs WHERE id = :entryId AND deleted_at_ms IS NULL")
    suspend fun softDeleteEntry(entryId: String, deletedAtMs: Long): Int

    @Query("DELETE FROM goal_entry WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: String): Int

    @Query("DELETE FROM goal_entry WHERE goal_id = :goalId")
    suspend fun deleteEntriesForGoal(goalId: String): Int

    @Query("DELETE FROM goal WHERE id = :goalId")
    suspend fun deleteGoalById(goalId: String): Int

    @Query("DELETE FROM goal_entry")
    suspend fun deleteAllEntries()

    @Query("DELETE FROM goal")
    suspend fun deleteAllGoals()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM txn ORDER BY local_date DESC, created_at_ms DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM txn ORDER BY local_date DESC, created_at_ms DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM txn WHERE local_date >= :startIso ORDER BY local_date DESC, created_at_ms DESC")
    fun observeFromDate(startIso: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM txn ORDER BY local_date DESC, created_at_ms DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM txn WHERE id = :id")
    fun observeById(id: String): Flow<TransactionEntity?>

    @Query("SELECT * FROM txn WHERE id = :id")
    suspend fun getById(id: String): TransactionEntity?

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN kind = 'income' THEN amount_minor ELSE 0 END), 0) AS income_minor,
            COALESCE(SUM(CASE WHEN kind = 'expense' THEN amount_minor ELSE 0 END), 0) AS expense_minor,
            COUNT(*) AS txn_count
        FROM txn
        WHERE currency = :currency
        """,
    )
    fun observeTotalsByCurrency(currency: String): Flow<CurrencyTotalsTuple>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN kind = 'income' THEN amount_minor ELSE 0 END), 0) AS income_minor,
            COALESCE(SUM(CASE WHEN kind = 'expense' THEN amount_minor ELSE 0 END), 0) AS expense_minor,
            COUNT(*) AS txn_count
        FROM txn
        WHERE currency = :currency
        """,
    )
    suspend fun getTotalsTupleByCurrency(currency: String): CurrencyTotalsTuple

    @Query("SELECT COALESCE(SUM(amount_minor), 0) FROM txn WHERE kind = :kind AND currency = :currency")
    fun observeTotalByKind(kind: String, currency: String): Flow<Long>

    @Query("SELECT COUNT(*) FROM txn")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM txn")
    suspend fun getCount(): Long

    @Query("SELECT COUNT(*) FROM txn WHERE local_date = :localDate")
    suspend fun getCountOnDate(localDate: String): Long

    @Query("SELECT COUNT(*) FROM txn WHERE local_date >= :startDate AND local_date <= :endDate")
    suspend fun getCountInDateRange(startDate: String, endDate: String): Long

    @Query("SELECT COUNT(*) FROM txn WHERE kind = 'income'")
    suspend fun getIncomeCount(): Long

    @Query("SELECT COUNT(*) FROM txn WHERE kind = 'expense'")
    suspend fun getExpenseCount(): Long

    @Query("SELECT COUNT(DISTINCT local_date) FROM txn")
    suspend fun getDistinctTxnDays(): Int

    @Query("SELECT COUNT(DISTINCT category_id) FROM txn WHERE category_id IS NOT NULL")
    suspend fun getDistinctCategoriesUsed(): Int

    @Query("SELECT COALESCE(SUM(amount_minor), 0) FROM txn WHERE kind = 'income' AND currency = :currency")
    suspend fun getTotalIncomeByCurrency(currency: String): Long

    @Query("SELECT COALESCE(SUM(amount_minor), 0) FROM txn WHERE kind = 'expense' AND currency = :currency")
    suspend fun getTotalExpenseByCurrency(currency: String): Long

    @Query("SELECT DISTINCT currency FROM txn ORDER BY currency ASC")
    fun observeDistinctCurrencies(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(txn: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(txns: List<TransactionEntity>)

    @Update
    suspend fun update(txn: TransactionEntity)

    @Query("DELETE FROM txn WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM txn")
    suspend fun deleteAll()
}

@Dao
interface RewardLedgerDao {
    @Query("SELECT COALESCE(SUM(xp), 0) FROM reward_event")
    fun observeTotalXp(): Flow<Long>

    @Query("SELECT COALESCE(SUM(xp), 0) FROM reward_event")
    suspend fun getTotalXp(): Long

    @Query("SELECT COALESCE(SUM(coins), 0) FROM reward_event")
    fun observeTotalCoins(): Flow<Long>

    @Query("SELECT COALESCE(SUM(coins), 0) FROM reward_event")
    suspend fun getTotalCoins(): Long

    @Query("SELECT COALESCE(SUM(CASE WHEN coins > 0 THEN coins ELSE 0 END), 0) FROM reward_event")
    fun observeCoinsEarned(): Flow<Long>

    @Query("SELECT COALESCE(SUM(CASE WHEN coins > 0 THEN coins ELSE 0 END), 0) FROM reward_event")
    suspend fun getTotalCoinsEarned(): Long

    @Query("SELECT COALESCE(SUM(CASE WHEN coins < 0 THEN -coins ELSE 0 END), 0) FROM reward_event")
    fun observeCoinsSpent(): Flow<Long>

    @Query("SELECT COALESCE(SUM(xp), 0) FROM reward_event WHERE local_date = :localDate AND source_type = :sourceType")
    fun observeXpEarnedOnDateBySource(localDate: String, sourceType: String): Flow<Long>

    @Query("SELECT COALESCE(SUM(xp), 0) FROM reward_event WHERE local_date = :localDate AND source_type = :sourceType")
    suspend fun getXpEarnedOnDateBySource(localDate: String, sourceType: String): Long

    @Query("SELECT COUNT(*) FROM reward_event WHERE local_date = :localDate AND kind = :kind")
    suspend fun getEventCountOnDateByKind(localDate: String, kind: String): Int

    @Query("SELECT COUNT(*) FROM reward_event WHERE local_date = :localDate AND kind = 'goal_milestone' AND (xp > 0 OR coins > 0)")
    suspend fun getRewardedMilestoneCountOnDate(localDate: String): Int

    @Query("SELECT * FROM reward_event ORDER BY created_at_ms DESC, rowid DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int): Flow<List<RewardEventEntity>>

    @Query("SELECT * FROM reward_event ORDER BY created_at_ms ASC, id ASC")
    suspend fun getAllEvents(): List<RewardEventEntity>

    @Query("SELECT coins FROM reward_event ORDER BY created_at_ms ASC, id ASC")
    fun observeCoinDeltas(): Flow<List<Long>>

    @Query("SELECT coins FROM reward_event ORDER BY created_at_ms ASC, id ASC")
    suspend fun getCoinDeltas(): List<Long>

    @Query("SELECT EXISTS(SELECT 1 FROM reward_event WHERE idempotency_key = :key)")
    suspend fun existsByIdempotencyKey(key: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRewardEvent(event: RewardEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(events: List<RewardEventEntity>)

    @Query("DELETE FROM reward_event")
    suspend fun deleteAll()
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievement_unlock ORDER BY unlocked_at_ms DESC")
    fun observeAll(): Flow<List<AchievementUnlockEntity>>

    @Query("SELECT * FROM achievement_unlock ORDER BY unlocked_at_ms ASC, code ASC")
    suspend fun getAll(): List<AchievementUnlockEntity>

    @Query("SELECT code FROM achievement_unlock")
    suspend fun getUnlockedCodes(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(unlock: AchievementUnlockEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(unlocks: List<AchievementUnlockEntity>)

    @Query("DELETE FROM achievement_unlock")
    suspend fun deleteAll()
}

@Dao
interface DailyClaimDao {
    @Query("SELECT * FROM daily_claim ORDER BY local_date DESC")
    fun observeAll(): Flow<List<DailyClaimEntity>>

    @Query("SELECT * FROM daily_claim ORDER BY local_date ASC")
    suspend fun getAll(): List<DailyClaimEntity>

    @Query("SELECT * FROM daily_claim WHERE local_date = :localDate")
    suspend fun getByDate(localDate: String): DailyClaimEntity?

    @Query("SELECT COUNT(*) FROM daily_claim")
    suspend fun getCount(): Int

    @Query("SELECT COUNT(*) FROM daily_claim WHERE local_date >= :startDate AND local_date <= :endDate")
    suspend fun getCountInDateRange(startDate: String, endDate: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(claim: DailyClaimEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(claims: List<DailyClaimEntity>)

    @Query("DELETE FROM daily_claim")
    suspend fun deleteAll()
}

@Dao
interface StreakStateDao {
    @Query("SELECT * FROM streak_state WHERE id = 1")
    fun observe(): Flow<StreakStateEntity?>

    @Query("SELECT * FROM streak_state WHERE id = 1")
    suspend fun get(): StreakStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: StreakStateEntity)

    @Query("DELETE FROM streak_state")
    suspend fun deleteAll()
}

@Dao
interface GoalMilestoneDao {
    @Query("SELECT * FROM goal_milestone ORDER BY goal_id ASC, percent ASC")
    fun observeAll(): Flow<List<GoalMilestoneEntity>>

    @Query("SELECT * FROM goal_milestone ORDER BY goal_id ASC, percent ASC")
    suspend fun getAll(): List<GoalMilestoneEntity>

    @Query("SELECT * FROM goal_milestone WHERE goal_id = :goalId ORDER BY percent ASC")
    fun observeForGoal(goalId: String): Flow<List<GoalMilestoneEntity>>

    @Query("SELECT * FROM goal_milestone WHERE goal_id = :goalId ORDER BY percent ASC")
    suspend fun getForGoal(goalId: String): List<GoalMilestoneEntity>

    @Query("SELECT * FROM goal_milestone WHERE id = :id")
    suspend fun getById(id: String): GoalMilestoneEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(milestones: List<GoalMilestoneEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(milestone: GoalMilestoneEntity)

    @Query("DELETE FROM goal_milestone WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM goal_milestone WHERE goal_id = :goalId")
    suspend fun deleteForGoal(goalId: String)

    @Query("DELETE FROM goal_milestone")
    suspend fun deleteAll()
}

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_outbox ORDER BY created_at_ms ASC")
    fun observeOutbox(): Flow<List<SyncOutboxEntity>>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status IN ('PENDING', 'FAILED', 'IN_FLIGHT')")
    fun observePendingOutboxCount(): Flow<Int>

    @Query("SELECT * FROM sync_outbox WHERE status IN ('PENDING', 'FAILED') AND next_retry_at_ms <= :nowMs ORDER BY created_at_ms ASC")
    suspend fun getReadyOutbox(nowMs: Long): List<SyncOutboxEntity>

    @Query("SELECT * FROM sync_outbox WHERE entity_type = :entityType AND entity_id = :entityId")
    suspend fun getOutboxForEntity(entityType: String, entityId: String): List<SyncOutboxEntity>

    @Query("SELECT * FROM sync_outbox ORDER BY created_at_ms ASC")
    suspend fun getAllOutbox(): List<SyncOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOutbox(op: SyncOutboxEntity)

    @Query("DELETE FROM sync_outbox WHERE op_id = :opId")
    suspend fun deleteOutboxById(opId: String)

    @Query("DELETE FROM sync_outbox WHERE entity_type = :entityType AND entity_id = :entityId")
    suspend fun deleteOutboxForEntity(entityType: String, entityId: String)

    @Query("DELETE FROM sync_outbox")
    suspend fun clearOutbox()

    @Query("SELECT * FROM sync_metadata WHERE entity_key = :entityKey")
    suspend fun getMetadata(entityKey: String): SyncMetadataEntity?

    @Query("SELECT * FROM sync_metadata")
    suspend fun getAllMetadata(): List<SyncMetadataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(metadata: SyncMetadataEntity)

    @Query("DELETE FROM sync_metadata WHERE entity_key = :entityKey")
    suspend fun deleteMetadata(entityKey: String)

    @Query("DELETE FROM sync_metadata")
    suspend fun clearAllMetadata()

    @Query("SELECT * FROM sync_conflict ORDER BY detected_at_ms DESC")
    fun observeConflicts(): Flow<List<SyncConflictEntity>>

    @Query("SELECT COUNT(*) FROM sync_conflict")
    fun observeConflictCount(): Flow<Int>

    @Query("SELECT * FROM sync_conflict ORDER BY detected_at_ms DESC")
    suspend fun getAllConflicts(): List<SyncConflictEntity>

    @Query("SELECT * FROM sync_conflict WHERE id = :id")
    suspend fun getConflict(id: String): SyncConflictEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConflict(conflict: SyncConflictEntity)

    @Query("DELETE FROM sync_conflict WHERE id = :id")
    suspend fun deleteConflict(id: String)

    @Query("DELETE FROM sync_conflict")
    suspend fun clearAllConflicts()
}

@Dao
interface ShopInventoryDao {
    @Query("SELECT * FROM shop_inventory ORDER BY purchased_at_ms ASC, item_id ASC")
    fun observeAll(): Flow<List<ShopInventoryEntity>>

    @Query("SELECT item_id FROM shop_inventory ORDER BY purchased_at_ms ASC, item_id ASC")
    fun observeOwnedItemIds(): Flow<List<String>>

    @Query("SELECT * FROM shop_inventory ORDER BY purchased_at_ms ASC, item_id ASC")
    suspend fun getAll(): List<ShopInventoryEntity>

    @Query("SELECT item_id FROM shop_inventory ORDER BY purchased_at_ms ASC, item_id ASC")
    suspend fun getOwnedItemIds(): List<String>

    @Query("SELECT * FROM shop_inventory WHERE item_id = :itemId")
    suspend fun getByItemId(itemId: String): ShopInventoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: ShopInventoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(items: List<ShopInventoryEntity>)

    @Query("DELETE FROM shop_inventory")
    suspend fun deleteAll()
}

@Dao
interface MissionClaimDao {
    @Query("SELECT * FROM mission_claim ORDER BY claimed_at_ms DESC, claim_key ASC")
    fun observeAll(): Flow<List<MissionClaimEntity>>

    @Query("SELECT claim_key FROM mission_claim ORDER BY claimed_at_ms ASC, claim_key ASC")
    fun observeClaimKeys(): Flow<List<String>>

    @Query("SELECT * FROM mission_claim ORDER BY claimed_at_ms ASC, claim_key ASC")
    suspend fun getAll(): List<MissionClaimEntity>

    @Query("SELECT claim_key FROM mission_claim ORDER BY claimed_at_ms ASC, claim_key ASC")
    suspend fun getClaimKeys(): List<String>

    @Query("SELECT * FROM mission_claim WHERE claim_key = :claimKey")
    suspend fun getByClaimKey(claimKey: String): MissionClaimEntity?

    @Query("SELECT COUNT(*) FROM mission_claim")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(claim: MissionClaimEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(claims: List<MissionClaimEntity>)

    @Query("DELETE FROM mission_claim")
    suspend fun deleteAll()
}

@Dao
interface GamificationActionDao {
    @Query("SELECT * FROM gamification_action ORDER BY created_at_ms DESC, action_key ASC")
    fun observeAll(): Flow<List<GamificationActionEntity>>

    @Query("SELECT * FROM gamification_action ORDER BY created_at_ms ASC, action_key ASC")
    suspend fun getAll(): List<GamificationActionEntity>

    @Query("SELECT * FROM gamification_action WHERE action_key = :actionKey")
    suspend fun getByActionKey(actionKey: String): GamificationActionEntity?

    @Query("SELECT COUNT(*) FROM gamification_action WHERE action_type = :actionType")
    suspend fun countByType(actionType: String): Int

    @Query("SELECT COUNT(*) FROM gamification_action WHERE action_type = :actionType AND local_date = :localDate")
    suspend fun countByTypeOnDate(actionType: String, localDate: String): Int

    @Query("SELECT COUNT(*) FROM gamification_action WHERE action_type = :actionType AND week_key = :weekKey")
    suspend fun countByTypeInWeek(actionType: String, weekKey: String): Int

    @Query("SELECT target_id FROM gamification_action WHERE action_type = 'lesson_completed' ORDER BY created_at_ms ASC")
    suspend fun getCompletedLessonIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(action: GamificationActionEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(actions: List<GamificationActionEntity>)

    @Query("DELETE FROM gamification_action")
    suspend fun deleteAll()
}

@Dao
interface CollectibleUnlockDao {
    @Query("SELECT * FROM collectible_unlock ORDER BY unlocked_at_ms DESC, collectible_id ASC")
    fun observeAll(): Flow<List<CollectibleUnlockEntity>>

    @Query("SELECT collectible_id FROM collectible_unlock ORDER BY unlocked_at_ms ASC, collectible_id ASC")
    fun observeUnlockedIds(): Flow<List<String>>

    @Query("SELECT * FROM collectible_unlock ORDER BY unlocked_at_ms ASC, collectible_id ASC")
    suspend fun getAll(): List<CollectibleUnlockEntity>

    @Query("SELECT collectible_id FROM collectible_unlock ORDER BY unlocked_at_ms ASC, collectible_id ASC")
    suspend fun getUnlockedIds(): List<String>

    @Query("SELECT * FROM collectible_unlock WHERE collectible_id = :collectibleId")
    suspend fun getById(collectibleId: String): CollectibleUnlockEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(unlock: CollectibleUnlockEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(unlocks: List<CollectibleUnlockEntity>)

    @Query("DELETE FROM collectible_unlock")
    suspend fun deleteAll()
}

