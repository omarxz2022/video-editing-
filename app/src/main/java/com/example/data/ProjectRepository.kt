package com.example.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.AspectRatioPreset
import com.example.model.AudioTrackClip
import com.example.model.IntervalApplyMode
import com.example.model.IntervalEasing
import com.example.model.MediaClip
import com.example.model.ParamInterval
import com.example.model.PipBgRemoveMode
import com.example.model.PipClip
import com.example.model.ShaderEventBlock
import com.example.model.TextElement
import com.example.model.VideoProject
import java.io.File
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class ProjectRepository(private val context: Context) {

  private val projectsDir: File
    get() = File(context.filesDir, "projects").apply { mkdirs() }

  private val mediaDir: File
    get() = File(context.filesDir, "media").apply { mkdirs() }

  suspend fun loadAllProjects(): List<VideoProject> =
    withContext(Dispatchers.IO) {
      projectsDir
        .listFiles { file -> file.extension == "json" }
        ?.mapNotNull { file -> runCatching { fromJson(file.readText()) }.getOrNull() }
        ?.sortedByDescending { it.updatedAtMs } ?: emptyList()
    }

  suspend fun saveProject(project: VideoProject) =
    withContext(Dispatchers.IO) {
      val file = File(projectsDir, "${project.id}.json")
      file.writeText(toJson(project.copy(updatedAtMs = System.currentTimeMillis())))
    }

  suspend fun deleteProject(projectId: String) =
    withContext(Dispatchers.IO) {
      File(projectsDir, "$projectId.json").delete()
    }

  suspend fun importMediaToOfflineStorage(
    uri: Uri,
    forceAudio: Boolean = false,
  ): ImportedMediaInfo =
    withContext(Dispatchers.IO) {
      val displayName = resolveDisplayName(uri) ?: "media_${System.currentTimeMillis()}"
      val mimeType = context.contentResolver.getType(uri).orEmpty()
      val ext =
        displayName.substringAfterLast('.', "").takeIf { it.isNotBlank() }
          ?: when {
            forceAudio || mimeType.startsWith("audio") -> "m4a"
            mimeType.startsWith("video") -> "mp4"
            else -> "jpg"
          }
      val targetFile = File(mediaDir, "${UUID.randomUUID()}.$ext")
      context.contentResolver.openInputStream(uri)?.use { input ->
        targetFile.outputStream().use { output -> input.copyTo(output) }
      } ?: error("Cannot read selected file")

      val isVideo = !forceAudio && (mimeType.startsWith("video") || ext.lowercase() in setOf("mp4", "mov", "mkv", "webm", "3gp"))
      val isAudio = forceAudio || mimeType.startsWith("audio") || ext.lowercase() in setOf("mp3", "wav", "aac", "m4a", "ogg", "flac")

      val durationMs =
        if (isVideo || isAudio) {
          readMediaDurationMs(targetFile.absolutePath).coerceAtLeast(1000L)
        } else {
          4000L
        }

      val waveform =
        if (isAudio) {
          extractWaveform(targetFile.absolutePath, bars = 80)
        } else {
          emptyList()
        }

      ImportedMediaInfo(
        name = displayName,
        localPath = targetFile.absolutePath,
        isVideo = isVideo,
        isAudio = isAudio,
        durationMs = durationMs,
        waveform = waveform,
      )
    }

  private fun resolveDisplayName(uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) return cursor.getString(idx)
      }
    }
    return uri.lastPathSegment
  }

  private fun readMediaDurationMs(path: String): Long {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(path)
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 4000L
    } catch (_: Exception) {
      4000L
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun extractWaveform(path: String, bars: Int): List<Float> {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    return try {
      extractor.setDataSource(path)
      var audioTrackIndex = -1
      var format: MediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val f = extractor.getTrackFormat(i)
        if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
          audioTrackIndex = i
          format = f
          break
        }
      }
      if (audioTrackIndex < 0 || format == null) return List(bars) { 0.45f }
      extractor.selectTrack(audioTrackIndex)
      val mime = format.getString(MediaFormat.KEY_MIME) ?: return List(bars) { 0.45f }
      codec = MediaCodec.createDecoderByType(mime)
      codec.configure(format, null, null, 0)
      codec.start()

      val durationUs =
        if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 8_000_000L
      val stepUs = (durationUs / bars).coerceAtLeast(50_000L)
      val peaks = MutableList(bars) { 0.12f }
      val info = MediaCodec.BufferInfo()
      var inputDone = false
      var outputDone = false
      var samplesChecked = 0

      while (!outputDone && samplesChecked < bars * 3) {
        if (!inputDone) {
          val inIdx = codec.dequeueInputBuffer(5000)
          if (inIdx >= 0) {
            val buf = codec.getInputBuffer(inIdx)
            val size = if (buf != null) extractor.readSampleData(buf, 0) else -1
            if (size < 0) {
              codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
              inputDone = true
            } else {
              val pts = extractor.sampleTime
              codec.queueInputBuffer(inIdx, 0, size, pts, 0)
              val nextTarget = ((pts / stepUs) + 1) * stepUs
              extractor.seekTo(nextTarget, MediaExtractor.SEEK_TO_NEXT_SYNC)
              if (extractor.sampleTime <= pts) {
                extractor.advance()
              }
            }
          }
        }
        val outIdx = codec.dequeueOutputBuffer(info, 5000)
        if (outIdx >= 0) {
          val outBuf = codec.getOutputBuffer(outIdx)
          if (outBuf != null && info.size > 0) {
            outBuf.order(ByteOrder.LITTLE_ENDIAN)
            val shortBuf = outBuf.asShortBuffer()
            var maxAmp = 0
            val count = min(shortBuf.remaining(), 512)
            for (i in 0 until count) {
              val v = abs(shortBuf.get(i).toInt())
              if (v > maxAmp) maxAmp = v
            }
            val barIdx = ((info.presentationTimeUs.toDouble() / durationUs.coerceAtLeast(1L)) * bars)
              .toInt()
              .coerceIn(0, bars - 1)
            peaks[barIdx] = maxOf(peaks[barIdx], (maxAmp / 32768f).coerceIn(0.08f, 1f))
            samplesChecked++
          }
          codec.releaseOutputBuffer(outIdx, false)
          if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            outputDone = true
          }
        } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
          break
        }
      }
      peaks
    } catch (_: Exception) {
      List(bars) { idx -> 0.25f + 0.55f * abs(kotlin.math.sin(idx * 0.45f)) }
    } finally {
      runCatching { codec?.stop() }
      runCatching { codec?.release() }
      runCatching { extractor.release() }
    }
  }

  private fun toJson(p: VideoProject): String {
    val root = JSONObject()
    root.put("id", p.id)
    root.put("name", p.name)
    root.put("createdAtMs", p.createdAtMs)
    root.put("updatedAtMs", p.updatedAtMs)
    root.put("aspectRatio", p.aspectRatio.name)
    root.put("fps", p.fps)
    root.put("backgroundColorArgb", p.backgroundColorArgb)
    root.put("bgAffectedByEffects", p.bgAffectedByEffects)
    p.bgAllowedEffectIds?.let { ids -> root.put("bgAllowedEffectIds", JSONArray(ids.toList())) }
    root.put("minCanvasDurationMs", p.minCanvasDurationMs)

    root.put(
      "mainClips",
      JSONArray().apply {
        p.mainClips.forEach { c ->
          put(
            JSONObject().apply {
              put("id", c.id)
              put("name", c.name)
              put("localPath", c.localPath)
              put("isVideo", c.isVideo)
              put("startTimeMs", c.startTimeMs)
              put("durationMs", c.durationMs)
              put("trimStartMs", c.trimStartMs)
              put("sourceDurationMs", c.sourceDurationMs)
              put("scale", c.scale.toDouble())
              put("offsetX", c.offsetX.toDouble())
              put("offsetY", c.offsetY.toDouble())
              put("volume", c.volume.toDouble())
              put("fadeInMs", c.fadeInMs)
              put("fadeOutMs", c.fadeOutMs)
              put("affectedByEffects", c.affectedByEffects)
              c.allowedEffectIds?.let { ids -> put("allowedEffectIds", JSONArray(ids.toList())) }
            },
          )
        }
      },
    )

    root.put(
      "pipClips",
      JSONArray().apply {
        p.pipClips.forEach { c ->
          put(
            JSONObject().apply {
              put("id", c.id)
              put("name", c.name)
              put("localPath", c.localPath)
              put("isVideo", c.isVideo)
              put("startTimeMs", c.startTimeMs)
              put("durationMs", c.durationMs)
              put("trimStartMs", c.trimStartMs)
              put("sourceDurationMs", c.sourceDurationMs)
              put("posX", c.posX.toDouble())
              put("posY", c.posY.toDouble())
              put("scale", c.scale.toDouble())
              put("rotationDeg", c.rotationDeg.toDouble())
              put("opacity", c.opacity.toDouble())
              put("cornerRadius", c.cornerRadius.toDouble())
              put("borderWidth", c.borderWidth.toDouble())
              put("borderColorArgb", c.borderColorArgb)
              put("fadeInMs", c.fadeInMs)
              put("fadeOutMs", c.fadeOutMs)
              put("affectedByEffects", c.affectedByEffects)
              c.allowedEffectIds?.let { ids -> put("allowedEffectIds", JSONArray(ids.toList())) }
              put("bgRemoveEnabled", c.bgRemoveEnabled)
              put("bgRemoveMode", c.bgRemoveMode.name)
              put("bgRemoveThreshold", c.bgRemoveThreshold.toDouble())
              put("bgRemoveFeather", c.bgRemoveFeather.toDouble())
            },
          )
        }
      },
    )

    root.put(
      "textElements",
      JSONArray().apply {
        p.textElements.forEach { t ->
          put(
            JSONObject().apply {
              put("id", t.id)
              put("text", t.text)
              put("startTimeMs", t.startTimeMs)
              put("durationMs", t.durationMs)
              put("fontId", t.fontId)
              put("fontSizeSp", t.fontSizeSp.toDouble())
              put("textColorArgb", t.textColorArgb)
              put("glowEnabled", t.glowEnabled)
              put("glowColorArgb", t.glowColorArgb)
              put("glowRadius", t.glowRadius.toDouble())
              put("glowIntensity", t.glowIntensity.toDouble())
              put("outlineEnabled", t.outlineEnabled)
              put("outlineColorArgb", t.outlineColorArgb)
              put("outlineWidth", t.outlineWidth.toDouble())
              put("posX", t.posX.toDouble())
              put("posY", t.posY.toDouble())
              put("rotationDeg", t.rotationDeg.toDouble())
              put("fadeInMs", t.fadeInMs)
              put("fadeOutMs", t.fadeOutMs)
              put("pulseGlow", t.pulseGlow)
              put("pulseSpeed", t.pulseSpeed.toDouble())
              put("affectedByEffects", t.affectedByEffects)
              t.allowedEffectIds?.let { ids -> put("allowedEffectIds", JSONArray(ids.toList())) }
              put("colorIntervalEnabled", t.colorIntervalEnabled)
              put("endTextColorArgb", t.endTextColorArgb)
              put("endGlowColorArgb", t.endGlowColorArgb)
              put("glowGodraysEnabled", t.glowGodraysEnabled)
              put("glowGodraysIntensity", t.glowGodraysIntensity.toDouble())
              put("glowGodraysLength", t.glowGodraysLength.toDouble())
              put("glowGodraysDecay", t.glowGodraysDecay.toDouble())
            },
          )
        }
      },
    )

    root.put(
      "shaderEvents",
      JSONArray().apply {
        p.shaderEvents.forEach { s ->
          put(
            JSONObject().apply {
              put("id", s.id)
              put("shaderId", s.shaderId)
              put("trackRow", s.trackRow)
              put("startTimeMs", s.startTimeMs)
              put("durationMs", s.durationMs)
              put("fadeInMs", s.fadeInMs)
              put("fadeOutMs", s.fadeOutMs)
              put(
                "params",
                JSONObject().apply { s.params.forEach { (k, v) -> put(k, v.toDouble()) } },
              )
              put("intervalEnabled", s.intervalEnabled)
              put("intervalStart", s.intervalStart.toDouble())
              put("intervalEnd", s.intervalEnd.toDouble())
              put("intervalEasing", s.intervalEasing.name)
              put("intervalMode", s.intervalMode.name)
              if (s.paramIntervals.isNotEmpty()) {
                put(
                  "paramIntervals",
                  JSONObject().apply {
                    s.paramIntervals.forEach { (key, pi) ->
                      put(
                        key,
                        JSONObject().apply {
                          put("enabled", pi.enabled)
                          put("start", pi.start.toDouble())
                          put("end", pi.end.toDouble())
                        },
                      )
                    }
                  },
                )
              }
            },
          )
        }
      },
    )

    root.put(
      "audioClips",
      JSONArray().apply {
        p.audioClips.forEach { a ->
          put(
            JSONObject().apply {
              put("id", a.id)
              put("name", a.name)
              put("localPath", a.localPath)
              put("startTimeMs", a.startTimeMs)
              put("durationMs", a.durationMs)
              put("trimStartMs", a.trimStartMs)
              put("sourceDurationMs", a.sourceDurationMs)
              put("volume", a.volume.toDouble())
              put("fadeInMs", a.fadeInMs)
              put("fadeOutMs", a.fadeOutMs)
              put("waveform", JSONArray().apply { a.waveform.forEach { put(it.toDouble()) } })
            },
          )
        }
      },
    )
    return root.toString()
  }

  private fun fromJson(raw: String): VideoProject {
    val root = JSONObject(raw)
    val mainArr = root.optJSONArray("mainClips") ?: JSONArray()
    val mainClips =
      (0 until mainArr.length()).map { i ->
        val o = mainArr.getJSONObject(i)
        MediaClip(
          id = o.getString("id"),
          name = o.getString("name"),
          localPath = o.getString("localPath"),
          isVideo = o.getBoolean("isVideo"),
          startTimeMs = o.getLong("startTimeMs"),
          durationMs = o.getLong("durationMs"),
          trimStartMs = o.optLong("trimStartMs", 0L),
          sourceDurationMs = o.optLong("sourceDurationMs", 4000L),
          scale = o.optDouble("scale", 1.0).toFloat(),
          offsetX = o.optDouble("offsetX", 0.0).toFloat(),
          offsetY = o.optDouble("offsetY", 0.0).toFloat(),
          volume = o.optDouble("volume", 1.0).toFloat(),
          fadeInMs = o.optLong("fadeInMs", 0L),
          fadeOutMs = o.optLong("fadeOutMs", 0L),
          affectedByEffects = o.optBoolean("affectedByEffects", true),
          allowedEffectIds = readOptionalStringSet(o, "allowedEffectIds"),
        )
      }

    val pipArr = root.optJSONArray("pipClips") ?: JSONArray()
    val pipClips =
      (0 until pipArr.length()).map { i ->
        val o = pipArr.getJSONObject(i)
        val bgModeName = o.optString("bgRemoveMode", PipBgRemoveMode.AUTO.name)
        val bgMode = runCatching { PipBgRemoveMode.valueOf(bgModeName) }.getOrDefault(PipBgRemoveMode.AUTO)
        PipClip(
          id = o.getString("id"),
          name = o.getString("name"),
          localPath = o.getString("localPath"),
          isVideo = o.getBoolean("isVideo"),
          startTimeMs = o.getLong("startTimeMs"),
          durationMs = o.getLong("durationMs"),
          trimStartMs = o.optLong("trimStartMs", 0L),
          sourceDurationMs = o.optLong("sourceDurationMs", 3500L),
          posX = o.optDouble("posX", 0.74).toFloat(),
          posY = o.optDouble("posY", 0.24).toFloat(),
          scale = o.optDouble("scale", 0.34).toFloat(),
          rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
          opacity = o.optDouble("opacity", 1.0).toFloat(),
          cornerRadius = o.optDouble("cornerRadius", 0.08).toFloat(),
          borderWidth = o.optDouble("borderWidth", 2.0).toFloat(),
          borderColorArgb = o.optLong("borderColorArgb", 0xFF00E5FF),
          fadeInMs = o.optLong("fadeInMs", 200L),
          fadeOutMs = o.optLong("fadeOutMs", 200L),
          affectedByEffects = o.optBoolean("affectedByEffects", true),
          allowedEffectIds = readOptionalStringSet(o, "allowedEffectIds"),
          bgRemoveEnabled = o.optBoolean("bgRemoveEnabled", false),
          bgRemoveMode = bgMode,
          bgRemoveThreshold = o.optDouble("bgRemoveThreshold", 0.28).toFloat(),
          bgRemoveFeather = o.optDouble("bgRemoveFeather", 0.10).toFloat(),
        )
      }

    val textArr = root.optJSONArray("textElements") ?: JSONArray()
    val textElements =
      (0 until textArr.length()).map { i ->
        val o = textArr.getJSONObject(i)
        TextElement(
          id = o.getString("id"),
          text = o.getString("text"),
          startTimeMs = o.getLong("startTimeMs"),
          durationMs = o.getLong("durationMs"),
          fontId = o.optString("fontId", "scheherazade_new"),
          fontSizeSp = o.optDouble("fontSizeSp", 54.0).toFloat(),
          textColorArgb = o.optLong("textColorArgb", 0xFFFF2222),
          glowEnabled = o.optBoolean("glowEnabled", true),
          glowColorArgb = o.optLong("glowColorArgb", 0xFFFF2222),
          glowRadius = o.optDouble("glowRadius", 24.0).toFloat(),
          glowIntensity = o.optDouble("glowIntensity", 1.5).toFloat(),
          outlineEnabled = o.optBoolean("outlineEnabled", false),
          outlineColorArgb = o.optLong("outlineColorArgb", 0xFF000000),
          outlineWidth = o.optDouble("outlineWidth", 4.0).toFloat(),
          posX = o.optDouble("posX", 0.5).toFloat(),
          posY = o.optDouble("posY", 0.5).toFloat(),
          rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
          fadeInMs = o.optLong("fadeInMs", 300L),
          fadeOutMs = o.optLong("fadeOutMs", 300L),
          pulseGlow = o.optBoolean("pulseGlow", true),
          pulseSpeed = o.optDouble("pulseSpeed", 1.0).toFloat(),
          affectedByEffects = o.optBoolean("affectedByEffects", true),
          allowedEffectIds = readOptionalStringSet(o, "allowedEffectIds"),
          colorIntervalEnabled = o.optBoolean("colorIntervalEnabled", false),
          endTextColorArgb = o.optLong("endTextColorArgb", 0xFFFFB300),
          endGlowColorArgb = o.optLong("endGlowColorArgb", 0xFFFF5500),
          glowGodraysEnabled = o.optBoolean("glowGodraysEnabled", false),
          glowGodraysIntensity = o.optDouble("glowGodraysIntensity", 1.3).toFloat(),
          glowGodraysLength = o.optDouble("glowGodraysLength", 0.85).toFloat(),
          glowGodraysDecay = o.optDouble("glowGodraysDecay", 0.94).toFloat(),
        )
      }

    val shaderArr = root.optJSONArray("shaderEvents") ?: JSONArray()
    val shaderEvents =
      (0 until shaderArr.length()).map { i ->
        val o = shaderArr.getJSONObject(i)
        val paramsObj = o.optJSONObject("params") ?: JSONObject()
        val paramsMap = buildMap {
          paramsObj.keys().forEach { k -> put(k, paramsObj.getDouble(k).toFloat()) }
        }
        val easingName = o.optString("intervalEasing", IntervalEasing.LINEAR.name)
        val easing = runCatching { IntervalEasing.valueOf(easingName) }.getOrDefault(IntervalEasing.LINEAR)
        val modeName = o.optString("intervalMode", IntervalApplyMode.DIRECT.name)
        val mode = runCatching { IntervalApplyMode.valueOf(modeName) }.getOrDefault(IntervalApplyMode.DIRECT)
        val paramIntervalsObj = o.optJSONObject("paramIntervals")
        val paramIntervalsMap =
          if (paramIntervalsObj == null) {
            emptyMap()
          } else {
            buildMap {
              paramIntervalsObj.keys().forEach { key ->
                val piObj = paramIntervalsObj.optJSONObject(key)
                if (piObj != null) {
                  put(
                    key,
                    ParamInterval(
                      enabled = piObj.optBoolean("enabled", false),
                      start = piObj.optDouble("start", 0.0).toFloat(),
                      end = piObj.optDouble("end", 10.0).toFloat(),
                    ),
                  )
                }
              }
            }
          }
        ShaderEventBlock(
          id = o.getString("id"),
          shaderId = o.getString("shaderId"),
          trackRow = o.optInt("trackRow", 0),
          startTimeMs = o.getLong("startTimeMs"),
          durationMs = o.getLong("durationMs"),
          fadeInMs = o.optLong("fadeInMs", 180L),
          fadeOutMs = o.optLong("fadeOutMs", 180L),
          params = paramsMap,
          intervalEnabled = o.optBoolean("intervalEnabled", false),
          intervalStart = o.optDouble("intervalStart", 0.0).toFloat(),
          intervalEnd = o.optDouble("intervalEnd", 10.0).toFloat(),
          intervalEasing = easing,
          intervalMode = mode,
          paramIntervals = paramIntervalsMap,
        )
      }

    val audioArr = root.optJSONArray("audioClips") ?: JSONArray()
    val audioClips =
      (0 until audioArr.length()).map { i ->
        val o = audioArr.getJSONObject(i)
        val wfArr = o.optJSONArray("waveform") ?: JSONArray()
        val waveform = (0 until wfArr.length()).map { idx -> wfArr.getDouble(idx).toFloat() }
        AudioTrackClip(
          id = o.getString("id"),
          name = o.getString("name"),
          localPath = o.getString("localPath"),
          startTimeMs = o.getLong("startTimeMs"),
          durationMs = o.getLong("durationMs"),
          trimStartMs = o.optLong("trimStartMs", 0L),
          sourceDurationMs = o.optLong("sourceDurationMs", 8000L),
          volume = o.optDouble("volume", 1.0).toFloat(),
          fadeInMs = o.optLong("fadeInMs", 0L),
          fadeOutMs = o.optLong("fadeOutMs", 0L),
          waveform = waveform,
        )
      }

    return VideoProject(
      id = root.getString("id"),
      name = root.getString("name"),
      createdAtMs = root.getLong("createdAtMs"),
      updatedAtMs = root.getLong("updatedAtMs"),
      aspectRatio = AspectRatioPreset.valueOf(root.optString("aspectRatio", AspectRatioPreset.PORTRAIT_9_16.name)),
      fps = root.optInt("fps", 60),
      backgroundColorArgb = root.optLong("backgroundColorArgb", 0xFF000000),
      bgAffectedByEffects = root.optBoolean("bgAffectedByEffects", true),
      bgAllowedEffectIds = readOptionalStringSet(root, "bgAllowedEffectIds"),
      minCanvasDurationMs = root.optLong("minCanvasDurationMs", 10000L),
      mainClips = mainClips,
      pipClips = pipClips,
      textElements = textElements,
      shaderEvents = shaderEvents,
      audioClips = audioClips,
    )
  }

  private fun readOptionalStringSet(obj: JSONObject, key: String): Set<String>? {
    val arr = obj.optJSONArray(key) ?: return null
    return buildSet {
      for (i in 0 until arr.length()) {
        add(arr.getString(i))
      }
    }
  }
}

data class ImportedMediaInfo(
  val name: String,
  val localPath: String,
  val isVideo: Boolean,
  val isAudio: Boolean,
  val durationMs: Long,
  val waveform: List<Float>,
)
