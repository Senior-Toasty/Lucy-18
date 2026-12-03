package com.lucy.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProfileEntity::class,
        CategoryEntity::class,
        GoalEntity::class,
        GoalEntryEntity::class,
        GoalMilestoneEntity::class,
        TransactionEntity::class,
        RewardEventEntity::class,
        AchievementUnlockEntity::class,
        DailyClaimEntity::class,
        StreakStateEntity::class,
        SyncOutboxEntity::class,
        SyncMetadataEntity::class,
        SyncConflictEntity::class,
        ShopInventoryEntity::class,
        MissionClaimEntity::class,
        GamificationActionEntity::class,
        CollectibleUnlockEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun categoryDao(): CategoryDao
    abstract fun goalDao(): GoalDao
    abstract fun goalMilestoneDao(): GoalMilestoneDao
    abstract fun transactionDao(): TransactionDao
    abstract fun rewardLedgerDao(): RewardLedgerDao
    abstract fun achievementDao(): AchievementDao
    abstract fun dailyClaimDao(): DailyClaimDao
    abstract fun streakStateDao(): StreakStateDao
    abstract fun syncDao(): SyncDao
    abstract fun shopInventoryDao(): ShopInventoryDao
    abstract fun missionClaimDao(): MissionClaimDao
    abstract fun gamificationActionDao(): GamificationActionDao
    abstract fun collectibleUnlockDao(): CollectibleUnlockDao

    companion object {
        const val DATABASE_NAME = "lucy.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goal_milestone` (
                        `id` TEXT NOT NULL,
                        `goal_id` TEXT NOT NULL,
                        `percent` INTEGER NOT NULL,
                        `currently_reached` INTEGER NOT NULL,
                        `reward_granted` INTEGER NOT NULL,
                        `first_reached_at_ms` INTEGER,
                        `last_reached_at_ms` INTEGER,
                        `reward_event_id` TEXT,
                        `updated_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`goal_id`) REFERENCES `goal`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_goal_milestone_goal_id_percent` ON `goal_milestone` (`goal_id`, `percent`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_outbox` (
                        `op_id` TEXT NOT NULL,
                        `entity_type` TEXT NOT NULL,
                        `entity_id` TEXT NOT NULL,
                        `operation` TEXT NOT NULL,
                        `payload_json` TEXT NOT NULL,
                        `payload_hash` TEXT NOT NULL,
                        `base_version` INTEGER NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `attempt_count` INTEGER NOT NULL,
                        `last_error` TEXT,
                        `next_retry_at_ms` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        PRIMARY KEY(`op_id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sync_outbox_status_next_retry_at_ms` ON `sync_outbox` (`status`, `next_retry_at_ms`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sync_outbox_entity_type_entity_id` ON `sync_outbox` (`entity_type`, `entity_id`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_metadata` (
                        `entity_key` TEXT NOT NULL,
                        `entity_type` TEXT NOT NULL,
                        `entity_id` TEXT NOT NULL,
                        `remote_version` INTEGER NOT NULL,
                        `last_synced_hash` TEXT,
                        `last_synced_at_ms` INTEGER,
                        `deleted_tombstone_at_ms` INTEGER,
                        `account_uid` TEXT,
                        PRIMARY KEY(`entity_key`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sync_metadata_entity_type_deleted_tombstone_at_ms` ON `sync_metadata` (`entity_type`, `deleted_tombstone_at_ms`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_conflict` (
                        `id` TEXT NOT NULL,
                        `entity_type` TEXT NOT NULL,
                        `entity_id` TEXT NOT NULL,
                        `display_label` TEXT NOT NULL,
                        `local_json` TEXT NOT NULL,
                        `remote_json` TEXT NOT NULL,
                        `local_updated_at_ms` INTEGER NOT NULL,
                        `remote_updated_at_ms` INTEGER NOT NULL,
                        `remote_version` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `detected_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )

                // Deterministically backfill initial F-32 milestone rows for existing goals from their persisted v1 ledger
                for (pct in listOf(25, 50, 75, 100)) {
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO `goal_milestone` (
                            `id`, `goal_id`, `percent`, `currently_reached`, `reward_granted`,
                            `first_reached_at_ms`, `last_reached_at_ms`, `reward_event_id`, `updated_at_ms`
                        )
                        SELECT
                            g.`id` || ':$pct',
                            g.`id`,
                            $pct,
                            CASE
                                WHEN g.`archived_at_ms` IS NULL
                                    AND g.`target_minor` > 0
                                    AND COALESCE(
                                        (SELECT SUM(CASE WHEN ge.`kind` = 'contribution' THEN ge.`amount_minor` ELSE -ge.`amount_minor` END)
                                         FROM `goal_entry` ge
                                         WHERE ge.`goal_id` = g.`id` AND ge.`deleted_at_ms` IS NULL),
                                        0
                                    ) >= ((g.`target_minor` * $pct + 99) / 100)
                                THEN 1 ELSE 0
                            END,
                            CASE
                                WHEN g.`archived_at_ms` IS NULL
                                    AND g.`target_minor` > 0
                                    AND COALESCE(
                                        (SELECT SUM(CASE WHEN ge.`kind` = 'contribution' THEN ge.`amount_minor` ELSE -ge.`amount_minor` END)
                                         FROM `goal_entry` ge
                                         WHERE ge.`goal_id` = g.`id` AND ge.`deleted_at_ms` IS NULL),
                                        0
                                    ) >= ((g.`target_minor` * $pct + 99) / 100)
                                THEN 1 ELSE 0
                            END,
                            CASE
                                WHEN g.`archived_at_ms` IS NULL
                                    AND g.`target_minor` > 0
                                    AND COALESCE(
                                        (SELECT SUM(CASE WHEN ge.`kind` = 'contribution' THEN ge.`amount_minor` ELSE -ge.`amount_minor` END)
                                         FROM `goal_entry` ge
                                         WHERE ge.`goal_id` = g.`id` AND ge.`deleted_at_ms` IS NULL),
                                        0
                                    ) >= ((g.`target_minor` * $pct + 99) / 100)
                                THEN COALESCE(g.`completed_at_ms`, g.`created_at_ms`) ELSE NULL
                            END,
                            CASE
                                WHEN g.`archived_at_ms` IS NULL
                                    AND g.`target_minor` > 0
                                    AND COALESCE(
                                        (SELECT SUM(CASE WHEN ge.`kind` = 'contribution' THEN ge.`amount_minor` ELSE -ge.`amount_minor` END)
                                         FROM `goal_entry` ge
                                         WHERE ge.`goal_id` = g.`id` AND ge.`deleted_at_ms` IS NULL),
                                        0
                                    ) >= ((g.`target_minor` * $pct + 99) / 100)
                                THEN COALESCE(g.`completed_at_ms`, g.`created_at_ms`) ELSE NULL
                            END,
                            NULL,
                            COALESCE(g.`completed_at_ms`, g.`created_at_ms`)
                        FROM `goal` g
                        """.trimIndent(),
                    )
                }
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shop_inventory` (
                        `item_id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `price_coins` INTEGER NOT NULL,
                        `reward_event_id` TEXT NOT NULL,
                        `purchased_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`item_id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_shop_inventory_reward_event_id` ON `shop_inventory` (`reward_event_id`)",
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mission_claim` (
                        `claim_key` TEXT NOT NULL,
                        `mission_id` TEXT NOT NULL,
                        `cadence` TEXT NOT NULL,
                        `period_key` TEXT NOT NULL,
                        `step_index` INTEGER NOT NULL,
                        `reward_event_id` TEXT NOT NULL,
                        `claimed_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`claim_key`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_mission_claim_reward_event_id` ON `mission_claim` (`reward_event_id`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mission_claim_mission_id_period_key` ON `mission_claim` (`mission_id`, `period_key`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gamification_action` (
                        `action_key` TEXT NOT NULL,
                        `action_type` TEXT NOT NULL,
                        `target_id` TEXT NOT NULL,
                        `local_date` TEXT NOT NULL,
                        `week_key` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`action_key`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_gamification_action_action_type_local_date` ON `gamification_action` (`action_type`, `local_date`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_gamification_action_action_type_week_key` ON `gamification_action` (`action_type`, `week_key`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `collectible_unlock` (
                        `collectible_id` TEXT NOT NULL,
                        `collection_id` TEXT,
                        `source_type` TEXT NOT NULL,
                        `source_id` TEXT NOT NULL,
                        `reward_event_id` TEXT,
                        `unlocked_at_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`collectible_id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_collectible_unlock_reward_event_id` ON `collectible_unlock` (`reward_event_id`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_collectible_unlock_collection_id` ON `collectible_unlock` (`collection_id`)",
                )
            }
        }

        fun seedCallback(): Callback = object : Callback() {
            override fun onCreate(sqliteDb: SupportSQLiteDatabase) {
                super.onCreate(sqliteDb)
                sqliteDb.beginTransaction()
                try {
                    DefaultCategories.SEED.forEach { cat ->
                        sqliteDb.execSQL(
                            """
                            INSERT OR IGNORE INTO category (id, name, icon, color, is_default, sort_order)
                            VALUES (?, ?, ?, ?, ?, ?)
                            """.trimIndent(),
                            arrayOf<Any>(
                                cat.id,
                                cat.name,
                                cat.icon,
                                cat.color,
                                if (cat.isDefault) 1 else 0,
                                cat.sortOrder,
                            ),
                        )
                    }
                    sqliteDb.setTransactionSuccessful()
                } finally {
                    sqliteDb.endTransaction()
                }
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(seedCallback())
                .build()
    }
}

object DefaultCategories {
    val SEED: List<CategoryEntity> = listOf(
        CategoryEntity("cat_bills", "Bills & Utilities", "⚡", "#f59e0b", true, 1),
        CategoryEntity("cat_education", "Education", "📚", "#3b82f6", true, 2),
        CategoryEntity("cat_entertainment", "Entertainment", "🎬", "#8b5cf6", true, 3),
        CategoryEntity("cat_food", "Food & Dining", "🍔", "#ef4444", true, 4),
        CategoryEntity("cat_freelance", "Freelance", "💻", "#06b6d4", true, 5),
        CategoryEntity("cat_gift", "Gift", "🎁", "#ec4899", true, 6),
        CategoryEntity("cat_groceries", "Groceries", "🛒", "#10b981", true, 7),
        CategoryEntity("cat_healthcare", "Healthcare", "🏥", "#14b8a6", true, 8),
        CategoryEntity("cat_investment", "Investment", "📈", "#22c55e", true, 9),
        CategoryEntity("cat_other", "Other", "📦", "#64748b", true, 10),
        CategoryEntity("cat_salary", "Salary", "💼", "#16a34a", true, 11),
        CategoryEntity("cat_shopping", "Shopping", "🛍️", "#f97316", true, 12),
        CategoryEntity("cat_transport", "Transportation", "🚗", "#6366f1", true, 13),
    )
}
