package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CreatorCharacter
import com.example.data.model.PromptTemplate
import com.example.data.model.StoryboardShot
import com.example.data.model.VideoProduction
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CreatorFirestoreRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireVerifiedUserId(expectedUserId: String): String {
    val uid = auth.currentUser?.uid ?: error("User must be signed in with Google before writing.")
    check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user write." }
    return uid
  }

  private fun charactersCol(userId: String) =
    db.collection("users").document(userId).collection("characters")

  private fun promptsCol(userId: String) =
    db.collection("users").document(userId).collection("prompts")

  private fun productionsCol(userId: String) =
    db.collection("users").document(userId).collection("productions")

  private fun shotsCol(userId: String, productionId: String) =
    productionsCol(userId).document(productionId).collection("shots")

  fun observeCharacters(userId: String): Flow<List<CreatorCharacter>> =
    charactersCol(userId)
      .orderBy("createdAt", Query.Direction.ASCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(CreatorCharacter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observePrompts(userId: String): Flow<List<PromptTemplate>> =
    promptsCol(userId)
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(PromptTemplate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeProductions(userId: String): Flow<List<VideoProduction>> =
    productionsCol(userId)
      .orderBy("updatedAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(VideoProduction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeProduction(userId: String, productionId: String): Flow<VideoProduction?> =
    productionsCol(userId)
      .document(productionId)
      .snapshots()
      .map { snap ->
        if (snap.exists()) {
          snap.toObject(VideoProduction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      }

  fun observeShots(userId: String, productionId: String): Flow<List<StoryboardShot>> =
    shotsCol(userId, productionId)
      .orderBy("shotOrder", Query.Direction.ASCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(StoryboardShot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  suspend fun seedStarterStudioIfEmpty(userId: String): Result<Unit> {
    val path = "users/$userId/characters"
    return try {
      val uid = requireVerifiedUserId(userId)
      val existing = charactersCol(uid).limit(1).get().await()
      if (!existing.isEmpty) return Result.success(Unit)

      val batch = db.batch()
      val ariaRef = charactersCol(uid).document("char_aria")
      val kaelRef = charactersCol(uid).document("char_kael")
      val novaRef = charactersCol(uid).document("char_nova")

      batch.set(
        ariaRef,
        mapOf(
          "userId" to uid,
          "name" to "Aria Vance",
          "archetype" to "Tech & AI Host",
          "visualDna" to
            "Young woman with sleek dark chin-length bob hair, minimalist charcoal blazer over black turtleneck, warm amber rim light and subtle electric violet studio backlight, 35mm cinema lens shallow DOF",
          "voiceTone" to "Crisp, high-clarity, confident 155 WPM explainer energy",
          "signaturePalette" to "Amber Rim + Obsidian Slate",
          "avatarKey" to "aria",
          "accentHex" to 0xFFFFB020L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      batch.set(
        kaelRef,
        mapOf(
          "userId" to uid,
          "name" to "Kael Mercer",
          "archetype" to "Visual Director",
          "visualDna" to
            "Expressive creative director with short curly dark hair, round minimalist matte-black glasses, structured slate overshirt over navy tee, cool cyan key light and warm practical lamp bokeh behind",
          "voiceTone" to "Conversational, rhythmic filmmaker cadence with punchy pauses",
          "signaturePalette" to "Cyan Key + Violet Fill",
          "avatarKey" to "kael",
          "accentHex" to 0xFF8B6EFFL,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      batch.set(
        novaRef,
        mapOf(
          "userId" to uid,
          "name" to "Nova-7",
          "archetype" to "Future Storyteller",
          "visualDna" to
            "Sleek stylized 3D futuristic narrator with dark swept hair, translucent glowing violet AR visor over left eye, tailored silver-gray tech collar with subtle gold rim lighting on obsidian studio void",
          "voiceTone" to "Calm, cinematic, authoritative sci-fi narration",
          "signaturePalette" to "Silver Tech + Violet Visor",
          "avatarKey" to "nova",
          "accentHex" to 0xFF14D99BL,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      val starterPrompts =
        listOf(
          Triple("prompt_hook", "3-Second Pattern Interrupt Hook", "Hook") to
            Triple(
              "9:16 vertical close-up of {{character}} leaning toward camera in {{style}} lighting, snapping fingers on frame 4 as holographic {{topic}} UI pops in, bold kinetic hook line for {{platform}}.",
              "hook,9:16,retention,opening",
              true,
            ),
          Triple("prompt_lock", "Character Consistency Anchor", "Character Lock") to
            Triple(
              "Maintain exact facial identity, hair silhouette, and wardrobe of {{character}}. Vertical 9:16 medium shot, 35mm anamorphic lens, clean headroom for {{platform}} captions, topic: {{topic}}.",
              "consistency,identity,lens",
              true,
            ),
          Triple("prompt_whip", "Dynamic Whip-Pan B-Roll Cut", "9:16 Scene") to
            Triple(
              "Fast whip-pan transition from {{character}} studio desk into macro B-roll illustrating {{topic}}, {{style}} color grade, high-contrast rim light, vertical 9:16 framing.",
              "b-roll,whip-pan,transition",
              false,
            ),
          Triple("prompt_split", "Split-Screen Proof Overlay", "9:16 Scene") to
            Triple(
              "Upper 55% frame shows {{character}} reacting and explaining {{topic}}; lower 45% displays clean {{platform}} workflow visual with high-legibility subtitle safe zone.",
              "split-screen,tutorial,safe-zone",
              false,
            ),
          Triple("prompt_sfx", "Rhythmic Sound Design Cue", "Audio/SFX") to
            Triple(
              "Sub-bass riser (0.4s) into crisp mechanical shutter click on beat 1, warm synth bed at -18dB under {{character}} speaking about {{topic}}.",
              "sfx,mix,pacing",
              false,
            ),
          Triple("prompt_cta", "Loopable End-Card CTA", "CTA") to
            Triple(
              "{{character}} delivers final takeaway on {{topic}} while slowly stepping back to frame center, seamless audio bridge back to first frame for {{platform}} auto-loop.",
              "cta,loop,watchtime",
              true,
            ),
        )

      starterPrompts.forEachIndexed { idx, (idTitleCat, bodyTagsFav) ->
        val (id, title, cat) = idTitleCat
        val (body, tags, fav) = bodyTagsFav
        batch.set(
          promptsCol(uid).document(id),
          mapOf(
            "userId" to uid,
            "title" to title,
            "category" to cat,
            "templateText" to body,
            "tags" to tags,
            "usageCount" to (12L - idx),
            "favorite" to fav,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      val prod1Ref = productionsCol(uid).document("prod_starter_1")
      batch.set(
        prod1Ref,
        mapOf(
          "userId" to uid,
          "title" to "3 Camera Tricks That Double 9:16 Watch Time",
          "topicBrief" to
            "Teach creators how framing headroom, whip-pan transitions, and rim lighting keep viewers watching vertical shorts past 10 seconds.",
          "platform" to "Reels",
          "targetDurationSec" to 30L,
          "characterId" to "char_kael",
          "characterName" to "Kael Mercer",
          "hookLine" to
            "Your 9:16 videos lose 60% of viewers in 2 seconds—because of this framing mistake.",
          "retentionStrategy" to
            "Open with visual contrast comparison in 0-3s, deliver 3 rapid tactile tips at 8s intervals, close with a seamless loop bridge.",
          "captionText" to
            "Stop framing your Reels like widescreen cinema. Leave 18% headroom for UI overlays and cut on motion every 4 seconds.",
          "hashtags" to "#VerticalVideo #ReelsTips #CreatorWorkflow #Filmmaking916",
          "status" to "Ready",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      val starterShots =
        listOf(
          mapOf(
            "userId" to uid,
            "productionId" to "prod_starter_1",
            "shotOrder" to 1L,
            "timecode" to "00:00 - 00:04",
            "durationSec" to 4L,
            "shotType" to "Hook Close-Up",
            "cameraMove" to "Quick Push-In 9:16",
            "visualPrompt" to
              "9:16 vertical close-up of Kael Mercer (short curly hair, round matte-black glasses, slate overshirt) leaning forward, cool cyan key light, shallow cinema bokeh, crisp headroom.",
            "voiceoverLine" to
              "Your 9:16 videos lose sixty percent of viewers in two seconds because of one framing mistake.",
            "onScreenText" to "WHY 60% SCROLL AWAY",
            "completed" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
          mapOf(
            "userId" to uid,
            "productionId" to "prod_starter_1",
            "shotOrder" to 2L,
            "timecode" to "00:04 - 00:12",
            "durationSec" to 8L,
            "shotType" to "Safe-Zone Demo",
            "cameraMove" to "Whip Pan Right",
            "visualPrompt" to
              "9:16 vertical medium shot of Kael Mercer gesturing to upper third safe zone grid overlay, warm practical lamp glow in background, slate overshirt.",
            "voiceoverLine" to
              "Tip one: keep the top eighteen percent clear so platform icons never cover your eyes or captions.",
            "onScreenText" to "01 / RESPECT SAFE ZONES",
            "completed" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
          mapOf(
            "userId" to uid,
            "productionId" to "prod_starter_1",
            "shotOrder" to 3L,
            "timecode" to "00:12 - 00:22",
            "durationSec" to 10L,
            "shotType" to "Cut-On-Motion B-Roll",
            "cameraMove" to "Handheld Micro-Orbit",
            "visualPrompt" to
              "9:16 vertical over-the-shoulder shot of Kael Mercer holding cinema lens next to vertical phone rig, cyan and violet studio rim light.",
            "voiceoverLine" to
              "Tip two: cut on physical motion every four seconds so the brain treats every beat like a brand new scene.",
            "onScreenText" to "02 / CUT ON MOTION",
            "completed" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
          mapOf(
            "userId" to uid,
            "productionId" to "prod_starter_1",
            "shotOrder" to 4L,
            "timecode" to "00:22 - 00:30",
            "durationSec" to 8L,
            "shotType" to "Direct-to-Cam CTA",
            "cameraMove" to "Slow Pull-Back",
            "visualPrompt" to
              "9:16 vertical medium close-up of Kael Mercer smiling slightly, pointing to saved preset card, seamless framing match to shot 1.",
            "voiceoverLine" to
              "Save this framing checklist before your next shoot, and notice how fast your retention curve flattens out.",
            "onScreenText" to "SAVE FOR NEXT SHOOT",
            "completed" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )

      starterShots.forEachIndexed { i, shotMap ->
        batch.set(shotsCol(uid, "prod_starter_1").document("shot_${i + 1}"), shotMap)
      }

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun saveCharacter(userId: String, character: CreatorCharacter): Result<String> {
    val isNew = character.id.isBlank()
    val docRef =
      if (isNew) charactersCol(userId).document() else charactersCol(userId).document(character.id)
    val docPath = docRef.path
    return try {
      val uid = requireVerifiedUserId(userId)
      val name = character.name.trim().take(60)
      val archetype = character.archetype.trim().take(60)
      val visualDna = character.visualDna.trim().take(600)
      val voiceTone = character.voiceTone.trim().take(200)
      val palette = character.signaturePalette.trim().take(80)
      require(name.isNotBlank() && archetype.isNotBlank() && visualDna.isNotBlank()) {
        "Character name, archetype, and visual DNA cannot be empty."
      }
      val avatarKey =
        if (character.avatarKey in setOf("aria", "kael", "nova", "custom")) character.avatarKey
        else "aria"
      val photoUri = character.customPhotoUri?.take(500)?.takeIf { it.isNotBlank() }

      if (isNew) {
        val payload =
          mapOf(
              "userId" to uid,
              "name" to name,
              "archetype" to archetype,
              "visualDna" to visualDna,
              "voiceTone" to voiceTone.ifBlank { "Crisp, clear creator delivery" },
              "signaturePalette" to palette.ifBlank { "Studio Obsidian + Violet" },
              "avatarKey" to avatarKey,
              "customPhotoUri" to photoUri,
              "accentHex" to character.accentHex,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            .filterValues { it != null }
        docRef.set(payload).await()
      } else {
        val updates =
          mapOf(
              "name" to name,
              "archetype" to archetype,
              "visualDna" to visualDna,
              "voiceTone" to voiceTone.ifBlank { "Crisp, clear creator delivery" },
              "signaturePalette" to palette.ifBlank { "Studio Obsidian + Violet" },
              "avatarKey" to avatarKey,
              "customPhotoUri" to photoUri,
              "accentHex" to character.accentHex,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            .filterValues { it != null }
        docRef.update(updates).await()
      }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteCharacter(userId: String, characterId: String): Result<Unit> {
    val docPath = "users/$userId/characters/$characterId"
    return try {
      val uid = requireVerifiedUserId(userId)
      require(characterId.isNotBlank()) { "Character ID must not be blank." }
      charactersCol(uid).document(characterId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun savePrompt(userId: String, prompt: PromptTemplate): Result<String> {
    val isNew = prompt.id.isBlank()
    val docRef = if (isNew) promptsCol(userId).document() else promptsCol(userId).document(prompt.id)
    val docPath = docRef.path
    return try {
      val uid = requireVerifiedUserId(userId)
      val title = prompt.title.trim().take(80)
      val category =
        if (prompt.category in setOf("Hook", "9:16 Scene", "Character Lock", "Audio/SFX", "CTA")) {
          prompt.category
        } else {
          "Hook"
        }
      val templateText = prompt.templateText.trim().take(1500)
      val tags = prompt.tags.trim().take(200)
      require(title.isNotBlank() && templateText.isNotBlank()) {
        "Prompt title and template text cannot be empty."
      }

      if (isNew) {
        docRef
          .set(
            mapOf(
              "userId" to uid,
              "title" to title,
              "category" to category,
              "templateText" to templateText,
              "tags" to tags,
              "usageCount" to 0L,
              "favorite" to prompt.favorite,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        docRef
          .update(
            mapOf(
              "title" to title,
              "category" to category,
              "templateText" to templateText,
              "tags" to tags,
              "favorite" to prompt.favorite,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun togglePromptFavorite(userId: String, promptId: String, newFavorite: Boolean): Result<Unit> {
    val docPath = "users/$userId/prompts/$promptId"
    return try {
      val uid = requireVerifiedUserId(userId)
      promptsCol(uid)
        .document(promptId)
        .update(mapOf("favorite" to newFavorite, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun incrementPromptUsage(userId: String, promptId: String): Result<Unit> {
    val docPath = "users/$userId/prompts/$promptId"
    return try {
      val uid = requireVerifiedUserId(userId)
      promptsCol(uid)
        .document(promptId)
        .update(
          mapOf(
            "usageCount" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deletePrompt(userId: String, promptId: String): Result<Unit> {
    val docPath = "users/$userId/prompts/$promptId"
    return try {
      val uid = requireVerifiedUserId(userId)
      promptsCol(uid).document(promptId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun createProductionWithShots(
    userId: String,
    production: VideoProduction,
    shots: List<StoryboardShot>,
  ): Result<String> {
    val prodRef = productionsCol(userId).document()
    val docPath = prodRef.path
    return try {
      val uid = requireVerifiedUserId(userId)
      val platform =
        if (production.platform in setOf("Reels", "TikTok", "Shorts")) production.platform else "Reels"
      val status =
        if (production.status in setOf("Draft", "Ready", "Published")) production.status else "Ready"
      val batch = db.batch()
      batch.set(
        prodRef,
        mapOf(
          "userId" to uid,
          "title" to production.title.trim().take(120).ifBlank { "Untitled 9:16 Reel" },
          "topicBrief" to production.topicBrief.trim().take(1000).ifBlank { "9:16 creator production" },
          "platform" to platform,
          "targetDurationSec" to production.targetDurationSec.coerceIn(5L, 180L),
          "characterId" to production.characterId.take(128).ifBlank { "char_aria" },
          "characterName" to production.characterName.trim().take(60).ifBlank { "Aria Vance" },
          "hookLine" to production.hookLine.trim().take(400),
          "retentionStrategy" to production.retentionStrategy.trim().take(600),
          "captionText" to production.captionText.trim().take(1000),
          "hashtags" to production.hashtags.trim().take(400),
          "status" to status,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      shots.take(20).forEachIndexed { index, shot ->
        val shotRef = shotsCol(uid, prodRef.id).document()
        batch.set(
          shotRef,
          mapOf(
            "userId" to uid,
            "productionId" to prodRef.id,
            "shotOrder" to (index + 1L),
            "timecode" to shot.timecode.trim().take(40).ifBlank { "00:00 - 00:05" },
            "durationSec" to shot.durationSec.coerceIn(1L, 120L),
            "shotType" to shot.shotType.trim().take(80).ifBlank { "9:16 Scene" },
            "cameraMove" to shot.cameraMove.trim().take(80).ifBlank { "Push In" },
            "visualPrompt" to shot.visualPrompt.trim().take(1500).ifBlank { "9:16 vertical studio shot" },
            "voiceoverLine" to shot.voiceoverLine.trim().take(600),
            "onScreenText" to shot.onScreenText.trim().take(160),
            "completed" to shot.completed,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      batch.commit().await()
      Result.success(prodRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateProductionStatus(userId: String, productionId: String, status: String): Result<Unit> {
    val docPath = "users/$userId/productions/$productionId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val safeStatus = if (status in setOf("Draft", "Ready", "Published")) status else "Draft"
      productionsCol(uid)
        .document(productionId)
        .update(mapOf("status" to safeStatus, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteProduction(userId: String, productionId: String): Result<Unit> {
    val docPath = "users/$userId/productions/$productionId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val existingShots = shotsCol(uid, productionId).get().await()
      val batch = db.batch()
      existingShots.documents.forEach { batch.delete(it.reference) }
      batch.delete(productionsCol(uid).document(productionId))
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun toggleShotCompleted(
    userId: String,
    productionId: String,
    shotId: String,
    newCompleted: Boolean,
  ): Result<Unit> {
    val docPath = "users/$userId/productions/$productionId/shots/$shotId"
    return try {
      val uid = requireVerifiedUserId(userId)
      shotsCol(uid, productionId)
        .document(shotId)
        .update(mapOf("completed" to newCompleted, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun saveShot(userId: String, productionId: String, shot: StoryboardShot): Result<String> {
    val isNew = shot.id.isBlank()
    val shotRef =
      if (isNew) shotsCol(userId, productionId).document()
      else shotsCol(userId, productionId).document(shot.id)
    val docPath = shotRef.path
    return try {
      val uid = requireVerifiedUserId(userId)
      val shotType = shot.shotType.trim().take(80).ifBlank { "9:16 Scene" }
      val cameraMove = shot.cameraMove.trim().take(80).ifBlank { "Static 9:16" }
      val visualPrompt = shot.visualPrompt.trim().take(1500)
      require(visualPrompt.isNotBlank()) { "Visual prompt cannot be empty." }

      if (isNew) {
        shotRef
          .set(
            mapOf(
              "userId" to uid,
              "productionId" to productionId,
              "shotOrder" to shot.shotOrder.coerceIn(1L, 50L),
              "timecode" to shot.timecode.trim().take(40).ifBlank { "00:00 - 00:05" },
              "durationSec" to shot.durationSec.coerceIn(1L, 120L),
              "shotType" to shotType,
              "cameraMove" to cameraMove,
              "visualPrompt" to visualPrompt,
              "voiceoverLine" to shot.voiceoverLine.trim().take(600),
              "onScreenText" to shot.onScreenText.trim().take(160),
              "completed" to shot.completed,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        shotRef
          .update(
            mapOf(
              "shotOrder" to shot.shotOrder.coerceIn(1L, 50L),
              "timecode" to shot.timecode.trim().take(40).ifBlank { "00:00 - 00:05" },
              "durationSec" to shot.durationSec.coerceIn(1L, 120L),
              "shotType" to shotType,
              "cameraMove" to cameraMove,
              "visualPrompt" to visualPrompt,
              "voiceoverLine" to shot.voiceoverLine.trim().take(600),
              "onScreenText" to shot.onScreenText.trim().take(160),
              "completed" to shot.completed,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(shotRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteShot(userId: String, productionId: String, shotId: String): Result<Unit> {
    val docPath = "users/$userId/productions/$productionId/shots/$shotId"
    return try {
      val uid = requireVerifiedUserId(userId)
      shotsCol(uid, productionId).document(shotId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}
