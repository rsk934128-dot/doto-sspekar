package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Headset
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneEnabled
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SpeakerPhone
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveOutput
import com.example.data.AppLanguage
import com.example.data.CallPhase
import com.example.data.ProximityState
import com.example.data.RoutingMode
import com.example.data.ThemeMode
import com.example.data.isHourWithinQuietHours
import com.example.ui.DualSpeakerUiState
import com.example.ui.components.DualSpeakerVisualizer
import java.util.Calendar
import java.util.Locale

@Composable
fun ControlScreen(
  uiState: DualSpeakerUiState,
  onSelectLanguage: (AppLanguage) -> Unit,
  onSelectThemeMode: (ThemeMode) -> Unit,
  onToggleMaster: () -> Unit,
  onSelectMode: (RoutingMode) -> Unit,
  onEarpieceVolumeChange: (Int) -> Unit,
  onEarpieceMaxLimitChange: (Int) -> Unit,
  onSpeakerVolumeChange: (Int) -> Unit,
  onProximityDelayChange: (Int) -> Unit,
  onQuietHoursChange: (Boolean) -> Unit,
  onShiftQuietStart: (Int) -> Unit,
  onShiftQuietEnd: (Int) -> Unit,
  onFlipToSpeakerChange: (Boolean) -> Unit,
  onHapticOnSwitchChange: (Boolean) -> Unit,
  onKeepScreenOnSpeakerChange: (Boolean) -> Unit,
  onAutoRestoreChange: (Boolean) -> Unit,
  onRespectHeadsetChange: (Boolean) -> Unit,
  onAdjustVolumeOnAnswerChange: (Boolean) -> Unit,
  onRequestPhonePermission: () -> Unit,
  onRequestNotificationPermission: () -> Unit,
  modifier: Modifier = Modifier
) {
  val prefs = uiState.preferences
  val quietNow =
    prefs.quietHoursEnabled &&
      isHourWithinQuietHours(
        Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
        prefs.quietStartHour,
        prefs.quietEndHour
      )

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Studio Header with Instant BN/EN Language Toggle
      item {
        HeaderRow(
          currentLanguage = prefs.appLanguage,
          isMonitoring = prefs.autoMonitorEnabled && uiState.hasPhonePermission,
          callPhase = uiState.callPhase,
          quietActiveNow = quietNow,
          onSelectLanguage = onSelectLanguage
        )
      }

      // Permission prompt if phone state isn't granted yet
      item {
        AnimatedVisibility(visible = !uiState.hasPhonePermission) {
          PermissionBannerCard(
            title = stringResource(R.string.perm_title),
            description = stringResource(R.string.perm_desc),
            buttonText = stringResource(R.string.perm_grant_button),
            icon = Icons.Rounded.WarningAmber,
            buttonTag = "grant_phone_permission_button",
            onClick = onRequestPhonePermission
          )
        }
      }

      // Optional notification permission banner
      item {
        AnimatedVisibility(visible = uiState.hasPhonePermission && !uiState.hasNotificationPermission) {
          PermissionBannerCard(
            title = stringResource(R.string.notif_channel_name),
            description = stringResource(R.string.perm_notif_hint),
            buttonText = stringResource(R.string.perm_notif_button),
            icon = Icons.Outlined.NotificationsActive,
            buttonTag = "grant_notif_permission_button",
            onClick = onRequestNotificationPermission,
            isSecondary = true
          )
        }
      }

      // Hero Dual-Speaker Visualizer + Master Switch Card
      item {
        HeroSpeakerCard(
          uiState = uiState,
          onToggleMaster = onToggleMaster
        )
      }

      // Routing Mode Selection
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = stringResource(R.string.mode_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 4.dp)
          )

          val modes =
            listOf(
              Triple(
                RoutingMode.SMART_PROXIMITY,
                stringResource(R.string.mode_smart_title) to stringResource(R.string.mode_smart_desc),
                Icons.Rounded.AutoAwesome
              ),
              Triple(
                RoutingMode.AUTO_SPEAKER,
                stringResource(R.string.mode_speaker_title) to stringResource(R.string.mode_speaker_desc),
                Icons.Rounded.SpeakerPhone
              ),
              Triple(
                RoutingMode.EARPIECE_NORMAL,
                stringResource(R.string.mode_earpiece_title) to stringResource(R.string.mode_earpiece_desc),
                Icons.Rounded.Hearing
              ),
              Triple(
                RoutingMode.MANUAL_STANDBY,
                stringResource(R.string.mode_standby_title) to stringResource(R.string.mode_standby_desc),
                Icons.Outlined.TouchApp
              )
            )

          modes.forEach { (mode, textPair, icon) ->
            RoutingModeOptionCard(
              title = textPair.first,
              description = textPair.second,
              icon = icon,
              selected = prefs.routingMode == mode,
              testTag = "mode_card_${mode.id}",
              onClick = { onSelectMode(mode) }
            )
          }
        }
      }

      // Quiet Hours Schedule Card
      item {
        QuietHoursCard(
          enabled = prefs.quietHoursEnabled,
          startHour = prefs.quietStartHour,
          endHour = prefs.quietEndHour,
          activeNow = quietNow,
          onEnabledChange = onQuietHoursChange,
          onShiftStart = onShiftQuietStart,
          onShiftEnd = onShiftQuietEnd
        )
      }

      // Proximity Switch Delay Slider (shown when Smart Auto mode is selected)
      item {
        AnimatedVisibility(visible = prefs.routingMode == RoutingMode.SMART_PROXIMITY) {
          ProximityDelayCard(
            delayMs = prefs.proximitySwitchDelayMs,
            onDelayChange = onProximityDelayChange
          )
        }
      }

      // Separate Earpiece & Loudspeaker Volume Preset Card + Safety Cap
      item {
        SeparateVolumeControlCard(
          earpiecePercent = prefs.earpieceVolumePercent,
          earpieceMaxLimitPercent = prefs.earpieceMaxLimitPercent,
          speakerPercent = prefs.speakerVolumePercent,
          onEarpieceChange = onEarpieceVolumeChange,
          onEarpieceMaxLimitChange = onEarpieceMaxLimitChange,
          onSpeakerChange = onSpeakerVolumeChange
        )
      }

      // Live Proximity Sensor Readout
      item {
        ProximityStatusCard(proximityState = uiState.proximityState)
      }

      // Smart Behavior & Comfort Settings Card
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
          Column(modifier = Modifier.padding(vertical = 8.dp)) {
            SettingSwitchRow(
              icon = Icons.Outlined.ScreenRotation,
              title = stringResource(R.string.control_flip_speaker_title),
              description = stringResource(R.string.control_flip_speaker_desc),
              checked = prefs.flipToSpeakerEnabled,
              testTag = "switch_flip_to_speaker",
              onCheckedChange = onFlipToSpeakerChange
            )
            SettingSwitchRow(
              icon = Icons.Outlined.Vibration,
              title = stringResource(R.string.control_haptic_switch_title),
              description = stringResource(R.string.control_haptic_switch_desc),
              checked = prefs.hapticOnSwitchEnabled,
              testTag = "switch_haptic_on_switch",
              onCheckedChange = onHapticOnSwitchChange
            )
            SettingSwitchRow(
              icon = Icons.Outlined.ScreenLockPortrait,
              title = stringResource(R.string.control_keep_screen_title),
              description = stringResource(R.string.control_keep_screen_desc),
              checked = prefs.keepScreenOnSpeakerEnabled,
              testTag = "switch_keep_screen_on",
              onCheckedChange = onKeepScreenOnSpeakerChange
            )
            SettingSwitchRow(
              icon = Icons.Outlined.SettingsBackupRestore,
              title = stringResource(R.string.control_auto_restore_title),
              description = stringResource(R.string.control_auto_restore_desc),
              checked = prefs.autoRestoreAfterCall,
              testTag = "switch_auto_restore",
              onCheckedChange = onAutoRestoreChange
            )
            SettingSwitchRow(
              icon = Icons.Outlined.Headset,
              title = stringResource(R.string.control_headset_respect_title),
              description = stringResource(R.string.control_headset_respect_desc),
              checked = prefs.respectHeadsetOrBluetooth,
              testTag = "switch_respect_headset",
              onCheckedChange = onRespectHeadsetChange
            )
            SettingSwitchRow(
              icon = Icons.Outlined.PhoneInTalk,
              title = stringResource(R.string.control_boost_on_answer_title),
              description = stringResource(R.string.control_boost_on_answer_desc),
              checked = prefs.adjustVolumeOnAnswer,
              testTag = "switch_adjust_volume",
              onCheckedChange = onAdjustVolumeOnAnswerChange
            )
          }
        }
      }

      // Theme Mode Selector Card
      item {
        ThemeSelectorCard(
          currentTheme = prefs.themeMode,
          onSelectTheme = onSelectThemeMode
        )
      }

      item { Spacer(modifier = Modifier.height(16.dp)) }
    }
  }
}

@Composable
private fun HeaderRow(
  currentLanguage: AppLanguage,
  isMonitoring: Boolean,
  callPhase: CallPhase,
  quietActiveNow: Boolean,
  onSelectLanguage: (AppLanguage) -> Unit
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = stringResource(R.string.app_tagline),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Spacer(modifier = Modifier.width(8.dp))

      val switchCd = stringResource(R.string.cd_language_switch)
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.semantics { contentDescription = switchCd }
      ) {
        Row(
          modifier = Modifier.padding(3.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          LanguageSegment(
            label = "বাং",
            selected = currentLanguage == AppLanguage.BENGALI,
            testTag = "lang_bn_button",
            onClick = { onSelectLanguage(AppLanguage.BENGALI) }
          )
          LanguageSegment(
            label = "EN",
            selected = currentLanguage == AppLanguage.ENGLISH,
            testTag = "lang_en_button",
            onClick = { onSelectLanguage(AppLanguage.ENGLISH) }
          )
        }
      }
    }

    val chipColor =
      when {
        callPhase == CallPhase.ACTIVE -> MaterialTheme.colorScheme.primaryContainer
        callPhase == CallPhase.RINGING -> MaterialTheme.colorScheme.tertiaryContainer
        isMonitoring -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
      }
    val dotColor =
      when {
        callPhase == CallPhase.RINGING -> MaterialTheme.colorScheme.tertiary
        isMonitoring -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
      }

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Surface(shape = CircleShape, color = chipColor) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
          Text(
            text =
              when {
                callPhase == CallPhase.ACTIVE -> stringResource(R.string.status_call_active)
                callPhase == CallPhase.RINGING -> stringResource(R.string.status_call_ringing)
                isMonitoring -> stringResource(R.string.status_service_active)
                else -> stringResource(R.string.status_service_paused)
              },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
          )
        }
      }
      if (quietActiveNow) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Icon(
              imageVector = Icons.Outlined.Bedtime,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.size(14.dp)
            )
            Text(
              text = stringResource(R.string.quiet_hours_active_badge),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      } else {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        ) {
          Text(
            text = stringResource(R.string.control_auto_route_badge),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun LanguageSegment(
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  val bg by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHigh,
      animationSpec = spring(),
      label = "lang_bg"
    )
  Box(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(CircleShape)
        .background(bg)
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 6.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color =
        if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

@Composable
private fun QuietHoursCard(
  enabled: Boolean,
  startHour: Int,
  endHour: Int,
  activeNow: Boolean,
  onEnabledChange: (Boolean) -> Unit,
  onShiftStart: (Int) -> Unit,
  onShiftEnd: (Int) -> Unit
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border =
      BorderStroke(
        1.dp,
        if (activeNow) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.outlineVariant
      )
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().clickable { onEnabledChange(!enabled) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color =
            if (enabled) MaterialTheme.colorScheme.tertiaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.size(40.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Outlined.Bedtime,
              contentDescription = null,
              tint =
                if (enabled) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp)
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.quiet_hours_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = stringResource(R.string.quiet_hours_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Switch(
          checked = enabled,
          onCheckedChange = onEnabledChange,
          modifier = Modifier.testTag("switch_quiet_hours")
        )
      }

      AnimatedVisibility(visible = enabled) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          HourStepperChip(
            label = stringResource(R.string.quiet_start_label),
            hour = startHour,
            testTagPrefix = "quiet_start",
            onDecrease = { onShiftStart(-1) },
            onIncrease = { onShiftStart(1) },
            modifier = Modifier.weight(1f)
          )
          HourStepperChip(
            label = stringResource(R.string.quiet_end_label),
            hour = endHour,
            testTagPrefix = "quiet_end",
            onDecrease = { onShiftEnd(-1) },
            onIncrease = { onShiftEnd(1) },
            modifier = Modifier.weight(1f)
          )
        }
      }
    }
  }
}

@Composable
private fun HourStepperChip(
  label: String,
  hour: Int,
  testTagPrefix: String,
  onDecrease: () -> Unit,
  onIncrease: () -> Unit,
  modifier: Modifier = Modifier
) {
  val formatted = String.format(Locale.US, "%02d:00", hour)
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerHigh
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
      ) {
        IconButton(
          onClick = onDecrease,
          modifier = Modifier.testTag("${testTagPrefix}_dec")
        ) {
          Icon(
            imageVector = Icons.Rounded.Remove,
            contentDescription = "$label -",
            modifier = Modifier.size(18.dp)
          )
        }
        Text(
          text = formatted,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface
        )
        IconButton(
          onClick = onIncrease,
          modifier = Modifier.testTag("${testTagPrefix}_inc")
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "$label +",
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun ThemeSelectorCard(
  currentTheme: ThemeMode,
  onSelectTheme: (ThemeMode) -> Unit
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Text(
        text = stringResource(R.string.theme_section_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        val options =
          listOf(
            Triple(ThemeMode.SYSTEM, stringResource(R.string.theme_system), Icons.Outlined.BrightnessAuto),
            Triple(ThemeMode.DARK, stringResource(R.string.theme_dark), Icons.Outlined.DarkMode),
            Triple(ThemeMode.LIGHT, stringResource(R.string.theme_light), Icons.Outlined.LightMode)
          )
        options.forEach { (mode, label, icon) ->
          val selected = currentTheme == mode
          Surface(
            modifier =
              Modifier.weight(1f)
                .height(48.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable { onSelectTheme(mode) }
                .testTag("theme_${mode.id}_button"),
            shape = MaterialTheme.shapes.medium,
            color =
              if (selected) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            border =
              BorderStroke(
                if (selected) 1.5.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant
              )
          ) {
            Row(
              modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center
            ) {
              Icon(
                imageVector = icon,
                contentDescription = null,
                tint =
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color =
                  if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HeroSpeakerCard(
  uiState: DualSpeakerUiState,
  onToggleMaster: () -> Unit
) {
  val enabled = uiState.preferences.autoMonitorEnabled
  val isLiveActive = enabled && uiState.hasPhonePermission

  val gradientBrush =
    Brush.verticalGradient(
      colors =
        listOf(
          MaterialTheme.colorScheme.surfaceContainer,
          MaterialTheme.colorScheme.surfaceContainerLow
        )
    )

  Card(
    shape = MaterialTheme.shapes.extraLarge,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (isLiveActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.outlineVariant
      )
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().background(gradientBrush).padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        Box(
          modifier = Modifier.size(width = 128.dp, height = 166.dp),
          contentAlignment = Alignment.Center
        ) {
          DualSpeakerVisualizer(
            isMonitoringActive = isLiveActive,
            callPhase = uiState.callPhase,
            activeOutput = uiState.activeOutput,
            testChannel = uiState.activeTestChannel,
            testAmplitude = uiState.testAmplitude,
            contentDesc = stringResource(R.string.cd_speaker_visualizer)
          )
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          SpeakerMiniBadge(
            label = stringResource(R.string.status_top_earpiece),
            active =
              isLiveActive &&
                (uiState.activeOutput == ActiveOutput.EARPIECE ||
                  uiState.activeOutput == ActiveOutput.BOTH_READY)
          )
          SpeakerMiniBadge(
            label = stringResource(R.string.status_bottom_speaker),
            active =
              isLiveActive &&
                (uiState.activeOutput == ActiveOutput.SPEAKER ||
                  uiState.activeOutput == ActiveOutput.BOTH_READY)
          )

          Spacer(modifier = Modifier.height(2.dp))

          Button(
            onClick = onToggleMaster,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("master_monitor_button"),
            shape = MaterialTheme.shapes.medium,
            colors =
              if (enabled) {
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary
                )
              } else {
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  contentColor = MaterialTheme.colorScheme.onSurface
                )
              }
          ) {
            Icon(
              imageVector = Icons.Rounded.PowerSettingsNew,
              contentDescription = null,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text =
                if (enabled) stringResource(R.string.control_master_on)
                else stringResource(R.string.control_master_off),
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1
            )
          }
        }
      }

      if (uiState.hasPhonePermission) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp)
          )
          Text(
            text = stringResource(R.string.perm_granted_badge),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}

@Composable
private fun SpeakerMiniBadge(label: String, active: Boolean) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color =
      if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
      else MaterialTheme.colorScheme.surfaceContainerHigh
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier =
          Modifier.size(8.dp)
            .clip(CircleShape)
            .background(
              if (active) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outline
            )
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color =
          if (active) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun PermissionBannerCard(
  title: String,
  description: String,
  buttonText: String,
  icon: ImageVector,
  buttonTag: String,
  onClick: () -> Unit,
  isSecondary: Boolean = false
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(
        containerColor =
          if (isSecondary) MaterialTheme.colorScheme.secondaryContainer
          else MaterialTheme.colorScheme.tertiaryContainer
      )
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint =
            if (isSecondary) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.size(22.dp)
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color =
            if (isSecondary) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onTertiaryContainer
        )
      }
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color =
          if (isSecondary) MaterialTheme.colorScheme.onSecondaryContainer
          else MaterialTheme.colorScheme.onTertiaryContainer
      )
      FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.height(48.dp).testTag(buttonTag)
      ) {
        Icon(
          imageVector = if (isSecondary) Icons.Rounded.NotificationsActive else Icons.Rounded.PhoneEnabled,
          contentDescription = null,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = buttonText, style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
private fun RoutingModeOptionCard(
  title: String,
  description: String,
  icon: ImageVector,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  val borderColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
      animationSpec = spring(),
      label = "mode_border"
    )
  val bgColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
      animationSpec = spring(),
      label = "mode_bg"
    )

  Surface(
    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick).testTag(testTag),
    shape = MaterialTheme.shapes.large,
    color = bgColor,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Surface(
        shape = MaterialTheme.shapes.small,
        color =
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(44.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint =
              if (selected) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
          )
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      if (selected) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp)
        )
      }
    }
  }
}

@Composable
private fun ProximityDelayCard(
  delayMs: Int,
  onDelayChange: (Int) -> Unit
) {
  val formattedDelay = String.format(Locale.US, "%.2fs", delayMs / 1000f)

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Timer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp)
          )
          Text(
            text = stringResource(R.string.control_proximity_delay_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
        Surface(
          shape = MaterialTheme.shapes.extraSmall,
          color = MaterialTheme.colorScheme.secondaryContainer
        ) {
          Text(
            text = formattedDelay,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }
      }
      Text(
        text = stringResource(R.string.control_proximity_delay_desc),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Slider(
        value = delayMs.toFloat(),
        onValueChange = { onDelayChange(it.toInt()) },
        valueRange = 0f..2000f,
        steps = 7,
        modifier = Modifier.fillMaxWidth().testTag("proximity_delay_slider"),
        colors =
          SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.secondary,
            activeTrackColor = MaterialTheme.colorScheme.secondary,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
          )
      )
    }
  }
}

@Composable
private fun SeparateVolumeControlCard(
  earpiecePercent: Int,
  earpieceMaxLimitPercent: Int,
  speakerPercent: Int,
  onEarpieceChange: (Int) -> Unit,
  onEarpieceMaxLimitChange: (Int) -> Unit,
  onSpeakerChange: (Int) -> Unit
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
          contentDescription = stringResource(R.string.cd_volume_icon),
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp)
        )
        Text(
          text = stringResource(R.string.control_volume_title),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface
        )
      }

      VolumePresetSliderRow(
        icon = Icons.Rounded.Hearing,
        label = stringResource(R.string.control_earpiece_volume),
        percent = earpiecePercent,
        valueRange = 20f..100f,
        testTag = "earpiece_volume_slider",
        onValueChange = onEarpieceChange
      )

      VolumePresetSliderRow(
        icon = Icons.Outlined.Shield,
        label = stringResource(R.string.control_earpiece_limit_title),
        percent = earpieceMaxLimitPercent,
        valueRange = 50f..100f,
        testTag = "earpiece_limit_slider",
        onValueChange = onEarpieceMaxLimitChange
      )

      Text(
        text = stringResource(R.string.control_earpiece_limit_desc),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      VolumePresetSliderRow(
        icon = Icons.Rounded.SpeakerPhone,
        label = stringResource(R.string.control_speaker_volume),
        percent = speakerPercent,
        valueRange = 20f..100f,
        testTag = "speaker_volume_slider",
        onValueChange = onSpeakerChange
      )
    }
  }
}

@Composable
private fun VolumePresetSliderRow(
  icon: ImageVector,
  label: String,
  percent: Int,
  valueRange: ClosedFloatingPointRange<Float>,
  testTag: String,
  onValueChange: (Int) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f)
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp)
        )
        Text(
          text = label,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.primaryContainer
      ) {
        Text(
          text = "$percent%",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
      }
    }
    Slider(
      value = percent.toFloat(),
      onValueChange = { onValueChange(it.toInt()) },
      valueRange = valueRange,
      modifier = Modifier.fillMaxWidth().testTag(testTag),
      colors =
        SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.primary,
          activeTrackColor = MaterialTheme.colorScheme.primary,
          inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    )
  }
}

@Composable
private fun ProximityStatusCard(proximityState: ProximityState) {
  val label =
    when (proximityState) {
      ProximityState.NEAR -> stringResource(R.string.proximity_near)
      ProximityState.FAR -> stringResource(R.string.proximity_far)
      ProximityState.UNAVAILABLE -> stringResource(R.string.proximity_unavailable)
      ProximityState.UNKNOWN -> stringResource(R.string.proximity_far)
    }
  val isNear = proximityState == ProximityState.NEAR

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Surface(
        shape = MaterialTheme.shapes.small,
        color =
          if (isNear) MaterialTheme.colorScheme.tertiaryContainer
          else MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.size(40.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Sensors,
            contentDescription = null,
            tint =
              if (isNear) MaterialTheme.colorScheme.onTertiaryContainer
              else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp)
          )
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.control_proximity_title),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = label,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}

@Composable
private fun SettingSwitchRow(
  icon: ImageVector,
  title: String,
  description: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(22.dp)
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag)
    )
  }
}
