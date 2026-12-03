package com.lucy.app.ui.cloud

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.cloud.AccountDeletionGatewayResult
import com.lucy.app.data.cloud.AuthCredentialHelper
import com.lucy.app.data.cloud.AuthProviderType
import com.lucy.app.data.cloud.AuthRepository
import com.lucy.app.data.cloud.BackupCryptoManager
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudBackupRepository
import com.lucy.app.data.cloud.CloudBackupRestorePreview
import com.lucy.app.data.cloud.CloudBackupSummary
import com.lucy.app.data.cloud.CloudSyncRepository
import com.lucy.app.data.cloud.ConflictResolutionChoice
import com.lucy.app.data.cloud.EntitlementService
import com.lucy.app.data.cloud.PendingAccountTransition
import com.lucy.app.data.cloud.PhoneVerificationOutcome
import com.lucy.app.data.local.SyncConflictEntity
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.prefs.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PendingConsentAction {
    ENABLE_SYNC,
    ENABLE_BACKUP,
    CREATE_BACKUP,
}

enum class PhoneVerificationPurpose {
    SIGN_IN,
    LINK,
    REAUTH_DELETE,
}

data class CloudAccountUiState(
    val authState: CloudAuthState = CloudAuthState.Loading,
    val pendingAccountTransition: PendingAccountTransition? = null,
    val preferences: UserPreferences = UserPreferences(),
    val pendingOutboxCount: Int = 0,
    val conflicts: List<SyncConflictEntity> = emptyList(),
    val backups: List<CloudBackupSummary> = emptyList(),
    val isLoadingBackups: Boolean = false,
    val isAuthBusy: Boolean = false,
    val isSyncing: Boolean = false,
    val isBackupBusy: Boolean = false,
    val showConsentDialog: Boolean = false,
    val pendingConsentAction: PendingConsentAction? = null,
    val showReauthDeleteDialog: Boolean = false,
    val phoneVerificationId: String? = null,
    val phoneVerificationPurpose: PhoneVerificationPurpose = PhoneVerificationPurpose.SIGN_IN,
    val pendingPhoneNumber: String? = null,
    val pendingRestorePreview: CloudBackupRestorePreview? = null,
    val pendingRestoreBackupId: String? = null,
    val pendingRestorePassphrase: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val timezoneId: String = "UTC",
)

private data class CloudReactiveSnapshot(
    val authState: CloudAuthState,
    val pendingAccountTransition: PendingAccountTransition?,
    val preferences: UserPreferences,
    val pendingCount: Int,
    val conflicts: List<SyncConflictEntity>,
)

private data class CloudOpState(
    val backups: List<CloudBackupSummary> = emptyList(),
    val isLoadingBackups: Boolean = false,
    val isAuthBusy: Boolean = false,
    val isSyncing: Boolean = false,
    val isBackupBusy: Boolean = false,
    val showConsentDialog: Boolean = false,
    val pendingConsentAction: PendingConsentAction? = null,
    val showReauthDeleteDialog: Boolean = false,
    val phoneVerificationId: String? = null,
    val phoneVerificationPurpose: PhoneVerificationPurpose = PhoneVerificationPurpose.SIGN_IN,
    val pendingPhoneNumber: String? = null,
    val pendingRestorePreview: CloudBackupRestorePreview? = null,
    val pendingRestoreBackupId: String? = null,
    val pendingRestorePassphrase: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class CloudAccountViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val entitlementService: EntitlementService,
    private val cloudBackupRepository: CloudBackupRepository,
    private val cloudSyncRepository: CloudSyncRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val opState = MutableStateFlow(CloudOpState())

    private val reactiveSnapshotFlow = combine(
        authRepository.authState,
        authRepository.pendingAccountTransition,
        preferencesRepository.preferencesFlow,
        cloudSyncRepository.observePendingOutboxCount(),
        cloudSyncRepository.observeConflicts(),
    ) { authState, pendingTransition, prefs, pendingCount, conflicts ->
        CloudReactiveSnapshot(
            authState = authState,
            pendingAccountTransition = pendingTransition,
            preferences = prefs,
            pendingCount = pendingCount,
            conflicts = conflicts,
        )
    }

    val uiState: StateFlow<CloudAccountUiState> = combine(
        reactiveSnapshotFlow,
        opState,
    ) { snapshot, op ->
        CloudAccountUiState(
            authState = snapshot.authState,
            pendingAccountTransition = snapshot.pendingAccountTransition,
            preferences = snapshot.preferences,
            pendingOutboxCount = snapshot.pendingCount,
            conflicts = snapshot.conflicts,
            backups = op.backups,
            isLoadingBackups = op.isLoadingBackups,
            isAuthBusy = op.isAuthBusy,
            isSyncing = op.isSyncing,
            isBackupBusy = op.isBackupBusy,
            showConsentDialog = op.showConsentDialog,
            pendingConsentAction = op.pendingConsentAction,
            showReauthDeleteDialog = op.showReauthDeleteDialog,
            phoneVerificationId = op.phoneVerificationId,
            phoneVerificationPurpose = op.phoneVerificationPurpose,
            pendingPhoneNumber = op.pendingPhoneNumber,
            pendingRestorePreview = op.pendingRestorePreview,
            pendingRestoreBackupId = op.pendingRestoreBackupId,
            pendingRestorePassphrase = op.pendingRestorePassphrase,
            statusMessage = op.statusMessage,
            errorMessage = op.errorMessage,
            timezoneId = clockProvider.timezoneId(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CloudAccountUiState(timezoneId = clockProvider.timezoneId()),
    )

    init {
        viewModelScope.launch {
            if (authRepository.currentUser() != null) {
                refreshBackups()
            }
        }
    }

    fun clearMessages() {
        opState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun reportError(message: String) {
        opState.update { it.copy(statusMessage = null, errorMessage = message) }
    }

    fun openConsentDialog(pendingAction: PendingConsentAction? = null) {
        opState.update {
            it.copy(
                showConsentDialog = true,
                pendingConsentAction = pendingAction,
                errorMessage = null,
            )
        }
    }

    fun dismissConsentDialog() {
        opState.update {
            it.copy(showConsentDialog = false, pendingConsentAction = null)
        }
    }

    fun acceptCloudConsent() {
        val pending = opState.value.pendingConsentAction
        viewModelScope.launch {
            preferencesRepository.acceptCloudConsent(clockProvider.nowEpochMs())
            opState.update {
                it.copy(
                    showConsentDialog = false,
                    pendingConsentAction = null,
                    statusMessage = "Cloud storage consent accepted.",
                    errorMessage = null,
                )
            }
            when (pending) {
                PendingConsentAction.ENABLE_SYNC -> setCloudSyncEnabled(true)
                PendingConsentAction.ENABLE_BACKUP -> setCloudBackupEnabled(true)
                PendingConsentAction.CREATE_BACKUP -> Unit
                null -> Unit
            }
        }
    }

    fun revokeCloudConsent() {
        viewModelScope.launch {
            cloudSyncRepository.setCloudSyncEnabled(false)
            preferencesRepository.revokeCloudConsent()
            opState.update {
                it.copy(
                    statusMessage = "Cloud consent revoked. Sync and cloud backups are disabled; all local records remain intact.",
                    errorMessage = null,
                )
            }
        }
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.signIn(email, password)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            statusMessage = "Signed in as ${res.data.email ?: res.data.displayName ?: "your account"}.",
                        )
                    }
                    refreshBackups()
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun signUp(email: String, password: String) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.signUp(email, password)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            statusMessage = "Account created for ${res.data.email ?: res.data.displayName ?: "your account"}.",
                        )
                    }
                    refreshBackups()
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.sendPasswordReset(email)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            statusMessage = "Password reset instructions sent if an account exists for that email.",
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val tokenRes = AuthCredentialHelper.fetchGoogleIdToken(activity)) {
                is AppResult.Success -> {
                    when (val res = authRepository.signInWithGoogleIdToken(tokenRes.data)) {
                        is AppResult.Success -> {
                            val label = res.data.email ?: res.data.displayName ?: "your Google account"
                            opState.update {
                                it.copy(
                                    isAuthBusy = false,
                                    statusMessage = if (res.data.isNewUser) {
                                        "Registered new account with Google ($label)."
                                    } else {
                                        "Signed in with Google ($label)."
                                    },
                                )
                            }
                            entitlementService.refreshEntitlement(forceTokenRefresh = true)
                            refreshBackups()
                        }
                        is AppResult.Failure -> {
                            opState.update {
                                it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                            }
                        }
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = tokenRes.error.userMessage)
                    }
                }
            }
        }
    }

    fun linkGoogleAccount(activity: Activity) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val tokenRes = AuthCredentialHelper.fetchGoogleIdToken(activity)) {
                is AppResult.Success -> {
                    when (val res = authRepository.linkGoogleIdToken(tokenRes.data)) {
                        is AppResult.Success -> {
                            opState.update {
                                it.copy(
                                    isAuthBusy = false,
                                    statusMessage = "Google account linked successfully.",
                                )
                            }
                        }
                        is AppResult.Failure -> {
                            opState.update {
                                it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                            }
                        }
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = tokenRes.error.userMessage)
                    }
                }
            }
        }
    }

    fun signInWithApple(activity: Activity) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.signInWithApple(activity)) {
                is AppResult.Success -> {
                    val label = res.data.email ?: res.data.displayName ?: "your Apple account"
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            statusMessage = if (res.data.isNewUser) {
                                "Registered new account with Apple ($label)."
                            } else {
                                "Signed in with Apple ($label)."
                            },
                        )
                    }
                    entitlementService.refreshEntitlement(forceTokenRefresh = true)
                    refreshBackups()
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun linkAppleAccount(activity: Activity) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.linkAppleAccount(activity)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            statusMessage = "Apple account linked successfully.",
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun startPhoneVerification(
        activity: Activity,
        phoneNumber: String,
        purpose: PhoneVerificationPurpose,
    ) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            val linkToCurrent = purpose == PhoneVerificationPurpose.LINK
            when (val res = authRepository.startPhoneVerification(activity, phoneNumber, linkToCurrent)) {
                is AppResult.Success -> when (val outcome = res.data) {
                    is PhoneVerificationOutcome.CodeSent -> {
                        opState.update {
                            it.copy(
                                isAuthBusy = false,
                                phoneVerificationId = outcome.verificationId,
                                phoneVerificationPurpose = purpose,
                                pendingPhoneNumber = phoneNumber.trim(),
                                statusMessage = "Verification code sent to ${phoneNumber.trim()}.",
                            )
                        }
                    }
                    is PhoneVerificationOutcome.AutoVerifiedSignIn -> {
                        opState.update {
                            it.copy(
                                isAuthBusy = false,
                                phoneVerificationId = null,
                                pendingPhoneNumber = null,
                                statusMessage = if (linkToCurrent) {
                                    "Phone number verified and linked to your account."
                                } else {
                                    "Signed in with phone (${outcome.user.phoneNumber ?: "your phone number"})."
                                },
                            )
                        }
                        if (!linkToCurrent) {
                            entitlementService.refreshEntitlement(forceTokenRefresh = true)
                            refreshBackups()
                        }
                    }
                    is PhoneVerificationOutcome.AutoVerifiedCredential -> {
                        opState.update {
                            it.copy(
                                isAuthBusy = false,
                                statusMessage = "Phone verification ready.",
                            )
                        }
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun submitPhoneOtpCode(smsCode: String) {
        val verificationId = opState.value.phoneVerificationId ?: return
        val purpose = opState.value.phoneVerificationPurpose
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (purpose) {
                PhoneVerificationPurpose.SIGN_IN -> {
                    when (val res = authRepository.verifyPhoneCodeAndSignIn(verificationId, smsCode)) {
                        is AppResult.Success -> {
                            opState.update {
                                it.copy(
                                    isAuthBusy = false,
                                    phoneVerificationId = null,
                                    pendingPhoneNumber = null,
                                    statusMessage = "Signed in with phone (${res.data.phoneNumber ?: "your phone number"}).",
                                )
                            }
                            entitlementService.refreshEntitlement(forceTokenRefresh = true)
                            refreshBackups()
                        }
                        is AppResult.Failure -> {
                            opState.update { it.copy(isAuthBusy = false, errorMessage = res.error.userMessage) }
                        }
                    }
                }
                PhoneVerificationPurpose.LINK -> {
                    when (val res = authRepository.linkPhoneCode(verificationId, smsCode)) {
                        is AppResult.Success -> {
                            opState.update {
                                it.copy(
                                    isAuthBusy = false,
                                    phoneVerificationId = null,
                                    pendingPhoneNumber = null,
                                    statusMessage = "Phone number linked successfully.",
                                )
                            }
                        }
                        is AppResult.Failure -> {
                            opState.update { it.copy(isAuthBusy = false, errorMessage = res.error.userMessage) }
                        }
                    }
                }
                PhoneVerificationPurpose.REAUTH_DELETE -> {
                    when (val res = authRepository.reauthenticateWithPhoneAndDeleteAccount(verificationId, smsCode)) {
                        is AppResult.Success -> {
                            opState.update {
                                it.copy(
                                    isAuthBusy = false,
                                    phoneVerificationId = null,
                                    pendingPhoneNumber = null,
                                    showReauthDeleteDialog = false,
                                    backups = emptyList(),
                                    pendingRestorePreview = null,
                                    pendingRestoreBackupId = null,
                                    pendingRestorePassphrase = null,
                                    statusMessage = "Cloud account deleted. All local data on this device was preserved.",
                                )
                            }
                        }
                        is AppResult.Failure -> {
                            opState.update { it.copy(isAuthBusy = false, errorMessage = res.error.userMessage) }
                        }
                    }
                }
            }
        }
    }

    fun cancelPhoneVerification() {
        opState.update {
            it.copy(
                phoneVerificationId = null,
                pendingPhoneNumber = null,
            )
        }
    }

    fun unlinkProvider(providerId: String) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.unlinkProvider(providerId)) {
                is AppResult.Success -> {
                    val label = AuthProviderType.fromProviderId(providerId)?.displayLabel ?: providerId
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            statusMessage = "$label unlinked from your account.",
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update { it.copy(isAuthBusy = false, errorMessage = res.error.userMessage) }
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.signOut()) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            backups = emptyList(),
                            phoneVerificationId = null,
                            pendingPhoneNumber = null,
                            pendingRestorePreview = null,
                            pendingRestoreBackupId = null,
                            pendingRestorePassphrase = null,
                            statusMessage = "Signed out. All local financial records and goals remain safely on this device.",
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun confirmKeepLocalData() {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.confirmKeepLocalDataForSignedInAccount()) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            statusMessage = "Local guest records kept with this account. Enable Cloud Sync whenever you're ready.",
                        )
                    }
                    entitlementService.refreshEntitlement(forceTokenRefresh = true)
                    refreshBackups()
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun confirmSwitchToCleanLedger() {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.confirmSwitchToCleanAccountLedger()) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            backups = emptyList(),
                            pendingRestorePreview = null,
                            pendingRestoreBackupId = null,
                            pendingRestorePassphrase = null,
                            statusMessage = "Cleared previous device records and switched cleanly to this account.",
                        )
                    }
                    entitlementService.refreshEntitlement(forceTokenRefresh = true)
                    refreshBackups()
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun cancelSwitchAndSignOut() {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.cancelAccountSwitchAndSignOut()) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            backups = emptyList(),
                            pendingRestorePreview = null,
                            pendingRestoreBackupId = null,
                            pendingRestorePassphrase = null,
                            statusMessage = "Account switch cancelled. Your existing local records remain untouched.",
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.deleteAccount()) {
                is AppResult.Success -> when (res.data) {
                    AccountDeletionGatewayResult.Deleted -> {
                        opState.update {
                            it.copy(
                                isAuthBusy = false,
                                backups = emptyList(),
                                pendingRestorePreview = null,
                                pendingRestoreBackupId = null,
                                pendingRestorePassphrase = null,
                                showReauthDeleteDialog = false,
                                statusMessage = "Cloud account deleted. All local data on this device was preserved.",
                            )
                        }
                    }
                    AccountDeletionGatewayResult.RecentLoginRequired -> {
                        opState.update {
                            it.copy(
                                isAuthBusy = false,
                                showReauthDeleteDialog = true,
                            )
                        }
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun reauthenticateAndDeleteAccount(email: String, password: String) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.reauthenticateAndDeleteAccount(email, password)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            showReauthDeleteDialog = false,
                            backups = emptyList(),
                            pendingRestorePreview = null,
                            pendingRestoreBackupId = null,
                            pendingRestorePassphrase = null,
                            statusMessage = "Cloud account deleted. All local data on this device was preserved.",
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isAuthBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun reauthenticateWithGoogleAndDeleteAccount(activity: Activity) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val tokenRes = AuthCredentialHelper.fetchGoogleIdToken(activity)) {
                is AppResult.Success -> {
                    when (val res = authRepository.reauthenticateWithGoogleAndDeleteAccount(tokenRes.data)) {
                        is AppResult.Success -> {
                            opState.update {
                                it.copy(
                                    isAuthBusy = false,
                                    showReauthDeleteDialog = false,
                                    backups = emptyList(),
                                    pendingRestorePreview = null,
                                    pendingRestoreBackupId = null,
                                    pendingRestorePassphrase = null,
                                    statusMessage = "Cloud account deleted. All local data on this device was preserved.",
                                )
                            }
                        }
                        is AppResult.Failure -> {
                            opState.update { it.copy(isAuthBusy = false, errorMessage = res.error.userMessage) }
                        }
                    }
                }
                is AppResult.Failure -> {
                    opState.update { it.copy(isAuthBusy = false, errorMessage = tokenRes.error.userMessage) }
                }
            }
        }
    }

    fun reauthenticateWithAppleAndDeleteAccount(activity: Activity) {
        viewModelScope.launch {
            opState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = authRepository.reauthenticateWithAppleAndDeleteAccount(activity)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isAuthBusy = false,
                            showReauthDeleteDialog = false,
                            backups = emptyList(),
                            pendingRestorePreview = null,
                            pendingRestoreBackupId = null,
                            pendingRestorePassphrase = null,
                            statusMessage = "Cloud account deleted. All local data on this device was preserved.",
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update { it.copy(isAuthBusy = false, errorMessage = res.error.userMessage) }
                }
            }
        }
    }

    fun dismissReauthDeleteDialog() {
        opState.update { it.copy(showReauthDeleteDialog = false) }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        val state = uiState.value
        if (enabled && !state.preferences.cloudConsentAccepted) {
            openConsentDialog(PendingConsentAction.ENABLE_SYNC)
            return
        }
        viewModelScope.launch {
            opState.update { it.copy(statusMessage = null, errorMessage = null) }
            when (val res = cloudSyncRepository.setCloudSyncEnabled(enabled)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            statusMessage = if (enabled) {
                                "Offline-first cloud sync enabled."
                            } else {
                                "Cloud sync paused. Local records remain unaffected."
                            },
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update { it.copy(errorMessage = res.error.userMessage) }
                }
            }
        }
    }

    fun setCloudBackupEnabled(enabled: Boolean) {
        val state = uiState.value
        if (enabled && !state.preferences.cloudConsentAccepted) {
            openConsentDialog(PendingConsentAction.ENABLE_BACKUP)
            return
        }
        viewModelScope.launch {
            preferencesRepository.setCloudBackupEnabled(enabled)
            opState.update {
                it.copy(
                    statusMessage = if (enabled) {
                        "Encrypted cloud backups enabled."
                    } else {
                        "Encrypted cloud backups turned off."
                    },
                    errorMessage = null,
                )
            }
        }
    }

    fun syncNow() {
        if (opState.value.isSyncing) return
        viewModelScope.launch {
            opState.update { it.copy(isSyncing = true, statusMessage = null, errorMessage = null) }
            when (val res = cloudSyncRepository.syncNow()) {
                is AppResult.Success -> {
                    val r = res.data
                    val msg = if (r.skippedReason != null) {
                        "Sync skipped: ${r.skippedReason}"
                    } else {
                        "Sync finished: ${r.pushedCount} pushed, ${r.pulledCount} pulled" +
                            (if (r.conflictCount > 0) ", ${r.conflictCount} conflict(s)" else "") +
                            (if (r.failedCount > 0) ", ${r.failedCount} pending retry" else "")
                    }
                    opState.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = msg,
                            errorMessage = if (r.failedCount > 0) "Some records could not sync yet and are queued for retry." else null,
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isSyncing = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun resolveConflict(conflictId: String, choice: ConflictResolutionChoice) {
        viewModelScope.launch {
            opState.update { it.copy(isSyncing = true, statusMessage = null, errorMessage = null) }
            when (val res = cloudSyncRepository.resolveConflict(conflictId, choice)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = if (choice == ConflictResolutionChoice.KEEP_LOCAL) {
                                "Kept local record and queued cloud update."
                            } else {
                                "Applied cloud record locally."
                            },
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isSyncing = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun refreshBackups() {
        if (authRepository.currentUser() == null) return
        viewModelScope.launch {
            opState.update { it.copy(isLoadingBackups = true) }
            when (val res = cloudBackupRepository.listCloudBackups()) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(isLoadingBackups = false, backups = res.data)
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isLoadingBackups = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun createEncryptedBackup(passphrase: String, confirmPassphrase: String) {
        val state = uiState.value
        if (!state.preferences.cloudConsentAccepted) {
            openConsentDialog(PendingConsentAction.CREATE_BACKUP)
            return
        }
        if (passphrase.length < BackupCryptoManager.MIN_PASSPHRASE_LENGTH) {
            opState.update {
                it.copy(errorMessage = "Backup passphrase must be at least ${BackupCryptoManager.MIN_PASSPHRASE_LENGTH} characters.")
            }
            return
        }
        if (passphrase != confirmPassphrase) {
            opState.update { it.copy(errorMessage = "Backup passphrases do not match.") }
            return
        }
        viewModelScope.launch {
            opState.update { it.copy(isBackupBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = cloudBackupRepository.createEncryptedBackup(passphrase)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isBackupBusy = false,
                            statusMessage = "Encrypted cloud backup created (${res.data.txnCount} transactions, ${res.data.goalCount} goals).",
                        )
                    }
                    refreshBackups()
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isBackupBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun inspectCloudBackupForRestore(backupId: String, passphrase: String) {
        if (passphrase.isBlank()) {
            opState.update { it.copy(errorMessage = "Enter your backup passphrase to decrypt.") }
            return
        }
        viewModelScope.launch {
            opState.update { it.copy(isBackupBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = cloudBackupRepository.inspectCloudBackup(backupId, passphrase)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isBackupBusy = false,
                            pendingRestorePreview = res.data,
                            pendingRestoreBackupId = backupId,
                            pendingRestorePassphrase = passphrase,
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isBackupBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun confirmRestoreCloudBackup() {
        val backupId = opState.value.pendingRestoreBackupId ?: return
        val passphrase = opState.value.pendingRestorePassphrase ?: return
        viewModelScope.launch {
            opState.update { it.copy(isBackupBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = cloudBackupRepository.restoreCloudBackup(backupId, passphrase)) {
                is AppResult.Success -> {
                    val p = res.data.preview
                    opState.update {
                        it.copy(
                            isBackupBusy = false,
                            pendingRestorePreview = null,
                            pendingRestoreBackupId = null,
                            pendingRestorePassphrase = null,
                            statusMessage = "Restored ${p.transactionCount} transactions and ${p.goalCount} goals from encrypted cloud backup.",
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(
                            isBackupBusy = false,
                            pendingRestorePreview = null,
                            pendingRestoreBackupId = null,
                            pendingRestorePassphrase = null,
                            errorMessage = res.error.userMessage,
                        )
                    }
                }
            }
        }
    }

    fun dismissRestorePreview() {
        opState.update {
            it.copy(
                pendingRestorePreview = null,
                pendingRestoreBackupId = null,
                pendingRestorePassphrase = null,
            )
        }
    }

    fun deleteCloudBackup(backupId: String) {
        viewModelScope.launch {
            opState.update { it.copy(isBackupBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = cloudBackupRepository.deleteCloudBackup(backupId)) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isBackupBusy = false,
                            statusMessage = "Cloud backup deleted.",
                        )
                    }
                    refreshBackups()
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isBackupBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }

    fun deleteAllCloudBackups() {
        viewModelScope.launch {
            opState.update { it.copy(isBackupBusy = true, statusMessage = null, errorMessage = null) }
            when (val res = cloudBackupRepository.deleteAllCloudBackups()) {
                is AppResult.Success -> {
                    opState.update {
                        it.copy(
                            isBackupBusy = false,
                            backups = emptyList(),
                            statusMessage = "All cloud backups deleted from Firestore.",
                        )
                    }
                }
                is AppResult.Failure -> {
                    opState.update {
                        it.copy(isBackupBusy = false, errorMessage = res.error.userMessage)
                    }
                }
            }
        }
    }
}
