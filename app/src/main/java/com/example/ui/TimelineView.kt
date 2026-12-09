package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AudioTrackClip
import com.example.model.MediaClip
import com.example.model.PipClip
import com.example.model.ShaderEventBlock
import com.example.model.TextElement
import com.example.model.TimelineSelection
import com.example.model.VideoProject
import com.example.shader.ShaderLibrary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TrackAudioColor
import com.example.ui.theme.TrackPipColor
import com.example.ui.theme.TrackShaderColor
import com.example.ui.theme.TrackTextColor
import com.example.ui.theme.TrackVideoColor
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun MultiTrackTimeline(
  project: VideoProject,
  playheadMs: Long,
  isPlaying: Boolean,
  selection: TimelineSelection,
  onSeekTo: (Long) -> Unit,
  onPause: () -> Unit,
  onSelect: (TimelineSelection, Boolean) -> Unit,
  onBeginDrag: () -> Unit,
  onUpdateMainClip: (MediaClip) -> Unit,
  onUpdatePipClip: (PipClip) -> Unit,
  onUpdateTextElement: (TextElement) -> Unit,
  onUpdateShaderEvent: (ShaderEventBlock) -> Unit,
  onUpdateAudioClip: (AudioTrackClip) -> Unit,
  modifier: Modifier = Modifier,
) {
  var dpPerSec by remember { mutableFloatStateOf(88f) }
  val density = LocalDensity.current
  val pxPerMs = with(density) { (dpPerSec / 1000f).dp.toPx() }

  val totalDurationMs = project.totalDurationMs.coerceAtLeast(4000L)
  val timelineWidthDp = ((totalDurationMs / 1000f) * dpPerSec).dp

  val hScrollState = rememberScrollState()
  val vScrollState = rememberScrollState()
  var isProgrammaticScroll by remember { mutableStateOf(false) }

  // Keep scroll position synced when playhead updates during playback or step-frame
  LaunchedEffect(playheadMs, pxPerMs, isPlaying) {
    val targetPx = (playheadMs * pxPerMs).roundToInt()
    if (kotlin.math.abs(hScrollState.value - targetPx) > 2) {
      isProgrammaticScroll = true
      hScrollState.scrollTo(targetPx)
      isProgrammaticScroll = false
    }
  }

  // User scrolling the timeline scrubs playhead frame-precisely
  val latestOnSeek by rememberUpdatedState(onSeekTo)
  val latestOnPause by rememberUpdatedState(onPause)
  val latestIsPlaying by rememberUpdatedState(isPlaying)
  val latestPxPerMs by rememberUpdatedState(pxPerMs)
  val latestTotalMs by rememberUpdatedState(totalDurationMs)

  LaunchedEffect(hScrollState) {
    snapshotFlow { hScrollState.isScrollInProgress to hScrollState.value }
      .collect { (scrolling, scrollPx) ->
        if (scrolling && !isProgrammaticScroll) {
          if (latestIsPlaying) latestOnPause()
          val ms = (scrollPx / latestPxPerMs).roundToLong().coerceIn(0L, latestTotalMs)
          latestOnSeek(ms)
        }
      }
  }

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .background(StudioBg)
        .border(1.dp, StudioBorder, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
  ) {
    // Top Zoom & Timecode Mini-Bar
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .height(32.dp)
          .background(StudioSurface)
          .padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "TIMELINE • ${project.fps} FPS",
        style = MaterialTheme.typography.labelSmall,
        color = TextMuted,
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = { dpPerSec = (dpPerSec - 20f).coerceAtLeast(36f) },
          modifier = Modifier.size(30.dp).testTag("timeline_zoom_out"),
        ) {
          Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out timeline", tint = TextSecondary, modifier = Modifier.size(16.dp))
        }
        Text(
          text = "${(dpPerSec / 88f * 100).roundToInt()}%",
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary,
          fontFamily = MonoFontFamily,
        )
        IconButton(
          onClick = { dpPerSec = (dpPerSec + 20f).coerceAtLeast(36f).coerceAtMost(260f) },
          modifier = Modifier.size(30.dp).testTag("timeline_zoom_in"),
        ) {
          Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in timeline", tint = TextSecondary, modifier = Modifier.size(16.dp))
        }
      }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val labelRailWidth = 56.dp
      val trackViewportWidth = (maxWidth - labelRailWidth).coerceAtLeast(120.dp)
      val halfViewport = trackViewportWidth / 2

      Row(modifier = Modifier.fillMaxSize()) {
        // Fixed Left Track Label Column
        Column(
          modifier =
            Modifier.width(labelRailWidth)
              .fillMaxHeight()
              .background(StudioSurface)
              .verticalScroll(vScrollState),
        ) {
          Spacer(modifier = Modifier.height(26.dp)) // Ruler height
          TrackLabelCell("MAIN", Icons.Default.Movie, TrackVideoColor, 42.dp)
          TrackLabelCell("PIP", Icons.Default.Layers, TrackPipColor, 40.dp)
          TrackLabelCell("TEXT", Icons.Default.Title, TrackTextColor, 40.dp)
          TrackLabelCell("FX 1", Icons.Default.AutoFixHigh, TrackShaderColor, 40.dp)
          TrackLabelCell("FX 2", Icons.Default.AutoFixHigh, TrackShaderColor.copy(alpha = 0.8f), 40.dp)
          TrackLabelCell("AUDIO", Icons.Default.Audiotrack, TrackAudioColor, 44.dp)
          Spacer(modifier = Modifier.height(12.dp))
        }

        // Scrollable Multi-Track Tape Area + Fixed Center Playhead
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
              ) {
                onSelect(TimelineSelection.None, false)
              },
        ) {
          Column(
            modifier =
              Modifier.fillMaxSize()
                .horizontalScroll(hScrollState)
                .verticalScroll(vScrollState),
          ) {
            // 1. Time Ruler
            Row(modifier = Modifier.height(26.dp)) {
              Spacer(modifier = Modifier.width(halfViewport))
              TimeRulerCanvas(
                totalDurationMs = totalDurationMs,
                fps = project.fps,
                dpPerSec = dpPerSec,
                widthDp = timelineWidthDp,
              )
              Spacer(modifier = Modifier.width(halfViewport))
            }

            // 2. MAIN Video/Photo Track
            TrackLaneRow(halfViewport, timelineWidthDp, 42.dp) {
              project.mainClips.forEach { clip ->
                val isSelected = selection is TimelineSelection.MainClipSelected && selection.id == clip.id
                DraggableTimelineBlock(
                  startTimeMs = clip.startTimeMs,
                  durationMs = clip.durationMs,
                  pxPerMs = pxPerMs,
                  dpPerSec = dpPerSec,
                  blockColor = TrackVideoColor,
                  isSelected = isSelected,
                  label = clip.name,
                  subLabel = if (clip.isVideo) "VID" else "IMG",
                  onTap = { onSelect(TimelineSelection.MainClipSelected(clip.id), isSelected) },
                  onBeginDrag = onBeginDrag,
                  onMove = { newStart -> onUpdateMainClip(clip.copy(startTimeMs = newStart)) },
                  onTrim = { newStart, newDur ->
                    val delta = newStart - clip.startTimeMs
                    val newTrim = (clip.trimStartMs + delta).coerceAtLeast(0L)
                    onUpdateMainClip(clip.copy(startTimeMs = newStart, durationMs = newDur, trimStartMs = newTrim))
                  },
                )
              }
            }

            // 3. PIP Overlay Track
            TrackLaneRow(halfViewport, timelineWidthDp, 40.dp) {
              project.pipClips.forEach { pip ->
                val isSelected = selection is TimelineSelection.PipClipSelected && selection.id == pip.id
                DraggableTimelineBlock(
                  startTimeMs = pip.startTimeMs,
                  durationMs = pip.durationMs,
                  pxPerMs = pxPerMs,
                  dpPerSec = dpPerSec,
                  blockColor = TrackPipColor,
                  isSelected = isSelected,
                  label = pip.name,
                  subLabel = "PIP",
                  onTap = { onSelect(TimelineSelection.PipClipSelected(pip.id), isSelected) },
                  onBeginDrag = onBeginDrag,
                  onMove = { newStart -> onUpdatePipClip(pip.copy(startTimeMs = newStart)) },
                  onTrim = { newStart, newDur ->
                    val delta = newStart - pip.startTimeMs
                    val newTrim = (pip.trimStartMs + delta).coerceAtLeast(0L)
                    onUpdatePipClip(pip.copy(startTimeMs = newStart, durationMs = newDur, trimStartMs = newTrim))
                  },
                )
              }
            }

            // 4. TEXT & Glow Track
            TrackLaneRow(halfViewport, timelineWidthDp, 40.dp) {
              project.textElements.forEach { el ->
                val isSelected = selection is TimelineSelection.TextSelected && selection.id == el.id
                DraggableTimelineBlock(
                  startTimeMs = el.startTimeMs,
                  durationMs = el.durationMs,
                  pxPerMs = pxPerMs,
                  dpPerSec = dpPerSec,
                  blockColor = TrackTextColor,
                  isSelected = isSelected,
                  label = el.text.ifBlank { "Text" },
                  subLabel = if (el.glowEnabled) "GLOW" else "TXT",
                  onTap = { onSelect(TimelineSelection.TextSelected(el.id), isSelected) },
                  onBeginDrag = onBeginDrag,
                  onMove = { newStart -> onUpdateTextElement(el.copy(startTimeMs = newStart)) },
                  onTrim = { newStart, newDur ->
                    onUpdateTextElement(el.copy(startTimeMs = newStart, durationMs = newDur))
                  },
                )
              }
            }

            // 5. FX 1 Shader Track
            TrackLaneRow(halfViewport, timelineWidthDp, 40.dp) {
              project.shaderEvents.filter { it.trackRow == 0 }.forEach { fx ->
                val isSelected = selection is TimelineSelection.ShaderSelected && selection.id == fx.id
                val spec = ShaderLibrary.get(fx.shaderId)
                val fxSub = formatFxSubLabel(fx, defaultLabel = "FX")
                DraggableTimelineBlock(
                  startTimeMs = fx.startTimeMs,
                  durationMs = fx.durationMs,
                  pxPerMs = pxPerMs,
                  dpPerSec = dpPerSec,
                  blockColor = TrackShaderColor,
                  isSelected = isSelected,
                  label = spec.displayName,
                  subLabel = fxSub,
                  fadeInMs = fx.fadeInMs,
                  fadeOutMs = fx.fadeOutMs,
                  onTap = { onSelect(TimelineSelection.ShaderSelected(fx.id), isSelected) },
                  onBeginDrag = onBeginDrag,
                  onMove = { newStart -> onUpdateShaderEvent(fx.copy(startTimeMs = newStart)) },
                  onTrim = { newStart, newDur ->
                    onUpdateShaderEvent(fx.copy(startTimeMs = newStart, durationMs = newDur))
                  },
                )
              }
            }

            // 6. FX 2 Shader Track (overlapping stackable effects!)
            TrackLaneRow(halfViewport, timelineWidthDp, 40.dp) {
              project.shaderEvents.filter { it.trackRow >= 1 }.forEach { fx ->
                val isSelected = selection is TimelineSelection.ShaderSelected && selection.id == fx.id
                val spec = ShaderLibrary.get(fx.shaderId)
                val fxSub = formatFxSubLabel(fx, defaultLabel = "FX2")
                DraggableTimelineBlock(
                  startTimeMs = fx.startTimeMs,
                  durationMs = fx.durationMs,
                  pxPerMs = pxPerMs,
                  dpPerSec = dpPerSec,
                  blockColor = Color(0xFFC53060),
                  isSelected = isSelected,
                  label = spec.displayName,
                  subLabel = fxSub,
                  fadeInMs = fx.fadeInMs,
                  fadeOutMs = fx.fadeOutMs,
                  onTap = { onSelect(TimelineSelection.ShaderSelected(fx.id), isSelected) },
                  onBeginDrag = onBeginDrag,
                  onMove = { newStart -> onUpdateShaderEvent(fx.copy(startTimeMs = newStart)) },
                  onTrim = { newStart, newDur ->
                    onUpdateShaderEvent(fx.copy(startTimeMs = newStart, durationMs = newDur))
                  },
                )
              }
            }

            // 7. AUDIO Track with real waveform visualization
            TrackLaneRow(halfViewport, timelineWidthDp, 44.dp) {
              project.audioClips.forEach { audio ->
                val isSelected = selection is TimelineSelection.AudioSelected && selection.id == audio.id
                DraggableTimelineBlock(
                  startTimeMs = audio.startTimeMs,
                  durationMs = audio.durationMs,
                  pxPerMs = pxPerMs,
                  dpPerSec = dpPerSec,
                  blockColor = TrackAudioColor,
                  isSelected = isSelected,
                  label = audio.name,
                  subLabel = "AUD",
                  waveform = audio.waveform,
                  onTap = { onSelect(TimelineSelection.AudioSelected(audio.id), isSelected) },
                  onBeginDrag = onBeginDrag,
                  onMove = { newStart -> onUpdateAudioClip(audio.copy(startTimeMs = newStart)) },
                  onTrim = { newStart, newDur ->
                    val delta = newStart - audio.startTimeMs
                    val newTrim = (audio.trimStartMs + delta).coerceAtLeast(0L)
                    onUpdateAudioClip(audio.copy(startTimeMs = newStart, durationMs = newDur, trimStartMs = newTrim))
                  },
                )
              }
            }

            Spacer(modifier = Modifier.height(12.dp))
          }

          // Fixed Center Playhead Needle (CapCut-style center line!)
          Box(
            modifier =
              Modifier.align(Alignment.CenterStart)
                .offset(x = halfViewport - 1.dp)
                .width(2.dp)
                .fillMaxHeight()
                .background(Color.White),
          )
          Box(
            modifier =
              Modifier.align(Alignment.TopStart)
                .offset(x = halfViewport - 5.dp, y = 2.dp)
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(PrismCyan),
          )
        }
      }
    }
  }
}

@Composable
private fun TrackLabelCell(
  title: String,
  icon: ImageVector,
  accent: Color,
  height: Dp,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .height(height)
        .border(0.5.dp, StudioBorder.copy(alpha = 0.5f))
        .padding(horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(14.dp))
    Text(
      text = title,
      fontSize = 9.sp,
      fontWeight = FontWeight.Bold,
      color = TextSecondary,
      maxLines = 1,
    )
  }
}

@Composable
private fun TrackLaneRow(
  halfViewport: Dp,
  timelineWidthDp: Dp,
  height: Dp,
  content: @Composable () -> Unit,
) {
  Row(modifier = Modifier.height(height)) {
    Spacer(modifier = Modifier.width(halfViewport))
    Box(
      modifier =
        Modifier.width(timelineWidthDp)
          .fillMaxHeight()
          .background(StudioSurfaceElevated.copy(alpha = 0.45f))
          .border(0.5.dp, StudioBorder.copy(alpha = 0.35f)),
    ) {
      content()
    }
    Spacer(modifier = Modifier.width(halfViewport))
  }
}

@Composable
private fun TimeRulerCanvas(
  totalDurationMs: Long,
  fps: Int,
  dpPerSec: Float,
  widthDp: Dp,
) {
  val density = LocalDensity.current
  val stepPx = with(density) { (dpPerSec / 4f).dp.toPx() }
  Canvas(modifier = Modifier.width(widthDp).fillMaxHeight().background(StudioSurface)) {
    val totalTicks = (totalDurationMs / 250L).toInt()
    for (i in 0..totalTicks) {
      val x = i * stepPx
      if (x > size.width) break
      val isMajor = i % 4 == 0
      val tickH = if (isMajor) 12.dp.toPx() else 6.dp.toPx()
      drawLine(
        color = if (isMajor) PrismCyan.copy(alpha = 0.7f) else TextMuted.copy(alpha = 0.5f),
        start = Offset(x, size.height - tickH),
        end = Offset(x, size.height),
        strokeWidth = if (isMajor) 2f else 1f,
      )
    }
  }
}

@Composable
private fun DraggableTimelineBlock(
  startTimeMs: Long,
  durationMs: Long,
  pxPerMs: Float,
  dpPerSec: Float,
  blockColor: Color,
  isSelected: Boolean,
  label: String,
  subLabel: String,
  fadeInMs: Long = 0L,
  fadeOutMs: Long = 0L,
  waveform: List<Float> = emptyList(),
  onTap: () -> Unit,
  onBeginDrag: () -> Unit,
  onMove: (Long) -> Unit,
  onTrim: (Long, Long) -> Unit,
) {
  val offsetDp = ((startTimeMs / 1000f) * dpPerSec).dp
  val widthDp = ((durationMs / 1000f) * dpPerSec).dp.coerceAtLeast(28.dp)

  val latestStart by rememberUpdatedState(startTimeMs)
  val latestDur by rememberUpdatedState(durationMs)
  val latestPxPerMs by rememberUpdatedState(pxPerMs)
  val latestOnMove by rememberUpdatedState(onMove)
  val latestOnTrim by rememberUpdatedState(onTrim)
  val latestOnBeginDrag by rememberUpdatedState(onBeginDrag)

  var dragStartMs by remember { mutableLongStateOf(0L) }
  var dragAccumPx by remember { mutableFloatStateOf(0f) }

  Box(
    modifier =
      Modifier.offset(x = offsetDp)
        .width(widthDp)
        .fillMaxHeight()
        .padding(vertical = 3.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(blockColor.copy(alpha = if (isSelected) 0.95f else 0.75f))
        .border(
          width = if (isSelected) 2.dp else 1.dp,
          color = if (isSelected) Color.White else blockColor.copy(alpha = 1f),
          shape = RoundedCornerShape(8.dp),
        )
        .clickable(onClick = onTap)
        .pointerInput(Unit) {
          detectHorizontalDragGestures(
            onDragStart = {
              latestOnBeginDrag()
              dragStartMs = latestStart
              dragAccumPx = 0f
            },
            onHorizontalDrag = { change, dragAmount ->
              change.consume()
              dragAccumPx += dragAmount
              val deltaMs = (dragAccumPx / latestPxPerMs).roundToLong()
              val nextStart = (dragStartMs + deltaMs).coerceAtLeast(0L)
              latestOnMove(nextStart)
            },
          )
        },
  ) {
    // Optional Audio Waveform Visualization
    if (waveform.isNotEmpty()) {
      Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp)) {
        val barCount = waveform.size
        val step = size.width / barCount.coerceAtLeast(1)
        waveform.forEachIndexed { idx, amp ->
          val barH = (amp * size.height).coerceAtLeast(3f)
          val x = idx * step
          drawLine(
            color = Color.White.copy(alpha = 0.55f),
            start = Offset(x, (size.height - barH) / 2f),
            end = Offset(x, (size.height + barH) / 2f),
            strokeWidth = (step * 0.65f).coerceIn(1.5f, 4f),
          )
        }
      }
    }

    // Optional Shader Fade-In / Fade-Out Envelope Overlay
    if (fadeInMs > 0L || fadeOutMs > 0L) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val inRatio = (fadeInMs.toFloat() / latestDur.coerceAtLeast(1L)).coerceIn(0f, 0.45f)
        val outRatio = (fadeOutMs.toFloat() / latestDur.coerceAtLeast(1L)).coerceIn(0f, 0.45f)
        val path =
          Path().apply {
            moveTo(0f, size.height)
            lineTo(size.width * inRatio, 0f)
            lineTo(size.width * (1f - outRatio), 0f)
            lineTo(size.width, size.height)
            close()
          }
        drawPath(path, Color.White.copy(alpha = 0.14f))
      }
    }

    // Label Content
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = if (isSelected) 14.dp else 7.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = subLabel,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = Color.Black.copy(alpha = 0.75f),
        modifier =
          Modifier.clip(RoundedCornerShape(4.dp))
            .background(Color.White.copy(alpha = 0.78f))
            .padding(horizontal = 4.dp, vertical = 1.dp),
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // Left Trim Handle (visible when selected)
    if (isSelected) {
      var trimStartInitial by remember { mutableLongStateOf(0L) }
      var trimDurInitial by remember { mutableLongStateOf(0L) }
      var trimAccum by remember { mutableFloatStateOf(0f) }
      Box(
        modifier =
          Modifier.align(Alignment.CenterStart)
            .width(12.dp)
            .fillMaxHeight()
            .background(Color.White)
            .pointerInput(Unit) {
              detectHorizontalDragGestures(
                onDragStart = {
                  latestOnBeginDrag()
                  trimStartInitial = latestStart
                  trimDurInitial = latestDur
                  trimAccum = 0f
                },
                onHorizontalDrag = { change, dragAmount ->
                  change.consume()
                  trimAccum += dragAmount
                  val deltaMs = (trimAccum / latestPxPerMs).roundToLong()
                  val maxDelta = trimDurInitial - 200L
                  val clampedDelta = deltaMs.coerceIn(-trimStartInitial, maxDelta)
                  latestOnTrim(trimStartInitial + clampedDelta, trimDurInitial - clampedDelta)
                },
              )
            },
        contentAlignment = Alignment.Center,
      ) {
        Box(modifier = Modifier.width(2.dp).height(14.dp).background(StudioBg))
      }

      // Right Trim Handle
      var rDurInitial by remember { mutableLongStateOf(0L) }
      var rAccum by remember { mutableFloatStateOf(0f) }
      Box(
        modifier =
          Modifier.align(Alignment.CenterEnd)
            .width(12.dp)
            .fillMaxHeight()
            .background(Color.White)
            .pointerInput(Unit) {
              detectHorizontalDragGestures(
                onDragStart = {
                  latestOnBeginDrag()
                  rDurInitial = latestDur
                  rAccum = 0f
                },
                onHorizontalDrag = { change, dragAmount ->
                  change.consume()
                  rAccum += dragAmount
                  val deltaMs = (rAccum / latestPxPerMs).roundToLong()
                  val nextDur = (rDurInitial + deltaMs).coerceAtLeast(200L)
                  latestOnTrim(latestStart, nextDur)
                },
              )
            },
        contentAlignment = Alignment.Center,
      ) {
        Box(modifier = Modifier.width(2.dp).height(14.dp).background(StudioBg))
      }
    }
  }
}

fun formatTimecode(ms: Long, fps: Int): String {
  val totalSec = ms / 1000L
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  val remMs = ms % 1000L
  val frame = ((remMs * fps) / 1000L).coerceIn(0L, (fps - 1).toLong())
  return String.format("%02d:%02d.%02d", mins, secs, frame)
}

private fun formatShortNum(v: Float): String {
  val rounded = kotlin.math.round(v * 10f) / 10f
  return if (rounded % 1f == 0f) rounded.toInt().toString() else String.format("%.1f", rounded)
}

private fun formatFxSubLabel(fx: com.example.model.ShaderEventBlock, defaultLabel: String): String {
  val enabledParams = fx.paramIntervals.values.filter { it.enabled }
  return when {
    enabledParams.size == 1 -> {
      val single = enabledParams.first()
      "${formatShortNum(single.start)}→${formatShortNum(single.end)}"
    }
    enabledParams.size > 1 -> "${enabledParams.size}×Interval"
    fx.intervalEnabled -> "${formatShortNum(fx.intervalStart)}→${formatShortNum(fx.intervalEnd)}"
    else -> defaultLabel
  }
}
