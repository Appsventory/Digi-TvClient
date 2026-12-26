package com.appsventory.digiapps.digitv.data.digitv

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import java.security.SecureRandom

/**
 * Penyimpanan kredensial perangkat.
 * Saat ini memakai SharedPreferences MODE_PRIVATE.
 * Untuk production, ganti ke EncryptedSharedPreferences (androidx.security:security-crypto).
 */
class SecureCredentialsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOrCreateInstallationKey(): String {
        val existing = prefs.getString(KEY_INSTALLATION, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = generateUrlSafeKey(40)
        prefs.edit().putString(KEY_INSTALLATION, generated).apply()
        return generated
    }

    fun getDeviceKey(): String? = prefs.getString(KEY_DEVICE, null)?.takeIf { it.isNotBlank() }

    fun saveDeviceKey(key: String) {
        prefs.edit().putString(KEY_DEVICE, key).apply()
    }

    fun clearDeviceKey() {
        prefs.edit().remove(KEY_DEVICE).apply()
    }

    fun getAccountStatus(): String = prefs.getString(KEY_ACCOUNT_STATUS, "") ?: ""

    fun saveAccountStatus(status: String) {
        prefs.edit().putString(KEY_ACCOUNT_STATUS, status).apply()
    }

    fun getDeviceId(): String? = prefs.getString(KEY_DEVICE_ID, null)

    fun saveDeviceId(id: String) {
        prefs.edit().putString(KEY_DEVICE_ID, id).apply()
    }

    fun isLoggedIn(): Boolean = !getDeviceKey().isNullOrBlank()

    fun clearSession() {
        prefs.edit()
            .remove(KEY_DEVICE)
            .remove(KEY_DEVICE_ID)
            .remove(KEY_ACCOUNT_STATUS)
            .apply()
    }

    private fun generateUrlSafeKey(byteLength: Int): String {
        val bytes = ByteArray(byteLength)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            .take(128)
            .ifBlank { "inst-${System.currentTimeMillis()}" }
    }

    companion object {
        private const val PREFS_NAME = "digitv_secure_creds"
        private const val KEY_INSTALLATION = "installation_key"
        private const val KEY_DEVICE = "device_key"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_ACCOUNT_STATUS = "account_status"
    }
}
