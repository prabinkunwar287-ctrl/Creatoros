package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CreatorCharacter(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val archetype: String = "",
  val visualDna: String = "",
  val voiceTone: String = "",
  val signaturePalette: String = "",
  val avatarKey: String = "aria",
  val customPhotoUri: String? = null,
  val accentHex: Long = 0xFF8B6EFFL,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PromptTemplate(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val category: String = "Hook",
  val templateText: String = "",
  val tags: String = "",
  val usageCount: Long = 0L,
  val favorite: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VideoProduction(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val topicBrief: String = "",
  val platform: String = "Reels",
  val targetDurationSec: Long = 30L,
  val characterId: String = "",
  val characterName: String = "",
  val hookLine: String = "",
  val retentionStrategy: String = "",
  val captionText: String = "",
  val hashtags: String = "",
  val status: String = "Draft",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StoryboardShot(
  @DocumentId val id: String = "",
  val userId: String = "",
  val productionId: String = "",
  val shotOrder: Long = 1L,
  val timecode: String = "00:00 - 00:04",
  val durationSec: Long = 4L,
  val shotType: String = "Hook Close-Up",
  val cameraMove: String = "Push In 9:16",
  val visualPrompt: String = "",
  val voiceoverLine: String = "",
  val onScreenText: String = "",
  val completed: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

enum class AgentStage(val label: String, val detail: String) {
  IDLE("Ready", "4-Agent 9:16 Pipeline standing by"),
  STRATEGIST("Strategist Agent", "Crafting 3s scroll-stop hook & retention beats..."),
  CONSISTENCY_AND_DIRECTOR(
    "Consistency + 9:16 Director",
    "Locking character DNA into timed 9:16 vertical shots...",
  ),
  SOCIAL_PACK("Social & Caption Agent", "Generating platform-native caption & tags..."),
  SAVING("Syncing Studio", "Committing storyboard to cloud workspace..."),
  COMPLETE("Production Ready", "Multi-agent 9:16 storyboard synced"),
  ERROR("Pipeline Error", "Agent orchestration encountered an error"),
}

enum class AiEngine(val label: String) {
  BUILTIN_CLOUD("Built-in AI"),
  OPENAI_CHATGPT("ChatGPT"),
}

data class AgentRunState(
  val stage: AgentStage = AgentStage.IDLE,
  val isRunning: Boolean = false,
  val lastProductionId: String? = null,
  val errorMessage: String? = null,
)
