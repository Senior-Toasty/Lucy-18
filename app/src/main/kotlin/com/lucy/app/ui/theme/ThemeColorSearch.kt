package com.lucy.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.lucy.app.data.prefs.UserPreferences
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.sqrt

enum class DominantColorFamily(
    val label: String,
    val swatch: Color,
) {
    RED("Red", Color(0xFFDC2626)),
    PINK("Pink", Color(0xFFEC4899)),
    AMBER("Amber & Gold", Color(0xFFF59E0B)),
    GREEN("Green", Color(0xFF10B981)),
    TEAL("Teal & Cyan", Color(0xFF06B6D4)),
    BLUE("Blue", Color(0xFF2563EB)),
    PURPLE("Purple", Color(0xFF8B5CF6)),
    NEUTRAL("Cream & Sand", Color(0xFFD6C2A3)),
    CHARCOAL("Slate & Ink", Color(0xFF334155)),
}

data class ColorShadeChip(
    val label: String,
    val query: String,
    val swatch: Color,
    val hex: String,
)

internal data class ColorQueryProfile(
    val terms: List<String>,
    val referenceColor: Color,
    val keywordTokens: List<String>,
    val maxColorDistance: Float = 0.42f,
    val family: DominantColorFamily? = null,
    val isBroadFamilyQuery: Boolean = false,
)

internal data class HslColorSample(
    val red: Float,
    val green: Float,
    val blue: Float,
    val hue: Float,
    val saturation: Float,
    val lightness: Float,
)

internal data class CompiledColorProfile(
    val profile: ColorQueryProfile,
    val referenceSample: HslColorSample,
)

internal data class ParsedColorQuery(
    val matchedProfiles: List<CompiledColorProfile>,
    val remainingTextTokens: List<String>,
)

internal data class CompiledColorQuery(
    val queryLower: String,
    val isEmpty: Boolean,
    private val matchedProfiles: List<CompiledColorProfile>,
    val remainingTextTokens: List<String>,
    val requestedFamilies: Set<DominantColorFamily>,
) {
    val hasProfiles: Boolean get() = matchedProfiles.isNotEmpty()
    val profileCount: Int get() = matchedProfiles.size
    fun profiles(): List<CompiledColorProfile> = matchedProfiles
}

private class CompiledThemeMetadata(
    val specRef: ThemeSpec,
    val nameLower: String,
    val subtitleLower: String,
    val categoryLower: String,
    val animLower: String,
    val combinedText: String,
    val primarySample: HslColorSample,
    val secondarySample: HslColorSample,
    val hoodieSample: HslColorSample,
    val accentSample: HslColorSample,
    val primaryContainerSample: HslColorSample,
    val secondaryContainerSample: HslColorSample,
    val tertiarySample: HslColorSample?,
    val backgroundSample: HslColorSample,
    val surfaceSample: HslColorSample,
    val primaryFamily: DominantColorFamily,
    val secondaryFamily: DominantColorFamily,
    val accentFamily: DominantColorFamily,
    val roleFamilies: Set<DominantColorFamily>,
    val dominantFamilies: Set<DominantColorFamily>,
)

/**
 * Shared colour-search taxonomy and shade-distance engine powering onboarding colour discovery
 * and Theme Studio search. Inspects actual theme palette colour metadata (primary, secondary,
 * background, surface, outfit, tertiary) for both built-in and user-created themes, and supports
 * multi-colour terms, dominant colour filtering, and combined colour + theme-name queries.
 */
object ThemeColorSearch {
    val quickShadeChips: List<ColorShadeChip> = listOf(
        ColorShadeChip("Soft pink", "soft pink", Color(0xFFF48FB1), "#E95D8D"),
        ColorShadeChip("Baby pink", "baby pink", Color(0xFFF7B2C9), "#E86E97"),
        ColorShadeChip("Blush pink", "blush pink", Color(0xFFEE96B2), "#DC5B85"),
        ColorShadeChip("Dusty rose", "dusty rose", Color(0xFFC97A8E), "#B85C74"),
        ColorShadeChip("Cherry red", "cherry red", Color(0xFFD62839), "#D62839"),
        ColorShadeChip("Baby blue", "baby blue", Color(0xFF7EC8E3), "#2B9BC8"),
        ColorShadeChip("Powder blue", "powder blue", Color(0xFF8AB4D8), "#3D7DB3"),
        ColorShadeChip("Navy blue", "navy blue", Color(0xFF1E3A8A), "#1E3A8A"),
        ColorShadeChip("Lavender", "lavender", Color(0xFFA78BFA), "#8B5CF6"),
        ColorShadeChip("Lilac", "lilac", Color(0xFFB794F4), "#9B6CE6"),
        ColorShadeChip("Sage green", "sage green", Color(0xFF52796F), "#3A725E"),
        ColorShadeChip("Mint green", "mint green", Color(0xFF2DD4BF), "#10B981"),
        ColorShadeChip("Emerald", "emerald", Color(0xFF059669), "#059669"),
        ColorShadeChip("Cream", "cream", Color(0xFFEBD9B4), "#B88B4A"),
        ColorShadeChip("Ivory", "ivory", Color(0xFFF6EFE0), "#9C7A42"),
        ColorShadeChip("Beige", "beige", Color(0xFFD9C5A3), "#9B7B54"),
        ColorShadeChip("Champagne", "champagne", Color(0xFFD8BE8A), "#B08942"),
        ColorShadeChip("Charcoal", "charcoal", Color(0xFF334155), "#334155"),
        ColorShadeChip("Graphite", "graphite", Color(0xFF475569), "#475569"),
    )

    private val profiles: List<ColorQueryProfile> = listOf(
        // Pinks & Roses
        ColorQueryProfile(
            terms = listOf("soft pink", "pastel pink", "petal pink", "pink"),
            referenceColor = Color(0xFFF06292),
            keywordTokens = listOf("pink", "sakura", "blossom", "rose", "petal", "porcelain", "fae", "unicorn", "camellia", "pastel"),
            maxColorDistance = 0.45f,
            family = DominantColorFamily.PINK,
            isBroadFamilyQuery = true,
        ),
        ColorQueryProfile(
            terms = listOf("baby pink", "light pink", "cotton candy"),
            referenceColor = Color(0xFFF48FB1),
            keywordTokens = listOf("sakura", "blossom", "rose", "porcelain", "fae", "peach", "pastel", "petal", "silk"),
            maxColorDistance = 0.46f,
            family = DominantColorFamily.PINK,
        ),
        ColorQueryProfile(
            terms = listOf("blush pink", "blush", "rosy"),
            referenceColor = Color(0xFFE57399),
            keywordTokens = listOf("blush", "rose", "sakura", "porcelain", "camellia", "lissajous", "obsidian rose"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.PINK,
        ),
        ColorQueryProfile(
            terms = listOf("dusty rose", "mauve rose", "rose gold", "rose"),
            referenceColor = Color(0xFFC25E7C),
            keywordTokens = listOf("rose", "dusty", "porcelain", "obsidian rose", "rose gold", "plum", "camellia", "blossom"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.PINK,
        ),
        ColorQueryProfile(
            terms = listOf("hot pink", "neon pink", "magenta", "fuchsia"),
            referenceColor = Color(0xFFEC4899),
            keywordTokens = listOf("magenta", "arcade", "disco", "plasma", "vapor", "rose", "orchid"),
            maxColorDistance = 0.42f,
            family = DominantColorFamily.PINK,
        ),
        // Reds
        ColorQueryProfile(
            terms = listOf("cherry red", "cherry", "crimson", "ruby", "red", "scarlet", "vermilion"),
            referenceColor = Color(0xFFDC2626),
            keywordTokens = listOf("cherry", "crimson", "ruby", "vermilion", "scarlet", "garnet", "cardinal", "dragon", "stained", "camellia"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.RED,
            isBroadFamilyQuery = true,
        ),
        ColorQueryProfile(
            terms = listOf("burgundy", "wine", "bordeaux", "maroon"),
            referenceColor = Color(0xFF9F1239),
            keywordTokens = listOf("bordeaux", "cranberry", "ruby", "crimson", "garnet", "velvet"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.RED,
        ),
        ColorQueryProfile(
            terms = listOf("coral", "coral red", "salmon"),
            referenceColor = Color(0xFFF45B4B),
            keywordTokens = listOf("coral", "tulip", "origami", "kinetic", "cyber peach", "apricot"),
            maxColorDistance = 0.40f,
            family = DominantColorFamily.RED,
        ),
        // Blues
        ColorQueryProfile(
            terms = listOf("baby blue", "light blue", "sky blue", "ice blue", "pastel blue"),
            referenceColor = Color(0xFF38BDF8),
            keywordTokens = listOf("sky", "cloud", "glacier", "arctic", "ice", "winter", "fro", "cerulean", "comet", "ocean", "blue"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.BLUE,
        ),
        ColorQueryProfile(
            terms = listOf("powder blue", "soft blue", "periwinkle", "mist blue"),
            referenceColor = Color(0xFF60A5FA),
            keywordTokens = listOf("periwinkle", "cloud", "alpine", "fog", "glacier", "silver", "blue", "arctic"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.BLUE,
        ),
        ColorQueryProfile(
            terms = listOf("navy blue", "navy", "midnight blue", "deep blue", "dark blue", "indigo"),
            referenceColor = Color(0xFF1E3A8A),
            keywordTokens = listOf("navy", "indigo", "midnight", "harbor", "blueprint", "pacific", "mosaic", "nautical", "monaco", "thunderhead", "ukiyo"),
            maxColorDistance = 0.46f,
            family = DominantColorFamily.BLUE,
        ),
        ColorQueryProfile(
            terms = listOf("blue", "cobalt", "royal blue", "sapphire", "azure", "cerulean"),
            referenceColor = Color(0xFF2563EB),
            keywordTokens = listOf("blue", "cobalt", "sapphire", "azure", "cerulean", "ocean", "harbor", "skyline", "architect"),
            maxColorDistance = 0.45f,
            family = DominantColorFamily.BLUE,
            isBroadFamilyQuery = true,
        ),
        ColorQueryProfile(
            terms = listOf("cyan", "aqua", "turquoise", "teal", "aquamarine", "lagoon"),
            referenceColor = Color(0xFF06B6D4),
            keywordTokens = listOf("cyan", "aqua", "turquoise", "teal", "lagoon", "aurora", "ocean", "pulsar", "mermaid", "vapor"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.TEAL,
            isBroadFamilyQuery = true,
        ),
        // Purples
        ColorQueryProfile(
            terms = listOf("lavender", "pastel purple", "soft purple"),
            referenceColor = Color(0xFFA78BFA),
            keywordTokens = listOf("lavender", "lilac", "violet", "pastel chalk", "pearl oyster", "midnight quiet"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.PURPLE,
        ),
        ColorQueryProfile(
            terms = listOf("lilac", "mauve", "orchid"),
            referenceColor = Color(0xFFC084FC),
            keywordTokens = listOf("lilac", "lavender", "orchid", "fae", "unicorn", "electric berry", "violet"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.PURPLE,
        ),
        ColorQueryProfile(
            terms = listOf("purple", "violet", "plum", "amethyst", "deep purple", "ultraviolet"),
            referenceColor = Color(0xFF7E22CE),
            keywordTokens = listOf("purple", "violet", "plum", "amethyst", "quasar", "starlight", "nocturne", "ultraviolet", "berry"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.PURPLE,
            isBroadFamilyQuery = true,
        ),
        // Greens
        ColorQueryProfile(
            terms = listOf("sage green", "sage", "muted green", "eucalyptus", "moss"),
            referenceColor = Color(0xFF3E7B64),
            keywordTokens = listOf("sage", "eucalyptus", "moss", "birch", "blossom", "pebble", "olive", "forest", "leaf"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.GREEN,
        ),
        ColorQueryProfile(
            terms = listOf("mint green", "mint", "seafoam", "spearmint"),
            referenceColor = Color(0xFF2DD4BF),
            keywordTokens = listOf("mint", "seafoam", "spearmint", "linen mint", "graphite mint", "dew", "cyber mint", "basalt"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.TEAL,
        ),
        ColorQueryProfile(
            terms = listOf("emerald", "jade", "forest green", "pine", "green", "olive", "lime", "matcha"),
            referenceColor = Color(0xFF10B981),
            keywordTokens = listOf("emerald", "jade", "forest", "canopy", "clover", "bamboo", "matcha", "kelp", "matrix", "holo", "radium", "green", "alpine", "fern", "pine"),
            maxColorDistance = 0.45f,
            family = DominantColorFamily.GREEN,
            isBroadFamilyQuery = true,
        ),
        // Yellows & Oranges
        ColorQueryProfile(
            terms = listOf("yellow", "butter yellow", "lemon", "gold", "golden", "amber", "honey", "citrine", "saffron"),
            referenceColor = Color(0xFFF59E0B),
            keywordTokens = listOf("gold", "amber", "citrine", "butter", "sun", "honey", "alchemy", "saffron", "classic", "harvest", "solstice"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.AMBER,
            isBroadFamilyQuery = true,
        ),
        ColorQueryProfile(
            terms = listOf("orange", "peach", "apricot", "tangerine", "burnt orange", "terracotta", "copper", "bronze"),
            referenceColor = Color(0xFFF97316),
            keywordTokens = listOf("peach", "apricot", "tangerine", "orange", "terracotta", "copper", "autumn", "pumpkin", "solar", "sunset", "mirage", "martian"),
            maxColorDistance = 0.44f,
            family = DominantColorFamily.AMBER,
            isBroadFamilyQuery = true,
        ),
        // Neutrals & Metallics
        ColorQueryProfile(
            terms = listOf("cream", "buttercream", "warm white", "linen"),
            referenceColor = Color(0xFFE7D3AF),
            keywordTokens = listOf("cream", "sunbeam", "linen", "oat", "paper", "gouache", "celestial", "bauhaus", "sunlit", "warm"),
            maxColorDistance = 0.46f,
            family = DominantColorFamily.NEUTRAL,
        ),
        ColorQueryProfile(
            terms = listOf("ivory", "alabaster", "porcelain", "pearl", "bone", "white"),
            referenceColor = Color(0xFFF5F1E6),
            keywordTokens = listOf("ivory", "alabaster", "porcelain", "pearl", "chalk", "white", "marble", "glacier", "snow", "nordic", "paper"),
            maxColorDistance = 0.46f,
            family = DominantColorFamily.NEUTRAL,
        ),
        ColorQueryProfile(
            terms = listOf("beige", "sand", "sandstone", "taupe", "stone", "cashmere", "tan", "warm grey"),
            referenceColor = Color(0xFFD2BC9B),
            keywordTokens = listOf("beige", "sand", "sandstone", "taupe", "stone", "cashmere", "oat", "dune", "limestone", "pebble", "parchment"),
            maxColorDistance = 0.46f,
            family = DominantColorFamily.NEUTRAL,
        ),
        ColorQueryProfile(
            terms = listOf("champagne", "silk", "platinum", "silver", "metallic"),
            referenceColor = Color(0xFFD8BE8A),
            keywordTokens = listOf("champagne", "silk", "silver", "platinum", "pewter", "pearl", "gold", "velvet obsidian"),
            maxColorDistance = 0.46f,
            family = DominantColorFamily.NEUTRAL,
        ),
        ColorQueryProfile(
            terms = listOf("charcoal", "obsidian", "ink", "black", "dark grey", "carbon"),
            referenceColor = Color(0xFF1F2937),
            keywordTokens = listOf("charcoal", "obsidian", "ink", "carbon", "zen", "iron", "basalt", "sumi", "gallery", "dark"),
            maxColorDistance = 0.46f,
            family = DominantColorFamily.CHARCOAL,
            isBroadFamilyQuery = true,
        ),
        ColorQueryProfile(
            terms = listOf("graphite", "slate", "grey", "gray", "ash", "titanium"),
            referenceColor = Color(0xFF475569),
            keywordTokens = listOf("graphite", "slate", "monolith", "titanium", "pewter", "ash", "fjord", "abyssal", "fog"),
            maxColorDistance = 0.46f,
            family = DominantColorFamily.CHARCOAL,
            isBroadFamilyQuery = true,
        ),
    )

    private val connectorWords: Set<String> = setOf("and", "&", "+", "with", "/")
    private val whitespaceRegex = Regex("""\s+""")

    private val compiledProfiles: List<CompiledColorProfile> = profiles.map { profile ->
        CompiledColorProfile(
            profile = profile,
            referenceSample = toHslSample(profile.referenceColor),
        )
    }

    private val themeMetadataCache = ConcurrentHashMap<String, CompiledThemeMetadata>()

    private fun toHslSample(color: Color): HslColorSample {
        val (h, s, l) = rgbToHsl(color)
        return HslColorSample(
            red = color.red,
            green = color.green,
            blue = color.blue,
            hue = h,
            saturation = s,
            lightness = l,
        )
    }

    private fun classifySampleFamily(sample: HslColorSample): DominantColorFamily {
        val h = sample.hue
        val s = sample.saturation
        val l = sample.lightness
        if (s < 0.14f) {
            return if (l > 0.74f) DominantColorFamily.NEUTRAL else DominantColorFamily.CHARCOAL
        }
        if (l > 0.76f && s < 0.48f && h in 20f..62f) {
            return DominantColorFamily.NEUTRAL
        }
        return when {
            h < 15f || h >= 352f -> {
                if (l >= 0.64f && s < 0.76f) DominantColorFamily.PINK else DominantColorFamily.RED
            }
            h < 56f -> DominantColorFamily.AMBER
            h < 160f -> DominantColorFamily.GREEN
            h < 193f -> DominantColorFamily.TEAL
            h < 252f -> DominantColorFamily.BLUE
            h < 316f -> DominantColorFamily.PURPLE
            else -> DominantColorFamily.PINK
        }
    }

    private fun buildMetadata(spec: ThemeSpec): CompiledThemeMetadata {
        val primarySample = toHslSample(spec.colorScheme.primary)
        val secondarySample = toHslSample(spec.colorScheme.secondary)
        val hoodieSample = toHslSample(spec.outfit.hoodie)
        val accentSample = toHslSample(spec.outfit.accent)
        val primaryContainerSample = toHslSample(spec.colorScheme.primaryContainer)
        val secondaryContainerSample = toHslSample(spec.colorScheme.secondaryContainer)
        val tertiarySample = spec.animation.tertiaryColor?.let(::toHslSample)
        val backgroundSample = toHslSample(spec.colorScheme.background)
        val surfaceSample = toHslSample(spec.colorScheme.surface)

        val primaryFamily = classifySampleFamily(primarySample)
        val secondaryFamily = classifySampleFamily(secondarySample)
        val accentFamily = classifySampleFamily(accentSample)

        val domFamilies = linkedSetOf<DominantColorFamily>()
        domFamilies += primaryFamily
        domFamilies += secondaryFamily
        domFamilies += classifySampleFamily(hoodieSample)
        domFamilies += accentFamily
        val bgFamily = classifySampleFamily(backgroundSample)
        if (backgroundSample.saturation >= 0.18f ||
            (bgFamily == DominantColorFamily.CHARCOAL && backgroundSample.lightness < 0.14f) ||
            bgFamily == DominantColorFamily.NEUTRAL
        ) {
            domFamilies += bgFamily
        }
        if (surfaceSample.saturation >= 0.20f) {
            domFamilies += classifySampleFamily(surfaceSample)
        }
        if (tertiarySample != null && tertiarySample.saturation >= 0.22f) {
            domFamilies += classifySampleFamily(tertiarySample)
        }

        val nameLower = spec.name.lowercase()
        val subtitleLower = spec.subtitle.lowercase()
        val categoryLower = spec.category.label.lowercase()
        val animLower = spec.animation.style.label.lowercase()
        val combinedText = if (spec.id.startsWith("custom-")) {
            "$nameLower $subtitleLower $categoryLower $animLower custom my theme"
        } else {
            "$nameLower $subtitleLower $categoryLower $animLower "
        }

        return CompiledThemeMetadata(
            specRef = spec,
            nameLower = nameLower,
            subtitleLower = subtitleLower,
            categoryLower = categoryLower,
            animLower = animLower,
            combinedText = combinedText,
            primarySample = primarySample,
            secondarySample = secondarySample,
            hoodieSample = hoodieSample,
            accentSample = accentSample,
            primaryContainerSample = primaryContainerSample,
            secondaryContainerSample = secondaryContainerSample,
            tertiarySample = tertiarySample,
            backgroundSample = backgroundSample,
            surfaceSample = surfaceSample,
            primaryFamily = primaryFamily,
            secondaryFamily = secondaryFamily,
            accentFamily = accentFamily,
            roleFamilies = setOf(primaryFamily, secondaryFamily, accentFamily),
            dominantFamilies = domFamilies,
        )
    }

    private fun metadataFor(spec: ThemeSpec): CompiledThemeMetadata {
        if (spec.id.startsWith("custom-")) {
            return buildMetadata(spec)
        }
        val cached = themeMetadataCache[spec.id]
        if (cached != null && cached.specRef === spec) {
            return cached
        }
        return buildMetadata(spec).also { built ->
            themeMetadataCache[spec.id] = built
        }
    }

    fun extractPaletteColors(spec: ThemeSpec): List<Color> =
        listOfNotNull(
            spec.colorScheme.primary,
            spec.colorScheme.secondary,
            spec.outfit.hoodie,
            spec.outfit.accent,
            spec.colorScheme.primaryContainer,
            spec.colorScheme.secondaryContainer,
            spec.colorScheme.background,
            spec.colorScheme.surface,
            spec.animation.tertiaryColor,
        )

    fun classifyColorFamily(color: Color): DominantColorFamily =
        classifySampleFamily(toHslSample(color))

    fun primaryDominantFamily(spec: ThemeSpec): DominantColorFamily =
        metadataFor(spec).primaryFamily

    fun dominantColorFamilies(spec: ThemeSpec): Set<DominantColorFamily> =
        metadataFor(spec).dominantFamilies

    fun matchesDominantColor(
        spec: ThemeSpec,
        family: DominantColorFamily?,
    ): Boolean {
        if (family == null) return true
        return family in metadataFor(spec).dominantFamilies
    }

    private fun parseQuery(rawQuery: String): ParsedColorQuery {
        val cleaned = rawQuery.trim().lowercase()
            .replace(",", " ")
            .replace("+", " ")
            .replace("&", " ")
        val tokens = cleaned.split(whitespaceRegex).filter { it.isNotBlank() && it !in connectorWords }
        if (tokens.isEmpty()) return ParsedColorQuery(emptyList(), emptyList())

        val exactWholeProfile = compiledProfiles.firstOrNull { cp -> cp.profile.terms.any { it == cleaned } }
        if (exactWholeProfile != null) {
            return ParsedColorQuery(listOf(exactWholeProfile), emptyList())
        }

        val matchedProfiles = mutableListOf<CompiledColorProfile>()
        val remainingTextTokens = mutableListOf<String>()
        var idx = 0
        while (idx < tokens.size) {
            var consumedTwoWords = false
            if (idx + 1 < tokens.size) {
                val twoWord = "${tokens[idx]} ${tokens[idx + 1]}"
                val twoWordMatch = compiledProfiles.firstOrNull { cp -> cp.profile.terms.any { it == twoWord } }
                if (twoWordMatch != null) {
                    if (twoWordMatch !in matchedProfiles) matchedProfiles += twoWordMatch
                    idx += 2
                    consumedTwoWords = true
                }
            }
            if (!consumedTwoWords) {
                val word = tokens[idx]
                val singleMatch = compiledProfiles.firstOrNull { cp ->
                    cp.profile.terms.any { term -> term == word }
                } ?: if (tokens.size == 1 && word.length >= 4) {
                    compiledProfiles.firstOrNull { cp ->
                        cp.profile.terms.any { term -> term.startsWith(word) }
                    }
                } else {
                    null
                }
                if (singleMatch != null) {
                    if (singleMatch !in matchedProfiles) matchedProfiles += singleMatch
                } else {
                    remainingTextTokens += word
                }
                idx += 1
            }
        }

        return ParsedColorQuery(
            matchedProfiles = matchedProfiles,
            remainingTextTokens = remainingTextTokens,
        )
    }

    internal fun compileQuery(rawQuery: String): CompiledColorQuery {
        val queryLower = rawQuery.trim().lowercase()
        if (queryLower.isEmpty()) {
            return CompiledColorQuery(
                queryLower = "",
                isEmpty = true,
                matchedProfiles = emptyList(),
                remainingTextTokens = emptyList(),
                requestedFamilies = emptySet(),
            )
        }
        val parsed = parseQuery(rawQuery)
        val families = parsed.matchedProfiles.mapNotNull { it.profile.family }.toSet()
        return CompiledColorQuery(
            queryLower = queryLower,
            isEmpty = false,
            matchedProfiles = parsed.matchedProfiles,
            remainingTextTokens = parsed.remainingTextTokens,
            requestedFamilies = families,
        )
    }

    private fun profileColorScore(
        meta: CompiledThemeMetadata,
        compiledProfile: CompiledColorProfile,
    ): Int {
        val profile = compiledProfile.profile
        val ref = compiledProfile.referenceSample
        val primaryDist = colorSampleDistance(meta.primarySample, ref)
        val secondaryDist = colorSampleDistance(meta.secondarySample, ref)
        val hoodieDist = colorSampleDistance(meta.hoodieSample, ref)
        val accentDist = colorSampleDistance(meta.accentSample, ref)
        val containerDist = minOf(
            colorSampleDistance(meta.primaryContainerSample, ref),
            colorSampleDistance(meta.secondaryContainerSample, ref),
        )
        val tertiaryDist = meta.tertiarySample?.let {
            colorSampleDistance(it, ref)
        } ?: 1f
        val bgDist = colorSampleDistance(meta.backgroundSample, ref)
        val surfaceDist = colorSampleDistance(meta.surfaceSample, ref)

        val weightedBest = minOf(
            primaryDist,
            hoodieDist,
            secondaryDist * 1.06f,
            accentDist * 1.08f,
            containerDist * 1.12f,
            tertiaryDist * 1.14f,
            bgDist * 1.18f,
            surfaceDist * 1.22f,
        )

        val familyMatched = profile.isBroadFamilyQuery &&
            profile.family != null &&
            profile.family in meta.dominantFamilies

        if (weightedBest > profile.maxColorDistance && !familyMatched) {
            return 0
        }

        var points = if (weightedBest <= profile.maxColorDistance) {
            ((1f - weightedBest / profile.maxColorDistance) * 60f).toInt().coerceAtLeast(10)
        } else {
            18
        }

        if (profile.family != null && meta.primaryFamily == profile.family) {
            points += 18
        }
        return points
    }

    internal fun scoreCompiledMatch(spec: ThemeSpec, compiled: CompiledColorQuery): Int {
        if (compiled.isEmpty) return 1
        val query = compiled.queryLower
        val meta = metadataFor(spec)

        if (!compiled.hasProfiles) {
            var textScore = 0
            if (meta.nameLower == query) textScore += 120
            if (meta.nameLower.contains(query)) textScore += 70
            if (meta.subtitleLower.contains(query)) textScore += 45
            if (meta.categoryLower.contains(query) || meta.animLower.contains(query)) textScore += 30
            if (compiled.remainingTextTokens.size > 1 &&
                compiled.remainingTextTokens.all { meta.combinedText.contains(it) }
            ) {
                textScore += 36
            } else if (compiled.remainingTextTokens.size == 1 &&
                meta.combinedText.contains(compiled.remainingTextTokens.first())
            ) {
                textScore += 24
            }
            return textScore
        }

        var colorScoreTotal = 0
        val matchedProfiles = compiled.profiles()
        for (compiledProfile in matchedProfiles) {
            val cScore = profileColorScore(meta, compiledProfile)
            if (cScore == 0) {
                return 0
            }
            colorScoreTotal += cScore
        }

        var nameBoost = 0
        if (compiled.remainingTextTokens.isNotEmpty()) {
            val allTextMatch = compiled.remainingTextTokens.all { token -> meta.combinedText.contains(token) }
            if (!allTextMatch) {
                return 0
            }
            nameBoost += 55
            if (compiled.remainingTextTokens.any { meta.nameLower.contains(it) }) {
                nameBoost += 35
            }
        }

        if (meta.nameLower == query) nameBoost += 60
        else if (meta.nameLower.contains(query)) nameBoost += 30

        for (compiledProfile in matchedProfiles) {
            for (token in compiledProfile.profile.keywordTokens) {
                if (meta.combinedText.contains(token)) {
                    nameBoost += 8
                }
            }
        }

        if (compiled.profileCount >= 2) {
            val distinctHitCount = compiled.requestedFamilies.count { it in meta.roleFamilies }
            if (distinctHitCount >= 2) {
                colorScoreTotal += 32 * distinctHitCount
            }
        }

        return colorScoreTotal + nameBoost
    }

    fun scoreMatch(spec: ThemeSpec, rawQuery: String): Int =
        scoreCompiledMatch(spec, compileQuery(rawQuery))

    fun search(
        themes: List<ThemeSpec>,
        query: String,
    ): List<ThemeSpec> {
        val compiled = compileQuery(query)
        if (compiled.isEmpty) return themes
        return themes
            .mapNotNull { spec ->
                val score = scoreCompiledMatch(spec, compiled)
                if (score > 0) spec to score else null
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    fun parseHexColorOrNull(raw: String?): Color? {
        val normalized = UserPreferences.normalizeHexOrNull(raw) ?: return null
        val hexInt = normalized.removePrefix("#").toLongOrNull(16) ?: return null
        return Color((0xFF000000L or hexInt).toInt())
    }

    fun toHexString(color: Color): String {
        val r = (color.red.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        val g = (color.green.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        val b = (color.blue.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return "#%02X%02X%02X".format(r, g, b)
    }

    internal fun rgbToHsl(color: Color): Triple<Float, Float, Float> {
        val r = color.red.coerceIn(0f, 1f)
        val g = color.green.coerceIn(0f, 1f)
        val b = color.blue.coerceIn(0f, 1f)
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val l = (max + min) / 2f
        if (delta < 1e-4f) {
            return Triple(215f, 0f, l)
        }
        val s = if (l < 0.5f) delta / (max + min) else delta / (2f - max - min)
        val rawHue = when (max) {
            r -> ((g - b) / delta) + (if (g < b) 6f else 0f)
            g -> ((b - r) / delta) + 2f
            else -> ((r - g) / delta) + 4f
        }
        return Triple(((rawHue * 60f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun colorSampleDistance(a: HslColorSample, b: HslColorSample): Float {
        val dr = a.red - b.red
        val dg = a.green - b.green
        val db = a.blue - b.blue
        val rgbDist = sqrt(dr * dr + dg * dg + db * db) / 1.732f
        val dh = abs(a.hue - b.hue).let { minOf(it, 360f - it) } / 180f
        return if (a.saturation < 0.14f && b.saturation < 0.14f) {
            rgbDist
        } else {
            rgbDist * 0.6f + dh * 0.4f
        }
    }
}
