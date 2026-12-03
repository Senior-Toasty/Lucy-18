package com.lucy.app.data.cloud

import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

interface EntitlementService {
    val entitlementState: StateFlow<EntitlementState>
    suspend fun refreshEntitlement(forceTokenRefresh: Boolean = true): AppResult<EntitlementState>
}

object NoOpEntitlementService : EntitlementService {
    private val mutable = MutableStateFlow(EntitlementState())
    override val entitlementState: StateFlow<EntitlementState> = mutable
    override suspend fun refreshEntitlement(forceTokenRefresh: Boolean): AppResult<EntitlementState> =
        AppResult.Success(EntitlementState())
}

/**
 * Server-authoritative Full Unlock entitlement verification.
 *
 * Security invariants:
 * - Zero hardcoded email addresses or client-side bypasses.
 * - Full unlock is granted ONLY when Firebase ID token custom claims (`fullUnlock == true` /
 *   `entitlement == "full_unlock"`) OR read-only `/users/{uid}/entitlement/status`
 *   (`active == true && tier == "full_unlock"`) confirms entitlement for the authenticated UID.
 * - Offline continuity cache in DataStore is strictly bound to `uid` and cleared on sign-out,
 *   account deletion, UID switch, or explicit server revocation.
 */
@Singleton
class EntitlementRepository @Inject constructor(
    private val authRepository: AuthRepository,
    private val authGateway: CloudAuthGateway,
    private val firestoreGateway: CloudFirestoreGateway,
    private val preferencesRepository: UserPreferencesRepository,
    private val clockProvider: ClockProvider,
) : EntitlementService {

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )
    private val refreshMutex = Mutex()
    private val refreshingFlow = MutableStateFlow(false)
    private val verifiedStateFlow = MutableStateFlow<EntitlementState?>(null)

    init {
        authRepository.authState
            .onEach { authState ->
                when (authState) {
                    is CloudAuthState.SignedIn -> runCatching {
                        refreshEntitlement(forceTokenRefresh = false)
                    }
                    CloudAuthState.SignedOut -> {
                        refreshMutex.withLock {
                            if (authRepository.currentUser() == null) {
                                verifiedStateFlow.value = EntitlementState(
                                    uid = null,
                                    tier = EntitlementTier.STANDARD,
                                    isFullUnlock = false,
                                    source = EntitlementSource.NONE,
                                )
                                try {
                                    preferencesRepository.clearCachedEntitlement()
                                } catch (_: IOException) {
                                    // Safe ignore during Robolectric DataStore teardown
                                }
                            }
                        }
                    }
                    CloudAuthState.Loading -> Unit
                }
            }
            .launchIn(scope)
    }

    override val entitlementState: StateFlow<EntitlementState> = combine(
        authRepository.authState,
        preferencesRepository.preferencesFlow,
        verifiedStateFlow,
        refreshingFlow,
    ) { authState, prefs, verified, isRefreshing ->
        deriveEntitlementState(
            authState = authState,
            prefs = prefs,
            verified = verified,
            isRefreshing = isRefreshing,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = EntitlementState(),
    )

    override suspend fun refreshEntitlement(forceTokenRefresh: Boolean): AppResult<EntitlementState> =
        refreshMutex.withLock {
            val currentUser = authRepository.currentUser()
            if (currentUser == null) {
                verifiedStateFlow.value = EntitlementState()
                preferencesRepository.clearCachedEntitlement()
                return@withLock AppResult.Success(EntitlementState())
            }

            refreshingFlow.value = true
            try {
                val nowMs = clockProvider.nowEpochMs()
                val claimsRes = authGateway.getEntitlementClaims(forceRefresh = forceTokenRefresh)
                val claimsActive = (claimsRes as? AppResult.Success)?.data

                if (claimsActive?.active == true) {
                    val state = EntitlementState(
                        uid = currentUser.uid,
                        tier = EntitlementTier.FULL_UNLOCK,
                        isFullUnlock = true,
                        source = EntitlementSource.CUSTOM_CLAIMS,
                        verifiedAtMs = nowMs,
                        isRefreshing = false,
                        statusNote = "Verified via Firebase Auth token claim.",
                    )
                    verifiedStateFlow.value = state
                    preferencesRepository.setCachedEntitlement(currentUser.uid, TIER_FULL_UNLOCK, nowMs)
                    return@withLock AppResult.Success(state)
                }

                val docRes = firestoreGateway.getEntitlementStatus(currentUser.uid)
                val docSnap = (docRes as? AppResult.Success)?.data
                if (docSnap?.active == true && docSnap.tier == TIER_FULL_UNLOCK) {
                    val state = EntitlementState(
                        uid = currentUser.uid,
                        tier = EntitlementTier.FULL_UNLOCK,
                        isFullUnlock = true,
                        source = EntitlementSource.FIRESTORE_DOCUMENT,
                        verifiedAtMs = nowMs,
                        isRefreshing = false,
                        statusNote = "Verified via read-only Firestore entitlement.",
                    )
                    verifiedStateFlow.value = state
                    preferencesRepository.setCachedEntitlement(currentUser.uid, TIER_FULL_UNLOCK, nowMs)
                    return@withLock AppResult.Success(state)
                }

                // If both online checks succeeded and neither grants full unlock, revoke any stale cache
                if (claimsRes is AppResult.Success && docRes is AppResult.Success) {
                    val standardState = EntitlementState(
                        uid = currentUser.uid,
                        tier = EntitlementTier.STANDARD,
                        isFullUnlock = false,
                        source = EntitlementSource.NONE,
                        verifiedAtMs = nowMs,
                        isRefreshing = false,
                        statusNote = "Standard progression active.",
                    )
                    verifiedStateFlow.value = standardState
                    preferencesRepository.clearCachedEntitlement()
                    return@withLock AppResult.Success(standardState)
                }

                // Network/offline error: fall back cleanly to current UID-scoped cached entitlement if available
                val failure = (claimsRes as? AppResult.Failure)?.error
                    ?: (docRes as? AppResult.Failure)?.error
                    ?: AppError.Persistence("Unable to verify cloud entitlement.")
                AppResult.Failure(failure)
            } finally {
                refreshingFlow.value = false
            }
        }

    private fun deriveEntitlementState(
        authState: CloudAuthState,
        prefs: UserPreferences,
        verified: EntitlementState?,
        isRefreshing: Boolean,
    ): EntitlementState {
        val signedInUser = (authState as? CloudAuthState.SignedIn)?.user ?: return EntitlementState(
            uid = null,
            tier = EntitlementTier.STANDARD,
            isFullUnlock = false,
            source = EntitlementSource.NONE,
            isRefreshing = isRefreshing,
        )

        if (verified != null && verified.uid == signedInUser.uid) {
            return verified.copy(isRefreshing = isRefreshing)
        }

        val hasUidMatchedCache = prefs.cachedEntitlementUid == signedInUser.uid &&
            prefs.cachedEntitlementTier == TIER_FULL_UNLOCK
        return if (hasUidMatchedCache) {
            EntitlementState(
                uid = signedInUser.uid,
                tier = EntitlementTier.FULL_UNLOCK,
                isFullUnlock = true,
                source = EntitlementSource.CACHED_UID_VERIFIED,
                verifiedAtMs = prefs.cachedEntitlementVerifiedAtMs,
                isRefreshing = isRefreshing,
                statusNote = "Offline UID-verified entitlement cache active.",
            )
        } else {
            EntitlementState(
                uid = signedInUser.uid,
                tier = EntitlementTier.STANDARD,
                isFullUnlock = false,
                source = EntitlementSource.NONE,
                isRefreshing = isRefreshing,
            )
        }
    }

    companion object {
        const val TIER_FULL_UNLOCK = "full_unlock"
    }
}
