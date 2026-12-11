package com.mxoffline.player.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mxoffline.player.core.model.OrientationMode
import com.mxoffline.player.core.model.ThemeMode
import com.mxoffline.player.core.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mx_offline_settings",
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_SPEED = floatPreferencesKey("default_playback_speed")
        val DEFAULT_ORIENTATION = stringPreferencesKey("default_orientation")
        val DEFAULT_SUB_LANG = stringPreferencesKey("default_subtitle_language")
        val SUB_FONT_SIZE = floatPreferencesKey("subtitle_font_size_sp")
        val SUB_BOTTOM_PADDING = intPreferencesKey("subtitle_bottom_padding_dp")
        val SUB_COLOR_HEX = longPreferencesKey("subtitle_color_hex")
        val SUB_BG_OPACITY = floatPreferencesKey("subtitle_bg_opacity")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_episode")
        val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback_enabled")
    }

    val preferences: Flow<UserPreferences> = context.settingsDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            defaultOrientation = prefs[Keys.DEFAULT_ORIENTATION]
                ?.let { runCatching { OrientationMode.valueOf(it) }.getOrNull() }
                ?: OrientationMode.AUTO,
            defaultSubtitleLanguage = prefs[Keys.DEFAULT_SUB_LANG] ?: "en",
            subtitleFontSizeSp = prefs[Keys.SUB_FONT_SIZE] ?: 18f,
            subtitleBottomPaddingDp = prefs[Keys.SUB_BOTTOM_PADDING] ?: 32,
            subtitleColorHex = prefs[Keys.SUB_COLOR_HEX] ?: 0xFFFFFFFF,
            subtitleBgOpacity = prefs[Keys.SUB_BG_OPACITY] ?: 0.45f,
            autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            resumePlaybackEnabled = prefs[Keys.RESUME_PLAYBACK] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 4.0f) }
    }

    suspend fun setDefaultOrientation(orientation: OrientationMode) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_ORIENTATION] = orientation.name }
    }

    suspend fun setDefaultSubtitleLanguage(langCode: String) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_SUB_LANG] = langCode.trim().lowercase() }
    }

    suspend fun setSubtitleFontSize(sizeSp: Float) {
        context.settingsDataStore.edit { it[Keys.SUB_FONT_SIZE] = sizeSp.coerceIn(12f, 36f) }
    }

    suspend fun setSubtitleBottomPadding(paddingDp: Int) {
        context.settingsDataStore.edit { it[Keys.SUB_BOTTOM_PADDING] = paddingDp.coerceIn(8, 120) }
    }

    suspend fun setSubtitleColorHex(colorHex: Long) {
        context.settingsDataStore.edit { it[Keys.SUB_COLOR_HEX] = colorHex }
    }

    suspend fun setSubtitleBgOpacity(opacity: Float) {
        context.settingsDataStore.edit { it[Keys.SUB_BG_OPACITY] = opacity.coerceIn(0f, 1f) }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setResumePlaybackEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.RESUME_PLAYBACK] = enabled }
    }
}
