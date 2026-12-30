package com.saurav.pixelmusic.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.saurav.pixelmusic.ui.blur.BlurQuality
import com.saurav.pixelmusic.ui.blur.DefaultBlurQuality
import com.saurav.pixelmusic.ui.motion.DefaultUiBlurStrengthPx
import com.saurav.pixelmusic.ui.motion.DefaultUiCornerRadiusPx
import com.saurav.pixelmusic.ui.motion.MaxUiBlurStrengthPx
import com.saurav.pixelmusic.ui.motion.MaxUiCornerRadiusPx
import com.saurav.pixelmusic.ui.motion.MinUiBlurStrengthPx
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ThemePreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val PLAYER_THEME_PREFERENCE = stringPreferencesKey("player_theme_preference_v2")
        val ALBUM_ART_PALETTE_STYLE = stringPreferencesKey("album_art_palette_style_v1")
        val ALBUM_ART_COLOR_ACCURACY = intPreferencesKey("album_art_color_accuracy_v1")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val COLOR_PALETTE_PREFERENCE = stringPreferencesKey("color_palette_preference")
        val APP_FONT_PREFERENCE = stringPreferencesKey("app_font_preference")
        val AMOLED_BLACK_MODE = booleanPreferencesKey("amoled_black_mode")
        val UI_CORNER_RADIUS_PX = floatPreferencesKey("ui_corner_radius_px")
        val UI_BLUR_ENABLED = booleanPreferencesKey("ui_blur_enabled")
        val UI_PROGRESSIVE_BLUR_ENABLED = booleanPreferencesKey("ui_progressive_blur_enabled")
        val UI_BLUR_QUALITY = stringPreferencesKey("ui_blur_quality")
        val UI_BLUR_STRENGTH_PX = floatPreferencesKey("ui_blur_strength_px")
        val UI_ANIMATION_ENABLED = booleanPreferencesKey("ui_animation_enabled")
        val UI_ANIMATION_SPEED = floatPreferencesKey("ui_animation_speed")
        val UI_MOTION_CURVES = stringPreferencesKey("ui_motion_curves")
    }

    val appThemeModeFlow: Flow<String> = dataStore.data.map { preferences ->
        preferences[Keys.APP_THEME_MODE] ?: AppThemeMode.DARK
    }

    val appFontModeFlow: Flow<String> = dataStore.data.map { preferences ->
        preferences[Keys.APP_FONT_PREFERENCE] ?: AppFontMode.APP_DEFAULT
    }

    val playerThemePreferenceFlow: Flow<String> = dataStore.data.map { preferences ->
        preferences[Keys.PLAYER_THEME_PREFERENCE] ?: ThemePreference.ALBUM_ART
    }

    val colorPalettePreferenceFlow: Flow<String> = dataStore.data.map { preferences ->
        preferences[Keys.COLOR_PALETTE_PREFERENCE] ?: "DYNAMIC"
    }

    val albumArtPaletteStyleFlow: Flow<AlbumArtPaletteStyle> = dataStore.data.map { preferences ->
        AlbumArtPaletteStyle.fromStorageKey(preferences[Keys.ALBUM_ART_PALETTE_STYLE])
    }

    val albumArtColorAccuracyFlow: Flow<Int> = dataStore.data.map { preferences ->
        AlbumArtColorAccuracy.clamp(preferences[Keys.ALBUM_ART_COLOR_ACCURACY] ?: AlbumArtColorAccuracy.DEFAULT)
    }

    suspend fun setAppFontMode(fontMode: String) =
        dataStore.edit { preferences ->
            preferences[Keys.APP_FONT_PREFERENCE] = fontMode
        }

    suspend fun setPlayerThemePreference(themeMode: String) =
        dataStore.edit { preferences ->
            preferences[Keys.PLAYER_THEME_PREFERENCE] = themeMode
        }

    val amoledBlackModeFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[Keys.AMOLED_BLACK_MODE] ?: true
    }

    suspend fun setAmoledBlackMode(enabled: Boolean) =
        dataStore.edit { preferences ->
            preferences[Keys.AMOLED_BLACK_MODE] = enabled
        }

    suspend fun setAppThemeMode(themeMode: String) =
        dataStore.edit { preferences ->
            preferences[Keys.APP_THEME_MODE] = themeMode
        }

    suspend fun setColorPalettePreference(palette: String) =
        dataStore.edit { preferences ->
            preferences[Keys.COLOR_PALETTE_PREFERENCE] = palette
        }

    suspend fun initializeAppThemeMode(themeMode: String) =
        dataStore.edit { preferences ->
            if (preferences[Keys.APP_THEME_MODE] == null) {
                preferences[Keys.APP_THEME_MODE] = themeMode
            }
        }

    suspend fun setAlbumArtPaletteStyle(style: AlbumArtPaletteStyle) =
        dataStore.edit { preferences ->
            preferences[Keys.ALBUM_ART_PALETTE_STYLE] = style.storageKey
        }

    suspend fun setAlbumArtColorAccuracy(level: Int) =
        dataStore.edit { preferences ->
            preferences[Keys.ALBUM_ART_COLOR_ACCURACY] = AlbumArtColorAccuracy.clamp(level)
        }

    suspend fun setAlbumArtPaletteSettings(
        style: AlbumArtPaletteStyle,
        accuracyLevel: Int
    ) = dataStore.edit { preferences ->
        preferences[Keys.ALBUM_ART_PALETTE_STYLE] = style.storageKey
        preferences[Keys.ALBUM_ART_COLOR_ACCURACY] = AlbumArtColorAccuracy.clamp(accuracyLevel)
    }

    val uiCornerRadiusPxFlow: Flow<Float> = dataStore.data.map { preferences ->
        (preferences[Keys.UI_CORNER_RADIUS_PX] ?: DefaultUiCornerRadiusPx).coerceIn(0f, MaxUiCornerRadiusPx)
    }

    val uiBlurEnabledFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[Keys.UI_BLUR_ENABLED] ?: true
    }

    val uiProgressiveBlurEnabledFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[Keys.UI_PROGRESSIVE_BLUR_ENABLED] ?: true
    }

    val uiBlurQualityFlow: Flow<BlurQuality> = dataStore.data.map { preferences ->
        preferences[Keys.UI_BLUR_QUALITY]?.let { raw ->
            runCatching { BlurQuality.valueOf(raw) }.getOrNull()
        } ?: DefaultBlurQuality
    }

    val uiBlurStrengthPxFlow: Flow<Float> = dataStore.data.map { preferences ->
        (preferences[Keys.UI_BLUR_STRENGTH_PX] ?: DefaultUiBlurStrengthPx)
            .coerceIn(MinUiBlurStrengthPx, MaxUiBlurStrengthPx)
    }

    val uiAnimationEnabledFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[Keys.UI_ANIMATION_ENABLED] ?: true
    }

    val uiAnimationSpeedFlow: Flow<Float> = dataStore.data.map { preferences ->
        (preferences[Keys.UI_ANIMATION_SPEED] ?: 1f).coerceIn(0.5f, 2f)
    }

    val uiMotionCurvesFlow: Flow<String> = dataStore.data.map { preferences ->
        preferences[Keys.UI_MOTION_CURVES] ?: ""
    }

    suspend fun setUiCornerRadiusPx(radiusPx: Float) = dataStore.edit { preferences ->
        preferences[Keys.UI_CORNER_RADIUS_PX] = radiusPx.coerceIn(0f, MaxUiCornerRadiusPx)
    }

    suspend fun setUiBlurEnabled(enabled: Boolean) = dataStore.edit { preferences ->
        preferences[Keys.UI_BLUR_ENABLED] = enabled
    }

    suspend fun setUiProgressiveBlurEnabled(enabled: Boolean) = dataStore.edit { preferences ->
        preferences[Keys.UI_PROGRESSIVE_BLUR_ENABLED] = enabled
    }

    suspend fun setUiBlurQuality(quality: BlurQuality) = dataStore.edit { preferences ->
        preferences[Keys.UI_BLUR_QUALITY] = quality.name
    }

    suspend fun setUiBlurStrengthPx(strengthPx: Float) = dataStore.edit { preferences ->
        preferences[Keys.UI_BLUR_STRENGTH_PX] = strengthPx.coerceIn(MinUiBlurStrengthPx, MaxUiBlurStrengthPx)
    }

    suspend fun resetUiBlurSettings() = dataStore.edit { preferences ->
        preferences[Keys.UI_BLUR_ENABLED] = true
        preferences[Keys.UI_PROGRESSIVE_BLUR_ENABLED] = true
        preferences[Keys.UI_BLUR_QUALITY] = DefaultBlurQuality.name
        preferences[Keys.UI_BLUR_STRENGTH_PX] = DefaultUiBlurStrengthPx
    }

    suspend fun setUiAnimationEnabled(enabled: Boolean) = dataStore.edit { preferences ->
        preferences[Keys.UI_ANIMATION_ENABLED] = enabled
    }

    suspend fun setUiAnimationSpeed(speed: Float) = dataStore.edit { preferences ->
        preferences[Keys.UI_ANIMATION_SPEED] = speed.coerceIn(0.5f, 2f)
    }

    suspend fun setUiMotionCurves(encoded: String) = dataStore.edit { preferences ->
        preferences[Keys.UI_MOTION_CURVES] = encoded
    }
}
