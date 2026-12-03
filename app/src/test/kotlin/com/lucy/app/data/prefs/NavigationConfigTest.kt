package com.lucy.app.data.prefs

import com.lucy.app.data.cloud.AccountTransitionKind
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.PendingAccountTransition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationConfigTest {

    @Test
    fun defaultConfigHasAllFiveTabsVisibleInStandardOrder() {
        val def = NavigationPreferencesConfig.DEFAULT
        assertEquals(
            listOf(
                NavTabId.HOME,
                NavTabId.TRANSACTIONS,
                NavTabId.GOALS,
                NavTabId.ANALYTICS,
                NavTabId.REWARDS,
            ),
            def.order,
        )
        assertTrue(def.hidden.isEmpty())
        assertEquals(def.order, def.visibleTabs())
        assertTrue(def.hiddenTabs().isEmpty())
        assertTrue(def.isDefault())
        assertFalse(def.canHide(NavTabId.HOME))
        assertTrue(def.canHide(NavTabId.GOALS))
    }

    @Test
    fun hidingRestoringReorderingAndEssentialProtectionWorkDeterministically() {
        var config = NavigationPreferencesConfig.DEFAULT

        // Attempt to hide essential Home tab is safely rejected
        config = config.setTabVisibility(NavTabId.HOME, visible = false)
        assertTrue(config.isVisible(NavTabId.HOME))
        assertTrue(config.isDefault())

        // Hide Goals and Rewards
        config = config
            .setTabVisibility(NavTabId.GOALS, visible = false)
            .setTabVisibility(NavTabId.REWARDS, visible = false)
        assertEquals(
            listOf(NavTabId.HOME, NavTabId.TRANSACTIONS, NavTabId.ANALYTICS),
            config.visibleTabs(),
        )
        assertEquals(listOf(NavTabId.GOALS, NavTabId.REWARDS), config.hiddenTabs())
        assertFalse(config.isDefault())

        // Reorder Analytics ahead of Transactions and move Rewards to index 0
        config = config
            .moveTabBy(NavTabId.ANALYTICS, -2)
            .moveTab(fromIndex = 4, toIndex = 0)
        assertEquals(
            listOf(
                NavTabId.REWARDS,
                NavTabId.HOME,
                NavTabId.ANALYTICS,
                NavTabId.TRANSACTIONS,
                NavTabId.GOALS,
            ),
            config.order,
        )
        assertEquals(listOf(NavTabId.HOME, NavTabId.ANALYTICS, NavTabId.TRANSACTIONS), config.visibleTabs())

        // Restore Goals and confirm order preserves position
        config = config.setTabVisibility(NavTabId.GOALS, visible = true)
        assertEquals(
            listOf(NavTabId.HOME, NavTabId.ANALYTICS, NavTabId.TRANSACTIONS, NavTabId.GOALS),
            config.visibleTabs(),
        )

        // Hiding every non-essential tab keeps Home visible
        config = config
            .setTabVisibility(NavTabId.TRANSACTIONS, false)
            .setTabVisibility(NavTabId.GOALS, false)
            .setTabVisibility(NavTabId.ANALYTICS, false)
            .setTabVisibility(NavTabId.REWARDS, false)
        assertEquals(listOf(NavTabId.HOME), config.visibleTabs())
    }

    @Test
    fun codecRoundTripAndDefensiveFallbacksHandleCorruptOrOutdatedPayloads() {
        val custom = NavigationPreferencesConfig.DEFAULT
            .moveTab(fromIndex = 3, toIndex = 1)
            .setTabVisibility(NavTabId.REWARDS, false)
            .setTabVisibility(NavTabId.GOALS, false)

        val encoded = NavigationConfigCodec.encode(custom)
        assertEquals(custom, NavigationConfigCodec.decodeOrDefault(encoded))

        // Corrupt JSON, blank strings, future/invalid schema versions fall back safely to DEFAULT
        assertEquals(NavigationPreferencesConfig.DEFAULT, NavigationConfigCodec.decodeOrDefault(null))
        assertEquals(NavigationPreferencesConfig.DEFAULT, NavigationConfigCodec.decodeOrDefault(""))
        assertEquals(NavigationPreferencesConfig.DEFAULT, NavigationConfigCodec.decodeOrDefault("{bad json"))
        assertEquals(
            NavigationPreferencesConfig.DEFAULT,
            NavigationConfigCodec.decodeOrDefault("""{"schemaVersion":99,"order":["home"],"hidden":[]}"""),
        )
        assertEquals(
            NavigationPreferencesConfig.DEFAULT,
            NavigationConfigCodec.decodeOrDefault("""{"schemaVersion":1,"order":["unknown_1","unknown_2"],"hidden":["home"]}"""),
        )

        // Partial/outdated tab list with duplicate entries, essential tab in hidden list, and missing tabs repairs safely
        val repaired = NavigationConfigCodec.decodeOrDefault(
            """{"schemaVersion":1,"order":["analytics","analytics","obsolete","home"],"hidden":["home","rewards","ghost_tab"]}""",
        )
        assertEquals(
            listOf(
                NavTabId.ANALYTICS,
                NavTabId.HOME,
                NavTabId.TRANSACTIONS,
                NavTabId.GOALS,
                NavTabId.REWARDS,
            ),
            repaired.order,
        )
        assertEquals(setOf(NavTabId.REWARDS), repaired.hidden)
        assertTrue(repaired.isVisible(NavTabId.HOME))
        assertFalse(repaired.isVisible(NavTabId.REWARDS))
    }

    @Test
    fun accountMapCodecAndScopeResolverEnforceStrictIsolation() {
        val cfgA = NavigationPreferencesConfig.DEFAULT.setTabVisibility(NavTabId.REWARDS, false)
        val cfgB = NavigationPreferencesConfig.DEFAULT.moveTab(4, 0).setTabVisibility(NavTabId.GOALS, false)
        val rawMap = NavigationConfigCodec.encodeAccountMap(mapOf("uid_a" to cfgA, "uid_b" to cfgB))
        val decodedMap = NavigationConfigCodec.decodeAccountMap(rawMap)
        assertEquals(cfgA, decodedMap["uid_a"])
        assertEquals(cfgB, decodedMap["uid_b"])
        assertTrue(NavigationConfigCodec.decodeAccountMap("{corrupt").isEmpty())

        assertNull(
            resolveNavigationOwnerUid(
                authState = CloudAuthState.SignedOut,
                pendingAccountTransition = null,
                lastCloudAccountUid = "uid_a",
            ),
        )
        assertEquals(
            "uid_a",
            resolveNavigationOwnerUid(
                authState = CloudAuthState.SignedIn(CloudAuthUser("uid_a", "a@lucy.test")),
                pendingAccountTransition = null,
                lastCloudAccountUid = null,
            ),
        )
        assertNull(
            resolveNavigationOwnerUid(
                authState = CloudAuthState.SignedIn(CloudAuthUser("uid_b", "b@lucy.test")),
                pendingAccountTransition = PendingAccountTransition(
                    kind = AccountTransitionKind.CROSS_ACCOUNT_SWITCH_REQUIRED,
                    targetUid = "uid_b",
                    targetEmail = "b@lucy.test",
                    previousOwnerUid = "uid_a",
                    localTransactionCount = 2,
                    localGoalCount = 1,
                    isNewAccount = false,
                ),
                lastCloudAccountUid = null,
            ),
        )
        assertEquals(
            "uid_a",
            resolveNavigationOwnerUid(
                authState = CloudAuthState.Loading,
                pendingAccountTransition = null,
                lastCloudAccountUid = "uid_a",
            ),
        )
    }
}
