package com.example.game

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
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

data class EffectiveRenderProfile(
    val preset: GraphicsQualityPreset,
    val resolutionScale: Float,
    val maxFramebufferLongEdge: Int,
    val shadowMapSize: Int,
    val use9TapPcfShadows: Boolean,
    val shadowUpdateInterval: Int,
    val bloomEnabled: Boolean,
    val bloomBlurPasses: Int,
    val motionBlurEnabled: Boolean,
    val fxaaEnabled: Boolean,
    val maxEnvReflections: Int,
    val propDensityStep: Int,
    val allowFloatHdr: Boolean,
    val targetFrameIntervalMs: Long,
    val minCompositorYieldMs: Long,
    val autoTuned: Boolean
) {
    val configSignature: String
        get() = "${preset.name}:$resolutionScale:$maxFramebufferLongEdge:$shadowMapSize:$bloomEnabled:$allowFloatHdr"
}

object GpuAutoTune {
    @Volatile
    var lastDetectedRenderer: String = ""
        private set

    @Volatile
    var isSoftwareOrEmulatorGpu: Boolean = false
        private set

    @Volatile
    var isAutoSmoothEngaged: Boolean = false
        private set

    fun detectFromGlRenderer(glRenderer: String?, glVendor: String? = null) {
        val combined = "${glRenderer.orEmpty()} ${glVendor.orEmpty()}".trim()
        if (combined.isEmpty()) return
        lastDetectedRenderer = glRenderer.orEmpty()
        val lower = combined.lowercase()
        isSoftwareOrEmulatorGpu =
            lower.contains("swiftshader") ||
                lower.contains("llvmpipe") ||
                lower.contains("softpipe") ||
                lower.contains("lavapipe") ||
                lower.contains("android emulator") ||
                lower.contains("emulator") ||
                lower.contains("goldfish") ||
                lower.contains("ranchu") ||
                lower.contains("virgl") ||
                lower.contains("subzero") ||
                (lower.contains("angle") && lower.contains("google"))
        if (isSoftwareOrEmulatorGpu) {
            isAutoSmoothEngaged = true
        }
    }

    fun markDynamicStepDownActive(active: Boolean) {
        if (active || isSoftwareOrEmulatorGpu) {
            isAutoSmoothEngaged = active || isSoftwareOrEmulatorGpu
        }
    }

    fun resolveProfile(
        preset: GraphicsQualityPreset,
        isShowroom: Boolean,
        dynamicStepLevel: Int = 0
    ): EffectiveRenderProfile {
        val emu = isSoftwareOrEmulatorGpu
        val step = dynamicStepLevel.coerceIn(0, 2)
        val autoActive = emu || step > 0

        if (isShowroom) {
            // Keep Garage Showroom at full 60 FPS always while open, trimming FBO pixels on software GPUs
            val resScale = when {
                step >= 2 -> 0.62f
                emu -> minOf(preset.resolutionScale, 0.78f)
                else -> preset.resolutionScale
            }
            val maxEdge = if (emu) 1080 else 2400
            val shadowSize = when {
                preset == GraphicsQualityPreset.LOW || step >= 2 -> 0
                emu -> minOf(preset.shadowMapSize, 512)
                else -> minOf(preset.shadowMapSize, 1024)
            }
            return EffectiveRenderProfile(
                preset = preset,
                resolutionScale = resScale,
                maxFramebufferLongEdge = maxEdge,
                shadowMapSize = shadowSize,
                use9TapPcfShadows = !emu && step == 0 && preset != GraphicsQualityPreset.LOW,
                shadowUpdateInterval = 1,
                bloomEnabled = preset.bloomEnabled && step < 2,
                bloomBlurPasses = if (emu || step > 0) 1 else 2,
                motionBlurEnabled = false,
                fxaaEnabled = preset.fxaaEnabled && step < 2,
                maxEnvReflections = if (emu) minOf(preset.maxEnvReflections, 2) else preset.maxEnvReflections,
                propDensityStep = preset.propDensityStep,
                allowFloatHdr = !emu && step == 0,
                targetFrameIntervalMs = 16L,
                minCompositorYieldMs = if (emu) 2L else 0L,
                autoTuned = autoActive
            )
        }

        // Race Mode: cap GPU saturation & protect system_server / SurfaceFlinger from ANR
        val baseScale = when {
            step >= 2 -> 0.50f
            step == 1 -> minOf(preset.resolutionScale, 0.62f)
            emu -> minOf(preset.resolutionScale, 0.70f)
            else -> preset.resolutionScale
        }
        val maxEdge = when {
            step >= 2 -> 960
            step == 1 -> 1120
            emu -> 1240
            else -> 2400
        }
        val shadowSize = when {
            preset == GraphicsQualityPreset.LOW || step >= 2 -> 0
            step == 1 -> if (preset.shadowMapSize > 0) 512 else 0
            emu -> minOf(preset.shadowMapSize, 512)
            else -> preset.shadowMapSize
        }
        val blurEnabled = preset.motionBlurEnabled && !emu && step == 0
        val bloomOn = preset.bloomEnabled && step < 2
        val fxaaOn = preset.fxaaEnabled && step < 2
        val envRefl = when {
            step >= 1 -> 1
            emu -> minOf(preset.maxEnvReflections, 1)
            else -> preset.maxEnvReflections
        }
        val propStep = when {
            step >= 1 -> maxOf(preset.propDensityStep, 3)
            emu -> maxOf(preset.propDensityStep, 2)
            else -> preset.propDensityStep
        }
        val intervalMs = when {
            step >= 2 -> 33L
            emu || step == 1 -> 28L
            else -> 16L
        }
        val yieldMs = when {
            step >= 2 -> 6L
            emu || step == 1 -> 4L
            else -> 2L
        }

        return EffectiveRenderProfile(
            preset = preset,
            resolutionScale = baseScale,
            maxFramebufferLongEdge = maxEdge,
            shadowMapSize = shadowSize,
            use9TapPcfShadows = !emu && step == 0 && preset >= GraphicsQualityPreset.HIGH,
            shadowUpdateInterval = if (emu || step > 0) 2 else 1,
            bloomEnabled = bloomOn,
            bloomBlurPasses = if (emu || step > 0) 1 else 2,
            motionBlurEnabled = blurEnabled,
            fxaaEnabled = fxaaOn,
            maxEnvReflections = envRefl,
            propDensityStep = propStep,
            allowFloatHdr = !emu && step == 0,
            targetFrameIntervalMs = intervalMs,
            minCompositorYieldMs = yieldMs,
            autoTuned = autoActive
        )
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
    val timeOfDay: TimeOfDayPreset = TimeOfDayPreset.LIVE_CYCLE,
    val soundEnabled: Boolean = true
)

private val Context.graphicsDataStore by preferencesDataStore(name = "apex_graphics_settings")

class GraphicsPreferencesRepository(private val context: Context) {
    private val keyQuality = stringPreferencesKey("graphics_quality")
    private val keyTimeOfDay = stringPreferencesKey("time_of_day")
    private val keySoundEnabled = booleanPreferencesKey("sound_enabled")

    val settingsFlow: Flow<GraphicsSettingsState> = context.graphicsDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { prefs ->
            GraphicsSettingsState(
                quality = GraphicsQualityPreset.fromName(prefs[keyQuality]),
                timeOfDay = TimeOfDayPreset.fromName(prefs[keyTimeOfDay]),
                soundEnabled = prefs[keySoundEnabled] ?: true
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

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.graphicsDataStore.edit { prefs ->
            prefs[keySoundEnabled] = enabled
        }
    }
}
