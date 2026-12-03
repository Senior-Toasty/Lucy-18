package com.lucy.app.data.cloud

import android.app.Activity
import androidx.room.withTransaction
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.DefaultCategories
import com.lucy.app.data.local.SyncDao
import com.lucy.app.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val authGateway: CloudAuthGateway,
    private val db: AppDatabase,
    private val syncDao: SyncDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val syncScheduler: CloudSyncScheduler,
) : AuthSessionService {

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )
    private val sessionMutex = Mutex()

    private val _authState = MutableStateFlow<CloudAuthState>(CloudAuthState.Loading)
    override val authState: StateFlow<CloudAuthState> = _authState.asStateFlow()

    private val _pendingAccountTransition = MutableStateFlow<PendingAccountTransition?>(null)
    override val pendingAccountTransition: StateFlow<PendingAccountTransition?> =
        _pendingAccountTransition.asStateFlow()

    init {
        authGateway.authStateFlow
            .onEach { incoming ->
                sessionMutex.withLock {
                    when (incoming) {
                        CloudAuthState.Loading -> {
                            _authState.value = CloudAuthState.Loading
                        }
                        CloudAuthState.SignedOut -> {
                            if (authGateway.currentUser() == null) {
                                _pendingAccountTransition.value = null
                                _authState.value = CloudAuthState.SignedOut
                            }
                        }
                        is CloudAuthState.SignedIn -> {
                            val liveUser = authGateway.currentUser()
                            if (liveUser != null && liveUser.uid == incoming.user.uid) {
                                val effectiveUser = if (incoming.user.isNewUser || !liveUser.isNewUser) {
                                    incoming.user
                                } else {
                                    liveUser
                                }
                                safeReconcileSignedInSessionLocked(
                                    user = effectiveUser,
                                    isNewAccount = effectiveUser.isNewUser,
                                )
                                _authState.value = CloudAuthState.SignedIn(effectiveUser)
                            }
                        }
                    }
                }
            }
            .launchIn(scope)
    }

    override fun currentUser(): CloudAuthUser? = authGateway.currentUser()

    override suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser> {
        val cleanEmail = AuthEmailValidator.normalize(email)
        AuthEmailValidator.validationErrorOrNull(cleanEmail)?.let { message ->
            return AppResult.Failure(AppError.Validation(message))
        }
        if (password.length < 6) {
            return AppResult.Failure(
                AppError.Validation("Password must be at least 6 characters."),
            )
        }
        return sessionMutex.withLock {
            when (val res = authGateway.signUp(cleanEmail, password)) {
                is AppResult.Success -> {
                    val user = res.data.copy(isNewUser = true)
                    reconcileSignedInSessionLocked(user, isNewAccount = true)
                    _authState.value = CloudAuthState.SignedIn(user)
                    AppResult.Success(user)
                }
                is AppResult.Failure -> res
            }
        }
    }

    override suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser> {
        val cleanEmail = AuthEmailValidator.normalize(email)
        AuthEmailValidator.validationErrorOrNull(cleanEmail)?.let { message ->
            return AppResult.Failure(AppError.Validation(message))
        }
        if (password.isBlank()) {
            return AppResult.Failure(AppError.Validation("Enter your password."))
        }
        return sessionMutex.withLock {
            when (val res = authGateway.signIn(cleanEmail, password)) {
                is AppResult.Success -> {
                    val user = res.data
                    reconcileSignedInSessionLocked(user, isNewAccount = user.isNewUser)
                    _authState.value = CloudAuthState.SignedIn(user)
                    AppResult.Success(user)
                }
                is AppResult.Failure -> res
            }
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<CloudAuthUser> {
        val cleanToken = idToken.trim()
        if (cleanToken.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    "Google Sign-In could not obtain an identity credential. Please try again.",
                ),
            )
        }
        return sessionMutex.withLock {
            when (val res = authGateway.signInWithGoogleIdToken(cleanToken)) {
                is AppResult.Success -> {
                    val user = res.data
                    reconcileSignedInSessionLocked(user, isNewAccount = user.isNewUser)
                    _authState.value = CloudAuthState.SignedIn(user)
                    AppResult.Success(user)
                }
                is AppResult.Failure -> res
            }
        }
    }

    suspend fun linkGoogleIdToken(idToken: String): AppResult<CloudAuthUser> {
        val cleanToken = idToken.trim()
        if (cleanToken.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    "Google Sign-In could not obtain an identity credential. Please try again.",
                ),
            )
        }
        return sessionMutex.withLock {
            when (val res = authGateway.linkGoogleIdToken(cleanToken)) {
                is AppResult.Success -> {
                    _authState.value = CloudAuthState.SignedIn(res.data)
                    res
                }
                is AppResult.Failure -> res
            }
        }
    }

    suspend fun signInWithApple(activity: Activity): AppResult<CloudAuthUser> =
        sessionMutex.withLock {
            when (val res = authGateway.signInWithApple(activity)) {
                is AppResult.Success -> {
                    val user = res.data
                    reconcileSignedInSessionLocked(user, isNewAccount = user.isNewUser)
                    _authState.value = CloudAuthState.SignedIn(user)
                    AppResult.Success(user)
                }
                is AppResult.Failure -> res
            }
        }

    suspend fun linkAppleAccount(activity: Activity): AppResult<CloudAuthUser> =
        sessionMutex.withLock {
            when (val res = authGateway.linkAppleAccount(activity)) {
                is AppResult.Success -> {
                    _authState.value = CloudAuthState.SignedIn(res.data)
                    res
                }
                is AppResult.Failure -> res
            }
        }

    suspend fun startPhoneVerification(
        activity: Activity,
        phoneNumber: String,
        linkToCurrentUser: Boolean = false,
    ): AppResult<PhoneVerificationOutcome> {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.length < 7) {
            return AppResult.Failure(
                AppError.Validation("Enter a valid phone number including country code."),
            )
        }
        val res = authGateway.startPhoneVerification(activity, cleanPhone, linkToCurrentUser)
        if (res is AppResult.Success) {
            val outcome = res.data
            if (outcome is PhoneVerificationOutcome.AutoVerifiedSignIn) {
                sessionMutex.withLock {
                    if (!linkToCurrentUser) {
                        reconcileSignedInSessionLocked(outcome.user, isNewAccount = outcome.user.isNewUser)
                    }
                    _authState.value = CloudAuthState.SignedIn(outcome.user)
                }
            }
        }
        return res
    }

    suspend fun verifyPhoneCodeAndSignIn(
        verificationId: String,
        smsCode: String,
    ): AppResult<CloudAuthUser> {
        val cleanCode = smsCode.trim()
        if (verificationId.isBlank() || cleanCode.isEmpty()) {
            return AppResult.Failure(AppError.Validation("Enter the SMS verification code."))
        }
        return sessionMutex.withLock {
            when (val res = authGateway.verifyPhoneCodeAndSignIn(verificationId, cleanCode)) {
                is AppResult.Success -> {
                    val user = res.data
                    reconcileSignedInSessionLocked(user, isNewAccount = user.isNewUser)
                    _authState.value = CloudAuthState.SignedIn(user)
                    AppResult.Success(user)
                }
                is AppResult.Failure -> res
            }
        }
    }

    suspend fun linkPhoneCode(
        verificationId: String,
        smsCode: String,
    ): AppResult<CloudAuthUser> {
        val cleanCode = smsCode.trim()
        if (verificationId.isBlank() || cleanCode.isEmpty()) {
            return AppResult.Failure(AppError.Validation("Enter the SMS verification code."))
        }
        return sessionMutex.withLock {
            when (val res = authGateway.linkPhoneCode(verificationId, cleanCode)) {
                is AppResult.Success -> {
                    _authState.value = CloudAuthState.SignedIn(res.data)
                    res
                }
                is AppResult.Failure -> res
            }
        }
    }

    suspend fun unlinkProvider(providerId: String): AppResult<CloudAuthUser> =
        sessionMutex.withLock {
            when (val res = authGateway.unlinkProvider(providerId)) {
                is AppResult.Success -> {
                    _authState.value = CloudAuthState.SignedIn(res.data)
                    res
                }
                is AppResult.Failure -> res
            }
        }

    override suspend fun sendPasswordReset(email: String): AppResult<Unit> {
        val cleanEmail = AuthEmailValidator.normalize(email)
        AuthEmailValidator.validationErrorOrNull(cleanEmail)?.let { message ->
            return AppResult.Failure(AppError.Validation(message))
        }
        return authGateway.sendPasswordReset(cleanEmail)
    }

    override suspend fun signOut(): AppResult<Unit> = sessionMutex.withLock {
        syncScheduler.cancelAllSyncWork()
        when (val res = authGateway.signOut()) {
            is AppResult.Success -> {
                clearSyncTablesLocked()
                preferencesRepository.clearCloudSessionMetadata(
                    resetConsent = false,
                    clearLocalLedgerOwner = false,
                )
                _pendingAccountTransition.value = null
                _authState.value = CloudAuthState.SignedOut
                AppResult.Success(Unit)
            }
            is AppResult.Failure -> res
        }
    }

    override suspend fun confirmKeepLocalDataForSignedInAccount(): AppResult<Unit> =
        sessionMutex.withLock {
            val user = authGateway.currentUser()
                ?: return@withLock AppResult.Failure(
                    AppError.Validation("Sign in before keeping local records in an account."),
                )
            val transition = _pendingAccountTransition.value
            if (transition != null &&
                transition.kind == AccountTransitionKind.CROSS_ACCOUNT_SWITCH_REQUIRED
            ) {
                return@withLock AppResult.Failure(
                    AppError.Validation(
                        "Records from a different account cannot be merged here. Clear device records or cancel.",
                    ),
                )
            }
            preferencesRepository.setLastCloudAccountSession(user.uid, user.email)
            preferencesRepository.setLocalLedgerOwnerUid(user.uid)
            _pendingAccountTransition.value = null
            _authState.value = CloudAuthState.SignedIn(user)
            AppResult.Success(Unit)
        }

    override suspend fun confirmSwitchToCleanAccountLedger(): AppResult<Unit> =
        sessionMutex.withLock {
            val user = authGateway.currentUser()
                ?: return@withLock AppResult.Failure(
                    AppError.Validation("Sign in before switching the local ledger."),
                )
            syncScheduler.cancelAllSyncWork()
            preferencesRepository.setCloudSyncEnabled(false)
            db.withTransaction {
                clearSyncTablesLocked()
                db.goalMilestoneDao().deleteAll()
                db.goalDao().deleteAllEntries()
                db.goalDao().deleteAllGoals()
                db.transactionDao().deleteAll()
                db.shopInventoryDao().deleteAll()
                db.missionClaimDao().deleteAll()
                db.gamificationActionDao().deleteAll()
                db.collectibleUnlockDao().deleteAll()
                db.rewardLedgerDao().deleteAll()
                db.achievementDao().deleteAll()
                db.dailyClaimDao().deleteAll()
                db.streakStateDao().deleteAll()
                db.profileDao().deleteAll()
                db.categoryDao().deleteAll()
                db.categoryDao().insertAllIgnore(DefaultCategories.SEED)
            }
            preferencesRepository.clearCloudSessionMetadata(
                resetConsent = false,
                clearLocalLedgerOwner = true,
            )
            preferencesRepository.setLastCloudAccountSession(user.uid, user.email)
            preferencesRepository.setLocalLedgerOwnerUid(user.uid)
            _pendingAccountTransition.value = null
            _authState.value = CloudAuthState.SignedIn(user)
            AppResult.Success(Unit)
        }

    override suspend fun cancelAccountSwitchAndSignOut(): AppResult<Unit> =
        sessionMutex.withLock {
            syncScheduler.cancelAllSyncWork()
            when (val res = authGateway.signOut()) {
                is AppResult.Success -> {
                    clearSyncTablesLocked()
                    preferencesRepository.clearCloudSessionMetadata(
                        resetConsent = false,
                        clearLocalLedgerOwner = false,
                    )
                    _pendingAccountTransition.value = null
                    _authState.value = CloudAuthState.SignedOut
                    AppResult.Success(Unit)
                }
                is AppResult.Failure -> res
            }
        }

    suspend fun deleteAccount(): AppResult<AccountDeletionGatewayResult> = sessionMutex.withLock {
        val uid = authGateway.currentUser()?.uid
        when (val res = authGateway.deleteAccount()) {
            is AppResult.Success -> {
                if (res.data == AccountDeletionGatewayResult.Deleted) {
                    cleanupAfterAccountDeletionLocked(uid)
                }
                res
            }
            is AppResult.Failure -> res
        }
    }

    suspend fun reauthenticateAndDeleteAccount(email: String, password: String): AppResult<Unit> {
        val cleanEmail = AuthEmailValidator.normalize(email)
        AuthEmailValidator.validationErrorOrNull(cleanEmail)?.let { message ->
            return AppResult.Failure(AppError.Validation(message))
        }
        if (password.isBlank()) {
            return AppResult.Failure(AppError.Validation("Enter your current password."))
        }
        return sessionMutex.withLock {
            val uid = authGateway.currentUser()?.uid
            when (val res = authGateway.reauthenticateAndDeleteAccount(cleanEmail, password)) {
                is AppResult.Success -> {
                    cleanupAfterAccountDeletionLocked(uid)
                    AppResult.Success(Unit)
                }
                is AppResult.Failure -> res
            }
        }
    }

    suspend fun reauthenticateWithGoogleAndDeleteAccount(idToken: String): AppResult<Unit> {
        val cleanToken = idToken.trim()
        if (cleanToken.isEmpty()) {
            return AppResult.Failure(
                AppError.Validation(
                    "Google Sign-In could not obtain an identity credential. Please try again.",
                ),
            )
        }
        return sessionMutex.withLock {
            val uid = authGateway.currentUser()?.uid
            when (val res = authGateway.reauthenticateWithGoogleAndDeleteAccount(cleanToken)) {
                is AppResult.Success -> {
                    cleanupAfterAccountDeletionLocked(uid)
                    AppResult.Success(Unit)
                }
                is AppResult.Failure -> res
            }
        }
    }

    suspend fun reauthenticateWithAppleAndDeleteAccount(activity: Activity): AppResult<Unit> =
        sessionMutex.withLock {
            val uid = authGateway.currentUser()?.uid
            when (val res = authGateway.reauthenticateWithAppleAndDeleteAccount(activity)) {
                is AppResult.Success -> {
                    cleanupAfterAccountDeletionLocked(uid)
                    AppResult.Success(Unit)
                }
                is AppResult.Failure -> res
            }
        }

    suspend fun reauthenticateWithPhoneAndDeleteAccount(
        verificationId: String,
        smsCode: String,
    ): AppResult<Unit> {
        val cleanCode = smsCode.trim()
        if (verificationId.isBlank() || cleanCode.isEmpty()) {
            return AppResult.Failure(AppError.Validation("Enter the SMS verification code."))
        }
        return sessionMutex.withLock {
            val uid = authGateway.currentUser()?.uid
            when (val res = authGateway.reauthenticateWithPhoneAndDeleteAccount(verificationId, cleanCode)) {
                is AppResult.Success -> {
                    cleanupAfterAccountDeletionLocked(uid)
                    AppResult.Success(Unit)
                }
                is AppResult.Failure -> res
            }
        }
    }

    private suspend fun cleanupAfterAccountDeletionLocked(deletedUid: String?) {
        syncScheduler.cancelAllSyncWork()
        clearSyncTablesLocked()
        preferencesRepository.clearCloudSessionMetadata(
            resetConsent = true,
            clearLocalLedgerOwner = true,
        )
        val cleanUid = deletedUid?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanUid != null) {
            preferencesRepository.clearAccountNavigationConfig(cleanUid)
            preferencesRepository.clearAccountDashboardConfig(cleanUid)
            preferencesRepository.clearAccountCurrencyConfig(cleanUid)
            preferencesRepository.clearAccountThemeConfig(cleanUid)
            preferencesRepository.clearAccountMascotConfig(cleanUid)
        }
        _pendingAccountTransition.value = null
        _authState.value = CloudAuthState.SignedOut
    }

    private suspend fun clearSyncTablesLocked() {
        syncDao.clearOutbox()
        syncDao.clearAllMetadata()
        syncDao.clearAllConflicts()
    }

    private suspend fun safeReconcileSignedInSessionLocked(
        user: CloudAuthUser,
        isNewAccount: Boolean,
    ) {
        try {
            reconcileSignedInSessionLocked(user, isNewAccount)
        } catch (_: IOException) {
            // Safe fallback if DataStore is closed during test teardown
        }
    }

    private suspend fun reconcileSignedInSessionLocked(
        user: CloudAuthUser,
        isNewAccount: Boolean,
    ) {
        val existingTransition = _pendingAccountTransition.value
        if (existingTransition != null && existingTransition.targetUid == user.uid) {
            preferencesRepository.setLastCloudAccountSession(user.uid, user.email)
            return
        }

        val prefs = preferencesRepository.preferencesFlow.first()
        preferencesRepository.setLastCloudAccountSession(user.uid, user.email)

        val ownerUid = prefs.localLedgerOwnerUid?.trim()?.takeIf { it.isNotEmpty() }
        if (ownerUid == user.uid) {
            _pendingAccountTransition.value = null
            return
        }

        val snapshot = captureLocalFinancialSnapshot()

        if (ownerUid == null) {
            if (isNewAccount || !snapshot.hasAnyData) {
                preferencesRepository.setLocalLedgerOwnerUid(user.uid)
                _pendingAccountTransition.value = null
            } else {
                preferencesRepository.setCloudSyncEnabled(false)
                _pendingAccountTransition.value = PendingAccountTransition(
                    kind = AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN,
                    targetUid = user.uid,
                    targetEmail = user.email,
                    previousOwnerUid = null,
                    localTransactionCount = snapshot.transactionCount,
                    localGoalCount = snapshot.goalCount,
                    isNewAccount = false,
                )
            }
            return
        }

        // ownerUid != null && ownerUid != user.uid
        if (!snapshot.hasAnyData) {
            clearSyncTablesLocked()
            preferencesRepository.setLocalLedgerOwnerUid(user.uid)
            _pendingAccountTransition.value = null
        } else {
            syncScheduler.cancelAllSyncWork()
            preferencesRepository.setCloudSyncEnabled(false)
            _pendingAccountTransition.value = PendingAccountTransition(
                kind = AccountTransitionKind.CROSS_ACCOUNT_SWITCH_REQUIRED,
                targetUid = user.uid,
                targetEmail = user.email,
                previousOwnerUid = ownerUid,
                localTransactionCount = snapshot.transactionCount,
                localGoalCount = snapshot.goalCount,
                isNewAccount = isNewAccount,
            )
        }
    }

    private data class LocalFinancialSnapshot(
        val transactionCount: Int,
        val goalCount: Int,
        val hasAnyData: Boolean,
    )

    private suspend fun captureLocalFinancialSnapshot(): LocalFinancialSnapshot {
        val txnCount = db.transactionDao().getCount().toInt()
        val goalCount = db.goalDao().getGoals().size
        val hasProfile = db.profileDao().getProfile() != null
        val hasCustomCategories = db.categoryDao().getAll().any { !it.isDefault }
        val hasRewards = db.rewardLedgerDao().getAllEvents().isNotEmpty() ||
            db.shopInventoryDao().getAll().isNotEmpty() ||
            db.missionClaimDao().getCount() > 0 ||
            db.gamificationActionDao().getAll().isNotEmpty() ||
            db.collectibleUnlockDao().getAll().isNotEmpty() ||
            db.achievementDao().getUnlockedCodes().isNotEmpty() ||
            db.dailyClaimDao().getCount() > 0 ||
            db.streakStateDao().get() != null
        return LocalFinancialSnapshot(
            transactionCount = txnCount,
            goalCount = goalCount,
            hasAnyData = txnCount > 0 || goalCount > 0 || hasProfile || hasCustomCategories || hasRewards,
        )
    }
}
