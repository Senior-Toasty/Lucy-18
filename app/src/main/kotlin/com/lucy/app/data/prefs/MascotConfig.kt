package com.lucy.app.data.prefs

import com.lucy.app.core.analytics.LucyExpression
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MascotPreferencesConfig(
    val outfitId: String = DEFAULT_OUTFIT_ID,
    val hatId: String = DEFAULT_HAT_ID,
    val eyewearId: String = DEFAULT_EYEWEAR_ID,
    val accessoryId: String = DEFAULT_ACCESSORY_ID,
    val environmentId: String = DEFAULT_ENVIRONMENT_ID,
    val preferredExpressionName: String? = null,
    val syncEyewearWithTheme: Boolean = false,
    val hairstyleId: String = DEFAULT_HAIRSTYLE_ID,
    val animationId: String = DEFAULT_ANIMATION_ID,
) {
    fun isDefault(): Boolean = this == DEFAULT

    fun preferredExpressionOrNull(): LucyExpression? =
        preferredExpressionName?.let { raw ->
            LucyExpression.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }

    companion object {
        const val DEFAULT_OUTFIT_ID = "match_theme"
        const val DEFAULT_HAT_ID = "hat_none"
        const val DEFAULT_EYEWEAR_ID = "eyewear_none"
        const val DEFAULT_ACCESSORY_ID = "acc_match_theme"
        const val DEFAULT_ENVIRONMENT_ID = "env_studio_default"
        const val DEFAULT_HAIRSTYLE_ID = "hair_classic_bob"
        const val DEFAULT_ANIMATION_ID = "anim_gentle_float"
        const val MAX_ITEM_ID_LENGTH = 64

        val DEFAULT: MascotPreferencesConfig = MascotPreferencesConfig()

        fun sanitized(
            outfitId: String = DEFAULT_OUTFIT_ID,
            hatId: String = DEFAULT_HAT_ID,
            eyewearId: String = DEFAULT_EYEWEAR_ID,
            accessoryId: String = DEFAULT_ACCESSORY_ID,
            environmentId: String = DEFAULT_ENVIRONMENT_ID,
            preferredExpressionName: String? = null,
            syncEyewearWithTheme: Boolean = false,
            hairstyleId: String = DEFAULT_HAIRSTYLE_ID,
            animationId: String = DEFAULT_ANIMATION_ID,
        ): MascotPreferencesConfig {
            val cleanExpr = preferredExpressionName
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { candidate ->
                    LucyExpression.entries.firstOrNull { it.name.equals(candidate, ignoreCase = true) }?.name
                }
            return MascotPreferencesConfig(
                outfitId = cleanToken(outfitId, DEFAULT_OUTFIT_ID),
                hatId = cleanToken(hatId, DEFAULT_HAT_ID),
                eyewearId = cleanToken(eyewearId, DEFAULT_EYEWEAR_ID),
                accessoryId = cleanToken(accessoryId, DEFAULT_ACCESSORY_ID),
                environmentId = cleanToken(environmentId, DEFAULT_ENVIRONMENT_ID),
                preferredExpressionName = cleanExpr,
                syncEyewearWithTheme = syncEyewearWithTheme,
                hairstyleId = cleanToken(hairstyleId, DEFAULT_HAIRSTYLE_ID),
                animationId = cleanToken(animationId, DEFAULT_ANIMATION_ID),
            )
        }

        private fun cleanToken(raw: String, fallback: String): String {
            val cleaned = raw.trim()
                .lowercase()
                .replace(Regex("""[^a-z0-9_-]"""), "_")
                .trim('_')
                .take(MAX_ITEM_ID_LENGTH)
            return cleaned.ifEmpty { fallback }
        }
    }
}

@Serializable
private data class MascotConfigPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val outfitId: String = MascotPreferencesConfig.DEFAULT_OUTFIT_ID,
    val hatId: String = MascotPreferencesConfig.DEFAULT_HAT_ID,
    val eyewearId: String = MascotPreferencesConfig.DEFAULT_EYEWEAR_ID,
    val accessoryId: String = MascotPreferencesConfig.DEFAULT_ACCESSORY_ID,
    val environmentId: String = MascotPreferencesConfig.DEFAULT_ENVIRONMENT_ID,
    val preferredExpressionName: String? = null,
    val syncEyewearWithTheme: Boolean = false,
    val hairstyleId: String = MascotPreferencesConfig.DEFAULT_HAIRSTYLE_ID,
    val animationId: String = MascotPreferencesConfig.DEFAULT_ANIMATION_ID,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

@Serializable
private data class ScopedMascotConfigsPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val accounts: Map<String, MascotConfigPayload> = emptyMap(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

object MascotConfigCodec {
    private const val CURRENT_SCHEMA_VERSION = 2
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    fun encode(config: MascotPreferencesConfig): String =
        json.encodeToString(toPayload(sanitize(config)))

    fun decodeOrDefault(raw: String?): MascotPreferencesConfig {
        if (raw.isNullOrBlank()) return MascotPreferencesConfig.DEFAULT
        val payload = runCatching {
            json.decodeFromString(MascotConfigPayload.serializer(), raw)
        }.getOrNull() ?: return MascotPreferencesConfig.DEFAULT
        return decodePayloadOrDefault(payload)
    }

    fun encodeAccountMap(configs: Map<String, MascotPreferencesConfig>): String {
        val cleanAccounts = configs.entries
            .mapNotNull { (uid, cfg) ->
                val cleanUid = uid.trim()
                if (cleanUid.isEmpty()) null else cleanUid to toPayload(sanitize(cfg))
            }
            .toMap()
        return json.encodeToString(
            ScopedMascotConfigsPayload(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                accounts = cleanAccounts,
            ),
        )
    }

    fun decodeAccountMap(raw: String?): Map<String, MascotPreferencesConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        val payload = runCatching {
            json.decodeFromString(ScopedMascotConfigsPayload.serializer(), raw)
        }.getOrNull() ?: return emptyMap()

        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return emptyMap()
        }

        return payload.accounts.entries
            .mapNotNull { (uid, entryPayload) ->
                val cleanUid = uid.trim()
                if (cleanUid.isEmpty()) null else cleanUid to decodePayloadOrDefault(entryPayload)
            }
            .toMap()
    }

    private fun sanitize(config: MascotPreferencesConfig): MascotPreferencesConfig =
        MascotPreferencesConfig.sanitized(
            outfitId = config.outfitId,
            hatId = config.hatId,
            eyewearId = config.eyewearId,
            accessoryId = config.accessoryId,
            environmentId = config.environmentId,
            preferredExpressionName = config.preferredExpressionName,
            syncEyewearWithTheme = config.syncEyewearWithTheme,
            hairstyleId = config.hairstyleId,
            animationId = config.animationId,
        )

    private fun toPayload(safe: MascotPreferencesConfig): MascotConfigPayload =
        MascotConfigPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            outfitId = safe.outfitId,
            hatId = safe.hatId,
            eyewearId = safe.eyewearId,
            accessoryId = safe.accessoryId,
            environmentId = safe.environmentId,
            preferredExpressionName = safe.preferredExpressionName,
            syncEyewearWithTheme = safe.syncEyewearWithTheme,
            hairstyleId = safe.hairstyleId,
            animationId = safe.animationId,
        )

    private fun decodePayloadOrDefault(payload: MascotConfigPayload): MascotPreferencesConfig {
        if (payload.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            return MascotPreferencesConfig.DEFAULT
        }
        return MascotPreferencesConfig.sanitized(
            outfitId = payload.outfitId,
            hatId = payload.hatId,
            eyewearId = payload.eyewearId,
            accessoryId = payload.accessoryId,
            environmentId = payload.environmentId,
            preferredExpressionName = payload.preferredExpressionName,
            syncEyewearWithTheme = payload.syncEyewearWithTheme,
            hairstyleId = payload.hairstyleId,
            animationId = payload.animationId,
        )
    }
}
