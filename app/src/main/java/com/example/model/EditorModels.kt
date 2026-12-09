package com.example.model

import androidx.annotation.FontRes
import com.example.R
import com.example.shader.ParamType
import com.example.shader.ShaderLibrary
import java.util.UUID

enum class AspectRatioPreset(
  val label: String,
  val widthRatio: Int,
  val heightRatio: Int,
) {
  PORTRAIT_9_16("9:16", 9, 16),
  LANDSCAPE_16_9("16:9", 16, 9),
  SQUARE_1_1("1:1", 1, 1);

  fun dimensionsFor(resolution: ExportResolution): Pair<Int, Int> {
    val shortSide =
      when (resolution) {
        ExportResolution.HD_720P -> 720
        ExportResolution.FHD_1080P -> 1080
      }
    return when (this) {
      PORTRAIT_9_16 -> shortSide to (shortSide * 16 / 9)
      LANDSCAPE_16_9 -> (shortSide * 16 / 9) to shortSide
      SQUARE_1_1 -> shortSide to shortSide
    }
  }
}

enum class ExportResolution(val label: String, val subtitle: String) {
  HD_720P("HD 720p", "Fast share, crisp mobile quality"),
  FHD_1080P("FHD 1080p", "Maximum sharpness & detail"),
}

enum class FontLanguage(val label: String) {
  ARABIC("Arabic"),
  ENGLISH("English"),
}

data class FontOption(
  val id: String,
  val name: String,
  val language: FontLanguage,
  val sampleText: String,
  @FontRes val resId: Int,
)

object AppFonts {
  val all: List<FontOption> =
    listOf(
      FontOption("amiri", "Amiri", FontLanguage.ARABIC, "بِسْمِ اللَّهِ", R.font.amiri),
      FontOption(
        "scheherazade_new",
        "Scheherazade",
        FontLanguage.ARABIC,
        "الضَّالِّينَ",
        R.font.scheherazade_new,
      ),
      FontOption("aref_ruqaa", "Aref Ruqaa", FontLanguage.ARABIC, "حَقُّ الْيَقِينِ", R.font.aref_ruqaa),
      FontOption("reem_kufi", "Reem Kufi", FontLanguage.ARABIC, "فَسَبِّحْ", R.font.reem_kufi),
      FontOption("cairo", "Cairo", FontLanguage.ARABIC, "نُورٌ وَضِيَاء", R.font.cairo),
      FontOption("noto_naskh_arabic", "Noto Naskh", FontLanguage.ARABIC, "تَصْلِيَةُ جَحِيمٍ", R.font.noto_naskh_arabic),
      FontOption("rakkas", "Rakkas", FontLanguage.ARABIC, "عَظِيم", R.font.rakkas),
      FontOption("cinzel", "Cinzel", FontLanguage.ENGLISH, "CINEMATIC", R.font.cinzel),
      FontOption("bebas_neue", "Bebas Neue", FontLanguage.ENGLISH, "PRISM CUT", R.font.bebas_neue),
      FontOption("playfair_display", "Playfair", FontLanguage.ENGLISH, "Elegance", R.font.playfair_display),
      FontOption("orbitron", "Orbitron", FontLanguage.ENGLISH, "GLITCH FX", R.font.orbitron),
      FontOption("space_grotesk", "Space Grotesk", FontLanguage.ENGLISH, "Studio 60", R.font.space_grotesk),
      FontOption("plus_jakarta_sans", "Jakarta Sans", FontLanguage.ENGLISH, "Clean Modern", R.font.plus_jakarta_sans),
      FontOption("jetbrains_mono", "JetBrains Mono", FontLanguage.ENGLISH, "00:01:24", R.font.jetbrains_mono),
    )

  private val byId = all.associateBy { it.id }

  fun get(id: String): FontOption = byId[id] ?: all.first()
}

data class MediaClip(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val localPath: String,
  val isVideo: Boolean,
  val startTimeMs: Long = 0L,
  val durationMs: Long = 4000L,
  val trimStartMs: Long = 0L,
  val sourceDurationMs: Long = 4000L,
  val scale: Float = 1f,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val volume: Float = 1f,
  val fadeInMs: Long = 0L,
  val fadeOutMs: Long = 0L,
  val affectedByEffects: Boolean = true,
  val allowedEffectIds: Set<String>? = null,
) {
  val endTimeMs: Long
    get() = startTimeMs + durationMs

  fun isAffectedBy(shaderEventId: String): Boolean =
    isLayerAffectedByShader(affectedByEffects, allowedEffectIds, shaderEventId)
}

enum class PipBgRemoveMode(val label: String, val shaderModeIndex: Float) {
  AUTO("Auto Edge", 0f),
  DARK("Black BG", 1f),
  LIGHT("White BG", 2f),
  CHROMA_GREEN("Green Screen", 3f),
}

data class PipClip(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val localPath: String,
  val isVideo: Boolean,
  val startTimeMs: Long = 0L,
  val durationMs: Long = 3500L,
  val trimStartMs: Long = 0L,
  val sourceDurationMs: Long = 3500L,
  val posX: Float = 0.74f,
  val posY: Float = 0.24f,
  val scale: Float = 0.34f,
  val rotationDeg: Float = 0f,
  val opacity: Float = 1f,
  val cornerRadius: Float = 0.08f,
  val borderWidth: Float = 2f,
  val borderColorArgb: Long = 0xFF00E5FF,
  val fadeInMs: Long = 200L,
  val fadeOutMs: Long = 200L,
  val affectedByEffects: Boolean = true,
  val allowedEffectIds: Set<String>? = null,
  val bgRemoveEnabled: Boolean = false,
  val bgRemoveMode: PipBgRemoveMode = PipBgRemoveMode.AUTO,
  val bgRemoveThreshold: Float = 0.28f,
  val bgRemoveFeather: Float = 0.10f,
) {
  val endTimeMs: Long
    get() = startTimeMs + durationMs

  fun isAffectedBy(shaderEventId: String): Boolean =
    isLayerAffectedByShader(affectedByEffects, allowedEffectIds, shaderEventId)
}

data class TextElement(
  val id: String = UUID.randomUUID().toString(),
  val text: String = "فَسَبِّحْ بِاسْمِ رَبِّكَ",
  val startTimeMs: Long = 0L,
  val durationMs: Long = 3000L,
  val fontId: String = "scheherazade_new",
  val fontSizeSp: Float = 54f,
  val textColorArgb: Long = 0xFFFF2222,
  val glowEnabled: Boolean = true,
  val glowColorArgb: Long = 0xFFFF2222,
  val glowRadius: Float = 24f,
  val glowIntensity: Float = 1.5f,
  val outlineEnabled: Boolean = false,
  val outlineColorArgb: Long = 0xFF000000,
  val outlineWidth: Float = 4f,
  val posX: Float = 0.5f,
  val posY: Float = 0.5f,
  val rotationDeg: Float = 0f,
  val fadeInMs: Long = 300L,
  val fadeOutMs: Long = 300L,
  val pulseGlow: Boolean = true,
  val pulseSpeed: Float = 1.0f,
  val affectedByEffects: Boolean = true,
  val allowedEffectIds: Set<String>? = null,
  val colorIntervalEnabled: Boolean = false,
  val endTextColorArgb: Long = 0xFFFFB300,
  val endGlowColorArgb: Long = 0xFFFF5500,
  val glowGodraysEnabled: Boolean = false,
  val glowGodraysIntensity: Float = 1.3f,
  val glowGodraysLength: Float = 0.85f,
  val glowGodraysDecay: Float = 0.94f,
) {
  val endTimeMs: Long
    get() = startTimeMs + durationMs

  fun isAffectedBy(shaderEventId: String): Boolean =
    isLayerAffectedByShader(affectedByEffects, allowedEffectIds, shaderEventId)

  fun colorProgressAt(timeMs: Long): Float {
    val dur = durationMs.coerceAtLeast(1L).toFloat()
    return ((timeMs - startTimeMs).toFloat() / dur).coerceIn(0f, 1f)
  }

  fun textColorAt(timeMs: Long): Int {
    if (!colorIntervalEnabled) return textColorArgb.toInt()
    return lerpArgb(textColorArgb.toInt(), endTextColorArgb.toInt(), colorProgressAt(timeMs))
  }

  fun glowColorAt(timeMs: Long): Int {
    if (!colorIntervalEnabled) return glowColorArgb.toInt()
    return lerpArgb(glowColorArgb.toInt(), endGlowColorArgb.toInt(), colorProgressAt(timeMs))
  }

  fun pulseMultiplierAt(timeMs: Long): Float {
    if (!pulseGlow) return 1f
    val phase = (timeMs - startTimeMs) * 0.0055f * pulseSpeed.coerceIn(0.2f, 4f)
    return 0.85f + 0.45f * kotlin.math.sin(phase)
  }

  private fun lerpArgb(start: Int, end: Int, t: Float): Int {
    val f = t.coerceIn(0f, 1f)
    val sa = (start ushr 24) and 0xFF
    val sr = (start ushr 16) and 0xFF
    val sg = (start ushr 8) and 0xFF
    val sb = start and 0xFF
    val ea = (end ushr 24) and 0xFF
    val er = (end ushr 16) and 0xFF
    val eg = (end ushr 8) and 0xFF
    val eb = end and 0xFF
    val a = (sa + (ea - sa) * f).toInt().coerceIn(0, 255)
    val r = (sr + (er - sr) * f).toInt().coerceIn(0, 255)
    val g = (sg + (eg - sg) * f).toInt().coerceIn(0, 255)
    val b = (sb + (eb - sb) * f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
  }
}

enum class IntervalEasing(val label: String) {
  LINEAR("Linear"),
  EASE_IN("Ease In"),
  EASE_OUT("Ease Out"),
  EASE_IN_OUT("Ease In-Out"),
  PULSE("0→End→0");

  fun transform(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return when (this) {
      LINEAR -> x
      EASE_IN -> x * x
      EASE_OUT -> 1f - (1f - x) * (1f - x)
      EASE_IN_OUT -> if (x < 0.5f) 2f * x * x else 1f - (-2f * x + 2f).let { it * it } / 2f
      PULSE -> kotlin.math.sin(x * Math.PI).toFloat()
    }
  }
}

enum class IntervalApplyMode(val label: String) {
  DIRECT("Direct (From → To)"),
  MULTIPLY("Multiply (× Sliders)"),
}

data class ParamInterval(
  val enabled: Boolean = false,
  val start: Float = 0f,
  val end: Float = 10f,
)

data class ShaderEventBlock(
  val id: String = UUID.randomUUID().toString(),
  val shaderId: String,
  val trackRow: Int = 0,
  val startTimeMs: Long = 0L,
  val durationMs: Long = 2500L,
  val fadeInMs: Long = 180L,
  val fadeOutMs: Long = 180L,
  val params: Map<String, Float> = ShaderLibrary.get(shaderId).defaultParamMap(),
  val intervalEnabled: Boolean = false,
  val intervalStart: Float = 0f,
  val intervalEnd: Float = 10f,
  val intervalEasing: IntervalEasing = IntervalEasing.LINEAR,
  val intervalMode: IntervalApplyMode = IntervalApplyMode.DIRECT,
  val paramIntervals: Map<String, ParamInterval> = emptyMap(),
) {
  val endTimeMs: Long
    get() = startTimeMs + durationMs

  fun hasAnyIntervalEnabled(): Boolean =
    intervalEnabled || paramIntervals.values.any { it.enabled }

  fun envelopeAt(timeMs: Long): Float {
    if (timeMs < startTimeMs || timeMs > endTimeMs) return 0f
    val local = timeMs - startTimeMs
    val inGain = if (fadeInMs > 0L) (local.toFloat() / fadeInMs).coerceIn(0f, 1f) else 1f
    val remaining = endTimeMs - timeMs
    val outGain = if (fadeOutMs > 0L) (remaining.toFloat() / fadeOutMs).coerceIn(0f, 1f) else 1f
    return minOf(inGain, outGain)
  }

  fun intervalProgressAt(timeMs: Long): Float {
    val dur = durationMs.coerceAtLeast(1L).toFloat()
    val raw = ((timeMs - startTimeMs).toFloat() / dur).coerceIn(0f, 1f)
    return intervalEasing.transform(raw)
  }

  fun currentIntervalValueAt(timeMs: Long): Float {
    val t = intervalProgressAt(timeMs)
    return intervalStart + (intervalEnd - intervalStart) * t
  }

  fun currentParamIntervalValueAt(paramKey: String, timeMs: Long): Float? {
    val pi = paramIntervals[paramKey]
    if (pi != null && pi.enabled) {
      val t = intervalProgressAt(timeMs)
      return pi.start + (pi.end - pi.start) * t
    }
    return null
  }

  fun paramsAt(timeMs: Long): Map<String, Float> {
    if (!hasAnyIntervalEnabled()) return params
    val t = intervalProgressAt(timeMs)
    val globalVal = intervalStart + (intervalEnd - intervalStart) * t
    val spec = ShaderLibrary.get(shaderId)
    return buildMap {
      for (p in spec.params) {
        val baseVal = params[p.key] ?: p.defaultValue
        if (p.type == ParamType.BOOL) {
          put(p.key, baseVal)
        } else {
          val pi = paramIntervals[p.key]
          val resolved =
            when {
              pi != null && pi.enabled -> pi.start + (pi.end - pi.start) * t
              intervalEnabled ->
                when (intervalMode) {
                  IntervalApplyMode.DIRECT -> globalVal
                  IntervalApplyMode.MULTIPLY -> baseVal * globalVal
                }
              else -> baseVal
            }
          put(p.key, resolved)
        }
      }
    }
  }
}

data class AudioTrackClip(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val localPath: String,
  val startTimeMs: Long = 0L,
  val durationMs: Long = 8000L,
  val trimStartMs: Long = 0L,
  val sourceDurationMs: Long = 8000L,
  val volume: Float = 1f,
  val fadeInMs: Long = 0L,
  val fadeOutMs: Long = 0L,
  val waveform: List<Float> = emptyList(),
) {
  val endTimeMs: Long
    get() = startTimeMs + durationMs
}

data class VideoProject(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Untitled Edit",
  val createdAtMs: Long = System.currentTimeMillis(),
  val updatedAtMs: Long = System.currentTimeMillis(),
  val aspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16,
  val fps: Int = 60,
  val backgroundColorArgb: Long = 0xFF000000,
  val bgAffectedByEffects: Boolean = true,
  val bgAllowedEffectIds: Set<String>? = null,
  val minCanvasDurationMs: Long = 10000L,
  val mainClips: List<MediaClip> = emptyList(),
  val pipClips: List<PipClip> = emptyList(),
  val textElements: List<TextElement> = emptyList(),
  val shaderEvents: List<ShaderEventBlock> = emptyList(),
  val audioClips: List<AudioTrackClip> = emptyList(),
) {
  fun isBgAffectedBy(shaderEventId: String): Boolean =
    isLayerAffectedByShader(bgAffectedByEffects, bgAllowedEffectIds, shaderEventId)

  val totalDurationMs: Long
    get() {
      val maxEnd =
        listOfNotNull(
          mainClips.maxOfOrNull { it.endTimeMs },
          pipClips.maxOfOrNull { it.endTimeMs },
          textElements.maxOfOrNull { it.endTimeMs },
          shaderEvents.maxOfOrNull { it.endTimeMs },
          audioClips.maxOfOrNull { it.endTimeMs },
        )
          .maxOrNull() ?: 0L
      return maxOf(maxEnd, if (mainClips.isEmpty()) minCanvasDurationMs else 2000L)
    }
}

fun isLayerAffectedByShader(
  affectedByEffects: Boolean,
  allowedEffectIds: Set<String>?,
  shaderEventId: String,
): Boolean {
  if (!affectedByEffects) return false
  return allowedEffectIds == null || shaderEventId in allowedEffectIds
}

sealed interface CompositionLayer {
  data object Background : CompositionLayer
  data class Main(val clip: MediaClip) : CompositionLayer
  data class Pip(val clip: PipClip) : CompositionLayer
  data class Text(val element: TextElement) : CompositionLayer
}

data class CompositionGroup(
  val layers: List<CompositionLayer>,
  val shaders: List<ShaderEventBlock>,
)

fun buildCompositionPlan(
  project: VideoProject,
  activeMain: MediaClip?,
  activePip: PipClip?,
  activeTexts: List<TextElement>,
  activeShaders: List<ShaderEventBlock>,
): List<CompositionGroup> {
  val entries = buildList {
    add(CompositionLayer.Background to activeShaders.filter { project.isBgAffectedBy(it.id) })
    if (activeMain != null) {
      add(CompositionLayer.Main(activeMain) to activeShaders.filter { activeMain.isAffectedBy(it.id) })
    }
    if (activePip != null) {
      add(CompositionLayer.Pip(activePip) to activeShaders.filter { activePip.isAffectedBy(it.id) })
    }
    activeTexts.forEach { text ->
      add(CompositionLayer.Text(text) to activeShaders.filter { text.isAffectedBy(it.id) })
    }
  }

  val groups = mutableListOf<CompositionGroup>()
  var currentLayers = mutableListOf<CompositionLayer>()
  var currentShaders: List<ShaderEventBlock>? = null
  var currentKey: List<String>? = null

  for ((layer, shaders) in entries) {
    val key = shaders.map { it.id }
    if (currentKey == null || key == currentKey) {
      currentLayers.add(layer)
      currentShaders = shaders
      currentKey = key
    } else {
      groups.add(CompositionGroup(currentLayers, currentShaders.orEmpty()))
      currentLayers = mutableListOf(layer)
      currentShaders = shaders
      currentKey = key
    }
  }
  if (currentLayers.isNotEmpty()) {
    groups.add(CompositionGroup(currentLayers, currentShaders.orEmpty()))
  }
  return groups
}

sealed interface TimelineSelection {
  data object None : TimelineSelection
  data class MainClipSelected(val id: String) : TimelineSelection
  data class PipClipSelected(val id: String) : TimelineSelection
  data class TextSelected(val id: String) : TimelineSelection
  data class ShaderSelected(val id: String) : TimelineSelection
  data class AudioSelected(val id: String) : TimelineSelection
}
