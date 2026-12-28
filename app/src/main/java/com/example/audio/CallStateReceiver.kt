package com.example.audio

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.data.SpeakerPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class CallStateReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
    val hasPermission =
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasPermission) return

    val pendingResult = goAsync()
    Thread {
      try {
        val enabled =
          runCatching {
            val repo = SpeakerPreferencesRepository(context.applicationContext)
            runBlocking { repo.preferences.first().autoMonitorEnabled }
          }.getOrDefault(false)

        if (!enabled) return@Thread

        val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        val stateInt =
          when (stateStr) {
            TelephonyManager.EXTRA_STATE_RINGING -> TelephonyManager.CALL_STATE_RINGING
            TelephonyManager.EXTRA_STATE_OFFHOOK -> TelephonyManager.CALL_STATE_OFFHOOK
            else -> TelephonyManager.CALL_STATE_IDLE
          }

        val serviceIntent =
          Intent(context, CallAudioMonitorService::class.java).apply {
            action = CallAudioMonitorService.ACTION_CALL_STATE_CHANGED
            putExtra(CallAudioMonitorService.EXTRA_CALL_STATE, stateInt)
          }
        runCatching {
          ContextCompat.startForegroundService(context, serviceIntent)
        }
      } finally {
        pendingResult.finish()
      }
    }.start()
  }
}
