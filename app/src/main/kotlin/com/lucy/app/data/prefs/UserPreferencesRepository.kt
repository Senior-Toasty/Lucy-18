package com.lucy.app.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.lucy.app.data.currency.CachedExchangeRateSnapshot
import com.lucy.app.data.currency.FxRateCacheCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

enum class MotionPreference(val storageValue: String) {
    SYSTEM("system"),
    FULL("full"),
    REDUCED("reduced");

    companion object {
        fun fromStorage(raw: String?): MotionPreference =
            entries.firstOrNull { it.storageValue == raw } ?: SYSTEM
    }
}

enum class AppearanceMode(val storageValue: String, val label: String) {
    SYSTEM("system", "Follow system"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromStorage(raw: String?): AppearanceMode =
            entries.firstOrNull { it.storageValue == raw } ?: SYSTEM
    }
}

data class UserPreferences(
    val onboardingDone: Boolean = false,
    val preferredName: String = "",
    val themeId: String = "classic-lucy",
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val customThemeColorHex: String? = null,
    val onboardingStep: Int = 0,
    val tutorialDone: Boolean = false,
    val tutorialStep: Int = 0,
    val tutorialPaused: Boolean = false,
    val favoriteThemeIds: Set<String> = emptySet(),
    val recentThemeIds: List<String> = emptyList(),
    val motionPreference: MotionPreference = MotionPreference.SYSTEM,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val particlesEnabled: Boolean = true,
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderHour: Int = DEFAULT_REMINDER_HOUR,
    val goalReminderEnabled: Boolean = false,
    val cloudConsentAccepted: Boolean = false,
    val cloudConsentTimestampMs: Long? = null,
    val cloudConsentVersion: Int = 0,
    val cloudSyncEnabled: Boolean = false,
    val cloudBackupEnabled: Boolean = false,
    val lastCloudBackupAtMs: Long? = null,
    val lastCloudSyncAtMs: Long? = null,
    val lastCloudAccountUid: String? = null,
    val lastCloudAccountEmail: String? = null,
    val localLedgerOwnerUid: String? = null,
    val lastCloudSyncStatus: String? = null,
    val lastCloudSyncError: String? = null,
    val cachedEntitlementUid: String? = null,
    val cachedEntitlementTier: String? = null,
    val cachedEntitlementVerifiedAtMs: Long? = null,
    val guestNavigationConfig: NavigationPreferencesConfig = NavigationPreferencesConfig.DEFAULT,
    val accountNavigationConfigs: Map<String, NavigationPreferencesConfig> = emptyMap(),
    val guestDashboardConfig: DashboardPreferencesConfig = DashboardPreferencesConfig.DEFAULT,
    val accountDashboardConfigs: Map<String, DashboardPreferencesConfig> = emptyMap(),
    val guestCurrencyConfig: CurrencyPreferencesConfig = CurrencyPreferencesConfig.DEFAULT,
    val accountCurrencyConfigs: Map<String, CurrencyPreferencesConfig> = emptyMap(),
    val guestThemeConfig: ThemePreferencesConfig = ThemePreferencesConfig.DEFAULT,
    val accountThemeConfigs: Map<String, ThemePreferencesConfig> = emptyMap(),
    val guestMascotConfig: MascotPreferencesConfig = MascotPreferencesConfig.DEFAULT,
    val accountMascotConfigs: Map<String, MascotPreferencesConfig> = emptyMap(),
) {
    fun navigationConfigFor(ownerUid: String?): NavigationPreferencesConfig {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() } ?: return guestNavigationConfig
        return accountNavigationConfigs[cleanUid] ?: NavigationPreferencesConfig.DEFAULT
    }

    fun dashboardConfigFor(ownerUid: String?): DashboardPreferencesConfig {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() } ?: return guestDashboardConfig
        return accountDashboardConfigs[cleanUid] ?: DashboardPreferencesConfig.DEFAULT
    }

    fun currencyConfigFor(ownerUid: String?): CurrencyPreferencesConfig {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() } ?: return guestCurrencyConfig
        return accountCurrencyConfigs[cleanUid] ?: CurrencyPreferencesConfig.DEFAULT
    }

    fun themeConfigFor(ownerUid: String?): ThemePreferencesConfig {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanUid != null) {
            return accountThemeConfigs[cleanUid] ?: ThemePreferencesConfig.DEFAULT
        }
        if (!guestThemeConfig.isDefault()) {
            return guestThemeConfig
        }
        val hasLegacyGuestTheme = themeId != ThemePreferencesConfig.DEFAULT_THEME_ID ||
            appearanceMode != AppearanceMode.SYSTEM ||
            customThemeColorHex != null ||
            favoriteThemeIds.isNotEmpty() ||
            recentThemeIds.isNotEmpty() ||
            !particlesEnabled
        return if (hasLegacyGuestTheme) {
            ThemePreferencesConfig.sanitized(
                themeId = themeId,
                appearanceMode = appearanceMode,
                customPrimaryHex = customThemeColorHex,
                particlesEnabled = particlesEnabled,
                favoriteThemeIds = favoriteThemeIds,
                recentThemeIds = recentThemeIds,
            )
        } else {
            ThemePreferencesConfig.DEFAULT
        }
    }

    fun mascotConfigFor(ownerUid: String?): MascotPreferencesConfig {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() } ?: return guestMascotConfig
        return accountMascotConfigs[cleanUid] ?: MascotPreferencesConfig.DEFAULT
    }

    companion object {
        const val DEFAULT_REMINDER_HOUR = 19
        const val CURRENT_CLOUD_CONSENT_VERSION = 1
        const val MAX_RECENT_THEMES = 12
        const val MAX_ONBOARDING_STEP = 4
        const val MAX_TUTORIAL_STEP = 7

        private val HEX_COLOR_REGEX = Regex("""^#[0-9a-fA-F]{6}$""")

        fun normalizeHexOrNull(raw: String?): String? {
            val cleaned = raw?.trim()?.uppercase() ?: return null
            val prefixed = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
            return if (HEX_COLOR_REGEX.matches(prefixed)) prefixed else null
        }
    }
}

@Singleton
class UserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val PREFERRED_NAME = stringPreferencesKey("preferred_name")
        val THEME_ID = stringPreferencesKey("theme_id")
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
        val CUSTOM_THEME_COLOR_HEX = stringPreferencesKey("custom_theme_color_hex")
        val ONBOARDING_STEP = intPreferencesKey("onboarding_step")
        val TUTORIAL_DONE = booleanPreferencesKey("tutorial_done")
        val TUTORIAL_STEP = intPreferencesKey("tutorial_step")
        val TUTORIAL_PAUSED = booleanPreferencesKey("tutorial_paused")
        val FAVORITE_THEME_IDS = stringSetPreferencesKey("favorite_theme_ids")
        val RECENT_THEME_IDS = stringPreferencesKey("recent_theme_ids")
        val MOTION_PREFERENCE = stringPreferencesKey("motion_preference")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val PARTICLES_ENABLED = booleanPreferencesKey("particles_enabled")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val DAILY_REMINDER_HOUR = intPreferencesKey("daily_reminder_hour")
        val GOAL_REMINDER_ENABLED = booleanPreferencesKey("goal_reminder_enabled")

        val CLOUD_CONSENT_ACCEPTED = booleanPreferencesKey("cloud_consent_accepted")
        val CLOUD_CONSENT_TIMESTAMP_MS = longPreferencesKey("cloud_consent_timestamp_ms")
        val CLOUD_CONSENT_VERSION = intPreferencesKey("cloud_consent_version")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val CLOUD_BACKUP_ENABLED = booleanPreferencesKey("cloud_backup_enabled")
        val LAST_CLOUD_BACKUP_AT_MS = longPreferencesKey("last_cloud_backup_at_ms")
        val LAST_CLOUD_SYNC_AT_MS = longPreferencesKey("last_cloud_sync_at_ms")
        val LAST_CLOUD_ACCOUNT_UID = stringPreferencesKey("last_cloud_account_uid")
        val LAST_CLOUD_ACCOUNT_EMAIL = stringPreferencesKey("last_cloud_account_email")
        val LOCAL_LEDGER_OWNER_UID = stringPreferencesKey("local_ledger_owner_uid")
        val LAST_CLOUD_SYNC_STATUS = stringPreferencesKey("last_cloud_sync_status")
        val LAST_CLOUD_SYNC_ERROR = stringPreferencesKey("last_cloud_sync_error")

        val CACHED_ENTITLEMENT_UID = stringPreferencesKey("cached_entitlement_uid")
        val CACHED_ENTITLEMENT_TIER = stringPreferencesKey("cached_entitlement_tier")
        val CACHED_ENTITLEMENT_VERIFIED_AT_MS = longPreferencesKey("cached_entitlement_verified_at_ms")

        val GUEST_NAV_CONFIG = stringPreferencesKey("guest_nav_config")
        val ACCOUNT_NAV_CONFIGS = stringPreferencesKey("account_nav_configs")
        val GUEST_DASHBOARD_CONFIG = stringPreferencesKey("guest_dashboard_config")
        val ACCOUNT_DASHBOARD_CONFIGS = stringPreferencesKey("account_dashboard_configs")
        val GUEST_CURRENCY_CONFIG = stringPreferencesKey("guest_currency_config")
        val ACCOUNT_CURRENCY_CONFIGS = stringPreferencesKey("account_currency_configs")
        val GUEST_THEME_CONFIG = stringPreferencesKey("guest_theme_config")
        val ACCOUNT_THEME_CONFIGS = stringPreferencesKey("account_theme_configs")
        val GUEST_MASCOT_CONFIG = stringPreferencesKey("guest_mascot_config")
        val ACCOUNT_MASCOT_CONFIGS = stringPreferencesKey("account_mascot_configs")
        val FX_RATES_CACHE_JSON = stringPreferencesKey("fx_rates_cache_json")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawRecents = prefs[Keys.RECENT_THEME_IDS].orEmpty()
            val recentList = if (rawRecents.isBlank()) {
                emptyList()
            } else {
                rawRecents.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(UserPreferences.MAX_RECENT_THEMES)
            }
            UserPreferences(
                onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
                preferredName = prefs[Keys.PREFERRED_NAME].orEmpty(),
                themeId = prefs[Keys.THEME_ID] ?: "classic-lucy",
                appearanceMode = AppearanceMode.fromStorage(prefs[Keys.APPEARANCE_MODE]),
                customThemeColorHex = UserPreferences.normalizeHexOrNull(prefs[Keys.CUSTOM_THEME_COLOR_HEX]),
                onboardingStep = (prefs[Keys.ONBOARDING_STEP] ?: 0)
                    .coerceIn(0, UserPreferences.MAX_ONBOARDING_STEP),
                tutorialDone = prefs[Keys.TUTORIAL_DONE] ?: false,
                tutorialStep = (prefs[Keys.TUTORIAL_STEP] ?: 0)
                    .coerceIn(0, UserPreferences.MAX_TUTORIAL_STEP),
                tutorialPaused = prefs[Keys.TUTORIAL_PAUSED] ?: false,
                favoriteThemeIds = prefs[Keys.FAVORITE_THEME_IDS] ?: emptySet(),
                recentThemeIds = recentList,
                motionPreference = MotionPreference.fromStorage(prefs[Keys.MOTION_PREFERENCE]),
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                particlesEnabled = prefs[Keys.PARTICLES_ENABLED] ?: true,
                dailyReminderEnabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: false,
                dailyReminderHour = (prefs[Keys.DAILY_REMINDER_HOUR] ?: UserPreferences.DEFAULT_REMINDER_HOUR)
                    .coerceIn(0, 23),
                goalReminderEnabled = prefs[Keys.GOAL_REMINDER_ENABLED] ?: false,
                cloudConsentAccepted = prefs[Keys.CLOUD_CONSENT_ACCEPTED] ?: false,
                cloudConsentTimestampMs = prefs[Keys.CLOUD_CONSENT_TIMESTAMP_MS],
                cloudConsentVersion = prefs[Keys.CLOUD_CONSENT_VERSION] ?: 0,
                cloudSyncEnabled = prefs[Keys.CLOUD_SYNC_ENABLED] ?: false,
                cloudBackupEnabled = prefs[Keys.CLOUD_BACKUP_ENABLED] ?: false,
                lastCloudBackupAtMs = prefs[Keys.LAST_CLOUD_BACKUP_AT_MS],
                lastCloudSyncAtMs = prefs[Keys.LAST_CLOUD_SYNC_AT_MS],
                lastCloudAccountUid = prefs[Keys.LAST_CLOUD_ACCOUNT_UID],
                lastCloudAccountEmail = prefs[Keys.LAST_CLOUD_ACCOUNT_EMAIL],
                localLedgerOwnerUid = prefs[Keys.LOCAL_LEDGER_OWNER_UID],
                lastCloudSyncStatus = prefs[Keys.LAST_CLOUD_SYNC_STATUS],
                lastCloudSyncError = prefs[Keys.LAST_CLOUD_SYNC_ERROR],
                cachedEntitlementUid = prefs[Keys.CACHED_ENTITLEMENT_UID],
                cachedEntitlementTier = prefs[Keys.CACHED_ENTITLEMENT_TIER],
                cachedEntitlementVerifiedAtMs = prefs[Keys.CACHED_ENTITLEMENT_VERIFIED_AT_MS],
                guestNavigationConfig = NavigationConfigCodec.decodeOrDefault(prefs[Keys.GUEST_NAV_CONFIG]),
                accountNavigationConfigs = NavigationConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_NAV_CONFIGS]),
                guestDashboardConfig = DashboardConfigCodec.decodeOrDefault(prefs[Keys.GUEST_DASHBOARD_CONFIG]),
                accountDashboardConfigs = DashboardConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_DASHBOARD_CONFIGS]),
                guestCurrencyConfig = CurrencyConfigCodec.decodeOrDefault(prefs[Keys.GUEST_CURRENCY_CONFIG]),
                accountCurrencyConfigs = CurrencyConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_CURRENCY_CONFIGS]),
                guestThemeConfig = ThemeConfigCodec.decodeOrDefault(prefs[Keys.GUEST_THEME_CONFIG]),
                accountThemeConfigs = ThemeConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_THEME_CONFIGS]),
                guestMascotConfig = MascotConfigCodec.decodeOrDefault(prefs[Keys.GUEST_MASCOT_CONFIG]),
                accountMascotConfigs = MascotConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_MASCOT_CONFIGS]),
            )
        }

    val fxRatesCacheFlow: Flow<Map<String, CachedExchangeRateSnapshot>> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            FxRateCacheCodec.decodeOrEmpty(prefs[Keys.FX_RATES_CACHE_JSON])
        }

    suspend fun setOnboardingDone(done: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = done
            if (done) {
                prefs[Keys.ONBOARDING_STEP] = 0
            }
        }
    }

    suspend fun setOnboardingStep(step: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_STEP] = step.coerceIn(0, UserPreferences.MAX_ONBOARDING_STEP)
        }
    }

    suspend fun setPreferredName(name: String) {
        val clean = name.trim().take(50)
        dataStore.edit { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(Keys.PREFERRED_NAME)
            } else {
                prefs[Keys.PREFERRED_NAME] = clean
            }
        }
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        dataStore.edit { prefs ->
            prefs[Keys.APPEARANCE_MODE] = mode.storageValue
        }
    }

    suspend fun setCustomThemeColorHex(hex: String?) {
        val normalized = UserPreferences.normalizeHexOrNull(hex)
        dataStore.edit { prefs ->
            if (normalized == null) {
                prefs.remove(Keys.CUSTOM_THEME_COLOR_HEX)
            } else {
                prefs[Keys.CUSTOM_THEME_COLOR_HEX] = normalized
            }
        }
    }

    suspend fun setTutorialState(
        done: Boolean,
        step: Int,
        paused: Boolean,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.TUTORIAL_DONE] = done
            prefs[Keys.TUTORIAL_STEP] = step.coerceIn(0, UserPreferences.MAX_TUTORIAL_STEP)
            prefs[Keys.TUTORIAL_PAUSED] = paused
        }
    }

    suspend fun setThemeId(themeId: String) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_ID] = themeId
            val existing = prefs[Keys.RECENT_THEME_IDS].orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != themeId }
            val updated = (listOf(themeId) + existing).take(UserPreferences.MAX_RECENT_THEMES)
            prefs[Keys.RECENT_THEME_IDS] = updated.joinToString(",")
        }
    }

    suspend fun toggleFavoriteTheme(themeId: String): Boolean {
        var nowFavorite = false
        dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_THEME_IDS]?.toMutableSet() ?: mutableSetOf()
            if (themeId in current) {
                current.remove(themeId)
                nowFavorite = false
            } else {
                current.add(themeId)
                nowFavorite = true
            }
            prefs[Keys.FAVORITE_THEME_IDS] = current
        }
        return nowFavorite
    }

    suspend fun recordRecentTheme(themeId: String) {
        dataStore.edit { prefs ->
            val existing = prefs[Keys.RECENT_THEME_IDS].orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != themeId }
            val updated = (listOf(themeId) + existing).take(UserPreferences.MAX_RECENT_THEMES)
            prefs[Keys.RECENT_THEME_IDS] = updated.joinToString(",")
        }
    }

    suspend fun setMotionPreference(preference: MotionPreference) {
        dataStore.edit { prefs ->
            prefs[Keys.MOTION_PREFERENCE] = preference.storageValue
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setParticlesEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.PARTICLES_ENABLED] = enabled
        }
    }

    suspend fun setDailyReminderEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun setDailyReminderHour(hour: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDER_HOUR] = hour.coerceIn(0, 23)
        }
    }

    suspend fun setGoalReminderEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.GOAL_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun acceptCloudConsent(
        timestampMs: Long,
        version: Int = UserPreferences.CURRENT_CLOUD_CONSENT_VERSION,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.CLOUD_CONSENT_ACCEPTED] = true
            prefs[Keys.CLOUD_CONSENT_TIMESTAMP_MS] = timestampMs
            prefs[Keys.CLOUD_CONSENT_VERSION] = version
        }
    }

    suspend fun revokeCloudConsent() {
        dataStore.edit { prefs ->
            prefs[Keys.CLOUD_CONSENT_ACCEPTED] = false
            prefs.remove(Keys.CLOUD_CONSENT_TIMESTAMP_MS)
            prefs[Keys.CLOUD_CONSENT_VERSION] = 0
            prefs[Keys.CLOUD_SYNC_ENABLED] = false
            prefs[Keys.CLOUD_BACKUP_ENABLED] = false
        }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.CLOUD_SYNC_ENABLED] = enabled
        }
    }

    suspend fun setCloudBackupEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.CLOUD_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun recordCloudBackupCompleted(timestampMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_CLOUD_BACKUP_AT_MS] = timestampMs
        }
    }

    suspend fun recordCloudSyncResult(
        timestampMs: Long?,
        status: String,
        error: String?,
    ) {
        dataStore.edit { prefs ->
            if (timestampMs != null) {
                prefs[Keys.LAST_CLOUD_SYNC_AT_MS] = timestampMs
            }
            prefs[Keys.LAST_CLOUD_SYNC_STATUS] = status
            if (error == null) {
                prefs.remove(Keys.LAST_CLOUD_SYNC_ERROR)
            } else {
                prefs[Keys.LAST_CLOUD_SYNC_ERROR] = error
            }
        }
    }

    suspend fun setLastCloudAccountUid(uid: String?) {
        dataStore.edit { prefs ->
            if (uid == null) {
                prefs.remove(Keys.LAST_CLOUD_ACCOUNT_UID)
                prefs.remove(Keys.LAST_CLOUD_ACCOUNT_EMAIL)
            } else {
                prefs[Keys.LAST_CLOUD_ACCOUNT_UID] = uid
            }
        }
    }

    suspend fun setLastCloudAccountSession(uid: String?, email: String?) {
        dataStore.edit { prefs ->
            val cleanUid = uid?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanUid == null) {
                prefs.remove(Keys.LAST_CLOUD_ACCOUNT_UID)
                prefs.remove(Keys.LAST_CLOUD_ACCOUNT_EMAIL)
            } else {
                prefs[Keys.LAST_CLOUD_ACCOUNT_UID] = cleanUid
                val cleanEmail = email?.trim()?.takeIf { it.isNotEmpty() }
                if (cleanEmail == null) {
                    prefs.remove(Keys.LAST_CLOUD_ACCOUNT_EMAIL)
                } else {
                    prefs[Keys.LAST_CLOUD_ACCOUNT_EMAIL] = cleanEmail
                }
            }
        }
    }

    suspend fun setLocalLedgerOwnerUid(uid: String?) {
        dataStore.edit { prefs ->
            val clean = uid?.trim()?.takeIf { it.isNotEmpty() }
            if (clean == null) {
                prefs.remove(Keys.LOCAL_LEDGER_OWNER_UID)
            } else {
                prefs[Keys.LOCAL_LEDGER_OWNER_UID] = clean
            }
        }
    }

    suspend fun setCachedEntitlement(
        uid: String?,
        tier: String?,
        verifiedAtMs: Long?,
    ) {
        dataStore.edit { prefs ->
            if (uid.isNullOrBlank() || tier.isNullOrBlank() || verifiedAtMs == null) {
                prefs.remove(Keys.CACHED_ENTITLEMENT_UID)
                prefs.remove(Keys.CACHED_ENTITLEMENT_TIER)
                prefs.remove(Keys.CACHED_ENTITLEMENT_VERIFIED_AT_MS)
            } else {
                prefs[Keys.CACHED_ENTITLEMENT_UID] = uid
                prefs[Keys.CACHED_ENTITLEMENT_TIER] = tier
                prefs[Keys.CACHED_ENTITLEMENT_VERIFIED_AT_MS] = verifiedAtMs
            }
        }
    }

    suspend fun clearCachedEntitlement() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.CACHED_ENTITLEMENT_UID)
            prefs.remove(Keys.CACHED_ENTITLEMENT_TIER)
            prefs.remove(Keys.CACHED_ENTITLEMENT_VERIFIED_AT_MS)
        }
    }

    suspend fun clearCloudSessionMetadata(
        resetConsent: Boolean = false,
        clearLocalLedgerOwner: Boolean = false,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.CLOUD_SYNC_ENABLED] = false
            prefs[Keys.CLOUD_BACKUP_ENABLED] = false
            prefs.remove(Keys.LAST_CLOUD_ACCOUNT_UID)
            prefs.remove(Keys.LAST_CLOUD_ACCOUNT_EMAIL)
            prefs.remove(Keys.LAST_CLOUD_SYNC_AT_MS)
            prefs.remove(Keys.LAST_CLOUD_BACKUP_AT_MS)
            prefs.remove(Keys.LAST_CLOUD_SYNC_STATUS)
            prefs.remove(Keys.LAST_CLOUD_SYNC_ERROR)
            prefs.remove(Keys.CACHED_ENTITLEMENT_UID)
            prefs.remove(Keys.CACHED_ENTITLEMENT_TIER)
            prefs.remove(Keys.CACHED_ENTITLEMENT_VERIFIED_AT_MS)
            if (clearLocalLedgerOwner) {
                prefs.remove(Keys.LOCAL_LEDGER_OWNER_UID)
            }
            if (resetConsent) {
                prefs[Keys.CLOUD_CONSENT_ACCEPTED] = false
                prefs.remove(Keys.CLOUD_CONSENT_TIMESTAMP_MS)
                prefs[Keys.CLOUD_CONSENT_VERSION] = 0
            }
        }
    }

    suspend fun restorePreferences(target: UserPreferences) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = target.onboardingDone
            val cleanName = target.preferredName.trim().take(50)
            if (cleanName.isEmpty()) {
                prefs.remove(Keys.PREFERRED_NAME)
            } else {
                prefs[Keys.PREFERRED_NAME] = cleanName
            }
            prefs[Keys.ONBOARDING_STEP] = target.onboardingStep.coerceIn(0, UserPreferences.MAX_ONBOARDING_STEP)
            prefs[Keys.THEME_ID] = target.themeId
            prefs[Keys.APPEARANCE_MODE] = target.appearanceMode.storageValue
            val normalizedHex = UserPreferences.normalizeHexOrNull(target.customThemeColorHex)
            if (normalizedHex == null) {
                prefs.remove(Keys.CUSTOM_THEME_COLOR_HEX)
            } else {
                prefs[Keys.CUSTOM_THEME_COLOR_HEX] = normalizedHex
            }
            prefs[Keys.TUTORIAL_DONE] = target.tutorialDone
            prefs[Keys.TUTORIAL_STEP] = target.tutorialStep.coerceIn(0, UserPreferences.MAX_TUTORIAL_STEP)
            prefs[Keys.TUTORIAL_PAUSED] = target.tutorialPaused
            if (target.favoriteThemeIds.isEmpty()) {
                prefs.remove(Keys.FAVORITE_THEME_IDS)
            } else {
                prefs[Keys.FAVORITE_THEME_IDS] = target.favoriteThemeIds
            }
            if (target.recentThemeIds.isEmpty()) {
                prefs.remove(Keys.RECENT_THEME_IDS)
            } else {
                prefs[Keys.RECENT_THEME_IDS] = target.recentThemeIds
                    .distinct()
                    .take(UserPreferences.MAX_RECENT_THEMES)
                    .joinToString(",")
            }
            prefs[Keys.MOTION_PREFERENCE] = target.motionPreference.storageValue
            prefs[Keys.SOUND_ENABLED] = target.soundEnabled
            prefs[Keys.HAPTICS_ENABLED] = target.hapticsEnabled
            prefs[Keys.PARTICLES_ENABLED] = target.particlesEnabled
            prefs[Keys.DAILY_REMINDER_ENABLED] = target.dailyReminderEnabled
            prefs[Keys.DAILY_REMINDER_HOUR] = target.dailyReminderHour.coerceIn(0, 23)
            prefs[Keys.GOAL_REMINDER_ENABLED] = target.goalReminderEnabled
            val sanitizedGuest = NavigationPreferencesConfig.sanitized(
                order = target.guestNavigationConfig.order,
                hidden = target.guestNavigationConfig.hidden,
            )
            if (sanitizedGuest.isDefault()) {
                prefs.remove(Keys.GUEST_NAV_CONFIG)
            } else {
                prefs[Keys.GUEST_NAV_CONFIG] = NavigationConfigCodec.encode(sanitizedGuest)
            }
            if (target.accountNavigationConfigs.isEmpty()) {
                prefs.remove(Keys.ACCOUNT_NAV_CONFIGS)
            } else {
                prefs[Keys.ACCOUNT_NAV_CONFIGS] =
                    NavigationConfigCodec.encodeAccountMap(target.accountNavigationConfigs)
            }
            val sanitizedDashboardGuest = DashboardPreferencesConfig.sanitized(
                widgets = target.guestDashboardConfig.widgets,
                spacing = target.guestDashboardConfig.spacing,
                layoutMode = target.guestDashboardConfig.layoutMode,
            )
            if (sanitizedDashboardGuest.isDefault()) {
                prefs.remove(Keys.GUEST_DASHBOARD_CONFIG)
            } else {
                prefs[Keys.GUEST_DASHBOARD_CONFIG] = DashboardConfigCodec.encode(sanitizedDashboardGuest)
            }
            if (target.accountDashboardConfigs.isEmpty()) {
                prefs.remove(Keys.ACCOUNT_DASHBOARD_CONFIGS)
            } else {
                prefs[Keys.ACCOUNT_DASHBOARD_CONFIGS] =
                    DashboardConfigCodec.encodeAccountMap(target.accountDashboardConfigs)
            }
            val sanitizedCurrencyGuest = CurrencyPreferencesConfig.sanitized(
                preferredBaseCurrency = target.guestCurrencyConfig.preferredBaseCurrency,
                sourceCurrency = target.guestCurrencyConfig.sourceCurrency,
                targetCurrency = target.guestCurrencyConfig.targetCurrency,
                watchlistCurrencies = target.guestCurrencyConfig.watchlistCurrencies,
                recentPairs = target.guestCurrencyConfig.recentPairs,
            )
            if (sanitizedCurrencyGuest.isDefault()) {
                prefs.remove(Keys.GUEST_CURRENCY_CONFIG)
            } else {
                prefs[Keys.GUEST_CURRENCY_CONFIG] = CurrencyConfigCodec.encode(sanitizedCurrencyGuest)
            }
            if (target.accountCurrencyConfigs.isEmpty()) {
                prefs.remove(Keys.ACCOUNT_CURRENCY_CONFIGS)
            } else {
                prefs[Keys.ACCOUNT_CURRENCY_CONFIGS] =
                    CurrencyConfigCodec.encodeAccountMap(target.accountCurrencyConfigs)
            }
            val sanitizedThemeGuest = ThemePreferencesConfig.sanitized(
                themeId = target.guestThemeConfig.themeId,
                appearanceMode = target.guestThemeConfig.appearanceMode,
                customPrimaryHex = target.guestThemeConfig.customPrimaryHex,
                customAccentHex = target.guestThemeConfig.customAccentHex,
                customBackgroundHex = target.guestThemeConfig.customBackgroundHex,
                customSurfaceHex = target.guestThemeConfig.customSurfaceHex,
                colorIntensity = target.guestThemeConfig.colorIntensity,
                particlesEnabled = target.guestThemeConfig.particlesEnabled,
                favoriteThemeIds = target.guestThemeConfig.favoriteThemeIds,
                recentThemeIds = target.guestThemeConfig.recentThemeIds,
                customThemes = target.guestThemeConfig.customThemes,
            )
            if (sanitizedThemeGuest.isDefault()) {
                prefs.remove(Keys.GUEST_THEME_CONFIG)
            } else {
                prefs[Keys.GUEST_THEME_CONFIG] = ThemeConfigCodec.encode(sanitizedThemeGuest)
            }
            if (target.accountThemeConfigs.isEmpty()) {
                prefs.remove(Keys.ACCOUNT_THEME_CONFIGS)
            } else {
                prefs[Keys.ACCOUNT_THEME_CONFIGS] =
                    ThemeConfigCodec.encodeAccountMap(target.accountThemeConfigs)
            }
            val sanitizedMascotGuest = MascotPreferencesConfig.sanitized(
                outfitId = target.guestMascotConfig.outfitId,
                hatId = target.guestMascotConfig.hatId,
                eyewearId = target.guestMascotConfig.eyewearId,
                accessoryId = target.guestMascotConfig.accessoryId,
                environmentId = target.guestMascotConfig.environmentId,
                preferredExpressionName = target.guestMascotConfig.preferredExpressionName,
                syncEyewearWithTheme = target.guestMascotConfig.syncEyewearWithTheme,
                hairstyleId = target.guestMascotConfig.hairstyleId,
                animationId = target.guestMascotConfig.animationId,
            )
            if (sanitizedMascotGuest.isDefault()) {
                prefs.remove(Keys.GUEST_MASCOT_CONFIG)
            } else {
                prefs[Keys.GUEST_MASCOT_CONFIG] = MascotConfigCodec.encode(sanitizedMascotGuest)
            }
            if (target.accountMascotConfigs.isEmpty()) {
                prefs.remove(Keys.ACCOUNT_MASCOT_CONFIGS)
            } else {
                prefs[Keys.ACCOUNT_MASCOT_CONFIGS] =
                    MascotConfigCodec.encodeAccountMap(target.accountMascotConfigs)
            }
        }
    }

    suspend fun saveNavigationConfig(
        ownerUid: String?,
        config: NavigationPreferencesConfig,
    ) {
        val sanitized = NavigationPreferencesConfig.sanitized(config.order, config.hidden)
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            if (cleanUid == null) {
                if (sanitized.isDefault()) {
                    prefs.remove(Keys.GUEST_NAV_CONFIG)
                } else {
                    prefs[Keys.GUEST_NAV_CONFIG] = NavigationConfigCodec.encode(sanitized)
                }
            } else {
                val existing = NavigationConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_NAV_CONFIGS])
                    .toMutableMap()
                existing[cleanUid] = sanitized
                prefs[Keys.ACCOUNT_NAV_CONFIGS] = NavigationConfigCodec.encodeAccountMap(existing)
            }
        }
    }

    suspend fun resetNavigationConfig(ownerUid: String?) {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            if (cleanUid == null) {
                prefs.remove(Keys.GUEST_NAV_CONFIG)
            } else {
                val existing = NavigationConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_NAV_CONFIGS])
                    .toMutableMap()
                existing.remove(cleanUid)
                if (existing.isEmpty()) {
                    prefs.remove(Keys.ACCOUNT_NAV_CONFIGS)
                } else {
                    prefs[Keys.ACCOUNT_NAV_CONFIGS] = NavigationConfigCodec.encodeAccountMap(existing)
                }
            }
        }
    }

    suspend fun clearAccountNavigationConfig(uid: String) {
        val cleanUid = uid.trim()
        if (cleanUid.isEmpty()) return
        dataStore.edit { prefs ->
            val existing = NavigationConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_NAV_CONFIGS])
                .toMutableMap()
            if (existing.remove(cleanUid) != null) {
                if (existing.isEmpty()) {
                    prefs.remove(Keys.ACCOUNT_NAV_CONFIGS)
                } else {
                    prefs[Keys.ACCOUNT_NAV_CONFIGS] = NavigationConfigCodec.encodeAccountMap(existing)
                }
            }
        }
    }

    suspend fun saveDashboardConfig(
        ownerUid: String?,
        config: DashboardPreferencesConfig,
    ) {
        val sanitized = DashboardPreferencesConfig.sanitized(
            widgets = config.widgets,
            spacing = config.spacing,
            layoutMode = config.layoutMode,
        )
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            if (cleanUid == null) {
                if (sanitized.isDefault()) {
                    prefs.remove(Keys.GUEST_DASHBOARD_CONFIG)
                } else {
                    prefs[Keys.GUEST_DASHBOARD_CONFIG] = DashboardConfigCodec.encode(sanitized)
                }
            } else {
                val existing = DashboardConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_DASHBOARD_CONFIGS])
                    .toMutableMap()
                existing[cleanUid] = sanitized
                prefs[Keys.ACCOUNT_DASHBOARD_CONFIGS] = DashboardConfigCodec.encodeAccountMap(existing)
            }
        }
    }

    suspend fun resetDashboardConfig(ownerUid: String?) {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            if (cleanUid == null) {
                prefs.remove(Keys.GUEST_DASHBOARD_CONFIG)
            } else {
                val existing = DashboardConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_DASHBOARD_CONFIGS])
                    .toMutableMap()
                existing.remove(cleanUid)
                if (existing.isEmpty()) {
                    prefs.remove(Keys.ACCOUNT_DASHBOARD_CONFIGS)
                } else {
                    prefs[Keys.ACCOUNT_DASHBOARD_CONFIGS] = DashboardConfigCodec.encodeAccountMap(existing)
                }
            }
        }
    }

    suspend fun clearAccountDashboardConfig(uid: String) {
        val cleanUid = uid.trim()
        if (cleanUid.isEmpty()) return
        dataStore.edit { prefs ->
            val existing = DashboardConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_DASHBOARD_CONFIGS])
                .toMutableMap()
            if (existing.remove(cleanUid) != null) {
                if (existing.isEmpty()) {
                    prefs.remove(Keys.ACCOUNT_DASHBOARD_CONFIGS)
                } else {
                    prefs[Keys.ACCOUNT_DASHBOARD_CONFIGS] = DashboardConfigCodec.encodeAccountMap(existing)
                }
            }
        }
    }

    suspend fun saveCurrencyConfig(
        ownerUid: String?,
        config: CurrencyPreferencesConfig,
    ) {
        val sanitized = CurrencyPreferencesConfig.sanitized(
            preferredBaseCurrency = config.preferredBaseCurrency,
            sourceCurrency = config.sourceCurrency,
            targetCurrency = config.targetCurrency,
            watchlistCurrencies = config.watchlistCurrencies,
            recentPairs = config.recentPairs,
        )
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            if (cleanUid == null) {
                if (sanitized.isDefault()) {
                    prefs.remove(Keys.GUEST_CURRENCY_CONFIG)
                } else {
                    prefs[Keys.GUEST_CURRENCY_CONFIG] = CurrencyConfigCodec.encode(sanitized)
                }
            } else {
                val existing = CurrencyConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_CURRENCY_CONFIGS])
                    .toMutableMap()
                existing[cleanUid] = sanitized
                prefs[Keys.ACCOUNT_CURRENCY_CONFIGS] = CurrencyConfigCodec.encodeAccountMap(existing)
            }
        }
    }

    suspend fun resetCurrencyConfig(ownerUid: String?) {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            if (cleanUid == null) {
                prefs.remove(Keys.GUEST_CURRENCY_CONFIG)
            } else {
                val existing = CurrencyConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_CURRENCY_CONFIGS])
                    .toMutableMap()
                existing.remove(cleanUid)
                if (existing.isEmpty()) {
                    prefs.remove(Keys.ACCOUNT_CURRENCY_CONFIGS)
                } else {
                    prefs[Keys.ACCOUNT_CURRENCY_CONFIGS] = CurrencyConfigCodec.encodeAccountMap(existing)
                }
            }
        }
    }

    suspend fun clearAccountCurrencyConfig(uid: String) {
        val cleanUid = uid.trim()
        if (cleanUid.isEmpty()) return
        dataStore.edit { prefs ->
            val existing = CurrencyConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_CURRENCY_CONFIGS])
                .toMutableMap()
            if (existing.remove(cleanUid) != null) {
                if (existing.isEmpty()) {
                    prefs.remove(Keys.ACCOUNT_CURRENCY_CONFIGS)
                } else {
                    prefs[Keys.ACCOUNT_CURRENCY_CONFIGS] = CurrencyConfigCodec.encodeAccountMap(existing)
                }
            }
        }
    }

    suspend fun saveThemeConfig(
        ownerUid: String?,
        config: ThemePreferencesConfig,
    ) {
        val sanitized = sanitizeThemeConfig(config)
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            writeScopedThemeConfig(prefs, cleanUid, sanitized)
        }
    }

    suspend fun updateThemeConfig(
        ownerUid: String?,
        transform: (ThemePreferencesConfig) -> ThemePreferencesConfig,
    ): ThemePreferencesConfig {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        var result = ThemePreferencesConfig.DEFAULT
        dataStore.edit { prefs ->
            val current = readScopedThemeConfig(prefs, cleanUid)
            val next = sanitizeThemeConfig(transform(current))
            writeScopedThemeConfig(prefs, cleanUid, next)
            result = next
        }
        return result
    }

    suspend fun resetThemeConfig(ownerUid: String?) {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            if (cleanUid == null) {
                prefs.remove(Keys.GUEST_THEME_CONFIG)
                syncLegacyGuestThemeKeys(prefs, ThemePreferencesConfig.DEFAULT)
            } else {
                val existing = ThemeConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_THEME_CONFIGS])
                    .toMutableMap()
                existing.remove(cleanUid)
                if (existing.isEmpty()) {
                    prefs.remove(Keys.ACCOUNT_THEME_CONFIGS)
                } else {
                    prefs[Keys.ACCOUNT_THEME_CONFIGS] = ThemeConfigCodec.encodeAccountMap(existing)
                }
            }
        }
    }

    suspend fun clearAccountThemeConfig(uid: String) {
        val cleanUid = uid.trim()
        if (cleanUid.isEmpty()) return
        dataStore.edit { prefs ->
            val existing = ThemeConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_THEME_CONFIGS])
                .toMutableMap()
            if (existing.remove(cleanUid) != null) {
                if (existing.isEmpty()) {
                    prefs.remove(Keys.ACCOUNT_THEME_CONFIGS)
                } else {
                    prefs[Keys.ACCOUNT_THEME_CONFIGS] = ThemeConfigCodec.encodeAccountMap(existing)
                }
            }
        }
    }

    private fun readScopedThemeConfig(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        cleanUid: String?,
    ): ThemePreferencesConfig {
        if (cleanUid != null) {
            val map = ThemeConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_THEME_CONFIGS])
            return map[cleanUid] ?: ThemePreferencesConfig.DEFAULT
        }
        val rawGuest = prefs[Keys.GUEST_THEME_CONFIG]
        if (!rawGuest.isNullOrBlank()) {
            return ThemeConfigCodec.decodeOrDefault(rawGuest)
        }
        val recents = prefs[Keys.RECENT_THEME_IDS].orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(ThemePreferencesConfig.MAX_RECENT_THEMES)
        return ThemePreferencesConfig.sanitized(
            themeId = prefs[Keys.THEME_ID] ?: ThemePreferencesConfig.DEFAULT_THEME_ID,
            appearanceMode = AppearanceMode.fromStorage(prefs[Keys.APPEARANCE_MODE]),
            customPrimaryHex = prefs[Keys.CUSTOM_THEME_COLOR_HEX],
            particlesEnabled = prefs[Keys.PARTICLES_ENABLED] ?: true,
            favoriteThemeIds = prefs[Keys.FAVORITE_THEME_IDS] ?: emptySet(),
            recentThemeIds = recents,
        )
    }

    private fun writeScopedThemeConfig(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        cleanUid: String?,
        sanitized: ThemePreferencesConfig,
    ) {
        if (cleanUid == null) {
            if (sanitized.isDefault()) {
                prefs.remove(Keys.GUEST_THEME_CONFIG)
            } else {
                prefs[Keys.GUEST_THEME_CONFIG] = ThemeConfigCodec.encode(sanitized)
            }
            syncLegacyGuestThemeKeys(prefs, sanitized)
        } else {
            val existing = ThemeConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_THEME_CONFIGS])
                .toMutableMap()
            existing[cleanUid] = sanitized
            prefs[Keys.ACCOUNT_THEME_CONFIGS] = ThemeConfigCodec.encodeAccountMap(existing)
        }
    }

    private fun syncLegacyGuestThemeKeys(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        sanitized: ThemePreferencesConfig,
    ) {
        prefs[Keys.THEME_ID] = sanitized.themeId
        prefs[Keys.APPEARANCE_MODE] = sanitized.appearanceMode.storageValue
        if (sanitized.customPrimaryHex == null) {
            prefs.remove(Keys.CUSTOM_THEME_COLOR_HEX)
        } else {
            prefs[Keys.CUSTOM_THEME_COLOR_HEX] = sanitized.customPrimaryHex
        }
        if (sanitized.favoriteThemeIds.isEmpty()) {
            prefs.remove(Keys.FAVORITE_THEME_IDS)
        } else {
            prefs[Keys.FAVORITE_THEME_IDS] = sanitized.favoriteThemeIds
        }
        if (sanitized.recentThemeIds.isEmpty()) {
            prefs.remove(Keys.RECENT_THEME_IDS)
        } else {
            prefs[Keys.RECENT_THEME_IDS] = sanitized.recentThemeIds.joinToString(",")
        }
        prefs[Keys.PARTICLES_ENABLED] = sanitized.particlesEnabled
    }

    private fun sanitizeThemeConfig(config: ThemePreferencesConfig): ThemePreferencesConfig =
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

    suspend fun saveMascotConfig(
        ownerUid: String?,
        config: MascotPreferencesConfig,
    ) {
        val sanitized = MascotPreferencesConfig.sanitized(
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
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            if (cleanUid == null) {
                if (sanitized.isDefault()) {
                    prefs.remove(Keys.GUEST_MASCOT_CONFIG)
                } else {
                    prefs[Keys.GUEST_MASCOT_CONFIG] = MascotConfigCodec.encode(sanitized)
                }
            } else {
                val existing = MascotConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_MASCOT_CONFIGS])
                    .toMutableMap()
                existing[cleanUid] = sanitized
                prefs[Keys.ACCOUNT_MASCOT_CONFIGS] = MascotConfigCodec.encodeAccountMap(existing)
            }
        }
    }

    suspend fun resetMascotConfig(ownerUid: String?) {
        val cleanUid = ownerUid?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            if (cleanUid == null) {
                prefs.remove(Keys.GUEST_MASCOT_CONFIG)
            } else {
                val existing = MascotConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_MASCOT_CONFIGS])
                    .toMutableMap()
                existing.remove(cleanUid)
                if (existing.isEmpty()) {
                    prefs.remove(Keys.ACCOUNT_MASCOT_CONFIGS)
                } else {
                    prefs[Keys.ACCOUNT_MASCOT_CONFIGS] = MascotConfigCodec.encodeAccountMap(existing)
                }
            }
        }
    }

    suspend fun clearAccountMascotConfig(uid: String) {
        val cleanUid = uid.trim()
        if (cleanUid.isEmpty()) return
        dataStore.edit { prefs ->
            val existing = MascotConfigCodec.decodeAccountMap(prefs[Keys.ACCOUNT_MASCOT_CONFIGS])
                .toMutableMap()
            if (existing.remove(cleanUid) != null) {
                if (existing.isEmpty()) {
                    prefs.remove(Keys.ACCOUNT_MASCOT_CONFIGS)
                } else {
                    prefs[Keys.ACCOUNT_MASCOT_CONFIGS] = MascotConfigCodec.encodeAccountMap(existing)
                }
            }
        }
    }

    suspend fun saveFxRatesSnapshot(snapshot: CachedExchangeRateSnapshot) {
        dataStore.edit { prefs ->
            val existing = FxRateCacheCodec.decodeOrEmpty(prefs[Keys.FX_RATES_CACHE_JSON]).toMutableMap()
            existing[snapshot.baseCurrency.trim().uppercase(java.util.Locale.US)] = snapshot
            prefs[Keys.FX_RATES_CACHE_JSON] = FxRateCacheCodec.encode(existing)
        }
    }

    suspend fun clearFxRatesCache() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.FX_RATES_CACHE_JSON)
        }
    }
}
