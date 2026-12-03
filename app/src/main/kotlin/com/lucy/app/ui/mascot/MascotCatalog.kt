package com.lucy.app.ui.mascot

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.lucy.app.core.analytics.LucyDashboardAdvisor
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.data.prefs.MascotPreferencesConfig
import com.lucy.app.ui.theme.MascotAccessory
import com.lucy.app.ui.theme.ThemeCatalog
import com.lucy.app.ui.theme.ThemeSpec

enum class MascotCosmeticCategory(val label: String) {
    OUTFITS("Outfits"),
    HAIRSTYLES("Hairstyles"),
    HEADWEAR("Headwear"),
    EYEWEAR("Eyewear"),
    ACCESSORIES("Accessories"),
    ENVIRONMENTS("Backgrounds"),
    ANIMATIONS("Animations"),
    EXPRESSIONS("Moods"),
}

sealed interface MascotUnlockRequirement {
    data object Starter : MascotUnlockRequirement
    data class LevelRequired(val level: Int) : MascotUnlockRequirement
    data class StreakRequired(val days: Int) : MascotUnlockRequirement
    data class BadgeRequired(val badgeCode: String, val badgeName: String) : MascotUnlockRequirement
    data class CollectibleRequired(val collectibleId: String, val collectibleName: String) : MascotUnlockRequirement
    data class CoinShopUnlock(val priceCoins: Long) : MascotUnlockRequirement

    fun label(): String = when (this) {
        Starter -> "Starter"
        is LevelRequired -> "Reach Level $level"
        is StreakRequired -> "Reach $days-day streak"
        is BadgeRequired -> "Earn \"$badgeName\" badge"
        is CollectibleRequired -> "Unlock \"$collectibleName\" collectible"
        is CoinShopUnlock -> "$priceCoins coins"
    }
}

@Immutable
data class MascotProgressionContext(
    val userLevel: Int = 1,
    val longestStreakDays: Int = 0,
    val unlockedBadgeCodes: Set<String> = emptySet(),
    val ownedShopItemIds: Set<String> = emptySet(),
    val unlockedCollectibleIds: Set<String> = emptySet(),
)

enum class MascotHairStyle {
    CLASSIC_BOB,
    CHESTNUT_WAVE,
    GOLDEN_SPACE_BUNS,
    ROSE_TWINTAILS,
}

enum class MascotHatStyle {
    NONE,
    COZY_BEANIE,
    EXPLORER_CAP,
    STAR_HEADBAND,
    WIZARD_HAT,
    GOLD_CROWN,
    ARTIST_BERET,
    BUNNY_EARS,
}

enum class MascotEyewearStyle {
    NONE,
    ROUND_GLASSES,
    STARLIGHT_SHADES,
    THEME_PRISM_GLASSES,
    RUBY_CAT_EYE,
}

enum class MascotCollarAccessoryStyle {
    MATCH_THEME,
    NONE,
    STAR_PIN,
    LEAF_PIN,
    COZY_SCARF,
    DAPPER_BOWTIE,
    CYBER_HEADSET,
    COIN_MEDALLION,
    COLLECTOR_CAPE,
    SPARKLE_WINGS,
}

enum class MascotEnvironmentStyle {
    STUDIO_DEFAULT,
    BOTANICAL_GARDEN,
    OCEAN_LAGUNA,
    STARLIGHT_NIGHT,
    GOLDEN_VAULT,
    AURORA_STAGE,
    COIN_HALO,
}

enum class MascotAnimationStyle {
    GENTLE_FLOAT,
    CHEERFUL_BOUNCE,
    ORBIT_SPARKLE,
    GOLDEN_SHIMMER,
}

@Immutable
data class MascotCosmeticItem(
    val id: String,
    val name: String,
    val description: String,
    val category: MascotCosmeticCategory,
    val unlockRequirement: MascotUnlockRequirement = MascotUnlockRequirement.Starter,
    val primaryPreviewColor: Color = Color(0xFFF6B723),
    val secondaryPreviewColor: Color = Color(0xFF7C3AED),
    val outfitThemeId: String? = null,
    val cleanBaseThemeId: String? = null,
    val hairstyleStyle: MascotHairStyle? = null,
    val hatStyle: MascotHatStyle? = null,
    val eyewearStyle: MascotEyewearStyle? = null,
    val accessoryStyle: MascotCollarAccessoryStyle? = null,
    val environmentStyle: MascotEnvironmentStyle? = null,
    val animationStyle: MascotAnimationStyle? = null,
    val expression: LucyExpression? = null,
    val isDynamicMood: Boolean = false,
) {
    val priceCoins: Long?
        get() = (unlockRequirement as? MascotUnlockRequirement.CoinShopUnlock)?.priceCoins

    val isShopItem: Boolean
        get() = unlockRequirement is MascotUnlockRequirement.CoinShopUnlock
}

@Immutable
data class ResolvedMascotLook(
    val baseThemeIdForLucyMascot: String,
    val effectiveExpression: LucyExpression,
    val outfitItem: MascotCosmeticItem,
    val hairstyleItem: MascotCosmeticItem,
    val hatItem: MascotCosmeticItem,
    val eyewearItem: MascotCosmeticItem,
    val accessoryItem: MascotCosmeticItem,
    val environmentItem: MascotCosmeticItem,
    val animationItem: MascotCosmeticItem,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val hoodieColor: Color,
    val backdropColor: Color,
    val renderOverlayAccessory: MascotCollarAccessoryStyle?,
    val renderEyewearStyle: MascotEyewearStyle,
    val compatibilityNotes: List<String>,
)

data class MascotEquipResult(
    val updatedConfig: MascotPreferencesConfig,
    val blockedReason: String? = null,
    val compatibilityNotice: String? = null,
) {
    val wasApplied: Boolean get() = blockedReason == null
}

object MascotCatalog {
    val outfits: List<MascotCosmeticItem> = listOf(
        MascotCosmeticItem(
            id = MascotPreferencesConfig.DEFAULT_OUTFIT_ID,
            name = "Match App Theme",
            description = "Adapts Lucy's hoodie and trim to your active app theme.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFFF6B723),
            secondaryPreviewColor = Color(0xFF7C3AED),
            outfitThemeId = null,
            cleanBaseThemeId = "sandstone-calm",
        ),
        MascotCosmeticItem(
            id = "outfit_classic_amber",
            name = "Classic Amber Hoodie",
            description = "Lucy's signature warm golden hoodie with violet highlights.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFFF6B723),
            secondaryPreviewColor = Color(0xFF7C3AED),
            outfitThemeId = "classic-lucy",
            cleanBaseThemeId = "sandstone-calm",
        ),
        MascotCosmeticItem(
            id = "outfit_harbor_navy",
            name = "Harbor Navy Hoodie",
            description = "Deep maritime navy with cool cyan trim.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF1D62A6),
            secondaryPreviewColor = Color(0xFF2CB58B),
            outfitThemeId = "harbor-blue",
            cleanBaseThemeId = "harbor-blue",
        ),
        MascotCosmeticItem(
            id = "outfit_nordic_frost",
            name = "Nordic Frost Hoodie",
            description = "Calm Scandinavian slate-blue hoodie and daylight tones.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF4376A3),
            secondaryPreviewColor = Color(0xFF3E948C),
            outfitThemeId = "nordic-chalk",
            cleanBaseThemeId = "nordic-chalk",
        ),
        MascotCosmeticItem(
            id = "outfit_zen_charcoal",
            name = "Zen Charcoal Hoodie",
            description = "Matte ink-slate fleece with subtle warm gold trim.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF3C5361),
            secondaryPreviewColor = Color(0xFFC4A150),
            outfitThemeId = "zen-ink",
            cleanBaseThemeId = "zen-ink",
        ),
        MascotCosmeticItem(
            id = "outfit_crimson_slate",
            name = "Crimson Slate Hoodie",
            description = "Rich garnet crimson fleece paired with amber details.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.BadgeRequired("first_step", "First Step"),
            primaryPreviewColor = Color(0xFFCC283E),
            secondaryPreviewColor = Color(0xFFE09A38),
            outfitThemeId = "charcoal-crimson",
            cleanBaseThemeId = "charcoal-crimson",
        ),
        MascotCosmeticItem(
            id = "outfit_emerald_wave",
            name = "Emerald Gold Hoodie",
            description = "Vibrant jade fleece accented with bright gold.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.BadgeRequired("goal_getter", "Goal Getter"),
            primaryPreviewColor = Color(0xFF13C492),
            secondaryPreviewColor = Color(0xFFE2B422),
            outfitThemeId = "wave-interference",
            cleanBaseThemeId = "wave-interference",
        ),
        MascotCosmeticItem(
            id = "outfit_sakura_rose",
            name = "Sakura Rose Hoodie",
            description = "Soft cherry blossom pink fleece and petal trim.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(2),
            primaryPreviewColor = Color(0xFFEC4899),
            secondaryPreviewColor = Color(0xFFF472B6),
            outfitThemeId = "sakura-blossom",
            cleanBaseThemeId = "morning-cloud",
        ),
        MascotCosmeticItem(
            id = "outfit_midnight_violet",
            name = "Midnight Violet Hoodie",
            description = "Twilight lavender-indigo fleece for calm night sessions.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(3),
            primaryPreviewColor = Color(0xFF5647B8),
            secondaryPreviewColor = Color(0xFF3EAAA0),
            outfitThemeId = "midnight-quiet",
            cleanBaseThemeId = "midnight-quiet",
        ),
        MascotCosmeticItem(
            id = "outfit_iron_copper",
            name = "Copper Forge Hoodie",
            description = "Burnished ember-orange hoodie with warm gold cuffs.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.StreakRequired(3),
            primaryPreviewColor = Color(0xFFD9641B),
            secondaryPreviewColor = Color(0xFFE5AC24),
            outfitThemeId = "iron-forge",
            cleanBaseThemeId = "iron-forge",
        ),
        MascotCosmeticItem(
            id = "outfit_lagoon_teal",
            name = "Lagoon Teal Hoodie",
            description = "Refreshing coastal teal fleece with deep sapphire trim.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(5),
            primaryPreviewColor = Color(0xFF1EBAAD),
            secondaryPreviewColor = Color(0xFF286ED1),
            outfitThemeId = "sea-salt",
            cleanBaseThemeId = "sea-salt",
        ),
        MascotCosmeticItem(
            id = "outfit_volcanic_ember",
            name = "Volcanic Ember Hoodie",
            description = "Bold magma coral fleece forged for veteran savers.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(10),
            primaryPreviewColor = Color(0xFFDB4422),
            secondaryPreviewColor = Color(0xFFE5AC24),
            outfitThemeId = "volcanic-ash",
            cleanBaseThemeId = "volcanic-ash",
        ),
        MascotCosmeticItem(
            id = "outfit_royal_mint",
            name = "Royal Mint Hoodie",
            description = "Crisp seafoam fleece tailored with sunlit driftwood trim.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(240L),
            primaryPreviewColor = Color(0xFF1CA899),
            secondaryPreviewColor = Color(0xFFE08C4B),
            outfitThemeId = "seafoam-morning",
            cleanBaseThemeId = "seafoam-morning",
        ),
        MascotCosmeticItem(
            id = "outfit_cosmic_velvet",
            name = "Cosmic Velvet Hoodie",
            description = "Starless indigo fleece accented with electric aqua stitching.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(280L),
            primaryPreviewColor = Color(0xFF4F46E5),
            secondaryPreviewColor = Color(0xFF2DD4BF),
            outfitThemeId = "midnight-quiet",
            cleanBaseThemeId = "midnight-quiet",
        ),
        MascotCosmeticItem(
            id = "outfit_goldleaf_collector",
            name = "Goldleaf Collector Hoodie",
            description = "Tailored obsidian slate fleece finished with brushed gold leaf collar trim.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(360L),
            primaryPreviewColor = Color(0xFFF59E0B),
            secondaryPreviewColor = Color(0xFFFDE68A),
            outfitThemeId = "slate-mono",
            cleanBaseThemeId = "slate-mono",
        ),
        MascotCosmeticItem(
            id = "outfit_sovereign_ember",
            name = "Sovereign Solar Hoodie",
            description = "Ember-forged legend hoodie awarded to holders of the Sovereign Solar Trophy collectible.",
            category = MascotCosmeticCategory.OUTFITS,
            unlockRequirement = MascotUnlockRequirement.CollectibleRequired(
                collectibleId = "col_year_legend_trophy",
                collectibleName = "Sovereign Solar Trophy",
            ),
            primaryPreviewColor = Color(0xFFB45309),
            secondaryPreviewColor = Color(0xFFFDE047),
            outfitThemeId = "volcanic-ash",
            cleanBaseThemeId = "sandstone-calm",
        ),
    )

    val hairstyles: List<MascotCosmeticItem> = listOf(
        MascotCosmeticItem(
            id = MascotPreferencesConfig.DEFAULT_HAIRSTYLE_ID,
            name = "Classic Bob",
            description = "Lucy's natural espresso bob silhouette.",
            category = MascotCosmeticCategory.HAIRSTYLES,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF3E2723),
            secondaryPreviewColor = Color(0xFFD7CCC8),
            hairstyleStyle = MascotHairStyle.CLASSIC_BOB,
        ),
        MascotCosmeticItem(
            id = "hair_chestnut_bob",
            name = "Chestnut Wave Hair",
            description = "Warm chestnut waves framing Lucy's cheeks softly.",
            category = MascotCosmeticCategory.HAIRSTYLES,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(80L),
            primaryPreviewColor = Color(0xFF8B4513),
            secondaryPreviewColor = Color(0xFFDEB887),
            hairstyleStyle = MascotHairStyle.CHESTNUT_WAVE,
        ),
        MascotCosmeticItem(
            id = "hair_golden_buns",
            name = "Golden Space Buns",
            description = "Playful sunlit honey space buns paired with soft bangs.",
            category = MascotCosmeticCategory.HAIRSTYLES,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(160L),
            primaryPreviewColor = Color(0xFFD97706),
            secondaryPreviewColor = Color(0xFFFDE68A),
            hairstyleStyle = MascotHairStyle.GOLDEN_SPACE_BUNS,
        ),
        MascotCosmeticItem(
            id = "hair_rose_twintails",
            name = "Rose Twin Tails",
            description = "Blossom-pink twin tails tied neatly with satin bows.",
            category = MascotCosmeticCategory.HAIRSTYLES,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(200L),
            primaryPreviewColor = Color(0xFFDB2777),
            secondaryPreviewColor = Color(0xFFFBCFE8),
            hairstyleStyle = MascotHairStyle.ROSE_TWINTAILS,
        ),
    )

    val headwear: List<MascotCosmeticItem> = listOf(
        MascotCosmeticItem(
            id = MascotPreferencesConfig.DEFAULT_HAT_ID,
            name = "No Hat",
            description = "Classic hair look with nothing on top.",
            category = MascotCosmeticCategory.HEADWEAR,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF3E2723),
            secondaryPreviewColor = Color(0xFFE2E8F0),
            hatStyle = MascotHatStyle.NONE,
        ),
        MascotCosmeticItem(
            id = "hat_cozy_beanie",
            name = "Cozy Knit Beanie",
            description = "Warm ribbed knit beanie topped with a soft pom-pom.",
            category = MascotCosmeticCategory.HEADWEAR,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFFE11D48),
            secondaryPreviewColor = Color(0xFFFDE68A),
            hatStyle = MascotHatStyle.COZY_BEANIE,
        ),
        MascotCosmeticItem(
            id = "hat_explorer_cap",
            name = "Ledger Explorer Cap",
            description = "Clean everyday brimmed cap for logging wins on the go.",
            category = MascotCosmeticCategory.HEADWEAR,
            unlockRequirement = MascotUnlockRequirement.BadgeRequired("first_step", "First Step"),
            primaryPreviewColor = Color(0xFF2563EB),
            secondaryPreviewColor = Color(0xFF93C5FD),
            hatStyle = MascotHatStyle.EXPLORER_CAP,
        ),
        MascotCosmeticItem(
            id = "hat_star_headband",
            name = "Starlight Headband",
            description = "Playful headband sporting a bright floating star charm.",
            category = MascotCosmeticCategory.HEADWEAR,
            unlockRequirement = MascotUnlockRequirement.StreakRequired(3),
            primaryPreviewColor = Color(0xFFF59E0B),
            secondaryPreviewColor = Color(0xFFFEF08A),
            hatStyle = MascotHatStyle.STAR_HEADBAND,
        ),
        MascotCosmeticItem(
            id = "hat_wizard_hat",
            name = "Vault Wizard Hat",
            description = "Indigo pointed wizard hat stitched with a golden band.",
            category = MascotCosmeticCategory.HEADWEAR,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(3),
            primaryPreviewColor = Color(0xFF4F46E5),
            secondaryPreviewColor = Color(0xFFFBBF24),
            hatStyle = MascotHatStyle.WIZARD_HAT,
        ),
        MascotCosmeticItem(
            id = "hat_gold_crown",
            name = "Goal Champion Crown",
            description = "Three-peaked golden savings crown with a ruby centerpiece.",
            category = MascotCosmeticCategory.HEADWEAR,
            unlockRequirement = MascotUnlockRequirement.BadgeRequired("goal_crusher", "Goal Crusher"),
            primaryPreviewColor = Color(0xFFF59E0B),
            secondaryPreviewColor = Color(0xFFEF4444),
            hatStyle = MascotHatStyle.GOLD_CROWN,
        ),
        MascotCosmeticItem(
            id = "hat_artist_beret",
            name = "Artist Beret",
            description = "Tilted studio plum beret topped with a soft wool stem.",
            category = MascotCosmeticCategory.HEADWEAR,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(120L),
            primaryPreviewColor = Color(0xFF9D174D),
            secondaryPreviewColor = Color(0xFFFBCFE8),
            hatStyle = MascotHatStyle.ARTIST_BERET,
        ),
        MascotCosmeticItem(
            id = "hat_bunny_ears",
            name = "Cozy Bunny Ears",
            description = "Plush cream bunny ears headband with pastel rose lining.",
            category = MascotCosmeticCategory.HEADWEAR,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(180L),
            primaryPreviewColor = Color(0xFFF8FAFC),
            secondaryPreviewColor = Color(0xFFF9A8D4),
            hatStyle = MascotHatStyle.BUNNY_EARS,
        ),
        MascotCosmeticItem(
            id = "hat_scholar_beret",
            name = "Scholar's Cobalt Beret",
            description = "Studio beret earned by completing every financial concept lesson.",
            category = MascotCosmeticCategory.HEADWEAR,
            unlockRequirement = MascotUnlockRequirement.CollectibleRequired(
                collectibleId = "col_wisdom_scroll",
                collectibleName = "Money Scholar's Scroll",
            ),
            primaryPreviewColor = Color(0xFF1D4ED8),
            secondaryPreviewColor = Color(0xFFF59E0B),
            hatStyle = MascotHatStyle.ARTIST_BERET,
        ),
    )

    val eyewear: List<MascotCosmeticItem> = listOf(
        MascotCosmeticItem(
            id = MascotPreferencesConfig.DEFAULT_EYEWEAR_ID,
            name = "No Eyewear",
            description = "Natural expression eyes with no glasses overlay.",
            category = MascotCosmeticCategory.EYEWEAR,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF0F172A),
            secondaryPreviewColor = Color(0xFFE2E8F0),
            eyewearStyle = MascotEyewearStyle.NONE,
        ),
        MascotCosmeticItem(
            id = "eyewear_round_glasses",
            name = "Scholar Round Glasses",
            description = "Crisp circular eyeglasses for focused budget planning.",
            category = MascotCosmeticCategory.EYEWEAR,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF1E293B),
            secondaryPreviewColor = Color(0xFFBAE6FD),
            eyewearStyle = MascotEyewearStyle.ROUND_GLASSES,
        ),
        MascotCosmeticItem(
            id = "eyewear_starlight_shades",
            name = "Sunset Shades",
            description = "Warm amber-tinted sunglasses ready for any mood.",
            category = MascotCosmeticCategory.EYEWEAR,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(2),
            primaryPreviewColor = Color(0xFFD97706),
            secondaryPreviewColor = Color(0xFFFEF3C7),
            eyewearStyle = MascotEyewearStyle.STARLIGHT_SHADES,
        ),
        MascotCosmeticItem(
            id = "eyewear_prism_glasses",
            name = "Lucy Theme Prism Glasses",
            description = "Theme-linked frames that mirror your active app theme palette.",
            category = MascotCosmeticCategory.EYEWEAR,
            unlockRequirement = MascotUnlockRequirement.BadgeRequired("deposit_spark", "Deposit Spark"),
            primaryPreviewColor = Color(0xFF7C3AED),
            secondaryPreviewColor = Color(0xFF06B6D4),
            eyewearStyle = MascotEyewearStyle.THEME_PRISM_GLASSES,
        ),
        MascotCosmeticItem(
            id = "eyewear_cat_eye_ruby",
            name = "Ruby Cat-Eye Frames",
            description = "Upswept garnet frames with crisp rose-tinted lenses.",
            category = MascotCosmeticCategory.EYEWEAR,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(100L),
            primaryPreviewColor = Color(0xFFBE123C),
            secondaryPreviewColor = Color(0xFFFECDD3),
            eyewearStyle = MascotEyewearStyle.RUBY_CAT_EYE,
        ),
    )

    val accessories: List<MascotCosmeticItem> = listOf(
        MascotCosmeticItem(
            id = MascotPreferencesConfig.DEFAULT_ACCESSORY_ID,
            name = "Theme Default",
            description = "Wears the pin, scarf, or headset paired with your active outfit.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFFF6B723),
            secondaryPreviewColor = Color(0xFF64748B),
            accessoryStyle = MascotCollarAccessoryStyle.MATCH_THEME,
        ),
        MascotCosmeticItem(
            id = "acc_none",
            name = "Minimal (No Pin)",
            description = "Clean hoodie neckline with zero pins or extras.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF94A3B8),
            secondaryPreviewColor = Color(0xFFE2E8F0),
            accessoryStyle = MascotCollarAccessoryStyle.NONE,
        ),
        MascotCosmeticItem(
            id = "acc_star_pin",
            name = "Golden Star Pin",
            description = "Bright enamel star pin worn on Lucy's hoodie chest.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFFF59E0B),
            secondaryPreviewColor = Color(0xFFFEF08A),
            accessoryStyle = MascotCollarAccessoryStyle.STAR_PIN,
        ),
        MascotCosmeticItem(
            id = "acc_leaf_pin",
            name = "Mint Leaf Pin",
            description = "Fresh botanical leaf pin celebrating steady savings growth.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.BadgeRequired("goal_getter", "Goal Getter"),
            primaryPreviewColor = Color(0xFF10B981),
            secondaryPreviewColor = Color(0xFFA7F3D0),
            accessoryStyle = MascotCollarAccessoryStyle.LEAF_PIN,
        ),
        MascotCosmeticItem(
            id = "acc_cozy_scarf",
            name = "Cozy Neck Scarf",
            description = "Soft winter scarf wrapped neatly around Lucy's collar.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.StreakRequired(3),
            primaryPreviewColor = Color(0xFF0EA5E9),
            secondaryPreviewColor = Color(0xFFE0F2FE),
            accessoryStyle = MascotCollarAccessoryStyle.COZY_SCARF,
        ),
        MascotCosmeticItem(
            id = "acc_dapper_bowtie",
            name = "Dapper Bowtie",
            description = "Sharp celebratory bowtie for major milestone days.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(4),
            primaryPreviewColor = Color(0xFFE11D48),
            secondaryPreviewColor = Color(0xFFFDA4AF),
            accessoryStyle = MascotCollarAccessoryStyle.DAPPER_BOWTIE,
        ),
        MascotCosmeticItem(
            id = "acc_cyber_headset",
            name = "Studio Headset",
            description = "Over-ear audio headset; replaces hats to sit comfortably.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(5),
            primaryPreviewColor = Color(0xFF06B6D4),
            secondaryPreviewColor = Color(0xFF67E8F9),
            accessoryStyle = MascotCollarAccessoryStyle.CYBER_HEADSET,
        ),
        MascotCosmeticItem(
            id = "acc_coin_medallion",
            name = "Coin Medallion",
            description = "Polished minted saver medallion worn near the collar.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(80L),
            primaryPreviewColor = Color(0xFFF59E0B),
            secondaryPreviewColor = Color(0xFFFEF3C7),
            accessoryStyle = MascotCollarAccessoryStyle.COIN_MEDALLION,
        ),
        MascotCosmeticItem(
            id = "acc_collector_cape",
            name = "Collector Cape",
            description = "Royal violet mantle clasped cleanly across Lucy's shoulders.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(260L),
            primaryPreviewColor = Color(0xFF6D28D9),
            secondaryPreviewColor = Color(0xFFFBBF24),
            accessoryStyle = MascotCollarAccessoryStyle.COLLECTOR_CAPE,
        ),
        MascotCosmeticItem(
            id = "acc_sparkle_wings",
            name = "Sparkle Wings",
            description = "Iridescent winged emblem tucked behind Lucy's shoulders.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(320L),
            primaryPreviewColor = Color(0xFF06B6D4),
            secondaryPreviewColor = Color(0xFFE0F2FE),
            accessoryStyle = MascotCollarAccessoryStyle.SPARKLE_WINGS,
        ),
        MascotCosmeticItem(
            id = "acc_explorer_medallion",
            name = "Explorer's Jade Medallion",
            description = "Commemorative crest unlocked by earning the Explorer's Medallion collectible.",
            category = MascotCosmeticCategory.ACCESSORIES,
            unlockRequirement = MascotUnlockRequirement.CollectibleRequired(
                collectibleId = "col_rising_compass",
                collectibleName = "Explorer's Medallion",
            ),
            primaryPreviewColor = Color(0xFF059669),
            secondaryPreviewColor = Color(0xFFE2E8F0),
            accessoryStyle = MascotCollarAccessoryStyle.COIN_MEDALLION,
        ),
    )

    val environments: List<MascotCosmeticItem> = listOf(
        MascotCosmeticItem(
            id = MascotPreferencesConfig.DEFAULT_ENVIRONMENT_ID,
            name = "Clean Studio",
            description = "Lucy's classic theme backdrop circle.",
            category = MascotCosmeticCategory.ENVIRONMENTS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFFFEF0C7),
            secondaryPreviewColor = Color(0xFFF6B723),
            environmentStyle = MascotEnvironmentStyle.STUDIO_DEFAULT,
        ),
        MascotCosmeticItem(
            id = "env_botanical_garden",
            name = "Botanical Halo",
            description = "Soft leafy ring framing Lucy in fresh garden greens.",
            category = MascotCosmeticCategory.ENVIRONMENTS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF10B981),
            secondaryPreviewColor = Color(0xFFA7F3D0),
            environmentStyle = MascotEnvironmentStyle.BOTANICAL_GARDEN,
        ),
        MascotCosmeticItem(
            id = "env_ocean_laguna",
            name = "Ocean Laguna",
            description = "Calm coastal wave rings around Lucy's portrait.",
            category = MascotCosmeticCategory.ENVIRONMENTS,
            unlockRequirement = MascotUnlockRequirement.BadgeRequired("coin_jar_start", "Coin Jar Starter"),
            primaryPreviewColor = Color(0xFF0284C7),
            secondaryPreviewColor = Color(0xFF7DD3FC),
            environmentStyle = MascotEnvironmentStyle.OCEAN_LAGUNA,
        ),
        MascotCosmeticItem(
            id = "env_starlight_night",
            name = "Starlight Halo",
            description = "Twinkling twilight stars orbiting behind Lucy.",
            category = MascotCosmeticCategory.ENVIRONMENTS,
            unlockRequirement = MascotUnlockRequirement.StreakRequired(3),
            primaryPreviewColor = Color(0xFF4F46E5),
            secondaryPreviewColor = Color(0xFFFDE047),
            environmentStyle = MascotEnvironmentStyle.STARLIGHT_NIGHT,
        ),
        MascotCosmeticItem(
            id = "env_golden_vault",
            name = "Golden Vault",
            description = "Radiant coin-gold shimmer halo celebrating your stash.",
            category = MascotCosmeticCategory.ENVIRONMENTS,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(4),
            primaryPreviewColor = Color(0xFFD97706),
            secondaryPreviewColor = Color(0xFFFDE68A),
            environmentStyle = MascotEnvironmentStyle.GOLDEN_VAULT,
        ),
        MascotCosmeticItem(
            id = "env_aurora_stage",
            name = "Aurora Prism",
            description = "Iridescent aurora ring reacting softly with motion.",
            category = MascotCosmeticCategory.ENVIRONMENTS,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(8),
            primaryPreviewColor = Color(0xFF9333EA),
            secondaryPreviewColor = Color(0xFF22D3EE),
            environmentStyle = MascotEnvironmentStyle.AURORA_STAGE,
        ),
        MascotCosmeticItem(
            id = "env_coin_halo",
            name = "Golden Coin Halo",
            description = "Sunlit minted rings and floating coin emblems framing Lucy.",
            category = MascotCosmeticCategory.ENVIRONMENTS,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(380L),
            primaryPreviewColor = Color(0xFFF59E0B),
            secondaryPreviewColor = Color(0xFFFEF08A),
            environmentStyle = MascotEnvironmentStyle.COIN_HALO,
        ),
        MascotCosmeticItem(
            id = "env_observatory_sky",
            name = "Secret Observatory Sky",
            description = "Twilight starfield halo unlocked by completing the Hidden Discoveries collection.",
            category = MascotCosmeticCategory.ENVIRONMENTS,
            unlockRequirement = MascotUnlockRequirement.CollectibleRequired(
                collectibleId = "col_secret_lantern",
                collectibleName = "Lantern of Secrets",
            ),
            primaryPreviewColor = Color(0xFF312E81),
            secondaryPreviewColor = Color(0xFFFBBF24),
            environmentStyle = MascotEnvironmentStyle.STARLIGHT_NIGHT,
        ),
    )

    val animations: List<MascotCosmeticItem> = listOf(
        MascotCosmeticItem(
            id = MascotPreferencesConfig.DEFAULT_ANIMATION_ID,
            name = "Gentle Float",
            description = "Calm everyday idle sway (respects Reduced Motion).",
            category = MascotCosmeticCategory.ANIMATIONS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF64748B),
            secondaryPreviewColor = Color(0xFFE2E8F0),
            animationStyle = MascotAnimationStyle.GENTLE_FLOAT,
        ),
        MascotCosmeticItem(
            id = "anim_cheerful_bounce",
            name = "Cheerful Bounce",
            description = "Upbeat spring rhythm celebrating savings momentum.",
            category = MascotCosmeticCategory.ANIMATIONS,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(140L),
            primaryPreviewColor = Color(0xFF0EA5E9),
            secondaryPreviewColor = Color(0xFFBAE6FD),
            animationStyle = MascotAnimationStyle.CHEERFUL_BOUNCE,
        ),
        MascotCosmeticItem(
            id = "anim_orbit_sparkle",
            name = "Orbit Sparkle",
            description = "Soft twilight sparkles circling gently around Lucy.",
            category = MascotCosmeticCategory.ANIMATIONS,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(200L),
            primaryPreviewColor = Color(0xFF8B5CF6),
            secondaryPreviewColor = Color(0xFFDDD6FE),
            animationStyle = MascotAnimationStyle.ORBIT_SPARKLE,
        ),
        MascotCosmeticItem(
            id = "anim_golden_shimmer",
            name = "Golden Shimmer",
            description = "Warm sweeping sunbeams gliding across Lucy's portrait.",
            category = MascotCosmeticCategory.ANIMATIONS,
            unlockRequirement = MascotUnlockRequirement.CoinShopUnlock(300L),
            primaryPreviewColor = Color(0xFFF59E0B),
            secondaryPreviewColor = Color(0xFFFEF08A),
            animationStyle = MascotAnimationStyle.GOLDEN_SHIMMER,
        ),
    )

    val expressions: List<MascotCosmeticItem> = listOf(
        MascotCosmeticItem(
            id = "mood_auto",
            name = "Dynamic (Auto)",
            description = "Changes naturally with time of day, goals, streaks, and celebrations.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFFF6B723),
            secondaryPreviewColor = Color(0xFF7C3AED),
            expression = null,
            isDynamicMood = true,
        ),
        MascotCosmeticItem(
            id = "mood_happy",
            name = "Happy",
            description = "Bright everyday smile.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFFF59E0B),
            secondaryPreviewColor = Color(0xFFFEF3C7),
            expression = LucyExpression.HAPPY,
        ),
        MascotCosmeticItem(
            id = "mood_waving",
            name = "Waving Hello",
            description = "Friendly welcoming wave.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF0EA5E9),
            secondaryPreviewColor = Color(0xFFE0F2FE),
            expression = LucyExpression.WAVING,
        ),
        MascotCosmeticItem(
            id = "mood_proud",
            name = "Proud",
            description = "Content, accomplished grin.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF10B981),
            secondaryPreviewColor = Color(0xFFD1FAE5),
            expression = LucyExpression.PROUD,
        ),
        MascotCosmeticItem(
            id = "mood_encouraging",
            name = "Encouraging",
            description = "Warm, supportive companion expression.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFF8B5CF6),
            secondaryPreviewColor = Color(0xFFEDE9FE),
            expression = LucyExpression.ENCOURAGING,
        ),
        MascotCosmeticItem(
            id = "mood_winking",
            name = "Winking",
            description = "Playful wink for lighthearted check-ins.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFFEC4899),
            secondaryPreviewColor = Color(0xFFFCE7F3),
            expression = LucyExpression.WINKING,
        ),
        MascotCosmeticItem(
            id = "mood_loving",
            name = "Appreciative",
            description = "Heart-eyes gratitude expression.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.Starter,
            primaryPreviewColor = Color(0xFFEF4444),
            secondaryPreviewColor = Color(0xFFFEE2E2),
            expression = LucyExpression.LOVING,
        ),
        MascotCosmeticItem(
            id = "mood_thinking",
            name = "Thoughtful",
            description = "Reflective budgeting pose with thought bubble.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.BadgeRequired("first_step", "First Step"),
            expression = LucyExpression.THINKING,
        ),
        MascotCosmeticItem(
            id = "mood_determined",
            name = "Determined",
            description = "Laser-focused look for crushing savings goals.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.BadgeRequired("goal_getter", "Goal Getter"),
            expression = LucyExpression.DETERMINED,
        ),
        MascotCosmeticItem(
            id = "mood_excited",
            name = "Excited",
            description = "High-energy cheer with confetti sparks.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.LevelRequired(2),
            expression = LucyExpression.EXCITED,
        ),
        MascotCosmeticItem(
            id = "mood_cool",
            name = "Cool Shades",
            description = "Effortless sunglasses look.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.StreakRequired(3),
            expression = LucyExpression.COOL,
        ),
        MascotCosmeticItem(
            id = "mood_celebrating",
            name = "Celebrating",
            description = "Full milestone party celebration.",
            category = MascotCosmeticCategory.EXPRESSIONS,
            unlockRequirement = MascotUnlockRequirement.BadgeRequired("goal_crusher", "Goal Crusher"),
            expression = LucyExpression.CELEBRATING,
        ),
    )

    val allItems: List<MascotCosmeticItem> =
        outfits + hairstyles + headwear + eyewear + accessories + environments + animations + expressions

    val shopItems: List<MascotCosmeticItem> =
        allItems.filter { it.unlockRequirement is MascotUnlockRequirement.CoinShopUnlock }

    private val itemsById: Map<String, MascotCosmeticItem> = allItems.associateBy { it.id }

    fun itemsForCategory(category: MascotCosmeticCategory): List<MascotCosmeticItem> = when (category) {
        MascotCosmeticCategory.OUTFITS -> outfits
        MascotCosmeticCategory.HAIRSTYLES -> hairstyles
        MascotCosmeticCategory.HEADWEAR -> headwear
        MascotCosmeticCategory.EYEWEAR -> eyewear
        MascotCosmeticCategory.ACCESSORIES -> accessories
        MascotCosmeticCategory.ENVIRONMENTS -> environments
        MascotCosmeticCategory.ANIMATIONS -> animations
        MascotCosmeticCategory.EXPRESSIONS -> expressions
    }

    fun findItemOrNull(id: String?): MascotCosmeticItem? =
        id?.trim()?.let { itemsById[it] }

    fun shopItemOrNull(id: String?): MascotCosmeticItem? =
        findItemOrNull(id)?.takeIf { it.isShopItem }

    fun expressionItemId(expression: LucyExpression?): String =
        if (expression == null) {
            "mood_auto"
        } else {
            expressions.firstOrNull { it.expression == expression }?.id ?: "mood_auto"
        }

    fun isUnlocked(
        item: MascotCosmeticItem,
        progression: MascotProgressionContext,
    ): Boolean {
        if (item.id in progression.ownedShopItemIds) return true
        return isRequirementSatisfied(item.unlockRequirement, progression)
    }

    private fun isRequirementSatisfied(
        req: MascotUnlockRequirement,
        progression: MascotProgressionContext,
    ): Boolean = when (req) {
        MascotUnlockRequirement.Starter -> true
        is MascotUnlockRequirement.LevelRequired -> progression.userLevel >= req.level
        is MascotUnlockRequirement.StreakRequired -> progression.longestStreakDays >= req.days
        is MascotUnlockRequirement.BadgeRequired -> req.badgeCode in progression.unlockedBadgeCodes
        is MascotUnlockRequirement.CollectibleRequired -> req.collectibleId in progression.unlockedCollectibleIds
        is MascotUnlockRequirement.CoinShopUnlock -> false
    }

    fun unlockedCount(progression: MascotProgressionContext): Int =
        allItems.count { isUnlocked(it, progression) }

    fun equipItem(
        current: MascotPreferencesConfig,
        item: MascotCosmeticItem,
        progression: MascotProgressionContext,
    ): MascotEquipResult {
        if (!isUnlocked(item, progression)) {
            return MascotEquipResult(
                updatedConfig = current,
                blockedReason = item.unlockRequirement.label(),
            )
        }
        return applyItemDraft(current = current, item = item, allowLocked = false)
    }

    fun applyItemDraft(
        current: MascotPreferencesConfig,
        item: MascotCosmeticItem,
        allowLocked: Boolean = true,
    ): MascotEquipResult {
        var next = current
        var compatibilityNotice: String? = null

        when (item.category) {
            MascotCosmeticCategory.OUTFITS -> {
                next = next.copy(outfitId = item.id)
                val outfitTheme = item.outfitThemeId?.let { ThemeCatalog.findOrDefault(it) }
                if (outfitTheme?.outfit?.accessory == MascotAccessory.HEADSET &&
                    next.accessoryId == MascotPreferencesConfig.DEFAULT_ACCESSORY_ID &&
                    next.hatId != MascotPreferencesConfig.DEFAULT_HAT_ID
                ) {
                    compatibilityNotice = "Using hat-friendly base so ${item.name} pairs cleanly with your hat."
                }
            }

            MascotCosmeticCategory.HAIRSTYLES -> {
                next = next.copy(hairstyleId = item.id)
                if (item.hairstyleStyle != MascotHairStyle.CLASSIC_BOB &&
                    next.hatId != MascotPreferencesConfig.DEFAULT_HAT_ID
                ) {
                    compatibilityNotice = "${item.name} pairs below your headwear layer cleanly."
                }
            }

            MascotCosmeticCategory.HEADWEAR -> {
                next = next.copy(hatId = item.id)
                if (item.hatStyle != MascotHatStyle.NONE && next.accessoryId == "acc_cyber_headset") {
                    next = next.copy(accessoryId = "acc_none")
                    compatibilityNotice = "Swapped Studio Headset off so ${item.name} sits cleanly."
                }
            }

            MascotCosmeticCategory.EYEWEAR -> {
                val keepSync = if (item.eyewearStyle == MascotEyewearStyle.THEME_PRISM_GLASSES) {
                    next.syncEyewearWithTheme
                } else {
                    false
                }
                next = next.copy(
                    eyewearId = item.id,
                    syncEyewearWithTheme = keepSync,
                )
                if (item.eyewearStyle != MascotEyewearStyle.NONE &&
                    next.preferredExpressionOrNull() == LucyExpression.COOL
                ) {
                    compatibilityNotice = "Cool mood already wears dark shades; switch mood or preview another pose to see ${item.name}."
                }
            }

            MascotCosmeticCategory.ACCESSORIES -> {
                next = next.copy(accessoryId = item.id)
                if (item.accessoryStyle == MascotCollarAccessoryStyle.CYBER_HEADSET &&
                    next.hatId != MascotPreferencesConfig.DEFAULT_HAT_ID
                ) {
                    next = next.copy(hatId = MascotPreferencesConfig.DEFAULT_HAT_ID)
                    compatibilityNotice = "Removed headwear so Studio Headset fits comfortably."
                }
            }

            MascotCosmeticCategory.ENVIRONMENTS -> {
                next = next.copy(environmentId = item.id)
            }

            MascotCosmeticCategory.ANIMATIONS -> {
                next = next.copy(animationId = item.id)
            }

            MascotCosmeticCategory.EXPRESSIONS -> {
                next = next.copy(preferredExpressionName = item.expression?.name)
                if (item.expression == LucyExpression.COOL &&
                    next.eyewearId != MascotPreferencesConfig.DEFAULT_EYEWEAR_ID
                ) {
                    compatibilityNotice = "Cool mood already draws sunglasses over eyewear overlays."
                }
            }
        }

        val normalized = normalizeCompatibility(next)
        return MascotEquipResult(
            updatedConfig = normalized,
            blockedReason = null,
            compatibilityNotice = compatibilityNotice,
        )
    }

    fun normalizeCompatibility(config: MascotPreferencesConfig): MascotPreferencesConfig {
        val safeOutfit = outfits.firstOrNull { it.id == config.outfitId }?.id
            ?: MascotPreferencesConfig.DEFAULT_OUTFIT_ID
        val safeHairstyle = hairstyles.firstOrNull { it.id == config.hairstyleId }?.id
            ?: MascotPreferencesConfig.DEFAULT_HAIRSTYLE_ID
        val safeHat = headwear.firstOrNull { it.id == config.hatId }?.id
            ?: MascotPreferencesConfig.DEFAULT_HAT_ID
        val safeEyewear = eyewear.firstOrNull { it.id == config.eyewearId }?.id
            ?: MascotPreferencesConfig.DEFAULT_EYEWEAR_ID
        val safeAccessoryRaw = accessories.firstOrNull { it.id == config.accessoryId }?.id
            ?: MascotPreferencesConfig.DEFAULT_ACCESSORY_ID
        val safeEnvironment = environments.firstOrNull { it.id == config.environmentId }?.id
            ?: MascotPreferencesConfig.DEFAULT_ENVIRONMENT_ID
        val safeAnimation = animations.firstOrNull { it.id == config.animationId }?.id
            ?: MascotPreferencesConfig.DEFAULT_ANIMATION_ID
        val safeExpression = config.preferredExpressionOrNull()?.let { expr ->
            expressions.firstOrNull { it.expression == expr }?.expression?.name
        }

        val finalAccessory = if (safeHat != MascotPreferencesConfig.DEFAULT_HAT_ID &&
            safeAccessoryRaw == "acc_cyber_headset"
        ) {
            "acc_none"
        } else {
            safeAccessoryRaw
        }

        val finalSync = config.syncEyewearWithTheme && safeEyewear == "eyewear_prism_glasses"

        return MascotPreferencesConfig(
            outfitId = safeOutfit,
            hatId = safeHat,
            eyewearId = safeEyewear,
            accessoryId = finalAccessory,
            environmentId = safeEnvironment,
            preferredExpressionName = safeExpression,
            syncEyewearWithTheme = finalSync,
            hairstyleId = safeHairstyle,
            animationId = safeAnimation,
        )
    }

    fun sanitizeForProgression(
        config: MascotPreferencesConfig,
        progression: MascotProgressionContext,
    ): MascotPreferencesConfig {
        val normalized = normalizeCompatibility(config)

        val validOutfit = outfits.firstOrNull {
            it.id == normalized.outfitId && isUnlocked(it, progression)
        }?.id ?: MascotPreferencesConfig.DEFAULT_OUTFIT_ID

        val validHairstyle = hairstyles.firstOrNull {
            it.id == normalized.hairstyleId && isUnlocked(it, progression)
        }?.id ?: MascotPreferencesConfig.DEFAULT_HAIRSTYLE_ID

        val validHat = headwear.firstOrNull {
            it.id == normalized.hatId && isUnlocked(it, progression)
        }?.id ?: MascotPreferencesConfig.DEFAULT_HAT_ID

        val validEyewear = eyewear.firstOrNull {
            it.id == normalized.eyewearId && isUnlocked(it, progression)
        }?.id ?: MascotPreferencesConfig.DEFAULT_EYEWEAR_ID

        val validAccessory = accessories.firstOrNull {
            it.id == normalized.accessoryId && isUnlocked(it, progression)
        }?.id ?: MascotPreferencesConfig.DEFAULT_ACCESSORY_ID

        val validEnv = environments.firstOrNull {
            it.id == normalized.environmentId && isUnlocked(it, progression)
        }?.id ?: MascotPreferencesConfig.DEFAULT_ENVIRONMENT_ID

        val validAnim = animations.firstOrNull {
            it.id == normalized.animationId && isUnlocked(it, progression)
        }?.id ?: MascotPreferencesConfig.DEFAULT_ANIMATION_ID

        val validExpr = normalized.preferredExpressionOrNull()?.let { expr ->
            expressions.firstOrNull {
                it.expression == expr && isUnlocked(it, progression)
            }?.expression?.name
        }

        return normalizeCompatibility(
            MascotPreferencesConfig(
                outfitId = validOutfit,
                hatId = validHat,
                eyewearId = validEyewear,
                accessoryId = validAccessory,
                environmentId = validEnv,
                preferredExpressionName = validExpr,
                syncEyewearWithTheme = normalized.syncEyewearWithTheme,
                hairstyleId = validHairstyle,
                animationId = validAnim,
            ),
        )
    }

    fun lockedPreviewItems(
        config: MascotPreferencesConfig,
        progression: MascotProgressionContext,
    ): List<MascotCosmeticItem> {
        val normalized = normalizeCompatibility(config)
        val selectedIds = listOfNotNull(
            normalized.outfitId,
            normalized.hairstyleId,
            normalized.hatId,
            normalized.eyewearId,
            normalized.accessoryId,
            normalized.environmentId,
            normalized.animationId,
            expressionItemId(normalized.preferredExpressionOrNull()),
        )
        return selectedIds
            .mapNotNull { findItemOrNull(it) }
            .filter { !isUnlocked(it, progression) }
    }

    fun resolveLook(
        config: MascotPreferencesConfig,
        activeTheme: ThemeSpec,
        contextualExpression: LucyExpression,
        allowPreferredMoodOverride: Boolean = true,
    ): ResolvedMascotLook {
        val normalized = normalizeCompatibility(config)
        val outfitItem = outfits.firstOrNull { it.id == normalized.outfitId } ?: outfits.first()
        val hairstyleItem = hairstyles.firstOrNull { it.id == normalized.hairstyleId } ?: hairstyles.first()
        val hatItem = headwear.firstOrNull { it.id == normalized.hatId } ?: headwear.first()
        val eyewearItem = eyewear.firstOrNull { it.id == normalized.eyewearId } ?: eyewear.first()
        val accessoryItem = accessories.firstOrNull { it.id == normalized.accessoryId } ?: accessories.first()
        val environmentItem = environments.firstOrNull { it.id == normalized.environmentId } ?: environments.first()
        val animationItem = animations.firstOrNull { it.id == normalized.animationId } ?: animations.first()

        val preferredExpr = if (allowPreferredMoodOverride) {
            normalized.preferredExpressionOrNull()
        } else {
            null
        }
        val effectiveExpression = preferredExpr ?: contextualExpression

        val targetOutfitThemeId = outfitItem.outfitThemeId ?: activeTheme.id
        val builtInThemeSpec = ThemeCatalog.findOrDefault(targetOutfitThemeId)
        val hasHat = (hatItem.hatStyle ?: MascotHatStyle.NONE) != MascotHatStyle.NONE
        val chosenAccStyle = accessoryItem.accessoryStyle ?: MascotCollarAccessoryStyle.MATCH_THEME

        val mustStripBuiltInAccessory =
            chosenAccStyle != MascotCollarAccessoryStyle.MATCH_THEME ||
                (hasHat && builtInThemeSpec.outfit.accessory == MascotAccessory.HEADSET)

        val baseThemeIdForLucyMascot = if (!mustStripBuiltInAccessory && ThemeCatalog.isKnownTheme(targetOutfitThemeId)) {
            targetOutfitThemeId
        } else {
            outfitItem.cleanBaseThemeId ?: nearestCleanNoneThemeId(activeTheme)
        }

        val resolvedBaseSpec = ThemeCatalog.findOrDefault(baseThemeIdForLucyMascot)

        val renderOverlayAccessory: MascotCollarAccessoryStyle? = when (chosenAccStyle) {
            MascotCollarAccessoryStyle.MATCH_THEME -> {
                if (mustStripBuiltInAccessory && builtInThemeSpec.outfit.accessory != MascotAccessory.NONE) {
                    when (builtInThemeSpec.outfit.accessory) {
                        MascotAccessory.STAR_PIN -> MascotCollarAccessoryStyle.STAR_PIN
                        MascotAccessory.LEAF_PIN -> MascotCollarAccessoryStyle.LEAF_PIN
                        MascotAccessory.SCARF -> MascotCollarAccessoryStyle.COZY_SCARF
                        MascotAccessory.GLASSES -> null
                        MascotAccessory.HEADSET -> if (hasHat) null else MascotCollarAccessoryStyle.CYBER_HEADSET
                        MascotAccessory.NONE -> null
                    }
                } else {
                    null
                }
            }
            MascotCollarAccessoryStyle.NONE -> null
            MascotCollarAccessoryStyle.CYBER_HEADSET ->
                if (hasHat) null else MascotCollarAccessoryStyle.CYBER_HEADSET
            MascotCollarAccessoryStyle.STAR_PIN,
            MascotCollarAccessoryStyle.LEAF_PIN,
            MascotCollarAccessoryStyle.COZY_SCARF,
            MascotCollarAccessoryStyle.DAPPER_BOWTIE,
            MascotCollarAccessoryStyle.COIN_MEDALLION,
            MascotCollarAccessoryStyle.COLLECTOR_CAPE,
            MascotCollarAccessoryStyle.SPARKLE_WINGS,
            -> chosenAccStyle
        }

        val requestedEyewear = eyewearItem.eyewearStyle ?: MascotEyewearStyle.NONE
        val renderEyewearStyle = if (effectiveExpression == LucyExpression.COOL) {
            MascotEyewearStyle.NONE
        } else {
            requestedEyewear
        }

        val notes = buildList {
            if (effectiveExpression == LucyExpression.COOL && requestedEyewear != MascotEyewearStyle.NONE) {
                add("Cool mood already renders sunglasses.")
            }
            if (hasHat && builtInThemeSpec.outfit.accessory == MascotAccessory.HEADSET &&
                chosenAccStyle == MascotCollarAccessoryStyle.MATCH_THEME
            ) {
                add("Theme headset hidden while headwear is equipped.")
            }
            if (eyewearItem.eyewearStyle == MascotEyewearStyle.THEME_PRISM_GLASSES) {
                add(
                    if (normalized.syncEyewearWithTheme) {
                        "Theme Prism Glasses synced with ${activeTheme.name}."
                    } else {
                        "Theme Prism Glasses reflect your active theme colors."
                    },
                )
            }
        }

        return ResolvedMascotLook(
            baseThemeIdForLucyMascot = baseThemeIdForLucyMascot,
            effectiveExpression = effectiveExpression,
            outfitItem = outfitItem,
            hairstyleItem = hairstyleItem,
            hatItem = hatItem,
            eyewearItem = eyewearItem,
            accessoryItem = accessoryItem,
            environmentItem = environmentItem,
            animationItem = animationItem,
            primaryAccent = if (normalized.syncEyewearWithTheme) {
                activeTheme.colorScheme.primary
            } else {
                builtInThemeSpec.outfit.accent
            },
            secondaryAccent = activeTheme.colorScheme.secondary,
            hoodieColor = resolvedBaseSpec.outfit.hoodie,
            backdropColor = resolvedBaseSpec.outfit.backdrop,
            renderOverlayAccessory = renderOverlayAccessory,
            renderEyewearStyle = renderEyewearStyle,
            compatibilityNotes = notes,
        )
    }

    private fun nearestCleanNoneThemeId(activeTheme: ThemeSpec): String {
        if (activeTheme.outfit.accessory == MascotAccessory.NONE && ThemeCatalog.isKnownTheme(activeTheme.id)) {
            return activeTheme.id
        }
        val cleanCandidates = listOf(
            "sandstone-calm",
            "harbor-blue",
            "nordic-chalk",
            "zen-ink",
            "charcoal-crimson",
            "wave-interference",
            "midnight-quiet",
            "iron-forge",
            "sea-salt",
            "volcanic-ash",
        )
        val target = activeTheme.colorScheme.primary
        return cleanCandidates.minByOrNull { candidateId ->
            val spec = ThemeCatalog.findOrDefault(candidateId)
            val dr = spec.outfit.hoodie.red - target.red
            val dg = spec.outfit.hoodie.green - target.green
            val db = spec.outfit.hoodie.blue - target.blue
            dr * dr + dg * dg + db * db
        } ?: "sandstone-calm"
    }

    fun expressionSummary(config: MascotPreferencesConfig): String {
        val expr = config.preferredExpressionOrNull()
        return if (expr == null) {
            "Dynamic (Auto)"
        } else {
            LucyDashboardAdvisor.accessibilityDescription(expr)
                .removePrefix("Lucy ")
                .replaceFirstChar { it.uppercase() }
        }
    }
}
