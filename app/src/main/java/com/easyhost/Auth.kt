package com.easyhost

import android.util.Base64
import fi.iki.elonen.NanoHTTPD
import java.net.InetAddress
import java.net.NetworkInterface
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/** Password gate for LAN clients. Local requests from the hosting phone remain trusted. */
object Auth {
    private const val COOKIE = "easyhost_session"
    private const val SESSION_TTL_MS = 12L * 60 * 60 * 1000
    private const val LOGIN_PATH = "/__easyhost/login"
    private const val LOGOUT_PATH = "/__easyhost/logout"
    private val random = SecureRandom()
    private val sessions = ConcurrentHashMap<String, Long>()
    private data class Attempts(var count: Int, var blockedUntil: Long)
    private val attempts = ConcurrentHashMap<String, Attempts>()

    /** Handles built-in login/logout endpoints. Return null for normal site requests. */
    fun handle(session: NanoHTTPD.IHTTPSession, settings: AppSettings): NanoHTTPD.Response? {
        if (session.uri == LOGIN_PATH && session.method == NanoHTTPD.Method.POST) {
            val ip = session.remoteIpAddress ?: "unknown"
            val now = System.currentTimeMillis()
            val state = attempts[ip]
            if (state != null && state.blockedUntil > now) {
                return loginResponse(session, "Слишком много попыток. Подожди минуту.", NanoHTTPD.Response.Status.FORBIDDEN)
            }
            val files = HashMap<String, String>()
            try { session.parseBody(files) } catch (_: Exception) {
                return loginResponse(session, "Не удалось прочитать форму. Попробуй ещё раз.")
            }
            val password = session.parameters["password"]?.firstOrNull().orEmpty()
            if (password.isNotEmpty() && settings.checkPassword(password)) {
                attempts.remove(ip)
                val token = newToken()
                sessions[token] = now + SESSION_TTL_MS
                return NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.REDIRECT, "text/plain", "Вход выполнен").also {
                    it.addHeader("Set-Cookie", "$COOKIE=$token; Path=/; HttpOnly; SameSite=Lax; Max-Age=${SESSION_TTL_MS / 1000}")
                    it.addHeader("Location", "/")
                    it.addHeader("Cache-Control", "no-store")
                }
            }
            val next = (attempts[ip] ?: Attempts(0, 0)).apply { count++ }
            if (next.count >= 5) { next.count = 0; next.blockedUntil = now + 60_000 }
            attempts[ip] = next
            try { Thread.sleep(350) } catch (_: InterruptedException) { }
            return loginResponse(session, "Неверный пароль. Проверь ввод и попробуй снова.")
        }
        if (session.uri == LOGOUT_PATH) {
            cookie(session)?.let { sessions.remove(it) }
            return NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.REDIRECT, "text/plain", "Выход выполнен").also {
                it.addHeader("Set-Cookie", "$COOKIE=; Path=/; HttpOnly; SameSite=Lax; Max-Age=0")
                it.addHeader("Location", "/")
                it.addHeader("Cache-Control", "no-store")
            }
        }
        return null
    }

    fun isAuthorized(session: NanoHTTPD.IHTTPSession, settings: AppSettings): Boolean {
        if (!settings.hasPassword) return true
        if (isLocal(session.remoteIpAddress)) return true
        val token = cookie(session) ?: return false
        val expires = sessions[token] ?: return false
        if (expires <= System.currentTimeMillis()) { sessions.remove(token); return false }
        return true
    }

    private fun cookie(session: NanoHTTPD.IHTTPSession): String? = session.headers["cookie"]
        ?.split(';')?.map { it.trim() }?.firstOrNull { it.startsWith("$COOKIE=") }
        ?.substringAfter('=')?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{32,64}")) }

    private fun newToken(): String = Base64.encodeToString(ByteArray(32).also { random.nextBytes(it) }, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    fun unauthorizedPage(session: NanoHTTPD.IHTTPSession): NanoHTTPD.Response = loginResponse(session)

    private fun loginResponse(session: NanoHTTPD.IHTTPSession, error: String? = null, status: NanoHTTPD.Response.Status = NanoHTTPD.Response.Status.UNAUTHORIZED): NanoHTTPD.Response {
        val ru = session.headers["accept-language"]?.contains("ru", true) != false
        val subtitle = if (ru) "Введите пароль, чтобы открыть сайт" else "Enter your password to access this site"
        val label = if (ru) "Пароль доступа" else "Access password"
        val button = if (ru) "Войти" else "Sign in"
        val hint = if (ru) "Локальный сервер · EasyHost" else "Local server · EasyHost"
        val errorHtml = error?.let { "<div class=error>${escape(it)}</div>" }.orEmpty()
        val html = """<!doctype html><html lang="${if (ru) "ru" else "en"}"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="theme-color" content="#10151d"><title>EasyHost · Login</title><style>
            *{box-sizing:border-box}body{margin:0;min-height:100vh;display:grid;place-items:center;padding:22px;background:radial-gradient(ellipse at 50% 0,#263c2b 0,transparent 55%),#0d1118;color:#f2f5f8;font:15px system-ui,-apple-system,sans-serif}.card{width:min(100%,390px);padding:32px;border:1px solid #2c3743;border-radius:24px;background:linear-gradient(145deg,#19212b,#131922);box-shadow:0 24px 80px #0008}.logo{width:48px;height:48px;border-radius:15px;background:#b8f477;color:#172012;display:grid;place-items:center;font-weight:900;font-size:17px;letter-spacing:-1px}.brand{margin:19px 0 0;font-size:27px;font-weight:800;letter-spacing:-1.3px}.brand span{color:#b8f477}.sub{color:#9ba8b7;font-size:13px;line-height:1.6;margin:8px 0 26px}.label{display:block;color:#cbd5df;font-size:12px;font-weight:700;margin-bottom:8px}input{width:100%;padding:14px 15px;border:1px solid #354354;border-radius:12px;background:#0d131b;color:#fff;font-size:16px;outline:none}input:focus{border-color:#b8f477;box-shadow:0 0 0 3px #b8f47720}button{width:100%;margin-top:14px;padding:14px;border:0;border-radius:12px;background:#b8f477;color:#172012;font-size:14px;font-weight:800;cursor:pointer}button:active{transform:scale(.99)}.error{margin:0 0 14px;padding:11px 12px;border:1px solid #a64b4b;background:#48252555;border-radius:10px;color:#ffaaaa;font-size:12px}.foot{margin-top:24px;color:#687789;font-size:10px;letter-spacing:1.3px;text-align:center;text-transform:uppercase}</style></head><body><main class="card"><div class="logo">EH</div><div class="brand">Easy<span>Host</span></div><p class="sub">$subtitle</p>$errorHtml<form method="post" action="$LOGIN_PATH"><label class="label" for="password">$label</label><input id="password" name="password" type="password" autocomplete="current-password" required autofocus><button type="submit">$button&nbsp; →</button></form><div class="foot">$hint</div></main></body></html>"""
        return NanoHTTPD.newFixedLengthResponse(status, "text/html; charset=utf-8", html).also {
            it.addHeader("Cache-Control", "no-store")
            it.addHeader("X-Content-Type-Options", "nosniff")
        }
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")

    /** Requests originating on the hosting phone: loopback or one of its own interface addresses. */
    private fun isLocal(ip: String?): Boolean {
        if (ip == null) return false
        val addr = try { InetAddress.getByName(ip.substringBefore('%')) } catch (_: Exception) { return false }
        if (addr.isLoopbackAddress) return true
        return try { NetworkInterface.getNetworkInterfaces().toList().any { nif -> nif.inetAddresses.toList().any { it == addr } } } catch (_: Exception) { false }
    }
}
