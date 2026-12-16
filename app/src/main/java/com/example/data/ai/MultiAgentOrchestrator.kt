package com.example.data.ai

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.AgentStage
import com.example.data.model.AiEngine
import com.example.data.model.CreatorCharacter
import com.example.data.model.StoryboardShot
import com.example.data.model.VideoProduction
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "MultiAgentOrchestrator"
private const val OPENAI_MODEL = "gpt-4o-mini"
private const val OPENAI_ENDPOINT = "https://api.openai.com/v1/chat/completions"
private const val PRIMARY_FIREBASE_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_FIREBASE_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

data class OrchestratedProduction(
  val production: VideoProduction,
  val shots: List<StoryboardShot>,
)

data class RefinedPromptResult(
  val title: String,
  val templateText: String,
  val tags: String,
)

internal data class StrategistOutput(
  val title: String,
  val hookLine: String,
  val retentionStrategy: String,
  val beatOutline: List<String>,
)

internal data class SocialPackOutput(
  val captionText: String,
  val hashtags: String,
)

class MultiAgentOrchestrator(
  private val apiKeyProvider: () -> String = { BuildConfig.OPENAI_API_KEY },
) {

  private val openAiClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .build()
  }

  private val strategistSystem =
    "You are Agent 1 (Viral 9:16 Strategist) in CreatorOS. Design high-retention Reels, TikTok, and Shorts hooks and pacing beats."
  private val directorSystem =
    "You are Agent 2 (Character Consistency & 9:16 Vertical Director). Every visualPrompt MUST embed the character's exact visual DNA, wardrobe, and lighting with 9:16 vertical safe-zone framing."
  private val socialSystem =
    "You are Agent 3 (Social & Caption Packager). Write crisp platform-native captions and hashtags."
  private val refineSystem =
    "You are a Prompt Engineering Specialist for 9:16 AI video production. Craft reusable prompt templates with {{character}}, {{topic}}, {{platform}}, and {{style}} placeholders."

  private val strategistSchema by lazy {
    Schema.obj(
      properties =
        mapOf(
          "title" to Schema.string("Short compelling production title"),
          "hookLine" to Schema.string("Scroll-stopping 3-second opening spoken hook"),
          "retentionStrategy" to Schema.string("Brief pacing and retention plan"),
          "beatOutline" to
            Schema.array(
              items = Schema.string(),
              description = "4 concise story beats for 9:16 pacing",
            ),
        )
    )
  }

  private val directorSchema by lazy {
    Schema.obj(
      properties =
        mapOf(
          "shots" to
            Schema.array(
              items =
                Schema.obj(
                  properties =
                    mapOf(
                      "timecode" to Schema.string("MM:SS - MM:SS"),
                      "durationSec" to Schema.integer("Duration of this shot in seconds"),
                      "shotType" to Schema.string("Shot framing type"),
                      "cameraMove" to Schema.string("Camera movement in 9:16"),
                      "visualPrompt" to
                        Schema.string("Detailed 9:16 visual prompt preserving character visual DNA"),
                      "voiceoverLine" to Schema.string("Exact spoken line"),
                      "onScreenText" to Schema.string("Short kinetic overlay text"),
                    )
                ),
              description = "4 to 5 sequential 9:16 storyboard shots",
            )
        )
    )
  }

  private val socialSchema by lazy {
    Schema.obj(
      properties =
        mapOf(
          "captionText" to Schema.string("Platform-native social caption"),
          "hashtags" to Schema.string("Space-separated relevant hashtags"),
        )
    )
  }

  private val refineSchema by lazy {
    Schema.obj(
      properties =
        mapOf(
          "title" to Schema.string("Template title"),
          "templateText" to
            Schema.string(
              "Reusable prompt template containing {{character}}, {{topic}}, {{platform}}, and {{style}}"
            ),
          "tags" to Schema.string("Comma-separated tags"),
        )
    )
  }

  private fun createFirebaseModel(
    modelName: String,
    thinkingLevel: ThinkingLevel,
    systemInstructionText: String,
    schema: Schema,
  ): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      systemInstruction = content { text(systemInstructionText) },
      generationConfig =
        generationConfig {
          responseMimeType = "application/json"
          responseSchema = schema
          maxOutputTokens = 4096
          thinkingConfig = thinkingConfig { this.thinkingLevel = thinkingLevel }
        },
    )

  private val primaryStrategistModel by lazy {
    createFirebaseModel(PRIMARY_FIREBASE_MODEL, ThinkingLevel.LOW, strategistSystem, strategistSchema)
  }
  private val fallbackStrategistModel by lazy {
    createFirebaseModel(
      FALLBACK_FIREBASE_MODEL,
      ThinkingLevel.MINIMAL,
      strategistSystem,
      strategistSchema,
    )
  }

  private val primaryDirectorModel by lazy {
    createFirebaseModel(PRIMARY_FIREBASE_MODEL, ThinkingLevel.LOW, directorSystem, directorSchema)
  }
  private val fallbackDirectorModel by lazy {
    createFirebaseModel(
      FALLBACK_FIREBASE_MODEL,
      ThinkingLevel.MINIMAL,
      directorSystem,
      directorSchema,
    )
  }

  private val primarySocialModel by lazy {
    createFirebaseModel(PRIMARY_FIREBASE_MODEL, ThinkingLevel.LOW, socialSystem, socialSchema)
  }
  private val fallbackSocialModel by lazy {
    createFirebaseModel(FALLBACK_FIREBASE_MODEL, ThinkingLevel.MINIMAL, socialSystem, socialSchema)
  }

  private val primaryRefineModel by lazy {
    createFirebaseModel(PRIMARY_FIREBASE_MODEL, ThinkingLevel.LOW, refineSystem, refineSchema)
  }
  private val fallbackRefineModel by lazy {
    createFirebaseModel(FALLBACK_FIREBASE_MODEL, ThinkingLevel.MINIMAL, refineSystem, refineSchema)
  }

  fun isOpenAiConfigured(): Boolean {
    val key = apiKeyProvider().trim()
    return key.isNotBlank() && key != "YOUR_OPENAI_API_KEY"
  }

  fun defaultEngine(): AiEngine =
    if (isOpenAiConfigured()) AiEngine.OPENAI_CHATGPT else AiEngine.BUILTIN_CLOUD

  private fun isTransientFirebaseFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun generateJsonWithFirebase(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    userPrompt: String,
  ): JSONObject {
    suspend fun streamJson(model: GenerativeModel): String {
      val buffer = StringBuilder()
      model.generateContentStream(userPrompt).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
      return buffer.toString()
    }

    val rawJson =
      try {
        withTimeout(PRIMARY_TIMEOUT_MS) { streamJson(primary) }
      } catch (e: TimeoutCancellationException) {
        currentCoroutineContext().ensureActive()
        Log.w(TAG, "Primary Firebase AI model timed out; failing over to flash-lite", e)
        withTimeout(FALLBACK_TIMEOUT_MS) { streamJson(fallback) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (!isTransientFirebaseFailure(e)) {
          throw e
        }
        Log.w(TAG, "Primary Firebase AI model hit transient error; failing over to flash-lite", e)
        withTimeout(FALLBACK_TIMEOUT_MS) { streamJson(fallback) }
      }

    if (rawJson.isBlank()) {
      throw IllegalStateException("AI model returned an empty JSON response.")
    }
    return JSONObject(rawJson)
  }

  private suspend fun generateJsonWithOpenAi(
    systemInstruction: String,
    userPrompt: String,
  ): JSONObject =
    withContext(Dispatchers.IO) {
      val apiKey = apiKeyProvider().trim()
      if (apiKey.isBlank() || apiKey == "YOUR_OPENAI_API_KEY") {
        throw IllegalStateException(
          "OPENAI_API_KEY is not configured. Switch to Built-in AI or add OPENAI_API_KEY in AI Studio Secrets."
        )
      }

      val payload =
        JSONObject().apply {
          put("model", OPENAI_MODEL)
          put("response_format", JSONObject().put("type", "json_object"))
          put(
            "messages",
            JSONArray().apply {
              put(JSONObject().put("role", "system").put("content", systemInstruction))
              put(JSONObject().put("role", "user").put("content", userPrompt))
            },
          )
        }

      val request =
        Request.Builder()
          .url(OPENAI_ENDPOINT)
          .addHeader("Authorization", "Bearer $apiKey")
          .addHeader("Content-Type", "application/json")
          .post(payload.toString().toRequestBody("application/json".toMediaType()))
          .build()

      openAiClient.newCall(request).execute().use { response ->
        val bodyStr = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          val msg =
            runCatching {
                JSONObject(bodyStr).optJSONObject("error")?.optString("message").orEmpty()
              }
              .getOrNull()
              .orEmpty()
          throw IllegalStateException(
            "OpenAI HTTP ${response.code}: ${msg.ifBlank { response.message }}"
          )
        }
        val root = JSONObject(bodyStr)
        val contentStr =
          root.getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
        JSONObject(contentStr)
      }
    }

  suspend fun orchestrateProduction(
    userId: String,
    topicBrief: String,
    platform: String,
    targetDurationSec: Int,
    character: CreatorCharacter,
    optionalPromptInspiration: String?,
    engine: AiEngine = defaultEngine(),
    onStageChanged: (AgentStage) -> Unit,
  ): OrchestratedProduction {
    onStageChanged(AgentStage.STRATEGIST)
    val inspirationLine =
      optionalPromptInspiration?.takeIf { it.isNotBlank() }?.let {
        "\nReference Prompt Template to incorporate: $it"
      } ?: ""

    val strategistPrompt =
      """
      Topic Brief: $topicBrief
      Target Platform: $platform (9:16 vertical video)
      Target Duration: ${targetDurationSec}s
      Host Persona: ${character.name} (${character.archetype})
      Voice Tone: ${character.voiceTone}$inspirationLine

      Return JSON with keys: "title" (string), "hookLine" (string), "retentionStrategy" (string), "beatOutline" (array of 4 strings).
      """
        .trimIndent()

    val strategistJson =
      when (engine) {
        AiEngine.OPENAI_CHATGPT -> generateJsonWithOpenAi(strategistSystem, strategistPrompt)
        AiEngine.BUILTIN_CLOUD ->
          generateJsonWithFirebase(primaryStrategistModel, fallbackStrategistModel, strategistPrompt)
      }
    val strategist = parseStrategistOutput(strategistJson, topicBrief)

    onStageChanged(AgentStage.CONSISTENCY_AND_DIRECTOR)
    val directorPrompt =
      """
      Production Title: ${strategist.title}
      Platform: $platform (9:16 vertical)
      Total Target Duration: ${targetDurationSec}s
      Spoken Hook: ${strategist.hookLine}
      Narrative Beats: ${strategist.beatOutline.joinToString(" | ")}

      LOCKED CHARACTER IDENTITY (MUST preserve in EVERY shot's visualPrompt):
      - Name: ${character.name}
      - Visual DNA: ${character.visualDna}
      - Palette: ${character.signaturePalette}
      - Voice Tone: ${character.voiceTone}

      Return JSON with key "shots": an array of 4 to 5 objects, each with:
      "timecode" (string), "durationSec" (integer), "shotType" (string), "cameraMove" (string),
      "visualPrompt" (string), "voiceoverLine" (string), "onScreenText" (string).
      """
        .trimIndent()

    val directorJson =
      when (engine) {
        AiEngine.OPENAI_CHATGPT -> generateJsonWithOpenAi(directorSystem, directorPrompt)
        AiEngine.BUILTIN_CLOUD ->
          generateJsonWithFirebase(primaryDirectorModel, fallbackDirectorModel, directorPrompt)
      }
    val shots = parseDirectorShots(directorJson, userId, character.visualDna)
    if (shots.isEmpty()) {
      throw IllegalStateException("Director agent did not return any storyboard shots.")
    }

    onStageChanged(AgentStage.SOCIAL_PACK)
    val voiceoverSummary = shots.joinToString(" ") { it.voiceoverLine }.take(600)
    val socialPrompt =
      """
      Platform: $platform
      Title: ${strategist.title}
      Hook: ${strategist.hookLine}
      Script Summary: $voiceoverSummary

      Return JSON with keys "captionText" (string) and "hashtags" (string).
      """
        .trimIndent()

    val socialJson =
      when (engine) {
        AiEngine.OPENAI_CHATGPT -> generateJsonWithOpenAi(socialSystem, socialPrompt)
        AiEngine.BUILTIN_CLOUD ->
          generateJsonWithFirebase(primarySocialModel, fallbackSocialModel, socialPrompt)
      }
    val social = parseSocialPack(socialJson)

    val production =
      VideoProduction(
        userId = userId,
        title = strategist.title,
        topicBrief = topicBrief.take(1000),
        platform = platform,
        targetDurationSec = targetDurationSec.toLong(),
        characterId = character.id,
        characterName = character.name.take(60),
        hookLine = strategist.hookLine,
        retentionStrategy = strategist.retentionStrategy,
        captionText = social.captionText,
        hashtags = social.hashtags,
        status = "Ready",
      )

    return OrchestratedProduction(production = production, shots = shots)
  }

  suspend fun refinePromptTemplate(
    rawIdea: String,
    category: String,
    engine: AiEngine = defaultEngine(),
  ): RefinedPromptResult {
    val prompt =
      """
      Category: $category
      Creator Idea: $rawIdea

      Return JSON with keys: "title" (string), "templateText" (reusable prompt using {{character}}, {{topic}}, {{platform}}, {{style}}), "tags" (comma-separated string).
      """
        .trimIndent()

    val json =
      when (engine) {
        AiEngine.OPENAI_CHATGPT -> generateJsonWithOpenAi(refineSystem, prompt)
        AiEngine.BUILTIN_CLOUD ->
          generateJsonWithFirebase(primaryRefineModel, fallbackRefineModel, prompt)
      }
    return parseRefinedPrompt(json, rawIdea, category)
  }

  internal companion object {
    fun parseStrategistOutput(json: JSONObject, fallbackBrief: String): StrategistOutput {
      val title =
        json.optString("title", fallbackBrief.take(80)).ifBlank { fallbackBrief.take(80) }.take(120)
      val hookLine = json.optString("hookLine", "").take(400)
      val retentionStrategy = json.optString("retentionStrategy", "").take(600)
      val beatsArray = json.optJSONArray("beatOutline")
      val beats =
        if (beatsArray != null) {
          (0 until beatsArray.length()).map { beatsArray.optString(it) }.filter { it.isNotBlank() }
        } else {
          emptyList()
        }
      return StrategistOutput(
        title = title,
        hookLine = hookLine,
        retentionStrategy = retentionStrategy,
        beatOutline = beats,
      )
    }

    fun parseDirectorShots(
      json: JSONObject,
      userId: String,
      fallbackVisualDna: String,
    ): List<StoryboardShot> {
      val shotsJsonArray = json.optJSONArray("shots") ?: return emptyList()
      val shots = mutableListOf<StoryboardShot>()
      var cumulativeSec = 0L
      for (i in 0 until shotsJsonArray.length()) {
        val obj = shotsJsonArray.optJSONObject(i) ?: continue
        val dur = obj.optLong("durationSec", 6L).coerceIn(2L, 60L)
        val defaultTc =
          String.format(
            "%02d:%02d - %02d:%02d",
            cumulativeSec / 60,
            cumulativeSec % 60,
            (cumulativeSec + dur) / 60,
            (cumulativeSec + dur) % 60,
          )
        cumulativeSec += dur
        shots.add(
          StoryboardShot(
            userId = userId,
            shotOrder = (i + 1L),
            timecode = obj.optString("timecode", defaultTc).ifBlank { defaultTc }.take(40),
            durationSec = dur,
            shotType = obj.optString("shotType", "9:16 Scene").ifBlank { "9:16 Scene" }.take(80),
            cameraMove =
              obj.optString("cameraMove", "Push In 9:16").ifBlank { "Push In 9:16" }.take(80),
            visualPrompt =
              obj.optString("visualPrompt", fallbackVisualDna)
                .ifBlank { fallbackVisualDna }
                .take(1500),
            voiceoverLine = obj.optString("voiceoverLine", "").take(600),
            onScreenText = obj.optString("onScreenText", "").take(160),
            completed = false,
          )
        )
      }
      return shots
    }

    fun parseSocialPack(json: JSONObject): SocialPackOutput =
      SocialPackOutput(
        captionText = json.optString("captionText", "").take(1000),
        hashtags =
          json.optString("hashtags", "#CreatorOS #VerticalVideo")
            .ifBlank { "#CreatorOS #VerticalVideo" }
            .take(400),
      )

    fun parseRefinedPrompt(
      json: JSONObject,
      fallbackIdea: String,
      category: String,
    ): RefinedPromptResult =
      RefinedPromptResult(
        title =
          json.optString("title", "Custom $category Prompt")
            .ifBlank { "Custom $category Prompt" }
            .take(80),
        templateText =
          json.optString("templateText", fallbackIdea).ifBlank { fallbackIdea }.take(1500),
        tags = json.optString("tags", "9:16,creator,ai").ifBlank { "9:16,creator,ai" }.take(200),
      )
  }
}
