package com.easyhost

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.Response
import fi.iki.elonen.NanoHTTPD.Response.Status
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom

/** Игровой движок викторины. Состояние в памяти, API: /qz/... Вопросы с ответами наружу не отдаются. */
object QuizEngine {
    private class P(val id: String, var name: String) { var score = 0; var seen = 0L; var ans = -1; var at = 0L; var gain = 0 }
    private class Q(val t: String, val o: List<String>, val c: Int, val s: Int)

    private val lock = Any()
    private val rnd = SecureRandom()
    private val ps = LinkedHashMap<String, P>()
    private var qs = listOf<Q>()
    private var phase = "lobby"; private var idx = -1
    private var t0 = 0L; private var end = 0L
    private var secs = 20; private var cool = 6
    private val pin = (1000 + rnd.nextInt(9000)).toString()

    private fun now() = System.currentTimeMillis()
    private fun online() = ps.values.filter { now() - it.seen < 6000 }

    private fun tick() {
        val n = now()
        if (phase == "q") {
            val c = online()
            if (n >= end || (c.isNotEmpty() && c.all { it.ans >= 0 })) reveal()
        } else if (phase == "r" && n >= end) next()
    }

    private fun startQ(i: Int) {
    idx = i
    phase = "q"
    t0 = now()
    end = t0 + (if (qs[i].s > 0) qs[i].s else secs) * 1000L
    ps.values.forEach {
        it.ans = -1
        it.gain = 0
    }
}

    private fun reveal() {
        val q = qs[idx]; val total = (end - t0).coerceAtLeast(1)
        ps.values.forEach {
            it.gain = if (it.ans == q.c) 500 + (500 * (end - it.at).coerceIn(0, total) / total).toInt() else 0
            it.score += it.gain
        }
        phase = "r"; end = now() + cool * 1000L
    }

    private fun next() { if (idx + 1 >= qs.size) phase = "end" else startQ(idx + 1) }

    private fun state(me: P?): JSONObject {
        val o = JSONObject().put("now", now()).put("phase", phase).put("idx", idx)
            .put("total", qs.size).put("end", end).put("t0", t0).put("online", online().size)
        if (phase == "q" || phase == "r") {
            val q = qs[idx]
            o.put("q", q.t).put("o", JSONArray(q.o)).put("answered", online().count { it.ans >= 0 })
            if (phase == "r") o.put("c", q.c).put("stats", JSONArray(q.o.indices.map { i -> ps.values.count { it.ans == i } }))
        }
        val sorted = ps.values.sortedByDescending { it.score }
        o.put("board", JSONArray(sorted.take(10).map {
            JSONObject().put("n", it.name).put("s", it.score).put("g", if (phase == "r") it.gain else 0)
        }))
        me?.let {
            o.put("me", JSONObject().put("name", it.name).put("score", it.score).put("ans", it.ans)
                .put("gain", it.gain).put("rank", sorted.indexOf(it) + 1))
        }
        return o
    }

    fun handle(s: NanoHTTPD.IHTTPSession): Response = synchronized(lock) {
        try { tick(); route(s) } catch (e: Exception) { txt(Status.BAD_REQUEST, e.message ?: "error") }
    }

    private fun route(s: NanoHTTPD.IHTTPSession): Response {
        val q = s.parms
        val me = ps[q["id"] ?: ""]
        return when (s.uri.removePrefix("/qz/")) {
            "join" -> {
                val name = (q["name"] ?: "").trim().take(20)
                if (name.isEmpty()) return txt(Status.BAD_REQUEST, "name")
                val p = me?.also { it.name = name } ?: P(ByteArray(8).also { rnd.nextBytes(it) }.joinToString("") { "%02x".format(it) }, name).also { ps[it.id] = it }
                p.seen = now(); json(JSONObject().put("id", p.id))
            }
            "state" -> { me?.seen = now(); json(state(me)) }
            "answer" -> {
                val p = me ?: return txt(Status.FORBIDDEN, "no player")
                if (phase == "q" && p.ans < 0) {
                    p.ans = (q["o"] ?: "-1").toInt().coerceIn(-1, qs[idx].o.size - 1)
                    if (p.ans >= 0) { p.at = now(); tick() }
                }
                json(state(p))
            }
            "info" -> json(JSONObject().put("url", "http://${lanIp()}:${(s.headers["host"] ?: "").substringAfter(':', "80")}/"))
            "qr" -> qr(q["t"] ?: "")
            "pin" -> if (Auth.isLocal(s.remoteIpAddress)) json(JSONObject().put("pin", pin)) else txt(Status.FORBIDDEN, "local only")
            "admin" -> admin(s)
            else -> txt(Status.NOT_FOUND, "not found")
        }
    }

    private fun admin(s: NanoHTTPD.IHTTPSession): Response {
        if (!(Auth.isLocal(s.remoteIpAddress) || s.parms["pin"] == pin)) return txt(Status.FORBIDDEN, "pin")
        val q = s.parms
        when (q["cmd"]) {
            "start" -> { if (qs.isEmpty()) return txt(Status.BAD_REQUEST, "Сначала загрузите вопросы"); ps.values.forEach { it.score = 0 }; startQ(0) }
            "skip" -> if (phase == "q") reveal() else if (phase == "r") next()
            "reset" -> { phase = "lobby"; idx = -1; ps.values.forEach { it.score = 0 } }
            "kick" -> ps.remove(q["id"])
            "clear" -> ps.clear()
            "cfg" -> { secs = (q["secs"] ?: "20").toInt().coerceIn(5, 120); cool = (q["cool"] ?: "6").toInt().coerceIn(2, 30) }
            "load" -> {
                val f = HashMap<String, String>(); s.parseBody(f)
                val a = JSONArray(f["postData"] ?: "[]")
                qs = (0 until a.length()).map {
                    val o = a.getJSONObject(it); val ar = o.getJSONArray("a")
                    Q(o.getString("q"), (0 until ar.length()).map { i -> ar.getString(i) }, o.getInt("c"), o.optInt("t", 0).coerceAtLeast(0))
                }
                phase = "lobby"; idx = -1
            }
        }
        return json(state(null).put("nq", qs.size).put("secs", secs).put("cool", cool).put("pin", pin)
            .put("players", JSONArray(ps.values.map {
                JSONObject().put("id", it.id).put("n", it.name).put("s", it.score).put("on", now() - it.seen < 6000)
            })))
    }

    private fun lanIp(): String = try {
        NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }.firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
    } catch (_: Exception) { null } ?: "127.0.0.1"

    private fun qr(text: String): Response {
        val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0)
        val w = m.width + 4; val h = m.height + 4
        val sb = StringBuilder("<svg xmlns='http://www.w3.org/2000/svg' viewBox='-2 -2 $w $h' width='$w' height='$h' shape-rendering='crispEdges'><rect x='-2' y='-2' width='$w' height='$h' fill='#fff'/><path d='")
        for (y in 0 until m.height) for (x in 0 until m.width) if (m.get(x, y)) sb.append("M$x,${y}h1v1h-1z")
        sb.append("'/></svg>")
        return NanoHTTPD.newFixedLengthResponse(Status.OK, "image/svg+xml", sb.toString())
    }

    private fun json(o: JSONObject) = NanoHTTPD.newFixedLengthResponse(Status.OK, "application/json; charset=utf-8", o.toString())
        .also { it.addHeader("Cache-Control", "no-store") }
    private fun txt(st: Status, m: String) = NanoHTTPD.newFixedLengthResponse(st, "text/plain; charset=utf-8", m)
}
