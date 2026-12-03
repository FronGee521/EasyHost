package com.easyhost

import androidx.compose.runtime.mutableStateOf
import java.util.concurrent.ConcurrentHashMap

data class ActiveClient(
    val ip: String,
    val userAgent: String,
    val lastPath: String,
    val lastPort: Int,
    val lastSeenAt: Long,
    val requests: Int,
    val blocked: Boolean
)

/**
 * Tracks recent LAN clients and supports a temporary IP-level kick.
 * Entries are process-local and are cleared when all HTTP servers stop.
 */
object ClientRegistry {
    private data class Entry(
        var userAgent: String,
        var lastPath: String,
        var lastPort: Int,
        var lastSeenAt: Long,
        var requests: Int
    )

    private val lock = Any()
    private val entries = LinkedHashMap<String, Entry>()
    private val blockedIps = ConcurrentHashMap.newKeySet<String>()
    private var lastPublishedAt = 0L

    fun record(ip: String, userAgent: String, path: String, port: Int) {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val entry = entries[ip]
            val isNew = entry == null
            if (entry == null) {
                entries[ip] = Entry(userAgent.take(160), path.take(180), port, now, 1)
            } else {
                entry.userAgent = userAgent.take(160)
                entry.lastPath = path.take(180)
                entry.lastPort = port
                entry.lastSeenAt = now
                entry.requests++
            }
            pruneLocked(now)
            while (entries.size > 100) {
                val oldest = entries.entries.firstOrNull { !blockedIps.contains(it.key) } ?: break
                entries.remove(oldest.key)
            }
            if (isNew || now - lastPublishedAt >= 1500L) publishLocked(now)
        }
    }

    fun isBlocked(ip: String): Boolean = blockedIps.contains(ip)

    fun kick(ip: String) {
        blockedIps.add(ip)
        synchronized(lock) { publishLocked(System.currentTimeMillis()) }
    }

    fun unblock(ip: String) {
        blockedIps.remove(ip)
        synchronized(lock) { publishLocked(System.currentTimeMillis()) }
    }

    fun refresh() {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            pruneLocked(now)
            publishLocked(now)
        }
    }

    /** A kick lasts until manually undone or all servers are stopped. */
    fun clear() {
        synchronized(lock) {
            entries.clear()
            blockedIps.clear()
            lastPublishedAt = 0L
            ServerState.clients = emptyList()
        }
    }

    private fun pruneLocked(now: Long) {
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (now - item.value.lastSeenAt > 30 * 60_000L && !blockedIps.contains(item.key)) {
                iterator.remove()
            }
        }
    }

    private fun publishLocked(now: Long) {
        lastPublishedAt = now
        ServerState.clients = entries.map { (ip, e) ->
            ActiveClient(
                ip = ip,
                userAgent = e.userAgent,
                lastPath = e.lastPath,
                lastPort = e.lastPort,
                lastSeenAt = e.lastSeenAt,
                requests = e.requests,
                blocked = blockedIps.contains(ip)
            )
        }.sortedWith(compareByDescending<ActiveClient> { it.blocked }.thenByDescending { it.lastSeenAt })
    }
}
