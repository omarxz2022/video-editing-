package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import com.example.model.AudioTrackClip
import com.example.model.CompositionLayer
import com.example.model.ExportResolution
import com.example.model.MediaClip
import com.example.model.PipClip
import com.example.model.TextElement
import com.example.model.VideoProject
import com.example.model.buildCompositionPlan
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class ExportProgress(
  val progress: Float,
  val stage: String,
)

data class ExportResult(
  val galleryUri: Uri?,
  val fileName: String,
  val width: Int,
  val height: Int,
  val fps: Int,
)

class VideoExporter(private val context: Context) {

  suspend fun exportToGallery(
    project: VideoProject,
    resolution: ExportResolution,
    fps: Int,
    onProgress: (ExportProgress) -> Unit,
  ): ExportResult =
    withContext(Dispatchers.Default) {
      val (rawW, rawH) = project.aspectRatio.dimensionsFor(resolution)
      val width = (rawW / 16) * 16
      val height = (rawH / 16) * 16
      val totalDurationMs = project.totalDurationMs.coerceAtLeast(1000L)
      val totalFrames = ((totalDurationMs * fps) / 1000L).toInt().coerceAtLeast(1)

      val fileName = "PrismCut_${System.currentTimeMillis()}.mp4"
      val tempVideoFile = File(context.cacheDir, "export_tmp_${System.currentTimeMillis()}.mp4")
      val hasAudio =
        project.audioClips.isNotEmpty() || project.mainClips.any { it.isVideo && it.volume > 0.01f }

      var videoCodec: MediaCodec? = null
      var inputSurface: Surface? = null
      var eglHelper: ExportEglHelper? = null
      var muxer: MediaMuxer? = null

      val shaderEngine = GlShaderEngine(context)
      val textRenderer = TextOverlayRenderer(context)
      val imageCache = mutableMapOf<String, Pair<Int, Float>>()
      val retrieverCache = mutableMapOf<String, MediaMetadataRetriever>()
      var mainFrameTexId = 0
      var pipFrameTexId = 0
      var textTexId = 0

      try {
        onProgress(ExportProgress(0.02f, "Initializing ${width}×${height} @ ${fps}fps encoder..."))

        val videoFormat =
          MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(
              MediaFormat.KEY_COLOR_FORMAT,
              MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
            )
            val bitrate =
              when {
                resolution == ExportResolution.FHD_1080P && fps >= 60 -> 16_000_000
                resolution == ExportResolution.FHD_1080P -> 11_000_000
                fps >= 60 -> 10_000_000
                else -> 6_500_000
              }
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
          }

        videoCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        videoCodec.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        inputSurface = videoCodec.createInputSurface()
        videoCodec.start()

        eglHelper = ExportEglHelper(inputSurface)
        eglHelper.makeCurrent()
        shaderEngine.init()
        shaderEngine.ensureFbos(width, height)

        val activeMuxer = MediaMuxer(tempVideoFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer = activeMuxer
        var videoTrackIndex = -1
        var muxerStarted = false

        val bufferInfo = MediaCodec.BufferInfo()
        val canvasAspect = width.toFloat() / height.toFloat()

        for (frameIndex in 0 until totalFrames) {
          coroutineContext.ensureActive()
          val timeMs = (frameIndex * 1000L) / fps
          val ptsNs = (frameIndex * 1_000_000_000L) / fps

          val bg = project.backgroundColorArgb.toInt()
          val bgR = Color.red(bg) / 255f
          val bgG = Color.green(bg) / 255f
          val bgB = Color.blue(bg) / 255f

          val activeMain = project.mainClips.firstOrNull { timeMs in it.startTimeMs..it.endTimeMs }
          val activePip = project.pipClips.firstOrNull { timeMs in it.startTimeMs..it.endTimeMs }
          val activeTexts = project.textElements.filter { timeMs in it.startTimeMs..it.endTimeMs }
          val activeShaders =
            project.shaderEvents
              .filter { timeMs in it.startTimeMs..it.endTimeMs }
              .sortedWith(compareBy({ it.trackRow }, { it.startTimeMs }))

          val groups = buildCompositionPlan(project, activeMain, activePip, activeTexts, activeShaders)
          val finalFboIndex = 2
          if (groups.all { it.shaders.isEmpty() }) {
            shaderEngine.bindFbo(2)
            GLES30.glClearColor(bgR, bgG, bgB, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
            if (activeMain != null) {
              mainFrameTexId =
                drawExportMainClip(
                  activeMain, timeMs, canvasAspect, shaderEngine, imageCache, retrieverCache, mainFrameTexId,
                )
            }
            if (activePip != null) {
              pipFrameTexId =
                drawExportPipClip(
                  activePip, timeMs, canvasAspect, shaderEngine, imageCache, retrieverCache, pipFrameTexId,
                )
            }
            activeTexts.forEach { el ->
              textTexId = drawExportTextElement(width, height, el, timeMs, textRenderer, shaderEngine, textTexId)
            }
          } else {
            val drawLayer: (CompositionLayer) -> Unit = { layer ->
              when (layer) {
                CompositionLayer.Background -> Unit
                is CompositionLayer.Main ->
                  mainFrameTexId =
                    drawExportMainClip(
                      layer.clip, timeMs, canvasAspect, shaderEngine, imageCache, retrieverCache, mainFrameTexId,
                    )
                is CompositionLayer.Pip ->
                  pipFrameTexId =
                    drawExportPipClip(
                      layer.clip, timeMs, canvasAspect, shaderEngine, imageCache, retrieverCache, pipFrameTexId,
                    )
                is CompositionLayer.Text ->
                  textTexId =
                    drawExportTextElement(
                      width, height, layer.element, timeMs, textRenderer, shaderEngine, textTexId,
                    )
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
                    width = width,
                    height = height,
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
                      width = width,
                      height = height,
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

          GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
          GLES30.glViewport(0, 0, width, height)
          GLES30.glClearColor(0f, 0f, 0f, 1f)
          GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
          shaderEngine.drawPassthrough(shaderEngine.getFboTexture(finalFboIndex), flipY = false)

          eglHelper.setPresentationTime(ptsNs)
          eglHelper.swapBuffers()

          drainEncoder(videoCodec, bufferInfo, endOfStream = false) { format ->
            videoTrackIndex = activeMuxer.addTrack(format)
            activeMuxer.start()
            muxerStarted = true
          }?.let { packets ->
            if (muxerStarted) {
              packets.forEach { (buf, info) -> activeMuxer.writeSampleData(videoTrackIndex, buf, info) }
            }
          }

          val videoWeight = if (hasAudio) 0.85f else 0.96f
          if (frameIndex % 3 == 0 || frameIndex == totalFrames - 1) {
            onProgress(
              ExportProgress(
                0.04f + (frameIndex.toFloat() / totalFrames) * videoWeight,
                "Rendering frame ${frameIndex + 1} / $totalFrames",
              ),
            )
          }
        }

        videoCodec.signalEndOfInputStream()
        while (true) {
          val outIdx = videoCodec.dequeueOutputBuffer(bufferInfo, 10_000)
          if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            if (!muxerStarted) {
              videoTrackIndex = activeMuxer.addTrack(videoCodec.outputFormat)
              activeMuxer.start()
              muxerStarted = true
            }
          } else if (outIdx >= 0) {
            val buf = videoCodec.getOutputBuffer(outIdx)
            if (buf != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && muxerStarted) {
              buf.position(bufferInfo.offset)
              buf.limit(bufferInfo.offset + bufferInfo.size)
              activeMuxer.writeSampleData(videoTrackIndex, buf, bufferInfo)
            }
            videoCodec.releaseOutputBuffer(outIdx, false)
            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
          } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
            break
          }
        }

        runCatching { activeMuxer.stop() }
        runCatching { activeMuxer.release() }
        muxer = null

        val finalOutputFile =
          if (hasAudio) {
            onProgress(ExportProgress(0.90f, "Mixing & encoding audio tracks..."))
            val merged = File(context.cacheDir, "export_final_${System.currentTimeMillis()}.mp4")
            val combinedAudio =
              project.audioClips +
                project.mainClips
                  .filter { it.isVideo && it.volume > 0.01f }
                  .map {
                    AudioTrackClip(
                      id = it.id,
                      name = it.name,
                      localPath = it.localPath,
                      startTimeMs = it.startTimeMs,
                      durationMs = it.durationMs,
                      trimStartMs = it.trimStartMs,
                      sourceDurationMs = it.sourceDurationMs,
                      volume = it.volume,
                      fadeInMs = it.fadeInMs,
                      fadeOutMs = it.fadeOutMs,
                    )
                  }
            muxVideoWithAudio(tempVideoFile, combinedAudio, totalDurationMs, merged)
            tempVideoFile.delete()
            merged
          } else {
            tempVideoFile
          }

        onProgress(ExportProgress(0.97f, "Saving to Gallery..."))
        val galleryUri = saveMp4ToGallery(finalOutputFile, fileName)
        finalOutputFile.delete()
        onProgress(ExportProgress(1f, "Saved to Gallery!"))
        ExportResult(galleryUri, fileName, width, height, fps)
      } finally {
        runCatching { videoCodec?.stop() }
        runCatching { videoCodec?.release() }
        runCatching { inputSurface?.release() }
        runCatching { eglHelper?.release() }
        runCatching { muxer?.release() }
        retrieverCache.values.forEach { runCatching { it.release() } }
        imageCache.values.forEach { (id, _) -> GLES30.glDeleteTextures(1, intArrayOf(id), 0) }
        if (mainFrameTexId != 0) GLES30.glDeleteTextures(1, intArrayOf(mainFrameTexId), 0)
        if (pipFrameTexId != 0) GLES30.glDeleteTextures(1, intArrayOf(pipFrameTexId), 0)
        if (textTexId != 0) GLES30.glDeleteTextures(1, intArrayOf(textTexId), 0)
        textRenderer.release()
        shaderEngine.release()
        tempVideoFile.delete()
      }
    }

  private fun drawExportMainClip(
    clip: MediaClip,
    timeMs: Long,
    canvasAspect: Float,
    shaderEngine: GlShaderEngine,
    imageCache: MutableMap<String, Pair<Int, Float>>,
    retrieverCache: MutableMap<String, MediaMetadataRetriever>,
    reusableVideoTexId: Int,
  ): Int {
    val alpha = computeEnv(timeMs - clip.startTimeMs, clip.endTimeMs - timeMs, clip.fadeInMs, clip.fadeOutMs)
    if (clip.isVideo) {
      val retriever =
        retrieverCache.getOrPut(clip.localPath) {
          MediaMetadataRetriever().apply { setDataSource(clip.localPath) }
        }
      val localUs = ((timeMs - clip.startTimeMs + clip.trimStartMs).coerceAtLeast(0L)) * 1000L
      val frameBmp =
        runCatching {
          retriever.getFrameAtTime(localUs, MediaMetadataRetriever.OPTION_CLOSEST)
        }.getOrNull() ?: return reusableVideoTexId
      val texAspect = frameBmp.width.toFloat() / frameBmp.height.coerceAtLeast(1)
      val texId = shaderEngine.uploadBitmapTexture(frameBmp, reusableVideoTexId)
      frameBmp.recycle()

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
        texAspect = texAspect,
        canvasAspect = canvasAspect,
      )
      GLES30.glDisable(GLES30.GL_BLEND)
      return texId
    } else {
      val (texId, aspect) =
        imageCache.getOrPut(clip.localPath) {
          val bmp = VideoPreviewRenderer.decodeScaledBitmap(clip.localPath, 1920) ?: return reusableVideoTexId
          val a = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
          val id = shaderEngine.uploadBitmapTexture(bmp)
          bmp.recycle()
          id to a
        }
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
        texAspect = aspect,
        canvasAspect = canvasAspect,
      )
      GLES30.glDisable(GLES30.GL_BLEND)
      return reusableVideoTexId
    }
  }

  private fun drawExportPipClip(
    clip: PipClip,
    timeMs: Long,
    canvasAspect: Float,
    shaderEngine: GlShaderEngine,
    imageCache: MutableMap<String, Pair<Int, Float>>,
    retrieverCache: MutableMap<String, MediaMetadataRetriever>,
    reusableVideoTexId: Int,
  ): Int {
    val env = computeEnv(timeMs - clip.startTimeMs, clip.endTimeMs - timeMs, clip.fadeInMs, clip.fadeOutMs)
    val opacity = (clip.opacity * env).coerceIn(0f, 1f)
    if (opacity <= 0.005f) return reusableVideoTexId

    val bc = clip.borderColorArgb.toInt()
    val br = Color.red(bc) / 255f
    val bg = Color.green(bc) / 255f
    val bb = Color.blue(bc) / 255f

    if (clip.isVideo) {
      val retriever =
        retrieverCache.getOrPut(clip.localPath) {
          MediaMetadataRetriever().apply { setDataSource(clip.localPath) }
        }
      val localUs = ((timeMs - clip.startTimeMs + clip.trimStartMs).coerceAtLeast(0L)) * 1000L
      val frameBmp =
        runCatching {
          retriever.getFrameAtTime(localUs, MediaMetadataRetriever.OPTION_CLOSEST)
        }.getOrNull() ?: return reusableVideoTexId
      val aspect = frameBmp.width.toFloat() / frameBmp.height.coerceAtLeast(1)
      val texId = shaderEngine.uploadBitmapTexture(frameBmp, reusableVideoTexId)
      frameBmp.recycle()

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
        pipAspect = aspect,
        canvasAspect = canvasAspect,
        bgRemoveEnabled = clip.bgRemoveEnabled,
        bgRemoveMode = clip.bgRemoveMode.shaderModeIndex,
        bgRemoveThreshold = clip.bgRemoveThreshold,
        bgRemoveFeather = clip.bgRemoveFeather,
      )
      return texId
    } else {
      val (texId, aspect) =
        imageCache.getOrPut(clip.localPath) {
          val bmp = VideoPreviewRenderer.decodeScaledBitmap(clip.localPath, 1080) ?: return reusableVideoTexId
          val a = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
          val id = shaderEngine.uploadBitmapTexture(bmp)
          bmp.recycle()
          id to a
        }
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
        pipAspect = aspect,
        canvasAspect = canvasAspect,
        bgRemoveEnabled = clip.bgRemoveEnabled,
        bgRemoveMode = clip.bgRemoveMode.shaderModeIndex,
        bgRemoveThreshold = clip.bgRemoveThreshold,
        bgRemoveFeather = clip.bgRemoveFeather,
      )
      return reusableVideoTexId
    }
  }

  private fun drawExportTextElement(
    width: Int,
    height: Int,
    el: TextElement,
    timeMs: Long,
    textRenderer: TextOverlayRenderer,
    shaderEngine: GlShaderEngine,
    reusableTextTexId: Int,
  ): Int {
    val bmp = textRenderer.renderSingleText(width, height, el, timeMs) ?: return reusableTextTexId
    val texId = shaderEngine.uploadBitmapTexture(bmp, reusableTextTexId)
    val glowCol = el.glowColorAt(timeMs)
    val pulseMul = el.pulseMultiplierAt(timeMs)
    shaderEngine.drawTextGlowGodrays(
      textureId = texId,
      width = width,
      height = height,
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
    return texId
  }

  private fun computeEnv(localMs: Long, remMs: Long, fadeInMs: Long, fadeOutMs: Long): Float {
    val inA = if (fadeInMs > 0L) (localMs.toFloat() / fadeInMs).coerceIn(0f, 1f) else 1f
    val outA = if (fadeOutMs > 0L) (remMs.toFloat() / fadeOutMs).coerceIn(0f, 1f) else 1f
    return minOf(inA, outA)
  }

  private fun drainEncoder(
    codec: MediaCodec,
    bufferInfo: MediaCodec.BufferInfo,
    endOfStream: Boolean,
    onFormatChanged: (MediaFormat) -> Unit,
  ): List<Pair<ByteBuffer, MediaCodec.BufferInfo>>? {
    val out = mutableListOf<Pair<ByteBuffer, MediaCodec.BufferInfo>>()
    while (true) {
      val idx = codec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000 else 0)
      if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) {
        if (!endOfStream) break
      } else if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
        onFormatChanged(codec.outputFormat)
      } else if (idx >= 0) {
        val buf = codec.getOutputBuffer(idx)
        if (buf != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
          val copy = ByteBuffer.allocateDirect(bufferInfo.size)
          buf.position(bufferInfo.offset)
          buf.limit(bufferInfo.offset + bufferInfo.size)
          copy.put(buf)
          copy.flip()
          val copyInfo = MediaCodec.BufferInfo().apply {
            set(0, bufferInfo.size, bufferInfo.presentationTimeUs, bufferInfo.flags)
          }
          out.add(copy to copyInfo)
        }
        codec.releaseOutputBuffer(idx, false)
        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
      }
    }
    return out.ifEmpty { null }
  }

  private fun muxVideoWithAudio(
    videoFile: File,
    clips: List<AudioTrackClip>,
    totalDurationMs: Long,
    outputFile: File,
  ) {
    val sampleRate = 44100
    val channels = 2
    val totalSamples = ((totalDurationMs * sampleRate) / 1000L).toInt().coerceAtLeast(sampleRate)
    val mixBuffer = FloatArray(totalSamples * channels)

    for (clip in clips) {
      val pcm = decodeAudioClipToStereo44k(clip, sampleRate) ?: continue
      val startSample = ((clip.startTimeMs * sampleRate) / 1000L).toInt()
      val clipSampleCount = ((clip.durationMs * sampleRate) / 1000L).toInt()
      val maxCopy = min(clipSampleCount, pcm.size / channels)
      for (s in 0 until maxCopy) {
        val dstSample = startSample + s
        if (dstSample !in 0 until totalSamples) continue
        val localMs = (s * 1000L) / sampleRate
        val remMs = clip.durationMs - localMs
        val env = computeEnv(localMs, remMs, clip.fadeInMs, clip.fadeOutMs) * clip.volume
        mixBuffer[dstSample * 2] += pcm[s * 2] * env
        mixBuffer[dstSample * 2 + 1] += pcm[s * 2 + 1] * env
      }
    }

    val videoExtractor = MediaExtractor()
    var encoder: MediaCodec? = null
    var finalMuxer: MediaMuxer? = null

    try {
      videoExtractor.setDataSource(videoFile.absolutePath)
      var srcVideoTrack = -1
      var srcVideoFormat: MediaFormat? = null
      for (i in 0 until videoExtractor.trackCount) {
        val f = videoExtractor.getTrackFormat(i)
        if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
          srcVideoTrack = i
          srcVideoFormat = f
          break
        }
      }
      if (srcVideoTrack < 0 || srcVideoFormat == null) {
        videoFile.copyTo(outputFile, overwrite = true)
        return
      }
      videoExtractor.selectTrack(srcVideoTrack)

      val encoderFormat =
        MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
          setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
          setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
          setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
      encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
      encoder.configure(encoderFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      encoder.start()

      finalMuxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      var outVideoTrack = -1
      var outAudioTrack = -1
      var muxerStarted = false
      val pendingAudio = mutableListOf<Pair<ByteBuffer, MediaCodec.BufferInfo>>()

      val info = MediaCodec.BufferInfo()
      var sampleCursor = 0
      var inputDone = false
      var outputDone = false
      val frameSamples = 1024

      while (!outputDone) {
        if (!inputDone) {
          val inIdx = encoder.dequeueInputBuffer(10_000)
          if (inIdx >= 0) {
            val inBuf = encoder.getInputBuffer(inIdx)
            if (sampleCursor >= totalSamples) {
              encoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
              inputDone = true
            } else if (inBuf != null) {
              inBuf.clear()
              inBuf.order(ByteOrder.LITTLE_ENDIAN)
              val count = min(frameSamples, totalSamples - sampleCursor)
              for (i in 0 until count * channels) {
                val clamped = mixBuffer[sampleCursor * channels + i].coerceIn(-1f, 1f)
                inBuf.putShort((clamped * 32767f).toInt().toShort())
              }
              val ptsUs = (sampleCursor * 1_000_000L) / sampleRate
              encoder.queueInputBuffer(inIdx, 0, count * channels * 2, ptsUs, 0)
              sampleCursor += count
            }
          }
        }
        val outIdx = encoder.dequeueOutputBuffer(info, 10_000)
        if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          if (!muxerStarted) {
            outVideoTrack = finalMuxer.addTrack(srcVideoFormat)
            outAudioTrack = finalMuxer.addTrack(encoder.outputFormat)
            finalMuxer.start()
            muxerStarted = true
            pendingAudio.forEach { (b, bi) -> finalMuxer.writeSampleData(outAudioTrack, b, bi) }
            pendingAudio.clear()
          }
        } else if (outIdx >= 0) {
          val outBuf = encoder.getOutputBuffer(outIdx)
          if (outBuf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
            val copy = ByteBuffer.allocateDirect(info.size)
            outBuf.position(info.offset)
            outBuf.limit(info.offset + info.size)
            copy.put(outBuf)
            copy.flip()
            val copyInfo = MediaCodec.BufferInfo().apply {
              set(0, info.size, info.presentationTimeUs, info.flags)
            }
            if (muxerStarted) {
              finalMuxer.writeSampleData(outAudioTrack, copy, copyInfo)
            } else {
              pendingAudio.add(copy to copyInfo)
            }
          }
          encoder.releaseOutputBuffer(outIdx, false)
          if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
        }
      }

      if (muxerStarted) {
        val videoBuf = ByteBuffer.allocateDirect(1024 * 1024)
        val videoInfo = MediaCodec.BufferInfo()
        while (true) {
          val size = videoExtractor.readSampleData(videoBuf, 0)
          if (size < 0) break
          videoInfo.offset = 0
          videoInfo.size = size
          videoInfo.presentationTimeUs = videoExtractor.sampleTime
          @Suppress("DEPRECATION")
          videoInfo.flags = videoExtractor.sampleFlags
          finalMuxer.writeSampleData(outVideoTrack, videoBuf, videoInfo)
          videoExtractor.advance()
        }
      }
      runCatching { finalMuxer.stop() }
    } finally {
      runCatching { encoder?.stop() }
      runCatching { encoder?.release() }
      runCatching { videoExtractor.release() }
      runCatching { finalMuxer?.release() }
    }
  }

  private fun decodeAudioClipToStereo44k(clip: AudioTrackClip, targetRate: Int): FloatArray? {
    val extractor = MediaExtractor()
    var decoder: MediaCodec? = null
    return try {
      extractor.setDataSource(clip.localPath)
      var trackIdx = -1
      var fmt: MediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val f = extractor.getTrackFormat(i)
        if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
          trackIdx = i
          fmt = f
          break
        }
      }
      if (trackIdx < 0 || fmt == null) return null
      extractor.selectTrack(trackIdx)
      if (clip.trimStartMs > 0L) {
        extractor.seekTo(clip.trimStartMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
      }
      val mime = fmt.getString(MediaFormat.KEY_MIME) ?: return null
      val srcRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
      val srcChannels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

      decoder = MediaCodec.createDecoderByType(mime)
      decoder.configure(fmt, null, null, 0)
      decoder.start()

      val maxOutSamples = ((clip.durationMs * targetRate) / 1000L).toInt() + targetRate
      val collected = ArrayList<Float>(maxOutSamples * 2)
      val info = MediaCodec.BufferInfo()
      var inputDone = false
      var outputDone = false
      val ratio = srcRate.toDouble() / targetRate.toDouble()
      var srcFrameCursor = 0.0

      while (!outputDone && collected.size < maxOutSamples * 2) {
        if (!inputDone) {
          val inIdx = decoder.dequeueInputBuffer(5000)
          if (inIdx >= 0) {
            val buf = decoder.getInputBuffer(inIdx)
            val sz = if (buf != null) extractor.readSampleData(buf, 0) else -1
            if (sz < 0) {
              decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
              inputDone = true
            } else {
              decoder.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
              extractor.advance()
            }
          }
        }
        val outIdx = decoder.dequeueOutputBuffer(info, 5000)
        if (outIdx >= 0) {
          val outBuf = decoder.getOutputBuffer(outIdx)
          if (outBuf != null && info.size > 0 && info.presentationTimeUs >= clip.trimStartMs * 1000L) {
            outBuf.order(ByteOrder.LITTLE_ENDIAN)
            val shorts = outBuf.asShortBuffer()
            val frames = shorts.remaining() / srcChannels
            var pos = srcFrameCursor - kotlin.math.floor(srcFrameCursor)
            while (pos < frames && collected.size < maxOutSamples * 2) {
              val fIdx = pos.toInt().coerceIn(0, frames - 1)
              val l = shorts.get(fIdx * srcChannels) / 32768f
              val r = if (srcChannels > 1) shorts.get(fIdx * srcChannels + 1) / 32768f else l
              collected.add(l)
              collected.add(r)
              pos += ratio
            }
            srcFrameCursor = pos - frames
          }
          decoder.releaseOutputBuffer(outIdx, false)
          if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
        }
      }
      collected.toFloatArray()
    } catch (_: Exception) {
      null
    } finally {
      runCatching { decoder?.stop() }
      runCatching { decoder?.release() }
      runCatching { extractor.release() }
    }
  }

  private fun saveMp4ToGallery(sourceFile: File, fileName: String): Uri? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val values =
        ContentValues().apply {
          put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
          put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
          put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/PrismCut")
          put(MediaStore.Video.Media.IS_PENDING, 1)
        }
      val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
      if (uri != null) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
          sourceFile.inputStream().use { inp -> inp.copyTo(out) }
        }
        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
      }
      uri
    } else {
      val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
      val outFile = File(dir, fileName)
      sourceFile.copyTo(outFile, overwrite = true)
      MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("video/mp4"), null)
      Uri.fromFile(outFile)
    }
  }
}

private class ExportEglHelper(surface: Surface) {
  private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
  private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
  private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

  init {
    eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    val version = IntArray(2)
    EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

    val attribList =
      intArrayOf(
        EGL14.EGL_RED_SIZE, 8,
        EGL14.EGL_GREEN_SIZE, 8,
        EGL14.EGL_BLUE_SIZE, 8,
        EGL14.EGL_ALPHA_SIZE, 8,
        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
        0x3142, 1, // EGL_RECORDABLE_ANDROID
        EGL14.EGL_NONE,
      )
    val configs = arrayOfNulls<EGLConfig>(1)
    val numConfigs = IntArray(1)
    EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)
    val cfg = configs[0] ?: error("No EGLConfig found for encoder surface")

    eglContext =
      EGL14.eglCreateContext(
        eglDisplay,
        cfg,
        EGL14.EGL_NO_CONTEXT,
        intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE),
        0,
      )
    if (eglContext == EGL14.EGL_NO_CONTEXT) {
      eglContext =
        EGL14.eglCreateContext(
          eglDisplay,
          cfg,
          EGL14.EGL_NO_CONTEXT,
          intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
          0,
        )
    }
    eglSurface =
      EGL14.eglCreateWindowSurface(
        eglDisplay,
        cfg,
        surface,
        intArrayOf(EGL14.EGL_NONE),
        0,
      )
  }

  fun makeCurrent() {
    EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
  }

  fun setPresentationTime(nsecs: Long) {
    EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, nsecs)
  }

  fun swapBuffers() {
    EGL14.eglSwapBuffers(eglDisplay, eglSurface)
  }

  fun release() {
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
