package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AspectRatioPreset
import com.example.model.VideoProject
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
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectsHomeScreen(
  projects: List<VideoProject>,
  isImporting: Boolean,
  onCreateBlankProject: (String, AspectRatioPreset) -> Unit,
  onImportMediaProject: (android.net.Uri, AspectRatioPreset) -> Unit,
  onOpenProject: (VideoProject) -> Unit,
  onDeleteProject: (String) -> Unit,
) {
  var showNewCanvasDialog by remember { mutableStateOf(false) }
  var selectedAspect by remember { mutableStateOf(AspectRatioPreset.PORTRAIT_9_16) }
  val listState = rememberLazyListState()

  val mediaPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onImportMediaProject(uri, selectedAspect)
      }
    }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(Color(0xFF0E1320), StudioBg, Color(0xFF07090F)),
          ),
        )
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .widthIn(max = 640.dp)
          .align(Alignment.TopCenter),
    ) {
      LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // 1. Compact Studio Brand Header + Visible Offline 60 FPS Pill
        item(key = "header") {
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier =
                  Modifier.size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(PrismCyan, PrismCrimson))),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Default.AutoAwesome,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.studio_tagline),
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              modifier =
                Modifier.clip(RoundedCornerShape(20.dp))
                  .background(StudioSurfaceElevated)
                  .border(1.dp, PrismEmerald.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                  .padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Default.OfflineBolt,
                contentDescription = null,
                tint = PrismEmerald,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "100% OFFLINE • 60 FPS",
                style = MaterialTheme.typography.labelSmall,
                color = PrismEmerald,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }

        // 2. Aspect Ratio Selector Strip
        item(key = "aspect_selector") {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Canvas:",
              style = MaterialTheme.typography.labelMedium,
              color = TextSecondary,
              modifier = Modifier.align(Alignment.CenterVertically),
            )
            AspectRatioPreset.entries.forEach { preset ->
              val active = preset == selectedAspect
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(10.dp))
                    .background(if (active) PrismCyan.copy(alpha = 0.16f) else StudioSurface)
                    .border(
                      1.dp,
                      if (active) PrismCyan else StudioBorder,
                      RoundedCornerShape(10.dp),
                    )
                    .clickable { selectedAspect = preset }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
              ) {
                Text(
                  text = preset.label,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (active) PrismCyan else TextSecondary,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }

        // 3. Dual Hero Creation Cards (IntrinsicSize.Min prevents subtitle clipping on large fonts)
        item(key = "creation_cards") {
          Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier.weight(1f)
                  .fillMaxHeight()
                  .heightIn(min = 114.dp)
                  .clip(RoundedCornerShape(18.dp))
                  .background(
                    Brush.linearGradient(listOf(Color(0xFF0E2A38), Color(0xFF131B2E))),
                  )
                  .border(1.dp, PrismCyan.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                  .clickable { showNewCanvasDialog = true }
                  .testTag("new_blank_canvas_card")
                  .padding(14.dp),
            ) {
              Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
              ) {
                Box(
                  modifier =
                    Modifier.size(38.dp)
                      .clip(CircleShape)
                      .background(PrismCyan.copy(alpha = 0.18f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = PrismCyan,
                  )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Column {
                  Text(
                    text = "Blank Studio",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = "Lyrics, Glow & Audio",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                  )
                }
              }
            }

            Box(
              modifier =
                Modifier.weight(1f)
                  .fillMaxHeight()
                  .heightIn(min = 114.dp)
                  .clip(RoundedCornerShape(18.dp))
                  .background(
                    Brush.linearGradient(listOf(Color(0xFF2E1220), Color(0xFF191528))),
                  )
                  .border(1.dp, PrismCrimson.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                  .clickable {
                    mediaPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                    )
                  }
                  .testTag("import_media_project_card")
                  .padding(14.dp),
            ) {
              Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
              ) {
                Box(
                  modifier =
                    Modifier.size(38.dp)
                      .clip(CircleShape)
                      .background(PrismCrimson.copy(alpha = 0.2f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Default.VideoLibrary,
                    contentDescription = null,
                    tint = PrismCrimson,
                  )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Column {
                  Text(
                    text = "Import Media",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = "Video or Photo Edit",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                  )
                }
              }
            }
          }
        }

        // 4. Saved Projects Header
        item(key = "saved_header") {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.recent_projects),
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
            )
            Text(
              text = "${projects.size} saved",
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
            )
          }
        }

        // 5. Saved Project List or Empty State
        if (projects.isEmpty()) {
          item(key = "empty_projects") {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = StudioSurface),
              shape = RoundedCornerShape(16.dp),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Icon(
                  imageVector = Icons.Default.MovieCreation,
                  contentDescription = null,
                  tint = TextMuted,
                  modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                  text = stringResource(R.string.no_projects_yet),
                  style = MaterialTheme.typography.bodyMedium,
                  color = TextSecondary,
                )
              }
            }
          }
        } else {
          items(projects, key = { it.id }) { proj ->
            SavedProjectCard(
              project = proj,
              onClick = { onOpenProject(proj) },
              onDelete = { onDeleteProject(proj.id) },
            )
          }
        }
      }

      // Interactive Right-Edge Scrollbar
      VerticalLazyListScrollbar(
        listState = listState,
        modifier =
          Modifier.align(Alignment.CenterEnd)
            .fillMaxHeight()
            .padding(top = 12.dp, bottom = 12.dp, end = 4.dp),
      )
    }

    if (isImporting) {
      Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          CircularProgressIndicator(color = PrismCyan)
          Spacer(modifier = Modifier.height(12.dp))
          Text("Importing offline media...", color = TextPrimary)
        }
      }
    }
  }

  if (showNewCanvasDialog) {
    var title by remember { mutableStateOf("Calligraphy Edit") }
    AlertDialog(
      onDismissRequest = { showNewCanvasDialog = false },
      containerColor = StudioSurfaceElevated,
      title = { Text("New Studio Project", color = TextPrimary) },
      text = {
        Column {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Project Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Aspect: ${selectedAspect.label} • 60 FPS • Offline",
            style = MaterialTheme.typography.bodyMedium,
            color = PrismCyan,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showNewCanvasDialog = false
            onCreateBlankProject(title.ifBlank { "Untitled Edit" }, selectedAspect)
          },
          colors = ButtonDefaults.buttonColors(containerColor = PrismCyan, contentColor = StudioBg),
          modifier = Modifier.testTag("confirm_create_project_button"),
        ) {
          Text("Create")
        }
      },
      dismissButton = {
        TextButton(onClick = { showNewCanvasDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun VerticalLazyListScrollbar(
  listState: LazyListState,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  var trackHeightPx by remember { mutableIntStateOf(1) }
  val minThumbPx = with(density) { 44.dp.toPx() }

  val scrollMetrics by remember {
    derivedStateOf {
      val layoutInfo = listState.layoutInfo
      val totalItems = layoutInfo.totalItemsCount
      val visible = layoutInfo.visibleItemsInfo
      if (totalItems == 0 || visible.isEmpty() || trackHeightPx <= 0) {
        Triple(0f, 0f, 0f) // thumbHeight, thumbOffset, maxScroll
      } else {
        val avgItemHeight = visible.sumOf { it.size }.toFloat() / visible.size
        val viewportHeight =
          (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).toFloat().coerceAtLeast(1f)
        val estimatedTotal =
          (totalItems * avgItemHeight + layoutInfo.beforeContentPadding + layoutInfo.afterContentPadding)
            .coerceAtLeast(viewportHeight)
        val maxScroll = (estimatedTotal - viewportHeight).coerceAtLeast(0f)
        val currentScroll =
          (listState.firstVisibleItemIndex * avgItemHeight + listState.firstVisibleItemScrollOffset)
            .coerceIn(0f, maxScroll)

        val isScrollable = listState.canScrollForward || listState.canScrollBackward || maxScroll > 4f
        if (!isScrollable) {
          Triple(trackHeightPx * 0.35f, 0f, 0f)
        } else {
          val thumbH =
            ((viewportHeight / estimatedTotal) * trackHeightPx)
              .coerceIn(minThumbPx, trackHeightPx * 0.85f)
          val fraction = if (maxScroll > 0f) (currentScroll / maxScroll).coerceIn(0f, 1f) else 0f
          val offsetY = fraction * (trackHeightPx - thumbH)
          Triple(thumbH, offsetY, maxScroll)
        }
      }
    }
  }

  val thumbHeightPx = scrollMetrics.first
  val thumbOffsetPx = scrollMetrics.second
  val maxScrollPx = scrollMetrics.third

  Box(
    modifier =
      modifier
        .width(20.dp)
        .onSizeChanged { trackHeightPx = it.height }
        .pointerInput(trackHeightPx, maxScrollPx, thumbHeightPx) {
          detectVerticalDragGestures { change, dragAmount ->
            change.consume()
            if (maxScrollPx > 0f) {
              val scrollableTrack = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
              val scrollDelta = (dragAmount / scrollableTrack) * maxScrollPx
              scope.launch { listState.scrollBy(scrollDelta) }
            }
          }
        }
        .testTag("home_vertical_scrollbar"),
    contentAlignment = Alignment.TopCenter,
  ) {
    // Scrollbar Track
    Box(
      modifier =
        Modifier.width(5.dp)
          .fillMaxHeight()
          .clip(RoundedCornerShape(3.dp))
          .background(StudioBorder.copy(alpha = 0.45f)),
    )

    // Scrollbar Thumb
    if (thumbHeightPx > 0f) {
      val thumbHeightDp = with(density) { thumbHeightPx.toDp() }
      Box(
        modifier =
          Modifier.offset { IntOffset(0, thumbOffsetPx.roundToInt()) }
            .width(6.dp)
            .height(thumbHeightDp)
            .clip(RoundedCornerShape(3.dp))
            .background(
              if (maxScrollPx > 0f) PrismCyan.copy(alpha = 0.85f) else PrismCyan.copy(alpha = 0.35f),
            ),
      )
    }
  }
}

@Composable
private fun SavedProjectCard(
  project: VideoProject,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
        .clickable(onClick = onClick),
    colors = CardDefaults.cardColors(containerColor = StudioSurface),
    shape = RoundedCornerShape(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceElevated),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = project.aspectRatio.label,
          style = MaterialTheme.typography.labelSmall,
          color = PrismCyan,
          fontFamily = MonoFontFamily,
          maxLines = 1,
          softWrap = false,
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = project.name,
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
        val sec = project.totalDurationMs / 1000f
        Text(
          text =
            String.format(
              "%.1fs • %d FX • %d Text • %d Audio",
              sec,
              project.shaderEvents.size,
              project.textElements.size,
              project.audioClips.size,
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Icon(
          imageVector = Icons.Default.DeleteOutline,
          contentDescription = "Delete project",
          tint = PrismAmber,
        )
      }
    }
  }
}
