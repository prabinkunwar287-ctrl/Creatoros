package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CreatorCharacter
import com.example.data.model.StoryboardShot
import com.example.data.model.UiState
import com.example.data.model.VideoProduction
import com.example.ui.components.StudioBadgePill
import com.example.ui.components.Vertical916ViewfinderPreview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductionDetailScreen(
  productionState: UiState<VideoProduction?>,
  shotsState: UiState<List<StoryboardShot>>,
  characters: List<CreatorCharacter>,
  onBack: () -> Unit,
  onUpdateStatus: (String) -> Unit,
  onDeleteProduction: () -> Unit,
  onToggleShotCompleted: (StoryboardShot) -> Unit,
  onSaveShot: (StoryboardShot) -> Unit,
  onDeleteShot: (String) -> Unit,
  onShowMessage: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  val context = LocalContext.current
  var selectedShotIndex by remember { mutableIntStateOf(0) }
  var showSafeZones by remember { mutableStateOf(true) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var editingShot by remember { mutableStateOf<StoryboardShot?>(null) }
  var showShotSheet by remember { mutableStateOf(false) }

  val production = (productionState as? UiState.Success)?.data
  val shots = (shotsState as? UiState.Success)?.data.orEmpty()
  val safeIndex = selectedShotIndex.coerceIn(0, (shots.size - 1).coerceAtLeast(0))
  val activeShot = shots.getOrNull(safeIndex)
  val linkedCharacter = characters.firstOrNull { it.id == production?.characterId }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = production?.title ?: "9:16 Storyboard",
            maxLines = 1,
            style = MaterialTheme.typography.titleMedium,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("production_back_button")) {
            Icon(
              Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.back_nav_desc),
            )
          }
        },
        actions = {
          if (production != null) {
            IconButton(
              onClick = {
                val shareText = buildString {
                  appendLine("${production.title} (${production.platform} • ${production.targetDurationSec}s)")
                  appendLine("Host: ${production.characterName}")
                  if (production.hookLine.isNotBlank()) appendLine("\nHook: ${production.hookLine}")
                  appendLine("\n--- 9:16 STORYBOARD ---")
                  shots.forEachIndexed { idx, s ->
                    appendLine("${idx + 1}. [${s.timecode}] ${s.shotType} (${s.cameraMove})")
                    if (s.onScreenText.isNotBlank()) appendLine("   Text: ${s.onScreenText}")
                    if (s.voiceoverLine.isNotBlank()) appendLine("   VO: ${s.voiceoverLine}")
                    appendLine("   Prompt: ${s.visualPrompt}")
                  }
                  if (production.captionText.isNotBlank()) {
                    appendLine("\nCaption: ${production.captionText}")
                    appendLine(production.hashtags)
                  }
                }
                val intent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, production.title)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                  }
                context.startActivity(Intent.createChooser(intent, "Share 9:16 Production"))
              },
              modifier = Modifier.testTag("share_production_button"),
            ) {
              Icon(Icons.Rounded.Share, contentDescription = "Share 9:16 storyboard")
            }
          }
          IconButton(onClick = { showSafeZones = !showSafeZones }) {
            Icon(
              Icons.Rounded.GridOn,
              contentDescription = "Toggle 9:16 safe-zone guides",
              tint =
                if (showSafeZones) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = { showDeleteDialog = true }) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete production")
          }
        },
      )
    },
  ) { innerPadding ->
    if (productionState is UiState.Loading || shotsState is UiState.Loading) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator()
      }
      return@Scaffold
    }

    if (production == null) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        Text("Production not found", style = MaterialTheme.typography.titleMedium)
      }
      return@Scaffold
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Status & Progress Header
      item {
        val completedCount = shots.count { it.completed }
        val progress = if (shots.isEmpty()) 0f else completedCount.toFloat() / shots.size
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            listOf("Draft", "Ready", "Published").forEach { st ->
              FilterChip(
                selected = production.status == st,
                onClick = { onUpdateStatus(st) },
                label = { Text(st) },
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Storyboard Readiness",
              style = MaterialTheme.typography.labelLarge,
            )
            Text(
              text = "$completedCount / ${shots.size} shots",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(MaterialTheme.shapes.small),
          )
        }
      }

      // Interactive 9:16 Vertical Preview Viewfinder
      if (activeShot != null) {
        item {
          Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Vertical916ViewfinderPreview(
              shot = activeShot,
              character = linkedCharacter,
              platform = production.platform,
              showSafeZones = showSafeZones,
              modifier = Modifier.width(230.dp),
            )
          }
        }
      }

      // Horizontal Shot Timeline Strip
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("9:16 Shot Timeline", style = MaterialTheme.typography.titleMedium)
          TextButton(
            onClick = {
              editingShot =
                StoryboardShot(
                  productionId = production.id,
                  shotOrder = (shots.size + 1L),
                  timecode = "00:${shots.size * 5} - 00:${(shots.size + 1) * 5}",
                  durationSec = 5L,
                  visualPrompt =
                    linkedCharacter?.let { "9:16 vertical shot of ${it.name}: ${it.visualDna}" }
                      ?: "9:16 vertical studio shot",
                )
              showShotSheet = true
            }
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add Shot")
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          itemsIndexed(shots, key = { _, s -> s.id }) { index, shot ->
            val selected = index == safeIndex
            Surface(
              modifier =
                Modifier.clickable { selectedShotIndex = index }
                  .testTag("timeline_shot_${index + 1}"),
              shape = MaterialTheme.shapes.medium,
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
              border =
                BorderStroke(
                  width = if (selected) 1.5.dp else 1.dp,
                  color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = "SHOT ${String.format("%02d", index + 1)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                  )
                  Icon(
                    imageVector =
                      if (shot.completed) Icons.Rounded.CheckCircle
                      else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint =
                      if (shot.completed) MaterialTheme.colorScheme.tertiary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = shot.timecode,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Active Shot Inspector
      if (activeShot != null) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(activeShot.shotType, style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "${activeShot.timecode} • ${activeShot.cameraMove}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                  )
                }
                Row {
                  IconButton(
                    onClick = { onToggleShotCompleted(activeShot) },
                    modifier = Modifier.testTag("toggle_shot_done"),
                  ) {
                    Icon(
                      imageVector =
                        if (activeShot.completed) Icons.Rounded.CheckCircle
                        else Icons.Rounded.RadioButtonUnchecked,
                      contentDescription = "Mark shot completed",
                      tint =
                        if (activeShot.completed) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(
                    onClick = {
                      editingShot = activeShot
                      showShotSheet = true
                    }
                  ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit shot")
                  }
                  if (shots.size > 1) {
                    IconButton(onClick = { onDeleteShot(activeShot.id) }) {
                      Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete shot")
                    }
                  }
                }
              }

              if (activeShot.voiceoverLine.isNotBlank()) {
                Surface(
                  shape = MaterialTheme.shapes.medium,
                  color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = "TELEPROMPTER / VOICEOVER",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(activeShot.voiceoverLine, style = MaterialTheme.typography.bodyLarge)
                  }
                }
              }

              Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "CONSISTENCY-LOCKED 9:16 VISUAL PROMPT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(activeShot.visualPrompt, style = MaterialTheme.typography.bodySmall)
                  OutlinedButton(
                    onClick = {
                      clipboard.setText(AnnotatedString(activeShot.visualPrompt))
                      onShowMessage("Copied Shot ${activeShot.shotOrder} visual prompt")
                    },
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Icon(
                      Icons.Rounded.ContentCopy,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Shot Prompt")
                  }
                }
              }
            }
          }
        }
      }

      // Strategist & Social Pack Card
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Strategist & Social Pack", style = MaterialTheme.typography.titleMedium)
              StudioBadgePill(text = production.platform)
            }
            if (production.hookLine.isNotBlank()) {
              Text(
                text = "3s Hook: ${production.hookLine}",
                style = MaterialTheme.typography.bodyMedium,
              )
            }
            if (production.retentionStrategy.isNotBlank()) {
              Text(
                text = "Retention: ${production.retentionStrategy}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (production.captionText.isNotBlank()) {
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(production.captionText, style = MaterialTheme.typography.bodySmall)
                  Text(
                    text = production.hashtags,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  OutlinedButton(
                    onClick = {
                      clipboard.setText(
                        AnnotatedString("${production.captionText}\n\n${production.hashtags}")
                      )
                      onShowMessage("Copied caption & hashtags")
                    },
                    shape = MaterialTheme.shapes.small,
                  ) {
                    Icon(
                      Icons.Rounded.ContentCopy,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Caption & Tags")
                  }
                }
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(24.dp)) }
    }
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Delete 9:16 Production?") },
      text = { Text("This will remove the production and all storyboard shots from your cloud studio.") },
      confirmButton = {
        Button(
          onClick = {
            showDeleteDialog = false
            onDeleteProduction()
          }
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showShotSheet && editingShot != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { showShotSheet = false }, sheetState = sheetState) {
      ShotEditorSheetContent(
        initial = editingShot!!,
        onDismiss = { showShotSheet = false },
        onSave = { updated ->
          onSaveShot(updated)
          showShotSheet = false
        },
      )
    }
  }
}

@Composable
private fun ShotEditorSheetContent(
  initial: StoryboardShot,
  onDismiss: () -> Unit,
  onSave: (StoryboardShot) -> Unit,
) {
  var timecode by remember { mutableStateOf(initial.timecode) }
  var shotType by remember { mutableStateOf(initial.shotType) }
  var cameraMove by remember { mutableStateOf(initial.cameraMove) }
  var onScreenText by remember { mutableStateOf(initial.onScreenText) }
  var voiceoverLine by remember { mutableStateOf(initial.voiceoverLine) }
  var visualPrompt by remember { mutableStateOf(initial.visualPrompt) }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = if (initial.id.isBlank()) "Add 9:16 Shot" else "Edit Shot ${initial.shotOrder}",
      style = MaterialTheme.typography.headlineSmall,
    )
    OutlinedTextField(
      value = timecode,
      onValueChange = { timecode = it },
      label = { Text("Timecode (e.g. 00:04 - 00:10)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = shotType,
      onValueChange = { shotType = it },
      label = { Text("Shot Type") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = cameraMove,
      onValueChange = { cameraMove = it },
      label = { Text("Camera Movement") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = onScreenText,
      onValueChange = { onScreenText = it },
      label = { Text("On-Screen Kinetic Text") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = voiceoverLine,
      onValueChange = { voiceoverLine = it },
      label = { Text("Voiceover / Teleprompter Line") },
      minLines = 2,
      maxLines = 4,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = visualPrompt,
      onValueChange = { visualPrompt = it },
      label = { Text("9:16 Visual Prompt") },
      minLines = 3,
      maxLines = 5,
      modifier = Modifier.fillMaxWidth(),
    )
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
      horizontalArrangement = Arrangement.End,
    ) {
      TextButton(onClick = onDismiss) { Text("Cancel") }
      Spacer(Modifier.width(8.dp))
      Button(
        onClick = {
          onSave(
            initial.copy(
              timecode = timecode,
              shotType = shotType,
              cameraMove = cameraMove,
              onScreenText = onScreenText,
              voiceoverLine = voiceoverLine,
              visualPrompt = visualPrompt,
            )
          )
        },
        enabled = visualPrompt.isNotBlank(),
      ) {
        Text("Save Shot")
      }
    }
  }
}
