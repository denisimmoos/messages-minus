package com.redpantyhose.messages_minus.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The PIN automatic backups are encrypted with (#17). A background worker
 * cannot ask for a PIN, so the one entered when automatic backups are turned
 * on is kept here, sealed with a key in the Android Keystore that never
 * leaves this phone. The backup files themselves are ordinary PIN backups:
 * they open anywhere with the PIN, never with this key.
 */
object BackupPinVault {

    private const val PREFS = "backup_pin_vault"
    private const val KEY_SEALED = "sealed_pin"
    private const val KEY_ALIAS = "messages_backup_pin_vault"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun store(context: Context, pin: String): Boolean = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = seal(cipher.iv, cipher.doFinal(pin.toByteArray(Charsets.UTF_8)))
        prefs(context).edit().putString(KEY_SEALED, sealed).apply()
    }.isSuccess

    /** The stored PIN, or null when none is stored or it can no longer be opened. */
    fun load(context: Context): String? = runCatching {
        val (iv, data) = unseal(prefs(context).getString(KEY_SEALED, null) ?: return null) ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        }
        String(cipher.doFinal(data), Charsets.UTF_8).takeIf { BackupCrypto.isValidPin(it) }
    }.getOrNull()

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_SEALED).apply()
    }

    /** "iv.ciphertext", both Base64: the stored form, testable without a Keystore. */
    internal fun seal(iv: ByteArray, data: ByteArray): String =
        Base64.encodeToString(iv, Base64.NO_WRAP) + "." + Base64.encodeToString(data, Base64.NO_WRAP)

    internal fun unseal(sealed: String): Pair<ByteArray, ByteArray>? {
        val parts = sealed.split('.')
        if (parts.size != 2 || parts.any { it.isEmpty() }) return null
        return runCatching {
            Base64.decode(parts[0], Base64.NO_WRAP) to Base64.decode(parts[1], Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }
}
