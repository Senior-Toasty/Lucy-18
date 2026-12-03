package com.lucy.app.ui.mascot

import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.data.prefs.MascotConfigCodec
import com.lucy.app.data.prefs.MascotPreferencesConfig
import com.lucy.app.ui.theme.MascotAccessory
import com.lucy.app.ui.theme.ThemeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotCatalogTest {

    @Test
    fun codecRoundTripsAndRecoversSafelyFromCorruptOrUnknownPayloads() {
        val original = MascotPreferencesConfig(
            outfitId = "outfit_sakura_rose",
            hatId = "hat_cozy_beanie",
            eyewearId = "eyewear_prism_glasses",
            accessoryId = "acc_star_pin",
            environmentId = "env_starlight_night",
            preferredExpressionName = LucyExpression.EXCITED.name,
            syncEyewearWithTheme = true,
        )
        val encoded = MascotConfigCodec.encode(original)
        assertEquals(original, MascotConfigCodec.decodeOrDefault(encoded))

        val accountMap = mapOf(
            "uid_alice" to original,
            "uid_bob" to MascotPreferencesConfig.DEFAULT.copy(hatId = "hat_wizard_hat"),
        )
        val encodedMap = MascotConfigCodec.encodeAccountMap(accountMap)
        assertEquals(accountMap, MascotConfigCodec.decodeAccountMap(encodedMap))

        assertEquals(MascotPreferencesConfig.DEFAULT, MascotConfigCodec.decodeOrDefault(null))
        assertEquals(MascotPreferencesConfig.DEFAULT, MascotConfigCodec.decodeOrDefault(""))
        assertEquals(MascotPreferencesConfig.DEFAULT, MascotConfigCodec.decodeOrDefault("{invalid-json"))
        assertEquals(
            MascotPreferencesConfig.DEFAULT,
            MascotConfigCodec.decodeOrDefault("""{"schemaVersion":99,"outfitId":"outfit_sakura_rose"}"""),
        )
        assertTrue(MascotConfigCodec.decodeAccountMap("not-json").isEmpty())
        assertTrue(
            MascotConfigCodec.decodeAccountMap("""{"schemaVersion":99,"accounts":{}}""").isEmpty(),
        )
    }

    @Test
    fun unknownAndIncompatibleSelectionsNormalizeCleanly() {
        val dirty = MascotPreferencesConfig(
            outfitId = "outfit_does_not_exist",
            hatId = "hat_unknown",
            eyewearId = "eyewear_unknown",
            accessoryId = "acc_unknown",
            environmentId = "env_unknown",
            preferredExpressionName = "NON_EXISTENT_MOOD",
            syncEyewearWithTheme = true,
        )
        val normalized = MascotCatalog.normalizeCompatibility(dirty)
        assertEquals(MascotPreferencesConfig.DEFAULT, normalized)

        // Hat + Studio Headset mutually exclude: Hat stays, headset clears to acc_none
        val hatPlusHeadset = MascotPreferencesConfig(
            hatId = "hat_wizard_hat",
            accessoryId = "acc_cyber_headset",
        )
        val hatNormalized = MascotCatalog.normalizeCompatibility(hatPlusHeadset)
        assertEquals("hat_wizard_hat", hatNormalized.hatId)
        assertEquals("acc_none", hatNormalized.accessoryId)

        // Theme sync only remains true when Theme Prism Glasses is active
        val syncWithoutPrism = MascotPreferencesConfig(
            eyewearId = "eyewear_round_glasses",
            syncEyewearWithTheme = true,
        )
        assertFalse(MascotCatalog.normalizeCompatibility(syncWithoutPrism).syncEyewearWithTheme)
    }

    @Test
    fun allCatalogOutfitsReferenceValidThemesAndCleanHatFriendlyBases() {
        assertTrue(MascotCatalog.outfits.isNotEmpty())
        assertTrue(MascotCatalog.headwear.isNotEmpty())
        assertTrue(MascotCatalog.eyewear.isNotEmpty())
        assertTrue(MascotCatalog.accessories.isNotEmpty())
        assertTrue(MascotCatalog.environments.isNotEmpty())
        assertTrue(MascotCatalog.expressions.isNotEmpty())

        for (outfit in MascotCatalog.outfits) {
            outfit.outfitThemeId?.let { themeId ->
                assertTrue(
                    "Outfit ${outfit.id} theme '$themeId' must exist in ThemeCatalog",
                    ThemeCatalog.isKnownTheme(themeId),
                )
            }
            val cleanBase = outfit.cleanBaseThemeId
            assertTrue(
                "Outfit ${outfit.id} cleanBaseThemeId '$cleanBase' must exist in ThemeCatalog",
                cleanBase != null && ThemeCatalog.isKnownTheme(cleanBase),
            )
            val cleanSpec = ThemeCatalog.findOrDefault(cleanBase!!)
            assertEquals(
                "Outfit ${outfit.id} clean base '$cleanBase' must not render conflicting built-in accessory",
                MascotAccessory.NONE,
                cleanSpec.outfit.accessory,
            )
        }
    }

    @Test
    fun progressionUnlocksGateAndSanitizeCorrectlyWithoutFakeEconomy() {
        val starterContext = MascotProgressionContext(
            userLevel = 1,
            longestStreakDays = 0,
            unlockedBadgeCodes = emptySet(),
            ownedShopItemIds = emptySet(),
        )

        val beanie = MascotCatalog.findItemOrNull("hat_cozy_beanie")!!
        val wizardHat = MascotCatalog.findItemOrNull("hat_wizard_hat")!! // Level 3
        val starHeadband = MascotCatalog.findItemOrNull("hat_star_headband")!! // Streak 3
        val crown = MascotCatalog.findItemOrNull("hat_gold_crown")!! // Badge goal_crusher
        val crimsonOutfit = MascotCatalog.findItemOrNull("outfit_crimson_slate")!! // Badge first_step

        assertTrue(MascotCatalog.isUnlocked(beanie, starterContext))
        assertFalse(MascotCatalog.isUnlocked(wizardHat, starterContext))
        assertFalse(MascotCatalog.isUnlocked(starHeadband, starterContext))
        assertFalse(MascotCatalog.isUnlocked(crown, starterContext))
        assertFalse(MascotCatalog.isUnlocked(crimsonOutfit, starterContext))

        // Equipping a locked item fails safely without mutating current config
        val blockedResult = MascotCatalog.equipItem(
            current = MascotPreferencesConfig.DEFAULT,
            item = wizardHat,
            progression = starterContext,
        )
        assertFalse(blockedResult.wasApplied)
        assertEquals("Reach Level 3", blockedResult.blockedReason)
        assertEquals(MascotPreferencesConfig.DEFAULT, blockedResult.updatedConfig)

        // Sanitizing strips locked selections back to defaults while preserving unlocked ones
        val mixedConfig = MascotPreferencesConfig(
            outfitId = "outfit_crimson_slate",
            hatId = "hat_cozy_beanie",
            eyewearId = "eyewear_starlight_shades", // Level 2 -> locked at Level 1
            accessoryId = "acc_star_pin",
            environmentId = "env_golden_vault", // Level 4 -> locked
            preferredExpressionName = LucyExpression.CELEBRATING.name, // Badge goal_crusher -> locked
        )
        val sanitizedAtLevel1 = MascotCatalog.sanitizeForProgression(mixedConfig, starterContext)
        assertEquals(MascotPreferencesConfig.DEFAULT_OUTFIT_ID, sanitizedAtLevel1.outfitId)
        assertEquals("hat_cozy_beanie", sanitizedAtLevel1.hatId)
        assertEquals(MascotPreferencesConfig.DEFAULT_EYEWEAR_ID, sanitizedAtLevel1.eyewearId)
        assertEquals("acc_star_pin", sanitizedAtLevel1.accessoryId)
        assertEquals(MascotPreferencesConfig.DEFAULT_ENVIRONMENT_ID, sanitizedAtLevel1.environmentId)
        assertNull(sanitizedAtLevel1.preferredExpressionName)

        // Unlocking progression & future shop ownership unlocks corresponding items
        val progressedContext = MascotProgressionContext(
            userLevel = 3,
            longestStreakDays = 3,
            unlockedBadgeCodes = setOf("first_step", "goal_crusher"),
            ownedShopItemIds = setOf("env_golden_vault"),
        )
        assertTrue(MascotCatalog.isUnlocked(wizardHat, progressedContext))
        assertTrue(MascotCatalog.isUnlocked(starHeadband, progressedContext))
        assertTrue(MascotCatalog.isUnlocked(crown, progressedContext))
        assertTrue(MascotCatalog.isUnlocked(crimsonOutfit, progressedContext))
        assertTrue(
            MascotCatalog.isUnlocked(
                MascotCatalog.findItemOrNull("env_golden_vault")!!,
                progressedContext,
            ),
        )
    }

    @Test
    fun compatibilityDraftHandlingResolvesHatHeadsetCoolMoodAndPrismGlasses() {
        // Equipping hat swaps Studio Headset off with clear notice
        val withHeadset = MascotPreferencesConfig(accessoryId = "acc_cyber_headset")
        val hatResult = MascotCatalog.applyItemDraft(
            current = withHeadset,
            item = MascotCatalog.findItemOrNull("hat_cozy_beanie")!!,
        )
        assertEquals("hat_cozy_beanie", hatResult.updatedConfig.hatId)
        assertEquals("acc_none", hatResult.updatedConfig.accessoryId)
        assertTrue(hatResult.compatibilityNotice?.contains("Studio Headset") == true)

        // Equipping Studio Headset clears active hat
        val headsetResult = MascotCatalog.applyItemDraft(
            current = hatResult.updatedConfig,
            item = MascotCatalog.findItemOrNull("acc_cyber_headset")!!,
        )
        assertEquals("acc_cyber_headset", headsetResult.updatedConfig.accessoryId)
        assertEquals(MascotPreferencesConfig.DEFAULT_HAT_ID, headsetResult.updatedConfig.hatId)
        assertTrue(headsetResult.compatibilityNotice?.contains("headwear") == true)

        // Cool expression hides overlay eyewear in resolveLook cleanly
        val coolLook = MascotCatalog.resolveLook(
            config = MascotPreferencesConfig(
                eyewearId = "eyewear_prism_glasses",
                preferredExpressionName = LucyExpression.COOL.name,
                syncEyewearWithTheme = true,
            ),
            activeTheme = ThemeCatalog.findOrDefault("sakura-blossom"),
            contextualExpression = LucyExpression.HAPPY,
            allowPreferredMoodOverride = true,
        )
        assertEquals(LucyExpression.COOL, coolLook.effectiveExpression)
        assertEquals(MascotEyewearStyle.NONE, coolLook.renderEyewearStyle)
        assertTrue(coolLook.compatibilityNotes.any { it.contains("Cool mood") })

        // Disallowing mood override respects contextual expression (e.g. celebratory/loading/error dialogs)
        val contextualLook = MascotCatalog.resolveLook(
            config = MascotPreferencesConfig(
                eyewearId = "eyewear_prism_glasses",
                preferredExpressionName = LucyExpression.WINKING.name,
                syncEyewearWithTheme = true,
            ),
            activeTheme = ThemeCatalog.findOrDefault("sakura-blossom"),
            contextualExpression = LucyExpression.CELEBRATING,
            allowPreferredMoodOverride = false,
        )
        assertEquals(LucyExpression.CELEBRATING, contextualLook.effectiveExpression)
        assertEquals(MascotEyewearStyle.THEME_PRISM_GLASSES, contextualLook.renderEyewearStyle)
    }

    @Test
    fun coinShopCatalogHairstylesAnimationsAndCodecV1MigrationWorkCorrectly() {
        assertTrue(MascotCatalog.hairstyles.size >= 4)
        assertTrue(MascotCatalog.animations.size >= 4)
        assertTrue(MascotCatalog.shopItems.isNotEmpty())

        // Every shop item must have a positive fixed coin price and stay locked even at high progression unless owned
        val maxProgressionWithoutShop = MascotProgressionContext(
            userLevel = 99,
            longestStreakDays = 365,
            unlockedBadgeCodes = setOf("first_step", "goal_getter", "goal_crusher", "deposit_spark"),
            ownedShopItemIds = emptySet(),
        )
        for (shopItem in MascotCatalog.shopItems) {
            val req = shopItem.unlockRequirement as MascotUnlockRequirement.CoinShopUnlock
            assertTrue("Price for ${shopItem.id} must be positive", req.priceCoins > 0L)
            assertFalse(
                "Coin Shop item ${shopItem.id} must remain locked until purchased",
                MascotCatalog.isUnlocked(shopItem, maxProgressionWithoutShop),
            )
            val ownedCtx = maxProgressionWithoutShop.copy(ownedShopItemIds = setOf(shopItem.id))
            assertTrue(
                "Purchased item ${shopItem.id} must unlock immediately",
                MascotCatalog.isUnlocked(shopItem, ownedCtx),
            )
        }

        // Starter hairstyle & animation are unlocked by default; progression-only items cannot be looked up as shop items
        assertNull(MascotCatalog.shopItemOrNull("hat_wizard_hat"))
        assertNull(MascotCatalog.shopItemOrNull("hair_classic_bob"))
        assertNull(MascotCatalog.shopItemOrNull("anim_gentle_float"))

        // Legacy v1 JSON decodes cleanly with default hairstyle and animation
        val v1Json = """{"schemaVersion":1,"outfitId":"outfit_harbor_navy","hatId":"hat_cozy_beanie","eyewearId":"eyewear_round_glasses","accessoryId":"acc_star_pin","environmentId":"env_botanical_garden","preferredExpressionName":"HAPPY","syncEyewearWithTheme":false}"""
        val decodedV1 = MascotConfigCodec.decodeOrDefault(v1Json)
        assertEquals("outfit_harbor_navy", decodedV1.outfitId)
        assertEquals(MascotPreferencesConfig.DEFAULT_HAIRSTYLE_ID, decodedV1.hairstyleId)
        assertEquals(MascotPreferencesConfig.DEFAULT_ANIMATION_ID, decodedV1.animationId)

        // v2 JSON round-trips custom hairstyle and animation cleanly
        val v2Config = MascotPreferencesConfig(
            outfitId = "outfit_goldleaf_collector",
            hairstyleId = "hair_golden_buns",
            animationId = "anim_orbit_sparkle",
        )
        val encodedV2 = MascotConfigCodec.encode(v2Config)
        assertEquals(v2Config, MascotConfigCodec.decodeOrDefault(encodedV2))
    }

    @Test
    fun collectibleUnlockedCosmeticsStayLockedUntilCollectibleIsEarned() {
        val collectibleCosmetics = listOf(
            "outfit_sovereign_ember" to "col_year_legend_trophy",
            "hat_scholar_beret" to "col_wisdom_scroll",
            "acc_explorer_medallion" to "col_rising_compass",
            "env_observatory_sky" to "col_secret_lantern",
        )
        val noCollectibles = MascotProgressionContext(
            userLevel = 100,
            longestStreakDays = 365,
            unlockedBadgeCodes = setOf("first_step", "goal_crusher"),
            ownedShopItemIds = emptySet(),
            unlockedCollectibleIds = emptySet(),
        )
        for ((itemId, collectibleId) in collectibleCosmetics) {
            val item = MascotCatalog.findItemOrNull(itemId)!!
            assertFalse("$itemId must be locked without collectible $collectibleId", MascotCatalog.isUnlocked(item, noCollectibles))
            assertNull("$itemId must not be sold as shop item", MascotCatalog.shopItemOrNull(itemId))

            val withCollectible = noCollectibles.copy(unlockedCollectibleIds = setOf(collectibleId))
            assertTrue("$itemId must unlock once collectible $collectibleId is earned", MascotCatalog.isUnlocked(item, withCollectible))
        }
    }
}
