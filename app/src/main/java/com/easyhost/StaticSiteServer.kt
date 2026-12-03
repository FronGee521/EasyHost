package com.easyhost

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import fi.iki.elonen.NanoHTTPD
import java.io.ByteArrayInputStream
import java.net.URLDecoder
import java.text.Normalizer

/**
 * Статический сервер + API EasyDrop (/api/...).
 * Один экземпляр = один сайт на своём порту.
 * PHP не исполняется (501).
 */
class StaticSiteServer(
    private val context: Context,
    private val treeUri: Uri,
    private val projectName: String,
    port: Int
) : NanoHTTPD("0.0.0.0", port) {

    companion object {
        private const val TAG = "StaticSiteServer"
        private const val MAX_INJECT_BYTES = 4L * 1024 * 1024
    }

    private val settings by lazy { AppSettings(context) }
    private val api by lazy { EasyDropApi(context) }
    private val projectVersion by lazy { resolveProjectRoot()?.let { ProjectVersion(context, it.uri) } }

    @Volatile private var cachedRoot: DocumentFile? = null

    /** HTML-страница ошибки (для 401, 403, 404, 501 и т.д.). */
    private fun page(ru: Boolean, status: Response.Status, msg: Msg): Response =
        newFixedLengthResponse(
            status, "text/html; charset=utf-8",
            ErrorPage.html(ru, status.requestStatus, msg.text(ru))
        ).also { it.addHeader("Cache-Control", "no-store") }

    /** 404: сначала пробуем 404.html из папки сайта, иначе встроенная страница. */
    private fun notFound(session: IHTTPSession, msg: Msg = Msg.NOT_FOUND): Response {
        val custom = resolveProjectRoot()?.findFile("404.html")
        if (custom != null && custom.isFile) {
            try {
                val stream = context.contentResolver.openInputStream(custom.uri)
                if (stream != null) {
                    return newChunkedResponse(Response.Status.NOT_FOUND, "text/html; charset=utf-8", stream)
                }
            } catch (e: Exception) {
                Log.w(TAG, "404.html is unreadable", e)
            }
        }
        return page(session.prefersRussian(), Response.Status.NOT_FOUND, msg)
    }

    override fun serve(session: IHTTPSession): Response {
        val ru = session.prefersRussian()
        val clientIp = session.remoteIpAddress
        if (!Auth.isLocal(clientIp)) {
            ClientRegistry.record(
                ip = clientIp,
                userAgent = session.headers["user-agent"] ?: "Unknown browser",
                path = session.uri.substringBefore('?'),
                port = listeningPort
            )
            if (ClientRegistry.isBlocked(clientIp)) {
                return page(ru, Response.Status.FORBIDDEN, Msg.CLIENT_BLOCKED)
            }
        }

        if (!Auth.isAuthorized(session, settings)) {
            return page(ru, Response.Status.UNAUTHORIZED, Msg.UNAUTHORIZED).also {
                it.addHeader("WWW-Authenticate", "Basic realm=\"Easy Host\", charset=\"UTF-8\"")
            }
        }

        if (session.uri == LiveReload.ENDPOINT) {
            return newFixedLengthResponse(
                Response.Status.OK, MIME_PLAINTEXT, projectVersion?.current() ?: ""
            ).also { it.addHeader("Cache-Control", "no-store") }
        }

        // API передачи файлов
        if (session.uri.startsWith("/api/")) return api.handle(session)

        // Статика: каждый сегмент пути декодируем отдельно и отсекаем traversal.
        val raw = session.uri.substringBefore('?').removePrefix("/")
        val decoded = try {
            URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8")
        } catch (_: Exception) {
            return page(ru, Response.Status.BAD_REQUEST, Msg.BAD_URL)
        }
        val safe = decoded.split('/').filter { it.isNotBlank() }
        if (safe.any { it == "." || it == ".." || it.contains('\\') || it.contains('\u0000') }) {
            return page(ru, Response.Status.FORBIDDEN, Msg.FORBIDDEN)
        }

        var current = resolveProjectRoot()
            ?: return page(ru, Response.Status.NOT_FOUND, Msg.PROJECT_NOT_FOUND)

        for (part in safe) {
            current = current.findFile(part)
                ?: current.listFiles().firstOrNull { it.name.equals(part, ignoreCase = true) }
                ?: return notFound(session)
        }

        if (current.isDirectory) {
            current = current.findFile("index.html")
                ?: current.findFile("index.htm")
                ?: return notFound(session, Msg.NO_INDEX)
        }
        if (!current.isFile) return notFound(session)
        if (current.name?.endsWith(".php", true) == true) {
            return page(ru, Response.Status.NOT_IMPLEMENTED, Msg.PHP_UNSUPPORTED)
        }

        val mime = mimeFor(current.name)

        if (settings.liveReload && mime.startsWith("text/html")) {
            injectedHtml(current, mime)?.let { return it }
        }

        val stream = try {
            context.contentResolver.openInputStream(current.uri)
        } catch (e: Exception) {
            Log.w(TAG, "openInputStream failed for ${current.uri}", e)
            null
        } ?: return page(ru, Response.Status.NOT_FOUND, Msg.CANNOT_READ)

        val response = newChunkedResponse(Response.Status.OK, mime, stream)
        response.addHeader("X-Content-Type-Options", "nosniff")
        response.addHeader("Cache-Control", "no-cache")
        return response
    }

    /** HTML со скриптом автообновления. Если файл большой или не читается — вернём null и отдадим как есть. */
    private fun injectedHtml(file: DocumentFile, mime: String): Response? {
        val size = file.length()
        if (size <= 0 || size > MAX_INJECT_BYTES) return null
        val bytes = try {
            context.contentResolver.openInputStream(file.uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            Log.w(TAG, "Cannot read HTML for live reload", e)
            null
        } ?: return null
        val out = LiveReload.inject(bytes)
        return newFixedLengthResponse(
            Response.Status.OK, mime, ByteArrayInputStream(out), out.size.toLong()
        ).also {
            it.addHeader("X-Content-Type-Options", "nosniff")
            it.addHeader("Cache-Control", "no-store")
        }
    }

    private fun resolveProjectRoot(): DocumentFile? {
        cachedRoot?.let { return it }
        ensurePersistablePermission()

        val root = DocumentFile.fromTreeUri(context, treeUri)
        if (root == null) {
            Log.w(TAG, "fromTreeUri returned null for $treeUri")
            return null
        }

        val wanted = normalize(projectName)

        // Выбрана сама папка проекта или имя пустое.
        val resolved = if (wanted.isEmpty() || normalize(root.name ?: "").equals(wanted, ignoreCase = true)) {
            root
        } else {
            root.findFile(projectName)
                // Fallback для SAF-провайдеров с кривым findFile.
                ?: root.listFiles().firstOrNull {
                    it.isDirectory && normalize(it.name ?: "").equals(wanted, ignoreCase = true)
                }
        }
        cachedRoot = resolved
        return resolved
    }

    private fun ensurePersistablePermission() {
        try {
            context.contentResolver.takePersistableUriPermission(
                treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
        } catch (e: Exception) {
            Log.d(TAG, "takePersistableUriPermission failed: ${e.message}")
        }
    }

    private fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFC).trim()

    private fun mimeFor(name: String?): String =
        when (name?.substringAfterLast('.', "")?.lowercase()) {
            "html", "htm" -> "text/html; charset=utf-8"
            "css" -> "text/css; charset=utf-8"
            "js", "mjs" -> "application/javascript; charset=utf-8"
            "json", "map" -> "application/json; charset=utf-8"
            "xml" -> "application/xml; charset=utf-8"
            "txt" -> "text/plain; charset=utf-8"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "ico" -> "image/x-icon"
            "woff" -> "font/woff"
            "woff2" -> "font/woff2"
            "ttf" -> "font/ttf"
            "otf" -> "font/otf"
            "eot" -> "application/vnd.ms-fontobject"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "wasm" -> "application/wasm"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
}
