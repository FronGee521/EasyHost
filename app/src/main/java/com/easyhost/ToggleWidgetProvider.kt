package com.easyhost

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Виджет рабочего стола: одна кнопка запускает последний сайт или останавливает всё. */
class ToggleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = build(context)
        appWidgetIds.forEach { manager.updateAppWidget(it, views) }
    }

    companion object {
        fun refresh(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, ToggleWidgetProvider::class.java))
                if (ids.isEmpty()) return
                val views = build(context)
                ids.forEach { manager.updateAppWidget(it, views) }
            } catch (_: Exception) { }
        }

        private fun build(context: Context): RemoteViews {
            val sites = ServerState.sites
            val running = sites.isNotEmpty()
            val views = RemoteViews(context.packageName, R.layout.widget_toggle)

            views.setTextViewText(
                R.id.widget_action,
                context.getString(if (running) R.string.btn_stop else R.string.btn_start)
            )
            views.setTextViewText(
                R.id.widget_status,
                if (running) context.getString(R.string.widget_running, sites.size)
                else AppSettings(context).lastSiteName ?: context.getString(R.string.widget_no_project)
            )
            views.setImageViewResource(
                R.id.widget_icon,
                if (running) R.drawable.ic_stop else R.drawable.ic_play
            )

            val toggle = PendingIntent.getForegroundService(
                context, 74,
                Intent(context, ServerForegroundService::class.java)
                    .setAction(ServerForegroundService.ACTION_TOGGLE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, toggle)
            return views
        }
    }
}
