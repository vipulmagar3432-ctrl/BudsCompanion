package com.budscompanion.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.budsDataStore: DataStore<Preferences> by preferencesDataStore(name = "buds_companion_prefs")

class BudsPreferences(private val context: Context) {

    private object Keys {
        val LAST_DEVICE_ADDRESS = stringPreferencesKey("last_device_address")
        val LAST_DEVICE_NAME = stringPreferencesKey("last_device_name")
        val BUD_COLOR_THEME = stringPreferencesKey("bud_color_theme")
        val AUTO_POPUP_ENABLED = booleanPreferencesKey("auto_popup_enabled")
        val SAMPLE_PREVIEW_MODE = booleanPreferencesKey("sample_preview_mode")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val EQ_BASS_BOOST = intPreferencesKey("eq_bass_boost")

        val NOISE_MODE = stringPreferencesKey("noise_mode")
        val AMBIENT_LEVEL = intPreferencesKey("ambient_level")
        val VOICE_DETECT_ENABLED = booleanPreferencesKey("voice_detect_enabled")

        val TOUCH_ENABLED = booleanPreferencesKey("touch_enabled")
        val TOUCH_SINGLE = stringPreferencesKey("touch_single")
        val TOUCH_DOUBLE = stringPreferencesKey("touch_double")
        val TOUCH_TRIPLE = stringPreferencesKey("touch_triple")
        val TOUCH_LONG = stringPreferencesKey("touch_long")

        val LAST_LAT = doublePreferencesKey("last_lat")
        val LAST_LON = doublePreferencesKey("last_lon")
        val LAST_ADDRESS = stringPreferencesKey("last_address")
        val LAST_ACCURACY = floatPreferencesKey("last_accuracy")
        val LAST_LOC_TIME = longPreferencesKey("last_loc_time")
        val LAST_LOC_DEVICE = stringPreferencesKey("last_loc_device")
    }

    val lastDeviceAddress: Flow<String?> = context.budsDataStore.data.map { it[Keys.LAST_DEVICE_ADDRESS] }
    val lastDeviceName: Flow<String?> = context.budsDataStore.data.map { it[Keys.LAST_DEVICE_NAME] }

    val budColorTheme: Flow<BudColorTheme> = context.budsDataStore.data.map { prefs ->
        enumOrDefault(prefs[Keys.BUD_COLOR_THEME], BudColorTheme.GRAPHITE)
    }

    val autoPopupEnabled: Flow<Boolean> = context.budsDataStore.data.map { it[Keys.AUTO_POPUP_ENABLED] ?: true }
    val samplePreviewMode: Flow<Boolean> = context.budsDataStore.data.map { it[Keys.SAMPLE_PREVIEW_MODE] ?: false }

    val eqEnabled: Flow<Boolean> = context.budsDataStore.data.map { it[Keys.EQ_ENABLED] ?: true }
    val eqPreset: Flow<EqPreset> = context.budsDataStore.data.map { prefs ->
        enumOrDefault(prefs[Keys.EQ_PRESET], EqPreset.NORMAL)
    }
    val eqBandLevels: Flow<List<Float>> = context.budsDataStore.data.map { prefs ->
        prefs[Keys.EQ_BANDS_CSV]
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 5 }
            ?: List(5) { 0.5f }
    }
    val eqBassBoost: Flow<Int> = context.budsDataStore.data.map { it[Keys.EQ_BASS_BOOST] ?: 250 }

    val noiseMode: Flow<NoiseControlMode> = context.budsDataStore.data.map { prefs ->
        enumOrDefault(prefs[Keys.NOISE_MODE], NoiseControlMode.OFF)
    }
    val ambientLevel: Flow<Int> = context.budsDataStore.data.map { it[Keys.AMBIENT_LEVEL] ?: 60 }
    val voiceDetectEnabled: Flow<Boolean> = context.budsDataStore.data.map { it[Keys.VOICE_DETECT_ENABLED] ?: false }

    val touchConfig: Flow<TouchMappingConfig> = context.budsDataStore.data.map { prefs ->
        TouchMappingConfig(
            enabled = prefs[Keys.TOUCH_ENABLED] ?: true,
            singlePress = enumOrDefault(prefs[Keys.TOUCH_SINGLE], TouchAction.PLAY_PAUSE),
            doublePress = enumOrDefault(prefs[Keys.TOUCH_DOUBLE], TouchAction.NEXT_TRACK),
            triplePress = enumOrDefault(prefs[Keys.TOUCH_TRIPLE], TouchAction.PREVIOUS_TRACK),
            longPress = enumOrDefault(prefs[Keys.TOUCH_LONG], TouchAction.VOICE_ASSISTANT)
        )
    }

    val lastLocation: Flow<LastKnownLocation?> = context.budsDataStore.data.map { prefs ->
        val lat = prefs[Keys.LAST_LAT] ?: return@map null
        val lon = prefs[Keys.LAST_LON] ?: return@map null
        LastKnownLocation(
            latitude = lat,
            longitude = lon,
            address = prefs[Keys.LAST_ADDRESS] ?: "Unknown street address",
            accuracyMeters = prefs[Keys.LAST_ACCURACY] ?: 0f,
            timestampMillis = prefs[Keys.LAST_LOC_TIME] ?: 0L,
            deviceName = prefs[Keys.LAST_LOC_DEVICE] ?: "Galaxy Buds2 Pro"
        )
    }

    suspend fun saveLastDevice(address: String, name: String) {
        context.budsDataStore.edit {
            it[Keys.LAST_DEVICE_ADDRESS] = address
            it[Keys.LAST_DEVICE_NAME] = name
        }
    }

    suspend fun saveBudColorTheme(theme: BudColorTheme) {
        context.budsDataStore.edit { it[Keys.BUD_COLOR_THEME] = theme.name }
    }

    suspend fun saveAutoPopupEnabled(enabled: Boolean) {
        context.budsDataStore.edit { it[Keys.AUTO_POPUP_ENABLED] = enabled }
    }

    suspend fun saveSamplePreviewMode(enabled: Boolean) {
        context.budsDataStore.edit { it[Keys.SAMPLE_PREVIEW_MODE] = enabled }
    }

    suspend fun saveEqSettings(enabled: Boolean, preset: EqPreset, bands: List<Float>, bassBoost: Int) {
        context.budsDataStore.edit {
            it[Keys.EQ_ENABLED] = enabled
            it[Keys.EQ_PRESET] = preset.name
            it[Keys.EQ_BANDS_CSV] = bands.joinToString(",")
            it[Keys.EQ_BASS_BOOST] = bassBoost.coerceIn(0, 1000)
        }
    }

    suspend fun saveNoiseSettings(mode: NoiseControlMode, ambientLevel: Int) {
        context.budsDataStore.edit {
            it[Keys.NOISE_MODE] = mode.name
            it[Keys.AMBIENT_LEVEL] = ambientLevel.coerceIn(0, 100)
        }
    }

    suspend fun saveVoiceDetectEnabled(enabled: Boolean) {
        context.budsDataStore.edit { it[Keys.VOICE_DETECT_ENABLED] = enabled }
    }

    suspend fun saveTouchConfig(config: TouchMappingConfig) {
        context.budsDataStore.edit {
            it[Keys.TOUCH_ENABLED] = config.enabled
            it[Keys.TOUCH_SINGLE] = config.singlePress.name
            it[Keys.TOUCH_DOUBLE] = config.doublePress.name
            it[Keys.TOUCH_TRIPLE] = config.triplePress.name
            it[Keys.TOUCH_LONG] = config.longPress.name
        }
    }

    suspend fun saveLastLocation(location: LastKnownLocation) {
        context.budsDataStore.edit {
            it[Keys.LAST_LAT] = location.latitude
            it[Keys.LAST_LON] = location.longitude
            it[Keys.LAST_ADDRESS] = location.address
            it[Keys.LAST_ACCURACY] = location.accuracyMeters
            it[Keys.LAST_LOC_TIME] = location.timestampMillis
            it[Keys.LAST_LOC_DEVICE] = location.deviceName
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, default: T): T {
        if (value == null) return default
        return runCatching { enumValueOf<T>(value) }.getOrDefault(default)
    }
}
