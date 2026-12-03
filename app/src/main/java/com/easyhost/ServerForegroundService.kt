package com.easyhost

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.format.DateFormat
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import java.io.IOException
import java.util.Date
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * Foreground Service, в котором живут HTTP-серверы (по одному на сайт, у каждого свой порт).
 * Пока сервис работает, Android не выгружает процесс при сворачивании приложения.
 * Управляется интентами: START, STOP_SITE, STOP (все), TOGGLE (виджет/плитка), TIMER (автостоп).
 */
class ServerForegroundService : Service() {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    // Трогаем только из executor (один поток) — отдельная синхронизация не нужна.
    private val servers = LinkedHashMap<String, StaticSiteServer>()
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Службу могли запустить через startForegroundService: startForeground обязателен в течение ~5 с.
        promoteToForeground()

        val i = intent ?: Intent()
        try {
            executor.execute {
                try {
                    when (i.action) {
                        ACTION_START -> handleStart(i)
                        ACTION_STOP_SITE -> i.getStringExtra(EXTRA_PROJECT)?.let { stopSite(it) }
                        ACTION_STOP -> stopAll()
                        ACTION_TOGGLE -> handleToggle()
                        ACTION_TIMER -> setTimer(i.getIntExtra(EXTRA_MINUTES, 0))
                    }
                } catch (e: Exception) {
                    ServerState.error = e.message ?: getString(R.string.notif_start_failed)
                }
                finishIfIdle(startId)
            }
        } catch (_: RejectedExecutionException) { }
        return START_NOT_STICKY
    }

    // ---------- Управление сайтами ----------

    private fun handleStart(i: Intent) {
        val tree = i.getStringExtra(EXTRA_TREE)?.let(Uri::parse)
        val project = i.getStringExtra(EXTRA_PROJECT)
        if (tree == null || project.isNullOrBlank()) {
            ServerState.error = getString(R.string.notif_start_failed)
            return
        }
        startSite(tree, project, i.getIntExtra(EXTRA_PORT, 8080))
    }

    /** Запускает сайт на preferredPort или на первом свободном порту после него. */
    private fun startSite(tree: Uri, project: String, preferredPort: Int) {
        if (servers.containsKey(project)) { publish(); return }

        val used = servers.values.map { it.listeningPort }.toSet()
        var candidate = preferredPort.coerceIn(1024, 65535)
        var lastError: Exception? = null

        for (attempt in 0 until PORT_ATTEMPTS) {
            if (candidate > 65535) break
            if (candidate in used) { candidate++; continue }
            try {
                val server = StaticSiteServer(this, tree, project, candidate)
                // 60 c на чтение — чтобы большие загрузки не обрывались
                server.start(60_000, false)
                servers[project] = server
                acquireWifiLock()
                val settings = AppSettings(this)
                settings.lastSiteUri = tree.toString()
                settings.lastSiteName = project
                publish()
                return
            } catch (e: IOException) {
                lastError = e
                candidate++
            }
        }
        ServerState.error = lastError?.message ?: getString(R.string.notif_start_failed)
    }

    private fun stopSite(project: String) {
        servers.remove(project)?.let { try { it.stop() } catch (_: Exception) { } }
        if (servers.isEmpty()) {
            cancelTimer()
            releaseWifiLock()
            ClientRegistry.clear()
        }
        publish()
    }

    private fun stopAll() {
        servers.values.forEach { try { it.stop() } catch (_: Exception) { } }
        servers.clear()
        cancelTimer()
        releaseWifiLock()
        ClientRegistry.clear()
        publish()
    }

    /** Виджет и плитка: если что-то работает — остановить всё, иначе запустить последний сайт. */
    private fun handleToggle() {
        if (servers.isNotEmpty()) { stopAll(); return }
        val settings = AppSettings(this)
        val uri = settings.lastSiteUri
        val name = settings.lastSiteName
        if (uri == null || name == null) {
            main.post {
                Toast.makeText(applicationContext, R.string.widget_no_project, Toast.LENGTH_LONG).show()
            }
            return
        }
        startSite(Uri.parse(uri), name, settings.basePort)
    }

    private fun finishIfIdle(startId: Int) {
        if (servers.isEmpty()) {
            cancelTimer()
            // Остановка сервиса сама убирает уведомление.
            stopSelfResult(startId)
        }
    }

    // ---------- Автостоп ----------

    private fun timerIntent(): PendingIntent = PendingIntent.getService(
        this, 73,
        Intent(this, ServerForegroundService::class.java).setAction(ACTION_STOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun setTimer(minutes: Int) {
        val alarms = getSystemService(AlarmManager::class.java)
        alarms.cancel(timerIntent())
        if (minutes <= 0 || servers.isEmpty()) {
            ServerState.stopAt = 0L
        } else {
            val at = System.currentTimeMillis() + minutes * 60_000L
            // Неточный будильник: разрешение на точные не нужно, срабатывает и в режиме сна.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, timerIntent())
            ServerState.stopAt = at
        }
        publish()
    }

    private fun cancelTimer() {
        try { getSystemService(AlarmManager::class.java).cancel(timerIntent()) } catch (_: Exception) { }
        ServerState.stopAt = 0L
    }

    // ---------- Состояние, уведомление, виджет ----------

    private fun publish() {
        ServerState.sites = servers.map { (name, server) -> ActiveSite(name, server.listeningPort) }
        // Когда сайтов не осталось, сервис сейчас остановится — не показываем «Запуск…» напоследок.
        if (servers.isNotEmpty()) {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
        }
        ToggleWidgetProvider.refresh(this)
        ToggleTileService.refresh(this)
    }

    private fun promoteToForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val sites = ServerState.sites
        val host = NetUtils.lanIp(this) ?: "127.0.0.1"

        val lines = sites.map { "${it.name} · http://$host:${it.port}" }.toMutableList()
        if (ServerState.stopAt > 0) {
            lines += getString(
                R.string.notif_autostop,
                DateFormat.getTimeFormat(this).format(Date(ServerState.stopAt))
            )
        }
        val text = when {
            sites.isEmpty() -> getString(R.string.notif_starting)
            sites.size == 1 -> lines[0]
            else -> getString(R.string.notif_multi, sites.size)
        }

        val stopPending = PendingIntent.getService(
            this, 71,
            Intent(this, ServerForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPending = PendingIntent.getActivity(
            this, 72, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n").ifEmpty { text }))
            .setContentIntent(openPending)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, getString(R.string.notif_stop), stopPending)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    /** Не даём Wi-Fi засыпать, пока экран выключен, иначе LAN-клиенты теряют соединение. */
    @Suppress("DEPRECATION")
    private fun acquireWifiLock() {
        try {
            if (wifiLock?.isHeld == true) return
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wifi.createWifiLock(mode, "EasyHost:server").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) { }
    }

    private fun releaseWifiLock() {
        try { if (wifiLock?.isHeld == true) wifiLock?.release() } catch (_: Exception) { }
        wifiLock = null
    }

    override fun onDestroy() {
        executor.shutdownNow()
        servers.values.forEach { try { it.stop() } catch (_: Exception) { } }
        servers.clear()
        cancelTimer()
        releaseWifiLock()
        ClientRegistry.clear()
        ServerState.sites = emptyList()
        ToggleWidgetProvider.refresh(this)
        ToggleTileService.refresh(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.easyhost.action.START"
        const val ACTION_STOP_SITE = "com.easyhost.action.STOP_SITE"
        const val ACTION_STOP = "com.easyhost.action.STOP"
        const val ACTION_TOGGLE = "com.easyhost.action.TOGGLE"
        const val ACTION_TIMER = "com.easyhost.action.TIMER"
        const val EXTRA_TREE = "tree_uri"
        const val EXTRA_PROJECT = "project_name"
        const val EXTRA_PORT = "port"
        const val EXTRA_MINUTES = "minutes"
        private const val CHANNEL_ID = "easyhost_server_status"
        private const val NOTIFICATION_ID = 4101
        private const val PORT_ATTEMPTS = 20
    }
}
