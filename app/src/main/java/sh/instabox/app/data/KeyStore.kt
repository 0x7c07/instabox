package sh.instabox.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore as JceKeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class KeyStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("instabox", Context.MODE_PRIVATE)

    var apiKey: String?
        get() {
            prefs.getString(KEY_CIPHER, null)?.let { encoded ->
                val decrypted = runCatching { decrypt(encoded) }
                decrypted.getOrNull()?.let { return it }
                // Keep the ciphertext on transient Keystore errors; only drop it when it is
                // provably unusable (bad padding/tag or malformed encoding).
                val cause = decrypted.exceptionOrNull()
                if (cause is AEADBadTagException || cause is IllegalArgumentException) {
                    prefs.edit().remove(KEY_CIPHER).apply()
                }
            }
            // Migrate a key stored in plaintext by earlier versions.
            val legacy = prefs.getString(KEY_LEGACY, null) ?: return null
            runCatching { apiKey = legacy }
            return legacy
        }
        set(value) {
            val editor = prefs.edit()
            if (value.isNullOrBlank()) {
                editor.remove(KEY_CIPHER).remove(KEY_LEGACY)
            } else {
                editor.putString(KEY_CIPHER, encrypt(value)).remove(KEY_LEGACY)
            }
            editor.apply()
        }

    private fun secretKey(): SecretKey {
        val keyStore = JceKeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? JceKeyStore.SecretKeyEntry)?.secretKey?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + ciphertext
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        require(combined.size > IV_SIZE) { "invalid encrypted key" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(GCM_TAG_BITS, combined, 0, IV_SIZE),
        )
        return String(cipher.doFinal(combined, IV_SIZE, combined.size - IV_SIZE), Charsets.UTF_8)
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "instabox_api_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val GCM_TAG_BITS = 128
        const val KEY_CIPHER = "api_key_cipher"
        const val KEY_LEGACY = "api_key"
    }
}
