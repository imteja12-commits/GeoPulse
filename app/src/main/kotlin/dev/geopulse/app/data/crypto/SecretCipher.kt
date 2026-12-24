package dev.geopulse.app.data.crypto

import android.content.Context
import android.util.Base64
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

interface SecretCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(ciphertext: String): String
}

/**
 * Encrypts sensitive destination credentials using Google Tink AES256-GCM
 * backed by the Android Keystore hardware-backed master key.
 */
@Singleton
class AndroidKeystoreTinkCipher @Inject constructor(
    @ApplicationContext private val context: Context,
) : SecretCipher {

    private val aead: Aead by lazy {
        AeadConfig.register()
        val keysetHandle = AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, PREF_FILE_NAME)
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
        keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    override fun encrypt(plaintext: String): String {
        val bytes = aead.encrypt(
            plaintext.toByteArray(StandardCharsets.UTF_8),
            ASSOCIATED_DATA,
        )
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    override fun decrypt(ciphertext: String): String {
        val decoded = Base64.decode(ciphertext, Base64.NO_WRAP)
        val plainBytes = aead.decrypt(decoded, ASSOCIATED_DATA)
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    companion object {
        private const val KEYSET_NAME = "geopulse_tink_keyset"
        private const val PREF_FILE_NAME = "geopulse_tink_prefs"
        private const val MASTER_KEY_URI = "android-keystore://geopulse_master_key"
        private val ASSOCIATED_DATA = "GeoPulseCredentialsV1".toByteArray(StandardCharsets.UTF_8)
    }
}
