package com.lucy.app.data.cloud

import com.lucy.app.BuildConfig
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.backup.BackupRepository
import com.lucy.app.data.backup.BackupRestoreOutcome
import com.lucy.app.data.backup.LucyBackupDocument
import com.lucy.app.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudBackupRepository @Inject constructor(
    private val authRepository: AuthRepository,
    private val firestoreGateway: CloudFirestoreGateway,
    private val backupCryptoManager: BackupCryptoManager,
    private val backupRepository: BackupRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val clockProvider: ClockProvider,
) {
    suspend fun createEncryptedBackup(passphrase: String): AppResult<CloudBackupSummary> {
        val user = authRepository.currentUser()
            ?: return AppResult.Failure(AppError.Validation("Sign in to create an encrypted cloud backup."))
        val prefs = preferencesRepository.preferencesFlow.first()
        if (!prefs.cloudConsentAccepted) {
            return AppResult.Failure(AppError.Validation("Accept cloud storage consent before creating a cloud backup."))
        }
        val passValidation = backupCryptoManager.validatePassphrase(passphrase)
        if (passValidation is AppResult.Failure) return passValidation

        val jsonRes = backupRepository.exportBackupJson()
        if (jsonRes is AppResult.Failure) return jsonRes
        val rawJson = (jsonRes as AppResult.Success).data

        val previewRes = backupRepository.inspectBackupJson(rawJson)
        if (previewRes is AppResult.Failure) return previewRes
        val preview = (previewRes as AppResult.Success).data

        val nowMs = clockProvider.nowEpochMs()
        val backupId = "bkp_${nowMs}_${UUID.randomUUID().toString().replace("-", "").take(8)}"

        val encryptRes = withContext(Dispatchers.Default) {
            backupCryptoManager.encryptBackup(
                uid = user.uid,
                backupId = backupId,
                plaintextJson = rawJson,
                appVersion = BuildConfig.VERSION_NAME,
                schemaVersion = LucyBackupDocument.CURRENT_SCHEMA_VERSION,
                goalCount = preview.goalCount,
                txnCount = preview.transactionCount,
                passphrase = passphrase,
                createdAtMs = nowMs,
            )
        }
        if (encryptRes is AppResult.Failure) return encryptRes
        val envelope = (encryptRes as AppResult.Success).data

        // 1. Write staging document (never overwrites any previous complete backup)
        val stagingRes = firestoreGateway.putStagingBackup(user.uid, envelope)
        if (stagingRes is AppResult.Failure) return stagingRes

        // 2. Read back from Firestore and verify SHA-256 + full decrypt + JSON validation before promoting
        val readBackRes = firestoreGateway.getBackupEnvelope(user.uid, backupId)
        if (readBackRes is AppResult.Failure) {
            firestoreGateway.deleteBackup(user.uid, backupId)
            return readBackRes
        }
        val readBackEnvelope = (readBackRes as AppResult.Success).data
        if (readBackEnvelope == null) {
            return AppResult.Failure(AppError.Persistence("Uploaded staging backup could not be verified."))
        }
        val verifyDecrypt = withContext(Dispatchers.Default) {
            backupCryptoManager.decryptBackup(user.uid, readBackEnvelope, passphrase)
        }
        if (verifyDecrypt is AppResult.Failure) {
            firestoreGateway.deleteBackup(user.uid, backupId)
            return verifyDecrypt
        }
        val decryptedJson = (verifyDecrypt as AppResult.Success).data
        if (decryptedJson != rawJson) {
            firestoreGateway.deleteBackup(user.uid, backupId)
            return AppResult.Failure(AppError.Persistence("Cloud backup round-trip verification failed."))
        }
        val wrappedMatches = withContext(Dispatchers.Default) {
            backupCryptoManager.verifyDeviceWrappedKeyMatches(readBackEnvelope, passphrase)
        }
        if (!wrappedMatches) {
            firestoreGateway.deleteBackup(user.uid, backupId)
            return AppResult.Failure(AppError.Persistence("Device backup key verification failed."))
        }

        // 3. Promote staging -> complete only after verified read-back & decrypt round-trip
        val promoteRes = firestoreGateway.promoteBackupToComplete(user.uid, backupId)
        if (promoteRes is AppResult.Failure) {
            firestoreGateway.deleteBackup(user.uid, backupId)
            return promoteRes
        }

        preferencesRepository.recordCloudBackupCompleted(nowMs)
        return AppResult.Success(readBackEnvelope.copy(status = EncryptedBackupEnvelope.STATUS_COMPLETE).toSummary())
    }

    suspend fun listCloudBackups(): AppResult<List<CloudBackupSummary>> {
        val user = authRepository.currentUser()
            ?: return AppResult.Failure(AppError.Validation("Sign in to view your cloud backups."))
        val res = firestoreGateway.listCompleteBackups(user.uid)
        return when (res) {
            is AppResult.Success -> AppResult.Success(res.data.map { it.toSummary() })
            is AppResult.Failure -> res
        }
    }

    suspend fun inspectCloudBackup(
        backupId: String,
        passphrase: String,
    ): AppResult<CloudBackupRestorePreview> {
        val user = authRepository.currentUser()
            ?: return AppResult.Failure(AppError.Validation("Sign in to inspect a cloud backup."))
        val fetchRes = firestoreGateway.getBackupEnvelope(user.uid, backupId)
        if (fetchRes is AppResult.Failure) return fetchRes
        val envelope = (fetchRes as AppResult.Success).data
            ?: return AppResult.Failure(AppError.Persistence("Selected cloud backup no longer exists."))

        val decryptRes = withContext(Dispatchers.Default) {
            backupCryptoManager.decryptBackup(user.uid, envelope, passphrase)
        }
        if (decryptRes is AppResult.Failure) return decryptRes
        val rawJson = (decryptRes as AppResult.Success).data

        val previewRes = backupRepository.inspectBackupJson(rawJson)
        if (previewRes is AppResult.Failure) return previewRes

        return AppResult.Success(
            CloudBackupRestorePreview(
                summary = envelope.toSummary(),
                preview = (previewRes as AppResult.Success).data,
                rawJson = rawJson,
            ),
        )
    }

    suspend fun restoreCloudBackup(
        backupId: String,
        passphrase: String,
    ): AppResult<BackupRestoreOutcome> {
        val inspect = inspectCloudBackup(backupId, passphrase)
        if (inspect is AppResult.Failure) return inspect
        val rawJson = (inspect as AppResult.Success).data.rawJson
        return backupRepository.importBackupJson(rawJson)
    }

    suspend fun deleteCloudBackup(backupId: String): AppResult<Unit> {
        val user = authRepository.currentUser()
            ?: return AppResult.Failure(AppError.Validation("Sign in to delete a cloud backup."))
        return firestoreGateway.deleteBackup(user.uid, backupId)
    }

    suspend fun deleteAllCloudBackups(): AppResult<Unit> {
        val user = authRepository.currentUser()
            ?: return AppResult.Failure(AppError.Validation("Sign in to delete your cloud backups."))
        return firestoreGateway.deleteAllBackups(user.uid)
    }

    private fun EncryptedBackupEnvelope.toSummary(): CloudBackupSummary =
        CloudBackupSummary(
            backupId = backupId,
            createdAtMs = createdAtMs,
            appVersion = appVersion,
            schemaVersion = schemaVersion,
            goalCount = summaryGoalCount,
            txnCount = summaryTxnCount,
            ciphertextSizeBytes = summarySizeBytes,
            keyMode = keyMode,
        )
}
