package com.lucy.app.data.repository

import androidx.room.withTransaction
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.cloud.NoOpSyncOutboxRecorder
import com.lucy.app.data.cloud.SyncOutboxRecorder
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.ProfileDao
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.prefs.MotionPreference
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.ui.theme.ThemeCatalog
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileRepository @Inject constructor(
    private val db: AppDatabase,
    private val profileDao: ProfileDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val gamificationRepository: GamificationRepository,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
    private val syncOutboxRecorder: SyncOutboxRecorder = NoOpSyncOutboxRecorder,
) {
    fun observeProfile(): Flow<ProfileEntity?> = profileDao.observeProfile()

    suspend fun completeOnboarding(
        displayName: String,
        currency: String,
        themeId: String,
    ): AppResult<ProfileEntity> {
        val cleanName = displayName.trim()
        if (cleanName.isEmpty()) {
            return AppResult.Failure(AppError.Validation("Please enter your name."))
        }
        if (cleanName.length > MAX_DISPLAY_NAME_LEN) {
            return AppResult.Failure(
                AppError.Validation("Name must be at most $MAX_DISPLAY_NAME_LEN characters."),
            )
        }
        val normalizedCurrency = currency.trim().uppercase(Locale.US)
        when (val expCheck = lucyCoreClient.currencyExponent(normalizedCurrency)) {
            is AppResult.Failure -> return expCheck
            is AppResult.Success -> Unit
        }
        val cleanTheme = ThemeCatalog.findOrDefault(themeId.trim()).id

        return try {
            val nowMs = clockProvider.nowEpochMs()
            val todayIso = clockProvider.todayIsoLocalDate()
            val existing = profileDao.getProfile()
            val entity = ProfileEntity(
                id = 1,
                displayName = cleanName,
                currency = normalizedCurrency,
                timezoneId = clockProvider.timezoneId(),
                themeId = cleanTheme,
                createdAtMs = existing?.createdAtMs ?: nowMs,
            )
            db.withTransaction {
                profileDao.upsert(entity)
                syncOutboxRecorder.recordProfileUpsertInTx(entity, nowMs)
                gamificationRepository.recordOnboardingBonusInTx(
                    localDate = todayIso,
                    nowMs = nowMs,
                )
            }
            syncOutboxRecorder.notifyMutationCommitted()
            preferencesRepository.setPreferredName(cleanName)
            preferencesRepository.setThemeId(cleanTheme)
            preferencesRepository.setOnboardingDone(true)
            AppResult.Success(entity)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Failed to save profile."))
        }
    }

    suspend fun updateProfile(
        displayName: String,
        currency: String,
    ): AppResult<ProfileEntity> {
        val cleanName = displayName.trim()
        if (cleanName.isEmpty()) {
            return AppResult.Failure(AppError.Validation("Display name cannot be empty."))
        }
        if (cleanName.length > MAX_DISPLAY_NAME_LEN) {
            return AppResult.Failure(
                AppError.Validation("Name must be at most $MAX_DISPLAY_NAME_LEN characters."),
            )
        }
        val normalizedCurrency = currency.trim().uppercase(Locale.US)
        when (val expCheck = lucyCoreClient.currencyExponent(normalizedCurrency)) {
            is AppResult.Failure -> return expCheck
            is AppResult.Success -> Unit
        }

        return try {
            val existing = profileDao.getProfile()
            val nowMs = clockProvider.nowEpochMs()
            val entity = ProfileEntity(
                id = 1,
                displayName = cleanName,
                currency = normalizedCurrency,
                timezoneId = clockProvider.timezoneId(),
                themeId = existing?.themeId ?: ThemeCatalog.DEFAULT_THEME_ID,
                createdAtMs = existing?.createdAtMs ?: nowMs,
            )
            db.withTransaction {
                profileDao.upsert(entity)
                syncOutboxRecorder.recordProfileUpsertInTx(entity, nowMs)
            }
            syncOutboxRecorder.notifyMutationCommitted()
            preferencesRepository.setPreferredName(cleanName)
            AppResult.Success(entity)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Persistence(t.message ?: "Failed to update profile."))
        }
    }

    suspend fun setThemeId(
        themeId: String,
        syncLegacyPreferences: Boolean = true,
    ) {
        val cleanTheme = ThemeCatalog.findOrDefault(themeId.trim()).id
        if (syncLegacyPreferences) {
            preferencesRepository.setThemeId(cleanTheme)
        }
        val existing = profileDao.getProfile()
        if (existing != null && existing.themeId != cleanTheme) {
            val nowMs = clockProvider.nowEpochMs()
            val updated = existing.copy(themeId = cleanTheme)
            db.withTransaction {
                profileDao.upsert(updated)
                syncOutboxRecorder.recordProfileUpsertInTx(updated, nowMs)
            }
            syncOutboxRecorder.notifyMutationCommitted()
        }
    }

    suspend fun skipOnboarding(
        displayName: String = DEFAULT_FRIEND_NAME,
        currency: String = "USD",
        themeId: String = ThemeCatalog.DEFAULT_THEME_ID,
    ): AppResult<ProfileEntity> {
        val cleanName = displayName.trim()
            .ifEmpty { DEFAULT_FRIEND_NAME }
            .take(MAX_DISPLAY_NAME_LEN)
        val rawCurrency = currency.trim().uppercase(Locale.US)
        val safeCurrency = when (lucyCoreClient.currencyExponent(rawCurrency)) {
            is AppResult.Success -> rawCurrency
            is AppResult.Failure -> "USD"
        }
        return completeOnboarding(
            displayName = cleanName,
            currency = safeCurrency,
            themeId = themeId,
        )
    }

    suspend fun setAppearanceMode(mode: com.lucy.app.data.prefs.AppearanceMode) {
        preferencesRepository.setAppearanceMode(mode)
    }

    suspend fun setCustomThemeColorHex(hex: String?) {
        preferencesRepository.setCustomThemeColorHex(hex)
    }

    suspend fun setMotionPreference(preference: MotionPreference) {
        preferencesRepository.setMotionPreference(preference)
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        preferencesRepository.setSoundEnabled(enabled)
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        preferencesRepository.setHapticsEnabled(enabled)
    }

    suspend fun setParticlesEnabled(enabled: Boolean) {
        preferencesRepository.setParticlesEnabled(enabled)
    }

    private companion object {
        const val MAX_DISPLAY_NAME_LEN = 50
        const val DEFAULT_FRIEND_NAME = "Friend"
    }
}
