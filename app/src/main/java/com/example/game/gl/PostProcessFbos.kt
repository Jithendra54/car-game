package com.example.game.gl

import android.opengl.GLES30
import com.example.game.EffectiveRenderProfile
import com.example.game.GraphicsQualityPreset
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PostProcessFbos {
    var hdrWidth = 1
        private set
    var hdrHeight = 1
        private set
    var bloomWidth = 1
        private set
    var bloomHeight = 1
        private set
    var shadowSize = 0
        private set

    var hdrFbo = 0
        private set
    var hdrColorTex = 0
        private set
    var hdrDepthTex = 0
        private set
    var hasDepthTex = false
        private set
    private var hdrDepthRbo = 0

    var shadowFbo = 0
        private set
    var shadowDepthTex = 0
        private set

    var bloomPingFbo = 0
        private set
    var bloomPingTex = 0
        private set
    var bloomPongFbo = 0
        private set
    var bloomPongTex = 0
        private set

    private var quadVao = 0
    private var quadVbo = 0
    private var configuredScreenW = -1
    private var configuredScreenH = -1
    private var configuredSignature: String = ""

    init {
        createFullscreenQuad()
    }

    private fun createFullscreenQuad() {
        val quad = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, -1f,
            1f, 1f,
            -1f, 1f
        )
        val vaos = IntArray(1)
        val vbos = IntArray(1)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(1, vbos, 0)
        quadVao = vaos[0]
        quadVbo = vbos[0]

        val buf = ByteBuffer.allocateDirect(quad.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(quad).position(0)

        GLES30.glBindVertexArray(quadVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quadVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, quad.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)
        GLES30.glBindVertexArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    fun ensureConfigured(screenW: Int, screenH: Int, quality: GraphicsQualityPreset) {
        ensureConfigured(
            screenW = screenW,
            screenH = screenH,
            profile = EffectiveRenderProfile(
                preset = quality,
                resolutionScale = quality.resolutionScale,
                maxFramebufferLongEdge = 2400,
                shadowMapSize = quality.shadowMapSize,
                use9TapPcfShadows = quality >= GraphicsQualityPreset.HIGH,
                shadowUpdateInterval = 1,
                bloomEnabled = quality.bloomEnabled,
                bloomBlurPasses = 2,
                motionBlurEnabled = quality.motionBlurEnabled,
                fxaaEnabled = quality.fxaaEnabled,
                maxEnvReflections = quality.maxEnvReflections,
                propDensityStep = quality.propDensityStep,
                allowFloatHdr = true,
                targetFrameIntervalMs = 16L,
                minCompositorYieldMs = 0L,
                autoTuned = false
            )
        )
    }

    fun ensureConfigured(screenW: Int, screenH: Int, profile: EffectiveRenderProfile) {
        val safeW = screenW.coerceAtLeast(16)
        val safeH = screenH.coerceAtLeast(16)
        val sig = profile.configSignature
        if (configuredScreenW == safeW && configuredScreenH == safeH && configuredSignature == sig) {
            return
        }
        releaseTargets()

        configuredScreenW = safeW
        configuredScreenH = safeH
        configuredSignature = sig

        var targetW = (safeW * profile.resolutionScale).toInt().coerceAtLeast(16)
        var targetH = (safeH * profile.resolutionScale).toInt().coerceAtLeast(16)
        val longEdge = maxOf(targetW, targetH)
        if (profile.maxFramebufferLongEdge in 256 until longEdge) {
            val edgeScale = profile.maxFramebufferLongEdge.toFloat() / longEdge.toFloat()
            targetW = (targetW * edgeScale).toInt().coerceAtLeast(16)
            targetH = (targetH * edgeScale).toInt().coerceAtLeast(16)
        }

        hdrWidth = targetW
        hdrHeight = targetH
        bloomWidth = (hdrWidth / 4).coerceAtLeast(16)
        bloomHeight = (hdrHeight / 4).coerceAtLeast(16)
        shadowSize = profile.shadowMapSize

        createHdrTarget(hdrWidth, hdrHeight, profile.allowFloatHdr)
        if (profile.bloomEnabled && hdrFbo != 0) {
            val ping = createColorFbo(bloomWidth, bloomHeight)
            val pong = createColorFbo(bloomWidth, bloomHeight)
            if (ping.first != 0 && pong.first != 0) {
                bloomPingFbo = ping.first
                bloomPingTex = ping.second
                bloomPongFbo = pong.first
                bloomPongTex = pong.second
            } else {
                if (ping.first != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(ping.first), 0)
                if (ping.second != 0) GLES30.glDeleteTextures(1, intArrayOf(ping.second), 0)
                if (pong.first != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(pong.first), 0)
                if (pong.second != 0) GLES30.glDeleteTextures(1, intArrayOf(pong.second), 0)
            }
        }
        if (shadowSize > 0) {
            createShadowTarget(shadowSize)
        }
    }

    private fun createHdrTarget(w: Int, h: Int, allowFloatHdr: Boolean) {
        // 1. RGBA16F + Depth24 texture (only on capable hardware GPUs)
        if (allowFloatHdr) {
            if (buildHdrFboWithDepthTex(w, h, GLES30.GL_RGBA16F, GLES30.GL_HALF_FLOAT)) {
                hasDepthTex = true
                return
            }
            releaseHdrOnly()
        }

        // 2. RGBA8 + Depth24 texture
        if (buildHdrFboWithDepthTex(w, h, GLES30.GL_RGBA8, GLES30.GL_UNSIGNED_BYTE)) {
            hasDepthTex = true
            return
        }
        releaseHdrOnly()

        // 3. RGBA8 + Depth16 Renderbuffer fallback
        if (buildHdrFboWithRenderbuffer(w, h)) {
            hasDepthTex = false
            return
        }
        releaseHdrOnly()
    }

    private fun buildHdrFboWithDepthTex(w: Int, h: Int, internalFormat: Int, type: Int): Boolean {
        val fbos = IntArray(1)
        val texs = IntArray(2)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(2, texs, 0)
        hdrFbo = fbos[0]
        hdrColorTex = texs[0]
        hdrDepthTex = texs[1]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, hdrColorTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internalFormat, w, h, 0, GLES30.GL_RGBA, type, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, hdrDepthTex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24, w, h, 0,
            GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, hdrFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, hdrColorTex, 0)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, hdrDepthTex, 0)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        return status == GLES30.GL_FRAMEBUFFER_COMPLETE
    }

    private fun buildHdrFboWithRenderbuffer(w: Int, h: Int): Boolean {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        val rbos = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glGenRenderbuffers(1, rbos, 0)
        hdrFbo = fbos[0]
        hdrColorTex = texs[0]
        hdrDepthRbo = rbos[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, hdrColorTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, hdrDepthRbo)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, w, h)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, hdrFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, hdrColorTex, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, hdrDepthRbo)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, 0)
        return status == GLES30.GL_FRAMEBUFFER_COMPLETE
    }

    private fun createColorFbo(w: Int, h: Int): Pair<Int, Int> {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texs[0])
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbos[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, texs[0], 0)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        return if (status == GLES30.GL_FRAMEBUFFER_COMPLETE) {
            fbos[0] to texs[0]
        } else {
            GLES30.glDeleteFramebuffers(1, fbos, 0)
            GLES30.glDeleteTextures(1, texs, 0)
            0 to 0
        }
    }

    private fun createShadowTarget(size: Int) {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        GLES30.glGenTextures(1, texs, 0)
        shadowFbo = fbos[0]
        shadowDepthTex = texs[0]

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowDepthTex)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24, size, size, 0,
            GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowDepthTex, 0)
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            GLES30.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0)
            GLES30.glDeleteTextures(1, intArrayOf(shadowDepthTex), 0)
            shadowFbo = 0
            shadowDepthTex = 0
        }
    }

    fun drawFullscreenQuad() {
        GLES30.glBindVertexArray(quadVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
        GLES30.glBindVertexArray(0)
    }

    private fun releaseHdrOnly() {
        if (hdrFbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(hdrFbo), 0)
        if (hdrColorTex != 0) GLES30.glDeleteTextures(1, intArrayOf(hdrColorTex), 0)
        if (hdrDepthTex != 0) GLES30.glDeleteTextures(1, intArrayOf(hdrDepthTex), 0)
        if (hdrDepthRbo != 0) GLES30.glDeleteRenderbuffers(1, intArrayOf(hdrDepthRbo), 0)
        hdrFbo = 0; hdrColorTex = 0; hdrDepthTex = 0; hdrDepthRbo = 0; hasDepthTex = false
    }

    private fun releaseTargets() {
        releaseHdrOnly()
        val fbos = intArrayOf(shadowFbo, bloomPingFbo, bloomPongFbo).filter { it != 0 }.toIntArray()
        if (fbos.isNotEmpty()) GLES30.glDeleteFramebuffers(fbos.size, fbos, 0)
        val texs = intArrayOf(shadowDepthTex, bloomPingTex, bloomPongTex).filter { it != 0 }.toIntArray()
        if (texs.isNotEmpty()) GLES30.glDeleteTextures(texs.size, texs, 0)
        shadowFbo = 0; bloomPingFbo = 0; bloomPongFbo = 0
        shadowDepthTex = 0; bloomPingTex = 0; bloomPongTex = 0
    }

    fun release() {
        releaseTargets()
        if (quadVao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(quadVao), 0)
        if (quadVbo != 0) GLES30.glDeleteBuffers(1, intArrayOf(quadVbo), 0)
        quadVao = 0; quadVbo = 0
    }
}
