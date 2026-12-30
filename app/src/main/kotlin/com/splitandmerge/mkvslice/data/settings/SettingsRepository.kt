package com.splitandmerge.mkvslice.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

interface SettingsRepository {
    val settingsFlow: Flow<SettingsState>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setLook(look: AppLook) = Unit
    suspend fun setColor(color: Int) = Unit
    suspend fun setTourSeen() = Unit
    suspend fun setStarAsked(versionCode: Int) = Unit
    suspend fun setIconDesign(design: IconDesign) = Unit
    suspend fun setDefaultCapGb(capGb: Double)
    suspend fun setImproveReliability(improve: Boolean)
    suspend fun setKeepScreenOn(keep: Boolean)
    suspend fun setDefaultOutputFolderUri(uri: String)
    suspend fun setLastOfferedVersionCode(versionCode: Int)
    suspend fun setSmoothPixelsPerSecond(pixels: Long) = Unit

    /** The AV1 decoder that a trial found fastest for videos of this [kind], if there was one. */
    suspend fun getAv1Decoder(kind: String): String? = null
    suspend fun setAv1Decoder(kind: String, decoder: String) = Unit
}

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : SettingsRepository {

    private object PreferencesKeys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LOOK = stringPreferencesKey("look")
        val COLOR = intPreferencesKey("color")
        val TOUR_SEEN = booleanPreferencesKey("tour_seen")
        val STAR_ASKED_VERSION_CODE = intPreferencesKey("star_asked_version_code")
        val ICON_DESIGN = stringPreferencesKey("icon_design")
        val DEFAULT_CAP_GB = doublePreferencesKey("default_cap_gb")
        val IMPROVE_RELIABILITY = booleanPreferencesKey("improve_reliability")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val DEFAULT_OUTPUT_FOLDER_URI = stringPreferencesKey("default_output_folder_uri")
        val LAST_OFFERED_VERSION_CODE = intPreferencesKey("last_offered_version_code")
        val SMOOTH_PIXELS_PER_SECOND = longPreferencesKey("smooth_pixels_per_second")
    }

    override val settingsFlow: Flow<SettingsState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val themeModeStr = preferences[PreferencesKeys.THEME_MODE]
            val themeMode = when (themeModeStr) {
                "DYNAMIC" -> ThemeMode.SYSTEM
                "AMOLED" -> ThemeMode.DARK
                "LIGHT" -> ThemeMode.LIGHT
                "DARK" -> ThemeMode.DARK
                null -> ThemeMode.SYSTEM
                else -> {
                    try {
                        ThemeMode.valueOf(themeModeStr)
                    } catch (e: IllegalArgumentException) {
                        ThemeMode.SYSTEM
                    }
                }
            }
            SettingsState(
                themeMode = themeMode,
                defaultCapGb = preferences[PreferencesKeys.DEFAULT_CAP_GB] ?: 9.0,
                improveReliability = preferences[PreferencesKeys.IMPROVE_RELIABILITY] ?: true,
                keepScreenOn = preferences[PreferencesKeys.KEEP_SCREEN_ON] ?: false,
                defaultOutputFolderUri = preferences[PreferencesKeys.DEFAULT_OUTPUT_FOLDER_URI] ?: "",
                lastOfferedVersionCode = preferences[PreferencesKeys.LAST_OFFERED_VERSION_CODE] ?: 0,
                smoothPixelsPerSecond = preferences[PreferencesKeys.SMOOTH_PIXELS_PER_SECOND] ?: 0L,
                look = AppLook.entries.find { it.name == preferences[PreferencesKeys.LOOK] } ?: AppLook.CLASSIC,
                color = preferences[PreferencesKeys.COLOR],
                isTourSeen = preferences[PreferencesKeys.TOUR_SEEN] ?: false,
                starAskedVersionCode = preferences[PreferencesKeys.STAR_ASKED_VERSION_CODE] ?: 0,
                iconDesign = IconDesign.entries.find { it.name == preferences[PreferencesKeys.ICON_DESIGN] } ?: IconDesign.FILM
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setLook(look: AppLook) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.LOOK] = look.name
        }
    }

    override suspend fun setColor(color: Int) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.COLOR] = color
        }
    }

    override suspend fun setTourSeen() {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.TOUR_SEEN] = true
        }
    }

    override suspend fun setStarAsked(versionCode: Int) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.STAR_ASKED_VERSION_CODE] = versionCode
        }
    }

    override suspend fun setIconDesign(design: IconDesign) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.ICON_DESIGN] = design.name
        }
    }

    override suspend fun setDefaultCapGb(capGb: Double) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.DEFAULT_CAP_GB] = capGb
        }
    }

    override suspend fun setImproveReliability(improve: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.IMPROVE_RELIABILITY] = improve
        }
    }

    override suspend fun setKeepScreenOn(keep: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.KEEP_SCREEN_ON] = keep
        }
    }

    override suspend fun setDefaultOutputFolderUri(uri: String) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.DEFAULT_OUTPUT_FOLDER_URI] = uri
        }
    }

    override suspend fun setLastOfferedVersionCode(versionCode: Int) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_OFFERED_VERSION_CODE] = versionCode
        }
    }

    override suspend fun setSmoothPixelsPerSecond(pixels: Long) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.SMOOTH_PIXELS_PER_SECOND] = pixels
        }
    }

    override suspend fun getAv1Decoder(kind: String): String? =
        dataStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.first()[av1DecoderKey(kind)]

    override suspend fun setAv1Decoder(kind: String, decoder: String) {
        dataStore.edit { preferences ->
            preferences[av1DecoderKey(kind)] = decoder
        }
    }

    private fun av1DecoderKey(kind: String) = stringPreferencesKey("av1_decoder_$kind")
}
