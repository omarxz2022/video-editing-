package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ProjectRepository
import com.example.engine.ExportProgress
import com.example.engine.ExportResult
import com.example.engine.PreviewAudioController
import com.example.engine.VideoExporter
import com.example.model.AspectRatioPreset
import com.example.model.AudioTrackClip
import com.example.model.ExportResolution
import com.example.model.MediaClip
import com.example.model.PipBgRemoveMode
import com.example.model.PipClip
import com.example.model.ShaderEventBlock
import com.example.model.TextElement
import com.example.model.TimelineSelection
import com.example.model.VideoProject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class EditorSheet {
  NONE,
  SHADER_PICKER,
  SHADER_PARAMS,
  TEXT_EDITOR,
  PIP_PICKER,
  PIP_PARAMS,
  MAIN_CLIP_PARAMS,
  AUDIO_PARAMS,
  CANVAS_SETTINGS,
  EXPORT_DIALOG,
}

sealed interface ExportUiState {
  data object Idle : ExportUiState
  data class Exporting(val progress: Float, val stage: String) : ExportUiState
  data class Success(val result: ExportResult) : ExportUiState
  data class Error(val message: String) : ExportUiState
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = ProjectRepository(application)
  private val exporter = VideoExporter(application)
  val audioController = PreviewAudioController()

  private val _savedProjects = MutableStateFlow<List<VideoProject>>(emptyList())
  val savedProjects: StateFlow<List<VideoProject>> = _savedProjects.asStateFlow()

  private val _currentProject = MutableStateFlow<VideoProject?>(null)
  val currentProject: StateFlow<VideoProject?> = _currentProject.asStateFlow()

  private val _playheadMs = MutableStateFlow(0L)
  val playheadMs: StateFlow<Long> = _playheadMs.asStateFlow()

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _selection = MutableStateFlow<TimelineSelection>(TimelineSelection.None)
  val selection: StateFlow<TimelineSelection> = _selection.asStateFlow()

  private val _activeSheet = MutableStateFlow(EditorSheet.NONE)
  val activeSheet: StateFlow<EditorSheet> = _activeSheet.asStateFlow()

  private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
  val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

  private val _isImporting = MutableStateFlow(false)
  val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

  private val _toastMessage = MutableStateFlow<String?>(null)
  val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

  private val undoStack = ArrayDeque<VideoProject>()
  private var playbackJob: Job? = null
  private var exportJob: Job? = null
  private var saveJob: Job? = null

  init {
    refreshProjects()
  }

  fun refreshProjects() {
    viewModelScope.launch {
      _savedProjects.value = repository.loadAllProjects()
    }
  }

  fun createBlankProject(
    name: String,
    aspectRatio: AspectRatioPreset,
    fps: Int = 60,
  ) {
    val project = VideoProject(name = name, aspectRatio = aspectRatio, fps = fps)
    openProjectInternal(project)
    persistCurrentProject()
  }

  fun createProjectWithInitialMedia(uri: Uri, aspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16) {
    viewModelScope.launch {
      _isImporting.value = true
      runCatching {
        val info = repository.importMediaToOfflineStorage(uri)
        val clip =
          MediaClip(
            name = info.name,
            localPath = info.localPath,
            isVideo = info.isVideo,
            startTimeMs = 0L,
            durationMs = info.durationMs,
            sourceDurationMs = info.durationMs,
          )
        VideoProject(
          name = info.name.substringBeforeLast('.').ifBlank { "New Edit" },
          aspectRatio = aspectRatio,
          fps = 60,
          mainClips = listOf(clip),
        )
      }.onSuccess { project ->
        openProjectInternal(project)
        persistCurrentProject()
      }.onFailure { err ->
        _toastMessage.value = "Failed to import media: ${err.message}"
      }
      _isImporting.value = false
    }
  }

  fun openProject(project: VideoProject) {
    openProjectInternal(project)
  }

  private fun openProjectInternal(project: VideoProject) {
    pause()
    undoStack.clear()
    _currentProject.value = project
    _playheadMs.value = 0L
    _selection.value = TimelineSelection.None
    _activeSheet.value = EditorSheet.NONE
  }

  fun closeProject() {
    pause()
    persistCurrentProjectImmediate()
    _currentProject.value = null
    _selection.value = TimelineSelection.None
    _activeSheet.value = EditorSheet.NONE
    refreshProjects()
  }

  fun deleteProject(projectId: String) {
    viewModelScope.launch {
      repository.deleteProject(projectId)
      refreshProjects()
    }
  }

  fun clearToast() {
    _toastMessage.value = null
  }

  fun togglePlayPause() {
    if (_isPlaying.value) {
      pause()
    } else {
      play()
    }
  }

  fun play() {
    val project = _currentProject.value ?: return
    if (_isPlaying.value) return
    val total = project.totalDurationMs
    if (_playheadMs.value >= total - 20L) {
      _playheadMs.value = 0L
    }
    _isPlaying.value = true
    playbackJob?.cancel()
    playbackJob =
      viewModelScope.launch {
        var lastTickNs = System.nanoTime()
        while (isActive && _isPlaying.value) {
          val proj = _currentProject.value ?: break
          val nowNs = System.nanoTime()
          val deltaMs = ((nowNs - lastTickNs) / 1_000_000L).coerceIn(1L, 80L)
          lastTickNs = nowNs
          val next = _playheadMs.value + deltaMs
          if (next >= proj.totalDurationMs) {
            _playheadMs.value = 0L
          } else {
            _playheadMs.value = next
          }
          audioController.sync(proj, _playheadMs.value, playing = true)
          delay(16L)
        }
      }
  }

  fun pause() {
    _isPlaying.value = false
    playbackJob?.cancel()
    playbackJob = null
    audioController.pauseAll()
  }

  fun seekTo(ms: Long) {
    val proj = _currentProject.value ?: return
    val clamped = ms.coerceIn(0L, proj.totalDurationMs)
    _playheadMs.value = clamped
    if (_isPlaying.value) {
      audioController.sync(proj, clamped, playing = true)
    }
  }

  fun stepFrame(deltaFrames: Int) {
    pause()
    val proj = _currentProject.value ?: return
    val frameMs = (1000f / proj.fps.coerceAtLeast(1)).toLong().coerceAtLeast(1L)
    seekTo(_playheadMs.value + deltaFrames * frameMs)
  }

  fun openSheet(sheet: EditorSheet) {
    _activeSheet.value = sheet
  }

  fun select(sel: TimelineSelection, openInspector: Boolean = false) {
    _selection.value = sel
    if (openInspector) {
      _activeSheet.value =
        when (sel) {
          TimelineSelection.None -> EditorSheet.NONE
          is TimelineSelection.MainClipSelected -> EditorSheet.MAIN_CLIP_PARAMS
          is TimelineSelection.PipClipSelected -> EditorSheet.PIP_PARAMS
          is TimelineSelection.TextSelected -> EditorSheet.TEXT_EDITOR
          is TimelineSelection.ShaderSelected -> EditorSheet.SHADER_PARAMS
          is TimelineSelection.AudioSelected -> EditorSheet.AUDIO_PARAMS
        }
    }
  }

  fun importMainMedia(uri: Uri) {
    val proj = _currentProject.value ?: return
    viewModelScope.launch {
      _isImporting.value = true
      runCatching { repository.importMediaToOfflineStorage(uri) }
        .onSuccess { info ->
          val startAt = proj.mainClips.maxOfOrNull { it.endTimeMs } ?: 0L
          val clip =
            MediaClip(
              name = info.name,
              localPath = info.localPath,
              isVideo = info.isVideo,
              startTimeMs = startAt,
              durationMs = info.durationMs,
              sourceDurationMs = info.durationMs,
            )
          mutateProject(recordUndo = true) { it.copy(mainClips = it.mainClips + clip) }
          _selection.value = TimelineSelection.MainClipSelected(clip.id)
        }
        .onFailure { _toastMessage.value = "Import failed: ${it.message}" }
      _isImporting.value = false
    }
  }

  fun importPipMedia(
    uri: Uri,
    bgRemoveEnabled: Boolean = false,
    bgRemoveMode: PipBgRemoveMode = PipBgRemoveMode.AUTO,
  ) {
    val proj = _currentProject.value ?: return
    viewModelScope.launch {
      _isImporting.value = true
      runCatching { repository.importMediaToOfflineStorage(uri) }
        .onSuccess { info ->
          val startAt = _playheadMs.value.coerceAtMost((proj.totalDurationMs - 500L).coerceAtLeast(0L))
          val clip =
            PipClip(
              name = info.name,
              localPath = info.localPath,
              isVideo = info.isVideo,
              startTimeMs = startAt,
              durationMs = info.durationMs.coerceAtMost(6000L).coerceAtLeast(1500L),
              sourceDurationMs = info.durationMs,
              borderWidth = if (bgRemoveEnabled) 0f else 2f,
              bgRemoveEnabled = bgRemoveEnabled,
              bgRemoveMode = bgRemoveMode,
            )
          mutateProject(recordUndo = true) { it.copy(pipClips = it.pipClips + clip) }
          select(TimelineSelection.PipClipSelected(clip.id), openInspector = true)
        }
        .onFailure { _toastMessage.value = "PIP import failed: ${it.message}" }
      _isImporting.value = false
    }
  }

  fun importAudio(uri: Uri) {
    val proj = _currentProject.value ?: return
    viewModelScope.launch {
      _isImporting.value = true
      runCatching { repository.importMediaToOfflineStorage(uri, forceAudio = true) }
        .onSuccess { info ->
          val startAt = _playheadMs.value.coerceAtMost(proj.totalDurationMs)
          val clip =
            AudioTrackClip(
              name = info.name,
              localPath = info.localPath,
              startTimeMs = startAt,
              durationMs = info.durationMs,
              sourceDurationMs = info.durationMs,
              waveform = info.waveform,
            )
          mutateProject(recordUndo = true) { it.copy(audioClips = it.audioClips + clip) }
          select(TimelineSelection.AudioSelected(clip.id), openInspector = false)
        }
        .onFailure { _toastMessage.value = "Audio import failed: ${it.message}" }
      _isImporting.value = false
    }
  }

  fun addTextElement() {
    val startAt = _playheadMs.value
    val el = TextElement(startTimeMs = startAt, durationMs = 3000L)
    mutateProject(recordUndo = true) { it.copy(textElements = it.textElements + el) }
    select(TimelineSelection.TextSelected(el.id), openInspector = true)
  }

  fun addShaderEvent(shaderId: String) {
    val proj = _currentProject.value ?: return
    val startAt = _playheadMs.value
    val duration = 2400L
    val row0Busy =
      proj.shaderEvents.any {
        it.trackRow == 0 && !(startAt + duration <= it.startTimeMs || startAt >= it.endTimeMs)
      }
    val row = if (row0Busy) 1 else 0
    val block =
      ShaderEventBlock(
        shaderId = shaderId,
        trackRow = row,
        startTimeMs = startAt,
        durationMs = duration,
      )
    mutateProject(recordUndo = true) { it.copy(shaderEvents = it.shaderEvents + block) }
    select(TimelineSelection.ShaderSelected(block.id), openInspector = true)
  }

  fun updateMainClip(updated: MediaClip, recordUndo: Boolean = false) {
    mutateProject(recordUndo) { p ->
      p.copy(mainClips = p.mainClips.map { if (it.id == updated.id) updated else it })
    }
  }

  fun updatePipClip(updated: PipClip, recordUndo: Boolean = false) {
    mutateProject(recordUndo) { p ->
      p.copy(pipClips = p.pipClips.map { if (it.id == updated.id) updated else it })
    }
  }

  fun updateTextElement(updated: TextElement, recordUndo: Boolean = false) {
    mutateProject(recordUndo) { p ->
      p.copy(textElements = p.textElements.map { if (it.id == updated.id) updated else it })
    }
  }

  fun updateShaderEvent(updated: ShaderEventBlock, recordUndo: Boolean = false) {
    mutateProject(recordUndo) { p ->
      p.copy(shaderEvents = p.shaderEvents.map { if (it.id == updated.id) updated else it })
    }
  }

  fun updateAudioClip(updated: AudioTrackClip, recordUndo: Boolean = false) {
    mutateProject(recordUndo) { p ->
      p.copy(audioClips = p.audioClips.map { if (it.id == updated.id) updated else it })
    }
  }

  fun updateCanvasSettings(
    aspectRatio: AspectRatioPreset,
    fps: Int,
    bgColorArgb: Long,
    bgAffectedByEffects: Boolean,
    bgAllowedEffectIds: Set<String>?,
    minDurationMs: Long,
  ) {
    mutateProject(recordUndo = true) {
      it.copy(
        aspectRatio = aspectRatio,
        fps = fps,
        backgroundColorArgb = bgColorArgb,
        bgAffectedByEffects = bgAffectedByEffects,
        bgAllowedEffectIds = bgAllowedEffectIds,
        minCanvasDurationMs = minDurationMs.coerceIn(2000L, 600_000L),
      )
    }
  }

  fun pushUndoSnapshot() {
    val proj = _currentProject.value ?: return
    if (undoStack.size >= 30) undoStack.removeFirst()
    undoStack.addLast(proj)
  }

  val canUndo: Boolean
    get() = undoStack.isNotEmpty()

  fun undo() {
    val prev = undoStack.removeLastOrNull() ?: return
    _currentProject.value = prev
    _selection.value = TimelineSelection.None
    _activeSheet.value = EditorSheet.NONE
    persistCurrentProject()
  }

  fun splitSelectedAtPlayhead() {
    val t = _playheadMs.value
    when (val sel = _selection.value) {
      is TimelineSelection.MainClipSelected -> {
        val c = _currentProject.value?.mainClips?.find { it.id == sel.id } ?: return
        if (t <= c.startTimeMs + 150 || t >= c.endTimeMs - 150) return
        val firstDur = t - c.startTimeMs
        val secondDur = c.durationMs - firstDur
        val first = c.copy(durationMs = firstDur)
        val second = c.copy(
          id = java.util.UUID.randomUUID().toString(),
          startTimeMs = t,
          durationMs = secondDur,
          trimStartMs = c.trimStartMs + firstDur,
        )
        mutateProject(recordUndo = true) { p ->
          p.copy(mainClips = p.mainClips.flatMap { if (it.id == c.id) listOf(first, second) else listOf(it) })
        }
      }
      is TimelineSelection.PipClipSelected -> {
        val c = _currentProject.value?.pipClips?.find { it.id == sel.id } ?: return
        if (t <= c.startTimeMs + 150 || t >= c.endTimeMs - 150) return
        val firstDur = t - c.startTimeMs
        val secondDur = c.durationMs - firstDur
        val first = c.copy(durationMs = firstDur)
        val second = c.copy(
          id = java.util.UUID.randomUUID().toString(),
          startTimeMs = t,
          durationMs = secondDur,
          trimStartMs = c.trimStartMs + firstDur,
        )
        mutateProject(recordUndo = true) { p ->
          p.copy(pipClips = p.pipClips.flatMap { if (it.id == c.id) listOf(first, second) else listOf(it) })
        }
      }
      is TimelineSelection.TextSelected -> {
        val c = _currentProject.value?.textElements?.find { it.id == sel.id } ?: return
        if (t <= c.startTimeMs + 150 || t >= c.endTimeMs - 150) return
        val firstDur = t - c.startTimeMs
        val secondDur = c.durationMs - firstDur
        val first = c.copy(durationMs = firstDur)
        val second = c.copy(id = java.util.UUID.randomUUID().toString(), startTimeMs = t, durationMs = secondDur)
        mutateProject(recordUndo = true) { p ->
          p.copy(textElements = p.textElements.flatMap { if (it.id == c.id) listOf(first, second) else listOf(it) })
        }
      }
      is TimelineSelection.ShaderSelected -> {
        val c = _currentProject.value?.shaderEvents?.find { it.id == sel.id } ?: return
        if (t <= c.startTimeMs + 150 || t >= c.endTimeMs - 150) return
        val firstDur = t - c.startTimeMs
        val secondDur = c.durationMs - firstDur
        val progressAtSplit = c.intervalProgressAt(t)
        val midVal = c.currentIntervalValueAt(t)
        val firstParamIntervals =
          c.paramIntervals.mapValues { (_, pi) ->
            if (!pi.enabled) pi
            else pi.copy(end = pi.start + (pi.end - pi.start) * progressAtSplit)
          }
        val secondParamIntervals =
          c.paramIntervals.mapValues { (_, pi) ->
            if (!pi.enabled) pi
            else pi.copy(start = pi.start + (pi.end - pi.start) * progressAtSplit)
          }
        val first =
          if (c.intervalEnabled) {
            c.copy(durationMs = firstDur, intervalEnd = midVal, paramIntervals = firstParamIntervals)
          } else {
            c.copy(durationMs = firstDur, paramIntervals = firstParamIntervals)
          }
        val second =
          if (c.intervalEnabled) {
            c.copy(
              id = java.util.UUID.randomUUID().toString(),
              startTimeMs = t,
              durationMs = secondDur,
              intervalStart = midVal,
              paramIntervals = secondParamIntervals,
            )
          } else {
            c.copy(
              id = java.util.UUID.randomUUID().toString(),
              startTimeMs = t,
              durationMs = secondDur,
              paramIntervals = secondParamIntervals,
            )
          }
        mutateProject(recordUndo = true) { p ->
          val addIdIfPresent = { ids: Set<String>? ->
            if (ids != null && c.id in ids) ids + second.id else ids
          }
          p.copy(
            bgAllowedEffectIds = addIdIfPresent(p.bgAllowedEffectIds),
            mainClips = p.mainClips.map { it.copy(allowedEffectIds = addIdIfPresent(it.allowedEffectIds)) },
            pipClips = p.pipClips.map { it.copy(allowedEffectIds = addIdIfPresent(it.allowedEffectIds)) },
            textElements = p.textElements.map { it.copy(allowedEffectIds = addIdIfPresent(it.allowedEffectIds)) },
            shaderEvents = p.shaderEvents.flatMap { if (it.id == c.id) listOf(first, second) else listOf(it) },
          )
        }
      }
      is TimelineSelection.AudioSelected -> {
        val c = _currentProject.value?.audioClips?.find { it.id == sel.id } ?: return
        if (t <= c.startTimeMs + 150 || t >= c.endTimeMs - 150) return
        val firstDur = t - c.startTimeMs
        val secondDur = c.durationMs - firstDur
        val first = c.copy(durationMs = firstDur)
        val second = c.copy(
          id = java.util.UUID.randomUUID().toString(),
          startTimeMs = t,
          durationMs = secondDur,
          trimStartMs = c.trimStartMs + firstDur,
        )
        mutateProject(recordUndo = true) { p ->
          p.copy(audioClips = p.audioClips.flatMap { if (it.id == c.id) listOf(first, second) else listOf(it) })
        }
      }
      TimelineSelection.None -> Unit
    }
  }

  fun duplicateSelected() {
    when (val sel = _selection.value) {
      is TimelineSelection.MainClipSelected -> {
        val c = _currentProject.value?.mainClips?.find { it.id == sel.id } ?: return
        val copy = c.copy(id = java.util.UUID.randomUUID().toString(), startTimeMs = c.endTimeMs)
        mutateProject(recordUndo = true) { it.copy(mainClips = it.mainClips + copy) }
        _selection.value = TimelineSelection.MainClipSelected(copy.id)
      }
      is TimelineSelection.PipClipSelected -> {
        val c = _currentProject.value?.pipClips?.find { it.id == sel.id } ?: return
        val copy = c.copy(id = java.util.UUID.randomUUID().toString(), startTimeMs = c.endTimeMs)
        mutateProject(recordUndo = true) { it.copy(pipClips = it.pipClips + copy) }
        _selection.value = TimelineSelection.PipClipSelected(copy.id)
      }
      is TimelineSelection.TextSelected -> {
        val c = _currentProject.value?.textElements?.find { it.id == sel.id } ?: return
        val copy = c.copy(id = java.util.UUID.randomUUID().toString(), startTimeMs = c.endTimeMs)
        mutateProject(recordUndo = true) { it.copy(textElements = it.textElements + copy) }
        _selection.value = TimelineSelection.TextSelected(copy.id)
      }
      is TimelineSelection.ShaderSelected -> {
        val c = _currentProject.value?.shaderEvents?.find { it.id == sel.id } ?: return
        val copy = c.copy(id = java.util.UUID.randomUUID().toString(), startTimeMs = c.endTimeMs)
        mutateProject(recordUndo = true) { it.copy(shaderEvents = it.shaderEvents + copy) }
        _selection.value = TimelineSelection.ShaderSelected(copy.id)
      }
      is TimelineSelection.AudioSelected -> {
        val c = _currentProject.value?.audioClips?.find { it.id == sel.id } ?: return
        val copy = c.copy(id = java.util.UUID.randomUUID().toString(), startTimeMs = c.endTimeMs)
        mutateProject(recordUndo = true) { it.copy(audioClips = it.audioClips + copy) }
        _selection.value = TimelineSelection.AudioSelected(copy.id)
      }
      TimelineSelection.None -> Unit
    }
  }

  fun deleteSelected() {
    when (val sel = _selection.value) {
      is TimelineSelection.MainClipSelected ->
        mutateProject(recordUndo = true) { p -> p.copy(mainClips = p.mainClips.filterNot { it.id == sel.id }) }
      is TimelineSelection.PipClipSelected ->
        mutateProject(recordUndo = true) { p -> p.copy(pipClips = p.pipClips.filterNot { it.id == sel.id }) }
      is TimelineSelection.TextSelected ->
        mutateProject(recordUndo = true) { p -> p.copy(textElements = p.textElements.filterNot { it.id == sel.id }) }
      is TimelineSelection.ShaderSelected ->
        mutateProject(recordUndo = true) { p ->
          val removeId = { ids: Set<String>? -> ids?.minus(sel.id) }
          p.copy(
            bgAllowedEffectIds = removeId(p.bgAllowedEffectIds),
            mainClips = p.mainClips.map { it.copy(allowedEffectIds = removeId(it.allowedEffectIds)) },
            pipClips = p.pipClips.map { it.copy(allowedEffectIds = removeId(it.allowedEffectIds)) },
            textElements = p.textElements.map { it.copy(allowedEffectIds = removeId(it.allowedEffectIds)) },
            shaderEvents = p.shaderEvents.filterNot { it.id == sel.id },
          )
        }
      is TimelineSelection.AudioSelected ->
        mutateProject(recordUndo = true) { p -> p.copy(audioClips = p.audioClips.filterNot { it.id == sel.id }) }
      TimelineSelection.None -> Unit
    }
    _selection.value = TimelineSelection.None
    _activeSheet.value = EditorSheet.NONE
  }

  fun startExport(resolution: ExportResolution, fps: Int) {
    val proj = _currentProject.value ?: return
    pause()
    exportJob?.cancel()
    exportJob =
      viewModelScope.launch {
        _exportState.value = ExportUiState.Exporting(0f, "Preparing offline render...")
        runCatching {
          exporter.exportToGallery(proj, resolution, fps) { prog: ExportProgress ->
            _exportState.value = ExportUiState.Exporting(prog.progress, prog.stage)
          }
        }.onSuccess { res ->
          _exportState.value = ExportUiState.Success(res)
        }.onFailure { err ->
          _exportState.value = ExportUiState.Error(err.message ?: "Export failed")
        }
      }
  }

  fun cancelExport() {
    exportJob?.cancel()
    exportJob = null
    _exportState.value = ExportUiState.Idle
  }

  fun resetExportState() {
    _exportState.value = ExportUiState.Idle
    _activeSheet.value = EditorSheet.NONE
  }

  private fun mutateProject(recordUndo: Boolean, transform: (VideoProject) -> VideoProject) {
    val current = _currentProject.value ?: return
    if (recordUndo) {
      if (undoStack.size >= 30) undoStack.removeFirst()
      undoStack.addLast(current)
    }
    _currentProject.value = transform(current)
    persistCurrentProject()
  }

  private fun persistCurrentProject() {
    saveJob?.cancel()
    saveJob =
      viewModelScope.launch {
        delay(300L)
        _currentProject.value?.let { repository.saveProject(it) }
      }
  }

  private fun persistCurrentProjectImmediate() {
    saveJob?.cancel()
    _currentProject.value?.let { proj ->
      viewModelScope.launch { repository.saveProject(proj) }
    }
  }

  override fun onCleared() {
    super.onCleared()
    pause()
    audioController.release()
  }
}
