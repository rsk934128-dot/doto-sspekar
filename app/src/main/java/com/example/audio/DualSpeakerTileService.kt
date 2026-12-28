package com.example.audio

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SpeakerPreferencesRepository
import com.example.ui.createLocalizedContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class DualSpeakerTileService : TileService() {

  override fun onStartListening() {
    super.onStartListening()
    refreshTile()
  }

  override fun onClick() {
    super.onClick()
    val repo = SpeakerPreferencesRepository(applicationContext)
    val hasPhonePermission =
      ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) ==
        PackageManager.PERMISSION_GRANTED

    if (!hasPhonePermission) {
      val launchIntent =
        Intent(this, MainActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val pi =
          android.app.PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
          )
        startActivityAndCollapse(pi)
      } else {
        @Suppress("DEPRECATION")
        startActivityAndCollapse(launchIntent)
      }
      return
    }

    val nextEnabled =
      runBlocking {
        val cur = repo.preferences.first().autoMonitorEnabled
        val next = !cur
        repo.setAutoMonitorEnabled(next)
        next
      }

    if (nextEnabled) {
      CallAudioMonitorService.start(applicationContext)
    } else {
      CallAudioMonitorService.stop(applicationContext)
    }
    com.example.widget.DualSpeakerWidgetProvider.refreshAll(applicationContext)
    refreshTile()
  }

  private fun refreshTile() {
    val tile = qsTile ?: return
    val prefs =
      runCatching {
        runBlocking { SpeakerPreferencesRepository(applicationContext).preferences.first() }
      }.getOrNull()
    val ctx =
      if (prefs != null) applicationContext.createLocalizedContext(prefs.appLanguage)
      else applicationContext
    val enabled = prefs?.autoMonitorEnabled ?: false

    tile.label = ctx.getString(R.string.qs_tile_label)
    tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      tile.subtitle =
        ctx.getString(if (enabled) R.string.qs_tile_on else R.string.qs_tile_off)
    }
    tile.updateTile()
  }
}
