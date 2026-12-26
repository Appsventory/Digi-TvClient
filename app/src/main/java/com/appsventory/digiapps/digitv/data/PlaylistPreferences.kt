package com.appsventory.digiapps.digitv.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.appsventory.digiapps.digitv.ui.theme.AccentTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("playlist_prefs")

class PlaylistPreferences(private val context: Context) {
    private val KEY_URL = stringPreferencesKey("last_playlist_url")
    private val KEY_LAST_CHANNEL_ID = stringPreferencesKey("last_channel_id")
    private val KEY_EPG_URL = stringPreferencesKey("epg_url")
    private val KEY_VIDEO_QUALITY = stringPreferencesKey("video_quality")
    private val KEY_BUFFER_DELAY_SECONDS = intPreferencesKey("buffer_delay_seconds")
    private val KEY_ACCENT_THEME = stringPreferencesKey("accent_theme")
    private val KEY_ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")

    // Dual mode (DigiTV Lab)
    private val KEY_SOURCE_MODE = stringPreferencesKey("source_mode")
    private val KEY_API_ORIGIN = stringPreferencesKey("api_origin")
    private val KEY_DIGI_USERNAME = stringPreferencesKey("digi_username")
    // Password & device_key are NOT stored in DataStore.
    // device_key + installation_key should use EncryptedSharedPreferences (next phase).

    val epgUrl: Flow<String> = context.dataStore.data.map { prefs -> prefs[KEY_EPG_URL] ?: "" }
    suspend fun saveEpgUrl(url: String) {
        context.dataStore.edit { prefs -> prefs[KEY_EPG_URL] = url }
    }

    val lastChannelId: Flow<String?> = context.dataStore.data.map { prefs -> prefs[KEY_LAST_CHANNEL_ID] }
    suspend fun saveLastChannelId(id: String) {
        context.dataStore.edit { prefs -> prefs[KEY_LAST_CHANNEL_ID] = id }
    }

    val lastUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_URL] ?: "https://iptv-org.github.io/iptv/countries/id.m3u"
    }
    suspend fun saveUrl(url: String) {
        context.dataStore.edit { prefs -> prefs[KEY_URL] = url }
    }

    val videoQuality: Flow<VideoQuality> = context.dataStore.data.map { prefs ->
        VideoQuality.fromName(prefs[KEY_VIDEO_QUALITY])
    }
    suspend fun saveVideoQuality(quality: VideoQuality) {
        context.dataStore.edit { prefs -> prefs[KEY_VIDEO_QUALITY] = quality.name }
    }

    val bufferDelaySeconds: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[KEY_BUFFER_DELAY_SECONDS] ?: BufferDelayRange.DEFAULT_SECONDS)
            .coerceIn(BufferDelayRange.MIN_SECONDS, BufferDelayRange.MAX_SECONDS)
    }
    suspend fun saveBufferDelaySeconds(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BUFFER_DELAY_SECONDS] =
                seconds.coerceIn(BufferDelayRange.MIN_SECONDS, BufferDelayRange.MAX_SECONDS)
        }
    }

    val accentTheme: Flow<AccentTheme> = context.dataStore.data.map { prefs ->
        AccentTheme.fromId(prefs[KEY_ACCENT_THEME])
    }
    suspend fun saveAccentTheme(theme: AccentTheme) {
        context.dataStore.edit { prefs -> prefs[KEY_ACCENT_THEME] = theme.id }
    }

    /** Default true. Matikan di TV box murah agar awan/Digi tidak digambar ulang terus. */
    val animationsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_ANIMATIONS_ENABLED] ?: true
    }
    suspend fun saveAnimationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_ANIMATIONS_ENABLED] = enabled }
    }

    // --- Dual mode ---
    val sourceMode: Flow<SourceMode> = context.dataStore.data.map { prefs ->
        SourceMode.fromName(prefs[KEY_SOURCE_MODE])
    }
    suspend fun saveSourceMode(mode: SourceMode) {
        context.dataStore.edit { prefs -> prefs[KEY_SOURCE_MODE] = mode.name }
    }

    val apiOrigin: Flow<String> = context.dataStore.data.map { prefs -> prefs[KEY_API_ORIGIN] ?: "" }
    suspend fun saveApiOrigin(origin: String) {
        val cleaned = origin.trim().trimEnd('/')
        context.dataStore.edit { prefs -> prefs[KEY_API_ORIGIN] = cleaned }
    }

    val digiUsername: Flow<String> = context.dataStore.data.map { prefs -> prefs[KEY_DIGI_USERNAME] ?: "" }
    suspend fun saveDigiUsername(username: String) {
        context.dataStore.edit { prefs -> prefs[KEY_DIGI_USERNAME] = username.trim() }
    }
}
