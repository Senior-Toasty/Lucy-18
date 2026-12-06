package com.lucy.app.ui.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.AccountTransitionKind
import com.lucy.app.data.cloud.AuthEmailValidator
import com.lucy.app.data.cloud.AuthProviderType
import com.lucy.app.data.cloud.BackupCryptoManager
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudBackupRestorePreview
import com.lucy.app.data.cloud.CloudBackupSummary
import com.lucy.app.data.cloud.ConflictResolutionChoice
import com.lucy.app.data.cloud.PendingAccountTransition
import com.lucy.app.data.local.SyncConflictEntity
import com.lucy.app.ui.components.Lucy2
import com.lucy.app.ui.components.Lucy2Card
import com.lucy.app.ui.components.Lucy2Header
import com.lucy.app.ui.components.Lucy2PrimaryButton
import com.lucy.app.ui.components.Lucy2SecondaryButton
import com.lucy.app.ui.components.Lucy2SectionHeader
import com.lucy.app.ui.components.Lucy2StatusPill
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyFeedbackBanner
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyScreenHeader
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.lucyPillChipColors
import com.lucy.app.ui.components.lucyTonalFieldColors
import com.lucy.app.ui.feedback.LocalLucyFeedback
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.tabular

@Composable
fun CloudAccountScreen(
    viewModel: CloudAccountViewModel = hiltViewModel(),
    showHeader: Boolean = true,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    CloudAccountContent(
        state = state,
        showHeader = showHeader,
        onSignIn = viewModel::signIn,
        onSignUp = viewModel::signUp,
        onSendPasswordReset = viewModel::sendPasswordReset,
        onSignOut = viewModel::signOut,
        onDeleteAccount = viewModel::deleteAccount,
        onReauthDelete = viewModel::reauthenticateAndDeleteAccount,
        onDismissReauthDelete = viewModel::dismissReauthDeleteDialog,
        onOpenConsentDialog = { viewModel.openConsentDialog(null) },
        onAcceptConsent = viewModel::acceptCloudConsent,
        onDismissConsent = viewModel::dismissConsentDialog,
        onRevokeConsent = viewModel::revokeCloudConsent,
        onSetCloudSyncEnabled = viewModel::setCloudSyncEnabled,
        onSetCloudBackupEnabled = viewModel::setCloudBackupEnabled,
        onSyncNow = viewModel::syncNow,
        onResolveConflict = viewModel::resolveConflict,
        onCreateBackup = viewModel::createEncryptedBackup,
        onRefreshBackups = viewModel::refreshBackups,
        onInspectBackupForRestore = viewModel::inspectCloudBackupForRestore,
        onConfirmRestoreBackup = viewModel::confirmRestoreCloudBackup,
        onDismissRestorePreview = viewModel::dismissRestorePreview,
        onDeleteBackup = viewModel::deleteCloudBackup,
        onDeleteAllBackups = viewModel::deleteAllCloudBackups,
        onGoogleSignIn = {
            if (activity != null) {
                viewModel.signInWithGoogle(activity)
            } else {
                viewModel.reportError("Google Sign-In requires an active screen context.")
            }
        },
        onAppleSignIn = {
            if (activity != null) {
                viewModel.signInWithApple(activity)
            } else {
                viewModel.reportError("Apple Sign-In requires an active screen context.")
            }
        },
        onStartPhoneVerification = { phone, purpose ->
            if (activity != null) {
                viewModel.startPhoneVerification(activity, phone, purpose)
            } else {
                viewModel.reportError("Phone verification requires an active screen context.")
            }
        },
        onSubmitPhoneOtp = viewModel::submitPhoneOtpCode,
        onCancelPhoneVerification = viewModel::cancelPhoneVerification,
        onLinkGoogle = {
            if (activity != null) {
                viewModel.linkGoogleAccount(activity)
            } else {
                viewModel.reportError("Google account linking requires an active screen context.")
            }
        },
        onLinkApple = {
            if (activity != null) {
                viewModel.linkAppleAccount(activity)
            } else {
                viewModel.reportError("Apple account linking requires an active screen context.")
            }
        },
        onUnlinkProvider = viewModel::unlinkProvider,
        onReauthGoogleDelete = {
            if (activity != null) {
                viewModel.reauthenticateWithGoogleAndDeleteAccount(activity)
            } else {
                viewModel.reportError("Google re-authentication requires an active screen context.")
            }
        },
        onReauthAppleDelete = {
            if (activity != null) {
                viewModel.reauthenticateWithAppleAndDeleteAccount(activity)
            } else {
                viewModel.reportError("Apple re-authentication requires an active screen context.")
            }
        },
        onConfirmKeepLocalData = viewModel::confirmKeepLocalData,
        onConfirmSwitchCleanLedger = viewModel::confirmSwitchToCleanLedger,
        onCancelAccountSwitch = viewModel::cancelSwitchAndSignOut,
    )
}

@Composable
private fun CloudAccountHero(
    signedInUser: CloudAuthUser?,
    state: CloudAccountUiState,
    onSyncNow: () -> Unit,
    onGoogleSignIn: () -> Unit,
) {
    val lastSync = state.preferences.lastCloudSyncAtMs?.let {
        DateLabelFormatter.formatTimestamp(it, state.timezoneId)
    }
    Lucy2Card {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (signedInUser == null) Icons.Outlined.CloudOff else Icons.Outlined.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = signedInUser?.email
                        ?: signedInUser?.phoneNumber
                        ?: signedInUser?.displayName
                        ?: "Guest mode (local only)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (signedInUser == null) {
                        "Stored only on this Android device"
                    } else {
                        "Google account connected"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Lucy2StatusPill(
                text = if (signedInUser == null) "Guest" else "Active",
                containerColor = if (signedInUser == null) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = if (signedInUser == null) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (signedInUser == null) {
                "Offline-first guest mode — local device ledger stays primary. Link a Google account whenever you want an encrypted cloud backup across devices."
            } else if (lastSync != null) {
                "Last successful sync: $lastSync"
            } else {
                "Encrypted backup is ready. Sync when you want a fresh copy."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (signedInUser != null) {
                Lucy2PrimaryButton(
                    label = if (state.isSyncing) "Syncing…" else "Sync now",
                    onClick = onSyncNow,
                    enabled = !state.isSyncing,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Lucy2SecondaryButton(
                    label = "Link Google account",
                    onClick = onGoogleSignIn,
                    enabled = !state.isAuthBusy,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloudAccountContent(
    state: CloudAccountUiState,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String) -> Unit,
    onSendPasswordReset: (String) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onReauthDelete: (String, String) -> Unit,
    onDismissReauthDelete: () -> Unit,
    onOpenConsentDialog: () -> Unit,
    onAcceptConsent: () -> Unit,
    onDismissConsent: () -> Unit,
    onRevokeConsent: () -> Unit,
    onSetCloudSyncEnabled: (Boolean) -> Unit,
    onSetCloudBackupEnabled: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onResolveConflict: (String, ConflictResolutionChoice) -> Unit,
    onCreateBackup: (String, String) -> Unit,
    onRefreshBackups: () -> Unit,
    onInspectBackupForRestore: (String, String) -> Unit,
    onConfirmRestoreBackup: () -> Unit,
    onDismissRestorePreview: () -> Unit,
    onDeleteBackup: (String) -> Unit,
    onDeleteAllBackups: () -> Unit,
    onGoogleSignIn: () -> Unit = {},
    onAppleSignIn: () -> Unit = {},
    onStartPhoneVerification: (String, PhoneVerificationPurpose) -> Unit = { _, _ -> },
    onSubmitPhoneOtp: (String) -> Unit = {},
    onCancelPhoneVerification: () -> Unit = {},
    onLinkGoogle: () -> Unit = {},
    onLinkApple: () -> Unit = {},
    onUnlinkProvider: (String) -> Unit = {},
    onReauthGoogleDelete: () -> Unit = {},
    onReauthAppleDelete: () -> Unit = {},
    onConfirmKeepLocalData: () -> Unit = {},
    onConfirmSwitchCleanLedger: () -> Unit = {},
    onCancelAccountSwitch: () -> Unit = {},
    showHeader: Boolean = true,
) {
    val feedback = LocalLucyFeedback.current
    val semanticColors = LocalLucySemanticColors.current

    var isCreateAccountMode by rememberSaveable { mutableStateOf(false) }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var showPhoneAuthSection by rememberSaveable { mutableStateOf(false) }
    var showLinkPhoneDialog by rememberSaveable { mutableStateOf(false) }
    var showCreateBackupDialog by rememberSaveable { mutableStateOf(false) }
    var restorePromptBackupId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDeleteAccountDialog by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteAllBackupsDialog by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteSingleBackupId by rememberSaveable { mutableStateOf<String?>(null) }

    val signedInUser = (state.authState as? CloudAuthState.SignedIn)?.user

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("cloud_account_list"),
        contentPadding = PaddingValues(
            horizontal = LucyDimens.ScreenHorizontal,
            vertical = LucyDimens.ScreenVertical,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            val bodySubtitle = if (signedInUser != null) {
                "Encrypted backups & optional multi-device sync"
            } else {
                "Offline-first guest mode — local device ledger stays primary"
            }
            if (showHeader) {
                Lucy2Header(
                    title = "Account",
                    subtitle = "Cloud Account & Sync",
                )
            } else {
                Text(
                    text = bodySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            CloudAccountHero(
                signedInUser = signedInUser,
                state = state,
                onSyncNow = onSyncNow,
                onGoogleSignIn = onGoogleSignIn,
            )
        }

        if (!state.statusMessage.isNullOrBlank()) {
            item {
                LucyFeedbackBanner(
                    message = state.statusMessage,
                    isError = false,
                )
            }
        }

        if (!state.errorMessage.isNullOrBlank()) {
            item {
                LucyFeedbackBanner(
                    message = state.errorMessage,
                    isError = true,
                )
            }
        }

        val pendingTransition = state.pendingAccountTransition
        if (pendingTransition != null) {
            item {
                PendingAccountTransitionCard(
                    transition = pendingTransition,
                    isBusy = state.isAuthBusy,
                    onKeepLocalData = {
                        feedback.playTap()
                        onConfirmKeepLocalData()
                    },
                    onClearAndSwitch = {
                        feedback.playTap()
                        onConfirmSwitchCleanLedger()
                    },
                    onCancel = {
                        feedback.playTap()
                        onCancelAccountSwitch()
                    },
                )
            }
        }

        item {
            Lucy2Card(tonal = true) {
                Text(
                    text = "Recovering on a new phone",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Sign in with the same Google account during setup to restore your transactions, goals, and Lucy unlocks automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 1. Account Section
        item {
            Lucy2SectionHeader(title = "Cloud backup", subtitle = "Sign-in is optional")
        }

        item {
            if (signedInUser == null) {
                val trimmedEmail = AuthEmailValidator.normalize(emailInput)
                val emailError = if (trimmedEmail.isNotEmpty()) {
                    AuthEmailValidator.validationErrorOrNull(trimmedEmail)
                } else {
                    null
                }
                val isEmailValid = trimmedEmail.isNotEmpty() && emailError == null
                LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Guest mode (Local only)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "Lucy works 100% offline as a guest. Sign in or register below only if you want optional encrypted cloud backups or multi-device sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !isCreateAccountMode,
                                onClick = {
                                    feedback.playTap()
                                    isCreateAccountMode = false
                                },
                                shape = CircleShape,
                                colors = lucyPillChipColors(),
                                border = null,
                                label = { Text("Sign In") },
                                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            )
                            FilterChip(
                                selected = isCreateAccountMode,
                                onClick = {
                                    feedback.playTap()
                                    isCreateAccountMode = true
                                },
                                shape = CircleShape,
                                colors = lucyPillChipColors(),
                                border = null,
                                label = { Text("Create Account") },
                                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            )
                        }

                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text("Email address") },
                            isError = emailError != null,
                            supportingText = {
                                when {
                                    emailError != null -> Text(
                                        text = emailError,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    isEmailValid -> Text(
                                        text = "Valid email format",
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                            singleLine = true,
                            enabled = !state.isAuthBusy,
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            colors = lucyTonalFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cloud_email_input"),
                        )
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("Password") },
                            supportingText = {
                                if (isCreateAccountMode) {
                                    Text("At least 8 characters")
                                }
                            },
                            singleLine = true,
                            enabled = !state.isAuthBusy,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            colors = lucyTonalFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cloud_password_input"),
                        )

                        Button(
                            onClick = {
                                feedback.playTap()
                                if (isCreateAccountMode) {
                                    onSignUp(trimmedEmail, passwordInput)
                                } else {
                                    onSignIn(trimmedEmail, passwordInput)
                                }
                            },
                            enabled = !state.isAuthBusy && emailError == null && trimmedEmail.isNotEmpty() && passwordInput.isNotEmpty(),
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("cloud_auth_submit_button"),
                        ) {
                            if (state.isAuthBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(if (isCreateAccountMode) "Create Account" else "Sign In")
                            }
                        }

                        if (!isCreateAccountMode) {
                            TextButton(
                                onClick = {
                                    feedback.playTap()
                                    onSendPasswordReset(trimmedEmail)
                                },
                                enabled = !state.isAuthBusy,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Forgot Password?")
                            }
                        }

                        LucyHairlineDivider()

                        Text(
                            text = "Or continue with a connected provider (signs in or creates an account)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    onGoogleSignIn()
                                },
                                enabled = !state.isAuthBusy,
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .testTag("cloud_google_button"),
                            ) {
                                Text("Google")
                            }
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    onAppleSignIn()
                                },
                                enabled = !state.isAuthBusy,
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Apple")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                feedback.playTap()
                                showPhoneAuthSection = !showPhoneAuthSection
                            },
                            enabled = !state.isAuthBusy,
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Phone,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (showPhoneAuthSection) "Hide Phone Sign-In" else "Sign in with Phone (SMS)",
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }

                        if (showPhoneAuthSection) {
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = { phoneInput = it },
                                label = { Text("Phone number (E.164, e.g. +14155552671)") },
                                singleLine = true,
                                enabled = !state.isAuthBusy,
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                colors = lucyTonalFieldColors(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    feedback.playTap()
                                    onStartPhoneVerification(phoneInput, PhoneVerificationPurpose.SIGN_IN)
                                },
                                enabled = !state.isAuthBusy && phoneInput.isNotBlank(),
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Send Verification Code")
                            }
                        }
                    }
                }
            } else {
                LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDone,
                                contentDescription = null,
                                tint = semanticColors.income,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "Connected account",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                val signedInEmail = signedInUser.email
                                if (!signedInEmail.isNullOrBlank()) {
                                    val validEmail = AuthEmailValidator.isValid(signedInEmail)
                                    LucyStatusTag(
                                        text = if (validEmail) "Valid email format" else "Invalid email format",
                                        containerColor = if (validEmail) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.errorContainer
                                        },
                                        contentColor = if (validEmail) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        },
                                    )
                                }
                                Text(
                                    text = if (state.pendingAccountTransition != null) {
                                        "Account status: Signed in · Action required above"
                                    } else {
                                        "Account status: Signed in · Local ledger stays primary"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (signedInUser.providerIds.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                signedInUser.providerIds.forEach { pid ->
                                    val label = AuthProviderType.fromProviderId(pid)?.displayLabel ?: pid
                                    AssistChip(
                                        onClick = {
                                            if (signedInUser.providerIds.size > 1 && !state.isAuthBusy) {
                                                feedback.playTap()
                                                onUnlinkProvider(pid)
                                            }
                                        },
                                        shape = CircleShape,
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = LocalLucyTonalColors.current.containerLow,
                                        ),
                                        border = null,
                                        label = {
                                            Text(
                                                if (signedInUser.providerIds.size > 1) {
                                                    "$label (Tap to unlink)"
                                                } else {
                                                    label
                                                },
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Link,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (AuthProviderType.GOOGLE.providerId !in signedInUser.providerIds) {
                                OutlinedButton(
                                    onClick = {
                                        feedback.playTap()
                                        onLinkGoogle()
                                    },
                                    enabled = !state.isAuthBusy,
                                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                ) {
                                    Text("Link Google")
                                }
                            }
                            if (AuthProviderType.APPLE.providerId !in signedInUser.providerIds) {
                                OutlinedButton(
                                    onClick = {
                                        feedback.playTap()
                                        onLinkApple()
                                    },
                                    enabled = !state.isAuthBusy,
                                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                ) {
                                    Text("Link Apple")
                                }
                            }
                            if (AuthProviderType.PHONE.providerId !in signedInUser.providerIds) {
                                OutlinedButton(
                                    onClick = {
                                        feedback.playTap()
                                        showLinkPhoneDialog = true
                                    },
                                    enabled = !state.isAuthBusy,
                                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                ) {
                                    Text("Link Phone")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    onSignOut()
                                },
                                enabled = !state.isAuthBusy,
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Sign Out")
                            }
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    confirmDeleteAccountDialog = true
                                },
                                enabled = !state.isAuthBusy,
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Delete Account")
                            }
                        }
                    }
                }
            }
        }

        // 2. Consent & Privacy Card
        item {
            LucySectionHeader(title = "Cloud Consent & Privacy")
        }

        item {
            LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val consentAccepted = state.preferences.cloudConsentAccepted
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (consentAccepted) "Consent accepted" else "Consent required before cloud upload",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        LucyStatusTag(
                            text = if (consentAccepted) "Active" else "Pending",
                            containerColor = if (consentAccepted) {
                                semanticColors.income.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (consentAccepted) {
                                semanticColors.income
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Text(
                        text = if (consentAccepted && state.preferences.cloudConsentTimestampMs != null) {
                            "Accepted ${DateLabelFormatter.formatTimestamp(state.preferences.cloudConsentTimestampMs, state.timezoneId)} (v${state.preferences.cloudConsentVersion})"
                        } else {
                            "Lucy will never upload financial data without your explicit permission."
                        },
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                feedback.playTap()
                                onOpenConsentDialog()
                            },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            Text(if (consentAccepted) "Review Consent" else "Review & Accept")
                        }
                        if (consentAccepted) {
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    onRevokeConsent()
                                },
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Revoke")
                            }
                        }
                    }
                }
            }
        }

        // 3. Offline-First Sync Section (available when signed in)
        if (signedInUser != null) {
            item {
                LucySectionHeader(title = "Offline-First Synchronisation")
            }

            item {
                LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val syncBlockedByTransition = state.pendingAccountTransition != null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clickable(enabled = !syncBlockedByTransition) {
                                    feedback.playTap()
                                    onSetCloudSyncEnabled(!state.preferences.cloudSyncEnabled)
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                            ) {
                                Text(
                                    text = "Enable Cloud Sync",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (syncBlockedByTransition) {
                                        "Confirm how to handle existing device records above before enabling sync"
                                    } else {
                                        "Sync ledger, goals, milestones, and rewards when online"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.preferences.cloudSyncEnabled,
                                enabled = !syncBlockedByTransition,
                                onCheckedChange = {
                                    feedback.playTap()
                                    onSetCloudSyncEnabled(it)
                                },
                            )
                        }

                        val lastSyncText = state.preferences.lastCloudSyncAtMs?.let {
                            DateLabelFormatter.formatTimestamp(it, state.timezoneId)
                        } ?: "Never"

                        LucyHairlineDivider()

                        Text(
                            text = "Last sync: $lastSyncText · Status: ${state.preferences.lastCloudSyncStatus ?: "Idle"}",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Pending local changes: ${state.pendingOutboxCount}",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!state.preferences.lastCloudSyncError.isNullOrBlank()) {
                            LucyFeedbackBanner(
                                message = "Last error: ${state.preferences.lastCloudSyncError}",
                                isError = true,
                            )
                        }

                        Button(
                            onClick = {
                                feedback.playTap()
                                onSyncNow()
                            },
                            enabled = !state.isSyncing &&
                                !syncBlockedByTransition &&
                                state.preferences.cloudSyncEnabled &&
                                state.preferences.cloudConsentAccepted,
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(
                                    text = if (state.pendingOutboxCount > 0) {
                                        "Sync / Retry Now (${state.pendingOutboxCount})"
                                    } else {
                                        "Sync Now"
                                    },
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                )
                            }
                        }
                    }
                }
            }

            if (state.conflicts.isNotEmpty()) {
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SyncProblem,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = "Sync Conflicts (${state.conflicts.size})",
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                item {
                    LucyGroupedSection(
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                    ) {
                        state.conflicts.forEachIndexed { index, conflict ->
                            SyncConflictRow(
                                conflict = conflict,
                                timezoneId = state.timezoneId,
                                isBusy = state.isSyncing,
                                onKeepLocal = {
                                    feedback.playTap()
                                    onResolveConflict(conflict.id, ConflictResolutionChoice.KEEP_LOCAL)
                                },
                                onUseCloud = {
                                    feedback.playTap()
                                    onResolveConflict(conflict.id, ConflictResolutionChoice.USE_CLOUD)
                                },
                            )
                            if (index < state.conflicts.lastIndex) {
                                LucyHairlineDivider(insetStart = 14.dp)
                            }
                        }
                    }
                }
            }

            // 4. Encrypted Cloud Backups Section
            item {
                Lucy2SectionHeader(title = "Encrypted cloud backups", subtitle = "Passphrase-protected snapshots")
            }

            item {
                LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clickable {
                                    feedback.playTap()
                                    onSetCloudBackupEnabled(!state.preferences.cloudBackupEnabled)
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                            ) {
                                Text(
                                    text = "Cloud Backup Enabled",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "AES-256-GCM encrypted snapshots protected by your passphrase",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.preferences.cloudBackupEnabled,
                                onCheckedChange = {
                                    feedback.playTap()
                                    onSetCloudBackupEnabled(it)
                                },
                            )
                        }

                        val lastBackupText = state.preferences.lastCloudBackupAtMs?.let {
                            DateLabelFormatter.formatTimestamp(it, state.timezoneId)
                        } ?: "Never"
                        Text(
                            text = "Last cloud backup: $lastBackupText",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Button(
                            onClick = {
                                feedback.playTap()
                                if (!state.preferences.cloudConsentAccepted) {
                                    onOpenConsentDialog()
                                } else {
                                    showCreateBackupDialog = true
                                }
                            },
                            enabled = !state.isBackupBusy,
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (state.isBackupBusy) "Working…" else "Create Encrypted Backup",
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    feedback.playTap()
                                    onRefreshBackups()
                                },
                                enabled = !state.isLoadingBackups && !state.isBackupBusy,
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text("Refresh List", modifier = Modifier.padding(start = 4.dp))
                            }
                            if (state.backups.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        feedback.playTap()
                                        confirmDeleteAllBackupsDialog = true
                                    },
                                    enabled = !state.isBackupBusy,
                                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                ) {
                                    Text("Delete All")
                                }
                            }
                        }
                    }
                }
            }

            if (state.isLoadingBackups) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            } else if (state.backups.isEmpty()) {
                item {
                    LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "No encrypted cloud backups stored yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                item {
                    LucyGroupedSection {
                        state.backups.forEachIndexed { index, backup ->
                            CloudBackupSummaryRow(
                                backup = backup,
                                timezoneId = state.timezoneId,
                                isBusy = state.isBackupBusy,
                                onRestore = {
                                    feedback.playTap()
                                    restorePromptBackupId = backup.backupId
                                },
                                onDelete = {
                                    feedback.playTap()
                                    confirmDeleteSingleBackupId = backup.backupId
                                },
                            )
                            if (index < state.backups.lastIndex) {
                                LucyHairlineDivider(insetStart = 14.dp)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (state.showConsentDialog) {
        CloudConsentDialog(
            alreadyAccepted = state.preferences.cloudConsentAccepted,
            onAccept = {
                feedback.playSuccess()
                onAcceptConsent()
            },
            onDismiss = onDismissConsent,
        )
    }

    if (showCreateBackupDialog) {
        CreateEncryptedBackupDialog(
            isBusy = state.isBackupBusy,
            onConfirm = { pass, confirm ->
                showCreateBackupDialog = false
                onCreateBackup(pass, confirm)
            },
            onDismiss = { showCreateBackupDialog = false },
        )
    }

    val targetRestoreId = restorePromptBackupId
    if (targetRestoreId != null) {
        EnterPassphraseRestoreDialog(
            isBusy = state.isBackupBusy,
            onDecryptPreview = { passphrase ->
                restorePromptBackupId = null
                onInspectBackupForRestore(targetRestoreId, passphrase)
            },
            onDismiss = { restorePromptBackupId = null },
        )
    }

    val restorePreview = state.pendingRestorePreview
    if (restorePreview != null) {
        CloudBackupRestoreConfirmationDialog(
            preview = restorePreview,
            timezoneId = state.timezoneId,
            isBusy = state.isBackupBusy,
            onConfirm = {
                feedback.playSuccess()
                onConfirmRestoreBackup()
            },
            onDismiss = onDismissRestorePreview,
        )
    }

    if (confirmDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAccountDialog = false },
            title = { Text("Delete cloud account?") },
            text = {
                Text("This permanently removes your Firebase sign-in account. All local transactions, goals, milestones, and rewards on this device will remain untouched.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Delete Account")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDeleteAccountDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (state.showReauthDeleteDialog) {
        MultiProviderReauthDeleteDialog(
            providerIds = signedInUser?.providerIds.orEmpty(),
            defaultEmail = signedInUser?.email ?: emailInput,
            defaultPhone = signedInUser?.phoneNumber ?: phoneInput,
            isBusy = state.isAuthBusy,
            onConfirmPassword = onReauthDelete,
            onReauthGoogle = onReauthGoogleDelete,
            onReauthApple = onReauthAppleDelete,
            onStartPhoneReauth = { phone ->
                onStartPhoneVerification(phone, PhoneVerificationPurpose.REAUTH_DELETE)
            },
            onDismiss = onDismissReauthDelete,
        )
    }

    if (showLinkPhoneDialog) {
        LinkPhoneNumberDialog(
            isBusy = state.isAuthBusy,
            onSendCode = { phone ->
                showLinkPhoneDialog = false
                onStartPhoneVerification(phone, PhoneVerificationPurpose.LINK)
            },
            onDismiss = { showLinkPhoneDialog = false },
        )
    }

    if (state.phoneVerificationId != null) {
        PhoneOtpVerificationDialog(
            phoneNumber = state.pendingPhoneNumber ?: "your phone",
            isBusy = state.isAuthBusy,
            onSubmitCode = onSubmitPhoneOtp,
            onDismiss = onCancelPhoneVerification,
        )
    }

    if (confirmDeleteAllBackupsDialog) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAllBackupsDialog = false },
            title = { Text("Delete all cloud backups?") },
            text = {
                Text("This removes all encrypted cloud backups from Firestore. Your local records on this device will not be affected.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteAllBackupsDialog = false
                        onDeleteAllBackups()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDeleteAllBackupsDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    val singleDeleteId = confirmDeleteSingleBackupId
    if (singleDeleteId != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteSingleBackupId = null },
            title = { Text("Delete cloud backup?") },
            text = { Text("Remove this encrypted backup snapshot from Firestore? Local data remains unchanged.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteSingleBackupId = null
                        onDeleteBackup(singleDeleteId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDeleteSingleBackupId = null },
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun PendingAccountTransitionCard(
    transition: PendingAccountTransition,
    isBusy: Boolean,
    onKeepLocalData: () -> Unit,
    onClearAndSwitch: () -> Unit,
    onCancel: () -> Unit,
) {
    val isGuestImportPrompt =
        transition.kind == AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN
    val targetLabel = transition.targetEmail ?: "the signed-in account"
    LucyHeroSurface(
        accentColor = MaterialTheme.colorScheme.secondary,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.testTag("cloud_account_transition_card"),
    ) {
        Text(
            text = if (isGuestImportPrompt) {
                "Guest data found on this device"
            } else {
                "Different account detected on this device"
            },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Text(
            text = if (isGuestImportPrompt) {
                "You have local guest records (${transition.localTransactionCount} transactions, ${transition.localGoalCount} goals). Choose whether to keep them with $targetLabel or clear them before syncing."
            } else {
                "Local records on this device belong to a previous account (${transition.localTransactionCount} transactions, ${transition.localGoalCount} goals). Sync is paused to prevent mixing accounts."
            },
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        if (isGuestImportPrompt) {
            Button(
                onClick = onKeepLocalData,
                enabled = !isBusy,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                    .testTag("cloud_transition_keep_local_button"),
            ) {
                Text("Keep Guest Data in This Account")
            }
        }
        OutlinedButton(
            onClick = onClearAndSwitch,
            enabled = !isBusy,
            shape = RoundedCornerShape(LucyDimens.InputRadius),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                .testTag("cloud_transition_clear_local_button"),
        ) {
            Text(
                if (isGuestImportPrompt) {
                    "Clear Guest Data & Start Fresh"
                } else {
                    "Clear Previous Cache & Switch"
                },
            )
        }
        TextButton(
            onClick = onCancel,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                .testTag("cloud_transition_cancel_button"),
        ) {
            Text(
                if (isGuestImportPrompt) {
                    "Cancel & Stay in Guest Mode"
                } else {
                    "Cancel Switch & Sign Out"
                },
            )
        }
    }
}

@Composable
private fun SyncConflictRow(
    conflict: SyncConflictEntity,
    timezoneId: String,
    isBusy: Boolean,
    onKeepLocal: () -> Unit,
    onUseCloud: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = conflict.displayLabel,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = conflict.reason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            text = "Local updated: ${DateLabelFormatter.formatTimestamp(conflict.localUpdatedAtMs, timezoneId)}",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Cloud updated: ${DateLabelFormatter.formatTimestamp(conflict.remoteUpdatedAtMs, timezoneId)} (v${conflict.remoteVersion})",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onKeepLocal,
                enabled = !isBusy,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Keep Local")
            }
            OutlinedButton(
                onClick = onUseCloud,
                enabled = !isBusy,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Use Cloud")
            }
        }
    }
}

@Composable
private fun CloudBackupSummaryRow(
    backup: CloudBackupSummary,
    timezoneId: String,
    isBusy: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = DateLabelFormatter.formatTimestamp(backup.createdAtMs, timezoneId),
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${backup.txnCount} txns · ${backup.goalCount} goals · ${(backup.ciphertextSizeBytes + 1023) / 1024} KB",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "AES-256-GCM · v${backup.schemaVersion}",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row {
            IconButton(
                onClick = onRestore,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(
                    minWidth = LucyDimens.MinTouchTarget,
                    minHeight = LucyDimens.MinTouchTarget,
                ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Restore,
                    contentDescription = "Restore cloud backup",
                )
            }
            IconButton(
                onClick = onDelete,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(
                    minWidth = LucyDimens.MinTouchTarget,
                    minHeight = LucyDimens.MinTouchTarget,
                ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete cloud backup",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
fun CloudConsentDialog(
    alreadyAccepted: Boolean,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cloud Storage & Privacy Consent") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Cloud features in Lucy are completely optional. Your device database always remains your primary source of truth.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "• Cloud backups are encrypted on your device using AES-256-GCM with a passphrase only you know before upload.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "• Cloud sync stores your ledger, goals, milestones, and rewards under your private Firebase account (`users/{uid}`).",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "• Signing out, revoking consent, or deleting your cloud account never deletes your local records.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text(if (alreadyAccepted) "Keep Accepted" else "Accept & Continue")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun CreateEncryptedBackupDialog(
    isBusy: Boolean,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Create Encrypted Cloud Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Your passphrase derives an AES-256 encryption key via PBKDF2. Lucy cannot recover a forgotten passphrase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = {
                        passphrase = it
                        localError = null
                    },
                    label = { Text("Passphrase (min ${BackupCryptoManager.MIN_PASSPHRASE_LENGTH} chars)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    colors = lucyTonalFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPassphrase,
                    onValueChange = {
                        confirmPassphrase = it
                        localError = null
                    },
                    label = { Text("Confirm passphrase") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    colors = lucyTonalFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (localError != null) {
                    Text(
                        text = localError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        passphrase.length < BackupCryptoManager.MIN_PASSPHRASE_LENGTH -> {
                            localError = "Passphrase must be at least ${BackupCryptoManager.MIN_PASSPHRASE_LENGTH} characters."
                        }
                        passphrase != confirmPassphrase -> {
                            localError = "Passphrases do not match."
                        }
                        else -> onConfirm(passphrase, confirmPassphrase)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Encrypt & Upload")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun EnterPassphraseRestoreDialog(
    isBusy: Boolean,
    onDecryptPreview: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Decrypt Cloud Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter the passphrase used when creating this cloud backup.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup passphrase") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    colors = lucyTonalFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onDecryptPreview(passphrase) },
                enabled = !isBusy && passphrase.isNotBlank(),
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Decrypt & Preview")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun CloudBackupRestoreConfirmationDialog(
    preview: CloudBackupRestorePreview,
    timezoneId: String,
    isBusy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Restore encrypted cloud backup?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Restoring will atomically replace current local financial records with this decrypted snapshot.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Created: ${DateLabelFormatter.formatTimestamp(preview.summary.createdAtMs, timezoneId)}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Transactions: ${preview.preview.transactionCount} · Categories: ${preview.preview.categoryCount}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                )
                Text(
                    text = "Goals: ${preview.preview.goalCount} · Ledger entries: ${preview.preview.goalEntryCount}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                )
                Text(
                    text = "Reward events: ${preview.preview.rewardEventCount} · Badges: ${preview.preview.achievementCount}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text(if (isBusy) "Restoring…" else "Replace & Restore")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun MultiProviderReauthDeleteDialog(
    providerIds: List<String>,
    defaultEmail: String,
    defaultPhone: String,
    isBusy: Boolean,
    onConfirmPassword: (String, String) -> Unit,
    onReauthGoogle: () -> Unit,
    onReauthApple: () -> Unit,
    onStartPhoneReauth: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var email by remember { mutableStateOf(defaultEmail) }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf(defaultPhone) }
    val hasPassword = providerIds.isEmpty() || AuthProviderType.EMAIL_PASSWORD.providerId in providerIds
    val hasGoogle = AuthProviderType.GOOGLE.providerId in providerIds
    val hasApple = AuthProviderType.APPLE.providerId in providerIds
    val hasPhone = AuthProviderType.PHONE.providerId in providerIds

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Verify identity to delete account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "For security, Firebase requires recent sign-in before deleting your cloud account. Local financial data remains untouched.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (hasGoogle) {
                    OutlinedButton(
                        onClick = onReauthGoogle,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Verify with Google")
                    }
                }
                if (hasApple) {
                    OutlinedButton(
                        onClick = onReauthApple,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Verify with Apple")
                    }
                }
                if (hasPhone) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone number (E.164)") },
                        singleLine = true,
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        colors = lucyTonalFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { onStartPhoneReauth(phone) },
                        enabled = !isBusy && phone.isNotBlank(),
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Send SMS Verification Code")
                    }
                }
                if (hasPassword) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email address") },
                        singleLine = true,
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        colors = lucyTonalFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        colors = lucyTonalFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            if (hasPassword) {
                Button(
                    onClick = { onConfirmPassword(email, password) },
                    enabled = !isBusy && email.isNotBlank() && password.isNotBlank(),
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Confirm & Delete")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun LinkPhoneNumberDialog(
    isBusy: Boolean,
    onSendCode: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var phone by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Link Phone Number") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter your mobile number in international E.164 format (for example +14155552671).",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone number (+country...)") },
                    singleLine = true,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    colors = lucyTonalFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendCode(phone) },
                enabled = !isBusy && phone.isNotBlank(),
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Send Code")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun PhoneOtpVerificationDialog(
    phoneNumber: String,
    isBusy: Boolean,
    onSubmitCode: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Enter SMS Verification Code") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter the verification code sent to $phoneNumber.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("6-digit verification code") },
                    singleLine = true,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    colors = lucyTonalFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmitCode(code) },
                enabled = !isBusy && code.isNotBlank(),
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Verify Code")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Cancel")
            }
        },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

