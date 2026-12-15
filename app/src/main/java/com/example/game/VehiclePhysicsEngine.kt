package com.example.game

import com.example.data.model.GarageCar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.math.sin

data class ControlInputs(
    val steerLeft: Boolean = false,
    val steerRight: Boolean = false,
    val throttle: Boolean = true,
    val brakeDrift: Boolean = false,
    val nitroPressed: Boolean = false,
    val touchDriveEnabled: Boolean = false,
    val targetLaneOffset: Float = 0f // -1 left, 0 center, +1 right in TouchDrive
)

data class AiOpponent(
    val id: String,
    val name: String,
    val paintHex: String,
    var progress: Float,
    var lateralOffset: Float,
    val baseSpeedMps: Float,
    var x: Float = 0f,
    var z: Float = 0f,
    var yaw: Float = 0f,
    var speedKmh: Float = 0f,
    var lap: Int = 1,
    val carId: String = "valkyrie_gt"
)

data class Particle3D(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.5f,
    var size: Float = 0.5f,
    var kind: Int = 0 // 0=nitro_cyan, 1=shockwave_magenta, 2=spark_gold, 3=smoke
)

data class SkidMark(
    var active: Boolean = false,
    var x0: Float = 0f,
    var z0: Float = 0f,
    var x1: Float = 0f,
    var z1: Float = 0f,
    var nx: Float = 1f,
    var nz: Float = 0f,
    var life: Float = 0f
)

data class RaceHudSnapshot(
    val speedKmh: Int = 0,
    val rpmNormalized: Float = 0.1f,
    val gear: Int = 1,
    val nitro: Float = 65f,
    val isNitroActive: Boolean = false,
    val isShockwave: Boolean = false,
    val isDrifting: Boolean = false,
    val isBraking: Boolean = false,
    val isAccelerating: Boolean = false,
    val driftAngleDeg: Int = 0,
    val driftScore: Int = 0,
    val lap: Int = 1,
    val totalLaps: Int = 2,
    val isSprint: Boolean = false,
    val inTunnel: Boolean = false,
    val progress: Float = 0f,
    val elapsedMs: Long = 0L,
    val position: Int = 1,
    val totalRacers: Int = 4,
    val touchDriveEnabled: Boolean = false,
    val laneIndex: Int = 0,
    val posX: Float = 0f,
    val posZ: Float = 0f,
    val yaw: Float = 0f,
    val bannerMessage: String? = null,
    val bonusCreditsEarned: Int = 0,
    val lastImpactTimeMs: Long = -1L,
    val lastImpactStrength: Float = 0f,
    val finished: Boolean = false,
    val finishTimeMs: Long = 0L
)

class VehiclePhysicsEngine(
    val world: TrackWorld,
    private val car: GarageCar,
    private val spawnSlot: Int = 0,
    includeAiOpponents: Boolean = true
) {
    // World pose
    var posX: Float = 0f
    var posZ: Float = 0f
    var yaw: Float = 0f

    // Velocity components in world space & local frame
    var velX: Float = 0f
    var velZ: Float = 0f
    var forwardSpeedMps: Float = 0f
    var lateralSpeedMps: Float = 0f
    var yawRate: Float = 0f

    // Visual chassis dynamics
    var visualRollRad: Float = 0f
    var visualPitchRad: Float = 0f
    var visualSteerAngleRad: Float = 0f
    var wheelSpinRad: Float = 0f
    var visualDriftSlipRad: Float = 0f
    var brakeIntensity: Float = 0f
    var indicatorSignal: Int = 0 // -1 left, 0 off, +1 right
    var inTunnel: Boolean = false

    // Nitro & Drift state
    var nitro: Float = 75f
    var isNitroActive: Boolean = false
    var isShockwave: Boolean = false
    private var lastNitroPressState: Boolean = false
    private var lastNitroTapTimeMs: Long = 0L

    var isDrifting: Boolean = false
    var currentDriftPoints: Float = 0f
    var totalDriftScore: Int = 0

    // Progress & Laps / Sprints
    var currentLap: Int = 1
    var lapProgress: Float = 0f
    private var prevRoadProgress: Float = 0f
    private var accumulatedProgress: Float = 0f
    private var sprintFiftyBannerShown: Boolean = false
    private var sprintFinalBannerShown: Boolean = false
    private var tunnelBannerCooldownSec: Float = 0f
    var elapsedMs: Long = 0L
    var finished: Boolean = false
    var finishTimeMs: Long = 0L

    // Street race feedback & nitro pads
    private var bannerText: String? = null
    private var bannerTimerSec: Float = 0f
    var bonusCreditsEarned: Int = 0
    private var lastImpactTimeMs: Long = -1L
    private var lastImpactStrength: Float = 0f
    private val padCooldowns = mutableMapOf<Int, Float>()

    // AI Opponents with varied 3D hypercar models
    val aiOpponents: List<AiOpponent> = if (includeAiOpponents) {
        val baseMps = (car.effectiveTopSpeedKmh() / 3.6f)
        val pool = listOf("valkyrie_gt", "spectre_neon", "phantom_m9", "aether_v12", "zenith_hyperion", "apex_volt")
            .filter { it != car.carId }
        listOf(
            AiOpponent("ai_1", "Kurogane_AI", "#FF2A85", 0.015f, -3.2f, baseMps * 0.87f, carId = pool[0]),
            AiOpponent("ai_2", "Veloce_GT", "#FFB800", 0.022f, 3.2f, baseMps * 0.92f, carId = pool[1]),
            AiOpponent("ai_3", "Nova_Apex", "#00E676", 0.009f, 0.4f, baseMps * 0.82f, carId = pool[2])
        )
    } else {
        emptyList()
    }

    // Pre-allocated particle & tire skidmark ring buffers (zero GC)
    val particles = Array(96) { Particle3D() }
    private var particleCursor = 0

    val skidMarks = Array(110) { SkidMark() }
    private var skidCursor = 0
    private var prevSkidValid = false
    private var prevLeftSkidX = 0f
    private var prevLeftSkidZ = 0f
    private var prevRightSkidX = 0f
    private var prevRightSkidZ = 0f

    // Cached car parameters
    private val maxSpeedMps: Float = car.effectiveTopSpeedKmh() / 3.6f
    private val accelStrength: Float = car.effectiveAccel()
    private val handlingStrength: Float = car.effectiveHandling()
    private val nitroStrength: Float = car.effectiveNitro()
    private val driftLooseFactor: Float = 0.75f + car.driftBias.toFloat() * 0.65f
    private val suspensionDamp: Float = 0.7f + car.suspensionStiffness.toFloat() * 0.6f

    init {
        val (startPos, startYaw) = world.startPosition(spawnSlot)
        posX = startPos.x
        posZ = startPos.z
        yaw = startYaw
        val sample = world.nearestRoadPoint(posX, posZ)
        prevRoadProgress = sample.normalizedProgress
        updateAiOpponents(0f)
    }

    fun step(dt: Float, inputs: ControlInputs, raceActive: Boolean) {
        if (!raceActive) {
            updateParticles(dt)
            return
        }

        if (!finished) {
            elapsedMs += (dt * 1000f).toLong()
        }

        if (bannerTimerSec > 0f) {
            bannerTimerSec -= dt
            if (bannerTimerSec <= 0f) bannerText = null
        }
        if (tunnelBannerCooldownSec > 0f) {
            tunnelBannerCooldownSec = (tunnelBannerCooldownSec - dt).coerceAtLeast(0f)
        }

        padCooldowns.entries.forEach { it.setValue((it.value - dt).coerceAtLeast(0f)) }

        val road = world.nearestRoadPoint(posX, posZ)
        val wasInTunnel = inTunnel
        inTunnel = world.tunnelMask[road.splineIndex]
        if (inTunnel && !wasInTunnel && tunnelBannerCooldownSec <= 0f && !finished) {
            tunnelBannerCooldownSec = 8f
            showBanner("SUBWAY UNDERPASS!", 1.2f)
        }

        // Nitro activation logic (tap = Nitro, double-tap or full bar = Shockwave)
        val nitroEdgePressed = inputs.nitroPressed && !lastNitroPressState
        lastNitroPressState = inputs.nitroPressed

        if (nitroEdgePressed) {
            val now = elapsedMs
            if (isNitroActive) {
                if (nitro > 85f && !isShockwave) {
                    isShockwave = true
                    showBanner("SHOCKWAVE NITRO!", 1.4f)
                } else {
                    isNitroActive = false
                    isShockwave = false
                }
            } else if (nitro >= 12f) {
                isNitroActive = true
                isShockwave = (nitro >= 92f) || (now - lastNitroTapTimeMs < 380L && nitro >= 45f)
                if (isShockwave) {
                    showBanner("PURPLE SHOCKWAVE!", 1.4f)
                }
            }
            lastNitroTapTimeMs = now
        }

        if (inputs.nitroPressed && !isNitroActive && nitro >= 15f && !inputs.brakeDrift) {
            isNitroActive = true
            if (nitro >= 95f) isShockwave = true
        }

        if (isNitroActive) {
            val drainRate = if (isShockwave) (22f / nitroStrength) else (12.5f / nitroStrength)
            nitro = (nitro - drainRate * dt).coerceAtLeast(0f)
            if (nitro <= 0.5f) {
                nitro = 0f
                isNitroActive = false
                isShockwave = false
            }
        } else {
            nitro = (nitro + 1.8f * dt).coerceAtMost(100f)
        }

        // Steering computation: Manual vs TouchDrive Assist
        val steerInput: Float
        if (inputs.touchDriveEnabled) {
            val lookAhead = if (world.isClosedLoop) {
                (road.normalizedProgress + 0.025f) % 1f
            } else {
                (road.normalizedProgress + 0.025f).coerceAtMost(0.9999f)
            }
            val laneLateral = inputs.targetLaneOffset * (world.roadHalfWidth * 0.52f)
            val (targetPt, _) = world.sampleAtProgress(lookAhead, laneLateral)
            val desiredYaw = atan2(targetPt.x - posX, -(targetPt.z - posZ))
            val err = TrackWorld.angleDelta(yaw, desiredYaw)
            steerInput = (err * 2.4f).coerceIn(-1f, 1f)
        } else {
            steerInput = when {
                inputs.steerLeft && !inputs.steerRight -> -1f
                inputs.steerRight && !inputs.steerLeft -> 1f
                else -> 0f
            }
        }

        visualSteerAngleRad += ((steerInput * 0.48f) - visualSteerAngleRad) * (dt * 14f).coerceAtMost(1f)

        val fwdX = sin(yaw)
        val fwdZ = -cos(yaw)
        val rightX = cos(yaw)
        val rightZ = sin(yaw)

        forwardSpeedMps = velX * fwdX + velZ * fwdZ
        lateralSpeedMps = velX * rightX + velZ * rightZ

        val speedAbs = abs(forwardSpeedMps)
        val effectiveMaxMps = when {
            isShockwave -> maxSpeedMps * 1.24f
            isNitroActive -> maxSpeedMps * 1.13f
            else -> maxSpeedMps
        }

        // Effective Throttle: Manual requires ▲ ACCEL; TouchDrive auto-gasses unless braking
        val effectiveThrottle = if (inputs.touchDriveEnabled) !inputs.brakeDrift else inputs.throttle

        // Drift detection & physics (▼ Brake + Steering at speed initiates drift)
        val wantsDrift = inputs.brakeDrift && speedAbs > 11f && (abs(steerInput) > 0.15f || abs(lateralSpeedMps) > 3.2f)
        isDrifting = wantsDrift && !finished

        // Longitudinal acceleration, braking & coasting engine-brake
        val driveForce = when {
            finished -> -forwardSpeedMps * 1.6f
            isShockwave -> 39f * accelStrength * nitroStrength
            isNitroActive -> 29f * accelStrength * nitroStrength
            inputs.brakeDrift && !isDrifting -> {
                if (forwardSpeedMps > 2.2f) -32f else -10f
            }
            effectiveThrottle -> {
                val speedRatio = (forwardSpeedMps / effectiveMaxMps).coerceIn(0f, 1.2f)
                val torqueCurve = (1.18f - 0.55f * speedRatio * speedRatio).coerceAtLeast(0.18f)
                22f * accelStrength * torqueCurve
            }
            isDrifting -> 6.0f * accelStrength
            else -> {
                // Coasting deceleration (engine brake) when releasing ▲ ACCEL
                if (forwardSpeedMps > 0.4f) -4.8f else if (forwardSpeedMps < -0.4f) 5.5f else -forwardSpeedMps * 4f
            }
        }

        val offRoad = road.distanceFromCenter > world.roadHalfWidth + 0.5f
        val dragCoeff = if (offRoad) 0.0085f else 0.0018f
        val drag = -forwardSpeedMps * abs(forwardSpeedMps) * dragCoeff

        forwardSpeedMps = (forwardSpeedMps + (driveForce + drag) * dt)
            .coerceIn(-16f, effectiveMaxMps * 1.04f)

        // Turning & Lateral Grip
        val speedTurnFactor = (speedAbs / 18f).coerceIn(0f, 1f)
        val baseTurnRate = if (isDrifting) {
            2.18f * handlingStrength * driftLooseFactor
        } else {
            1.68f * handlingStrength
        }
        val targetYawRate = steerInput * baseTurnRate * speedTurnFactor * (if (forwardSpeedMps >= -0.5f) 1f else -1f)
        yawRate += (targetYawRate - yawRate) * (dt * (if (isDrifting) 7f else 11f)).coerceAtMost(1f)
        yaw = TrackWorld.normalizeAngle(yaw + yawRate * dt)

        val lateralGrip = if (isDrifting) {
            2.6f / driftLooseFactor
        } else {
            9.5f * handlingStrength * suspensionDamp
        }
        lateralSpeedMps -= lateralSpeedMps * (lateralGrip * dt).coerceAtMost(0.92f)

        val newFwdX = sin(yaw)
        val newFwdZ = -cos(yaw)
        val newRightX = cos(yaw)
        val newRightZ = sin(yaw)
        velX = newFwdX * forwardSpeedMps + newRightX * lateralSpeedMps
        velZ = newFwdZ * forwardSpeedMps + newRightZ * lateralSpeedMps

        posX += velX * dt
        posZ += velZ * dt

        // Street Corridor Guardrail / Curb Barrier Collision
        val postRoad = world.nearestRoadPoint(posX, posZ)
        val maxLateral = world.roadHalfWidth - 1.15f
        if (abs(postRoad.signedOffset) > maxLateral) {
            val clampedOffset = sign(postRoad.signedOffset) * maxLateral
            posX = postRoad.x + postRoad.normalX * clampedOffset
            posZ = postRoad.z + postRoad.normalZ * clampedOffset

            val normalVel = velX * postRoad.normalX + velZ * postRoad.normalZ
            if (normalVel * sign(postRoad.signedOffset) > 0f) {
                velX -= postRoad.normalX * normalVel * 1.25f
                velZ -= postRoad.normalZ * normalVel * 1.25f
                velX *= 0.88f
                velZ *= 0.88f
                if (abs(normalVel) > 3.5f) {
                    lastImpactTimeMs = elapsedMs
                    lastImpactStrength = (abs(normalVel) / 18f).coerceIn(0.25f, 1.0f)
                }
                spawnParticle(posX, 0.4f, posZ, -postRoad.normalX * 6f, 3.5f, -postRoad.normalZ * 6f, 0.35f, 0.45f, 2)
                spawnParticle(posX, 0.5f, posZ, -postRoad.normalX * 4f, 4.5f, -postRoad.normalZ * 4f, 0.30f, 0.40f, 2)
            }
            val roadYaw = atan2(postRoad.tangentX, -postRoad.tangentZ)
            yaw = TrackWorld.normalizeAngle(yaw + TrackWorld.angleDelta(yaw, roadYaw) * 0.25f)
        }

        // Visual roll, pitch, brake lights, indicators, slip & wheel spin
        val targetRoll = (-yawRate * (forwardSpeedMps / 45f) * (0.14f / suspensionDamp)).coerceIn(-0.16f, 0.16f)
        val targetPitch = ((driveForce / 35f) * 0.06f).coerceIn(-0.07f, 0.07f)
        visualRollRad += (targetRoll - visualRollRad) * (dt * 10f).coerceAtMost(1f)
        visualPitchRad += (targetPitch - visualPitchRad) * (dt * 9f).coerceAtMost(1f)
        val targetBrake = when {
            inputs.brakeDrift || finished -> 1.0f
            isDrifting -> 0.85f
            driveForce < -5f -> 0.55f
            else -> 0.0f
        }
        brakeIntensity += (targetBrake - brakeIntensity) * (dt * 14f).coerceAtMost(1f)
        indicatorSignal = when {
            steerInput < -0.25f -> -1
            steerInput > 0.25f -> 1
            else -> 0
        }
        val targetSlip = if (isDrifting) (steerInput * 0.32f * driftLooseFactor) else (-lateralSpeedMps * 0.015f)
        visualDriftSlipRad += (targetSlip - visualDriftSlipRad) * (dt * 8f).coerceAtMost(1f)
        wheelSpinRad = (wheelSpinRad + forwardSpeedMps * dt * 2.6f) % (2f * PI.toFloat())

        // Drift nitro charge, tire smoke, sparks & asphalt skidmarks
        if (isDrifting) {
            val slipIntensity = (abs(lateralSpeedMps) + abs(steerInput) * 10f).coerceIn(4f, 25f)
            nitro = (nitro + slipIntensity * 0.85f * dt).coerceAtMost(100f)
            currentDriftPoints += slipIntensity * 14f * dt

            val slipYaw = yaw + visualDriftSlipRad
            val sFwdX = sin(slipYaw); val sFwdZ = -cos(slipYaw)
            val sRightX = cos(slipYaw); val sRightZ = sin(slipYaw)
            val rearHalfTrack = car.spec().bodyWidth * 0.435f
            val rearAxleDist = car.spec().bodyLength * 0.30f
            val lx = posX - sFwdX * rearAxleDist - sRightX * rearHalfTrack
            val lz = posZ - sFwdZ * rearAxleDist - sRightZ * rearHalfTrack
            val rx = posX - sFwdX * rearAxleDist + sRightX * rearHalfTrack
            val rz = posZ - sFwdZ * rearAxleDist + sRightZ * rearHalfTrack

            if (prevSkidValid) {
                val segDist = hypot((lx - prevLeftSkidX).toDouble(), (lz - prevLeftSkidZ).toDouble()).toFloat()
                if (segDist > 0.35f && segDist < 5f) {
                    emitSkidMark(prevLeftSkidX, prevLeftSkidZ, lx, lz, sRightX, sRightZ)
                    emitSkidMark(prevRightSkidX, prevRightSkidZ, rx, rz, sRightX, sRightZ)
                    prevLeftSkidX = lx; prevLeftSkidZ = lz
                    prevRightSkidX = rx; prevRightSkidZ = rz
                }
            } else {
                prevLeftSkidX = lx; prevLeftSkidZ = lz
                prevRightSkidX = rx; prevRightSkidZ = rz
                prevSkidValid = true
            }

            if (particleCursor % 2 == 0) {
                spawnParticle(
                    lx, 0.18f, lz,
                    -newFwdX * 2f, 1.4f, -newFwdZ * 2f,
                    0.42f, 0.65f, 3
                )
            }
            if (abs(visualDriftSlipRad) > 0.2f) {
                spawnParticle(
                    rx, 0.2f, rz,
                    -newFwdX * 4f, 2.2f, -newFwdZ * 4f,
                    0.25f, 0.35f, 2
                )
            }
        } else {
            prevSkidValid = false
            if (currentDriftPoints > 0f) {
                val banked = currentDriftPoints.toInt()
                if (banked >= 25) {
                    totalDriftScore += banked
                    bonusCreditsEarned += (banked / 15).coerceAtMost(120)
                }
                currentDriftPoints = 0f
            }
        }

        // Exhaust nitro plasma wisps aligned to each car's exhaust ports
        if (isNitroActive) {
            val kind = if (isShockwave) 1 else 0
            val tailDist = car.spec().bodyLength * 0.5f + 0.25f
            for (port in car.spec().exhaustPorts) {
                spawnParticle(
                    posX - newFwdX * tailDist + newRightX * port.x,
                    port.y + (Math.random().toFloat() - 0.5f) * 0.04f,
                    posZ - newFwdZ * tailDist + newRightZ * port.x,
                    -newFwdX * 15f + (Math.random().toFloat() - 0.5f) * 1.4f,
                    (Math.random().toFloat() - 0.5f) * 0.6f,
                    -newFwdZ * 15f + (Math.random().toFloat() - 0.5f) * 1.4f,
                    0.20f,
                    if (isShockwave) 0.62f else 0.40f,
                    kind
                )
            }
        }

        // Nitro pickup collisions
        for (pad in world.nitroPads) {
            if ((padCooldowns[pad.id] ?: 0f) <= 0f) {
                val dist = hypot((posX - pad.x).toDouble(), (posZ - pad.z).toDouble()).toFloat()
                if (dist < 3.4f) {
                    padCooldowns[pad.id] = 6f
                    val gain = if (pad.isSuper) 55f else 32f
                    nitro = (nitro + gain).coerceAtMost(100f)
                    if (pad.isSuper) {
                        isNitroActive = true
                        isShockwave = nitro >= 88f
                        showBanner("SUPER NITRO PAD!", 1.1f)
                    } else {
                        showBanner("+NITRO BOOST", 0.9f)
                    }
                    bonusCreditsEarned += 25
                }
            }
        }

        // Progress & Lap / Sprint Finish tracking
        if (world.isSprint) {
            val deltaProg = postRoad.normalizedProgress - prevRoadProgress
            if (abs(deltaProg) < 0.4f) {
                accumulatedProgress = (accumulatedProgress + deltaProg).coerceIn(0f, 1.0f)
            } else {
                accumulatedProgress = postRoad.normalizedProgress
            }
            prevRoadProgress = postRoad.normalizedProgress
            lapProgress = postRoad.normalizedProgress.coerceIn(0f, 1f)

            if (!finished) {
                if (lapProgress >= 0.50f && !sprintFiftyBannerShown) {
                    sprintFiftyBannerShown = true
                    showBanner("50% SPRINT CHECKPOINT!", 1.3f)
                }
                if (lapProgress >= 0.82f && !sprintFinalBannerShown) {
                    sprintFinalBannerShown = true
                    showBanner("FINAL STRETCH!", 1.4f)
                }
                if (lapProgress >= 0.985f) {
                    finished = true
                    finishTimeMs = elapsedMs
                    currentLap = 1
                    showBanner("FINISH!", 3.0f)
                }
            }
        } else {
            val deltaProg = postRoad.normalizedProgress - prevRoadProgress
            val wrappedDelta = when {
                deltaProg < -0.5f -> deltaProg + 1f
                deltaProg > 0.5f -> deltaProg - 1f
                else -> deltaProg
            }
            accumulatedProgress += wrappedDelta
            prevRoadProgress = postRoad.normalizedProgress
            lapProgress = accumulatedProgress.coerceAtLeast(0f)

            if (!finished) {
                val newLap = (accumulatedProgress.toInt() + 1).coerceAtLeast(1)
                if (newLap > currentLap && newLap <= world.totalLaps) {
                    currentLap = newLap
                    showBanner("FINAL LAP!", 1.5f)
                }
                if (accumulatedProgress >= world.totalLaps.toFloat()) {
                    finished = true
                    finishTimeMs = elapsedMs
                    currentLap = world.totalLaps
                    showBanner("FINISH!", 3.0f)
                }
            }
        }

        updateAiOpponents(dt)
        updateParticles(dt)
        updateSkidMarks(dt)
    }

    private fun updateAiOpponents(dt: Float) {
        if (aiOpponents.isEmpty()) return
        for (ai in aiOpponents) {
            val deltaProgress = (ai.baseSpeedMps * dt) / world.totalLength
            ai.progress = if (world.isSprint) {
                (ai.progress + deltaProgress).coerceAtMost(0.995f)
            } else {
                ai.progress + deltaProgress
            }
            val (pt, aiYaw) = world.sampleAtProgress(ai.progress, ai.lateralOffset)
            ai.x = pt.x
            ai.z = pt.z
            ai.yaw = aiYaw
            ai.speedKmh = ai.baseSpeedMps * 3.6f
            ai.lap = if (world.isSprint) 1 else (ai.progress.toInt() + 1)

            if (dt > 0f) {
                val dx = posX - ai.x
                val dz = posZ - ai.z
                val dist = hypot(dx.toDouble(), dz.toDouble()).toFloat()
                if (dist in 0.01f..2.6f) {
                    val pushX = dx / dist
                    val pushZ = dz / dist
                    posX += pushX * (2.6f - dist) * 0.6f
                    posZ += pushZ * (2.6f - dist) * 0.6f
                    velX += pushX * 5f
                    velZ += pushZ * 5f
                    lastImpactTimeMs = elapsedMs
                    lastImpactStrength = 0.72f
                    spawnParticle((posX + ai.x) * 0.5f, 0.6f, (posZ + ai.z) * 0.5f, pushX * 4f, 3f, pushZ * 4f, 0.3f, 0.45f, 2)
                }
            }
        }
    }

    private fun emitSkidMark(x0: Float, z0: Float, x1: Float, z1: Float, nx: Float, nz: Float) {
        val s = skidMarks[skidCursor]
        skidCursor = (skidCursor + 1) % skidMarks.size
        s.active = true
        s.x0 = x0; s.z0 = z0
        s.x1 = x1; s.z1 = z1
        s.nx = nx; s.nz = nz
        s.life = 5.5f
    }

    private fun updateSkidMarks(dt: Float) {
        for (s in skidMarks) {
            if (!s.active) continue
            s.life -= dt
            if (s.life <= 0f) s.active = false
        }
    }

    private fun spawnParticle(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        life: Float, size: Float, kind: Int
    ) {
        val p = particles[particleCursor]
        particleCursor = (particleCursor + 1) % particles.size
        p.active = true
        p.x = x
        p.y = y
        p.z = z
        p.vx = vx
        p.vy = vy
        p.vz = vz
        p.life = life
        p.maxLife = life
        p.size = size
        p.kind = kind
    }

    private fun updateParticles(dt: Float) {
        for (p in particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            if (p.kind == 2) {
                p.vy -= 9.8f * dt
            }
        }
    }

    private fun showBanner(text: String, durationSec: Float) {
        bannerText = text
        bannerTimerSec = durationSec
    }

    fun snapshot(
        inputs: ControlInputs,
        remoteOpponentsProgress: List<Float> = emptyList()
    ): RaceHudSnapshot {
        val speedKmh = abs(forwardSpeedMps * 3.6f).toInt()
        val maxKmh = car.effectiveTopSpeedKmh()
        val speedFrac = (speedKmh / maxKmh).coerceIn(0f, 1.2f)
        val gear = (1 + (speedFrac * 5.2f).toInt()).coerceIn(1, 6)
        val gearBand = 1f / 6f
        val rpm = (((speedFrac - (gear - 1) * gearBand) / gearBand) * 0.72f + 0.28f).coerceIn(0.2f, 1.0f)

        val aheadCount = if (remoteOpponentsProgress.isNotEmpty()) {
            remoteOpponentsProgress.count { it > lapProgress }
        } else {
            aiOpponents.count { it.progress > lapProgress }
        }
        val totalCount = if (remoteOpponentsProgress.isNotEmpty()) {
            remoteOpponentsProgress.size + 1
        } else {
            aiOpponents.size + 1
        }

        val laneIdx = when {
            inputs.targetLaneOffset < -0.3f -> -1
            inputs.targetLaneOffset > 0.3f -> 1
            else -> 0
        }

        return RaceHudSnapshot(
            speedKmh = speedKmh,
            rpmNormalized = rpm,
            gear = gear,
            nitro = nitro,
            isNitroActive = isNitroActive,
            isShockwave = isShockwave,
            isDrifting = isDrifting,
            isBraking = inputs.brakeDrift,
            isAccelerating = if (inputs.touchDriveEnabled) !inputs.brakeDrift else inputs.throttle,
            driftAngleDeg = abs(Math.toDegrees(visualDriftSlipRad.toDouble())).toInt(),
            driftScore = totalDriftScore + currentDriftPoints.toInt(),
            lap = currentLap,
            totalLaps = world.totalLaps,
            isSprint = world.isSprint,
            inTunnel = inTunnel,
            progress = (lapProgress / world.totalLaps.toFloat()).coerceIn(0f, 1f),
            elapsedMs = elapsedMs,
            position = (1 + aheadCount).coerceAtMost(totalCount),
            totalRacers = totalCount,
            touchDriveEnabled = inputs.touchDriveEnabled,
            laneIndex = laneIdx,
            posX = posX,
            posZ = posZ,
            yaw = yaw,
            bannerMessage = bannerText,
            bonusCreditsEarned = bonusCreditsEarned,
            lastImpactTimeMs = lastImpactTimeMs,
            lastImpactStrength = lastImpactStrength,
            finished = finished,
            finishTimeMs = finishTimeMs
        )
    }
}
