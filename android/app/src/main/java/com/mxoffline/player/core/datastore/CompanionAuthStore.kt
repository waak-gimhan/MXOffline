package com.mxoffline.player.core.datastore

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

data class CompanionSessionState(
    val serverBaseUrl: String = DEFAULT_COMPANION_URL,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val userEmail: String? = null,
    val userDisplayName: String? = null,
) {
    val isSignedIn: Boolean get() = !accessToken.isNullOrBlank()

    companion object {
        const val DEFAULT_COMPANION_URL = "http://10.0.2.2:8000"
    }
}

@Singleton
class CompanionAuthStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("mx_companion_auth", Context.MODE_PRIVATE)
    private val _session = MutableStateFlow(readSession())
    val session: StateFlow<CompanionSessionState> = _session.asStateFlow()

    fun setServerBaseUrl(url: String) {
        val cleaned = url.trim().trimEnd('/').ifBlank { CompanionSessionState.DEFAULT_COMPANION_URL }
        prefs.edit().putString(KEY_SERVER_URL, cleaned).apply()
        _session.value = _session.value.copy(serverBaseUrl = cleaned)
    }

    fun saveSession(
        accessToken: String,
        refreshToken: String,
        email: String,
        displayName: String,
    ) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, encryptOrPlain(accessToken))
            .putString(KEY_REFRESH_TOKEN, encryptOrPlain(refreshToken))
            .putString(KEY_USER_EMAIL, email)
            .putString(KEY_USER_DISPLAY_NAME, displayName)
            .apply()
        _session.value = _session.value.copy(
            accessToken = accessToken,
            refreshToken = refreshToken,
            userEmail = email,
            userDisplayName = displayName,
        )
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_DISPLAY_NAME)
            .apply()
        _session.value = _session.value.copy(
            accessToken = null,
            refreshToken = null,
            userEmail = null,
            userDisplayName = null,
        )
    }

    private fun readSession(): CompanionSessionState {
        val url = prefs.getString(KEY_SERVER_URL, null)
            ?.takeIf { it.isNotBlank() }
            ?: CompanionSessionState.DEFAULT_COMPANION_URL
        val access = prefs.getString(KEY_ACCESS_TOKEN, null)?.let(::decryptOrPlain)
        val refresh = prefs.getString(KEY_REFRESH_TOKEN, null)?.let(::decryptOrPlain)
        val email = prefs.getString(KEY_USER_EMAIL, null)
        val display = prefs.getString(KEY_USER_DISPLAY_NAME, null)
        return CompanionSessionState(
            serverBaseUrl = url,
            accessToken = access,
            refreshToken = refresh,
            userEmail = email,
            userDisplayName = display,
        )
    }

    private fun encryptOrPlain(value: String): String {
        val key = getOrCreateAesKey() ?: return "plain:$value"
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            "gcm:$ivB64:$dataB64"
        }.getOrElse { "plain:$value" }
    }

    private fun decryptOrPlain(stored: String): String? {
        if (stored.startsWith("plain:")) return stored.removePrefix("plain:")
        if (!stored.startsWith("gcm:")) return stored
        val parts = stored.split(":")
        if (parts.size != 3) return null
        val key = getOrCreateAesKey() ?: return null
        return runCatching {
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    private fun getOrCreateAesKey(): SecretKey? = runCatching {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generator.generateKey()
        }
    }.getOrNull()

    companion object {
        private const val KEY_ALIAS = "mx_offline_token_key"
        private const val KEY_SERVER_URL = "server_base_url"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_DISPLAY_NAME = "user_display_name"
    }
}
