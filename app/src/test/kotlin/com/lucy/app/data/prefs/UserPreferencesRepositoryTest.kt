package com.lucy.app.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class UserPreferencesRepositoryTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    @Test
    fun defaultsAndUpdatesPersistAcrossReads() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher(testScheduler)),
            produceFile = { tmpFolder.newFile("test_prefs.preferences_pb") },
        )
        val repo = UserPreferencesRepository(dataStore)

        val initial = repo.preferencesFlow.first()
        assertFalse(initial.onboardingDone)
        assertEquals("classic-lucy", initial.themeId)
        assertEquals(MotionPreference.SYSTEM, initial.motionPreference)
        assertTrue(initial.soundEnabled)
        assertTrue(initial.hapticsEnabled)
        assertTrue(initial.particlesEnabled)
        assertFalse(initial.dailyReminderEnabled)
        assertEquals(UserPreferences.DEFAULT_REMINDER_HOUR, initial.dailyReminderHour)
        assertFalse(initial.goalReminderEnabled)
        assertEquals(AppearanceMode.SYSTEM, initial.appearanceMode)
        assertEquals(null, initial.customThemeColorHex)
        assertEquals(0, initial.onboardingStep)
        assertEquals(4, UserPreferences.MAX_ONBOARDING_STEP)
        assertFalse(initial.tutorialDone)
        assertEquals(0, initial.tutorialStep)
        assertFalse(initial.tutorialPaused)
        assertEquals(null, initial.lastCloudAccountUid)
        assertEquals(null, initial.lastCloudAccountEmail)
        assertEquals(null, initial.localLedgerOwnerUid)

        repo.setOnboardingDone(true)
        repo.setThemeId("dark-forest")
        repo.setAppearanceMode(AppearanceMode.DARK)
        repo.setCustomThemeColorHex("#e95d8d")
        repo.setOnboardingStep(4)
        repo.setTutorialState(done = false, step = 4, paused = true)
        repo.setMotionPreference(MotionPreference.REDUCED)
        repo.setSoundEnabled(false)
        repo.setHapticsEnabled(false)
        repo.setParticlesEnabled(false)
        repo.setDailyReminderEnabled(true)
        repo.setDailyReminderHour(21)
        repo.setGoalReminderEnabled(true)
        repo.setLastCloudAccountSession(uid = "uid_123", email = "user@lucy.test")
        repo.setLocalLedgerOwnerUid("uid_123")

        repo.setPreferredName("  Elena  ")
        val updated = repo.preferencesFlow.first()
        assertTrue(updated.onboardingDone)
        assertEquals("Elena", updated.preferredName)
        assertEquals("dark-forest", updated.themeId)
        assertEquals(AppearanceMode.DARK, updated.appearanceMode)
        assertEquals("#E95D8D", updated.customThemeColorHex)
        assertEquals(4, updated.onboardingStep)
        assertFalse(updated.tutorialDone)
        assertEquals(4, updated.tutorialStep)
        assertTrue(updated.tutorialPaused)
        assertEquals(MotionPreference.REDUCED, updated.motionPreference)
        assertFalse(updated.soundEnabled)
        assertFalse(updated.hapticsEnabled)
        assertFalse(updated.particlesEnabled)
        assertTrue(updated.dailyReminderEnabled)
        assertEquals(21, updated.dailyReminderHour)
        assertTrue(updated.goalReminderEnabled)
        assertEquals("uid_123", updated.lastCloudAccountUid)
        assertEquals("user@lucy.test", updated.lastCloudAccountEmail)
        assertEquals("uid_123", updated.localLedgerOwnerUid)

        // Signing out clears lastCloudAccountUid & lastCloudAccountEmail while keeping localLedgerOwnerUid
        repo.clearCloudSessionMetadata(resetConsent = false, clearLocalLedgerOwner = false)
        val afterSignOut = repo.preferencesFlow.first()
        assertEquals(null, afterSignOut.lastCloudAccountUid)
        assertEquals(null, afterSignOut.lastCloudAccountEmail)
        assertEquals("uid_123", afterSignOut.localLedgerOwnerUid)

        // Explicit clear-and-switch clears localLedgerOwnerUid too
        repo.clearCloudSessionMetadata(resetConsent = false, clearLocalLedgerOwner = true)
        assertEquals(null, repo.preferencesFlow.first().localLedgerOwnerUid)

        val restored = UserPreferences(
            onboardingDone = false,
            preferredName = "Alex",
            themeId = "cyber-mint",
            appearanceMode = AppearanceMode.LIGHT,
            customThemeColorHex = "#1E3A8A",
            onboardingStep = 1,
            tutorialDone = true,
            tutorialStep = 0,
            tutorialPaused = false,
            motionPreference = MotionPreference.FULL,
            soundEnabled = true,
            hapticsEnabled = false,
            particlesEnabled = true,
            dailyReminderEnabled = false,
            dailyReminderHour = 9,
            goalReminderEnabled = false,
        )
        repo.restorePreferences(restored)
        assertEquals(restored, repo.preferencesFlow.first())
    }
}
