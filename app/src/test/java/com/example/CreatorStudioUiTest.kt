package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.ai.RefinedPromptResult
import com.example.data.model.AgentRunState
import com.example.data.model.AiEngine
import com.example.data.model.CreatorCharacter
import com.example.data.model.PromptTemplate
import com.example.data.model.StoryboardShot
import com.example.data.model.UiState
import com.example.data.model.VideoProduction
import com.example.ui.screens.CharactersScreen
import com.example.ui.screens.ProductionDetailScreen
import com.example.ui.screens.PromptsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.CreatorOSTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class CreatorStudioUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val sampleCharacters =
    listOf(
      CreatorCharacter(
        id = "char_aria",
        userId = "u1",
        name = "Aria Vance",
        archetype = "Tech & AI Host",
        visualDna = "Sleek dark bob, charcoal blazer, amber rim light",
        voiceTone = "Crisp 155 WPM",
        signaturePalette = "Amber Rim + Slate",
        avatarKey = "aria",
        accentHex = 0xFFFFB020L,
      ),
      CreatorCharacter(
        id = "char_kael",
        userId = "u1",
        name = "Kael Mercer",
        archetype = "Visual Director",
        visualDna = "Curly dark hair, matte black glasses, cyan key light",
        voiceTone = "Filmmaker cadence",
        signaturePalette = "Cyan + Violet",
        avatarKey = "kael",
        accentHex = 0xFF8B6EFFL,
      ),
    )

  private val samplePrompts =
    listOf(
      PromptTemplate(
        id = "p1",
        userId = "u1",
        title = "3-Second Pattern Interrupt",
        category = "Hook",
        templateText = "9:16 close-up of {{character}} explaining {{topic}}.",
        tags = "hook,9:16",
        usageCount = 5L,
        favorite = true,
      ),
      PromptTemplate(
        id = "p2",
        userId = "u1",
        title = "Whip-Pan B-Roll",
        category = "9:16 Scene",
        templateText = "Fast whip-pan on {{platform}} highlighting {{topic}}.",
        tags = "transition,b-roll",
        usageCount = 2L,
        favorite = false,
      ),
    )

  private val sampleProduction =
    VideoProduction(
      id = "prod_1",
      userId = "u1",
      title = "Smartphone Cinema Tricks",
      topicBrief = "3 lighting tricks for Reels",
      platform = "Reels",
      targetDurationSec = 30L,
      characterId = "char_aria",
      characterName = "Aria Vance",
      hookLine = "Your phone camera isn't the problem.",
      retentionStrategy = "Cut every 4 seconds.",
      captionText = "Try key lighting today.",
      hashtags = "#ReelsTips #CreatorOS",
      status = "Ready",
    )

  private val sampleShots =
    listOf(
      StoryboardShot(
        id = "s1",
        userId = "u1",
        productionId = "prod_1",
        shotOrder = 1L,
        timecode = "00:00 - 00:04",
        durationSec = 4L,
        shotType = "Hook Close-Up",
        cameraMove = "Push In 9:16",
        visualPrompt = "Close-up of Aria Vance with warm amber rim light",
        voiceoverLine = "Your phone camera isn't the problem.",
        onScreenText = "FIX YOUR LIGHTING",
        completed = true,
      ),
      StoryboardShot(
        id = "s2",
        userId = "u1",
        productionId = "prod_1",
        shotOrder = 2L,
        timecode = "00:04 - 00:12",
        durationSec = 8L,
        shotType = "Key Light Demo",
        cameraMove = "Whip Pan",
        visualPrompt = "Medium shot of Aria Vance beside softbox",
        voiceoverLine = "Angle your key light at 45 degrees.",
        onScreenText = "45 DEGREE KEY",
        completed = false,
      ),
    )

  @Test
  fun `studio screen selects platform duration and launches blank or orchestrate`() {
    var observedPlatform = "Reels"
    var observedDuration = 30
    var observedEngine = AiEngine.BUILTIN_CLOUD
    var orchestrated = false
    var blankCreated = false

    composeTestRule.setContent {
      var selectedPlatform by remember { mutableStateOf("Reels") }
      var selectedDuration by remember { mutableIntStateOf(30) }
      var selectedEngine by remember { mutableStateOf(AiEngine.BUILTIN_CLOUD) }
      CreatorOSTheme {
        StudioScreen(
          charactersState = UiState.Success(sampleCharacters),
          promptsState = UiState.Success(samplePrompts),
          productionsState = UiState.Success(listOf(sampleProduction)),
          selectedCharacterId = "char_aria",
          isOpenAiConfigured = false,
          selectedEngine = selectedEngine,
          selectedPlatform = selectedPlatform,
          selectedDurationSec = selectedDuration,
          topicBrief = "Lighting tips",
          appliedPromptTitle = null,
          agentRunState = AgentRunState(),
          isDarkTheme = true,
          onToggleTheme = {},
          onSignOut = {},
          onSelectCharacter = {},
          onSelectEngine = {
            selectedEngine = it
            observedEngine = it
          },
          onSelectPlatform = {
            selectedPlatform = it
            observedPlatform = it
          },
          onSelectDuration = {
            selectedDuration = it
            observedDuration = it
          },
          onTopicBriefChange = {},
          onClearAppliedPrompt = {},
          onOrchestrate = { orchestrated = true },
          onCreateBlank = { blankCreated = true },
          onOpenProduction = {},
          onNavigateCharacters = {},
          onNavigatePrompts = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("CreatorOS").assertIsDisplayed()
    composeTestRule.onNodeWithTag("engine_chip_openai").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("platform_chip_tiktok").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("duration_chip_45").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("orchestrate_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("create_blank_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(AiEngine.OPENAI_CHATGPT, observedEngine)
    assertEquals("TikTok", observedPlatform)
    assertEquals(45, observedDuration)
    assertEquals(true, orchestrated)
    assertEquals(true, blankCreated)
  }

  @Test
  fun `prompts screen filters by search query`() {
    composeTestRule.setContent {
      CreatorOSTheme {
        PromptsScreen(
          promptsState = UiState.Success(samplePrompts),
          charactersState = UiState.Success(sampleCharacters),
          onToggleFavorite = {},
          onSavePrompt = {},
          onDeletePrompt = {},
          onUseInStudio = { _, _ -> },
          onRefineWithAi = { _, _ -> RefinedPromptResult("T", "B", "tag") },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("3-Second Pattern Interrupt").assertIsDisplayed()

    composeTestRule.onNodeWithTag("prompt_search_input").performTextInput("Whip-Pan")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Whip-Pan B-Roll").assertIsDisplayed()
    composeTestRule.onNodeWithText("3-Second Pattern Interrupt").assertDoesNotExist()
  }

  @Test
  fun `characters screen displays visual DNA and triggers studio lock`() {
    var lockedId = ""
    composeTestRule.setContent {
      CreatorOSTheme {
        CharactersScreen(
          charactersState = UiState.Success(sampleCharacters),
          selectedCharacterId = "char_aria",
          onSelectForStudio = { lockedId = it.id },
          onSaveCharacter = {},
          onDeleteCharacter = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Aria Vance").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lock_character_char_kael").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals("char_kael", lockedId)
  }

  @Test
  fun `production detail screen switches timeline shots`() {
    composeTestRule.setContent {
      CreatorOSTheme {
        ProductionDetailScreen(
          productionState = UiState.Success(sampleProduction),
          shotsState = UiState.Success(sampleShots),
          characters = sampleCharacters,
          onBack = {},
          onUpdateStatus = {},
          onDeleteProduction = {},
          onToggleShotCompleted = {},
          onSaveShot = {},
          onDeleteShot = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("share_production_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("timeline_shot_2").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Key Light Demo").performScrollTo().assertIsDisplayed()
  }
}
