package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.engine.VideoPreviewRenderer
import com.example.model.PipBgRemoveMode
import com.example.model.TimelineSelection
import com.example.model.VideoProject
import com.example.shader.ShaderLibrary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PrismAmber
import com.example.ui.theme.PrismCrimson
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
import com.example.viewmodel.EditorSheet
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.ExportUiState

@Composable
fun StudioEditorScreen(
  project: VideoProject,
  playheadMs: Long,
  isPlaying: Boolean,
  selection: TimelineSelection,
  activeSheet: EditorSheet,
  exportState: ExportUiState,
  isImporting: Boolean,
  viewModel: EditorViewModel,
) {
  BackHandler {
    if (activeSheet != EditorSheet.NONE) {
      viewModel.openSheet(EditorSheet.NONE)
    } else {
      viewModel.closeProject()
    }
  }

  var pendingPipBgRemove by remember { mutableStateOf(false) }
  var pendingPipBgRemoveMode by remember { mutableStateOf(PipBgRemoveMode.AUTO) }

  val mainMediaPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) viewModel.importMainMedia(uri)
    }
  val pipMediaPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        viewModel.importPipMedia(uri, pendingPipBgRemove, pendingPipBgRemoveMode)
      }
    }
  val audioPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) viewModel.importAudio(uri)
    }

  val context = LocalContext.current
  val glViewRef = remember { mutableListOf<GlPreviewTextureView>() }
  val renderer = remember {
    VideoPreviewRenderer(context.applicationContext) {
      glViewRef.firstOrNull()?.requestRenderFrame()
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      glViewRef.firstOrNull()?.release()
      glViewRef.clear()
    }
  }

  LaunchedEffect(project, playheadMs, isPlaying) {
    renderer.updateState(project, playheadMs, isPlaying)
    glViewRef.firstOrNull()?.let { gl ->
      gl.setContinuousRender(isPlaying)
      gl.requestRenderFrame()
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(StudioBg)
        .statusBarsPadding(),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // 1. Top Studio Header Bar
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .height(52.dp)
            .background(StudioSurface)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { viewModel.closeProject() },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
            tint = TextPrimary,
          )
        }

        Column(modifier = Modifier.weight(1f).clickable { viewModel.openSheet(EditorSheet.CANVAS_SETTINGS) }) {
          Text(
            text = project.name,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${project.aspectRatio.label} • ${project.fps} FPS • Tap for canvas",
            style = MaterialTheme.typography.labelSmall,
            color = PrismCyan,
          )
        }

        IconButton(
          onClick = { viewModel.undo() },
          enabled = viewModel.canUndo,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_undo_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Undo,
            contentDescription = stringResource(R.string.cd_undo),
            tint = if (viewModel.canUndo) TextPrimary else TextMuted,
          )
        }

        Button(
          onClick = { viewModel.openSheet(EditorSheet.EXPORT_DIALOG) },
          colors = ButtonDefaults.buttonColors(containerColor = PrismCyan, contentColor = StudioBg),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.height(36.dp).testTag("editor_export_button"),
        ) {
          Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(stringResource(R.string.export_video), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
      }

      // 2. Real-Time 60 FPS OpenGL Preview Viewport (+ touch drag for selected Text or PIP)
      val latestSelection by rememberUpdatedState(selection)
      val latestProject by rememberUpdatedState(project)
      val canvasSize = remember { mutableListOf(IntSize(1, 1)) }

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .weight(0.42f)
            .background(Color(0xFF06070B))
            .onSizeChanged { canvasSize[0] = it }
            .pointerInput(Unit) {
              detectDragGestures(
                onDragStart = {
                  if (latestSelection is TimelineSelection.TextSelected ||
                    latestSelection is TimelineSelection.PipClipSelected
                  ) {
                    viewModel.pushUndoSnapshot()
                  }
                },
                onDrag = { change, dragAmount ->
                  val sz = canvasSize[0]
                  if (sz.width <= 0 || sz.height <= 0) return@detectDragGestures
                  val dx = dragAmount.x / sz.width.toFloat()
                  val dy = dragAmount.y / sz.height.toFloat()
                  when (val sel = latestSelection) {
                    is TimelineSelection.TextSelected -> {
                      change.consume()
                      latestProject.textElements.find { it.id == sel.id }?.let { el ->
                        viewModel.updateTextElement(
                          el.copy(
                            posX = (el.posX + dx).coerceIn(0.05f, 0.95f),
                            posY = (el.posY + dy).coerceIn(0.05f, 0.95f),
                          ),
                        )
                      }
                    }
                    is TimelineSelection.PipClipSelected -> {
                      change.consume()
                      latestProject.pipClips.find { it.id == sel.id }?.let { pip ->
                        viewModel.updatePipClip(
                          pip.copy(
                            posX = (pip.posX + dx).coerceIn(0.05f, 0.95f),
                            posY = (pip.posY + dy).coerceIn(0.05f, 0.95f),
                          ),
                        )
                      }
                    }
                    else -> Unit
                  }
                },
              )
            },
        contentAlignment = Alignment.Center,
      ) {
        AndroidView(
          modifier = Modifier.fillMaxSize(),
          factory = { ctx ->
            GlPreviewTextureView(ctx, renderer).also { view ->
              glViewRef.clear()
              glViewRef.add(view)
            }
          },
        )

        if (selection is TimelineSelection.TextSelected || selection is TimelineSelection.PipClipSelected) {
          Box(
            modifier =
              Modifier.align(Alignment.TopCenter)
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text(
              text = "Drag preview to move • Tap block again to edit",
              fontSize = 11.sp,
              color = PrismCyan,
            )
          }
        }
      }

      // 3. Transport & Frame-Step Control Bar
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .height(46.dp)
            .background(StudioSurface)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "${formatTimecode(playheadMs, project.fps)} / ${formatTimecode(project.totalDurationMs, project.fps)}",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = MonoFontFamily,
          color = TextPrimary,
        )

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = { viewModel.stepFrame(-1) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("prev_frame_button"),
          ) {
            Icon(
              imageVector = Icons.Default.SkipPrevious,
              contentDescription = stringResource(R.string.cd_prev_frame),
              tint = TextSecondary,
            )
          }

          Box(
            modifier =
              Modifier.size(38.dp)
                .clip(CircleShape)
                .background(PrismCyan)
                .clickable { viewModel.togglePlayPause() }
                .testTag("play_pause_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
              contentDescription = stringResource(R.string.cd_play_pause),
              tint = StudioBg,
            )
          }

          IconButton(
            onClick = { viewModel.stepFrame(1) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("next_frame_button"),
          ) {
            Icon(
              imageVector = Icons.Default.SkipNext,
              contentDescription = stringResource(R.string.cd_next_frame),
              tint = TextSecondary,
            )
          }
        }

        // Active FX count indicator
        val activeFxCount = project.shaderEvents.count { playheadMs in it.startTimeMs..it.endTimeMs }
        Text(
          text = if (activeFxCount > 0) "$activeFxCount FX LIVE" else "0 FX",
          style = MaterialTheme.typography.labelSmall,
          color = if (activeFxCount > 0) PrismCrimson else TextMuted,
        )
      }

      // 4. CapCut-Style Stacked Horizontal Multi-Track Timeline
      MultiTrackTimeline(
        project = project,
        playheadMs = playheadMs,
        isPlaying = isPlaying,
        selection = selection,
        onSeekTo = { viewModel.seekTo(it) },
        onPause = { viewModel.pause() },
        onSelect = { sel, open -> viewModel.select(sel, open) },
        onBeginDrag = { viewModel.pushUndoSnapshot() },
        onUpdateMainClip = { viewModel.updateMainClip(it) },
        onUpdatePipClip = { viewModel.updatePipClip(it) },
        onUpdateTextElement = { viewModel.updateTextElement(it) },
        onUpdateShaderEvent = { viewModel.updateShaderEvent(it) },
        onUpdateAudioClip = { viewModel.updateAudioClip(it) },
        modifier = Modifier.fillMaxWidth().weight(0.58f),
      )

      // 5. Contextual Block Actions OR Bottom Creation Dock (with navigationBarsPadding!)
      if (selection !is TimelineSelection.None) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(StudioSurfaceElevated)
              .border(0.5.dp, StudioBorder)
              .navigationBarsPadding()
              .padding(horizontal = 8.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DockActionButton(
            icon = Icons.Default.Tune,
            label = "Edit",
            tint = PrismCyan,
            testTag = "action_edit_selected",
            onClick = { viewModel.select(selection, openInspector = true) },
          )
          DockActionButton(
            icon = Icons.Default.ContentCut,
            label = "Split",
            tint = TextPrimary,
            testTag = "action_split_selected",
            onClick = { viewModel.splitSelectedAtPlayhead() },
          )
          DockActionButton(
            icon = Icons.Default.ContentCopy,
            label = "Duplicate",
            tint = TextPrimary,
            testTag = "action_duplicate_selected",
            onClick = { viewModel.duplicateSelected() },
          )
          DockActionButton(
            icon = Icons.Default.DeleteOutline,
            label = "Delete",
            tint = PrismAmber,
            testTag = "action_delete_selected",
            onClick = { viewModel.deleteSelected() },
          )
        }
      } else {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(StudioSurface)
              .border(0.5.dp, StudioBorder)
              .navigationBarsPadding()
              .padding(horizontal = 4.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DockActionButton(
            icon = Icons.Default.AddPhotoAlternate,
            label = "Media",
            tint = TrackVideoColor,
            testTag = "dock_add_media",
            onClick = {
              mainMediaPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
              )
            },
          )
          DockActionButton(
            icon = Icons.Default.Layers,
            label = "PIP",
            tint = TrackPipColor,
            testTag = "dock_add_pip",
            onClick = { viewModel.openSheet(EditorSheet.PIP_PICKER) },
          )
          DockActionButton(
            icon = Icons.Default.Title,
            label = "Text",
            tint = TrackTextColor,
            testTag = "dock_add_text",
            onClick = { viewModel.addTextElement() },
          )
          DockActionButton(
            icon = Icons.Default.AutoFixHigh,
            label = "FX / ${ShaderLibrary.allShaders.size}",
            tint = TrackShaderColor,
            testTag = "dock_add_fx",
            onClick = { viewModel.openSheet(EditorSheet.SHADER_PICKER) },
          )
          DockActionButton(
            icon = Icons.Default.Audiotrack,
            label = "Audio",
            tint = TrackAudioColor,
            testTag = "dock_add_audio",
            onClick = { audioPicker.launch(arrayOf("audio/*")) },
          )
        }
      }
    }

    if (isImporting) {
      Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          CircularProgressIndicator(color = PrismCyan)
          Spacer(modifier = Modifier.height(10.dp))
          Text("Importing offline clip...", color = TextPrimary)
        }
      }
    }
  }

  // Inspector Bottom Sheets & Export Dialog
  when (activeSheet) {
    EditorSheet.NONE -> Unit
    EditorSheet.SHADER_PICKER -> {
      ShaderPickerSheet(
        onSelectShader = { shaderId -> viewModel.addShaderEvent(shaderId) },
        onDismiss = { viewModel.openSheet(EditorSheet.NONE) },
      )
    }
    EditorSheet.SHADER_PARAMS -> {
      val sel = selection as? TimelineSelection.ShaderSelected
      val block = sel?.let { s -> project.shaderEvents.find { it.id == s.id } }
      if (block != null) {
        ShaderParamsSheet(
          block = block,
          playheadMs = playheadMs,
          onUpdate = { viewModel.updateShaderEvent(it) },
          onDismiss = { viewModel.openSheet(EditorSheet.NONE) },
        )
      }
    }
    EditorSheet.TEXT_EDITOR -> {
      val sel = selection as? TimelineSelection.TextSelected
      val el = sel?.let { s -> project.textElements.find { it.id == s.id } }
      if (el != null) {
        TextEditorSheet(
          element = el,
          shaderEvents = project.shaderEvents,
          onUpdate = { viewModel.updateTextElement(it) },
          onDismiss = { viewModel.openSheet(EditorSheet.NONE) },
        )
      }
    }
    EditorSheet.PIP_PICKER -> {
      PipImportSheet(
        bgRemoveEnabled = pendingPipBgRemove,
        bgRemoveMode = pendingPipBgRemoveMode,
        onToggleBgRemove = { pendingPipBgRemove = it },
        onSelectMode = { pendingPipBgRemoveMode = it },
        onChooseMedia = {
          viewModel.openSheet(EditorSheet.NONE)
          pipMediaPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
          )
        },
        onDismiss = { viewModel.openSheet(EditorSheet.NONE) },
      )
    }
    EditorSheet.PIP_PARAMS -> {
      val sel = selection as? TimelineSelection.PipClipSelected
      val pip = sel?.let { s -> project.pipClips.find { it.id == s.id } }
      if (pip != null) {
        PipParamsSheet(
          pip = pip,
          shaderEvents = project.shaderEvents,
          onUpdate = { viewModel.updatePipClip(it) },
          onDismiss = { viewModel.openSheet(EditorSheet.NONE) },
        )
      }
    }
    EditorSheet.MAIN_CLIP_PARAMS -> {
      val sel = selection as? TimelineSelection.MainClipSelected
      val clip = sel?.let { s -> project.mainClips.find { it.id == s.id } }
      if (clip != null) {
        MainClipParamsSheet(
          clip = clip,
          shaderEvents = project.shaderEvents,
          onUpdate = { viewModel.updateMainClip(it) },
          onDismiss = { viewModel.openSheet(EditorSheet.NONE) },
        )
      }
    }
    EditorSheet.AUDIO_PARAMS -> {
      val sel = selection as? TimelineSelection.AudioSelected
      val clip = sel?.let { s -> project.audioClips.find { it.id == s.id } }
      if (clip != null) {
        AudioParamsSheet(
          clip = clip,
          onUpdate = { viewModel.updateAudioClip(it) },
          onDismiss = { viewModel.openSheet(EditorSheet.NONE) },
        )
      }
    }
    EditorSheet.CANVAS_SETTINGS -> {
      CanvasSettingsSheet(
        project = project,
        onApply = { ratio, fps, bg, bgFx, bgAllowedIds, dur ->
          viewModel.updateCanvasSettings(ratio, fps, bg, bgFx, bgAllowedIds, dur)
        },
        onDismiss = { viewModel.openSheet(EditorSheet.NONE) },
      )
    }
    EditorSheet.EXPORT_DIALOG -> {
      ExportVideoDialog(
        project = project,
        exportState = exportState,
        onStartExport = { res, fps -> viewModel.startExport(res, fps) },
        onCancel = { viewModel.cancelExport() },
        onDone = { viewModel.resetExportState() },
      )
    }
  }
}

@Composable
private fun DockActionButton(
  icon: ImageVector,
  label: String,
  tint: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  Column(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)
        .testTag(testTag)
        .padding(horizontal = 10.dp, vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
    Spacer(modifier = Modifier.height(2.dp))
    Text(text = label, fontSize = 11.sp, color = TextPrimary, maxLines = 1)
  }
}
