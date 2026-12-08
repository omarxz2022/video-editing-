package com.example.ui

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.view.TextureView
import com.example.engine.VideoPreviewRenderer

class GlPreviewTextureView(
  context: Context,
  private val renderer: VideoPreviewRenderer,
) : TextureView(context), TextureView.SurfaceTextureListener {

  private var renderThread: GlRenderThread? = null

  @Volatile
  private var continuousMode = false

  init {
    isOpaque = true
    surfaceTextureListener = this
  }

  fun setContinuousRender(enabled: Boolean) {
    continuousMode = enabled
    renderThread?.requestRender()
  }

  fun requestRenderFrame() {
    renderThread?.requestRender()
  }

  override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
    renderThread?.shutdown()
    renderThread =
      GlRenderThread(surface, width, height, renderer) { continuousMode }.apply { start() }
  }

  override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
    renderThread?.onResize(width, height)
  }

  override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
    renderThread?.shutdown()
    renderThread = null
    return true
  }

  override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

  fun release() {
    renderThread?.shutdown()
    renderThread = null
  }
}

private class GlRenderThread(
  private val surfaceTexture: SurfaceTexture,
  initialWidth: Int,
  initialHeight: Int,
  private val renderer: VideoPreviewRenderer,
  private val isContinuous: () -> Boolean,
) : Thread("PrismCutGLThread") {

  private val lock = Object()
  private var running = true
  private var renderRequested = true
  private var pendingWidth = initialWidth
  private var pendingHeight = initialHeight
  private var sizeChanged = true

  private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
  private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
  private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

  fun requestRender() {
    synchronized(lock) {
      renderRequested = true
      lock.notifyAll()
    }
  }

  fun onResize(width: Int, height: Int) {
    synchronized(lock) {
      pendingWidth = width
      pendingHeight = height
      sizeChanged = true
      renderRequested = true
      lock.notifyAll()
    }
  }

  fun shutdown() {
    synchronized(lock) {
      running = false
      lock.notifyAll()
    }
    runCatching { join(1500L) }
  }

  override fun run() {
    if (!initEgl()) return
    try {
      renderer.onSurfaceCreated(null, null)
      while (true) {
        val w: Int
        val h: Int
        val resized: Boolean
        synchronized(lock) {
          while (running && !renderRequested && !isContinuous()) {
            lock.wait(250L)
          }
          if (!running) break
          renderRequested = false
          w = pendingWidth
          h = pendingHeight
          resized = sizeChanged
          sizeChanged = false
        }

        if (resized) {
          renderer.onSurfaceChanged(null, w, h)
        }
        renderer.onDrawFrame(null)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)

        if (isContinuous()) {
          sleep(16L)
        }
      }
    } finally {
      runCatching { renderer.release() }
      releaseEgl()
    }
  }

  private fun initEgl(): Boolean {
    eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false
    val version = IntArray(2)
    if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

    val attribs =
      intArrayOf(
        EGL14.EGL_RED_SIZE, 8,
        EGL14.EGL_GREEN_SIZE, 8,
        EGL14.EGL_BLUE_SIZE, 8,
        EGL14.EGL_ALPHA_SIZE, 8,
        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
        EGL14.EGL_NONE,
      )
    val configs = arrayOfNulls<EGLConfig>(1)
    val numConfigs = IntArray(1)
    if (!EGL14.eglChooseConfig(eglDisplay, attribs, 0, configs, 0, 1, numConfigs, 0)) return false
    val config = configs[0] ?: return false

    eglContext =
      EGL14.eglCreateContext(
        eglDisplay,
        config,
        EGL14.EGL_NO_CONTEXT,
        intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE),
        0,
      )
    if (eglContext == EGL14.EGL_NO_CONTEXT) {
      eglContext =
        EGL14.eglCreateContext(
          eglDisplay,
          config,
          EGL14.EGL_NO_CONTEXT,
          intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
          0,
        )
    }
    if (eglContext == EGL14.EGL_NO_CONTEXT) return false

    eglSurface =
      EGL14.eglCreateWindowSurface(
        eglDisplay,
        config,
        surfaceTexture,
        intArrayOf(EGL14.EGL_NONE),
        0,
      )
    if (eglSurface == EGL14.EGL_NO_SURFACE) {
      releaseEgl()
      return false
    }

    if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
      releaseEgl()
      return false
    }
    return true
  }

  private fun releaseEgl() {
    if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
      EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
      if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
      if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
      EGL14.eglReleaseThread()
    }
    eglDisplay = EGL14.EGL_NO_DISPLAY
    eglContext = EGL14.EGL_NO_CONTEXT
    eglSurface = EGL14.EGL_NO_SURFACE
  }
}
