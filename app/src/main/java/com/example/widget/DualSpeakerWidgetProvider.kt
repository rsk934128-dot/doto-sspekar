package com.example.widget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.CallAudioMonitorService
import com.example.data.RoutingMode
import com.example.data.SpeakerPreferencesRepository
import com.example.ui.createLocalizedContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class DualSpeakerWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray
  ) {
    appWidgetIds.forEach { widgetId ->
      updateSingleWidget(context, appWidgetManager, widgetId)
    }
  }

  override fun onReceive(context: Context, intent: Intent?) {
    super.onReceive(context, intent)
    if (intent?.action == ACTION_TOGGLE_MONITOR) {
      val hasPermission =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
          PackageManager.PERMISSION_GRANTED
      if (!hasPermission) {
        val openIntent =
          Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        runCatching { context.startActivity(openIntent) }
        return
      }

      val repo = SpeakerPreferencesRepository(context.applicationContext)
      val nextEnabled =
        runBlocking {
          val current = repo.preferences.first().autoMonitorEnabled
          val next = !current
          repo.setAutoMonitorEnabled(next)
          next
        }

      if (nextEnabled) {
        CallAudioMonitorService.start(context.applicationContext)
      } else {
        CallAudioMonitorService.stop(context.applicationContext)
      }
      refreshAll(context.applicationContext)
    }
  }

  companion object {
    const val ACTION_TOGGLE_MONITOR = "com.example.widget.ACTION_TOGGLE_MONITOR"

    fun refreshAll(context: Context) {
      val manager = AppWidgetManager.getInstance(context)
      val component = ComponentName(context, DualSpeakerWidgetProvider::class.java)
      val ids = manager.getAppWidgetIds(component)
      ids.forEach { id -> updateSingleWidget(context, manager, id) }
    }

    private fun updateSingleWidget(
      context: Context,
      manager: AppWidgetManager,
      widgetId: Int
    ) {
      val prefs =
        runCatching {
          runBlocking { SpeakerPreferencesRepository(context.applicationContext).preferences.first() }
        }.getOrNull()

      val ctx =
        if (prefs != null) context.createLocalizedContext(prefs.appLanguage) else context
      val enabled = prefs?.autoMonitorEnabled ?: false
      val modeLabel =
        when (prefs?.routingMode ?: RoutingMode.SMART_PROXIMITY) {
          RoutingMode.SMART_PROXIMITY -> ctx.getString(R.string.mode_smart_title)
          RoutingMode.AUTO_SPEAKER -> ctx.getString(R.string.mode_speaker_title)
          RoutingMode.EARPIECE_NORMAL -> ctx.getString(R.string.mode_earpiece_title)
          RoutingMode.MANUAL_STANDBY -> ctx.getString(R.string.mode_standby_title)
        }

      val views = RemoteViews(context.packageName, R.layout.widget_dual_speaker)
      views.setTextViewText(R.id.widget_title, ctx.getString(R.string.app_name))
      views.setTextViewText(R.id.widget_subtitle, modeLabel)
      views.setTextViewText(
        R.id.widget_toggle_button,
        ctx.getString(if (enabled) R.string.widget_toggle_on else R.string.widget_toggle_off)
      )
      views.setInt(
        R.id.widget_toggle_button,
        "setBackgroundResource",
        if (enabled) R.drawable.widget_btn_active else R.drawable.widget_btn_inactive
      )
      views.setTextColor(
        R.id.widget_toggle_button,
        if (enabled) Color.parseColor("#04211A") else Color.parseColor("#E8F1F4")
      )

      val openAppIntent =
        PendingIntent.getActivity(
          context,
          0,
          Intent(context, MainActivity::class.java),
          PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
      views.setOnClickPendingIntent(R.id.widget_text_area, openAppIntent)
      views.setOnClickPendingIntent(R.id.widget_icon, openAppIntent)

      val toggleIntent =
        PendingIntent.getBroadcast(
          context,
          1,
          Intent(context, DualSpeakerWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_MONITOR
          },
          PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
      views.setOnClickPendingIntent(R.id.widget_toggle_button, toggleIntent)

      manager.updateAppWidget(widgetId, views)
    }
  }
}
