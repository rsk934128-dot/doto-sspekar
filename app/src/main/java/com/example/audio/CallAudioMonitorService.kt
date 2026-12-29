package com.example.audio

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ActiveOutput
import com.example.data.CallPhase
import com.example.data.ProximityState
import com.example.data.RoutingMode
import com.example.data.SpeakerPreferences
import com.example.data.SpeakerPreferencesRepository
import com.example.data.isHourWithinQuietHours
import com.example.ui.createLocalizedContext
import com.example.widget.DualSpeakerWidgetProvider
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class CallAudioMonitorService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private lateinit var repository: SpeakerPreferencesRepository
  private lateinit var audioController: CallAudioController
  private lateinit var proximityMonitor: ProximityMonitor
  private lateinit var orientationMonitor: OrientationMonitor
  private lateinit var telephonyManager: TelephonyManager
  private var vibrator: Vibrator? = null

  private var latestPrefs = SpeakerPreferences()
  private var currentCallPhase = CallPhase.IDLE
  private var currentTrackedOutput: ActiveOutput? = null
  private var lastOutputSwitchElapsedMs: Long = 0L
  private var callEarpieceMs: Long = 0L
  private var callSpeakerMs: Long = 0L
  private var callExternalMs: Long = 0L
  private var proximityDebounceJob: Job? = null
  private var initialRouteRetryJob: Job? = null

  private var callCallbackApi31: TelephonyCallback? = null
  @Suppress("DEPRECATION")
  private var phoneStateListenerLegacy: PhoneStateListener? = null
  private var isTelephonyRegistered = false

  override fun onCreate() {
    super.onCreate()
    repository = SpeakerPreferencesRepository(applicationContext)
    audioController = CallAudioController(applicationContext)
    proximityMonitor = ProximityMonitor(applicationContext)
    orientationMonitor = OrientationMonitor(applicationContext)
    telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    vibrator =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }

    createNotificationChannel()
    startInForegroundSafely(localized().getString(R.string.notif_text_waiting))
    AppAudioRuntime.setServiceRunning(true)

    audioController.registerDeviceCallback {
      if (currentCallPhase == CallPhase.ACTIVE && latestPrefs.autoMonitorEnabled) {
        applyActiveCallRouting(logEvent = false)
      }
    }

    serviceScope.launch {
      repository.preferences.collectLatest { prefs ->
        val languageChanged = prefs.appLanguage != latestPrefs.appLanguage
        latestPrefs = prefs
        if (currentCallPhase == CallPhase.ACTIVE && prefs.autoMonitorEnabled) {
          applyActiveCallRouting(logEvent = false)
        } else if (languageChanged) {
          updateNotification(
            when (currentCallPhase) {
              CallPhase.RINGING -> localized().getString(R.string.status_call_ringing)
              CallPhase.ACTIVE ->
                localized().getString(R.string.notif_text_in_call, outputLabel(AppAudioRuntime.activeOutput.value))
              CallPhase.IDLE -> localized().getString(R.string.notif_text_waiting)
            }
          )
        }
      }
    }

    registerTelephonyIfPermitted()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        serviceScope.launch {
          repository.setAutoMonitorEnabled(false)
          DualSpeakerWidgetProvider.refreshAll(applicationContext)
          stopSelf()
        }
        return START_NOT_STICKY
      }
      ACTION_SWITCH_EARPIECE -> {
        if (currentCallPhase == CallPhase.ACTIVE) {
          applyActiveCallRouting(logEvent = true, forcedOutput = ActiveOutput.EARPIECE)
        }
      }
      ACTION_SWITCH_SPEAKER -> {
        if (currentCallPhase == CallPhase.ACTIVE) {
          applyActiveCallRouting(logEvent = true, forcedOutput = ActiveOutput.SPEAKER)
        }
      }
      ACTION_CALL_STATE_CHANGED -> {
        val stateExtra = intent.getIntExtra(EXTRA_CALL_STATE, TelephonyManager.CALL_STATE_IDLE)
        handleCallStateChanged(stateExtra)
      }
      else -> {
        registerTelephonyIfPermitted()
        updateNotification(localized().getString(R.string.notif_text_waiting))
      }
    }
    return START_STICKY
  }

  override fun onDestroy() {
    proximityDebounceJob?.cancel()
    initialRouteRetryJob?.cancel()
    unregisterTelephony()
    proximityMonitor.stop()
    orientationMonitor.stop()
    audioController.unregisterDeviceCallback()
    if (currentCallPhase == CallPhase.ACTIVE) {
      audioController.restoreAfterCall(latestPrefs.autoRestoreAfterCall)
    } else {
      audioController.releaseAudioRoute()
    }
    AppAudioRuntime.setCallPhase(CallPhase.IDLE)
    AppAudioRuntime.setServiceRunning(false)
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun localized(): Context = applicationContext.createLocalizedContext(latestPrefs.appLanguage)

  private fun registerTelephonyIfPermitted() {
    if (isTelephonyRegistered) return
    val hasPermission =
      ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasPermission) return

    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val callback =
          object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
              handleCallStateChanged(state)
            }
          }
        telephonyManager.registerTelephonyCallback(mainExecutor, callback)
        callCallbackApi31 = callback
      } else {
        @Suppress("DEPRECATION")
        val listener =
          object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
              handleCallStateChanged(state)
            }
          }
        @Suppress("DEPRECATION")
        telephonyManager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        phoneStateListenerLegacy = listener
      }
      isTelephonyRegistered = true
    }
  }

  private fun unregisterTelephony() {
    if (!isTelephonyRegistered) return
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        callCallbackApi31?.let { telephonyManager.unregisterTelephonyCallback(it) }
        callCallbackApi31 = null
      } else {
        @Suppress("DEPRECATION")
        phoneStateListenerLegacy?.let {
          telephonyManager.listen(it, PhoneStateListener.LISTEN_NONE)
        }
        phoneStateListenerLegacy = null
      }
    }
    isTelephonyRegistered = false
  }

  private fun handleCallStateChanged(state: Int) {
    val nextPhase =
      when (state) {
        TelephonyManager.CALL_STATE_RINGING -> CallPhase.RINGING
        TelephonyManager.CALL_STATE_OFFHOOK -> CallPhase.ACTIVE
        else -> CallPhase.IDLE
      }

    if (nextPhase == currentCallPhase) return
    val previousPhase = currentCallPhase
    currentCallPhase = nextPhase
    AppAudioRuntime.setCallPhase(nextPhase)

    when (nextPhase) {
      CallPhase.RINGING -> {
        audioController.captureStateBeforeCall()
        updateNotification(localized().getString(R.string.status_call_ringing))
      }
      CallPhase.ACTIVE -> {
        resetCallUsageCounters()
        proximityMonitor.start { prox ->
          if (currentCallPhase == CallPhase.ACTIVE &&
            latestPrefs.routingMode == RoutingMode.SMART_PROXIMITY
          ) {
            scheduleProximitySwitch(prox)
          }
        }
        orientationMonitor.start {
          if (currentCallPhase == CallPhase.ACTIVE &&
            latestPrefs.autoMonitorEnabled &&
            latestPrefs.flipToSpeakerEnabled &&
            !isQuietHoursActiveNow()
          ) {
            val hw = audioController.inspectHardware()
            val externalConnected = latestPrefs.respectHeadsetOrBluetooth && (hw.hasBluetooth || hw.hasWiredHeadset)
            if (!externalConnected) {
              applyActiveCallRouting(logEvent = true, forcedOutput = ActiveOutput.SPEAKER)
            }
          }
        }
        applyActiveCallRouting(logEvent = true)
        // Re-apply after Telecom finishes transitioning RINGTONE -> IN_CALL
        initialRouteRetryJob?.cancel()
        initialRouteRetryJob =
          serviceScope.launch {
            delay(550L)
            if (currentCallPhase == CallPhase.ACTIVE && latestPrefs.autoMonitorEnabled) {
              applyActiveCallRouting(logEvent = false)
            }
            delay(750L)
            if (currentCallPhase == CallPhase.ACTIVE && latestPrefs.autoMonitorEnabled) {
              applyActiveCallRouting(logEvent = false)
            }
          }
      }
      CallPhase.IDLE -> {
        proximityDebounceJob?.cancel()
        initialRouteRetryJob?.cancel()
        proximityMonitor.stop()
        orientationMonitor.stop()
        if (previousPhase == CallPhase.ACTIVE) {
          flushCurrentOutputDuration()
          val earpieceSec = callEarpieceMs / 1000L
          val speakerSec = callSpeakerMs / 1000L
          val externalSec = callExternalMs / 1000L
          val totalSec = earpieceSec + speakerSec + externalSec
          val modeAtEnd = latestPrefs.routingMode
          val summaryLabel = localized().getString(R.string.status_call_idle)

          audioController.restoreAfterCall(latestPrefs.autoRestoreAfterCall)
          currentTrackedOutput = null

          serviceScope.launch {
            repository.recordCallSummary(
              earpieceSeconds = earpieceSec,
              speakerSeconds = speakerSec,
              externalSeconds = externalSec
            )
            repository.appendRoutingLog(
              mode = modeAtEnd,
              output = ActiveOutput.BOTH_READY,
              eventLabel = summaryLabel,
              durationSeconds = totalSec
            )
          }
        }
        updateNotification(localized().getString(R.string.notif_text_waiting))
      }
    }
  }

  private fun isQuietHoursActiveNow(): Boolean {
    if (!latestPrefs.quietHoursEnabled) return false
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return isHourWithinQuietHours(hour, latestPrefs.quietStartHour, latestPrefs.quietEndHour)
  }

  private fun scheduleProximitySwitch(prox: ProximityState) {
    proximityDebounceJob?.cancel()
    val delayMs = latestPrefs.proximitySwitchDelayMs.toLong().coerceIn(0L, 2000L)
    proximityDebounceJob =
      serviceScope.launch {
        if (delayMs > 0L) delay(delayMs)
        if (currentCallPhase == CallPhase.ACTIVE &&
          latestPrefs.routingMode == RoutingMode.SMART_PROXIMITY
        ) {
          applyActiveCallRouting(logEvent = false, forcedProximity = prox)
        }
      }
  }

  private fun applyActiveCallRouting(
    logEvent: Boolean,
    forcedProximity: ProximityState = proximityMonitor.state.value,
    forcedOutput: ActiveOutput? = null
  ) {
    if (!latestPrefs.autoMonitorEnabled) return
    val previousOutput = currentTrackedOutput
    val appliedOutput =
      audioController.applyRoutingForActiveCall(
        mode = latestPrefs.routingMode,
        proximity = forcedProximity,
        respectHeadset = latestPrefs.respectHeadsetOrBluetooth,
        adjustVolume = latestPrefs.adjustVolumeOnAnswer,
        earpieceVolumePercent = latestPrefs.earpieceVolumePercent,
        earpieceMaxLimitPercent = latestPrefs.earpieceMaxLimitPercent,
        speakerVolumePercent = latestPrefs.speakerVolumePercent,
        quietHoursActive = isQuietHoursActiveNow(),
        forcedOutput = forcedOutput
      )

    if (previousOutput != null &&
      previousOutput != appliedOutput &&
      !AppAudioRuntime.lastSpeakerCommandBlocked.value &&
      latestPrefs.hapticOnSwitchEnabled
    ) {
      triggerSwitchHaptic()
    }

    recordOutputTransition(appliedOutput)

    val label = outputLabel(appliedOutput)
    updateNotification(localized().getString(R.string.notif_text_in_call, label))

    if (logEvent) {
      serviceScope.launch {
        repository.appendRoutingLog(
          mode = latestPrefs.routingMode,
          output = appliedOutput,
          eventLabel = label
        )
      }
    }
  }

  private fun triggerSwitchHaptic() {
    runCatching {
      if (vibrator?.hasVibrator() != true) return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator?.vibrate(VibrationEffect.createOneShot(45L, 90))
      } else {
        @Suppress("DEPRECATION")
        vibrator?.vibrate(45L)
      }
    }
  }

  private fun resetCallUsageCounters() {
    callEarpieceMs = 0L
    callSpeakerMs = 0L
    callExternalMs = 0L
    currentTrackedOutput = null
    lastOutputSwitchElapsedMs = SystemClock.elapsedRealtime()
  }

  private fun flushCurrentOutputDuration() {
    val now = SystemClock.elapsedRealtime()
    val delta = (now - lastOutputSwitchElapsedMs).coerceAtLeast(0L)
    when (currentTrackedOutput) {
      ActiveOutput.EARPIECE -> callEarpieceMs += delta
      ActiveOutput.SPEAKER -> callSpeakerMs += delta
      ActiveOutput.BLUETOOTH, ActiveOutput.WIRED_HEADSET -> callExternalMs += delta
      else -> Unit
    }
    lastOutputSwitchElapsedMs = now
  }

  private fun recordOutputTransition(next: ActiveOutput) {
    if (currentTrackedOutput == null) {
      currentTrackedOutput = next
      lastOutputSwitchElapsedMs = SystemClock.elapsedRealtime()
    } else if (currentTrackedOutput != next) {
      flushCurrentOutputDuration()
      currentTrackedOutput = next
    }
  }

  private fun outputLabel(output: ActiveOutput): String {
    val ctx = localized()
    return when (output) {
      ActiveOutput.SPEAKER -> ctx.getString(R.string.status_bottom_speaker)
      ActiveOutput.EARPIECE -> ctx.getString(R.string.status_top_earpiece)
      ActiveOutput.BLUETOOTH -> ctx.getString(R.string.diag_bluetooth)
      ActiveOutput.WIRED_HEADSET -> ctx.getString(R.string.diag_wired)
      ActiveOutput.BOTH_READY -> ctx.getString(R.string.status_both_active)
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java)
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          localized().getString(R.string.notif_channel_name),
          NotificationManager.IMPORTANCE_LOW
        ).apply {
          description = localized().getString(R.string.notif_channel_desc)
          setShowBadge(false)
        }
      manager.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(text: String): Notification {
    val ctx = localized()
    val openIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
      )
    val stopIntent =
      PendingIntent.getService(
        this,
        1,
        Intent(this, CallAudioMonitorService::class.java).apply { action = ACTION_STOP },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
      )

    val builder =
      NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_speaker)
        .setContentTitle(ctx.getString(R.string.notif_title_active))
        .setContentText(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setContentIntent(openIntent)

    if (currentCallPhase == CallPhase.ACTIVE) {
      val earpieceIntent =
        PendingIntent.getService(
          this,
          2,
          Intent(this, CallAudioMonitorService::class.java).apply { action = ACTION_SWITCH_EARPIECE },
          PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
      val speakerIntent =
        PendingIntent.getService(
          this,
          3,
          Intent(this, CallAudioMonitorService::class.java).apply { action = ACTION_SWITCH_SPEAKER },
          PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
      builder
        .addAction(0, ctx.getString(R.string.notif_action_earpiece), earpieceIntent)
        .addAction(0, ctx.getString(R.string.notif_action_speaker), speakerIntent)
        .addAction(0, ctx.getString(R.string.notif_action_stop), stopIntent)
    } else {
      builder.addAction(0, ctx.getString(R.string.notif_action_stop), stopIntent)
    }

    return builder.build()
  }

  private fun startInForegroundSafely(text: String) {
    val notification = buildNotification(text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        NOTIF_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
      )
    } else {
      startForeground(NOTIF_ID, notification)
    }
  }

  private fun updateNotification(text: String) {
    val manager = getSystemService(NotificationManager::class.java)
    manager.notify(NOTIF_ID, buildNotification(text))
  }

  companion object {
    const val CHANNEL_ID = "dual_speaker_monitor_channel"
    const val NOTIF_ID = 4201
    const val ACTION_STOP = "com.example.audio.ACTION_STOP_MONITOR"
    const val ACTION_SWITCH_EARPIECE = "com.example.audio.ACTION_SWITCH_EARPIECE"
    const val ACTION_SWITCH_SPEAKER = "com.example.audio.ACTION_SWITCH_SPEAKER"
    const val ACTION_CALL_STATE_CHANGED = "com.example.audio.ACTION_CALL_STATE_CHANGED"
    const val EXTRA_CALL_STATE = "extra_call_state"

    fun start(context: Context) {
      val intent = Intent(context, CallAudioMonitorService::class.java)
      runCatching {
        ContextCompat.startForegroundService(context, intent)
      }
    }

    fun stop(context: Context) {
      runCatching {
        context.stopService(Intent(context, CallAudioMonitorService::class.java))
      }
    }
  }
}
