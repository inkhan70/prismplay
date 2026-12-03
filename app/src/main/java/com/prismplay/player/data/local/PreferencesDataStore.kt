package com.prismplay.player.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prismplay.player.data.PlayerPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "prismplay_prefs")

class PreferencesDataStore(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback")
        val BACKGROUND_AUDIO = booleanPreferencesKey("background_audio")
        val SOFTWARE_FALLBACK = booleanPreferencesKey("software_fallback")
        val SEEK_INCREMENT_SEC = intPreferencesKey("seek_increment_sec")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_INDEX = intPreferencesKey("eq_preset_index")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val LOUDNESS_GAIN = intPreferencesKey("loudness_gain")
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.dataStore.data.map { prefs ->
        PlayerPreferences(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            resumePlayback = prefs[Keys.RESUME_PLAYBACK] ?: true,
            backgroundAudioEnabled = prefs[Keys.BACKGROUND_AUDIO] ?: true,
            preferSoftwareFallback = prefs[Keys.SOFTWARE_FALLBACK] ?: true,
            seekIncrementSeconds = prefs[Keys.SEEK_INCREMENT_SEC] ?: 10,
            defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPresetIndex = prefs[Keys.EQ_PRESET_INDEX] ?: -1,
            bassBoostStrength = prefs[Keys.BASS_BOOST] ?: 0,
            loudnessGainMb = prefs[Keys.LOUDNESS_GAIN] ?: 0
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setResumePlayback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RESUME_PLAYBACK] = enabled }
    }

    suspend fun setBackgroundAudio(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKGROUND_AUDIO] = enabled }
    }

    suspend fun setSoftwareFallback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOFTWARE_FALLBACK] = enabled }
    }

    suspend fun setSeekIncrementSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.SEEK_INCREMENT_SEC] = seconds }
    }

    suspend fun setDefaultSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.DEFAULT_SPEED] = speed }
    }

    suspend fun setEqualizerSettings(
        enabled: Boolean,
        presetIndex: Int,
        bassBoostStrength: Int,
        loudnessGainMb: Int
    ) {
        context.dataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_PRESET_INDEX] = presetIndex
            it[Keys.BASS_BOOST] = bassBoostStrength
            it[Keys.LOUDNESS_GAIN] = loudnessGainMb
        }
    }
}
