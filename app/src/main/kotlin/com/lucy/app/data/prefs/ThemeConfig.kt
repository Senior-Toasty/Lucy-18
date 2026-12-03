package com.lucy.app.data.prefs

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val HEX_6_REGEX = Regex("""^#[0-9A-F]{6}$""")

fun normalizeThemeHexOrNull(raw: String?): String? {
    val cleaned = raw?.trim()?.uppercase() ?: return null
    val prefixed = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
    return prefixed.takeIf { HEX_6_REGEX.matches(it) }
}

enum class ThemeIntensityPreset(
    val label: String,
    val intensity: Float,
) {
    SOFT("Soft", 0.65f),
    BALANCED("Balanced", 1.00f),
    VIVID("Vivid", 1.28f),
    ;

    companion object {
        fun nearest(intensity: Float): ThemeIntensityPreset =
            entries.minByOrNull { kotlin.math.abs(it.intensity - intensity) } ?: BALANCED
    }
}

@Serializable
data class UserCustomTheme(
    val id: String,
    val name: String,
    val isDarkDefault: Boolean = false,
    val primaryHex: String = DEFAULT_CUSTOM_PRIMARY_HEX,
    val accentHex: String = DEFAULT_CUSTOM_ACCENT_HEX,
    val backgroundHex: String? = null,
    val surfaceHex: String? = null,
    val colorIntensity: Float = ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY,
    val animationStyleName: String = "FLUID_BOKEH",
    val particleStyleName: String = "SPARKLES",
) {
    companion object {
        const val MAX_NAME_LENGTH = 32
        const val MAX_ID_LENGTH = 48
        const val DEFAULT_CUSTOM_PRIMARY_HEX = "#E95D8D"
        const val DEFAULT_CUSTOM_ACCENT_HEX = "#2B9BC8"

        fun sanitizedOrNull(raw: UserCustomTheme): UserCustomTheme? {
            val cleanId = raw.id.trim()
                .replace(Regex("""[^a-zA-Z0-9_-]"""), "-")
                .trim('-')
                .take(MAX_ID_LENGTH)
                .takeIf { it.isNotEmpty() }
                ?: return null
            val prefixedId = if (cleanId.startsWith("custom-")) cleanId else "custom-$cleanId"
            val cleanName = raw.name.trim()
                .replace(Regex("""\s+"""), " ")
                .take(MAX_NAME_LENGTH)
                .ifEmpty { "My Custom Theme" }
            val primary = normalizeThemeHexOrNull(raw.primaryHex) ?: DEFAULT_CUSTOM_PRIMARY_HEX
            val accent = normalizeThemeHexOrNull(raw.accentHex) ?: DEFAULT_CUSTOM_ACCENT_HEX
            val bg = normalizeThemeHexOrNull(raw.backgroundHex)
            val surface = normalizeThemeHexOrNull(raw.surfaceHex)
            val safeIntensity = sanitizeColorIntensity(raw.colorIntensity)

            return UserCustomTheme(
                id = prefixedId,
                name = cleanName,
                isDarkDefault = raw.isDarkDefault,
                primaryHex = primary,
                accentHex = accent,
                backgroundHex = bg,
                surfaceHex = surface,
                colorIntensity = safeIntensity,
                animationStyleName = raw.animationStyleName.trim().ifEmpty { "FLUID_BOKEH" },
                particleStyleName = raw.particleStyleName.trim().ifEmpty { "SPARKLES" },
            )
        }
    }
}

fun sanitizeColorIntensity(raw: Float): Float {
    if (!raw.isFinite()) return ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY
    return raw.coerceIn(
        ThemePreferencesConfig.MIN_COLOR_INTENSITY,
        ThemePreferencesConfig.MAX_COLOR_INTENSITY,
    )
}

data class ThemePreferencesConfig(
    val themeId: String = DEFAULT_THEME_ID,
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val customPrimaryHex: String? = null,
    val customAccentHex: String? = null,
    val customBackgroundHex: String? = null,
    val customSurfaceHex: String? = null,
    val colorIntensity: Float = DEFAULT_COLOR_INTENSITY,
    val particlesEnabled: Boolean = true,
    val favoriteThemeIds: Set<String> = emptySet(),
    val recentThemeIds: List<String> = emptyList(),
    val customThemes: List<UserCustomTheme> = emptyList(),
) {
    fun isDefault(): Boolean = this == DEFAULT

    fun hasCustomOverrides(): Boolean =
        customPrimaryHex != null ||
            customAccentHex != null ||
            customBackgroundHex != null ||
            customSurfaceHex != null ||
            kotlin.math.abs(colorIntensity - DEFAULT_COLOR_INTENSITY) > 0.01f

    fun withRecordedRecent(selectedId: String): ThemePreferencesConfig {
        val clean = selectedId.trim().takeIf { it.isNotEmpty() } ?: return this
        val updated = (listOf(clean) + recentThemeIds.filter { it != clean }).take(MAX_RECENT_THEMES)
        return copy(themeId = clean, recentThemeIds = updated)
    }

    companion object {
        const val DEFAULT_THEME_ID = "classic-lucy"
        const val DEFAULT_COLOR_INTENSITY = 1.0f
        const val MIN_COLOR_INTENSITY = 0.50f
        const val MAX_COLOR_INTENSITY = 1.35f
        const val MAX_RECENT_THEMES = 12
        const val MAX_CUSTOM_THEMES = 20

        val DEFAULT: ThemePreferencesConfig = ThemePreferencesConfig()

        fun sanitized(
            themeId: String = DEFAULT_THEME_ID,
            appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
            customPrimaryHex: String? = null,
            customAccentHex: String? = null,
            customBackgroundHex: String? = null,
            customSurfaceHex: String? = null,
            colorIntensity: Float = DEFAULT_COLOR_INTENSITY,
            particlesEnabled: Boolean = true,
            favoriteThemeIds: Set<String> = emptySet(),
            recentThemeIds: List<String> = emptyList(),
            customThemes: List<UserCustomTheme> = emptyList(),
        ): ThemePreferencesConfig {
            val safeCustomThemes = customThemes
                .mapNotNull { UserCustomTheme.sanitizedOrNull(it) }
                .distinctBy { it.id }
                .take(MAX_CUSTOM_THEMES)

            val cleanThemeId = themeId.trim().takeIf { it.isNotEmpty() } ?: DEFAULT_THEME_ID
            val safeFavs = favoriteThemeIds
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            val safeRecents = recentThemeIds
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(MAX_RECENT_THEMES)

            return ThemePreferencesConfig(
                themeId = cleanThemeId,
                appearanceMode = appearanceMode,
                customPrimaryHex = normalizeThemeHexOrNull(customPrimaryHex),
                customAccentHex = normalizeThemeHexOrNull(customAccentHex),
                customBackgroundHex = normalizeThemeHexOrNull(customBackgroundHex),
                customSurfaceHex = normalizeThemeHexOrNull(customSurfaceHex),
                colorIntensity = sanitizeColorIntensity(colorIntensity),
                particlesEnabled = particlesEnabled,
                favoriteThemeIds = safeFavs,
                recentThemeIds = safeRecents,
                customThemes = safeCustomThemes,
            )
        }
    }
}

@Serializable
private data class ThemeConfigPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val themeId: String = ThemePreferencesConfig.DEFAULT_THEME_ID,
    val appearanceMode: String = AppearanceMode.SYSTEM.storageValue,
    val customPrimaryHex: String? = null,
    val customAccentHex: String? = null,
    val customBackgroundHex: String? = null,
    val customSurfaceHex: String? = null,
    val colorIntensity: Float = ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY,
    val particlesEnabled: Boolean = true,
    val favoriteThemeIds: List<String> = emptyList(),
    val recentThemeIds: List<String> = emptyList(),
    val customThemes: List<UserCustomTheme> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
private data class ScopedThemeConfigsPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val accounts: Map<String, ThemeConfigPayload> = emptyMap(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object ThemeConfigCodec {
    private const val CURRENT_SCHEMA_VERSION = 1
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    fun encode(config: ThemePreferencesConfig): String =
        json.encodeToString(toPayload(sanitize(config)))

    fun decodeOrDefault(raw: String?): ThemePreferencesConfig {
        if (raw.isNullOrBlank()) return ThemePreferencesConfig.DEFAULT
        val payload = runCatching {
            json.decodeFromString(ThemeConfigPayload.serializer(), raw)
        }.getOrNull() ?: return ThemePreferencesConfig.DEFAULT
        return decodePayloadOrDefault(payload)
    }

    fun encodeAccountMap(configs: Map<String, ThemePreferencesConfig>): String {
        val cleanAccounts = configs.entries
            .mapNotNull { (uid, config) ->
                val cleanUid = uid.trim()
                if (cleanUid.isEmpty()) {
                    null
                } else {
                    cleanUid to toPayload(sanitize(config))
                }
            }
            .toMap()
        return json.encodeToString(
            ScopedThemeConfigsPayload(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                accounts = cleanAccounts,
            ),
        )
    }

    fun decodeAccountMap(raw: String?): Map<String, ThemePreferencesConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        val payload = runCatching {
            json.decodeFromString(ScopedThemeConfigsPayload.serializer(), raw)
        }.getOrNull() ?: return emptyMap()

        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return emptyMap()
        }

        return payload.accounts.entries
            .mapNotNull { (uid, entryPayload) ->
                val cleanUid = uid.trim()
                if (cleanUid.isEmpty()) {
                    null
                } else {
                    cleanUid to decodePayloadOrDefault(entryPayload)
                }
            }
            .toMap()
    }

    private fun sanitize(config: ThemePreferencesConfig): ThemePreferencesConfig =
        ThemePreferencesConfig.sanitized(
            themeId = config.themeId,
            appearanceMode = config.appearanceMode,
            customPrimaryHex = config.customPrimaryHex,
            customAccentHex = config.customAccentHex,
            customBackgroundHex = config.customBackgroundHex,
            customSurfaceHex = config.customSurfaceHex,
            colorIntensity = config.colorIntensity,
            particlesEnabled = config.particlesEnabled,
            favoriteThemeIds = config.favoriteThemeIds,
            recentThemeIds = config.recentThemeIds,
            customThemes = config.customThemes,
        )

    private fun toPayload(safe: ThemePreferencesConfig): ThemeConfigPayload =
        ThemeConfigPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            themeId = safe.themeId,
            appearanceMode = safe.appearanceMode.storageValue,
            customPrimaryHex = safe.customPrimaryHex,
            customAccentHex = safe.customAccentHex,
            customBackgroundHex = safe.customBackgroundHex,
            customSurfaceHex = safe.customSurfaceHex,
            colorIntensity = safe.colorIntensity,
            particlesEnabled = safe.particlesEnabled,
            favoriteThemeIds = safe.favoriteThemeIds.sorted(),
            recentThemeIds = safe.recentThemeIds,
            customThemes = safe.customThemes,
        )

    private fun decodePayloadOrDefault(payload: ThemeConfigPayload): ThemePreferencesConfig {
        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return ThemePreferencesConfig.DEFAULT
        }
        return ThemePreferencesConfig.sanitized(
            themeId = payload.themeId,
            appearanceMode = AppearanceMode.fromStorage(payload.appearanceMode),
            customPrimaryHex = payload.customPrimaryHex,
            customAccentHex = payload.customAccentHex,
            customBackgroundHex = payload.customBackgroundHex,
            customSurfaceHex = payload.customSurfaceHex,
            colorIntensity = payload.colorIntensity,
            particlesEnabled = payload.particlesEnabled,
            favoriteThemeIds = payload.favoriteThemeIds.toSet(),
            recentThemeIds = payload.recentThemeIds,
            customThemes = payload.customThemes,
        )
    }
}
