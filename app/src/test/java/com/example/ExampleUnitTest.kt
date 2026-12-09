package com.example

import com.example.model.CompositionLayer
import com.example.model.IntervalApplyMode
import com.example.model.IntervalEasing
import com.example.model.MediaClip
import com.example.model.ParamInterval
import com.example.model.PipBgRemoveMode
import com.example.model.PipClip
import com.example.model.ShaderEventBlock
import com.example.model.TextElement
import com.example.model.VideoProject
import com.example.model.buildCompositionPlan
import com.example.shader.ShaderLibrary
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun `shader value interval interpolates all float params over time`() {
    val block =
      ShaderEventBlock(
        shaderId = "gaussian_blur",
        startTimeMs = 1000L,
        durationMs = 5000L,
        intervalEnabled = true,
        intervalStart = 0f,
        intervalEnd = 10f,
        intervalEasing = IntervalEasing.LINEAR,
        intervalMode = IntervalApplyMode.DIRECT,
      )

    val atStart = block.paramsAt(1000L)
    assertEquals(0f, atStart["Size"] ?: -1f, 0.001f)
    assertEquals(0f, atStart["Directions"] ?: -1f, 0.001f)
    assertEquals(0f, atStart["Quality"] ?: -1f, 0.001f)

    val atMid = block.paramsAt(3500L)
    assertEquals(5f, atMid["Size"] ?: -1f, 0.001f)
    assertEquals(5f, atMid["Directions"] ?: -1f, 0.001f)
    assertEquals(5f, atMid["Quality"] ?: -1f, 0.001f)

    val atEnd = block.paramsAt(6000L)
    assertEquals(10f, atEnd["Size"] ?: -1f, 0.001f)
    assertEquals(10f, atEnd["Directions"] ?: -1f, 0.001f)
    assertEquals(10f, atEnd["Quality"] ?: -1f, 0.001f)
  }

  @Test
  fun `shader value interval preserves boolean params and supports multiply mode`() {
    val block =
      ShaderEventBlock(
        shaderId = "barrel_blur",
        startTimeMs = 0L,
        durationMs = 4000L,
        params = mapOf("barrel" to 0.5f, "zoom" to 1.0f, "doChroma" to 1.0f),
        intervalEnabled = true,
        intervalStart = 0f,
        intervalEnd = 2f,
        intervalEasing = IntervalEasing.LINEAR,
        intervalMode = IntervalApplyMode.MULTIPLY,
      )

    val atMid = block.paramsAt(2000L)
    assertEquals(0.5f, atMid["barrel"] ?: -1f, 0.001f)
    assertEquals(1.0f, atMid["zoom"] ?: -1f, 0.001f)
    assertEquals(1.0f, atMid["doChroma"] ?: -1f, 0.001f)
  }

  @Test
  fun `text color interval interpolates start to end text and glow colors`() {
    val text =
      TextElement(
        startTimeMs = 1000L,
        durationMs = 4000L,
        textColorArgb = 0xFFFF0000L,
        glowColorArgb = 0xFF0000FFL,
        colorIntervalEnabled = true,
        endTextColorArgb = 0xFF00FF00L,
        endGlowColorArgb = 0xFFFFFF00L,
      )

    assertEquals(0xFFFF0000L.toInt(), text.textColorAt(1000L))
    assertEquals(0xFF00FF00L.toInt(), text.textColorAt(5000L))
    val midText = text.textColorAt(3000L)
    assertEquals(127, (midText ushr 16) and 0xFF)
    assertEquals(127, (midText ushr 8) and 0xFF)
    assertEquals(0, midText and 0xFF)

    assertEquals(0xFF0000FFL.toInt(), text.glowColorAt(1000L))
    assertEquals(0xFFFFFF00L.toInt(), text.glowColorAt(5000L))
    val midGlow = text.glowColorAt(3000L)
    assertEquals(127, (midGlow ushr 16) and 0xFF)
    assertEquals(127, (midGlow ushr 8) and 0xFF)
    assertEquals(127, midGlow and 0xFF)
  }

  @Test
  fun `text pulse multiplier and affectedByEffects defaults work as expected`() {
    val pulsing = TextElement(startTimeMs = 0L, durationMs = 4000L, pulseGlow = true, pulseSpeed = 1.0f)
    val staticText = TextElement(pulseGlow = false)
    assertEquals(1.0f, staticText.pulseMultiplierAt(1234L), 0.0001f)
    assertTrue(pulsing.pulseMultiplierAt(285L) > 1.0f)

    assertTrue(VideoProject().bgAffectedByEffects)
    assertTrue(MediaClip(name = "bg", localPath = "/tmp/bg.mp4", isVideo = true).affectedByEffects)
    assertTrue(PipClip(name = "pip", localPath = "/tmp/pip.png", isVideo = false).affectedByEffects)
    assertTrue(TextElement().affectedByEffects)
  }

  @Test
  fun `per-layer shader choices group layers in Z-order correctly`() {
    val fx1 = ShaderEventBlock(id = "fx1", shaderId = "shake")
    val fx2 = ShaderEventBlock(id = "fx2", shaderId = "vignette")
    val main = MediaClip(name = "bg", localPath = "/tmp/bg.mp4", isVideo = true, allowedEffectIds = setOf("fx2"))
    val pip = PipClip(name = "pip", localPath = "/tmp/pip.png", isVideo = false, allowedEffectIds = emptySet())
    val text = TextElement(allowedEffectIds = setOf("fx1", "fx2"))
    val project = VideoProject(bgAllowedEffectIds = setOf("fx2"))

    val groups = buildCompositionPlan(project, main, pip, listOf(text), listOf(fx1, fx2))
    assertEquals(3, groups.size)

    // Group 0 merges Background + Main since both chose only fx2
    assertEquals(listOf(CompositionLayer.Background, CompositionLayer.Main(main)), groups[0].layers)
    assertEquals(listOf("fx2"), groups[0].shaders.map { it.id })

    // Group 1 is PIP with no effects
    assertEquals(listOf(CompositionLayer.Pip(pip)), groups[1].layers)
    assertTrue(groups[1].shaders.isEmpty())

    // Group 2 is Text with both fx1 & fx2
    assertEquals(listOf(CompositionLayer.Text(text)), groups[2].layers)
    assertEquals(listOf("fx1", "fx2"), groups[2].shaders.map { it.id })
  }

  @Test
  fun `blood drip shader is registered with its parameters`() {
    assertEquals(31, ShaderLibrary.allShaders.size)
    val bloodDrip = ShaderLibrary.get("blood_drip")
    assertEquals("blood_drip", bloodDrip.id)
    assertEquals("Blood Drip", bloodDrip.displayName)
    assertEquals("shaders/blood_drip.frag", bloodDrip.assetFile)
    assertEquals(listOf("intensity", "refraction", "crimson"), bloodDrip.params.map { it.key })
  }

  @Test
  fun `pip clip background removal defaults and modes are configured`() {
    val defaultPip = PipClip(name = "sticker", localPath = "/tmp/s.png", isVideo = false)
    assertFalse(defaultPip.bgRemoveEnabled)
    assertEquals(PipBgRemoveMode.AUTO, defaultPip.bgRemoveMode)
    assertEquals(0.28f, defaultPip.bgRemoveThreshold, 0.0001f)
    assertEquals(0.10f, defaultPip.bgRemoveFeather, 0.0001f)

    assertEquals(0f, PipBgRemoveMode.AUTO.shaderModeIndex, 0.0001f)
    assertEquals(1f, PipBgRemoveMode.DARK.shaderModeIndex, 0.0001f)
    assertEquals(2f, PipBgRemoveMode.LIGHT.shaderModeIndex, 0.0001f)
    assertEquals(3f, PipBgRemoveMode.CHROMA_GREEN.shaderModeIndex, 0.0001f)
  }

  @Test
  fun `per-parameter intervals animate independently while connected to event time`() {
    val block =
      ShaderEventBlock(
        shaderId = "gaussian_blur",
        startTimeMs = 1000L,
        durationMs = 4000L,
        params = mapOf("Size" to 4f, "Directions" to 8f, "Quality" to 5f),
        intervalEnabled = false,
        intervalEasing = IntervalEasing.LINEAR,
        paramIntervals =
          mapOf(
            "Size" to ParamInterval(enabled = true, start = 0f, end = 20f),
            "Directions" to ParamInterval(enabled = true, start = 16f, end = 4f),
          ),
      )

    assertTrue(block.hasAnyIntervalEnabled())

    val atStart = block.paramsAt(1000L)
    assertEquals(0f, atStart["Size"] ?: -1f, 0.001f)
    assertEquals(16f, atStart["Directions"] ?: -1f, 0.001f)
    assertEquals(5f, atStart["Quality"] ?: -1f, 0.001f)

    val atMid = block.paramsAt(3000L)
    assertEquals(10f, atMid["Size"] ?: -1f, 0.001f)
    assertEquals(10f, atMid["Directions"] ?: -1f, 0.001f)
    assertEquals(5f, atMid["Quality"] ?: -1f, 0.001f)

    val atEnd = block.paramsAt(5000L)
    assertEquals(20f, atEnd["Size"] ?: -1f, 0.001f)
    assertEquals(4f, atEnd["Directions"] ?: -1f, 0.001f)
    assertEquals(5f, atEnd["Quality"] ?: -1f, 0.001f)
  }
}
