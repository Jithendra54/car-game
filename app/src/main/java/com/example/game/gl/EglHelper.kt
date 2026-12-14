package com.example.game.gl

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLSurfaceView
import android.util.Log
import android.view.TextureView
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig as KhronosEglConfig
import javax.microedition.khronos.egl.EGLDisplay as KhronosEglDisplay

/**
 * Resilient EGLConfigChooser for GLSurfaceView that prefers RGBA8 + Depth24 + ES3,
 * falling back cleanly to Depth16 / ES2-bitmask on emulators or drivers that omit ES3 bit.
 */
class SafeEglConfigChooser : GLSurfaceView.EGLConfigChooser {

    override fun chooseConfig(egl: EGL10, display: KhronosEglDisplay): KhronosEglConfig {
        val attempts = arrayOf(
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 0x0040, // EGL_OPENGL_ES3_BIT_KHR
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 24,
                EGL10.EGL_NONE
            ),
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 0x0040,
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_NONE
            ),
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 0x0004, // EGL_OPENGL_ES2_BIT fallback
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_NONE
            )
        )

        val numConfig = IntArray(1)
        val configs = arrayOfNulls<KhronosEglConfig>(1)
        for (spec in attempts) {
            if (egl.eglChooseConfig(display, spec, configs, 1, numConfig) && numConfig[0] > 0) {
                configs[0]?.let { return it }
            }
        }
        throw IllegalStateException("No compatible EGLConfig found for OpenGL ES")
    }
}

interface AdaptivePacingRenderer : GLSurfaceView.Renderer {
    fun targetFrameIntervalMs(): Long = 16L
    fun minCompositorYieldMs(): Long = 0L
    fun onFrameTiming(frameDurationMs: Long) {}
    fun onSurfaceDestroyed() {}
}

/**
 * TextureView-backed OpenGL ES 3.0 rendering surface for embedded Compose cards and full-bleed
 * racing viewports. Using TextureView avoids BLAST SurfaceControl SurfaceSyncGroup 1000ms
 * transaction stalls and supports adaptive frame pacing + guaranteed compositor yield.
 */
class Egl3TextureView(
    context: Context,
    private val renderer: GLSurfaceView.Renderer
) : TextureView(context), TextureView.SurfaceTextureListener {

    private var renderThread: GLThread? = null
    private var paused = false

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    fun onResume() {
        paused = false
        renderThread?.setPaused(false)
    }

    fun onPause() {
        paused = true
        renderThread?.setPaused(true)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.requestExitAndWait()
        renderThread = GLThread(surface, width, height, renderer, paused).also { it.start() }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.onWindowResize(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        renderThread?.requestExitAndWait()
        renderThread = null
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    override fun onDetachedFromWindow() {
        renderThread?.requestExitAndWait()
        renderThread = null
        super.onDetachedFromWindow()
    }

    private class GLThread(
        private val surfaceTexture: SurfaceTexture,
        initialWidth: Int,
        initialHeight: Int,
        private val renderer: GLSurfaceView.Renderer,
        initialPaused: Boolean
    ) : Thread("Egl3TextureThread") {

        private val lock = Object()
        private var shouldExit = false
        private var exited = false
        private var paused = initialPaused
        private var width = initialWidth.coerceAtLeast(1)
        private var height = initialHeight.coerceAtLeast(1)
        private var sizeChanged = true

        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

        fun setPaused(isPaused: Boolean) {
            synchronized(lock) {
                paused = isPaused
                lock.notifyAll()
            }
        }

        fun onWindowResize(w: Int, h: Int) {
            synchronized(lock) {
                width = w.coerceAtLeast(1)
                height = h.coerceAtLeast(1)
                sizeChanged = true
                lock.notifyAll()
            }
        }

        fun requestExitAndWait() {
            val deadlineMs = System.currentTimeMillis() + 300L
            synchronized(lock) {
                shouldExit = true
                lock.notifyAll()
                while (!exited && isAlive) {
                    val remaining = deadlineMs - System.currentTimeMillis()
                    if (remaining <= 0L) break
                    try {
                        lock.wait(remaining)
                    } catch (_: InterruptedException) {
                        currentThread().interrupt()
                        break
                    }
                }
            }
        }

        override fun run() {
            var surfaceCreated = false
            val adaptive = renderer as? AdaptivePacingRenderer
            try {
                if (shouldExit || !initEgl()) return
                renderer.onSurfaceCreated(null, null)
                surfaceCreated = true
                if (shouldExit) return

                while (true) {
                    var w: Int
                    var h: Int
                    var notifyResize: Boolean
                    synchronized(lock) {
                        while (paused && !shouldExit) {
                            lock.wait(100L)
                        }
                        if (shouldExit) break
                        w = width
                        h = height
                        notifyResize = sizeChanged
                        sizeChanged = false
                    }

                    if (notifyResize) {
                        renderer.onSurfaceChanged(null, w, h)
                    }

                    val frameStart = System.nanoTime()
                    renderer.onDrawFrame(null)
                    if (!EGL14.eglSwapBuffers(eglDisplay, eglSurface)) {
                        val err = EGL14.eglGetError()
                        if (err == EGL14.EGL_BAD_SURFACE || err == EGL14.EGL_CONTEXT_LOST) {
                            break
                        }
                    }

                    val elapsedMs = (System.nanoTime() - frameStart) / 1_000_000L
                    adaptive?.onFrameTiming(elapsedMs)

                    val targetInterval = adaptive?.targetFrameIntervalMs() ?: 16L
                    val minYield = adaptive?.minCompositorYieldMs() ?: 0L
                    val sleepMs = maxOf(targetInterval - elapsedMs, minYield)
                    if (sleepMs > 0L) {
                        synchronized(lock) {
                            if (!shouldExit && !paused) {
                                lock.wait(sleepMs)
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.w("Egl3TextureView", "GL render loop stopped", t)
            } finally {
                if (surfaceCreated) {
                    runCatching { adaptive?.onSurfaceDestroyed() }
                }
                releaseEgl()
                synchronized(lock) {
                    exited = true
                    lock.notifyAll()
                }
            }
        }

        private fun initEgl(): Boolean {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

            val config = chooseEglConfig(eglDisplay) ?: return false

            val ctxAttribs3 = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttribs3, 0)
            if (eglContext == EGL14.EGL_NO_CONTEXT) {
                val ctxAttribs2 = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
                eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttribs2, 0)
            }
            if (eglContext == EGL14.EGL_NO_CONTEXT) return false

            val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surfaceTexture, surfaceAttribs, 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) return false

            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return false
            EGL14.eglSwapInterval(eglDisplay, 1)
            return true
        }

        private fun chooseEglConfig(display: EGLDisplay): EGLConfig? {
            val attempts = arrayOf(
                intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, 24,
                    EGL14.EGL_NONE
                ),
                intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, 16,
                    EGL14.EGL_NONE
                ),
                intArrayOf(
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, 16,
                    EGL14.EGL_NONE
                )
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            for (spec in attempts) {
                if (EGL14.eglChooseConfig(display, spec, 0, configs, 0, 1, num, 0) && num[0] > 0) {
                    return configs[0]
                }
            }
            return null
        }

        private fun releaseEgl() {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    eglSurface = EGL14.EGL_NO_SURFACE
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                    eglContext = EGL14.EGL_NO_CONTEXT
                }
                EGL14.eglTerminate(eglDisplay)
                eglDisplay = EGL14.EGL_NO_DISPLAY
            }
        }
    }
}
