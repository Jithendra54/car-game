package com.example.game.gl

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.data.model.CarCatalog
import com.example.data.model.GarageCar
import com.example.data.model.RaceTelemetry
import com.example.data.model.RimStyle
import com.example.game.AtmosphereController
import com.example.game.AtmosphereState
import com.example.game.ControlInputs
import com.example.game.DriveCameraMode
import com.example.game.EffectiveRenderProfile
import com.example.game.GpuAutoTune
import com.example.game.GraphicsQualityPreset
import com.example.game.RaceHudSnapshot
import com.example.game.TimeOfDayPreset
import com.example.game.TrackWorld
import com.example.game.VehiclePhysicsEngine
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

class NeonRaceRenderer(
    val world: TrackWorld,
    val physics: VehiclePhysicsEngine,
    private val playerCar: GarageCar,
    initialQuality: GraphicsQualityPreset = GraphicsQualityPreset.HIGH,
    initialTimeOfDay: TimeOfDayPreset = TimeOfDayPreset.LIVE_CYCLE,
    private val onHudUpdate: (RaceHudSnapshot) -> Unit,
    private val onMultiplayerSync: (RaceHudSnapshot) -> Unit
) : AdaptivePacingRenderer {

    @Volatile
    var currentInputs = ControlInputs(touchDriveEnabled = false)

    @Volatile
    var raceActive: Boolean = true

    @Volatile
    var qualityPreset: GraphicsQualityPreset = initialQuality

    @Volatile
    private var dynamicStepLevel: Int = 0

    @Volatile
    private var activeProfile: EffectiveRenderProfile =
        GpuAutoTune.resolveProfile(initialQuality, isShowroom = false, dynamicStepLevel = 0)

    private var avgFrameMs: Float = 16f
    private var slowFrameStreak: Int = 0
    private var fastFrameStreak: Int = 0
    private var shadowFrameCounter: Int = 0

    @Volatile
    var timeOfDayPreset: TimeOfDayPreset = initialTimeOfDay

    @Volatile
    var cameraMode: DriveCameraMode = DriveCameraMode.CHASE

    @Volatile
    private var remoteRacers: List<RaceTelemetry> = emptyList()

    fun updateRemoteRacers(racers: List<RaceTelemetry>) {
        remoteRacers = racers
    }

    private lateinit var shadowProgram: ApexPbrShaders.ShadowDepthProgram
    private lateinit var skyProgram: ApexPbrShaders.SkyDomeProgram
    private lateinit var pbrProgram: ApexPbrShaders.PbrSceneProgram
    private lateinit var bloomThreshProgram: ApexPbrShaders.BloomThresholdProgram
    private lateinit var blurProgram: ApexPbrShaders.GaussianBlurProgram
    private lateinit var compositeProgram: ApexPbrShaders.CompositeProgram

    private lateinit var textures: PbrTextureSet
    private lateinit var fbos: PostProcessFbos

    private lateinit var roadMesh: PbrGpuMesh
    private lateinit var envMesh: PbrGpuMesh
    private var builtPropStep: Int = -1
    private var glInitialized = false

    private lateinit var playerChassisMesh: PbrGpuMesh
    private val catalogChassisMeshes = mutableMapOf<String, PbrGpuMesh>()
    private lateinit var playerWheelMesh: PbrGpuMesh
    private lateinit var rivalWheelMesh: PbrGpuMesh
    private lateinit var caliperMesh: PbrGpuMesh
    private lateinit var contactShadowMesh: PbrGpuMesh
    private lateinit var underglowMesh: PbrGpuMesh
    private lateinit var nitroConeMesh: PbrGpuMesh
    private lateinit var machRingMesh: PbrGpuMesh
    private lateinit var softParticleMesh: PbrGpuMesh
    private lateinit var sparkStreakMesh: PbrGpuMesh
    private lateinit var skidQuadMesh: PbrGpuMesh

    // Pre-allocated matrices & math buffers (zero GC allocations in onDrawFrame)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val lightProjMatrix = FloatArray(16)
    private val lightViewMatrix = FloatArray(16)
    private val lightVpMatrix = FloatArray(16)
    private val lightMvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    private val playerPaintRgb = HighPolyCarBuilder.parseHexColor(playerCar.paintHex)
    private val playerUnderglowRgb = HighPolyCarBuilder.parseHexColor(playerCar.underglowHex)
    private val defaultWhite = floatArrayOf(1f, 1f, 1f)

    private var surfaceWidth = 1280
    private var surfaceHeight = 720
    private var lastFrameNanos = 0L
    private var totalTimeSec = 0f
    private var lastHudDispatchMs = 0L
    private var lastMpDispatchMs = 0L

    // Smooth camera state
    private var camX = 0f
    private var camY = 3.2f
    private var camZ = 10f
    private var lookX = 0f
    private var lookY = 1.0f
    private var lookZ = 0f
    private var currentFov = 58f

    override fun targetFrameIntervalMs(): Long = activeProfile.targetFrameIntervalMs

    override fun minCompositorYieldMs(): Long = activeProfile.minCompositorYieldMs

    override fun onFrameTiming(frameDurationMs: Long) {
        avgFrameMs = avgFrameMs * 0.85f + frameDurationMs * 0.15f
        val thresholdMs = if (dynamicStepLevel == 0) 34L else 54L
        if (frameDurationMs > thresholdMs || avgFrameMs > thresholdMs + 4f) {
            slowFrameStreak++
            fastFrameStreak = 0
            if (slowFrameStreak >= 12 && dynamicStepLevel < 2) {
                dynamicStepLevel++
                slowFrameStreak = 0
                GpuAutoTune.markDynamicStepDownActive(true)
            }
        } else {
            slowFrameStreak = 0
            if (!GpuAutoTune.isSoftwareOrEmulatorGpu && dynamicStepLevel > 0 && frameDurationMs < 15L) {
                fastFrameStreak++
                if (fastFrameStreak >= 180) {
                    dynamicStepLevel--
                    fastFrameStreak = 0
                    GpuAutoTune.markDynamicStepDownActive(dynamicStepLevel > 0)
                }
            } else {
                fastFrameStreak = 0
            }
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GpuAutoTune.detectFromGlRenderer(
            GLES30.glGetString(GLES30.GL_RENDERER),
            GLES30.glGetString(GLES30.GL_VENDOR)
        )
        activeProfile = GpuAutoTune.resolveProfile(qualityPreset, isShowroom = false, dynamicStepLevel = dynamicStepLevel)

        GLES30.glClearColor(0.02f, 0.03f, 0.06f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)

        shadowProgram = ApexPbrShaders.ShadowDepthProgram()
        skyProgram = ApexPbrShaders.SkyDomeProgram()
        pbrProgram = ApexPbrShaders.PbrSceneProgram()
        bloomThreshProgram = ApexPbrShaders.BloomThresholdProgram()
        blurProgram = ApexPbrShaders.GaussianBlurProgram()
        compositeProgram = ApexPbrShaders.CompositeProgram()

        textures = PbrTextureSet()
        fbos = PostProcessFbos()

        roadMesh = WorldGeometryBuilder.buildRoadMesh(world)
        builtPropStep = activeProfile.propDensityStep
        envMesh = WorldGeometryBuilder.buildEnvironmentMesh(world, builtPropStep)

        val pSpec = playerCar.spec()
        playerChassisMesh = HighPolyCarBuilder.buildCarChassisMesh(pSpec)
        catalogChassisMeshes.clear()
        catalogChassisMeshes[pSpec.id] = playerChassisMesh

        // Build chassis meshes only for cars participating in this race
        for (ai in physics.aiOpponents) {
            if (!catalogChassisMeshes.containsKey(ai.carId)) {
                catalogChassisMeshes[ai.carId] = HighPolyCarBuilder.buildCarChassisMesh(CarCatalog.byId(ai.carId))
            }
        }

        val pRim = RimStyle.entries.firstOrNull { it.name == playerCar.rimStyle } ?: RimStyle.CARBON_AERO
        playerWheelMesh = HighPolyCarBuilder.buildWheelMesh(pRim)
        rivalWheelMesh = if (pRim == RimStyle.TITAN_SPLIT) {
            playerWheelMesh
        } else {
            HighPolyCarBuilder.buildWheelMesh(RimStyle.TITAN_SPLIT)
        }
        caliperMesh = HighPolyCarBuilder.buildBrakeCaliperMesh()
        contactShadowMesh = HighPolyCarBuilder.buildContactShadowMesh(pSpec.bodyWidth, pSpec.bodyLength)
        underglowMesh = HighPolyCarBuilder.buildUnderglowPlaneMesh(pSpec.bodyWidth, pSpec.bodyLength)
        nitroConeMesh = HighPolyCarBuilder.buildNitroConeMesh()
        machRingMesh = HighPolyCarBuilder.buildMachShockRingMesh()
        softParticleMesh = HighPolyCarBuilder.buildSoftParticleQuadMesh()
        sparkStreakMesh = HighPolyCarBuilder.buildSparkStreakMesh()
        skidQuadMesh = HighPolyCarBuilder.buildSkidQuadMesh()
        glInitialized = true

        camX = physics.posX - sin(physics.yaw) * 7.8f
        camZ = physics.posZ + cos(physics.yaw) * 7.8f
        camY = 2.6f
        lookX = physics.posX
        lookZ = physics.posZ
        lookY = 1.0f
        lastFrameNanos = System.nanoTime()
    }

    private fun chassisMeshForCarId(carId: String): PbrGpuMesh {
        return catalogChassisMeshes.getOrPut(carId) {
            HighPolyCarBuilder.buildCarChassisMesh(CarCatalog.byId(carId))
        }
    }

    override fun onSurfaceDestroyed() {
        if (!glInitialized) return
        glInitialized = false
        runCatching { fbos.release() }
        runCatching { textures.release() }
        runCatching { roadMesh.release() }
        runCatching { envMesh.release() }
        catalogChassisMeshes.values.distinct().forEach { mesh -> runCatching { mesh.release() } }
        catalogChassisMeshes.clear()
        runCatching { playerWheelMesh.release() }
        if (rivalWheelMesh !== playerWheelMesh) {
            runCatching { rivalWheelMesh.release() }
        }
        runCatching { caliperMesh.release() }
        runCatching { contactShadowMesh.release() }
        runCatching { underglowMesh.release() }
        runCatching { nitroConeMesh.release() }
        runCatching { machRingMesh.release() }
        runCatching { softParticleMesh.release() }
        runCatching { sparkStreakMesh.release() }
        runCatching { skidQuadMesh.release() }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        activeProfile = GpuAutoTune.resolveProfile(qualityPreset, isShowroom = false, dynamicStepLevel = dynamicStepLevel)
        fbos.ensureConfigured(surfaceWidth, surfaceHeight, activeProfile)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNanos = System.nanoTime()
        val rawDt = if (lastFrameNanos == 0L) 1f / 60f else (nowNanos - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = nowNanos
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        totalTimeSec += dt

        val profile = GpuAutoTune.resolveProfile(qualityPreset, isShowroom = false, dynamicStepLevel = dynamicStepLevel)
        activeProfile = profile
        fbos.ensureConfigured(surfaceWidth, surfaceHeight, profile)
        if (builtPropStep != profile.propDensityStep) {
            builtPropStep = profile.propDensityStep
            envMesh.release()
            envMesh = WorldGeometryBuilder.buildEnvironmentMesh(world, builtPropStep)
        }

        // 1. Physics Step
        val inputs = currentInputs
        val subSteps = if (dt > 0.025f) 2 else 1
        val subDt = dt / subSteps
        for (s in 0 until subSteps) {
            physics.step(subDt, inputs, raceActive)
        }

        // 2. Atmosphere & Time-of-Day Evaluation
        val atmo = AtmosphereController.evaluate(timeOfDayPreset, totalTimeSec)

        // 3. Camera Setup
        updateCamera(dt)
        val aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, currentFov, aspect, 0.35f, 1250f)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // 4. Shadow Pass (throttled on software/auto-tuned tiers)
        val shadowEnabled = fbos.shadowFbo != 0 && fbos.shadowSize > 0
        if (shadowEnabled) {
            val shouldUpdateShadow = shadowFrameCounter == 0 || (shadowFrameCounter % profile.shadowUpdateInterval == 0)
            shadowFrameCounter++
            if (shouldUpdateShadow) {
                renderShadowPass(atmo, includeEnvironment = profile.use9TapPcfShadows)
            }
        } else {
            Matrix.setIdentityM(lightVpMatrix, 0)
        }

        // 5. HDR Offscreen Scene Pass (with direct framebuffer fallback if offscreen FBO fails)
        val useOffscreen = fbos.hdrFbo != 0
        renderHdrScenePass(atmo, aspect, shadowEnabled, profile, useOffscreen)

        if (useOffscreen) {
            // 6. HDR Bloom Mip Blur Passes
            val bloomReady = profile.bloomEnabled && fbos.bloomPingFbo != 0 && fbos.bloomPongFbo != 0
            if (bloomReady) {
                renderBloomPasses(profile.bloomBlurPasses)
            }

            // 7. Final Composite (FXAA + Radial Motion Blur + ACES Filmic Tone Mapping)
            renderFinalComposite(atmo, profile, bloomReady)
        }

        // 8. Dispatch HUD & Multiplayer Snapshots
        val remotes = remoteRacers
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastHudDispatchMs >= 50L) {
            lastHudDispatchMs = nowMs
            val remoteProgress = remotes.map { (it.lap.toFloat() - 1f) + it.progress.toFloat() }
            onHudUpdate(physics.snapshot(inputs, remoteProgress))
        }
        if (nowMs - lastMpDispatchMs >= 160L) {
            lastMpDispatchMs = nowMs
            onMultiplayerSync(physics.snapshot(inputs))
        }
    }

    private fun updateCamera(dt: Float) {
        val fwdX = sin(physics.yaw)
        val fwdZ = -cos(physics.yaw)
        val speedNorm = (physics.forwardSpeedMps / 110f).coerceIn(0f, 1.15f)

        val desiredFov: Float
        val desiredX: Float
        val desiredY: Float
        val desiredZ: Float
        val targetLookX: Float
        val targetLookY: Float
        val targetLookZ: Float
        val camLerp: Float

        val isWide = surfaceWidth > surfaceHeight
        when (cameraMode) {
            DriveCameraMode.CHASE -> {
                desiredFov = when {
                    physics.isShockwave -> if (isWide) 66f else 74f
                    physics.isNitroActive -> if (isWide) 59f else 66f
                    else -> (if (isWide) 51f else 56f) + speedNorm * (if (isWide) 6f else 7f)
                }
                val camDist = when {
                    physics.isShockwave -> if (isWide) 5.8f else 6.3f
                    else -> if (isWide) 6.6f else 7.2f
                }
                val camYaw = physics.yaw + physics.visualDriftSlipRad * 0.42f
                desiredX = physics.posX - sin(camYaw) * camDist
                desiredZ = physics.posZ + cos(camYaw) * camDist
                desiredY = (if (isWide) 2.22f else 2.45f) - (if (physics.isShockwave) 0.18f else 0f)
                targetLookX = physics.posX + fwdX * 7.5f
                targetLookY = if (isWide) 1.08f else 0.95f
                targetLookZ = physics.posZ + fwdZ * 7.5f
                camLerp = (dt * 11f).coerceAtMost(1f)
            }
            DriveCameraMode.FAR_CHASE -> {
                desiredFov = if (isWide) (if (physics.isNitroActive) 62f else 54f) else (if (physics.isNitroActive) 68f else 60f)
                val camDist = if (isWide) 8.4f else 9.4f
                val camYaw = physics.yaw + physics.visualDriftSlipRad * 0.35f
                desiredX = physics.posX - sin(camYaw) * camDist
                desiredZ = physics.posZ + cos(camYaw) * camDist
                desiredY = if (isWide) 2.9f else 3.25f
                targetLookX = physics.posX + fwdX * 8.5f
                targetLookY = if (isWide) 1.15f else 1.05f
                targetLookZ = physics.posZ + fwdZ * 8.5f
                camLerp = (dt * 9.5f).coerceAtMost(1f)
            }
            DriveCameraMode.HOOD -> {
                desiredFov = (if (isWide) 62f else 68f) + speedNorm * 6f
                desiredX = physics.posX + fwdX * 0.55f
                desiredZ = physics.posZ + fwdZ * 0.55f
                desiredY = 1.18f
                targetLookX = physics.posX + fwdX * 18f
                targetLookY = 1.05f
                targetLookZ = physics.posZ + fwdZ * 18f
                camLerp = 1f
            }
            DriveCameraMode.CINEMATIC -> {
                desiredFov = if (isWide) 46f else 50f
                val orbitOffset = sin(totalTimeSec * 0.55f) * 0.48f
                val camYaw = physics.yaw + orbitOffset
                val camDist = if (isWide) 6.0f else 6.6f
                desiredX = physics.posX - sin(camYaw) * camDist
                desiredZ = physics.posZ + cos(camYaw) * camDist
                desiredY = (if (isWide) 1.65f else 1.75f) + cos(totalTimeSec * 0.8f) * 0.22f
                targetLookX = physics.posX + fwdX * 3.5f
                targetLookY = if (isWide) 0.86f else 0.78f
                targetLookZ = physics.posZ + fwdZ * 3.5f
                camLerp = (dt * 7.5f).coerceAtMost(1f)
            }
        }

        currentFov += (desiredFov - currentFov) * (dt * 6f).coerceAtMost(1f)
        val shake = if (physics.isShockwave) sin(totalTimeSec * 46f) * 0.055f else if (speedNorm > 0.78f) sin(totalTimeSec * 36f) * 0.015f else 0f

        camX += (desiredX - camX) * camLerp + shake
        camY += (desiredY - camY) * camLerp + shake * 0.4f
        camZ += (desiredZ - camZ) * camLerp
        lookX += (targetLookX - lookX) * camLerp
        lookY += (targetLookY - lookY) * camLerp
        lookZ += (targetLookZ - lookZ) * camLerp
    }

    private fun renderShadowPass(atmo: AtmosphereState, includeEnvironment: Boolean) {
        val fwdX = sin(physics.yaw)
        val fwdZ = -cos(physics.yaw)
        val focusX = physics.posX + fwdX * 16f
        val focusZ = physics.posZ + fwdZ * 16f

        val orthoSpan = 62f
        Matrix.orthoM(lightProjMatrix, 0, -orthoSpan, orthoSpan, -orthoSpan, orthoSpan, 5f, 240f)
        Matrix.setLookAtM(
            lightViewMatrix, 0,
            focusX + atmo.sunDir[0] * 95f,
            atmo.sunDir[1].coerceAtLeast(0.22f) * 95f,
            focusZ + atmo.sunDir[2] * 95f,
            focusX, 0f, focusZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(lightVpMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos.shadowFbo)
        GLES30.glViewport(0, 0, fbos.shadowSize, fbos.shadowSize)
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        GLES30.glUseProgram(shadowProgram.programId)

        // Environment & Road Barriers cast shadows only when 9-tap hardware PCF tier is active
        if (includeEnvironment) {
            GLES30.glUniformMatrix4fv(shadowProgram.uLightMvp, 1, false, lightVpMatrix, 0)
            envMesh.draw()
        }

        // Player & Rival Cars cast crisp shadows
        drawCarShadow(
            chassisMesh = playerChassisMesh,
            wheelMesh = playerWheelMesh,
            x = physics.posX,
            z = physics.posZ,
            yaw = physics.yaw + physics.visualDriftSlipRad,
            steerRad = physics.visualSteerAngleRad,
            halfTrack = playerCar.spec().bodyWidth * 0.435f,
            frontAxleZ = -playerCar.spec().bodyLength * 0.31f,
            rearAxleZ = playerCar.spec().bodyLength * 0.30f
        )
        for (ai in physics.aiOpponents) {
            val aiSpec = CarCatalog.byId(ai.carId)
            val aiMesh = chassisMeshForCarId(aiSpec.id)
            drawCarShadow(
                aiMesh,
                rivalWheelMesh,
                ai.x,
                ai.z,
                ai.yaw,
                0f,
                aiSpec.bodyWidth * 0.435f,
                -aiSpec.bodyLength * 0.31f,
                aiSpec.bodyLength * 0.30f
            )
        }
        for (remote in remoteRacers) {
            val rSpec = CarCatalog.byId(remote.carId)
            val rMesh = chassisMeshForCarId(rSpec.id)
            drawCarShadow(
                rMesh,
                rivalWheelMesh,
                remote.posX.toFloat(),
                remote.posZ.toFloat(),
                remote.yaw.toFloat(),
                0f,
                rSpec.bodyWidth * 0.435f,
                -rSpec.bodyLength * 0.31f,
                rSpec.bodyLength * 0.30f
            )
        }
    }

    private fun drawCarShadow(
        chassisMesh: PbrGpuMesh,
        wheelMesh: PbrGpuMesh,
        x: Float, z: Float, yaw: Float, steerRad: Float,
        halfTrack: Float, frontAxleZ: Float, rearAxleZ: Float
    ) {
        val yawDeg = -Math.toDegrees(yaw.toDouble()).toFloat()
        val steerDeg = -Math.toDegrees(steerRad.toDouble()).toFloat()

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0f, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.multiplyMM(lightMvpMatrix, 0, lightVpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shadowProgram.uLightMvp, 1, false, lightMvpMatrix, 0)
        chassisMesh.draw()

        val wCoords = arrayOf(
            floatArrayOf(-halfTrack, 0.35f, frontAxleZ, steerDeg),
            floatArrayOf(halfTrack, 0.35f, frontAxleZ, steerDeg),
            floatArrayOf(-halfTrack, 0.35f, rearAxleZ, 0f),
            floatArrayOf(halfTrack, 0.35f, rearAxleZ, 0f)
        )
        for (wc in wCoords) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, 0f, z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, wc[0], wc[1], wc[2])
            if (wc[3] != 0f) Matrix.rotateM(modelMatrix, 0, wc[3], 0f, 1f, 0f)
            Matrix.multiplyMM(lightMvpMatrix, 0, lightVpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shadowProgram.uLightMvp, 1, false, lightMvpMatrix, 0)
            wheelMesh.draw()
        }
    }

    private fun renderHdrScenePass(
        atmo: AtmosphereState,
        aspect: Float,
        shadowEnabled: Boolean,
        profile: EffectiveRenderProfile,
        useOffscreen: Boolean
    ) {
        if (useOffscreen) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos.hdrFbo)
            GLES30.glViewport(0, 0, fbos.hdrWidth, fbos.hdrHeight)
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        }
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Atmospheric Rayleigh/Mie Sky Dome
        renderSkyDome(atmo, aspect)

        // 2. PBR Geometry Pass
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glUseProgram(pbrProgram.programId)

        bindSceneTextures(shadowEnabled)

        GLES30.glUniformMatrix4fv(pbrProgram.uLightVpMatrix, 1, false, lightVpMatrix, 0)
        GLES30.glUniform3f(pbrProgram.uCameraPos, camX, camY, camZ)
        GLES30.glUniform3fv(pbrProgram.uSunDir, 1, atmo.sunDir, 0)
        GLES30.glUniform3fv(pbrProgram.uSunColor, 1, atmo.sunColor, 0)
        GLES30.glUniform3fv(pbrProgram.uSkyZenith, 1, atmo.skyZenith, 0)
        GLES30.glUniform3fv(pbrProgram.uSkyHorizon, 1, atmo.skyHorizon, 0)
        GLES30.glUniform3fv(pbrProgram.uSkySunGlow, 1, atmo.skySunGlow, 0)
        GLES30.glUniform3fv(pbrProgram.uAmbientSky, 1, atmo.ambientSky, 0)
        GLES30.glUniform3fv(pbrProgram.uAmbientGround, 1, atmo.ambientGround, 0)
        GLES30.glUniform3fv(pbrProgram.uFogColor, 1, atmo.fogColor, 0)
        GLES30.glUniform1f(pbrProgram.uFogDensity, atmo.fogDensity)
        GLES30.glUniform1f(pbrProgram.uRoadWetness, atmo.roadWetness)
        GLES30.glUniform1f(pbrProgram.uHeadlightStrength, atmo.headlightStrength)
        GLES30.glUniform1f(pbrProgram.uCityGlowIntensity, atmo.cityGlowIntensity)
        GLES30.glUniform1f(pbrProgram.uTime, totalTimeSec)

        val fwdX = sin(physics.yaw)
        val fwdZ = -cos(physics.yaw)
        GLES30.glUniform3f(pbrProgram.uHeadlightPos, physics.posX + fwdX * 1.9f, 0.85f, physics.posZ + fwdZ * 1.9f)
        GLES30.glUniform3f(pbrProgram.uHeadlightDir, fwdX, -0.14f, fwdZ)

        GLES30.glUniform1f(pbrProgram.uShadowEnabled, if (shadowEnabled) 1f else 0f)
        GLES30.glUniform1f(pbrProgram.uShadowSamples, if (profile.use9TapPcfShadows) 9f else 1f)
        GLES30.glUniform1f(pbrProgram.uEnvQuality, profile.maxEnvReflections.toFloat())
        GLES30.glUniform1f(pbrProgram.uAlphaMode, 0f)

        // Draw Environment & Road
        GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, identityMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, vpMatrix, 0)
        GLES30.glUniform1f(pbrProgram.uUsePaintOverride, 0f)
        GLES30.glUniform1f(pbrProgram.uBrakeIntensity, 0f)
        GLES30.glUniform1f(pbrProgram.uIndicatorSignal, 0f)
        GLES30.glUniform1f(pbrProgram.uNitroIntensity, 0f)
        envMesh.draw()
        roadMesh.draw()

        // Draw Spinning Nitro Crystal Pickups
        for (pad in world.nitroPads) {
            val bobY = 0.92f + sin(totalTimeSec * 3.5f + pad.id) * 0.16f
            val spinDeg = totalTimeSec * 120f + pad.id * 30f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, pad.x, bobY, pad.z)
            Matrix.rotateM(modelMatrix, 0, spinDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, 9.5f, 9.5f, 1.35f)
            if (pad.isSuper) {
                drawTintedMesh(sparkStreakMesh, 1.6f, 0.24f, 0.95f)
            } else {
                drawTintedMesh(sparkStreakMesh, 0.05f, 1.35f, 1.65f)
            }
            // Orbiting energy ring around pickup crystal
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, pad.x, bobY, pad.z)
            Matrix.rotateM(modelMatrix, 0, -spinDeg * 1.4f, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 72f, 1f, 0f, 0.4f)
            Matrix.scaleM(modelMatrix, 0, 7.2f, 7.2f, 1.2f)
            if (pad.isSuper) {
                drawTintedMesh(machRingMesh, 1.8f, 0.30f, 1.2f)
            } else {
                drawTintedMesh(machRingMesh, 0.08f, 1.4f, 1.8f)
            }
        }

        // Draw Player Hypercar + Wheels + Stationary Brake Calipers (skip chassis if HOOD cam!)
        val pSpec = playerCar.spec()
        val pHalfTrack = pSpec.bodyWidth * 0.435f
        val pFrontZ = -pSpec.bodyLength * 0.31f
        val pRearZ = pSpec.bodyLength * 0.30f
        if (cameraMode != DriveCameraMode.HOOD) {
            drawCar(
                chassisMesh = playerChassisMesh,
                wheelMesh = playerWheelMesh,
                x = physics.posX,
                z = physics.posZ,
                yaw = physics.yaw + physics.visualDriftSlipRad,
                rollRad = physics.visualRollRad,
                pitchRad = physics.visualPitchRad,
                steerRad = physics.visualSteerAngleRad,
                wheelSpinRad = physics.wheelSpinRad,
                paintRgb = playerPaintRgb,
                brakeIntensity = physics.brakeIntensity,
                indicatorSignal = physics.indicatorSignal.toFloat(),
                nitroIntensity = if (physics.isShockwave) 1.8f else if (physics.isNitroActive) 1.0f else 0f,
                halfTrack = pHalfTrack,
                frontAxleZ = pFrontZ,
                rearAxleZ = pRearZ
            )
        }

        // Draw AI Opponents with varied car models
        for (ai in physics.aiOpponents) {
            val aiSpec = CarCatalog.byId(ai.carId)
            val aiMesh = chassisMeshForCarId(aiSpec.id)
            val aiRgb = HighPolyCarBuilder.parseHexColor(ai.paintHex)
            drawCar(
                chassisMesh = aiMesh,
                wheelMesh = rivalWheelMesh,
                x = ai.x,
                z = ai.z,
                yaw = ai.yaw,
                rollRad = 0f,
                pitchRad = 0f,
                steerRad = 0f,
                wheelSpinRad = totalTimeSec * 18f,
                paintRgb = aiRgb,
                brakeIntensity = 0.1f,
                indicatorSignal = 0f,
                nitroIntensity = 0f,
                halfTrack = aiSpec.bodyWidth * 0.435f,
                frontAxleZ = -aiSpec.bodyLength * 0.31f,
                rearAxleZ = aiSpec.bodyLength * 0.30f
            )
        }

        // Draw Live Remote Multiplayer Opponents
        for (remote in remoteRacers) {
            val rSpec = CarCatalog.byId(remote.carId)
            val rMesh = chassisMeshForCarId(rSpec.id)
            val rRgb = HighPolyCarBuilder.parseHexColor(remote.paintHex)
            drawCar(
                chassisMesh = rMesh,
                wheelMesh = rivalWheelMesh,
                x = remote.posX.toFloat(),
                z = remote.posZ.toFloat(),
                yaw = remote.yaw.toFloat(),
                rollRad = 0f,
                pitchRad = 0f,
                steerRad = 0f,
                wheelSpinRad = totalTimeSec * 20f,
                paintRgb = rRgb,
                brakeIntensity = 0.1f,
                indicatorSignal = 0f,
                nitroIntensity = 0f,
                halfTrack = rSpec.bodyWidth * 0.435f,
                frontAxleZ = -rSpec.bodyLength * 0.31f,
                rearAxleZ = rSpec.bodyLength * 0.30f
            )
        }

        // Draw Ground Contact AO Shadows, Neon Underglow & Drift Tire Skidmarks (Alpha Blended)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)

        // Drift rubber skidmarks along the asphalt
        GLES30.glUniform1f(pbrProgram.uAlphaMode, 3f)
        for (s in physics.skidMarks) {
            if (!s.active) continue
            val sdx = s.x1 - s.x0
            val sdz = s.z1 - s.z0
            val sLen = hypot(sdx.toDouble(), sdz.toDouble()).toFloat()
            if (sLen < 0.05f) continue
            val segYawDeg = Math.toDegrees(kotlin.math.atan2(sdx.toDouble(), sdz.toDouble())).toFloat()
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, s.x0, 0.044f, s.z0)
            Matrix.rotateM(modelMatrix, 0, segYawDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.30f, 1f, sLen)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
            GLES30.glUniform1f(pbrProgram.uNitroIntensity, (s.life / 5.5f).coerceIn(0.05f, 0.72f))
            skidQuadMesh.draw()
        }

        if (cameraMode != DriveCameraMode.HOOD) {
            drawCarGroundDecals(
                physics.posX, physics.posZ,
                physics.yaw + physics.visualDriftSlipRad,
                playerUnderglowRgb
            )
        }
        for (ai in physics.aiOpponents) {
            drawCarGroundDecals(ai.x, ai.z, ai.yaw, HighPolyCarBuilder.parseHexColor(ai.paintHex))
        }
        for (remote in remoteRacers) {
            drawCarGroundDecals(remote.posX.toFloat(), remote.posZ.toFloat(), remote.yaw.toFloat(), HighPolyCarBuilder.parseHexColor(remote.paintHex))
        }

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)

        // Draw Volumetric Multi-Layer Afterburner Plumes & Mach Shock Rings (Additive Translucent)
        if (physics.isNitroActive && cameraMode != DriveCameraMode.HOOD) {
            val yawDeg = -Math.toDegrees((physics.yaw + physics.visualDriftSlipRad).toDouble()).toFloat()
            val rollDeg = Math.toDegrees(physics.visualRollRad.toDouble()).toFloat()
            val pitchDeg = Math.toDegrees(physics.visualPitchRad.toDouble()).toFloat()
            val flameLen = (if (physics.isShockwave) 2.15f else 1.35f) + sin(totalTimeSec * 48f) * 0.18f
            val flameScaleR = if (physics.isShockwave) 1.38f else 1.02f
            val tailBaseZ = pSpec.bodyLength * 0.5f

            val outerR = if (physics.isShockwave) 1.95f else 0.08f
            val outerG = if (physics.isShockwave) 0.25f else 1.25f
            val outerB = if (physics.isShockwave) 2.20f else 2.50f

            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glDepthMask(false)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            GLES30.glUniform1f(pbrProgram.uAlphaMode, 5f)
            GLES30.glUniform1f(pbrProgram.uUsePaintOverride, 1f)

            for (port in pSpec.exhaustPorts) {
                val portZ = tailBaseZ + port.zOffsetFromTail
                // 1. Outer Volumetric Plasma Envelope
                GLES30.glUniform3f(pbrProgram.uPaintColor, outerR, outerG, outerB)
                GLES30.glUniform1f(pbrProgram.uNitroIntensity, if (physics.isShockwave) 0.95f else 0.78f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, physics.posX, 0f, physics.posZ)
                Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
                Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
                Matrix.translateM(modelMatrix, 0, port.x, port.y, portZ)
                Matrix.scaleM(modelMatrix, 0, flameScaleR, flameScaleR, flameLen)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
                nitroConeMesh.draw()

                // 2. Super-Hot White-Cyan Inner Core
                GLES30.glUniform3f(pbrProgram.uPaintColor, 2.2f, 2.4f, 2.8f)
                GLES30.glUniform1f(pbrProgram.uNitroIntensity, 0.98f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, physics.posX, 0f, physics.posZ)
                Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
                Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
                Matrix.translateM(modelMatrix, 0, port.x, port.y, portZ)
                Matrix.scaleM(modelMatrix, 0, flameScaleR * 0.56f, flameScaleR * 0.56f, flameLen * 0.62f)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
                nitroConeMesh.draw()

                // 3. Traveling Exhaust Mach Shock Rings
                GLES30.glUniform3f(pbrProgram.uPaintColor, outerR * 1.15f, outerG * 1.15f + 0.4f, outerB * 1.1f)
                for (ringIdx in 0..2) {
                    val phase = ((totalTimeSec * 4.8f + ringIdx * 0.33f) % 1.0f)
                    val ringZ = portZ + phase * flameLen * 0.82f
                    val ringScale = flameScaleR * (0.90f - phase * 0.48f)
                    GLES30.glUniform1f(pbrProgram.uNitroIntensity, (1f - phase) * 0.85f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, physics.posX, 0f, physics.posZ)
                    Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
                    Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
                    Matrix.translateM(modelMatrix, 0, port.x, port.y, ringZ)
                    Matrix.scaleM(modelMatrix, 0, ringScale, ringScale, 1f)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                    GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
                    GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
                    machRingMesh.draw()
                }
            }

            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        // Draw Realistic Soft Billboards (Nitro Plasma Wisps & Drift Smoke) + Velocity Spark Streaks (ZERO cubes!)
        val camYawDeg = Math.toDegrees(kotlin.math.atan2((camX - lookX).toDouble(), (camZ - lookZ).toDouble())).toFloat()
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        // Pass A: Soft Alpha Drift Tire Smoke Puffs
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glUniform1f(pbrProgram.uAlphaMode, 4f)
        for (p in physics.particles) {
            if (!p.active || p.kind != 3) continue
            val lifeFrac = (p.life / p.maxLife).coerceIn(0f, 1f)
            val expand = p.size * (1.8f - lifeFrac * 0.9f) * 2.1f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            Matrix.rotateM(modelMatrix, 0, camYawDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, expand, expand, expand)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
            GLES30.glUniform3f(pbrProgram.uPaintColor, 0.70f, 0.74f, 0.82f)
            GLES30.glUniform1f(pbrProgram.uNitroIntensity, lifeFrac * 0.42f)
            softParticleMesh.draw()
        }

        // Pass B: Additive Nitro Plasma Wisps (Soft Radial Glow) & Velocity-Aligned Spark Streaks
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        for (p in physics.particles) {
            if (!p.active || p.kind == 3) continue
            val lifeFrac = (p.life / p.maxLife).coerceIn(0f, 1f)
            if (p.kind == 2) {
                // Velocity-stretched glowing spark needle
                GLES30.glUniform1f(pbrProgram.uAlphaMode, 0f)
                val sparkYaw = Math.toDegrees(kotlin.math.atan2(p.vx.toDouble(), p.vz.toDouble())).toFloat()
                val speedMag = hypot(p.vx.toDouble(), p.vz.toDouble()).toFloat().coerceAtLeast(1f)
                val streakLen = (0.35f + speedMag * 0.045f) * lifeFrac
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                Matrix.rotateM(modelMatrix, 0, sparkYaw, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, p.size * 0.35f, p.size * 0.35f, streakLen)
                drawTintedMesh(sparkStreakMesh, 2.8f, 1.75f * lifeFrac + 0.3f, 0.25f)
            } else {
                // Soft radial plasma exhaust wisp (cyan or magenta shockwave)
                GLES30.glUniform1f(pbrProgram.uAlphaMode, 4f)
                val wispSize = p.size * (0.85f + (1f - lifeFrac) * 1.1f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
                Matrix.rotateM(modelMatrix, 0, camYawDeg, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, wispSize, wispSize, wispSize)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
                if (p.kind == 1) {
                    GLES30.glUniform3f(pbrProgram.uPaintColor, 2.2f, 0.32f, 2.0f)
                } else {
                    GLES30.glUniform3f(pbrProgram.uPaintColor, 0.12f, 1.55f, 2.5f)
                }
                GLES30.glUniform1f(pbrProgram.uNitroIntensity, lifeFrac * 0.58f)
                softParticleMesh.draw()
            }
        }

        GLES30.glUniform1f(pbrProgram.uAlphaMode, 0f)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun renderSkyDome(atmo: AtmosphereState, aspect: Float) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(false)

        var fx = lookX - camX
        var fy = lookY - camY
        var fz = lookZ - camZ
        val fLen = hypot(hypot(fx.toDouble(), fy.toDouble()), fz.toDouble()).toFloat().coerceAtLeast(1e-4f)
        fx /= fLen; fy /= fLen; fz /= fLen

        // Right = normalize(cross(Forward, (0,1,0)))
        var rx = -fz
        var ry = 0f
        var rz = fx
        val rLen = hypot(rx.toDouble(), rz.toDouble()).toFloat().coerceAtLeast(1e-4f)
        rx /= rLen; rz /= rLen

        // Up = cross(Right, Forward)
        val ux = ry * fz - rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy - ry * fx

        val tanHalfFov = tan(Math.toRadians((currentFov * 0.5f).toDouble())).toFloat()

        GLES30.glUseProgram(skyProgram.programId)
        GLES30.glUniform3f(skyProgram.uCamForward, fx, fy, fz)
        GLES30.glUniform3f(skyProgram.uCamRight, rx, ry, rz)
        GLES30.glUniform3f(skyProgram.uCamUp, ux, uy, uz)
        GLES30.glUniform1f(skyProgram.uTanHalfFov, tanHalfFov)
        GLES30.glUniform1f(skyProgram.uAspect, aspect)
        GLES30.glUniform3fv(skyProgram.uSunDir, 1, atmo.sunDir, 0)
        GLES30.glUniform3fv(skyProgram.uSkyZenith, 1, atmo.skyZenith, 0)
        GLES30.glUniform3fv(skyProgram.uSkyHorizon, 1, atmo.skyHorizon, 0)
        GLES30.glUniform3fv(skyProgram.uSkySunGlow, 1, atmo.skySunGlow, 0)
        GLES30.glUniform1f(skyProgram.uStarVisibility, atmo.starVisibility)
        GLES30.glUniform1f(skyProgram.uNitroGlow, if (physics.isShockwave) 1f else if (physics.isNitroActive) 0.5f else 0f)
        GLES30.glUniform1f(skyProgram.uTime, totalTimeSec)

        fbos.drawFullscreenQuad()
        GLES30.glDepthMask(true)
    }

    private fun bindSceneTextures(shadowEnabled: Boolean) {
        val units = intArrayOf(
            textures.asphaltAlbedoRoughnessTex,
            textures.asphaltNormalTex,
            textures.carbonTex,
            textures.carbonNormalTex,
            textures.buildingAtlasTex,
            textures.waterNormalTex,
            textures.tireTex
        )
        val uniforms = intArrayOf(
            pbrProgram.uAsphaltTex,
            pbrProgram.uAsphaltNormalTex,
            pbrProgram.uCarbonTex,
            pbrProgram.uCarbonNormalTex,
            pbrProgram.uBuildingTex,
            pbrProgram.uWaterNormalTex,
            pbrProgram.uTireTex
        )
        for (i in units.indices) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + i)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, units[i])
            GLES30.glUniform1i(uniforms[i], i)
        }
        if (shadowEnabled) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE7)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbos.shadowDepthTex)
            GLES30.glUniform1i(pbrProgram.uShadowMap, 7)
        }
    }

    private fun drawCar(
        chassisMesh: PbrGpuMesh,
        wheelMesh: PbrGpuMesh,
        x: Float,
        z: Float,
        yaw: Float,
        rollRad: Float,
        pitchRad: Float,
        steerRad: Float,
        wheelSpinRad: Float,
        paintRgb: FloatArray,
        brakeIntensity: Float,
        indicatorSignal: Float,
        nitroIntensity: Float,
        halfTrack: Float,
        frontAxleZ: Float,
        rearAxleZ: Float
    ) {
        val yawDeg = -Math.toDegrees(yaw.toDouble()).toFloat()
        val rollDeg = Math.toDegrees(rollRad.toDouble()).toFloat()
        val pitchDeg = Math.toDegrees(pitchRad.toDouble()).toFloat()
        val spinDeg = Math.toDegrees(wheelSpinRad.toDouble()).toFloat()
        val steerDeg = -Math.toDegrees(steerRad.toDouble()).toFloat()

        // Chassis with Roll & Pitch
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0f, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES30.glUniform1f(pbrProgram.uUsePaintOverride, 1f)
        GLES30.glUniform3fv(pbrProgram.uPaintColor, 1, paintRgb, 0)
        GLES30.glUniform1f(pbrProgram.uBrakeIntensity, brakeIntensity)
        GLES30.glUniform1f(pbrProgram.uIndicatorSignal, indicatorSignal)
        GLES30.glUniform1f(pbrProgram.uNitroIntensity, nitroIntensity)
        chassisMesh.draw()

        // 4 Wheels + Stationary Brake Calipers
        GLES30.glUniform1f(pbrProgram.uUsePaintOverride, 0f)
        val wheelCoords = arrayOf(
            floatArrayOf(-halfTrack, 0.355f, frontAxleZ, steerDeg),
            floatArrayOf(halfTrack, 0.355f, frontAxleZ, steerDeg),
            floatArrayOf(-halfTrack, 0.355f, rearAxleZ, 0f),
            floatArrayOf(halfTrack, 0.355f, rearAxleZ, 0f)
        )
        for (wc in wheelCoords) {
            // Stationary caliper (steers with wheel, does NOT spin)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, 0f, z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, wc[0], wc[1], wc[2])
            if (wc[3] != 0f) Matrix.rotateM(modelMatrix, 0, wc[3], 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
            caliperMesh.draw()

            // Spinning tire + alloy rim + slotted brake disc
            Matrix.rotateM(modelMatrix, 0, -spinDeg, 1f, 0f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
            wheelMesh.draw()
        }
    }

    private fun drawCarGroundDecals(x: Float, z: Float, yaw: Float, underglowRgb: FloatArray) {
        val yawDeg = -Math.toDegrees(yaw.toDouble()).toFloat()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0f, z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)

        // Contact AO Shadow Footprint
        GLES30.glUniform1f(pbrProgram.uAlphaMode, 1f)
        GLES30.glUniform3fv(pbrProgram.uPaintColor, 1, defaultWhite, 0)
        contactShadowMesh.draw()

        // Subtle Neon Underglow Pool
        GLES30.glUniform1f(pbrProgram.uAlphaMode, 2f)
        GLES30.glUniform3fv(pbrProgram.uPaintColor, 1, underglowRgb, 0)
        underglowMesh.draw()
    }

    private fun drawTintedMesh(mesh: PbrGpuMesh, r: Float, g: Float, b: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES30.glUniform1f(pbrProgram.uUsePaintOverride, 1f)
        GLES30.glUniform3f(pbrProgram.uPaintColor, r, g, b)
        mesh.draw()
    }

    private fun renderBloomPasses(blurPasses: Int) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        // 1. Bright-Pass Threshold -> bloomPingFbo
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos.bloomPingFbo)
        GLES30.glViewport(0, 0, fbos.bloomWidth, fbos.bloomHeight)
        GLES30.glUseProgram(bloomThreshProgram.programId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbos.hdrColorTex)
        GLES30.glUniform1i(bloomThreshProgram.uSceneTex, 0)
        GLES30.glUniform1f(bloomThreshProgram.uThreshold, 1.05f)
        fbos.drawFullscreenQuad()

        // 2. Separable Gaussian Blur Ping <-> Pong
        GLES30.glUseProgram(blurProgram.programId)
        val texelW = 1f / fbos.bloomWidth.toFloat()
        val texelH = 1f / fbos.bloomHeight.toFloat()
        repeat(blurPasses.coerceIn(1, 2)) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos.bloomPongFbo)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbos.bloomPingTex)
            GLES30.glUniform1i(blurProgram.uInputTex, 0)
            GLES30.glUniform2f(blurProgram.uTexelOffset, texelW, 0f)
            fbos.drawFullscreenQuad()

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos.bloomPingFbo)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbos.bloomPongTex)
            GLES30.glUniform1i(blurProgram.uInputTex, 0)
            GLES30.glUniform2f(blurProgram.uTexelOffset, 0f, texelH)
            fbos.drawFullscreenQuad()
        }
    }

    private fun renderFinalComposite(atmo: AtmosphereState, profile: EffectiveRenderProfile, bloomReady: Boolean) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        GLES30.glUseProgram(compositeProgram.programId)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbos.hdrColorTex)
        GLES30.glUniform1i(compositeProgram.uSceneTex, 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (bloomReady) fbos.bloomPingTex else fbos.hdrColorTex)
        GLES30.glUniform1i(compositeProgram.uBloomTex, 1)

        if (fbos.hasDepthTex && fbos.hdrDepthTex != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbos.hdrDepthTex)
            GLES30.glUniform1i(compositeProgram.uDepthTex, 2)
        }

        GLES30.glUniform2f(compositeProgram.uTexelSize, 1f / fbos.hdrWidth.toFloat(), 1f / fbos.hdrHeight.toFloat())
        GLES30.glUniform1f(compositeProgram.uBloomStrength, if (bloomReady) 0.42f else 0f)
        GLES30.glUniform1f(compositeProgram.uExposure, atmo.exposure)

        val speedBlur = if (profile.motionBlurEnabled) {
            val speedFrac = ((physics.forwardSpeedMps * 3.6f - 110f) / 280f).coerceIn(0f, 1f)
            val nitroBoost = if (physics.isShockwave) 0.45f else if (physics.isNitroActive) 0.22f else 0f
            (speedFrac * 0.85f + nitroBoost).coerceIn(0f, 1.25f)
        } else 0f

        GLES30.glUniform1f(compositeProgram.uMotionBlurAmount, speedBlur)
        GLES30.glUniform1f(compositeProgram.uDofStrength, 0f)
        GLES30.glUniform1f(compositeProgram.uDofFocusDepth, 0.9f)
        GLES30.glUniform1f(compositeProgram.uFxaaEnabled, if (profile.fxaaEnabled) 1f else 0f)

        fbos.drawFullscreenQuad()
    }
}
