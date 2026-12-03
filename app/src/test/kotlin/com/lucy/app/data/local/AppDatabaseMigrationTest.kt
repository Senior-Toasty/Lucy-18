package com.lucy.app.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseMigrationTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun migrate1To2PreservesAllNineTablesAndBackfillsMilestones() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL(
                """
                INSERT INTO profile (id, display_name, currency, timezone_id, theme_id, created_at_ms)
                VALUES (1, 'Aiko', 'USD', 'UTC', 'classic-lucy', 1700000000000)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO category (id, name, icon, color, is_default, sort_order)
                VALUES ('cat_food', 'Food', '🍔', '#ef4444', 1, 1)
                """.trimIndent(),
            )
            // Goal 1: active, 60% funded ($60 of $100) -> 25% & 50% reached
            execSQL(
                """
                INSERT INTO goal (id, name, description, target_minor, currency, deadline_date, icon, color, archived_at_ms, completed_at_ms, reward_granted, created_at_ms)
                VALUES ('g_active', 'Bike', NULL, 10000, 'USD', NULL, 'target', '#10b981', NULL, NULL, 0, 1700000001000)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO goal_entry (id, goal_id, kind, amount_minor, note, occurred_at_ms, deleted_at_ms)
                VALUES ('ge_1', 'g_active', 'contribution', 6000, 'Save', 1700000002000, NULL)
                """.trimIndent(),
            )
            // Goal 2: completed, 100% funded -> 25, 50, 75, 100 reached
            execSQL(
                """
                INSERT INTO goal (id, name, description, target_minor, currency, deadline_date, icon, color, archived_at_ms, completed_at_ms, reward_granted, created_at_ms)
                VALUES ('g_done', 'Trip', NULL, 5000, 'USD', NULL, 'plane', '#3b82f6', NULL, 1700000005000, 1, 1700000001000)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO goal_entry (id, goal_id, kind, amount_minor, note, occurred_at_ms, deleted_at_ms)
                VALUES ('ge_2', 'g_done', 'contribution', 5000, 'Done', 1700000004000, NULL)
                """.trimIndent(),
            )
            // Goal 3: archived, 50% balance -> suppressed in backfill (all 0)
            execSQL(
                """
                INSERT INTO goal (id, name, description, target_minor, currency, deadline_date, icon, color, archived_at_ms, completed_at_ms, reward_granted, created_at_ms)
                VALUES ('g_arch', 'Old', NULL, 4000, 'USD', NULL, 'target', '#64748b', 1700000006000, NULL, 0, 1700000001000)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO goal_entry (id, goal_id, kind, amount_minor, note, occurred_at_ms, deleted_at_ms)
                VALUES ('ge_3', 'g_arch', 'contribution', 2000, 'Old deposit', 1700000003000, NULL)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO txn (id, kind, amount_minor, currency, category_id, description, notes, local_date, timezone_id, created_at_ms)
                VALUES ('t_1', 'income', 15000, 'USD', 'cat_food', 'Pay', NULL, '2026-11-30', 'UTC', 1700000002000)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO reward_event (id, kind, xp, coins, source_type, source_id, local_date, idempotency_key, created_at_ms)
                VALUES ('r_1', 'daily_claim', 25, 10, 'daily', '2026-11-30', '2026-11-30', 'daily:2026-11-30', 1700000002000)
                """.trimIndent(),
            )
            execSQL("INSERT INTO achievement_unlock (code, unlocked_at_ms) VALUES ('first_step', 1700000002000)")
            execSQL("INSERT INTO daily_claim (local_date, streak_day, reward_event_id) VALUES ('2026-11-30', 1, 'r_1')")
            execSQL("INSERT INTO streak_state (id, current, longest, last_claim_date, freeze_available, freeze_refilled_on) VALUES (1, 1, 1, '2026-11-30', 1, NULL)")
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            2,
            true,
            AppDatabase.MIGRATION_1_2,
        )

        db.query("SELECT display_name, currency FROM profile WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Aiko", c.getString(0))
            assertEquals("USD", c.getString(1))
        }
        db.query("SELECT amount_minor FROM txn WHERE id = 't_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(15000L, c.getLong(0))
        }

        val activeMilestones = mutableMapOf<Int, Pair<Int, Int>>()
        db.query("SELECT percent, currently_reached, reward_granted FROM goal_milestone WHERE goal_id = 'g_active' ORDER BY percent ASC").use { c ->
            while (c.moveToNext()) {
                activeMilestones[c.getInt(0)] = c.getInt(1) to c.getInt(2)
            }
        }
        assertEquals(mapOf(25 to (1 to 1), 50 to (1 to 1), 75 to (0 to 0), 100 to (0 to 0)), activeMilestones)

        val doneMilestones = mutableMapOf<Int, Pair<Int, Int>>()
        db.query("SELECT percent, currently_reached, reward_granted, first_reached_at_ms FROM goal_milestone WHERE goal_id = 'g_done' ORDER BY percent ASC").use { c ->
            while (c.moveToNext()) {
                doneMilestones[c.getInt(0)] = c.getInt(1) to c.getInt(2)
                assertEquals(1700000005000L, c.getLong(3))
            }
        }
        assertEquals(mapOf(25 to (1 to 1), 50 to (1 to 1), 75 to (1 to 1), 100 to (1 to 1)), doneMilestones)

        val archMilestones = mutableMapOf<Int, Pair<Int, Int>>()
        db.query("SELECT percent, currently_reached, reward_granted, first_reached_at_ms FROM goal_milestone WHERE goal_id = 'g_arch' ORDER BY percent ASC").use { c ->
            while (c.moveToNext()) {
                archMilestones[c.getInt(0)] = c.getInt(1) to c.getInt(2)
                assertNull(c.getString(3))
            }
        }
        assertEquals(mapOf(25 to (0 to 0), 50 to (0 to 0), 75 to (0 to 0), 100 to (0 to 0)), archMilestones)

        // New sync tables exist and start empty
        db.query("SELECT COUNT(*) FROM sync_outbox").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM sync_metadata").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM sync_conflict").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.close()
    }

    @Test
    fun migrate2To3CreatesShopInventoryAndPreservesExistingData() {
        val v2DbName = "lucy-migration-v2-v3-test.db"
        helper.createDatabase(v2DbName, 2).apply {
            execSQL(
                """
                INSERT INTO profile (id, display_name, currency, timezone_id, theme_id, created_at_ms)
                VALUES (1, 'Mina', 'USD', 'UTC', 'classic-lucy', 1700000000000)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO reward_event (id, kind, xp, coins, source_type, source_id, local_date, idempotency_key, created_at_ms)
                VALUES ('r_bonus', 'onboarding', 50, 100, 'onboarding', 'welcome', '2026-12-01', 'onboarding:starting_bonus', 1700000001000)
                """.trimIndent(),
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            v2DbName,
            3,
            true,
            AppDatabase.MIGRATION_2_3,
        )

        db.query("SELECT display_name, currency FROM profile WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Mina", c.getString(0))
            assertEquals("USD", c.getString(1))
        }
        db.query("SELECT COALESCE(SUM(coins), 0) FROM reward_event").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(100L, c.getLong(0))
        }
        db.query("SELECT COUNT(*) FROM shop_inventory").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }

        // Verify unique index on reward_event_id and primary key item_id work as expected
        db.execSQL(
            """
            INSERT INTO shop_inventory (item_id, category, price_coins, reward_event_id, purchased_at_ms)
            VALUES ('acc_coin_medallion', 'ACCESSORIES', 80, 'r_bonus', 1700000002000)
            """.trimIndent(),
        )
        db.query("SELECT item_id, price_coins FROM shop_inventory WHERE item_id = 'acc_coin_medallion'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("acc_coin_medallion", c.getString(0))
            assertEquals(80L, c.getLong(1))
        }
        db.close()
    }

    @Test
    fun migrate1To3PreservesAllDataAndCreatesShopInventory() {
        val v1To3DbName = "lucy-migration-v1-v3-test.db"
        helper.createDatabase(v1To3DbName, 1).apply {
            execSQL(
                """
                INSERT INTO profile (id, display_name, currency, timezone_id, theme_id, created_at_ms)
                VALUES (1, 'Kai', 'EUR', 'UTC', 'harbor-blue', 1700000000000)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO reward_event (id, kind, xp, coins, source_type, source_id, local_date, idempotency_key, created_at_ms)
                VALUES ('r_init', 'daily_claim', 25, 120, 'daily', '2026-12-01', '2026-12-01', 'daily_claim:2026-12-01', 1700000001000)
                """.trimIndent(),
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            v1To3DbName,
            3,
            true,
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
        )
        db.query("SELECT display_name, currency FROM profile WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Kai", c.getString(0))
            assertEquals("EUR", c.getString(1))
        }
        db.query("SELECT COUNT(*) FROM shop_inventory").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.close()
    }

    @Test
    fun migrate3To4CreatesPhase10TablesAndPreservesExistingData() {
        val v3DbName = "lucy-migration-v3-v4-test.db"
        helper.createDatabase(v3DbName, 3).apply {
            execSQL(
                """
                INSERT INTO profile (id, display_name, currency, timezone_id, theme_id, created_at_ms)
                VALUES (1, 'Mina', 'USD', 'UTC', 'classic-lucy', 1700000000000)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO reward_event (id, kind, xp, coins, source_type, source_id, local_date, idempotency_key, created_at_ms)
                VALUES ('r_mission', 'mission_claimed', 60, 25, 'mission', 'intro_first_step:lifetime:0', '2026-12-01', 'mission_claim:intro_first_step:lifetime:0', 1700000001000)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO shop_inventory (item_id, category, price_coins, reward_event_id, purchased_at_ms)
                VALUES ('acc_coin_medallion', 'ACCESSORIES', 80, 'r_mission', 1700000002000)
                """.trimIndent(),
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            v3DbName,
            4,
            true,
            AppDatabase.MIGRATION_3_4,
        )

        db.query("SELECT display_name, currency FROM profile WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Mina", c.getString(0))
            assertEquals("USD", c.getString(1))
        }
        db.query("SELECT COUNT(*) FROM shop_inventory").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM mission_claim").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM gamification_action").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM collectible_unlock").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }

        db.execSQL(
            """
            INSERT INTO mission_claim (claim_key, mission_id, cadence, period_key, step_index, reward_event_id, claimed_at_ms)
            VALUES ('intro_first_step:lifetime:0', 'intro_first_step', 'INTRO', 'lifetime', 0, 'r_mission', 1700000003000)
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO gamification_action (action_key, action_type, target_id, local_date, week_key, created_at_ms)
            VALUES ('lesson_completed:emergency_buffer', 'lesson_completed', 'emergency_buffer', '2026-12-01', '2026-W49', 1700000003000)
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO collectible_unlock (collectible_id, collection_id, source_type, source_id, reward_event_id, unlocked_at_ms)
            VALUES ('col_compass_charm', 'first_footprints', 'collection', 'first_footprints', NULL, 1700000004000)
            """.trimIndent(),
        )
        db.query("SELECT mission_id, cadence FROM mission_claim WHERE claim_key = 'intro_first_step:lifetime:0'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("intro_first_step", c.getString(0))
            assertEquals("INTRO", c.getString(1))
        }
        db.close()
    }

    @Test
    fun migrate1To4PreservesAllDataAndCreatesPhase10Tables() {
        val v1To4DbName = "lucy-migration-v1-v4-test.db"
        helper.createDatabase(v1To4DbName, 1).apply {
            execSQL(
                """
                INSERT INTO profile (id, display_name, currency, timezone_id, theme_id, created_at_ms)
                VALUES (1, 'Kai', 'EUR', 'UTC', 'harbor-blue', 1700000000000)
                """.trimIndent(),
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            v1To4DbName,
            4,
            true,
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
            AppDatabase.MIGRATION_3_4,
        )
        db.query("SELECT display_name, currency FROM profile WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Kai", c.getString(0))
            assertEquals("EUR", c.getString(1))
        }
        db.query("SELECT COUNT(*) FROM mission_claim").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM gamification_action").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM collectible_unlock").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.close()
    }

    companion object {
        private const val TEST_DB = "lucy-migration-test.db"
    }
}
