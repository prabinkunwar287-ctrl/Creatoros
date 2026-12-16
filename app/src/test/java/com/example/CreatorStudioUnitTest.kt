package com.example

import com.example.data.ai.MultiAgentOrchestrator
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CreatorStudioUnitTest {

  @Test
  fun `openAi config check rejects blank and placeholder keys`() {
    assertFalse(MultiAgentOrchestrator { "" }.isOpenAiConfigured())
    assertFalse(MultiAgentOrchestrator { "   " }.isOpenAiConfigured())
    assertFalse(MultiAgentOrchestrator { "YOUR_OPENAI_API_KEY" }.isOpenAiConfigured())
    assertTrue(MultiAgentOrchestrator { "sk-test-valid-key-12345" }.isOpenAiConfigured())
    assertEquals(
      com.example.data.model.AiEngine.BUILTIN_CLOUD,
      MultiAgentOrchestrator { "YOUR_OPENAI_API_KEY" }.defaultEngine(),
    )
    assertEquals(
      com.example.data.model.AiEngine.OPENAI_CHATGPT,
      MultiAgentOrchestrator { "sk-test-valid-key-12345" }.defaultEngine(),
    )
  }

  @Test
  fun `parseStrategistOutput parses fields and filters blank beats`() {
    val json =
      JSONObject()
        .put("title", "Cinema Lighting in 30 Seconds")
        .put("hookLine", "Stop shooting flat phone videos.")
        .put("retentionStrategy", "Cut every 4 seconds with bold lower-third cues.")
        .put("beatOutline", JSONArray(listOf("Hook", "", "Demo", "Loop CTA")))

    val result = MultiAgentOrchestrator.parseStrategistOutput(json, "Fallback brief")
    assertEquals("Cinema Lighting in 30 Seconds", result.title)
    assertEquals("Stop shooting flat phone videos.", result.hookLine)
    assertEquals("Cut every 4 seconds with bold lower-third cues.", result.retentionStrategy)
    assertEquals(listOf("Hook", "Demo", "Loop CTA"), result.beatOutline)
  }

  @Test
  fun `parseDirectorShots clamps duration and builds default timecodes`() {
    val shotsArray =
      JSONArray().apply {
        put(
          JSONObject()
            .put("durationSec", 1) // clamped to 2
            .put("shotType", "Hook Close-Up")
            .put("cameraMove", "Fast Push In")
            .put("visualPrompt", "") // falls back to DNA
            .put("voiceoverLine", "Watch closely.")
            .put("onScreenText", "3X BETTER LIGHTING")
        )
        put(
          JSONObject()
            .put("timecode", "00:02 - 00:10")
            .put("durationSec", 8)
            .put("shotType", "Key Light Demo")
            .put("cameraMove", "Orbit")
            .put("visualPrompt", "Aria Vance adjusting key light")
            .put("voiceoverLine", "Move the light 45 degrees.")
            .put("onScreenText", "45 DEGREE KEY")
        )
      }
    val json = JSONObject().put("shots", shotsArray)

    val shots =
      MultiAgentOrchestrator.parseDirectorShots(
        json = json,
        userId = "user_123",
        fallbackVisualDna = "Aria Vance sleek dark bob, charcoal blazer",
      )

    assertEquals(2, shots.size)
    assertEquals(1L, shots[0].shotOrder)
    assertEquals(2L, shots[0].durationSec)
    assertEquals("00:00 - 00:02", shots[0].timecode)
    assertEquals("Aria Vance sleek dark bob, charcoal blazer", shots[0].visualPrompt)
    assertEquals(2L, shots[1].shotOrder)
    assertEquals("00:02 - 00:10", shots[1].timecode)
    assertEquals("Aria Vance adjusting key light", shots[1].visualPrompt)
    assertEquals("user_123", shots[1].userId)
  }

  @Test
  fun `parseSocialPack and parseRefinedPrompt provide safe defaults`() {
    val emptySocial = MultiAgentOrchestrator.parseSocialPack(JSONObject())
    assertEquals("#CreatorOS #VerticalVideo", emptySocial.hashtags)

    val refined =
      MultiAgentOrchestrator.parseRefinedPrompt(
        json =
          JSONObject()
            .put("title", "Vertical Tech Hook")
            .put("templateText", "{{character}} explains {{topic}} on {{platform}} in {{style}}")
            .put("tags", "hook,tech,9:16"),
        fallbackIdea = "raw",
        category = "Hook",
      )
    assertEquals("Vertical Tech Hook", refined.title)
    assertTrue(refined.templateText.contains("{{character}}"))
    assertEquals("hook,tech,9:16", refined.tags)
  }
}
