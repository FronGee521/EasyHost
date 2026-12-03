package com.easyhost

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract

/** Автообновление страницы: в HTML подмешивается скрипт, который опрашивает сервер. */
object LiveReload {
    const val ENDPOINT = "/__easyhost/reload"

    private const val SCRIPT = "<script>(function(){var v=null;" +
        "function c(){fetch('$ENDPOINT',{cache:'no-store'})" +
        ".then(function(r){return r.text()})" +
        ".then(function(t){if(v===null){v=t}else if(v!==t){location.reload()}})" +
        ".catch(function(){})" +
        ".then(function(){setTimeout(c,1000)})}c()})();</script>"

    private val SCRIPT_BYTES = SCRIPT.toByteArray(Charsets.US_ASCII)

    /** Вставляет скрипт перед последним </body> (или в конец). Работает по байтам, кодировку не трогает. */
    fun inject(html: ByteArray): ByteArray {
        val text = String(html, Charsets.ISO_8859_1)
        val idx = text.lowercase().lastIndexOf("</body>")
        val at = if (idx >= 0) idx else html.size
        return html.copyOfRange(0, at) + SCRIPT_BYTES + html.copyOfRange(at, html.size)
    }
}

/**
 * «Версия» папки проекта: меняется, когда меняется любой файл.
 * Читаем содержимое папок одним запросом на папку (а не по запросу на файл) — так быстро.
 */
class ProjectVersion(private val context: Context, private val rootDocUri: Uri) {
    private var cached = ""
    private var cachedAt = 0L

    @Synchronized
    fun current(): String {
        val now = SystemClock.elapsedRealtime()
        if (cached.isNotEmpty() && now - cachedAt < 700) return cached
        cached = scan()
        cachedAt = now
        return cached
    }

    private fun scan(): String {
        var count = 0
        var acc = 0L
        val queue = ArrayDeque<Pair<String, Int>>()
        queue.add(DocumentsContract.getDocumentId(rootDocUri) to 0)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE
        )
        while (queue.isNotEmpty() && count < MAX_ENTRIES) {
            val (docId, depth) = queue.removeFirst()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(rootDocUri, docId)
            try {
                context.contentResolver.query(children, projection, null, null, null)?.use { c ->
                    while (c.moveToNext() && count < MAX_ENTRIES) {
                        val mime = c.getString(1)
                        count++
                        acc += c.getLong(2) * 31 + c.getLong(3)
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR && depth < MAX_DEPTH) {
                            queue.add(c.getString(0) to depth + 1)
                        }
                    }
                }
            } catch (_: Exception) { }
        }
        return "$count-$acc"
    }

    private companion object {
        const val MAX_ENTRIES = 600
        const val MAX_DEPTH = 6
    }
}
