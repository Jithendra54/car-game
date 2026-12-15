package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import com.example.R
import com.example.game.RaceHudSnapshot
import java.util.concurrent.ConcurrentHashMap

/**
 * Real-time automotive sound engine built on the uploaded Formula 1 engine sample (`car_engine_f1_rev.mp3`
 * & seamless `car_engine_loop.wav`) plus dynamic drift, nitro/shockwave, gear-pop, countdown, tunnel echo,
 * and impact sound effects.
 */
class CarSoundEngine(context: Context) {

    private val appContext = context.applicationContext

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(audioAttributes)
        .build()

    private var engineLoopSoundId = 0
    private var tireScreechSoundId = 0
    private var nitroJetSoundId = 0
    private var gearPopSoundId = 0
    private var countdownBeepSoundId = 0
    private var countdownGoSoundId = 0
    private var impactThudSoundId = 0

    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()
    @Volatile private var released = false

    private var engineStreamId = 0
    private var tunnelEchoStreamId = 0
    private var tireStreamId = 0
    private var nitroStreamId = 0

    private var revPlayer: MediaPlayer? = null

    @Volatile
    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                silenceActiveLoops()
                stopShowroomRev()
            }
        }

    // Smoothed telemetry state
    private var smoothedPitch = 0.65f
    private var smoothedEngineVol = 0.0f
    private var smoothedTireVol = 0.0f
    private var smoothedNitroVol = 0.0f
    private var lastGear = 1
    private var lastWasAccelerating = false
    private var lastImpactTimeMs = -1L
    private var lastCountdownVal = -1
    private var shiftDipUntilMs = 0L
    private var lastAudioUpdateMs = 0L

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0 && !released) {
                loadedIds.add(sampleId)
            }
        }
        engineLoopSoundId = runCatching { soundPool.load(appContext, R.raw.car_engine_loop, 1) }.getOrDefault(0)
        tireScreechSoundId = runCatching { soundPool.load(appContext, R.raw.sfx_tire_screech, 1) }.getOrDefault(0)
        nitroJetSoundId = runCatching { soundPool.load(appContext, R.raw.sfx_nitro_jet, 1) }.getOrDefault(0)
        gearPopSoundId = runCatching { soundPool.load(appContext, R.raw.sfx_gear_pop, 1) }.getOrDefault(0)
        countdownBeepSoundId = runCatching { soundPool.load(appContext, R.raw.sfx_countdown_beep, 1) }.getOrDefault(0)
        countdownGoSoundId = runCatching { soundPool.load(appContext, R.raw.sfx_countdown_go, 1) }.getOrDefault(0)
        impactThudSoundId = runCatching { soundPool.load(appContext, R.raw.sfx_impact_thud, 1) }.getOrDefault(0)
    }

    /**
     * Plays the full 8.1s uploaded Formula 1 engine rev clip (used in the Garage 3D Showroom
     * "REV ENGINE" action and car selection preview), tuned slightly to match the selected car.
     */
    fun playShowroomRev(carId: String) {
        if (!enabled || released) return
        stopShowroomRev()
        runCatching {
            val mp = MediaPlayer.create(appContext, R.raw.car_engine_f1_rev) ?: return
            mp.setAudioAttributes(audioAttributes)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val base = basePitchForCar(carId).coerceIn(0.75f, 1.25f)
                mp.playbackParams = PlaybackParams().setPitch(base).setSpeed(1.0f)
            }
            mp.setVolume(0.85f, 0.85f)
            mp.setOnCompletionListener { player ->
                runCatching { player.release() }
                if (revPlayer === player) revPlayer = null
            }
            revPlayer = mp
            mp.start()
        }
    }

    fun stopShowroomRev() {
        revPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        revPlayer = null
    }

    /**
     * Plays starting grid countdown tones (3-2-1) and GO launch rev using the uploaded F1 audio.
     */
    fun onCountdownChanged(countdownValue: Int, carId: String) {
        if (!enabled || released || countdownValue == lastCountdownVal) return
        lastCountdownVal = countdownValue
        when (countdownValue) {
            3, 2, 1 -> {
                if (countdownBeepSoundId in loadedIds) {
                    val pitch = when (countdownValue) {
                        3 -> 0.94f
                        2 -> 1.00f
                        else -> 1.08f
                    }
                    soundPool.play(countdownBeepSoundId, 0.60f, 0.60f, 2, 0, pitch)
                }
                // Brief idle launch blip on grid
                smoothedPitch = basePitchForCar(carId) * (0.68f + (4 - countdownValue) * 0.08f)
                smoothedEngineVol = 0.42f
            }
            0 -> {
                if (countdownGoSoundId in loadedIds) {
                    soundPool.play(countdownGoSoundId, 0.78f, 0.78f, 3, 0, 1.0f)
                }
                if (gearPopSoundId in loadedIds) {
                    soundPool.play(gearPopSoundId, 0.55f, 0.55f, 2, 0, basePitchForCar(carId))
                }
                smoothedEngineVol = 0.72f
            }
        }
    }

    /**
     * Continuous 60 Hz race telemetry -> dynamic pitch/volume/layer mixer.
     */
    fun updateRaceAudio(hud: RaceHudSnapshot, carId: String, countdownValue: Int) {
        if (!enabled || released) {
            silenceActiveLoops()
            return
        }

        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs - lastAudioUpdateMs < 24L) return
        lastAudioUpdateMs = nowMs

        val carBasePitch = basePitchForCar(carId)

        // 1. Gear shift detection -> brief RPM dip + exhaust backfire crackle
        if (hud.gear > lastGear && countdownValue == 0 && !hud.finished) {
            shiftDipUntilMs = nowMs + 75L
            if (gearPopSoundId in loadedIds) {
                soundPool.play(gearPopSoundId, 0.52f, 0.52f, 2, 0, (0.90f + hud.gear * 0.04f) * carBasePitch)
            }
        } else if (lastWasAccelerating && !hud.isAccelerating && hud.rpmNormalized > 0.68f && countdownValue == 0) {
            // Overrun crackle on throttle lift
            if (gearPopSoundId in loadedIds) {
                soundPool.play(gearPopSoundId, 0.38f, 0.38f, 1, 0, 0.88f * carBasePitch)
            }
        }
        lastGear = hud.gear
        lastWasAccelerating = hud.isAccelerating

        // 2. Collision impact trigger
        if (hud.lastImpactTimeMs > 0L && hud.lastImpactTimeMs != lastImpactTimeMs) {
            lastImpactTimeMs = hud.lastImpactTimeMs
            if (impactThudSoundId in loadedIds) {
                val vol = (0.35f + hud.lastImpactStrength * 0.55f).coerceIn(0.35f, 0.90f)
                soundPool.play(impactThudSoundId, vol, vol, 3, 0, 0.92f + hud.lastImpactStrength * 0.16f)
            }
        }

        // 3. Engine RPM pitch + volume envelope
        val isGridCountdown = countdownValue > 0
        val shiftDip = if (nowMs < shiftDipUntilMs) 0.87f else 1.0f
        val shockBoost = when {
            hud.isShockwave -> 1.14f
            hud.isNitroActive -> 1.07f
            else -> 1.0f
        }
        val targetPitch = if (isGridCountdown) {
            val gridPulse = if (hud.isAccelerating) 0.95f else 0.64f
            carBasePitch * gridPulse
        } else {
            val rpmPitch = 0.58f + hud.rpmNormalized * 1.18f
            (carBasePitch * rpmPitch * shiftDip * shockBoost).coerceIn(0.50f, 1.98f)
        }

        val targetEngineVol = when {
            hud.finished -> 0.22f
            isGridCountdown -> if (hud.isAccelerating) 0.58f else 0.34f
            else -> {
                val loadGain = if (hud.isAccelerating || hud.isNitroActive) 0.72f else 0.38f
                val rpmGain = hud.rpmNormalized * 0.18f
                val tunnelBoost = if (hud.inTunnel) 0.10f else 0f
                (loadGain + rpmGain + tunnelBoost).coerceIn(0.28f, 0.96f)
            }
        }

        smoothedPitch += (targetPitch - smoothedPitch) * 0.32f
        smoothedEngineVol += (targetEngineVol - smoothedEngineVol) * 0.26f

        if (engineLoopSoundId in loadedIds) {
            if (engineStreamId == 0) {
                engineStreamId = soundPool.play(engineLoopSoundId, smoothedEngineVol, smoothedEngineVol, 1, -1, smoothedPitch)
            } else {
                soundPool.setVolume(engineStreamId, smoothedEngineVol, smoothedEngineVol)
                soundPool.setRate(engineStreamId, smoothedPitch.coerceIn(0.50f, 2.0f))
            }

            // Subway Underpass tunnel echo layer
            val echoVol = if (hud.inTunnel && !hud.finished) (smoothedEngineVol * 0.36f).coerceIn(0f, 0.36f) else 0f
            if (echoVol > 0.02f) {
                if (tunnelEchoStreamId == 0) {
                    tunnelEchoStreamId = soundPool.play(engineLoopSoundId, echoVol, echoVol, 0, -1, (smoothedPitch * 0.96f).coerceIn(0.5f, 2.0f))
                } else {
                    soundPool.setVolume(tunnelEchoStreamId, echoVol, echoVol)
                    soundPool.setRate(tunnelEchoStreamId, (smoothedPitch * 0.96f).coerceIn(0.5f, 2.0f))
                }
            } else if (tunnelEchoStreamId != 0) {
                soundPool.setVolume(tunnelEchoStreamId, 0f, 0f)
            }
        }

        // 4. Tire Screech / Drift layer
        val targetTireVol = if (hud.isDrifting && !hud.finished && hud.speedKmh > 35) {
            (0.24f + (hud.driftAngleDeg / 35f) * 0.48f).coerceIn(0.20f, 0.74f)
        } else {
            0f
        }
        smoothedTireVol += (targetTireVol - smoothedTireVol) * 0.30f
        if (tireScreechSoundId in loadedIds) {
            if (smoothedTireVol > 0.02f) {
                val tireRate = (0.90f + (hud.speedKmh / 340f) * 0.28f).coerceIn(0.85f, 1.35f)
                if (tireStreamId == 0) {
                    tireStreamId = soundPool.play(tireScreechSoundId, smoothedTireVol, smoothedTireVol, 1, -1, tireRate)
                } else {
                    soundPool.setVolume(tireStreamId, smoothedTireVol, smoothedTireVol)
                    soundPool.setRate(tireStreamId, tireRate)
                }
            } else if (tireStreamId != 0) {
                soundPool.setVolume(tireStreamId, 0f, 0f)
            }
        }

        // 5. Nitro / Purple Shockwave Afterburner layer
        val targetNitroVol = when {
            hud.finished -> 0f
            hud.isShockwave -> 0.78f
            hud.isNitroActive -> 0.56f
            else -> 0f
        }
        smoothedNitroVol += (targetNitroVol - smoothedNitroVol) * 0.34f
        if (nitroJetSoundId in loadedIds) {
            if (smoothedNitroVol > 0.02f) {
                val nitroRate = if (hud.isShockwave) 1.32f else 1.05f
                if (nitroStreamId == 0) {
                    nitroStreamId = soundPool.play(nitroJetSoundId, smoothedNitroVol, smoothedNitroVol, 2, -1, nitroRate)
                } else {
                    soundPool.setVolume(nitroStreamId, smoothedNitroVol, smoothedNitroVol)
                    soundPool.setRate(nitroStreamId, nitroRate)
                }
            } else if (nitroStreamId != 0) {
                soundPool.setVolume(nitroStreamId, 0f, 0f)
            }
        }
    }

    fun pause() {
        runCatching { soundPool.autoPause() }
        stopShowroomRev()
    }

    fun resume() {
        if (enabled && !released) {
            runCatching { soundPool.autoResume() }
        }
    }

    private fun silenceActiveLoops() {
        if (engineStreamId != 0) runCatching { soundPool.setVolume(engineStreamId, 0f, 0f) }
        if (tunnelEchoStreamId != 0) runCatching { soundPool.setVolume(tunnelEchoStreamId, 0f, 0f) }
        if (tireStreamId != 0) runCatching { soundPool.setVolume(tireStreamId, 0f, 0f) }
        if (nitroStreamId != 0) runCatching { soundPool.setVolume(nitroStreamId, 0f, 0f) }
    }

    fun release() {
        if (released) return
        released = true
        stopShowroomRev()
        runCatching { soundPool.release() }
    }

    companion object {
        fun basePitchForCar(carId: String): Float = when (carId) {
            "apex_volt" -> 0.78f       // BMW M4 CSL GT: deeper twin-turbo inline-6 rasp
            "valkyrie_gt" -> 1.04f     // AMG ONE Black Series: true F1 hybrid screamer
            "spectre_neon" -> 0.96f    // Ferrari SF90 XX: crisp twin-turbo V8
            "phantom_m9" -> 1.02f      // Lamborghini Revuelto: V12 high-RPM howl
            "aether_v12" -> 1.08f      // Porsche 911 GT3 RS: flat-6 motorsport screamer
            "zenith_hyperion" -> 0.92f // Apex Hyperion Jesko: hyper-V8 roar
            else -> 1.0f
        }
    }
}
