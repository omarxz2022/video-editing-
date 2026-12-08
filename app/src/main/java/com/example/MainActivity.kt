package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ProjectsHomeScreen
import com.example.ui.StudioEditorScreen
import com.example.ui.theme.PrismCutTheme
import com.example.viewmodel.EditorViewModel

class MainActivity : ComponentActivity() {

  private val viewModel: EditorViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PrismCutTheme {
        val projects by viewModel.savedProjects.collectAsStateWithLifecycle()
        val currentProject by viewModel.currentProject.collectAsStateWithLifecycle()
        val playheadMs by viewModel.playheadMs.collectAsStateWithLifecycle()
        val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
        val selection by viewModel.selection.collectAsStateWithLifecycle()
        val activeSheet by viewModel.activeSheet.collectAsStateWithLifecycle()
        val exportState by viewModel.exportState.collectAsStateWithLifecycle()
        val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
        val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

        LaunchedEffect(toastMessage) {
          toastMessage?.let { msg ->
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
          }
        }

        val activeProject = currentProject
        if (activeProject == null) {
          ProjectsHomeScreen(
            projects = projects,
            isImporting = isImporting,
            onCreateBlankProject = { title, aspect ->
              viewModel.createBlankProject(title, aspect, fps = 60)
            },
            onImportMediaProject = { uri, aspect ->
              viewModel.createProjectWithInitialMedia(uri, aspect)
            },
            onOpenProject = { viewModel.openProject(it) },
            onDeleteProject = { viewModel.deleteProject(it) },
          )
        } else {
          StudioEditorScreen(
            project = activeProject,
            playheadMs = playheadMs,
            isPlaying = isPlaying,
            selection = selection,
            activeSheet = activeSheet,
            exportState = exportState,
            isImporting = isImporting,
            viewModel = viewModel,
          )
        }
      }
    }
  }

  override fun onPause() {
    super.onPause()
    viewModel.pause()
  }
}
