package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.StereoWaveformState
import com.example.data.TestChannel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AudioWaveformVisualizer(
  waveformState: StereoWaveformState,
  activeChannel: TestChannel,
  clarityBoostDb: Int,
  modifier: Modifier = Modifier
) {
  val isPlaying = activeChannel != TestChannel.NONE
  val leftActive = activeChannel == TestChannel.TOP_LEFT || activeChannel == TestChannel.BOTH_STEREO
  val rightActive =
    activeChannel == TestChannel.BOTTOM_RIGHT || activeChannel == TestChannel.BOTH_STEREO

  val leftColor = MaterialTheme.colorScheme.primary
  val rightColor = MaterialTheme.colorScheme.secondary
  val boostColor = MaterialTheme.colorScheme.tertiary
  val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
  val axisColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.32f)
  val idleWaveColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
  val idleBarColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)

  val smoothLeftLevel by
    animateFloatAsState(
      targetValue = if (leftActive) waveformState.leftLevel.coerceIn(0f, 1f) else 0f,
      animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
      label = "wave_left_level"
    )
  val smoothRightLevel by
    animateFloatAsState(
      targetValue = if (rightActive) waveformState.rightLevel.coerceIn(0f, 1f) else 0f,
      animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
      label = "wave_right_level"
    )
  val boostFactor by
    animateFloatAsState(
      targetValue = if (isPlaying) (clarityBoostDb / 12f).coerceIn(0f, 1f) else 0f,
      animationSpec = tween(durationMillis = 280),
      label = "wave_boost_factor"
    )

  val borderColor by
    animateColorAsState(
      targetValue =
        when (activeChannel) {
          TestChannel.TOP_LEFT -> leftColor.copy(alpha = 0.58f)
          TestChannel.BOTTOM_RIGHT -> rightColor.copy(alpha = 0.58f)
          TestChannel.BOTH_STEREO -> leftColor.copy(alpha = 0.46f)
          TestChannel.NONE -> MaterialTheme.colorScheme.outlineVariant
        },
      animationSpec = tween(durationMillis = 260),
      label = "wave_border_color"
    )

  val infinite = rememberInfiniteTransition(label = "waveform_motion")
  val driftPhase by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(durationMillis = 2400, easing = LinearEasing)),
      label = "wave_drift"
    )
  val idleBreath by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(durationMillis = 4800, easing = LinearEasing)),
      label = "wave_idle_breath"
    )
  val livePulse by
    infinite.animateFloat(
      initialValue = 0.35f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse
        ),
      label = "wave_live_pulse"
    )

  val visualizerDesc = stringResource(R.string.cd_waveform_visualizer)
  val topLabel = stringResource(R.string.waveform_channel_top)
  val bottomLabel = stringResource(R.string.waveform_channel_bottom)
  val statusLabel =
    if (isPlaying) stringResource(R.string.waveform_live)
    else stringResource(R.string.waveform_standby)

  Surface(
    modifier =
      modifier
        .testTag("audio_waveform_visualizer")
        .semantics { contentDescription = visualizerDesc },
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, borderColor)
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      // Top telemetry strip: L% | LIVE / BOOST | R%
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        ChannelTelemetryBadge(
          label = topLabel,
          percent = (smoothLeftLevel * 100f).roundToInt(),
          active = leftActive,
          accentColor = leftColor,
          alignEnd = false
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Surface(
            shape = CircleShape,
            color =
              if (isPlaying) leftColor.copy(alpha = 0.14f)
              else MaterialTheme.colorScheme.surfaceContainerHigh
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              Box(
                modifier =
                  Modifier.size(6.dp)
                    .clip(CircleShape)
                    .background(
                      if (isPlaying) leftColor.copy(alpha = livePulse)
                      else MaterialTheme.colorScheme.outline
                    )
              )
              Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color =
                  if (isPlaying) MaterialTheme.colorScheme.onSurface
                  else MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          if (clarityBoostDb > 0 && isPlaying) {
            Surface(
              shape = CircleShape,
              color = boostColor.copy(alpha = 0.18f)
            ) {
              Text(
                text = "+${clarityBoostDb}dB",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = boostColor,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
              )
            }
          }
        }

        ChannelTelemetryBadge(
          label = bottomLabel,
          percent = (smoothRightLevel * 100f).roundToInt(),
          active = rightActive,
          accentColor = rightColor,
          alignEnd = true
        )
      }

      // Main animated dual-channel waveform oscilloscope Canvas
      Canvas(
        modifier = Modifier.fillMaxWidth().weight(1f)
      ) {
        val w = size.width
        val h = size.height
        val cy = h * 0.5f

        drawAcousticGrid(
          width = w,
          height = h,
          centerY = cy,
          gridColor = gridColor,
          axisColor = axisColor
        )

        // Soft stereo ambient glow behind active waves
        if (smoothLeftLevel > 0.02f) {
          val glowRadius = maxOf(w * 0.44f, h * 1.15f)
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    leftColor.copy(alpha = (0.20f + 0.10f * boostFactor) * smoothLeftLevel),
                    Color.Transparent
                  ),
                center = Offset(w * 0.28f, cy),
                radius = glowRadius
              ),
            radius = glowRadius,
            center = Offset(w * 0.28f, cy)
          )
        }
        if (smoothRightLevel > 0.02f) {
          val glowRadius = maxOf(w * 0.44f, h * 1.15f)
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    rightColor.copy(alpha = (0.20f + 0.10f * boostFactor) * smoothRightLevel),
                    Color.Transparent
                  ),
                center = Offset(w * 0.72f, cy),
                radius = glowRadius
              ),
            radius = glowRadius,
            center = Offset(w * 0.72f, cy)
          )
        }
        if (boostFactor > 0.05f) {
          val boostRadius = minOf(w, h) * 0.78f
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(boostColor.copy(alpha = 0.14f * boostFactor), Color.Transparent),
                center = Offset(w * 0.5f, cy),
                radius = boostRadius
              ),
            radius = boostRadius,
            center = Offset(w * 0.5f, cy)
          )
        }

        // Mirrored stereo equalizer bars behind ribbon waveforms
        drawMirroredSpectrumBars(
          width = w,
          height = h,
          centerY = cy,
          leftSamples = waveformState.leftSamples,
          rightSamples = waveformState.rightSamples,
          leftLevel = smoothLeftLevel,
          rightLevel = smoothRightLevel,
          leftActive = leftActive,
          rightActive = rightActive,
          isPlaying = isPlaying,
          phase = if (isPlaying) driftPhase else idleBreath,
          leftColor = leftColor,
          rightColor = rightColor,
          idleColor = idleBarColor
        )

        if (!isPlaying) {
          // Graceful idle breathing dual sine waves so the panel feels alive before pressing Play
          drawIdleRibbon(
            width = w,
            height = h,
            centerY = cy,
            phase = idleBreath,
            amplitudeRatio = 0.16f,
            freq = 2.0f,
            color = leftColor.copy(alpha = 0.42f)
          )
          drawIdleRibbon(
            width = w,
            height = h,
            centerY = cy,
            phase = -idleBreath * 1.15f + 1.3f,
            amplitudeRatio = 0.12f,
            freq = 2.5f,
            color = rightColor.copy(alpha = 0.36f)
          )
        } else {
          // Echo harmonic trail + crisp live Bézier wave per channel
          if (rightActive) {
            drawWaveRibbon(
              width = w,
              height = h,
              centerY = cy,
              samples = waveformState.rightSamples,
              amplitudeScale = 0.28f * (0.45f + 0.55f * smoothRightLevel),
              phaseShift = driftPhase + 0.9f,
              color = rightColor.copy(alpha = 0.26f),
              strokeWidth = 1.6.dp.toPx(),
              fillAlpha = 0.05f,
              glowAlpha = 0f,
              verticalOffset = h * 0.05f
            )
            drawWaveRibbon(
              width = w,
              height = h,
              centerY = cy,
              samples = waveformState.rightSamples,
              amplitudeScale = 0.44f * (0.35f + 0.65f * smoothRightLevel),
              phaseShift = 0f,
              color = rightColor,
              strokeWidth = 2.6.dp.toPx(),
              fillAlpha = 0.18f,
              glowAlpha = 0.30f,
              verticalOffset = if (leftActive) h * 0.04f else 0f
            )
          } else {
            drawIdleRibbon(
              width = w,
              height = h,
              centerY = cy,
              phase = idleBreath,
              amplitudeRatio = 0.04f,
              freq = 1.5f,
              color = idleWaveColor.copy(alpha = 0.32f)
            )
          }

          if (leftActive) {
            drawWaveRibbon(
              width = w,
              height = h,
              centerY = cy,
              samples = waveformState.leftSamples,
              amplitudeScale = 0.28f * (0.45f + 0.55f * smoothLeftLevel),
              phaseShift = -driftPhase + 0.7f,
              color = leftColor.copy(alpha = 0.28f),
              strokeWidth = 1.6.dp.toPx(),
              fillAlpha = 0.05f,
              glowAlpha = 0f,
              verticalOffset = -h * 0.05f
            )
            drawWaveRibbon(
              width = w,
              height = h,
              centerY = cy,
              samples = waveformState.leftSamples,
              amplitudeScale = 0.44f * (0.35f + 0.65f * smoothLeftLevel),
              phaseShift = 0f,
              color = leftColor,
              strokeWidth = 2.6.dp.toPx(),
              fillAlpha = 0.18f,
              glowAlpha = 0.32f,
              verticalOffset = if (rightActive) -h * 0.04f else 0f
            )
          } else {
            drawIdleRibbon(
              width = w,
              height = h,
              centerY = cy,
              phase = -idleBreath,
              amplitudeRatio = 0.04f,
              freq = 1.5f,
              color = idleWaveColor.copy(alpha = 0.32f)
            )
          }
        }
      }

      // Bottom mirrored dual peak level strip
      Row(
        modifier = Modifier.fillMaxWidth().height(5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.surfaceContainerHigh),
          contentAlignment = Alignment.CenterEnd
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth(smoothLeftLevel.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(CircleShape)
                .background(
                  Brush.horizontalGradient(
                    colors = listOf(leftColor, if (boostFactor > 0.2f) boostColor else leftColor)
                  )
                )
          )
        }

        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxHeight()
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.surfaceContainerHigh),
          contentAlignment = Alignment.CenterStart
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth(smoothRightLevel.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(CircleShape)
                .background(
                  Brush.horizontalGradient(
                    colors = listOf(if (boostFactor > 0.2f) boostColor else rightColor, rightColor)
                  )
                )
          )
        }
      }
    }
  }
}

@Composable
private fun ChannelTelemetryBadge(
  label: String,
  percent: Int,
  active: Boolean,
  accentColor: Color,
  alignEnd: Boolean
) {
  val dotColor = if (active) accentColor else MaterialTheme.colorScheme.outlineVariant
  val textColor =
    if (active) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.onSurfaceVariant

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp)
  ) {
    if (!alignEnd) {
      Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        color = textColor
      )
      Spacer(modifier = Modifier.width(2.dp))
      Text(
        text = "${percent}%",
        style = MaterialTheme.typography.labelSmall,
        color = if (active) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
      )
    } else {
      Text(
        text = "${percent}%",
        style = MaterialTheme.typography.labelSmall,
        color = if (active) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(modifier = Modifier.width(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        color = textColor
      )
      Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
    }
  }
}

private fun DrawScope.drawAcousticGrid(
  width: Float,
  height: Float,
  centerY: Float,
  gridColor: Color,
  axisColor: Color
) {
  val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
  drawLine(
    color = axisColor,
    start = Offset(0f, centerY),
    end = Offset(width, centerY),
    strokeWidth = 1.dp.toPx()
  )
  drawLine(
    color = gridColor,
    start = Offset(0f, height * 0.22f),
    end = Offset(width, height * 0.22f),
    strokeWidth = 0.75.dp.toPx(),
    pathEffect = dashEffect
  )
  drawLine(
    color = gridColor,
    start = Offset(0f, height * 0.78f),
    end = Offset(width, height * 0.78f),
    strokeWidth = 0.75.dp.toPx(),
    pathEffect = dashEffect
  )
  val cols = 4
  for (c in 1 until cols) {
    val x = width * (c.toFloat() / cols.toFloat())
    drawLine(
      color = gridColor,
      start = Offset(x, height * 0.1f),
      end = Offset(x, height * 0.9f),
      strokeWidth = 0.75.dp.toPx(),
      pathEffect = dashEffect
    )
  }
}

private fun DrawScope.drawMirroredSpectrumBars(
  width: Float,
  height: Float,
  centerY: Float,
  leftSamples: List<Float>,
  rightSamples: List<Float>,
  leftLevel: Float,
  rightLevel: Float,
  leftActive: Boolean,
  rightActive: Boolean,
  isPlaying: Boolean,
  phase: Float,
  leftColor: Color,
  rightColor: Color,
  idleColor: Color
) {
  val barCount = 28
  val step = width / barCount
  val barW = (step * 0.36f).coerceAtLeast(2.dp.toPx())
  val minBarH = 3.dp.toPx()

  for (i in 0 until barCount) {
    val isLeftHalf = i < barCount / 2
    val normPos = i.toFloat() / (barCount - 1).toFloat()
    val window = sin(normPos * PI).toFloat().coerceIn(0.18f, 1f)

    val barH: Float
    val barColor: Color
    if (!isPlaying) {
      val wave = 0.35f + 0.65f * abs(sin(phase + i * 0.38f))
      barH = (height * 0.12f * wave * window).coerceAtLeast(minBarH)
      barColor = idleColor
    } else if (isLeftHalf) {
      val sampleIdx =
        if (leftSamples.isNotEmpty()) ((i * leftSamples.size) / (barCount / 2)).coerceIn(0, leftSamples.lastIndex)
        else 0
      val sampleEnergy = if (leftSamples.isNotEmpty()) abs(leftSamples[sampleIdx]) else 0f
      val ripple = 0.55f + 0.45f * abs(sin(phase * 1.4f + i * 0.55f))
      val amp = (sampleEnergy * 0.55f + leftLevel * 0.45f * ripple) * window
      barH =
        if (leftActive) (height * 0.72f * amp).coerceIn(minBarH, height * 0.88f)
        else (height * 0.08f * window).coerceAtLeast(minBarH)
      barColor = if (leftActive) leftColor.copy(alpha = 0.22f + 0.18f * amp) else idleColor
    } else {
      val rightIdx = i - barCount / 2
      val sampleIdx =
        if (rightSamples.isNotEmpty()) ((rightIdx * rightSamples.size) / (barCount / 2)).coerceIn(0, rightSamples.lastIndex)
        else 0
      val sampleEnergy = if (rightSamples.isNotEmpty()) abs(rightSamples[sampleIdx]) else 0f
      val ripple = 0.55f + 0.45f * abs(sin(-phase * 1.4f + i * 0.55f))
      val amp = (sampleEnergy * 0.55f + rightLevel * 0.45f * ripple) * window
      barH =
        if (rightActive) (height * 0.72f * amp).coerceIn(minBarH, height * 0.88f)
        else (height * 0.08f * window).coerceAtLeast(minBarH)
      barColor = if (rightActive) rightColor.copy(alpha = 0.22f + 0.18f * amp) else idleColor
    }

    val x = i * step + (step - barW) / 2f
    drawRoundRect(
      color = barColor,
      topLeft = Offset(x, centerY - barH / 2f),
      size = Size(barW, barH),
      cornerRadius = CornerRadius(barW, barW)
    )
  }
}

private fun DrawScope.drawIdleRibbon(
  width: Float,
  height: Float,
  centerY: Float,
  phase: Float,
  amplitudeRatio: Float,
  freq: Float,
  color: Color
) {
  val steps = 48
  val path = Path()
  for (i in 0..steps) {
    val t = i.toFloat() / steps.toFloat()
    val x = t * width
    // Taper both edges gently into the axis line
    val env = sin(t * PI).toFloat()
    val y = centerY + sin(t * freq * 2f * PI.toFloat() + phase) * (height * amplitudeRatio) * env
    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
  }
  drawPath(
    path = path,
    color = color,
    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
  )
}

private fun DrawScope.drawWaveRibbon(
  width: Float,
  height: Float,
  centerY: Float,
  samples: List<Float>,
  amplitudeScale: Float,
  phaseShift: Float,
  color: Color,
  strokeWidth: Float,
  fillAlpha: Float,
  glowAlpha: Float,
  verticalOffset: Float
) {
  if (samples.size < 2) return
  val baseLine = centerY + verticalOffset
  val pts =
    List(samples.size) { idx ->
      val t = idx.toFloat() / (samples.size - 1).toFloat()
      val x = t * width
      // Soft window taper keeps left & right wave ends seamlessly anchored to the centerline
      val taper = sin(t * PI).toFloat()
      val harmonic =
        if (phaseShift != 0f) {
          0.7f * samples[idx] + 0.3f * sin(t * 5f * PI.toFloat() + phaseShift)
        } else {
          samples[idx]
        }
      val y = baseLine - harmonic * (height * amplitudeScale) * taper
      Offset(x, y)
    }

  val linePath = Path()
  linePath.moveTo(pts.first().x, pts.first().y)
  for (i in 1 until pts.size) {
    val prev = pts[i - 1]
    val curr = pts[i]
    val midX = (prev.x + curr.x) * 0.5f
    linePath.cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
  }

  if (fillAlpha > 0f) {
    val fillPath =
      Path().apply {
        addPath(linePath)
        lineTo(pts.last().x, baseLine)
        lineTo(pts.first().x, baseLine)
        close()
      }
    drawPath(
      path = fillPath,
      brush =
        Brush.verticalGradient(
          colors =
            listOf(
              color.copy(alpha = fillAlpha),
              color.copy(alpha = 0.02f),
              color.copy(alpha = fillAlpha * 0.85f)
            ),
          startY = 0f,
          endY = height
        )
    )
  }

  if (glowAlpha > 0f) {
    drawPath(
      path = linePath,
      color = color.copy(alpha = glowAlpha),
      style = Stroke(width = strokeWidth * 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
  }

  drawPath(
    path = linePath,
    color = color,
    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
  )
}
