package com.velo.vault.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Android Keystore wrapped secrets; plaintext key material never enters SharedPreferences. */
class SecureStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("velo_security_v1", Context.MODE_PRIVATE)
    private val random = SecureRandom()
    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private val key: SecretKey by lazy {
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore"
            )
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
            generator.generateKey()
        }
        keyStore.getKey(KEY_ALIAS, null) as SecretKey
    }

    /** Returns a fresh random SQLCipher passphrase, wrapped with the device key. */
    fun databasePassphrase(): ByteArray {
        val stored = preferences.getString(DB_PASSPHRASE, null)
        if (stored != null) {
            return try {
                decrypt(Base64.decode(stored, Base64.NO_WRAP))
            } catch (error: Exception) {
                throw IllegalStateException("The vault key is unavailable; restore the device key before opening Velo.", error)
            }
        }
        val passphrase = ByteArray(32).also(random::nextBytes)
        val wrapped = encrypt(passphrase)
        check(preferences.edit().putString(DB_PASSPHRASE, Base64.encodeToString(wrapped, Base64.NO_WRAP)).commit()) {
            "Could not persist the wrapped vault passphrase"
        }
        passphrase.fill(0)
        // The caller needs the original bytes; generate a second copy before clearing the temporary one.
        return decrypt(wrapped)
    }

    fun encrypt(plain: ByteArray): ByteArray {
        val iv = ByteArray(GCM_IV_SIZE).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_SIZE, iv))
        val encrypted = cipher.doFinal(plain)
        return byteArrayOf(FORMAT_VERSION) + iv + encrypted
    }

    fun decrypt(stored: ByteArray): ByteArray {
        require(stored.size > 1 + GCM_IV_SIZE + GCM_TAG_SIZE) { "Invalid encrypted value" }
        require(stored[0] == FORMAT_VERSION) { "Unsupported encryption format" }
        val iv = stored.copyOfRange(1, 1 + GCM_IV_SIZE)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_SIZE, iv))
        return cipher.doFinal(stored, 1 + GCM_IV_SIZE, stored.size - 1 - GCM_IV_SIZE)
    }

    fun encryptFile(source: File, destination: File) {
        val plain = source.readBytes()
        try {
            destination.parentFile?.mkdirs()
            val temporary = File(destination.parentFile, destination.name + ".tmp")
            temporary.writeBytes(encrypt(plain))
            if (!temporary.renameTo(destination)) {
                temporary.copyTo(destination, overwrite = true)
                temporary.delete()
            }
        } finally {
            plain.fill(0)
        }
    }

    fun decryptFile(source: File): ByteArray = decrypt(source.readBytes())

    fun makePinHash(pin: String): String {
        require(pin.length in 4..8 && pin.all { it.isDigit() }) { "PIN must contain 4 to 8 digits" }
        val salt = ByteArray(16).also(random::nextBytes)
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(salt, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(digest.digest(), Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, encoded: String?): Boolean {
        if (encoded == null) return false
        val parts = encoded.split(':')
        if (parts.size != 2) return false
        return try {
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expected = Base64.decode(parts[1], Base64.NO_WRAP)
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(salt)
            digest.update(pin.toByteArray(Charsets.UTF_8))
            MessageDigest.isEqual(expected, digest.digest())
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val KEY_ALIAS = "velo_vault_keystore_key_v1"
        private const val DB_PASSPHRASE = "wrapped_database_passphrase"
        private const val FORMAT_VERSION: Byte = 1
        private const val GCM_IV_SIZE = 12
        private const val GCM_TAG_SIZE = 128
    }
}
