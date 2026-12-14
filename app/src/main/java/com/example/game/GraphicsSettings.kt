package com.example.game

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class GraphicsQualityPreset(
    val label: String,
    val subtitle: String,
    val resolutionScale: Float,
    val shadowMapSize: Int,
    val bloomEnabled: Boolean,
    val motionBlurEnabled: Boolean,
    val fxaaEnabled: Boolean,
    val maxEnvReflections: Int,
    val propDensityStep: Int
) {
    LOW(
        label = "Low",
        subtitle = "72% res • Max battery & 60 FPS",
        resolutionScale = 0.72f,
        shadowMapSize = 0,
        bloomEnabled = false,
        motionBlurEnabled = false,
        fxaaEnabled = false,
        maxEnvReflections = 1,
        propDensityStep = 3
    ),
    MEDIUM(
        label = "Medium",
        subtitle = "85% res • 512px Shadows & Bloom",
        resolutionScale = 0.85f,
        shadowMapSize = 512,
        bloomEnabled = true,
        motionBlurEnabled = false,
        fxaaEnabled = true,
        maxEnvReflections = 1,
        propDensityStep = 2
    ),
    HIGH(
        label = "High",
        subtitle = "100% res • 1024px PCF & Motion Blur",
        resolutionScale = 1.0f,
        shadowMapSize = 1024,
        bloomEnabled = true,
        motionBlurEnabled = true,
        fxaaEnabled = true,
        maxEnvReflections = 2,
        propDensityStep = 1
    ),
    ULTRA(
        label = "Ultra",
        subtitle = "100% res • 2048px Shadows & Full IBL",
        resolutionScale = 1.0f,
        shadowMapSize = 2048,
        bloomEnabled = true,
        motionBlurEnabled = true,
        fxaaEnabled = true,
        maxEnvReflections = 3,
        propDensityStep = 1
    );

    companion object {
        fun fromName(name: String?): GraphicsQualityPreset =
            entries.firstOrNull { it.name == name } ?: HIGH
    }
}

enum class TimeOfDayPreset(
    val label: String,
    val shortLabel: String
) {
    LIVE_CYCLE("Live Cycle", "Live"),
    GOLDEN_SUNSET("Golden Sunset", "Sunset"),
    MIDNIGHT_NEON("Midnight Neon", "Midnight"),
    DAWN_MIST("Dawn Mist", "Dawn"),
    OVERCAST_RAIN("Overcast Rain", "Rain");

    companion object {
        fun fromName(name: String?): TimeOfDayPreset =
            entries.firstOrNull { it.name == name } ?: LIVE_CYCLE
    }
}

enum class DriveCameraMode(val label: String) {
    CHASE("Chase"),
    FAR_CHASE("Wide"),
    HOOD("Hood"),
    CINEMATIC("Cinematic");

    fun next(): DriveCameraMode = entries[(ordinal + 1) % entries.size]
}

enum class ShowroomCameraPreset(
    val label: String,
    val yawDeg: Float,
    val pitchDeg: Float,
    val distance: Float,
    val targetY: Float,
    val targetZ: Float
) {
    HERO_3_4("3/4 Hero", 38f, 15f, 5.2f, 0.56f, 0.0f),
    WHEEL_CLOSE("Wheel & Brake", 78f, 8f, 2.65f, 0.36f, -1.35f),
    REAR_AERO("Rear Aero", 160f, 14f, 4.35f, 0.62f, 0.35f),
    SIDE_PROFILE("Side Profile", 90f, 9f, 5.5f, 0.56f, 0.0f),
    LOW_NOSE("Front Nose", 14f, 9f, 4.25f, 0.48f, -0.45f)
}

data class GraphicsSettingsState(
    val quality: GraphicsQualityPreset = GraphicsQualityPreset.HIGH,
    val timeOfDay: TimeOfDayPreset = TimeOfDayPreset.LIVE_CYCLE
)

private val Context.graphicsDataStore by preferencesDataStore(name = "apex_graphics_settings")

class GraphicsPreferencesRepository(private val context: Context) {
    private val keyQuality = stringPreferencesKey("graphics_quality")
    private val keyTimeOfDay = stringPreferencesKey("time_of_day")

    val settingsFlow: Flow<GraphicsSettingsState> = context.graphicsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            GraphicsSettingsState(
                quality = GraphicsQualityPreset.fromName(prefs[keyQuality]),
                timeOfDay = TimeOfDayPreset.fromName(prefs[keyTimeOfDay])
            )
        }

    suspend fun setQuality(quality: GraphicsQualityPreset) {
        context.graphicsDataStore.edit { prefs ->
            prefs[keyQuality] = quality.name
        }
    }

    suspend fun setTimeOfDay(timeOfDay: TimeOfDayPreset) {
        context.graphicsDataStore.edit { prefs ->
            prefs[keyTimeOfDay] = timeOfDay.name
        }
    }
}
