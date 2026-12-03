package com.easyhost

import fi.iki.elonen.NanoHTTPD

/** Ответы HTTP-сервера на русском или английском — по заголовку Accept-Language. */
enum class Msg(val en: String, val ru: String) {
    UNAUTHORIZED("Password required", "Требуется пароль"),
    CLIENT_BLOCKED("This device was blocked by the EasyHost owner.", "Это устройство заблокировано владельцем EasyHost."),
    BAD_URL("Bad URL", "Некорректный URL"),
    FORBIDDEN("Forbidden path", "Доступ к пути запрещён"),
    PROJECT_NOT_FOUND("Project not found", "Проект не найден"),
    NOT_FOUND("Not found", "Не найдено"),
    NO_INDEX("index.html or index.htm not found", "index.html или index.htm не найден"),
    CANNOT_READ("Cannot read file", "Не удалось прочитать файл"),
    PHP_UNSUPPORTED(
        "PHP runtime is not bundled in this build yet.",
        "PHP-интерпретатор пока не входит в эту сборку."
    );

    fun text(ru: Boolean) = if (ru) this.ru else en
}

fun NanoHTTPD.IHTTPSession.prefersRussian(): Boolean {
    val first = headers["accept-language"]
        ?.split(',')?.firstOrNull()
        ?.trim()?.lowercase()
        ?: return false
    return first.startsWith("ru")
}

/** Простая страница ошибки в стиле приложения. Текст — только наши константы, без пользовательского ввода. */
object ErrorPage {
    fun html(ru: Boolean, code: Int, message: String): String = """
        <!doctype html>
        <html lang="${if (ru) "ru" else "en"}"><head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width,initial-scale=1">
        <title>$code</title>
        <style>
        body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;
        background:#101114;color:#fff;font-family:system-ui,sans-serif;text-align:center}
        .c{font-size:72px;font-weight:700;color:#9be37a;line-height:1}
        p{margin:12px 0 24px;font-size:18px}
        small{color:#9297a2;letter-spacing:2px}
        </style></head>
        <body><div><div class="c">$code</div><p>$message</p><small>EASY HOST</small></div></body></html>
    """.trimIndent()
}
