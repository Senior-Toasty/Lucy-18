package com.lucy.app.data.cloud

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Abstraction over Android Keystore hardware/OS master key wrapping so unit tests on JVM
 * can exercise the full AES-GCM + PBKDF2 envelope without needing Android Binder Keystore.
 */
interface MasterKeyProvider {
    val isAvailable: Boolean
    fun wrapKey(rawKeyBytes: ByteArray): Pair<String, String>?
    fun unwrapKey(wrappedKeyB64: String, ivB64: String): ByteArray?
}

@OptIn(ExperimentalEncodingApi::class)
@Singleton
class AndroidKeyStoreMasterKeyProvider @Inject constructor() : MasterKeyProvider {
    override val isAvailable: Boolean
        get() = try {
            getOrCreateMasterKey() != null
        } catch (_: Throwable) {
            false
        }

    override fun wrapKey(rawKeyBytes: ByteArray): Pair<String, String>? =
        try {
            val masterKey = getOrCreateMasterKey() ?: return null
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, masterKey)
            val iv = cipher.iv
            val wrapped = cipher.doFinal(rawKeyBytes)
            Base64.encode(wrapped) to Base64.encode(iv)
        } catch (_: Throwable) {
            null
        }

    override fun unwrapKey(wrappedKeyB64: String, ivB64: String): ByteArray? =
        try {
            val masterKey = getOrCreateMasterKey() ?: return null
            val wrapped = Base64.decode(wrappedKeyB64)
            val iv = Base64.decode(ivB64)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(wrapped)
        } catch (_: Throwable) {
            null
        }

    private fun getOrCreateMasterKey(): SecretKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
        ks.load(null)
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(AES_KEY_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "lucy_cloud_backup_master_v1"
        const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val AES_KEY_BITS = 256
    }
}

@OptIn(ExperimentalEncodingApi::class)
@Singleton
class BackupCryptoManager @Inject constructor(
    private val masterKeyProvider: MasterKeyProvider,
) {
    private val secureRandom = SecureRandom()

    fun validatePassphrase(passphrase: String): AppResult<Unit> {
        if (passphrase.isBlank()) {
            return AppResult.Failure(AppError.Validation("Enter a backup recovery passphrase."))
        }
        if (passphrase.length < MIN_PASSPHRASE_LENGTH) {
            return AppResult.Failure(
                AppError.Validation("Recovery passphrase must be at least $MIN_PASSPHRASE_LENGTH characters."),
            )
        }
        return AppResult.Success(Unit)
    }

    fun encryptBackup(
        uid: String,
        backupId: String,
        plaintextJson: String,
        appVersion: String,
        schemaVersion: Int,
        goalCount: Int,
        txnCount: Int,
        passphrase: String,
        createdAtMs: Long,
    ): AppResult<EncryptedBackupEnvelope> {
        val passCheck = validatePassphrase(passphrase)
        if (passCheck is AppResult.Failure) return passCheck
        if (uid.isBlank() || backupId.isBlank()) {
            return AppResult.Failure(AppError.Validation("Missing user or backup identifier."))
        }

        var plaintextBytes: ByteArray? = null
        var keyBytes: ByteArray? = null
        return try {
            plaintextBytes = plaintextJson.toByteArray(Charsets.UTF_8)
            val plaintextSha256 = sha256Hex(plaintextBytes)

            val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
            val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
            val aad = buildAad(uid, backupId, EncryptedBackupEnvelope.SUPPORTED_ENVELOPE_VERSION)

            keyBytes = derivePassphraseKeyBytes(passphrase, salt, KDF_ITERATIONS)
            val secretKey = SecretKeySpec(keyBytes, "AES")

            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
            val ciphertext = cipher.doFinal(plaintextBytes)

            val wrappedPair = masterKeyProvider.wrapKey(keyBytes)
            val ciphertextB64 = Base64.encode(ciphertext)
            AppResult.Success(
                EncryptedBackupEnvelope(
                    version = EncryptedBackupEnvelope.SUPPORTED_ENVELOPE_VERSION,
                    backupId = backupId,
                    uid = uid,
                    status = EncryptedBackupEnvelope.STATUS_STAGING,
                    keyMode = if (wrappedPair != null) {
                        EncryptedBackupEnvelope.KEY_MODE_PASSPHRASE_AND_DEVICE
                    } else {
                        EncryptedBackupEnvelope.KEY_MODE_PASSPHRASE
                    },
                    saltB64 = Base64.encode(salt),
                    kdfIterations = KDF_ITERATIONS,
                    ivB64 = Base64.encode(iv),
                    ciphertextB64 = ciphertextB64,
                    wrappedKeyB64 = wrappedPair?.first,
                    wrappedKeyIvB64 = wrappedPair?.second,
                    aad = aad,
                    plaintextSha256 = plaintextSha256,
                    createdAtMs = createdAtMs,
                    appVersion = appVersion,
                    schemaVersion = schemaVersion,
                    summaryGoalCount = goalCount,
                    summaryTxnCount = txnCount,
                    summarySizeBytes = ciphertext.size,
                ),
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unexpected(t.message ?: "Unable to encrypt cloud backup."))
        } finally {
            plaintextBytes?.fill(0)
            keyBytes?.fill(0)
        }
    }

    fun decryptBackup(
        expectedUid: String,
        envelope: EncryptedBackupEnvelope,
        passphrase: String,
    ): AppResult<String> {
        if (envelope.version != EncryptedBackupEnvelope.SUPPORTED_ENVELOPE_VERSION) {
            return AppResult.Failure(
                AppError.Validation("Unsupported encrypted backup version ${envelope.version}."),
            )
        }
        if (envelope.uid != expectedUid) {
            return AppResult.Failure(AppError.Validation("Backup does not belong to the signed-in account."))
        }
        val expectedAad = buildAad(expectedUid, envelope.backupId, envelope.version)
        if (envelope.aad != expectedAad) {
            return AppResult.Failure(AppError.Validation("Backup authentication metadata mismatch."))
        }
        if (envelope.kdfIterations !in MIN_ACCEPTED_ITERATIONS..MAX_ACCEPTED_ITERATIONS) {
            return AppResult.Failure(
                AppError.Validation("Unsupported backup KDF iteration count (${envelope.kdfIterations})."),
            )
        }
        if (envelope.plaintextSha256.length != SHA256_HEX_LEN) {
            return AppResult.Failure(AppError.Validation("Backup integrity digest is malformed."))
        }
        if (passphrase.isBlank()) {
            return AppResult.Failure(AppError.Validation("Enter the backup recovery passphrase."))
        }

        var keyBytes: ByteArray? = null
        var plaintextBytes: ByteArray? = null
        return try {
            val salt = Base64.decode(envelope.saltB64)
            val iv = Base64.decode(envelope.ivB64)
            val ciphertext = Base64.decode(envelope.ciphertextB64)
            if (salt.size != SALT_BYTES || iv.size != IV_BYTES || ciphertext.isEmpty()) {
                return AppResult.Failure(AppError.Validation("Encrypted backup header or payload is malformed."))
            }

            keyBytes = derivePassphraseKeyBytes(
                passphrase = passphrase,
                salt = salt,
                iterations = envelope.kdfIterations,
            )
            val secretKey = SecretKeySpec(keyBytes, "AES")

            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(expectedAad.toByteArray(Charsets.UTF_8))
            plaintextBytes = cipher.doFinal(ciphertext)

            val actualDigest = sha256Hex(plaintextBytes)
            if (!MessageDigest.isEqual(
                    actualDigest.toByteArray(Charsets.US_ASCII),
                    envelope.plaintextSha256.toByteArray(Charsets.US_ASCII),
                )
            ) {
                return AppResult.Failure(
                    AppError.Validation("Backup integrity check failed (SHA-256 mismatch)."),
                )
            }

            AppResult.Success(plaintextBytes.toString(Charsets.UTF_8))
        } catch (_: javax.crypto.AEADBadTagException) {
            AppResult.Failure(
                AppError.Validation("Incorrect recovery passphrase or corrupted cloud backup."),
            )
        } catch (t: Throwable) {
            AppResult.Failure(
                AppError.Validation(t.message ?: "Unable to decrypt cloud backup."),
            )
        } finally {
            plaintextBytes?.fill(0)
            keyBytes?.fill(0)
        }
    }

    /**
     * Verifies optional Android Keystore wrapped key matches the passphrase-derived key when present.
     */
    fun verifyDeviceWrappedKeyMatches(
        envelope: EncryptedBackupEnvelope,
        passphrase: String,
    ): Boolean {
        val wrapped = envelope.wrappedKeyB64 ?: return true
        val wrappedIv = envelope.wrappedKeyIvB64 ?: return false
        if (envelope.kdfIterations !in MIN_ACCEPTED_ITERATIONS..MAX_ACCEPTED_ITERATIONS) {
            return false
        }
        val unwrapped = masterKeyProvider.unwrapKey(wrapped, wrappedIv) ?: return false
        var derived: ByteArray? = null
        return try {
            val salt = Base64.decode(envelope.saltB64)
            if (salt.size != SALT_BYTES) return false
            derived = derivePassphraseKeyBytes(
                passphrase = passphrase,
                salt = salt,
                iterations = envelope.kdfIterations,
            )
            MessageDigest.isEqual(unwrapped, derived)
        } catch (_: Throwable) {
            false
        } finally {
            unwrapped.fill(0)
            derived?.fill(0)
        }
    }

    private fun derivePassphraseKeyBytes(
        passphrase: String,
        salt: ByteArray,
        iterations: Int,
    ): ByteArray {
        val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, AES_KEY_BITS)
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString(separator = "") { b -> "%02x".format(b.toInt() and 0xFF) }
    }

    private fun buildAad(uid: String, backupId: String, version: Int): String =
        "lucy-backup-v1|uid=${uid.trim()}|id=${backupId.trim()}|ver=$version"

    companion object {
        const val MIN_PASSPHRASE_LENGTH = 8
        const val KDF_ITERATIONS = 120_000
        private const val MIN_ACCEPTED_ITERATIONS = 100_000
        private const val MAX_ACCEPTED_ITERATIONS = 1_000_000
        private const val SALT_BYTES = 16
        private const val IV_BYTES = 12
        private const val SHA256_HEX_LEN = 64
        private const val GCM_TAG_BITS = 128
        private const val AES_KEY_BITS = 256
        private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
