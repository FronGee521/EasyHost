package com.easyhost

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat

/** Плитка в шторке быстрых настроек: запуск последнего сайта / остановка всех. */
class ToggleTileService : TileService() {

    override fun onStartListening() {
        updateTile()
    }

    override fun onClick() {
        val intent = Intent(this, ServerForegroundService::class.java)
            .setAction(ServerForegroundService.ACTION_TOGGLE)
        try {
            if (ServerState.sites.isEmpty()) ContextCompat.startForegroundService(this, intent)
            else startService(intent)
        } catch (_: IllegalStateException) {
            // Система не разрешила запуск сервиса из фона — открываем приложение.
            openApp()
        }
        updateTile()
    }

    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this, 75, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        } else {
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val sites = ServerState.sites
        tile.state = if (sites.isEmpty()) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = if (sites.isEmpty()) getString(R.string.tile_off)
            else getString(R.string.widget_running, sites.size)
        }
        tile.updateTile()
    }

    companion object {
        fun refresh(context: Context) {
            try {
                TileService.requestListeningState(context, ComponentName(context, ToggleTileService::class.java))
            } catch (_: Exception) { }
        }
    }
}
