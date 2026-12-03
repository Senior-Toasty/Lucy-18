package com.lucy.app.data.cloud

import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
class BackupCryptoManagerTest {

    private class FakeMasterKeyProvider(
        override val isAvailable: Boolean,
    ) : MasterKeyProvider {
        private val masterKey: SecretKey = KeyGenerator.getInstance("AES").apply {
            init(256)
        }.generateKey()

        override fun wrapKey(rawKeyBytes: ByteArray): Pair<String, String>? {
            if (!isAvailable) return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, masterKey)
            return Base64.encode(cipher.doFinal(rawKeyBytes)) to Base64.encode(cipher.iv)
        }

        override fun unwrapKey(wrappedKeyB64: String, ivB64: String): ByteArray? {
            if (!isAvailable) return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                masterKey,
                GCMParameterSpec(128, Base64.decode(ivB64)),
            )
            return cipher.doFinal(Base64.decode(wrappedKeyB64))
        }
    }

    @Test
    fun encryptsAndDecryptsRoundTripAndBindsUidAndAad() {
        val manager = BackupCryptoManager(FakeMasterKeyProvider(isAvailable = false))
        val plaintext = """{"schema_version":1,"profile":{"display_name":"Sam"},"transactions":[]}"""
        val encRes = manager.encryptBackup(
            uid = "user_1",
            backupId = "bkp_1",
            plaintextJson = plaintext,
            appVersion = "0.1.0",
            schemaVersion = 1,
            goalCount = 2,
            txnCount = 5,
            passphrase = "correct-horse-battery",
            createdAtMs = 1_700_000_000_000L,
        )
        assertTrue(encRes is AppResult.Success)
        val env = (encRes as AppResult.Success).data
        assertEquals(BackupCryptoManager.KDF_ITERATIONS, env.kdfIterations)
        assertEquals(EncryptedBackupEnvelope.KEY_MODE_PASSPHRASE, env.keyMode)
        assertFalse(env.ciphertextB64.contains("Sam"))

        val decRes = manager.decryptBackup("user_1", env, "correct-horse-battery")
        assertEquals(AppResult.Success(plaintext), decRes)

        // Wrong passphrase -> fails cleanly
        val wrongPass = manager.decryptBackup("user_1", env, "wrong-passphrase-123")
        assertTrue(wrongPass is AppResult.Failure)

        // Wrong UID -> AAD/ownership mismatch -> fails cleanly
        val wrongUid = manager.decryptBackup("user_2", env, "correct-horse-battery")
        assertTrue(wrongUid is AppResult.Failure)

        // Tampered ciphertext -> GCM auth tag failure
        val tamperedCipherBytes = Base64.decode(env.ciphertextB64).also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        val tamperedEnv = env.copy(ciphertextB64 = Base64.encode(tamperedCipherBytes))
        assertTrue(manager.decryptBackup("user_1", tamperedEnv, "correct-horse-battery") is AppResult.Failure)

        // Tampered SHA-256 -> integrity check failure
        val badSha = env.copy(plaintextSha256 = "0".repeat(64))
        assertTrue(manager.decryptBackup("user_1", badSha, "correct-horse-battery") is AppResult.Failure)
    }

    @Test
    fun deviceWrappedKeyModeVerifiesAndRejectsShortPassphrase() {
        val manager = BackupCryptoManager(FakeMasterKeyProvider(isAvailable = true))

        val shortRes = manager.validatePassphrase("short")
        assertTrue(shortRes is AppResult.Failure && shortRes.error is AppError.Validation)

        val env1 = (manager.encryptBackup(
            uid = "user_1",
            backupId = "bkp_2",
            plaintextJson = """{"hello":"lucy"}""",
            appVersion = "0.1.0",
            schemaVersion = 1,
            goalCount = 0,
            txnCount = 0,
            passphrase = "strong-passphrase-1",
            createdAtMs = 1_700_000_000_000L,
        ) as AppResult.Success).data

        val env2 = (manager.encryptBackup(
            uid = "user_1",
            backupId = "bkp_2",
            plaintextJson = """{"hello":"lucy"}""",
            appVersion = "0.1.0",
            schemaVersion = 1,
            goalCount = 0,
            txnCount = 0,
            passphrase = "strong-passphrase-1",
            createdAtMs = 1_700_000_000_000L,
        ) as AppResult.Success).data

        assertEquals(EncryptedBackupEnvelope.KEY_MODE_PASSPHRASE_AND_DEVICE, env1.keyMode)
        assertNotEquals(env1.ivB64, env2.ivB64)
        assertNotEquals(env1.saltB64, env2.saltB64)
        assertTrue(manager.verifyDeviceWrappedKeyMatches(env1, "strong-passphrase-1"))
        assertFalse(manager.verifyDeviceWrappedKeyMatches(env1, "wrong-passphrase-1"))
    }
}
