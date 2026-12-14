package com.example.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class AtmosphereState(
    val sunDir: FloatArray,
    val sunColor: FloatArray,
    val skyZenith: FloatArray,
    val skyHorizon: FloatArray,
    val skySunGlow: FloatArray,
    val ambientSky: FloatArray,
    val ambientGround: FloatArray,
    val fogColor: FloatArray,
    val fogDensity: Float,
    val roadWetness: Float,
    val headlightStrength: Float,
    val cityGlowIntensity: Float,
    val exposure: Float,
    val starVisibility: Float
)

object AtmosphereController {

    private val dawnKeyframe = AtmosphereState(
        sunDir = norm3(0.75f, 0.22f, -0.62f),
        sunColor = floatArrayOf(2.4f, 1.55f, 1.20f),
        skyZenith = floatArrayOf(0.08f, 0.14f, 0.30f),
        skyHorizon = floatArrayOf(0.58f, 0.42f, 0.56f),
        skySunGlow = floatArrayOf(1.45f, 0.72f, 0.48f),
        ambientSky = floatArrayOf(0.24f, 0.28f, 0.42f),
        ambientGround = floatArrayOf(0.09f, 0.08f, 0.12f),
        fogColor = floatArrayOf(0.34f, 0.32f, 0.44f),
        fogDensity = 0.0028f,
        roadWetness = 0.55f,
        headlightStrength = 0.45f,
        cityGlowIntensity = 0.45f,
        exposure = 1.05f,
        starVisibility = 0.20f
    )

    private val goldenSunsetKeyframe = AtmosphereState(
        sunDir = norm3(-0.78f, 0.19f, -0.59f),
        sunColor = floatArrayOf(3.4f, 1.65f, 0.78f),
        skyZenith = floatArrayOf(0.09f, 0.14f, 0.34f),
        skyHorizon = floatArrayOf(0.95f, 0.44f, 0.24f),
        skySunGlow = floatArrayOf(1.90f, 0.86f, 0.34f),
        ambientSky = floatArrayOf(0.28f, 0.24f, 0.36f),
        ambientGround = floatArrayOf(0.11f, 0.08f, 0.09f),
        fogColor = floatArrayOf(0.46f, 0.26f, 0.24f),
        fogDensity = 0.0022f,
        roadWetness = 0.42f,
        headlightStrength = 0.40f,
        cityGlowIntensity = 0.55f,
        exposure = 1.05f,
        starVisibility = 0.08f
    )

    private val midnightNeonKeyframe = AtmosphereState(
        sunDir = norm3(-0.32f, 0.72f, -0.61f),
        sunColor = floatArrayOf(0.55f, 0.78f, 1.35f),
        skyZenith = floatArrayOf(0.014f, 0.022f, 0.062f),
        skyHorizon = floatArrayOf(0.065f, 0.095f, 0.21f),
        skySunGlow = floatArrayOf(0.28f, 0.46f, 0.85f),
        ambientSky = floatArrayOf(0.11f, 0.16f, 0.30f),
        ambientGround = floatArrayOf(0.04f, 0.05f, 0.09f),
        fogColor = floatArrayOf(0.035f, 0.052f, 0.115f),
        fogDensity = 0.0025f,
        roadWetness = 0.88f,
        headlightStrength = 1.15f,
        cityGlowIntensity = 1.15f,
        exposure = 1.18f,
        starVisibility = 0.95f
    )

    private val overcastRainKeyframe = AtmosphereState(
        sunDir = norm3(0.25f, 0.84f, -0.48f),
        sunColor = floatArrayOf(1.35f, 1.48f, 1.68f),
        skyZenith = floatArrayOf(0.14f, 0.18f, 0.25f),
        skyHorizon = floatArrayOf(0.32f, 0.38f, 0.46f),
        skySunGlow = floatArrayOf(0.65f, 0.72f, 0.82f),
        ambientSky = floatArrayOf(0.28f, 0.33f, 0.40f),
        ambientGround = floatArrayOf(0.09f, 0.10f, 0.13f),
        fogColor = floatArrayOf(0.22f, 0.27f, 0.34f),
        fogDensity = 0.0036f,
        roadWetness = 1.0f,
        headlightStrength = 0.75f,
        cityGlowIntensity = 0.68f,
        exposure = 1.02f,
        starVisibility = 0.0f
    )

    fun evaluate(preset: TimeOfDayPreset, elapsedSec: Float): AtmosphereState {
        return when (preset) {
            TimeOfDayPreset.GOLDEN_SUNSET -> goldenSunsetKeyframe
            TimeOfDayPreset.MIDNIGHT_NEON -> midnightNeonKeyframe
            TimeOfDayPreset.DAWN_MIST -> dawnKeyframe
            TimeOfDayPreset.OVERCAST_RAIN -> overcastRainKeyframe
            TimeOfDayPreset.LIVE_CYCLE -> {
                // Smooth 96-second full atmospheric cycle: Dawn -> Sunset -> Midnight Neon -> Overcast Rain -> Dawn
                val cycleSec = 96f
                val phase = ((elapsedSec % cycleSec) / cycleSec) * 4f
                val idx = phase.toInt().coerceIn(0, 3)
                val t = smoothstep(phase - idx)
                val order = arrayOf(
                    dawnKeyframe,
                    goldenSunsetKeyframe,
                    midnightNeonKeyframe,
                    overcastRainKeyframe
                )
                lerpState(order[idx], order[(idx + 1) % 4], t)
            }
        }
    }

    fun showroomStudioAtmosphere(): AtmosphereState {
        return AtmosphereState(
            sunDir = norm3(-0.55f, 0.78f, -0.32f),
            sunColor = floatArrayOf(2.15f, 2.08f, 1.98f),
            skyZenith = floatArrayOf(0.045f, 0.065f, 0.12f),
            skyHorizon = floatArrayOf(0.11f, 0.16f, 0.26f),
            skySunGlow = floatArrayOf(0.55f, 0.78f, 1.05f),
            ambientSky = floatArrayOf(0.24f, 0.28f, 0.36f),
            ambientGround = floatArrayOf(0.08f, 0.09f, 0.12f),
            fogColor = floatArrayOf(0.045f, 0.062f, 0.105f),
            fogDensity = 0.009f,
            roadWetness = 0.75f,
            headlightStrength = 0.85f,
            cityGlowIntensity = 0.85f,
            exposure = 1.08f,
            starVisibility = 0.0f
        )
    }

    private fun lerpState(a: AtmosphereState, b: AtmosphereState, t: Float): AtmosphereState {
        val dirX = a.sunDir[0] + (b.sunDir[0] - a.sunDir[0]) * t
        val dirY = a.sunDir[1] + (b.sunDir[1] - a.sunDir[1]) * t
        val dirZ = a.sunDir[2] + (b.sunDir[2] - a.sunDir[2]) * t
        return AtmosphereState(
            sunDir = norm3(dirX, dirY, dirZ),
            sunColor = lerp3(a.sunColor, b.sunColor, t),
            skyZenith = lerp3(a.skyZenith, b.skyZenith, t),
            skyHorizon = lerp3(a.skyHorizon, b.skyHorizon, t),
            skySunGlow = lerp3(a.skySunGlow, b.skySunGlow, t),
            ambientSky = lerp3(a.ambientSky, b.ambientSky, t),
            ambientGround = lerp3(a.ambientGround, b.ambientGround, t),
            fogColor = lerp3(a.fogColor, b.fogColor, t),
            fogDensity = a.fogDensity + (b.fogDensity - a.fogDensity) * t,
            roadWetness = a.roadWetness + (b.roadWetness - a.roadWetness) * t,
            headlightStrength = a.headlightStrength + (b.headlightStrength - a.headlightStrength) * t,
            cityGlowIntensity = a.cityGlowIntensity + (b.cityGlowIntensity - a.cityGlowIntensity) * t,
            exposure = a.exposure + (b.exposure - a.exposure) * t,
            starVisibility = a.starVisibility + (b.starVisibility - a.starVisibility) * t
        )
    }

    private fun lerp3(a: FloatArray, b: FloatArray, t: Float): FloatArray = floatArrayOf(
        a[0] + (b[0] - a[0]) * t,
        a[1] + (b[1] - a[1]) * t,
        a[2] + (b[2] - a[2]) * t
    )

    private fun smoothstep(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun norm3(x: Float, y: Float, z: Float): FloatArray {
        val len = hypot(hypot(x.toDouble(), y.toDouble()), z.toDouble()).toFloat().coerceAtLeast(1e-4f)
        return floatArrayOf(x / len, y / len, z / len)
    }
}
