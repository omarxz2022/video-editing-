package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.view.Surface
import com.example.model.CompositionLayer
import com.example.model.MediaClip
import com.example.model.PipClip
import com.example.model.VideoProject
import com.example.model.buildCompositionPlan
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

class VideoPreviewRenderer(
  private val context: Context,
  private val onRequestRender: () -> Unit,
) : GLSurfaceView.Renderer {

  private val shaderEngine = GlShaderEngine(context)
  private val textRenderer = TextOverlayRenderer(context)

  private val projectRef = AtomicReference(VideoProject())
  private val timeMsRef = AtomicLong(0L)
  private val isPlayingRef = AtomicBoolean(false)

  private var surfaceWidth = 720
  private var surfaceHeight = 1280

  private val bitmapCache = mutableMapOf<String, Pair<Int, Float>>() // path -> (texId, aspect)
  private var textTexId = 0

  private var mainVideoSource: OesVideoPlayerSource? = null
  private var pipVideoSource: OesVideoPlayerSource? = null
  private var pipFboId = 0
  private var pipFboTexId = 0

  fun updateState(project: VideoProject, timeMs: Long, isPlaying: Boolean) {
    projectRef.set(project)
    timeMsRef.set(timeMs)
    isPlayingRef.set(isPlaying)
  }

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    shaderEngine.init()
    mainVideoSource = OesVideoPlayerSource(onRequestRender)
    pipVideoSource = OesVideoPlayerSource(onRequestRender)
    createPipFbo()
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    surfaceWidth = width.coerceAtLeast(2)
    surfaceHeight = height.coerceAtLeast(2)
  }

  override fun onDrawFrame(gl: GL10?) {
    val project = projectRef.get()
    val timeMs = timeMsRef.get()
    val isPlaying = isPlayingRef.get()

    // Compute internal render resolution matching project aspect ratio (up to 720p for crisp 60fps preview)
    val aspect = project.aspectRatio.widthRatio.toFloat() / project.aspectRatio.heightRatio.toFloat()
    val renderW: Int
    val renderH: Int
    if (aspect >= 1f) {
      renderW = 960
      renderH = (960f / aspect).toInt().coerceAtLeast(2)
    } else {
      renderH = 960
      renderW = (960f * aspect).toInt().coerceAtLeast(2)
    }
    shaderEngine.ensureFbos(renderW, renderH)

    val bg = project.backgroundColorArgb.toInt()
    val bgR = Color.red(bg) / 255f
    val bgG = Color.green(bg) / 255f
    val bgB = Color.blue(bg) / 255f

    val activeMain = project.mainClips.firstOrNull { timeMs in it.startTimeMs..it.endTimeMs }
    if (activeMain == null) mainVideoSource?.pauseIfPlaying()

    val activePip = project.pipClips.firstOrNull { timeMs in it.startTimeMs..it.endTimeMs }
    if (activePip == null) pipVideoSource?.pauseIfPlaying()

    val activeTexts = project.textElements.filter { timeMs in it.startTimeMs..it.endTimeMs }
    val activeShaders =
      project.shaderEvents
        .filter { timeMs in it.startTimeMs..it.endTimeMs }
        .sortedWith(compareBy({ it.trackRow }, { it.startTimeMs }))

    val groups = buildCompositionPlan(project, activeMain, activePip, activeTexts, activeShaders)
    val finalFboIndex = 2

    if (groups.all { it.shaders.isEmpty() }) {
      // Fast path: no shaders affect any visible layer
      shaderEngine.bindFbo(2)
      GLES30.glClearColor(bgR, bgG, bgB, 1f)
      GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
      if (activeMain != null) drawMainClip(activeMain, timeMs, isPlaying, aspect)
      if (activePip != null) drawPipClip(activePip, timeMs, isPlaying, aspect)
      activeTexts.forEach { drawTextElement(renderW, renderH, it, timeMs) }
    } else {
      val drawLayer: (CompositionLayer) -> Unit = { layer ->
        when (layer) {
          CompositionLayer.Background -> Unit
          is CompositionLayer.Main -> drawMainClip(layer.clip, timeMs, isPlaying, aspect)
          is CompositionLayer.Pip -> drawPipClip(layer.clip, timeMs, isPlaying, aspect)
          is CompositionLayer.Text -> drawTextElement(renderW, renderH, layer.element, timeMs)
        }
      }

      val firstGroup = groups.first()
      if (firstGroup.shaders.isEmpty()) {
        shaderEngine.bindFbo(2)
        GLES30.glClearColor(bgR, bgG, bgB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        firstGroup.layers.forEach(drawLayer)
      } else {
        shaderEngine.bindFbo(2)
        GLES30.glClearColor(0f, 0f, 0f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        shaderEngine.bindFbo(0)
        GLES30.glClearColor(bgR, bgG, bgB, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        firstGroup.layers.forEach(drawLayer)

        var currentFbo = 0
        for (fx in firstGroup.shaders) {
          val nextFbo = 1 - currentFbo
          val mix = fx.envelopeAt(timeMs)
          if (mix > 0.005f) {
            shaderEngine.bindFbo(nextFbo)
            GLES30.glClearColor(0f, 0f, 0f, 0f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
            shaderEngine.applyShaderPass(
              shaderId = fx.shaderId,
              inputTextureId = shaderEngine.getFboTexture(currentFbo),
              width = renderW,
              height = renderH,
              iTimeSec = timeMs / 1000f,
              effectMix = mix,
              params = fx.paramsAt(timeMs),
            )
            currentFbo = nextFbo
          }
        }
        shaderEngine.bindFbo(2)
        shaderEngine.drawPassthrough(shaderEngine.getFboTexture(currentFbo), flipY = false)
      }

      for (group in groups.drop(1)) {
        if (group.shaders.isEmpty()) {
          shaderEngine.bindFbo(2)
          group.layers.forEach(drawLayer)
        } else {
          shaderEngine.bindFbo(0)
          GLES30.glClearColor(0f, 0f, 0f, 0f)
          GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
          group.layers.forEach(drawLayer)

          var currentFbo = 0
          for (fx in group.shaders) {
            val nextFbo = 1 - currentFbo
            val mix = fx.envelopeAt(timeMs)
            if (mix > 0.005f) {
              shaderEngine.bindFbo(nextFbo)
              GLES30.glClearColor(0f, 0f, 0f, 0f)
              GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
              shaderEngine.applyShaderPass(
                shaderId = fx.shaderId,
                inputTextureId = shaderEngine.getFboTexture(currentFbo),
                width = renderW,
                height = renderH,
                iTimeSec = timeMs / 1000f,
                effectMix = mix,
                params = fx.paramsAt(timeMs),
              )
              currentFbo = nextFbo
            }
          }
          shaderEngine.bindFbo(2)
          GLES30.glEnable(GLES30.GL_BLEND)
          GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
          shaderEngine.drawPassthrough(
            textureId = shaderEngine.getFboTexture(currentFbo),
            flipY = false,
            discardZeroAlpha = true,
          )
          GLES30.glDisable(GLES30.GL_BLEND)
        }
      }
    }

    // 3. Present final FBO to screen viewport (letterboxed/centered cleanly)
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
    GLES30.glClearColor(0.043f, 0.051f, 0.078f, 1f)
    GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

    val viewAspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
    shaderEngine.drawPassthrough(
      textureId = shaderEngine.getFboTexture(finalFboIndex),
      flipY = false,
      alpha = 1f,
      scale = 1f,
      texAspect = aspect,
      canvasAspect = viewAspect,
    )
  }

  private fun drawTextElement(
    renderW: Int,
    renderH: Int,
    el: com.example.model.TextElement,
    timeMs: Long,
  ) {
    val bmp = textRenderer.renderSingleText(renderW, renderH, el, timeMs) ?: return
    textTexId = shaderEngine.uploadBitmapTexture(bmp, textTexId)
    val glowCol = el.glowColorAt(timeMs)
    val pulseMul = el.pulseMultiplierAt(timeMs)
    shaderEngine.drawTextGlowGodrays(
      textureId = textTexId,
      width = renderW,
      height = renderH,
      centerX = el.posX,
      centerY = el.posY,
      glowEnabled = el.glowEnabled,
      glowIntensity = (el.glowIntensity * pulseMul).coerceIn(0f, 5f),
      glowR = Color.red(glowCol) / 255f,
      glowG = Color.green(glowCol) / 255f,
      glowB = Color.blue(glowCol) / 255f,
      godraysEnabled = el.glowGodraysEnabled,
      godraysIntensity = (el.glowGodraysIntensity * pulseMul).coerceIn(0f, 5f),
      godraysLength = el.glowGodraysLength,
      godraysDecay = el.glowGodraysDecay,
    )
  }

  private fun drawMainClip(
    clip: MediaClip,
    timeMs: Long,
    isPlaying: Boolean,
    canvasAspect: Float,
  ) {
    val alpha = computeClipEnvelope(timeMs - clip.startTimeMs, clip.endTimeMs - timeMs, clip.fadeInMs, clip.fadeOutMs)
    if (clip.isVideo) {
      val src = mainVideoSource ?: return
      val localPos = (timeMs - clip.startTimeMs + clip.trimStartMs).coerceAtLeast(0L)
      src.sync(clip.localPath, localPos, isPlaying, (clip.volume * alpha).coerceIn(0f, 1f))
      src.updateTexImage()
      GLES30.glEnable(GLES30.GL_BLEND)
      GLES30.glBlendFuncSeparate(
        GLES30.GL_SRC_ALPHA,
        GLES30.GL_ONE_MINUS_SRC_ALPHA,
        GLES30.GL_ONE,
        GLES30.GL_ONE_MINUS_SRC_ALPHA,
      )
      shaderEngine.drawOes(
        oesTextureId = src.textureId,
        stMatrix = src.stMatrix,
        alpha = alpha,
        scale = clip.scale,
        offsetX = clip.offsetX,
        offsetY = clip.offsetY,
        texAspect = src.videoAspect,
        canvasAspect = canvasAspect,
      )
      GLES30.glDisable(GLES30.GL_BLEND)
    } else {
      val (texId, imgAspect) = getOrLoadImageTexture(clip.localPath) ?: return
      GLES30.glEnable(GLES30.GL_BLEND)
      GLES30.glBlendFuncSeparate(
        GLES30.GL_SRC_ALPHA,
        GLES30.GL_ONE_MINUS_SRC_ALPHA,
        GLES30.GL_ONE,
        GLES30.GL_ONE_MINUS_SRC_ALPHA,
      )
      shaderEngine.drawPassthrough(
        textureId = texId,
        flipY = true,
        alpha = alpha,
        scale = clip.scale,
        offsetX = clip.offsetX,
        offsetY = clip.offsetY,
        texAspect = imgAspect,
        canvasAspect = canvasAspect,
      )
      GLES30.glDisable(GLES30.GL_BLEND)
    }
  }

  private fun drawPipClip(
    clip: PipClip,
    timeMs: Long,
    isPlaying: Boolean,
    canvasAspect: Float,
  ) {
    val env = computeClipEnvelope(timeMs - clip.startTimeMs, clip.endTimeMs - timeMs, clip.fadeInMs, clip.fadeOutMs)
    val opacity = (clip.opacity * env).coerceIn(0f, 1f)
    if (opacity <= 0.005f) return

    val bc = clip.borderColorArgb.toInt()
    val br = Color.red(bc) / 255f
    val bg = Color.green(bc) / 255f
    val bb = Color.blue(bc) / 255f

    if (clip.isVideo) {
      val src = pipVideoSource ?: return
      val localPos = (timeMs - clip.startTimeMs + clip.trimStartMs).coerceAtLeast(0L)
      src.sync(clip.localPath, localPos, isPlaying)
      src.updateTexImage()

      // Blit OES PIP frame into 2D pipFboTexId, then draw rounded PIP
      val prevFbo = IntArray(1)
      GLES30.glGetIntegerv(GLES30.GL_FRAMEBUFFER_BINDING, prevFbo, 0)
      val prevViewport = IntArray(4)
      GLES30.glGetIntegerv(GLES30.GL_VIEWPORT, prevViewport, 0)

      GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, pipFboId)
      GLES30.glViewport(0, 0, PIP_FBO_SIZE, PIP_FBO_SIZE)
      GLES30.glClearColor(0f, 0f, 0f, 1f)
      GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
      shaderEngine.drawOes(
        oesTextureId = src.textureId,
        stMatrix = src.stMatrix,
        texAspect = 1f,
        canvasAspect = 1f,
      )

      GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, prevFbo[0])
      GLES30.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3])

      shaderEngine.drawPipOverlay(
        pipTextureId = pipFboTexId,
        flipY = false,
        posX = clip.posX,
        posY = clip.posY,
        scale = clip.scale,
        rotationDeg = clip.rotationDeg,
        opacity = opacity,
        cornerRadius = clip.cornerRadius,
        borderWidth = clip.borderWidth,
        borderR = br,
        borderG = bg,
        borderB = bb,
        pipAspect = src.videoAspect,
        canvasAspect = canvasAspect,
        bgRemoveEnabled = clip.bgRemoveEnabled,
        bgRemoveMode = clip.bgRemoveMode.shaderModeIndex,
        bgRemoveThreshold = clip.bgRemoveThreshold,
        bgRemoveFeather = clip.bgRemoveFeather,
      )
    } else {
      val (texId, imgAspect) = getOrLoadImageTexture(clip.localPath) ?: return
      shaderEngine.drawPipOverlay(
        pipTextureId = texId,
        flipY = true,
        posX = clip.posX,
        posY = clip.posY,
        scale = clip.scale,
        rotationDeg = clip.rotationDeg,
        opacity = opacity,
        cornerRadius = clip.cornerRadius,
        borderWidth = clip.borderWidth,
        borderR = br,
        borderG = bg,
        borderB = bb,
        pipAspect = imgAspect,
        canvasAspect = canvasAspect,
        bgRemoveEnabled = clip.bgRemoveEnabled,
        bgRemoveMode = clip.bgRemoveMode.shaderModeIndex,
        bgRemoveThreshold = clip.bgRemoveThreshold,
        bgRemoveFeather = clip.bgRemoveFeather,
      )
    }
  }

  private fun getOrLoadImageTexture(path: String): Pair<Int, Float>? {
    bitmapCache[path]?.let { return it }
    val bmp = decodeScaledBitmap(path, 1280) ?: return null
    val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
    val texId = shaderEngine.uploadBitmapTexture(bmp)
    bmp.recycle()
    val pair = texId to aspect
    bitmapCache[path] = pair
    return pair
  }

  private fun computeClipEnvelope(localMs: Long, remMs: Long, fadeInMs: Long, fadeOutMs: Long): Float {
    val inA = if (fadeInMs > 0L) (localMs.toFloat() / fadeInMs).coerceIn(0f, 1f) else 1f
    val outA = if (fadeOutMs > 0L) (remMs.toFloat() / fadeOutMs).coerceIn(0f, 1f) else 1f
    return minOf(inA, outA)
  }

  private fun createPipFbo() {
    val fbos = IntArray(1)
    val texs = IntArray(1)
    GLES30.glGenFramebuffers(1, fbos, 0)
    GLES30.glGenTextures(1, texs, 0)
    pipFboId = fbos[0]
    pipFboTexId = texs[0]
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, pipFboTexId)
    GLES30.glTexImage2D(
      GLES30.GL_TEXTURE_2D,
      0,
      GLES30.GL_RGBA,
      PIP_FBO_SIZE,
      PIP_FBO_SIZE,
      0,
      GLES30.GL_RGBA,
      GLES30.GL_UNSIGNED_BYTE,
      null,
    )
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, pipFboId)
    GLES30.glFramebufferTexture2D(
      GLES30.GL_FRAMEBUFFER,
      GLES30.GL_COLOR_ATTACHMENT0,
      GLES30.GL_TEXTURE_2D,
      pipFboTexId,
      0,
    )
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
  }

  fun release() {
    mainVideoSource?.release()
    pipVideoSource?.release()
    bitmapCache.values.forEach { (id, _) -> GLES30.glDeleteTextures(1, intArrayOf(id), 0) }
    bitmapCache.clear()
    if (textTexId != 0) GLES30.glDeleteTextures(1, intArrayOf(textTexId), 0)
    if (pipFboId != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(pipFboId), 0)
    if (pipFboTexId != 0) GLES30.glDeleteTextures(1, intArrayOf(pipFboTexId), 0)
    textRenderer.release()
    shaderEngine.release()
  }

  companion object {
    private const val PIP_FBO_SIZE = 720

    fun decodeScaledBitmap(path: String, maxSide: Int): Bitmap? {
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(path, opts)
      if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
      var sample = 1
      while (maxOf(opts.outWidth, opts.outHeight) / sample > maxSide * 2) {
        sample *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
      val raw = BitmapFactory.decodeFile(path, decodeOpts) ?: return null
      val orientation =
        runCatching {
          ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

      val matrix = Matrix()
      when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
        else -> return raw
      }
      val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
      if (rotated !== raw) raw.recycle()
      return rotated
    }
  }
}

private class OesVideoPlayerSource(private val onFrameReady: () -> Unit) {
  val textureId: Int
  val stMatrix = FloatArray(16)
  var videoAspect: Float = 16f / 9f
    private set

  private val surfaceTexture: SurfaceTexture
  private val surface: Surface
  private var player: MediaPlayer? = null
  private var currentPath: String? = null
  private var isPrepared = false
  private var lastSeekMs = -1L

  init {
    val ids = IntArray(1)
    GLES30.glGenTextures(1, ids, 0)
    textureId = ids[0]
    GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
    GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
    GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
    GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

    surfaceTexture = SurfaceTexture(textureId).apply {
      setOnFrameAvailableListener(
        { onFrameReady() },
        android.os.Handler(android.os.Looper.getMainLooper()),
      )
    }
    surface = Surface(surfaceTexture)
    android.opengl.Matrix.setIdentityM(stMatrix, 0)
  }

  fun sync(path: String, localTimeMs: Long, playing: Boolean, volume: Float = 0f) {
    if (currentPath != path) {
      load(path)
    }
    val mp = player ?: return
    if (!isPrepared) return
    runCatching { mp.setVolume(volume, volume) }

    if (playing) {
      if (!mp.isPlaying) {
        runCatching {
          mp.seekTo(localTimeMs.toInt())
          mp.start()
        }
      } else if (abs(mp.currentPosition - localTimeMs) > 220) {
        runCatching { mp.seekTo(localTimeMs.toInt()) }
      }
    } else {
      if (mp.isPlaying) {
        runCatching { mp.pause() }
      }
      if (abs(lastSeekMs - localTimeMs) >= 16L) {
        lastSeekMs = localTimeMs
        runCatching {
          if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            mp.seekTo(localTimeMs, MediaPlayer.SEEK_CLOSEST)
          } else {
            mp.seekTo(localTimeMs.toInt())
          }
        }
      }
    }
  }

  fun pauseIfPlaying() {
    player?.let { if (it.isPlaying) runCatching { it.pause() } }
  }

  fun updateTexImage() {
    runCatching {
      surfaceTexture.updateTexImage()
      surfaceTexture.getTransformMatrix(stMatrix)
    }
  }

  private fun load(path: String) {
    currentPath = path
    isPrepared = false
    runCatching {
      player?.stop()
      player?.release()
    }
    readVideoAspect(path)
    player =
      runCatching {
        MediaPlayer().apply {
          setDataSource(path)
          setSurface(surface)
          setVolume(0f, 0f)
          setOnPreparedListener {
            isPrepared = true
            onFrameReady()
          }
          prepareAsync()
        }
      }.getOrNull()
  }

  private fun readVideoAspect(path: String) {
    val mmr = MediaMetadataRetriever()
    runCatching {
      mmr.setDataSource(path)
      val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toFloatOrNull() ?: 16f
      val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toFloatOrNull() ?: 9f
      val rot = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
      videoAspect = if (rot == 90 || rot == 270) h / w.coerceAtLeast(1f) else w / h.coerceAtLeast(1f)
    }
    runCatching { mmr.release() }
  }

  fun release() {
    runCatching {
      player?.stop()
      player?.release()
    }
    player = null
    surface.release()
    surfaceTexture.release()
    GLES30.glDeleteTextures(1, intArrayOf(textureId), 0)
  }
}
