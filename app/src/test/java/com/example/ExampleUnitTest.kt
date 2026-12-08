package com.example

import com.example.model.IntervalApplyMode
import com.example.model.IntervalEasing
import com.example.model.ShaderEventBlock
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
}
