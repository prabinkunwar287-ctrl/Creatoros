package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.MultiAgentOrchestrator
import com.example.data.model.AgentRunState
import com.example.data.model.AgentStage
import com.example.data.model.AiEngine
import com.example.data.model.CreatorCharacter
import com.example.data.model.PromptTemplate
import com.example.data.model.StoryboardShot
import com.example.data.model.UiState
import com.example.data.model.VideoProduction
import com.example.data.repository.CreatorFirestoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CreatorStudioViewModel(
  private val repository: CreatorFirestoreRepository,
  private val orchestrator: MultiAgentOrchestrator,
  val currentUserId: String,
) : ViewModel() {

  private fun <T> Flow<T>.asUiStateFlow(errorLabel: String): StateFlow<UiState<T>> =
    this.map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, errorLabel, rootError)
        emit(UiState.Error(rootError.message ?: errorLabel))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val charactersState: StateFlow<UiState<List<CreatorCharacter>>> =
    repository.observeCharacters(currentUserId).asUiStateFlow("Failed to load AI characters")

  val promptsState: StateFlow<UiState<List<PromptTemplate>>> =
    repository.observePrompts(currentUserId).asUiStateFlow("Failed to load prompt library")

  val productionsState: StateFlow<UiState<List<VideoProduction>>> =
    repository.observeProductions(currentUserId).asUiStateFlow("Failed to load 9:16 productions")

  private val _agentRunState = MutableStateFlow(AgentRunState())
  val agentRunState: StateFlow<AgentRunState> = _agentRunState.asStateFlow()

  val isOpenAiConfigured: Boolean
    get() = orchestrator.isOpenAiConfigured()

  private val _selectedEngine = MutableStateFlow(orchestrator.defaultEngine())
  val selectedEngine: StateFlow<AiEngine> = _selectedEngine.asStateFlow()

  private val _topicBrief = MutableStateFlow("")
  val topicBrief: StateFlow<String> = _topicBrief.asStateFlow()

  private val _selectedPlatform = MutableStateFlow("Reels")
  val selectedPlatform: StateFlow<String> = _selectedPlatform.asStateFlow()

  private val _selectedDurationSec = MutableStateFlow(30)
  val selectedDurationSec: StateFlow<Int> = _selectedDurationSec.asStateFlow()

  private val _selectedCharacterId = MutableStateFlow<String?>(null)
  val selectedCharacterId: StateFlow<String?> = _selectedCharacterId.asStateFlow()

  private val _appliedPromptTitle = MutableStateFlow<String?>(null)
  val appliedPromptTitle: StateFlow<String?> = _appliedPromptTitle.asStateFlow()

  private val _appliedPromptText = MutableStateFlow<String?>(null)
  val appliedPromptText: StateFlow<String?> = _appliedPromptText.asStateFlow()

  private val _isDarkTheme = MutableStateFlow(true)
  val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

  init {
    viewModelScope.launch {
      repository.seedStarterStudioIfEmpty(currentUserId).onFailure { e ->
        Log.w(TAG, "Starter seed skipped or failed: ${e.message}")
      }
    }
  }

  fun toggleTheme() {
    _isDarkTheme.value = !_isDarkTheme.value
  }

  fun updateTopicBrief(text: String) {
    _topicBrief.value = text
  }

  fun selectPlatform(platform: String) {
    _selectedPlatform.value = platform
  }

  fun selectDuration(seconds: Int) {
    _selectedDurationSec.value = seconds
  }

  fun selectEngine(engine: AiEngine) {
    _selectedEngine.value = engine
  }

  fun selectCharacter(characterId: String) {
    _selectedCharacterId.value = characterId
  }

  fun applyPromptToStudio(prompt: PromptTemplate, filledBriefOverride: String? = null) {
    _appliedPromptTitle.value = prompt.title
    _appliedPromptText.value = filledBriefOverride?.takeIf { it.isNotBlank() } ?: prompt.templateText
    if (!filledBriefOverride.isNullOrBlank() && _topicBrief.value.isBlank()) {
      _topicBrief.value = filledBriefOverride.take(400)
    }
    viewModelScope.launch { repository.incrementPromptUsage(currentUserId, prompt.id) }
    showMessage("Loaded \"${prompt.title}\" into Studio brief")
  }

  fun clearAppliedPrompt() {
    _appliedPromptTitle.value = null
    _appliedPromptText.value = null
  }

  fun clearSnackbar() {
    _snackbarMessage.value = null
  }

  fun clearAgentStatus() {
    _agentRunState.value = AgentRunState()
  }

  fun notifyUser(msg: String) {
    showMessage(msg)
  }

  private fun showMessage(msg: String) {
    _snackbarMessage.value = msg
  }

  fun orchestrateProduction(
    character: CreatorCharacter,
    onProductionCreated: (String) -> Unit,
  ) {
    val brief = _topicBrief.value.trim()
    if (brief.isBlank()) {
      showMessage("Enter a topic or video brief first.")
      return
    }
    if (_agentRunState.value.isRunning) return

    viewModelScope.launch {
      _agentRunState.value = AgentRunState(stage = AgentStage.STRATEGIST, isRunning = true)
      try {
        val result =
          orchestrator.orchestrateProduction(
            userId = currentUserId,
            topicBrief = brief,
            platform = _selectedPlatform.value,
            targetDurationSec = _selectedDurationSec.value,
            character = character,
            optionalPromptInspiration = _appliedPromptText.value,
            engine = _selectedEngine.value,
            onStageChanged = { stage ->
              _agentRunState.value = _agentRunState.value.copy(stage = stage, isRunning = true)
            },
          )
        _agentRunState.value = AgentRunState(stage = AgentStage.SAVING, isRunning = true)
        val saveResult =
          repository.createProductionWithShots(
            userId = currentUserId,
            production = result.production,
            shots = result.shots,
          )
        saveResult
          .onSuccess { prodId ->
            _topicBrief.value = ""
            _appliedPromptTitle.value = null
            _appliedPromptText.value = null
            _agentRunState.value =
              AgentRunState(
                stage = AgentStage.COMPLETE,
                isRunning = false,
                lastProductionId = prodId,
              )
            onProductionCreated(prodId)
          }
          .onFailure { e ->
            _agentRunState.value =
              AgentRunState(
                stage = AgentStage.ERROR,
                isRunning = false,
                errorMessage = e.localizedMessage ?: "Failed to save production",
              )
          }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Multi-agent orchestration timed out", e)
        _agentRunState.value =
          AgentRunState(
            stage = AgentStage.ERROR,
            isRunning = false,
            errorMessage = "AI orchestration timed out. Please try again.",
          )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Multi-agent orchestration failed", e)
        _agentRunState.value =
          AgentRunState(
            stage = AgentStage.ERROR,
            isRunning = false,
            errorMessage = e.localizedMessage ?: "AI orchestration failed.",
          )
      }
    }
  }

  fun createBlankProduction(character: CreatorCharacter, onCreated: (String) -> Unit) {
    val brief = _topicBrief.value.trim().ifBlank { "Custom 9:16 creator storyboard" }
    viewModelScope.launch {
      val prod =
        VideoProduction(
          userId = currentUserId,
          title = brief.take(72),
          topicBrief = brief,
          platform = _selectedPlatform.value,
          targetDurationSec = _selectedDurationSec.value.toLong(),
          characterId = character.id,
          characterName = character.name,
          hookLine = "Open with a bold 3-second visual hook in 9:16 vertical framing.",
          retentionStrategy = "Keep cuts tight every 4-6 seconds with clear safe-zone text.",
          captionText = "Produced with ${character.name} in CreatorOS.",
          hashtags = "#CreatorOS #VerticalVideo",
          status = "Draft",
        )
      val starterShot =
        StoryboardShot(
          userId = currentUserId,
          shotOrder = 1L,
          timecode = "00:00 - 00:05",
          durationSec = 5L,
          shotType = "Hook Close-Up",
          cameraMove = "Push In 9:16",
          visualPrompt = "9:16 vertical close-up of ${character.name}: ${character.visualDna}",
          voiceoverLine = "Start with your strongest hook line here.",
          onScreenText = "HOOK LINE HERE",
          completed = false,
        )
      repository
        .createProductionWithShots(currentUserId, prod, listOf(starterShot))
        .onSuccess { id ->
          _topicBrief.value = ""
          onCreated(id)
        }
        .onFailure { e -> showMessage(e.localizedMessage ?: "Could not create project") }
    }
  }

  fun saveCharacter(character: CreatorCharacter) {
    viewModelScope.launch {
      repository
        .saveCharacter(currentUserId, character)
        .onSuccess { showMessage("Saved ${character.name}") }
        .onFailure { e -> showMessage(e.localizedMessage ?: "Failed to save character") }
    }
  }

  fun deleteCharacter(characterId: String) {
    viewModelScope.launch {
      repository
        .deleteCharacter(currentUserId, characterId)
        .onSuccess { showMessage("Character deleted") }
        .onFailure { e -> showMessage(e.localizedMessage ?: "Failed to delete character") }
    }
  }

  fun savePrompt(prompt: PromptTemplate) {
    viewModelScope.launch {
      repository
        .savePrompt(currentUserId, prompt)
        .onSuccess { showMessage("Prompt saved to library") }
        .onFailure { e -> showMessage(e.localizedMessage ?: "Failed to save prompt") }
    }
  }

  fun togglePromptFavorite(prompt: PromptTemplate) {
    viewModelScope.launch {
      repository
        .togglePromptFavorite(currentUserId, prompt.id, !prompt.favorite)
        .onFailure { e -> showMessage(e.localizedMessage ?: "Failed to update favorite") }
    }
  }

  fun deletePrompt(promptId: String) {
    viewModelScope.launch {
      repository
        .deletePrompt(currentUserId, promptId)
        .onSuccess { showMessage("Prompt removed") }
        .onFailure { e -> showMessage(e.localizedMessage ?: "Failed to delete prompt") }
    }
  }

  suspend fun refinePromptWithAi(rawIdea: String, category: String) =
    orchestrator.refinePromptTemplate(rawIdea, category, _selectedEngine.value)

  fun observeProduction(productionId: String): StateFlow<UiState<VideoProduction?>> =
    repository
      .observeProduction(currentUserId, productionId)
      .asUiStateFlow("Failed to load production")

  fun observeShots(productionId: String): StateFlow<UiState<List<StoryboardShot>>> =
    repository.observeShots(currentUserId, productionId).asUiStateFlow("Failed to load shots")

  fun updateProductionStatus(productionId: String, status: String) {
    viewModelScope.launch {
      repository
        .updateProductionStatus(currentUserId, productionId, status)
        .onSuccess { showMessage("Status updated to $status") }
        .onFailure { e -> showMessage(e.localizedMessage ?: "Failed to update status") }
    }
  }

  fun deleteProduction(productionId: String, onDeleted: () -> Unit) {
    viewModelScope.launch {
      repository
        .deleteProduction(currentUserId, productionId)
        .onSuccess {
          showMessage("Production deleted")
          onDeleted()
        }
        .onFailure { e -> showMessage(e.localizedMessage ?: "Failed to delete production") }
    }
  }

  fun toggleShotCompleted(productionId: String, shot: StoryboardShot) {
    viewModelScope.launch {
      repository
        .toggleShotCompleted(currentUserId, productionId, shot.id, !shot.completed)
        .onFailure { e -> showMessage(e.localizedMessage ?: "Failed to update shot") }
    }
  }

  fun saveShot(productionId: String, shot: StoryboardShot) {
    viewModelScope.launch {
      repository
        .saveShot(currentUserId, productionId, shot)
        .onSuccess { showMessage("Shot saved") }
        .onFailure { e -> showMessage(e.localizedMessage ?: "Failed to save shot") }
    }
  }

  fun deleteShot(productionId: String, shotId: String) {
    viewModelScope.launch {
      repository
        .deleteShot(currentUserId, productionId, shotId)
        .onSuccess { showMessage("Shot removed") }
        .onFailure { e -> showMessage(e.localizedMessage ?: "Failed to delete shot") }
    }
  }

  private companion object {
    const val TAG = "CreatorStudioVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
