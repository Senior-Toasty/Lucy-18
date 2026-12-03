package com.lucy.app.data.cloud

import android.app.Activity
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthProvider
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

sealed interface AccountDeletionGatewayResult {
    data object Deleted : AccountDeletionGatewayResult
    data object RecentLoginRequired : AccountDeletionGatewayResult
}

sealed interface PhoneVerificationOutcome {
    data class CodeSent(val verificationId: String) : PhoneVerificationOutcome
    data class AutoVerifiedSignIn(val user: CloudAuthUser) : PhoneVerificationOutcome
    data class AutoVerifiedCredential(val credential: PhoneAuthCredential) : PhoneVerificationOutcome
}

sealed interface UpsertSyncOutcome {
    data class Success(val newVersion: Long) : UpsertSyncOutcome
    data class VersionConflict(val remoteDocument: RemoteSyncDocument) : UpsertSyncOutcome
}

interface CloudAuthGateway {
    val authStateFlow: Flow<CloudAuthState>
    fun currentUser(): CloudAuthUser?
    suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser>
    suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser>
    suspend fun sendPasswordReset(email: String): AppResult<Unit>
    suspend fun deleteAccount(): AppResult<AccountDeletionGatewayResult>
    suspend fun reauthenticateAndDeleteAccount(email: String, password: String): AppResult<Unit>
    suspend fun signOut(): AppResult<Unit>

    suspend fun signInWithGoogleIdToken(idToken: String): AppResult<CloudAuthUser> =
        AppResult.Failure(AppError.Unexpected("Google Sign-In is unavailable."))

    suspend fun linkGoogleIdToken(idToken: String): AppResult<CloudAuthUser> =
        AppResult.Failure(AppError.Unexpected("Google account linking is unavailable."))

    suspend fun signInWithApple(activity: Activity): AppResult<CloudAuthUser> =
        AppResult.Failure(AppError.Unexpected("Apple Sign-In is unavailable."))

    suspend fun linkAppleAccount(activity: Activity): AppResult<CloudAuthUser> =
        AppResult.Failure(AppError.Unexpected("Apple account linking is unavailable."))

    suspend fun startPhoneVerification(
        activity: Activity,
        phoneNumber: String,
        linkToCurrentUser: Boolean = false,
    ): AppResult<PhoneVerificationOutcome> =
        AppResult.Failure(AppError.Unexpected("Phone verification is unavailable."))

    suspend fun verifyPhoneCodeAndSignIn(verificationId: String, smsCode: String): AppResult<CloudAuthUser> =
        AppResult.Failure(AppError.Unexpected("Phone Sign-In is unavailable."))

    suspend fun linkPhoneCode(verificationId: String, smsCode: String): AppResult<CloudAuthUser> =
        AppResult.Failure(AppError.Unexpected("Phone linking is unavailable."))

    suspend fun unlinkProvider(providerId: String): AppResult<CloudAuthUser> =
        AppResult.Failure(AppError.Unexpected("Unlinking provider is unavailable."))

    suspend fun reauthenticateWithGoogleAndDeleteAccount(idToken: String): AppResult<Unit> =
        AppResult.Failure(AppError.Unexpected("Google re-authentication is unavailable."))

    suspend fun reauthenticateWithAppleAndDeleteAccount(activity: Activity): AppResult<Unit> =
        AppResult.Failure(AppError.Unexpected("Apple re-authentication is unavailable."))

    suspend fun reauthenticateWithPhoneAndDeleteAccount(verificationId: String, smsCode: String): AppResult<Unit> =
        AppResult.Failure(AppError.Unexpected("Phone re-authentication is unavailable."))

    suspend fun getEntitlementClaims(forceRefresh: Boolean): AppResult<CloudEntitlementSnapshot?> =
        AppResult.Success(null)
}

interface CloudFirestoreGateway {
    suspend fun putStagingBackup(uid: String, envelope: EncryptedBackupEnvelope): AppResult<Unit>
    suspend fun getBackupEnvelope(uid: String, backupId: String): AppResult<EncryptedBackupEnvelope?>
    suspend fun promoteBackupToComplete(uid: String, backupId: String): AppResult<Unit>
    suspend fun listCompleteBackups(uid: String): AppResult<List<EncryptedBackupEnvelope>>
    suspend fun deleteBackup(uid: String, backupId: String): AppResult<Unit>
    suspend fun deleteAllBackups(uid: String): AppResult<Unit>

    suspend fun listSyncDocuments(uid: String): AppResult<List<RemoteSyncDocument>>
    suspend fun upsertSyncDocument(
        uid: String,
        entityKey: String,
        entityType: String,
        entityId: String,
        operation: String,
        payloadJson: String,
        payloadHash: String,
        expectedBaseVersion: Long,
        updatedAtMs: Long,
    ): AppResult<UpsertSyncOutcome>

    suspend fun getEntitlementStatus(uid: String): AppResult<CloudEntitlementSnapshot?> =
        AppResult.Success(null)
}

@Singleton
class FirebaseAuthGateway @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) : CloudAuthGateway {

    override val authStateFlow: Flow<CloudAuthState> = callbackFlow {
        val emitCurrent: () -> Unit = {
            val u = firebaseAuth.currentUser
            trySend(
                if (u == null) {
                    CloudAuthState.SignedOut
                } else {
                    CloudAuthState.SignedIn(u.toCloudAuthUser())
                },
            )
        }
        val listener = FirebaseAuth.AuthStateListener { emitCurrent() }
        emitCurrent()
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override fun currentUser(): CloudAuthUser? =
        firebaseAuth.currentUser?.toCloudAuthUser()

    override suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser> =
        try {
            val result = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
            val user = result.user
                ?: return AppResult.Failure(AppError.Unexpected("Account creation succeeded without a user session."))
            AppResult.Success(user.toCloudAuthUser(isNewUser = result.additionalUserInfo?.isNewUser ?: true))
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }

    override suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser> =
        try {
            val result = firebaseAuth.signInWithEmailAndPassword(email, password).await()
            val user = result.user
                ?: return AppResult.Failure(AppError.Unexpected("Sign-in succeeded without a user session."))
            AppResult.Success(user.toCloudAuthUser(isNewUser = result.additionalUserInfo?.isNewUser ?: false))
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }

    override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<CloudAuthUser> =
        try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = firebaseAuth.signInWithCredential(credential).await()
            val user = result.user
                ?: return AppResult.Failure(AppError.Unexpected("Google Sign-In succeeded without a user session."))
            AppResult.Success(user.toCloudAuthUser(isNewUser = result.additionalUserInfo?.isNewUser ?: false))
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }

    override suspend fun linkGoogleIdToken(idToken: String): AppResult<CloudAuthUser> {
        val current = firebaseAuth.currentUser
            ?: return AppResult.Failure(AppError.Validation("Sign in first before linking Google."))
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = current.linkWithCredential(credential).await()
            val user = result.user ?: firebaseAuth.currentUser ?: current
            AppResult.Success(user.toCloudAuthUser())
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }
    }

    override suspend fun signInWithApple(activity: Activity): AppResult<CloudAuthUser> =
        try {
            val provider = OAuthProvider.newBuilder(AuthProviderType.APPLE.providerId)
                .setScopes(listOf("email", "name"))
                .build()
            val pending = firebaseAuth.pendingAuthResult
            val result = if (pending != null) {
                pending.await()
            } else {
                firebaseAuth.startActivityForSignInWithProvider(activity, provider).await()
            }
            val user = result.user
                ?: return AppResult.Failure(AppError.Unexpected("Apple Sign-In succeeded without a user session."))
            AppResult.Success(user.toCloudAuthUser(isNewUser = result.additionalUserInfo?.isNewUser ?: false))
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }

    override suspend fun linkAppleAccount(activity: Activity): AppResult<CloudAuthUser> {
        val current = firebaseAuth.currentUser
            ?: return AppResult.Failure(AppError.Validation("Sign in first before linking Apple."))
        return try {
            val provider = OAuthProvider.newBuilder(AuthProviderType.APPLE.providerId)
                .setScopes(listOf("email", "name"))
                .build()
            val result = current.startActivityForLinkWithProvider(activity, provider).await()
            val user = result.user ?: firebaseAuth.currentUser ?: current
            AppResult.Success(user.toCloudAuthUser())
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }
    }

    override suspend fun startPhoneVerification(
        activity: Activity,
        phoneNumber: String,
        linkToCurrentUser: Boolean,
    ): AppResult<PhoneVerificationOutcome> = suspendCancellableCoroutine { cont ->
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                if (!cont.isActive) return
                val task = if (linkToCurrentUser) {
                    val current = firebaseAuth.currentUser
                    if (current == null) {
                        cont.resume(AppResult.Failure(AppError.Validation("Sign in first before linking a phone number.")))
                        return
                    }
                    current.linkWithCredential(credential)
                } else {
                    firebaseAuth.signInWithCredential(credential)
                }
                task.addOnSuccessListener { result ->
                    val user = result.user ?: firebaseAuth.currentUser
                    if (cont.isActive) {
                        if (user != null) {
                            cont.resume(
                                AppResult.Success(
                                    PhoneVerificationOutcome.AutoVerifiedSignIn(
                                        user.toCloudAuthUser(
                                            isNewUser = !linkToCurrentUser &&
                                                (result.additionalUserInfo?.isNewUser == true),
                                        ),
                                    ),
                                ),
                            )
                        } else {
                            cont.resume(
                                AppResult.Failure(AppError.Unexpected("Phone verification completed without a user session.")),
                            )
                        }
                    }
                }.addOnFailureListener { exc ->
                    if (cont.isActive) {
                        cont.resume(AppResult.Failure(mapAuthError(exc)))
                    }
                }
            }

            override fun onVerificationFailed(e: FirebaseException) {
                if (cont.isActive) {
                    cont.resume(AppResult.Failure(mapAuthError(e)))
                }
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken,
            ) {
                if (cont.isActive) {
                    cont.resume(AppResult.Success(PhoneVerificationOutcome.CodeSent(verificationId)))
                }
            }
        }

        val options = PhoneAuthOptions.newBuilder(firebaseAuth)
            .setPhoneNumber(phoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()

        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    override suspend fun verifyPhoneCodeAndSignIn(
        verificationId: String,
        smsCode: String,
    ): AppResult<CloudAuthUser> =
        try {
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode)
            val result = firebaseAuth.signInWithCredential(credential).await()
            val user = result.user
                ?: return AppResult.Failure(AppError.Unexpected("Phone Sign-In succeeded without a user session."))
            AppResult.Success(user.toCloudAuthUser(isNewUser = result.additionalUserInfo?.isNewUser ?: false))
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }

    override suspend fun linkPhoneCode(
        verificationId: String,
        smsCode: String,
    ): AppResult<CloudAuthUser> {
        val current = firebaseAuth.currentUser
            ?: return AppResult.Failure(AppError.Validation("Sign in first before linking a phone number."))
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode)
            val result = current.linkWithCredential(credential).await()
            val user = result.user ?: firebaseAuth.currentUser ?: current
            AppResult.Success(user.toCloudAuthUser())
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }
    }

    override suspend fun unlinkProvider(providerId: String): AppResult<CloudAuthUser> {
        val current = firebaseAuth.currentUser
            ?: return AppResult.Failure(AppError.Validation("No signed-in cloud account found."))
        val activeProviders = current.providerData
            .map { it.providerId }
            .filter { it != FirebaseAuthProvider.PROVIDER_ID }
        if (activeProviders.size <= 1) {
            return AppResult.Failure(
                AppError.Validation("You must keep at least one linked sign-in method on your account."),
            )
        }
        return try {
            val result = current.unlink(providerId).await()
            val user = result.user ?: firebaseAuth.currentUser ?: current
            AppResult.Success(user.toCloudAuthUser())
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }
    }

    override suspend fun sendPasswordReset(email: String): AppResult<Unit> =
        try {
            firebaseAuth.sendPasswordResetEmail(email).await()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }

    override suspend fun deleteAccount(): AppResult<AccountDeletionGatewayResult> {
        val user = firebaseAuth.currentUser
            ?: return AppResult.Failure(AppError.Validation("No signed-in cloud account found."))
        return try {
            user.delete().await()
            AppResult.Success(AccountDeletionGatewayResult.Deleted)
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            AppResult.Success(AccountDeletionGatewayResult.RecentLoginRequired)
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }
    }

    override suspend fun reauthenticateAndDeleteAccount(
        email: String,
        password: String,
    ): AppResult<Unit> {
        val user = firebaseAuth.currentUser
            ?: return AppResult.Failure(AppError.Validation("No signed-in cloud account found."))
        return try {
            val credential = EmailAuthProvider.getCredential(email, password)
            user.reauthenticate(credential).await()
            user.delete().await()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }
    }

    override suspend fun reauthenticateWithGoogleAndDeleteAccount(idToken: String): AppResult<Unit> {
        val user = firebaseAuth.currentUser
            ?: return AppResult.Failure(AppError.Validation("No signed-in cloud account found."))
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            user.reauthenticate(credential).await()
            user.delete().await()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }
    }

    override suspend fun reauthenticateWithAppleAndDeleteAccount(activity: Activity): AppResult<Unit> {
        val user = firebaseAuth.currentUser
            ?: return AppResult.Failure(AppError.Validation("No signed-in cloud account found."))
        return try {
            val provider = OAuthProvider.newBuilder(AuthProviderType.APPLE.providerId).build()
            user.startActivityForReauthenticateWithProvider(activity, provider).await()
            user.delete().await()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }
    }

    override suspend fun reauthenticateWithPhoneAndDeleteAccount(
        verificationId: String,
        smsCode: String,
    ): AppResult<Unit> {
        val user = firebaseAuth.currentUser
            ?: return AppResult.Failure(AppError.Validation("No signed-in cloud account found."))
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode)
            user.reauthenticate(credential).await()
            user.delete().await()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }
    }

    override suspend fun getEntitlementClaims(forceRefresh: Boolean): AppResult<CloudEntitlementSnapshot?> {
        val user = firebaseAuth.currentUser ?: return AppResult.Success(null)
        return try {
            val tokenResult = user.getIdToken(forceRefresh).await()
            val claims = tokenResult.claims
            val fullUnlockClaim = claims["fullUnlock"] as? Boolean == true
            val entitlementClaim = claims["entitlement"] as? String
            val roleClaim = claims["role"] as? String
            val active = fullUnlockClaim ||
                entitlementClaim == "full_unlock" ||
                roleClaim == "owner"
            AppResult.Success(
                CloudEntitlementSnapshot(
                    active = active,
                    tier = if (active) "full_unlock" else "standard",
                    source = if (active) EntitlementSource.CUSTOM_CLAIMS else EntitlementSource.NONE,
                ),
            )
        } catch (t: Throwable) {
            AppResult.Failure(mapAuthError(t))
        }
    }

    override suspend fun signOut(): AppResult<Unit> =
        try {
            firebaseAuth.signOut()
            AppResult.Success(Unit)
        } catch (_: Throwable) {
            AppResult.Failure(AppError.Unexpected("Unable to sign out cleanly. Please try again."))
        }

    private fun FirebaseUser.toCloudAuthUser(isNewUser: Boolean = false): CloudAuthUser {
        val providers = providerData
            .mapNotNull { it.providerId.takeIf { pid -> pid != FirebaseAuthProvider.PROVIDER_ID } }
            .distinct()
        return CloudAuthUser(
            uid = uid,
            email = email,
            displayName = displayName,
            phoneNumber = phoneNumber,
            providerIds = providers,
            isNewUser = isNewUser,
        )
    }

    private fun mapAuthError(t: Throwable): AppError =
        when (t) {
            is FirebaseAuthWeakPasswordException ->
                AppError.Validation("Password is too weak. Choose a stronger password (at least 8 characters).")
            is FirebaseAuthUserCollisionException -> when (t.errorCode) {
                "ERROR_EMAIL_ALREADY_IN_USE" ->
                    AppError.Validation("An account with this email already exists. Try signing in instead.")
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                    AppError.Validation(
                        "An account already exists for this email with a different sign-in method. Sign in with that method first, then link methods in Cloud & Sync.",
                    )
                "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                    AppError.Validation("This sign-in method is already connected to another account.")
                else ->
                    AppError.Validation("An account already exists with these details. Try signing in instead.")
            }
            is FirebaseAuthInvalidUserException ->
                AppError.Validation("Account credentials could not be verified, or your session expired. Please try again.")
            is FirebaseAuthInvalidCredentialsException ->
                AppError.Validation("Email, password, or verification code could not be verified. Check your details and try again.")
            is FirebaseAuthRecentLoginRequiredException ->
                AppError.Validation("Recent sign-in verification is required before completing this sensitive action.")
            is FirebaseTooManyRequestsException ->
                AppError.Persistence("Too many verification attempts. Wait a moment before trying again.")
            is FirebaseNetworkException ->
                AppError.Persistence("Network unavailable. Check your connection and try again.")
            else ->
                AppError.Persistence("Cloud authentication request could not be completed. Please try again.")
        }
}

@Singleton
class FirebaseFirestoreGateway @Inject constructor(
    private val firestore: FirebaseFirestore,
) : CloudFirestoreGateway {

    override suspend fun putStagingBackup(
        uid: String,
        envelope: EncryptedBackupEnvelope,
    ): AppResult<Unit> =
        try {
            val docRef = firestore.collection(COLLECTION_USERS)
                .document(uid)
                .collection(COLLECTION_BACKUPS)
                .document(envelope.backupId)

            val data = hashMapOf<String, Any?>(
                "version" to envelope.version,
                "backupId" to envelope.backupId,
                "uid" to uid,
                "status" to EncryptedBackupEnvelope.STATUS_STAGING,
                "keyMode" to envelope.keyMode,
                "saltB64" to envelope.saltB64,
                "kdfIterations" to envelope.kdfIterations,
                "ivB64" to envelope.ivB64,
                "ciphertextB64" to envelope.ciphertextB64,
                "wrappedKeyB64" to envelope.wrappedKeyB64,
                "wrappedKeyIvB64" to envelope.wrappedKeyIvB64,
                "aad" to envelope.aad,
                "plaintextSha256" to envelope.plaintextSha256,
                "createdAtMs" to envelope.createdAtMs,
                "appVersion" to envelope.appVersion,
                "schemaVersion" to envelope.schemaVersion,
                "summaryGoalCount" to envelope.summaryGoalCount,
                "summaryTxnCount" to envelope.summaryTxnCount,
                "summarySizeBytes" to envelope.summarySizeBytes,
            )
            docRef.set(data).await()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(mapFirestoreError(t))
        }

    override suspend fun getBackupEnvelope(
        uid: String,
        backupId: String,
    ): AppResult<EncryptedBackupEnvelope?> =
        try {
            val snap = firestore.collection(COLLECTION_USERS)
                .document(uid)
                .collection(COLLECTION_BACKUPS)
                .document(backupId)
                .get()
                .await()
            if (!snap.exists()) {
                AppResult.Success(null)
            } else {
                AppResult.Success(snapshotToEnvelope(snap.data.orEmpty()))
            }
        } catch (t: Throwable) {
            AppResult.Failure(mapFirestoreError(t))
        }

    override suspend fun promoteBackupToComplete(
        uid: String,
        backupId: String,
    ): AppResult<Unit> =
        try {
            firestore.collection(COLLECTION_USERS)
                .document(uid)
                .collection(COLLECTION_BACKUPS)
                .document(backupId)
                .update("status", EncryptedBackupEnvelope.STATUS_COMPLETE)
                .await()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(mapFirestoreError(t))
        }

    override suspend fun listCompleteBackups(uid: String): AppResult<List<EncryptedBackupEnvelope>> =
        try {
            val snap = firestore.collection(COLLECTION_USERS)
                .document(uid)
                .collection(COLLECTION_BACKUPS)
                .whereEqualTo("status", EncryptedBackupEnvelope.STATUS_COMPLETE)
                .get()
                .await()
            val list = snap.documents
                .mapNotNull { doc -> doc.data?.let(::snapshotToEnvelope) }
                .sortedByDescending { it.createdAtMs }
            AppResult.Success(list)
        } catch (t: Throwable) {
            AppResult.Failure(mapFirestoreError(t))
        }

    override suspend fun deleteBackup(uid: String, backupId: String): AppResult<Unit> =
        try {
            firestore.collection(COLLECTION_USERS)
                .document(uid)
                .collection(COLLECTION_BACKUPS)
                .document(backupId)
                .delete()
                .await()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(mapFirestoreError(t))
        }

    override suspend fun deleteAllBackups(uid: String): AppResult<Unit> =
        try {
            val col = firestore.collection(COLLECTION_USERS)
                .document(uid)
                .collection(COLLECTION_BACKUPS)
            val snap = col.get().await()
            if (!snap.isEmpty) {
                val batch = firestore.batch()
                snap.documents.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(mapFirestoreError(t))
        }

    override suspend fun listSyncDocuments(uid: String): AppResult<List<RemoteSyncDocument>> =
        try {
            val snap = firestore.collection(COLLECTION_USERS)
                .document(uid)
                .collection(COLLECTION_SYNC_DOCS)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                val data = doc.data ?: return@mapNotNull null
                snapshotToSyncDoc(doc.id, data)
            }
            AppResult.Success(list)
        } catch (t: Throwable) {
            AppResult.Failure(mapFirestoreError(t))
        }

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
    ): AppResult<UpsertSyncOutcome> =
        try {
            val docRef = firestore.collection(COLLECTION_USERS)
                .document(uid)
                .collection(COLLECTION_SYNC_DOCS)
                .document(entityKey)

            val outcome = firestore.runTransaction { tx ->
                val existing = tx.get(docRef)
                if (existing.exists()) {
                    val data = existing.data.orEmpty()
                    val currentVersion = (data["version"] as? Number)?.toLong() ?: 0L
                    val currentHash = data["payloadHash"] as? String ?: ""
                    val currentOp = data["operation"] as? String ?: SyncOperation.UPSERT.storageValue
                    if (currentVersion > expectedBaseVersion && (currentHash != payloadHash || currentOp != operation)) {
                        val remoteDoc = snapshotToSyncDoc(entityKey, data)
                            ?: throw IllegalStateException("Corrupt remote sync document '$entityKey'.")
                        return@runTransaction UpsertSyncOutcome.VersionConflict(remoteDoc)
                    }
                    val nextVersion = maxOf(currentVersion, expectedBaseVersion) + 1L
                    tx.set(
                        docRef,
                        mapOf(
                            "uid" to uid,
                            "entityKey" to entityKey,
                            "entityType" to entityType,
                            "entityId" to entityId,
                            "operation" to operation,
                            "payloadJson" to payloadJson,
                            "payloadHash" to payloadHash,
                            "version" to nextVersion,
                            "updatedAtMs" to updatedAtMs,
                        ),
                    )
                    UpsertSyncOutcome.Success(nextVersion)
                } else {
                    val nextVersion = maxOf(1L, expectedBaseVersion + 1L)
                    tx.set(
                        docRef,
                        mapOf(
                            "uid" to uid,
                            "entityKey" to entityKey,
                            "entityType" to entityType,
                            "entityId" to entityId,
                            "operation" to operation,
                            "payloadJson" to payloadJson,
                            "payloadHash" to payloadHash,
                            "version" to nextVersion,
                            "updatedAtMs" to updatedAtMs,
                        ),
                    )
                    UpsertSyncOutcome.Success(nextVersion)
                }
            }.await()

            AppResult.Success(outcome)
        } catch (t: Throwable) {
            AppResult.Failure(mapFirestoreError(t))
        }

    override suspend fun getEntitlementStatus(uid: String): AppResult<CloudEntitlementSnapshot?> =
        try {
            val snap = firestore.collection(COLLECTION_USERS)
                .document(uid)
                .collection(COLLECTION_ENTITLEMENT)
                .document(DOC_ENTITLEMENT_STATUS)
                .get()
                .await()
            if (!snap.exists()) {
                AppResult.Success(CloudEntitlementSnapshot(active = false, tier = "standard", source = EntitlementSource.NONE))
            } else {
                val data = snap.data.orEmpty()
                val active = data["active"] as? Boolean == true
                val tier = data["tier"] as? String ?: "standard"
                AppResult.Success(
                    CloudEntitlementSnapshot(
                        active = active && tier == EntitlementRepository.TIER_FULL_UNLOCK,
                        tier = tier,
                        source = if (active && tier == EntitlementRepository.TIER_FULL_UNLOCK) {
                            EntitlementSource.FIRESTORE_DOCUMENT
                        } else {
                            EntitlementSource.NONE
                        },
                    ),
                )
            }
        } catch (t: Throwable) {
            AppResult.Failure(mapFirestoreError(t))
        }

    private fun snapshotToEnvelope(data: Map<String, Any>): EncryptedBackupEnvelope? {
        val backupId = data["backupId"] as? String ?: return null
        val uid = data["uid"] as? String ?: return null
        val saltB64 = data["saltB64"] as? String ?: return null
        val ivB64 = data["ivB64"] as? String ?: return null
        val ciphertextB64 = data["ciphertextB64"] as? String ?: return null
        val aad = data["aad"] as? String ?: return null
        val plaintextSha256 = data["plaintextSha256"] as? String ?: return null
        return EncryptedBackupEnvelope(
            version = (data["version"] as? Number)?.toInt() ?: 1,
            backupId = backupId,
            uid = uid,
            status = data["status"] as? String ?: EncryptedBackupEnvelope.STATUS_STAGING,
            keyMode = data["keyMode"] as? String ?: EncryptedBackupEnvelope.KEY_MODE_PASSPHRASE,
            saltB64 = saltB64,
            kdfIterations = (data["kdfIterations"] as? Number)?.toInt() ?: BackupCryptoManager.KDF_ITERATIONS,
            ivB64 = ivB64,
            ciphertextB64 = ciphertextB64,
            wrappedKeyB64 = data["wrappedKeyB64"] as? String,
            wrappedKeyIvB64 = data["wrappedKeyIvB64"] as? String,
            aad = aad,
            plaintextSha256 = plaintextSha256,
            createdAtMs = (data["createdAtMs"] as? Number)?.toLong() ?: 0L,
            appVersion = data["appVersion"] as? String ?: "",
            schemaVersion = (data["schemaVersion"] as? Number)?.toInt() ?: 1,
            summaryGoalCount = (data["summaryGoalCount"] as? Number)?.toInt() ?: 0,
            summaryTxnCount = (data["summaryTxnCount"] as? Number)?.toInt() ?: 0,
            summarySizeBytes = (data["summarySizeBytes"] as? Number)?.toInt() ?: 0,
        )
    }

    private fun snapshotToSyncDoc(docId: String, data: Map<String, Any>): RemoteSyncDocument? {
        val entityType = data["entityType"] as? String ?: return null
        val entityId = data["entityId"] as? String ?: return null
        val payloadJson = data["payloadJson"] as? String ?: return null
        val payloadHash = data["payloadHash"] as? String ?: return null
        return RemoteSyncDocument(
            entityKey = data["entityKey"] as? String ?: docId,
            entityType = entityType,
            entityId = entityId,
            operation = data["operation"] as? String ?: SyncOperation.UPSERT.storageValue,
            payloadJson = payloadJson,
            payloadHash = payloadHash,
            version = (data["version"] as? Number)?.toLong() ?: 1L,
            updatedAtMs = (data["updatedAtMs"] as? Number)?.toLong() ?: 0L,
        )
    }

    private fun mapFirestoreError(t: Throwable): AppError =
        when (t) {
            is FirebaseFirestoreException -> when (t.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    AppError.Validation("Cloud permission denied. Please verify your sign-in session.")
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    AppError.Validation("Your cloud session expired. Please sign in again.")
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                -> AppError.Persistence("Cloud service is temporarily unreachable. Your local changes are saved and will retry.")
                FirebaseFirestoreException.Code.ABORTED ->
                    AppError.Persistence("Cloud transaction conflicted. Retrying automatically.")
                else -> AppError.Persistence("Cloud storage request failed. Your local data remains safe.")
            }
            else -> AppError.Persistence("Cloud storage request failed. Your local data remains safe.")
        }

    companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_BACKUPS = "backups"
        const val COLLECTION_SYNC_DOCS = "sync_docs"
        const val COLLECTION_ENTITLEMENT = "entitlement"
        const val DOC_ENTITLEMENT_STATUS = "status"
    }
}
