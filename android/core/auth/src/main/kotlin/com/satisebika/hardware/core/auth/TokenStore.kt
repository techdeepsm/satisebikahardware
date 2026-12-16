package com.satisebika.hardware.core.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/** The sign-in kept on the phone between app launches. */
@Serializable
internal data class StoredSession(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    /** Seconds since 1970 when [accessToken] stops working. */
    @SerialName("expires_at") val expiresAt: Long,
    val account: AdminAccountDto,
)

internal interface TokenStore {
    fun read(): StoredSession?

    /** Saves [session], or forgets the saved one when it is null. */
    fun write(session: StoredSession?)
}

/**
 * Keeps the sign-in encrypted with a key that lives in the phone's Android Keystore and can't
 * be copied off it. If the key is gone or the data can't be read (a backup restored on a new
 * phone, a reset keystore), the saved sign-in is dropped and the admin simply signs in again.
 */
@Singleton
internal class KeystoreTokenStore @Inject constructor(
    @ApplicationContext context: Context,
) : TokenStore {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun read(): StoredSession? {
        val saved = prefs.getString(KEY, null) ?: return null
        return try {
            json.decodeFromString(StoredSession.serializer(), decrypt(saved))
        } catch (e: Exception) {
            // Unreadable for any reason: forget it rather than crash; the admin signs in again.
            write(null)
            null
        }
    }

    override fun write(session: StoredSession?) {
        val editor = prefs.edit()
        if (session == null) {
            editor.remove(KEY)
        } else {
            editor.putString(KEY, encrypt(json.encodeToString(StoredSession.serializer(), session)))
        }
        editor.apply()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val sealed = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val sealed = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
        return String(cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES), Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFS = "admin_session"
        const val KEY = "session"
        const val ALIAS = "satisebika_admin_session"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val KEY_BITS = 256
    }
}
