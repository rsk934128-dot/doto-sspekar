package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.StereoWaveformState
import com.example.data.CallRoutingLogEntry
import com.example.data.CallUsageStats
import com.example.data.RoutingMode
import com.example.data.TestChannel
import com.example.data.TonePreset
import com.example.ui.DualSpeakerUiState
import com.example.ui.components.AppAudioShareCard
import com.example.ui.components.AudioWaveformVisualizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TestDiagnosticsScreen(
  uiState: DualSpeakerUiState,
  onSelectPreset: (TonePreset) -> Unit,
  onStereoBalanceChange: (Float) -> Unit,
  onClarityBoostChange: (Int) -> Unit,
  onToggleChannel: (TestChannel) -> Unit,
  onStopTest: () -> Unit,
  onAllowBackgroundShareChange: (Boolean) -> Unit,
  onExportStereoAudio: (String) -> Unit,
  onToggleCleaner: () -> Unit,
  onCleanerVibrationChange: (Boolean) -> Unit,
  onRefreshHardware: () -> Unit,
  onReleaseAudioRoute: () -> Unit,
  onClearLogs: () -> Unit,
  onResetStats: () -> Unit,
  modifier: Modifier = Modifier
) {
  var infoExpanded by rememberSaveable { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Header
      item {
        Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
          Text(
            text = stringResource(R.string.nav_test),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
          )
          Text(
            text = stringResource(R.string.test_section_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      // Live Stereo Speaker Test Card
      item {
        StereoTestCard(
          activeChannel = uiState.activeTestChannel,
          waveformState = uiState.stereoWaveform,
          selectedPreset = uiState.selectedTonePreset,
          stereoBalance = uiState.stereoBalance,
          clarityBoostDb = uiState.clarityBoostDb,
          onSelectPreset = onSelectPreset,
          onStereoBalanceChange = onStereoBalanceChange,
          onClarityBoostChange = onClarityBoostChange,
          onToggleChannel = onToggleChannel,
          onStopTest = onStopTest
        )
      }

      // App Audio Sharing & Recording Capture Card
      item {
        AppAudioShareCard(
          allowBackgroundShare = uiState.preferences.allowBackgroundAudioShare,
          isExporting = uiState.isExportingAudio,
          onAllowBackgroundShareChange = onAllowBackgroundShareChange,
          onExportAndShare = onExportStereoAudio
        )
      }

      // Water & Dust Speaker Cleaner Card
      item {
        SpeakerCleanerCard(
          isCleaning = uiState.isCleaning,
          progress = uiState.cleanerProgress,
          remainingSeconds = uiState.cleanerRemainingSeconds,
          completed = uiState.cleanerCompleted,
          vibrationEnabled = uiState.preferences.cleanerVibrationEnabled,
          onToggleCleaner = onToggleCleaner,
          onVibrationChange = onCleanerVibrationChange
        )
      }

      // Call Speaker Usage Stats Card
      item {
        UsageStatsCard(
          stats = uiState.preferences.usageStats,
          onReset = onResetStats
        )
      }

      // Hardware Audio Devices Card
      item {
        HardwareDiagnosticsCard(
          uiState = uiState,
          onRefresh = onRefreshHardware,
          onReleaseAudioRoute = onReleaseAudioRoute
        )
      }

      // Expandable How-It-Works Info Card
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f))
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { infoExpanded = !infoExpanded }
                  .padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp)
              )
              Text(
                text = stringResource(R.string.info_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
              )
              Icon(
                imageVector = if (infoExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = stringResource(R.string.cd_toggle_info),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            AnimatedVisibility(visible = infoExpanded) {
              Text(
                text = stringResource(R.string.info_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
              )
            }
          }
        }
      }

      // Recent Call Routing Logs Card
      item {
        RoutingHistoryCard(
          logs = uiState.preferences.routingLogs,
          onClear = onClearLogs
        )
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StereoTestCard(
  activeChannel: TestChannel,
  waveformState: StereoWaveformState,
  selectedPreset: TonePreset,
  stereoBalance: Float,
  clarityBoostDb: Int,
  onSelectPreset: (TonePreset) -> Unit,
  onStereoBalanceChange: (Float) -> Unit,
  onClarityBoostChange: (Int) -> Unit,
  onToggleChannel: (TestChannel) -> Unit,
  onStopTest: () -> Unit
) {
  val isPlaying = activeChannel != TestChannel.NONE

  Card(
    shape = MaterialTheme.shapes.extraLarge,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border =
      BorderStroke(
        1.dp,
        if (isPlaying) MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.outlineVariant
      )
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color =
            if (isPlaying) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.size(40.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              tint =
                if (isPlaying) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp)
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.test_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text =
              when (activeChannel) {
                TestChannel.TOP_LEFT -> stringResource(R.string.test_playing_top)
                TestChannel.BOTTOM_RIGHT -> stringResource(R.string.test_playing_bottom)
                TestChannel.BOTH_STEREO -> stringResource(R.string.test_playing_both)
                TestChannel.NONE -> stringResource(R.string.test_tone_hint)
              },
            style = MaterialTheme.typography.bodySmall,
            color =
              if (isPlaying) MaterialTheme.colorScheme.secondary
              else MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      AudioWaveformVisualizer(
        waveformState = waveformState,
        activeChannel = activeChannel,
        clarityBoostDb = clarityBoostDb,
        modifier = Modifier.fillMaxWidth().height(150.dp)
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        val presets =
          listOf(
            TonePreset.CHIME to stringResource(R.string.test_tone_chime),
            TonePreset.VOICE to stringResource(R.string.test_tone_voice),
            TonePreset.SWEEP to stringResource(R.string.test_tone_sweep)
          )
        presets.forEach { (preset, label) ->
          FilterChip(
            selected = selectedPreset == preset,
            onClick = { onSelectPreset(preset) },
            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
            modifier = Modifier.testTag("preset_chip_${preset.name.lowercase()}")
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Stereo Left/Right Balance Slider
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = stringResource(R.string.test_balance_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
          )
          val balText =
            when {
              stereoBalance < -0.1f -> "${stringResource(R.string.test_balance_top)} ${((abs(stereoBalance)) * 100).toInt()}%"
              stereoBalance > 0.1f -> "${stringResource(R.string.test_balance_bottom)} ${(stereoBalance * 100).toInt()}%"
              else -> stringResource(R.string.test_balance_center)
            }
          Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.secondaryContainer
          ) {
            Text(
              text = balText,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
          }
        }
        Slider(
          value = stereoBalance,
          onValueChange = onStereoBalanceChange,
          valueRange = -1f..1f,
          modifier = Modifier.fillMaxWidth().testTag("stereo_balance_slider"),
          colors =
            SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.secondary,
              activeTrackColor = MaterialTheme.colorScheme.secondary,
              inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(stringResource(R.string.test_balance_top), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(stringResource(R.string.test_balance_center), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(stringResource(R.string.test_balance_bottom), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }

      // Real LoudnessEnhancer Voice Clarity Boost Slider
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = stringResource(R.string.test_boost_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
          )
          Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.primaryContainer
          ) {
            Text(
              text = "+${clarityBoostDb} dB",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
          }
        }
        Text(
          text = stringResource(R.string.test_boost_desc),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
          value = clarityBoostDb.toFloat(),
          onValueChange = { onClarityBoostChange(it.toInt()) },
          valueRange = 0f..12f,
          steps = 11,
          modifier = Modifier.fillMaxWidth().testTag("clarity_boost_slider"),
          colors =
            SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.primary,
              activeTrackColor = MaterialTheme.colorScheme.primary,
              inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        ChannelTestButton(
          label = stringResource(R.string.test_top_btn),
          icon = Icons.Rounded.Hearing,
          active = activeChannel == TestChannel.TOP_LEFT,
          testTag = "test_top_speaker_button",
          onClick = { onToggleChannel(TestChannel.TOP_LEFT) },
          modifier = Modifier.weight(1f)
        )
        ChannelTestButton(
          label = stringResource(R.string.test_bottom_btn),
          icon = Icons.Rounded.Speaker,
          active = activeChannel == TestChannel.BOTTOM_RIGHT,
          testTag = "test_bottom_speaker_button",
          onClick = { onToggleChannel(TestChannel.BOTTOM_RIGHT) },
          modifier = Modifier.weight(1f)
        )
      }

      Button(
        onClick = {
          if (activeChannel == TestChannel.BOTH_STEREO) onStopTest()
          else onToggleChannel(TestChannel.BOTH_STEREO)
        },
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("test_both_speakers_button"),
        shape = MaterialTheme.shapes.medium,
        colors =
          if (activeChannel == TestChannel.BOTH_STEREO) {
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.secondary,
              contentColor = MaterialTheme.colorScheme.onSecondary
            )
          } else {
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary
            )
          }
      ) {
        Icon(
          imageVector =
            if (activeChannel == TestChannel.BOTH_STEREO) Icons.Rounded.Stop
            else Icons.Rounded.SurroundSound,
          contentDescription = null,
          modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text =
            if (activeChannel == TestChannel.BOTH_STEREO) stringResource(R.string.test_stop_btn)
            else stringResource(R.string.test_both_btn),
          style = MaterialTheme.typography.labelLarge
        )
      }

      AnimatedVisibility(visible = activeChannel == TestChannel.TOP_LEFT || activeChannel == TestChannel.BOTTOM_RIGHT) {
        FilledTonalButton(
          onClick = onStopTest,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_stop_button")
        ) {
          Icon(imageVector = Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = stringResource(R.string.test_stop_btn))
        }
      }
    }
  }
}

@Composable
private fun SpeakerCleanerCard(
  isCleaning: Boolean,
  progress: Float,
  remainingSeconds: Int,
  completed: Boolean,
  vibrationEnabled: Boolean,
  onToggleCleaner: () -> Unit,
  onVibrationChange: (Boolean) -> Unit
) {
  val smoothProgress by
    animateFloatAsState(
      targetValue = progress.coerceIn(0f, 1f),
      animationSpec = spring(stiffness = 220f),
      label = "cleaner_progress"
    )

  Card(
    shape = MaterialTheme.shapes.extraLarge,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border =
      BorderStroke(
        1.dp,
        if (isCleaning) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.outlineVariant
      )
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
          if (isCleaning) {
            CircularProgressIndicator(
              progress = { smoothProgress },
              modifier = Modifier.fillMaxSize(),
              color = MaterialTheme.colorScheme.tertiary,
              trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              strokeWidth = 4.dp
            )
            Text(
              text = "${remainingSeconds}s",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.tertiary,
              fontWeight = FontWeight.Bold
            )
          } else {
            Surface(
              shape = CircleShape,
              color =
                if (completed) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.tertiaryContainer,
              modifier = Modifier.fillMaxSize()
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector =
                    if (completed) Icons.Rounded.CheckCircle
                    else Icons.Outlined.WaterDrop,
                  contentDescription = null,
                  tint =
                    if (completed) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onTertiaryContainer,
                  modifier = Modifier.size(24.dp)
                )
              }
            }
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.cleaner_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text =
              when {
                isCleaning -> stringResource(R.string.cleaner_running)
                completed -> stringResource(R.string.cleaner_done)
                else -> stringResource(R.string.cleaner_desc)
              },
            style = MaterialTheme.typography.bodySmall,
            color =
              when {
                isCleaning -> MaterialTheme.colorScheme.tertiary
                completed -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              }
          )
        }
      }

      Row(
        modifier =
          Modifier.fillMaxWidth()
            .clickable { onVibrationChange(!vibrationEnabled) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(
          imageVector = Icons.Outlined.Vibration,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp)
        )
        Text(
          text = stringResource(R.string.cleaner_vibrate_label),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f)
        )
        Switch(
          checked = vibrationEnabled,
          onCheckedChange = onVibrationChange,
          enabled = !isCleaning,
          modifier = Modifier.testTag("cleaner_vibration_switch")
        )
      }

      Button(
        onClick = onToggleCleaner,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cleaner_action_button"),
        shape = MaterialTheme.shapes.medium,
        colors =
          if (isCleaning) {
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.tertiary,
              contentColor = MaterialTheme.colorScheme.onTertiary
            )
          } else {
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.tertiaryContainer,
              contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            )
          }
      ) {
        Icon(
          imageVector = if (isCleaning) Icons.Rounded.Stop else Icons.Rounded.CleaningServices,
          contentDescription = null,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text =
            if (isCleaning) stringResource(R.string.cleaner_stop)
            else stringResource(R.string.cleaner_start),
          style = MaterialTheme.typography.labelLarge
        )
      }
    }
  }
}

@Composable
private fun UsageStatsCard(
  stats: CallUsageStats,
  onReset: () -> Unit
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Outlined.BarChart,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
          )
          Text(
            text = stringResource(R.string.stats_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
        if (stats.totalCallsHandled > 0) {
          TextButton(
            onClick = onReset,
            modifier = Modifier.testTag("reset_stats_button")
          ) {
            Text(text = stringResource(R.string.stats_reset))
          }
        }
      }

      if (stats.totalCallsHandled == 0) {
        Text(
          text = stringResource(R.string.stats_empty),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      } else {
        val totalSec = stats.totalTrackedSeconds.coerceAtLeast(1L).toFloat()
        val earFrac = (stats.totalEarpieceSeconds / totalSec).coerceIn(0f, 1f)
        val spkFrac = (stats.totalSpeakerSeconds / totalSec).coerceIn(0f, 1f)
        val extFrac = (stats.totalExternalSeconds / totalSec).coerceIn(0f, 1f)

        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = stringResource(R.string.stats_calls_count),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
              text = "${stats.totalCallsHandled}",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer
            )
          }
        }

        // Stacked horizontal output ratio bar
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(10.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
          if (earFrac > 0f) {
            Box(
              modifier = Modifier.weight(earFrac.coerceAtLeast(0.02f)).fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary)
            )
          }
          if (spkFrac > 0f) {
            Box(
              modifier = Modifier.weight(spkFrac.coerceAtLeast(0.02f)).fillMaxHeight()
                .background(MaterialTheme.colorScheme.secondary)
            )
          }
          if (extFrac > 0f) {
            Box(
              modifier = Modifier.weight(extFrac.coerceAtLeast(0.02f)).fillMaxHeight()
                .background(MaterialTheme.colorScheme.tertiary)
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          StatLegendItem(
            color = MaterialTheme.colorScheme.primary,
            label = stringResource(R.string.stats_earpiece_share),
            value = formatDuration(stats.totalEarpieceSeconds)
          )
          StatLegendItem(
            color = MaterialTheme.colorScheme.secondary,
            label = stringResource(R.string.stats_speaker_share),
            value = formatDuration(stats.totalSpeakerSeconds)
          )
          StatLegendItem(
            color = MaterialTheme.colorScheme.tertiary,
            label = stringResource(R.string.stats_external_share),
            value = formatDuration(stats.totalExternalSeconds)
          )
        }
      }
    }
  }
}

@Composable
private fun StatLegendItem(color: Color, label: String, value: String) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    Text(
      text = value,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
}

@Composable
private fun formatDuration(totalSeconds: Long): String {
  val mins = totalSeconds / 60L
  val secs = totalSeconds % 60L
  return if (mins > 0L) stringResource(R.string.stats_duration_fmt, mins.toInt(), secs.toInt())
  else stringResource(R.string.stats_duration_sec, secs.toInt())
}

@Composable
private fun ChannelTestButton(
  label: String,
  icon: ImageVector,
  active: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier.height(52.dp).clickable(onClick = onClick).testTag(testTag),
    shape = MaterialTheme.shapes.medium,
    color =
      if (active) MaterialTheme.colorScheme.secondaryContainer
      else MaterialTheme.colorScheme.surfaceContainerHigh,
    border =
      BorderStroke(
        width = if (active) 1.5.dp else 1.dp,
        color =
          if (active) MaterialTheme.colorScheme.secondary
          else MaterialTheme.colorScheme.outlineVariant
      )
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = if (active) Icons.Rounded.Stop else icon,
        contentDescription = null,
        tint =
          if (active) MaterialTheme.colorScheme.secondary
          else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color =
          if (active) MaterialTheme.colorScheme.onSecondaryContainer
          else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun HardwareDiagnosticsCard(
  uiState: DualSpeakerUiState,
  onRefresh: () -> Unit,
  onReleaseAudioRoute: () -> Unit
) {
  val hw = uiState.hardwareInfo
  val availStr = stringResource(R.string.diag_available)
  val missingStr = stringResource(R.string.diag_missing)
  val connStr = stringResource(R.string.diag_connected)
  val notConnStr = stringResource(R.string.diag_not_connected)

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = stringResource(R.string.diag_section_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface
        )
        IconButton(
          onClick = onRefresh,
          modifier = Modifier.testTag("refresh_hardware_button")
        ) {
          Icon(
            imageVector = Icons.Outlined.Refresh,
            contentDescription = stringResource(R.string.cd_refresh_devices),
            tint = MaterialTheme.colorScheme.primary
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      DiagnosticRow(
        icon = Icons.Rounded.Hearing,
        label = stringResource(R.string.diag_earpiece),
        status = if (hw.hasEarpiece) availStr else missingStr,
        positive = hw.hasEarpiece
      )
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
      DiagnosticRow(
        icon = Icons.Rounded.Speaker,
        label = stringResource(R.string.diag_speaker),
        status = if (hw.hasSpeaker) availStr else missingStr,
        positive = hw.hasSpeaker
      )
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
      DiagnosticRow(
        icon = Icons.Rounded.BluetoothAudio,
        label = stringResource(R.string.diag_bluetooth),
        status = if (hw.hasBluetooth) connStr else notConnStr,
        positive = hw.hasBluetooth
      )
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
      DiagnosticRow(
        icon = Icons.Rounded.Headset,
        label = stringResource(R.string.diag_wired),
        status = if (hw.hasWiredHeadset) connStr else notConnStr,
        positive = hw.hasWiredHeadset
      )

      Spacer(modifier = Modifier.height(10.dp))

      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = stringResource(R.string.diag_active_route),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Text(
            text = "${hw.audioModeLabel} · ${hw.currentCallVolume}/${hw.maxCallVolume}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = stringResource(R.string.diag_recording_ready),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      FilledTonalButton(
        onClick = onReleaseAudioRoute,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_audio_route_button"),
        shape = MaterialTheme.shapes.medium
      ) {
        Icon(
          imageVector = Icons.Outlined.Refresh,
          contentDescription = null,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.diag_reset_route),
          style = MaterialTheme.typography.labelLarge
        )
      }
    }
  }
}

@Composable
private fun DiagnosticRow(
  icon: ImageVector,
  label: String,
  status: String,
  positive: Boolean
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (positive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp)
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f)
    )
    Surface(
      shape = CircleShape,
      color =
        if (positive) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
      Text(
        text = status,
        style = MaterialTheme.typography.labelMedium,
        color =
          if (positive) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
      )
    }
  }
}

@Composable
private fun RoutingHistoryCard(
  logs: List<CallRoutingLogEntry>,
  onClear: () -> Unit
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Outlined.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
          )
          Text(
            text = stringResource(R.string.history_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
        if (logs.isNotEmpty()) {
          TextButton(
            onClick = onClear,
            modifier = Modifier.testTag("clear_logs_button")
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = stringResource(R.string.cd_clear_history),
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(R.string.history_clear))
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      if (logs.isEmpty()) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(48.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
              )
            }
          }
          Text(
            text = stringResource(R.string.history_empty_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = stringResource(R.string.history_empty_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
          )
        }
      } else {
        val formatter = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        logs.take(10).forEachIndexed { index, entry ->
          if (index > 0) {
            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant,
              modifier = Modifier.padding(vertical = 8.dp)
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Text(
                  text = entry.eventLabel,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  color = MaterialTheme.colorScheme.onSurface
                )
                if (entry.durationSeconds > 0L) {
                  Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                  ) {
                    Text(
                      text = formatDuration(entry.durationSeconds),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                  }
                }
              }
              Text(
                text =
                  when (entry.mode) {
                    RoutingMode.SMART_PROXIMITY -> stringResource(R.string.mode_smart_title)
                    RoutingMode.AUTO_SPEAKER -> stringResource(R.string.mode_speaker_title)
                    RoutingMode.EARPIECE_NORMAL -> stringResource(R.string.mode_earpiece_title)
                    RoutingMode.MANUAL_STANDBY -> stringResource(R.string.mode_standby_title)
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Text(
              text = formatter.format(Date(entry.timestampMillis)),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }
}
