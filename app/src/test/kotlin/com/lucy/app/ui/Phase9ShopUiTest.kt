package com.lucy.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.local.ShopInventoryEntity
import com.lucy.app.data.prefs.MascotPreferencesConfig
import com.lucy.app.data.prefs.ThemePreferencesConfig
import com.lucy.app.data.repository.ShopPurchaseOutcome
import com.lucy.app.ui.mascot.MascotCatalog
import com.lucy.app.ui.mascot.MascotCustomizationScreen
import com.lucy.app.ui.mascot.MascotProgressionContext
import com.lucy.app.ui.theme.LucyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class Phase9ShopUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shopFilterLivePreviewCancelAndConfirmedPurchaseFlowWorkEndToEnd() {
        var balance by mutableLongStateOf(140L)
        var owned by mutableStateOf(emptySet<String>())
        var purchaseCalls = 0
        val savedConfigs = mutableListOf<MascotPreferencesConfig>()

        composeRule.setContent {
            LucyTheme(
                themeConfig = ThemePreferencesConfig(themeId = "classic-lucy"),
                mascotConfig = MascotPreferencesConfig.DEFAULT,
                reducedMotion = true,
            ) {
                MascotCustomizationScreen(
                    persistedConfig = MascotPreferencesConfig.DEFAULT,
                    progression = MascotProgressionContext(
                        userLevel = 1,
                        longestStreakDays = 0,
                        unlockedBadgeCodes = emptySet(),
                        ownedShopItemIds = owned,
                    ),
                    coinBalance = balance,
                    onSaveConfig = { cfg ->
                        savedConfigs += cfg
                        AppResult.Success(cfg)
                    },
                    onResetConfig = { AppResult.Success(Unit) },
                    onPurchaseItem = { itemId ->
                        purchaseCalls += 1
                        val item = MascotCatalog.shopItemOrNull(itemId)!!
                        val price = item.priceCoins!!
                        balance -= price
                        owned = owned + item.id
                        AppResult.Success(
                            ShopPurchaseOutcome(
                                item = item,
                                inventoryEntry = ShopInventoryEntity(
                                    itemId = item.id,
                                    category = item.category.name,
                                    priceCoins = price,
                                    rewardEventId = "ev-1",
                                    purchasedAtMs = 1_764_676_800_000L,
                                ),
                                balanceAfter = balance,
                            ),
                        )
                    },
                    onNavigateBack = {},
                )
            }
        }

        // Balance chip displayed in header
        composeRule.onNodeWithTag("mascot_coin_balance_chip").assertIsDisplayed()
        composeRule.onNodeWithText("140 coins").assertIsDisplayed()

        // Filter to Coin Shop shows Royal Mint Hoodie (240 coins) with disabled Need button when balance = 140
        composeRule.onNodeWithTag("mascot_filter_shop").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("mascot_items_list")
            .performScrollToNode(hasTestTag("mascot_item_outfit_royal_mint"))
        composeRule.onNodeWithTag("mascot_buy_outfit_royal_mint").assertIsNotEnabled()

        // Switch to Hairstyles -> Chestnut Bob (80 coins) can be previewed before buying
        composeRule.onNodeWithTag("mascot_category_row")
            .performScrollToNode(hasTestTag("mascot_category_hairstyles"))
        composeRule.onNodeWithTag("mascot_category_hairstyles").performClick()
        composeRule.onNodeWithTag("mascot_item_hair_chestnut_bob").performClick()
        composeRule.onNodeWithTag("mascot_lock_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_apply_button").assertIsNotEnabled()
        assertEquals(0, purchaseCalls)

        // Tap Buy opens explicit confirmation dialog showing price, current balance & balance after purchase
        composeRule.onNodeWithTag("mascot_buy_hair_chestnut_bob").assertIsEnabled().performClick()
        composeRule.onNodeWithTag("shop_purchase_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("shop_confirm_purchase_button").assertIsDisplayed()
        composeRule.onNodeWithText("Balance after purchase").assertIsDisplayed()
        composeRule.onNode(
            hasText("80 coins") and hasAnyAncestor(hasTestTag("shop_purchase_dialog")),
        ).assertIsDisplayed()
        composeRule.onNode(
            hasText("140 coins") and hasAnyAncestor(hasTestTag("shop_purchase_dialog")),
        ).assertIsDisplayed()
        composeRule.onNode(
            hasText("60 coins") and hasAnyAncestor(hasTestTag("shop_purchase_dialog")),
        ).assertIsDisplayed()

        // Cancelling keeps balance and ownership untouched
        composeRule.onNodeWithTag("shop_cancel_purchase_button").performClick()
        composeRule.onNodeWithTag("shop_purchase_dialog").assertDoesNotExist()
        assertEquals(0, purchaseCalls)
        assertEquals(140L, balance)

        // Confirming executes purchase, updates balance & inventory, and enables Apply to equip
        composeRule.onNodeWithTag("mascot_buy_hair_chestnut_bob").performClick()
        composeRule.onNodeWithTag("shop_confirm_purchase_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(1, purchaseCalls)
        assertEquals(60L, balance)
        assertTrue("hair_chestnut_bob" in owned)
        composeRule.onNodeWithTag("shop_purchase_dialog").assertDoesNotExist()
        composeRule.onNodeWithText("60 coins").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_items_list")
            .performScrollToNode(hasTestTag("mascot_feedback_banner"))
        composeRule.onNodeWithTag("mascot_feedback_banner").assertIsDisplayed()

        composeRule.onNodeWithTag("mascot_apply_button").assertIsEnabled().performClick()
        assertEquals(1, savedConfigs.size)
        assertEquals("hair_chestnut_bob", savedConfigs.first().hairstyleId)
    }

    @Test
    fun purchaseFailureDisplaysErrorBannerAndKeepsItemLocked() {
        composeRule.setContent {
            LucyTheme(
                themeConfig = ThemePreferencesConfig(themeId = "classic-lucy"),
                mascotConfig = MascotPreferencesConfig.DEFAULT,
                reducedMotion = true,
            ) {
                MascotCustomizationScreen(
                    persistedConfig = MascotPreferencesConfig.DEFAULT,
                    progression = MascotProgressionContext(),
                    coinBalance = 120L,
                    onSaveConfig = { AppResult.Success(it) },
                    onResetConfig = { AppResult.Success(Unit) },
                    onPurchaseItem = {
                        AppResult.Failure(AppError.FinancialRule("Not enough Lucy coins (need 120, have 60)."))
                    },
                    onNavigateBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("mascot_category_row")
            .performScrollToNode(hasTestTag("mascot_category_hairstyles"))
        composeRule.onNodeWithTag("mascot_category_hairstyles").performClick()
        composeRule.onNodeWithTag("mascot_buy_hair_chestnut_bob").performClick()
        composeRule.onNodeWithTag("shop_confirm_purchase_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mascot_items_list")
            .performScrollToNode(hasTestTag("mascot_feedback_banner"))
        composeRule.onNodeWithText("Not enough Lucy coins (need 120, have 60).").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_buy_hair_chestnut_bob").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun shopLayoutRespects320dpWidth48dpTouchTargetsAndReducedMotion() {
        composeRule.setContent {
            LucyTheme(
                themeConfig = ThemePreferencesConfig(themeId = "classic-lucy"),
                mascotConfig = MascotPreferencesConfig.DEFAULT,
                reducedMotion = true,
            ) {
                MascotCustomizationScreen(
                    persistedConfig = MascotPreferencesConfig.DEFAULT,
                    progression = MascotProgressionContext(),
                    coinBalance = 200L,
                    onSaveConfig = { AppResult.Success(it) },
                    onResetConfig = { AppResult.Success(Unit) },
                    onPurchaseItem = { AppResult.Failure(AppError.Unexpected("unused")) },
                    onNavigateBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("mascot_coin_balance_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_filter_row").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_filter_shop").assertHeightIsAtLeast(48.dp).performClick()

        composeRule.onNodeWithTag("mascot_category_row")
            .performScrollToNode(hasTestTag("mascot_category_hairstyles"))
        composeRule.onNodeWithTag("mascot_category_hairstyles").assertHeightIsAtLeast(48.dp).performClick()

        composeRule.onNodeWithTag("mascot_buy_hair_chestnut_bob")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.onNodeWithTag("shop_purchase_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("shop_confirm_purchase_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("shop_cancel_purchase_button").assertHeightIsAtLeast(48.dp)
    }
}
