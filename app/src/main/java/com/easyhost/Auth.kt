package com.easyhost

import android.util.Base64
import fi.iki.elonen.NanoHTTPD
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap

/**
 * Пароль для доступа из сети (HTTP Basic). С самого телефона пароль не спрашивается.
 * Защита рассчитана на домашнюю сеть: без HTTPS пароль идёт открытым текстом.
 */
object Auth {
    // Уже проверенные заголовки Authorization → хеш пароля, под которым они проверены.
    // Нужен, чтобы не гонять медленный PBKDF2 на каждый запрос за картинкой или скриптом.
    private val verified = ConcurrentHashMap<String, String>()

    fun isAuthorized(session: NanoHTTPD.IHTTPSession, settings: AppSettings): Boolean {
        // Local browser on the phone remains usable without a password. Remote clients
        // must always authenticate: an unset password is not an open-network mode.
        if (isLocal(session.remoteIpAddress)) return true
        val currentHash = settings.passwordHash ?: return false

        val header = session.headers["authorization"] ?: return false
        if (verified[header] == currentHash) return true
        if (!header.startsWith("Basic ", ignoreCase = true)) return false

        val decoded = try {
            String(Base64.decode(header.substring(6).trim(), Base64.DEFAULT), Charsets.UTF_8)
        } catch (_: Exception) {
            return false
        }
        val ok = settings.checkPassword(decoded.substringAfter(':', ""))
        if (ok) {
            if (verified.size > 64) verified.clear()
            verified[header] = currentHash
        } else {
            // Небольшая пауза затрудняет подбор пароля.
            try { Thread.sleep(500) } catch (_: InterruptedException) { }
        }
        return ok
    }

    /** Запрос с самого телефона: loopback или один из собственных адресов устройства. */
    private fun isLocal(ip: String?): Boolean {
        if (ip == null) return false
        val addr = try {
            InetAddress.getByName(ip.substringBefore('%'))
        } catch (_: Exception) {
            return false
        }
        if (addr.isLoopbackAddress) return true
        return try {
            NetworkInterface.getNetworkInterfaces().toList()
                .any { nif -> nif.inetAddresses.toList().any { it == addr } }
        } catch (_: Exception) { false }
    }
}
