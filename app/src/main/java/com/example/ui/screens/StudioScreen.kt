package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AgentRunState
import com.example.data.model.AiEngine
import com.example.data.model.CreatorCharacter
import com.example.data.model.PromptTemplate
import com.example.data.model.UiState
import com.example.data.model.VideoProduction
import com.example.ui.components.AgentPipelineStepper
import com.example.ui.components.CharacterAvatar
import com.example.ui.components.StudioBadgePill
import kotlinx.coroutines.launch

@Composable
fun StudioScreen(
  charactersState: UiState<List<CreatorCharacter>>,
  promptsState: UiState<List<PromptTemplate>>,
  productionsState: UiState<List<VideoProduction>>,
  selectedCharacterId: String?,
  isOpenAiConfigured: Boolean,
  selectedEngine: AiEngine = AiEngine.BUILTIN_CLOUD,
  selectedPlatform: String,
  selectedDurationSec: Int,
  topicBrief: String,
  appliedPromptTitle: String?,
  agentRunState: AgentRunState,
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
  onSignOut: () -> Unit,
  onSelectCharacter: (String) -> Unit,
  onSelectEngine: (AiEngine) -> Unit = {},
  onSelectPlatform: (String) -> Unit,
  onSelectDuration: (Int) -> Unit,
  onTopicBriefChange: (String) -> Unit,
  onClearAppliedPrompt: () -> Unit,
  onDismissAgentStatus: () -> Unit = {},
  onOrchestrate: (CreatorCharacter) -> Unit,
  onCreateBlank: (CreatorCharacter) -> Unit,
  onOpenProduction: (String) -> Unit,
  onNavigateCharacters: () -> Unit,
  onNavigatePrompts: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val characters = (charactersState as? UiState.Success)?.data.orEmpty()
  val prompts = (promptsState as? UiState.Success)?.data.orEmpty()
  val activeCharacter =
    characters.firstOrNull { it.id == selectedCharacterId } ?: characters.firstOrNull()
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()

  LazyColumn(
    state = listState,
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Hero Studio Header
    item {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(174.dp)
            .clip(MaterialTheme.shapes.large)
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_studio_hero),
          contentDescription = stringResource(R.string.hero_banner_desc),
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.verticalGradient(
                  0f to Color.Black.copy(alpha = 0.28f),
                  1f to Color.Black.copy(alpha = 0.88f),
                )
              )
        )
        Row(
          modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(
            onClick = onToggleTheme,
            modifier = Modifier.testTag("theme_toggle_button"),
          ) {
            Icon(
              imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
              contentDescription = stringResource(R.string.theme_toggle_desc),
              tint = Color.White,
            )
          }
          IconButton(
            onClick = onSignOut,
            modifier = Modifier.testTag("sign_out_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Logout,
              contentDescription = "Sign out",
              tint = Color.White,
            )
          }
        }
        Column(
          modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          StudioBadgePill(
            text =
              if (selectedEngine == AiEngine.OPENAI_CHATGPT) "CHATGPT MULTI-AGENT STUDIO"
              else "9:16 MULTI-AGENT STUDIO",
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White,
          )
          Text(
            text = "CreatorOS",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
          )
          Text(
            text = stringResource(R.string.studio_tagline),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.80f),
          )
        }
      }
    }

    // Studio Quick Metrics Row
    item {
      val prodCount = (productionsState as? UiState.Success)?.data?.size ?: 0
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        StudioStatTile(
          label = "Characters",
          value = "${characters.size}",
          modifier = Modifier.weight(1f).clickable(onClick = onNavigateCharacters),
        )
        StudioStatTile(
          label = "Prompts",
          value = "${prompts.size}",
          modifier = Modifier.weight(1f).clickable(onClick = onNavigatePrompts),
        )
        StudioStatTile(
          label = "9:16 Reels",
          value = "$prodCount",
          modifier =
            Modifier.weight(1f).clickable { scope.launch { listState.animateScrollToItem(3) } },
        )
      }
    }

    // Multi-Agent 9:16 Production Composer
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "New 9:16 Production",
                style = MaterialTheme.typography.titleLarge,
              )
              Text(
                text = "Lock an AI character & orchestrate timed vertical shots",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            StudioBadgePill(text = "9:16")
          }

          // Character Lock Selector
          if (characters.isNotEmpty()) {
            Text(
              text = "CONSISTENT CHARACTER",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              items(characters, key = { it.id }) { character ->
                val isSelected = activeCharacter?.id == character.id
                Surface(
                  modifier =
                    Modifier.clickable { onSelectCharacter(character.id) }
                      .testTag("studio_char_${character.id}"),
                  shape = RoundedCornerShape(14.dp),
                  color =
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                  border =
                    BorderStroke(
                      width = if (isSelected) 1.5.dp else 1.dp,
                      color =
                        if (isSelected) Color(character.accentHex)
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    CharacterAvatar(character = character, size = 34.dp)
                    Column {
                      Text(
                        text = character.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                      )
                      Text(
                        text = character.archetype,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                      )
                    }
                  }
                }
              }
            }
          }

          // AI Engine Selector (Built-in Cloud AI works immediately; ChatGPT available when key is added)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = selectedEngine == AiEngine.BUILTIN_CLOUD,
              onClick = { onSelectEngine(AiEngine.BUILTIN_CLOUD) },
              label = { Text("Built-in AI") },
              modifier = Modifier.testTag("engine_chip_builtin"),
            )
            FilterChip(
              selected = selectedEngine == AiEngine.OPENAI_CHATGPT,
              onClick = { onSelectEngine(AiEngine.OPENAI_CHATGPT) },
              label = { Text(if (isOpenAiConfigured) "ChatGPT" else "ChatGPT (Key needed)") },
              modifier = Modifier.testTag("engine_chip_openai"),
            )
          }

          if (selectedEngine == AiEngine.OPENAI_CHATGPT && !isOpenAiConfigured) {
            Surface(
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
              Text(
                text = stringResource(R.string.openai_key_missing_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(10.dp),
              )
            }
          }

          // Platform & Duration Chips
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            listOf("Reels", "TikTok", "Shorts").forEach { platform ->
              FilterChip(
                selected = selectedPlatform == platform,
                onClick = { onSelectPlatform(platform) },
                label = { Text(platform) },
                modifier = Modifier.testTag("platform_chip_${platform.lowercase()}"),
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Rounded.Schedule,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(15, 30, 45, 60).forEach { sec ->
              FilterChip(
                selected = selectedDurationSec == sec,
                onClick = { onSelectDuration(sec) },
                label = { Text("${sec}s") },
                modifier = Modifier.testTag("duration_chip_$sec"),
              )
            }
          }

          // Optional Applied Prompt Template Chip
          if (!appliedPromptTitle.isNullOrBlank()) {
            Surface(
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Template: $appliedPromptTitle",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                  onClick = onClearAppliedPrompt,
                  modifier = Modifier.size(28.dp),
                ) {
                  Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Remove applied prompt template",
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          }

          // Brief Input
          OutlinedTextField(
            value = topicBrief,
            onValueChange = onTopicBriefChange,
            label = { Text("Video topic or creative brief") },
            placeholder = {
              Text("e.g. 3 lighting tricks that make smartphone Reels look like cinema")
            },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("topic_brief_input"),
            shape = MaterialTheme.shapes.medium,
          )

          AgentPipelineStepper(
            runState = agentRunState,
            onDismiss = onDismissAgentStatus,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { activeCharacter?.let { onOrchestrate(it) } },
              enabled = activeCharacter != null && !agentRunState.isRunning,
              modifier = Modifier.weight(1f).height(50.dp).testTag("orchestrate_button"),
              shape = MaterialTheme.shapes.medium,
            ) {
              if (agentRunState.isRunning) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text("Orchestrating...")
              } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.orchestrate_button))
              }
            }
            OutlinedButton(
              onClick = { activeCharacter?.let { onCreateBlank(it) } },
              enabled = activeCharacter != null && !agentRunState.isRunning,
              modifier = Modifier.height(50.dp).testTag("create_blank_button"),
              shape = MaterialTheme.shapes.medium,
              contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.create_manual_button), modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Blank")
            }
          }
        }
      }
    }

    // Productions List Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "9:16 Production Queue",
          style = MaterialTheme.typography.titleLarge,
        )
        Text(
          text = "Tap to open storyboard",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    when (productionsState) {
      is UiState.Loading -> {
        item {
          Box(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        }
      }
      is UiState.Error -> {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
          ) {
            Text(
              text = productionsState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      }
      is UiState.Success -> {
        val productions = productionsState.data
        if (productions.isEmpty()) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  Icons.Rounded.Movie,
                  contentDescription = null,
                  modifier = Modifier.size(36.dp),
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text("No 9:16 productions yet", style = MaterialTheme.typography.titleMedium)
                Text(
                  "Describe a topic above and launch the multi-agent studio to generate your first vertical storyboard.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(productions, key = { it.id }) { prod ->
            val linkedChar = characters.firstOrNull { it.id == prod.characterId }
            ProductionCard(
              production = prod,
              character = linkedChar,
              onClick = { onOpenProduction(prod.id) },
            )
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun StudioStatTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ProductionCard(
  production: VideoProduction,
  character: CreatorCharacter?,
  onClick: () -> Unit,
) {
  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .testTag("production_card_${production.id}"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 1.dp,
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
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StudioBadgePill(text = "${production.platform} • ${production.targetDurationSec}s")
          StudioBadgePill(
            text = production.status.uppercase(),
            containerColor =
              when (production.status) {
                "Published" -> MaterialTheme.colorScheme.tertiaryContainer
                "Ready" -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
              },
            contentColor =
              when (production.status) {
                "Published" -> MaterialTheme.colorScheme.onTertiaryContainer
                "Ready" -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
          )
        }
        Icon(
          Icons.AutoMirrored.Rounded.ArrowForward,
          contentDescription = "Open storyboard",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }

      Text(
        text = production.title,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      if (production.hookLine.isNotBlank()) {
        Text(
          text = "Hook: \"${production.hookLine}\"",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (character != null) {
          CharacterAvatar(character = character, size = 26.dp)
        }
        Text(
          text = "Host: ${production.characterName}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
