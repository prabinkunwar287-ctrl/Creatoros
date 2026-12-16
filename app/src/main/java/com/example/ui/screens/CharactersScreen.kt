package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CreatorCharacter
import com.example.data.model.UiState
import com.example.ui.components.CharacterAvatar
import com.example.ui.components.StudioBadgePill
import com.example.ui.theme.CharacterAccentSwatches
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharactersScreen(
  charactersState: UiState<List<CreatorCharacter>>,
  selectedCharacterId: String?,
  onSelectForStudio: (CreatorCharacter) -> Unit,
  onSaveCharacter: (CreatorCharacter) -> Unit,
  onDeleteCharacter: (String) -> Unit,
  onShowMessage: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  var editingCharacter by remember { mutableStateOf<CreatorCharacter?>(null) }
  var showSheet by remember { mutableStateOf(false) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingCharacter = null
          showSheet = true
        },
        modifier = Modifier.testTag("add_character_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add_character_desc))
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Consistent AI Characters", style = MaterialTheme.typography.headlineMedium)
          Text(
            "Lock facial DNA, wardrobe, lighting, and voice tone across every 9:16 shot.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      when (charactersState) {
        is UiState.Loading -> {
          item {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator()
            }
          }
        }
        is UiState.Error -> {
          item {
            Text(
              text = charactersState.message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
        is UiState.Success -> {
          val characters = charactersState.data
          items(characters, key = { it.id }) { character ->
            val isLockedInStudio = character.id == selectedCharacterId
            CharacterCard(
              character = character,
              isLockedInStudio = isLockedInStudio,
              onLockIntoStudio = { onSelectForStudio(character) },
              onCopyDna = {
                clipboard.setText(AnnotatedString(character.visualDna))
                onShowMessage("Copied ${character.name}'s Visual DNA")
              },
              onEdit = {
                editingCharacter = character
                showSheet = true
              },
              onDelete = { onDeleteCharacter(character.id) },
            )
          }
        }
      }

      item { Spacer(Modifier.height(72.dp)) }
    }
  }

  if (showSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showSheet = false },
      sheetState = sheetState,
    ) {
      CharacterEditorSheetContent(
        initial = editingCharacter,
        onDismiss = { showSheet = false },
        onSave = {
          onSaveCharacter(it)
          showSheet = false
        },
      )
    }
  }
}

@Composable
private fun CharacterCard(
  character: CreatorCharacter,
  isLockedInStudio: Boolean,
  onLockIntoStudio: () -> Unit,
  onCopyDna: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val accent = Color(character.accentHex)
  Surface(
    modifier = Modifier.fillMaxWidth().testTag("character_card_${character.id}"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (isLockedInStudio) 1.5.dp else 1.dp,
        color = if (isLockedInStudio) accent else MaterialTheme.colorScheme.outlineVariant,
      ),
    tonalElevation = 2.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        CharacterAvatar(character = character, size = 64.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(character.name, style = MaterialTheme.typography.titleLarge)
            if (isLockedInStudio) {
              StudioBadgePill(
                text = "ACTIVE",
                containerColor = accent.copy(alpha = 0.22f),
                contentColor = accent,
              )
            }
          }
          Text(
            character.archetype,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            character.signaturePalette,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "LOCKED VISUAL DNA",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(text = character.visualDna, style = MaterialTheme.typography.bodySmall)
          Text(
            text = "Voice: ${character.voiceTone}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = onLockIntoStudio,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.testTag("lock_character_${character.id}"),
        ) {
          Icon(
            if (isLockedInStudio) Icons.Rounded.Check else Icons.Rounded.Lock,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(if (isLockedInStudio) "Active in Studio" else "Use in Studio")
        }

        Row {
          IconButton(onClick = onCopyDna) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Visual DNA")
          }
          IconButton(onClick = onEdit) {
            Icon(Icons.Rounded.Edit, contentDescription = "Edit character")
          }
          IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete character")
          }
        }
      }
    }
  }
}

@Composable
private fun CharacterEditorSheetContent(
  initial: CreatorCharacter?,
  onDismiss: () -> Unit,
  onSave: (CreatorCharacter) -> Unit,
) {
  var name by remember { mutableStateOf(initial?.name.orEmpty()) }
  var archetype by remember { mutableStateOf(initial?.archetype.orEmpty()) }
  var visualDna by remember { mutableStateOf(initial?.visualDna.orEmpty()) }
  var voiceTone by remember { mutableStateOf(initial?.voiceTone.orEmpty()) }
  var palette by remember { mutableStateOf(initial?.signaturePalette.orEmpty()) }
  var avatarKey by remember { mutableStateOf(initial?.avatarKey ?: "aria") }
  var customPhotoUri by remember { mutableStateOf(initial?.customPhotoUri) }
  var accentHex by remember { mutableLongStateOf(initial?.accentHex ?: 0xFF8B6EFFL) }

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          val persistedUri =
            withContext(Dispatchers.IO) {
              runCatching {
                  val avatarDir = File(context.filesDir, "character_avatars").apply { mkdirs() }
                  val destFile = File(avatarDir, "avatar_${UUID.randomUUID()}.jpg")
                  context.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                  }
                  if (destFile.exists() && destFile.length() > 0L) destFile.toURI().toString()
                  else uri.toString()
                }
                .getOrElse { uri.toString() }
            }
          customPhotoUri = persistedUri
          avatarKey = "custom"
        }
      }
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = if (initial == null) "Create AI Character" else "Edit ${initial.name}",
      style = MaterialTheme.typography.headlineSmall,
    )

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf("aria" to "Aria", "kael" to "Kael", "nova" to "Nova").forEach { (key, label) ->
        FilterChip(
          selected = avatarKey == key && customPhotoUri == null,
          onClick = {
            avatarKey = key
            customPhotoUri = null
          },
          label = { Text(label) },
        )
      }
      OutlinedButton(
        onClick = {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        }
      ) {
        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Photo")
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      CharacterAccentSwatches.forEach { (label, hex) ->
        val selected = accentHex == hex
        Box(
          modifier =
            Modifier.size(34.dp)
              .clip(CircleShape)
              .background(Color(hex))
              .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                shape = CircleShape,
              )
              .clickable { accentHex = hex }
              .testTag("swatch_${label.lowercase().replace(" ", "_")}"),
        )
      }
    }

    OutlinedTextField(
      value = name,
      onValueChange = { name = it },
      label = { Text("Character Name") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("character_name_input"),
    )
    OutlinedTextField(
      value = archetype,
      onValueChange = { archetype = it },
      label = { Text("Archetype / Role (e.g. Tech Explainer)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("character_archetype_input"),
    )
    OutlinedTextField(
      value = visualDna,
      onValueChange = { visualDna = it },
      label = { Text("Locked Visual DNA (hair, wardrobe, lens, lighting)") },
      minLines = 3,
      maxLines = 5,
      modifier = Modifier.fillMaxWidth().testTag("character_dna_input"),
    )
    OutlinedTextField(
      value = voiceTone,
      onValueChange = { voiceTone = it },
      label = { Text("Voice & Pacing Tone") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = palette,
      onValueChange = { palette = it },
      label = { Text("Lighting Palette Signature") },
      singleLine = true,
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
            (initial ?: CreatorCharacter()).copy(
              name = name,
              archetype = archetype,
              visualDna = visualDna,
              voiceTone = voiceTone,
              signaturePalette = palette,
              avatarKey = avatarKey,
              customPhotoUri = customPhotoUri,
              accentHex = accentHex,
            )
          )
        },
        enabled = name.isNotBlank() && archetype.isNotBlank() && visualDna.isNotBlank(),
        modifier = Modifier.testTag("save_character_button"),
      ) {
        Text("Save Character")
      }
    }
  }
}
