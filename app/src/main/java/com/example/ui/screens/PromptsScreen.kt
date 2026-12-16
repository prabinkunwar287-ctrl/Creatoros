package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ai.RefinedPromptResult
import com.example.data.model.CreatorCharacter
import com.example.data.model.PromptTemplate
import com.example.data.model.UiState
import com.example.ui.components.PromptTemplateHighlightedText
import com.example.ui.components.StudioBadgePill
import kotlinx.coroutines.launch

private val PROMPT_CATEGORIES = listOf("Hook", "9:16 Scene", "Character Lock", "Audio/SFX", "CTA")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromptsScreen(
  promptsState: UiState<List<PromptTemplate>>,
  charactersState: UiState<List<CreatorCharacter>>,
  onToggleFavorite: (PromptTemplate) -> Unit,
  onSavePrompt: (PromptTemplate) -> Unit,
  onDeletePrompt: (String) -> Unit,
  onUseInStudio: (PromptTemplate, String?) -> Unit,
  onRefineWithAi: suspend (String, String) -> RefinedPromptResult,
  onShowMessage: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  var searchQuery by remember { mutableStateOf("") }
  var selectedFilter by remember { mutableStateOf("All") }
  var editingPrompt by remember { mutableStateOf<PromptTemplate?>(null) }
  var showEditorSheet by remember { mutableStateOf(false) }
  var interpolatingPrompt by remember { mutableStateOf<PromptTemplate?>(null) }

  val characters = (charactersState as? UiState.Success)?.data.orEmpty()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingPrompt = null
          showEditorSheet = true
        },
        modifier = Modifier.testTag("add_prompt_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add_prompt_desc))
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Reusable Prompt Library", style = MaterialTheme.typography.headlineMedium)
          Text(
            "Modular {{variable}} templates for consistent hooks, 9:16 framing, and audio cues.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            placeholder = { Text("Search prompts, tags, or tokens...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("prompt_search_input"),
            shape = MaterialTheme.shapes.medium,
          )

          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            (listOf("All", "Favorites") + PROMPT_CATEGORIES).forEach { cat ->
              FilterChip(
                selected = selectedFilter == cat,
                onClick = { selectedFilter = cat },
                label = { Text(cat) },
              )
            }
          }
        }
      }

      when (promptsState) {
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
              text = promptsState.message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
        is UiState.Success -> {
          val filtered =
            promptsState.data
              .filter { prompt ->
                when (selectedFilter) {
                  "All" -> true
                  "Favorites" -> prompt.favorite
                  else -> prompt.category == selectedFilter
                }
              }
              .filter { prompt ->
                searchQuery.isBlank() ||
                  prompt.title.contains(searchQuery, ignoreCase = true) ||
                  prompt.templateText.contains(searchQuery, ignoreCase = true) ||
                  prompt.tags.contains(searchQuery, ignoreCase = true)
              }
              .sortedWith(compareByDescending<PromptTemplate> { it.favorite }.thenByDescending { it.usageCount })

          items(filtered, key = { it.id }) { prompt ->
            PromptCard(
              prompt = prompt,
              onToggleFavorite = { onToggleFavorite(prompt) },
              onCopy = {
                clipboard.setText(AnnotatedString(prompt.templateText))
                onShowMessage("Copied \"${prompt.title}\"")
              },
              onInterpolate = { interpolatingPrompt = prompt },
              onUseInStudio = { onUseInStudio(prompt, null) },
              onEdit = {
                editingPrompt = prompt
                showEditorSheet = true
              },
              onDelete = { onDeletePrompt(prompt.id) },
            )
          }
        }
      }

      item { Spacer(Modifier.height(72.dp)) }
    }
  }

  if (showEditorSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { showEditorSheet = false }, sheetState = sheetState) {
      PromptEditorSheetContent(
        initial = editingPrompt,
        onRefineWithAi = onRefineWithAi,
        onDismiss = { showEditorSheet = false },
        onSave = {
          onSavePrompt(it)
          showEditorSheet = false
        },
      )
    }
  }

  interpolatingPrompt?.let { activePrompt ->
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { interpolatingPrompt = null }, sheetState = sheetState) {
      PromptInterpolatorSheetContent(
        prompt = activePrompt,
        characters = characters,
        onCopyResult = { rendered ->
          clipboard.setText(AnnotatedString(rendered))
          onShowMessage("Copied filled prompt to clipboard")
          interpolatingPrompt = null
        },
        onSendToStudio = { rendered ->
          onUseInStudio(activePrompt, rendered)
          interpolatingPrompt = null
        },
      )
    }
  }
}

@Composable
private fun PromptCard(
  prompt: PromptTemplate,
  onToggleFavorite: () -> Unit,
  onCopy: () -> Unit,
  onInterpolate: () -> Unit,
  onUseInStudio: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth().testTag("prompt_card_${prompt.id}"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 1.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StudioBadgePill(text = prompt.category)
          Text(
            text = "${prompt.usageCount} uses",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onToggleFavorite) {
          Icon(
            imageVector = if (prompt.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Toggle favorite",
            tint =
              if (prompt.favorite) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Text(prompt.title, style = MaterialTheme.typography.titleMedium)

      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
      ) {
        PromptTemplateHighlightedText(
          templateText = prompt.templateText,
          modifier = Modifier.padding(12.dp),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(onClick = onUseInStudio, shape = MaterialTheme.shapes.small) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Studio")
          }
          OutlinedButton(onClick = onInterpolate, shape = MaterialTheme.shapes.small) {
            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Fill")
          }
        }
        Row {
          IconButton(onClick = onCopy) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.copy_prompt))
          }
          IconButton(onClick = onEdit) {
            Icon(Icons.Rounded.Edit, contentDescription = "Edit prompt")
          }
          IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete prompt")
          }
        }
      }
    }
  }
}

@Composable
private fun PromptEditorSheetContent(
  initial: PromptTemplate?,
  onRefineWithAi: suspend (String, String) -> RefinedPromptResult,
  onDismiss: () -> Unit,
  onSave: (PromptTemplate) -> Unit,
) {
  val scope = rememberCoroutineScope()
  var title by remember { mutableStateOf(initial?.title.orEmpty()) }
  var category by remember { mutableStateOf(initial?.category ?: "Hook") }
  var templateText by remember { mutableStateOf(initial?.templateText.orEmpty()) }
  var tags by remember { mutableStateOf(initial?.tags.orEmpty()) }
  var isRefining by remember { mutableStateOf(false) }
  var aiError by remember { mutableStateOf<String?>(null) }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = if (initial == null) "New Prompt Template" else "Edit Prompt Template",
      style = MaterialTheme.typography.headlineSmall,
    )

    Row(
      modifier = Modifier.horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PROMPT_CATEGORIES.forEach { cat ->
        FilterChip(
          selected = category == cat,
          onClick = { category = cat },
          label = { Text(cat) },
        )
      }
    }

    OutlinedTextField(
      value = title,
      onValueChange = { title = it },
      label = { Text("Template Title") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("prompt_title_input"),
    )

    OutlinedTextField(
      value = templateText,
      onValueChange = { templateText = it },
      label = { Text("Template or rough idea (supports {{character}}, {{topic}})") },
      minLines = 3,
      maxLines = 6,
      modifier = Modifier.fillMaxWidth().testTag("prompt_body_input"),
    )

    OutlinedButton(
      onClick = {
        val seed = templateText.ifBlank { title }
        if (seed.isNotBlank() && !isRefining) {
          isRefining = true
          aiError = null
          scope.launch {
            runCatching { onRefineWithAi(seed, category) }
              .onSuccess { refined ->
                title = refined.title
                templateText = refined.templateText
                tags = refined.tags
              }
              .onFailure { e -> aiError = e.localizedMessage ?: "AI refinement failed" }
            isRefining = false
          }
        }
      },
      enabled = !isRefining && (templateText.isNotBlank() || title.isNotBlank()),
      modifier = Modifier.fillMaxWidth().testTag("ai_refine_prompt_button"),
    ) {
      if (isRefining) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(8.dp))
        Text("Refining with AI...")
      } else {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("AI Refine into {{variable}} Template")
      }
    }

    if (!aiError.isNullOrBlank()) {
      Text(aiError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }

    OutlinedTextField(
      value = tags,
      onValueChange = { tags = it },
      label = { Text("Comma-separated tags") },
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
            (initial ?: PromptTemplate()).copy(
              title = title,
              category = category,
              templateText = templateText,
              tags = tags,
            )
          )
        },
        enabled = title.isNotBlank() && templateText.isNotBlank(),
        modifier = Modifier.testTag("save_prompt_button"),
      ) {
        Text("Save Template")
      }
    }
  }
}

@Composable
private fun PromptInterpolatorSheetContent(
  prompt: PromptTemplate,
  characters: List<CreatorCharacter>,
  onCopyResult: (String) -> Unit,
  onSendToStudio: (String) -> Unit,
) {
  val tokens =
    remember(prompt.templateText) {
      Regex("\\{\\{([^}]+)\\}\\}").findAll(prompt.templateText).map { it.groupValues[1].trim() }.distinct().toList()
    }
  val values = remember(prompt.id) { mutableStateMapOf<String, String>() }

  val rendered =
    remember(prompt.templateText, values.toMap()) {
      var out = prompt.templateText
      tokens.forEach { token ->
        val replacement = values[token].orEmpty()
        if (replacement.isNotBlank()) {
          out = out.replace("{{$token}}", replacement)
        }
      }
      out
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(prompt.title, style = MaterialTheme.typography.headlineSmall)

    if ("character" in tokens && characters.isNotEmpty()) {
      Text("Quick-fill character:", style = MaterialTheme.typography.labelSmall)
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        characters.forEach { char ->
          FilterChip(
            selected = values["character"]?.startsWith(char.name) == true,
            onClick = { values["character"] = "${char.name} (${char.visualDna})" },
            label = { Text(char.name) },
          )
        }
      }
    }

    tokens.forEach { token ->
      OutlinedTextField(
        value = values[token].orEmpty(),
        onValueChange = { values[token] = it },
        label = { Text("{{$token}}") },
        singleLine = token != "character",
        modifier = Modifier.fillMaxWidth(),
      )
    }

    Surface(
      shape = MaterialTheme.shapes.medium,
      color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
      Text(
        text = rendered,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(14.dp),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedButton(
        onClick = { onCopyResult(rendered) },
        modifier = Modifier.weight(1f),
      ) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Copy Final")
      }
      Button(
        onClick = { onSendToStudio(rendered) },
        modifier = Modifier.weight(1f),
      ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Use in Studio")
      }
    }
  }
}
