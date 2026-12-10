package com.samirmariotti.cassaforte.crypto

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Gestisce PIN, chiave master e sblocco biometrico.
 *
 * Nel SharedPreferences finiscono solo materiale cifrato:
 * salt PBKDF2, chiave master wrappata con la KEK, eventuale blob biometrico.
 */
class AuthManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("cassaforte_auth", Context.MODE_PRIVATE)

    sealed class UnlockResult {
        data class Success(val masterKey: ByteArray) : UnlockResult()
        data class WrongPin(val attempts: Int, val lockUntil: Long) : UnlockResult()
        data class LockedOut(val lockUntil: Long) : UnlockResult()
    }

    fun isConfigured(): Boolean = prefs.contains(P_SALT) && prefs.contains(P_WRAPPED)

    fun failedAttempts(): Int = prefs.getInt(P_FAILS, 0)

    fun lockUntil(): Long = prefs.getLong(P_LOCK_UNTIL, 0L)

    fun isBiometricEnrolled(): Boolean =
        prefs.getBoolean(P_BIO_ENABLED, false) && prefs.contains(P_BIO_BLOB)

    /** Primo avvio: crea salt, KEK e chiave master. Restituisce la master key (da azzerare). */
    fun setup(pin: CharArray): ByteArray {
        val salt = Crypto.randomBytes(Crypto.SALT_BYTES)
        val kek = Crypto.deriveKey(pin, salt)
        val master = Crypto.randomBytes(Crypto.KEY_BYTES)
        try {
            val wrapped = Crypto.encrypt(kek, master)
            prefs.edit().clear()
                .putString(P_SALT, encode(salt))
                .putString(P_WRAPPED, encode(wrapped))
                .putLong(P_CREATED, System.currentTimeMillis())
                .apply()
            return master
        } finally {
            kek.fill(0)
            salt.fill(0)
        }
    }

    fun unlock(pin: CharArray): UnlockResult {
        val now = System.currentTimeMillis()
        val until = prefs.getLong(P_LOCK_UNTIL, 0L)
        if (until > now) return UnlockResult.LockedOut(until)

        val salt = decode(prefs.getString(P_SALT, null))
        val wrapped = decode(prefs.getString(P_WRAPPED, null))
        if (salt == null || wrapped == null) {
            return UnlockResult.WrongPin(prefs.getInt(P_FAILS, 0), 0L)
        }

        val kek = Crypto.deriveKey(pin, salt)
        return try {
            val master = Crypto.decrypt(kek, wrapped)
            prefs.edit().putInt(P_FAILS, 0).putLong(P_LOCK_UNTIL, 0L).apply()
            UnlockResult.Success(master)
        } catch (t: Throwable) {
            registerFailure()
        } finally {
            kek.fill(0)
            salt.fill(0)
        }
    }

    private fun registerFailure(): UnlockResult {
        val fails = prefs.getInt(P_FAILS, 0) + 1
        val lockUntil = if (fails >= 5) {
            System.currentTimeMillis() + ((fails - 4).coerceAtMost(10) * 30_000L)
        } else 0L
        prefs.edit().putInt(P_FAILS, fails).putLong(P_LOCK_UNTIL, lockUntil).apply()
        return if (lockUntil > 0L) UnlockResult.LockedOut(lockUntil)
        else UnlockResult.WrongPin(fails, 0L)
    }

    fun changePin(currentPin: CharArray, newPin: CharArray): Boolean {
        val result = unlock(currentPin)
        if (result !is UnlockResult.Success) return false
        val master = result.masterKey
        return try {
            val salt = Crypto.randomBytes(Crypto.SALT_BYTES)
            val kek = Crypto.deriveKey(newPin, salt)
            try {
                val wrapped = Crypto.encrypt(kek, master)
                prefs.edit()
                    .putString(P_SALT, encode(salt))
                    .putString(P_WRAPPED, encode(wrapped))
                    .apply()
                true
            } finally {
                kek.fill(0)
                salt.fill(0)
            }
        } finally {
            master.fill(0)
        }
    }

    // ---- Biometria (chiave AES nel Keystore, uso singolo con CryptoObject) ----

    fun biometricEncryptCipher(): Cipher? = try {
        val key = createBiometricKey()
        Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }
    } catch (t: Throwable) {
        null
    }

    fun biometricDecryptCipher(): Cipher? {
        val iv = decode(prefs.getString(P_BIO_IV, null)) ?: return null
        val key = loadBiometricKey() ?: return null
        return try {
            Cipher.getInstance(TRANSFORMATION).apply {
                init(
                    Cipher.DECRYPT_MODE,
                    key,
                    GCMParameterSpec(Crypto.GCM_TAG_BITS, iv)
                )
            }
        } catch (e: KeyPermanentlyInvalidatedException) {
            disableBiometric()
            null
        } catch (t: Throwable) {
            null
        }
    }

    fun saveBiometricEnrollment(cipher: Cipher, masterKey: ByteArray): Boolean = try {
        val blob = cipher.doFinal(masterKey)
        prefs.edit()
            .putString(P_BIO_BLOB, encode(blob))
            .putString(P_BIO_IV, encode(cipher.iv))
            .putBoolean(P_BIO_ENABLED, true)
            .apply()
        true
    } catch (t: Throwable) {
        false
    }

    fun biometricUnlock(cipher: Cipher): ByteArray? {
        val blob = decode(prefs.getString(P_BIO_BLOB, null)) ?: return null
        return try {
            cipher.doFinal(blob)
        } catch (t: Throwable) {
            null
        }
    }

    fun disableBiometric() {
        prefs.edit()
            .remove(P_BIO_BLOB)
            .remove(P_BIO_IV)
            .putBoolean(P_BIO_ENABLED, false)
            .apply()
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(BIO_ALIAS)) ks.deleteEntry(BIO_ALIAS)
        } catch (_: Throwable) {
        }
    }

    private fun loadBiometricKey(): SecretKey? = try {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getEntry(BIO_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
    } catch (t: Throwable) {
        null
    }

    private fun createBiometricKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (ks.containsAlias(BIO_ALIAS)) ks.deleteEntry(BIO_ALIAS)

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val builder = KeyGenParameterSpec.Builder(
            BIO_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG
            )
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }

        generator.init(builder.build())
        return generator.generateKey()
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(value: String?): ByteArray? = try {
        if (value == null) null else Base64.decode(value, Base64.NO_WRAP)
    } catch (t: Throwable) {
        null
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val BIO_ALIAS = "cassaforte_biometric_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        private const val P_SALT = "salt"
        private const val P_WRAPPED = "wrapped_master"
        private const val P_CREATED = "created_at"
        private const val P_FAILS = "failed_attempts"
        private const val P_LOCK_UNTIL = "lock_until"

        private const val P_BIO_ENABLED = "bio_enabled"
        private const val P_BIO_BLOB = "bio_blob"
        private const val P_BIO_IV = "bio_iv"
    }
}
