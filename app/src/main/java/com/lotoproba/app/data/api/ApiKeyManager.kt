package com.lotoproba.app.data.api

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.lotoproba.app.BuildConfig

/**
 * Gestionnaire sécurisé de la clé API Gemini via EncryptedSharedPreferences + MasterKey.
 */
@Suppress("DEPRECATION")
class ApiKeyManager(context: Context) {

    private val appContext = context.applicationContext
    private var encryptedActive = false

    private val prefs: SharedPreferences = createSecurePrefs()

    companion object {
        private const val TAG = "ApiKeyManager"
        private const val PREFS_NAME = "loto_proba_ai_secure_prefs"
        private const val FALLBACK_PREFS_NAME = "loto_proba_ai_prefs_fallback"
        private const val KEY_CUSTOM_API_KEY = "custom_gemini_api_key"
    }

    private fun createSecurePrefs(): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val encrypted = EncryptedSharedPreferences.create(
                appContext,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            encryptedActive = true
            encrypted
        } catch (e: Throwable) {
            // Uniquement en environnement sans AndroidKeyStore matériel/émulé (ex. tests JVM Robolectric)
            Log.w(TAG, "AndroidKeyStore indisponible, bascule vers stockage privé local de test", e)
            encryptedActive = false
            appContext.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun isEncryptedStorageActive(): Boolean = encryptedActive

    fun getEffectiveApiKey(): String {
        val customKey = getCustomApiKey()
        if (customKey.isNotEmpty()) {
            return customKey
        }
        return try {
            BuildConfig.GEMINI_API_KEY.trim()
        } catch (_: Throwable) {
            ""
        }
    }

    fun getCustomApiKey(): String {
        return prefs.getString(KEY_CUSTOM_API_KEY, "")?.trim().orEmpty()
    }

    fun setCustomApiKey(key: String) {
        val sanitized = key.trim().filter { !it.isISOControl() }
        prefs.edit().putString(KEY_CUSTOM_API_KEY, sanitized).apply()
    }

    fun hasCustomApiKey(): Boolean {
        return getCustomApiKey().isNotEmpty()
    }

    fun isKeyConfigured(): Boolean {
        val key = getEffectiveApiKey()
        return key.isNotEmpty() &&
            !key.contains("MY_GEMINI_API_KEY", ignoreCase = true) &&
            !key.contains("unused", ignoreCase = true)
    }

    fun clearCustomApiKey() {
        prefs.edit().remove(KEY_CUSTOM_API_KEY).apply()
    }
}
