package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.afbnDataStore: DataStore<Preferences> by preferencesDataStore(name = "afbn_settings")

enum class AspectMode(val label: String) {
    ORIGINAL("Original (4:3)"),
    PROPORTIONAL("Proporcional"),
    FULLSCREEN("Pantalla completa"),
}

enum class PerformanceMode(val label: String, val nativeCode: Int, val description: String) {
    AUTO("Automático", 0, "Equilibra sincronización y consumo según el dispositivo"),
    PERFORMANCE("Rendimiento", 1, "Prioriza fluidez en teléfonos de gama media"),
    BALANCED("Equilibrado", 2, "Balance entre fidelidad de vídeo y estabilidad"),
    QUALITY("Calidad", 3, "Máxima nitidez, filtro CRT y audio 48 kHz"),
}

enum class TouchControlProfile(val label: String, val buttonCount: Int) {
    CLASSIC_2("Clásico (A/B)", 2),
    ARCADE_4("Arcade (A/B/C/D)", 4),
    FIGHTER_6("Lucha (6 botones)", 6),
}

enum class LibrarySortMode(val label: String) {
    TITLE_ASC("A–Z"),
    TITLE_DESC("Z–A"),
    YEAR_ASC("Año"),
    RECENT("Recientes"),
}

data class EmulatorSettingsState(
    // Graphics
    val aspectMode: AspectMode = AspectMode.ORIGINAL,
    val linearSmoothing: Boolean = false,
    val crtFilter: Boolean = false,
    val scanlines: Boolean = true,
    val scanlineStrength: Float = 0.28f,
    val brightness: Float = 1.0f,
    val rotationDeg: Int = 0,
    val landscapeLockInGame: Boolean = false,
    // Audio
    val audioEnabled: Boolean = true,
    val sampleRate: Int = 48000,
    val stereoAudio: Boolean = true,
    val volume: Float = 0.9f,
    // Performance
    val performanceMode: PerformanceMode = PerformanceMode.AUTO,
    val showFpsCounter: Boolean = true,
    // Touch controls
    val showTouchControls: Boolean = true,
    val touchOpacity: Float = 0.72f,
    val touchScale: Float = 1.0f,
    val touchVerticalOffsetDp: Float = 0f,
    val touchHaptics: Boolean = true,
    val touchProfile: TouchControlProfile = TouchControlProfile.ARCADE_4,
    // Library
    val sortMode: LibrarySortMode = LibrarySortMode.TITLE_ASC,
)

class EmulatorSettings(private val context: Context) {
    private object Keys {
        val ASPECT_MODE = stringPreferencesKey("aspect_mode")
        val LINEAR_SMOOTHING = booleanPreferencesKey("linear_smoothing")
        val CRT_FILTER = booleanPreferencesKey("crt_filter")
        val SCANLINES = booleanPreferencesKey("scanlines")
        val SCANLINE_STRENGTH = floatPreferencesKey("scanline_strength")
        val BRIGHTNESS = floatPreferencesKey("brightness")
        val ROTATION_DEG = intPreferencesKey("rotation_deg")
        val LANDSCAPE_LOCK = booleanPreferencesKey("landscape_lock")
        val AUDIO_ENABLED = booleanPreferencesKey("audio_enabled")
        val SAMPLE_RATE = intPreferencesKey("sample_rate")
        val STEREO_AUDIO = booleanPreferencesKey("stereo_audio")
        val VOLUME = floatPreferencesKey("volume")
        val PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
        val SHOW_FPS = booleanPreferencesKey("show_fps")
        val SHOW_TOUCH = booleanPreferencesKey("show_touch")
        val TOUCH_OPACITY = floatPreferencesKey("touch_opacity")
        val TOUCH_SCALE = floatPreferencesKey("touch_scale")
        val TOUCH_OFFSET_Y = floatPreferencesKey("touch_offset_y")
        val TOUCH_HAPTICS = booleanPreferencesKey("touch_haptics")
        val TOUCH_PROFILE = stringPreferencesKey("touch_profile")
        val SORT_MODE = stringPreferencesKey("sort_mode")
    }

    val state: Flow<EmulatorSettingsState> = context.afbnDataStore.data.map { prefs ->
        EmulatorSettingsState(
            aspectMode = runCatching { AspectMode.valueOf(prefs[Keys.ASPECT_MODE] ?: "") }
                .getOrDefault(AspectMode.ORIGINAL),
            linearSmoothing = prefs[Keys.LINEAR_SMOOTHING] ?: false,
            crtFilter = prefs[Keys.CRT_FILTER] ?: false,
            scanlines = prefs[Keys.SCANLINES] ?: true,
            scanlineStrength = prefs[Keys.SCANLINE_STRENGTH] ?: 0.28f,
            brightness = prefs[Keys.BRIGHTNESS] ?: 1.0f,
            rotationDeg = prefs[Keys.ROTATION_DEG] ?: 0,
            landscapeLockInGame = prefs[Keys.LANDSCAPE_LOCK] ?: false,
            audioEnabled = prefs[Keys.AUDIO_ENABLED] ?: true,
            sampleRate = prefs[Keys.SAMPLE_RATE] ?: 48000,
            stereoAudio = prefs[Keys.STEREO_AUDIO] ?: true,
            volume = prefs[Keys.VOLUME] ?: 0.9f,
            performanceMode = runCatching { PerformanceMode.valueOf(prefs[Keys.PERFORMANCE_MODE] ?: "") }
                .getOrDefault(PerformanceMode.AUTO),
            showFpsCounter = prefs[Keys.SHOW_FPS] ?: true,
            showTouchControls = prefs[Keys.SHOW_TOUCH] ?: true,
            touchOpacity = prefs[Keys.TOUCH_OPACITY] ?: 0.72f,
            touchScale = prefs[Keys.TOUCH_SCALE] ?: 1.0f,
            touchVerticalOffsetDp = prefs[Keys.TOUCH_OFFSET_Y] ?: 0f,
            touchHaptics = prefs[Keys.TOUCH_HAPTICS] ?: true,
            touchProfile = runCatching { TouchControlProfile.valueOf(prefs[Keys.TOUCH_PROFILE] ?: "") }
                .getOrDefault(TouchControlProfile.ARCADE_4),
            sortMode = runCatching { LibrarySortMode.valueOf(prefs[Keys.SORT_MODE] ?: "") }
                .getOrDefault(LibrarySortMode.TITLE_ASC),
        )
    }

    suspend fun update(transform: (EmulatorSettingsState) -> EmulatorSettingsState) {
        context.afbnDataStore.edit { prefs ->
            val current = EmulatorSettingsState(
                aspectMode = runCatching { AspectMode.valueOf(prefs[Keys.ASPECT_MODE] ?: "") }
                    .getOrDefault(AspectMode.ORIGINAL),
                linearSmoothing = prefs[Keys.LINEAR_SMOOTHING] ?: false,
                crtFilter = prefs[Keys.CRT_FILTER] ?: false,
                scanlines = prefs[Keys.SCANLINES] ?: true,
                scanlineStrength = prefs[Keys.SCANLINE_STRENGTH] ?: 0.28f,
                brightness = prefs[Keys.BRIGHTNESS] ?: 1.0f,
                rotationDeg = prefs[Keys.ROTATION_DEG] ?: 0,
                landscapeLockInGame = prefs[Keys.LANDSCAPE_LOCK] ?: false,
                audioEnabled = prefs[Keys.AUDIO_ENABLED] ?: true,
                sampleRate = prefs[Keys.SAMPLE_RATE] ?: 48000,
                stereoAudio = prefs[Keys.STEREO_AUDIO] ?: true,
                volume = prefs[Keys.VOLUME] ?: 0.9f,
                performanceMode = runCatching { PerformanceMode.valueOf(prefs[Keys.PERFORMANCE_MODE] ?: "") }
                    .getOrDefault(PerformanceMode.AUTO),
                showFpsCounter = prefs[Keys.SHOW_FPS] ?: true,
                showTouchControls = prefs[Keys.SHOW_TOUCH] ?: true,
                touchOpacity = prefs[Keys.TOUCH_OPACITY] ?: 0.72f,
                touchScale = prefs[Keys.TOUCH_SCALE] ?: 1.0f,
                touchVerticalOffsetDp = prefs[Keys.TOUCH_OFFSET_Y] ?: 0f,
                touchHaptics = prefs[Keys.TOUCH_HAPTICS] ?: true,
                touchProfile = runCatching { TouchControlProfile.valueOf(prefs[Keys.TOUCH_PROFILE] ?: "") }
                    .getOrDefault(TouchControlProfile.ARCADE_4),
                sortMode = runCatching { LibrarySortMode.valueOf(prefs[Keys.SORT_MODE] ?: "") }
                    .getOrDefault(LibrarySortMode.TITLE_ASC),
            )
            val next = transform(current)
            prefs[Keys.ASPECT_MODE] = next.aspectMode.name
            prefs[Keys.LINEAR_SMOOTHING] = next.linearSmoothing
            prefs[Keys.CRT_FILTER] = next.crtFilter
            prefs[Keys.SCANLINES] = next.scanlines
            prefs[Keys.SCANLINE_STRENGTH] = next.scanlineStrength.coerceIn(0f, 0.7f)
            prefs[Keys.BRIGHTNESS] = next.brightness.coerceIn(0.6f, 1.4f)
            prefs[Keys.ROTATION_DEG] = next.rotationDeg
            prefs[Keys.LANDSCAPE_LOCK] = next.landscapeLockInGame
            prefs[Keys.AUDIO_ENABLED] = next.audioEnabled
            prefs[Keys.SAMPLE_RATE] = next.sampleRate
            prefs[Keys.STEREO_AUDIO] = next.stereoAudio
            prefs[Keys.VOLUME] = next.volume.coerceIn(0f, 1f)
            prefs[Keys.PERFORMANCE_MODE] = next.performanceMode.name
            prefs[Keys.SHOW_FPS] = next.showFpsCounter
            prefs[Keys.SHOW_TOUCH] = next.showTouchControls
            prefs[Keys.TOUCH_OPACITY] = next.touchOpacity.coerceIn(0.25f, 1f)
            prefs[Keys.TOUCH_SCALE] = next.touchScale.coerceIn(0.75f, 1.35f)
            prefs[Keys.TOUCH_OFFSET_Y] = next.touchVerticalOffsetDp.coerceIn(-48f, 48f)
            prefs[Keys.TOUCH_HAPTICS] = next.touchHaptics
            prefs[Keys.TOUCH_PROFILE] = next.touchProfile.name
            prefs[Keys.SORT_MODE] = next.sortMode.name
        }
    }
}
