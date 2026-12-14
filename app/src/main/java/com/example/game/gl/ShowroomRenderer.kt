package com.example.game.gl

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.data.model.CarSpec
import com.example.data.model.RimStyle
import com.example.game.AtmosphereController
import com.example.game.EffectiveRenderProfile
import com.example.game.GpuAutoTune
import com.example.game.GraphicsQualityPreset
import com.example.game.ShowroomCameraPreset
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

class ShowroomRenderer(
    initialSpec: CarSpec,
    initialPaintHex: String,
    initialUnderglowHex: String,
    initialRimStyle: RimStyle,
    initialQuality: GraphicsQualityPreset = GraphicsQualityPreset.HIGH
) : AdaptivePacingRenderer {

    @Volatile var qualityPreset: GraphicsQualityPreset = initialQuality
    @Volatile private var activeProfile: EffectiveRenderProfile =
        GpuAutoTune.resolveProfile(initialQuality, isShowroom = true)
    @Volatile var paintHex: String = initialPaintHex
    @Volatile var underglowHex: String = initialUnderglowHex

    @Volatile private var targetCarSpec: CarSpec = initialSpec
    @Volatile private var targetRimStyle: RimStyle = initialRimStyle
    @Volatile private var builtCarId: String = ""
    @Volatile private var builtRimStyle: RimStyle? = null

    // Interactive Orbit Camera State
    @Volatile private var targetYawDeg: Float = ShowroomCameraPreset.HERO_3_4.yawDeg
    @Volatile private var targetPitchDeg: Float = ShowroomCameraPreset.HERO_3_4.pitchDeg
    @Volatile private var targetDistance: Float = ShowroomCameraPreset.HERO_3_4.distance
    @Volatile private var targetFocusY: Float = ShowroomCameraPreset.HERO_3_4.targetY
    @Volatile private var targetFocusZ: Float = ShowroomCameraPreset.HERO_3_4.targetZ
    @Volatile private var autoRotate: Boolean = true

    private var currentYawDeg: Float = targetYawDeg
    private var currentPitchDeg: Float = targetPitchDeg
    private var currentDistance: Float = targetDistance
    private var currentFocusY: Float = targetFocusY
    private var currentFocusZ: Float = targetFocusZ

    fun updateCarAppearance(spec: CarSpec, paint: String, underglow: String, rim: RimStyle) {
        targetCarSpec = spec
        paintHex = paint
        underglowHex = underglow
        targetRimStyle = rim
    }

    fun applyCameraPreset(preset: ShowroomCameraPreset) {
        targetYawDeg = preset.yawDeg
        targetPitchDeg = preset.pitchDeg
        targetDistance = preset.distance
        targetFocusY = preset.targetY
        targetFocusZ = preset.targetZ
        autoRotate = (preset == ShowroomCameraPreset.HERO_3_4)
    }

    fun onOrbitDrag(deltaX: Float, deltaY: Float) {
        autoRotate = false
        targetYawDeg += deltaX * 0.36f
        targetPitchDeg = (targetPitchDeg + deltaY * 0.22f).coerceIn(4f, 44f)
    }

    private lateinit var shadowProgram: ApexPbrShaders.ShadowDepthProgram
    private lateinit var skyProgram: ApexPbrShaders.SkyDomeProgram
    private lateinit var pbrProgram: ApexPbrShaders.PbrSceneProgram
    private lateinit var bloomThreshProgram: ApexPbrShaders.BloomThresholdProgram
    private lateinit var blurProgram: ApexPbrShaders.GaussianBlurProgram
    private lateinit var compositeProgram: ApexPbrShaders.CompositeProgram

    private lateinit var textures: PbrTextureSet
    private lateinit var fbos: PostProcessFbos
    private lateinit var floorMesh: PbrGpuMesh
    private lateinit var chassisMesh: PbrGpuMesh
    private lateinit var wheelMesh: PbrGpuMesh
    private lateinit var caliperMesh: PbrGpuMesh
    private lateinit var contactShadowMesh: PbrGpuMesh
    private lateinit var underglowMesh: PbrGpuMesh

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
    private val defaultWhite = floatArrayOf(1f, 1f, 1f)

    private var surfaceWidth = 800
    private var surfaceHeight = 450
    private var lastFrameNanos = 0L
    private var totalTimeSec = 0f

    override fun targetFrameIntervalMs(): Long = 16L

    override fun minCompositorYieldMs(): Long = activeProfile.minCompositorYieldMs

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GpuAutoTune.detectFromGlRenderer(
            GLES30.glGetString(GLES30.GL_RENDERER),
            GLES30.glGetString(GLES30.GL_VENDOR)
        )
        activeProfile = GpuAutoTune.resolveProfile(qualityPreset, isShowroom = true)

        GLES30.glClearColor(0.03f, 0.04f, 0.08f, 1f)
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
        floorMesh = WorldGeometryBuilder.buildShowroomFloorMesh()
        caliperMesh = HighPolyCarBuilder.buildBrakeCaliperMesh()

        rebuildVehicleMeshesIfNeeded(force = true)
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        activeProfile = GpuAutoTune.resolveProfile(qualityPreset, isShowroom = true)
        fbos.ensureConfigured(surfaceWidth, surfaceHeight, activeProfile)
    }

    override fun onSurfaceDestroyed() {
        runCatching { fbos.release() }
        runCatching { textures.release() }
        runCatching { floorMesh.release() }
        runCatching { caliperMesh.release() }
        if (builtCarId.isNotEmpty()) {
            runCatching { chassisMesh.release() }
            runCatching { contactShadowMesh.release() }
            runCatching { underglowMesh.release() }
            builtCarId = ""
        }
        if (builtRimStyle != null) {
            runCatching { wheelMesh.release() }
            builtRimStyle = null
        }
    }

    private fun rebuildVehicleMeshesIfNeeded(force: Boolean = false) {
        val spec = targetCarSpec
        val rim = targetRimStyle
        if (force || builtCarId != spec.id) {
            if (!force && builtCarId.isNotEmpty()) {
                chassisMesh.release()
                contactShadowMesh.release()
                underglowMesh.release()
            }
            chassisMesh = HighPolyCarBuilder.buildCarChassisMesh(spec)
            contactShadowMesh = HighPolyCarBuilder.buildContactShadowMesh(spec.bodyWidth, spec.bodyLength)
            underglowMesh = HighPolyCarBuilder.buildUnderglowPlaneMesh(spec.bodyWidth, spec.bodyLength)
            builtCarId = spec.id
        }
        if (force || builtRimStyle != rim) {
            if (!force && builtRimStyle != null) {
                wheelMesh.release()
            }
            wheelMesh = HighPolyCarBuilder.buildWheelMesh(rim)
            builtRimStyle = rim
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNanos = System.nanoTime()
        val rawDt = if (lastFrameNanos == 0L) 1f / 60f else (nowNanos - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = nowNanos
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        totalTimeSec += dt

        val profile = GpuAutoTune.resolveProfile(qualityPreset, isShowroom = true)
        activeProfile = profile
        fbos.ensureConfigured(surfaceWidth, surfaceHeight, profile)
        rebuildVehicleMeshesIfNeeded()

        if (autoRotate) {
            targetYawDeg += dt * 11f
        }
        val lerp = (dt * 7.5f).coerceAtMost(1f)
        currentYawDeg += (targetYawDeg - currentYawDeg) * lerp
        currentPitchDeg += (targetPitchDeg - currentPitchDeg) * lerp
        currentDistance += (targetDistance - currentDistance) * lerp
        currentFocusY += (targetFocusY - currentFocusY) * lerp
        currentFocusZ += (targetFocusZ - currentFocusZ) * lerp

        val aspect = (surfaceWidth.toFloat() / surfaceHeight.toFloat()).coerceAtLeast(0.5f)
        val fov = if (aspect >= 1.35f) 38.5f else 42f
        val effectiveDistance = currentDistance * if (aspect >= 1.35f) 0.94f else 1.0f

        val yawRad = Math.toRadians(currentYawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(currentPitchDeg.toDouble()).toFloat()
        val camX = sin(yawRad) * cos(pitchRad) * effectiveDistance
        val camY = currentFocusY + sin(pitchRad) * effectiveDistance
        val camZ = currentFocusZ - cos(yawRad) * cos(pitchRad) * effectiveDistance

        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.25f, 120f)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, currentFocusY, currentFocusZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val atmo = AtmosphereController.showroomStudioAtmosphere()
        val shadowEnabled = fbos.shadowFbo != 0 && fbos.shadowSize > 0
        if (shadowEnabled) {
            Matrix.orthoM(lightProjMatrix, 0, -4.5f, 4.5f, -4.5f, 4.5f, 1f, 24f)
            Matrix.setLookAtM(
                lightViewMatrix, 0,
                atmo.sunDir[0] * 10f, atmo.sunDir[1] * 10f, atmo.sunDir[2] * 10f,
                0f, 0.4f, 0f, 0f, 1f, 0f
            )
            Matrix.multiplyMM(lightVpMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos.shadowFbo)
            GLES30.glViewport(0, 0, fbos.shadowSize, fbos.shadowSize)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glEnable(GLES30.GL_CULL_FACE)
            GLES30.glUseProgram(shadowProgram.programId)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0.045f, 0f)
            Matrix.multiplyMM(lightMvpMatrix, 0, lightVpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(shadowProgram.uLightMvp, 1, false, lightMvpMatrix, 0)
            chassisMesh.draw()
        } else {
            Matrix.setIdentityM(lightVpMatrix, 0)
        }

        // HDR Scene Pass (or direct default framebuffer fallback if FBO unavailable)
        val useOffscreen = fbos.hdrFbo != 0
        if (useOffscreen) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos.hdrFbo)
            GLES30.glViewport(0, 0, fbos.hdrWidth, fbos.hdrHeight)
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
        }
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // Studio Sky Dome
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(false)
        var fx = -camX; var fy = currentFocusY - camY; var fz = currentFocusZ - camZ
        val fLen = hypot(hypot(fx.toDouble(), fy.toDouble()), fz.toDouble()).toFloat().coerceAtLeast(1e-4f)
        fx /= fLen; fy /= fLen; fz /= fLen
        var rx = -fz; val ry = 0f; var rz = fx
        val rLen = hypot(rx.toDouble(), rz.toDouble()).toFloat().coerceAtLeast(1e-4f)
        rx /= rLen; rz /= rLen
        val ux = ry * fz - rz * fy; val uy = rz * fx - rx * fz; val uz = rx * fy - ry * fx

        GLES30.glUseProgram(skyProgram.programId)
        GLES30.glUniform3f(skyProgram.uCamForward, fx, fy, fz)
        GLES30.glUniform3f(skyProgram.uCamRight, rx, ry, rz)
        GLES30.glUniform3f(skyProgram.uCamUp, ux, uy, uz)
        GLES30.glUniform1f(skyProgram.uTanHalfFov, tan(Math.toRadians(fov * 0.5)).toFloat())
        GLES30.glUniform1f(skyProgram.uAspect, aspect)
        GLES30.glUniform3fv(skyProgram.uSunDir, 1, atmo.sunDir, 0)
        GLES30.glUniform3fv(skyProgram.uSkyZenith, 1, atmo.skyZenith, 0)
        GLES30.glUniform3fv(skyProgram.uSkyHorizon, 1, atmo.skyHorizon, 0)
        GLES30.glUniform3fv(skyProgram.uSkySunGlow, 1, atmo.skySunGlow, 0)
        GLES30.glUniform1f(skyProgram.uStarVisibility, 0f)
        GLES30.glUniform1f(skyProgram.uNitroGlow, 0.2f)
        GLES30.glUniform1f(skyProgram.uTime, totalTimeSec)
        fbos.drawFullscreenQuad()
        GLES30.glDepthMask(true)

        // PBR Studio Floor + Car
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glUseProgram(pbrProgram.programId)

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
        GLES30.glUniform1f(pbrProgram.uHeadlightStrength, 0.85f)
        GLES30.glUniform1f(pbrProgram.uCityGlowIntensity, 0.85f)
        GLES30.glUniform1f(pbrProgram.uTime, totalTimeSec)
        GLES30.glUniform3f(pbrProgram.uHeadlightPos, 0f, 0.6f, -2.2f)
        GLES30.glUniform3f(pbrProgram.uHeadlightDir, 0f, -0.18f, -1f)
        GLES30.glUniform1f(pbrProgram.uShadowEnabled, if (shadowEnabled) 1f else 0f)
        GLES30.glUniform1f(pbrProgram.uShadowSamples, if (profile.use9TapPcfShadows) 9f else 1f)
        GLES30.glUniform1f(pbrProgram.uEnvQuality, profile.maxEnvReflections.coerceAtLeast(2).toFloat())
        GLES30.glUniform1f(pbrProgram.uAlphaMode, 0f)

        // Floor & Turntable
        GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, identityMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, vpMatrix, 0)
        GLES30.glUniform1f(pbrProgram.uUsePaintOverride, 0f)
        GLES30.glUniform1f(pbrProgram.uBrakeIntensity, 0f)
        GLES30.glUniform1f(pbrProgram.uIndicatorSignal, 0f)
        GLES30.glUniform1f(pbrProgram.uNitroIntensity, 0f)
        floorMesh.draw()

        // Showroom Car Chassis resting on turntable (y = +0.045m)
        val spec = targetCarSpec
        val paintRgb = HighPolyCarBuilder.parseHexColor(paintHex)
        val glowRgb = HighPolyCarBuilder.parseHexColor(underglowHex)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 0.045f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES30.glUniform1f(pbrProgram.uUsePaintOverride, 1f)
        GLES30.glUniform3fv(pbrProgram.uPaintColor, 1, paintRgb, 0)
        GLES30.glUniform1f(pbrProgram.uBrakeIntensity, 0.35f)
        chassisMesh.draw()

        // 4 Detailed Wheels & Calipers
        GLES30.glUniform1f(pbrProgram.uUsePaintOverride, 0f)
        val halfTrack = spec.bodyWidth * 0.435f
        val frontZ = -spec.bodyLength * 0.31f
        val rearZ = spec.bodyLength * 0.30f
        val wheelCoords = arrayOf(
            floatArrayOf(-halfTrack, 0.400f, frontZ, 12f),
            floatArrayOf(halfTrack, 0.400f, frontZ, 12f),
            floatArrayOf(-halfTrack, 0.400f, rearZ, 0f),
            floatArrayOf(halfTrack, 0.400f, rearZ, 0f)
        )
        for (wc in wheelCoords) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wc[0], wc[1], wc[2])
            if (wc[3] != 0f) Matrix.rotateM(modelMatrix, 0, wc[3], 0f, 1f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
            caliperMesh.draw()
            wheelMesh.draw()
        }

        // Ground Contact AO Shadow + Underglow
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, 0.015f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uModelMatrix, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(pbrProgram.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES30.glUniform1f(pbrProgram.uAlphaMode, 1f)
        GLES30.glUniform3fv(pbrProgram.uPaintColor, 1, defaultWhite, 0)
        contactShadowMesh.draw()
        GLES30.glUniform1f(pbrProgram.uAlphaMode, 2f)
        GLES30.glUniform3fv(pbrProgram.uPaintColor, 1, glowRgb, 0)
        underglowMesh.draw()
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)

        if (!useOffscreen) return

        // Bloom
        val bloomReady = profile.bloomEnabled && fbos.bloomPingFbo != 0 && fbos.bloomPongFbo != 0
        if (bloomReady) {
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos.bloomPingFbo)
            GLES30.glViewport(0, 0, fbos.bloomWidth, fbos.bloomHeight)
            GLES30.glUseProgram(bloomThreshProgram.programId)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbos.hdrColorTex)
            GLES30.glUniform1i(bloomThreshProgram.uSceneTex, 0)
            GLES30.glUniform1f(bloomThreshProgram.uThreshold, 1.02f)
            fbos.drawFullscreenQuad()

            GLES30.glUseProgram(blurProgram.programId)
            val tw = 1f / fbos.bloomWidth.toFloat()
            val th = 1f / fbos.bloomHeight.toFloat()
            repeat(profile.bloomBlurPasses.coerceIn(1, 2)) {
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos.bloomPongFbo)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbos.bloomPingTex)
                GLES30.glUniform1i(blurProgram.uInputTex, 0)
                GLES30.glUniform2f(blurProgram.uTexelOffset, tw, 0f)
                fbos.drawFullscreenQuad()

                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos.bloomPingFbo)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fbos.bloomPongTex)
                GLES30.glUniform1i(blurProgram.uInputTex, 0)
                GLES30.glUniform2f(blurProgram.uTexelOffset, 0f, th)
                fbos.drawFullscreenQuad()
            }
        }

        // Composite with Showroom Background Depth-of-Field + ACES Filmic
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
        GLES30.glUniform1f(compositeProgram.uBloomStrength, if (bloomReady) 0.38f else 0f)
        GLES30.glUniform1f(compositeProgram.uExposure, atmo.exposure)
        GLES30.glUniform1f(compositeProgram.uMotionBlurAmount, 0f)
        GLES30.glUniform1f(compositeProgram.uDofStrength, if (profile.preset != GraphicsQualityPreset.LOW && !profile.autoTuned && fbos.hasDepthTex) 0.72f else 0f)
        GLES30.glUniform1f(compositeProgram.uDofFocusDepth, 0.945f)
        GLES30.glUniform1f(compositeProgram.uFxaaEnabled, if (profile.fxaaEnabled) 1f else 0f)
        fbos.drawFullscreenQuad()
    }
}
