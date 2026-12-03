package com.lucy.app.data.cloud

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EntitlementRepositoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var authGateway: FakeEntitlementAuthGateway
    private lateinit var firestoreGateway: FakeEntitlementFirestoreGateway
    private lateinit var authRepo: AuthRepository
    private lateinit var entitlementRepo: EntitlementRepository

    private var nowEpochMs = 1_764_600_000_000L
    private val clock = object : ClockProvider {
        override fun nowEpochMs(): Long {
            nowEpochMs += 1_000L
            return nowEpochMs
        }

        override fun todayIsoLocalDate(): String = "2026-12-01"
        override fun timezoneId(): String = "UTC"
    }

    private class FakeEntitlementAuthGateway : CloudAuthGateway {
        private val state = MutableStateFlow<CloudAuthState>(CloudAuthState.SignedOut)
        private var current: CloudAuthUser? = null
        val claimsByUid = mutableMapOf<String, AppResult<CloudEntitlementSnapshot?>>()

        override val authStateFlow: Flow<CloudAuthState> = state
        override fun currentUser(): CloudAuthUser? = current

        fun setSignedIn(uid: String, email: String = "$uid@lucy.test") {
            val user = CloudAuthUser(uid = uid, email = email, providerIds = listOf("password"))
            current = user
            state.value = CloudAuthState.SignedIn(user)
        }

        override suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("Unused"))

        override suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("Unused"))

        override suspend fun sendPasswordReset(email: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun deleteAccount(): AppResult<AccountDeletionGatewayResult> =
            AppResult.Success(AccountDeletionGatewayResult.Deleted)

        override suspend fun reauthenticateAndDeleteAccount(email: String, password: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun signOut(): AppResult<Unit> {
            current = null
            state.value = CloudAuthState.SignedOut
            return AppResult.Success(Unit)
        }

        override suspend fun getEntitlementClaims(forceRefresh: Boolean): AppResult<CloudEntitlementSnapshot?> {
            val uid = current?.uid ?: return AppResult.Success(null)
            return claimsByUid[uid] ?: AppResult.Success(null)
        }
    }

    private class FakeEntitlementFirestoreGateway : CloudFirestoreGateway {
        val docsByUid = mutableMapOf<String, AppResult<CloudEntitlementSnapshot?>>()

        override suspend fun putStagingBackup(uid: String, envelope: EncryptedBackupEnvelope): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun getBackupEnvelope(uid: String, backupId: String): AppResult<EncryptedBackupEnvelope?> =
            AppResult.Success(null)

        override suspend fun promoteBackupToComplete(uid: String, backupId: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun listCompleteBackups(uid: String): AppResult<List<EncryptedBackupEnvelope>> =
            AppResult.Success(emptyList())

        override suspend fun deleteBackup(uid: String, backupId: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun deleteAllBackups(uid: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun listSyncDocuments(uid: String): AppResult<List<RemoteSyncDocument>> =
            AppResult.Success(emptyList())

        override suspend fun upsertSyncDocument(
            uid: String,
            entityKey: String,
            entityType: String,
            entityId: String,
            operation: String,
            payloadJson: String,
            payloadHash: String,
            expectedBaseVersion: Long,
            updatedAtMs: Long,
        ): AppResult<UpsertSyncOutcome> = AppResult.Success(UpsertSyncOutcome.Success(1L))

        override suspend fun getEntitlementStatus(uid: String): AppResult<CloudEntitlementSnapshot?> =
            docsByUid[uid] ?: AppResult.Success(null)
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(
                produceFile = { tmpFolder.newFile("entitlement_prefs.preferences_pb") },
            ),
        )
        authGateway = FakeEntitlementAuthGateway()
        firestoreGateway = FakeEntitlementFirestoreGateway()
        authRepo = AuthRepository(
            authGateway = authGateway,
            db = db,
            syncDao = db.syncDao(),
            preferencesRepository = prefsRepo,
            syncScheduler = NoOpCloudSyncScheduler,
        )
        entitlementRepo = EntitlementRepository(
            authRepository = authRepo,
            authGateway = authGateway,
            firestoreGateway = firestoreGateway,
            preferencesRepository = prefsRepo,
            clockProvider = clock,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun customClaimGrantsFullUnlockAndPersistsUidScopedCache() = runBlocking {
        authGateway.claimsByUid["uid_owner"] = AppResult.Success(
            CloudEntitlementSnapshot(
                active = true,
                tier = EntitlementRepository.TIER_FULL_UNLOCK,
                source = EntitlementSource.CUSTOM_CLAIMS,
            ),
        )
        authGateway.setSignedIn("uid_owner")

        val refreshed = (entitlementRepo.refreshEntitlement(forceTokenRefresh = true) as AppResult.Success).data
        assertTrue(refreshed.isFullUnlock)
        assertEquals(EntitlementTier.FULL_UNLOCK, refreshed.tier)
        assertEquals(EntitlementSource.CUSTOM_CLAIMS, refreshed.source)
        assertEquals("uid_owner", refreshed.uid)

        val prefs = prefsRepo.preferencesFlow.first()
        assertEquals("uid_owner", prefs.cachedEntitlementUid)
        assertEquals(EntitlementRepository.TIER_FULL_UNLOCK, prefs.cachedEntitlementTier)
    }

    @Test
    fun firestoreDocumentGrantsFullUnlockWhenClaimsAbsent() = runBlocking {
        authGateway.claimsByUid["uid_doc"] = AppResult.Success(null)
        firestoreGateway.docsByUid["uid_doc"] = AppResult.Success(
            CloudEntitlementSnapshot(
                active = true,
                tier = EntitlementRepository.TIER_FULL_UNLOCK,
                source = EntitlementSource.FIRESTORE_DOCUMENT,
            ),
        )
        authGateway.setSignedIn("uid_doc")

        val refreshed = (entitlementRepo.refreshEntitlement(forceTokenRefresh = false) as AppResult.Success).data
        assertTrue(refreshed.isFullUnlock)
        assertEquals(EntitlementTier.FULL_UNLOCK, refreshed.tier)
        assertEquals(EntitlementSource.FIRESTORE_DOCUMENT, refreshed.source)

        val prefs = prefsRepo.preferencesFlow.first()
        assertEquals("uid_doc", prefs.cachedEntitlementUid)
    }

    @Test
    fun explicitServerRevocationClearsCacheAndRevertsToStandard() = runBlocking {
        authGateway.claimsByUid["uid_revoke"] = AppResult.Success(
            CloudEntitlementSnapshot(active = true, tier = EntitlementRepository.TIER_FULL_UNLOCK),
        )
        authGateway.setSignedIn("uid_revoke")
        assertTrue((entitlementRepo.refreshEntitlement() as AppResult.Success).data.isFullUnlock)

        authGateway.claimsByUid["uid_revoke"] = AppResult.Success(null)
        firestoreGateway.docsByUid["uid_revoke"] = AppResult.Success(
            CloudEntitlementSnapshot(active = false, tier = "standard"),
        )

        val revoked = (entitlementRepo.refreshEntitlement() as AppResult.Success).data
        assertFalse(revoked.isFullUnlock)
        assertEquals(EntitlementTier.STANDARD, revoked.tier)
        assertEquals(EntitlementSource.NONE, revoked.source)

        val prefs = prefsRepo.preferencesFlow.first()
        assertNull(prefs.cachedEntitlementUid)
        assertNull(prefs.cachedEntitlementTier)
    }

    @Test
    fun signOutAndUidSwitchIsolateCachedEntitlement() = runBlocking {
        prefsRepo.setCachedEntitlement("uid_alpha", EntitlementRepository.TIER_FULL_UNLOCK, 1_764_600_000_000L)
        authGateway.claimsByUid["uid_beta"] = AppResult.Failure(AppError.Persistence("Offline"))
        firestoreGateway.docsByUid["uid_beta"] = AppResult.Failure(AppError.Persistence("Offline"))

        // Switching to a different UID must NOT inherit uid_alpha's cached entitlement offline
        authGateway.setSignedIn("uid_beta")
        val betaFailure = entitlementRepo.refreshEntitlement()
        assertTrue(betaFailure is AppResult.Failure)

        val betaState = withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                entitlementRepo.entitlementState.first { it.uid == "uid_beta" && !it.isRefreshing }
            }
        }
        assertFalse(betaState.isFullUnlock)
        assertEquals(EntitlementTier.STANDARD, betaState.tier)

        // Sign out clears cached entitlement and resets state
        prefsRepo.setCachedEntitlement("uid_beta", EntitlementRepository.TIER_FULL_UNLOCK, 1_764_600_000_000L)
        assertTrue(authRepo.signOut() is AppResult.Success)
        val signedOutState = withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                entitlementRepo.entitlementState.first { it.uid == null && !it.isFullUnlock }
            }
        }
        assertFalse(signedOutState.isFullUnlock)
        val clearedPrefs = withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                prefsRepo.preferencesFlow.first { it.cachedEntitlementUid == null }
            }
        }
        assertNull(clearedPrefs.cachedEntitlementUid)
        assertNull(clearedPrefs.cachedEntitlementTier)
    }

    @Test
    fun offlineFailureRetainsUidMatchedCachedEntitlement() = runBlocking {
        // 1. Verify online first so the UID-scoped cache is populated legitimately without racing initial SignedOut
        authGateway.claimsByUid["uid_offline"] = AppResult.Success(
            CloudEntitlementSnapshot(active = true, tier = EntitlementRepository.TIER_FULL_UNLOCK),
        )
        authGateway.setSignedIn("uid_offline")
        val onlineRes = entitlementRepo.refreshEntitlement()
        assertTrue(onlineRes is AppResult.Success && onlineRes.data.isFullUnlock)

        // 2. Simulate offline/network errors and a cold-started EntitlementRepository reading persisted cache
        authGateway.claimsByUid["uid_offline"] = AppResult.Failure(AppError.Persistence("No network"))
        firestoreGateway.docsByUid["uid_offline"] = AppResult.Failure(AppError.Persistence("No network"))

        val coldRestartRepo = EntitlementRepository(
            authRepository = authRepo,
            authGateway = authGateway,
            firestoreGateway = firestoreGateway,
            preferencesRepository = prefsRepo,
            clockProvider = clock,
        )
        val refreshRes = coldRestartRepo.refreshEntitlement()
        assertTrue(refreshRes is AppResult.Failure)

        val state = withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                coldRestartRepo.entitlementState.first {
                    it.uid == "uid_offline" && !it.isRefreshing && it.source == EntitlementSource.CACHED_UID_VERIFIED
                }
            }
        }
        assertTrue(state.isFullUnlock)
        assertEquals(EntitlementTier.FULL_UNLOCK, state.tier)
        assertEquals(EntitlementSource.CACHED_UID_VERIFIED, state.source)
    }

    @Test
    fun ordinaryAndMalformedEntitlementDocumentsNeverGrantFullUnlock() = runBlocking {
        // Signed-out refresh stays standard and never caches entitlement
        val signedOutRes = (entitlementRepo.refreshEntitlement() as AppResult.Success).data
        assertFalse(signedOutRes.isFullUnlock)
        assertEquals(EntitlementTier.STANDARD, signedOutRes.tier)

        // Ordinary user with missing claims/doc -> STANDARD
        authGateway.claimsByUid["uid_ordinary"] = AppResult.Success(null)
        firestoreGateway.docsByUid["uid_ordinary"] = AppResult.Success(null)
        authGateway.setSignedIn("uid_ordinary")
        val ordinaryRes = (entitlementRepo.refreshEntitlement() as AppResult.Success).data
        assertFalse(ordinaryRes.isFullUnlock)
        assertEquals(EntitlementTier.STANDARD, ordinaryRes.tier)

        // Malformed / mismatched Firestore document (active=true with tier='standard', or active=false with tier='full_unlock') -> STANDARD
        firestoreGateway.docsByUid["uid_ordinary"] = AppResult.Success(
            CloudEntitlementSnapshot(active = true, tier = "standard"),
        )
        val mismatchRes = (entitlementRepo.refreshEntitlement() as AppResult.Success).data
        assertFalse(mismatchRes.isFullUnlock)

        firestoreGateway.docsByUid["uid_ordinary"] = AppResult.Success(
            CloudEntitlementSnapshot(active = false, tier = EntitlementRepository.TIER_FULL_UNLOCK),
        )
        val inactiveRes = (entitlementRepo.refreshEntitlement() as AppResult.Success).data
        assertFalse(inactiveRes.isFullUnlock)
        assertNull(prefsRepo.preferencesFlow.first().cachedEntitlementUid)
    }

    @Test
    fun duplicateRefreshRemainsIdempotentAndDirectAccountSwitchRevokesOwnerUnlock() = runBlocking {
        val highLevelTheme = com.lucy.app.ui.theme.ThemeCatalog.themes.first { it.isPremium && it.requiredLevel >= 10 }

        // Owner authenticated via Firestore entitlement document -> verified + unlocks premium themes
        firestoreGateway.docsByUid["uid_owner"] = AppResult.Success(
            CloudEntitlementSnapshot(
                active = true,
                tier = EntitlementRepository.TIER_FULL_UNLOCK,
                source = EntitlementSource.FIRESTORE_DOCUMENT,
            ),
        )
        authGateway.setSignedIn("uid_owner")

        val firstRefresh = (entitlementRepo.refreshEntitlement() as AppResult.Success).data
        val secondRefresh = (entitlementRepo.refreshEntitlement() as AppResult.Success).data
        assertTrue(firstRefresh.isFullUnlock)
        assertTrue(secondRefresh.isFullUnlock)
        assertEquals(EntitlementTier.FULL_UNLOCK, secondRefresh.tier)
        assertEquals(EntitlementSource.FIRESTORE_DOCUMENT, secondRefresh.source)
        assertTrue(
            com.lucy.app.ui.theme.ThemeCatalog.isThemeUnlocked(
                highLevelTheme,
                userLevel = 1,
                isFullUnlock = secondRefresh.isFullUnlock,
            ),
        )

        // Direct account switch to ordinary user without prior signOut must never inherit owner entitlement
        authGateway.claimsByUid["uid_other"] = AppResult.Success(null)
        firestoreGateway.docsByUid["uid_other"] = AppResult.Success(null)
        authGateway.setSignedIn("uid_other")

        val switchedState = withContext(Dispatchers.Default) {
            withTimeout(3_000) {
                entitlementRepo.entitlementState.first { it.uid == "uid_other" && !it.isRefreshing }
            }
        }
        assertFalse(switchedState.isFullUnlock)
        assertEquals(EntitlementTier.STANDARD, switchedState.tier)
        assertFalse(
            com.lucy.app.ui.theme.ThemeCatalog.isThemeUnlocked(
                highLevelTheme,
                userLevel = 1,
                isFullUnlock = switchedState.isFullUnlock,
            ),
        )
    }
}
