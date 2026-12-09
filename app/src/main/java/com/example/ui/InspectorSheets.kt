package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppFonts
import com.example.model.AspectRatioPreset
import com.example.model.AudioTrackClip
import com.example.model.ExportResolution
import com.example.model.FontLanguage
import com.example.model.IntervalApplyMode
import com.example.model.IntervalEasing
import com.example.model.MediaClip
import com.example.model.ParamInterval
import com.example.model.PipBgRemoveMode
import com.example.model.PipClip
import com.example.model.ShaderEventBlock
import com.example.model.TextElement
import com.example.model.VideoProject
import com.example.shader.ParamType
import com.example.shader.ShaderCategory
import com.example.shader.ShaderLibrary
import com.example.shader.ShaderParamSpec
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PrismAmber
import com.example.ui.theme.PrismCrimson
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ExportUiState

private val ColorSwatches =
  listOf(
    0xFFFFFFFFL,
    0xFFFF1E1EL,
    0xFF8B0000L,
    0xFFFF5500L,
    0xFFFFB300L,
    0xFF00E5FFL,
    0xFF06D6A0L,
    0xFF9D4EDDL,
    0xFFFF2E54L,
    0xFF000000L,
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShaderPickerSheet(
  onSelectShader: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var selectedCategory by remember { mutableStateOf<ShaderCategory?>(null) }
  val filtered =
    remember(selectedCategory) {
      if (selectedCategory == null) ShaderLibrary.allShaders
      else ShaderLibrary.allShaders.filter { it.category == selectedCategory }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = StudioSurface,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column {
          Text("Shader FX & Shake", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
          Text(
            "${ShaderLibrary.allShaders.size} effects (29 shaders + Shake & Blood Drip)",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = selectedCategory == null,
          onClick = { selectedCategory = null },
          label = { Text("All (${ShaderLibrary.allShaders.size})") },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = PrismCyan.copy(alpha = 0.2f),
            selectedLabelColor = PrismCyan,
          ),
        )
        ShaderCategory.entries.forEach { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = cat },
            label = { Text(cat.label) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = PrismCyan.copy(alpha = 0.2f),
              selectedLabelColor = PrismCyan,
            ),
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(filtered, key = { it.id }) { spec ->
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioSurfaceElevated)
                .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                .clickable { onSelectShader(spec.id) }
                .testTag("shader_pick_${spec.id}")
                .padding(12.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.AutoFixHigh,
                contentDescription = null,
                tint = if (spec.id == "shake") PrismAmber else PrismCrimson,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(
                  text = spec.displayName,
                  style = MaterialTheme.typography.labelMedium,
                  color = TextPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${spec.params.size} params",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShaderParamsSheet(
  block: ShaderEventBlock,
  playheadMs: Long,
  onUpdate: (ShaderEventBlock) -> Unit,
  onDismiss: () -> Unit,
) {
  val spec = remember(block.shaderId) { ShaderLibrary.get(block.shaderId) }
  var resetNonce by remember(block.id) { mutableIntStateOf(0) }
  var startText by remember(block.id, resetNonce) { mutableStateOf(formatIntervalInput(block.intervalStart)) }
  var endText by remember(block.id, resetNonce) { mutableStateOf(formatIntervalInput(block.intervalEnd)) }
  val hasAnyInterval = block.hasAnyIntervalEnabled()
  val clampedPlayhead = playheadMs.coerceIn(block.startTimeMs, block.endTimeMs)
  val resolvedParams = remember(block, clampedPlayhead) { block.paramsAt(clampedPlayhead) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = StudioSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp)
          .padding(bottom = 28.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(spec.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
          Text(spec.category.label, style = MaterialTheme.typography.bodyMedium, color = PrismCrimson)
        }
        Row {
          IconButton(
            onClick = {
              resetNonce++
              startText = "0"
              endText = "10"
              onUpdate(
                block.copy(
                  params = spec.defaultParamMap(),
                  intervalEnabled = false,
                  intervalStart = 0f,
                  intervalEnd = 10f,
                  intervalEasing = IntervalEasing.LINEAR,
                  intervalMode = IntervalApplyMode.DIRECT,
                  paramIntervals = emptyMap(),
                ),
              )
            },
          ) {
            Icon(Icons.Default.RestartAlt, contentDescription = "Reset defaults", tint = PrismCyan)
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Done", tint = TextSecondary)
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Track Row Switcher (FX 1 / FX 2 for stacking overlapping shaders)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Stack Layer", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(0 to "FX 1", 1 to "FX 2").forEach { (rowIdx, label) ->
            FilterChip(
              selected = block.trackRow == rowIdx,
              onClick = { onUpdate(block.copy(trackRow = rowIdx)) },
              label = { Text(label) },
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Event Duration Slider (shared time base for all parameter intervals)
      LabeledSlider(
        label = "Event Duration",
        value = block.durationMs / 1000f,
        min = 0.3f,
        max = 20.0f,
        formatValue = { String.format("%.1f s", it) },
        onValueChange = { sec ->
          onUpdate(block.copy(durationMs = (sec * 1000f).toLong().coerceAtLeast(200L)))
        },
      )

      Spacer(modifier = Modifier.height(8.dp))

      // Shared Time Curve + Optional Master Interval for All Params Together
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurfaceElevated)
            .border(
              1.dp,
              if (hasAnyInterval) PrismCyan.copy(alpha = 0.65f) else StudioBorder,
              RoundedCornerShape(14.dp),
            )
            .padding(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "All-Params Value Interval",
              style = MaterialTheme.typography.titleMedium,
              color = if (block.intervalEnabled) PrismCyan else TextPrimary,
            )
            Text(
              text = "Apply 1 interval to every parameter, or set individual intervals below",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = block.intervalEnabled,
            onCheckedChange = { enabled -> onUpdate(block.copy(intervalEnabled = enabled)) },
            colors = SwitchDefaults.colors(checkedThumbColor = StudioBg, checkedTrackColor = PrismCyan),
            modifier = Modifier.testTag("shader_interval_switch"),
          )
        }

        if (block.intervalEnabled) {
          Spacer(modifier = Modifier.height(10.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedTextField(
              value = startText,
              onValueChange = { raw ->
                val filtered = filterNumericInput(raw)
                startText = filtered
                filtered.toFloatOrNull()?.let { parsed ->
                  onUpdate(block.copy(intervalEnabled = true, intervalStart = parsed))
                }
              },
              label = { Text("From Value") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
              modifier = Modifier.weight(1f).testTag("shader_interval_start_input"),
            )
            OutlinedTextField(
              value = endText,
              onValueChange = { raw ->
                val filtered = filterNumericInput(raw)
                endText = filtered
                filtered.toFloatOrNull()?.let { parsed ->
                  onUpdate(block.copy(intervalEnabled = true, intervalEnd = parsed))
                }
              },
              label = { Text("To Value") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
              modifier = Modifier.weight(1f).testTag("shader_interval_end_input"),
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(0f to 10f, 10f to 0f, 0f to 1f, 1f to 0f, 0f to 20f).forEach { (s, e) ->
              val selected = block.intervalStart == s && block.intervalEnd == e
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(8.dp))
                    .background(if (selected) PrismCyan.copy(alpha = 0.2f) else StudioSurface)
                    .border(1.dp, if (selected) PrismCyan else StudioBorder, RoundedCornerShape(8.dp))
                    .clickable {
                      startText = formatIntervalInput(s)
                      endText = formatIntervalInput(e)
                      onUpdate(block.copy(intervalEnabled = true, intervalStart = s, intervalEnd = e))
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Text(
                  text = "${formatIntervalInput(s)} → ${formatIntervalInput(e)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (selected) PrismCyan else TextSecondary,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            IntervalApplyMode.entries.forEach { mode ->
              FilterChip(
                selected = block.intervalMode == mode,
                onClick = { onUpdate(block.copy(intervalMode = mode)) },
                label = { Text(mode.label) },
              )
            }
          }
        }

        if (hasAnyInterval) {
          Spacer(modifier = Modifier.height(8.dp))
          Text("Shared Time Curve (All Intervals)", style = MaterialTheme.typography.labelMedium, color = PrismCyan)
          Spacer(modifier = Modifier.height(4.dp))
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            IntervalEasing.entries.forEach { easing ->
              FilterChip(
                selected = block.intervalEasing == easing,
                onClick = { onUpdate(block.copy(intervalEasing = easing)) },
                label = { Text(easing.label) },
              )
            }
          }

          Spacer(modifier = Modifier.height(4.dp))
          val durSec = block.durationMs / 1000f
          val pct = (block.intervalProgressAt(clampedPlayhead) * 100f).toInt()
          val liveStatus =
            if (playheadMs in block.startTimeMs..block.endTimeMs) {
              val localSec = (playheadMs - block.startTimeMs) / 1000f
              String.format("Time @ %.2fs / %.2fs (%d%%)", localSec, durSec, pct)
            } else {
              String.format("Synced to %.2fs event duration", durSec)
            }
          Text(
            text = liveStatus,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = MonoFontFamily,
            color = PrismEmerald,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      Text("Parameters (Individual Time Intervals)", style = MaterialTheme.typography.labelMedium, color = PrismCyan)
      Spacer(modifier = Modifier.height(6.dp))

      spec.params.forEach { param ->
        val currentVal = block.params[param.key] ?: param.defaultValue
        if (param.type == ParamType.BOOL) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(param.label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Switch(
              checked = currentVal > 0.5f,
              onCheckedChange = { checked ->
                onUpdate(block.copy(params = block.params + (param.key to if (checked) 1f else 0f)))
              },
              colors = SwitchDefaults.colors(checkedThumbColor = StudioBg, checkedTrackColor = PrismCyan),
            )
          }
        } else {
          val liveVal = resolvedParams[param.key] ?: currentVal
          val existingPi = block.paramIntervals[param.key]
          ShaderParamIntervalRow(
            blockId = block.id,
            resetNonce = resetNonce,
            param = param,
            staticValue = currentVal,
            liveValue = liveVal,
            paramInterval = existingPi,
            globalIntervalActive = block.intervalEnabled,
            onStaticValueChange = { next ->
              onUpdate(block.copy(params = block.params + (param.key to next)))
            },
            onParamIntervalChange = { updatedPi ->
              onUpdate(block.copy(paramIntervals = block.paramIntervals + (param.key to updatedPi)))
            },
          )
          Spacer(modifier = Modifier.height(8.dp))
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Text("Transition Envelope", style = MaterialTheme.typography.labelMedium, color = PrismCyan)
      LabeledSlider(
        label = "Fade In",
        value = block.fadeInMs.toFloat(),
        min = 0f,
        max = 2000f,
        formatValue = { "${it.toInt()} ms" },
        onValueChange = { onUpdate(block.copy(fadeInMs = it.toLong())) },
      )
      LabeledSlider(
        label = "Fade Out",
        value = block.fadeOutMs.toFloat(),
        min = 0f,
        max = 2000f,
        formatValue = { "${it.toInt()} ms" },
        onValueChange = { onUpdate(block.copy(fadeOutMs = it.toLong())) },
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShaderParamIntervalRow(
  blockId: String,
  resetNonce: Int,
  param: ShaderParamSpec,
  staticValue: Float,
  liveValue: Float,
  paramInterval: ParamInterval?,
  globalIntervalActive: Boolean,
  onStaticValueChange: (Float) -> Unit,
  onParamIntervalChange: (ParamInterval) -> Unit,
) {
  val defaultEnd =
    if (kotlin.math.abs(param.max - staticValue) > 0.01f) param.max else param.min
  val effectivePi = paramInterval ?: ParamInterval(enabled = false, start = staticValue, end = defaultEnd)
  var startText by remember(blockId, resetNonce, param.key) {
    mutableStateOf(formatIntervalInput(effectivePi.start))
  }
  var endText by remember(blockId, resetNonce, param.key) {
    mutableStateOf(formatIntervalInput(effectivePi.end))
  }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(StudioSurfaceElevated)
        .border(
          1.dp,
          if (effectivePi.enabled) PrismCyan.copy(alpha = 0.65f) else StudioBorder,
          RoundedCornerShape(12.dp),
        )
        .padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = param.label,
          style = MaterialTheme.typography.bodyMedium,
          color = if (effectivePi.enabled) PrismCyan else TextPrimary,
        )
        Text(
          text =
            if (effectivePi.enabled) {
              String.format("Live: %.2f (%s → %s)", liveValue, startText.ifBlank { "0" }, endText.ifBlank { "0" })
            } else if (globalIntervalActive) {
              String.format("Master Interval: %.2f", liveValue)
            } else {
              String.format("%.2f", staticValue)
            },
          style = MaterialTheme.typography.labelSmall,
          fontFamily = MonoFontFamily,
          color = if (effectivePi.enabled) PrismEmerald else PrismCyan,
        )
      }

      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(8.dp))
            .background(if (effectivePi.enabled) PrismCyan.copy(alpha = 0.2f) else StudioSurface)
            .border(1.dp, if (effectivePi.enabled) PrismCyan else StudioBorder, RoundedCornerShape(8.dp))
            .clickable {
              val nextEnabled = !effectivePi.enabled
              val nextStart = if (paramInterval == null) staticValue else effectivePi.start
              val nextEnd = if (paramInterval == null) defaultEnd else effectivePi.end
              startText = formatIntervalInput(nextStart)
              endText = formatIntervalInput(nextEnd)
              onParamIntervalChange(ParamInterval(enabled = nextEnabled, start = nextStart, end = nextEnd))
            }
            .testTag("param_interval_toggle_${param.key}")
            .padding(horizontal = 10.dp, vertical = 6.dp),
      ) {
        Text(
          text = if (effectivePi.enabled) "Interval ON" else "Interval",
          style = MaterialTheme.typography.labelSmall,
          color = if (effectivePi.enabled) PrismCyan else TextSecondary,
        )
      }
    }

    if (effectivePi.enabled) {
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = startText,
          onValueChange = { raw ->
            val filtered = filterNumericInput(raw)
            startText = filtered
            filtered.toFloatOrNull()?.let { parsed ->
              onParamIntervalChange(effectivePi.copy(enabled = true, start = parsed))
            }
          },
          label = { Text("From") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
          modifier = Modifier.weight(1f).testTag("param_interval_start_${param.key}"),
        )
        OutlinedTextField(
          value = endText,
          onValueChange = { raw ->
            val filtered = filterNumericInput(raw)
            endText = filtered
            filtered.toFloatOrNull()?.let { parsed ->
              onParamIntervalChange(effectivePi.copy(enabled = true, end = parsed))
            }
          },
          label = { Text("To") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
          modifier = Modifier.weight(1f).testTag("param_interval_end_${param.key}"),
        )
      }

      Spacer(modifier = Modifier.height(6.dp))
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf(
          param.min to param.max,
          param.max to param.min,
          0f to 10f,
        ).distinct().forEach { (s, e) ->
          val selected = effectivePi.start == s && effectivePi.end == e
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .background(if (selected) PrismCyan.copy(alpha = 0.2f) else StudioSurface)
                .border(1.dp, if (selected) PrismCyan else StudioBorder, RoundedCornerShape(8.dp))
                .clickable {
                  startText = formatIntervalInput(s)
                  endText = formatIntervalInput(e)
                  onParamIntervalChange(ParamInterval(enabled = true, start = s, end = e))
                }
                .padding(horizontal = 8.dp, vertical = 4.dp),
          ) {
            Text(
              text = "${formatIntervalInput(s)} → ${formatIntervalInput(e)}",
              style = MaterialTheme.typography.labelSmall,
              color = if (selected) PrismCyan else TextSecondary,
            )
          }
        }
      }
    } else {
      Slider(
        value = liveValue.coerceIn(param.min, param.max),
        onValueChange = onStaticValueChange,
        valueRange = param.min..param.max,
        colors = SliderDefaults.colors(
          thumbColor = PrismCyan,
          activeTrackColor = PrismCyan,
          inactiveTrackColor = StudioSurface,
        ),
      )
    }
  }
}

private fun formatIntervalInput(value: Float): String =
  if (value % 1f == 0f) value.toInt().toString() else String.format("%.2f", value)

private fun filterNumericInput(input: String): String {
  val sb = StringBuilder()
  var hasDot = false
  input.forEachIndexed { idx, ch ->
    when {
      ch.isDigit() -> sb.append(ch)
      ch == '-' && idx == 0 && sb.isEmpty() -> sb.append(ch)
      ch == '.' && !hasDot -> {
        hasDot = true
        sb.append(ch)
      }
    }
  }
  return sb.toString()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEditorSheet(
  element: TextElement,
  shaderEvents: List<ShaderEventBlock>,
  onUpdate: (TextElement) -> Unit,
  onDismiss: () -> Unit,
) {
  var fontFilter by remember { mutableStateOf(AppFonts.get(element.fontId).language) }
  val fonts = remember(fontFilter) { AppFonts.all.filter { it.language == fontFilter } }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = StudioSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp)
          .padding(bottom = 28.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Text & Glow Calligraphy", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
        }
      }

      OutlinedTextField(
        value = element.text,
        onValueChange = { onUpdate(element.copy(text = it)) },
        label = { Text("Arabic or English Text") },
        modifier = Modifier.fillMaxWidth().testTag("text_editor_input"),
        maxLines = 3,
      )

      Spacer(modifier = Modifier.height(8.dp))

      // Quick Arabic & English presets
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val presets =
          listOf(
            "الضَّالِّينَ",
            "فَسَبِّحْ بِاسْمِ رَبِّكَ الْعَظِيمِ",
            "إِنَّ هَٰذَا لَهُوَ حَقُّ الْيَقِينِ",
            "PRISM STUDIO",
          )
        items(presets) { sample ->
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .background(StudioSurfaceElevated)
                .clickable { onUpdate(element.copy(text = sample)) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text(sample, fontSize = 12.sp, color = TextSecondary)
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Font Language Tabs + Font Picker
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FontLanguage.entries.forEach { lang ->
          FilterChip(
            selected = fontFilter == lang,
            onClick = { fontFilter = lang },
            label = { Text("${lang.label} Fonts") },
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(fonts, key = { it.id }) { fontOpt ->
          val active = element.fontId == fontOpt.id
          val family = remember(fontOpt.id) { FontFamily(Font(fontOpt.resId)) }
          Column(
            modifier =
              Modifier.clip(RoundedCornerShape(10.dp))
                .background(if (active) PrismCyan.copy(alpha = 0.16f) else StudioSurfaceElevated)
                .border(1.dp, if (active) PrismCyan else StudioBorder, RoundedCornerShape(10.dp))
                .clickable { onUpdate(element.copy(fontId = fontOpt.id)) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = fontOpt.sampleText,
              fontFamily = family,
              fontSize = 18.sp,
              color = if (active) PrismCyan else TextPrimary,
            )
            Text(fontOpt.name, fontSize = 10.sp, color = TextSecondary)
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      LayerEffectsSelectorCard(
        label = "Affected by Events / Effects",
        subtitle = "Choose which timeline shaders & shake affect this text",
        affectedByEffects = element.affectedByEffects,
        allowedEffectIds = element.allowedEffectIds,
        shaderEvents = shaderEvents,
        testTag = "text_affected_by_effects_switch",
        onUpdateEffects = { enabled, allowed ->
          onUpdate(element.copy(affectedByEffects = enabled, allowedEffectIds = allowed))
        },
      )

      Spacer(modifier = Modifier.height(10.dp))
      Text("Start Text Color", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      Spacer(modifier = Modifier.height(6.dp))
      ColorSwatchRow(
        selectedArgb = element.textColorArgb,
        onSelect = { onUpdate(element.copy(textColorArgb = it)) },
      )

      Spacer(modifier = Modifier.height(10.dp))
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurfaceElevated)
            .border(
              1.dp,
              if (element.colorIntervalEnabled) PrismCyan.copy(alpha = 0.65f) else StudioBorder,
              RoundedCornerShape(14.dp),
            )
            .padding(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Color Interval Over Time",
              style = MaterialTheme.typography.titleMedium,
              color = if (element.colorIntervalEnabled) PrismCyan else TextPrimary,
            )
            Text(
              text = "Shift text & glow color from Start → End as time passes",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = element.colorIntervalEnabled,
            onCheckedChange = { onUpdate(element.copy(colorIntervalEnabled = it)) },
            colors = SwitchDefaults.colors(checkedThumbColor = StudioBg, checkedTrackColor = PrismCyan),
            modifier = Modifier.testTag("text_color_interval_switch"),
          )
        }

        if (element.colorIntervalEnabled) {
          Spacer(modifier = Modifier.height(8.dp))
          Text("End Text Color", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
          Spacer(modifier = Modifier.height(4.dp))
          ColorSwatchRow(
            selectedArgb = element.endTextColorArgb,
            onSelect = { onUpdate(element.copy(endTextColorArgb = it)) },
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text("End Glow Color", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
          Spacer(modifier = Modifier.height(4.dp))
          ColorSwatchRow(
            selectedArgb = element.endGlowColorArgb,
            onSelect = { onUpdate(element.copy(endGlowColorArgb = it)) },
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      LabeledSlider(
        label = "Font Size",
        value = element.fontSizeSp,
        min = 18f,
        max = 120f,
        formatValue = { "${it.toInt()} sp" },
        onValueChange = { onUpdate(element.copy(fontSizeSp = it)) },
      )

      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Glowing Effect (Bright Bloom)", style = MaterialTheme.typography.titleMedium, color = PrismAmber)
        Switch(
          checked = element.glowEnabled,
          onCheckedChange = { onUpdate(element.copy(glowEnabled = it)) },
          colors = SwitchDefaults.colors(checkedThumbColor = StudioBg, checkedTrackColor = PrismAmber),
          modifier = Modifier.testTag("text_glow_switch"),
        )
      }

      if (element.glowEnabled) {
        Text("Start Glow Color", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(modifier = Modifier.height(4.dp))
        ColorSwatchRow(
          selectedArgb = element.glowColorArgb,
          onSelect = { onUpdate(element.copy(glowColorArgb = it)) },
        )
        LabeledSlider(
          label = "Glow Radius",
          value = element.glowRadius,
          min = 2f,
          max = 48f,
          formatValue = { "${it.toInt()}" },
          onValueChange = { onUpdate(element.copy(glowRadius = it)) },
        )
        LabeledSlider(
          label = "Glow Brightness",
          value = element.glowIntensity,
          min = 0.2f,
          max = 3.5f,
          formatValue = { String.format("%.2f", it) },
          onValueChange = { onUpdate(element.copy(glowIntensity = it)) },
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Pulse Glow & Brightness", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
          Switch(
            checked = element.pulseGlow,
            onCheckedChange = { onUpdate(element.copy(pulseGlow = it)) },
            colors = SwitchDefaults.colors(checkedThumbColor = StudioBg, checkedTrackColor = PrismAmber),
            modifier = Modifier.testTag("text_pulse_switch"),
          )
        }
        if (element.pulseGlow) {
          LabeledSlider(
            label = "Pulse Speed",
            value = element.pulseSpeed,
            min = 0.3f,
            max = 3.0f,
            formatValue = { String.format("%.2fx", it) },
            onValueChange = { onUpdate(element.copy(pulseSpeed = it)) },
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurfaceElevated)
            .border(
              1.dp,
              if (element.glowGodraysEnabled) PrismAmber.copy(alpha = 0.65f) else StudioBorder,
              RoundedCornerShape(14.dp),
            )
            .padding(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Text Glow Godrays",
              style = MaterialTheme.typography.titleMedium,
              color = if (element.glowGodraysEnabled) PrismAmber else TextPrimary,
            )
            Text(
              text = "Volumetric light rays radiating from glowing text",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = element.glowGodraysEnabled,
            onCheckedChange = { onUpdate(element.copy(glowGodraysEnabled = it)) },
            colors = SwitchDefaults.colors(checkedThumbColor = StudioBg, checkedTrackColor = PrismAmber),
            modifier = Modifier.testTag("text_godrays_switch"),
          )
        }

        if (element.glowGodraysEnabled) {
          Spacer(modifier = Modifier.height(6.dp))
          LabeledSlider(
            label = "Godrays Intensity",
            value = element.glowGodraysIntensity,
            min = 0.2f,
            max = 3.0f,
            formatValue = { String.format("%.2f", it) },
            onValueChange = { onUpdate(element.copy(glowGodraysIntensity = it)) },
          )
          LabeledSlider(
            label = "Ray Length",
            value = element.glowGodraysLength,
            min = 0.2f,
            max = 1.4f,
            formatValue = { String.format("%.2f", it) },
            onValueChange = { onUpdate(element.copy(glowGodraysLength = it)) },
          )
          LabeledSlider(
            label = "Ray Decay",
            value = element.glowGodraysDecay,
            min = 0.84f,
            max = 0.98f,
            formatValue = { String.format("%.2f", it) },
            onValueChange = { onUpdate(element.copy(glowGodraysDecay = it)) },
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Text Outline", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Switch(
          checked = element.outlineEnabled,
          onCheckedChange = { onUpdate(element.copy(outlineEnabled = it)) },
        )
      }

      LabeledSlider(
        label = "Fade In",
        value = element.fadeInMs.toFloat(),
        min = 0f,
        max = 1500f,
        formatValue = { "${it.toInt()} ms" },
        onValueChange = { onUpdate(element.copy(fadeInMs = it.toLong())) },
      )
      LabeledSlider(
        label = "Fade Out",
        value = element.fadeOutMs.toFloat(),
        min = 0f,
        max = 1500f,
        formatValue = { "${it.toInt()} ms" },
        onValueChange = { onUpdate(element.copy(fadeOutMs = it.toLong())) },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PipImportSheet(
  bgRemoveEnabled: Boolean,
  bgRemoveMode: PipBgRemoveMode,
  onToggleBgRemove: (Boolean) -> Unit,
  onSelectMode: (PipBgRemoveMode) -> Unit,
  onChooseMedia: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = StudioSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp)
          .padding(bottom = 28.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Add PIP Overlay", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
          Text(
            "Choose a photo or video overlay with optional background removal",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurfaceElevated)
            .border(
              1.dp,
              if (bgRemoveEnabled) PrismCyan.copy(alpha = 0.7f) else StudioBorder,
              RoundedCornerShape(14.dp),
            )
            .clickable { onToggleBgRemove(!bgRemoveEnabled) }
            .testTag("pip_import_bg_remove_toggle")
            .padding(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Background Removal",
              style = MaterialTheme.typography.titleMedium,
              color = if (bgRemoveEnabled) PrismCyan else TextPrimary,
            )
            Text(
              text =
                if (bgRemoveEnabled) "ON • Cut out backdrop automatically"
                else "OFF • Keep original background",
              style = MaterialTheme.typography.bodyMedium,
              color = if (bgRemoveEnabled) PrismEmerald else TextSecondary,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(8.dp))
                  .background(if (bgRemoveEnabled) PrismCyan.copy(alpha = 0.2f) else StudioSurface)
                  .border(1.dp, if (bgRemoveEnabled) PrismCyan else StudioBorder, RoundedCornerShape(8.dp))
                  .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
              Text(
                text = if (bgRemoveEnabled) "ON" else "OFF",
                style = MaterialTheme.typography.labelMedium,
                color = if (bgRemoveEnabled) PrismCyan else TextMuted,
              )
            }
            Switch(
              checked = bgRemoveEnabled,
              onCheckedChange = onToggleBgRemove,
              colors = SwitchDefaults.colors(checkedThumbColor = StudioBg, checkedTrackColor = PrismCyan),
            )
          }
        }

        if (bgRemoveEnabled) {
          Spacer(modifier = Modifier.height(10.dp))
          Text("Backdrop Type", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
          Spacer(modifier = Modifier.height(6.dp))
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            PipBgRemoveMode.entries.forEach { mode ->
              FilterChip(
                selected = bgRemoveMode == mode,
                onClick = { onSelectMode(mode) },
                label = { Text(mode.label) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = PrismCyan.copy(alpha = 0.2f),
                  selectedLabelColor = PrismCyan,
                ),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Button(
        onClick = onChooseMedia,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pip_import_choose_media_button"),
        colors = ButtonDefaults.buttonColors(containerColor = PrismCyan, contentColor = StudioBg),
        shape = RoundedCornerShape(12.dp),
      ) {
        Text("Choose Photo or Video", fontWeight = FontWeight.Bold)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PipParamsSheet(
  pip: PipClip,
  shaderEvents: List<ShaderEventBlock>,
  onUpdate: (PipClip) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = StudioSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp)
          .padding(bottom = 28.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("PIP Overlay Settings", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
        }
      }
      Text("Tip: Drag PIP directly on the video preview to reposition.", style = MaterialTheme.typography.bodyMedium, color = PrismCyan)
      Spacer(modifier = Modifier.height(10.dp))

      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurfaceElevated)
            .border(
              1.dp,
              if (pip.bgRemoveEnabled) PrismCyan.copy(alpha = 0.65f) else StudioBorder,
              RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clickable {
                val next = !pip.bgRemoveEnabled
                onUpdate(
                  pip.copy(
                    bgRemoveEnabled = next,
                    borderWidth = if (next && pip.borderWidth <= 2.5f) 0f else pip.borderWidth,
                  ),
                )
              }
              .testTag("pip_params_bg_remove_toggle"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Background Removal",
              style = MaterialTheme.typography.labelMedium,
              color = if (pip.bgRemoveEnabled) PrismCyan else TextPrimary,
            )
            Text(
              text =
                if (pip.bgRemoveEnabled) "ON • Removing ${pip.bgRemoveMode.label}"
                else "OFF • Full rectangular overlay",
              style = MaterialTheme.typography.bodySmall,
              color = if (pip.bgRemoveEnabled) PrismEmerald else TextSecondary,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = pip.bgRemoveEnabled,
            onCheckedChange = { enabled ->
              onUpdate(
                pip.copy(
                  bgRemoveEnabled = enabled,
                  borderWidth = if (enabled && pip.borderWidth <= 2.5f) 0f else pip.borderWidth,
                ),
              )
            },
            colors = SwitchDefaults.colors(checkedThumbColor = StudioBg, checkedTrackColor = PrismCyan),
          )
        }

        if (pip.bgRemoveEnabled) {
          Spacer(modifier = Modifier.height(8.dp))
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            PipBgRemoveMode.entries.forEach { mode ->
              FilterChip(
                selected = pip.bgRemoveMode == mode,
                onClick = { onUpdate(pip.copy(bgRemoveMode = mode)) },
                label = { Text(mode.label) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = PrismCyan.copy(alpha = 0.2f),
                  selectedLabelColor = PrismCyan,
                ),
              )
            }
          }
          Spacer(modifier = Modifier.height(4.dp))
          LabeledSlider(
            label = "Removal Sensitivity",
            value = pip.bgRemoveThreshold,
            min = 0.05f,
            max = 0.75f,
            formatValue = { "${(it * 100).toInt()}%" },
            onValueChange = { onUpdate(pip.copy(bgRemoveThreshold = it)) },
          )
          LabeledSlider(
            label = "Edge Softness",
            value = pip.bgRemoveFeather,
            min = 0.01f,
            max = 0.30f,
            formatValue = { "${(it * 100).toInt()}%" },
            onValueChange = { onUpdate(pip.copy(bgRemoveFeather = it)) },
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      LayerEffectsSelectorCard(
        label = "Affected by Events / Effects",
        subtitle = "Choose which timeline shaders & shake affect this PIP overlay",
        affectedByEffects = pip.affectedByEffects,
        allowedEffectIds = pip.allowedEffectIds,
        shaderEvents = shaderEvents,
        testTag = "pip_affected_by_effects_switch",
        onUpdateEffects = { enabled, allowed ->
          onUpdate(pip.copy(affectedByEffects = enabled, allowedEffectIds = allowed))
        },
      )
      Spacer(modifier = Modifier.height(8.dp))
      LabeledSlider("Scale", pip.scale, 0.1f, 1.4f, { "${(it * 100).toInt()}%" }) {
        onUpdate(pip.copy(scale = it))
      }
      LabeledSlider("Opacity", pip.opacity, 0.05f, 1.0f, { "${(it * 100).toInt()}%" }) {
        onUpdate(pip.copy(opacity = it))
      }
      LabeledSlider("Rotation", pip.rotationDeg, -180f, 180f, { "${it.toInt()}°" }) {
        onUpdate(pip.copy(rotationDeg = it))
      }
      LabeledSlider("Corner Radius", pip.cornerRadius, 0f, 0.5f, { "${(it * 200).toInt()}%" }) {
        onUpdate(pip.copy(cornerRadius = it))
      }
      LabeledSlider("Border Width", pip.borderWidth, 0f, 12f, { "${it.toInt()} px" }) {
        onUpdate(pip.copy(borderWidth = it))
      }
      Text("Border Color", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      Spacer(modifier = Modifier.height(6.dp))
      ColorSwatchRow(pip.borderColorArgb) { onUpdate(pip.copy(borderColorArgb = it)) }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainClipParamsSheet(
  clip: MediaClip,
  shaderEvents: List<ShaderEventBlock>,
  onUpdate: (MediaClip) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = StudioSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp)
          .padding(bottom = 24.dp),
    ) {
      Text("Main Clip: ${clip.name}", style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Spacer(modifier = Modifier.height(10.dp))
      LayerEffectsSelectorCard(
        label = "Affected by Events / Effects",
        subtitle = "Choose which timeline shaders & shake affect this clip",
        affectedByEffects = clip.affectedByEffects,
        allowedEffectIds = clip.allowedEffectIds,
        shaderEvents = shaderEvents,
        testTag = "main_clip_affected_by_effects_switch",
        onUpdateEffects = { enabled, allowed ->
          onUpdate(clip.copy(affectedByEffects = enabled, allowedEffectIds = allowed))
        },
      )
      Spacer(modifier = Modifier.height(8.dp))
      LabeledSlider("Zoom Scale", clip.scale, 0.4f, 2.5f, { String.format("%.2fx", it) }) {
        onUpdate(clip.copy(scale = it))
      }
      if (clip.isVideo) {
        LabeledSlider("Clip Volume", clip.volume, 0f, 1f, { "${(it * 100).toInt()}%" }) {
          onUpdate(clip.copy(volume = it))
        }
      }
      LabeledSlider("Fade In", clip.fadeInMs.toFloat(), 0f, 2000f, { "${it.toInt()} ms" }) {
        onUpdate(clip.copy(fadeInMs = it.toLong()))
      }
      LabeledSlider("Fade Out", clip.fadeOutMs.toFloat(), 0f, 2000f, { "${it.toInt()} ms" }) {
        onUpdate(clip.copy(fadeOutMs = it.toLong()))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioParamsSheet(
  clip: AudioTrackClip,
  onUpdate: (AudioTrackClip) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss, containerColor = StudioSurface) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp).padding(bottom = 24.dp)) {
      Text("Audio: ${clip.name}", style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Spacer(modifier = Modifier.height(10.dp))
      LabeledSlider("Volume", clip.volume, 0f, 1.5f, { "${(it * 100).toInt()}%" }) {
        onUpdate(clip.copy(volume = it))
      }
      LabeledSlider("Fade In", clip.fadeInMs.toFloat(), 0f, 3000f, { "${it.toInt()} ms" }) {
        onUpdate(clip.copy(fadeInMs = it.toLong()))
      }
      LabeledSlider("Fade Out", clip.fadeOutMs.toFloat(), 0f, 3000f, { "${it.toInt()} ms" }) {
        onUpdate(clip.copy(fadeOutMs = it.toLong()))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CanvasSettingsSheet(
  project: VideoProject,
  onApply: (AspectRatioPreset, Int, Long, Boolean, Set<String>?, Long) -> Unit,
  onDismiss: () -> Unit,
) {
  var aspect by remember { mutableStateOf(project.aspectRatio) }
  var fps by remember { mutableIntStateOf(project.fps) }
  var bg by remember { mutableStateOf(project.backgroundColorArgb) }
  var bgAffectedByEffects by remember { mutableStateOf(project.bgAffectedByEffects) }
  var bgAllowedEffectIds by remember { mutableStateOf(project.bgAllowedEffectIds) }
  var minDurSec by remember { mutableStateOf((project.minCanvasDurationMs / 1000f).coerceIn(3f, 180f)) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = StudioSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp)
          .padding(bottom = 28.dp),
    ) {
      Text("Canvas & Project Settings", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
      Spacer(modifier = Modifier.height(12.dp))
      Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AspectRatioPreset.entries.forEach { preset ->
          FilterChip(
            selected = aspect == preset,
            onClick = { aspect = preset },
            label = { Text(preset.label) },
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text("Preview Frame Rate", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(30, 60).forEach { f ->
          FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f FPS") })
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text("Canvas Background Color", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
      Spacer(modifier = Modifier.height(6.dp))
      ColorSwatchRow(bg) { bg = it }
      Spacer(modifier = Modifier.height(10.dp))
      LayerEffectsSelectorCard(
        label = "BG Affected by Events / Effects",
        subtitle = "Choose which timeline shaders & shake affect the background",
        affectedByEffects = bgAffectedByEffects,
        allowedEffectIds = bgAllowedEffectIds,
        shaderEvents = project.shaderEvents,
        testTag = "bg_affected_by_effects_switch",
        onUpdateEffects = { enabled, allowed ->
          bgAffectedByEffects = enabled
          bgAllowedEffectIds = allowed
        },
      )
      Spacer(modifier = Modifier.height(8.dp))
      LabeledSlider("Blank Canvas Duration", minDurSec, 3f, 120f, { "${it.toInt()} sec" }) {
        minDurSec = it
      }
      Spacer(modifier = Modifier.height(12.dp))
      Button(
        onClick = {
          onApply(
            aspect,
            fps,
            bg,
            bgAffectedByEffects,
            bgAllowedEffectIds,
            (minDurSec * 1000L).toLong(),
          )
          onDismiss()
        },
        modifier = Modifier.fillMaxWidth().testTag("apply_canvas_settings_button"),
        colors = ButtonDefaults.buttonColors(containerColor = PrismCyan, contentColor = StudioBg),
      ) {
        Text("Apply Canvas Settings")
      }
    }
  }
}

@Composable
fun ExportVideoDialog(
  project: VideoProject,
  exportState: ExportUiState,
  onStartExport: (ExportResolution, Int) -> Unit,
  onCancel: () -> Unit,
  onDone: () -> Unit,
) {
  var resolution by remember { mutableStateOf(ExportResolution.FHD_1080P) }
  var fps by remember { mutableIntStateOf(60) }

  AlertDialog(
    onDismissRequest = {
      if (exportState !is ExportUiState.Exporting) onDone()
    },
    containerColor = StudioSurfaceElevated,
    title = { Text("Export Offline to Gallery", color = TextPrimary) },
    text = {
      when (exportState) {
        is ExportUiState.Idle -> {
          val (w, h) = project.aspectRatio.dimensionsFor(resolution)
          Column {
            Text("Resolution", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            ExportResolution.entries.forEach { res ->
              val selected = res == resolution
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) PrismCyan.copy(alpha = 0.16f) else StudioSurface)
                    .border(1.dp, if (selected) PrismCyan else StudioBorder, RoundedCornerShape(10.dp))
                    .clickable { resolution = res }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column {
                  Text(res.label, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                  Text(res.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = PrismCyan)
              }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("Frame Rate", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(30, 60).forEach { f ->
                FilterChip(
                  selected = fps == f,
                  onClick = { fps = f },
                  label = { Text("$f FPS") },
                )
              }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Output: ${w}×${h} MP4 • $fps FPS • ${String.format("%.1fs", project.totalDurationMs / 1000f)}",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = MonoFontFamily,
              color = PrismCyan,
            )
          }
        }
        is ExportUiState.Exporting -> {
          Column {
            Text(exportState.stage, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
              progress = { exportState.progress.coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
              color = PrismCyan,
              trackColor = StudioSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "${(exportState.progress * 100).toInt()}%",
              style = MaterialTheme.typography.labelSmall,
              color = PrismCyan,
              fontFamily = MonoFontFamily,
            )
          }
        }
        is ExportUiState.Success -> {
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.DownloadDone, contentDescription = null, tint = PrismEmerald, modifier = Modifier.size(44.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text("Saved directly to Gallery!", style = MaterialTheme.typography.titleMedium, color = PrismEmerald)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "${exportState.result.fileName}\n${exportState.result.width}×${exportState.result.height} @ ${exportState.result.fps} FPS",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
          }
        }
        is ExportUiState.Error -> {
          Text("Export failed: ${exportState.message}", color = PrismCrimson)
        }
      }
    },
    confirmButton = {
      when (exportState) {
        is ExportUiState.Idle -> {
          Button(
            onClick = { onStartExport(resolution, fps) },
            colors = ButtonDefaults.buttonColors(containerColor = PrismCyan, contentColor = StudioBg),
            modifier = Modifier.testTag("confirm_export_button"),
          ) {
            Text("Export MP4")
          }
        }
        is ExportUiState.Exporting -> {
          OutlinedButton(onClick = onCancel) { Text("Cancel") }
        }
        is ExportUiState.Success, is ExportUiState.Error -> {
          Button(onClick = onDone) { Text("Done") }
        }
      }
    },
    dismissButton = {
      if (exportState is ExportUiState.Idle) {
        TextButton(onClick = onDone) { Text("Close") }
      }
    },
  )
}

@Composable
private fun ColorSwatchRow(
  selectedArgb: Long,
  onSelect: (Long) -> Unit,
) {
  LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
    items(ColorSwatches) { argb ->
      val selected = argb == selectedArgb
      Box(
        modifier =
          Modifier.size(34.dp)
            .clip(CircleShape)
            .background(Color(argb.toInt()))
            .border(
              width = if (selected) 3.dp else 1.dp,
              color = if (selected) PrismCyan else StudioBorder,
              shape = CircleShape,
            )
            .clickable { onSelect(argb) },
      )
    }
  }
}

@Composable
private fun LabeledSlider(
  label: String,
  value: Float,
  min: Float,
  max: Float,
  formatValue: (Float) -> String,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
      Text(
        text = formatValue(value),
        style = MaterialTheme.typography.labelSmall,
        color = PrismCyan,
        fontFamily = MonoFontFamily,
      )
    }
    Slider(
      value = value.coerceIn(min, max),
      onValueChange = onValueChange,
      valueRange = min..max,
      colors = SliderDefaults.colors(
        thumbColor = PrismCyan,
        activeTrackColor = PrismCyan,
        inactiveTrackColor = StudioSurfaceElevated,
      ),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LayerEffectsSelectorCard(
  label: String,
  subtitle: String,
  affectedByEffects: Boolean,
  allowedEffectIds: Set<String>?,
  shaderEvents: List<ShaderEventBlock>,
  testTag: String,
  onUpdateEffects: (Boolean, Set<String>?) -> Unit,
) {
  val sortedEvents =
    remember(shaderEvents) {
      shaderEvents.sortedWith(compareBy({ it.startTimeMs }, { it.trackRow }))
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(StudioSurfaceElevated)
        .border(
          1.dp,
          if (affectedByEffects) PrismEmerald.copy(alpha = 0.6f) else StudioBorder,
          RoundedCornerShape(12.dp),
        )
        .padding(horizontal = 12.dp, vertical = 10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          color = if (affectedByEffects) PrismEmerald else TextPrimary,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Switch(
        checked = affectedByEffects,
        onCheckedChange = { onUpdateEffects(it, allowedEffectIds) },
        colors = SwitchDefaults.colors(checkedThumbColor = StudioBg, checkedTrackColor = PrismEmerald),
        modifier = Modifier.testTag(testTag),
      )
    }

    if (affectedByEffects) {
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FilterChip(
          selected = allowedEffectIds == null,
          onClick = { onUpdateEffects(true, null) },
          label = { Text("All Effects") },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = PrismEmerald.copy(alpha = 0.2f),
            selectedLabelColor = PrismEmerald,
          ),
        )
        FilterChip(
          selected = allowedEffectIds != null,
          onClick = {
            if (allowedEffectIds == null) {
              onUpdateEffects(true, sortedEvents.map { it.id }.toSet())
            }
          },
          label = { Text("Choose Specific") },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = PrismCyan.copy(alpha = 0.2f),
            selectedLabelColor = PrismCyan,
          ),
        )
        if (sortedEvents.isNotEmpty() && allowedEffectIds != null) {
          FilterChip(
            selected = false,
            onClick = { onUpdateEffects(true, emptySet()) },
            label = { Text("Clear All") },
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      if (sortedEvents.isEmpty()) {
        Text(
          text = "No effects on timeline yet. Add FX from the dock to pick specific events.",
          style = MaterialTheme.typography.bodySmall,
          color = TextMuted,
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          sortedEvents.forEach { ev ->
            val spec = ShaderLibrary.get(ev.shaderId)
            val checked = allowedEffectIds == null || ev.id in allowedEffectIds
            val startSec = ev.startTimeMs / 1000f
            val endSec = ev.endTimeMs / 1000f
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .background(if (checked) PrismEmerald.copy(alpha = 0.12f) else StudioSurface)
                  .border(
                    1.dp,
                    if (checked) PrismEmerald.copy(alpha = 0.55f) else StudioBorder,
                    RoundedCornerShape(10.dp),
                  )
                  .clickable {
                    val nextSet =
                      if (allowedEffectIds == null) {
                        sortedEvents.map { it.id }.toSet() - ev.id
                      } else if (ev.id in allowedEffectIds) {
                        allowedEffectIds - ev.id
                      } else {
                        allowedEffectIds + ev.id
                      }
                    onUpdateEffects(true, nextSet)
                  }
                  .testTag("${testTag}_event_${ev.id}")
                  .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (checked) PrismEmerald else StudioSurfaceElevated)
                    .border(1.dp, if (checked) PrismEmerald else StudioBorder, RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center,
              ) {
                if (checked) {
                  Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = StudioBg,
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = spec.displayName,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (checked) TextPrimary else TextSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = String.format("FX %d • %.1fs – %.1fs", ev.trackRow + 1, startSec, endSec),
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = MonoFontFamily,
                  color = TextMuted,
                )
              }
            }
          }
        }
      }
    }
  }
}
