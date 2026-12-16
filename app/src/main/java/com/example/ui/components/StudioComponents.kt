package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AgentRunState
import com.example.data.model.AgentStage
import com.example.data.model.CreatorCharacter
import com.example.data.model.StoryboardShot
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun CharacterAvatar(
  character: CreatorCharacter,
  size: Dp = 48.dp,
  modifier: Modifier = Modifier,
) {
  val accent = Color(character.accentHex)
  Box(
    modifier =
      modifier
        .size(size)
        .clip(CircleShape)
        .border(1.5.dp, accent.copy(alpha = 0.85f), CircleShape)
        .background(MaterialTheme.colorScheme.surfaceVariant),
    contentAlignment = Alignment.Center,
  ) {
    if (!character.customPhotoUri.isNullOrBlank()) {
      AsyncImage(
        model = character.customPhotoUri,
        contentDescription = "${character.name} portrait",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
      )
    } else {
      val drawableRes =
        when (character.avatarKey) {
          "aria" -> R.drawable.img_char_aria
          "kael" -> R.drawable.img_char_kael
          "nova" -> R.drawable.img_char_nova
          else -> R.drawable.img_char_aria
        }
      Image(
        painter = painterResource(id = drawableRes),
        contentDescription = "${character.name} portrait",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
      )
    }
  }
}

@Composable
fun StudioBadgePill(
  text: String,
  containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
  contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = containerColor,
    contentColor = contentColor,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun AgentPipelineStepper(
  runState: AgentRunState,
  onDismiss: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(visible = runState.stage != AgentStage.IDLE, modifier = modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "agentPulse")
    val pulse by
      infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha",
      )

    val borderColor =
      when (runState.stage) {
        AgentStage.ERROR -> MaterialTheme.colorScheme.error
        AgentStage.COMPLETE -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary.copy(alpha = pulse)
      }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.medium,
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, borderColor),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector =
              if (runState.stage == AgentStage.COMPLETE) Icons.Rounded.CheckCircle
              else Icons.Rounded.AutoAwesome,
            contentDescription = runState.stage.label,
            tint =
              if (runState.stage == AgentStage.COMPLETE) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.primary,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(text = runState.stage.label, style = MaterialTheme.typography.titleSmall)
            Text(
              text = runState.errorMessage ?: runState.stage.detail,
              style = MaterialTheme.typography.bodySmall,
              color =
                if (runState.stage == AgentStage.ERROR) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          StudioBadgePill(
            text =
              when (runState.stage) {
                AgentStage.STRATEGIST -> "AGENT 1/3"
                AgentStage.CONSISTENCY_AND_DIRECTOR -> "AGENT 2/3"
                AgentStage.SOCIAL_PACK -> "AGENT 3/3"
                AgentStage.SAVING -> "SYNC"
                AgentStage.COMPLETE -> "DONE"
                AgentStage.ERROR -> "ERR"
                AgentStage.IDLE -> "IDLE"
              }
          )
          if (!runState.isRunning && onDismiss != null) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss pipeline status",
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }

        if (runState.isRunning) {
          val progress =
            when (runState.stage) {
              AgentStage.STRATEGIST -> 0.28f
              AgentStage.CONSISTENCY_AND_DIRECTOR -> 0.64f
              AgentStage.SOCIAL_PACK -> 0.88f
              AgentStage.SAVING -> 0.96f
              else -> 1f
            }
          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
          )
        }
      }
    }
  }
}

@Composable
fun Vertical916ViewfinderPreview(
  shot: StoryboardShot,
  character: CreatorCharacter?,
  platform: String,
  showSafeZones: Boolean,
  modifier: Modifier = Modifier,
) {
  val accentColor = character?.let { Color(it.accentHex) } ?: MaterialTheme.colorScheme.primary
  Surface(
    modifier = modifier.aspectRatio(9f / 16f),
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.65f)),
    tonalElevation = 4.dp,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // Backdrop character portrait or studio gradient
      if (character != null) {
        if (!character.customPhotoUri.isNullOrBlank()) {
          AsyncImage(
            model = character.customPhotoUri,
            contentDescription = "${character.name} 9:16 frame preview",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
          )
        } else {
          val res =
            when (character.avatarKey) {
              "aria" -> R.drawable.img_char_aria
              "kael" -> R.drawable.img_char_kael
              "nova" -> R.drawable.img_char_nova
              else -> R.drawable.img_studio_hero
            }
          Image(
            painter = painterResource(id = res),
            contentDescription = "${character.name} 9:16 frame preview",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
          )
        }
      }

      // Cinema scrim for safe readability
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.60f),
                0.35f to Color.Black.copy(alpha = 0.18f),
                0.70f to Color.Black.copy(alpha = 0.45f),
                1f to Color.Black.copy(alpha = 0.88f),
              )
            )
      )

      // 9:16 Safe-Zone guides
      if (showSafeZones) {
        val guideColor = Color.White.copy(alpha = 0.35f)
        Canvas(modifier = Modifier.fillMaxSize()) {
          val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
          val topSafeY = size.height * 0.15f
          val bottomSafeY = size.height * 0.78f
          val rightSafeX = size.width * 0.84f
          drawLine(guideColor, Offset(0f, topSafeY), Offset(size.width, topSafeY), 2f, pathEffect = dash)
          drawLine(
            guideColor,
            Offset(0f, bottomSafeY),
            Offset(size.width, bottomSafeY),
            2f,
            pathEffect = dash,
          )
          drawLine(
            guideColor,
            Offset(rightSafeX, topSafeY),
            Offset(rightSafeX, bottomSafeY),
            2f,
            pathEffect = dash,
          )
        }
      }

      // Top viewfinder telemetry
      Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp).align(Alignment.TopCenter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color.Black.copy(alpha = 0.65f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              Icons.Rounded.Videocam,
              contentDescription = null,
              tint = accentColor,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "9:16 • ${shot.timecode}",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = accentColor.copy(alpha = 0.90f),
        ) {
          Text(
            text = platform.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.Black,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      // Simulated platform right-rail safe-zone icons
      if (showSafeZones) {
        Column(
          modifier =
            Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 78.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            Icons.Rounded.FavoriteBorder,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
          )
          Icon(
            Icons.Rounded.Share,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
          )
          Icon(
            Icons.Rounded.MovieCreation,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
          )
        }
      }

      // On-screen kinetic text overlay + camera move badge
      Column(
        modifier =
          Modifier.align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(start = 14.dp, end = 48.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (shot.onScreenText.isNotBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = accentColor,
          ) {
            Text(
              text = shot.onScreenText,
              style = MaterialTheme.typography.labelLarge,
              color = Color.Black,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Start,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
        Text(
          text = shot.voiceoverLine.ifBlank { shot.shotType },
          style = MaterialTheme.typography.bodySmall,
          color = Color.White,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.White.copy(alpha = 0.16f),
          ) {
            Text(
              text = shot.cameraMove,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.White.copy(alpha = 0.16f),
          ) {
            Text(
              text = "${shot.durationSec}s",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
fun PromptTemplateHighlightedText(
  templateText: String,
  modifier: Modifier = Modifier,
) {
  val tokenColor = MaterialTheme.colorScheme.secondary
  val tokenBg = MaterialTheme.colorScheme.secondaryContainer
  val annotated = buildAnnotatedString {
    val regex = Regex("\\{\\{[^}]+\\}\\}")
    var lastIndex = 0
    for (match in regex.findAll(templateText)) {
      if (match.range.first > lastIndex) {
        append(templateText.substring(lastIndex, match.range.first))
      }
      withStyle(
        SpanStyle(
          color = tokenColor,
          background = tokenBg,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.SemiBold,
        )
      ) {
        append(match.value)
      }
      lastIndex = match.range.last + 1
    }
    if (lastIndex < templateText.length) {
      append(templateText.substring(lastIndex))
    }
  }
  Text(text = annotated, style = MaterialTheme.typography.bodyMedium, modifier = modifier)
}

@Composable
fun SpacerWidth(width: Dp) = Spacer(modifier = Modifier.width(width))
