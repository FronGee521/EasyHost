package com.easyhost

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import java.util.Date

private val Bg = Color(0xFF101114)
private val Panel = Color(0xFF1A1C21)
private val Muted = Color(0xFF9297A2)
private val Accent = Color(0xFF9BE37A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 4102)
        }
        setContent { EasyHostApp() }
    }
}

data class Site(val name: String, val uri: Uri, val hasIndex: Boolean, val hasPhp: Boolean)

@Composable
fun EasyHostApp() {
    val context = LocalContext.current
    val settings = remember { AppSettings(context) }

    var rootUri by remember { mutableStateOf(settings.rootUri) }
    var sites by remember { mutableStateOf(listOf<Site>()) }
    var portText by remember { mutableStateOf(settings.portText) }
    var liveReload by remember { mutableStateOf(settings.liveReload) }
    var hasPassword by remember { mutableStateOf(settings.hasPassword) }
    var passwordInput by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var qr by remember { mutableStateOf<Pair<String, String>?>(null) } // имя сайта → адрес

    // Состояние серверов приходит из сервиса.
    val active = ServerState.sites
    val clients = ServerState.clients
    val stopAt = ServerState.stopAt

    LaunchedEffect(showSettings) {
        while (showSettings) {
            ClientRegistry.refresh()
            delay(3000)
        }
    }
    val running = active.isNotEmpty()
    val activeByName = active.associateBy { it.name }

    fun scan(uri: Uri) {
        val root = DocumentFile.fromTreeUri(context, uri)
        sites = root?.listFiles()?.filter { it.isDirectory }?.map { dir ->
            val children = dir.listFiles()
            Site(
                name = dir.name ?: context.getString(R.string.untitled),
                uri = dir.uri,
                hasIndex = children.any { it.name.equals("index.html", true) },
                hasPhp = children.any { it.name.equals("index.php", true) }
            )
        }?.sortedBy { it.name.lowercase() } ?: emptyList()
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            rootUri = uri
            settings.rootUri = uri
            scan(uri)
            message = context.getString(R.string.status_folder_connected)
        }
    }

    LaunchedEffect(rootUri) { rootUri?.let { scan(it) } }

    // Ошибка запуска от сервиса.
    LaunchedEffect(ServerState.error) {
        ServerState.error?.let {
            message = context.getString(R.string.status_start_error, it)
            ServerState.error = null
        }
    }
    // Сообщение «остановлен», когда последний сайт выключился (в т.ч. из уведомления, виджета, таймером).
    var wasRunning by remember { mutableStateOf(running) }
    LaunchedEffect(running) {
        if (wasRunning && !running) message = context.getString(R.string.status_stopped)
        wasRunning = running
    }

    // ---------- Действия ----------

    fun lanUrl(port: Int): String? = NetUtils.lanIp(context)?.let { "http://$it:$port" }

    fun startSite(site: Site) {
        val port = portText.toIntOrNull()
        if (port == null || port !in 1024..65535) {
            message = context.getString(R.string.status_port_range)
            return
        }
        message = null
        val intent = Intent(context, ServerForegroundService::class.java)
            .setAction(ServerForegroundService.ACTION_START)
            .putExtra(ServerForegroundService.EXTRA_TREE, site.uri.toString())
            .putExtra(ServerForegroundService.EXTRA_PROJECT, site.name)
            .putExtra(ServerForegroundService.EXTRA_PORT, port)
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopSite(name: String) {
        context.startService(
            Intent(context, ServerForegroundService::class.java)
                .setAction(ServerForegroundService.ACTION_STOP_SITE)
                .putExtra(ServerForegroundService.EXTRA_PROJECT, name)
        )
    }

    fun stopAll() {
        context.startService(
            Intent(context, ServerForegroundService::class.java)
                .setAction(ServerForegroundService.ACTION_STOP)
        )
    }

    fun setTimer(minutes: Int) {
        context.startService(
            Intent(context, ServerForegroundService::class.java)
                .setAction(ServerForegroundService.ACTION_TIMER)
                .putExtra(ServerForegroundService.EXTRA_MINUTES, minutes)
        )
    }

    fun openInBrowser(port: Int) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://127.0.0.1:$port")))
        } catch (_: Exception) {
            message = context.getString(R.string.status_browser_error)
        }
    }

    fun copyLan(port: Int) {
        val url = lanUrl(port)
        if (url == null) {
            message = context.getString(R.string.status_no_wifi_ip)
            return
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.clip_label), url))
        Toast.makeText(context, R.string.link_copied, Toast.LENGTH_SHORT).show()
    }

    fun shareLink(port: Int) {
        val url = lanUrl(port) ?: "http://127.0.0.1:$port"
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, url)
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_title)))
    }

    fun showQr(name: String, port: Int) {
        val url = lanUrl(port)
        if (url == null) message = context.getString(R.string.status_no_wifi_ip)
        else qr = name to url
    }

    // ---------- Интерфейс ----------

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onBackground = Color.White, onSurface = Color.White,
        onSurfaceVariant = Muted
    )) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
                // Заголовок
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.app_name), fontSize = 29.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            stringResource(R.string.tagline),
                            color = Muted, fontSize = 10.sp, letterSpacing = 2.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings), tint = Muted)
                    }
                }
                Spacer(Modifier.height(18.dp))

                // Общая карточка состояния
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(9.dp).background(if (running) Accent else Muted, RoundedCornerShape(50)))
                            Spacer(Modifier.width(9.dp))
                            Text(
                                stringResource(if (running) R.string.server_running_caps else R.string.server_stopped_caps),
                                color = if (running) Accent else Muted,
                                fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (running) stringResource(R.string.sites_running, active.size)
                            else stringResource(R.string.ready_to_start),
                            fontSize = 21.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        val timeText = if (stopAt > 0) {
                            stringResource(R.string.timer_active, DateFormat.getTimeFormat(context).format(Date(stopAt)))
                        } else null
                        val line = message ?: timeText ?: if (rootUri == null) stringResource(R.string.status_pick_folder) else null
                        if (line != null) {
                            Text(line, color = Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (running) {
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { stopAll() },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.Stop, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.btn_stop_all), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { showTimer = true },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.Timer, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.btn_timer), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))

                // Список проектов
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.my_projects), color = Muted, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp,
                        modifier = Modifier.weight(1f), maxLines = 1
                    )
                    TextButton(onClick = { rootUri?.let { scan(it) } }) {
                        Text(stringResource(R.string.refresh), color = Accent, maxLines = 1)
                    }
                }

                if (rootUri == null) {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Folder, null, tint = Accent, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.connect_folder_title), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                stringResource(R.string.connect_folder_hint),
                                color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { folderPicker.launch(null) }) {
                                Text(stringResource(R.string.choose_folder), maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                } else if (sites.isEmpty()) {
                    Text(
                        stringResource(R.string.no_projects),
                        color = Muted, fontSize = 13.sp,
                        maxLines = 3, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.weight(1f))
                } else {
                    val noIndex = stringResource(R.string.no_index)
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        items(sites, key = { it.name }) { site ->
                            val act = activeByName[site.name]
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = if (act != null) Color(0xFF252B25) else Panel),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Folder, null, tint = if (act != null) Accent else Muted)
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                site.name, fontWeight = FontWeight.SemiBold,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                buildString {
                                                    if (site.hasIndex) append("HTML")
                                                    if (site.hasIndex && site.hasPhp) append("  ·  ")
                                                    if (site.hasPhp) append("PHP")
                                                    if (!site.hasIndex && !site.hasPhp) append(noIndex)
                                                },
                                                color = Muted, fontSize = 11.sp,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        if (act == null) {
                                            Button(
                                                onClick = { startSite(site) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                                                modifier = Modifier.height(40.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp)
                                            ) {
                                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(stringResource(R.string.btn_start), maxLines = 1)
                                            }
                                        } else {
                                            OutlinedButton(
                                                onClick = { stopSite(site.name) },
                                                modifier = Modifier.height(40.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp)
                                            ) {
                                                Icon(Icons.Rounded.Stop, null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(stringResource(R.string.btn_stop), maxLines = 1)
                                            }
                                        }
                                    }
                                    if (act != null) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            "http://127.0.0.1:${act.port}",
                                            color = Accent, fontSize = 13.sp,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            lanUrl(act.port) ?: stringResource(R.string.lan_unavailable),
                                            color = Muted, fontSize = 12.sp,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(onClick = { openInBrowser(act.port) }) {
                                                Icon(Icons.Rounded.Language, stringResource(R.string.cd_open), tint = Muted)
                                            }
                                            IconButton(onClick = { copyLan(act.port) }) {
                                                Icon(Icons.Rounded.ContentCopy, stringResource(R.string.cd_copy), tint = Muted)
                                            }
                                            IconButton(onClick = { shareLink(act.port) }) {
                                                Icon(Icons.Rounded.Share, stringResource(R.string.cd_share), tint = Muted)
                                            }
                                            IconButton(onClick = { showQr(site.name, act.port) }) {
                                                Icon(Icons.Rounded.QrCode2, stringResource(R.string.cd_qr), tint = Muted)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Language, null, tint = Muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.footer),
                        color = Muted, fontSize = 10.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // ---------- Диалоги ----------

        qr?.let { (name, url) ->
            AlertDialog(
                onDismissRequest = { qr = null },
                containerColor = Panel,
                title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        QrCode(url)
                        Spacer(Modifier.height(10.dp))
                        Text(url, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                },
                confirmButton = { TextButton(onClick = { qr = null }) { Text(stringResource(R.string.close)) } }
            )
        }

        if (showTimer) {
            AlertDialog(
                onDismissRequest = { showTimer = false },
                containerColor = Panel,
                title = { Text(stringResource(R.string.timer_title)) },
                text = {
                    Column {
                        listOf(15, 30, 60, 120, 240).forEach { m ->
                            TextButton(onClick = { setTimer(m); showTimer = false }) {
                                Text(
                                    if (m < 60) stringResource(R.string.timer_min, m)
                                    else stringResource(R.string.timer_hour, m / 60)
                                )
                            }
                        }
                        if (stopAt > 0) {
                            TextButton(onClick = { setTimer(0); showTimer = false }) {
                                Text(stringResource(R.string.timer_off), color = Muted)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showTimer = false }) { Text(stringResource(R.string.close)) } }
            )
        }

        if (showSettings) {
            Dialog(
                onDismissRequest = { showSettings = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Bg
                ) {
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.settings_title),
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    stringResource(R.string.settings_subtitle),
                                    color = Muted,
                                    fontSize = 12.sp
                                )
                            }
                            TextButton(onClick = { showSettings = false }) {
                                Text(stringResource(R.string.done), color = Accent)
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                SettingsSectionCard(
                                    title = stringResource(R.string.settings_server_section),
                                    subtitle = stringResource(R.string.settings_server_description)
                                ) {
                                    Text(stringResource(R.string.port_label), color = Muted, fontSize = 12.sp)
                                    OutlinedTextField(
                                        value = portText,
                                        onValueChange = {
                                            portText = it.filter(Char::isDigit).take(5)
                                            settings.portText = portText
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        label = { Text(stringResource(R.string.port_label)) }
                                    )
                                    Text(
                                        stringResource(R.string.port_range_hint),
                                        color = Muted,
                                        fontSize = 11.sp
                                    )
                                    HorizontalDivider(color = Color(0xFF30333A))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(stringResource(R.string.live_reload_title), fontWeight = FontWeight.Medium)
                                            Text(stringResource(R.string.live_reload_hint), color = Muted, fontSize = 11.sp)
                                        }
                                        Switch(
                                            checked = liveReload,
                                            onCheckedChange = { liveReload = it; settings.liveReload = it }
                                        )
                                    }
                                }
                            }

                            item {
                                SettingsSectionCard(
                                    title = stringResource(R.string.settings_security_section),
                                    subtitle = stringResource(R.string.settings_security_description)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(stringResource(R.string.password_title), fontWeight = FontWeight.Medium)
                                            Text(
                                                stringResource(if (hasPassword) R.string.password_set else R.string.password_hint),
                                                color = if (hasPassword) Accent else Muted,
                                                fontSize = 11.sp
                                            )
                                        }
                                        Text(
                                            if (hasPassword) "ON" else "OFF",
                                            color = if (hasPassword) Accent else Muted,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedTextField(
                                        value = passwordInput,
                                        onValueChange = { passwordInput = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text(stringResource(R.string.password_field)) },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (passwordInput.length < 4) {
                                                    Toast.makeText(context, R.string.password_too_short, Toast.LENGTH_SHORT).show()
                                                } else {
                                                    settings.setPassword(passwordInput)
                                                    hasPassword = true
                                                    passwordInput = ""
                                                    Toast.makeText(context, R.string.password_saved, Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)
                                        ) { Text(stringResource(R.string.password_save)) }
                                        if (hasPassword) {
                                            OutlinedButton(onClick = {
                                                settings.setPassword(null)
                                                hasPassword = false
                                                passwordInput = ""
                                                Toast.makeText(context, R.string.password_removed, Toast.LENGTH_SHORT).show()
                                            }) { Text(stringResource(R.string.password_remove)) }
                                        }
                                    }
                                    Text(
                                        stringResource(R.string.password_warning),
                                        color = Muted,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            item {
                                SettingsSectionCard(
                                    title = stringResource(R.string.clients_title),
                                    subtitle = stringResource(R.string.clients_description)
                                ) {
                                    val recent = clients.filter {
                                        System.currentTimeMillis() - it.lastSeenAt <= 30 * 60_000L || it.blocked
                                    }
                                    val activeCount = recent.count {
                                        !it.blocked && System.currentTimeMillis() - it.lastSeenAt <= 2 * 60_000L
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                stringResource(R.string.clients_active_count, activeCount),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                stringResource(R.string.clients_kick_hint),
                                                color = Muted,
                                                fontSize = 11.sp
                                            )
                                        }
                                        TextButton(onClick = { ClientRegistry.refresh() }) {
                                            Text(stringResource(R.string.refresh), color = Accent)
                                        }
                                    }
                                    if (recent.isEmpty()) {
                                        Text(
                                            stringResource(R.string.clients_empty),
                                            color = Muted,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        )
                                    } else {
                                        recent.forEach { client ->
                                            HorizontalDivider(color = Color(0xFF30333A))
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(client.ip, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(
                                                            if (client.blocked) stringResource(R.string.client_blocked)
                                                            else if (System.currentTimeMillis() - client.lastSeenAt <= 2 * 60_000L)
                                                                stringResource(R.string.client_active)
                                                            else stringResource(R.string.client_recent),
                                                            color = if (client.blocked) Color(0xFFFF8A80) else Accent,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    Text(
                                                        client.userAgent.ifBlank { stringResource(R.string.client_unknown) },
                                                        color = Muted,
                                                        fontSize = 10.sp,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "${client.lastPath} · :${client.lastPort} · ${client.requests} ${stringResource(R.string.client_requests)}",
                                                        color = Muted,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        stringResource(
                                                            R.string.client_last_seen,
                                                            DateFormat.getTimeFormat(context).format(Date(client.lastSeenAt))
                                                        ),
                                                        color = Muted,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                if (client.blocked) {
                                                    TextButton(onClick = { ClientRegistry.unblock(client.ip) }) {
                                                        Text(stringResource(R.string.client_unblock), color = Accent)
                                                    }
                                                } else {
                                                    TextButton(onClick = { ClientRegistry.kick(client.ip) }) {
                                                        Text(stringResource(R.string.client_kick), color = Color(0xFFFF8A80))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Text(
                                    stringResource(R.string.settings_footer),
                                    color = Muted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 11.sp)
            content()
        }
    }
}
