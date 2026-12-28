package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.ActiveOutput
import com.example.data.CallPhase
import com.example.data.TestChannel

@Composable
fun DualSpeakerVisualizer(
  isMonitoringActive: Boolean,
  callPhase: CallPhase,
  activeOutput: ActiveOutput,
  testChannel: TestChannel,
  testAmplitude: Float,
  contentDesc: String,
  modifier: Modifier = Modifier
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val amber = MaterialTheme.colorScheme.tertiary
  val muted = MaterialTheme.colorScheme.outline
  val chassisFill = MaterialTheme.colorScheme.surfaceContainerLow

  val infinite = rememberInfiniteTransition(label = "dual_speaker_pulse")
  val pulsePhase by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Restart
        ),
      label = "pulse_phase"
    )

  val smoothAmp by
    animateFloatAsState(
      targetValue = if (testChannel != TestChannel.NONE) testAmplitude.coerceIn(0.15f, 1f) else 0f,
      animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
      label = "test_amp"
    )

  val topActive =
    when {
      testChannel == TestChannel.TOP_LEFT || testChannel == TestChannel.BOTH_STEREO -> true
      callPhase == CallPhase.ACTIVE &&
        (activeOutput == ActiveOutput.EARPIECE || activeOutput == ActiveOutput.BOTH_READY) -> true
      callPhase == CallPhase.IDLE && isMonitoringActive -> true
      else -> false
    }

  val bottomActive =
    when {
      testChannel == TestChannel.BOTTOM_RIGHT || testChannel == TestChannel.BOTH_STEREO -> true
      callPhase == CallPhase.ACTIVE &&
        (activeOutput == ActiveOutput.SPEAKER || activeOutput == ActiveOutput.BOTH_READY) -> true
      callPhase == CallPhase.IDLE && isMonitoringActive -> true
      else -> false
    }

  val topColor =
    when {
      testChannel == TestChannel.TOP_LEFT || testChannel == TestChannel.BOTH_STEREO -> secondary
      callPhase == CallPhase.RINGING -> amber
      topActive -> primary
      else -> muted
    }

  val bottomColor =
    when {
      testChannel == TestChannel.BOTTOM_RIGHT || testChannel == TestChannel.BOTH_STEREO -> secondary
      callPhase == CallPhase.RINGING -> amber
      bottomActive -> primary
      else -> muted
    }

  val dynamicBoost = if (testChannel != TestChannel.NONE) smoothAmp else 0.55f

  Canvas(
    modifier =
      modifier.fillMaxSize().semantics { contentDescription = contentDesc }
  ) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val phoneHeight = size.height * 0.54f
    val phoneWidth = phoneHeight * 0.52f
    val phoneLeft = cx - phoneWidth / 2f
    val phoneTop = cy - phoneHeight / 2f
    val corner = phoneWidth * 0.19f

    // Subtle ambient radial halo behind active device
    val glowRadius = size.minDimension * 0.48f
    if (isMonitoringActive || testChannel != TestChannel.NONE) {
      val haloColor =
        when {
          testChannel != TestChannel.NONE -> secondary
          callPhase == CallPhase.RINGING -> amber
          else -> primary
        }
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(haloColor.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(cx, cy),
            radius = glowRadius
          ),
        radius = glowRadius,
        center = Offset(cx, cy)
      )
    }

    // Top earpiece soundwaves (outward up)
    drawSpeakerWaves(
      center = Offset(cx, phoneTop + phoneHeight * 0.08f),
      isTop = true,
      active = topActive || callPhase == CallPhase.RINGING,
      color = topColor,
      progress = pulsePhase,
      intensity = dynamicBoost,
      baseRadius = phoneWidth * 0.32f,
      ringGap = size.height * 0.068f
    )

    // Bottom loudspeaker soundwaves (outward down)
    drawSpeakerWaves(
      center = Offset(cx, phoneTop + phoneHeight * 0.92f),
      isTop = false,
      active = bottomActive || callPhase == CallPhase.RINGING,
      color = bottomColor,
      progress = (pulsePhase + 0.18f) % 1f,
      intensity = dynamicBoost,
      baseRadius = phoneWidth * 0.32f,
      ringGap = size.height * 0.068f
    )

    // Phone chassis body
    drawRoundRect(
      color = chassisFill,
      topLeft = Offset(phoneLeft, phoneTop),
      size = Size(phoneWidth, phoneHeight),
      cornerRadius = CornerRadius(corner, corner)
    )
    drawRoundRect(
      color = if (isMonitoringActive || testChannel != TestChannel.NONE) topColor.copy(alpha = 0.85f) else muted,
      topLeft = Offset(phoneLeft, phoneTop),
      size = Size(phoneWidth, phoneHeight),
      cornerRadius = CornerRadius(corner, corner),
      style = Stroke(width = 3.dp.toPx())
    )

    // Top earpiece grille bar
    val slotWidth = phoneWidth * 0.36f
    val slotHeight = 4.dp.toPx()
    drawRoundRect(
      color = if (topActive) topColor else muted.copy(alpha = 0.55f),
      topLeft = Offset(cx - slotWidth / 2f, phoneTop + phoneHeight * 0.095f),
      size = Size(slotWidth, slotHeight),
      cornerRadius = CornerRadius(slotHeight, slotHeight)
    )

    // Bottom loudspeaker grille bar
    val bSlotWidth = phoneWidth * 0.44f
    drawRoundRect(
      color = if (bottomActive) bottomColor else muted.copy(alpha = 0.55f),
      topLeft = Offset(cx - bSlotWidth / 2f, phoneTop + phoneHeight * 0.875f),
      size = Size(bSlotWidth, slotHeight),
      cornerRadius = CornerRadius(slotHeight, slotHeight)
    )

    // Inner stereo bridge line / acoustic level indicator
    val barCount = 5
    val barSpacing = phoneWidth * 0.13f
    val startX = cx - ((barCount - 1) * barSpacing) / 2f
    val barColor =
      when {
        testChannel != TestChannel.NONE -> secondary
        callPhase == CallPhase.RINGING -> amber
        isMonitoringActive -> primary
        else -> muted.copy(alpha = 0.45f)
      }
    for (i in 0 until barCount) {
      val wave =
        if (isMonitoringActive || testChannel != TestChannel.NONE) {
          val offset = ((pulsePhase * 6.283f) + i * 0.9f)
          val factor = (0.45f + 0.55f * kotlin.math.abs(kotlin.math.sin(offset)))
          factor * if (testChannel != TestChannel.NONE) (0.4f + 0.85f * smoothAmp) else 0.72f
        } else {
          0.22f
        }
      val h = (phoneHeight * 0.28f * wave).coerceAtLeast(6.dp.toPx())
      drawLine(
        color = barColor.copy(alpha = if (isMonitoringActive || testChannel != TestChannel.NONE) 0.9f else 0.4f),
        start = Offset(startX + i * barSpacing, cy - h / 2f),
        end = Offset(startX + i * barSpacing, cy + h / 2f),
        strokeWidth = 3.5.dp.toPx(),
        cap = StrokeCap.Round
      )
    }
  }
}

private fun DrawScope.drawSpeakerWaves(
  center: Offset,
  isTop: Boolean,
  active: Boolean,
  color: Color,
  progress: Float,
  intensity: Float,
  baseRadius: Float,
  ringGap: Float
) {
  val startAngle = if (isTop) 215f else 35f
  val sweepAngle = 110f
  val ringCount = 3

  for (i in 0 until ringCount) {
    val waveProgress = (progress + i / ringCount.toFloat()) % 1f
    val radius = baseRadius + ringGap * (i * 0.72f + waveProgress * 0.95f)
    val alpha =
      if (active) {
        ((1f - waveProgress) * (0.28f + 0.65f * intensity)).coerceIn(0.08f, 0.92f)
      } else {
        0.16f - i * 0.04f
      }
    drawArc(
      color = color.copy(alpha = alpha.coerceAtLeast(0.04f)),
      startAngle = startAngle,
      sweepAngle = sweepAngle,
      useCenter = false,
      topLeft = Offset(center.x - radius, center.y - radius),
      size = Size(radius * 2f, radius * 2f),
      style = Stroke(width = (if (active) 3.2.dp else 2.dp).toPx(), cap = StrokeCap.Round)
    )
  }
}
