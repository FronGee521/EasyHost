package com.easyhost

import android.content.Context
import android.net.Uri
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Все настройки приложения в одном месте (общие для Activity, сервиса, виджета и сервера). */
class AppSettings(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("easyhost_settings", Context.MODE_PRIVATE)

    var rootUri: Uri?
        get() = prefs.getString("root_uri", null)?.let(Uri::parse)
        set(v) { prefs.edit().putString("root_uri", v?.toString()).apply() }

    /** Базовый порт в виде текста — так удобнее для поля ввода. */
    var portText: String
        get() = prefs.getString("port", null) ?: "8080"
        set(v) { prefs.edit().putString("port", v).apply() }

    val basePort: Int
        get() = portText.toIntOrNull()?.takeIf { it in 1024..65535 } ?: 8080

    var liveReload: Boolean
        get() = prefs.getBoolean("live_reload", false)
        set(v) { prefs.edit().putBoolean("live_reload", v).apply() }

    /** Последний запущенный сайт — его запускают виджет и плитка. */
    var lastSiteUri: String?
        get() = prefs.getString("last_site_uri", null)
        set(v) { prefs.edit().putString("last_site_uri", v).apply() }

    var lastSiteName: String?
        get() = prefs.getString("last_site_name", null)
        set(v) { prefs.edit().putString("last_site_name", v).apply() }

    // ---- Пароль для доступа из сети ----

    val passwordHash: String? get() = prefs.getString("pw_hash", null)
    val hasPassword: Boolean get() = passwordHash != null

    /** Пустой пароль или null — защита выключена. */
    fun setPassword(password: String?) {
        if (password.isNullOrEmpty()) {
            prefs.edit().remove("pw_hash").remove("pw_salt").apply()
            return
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString("pw_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pw_hash", Base64.encodeToString(hash(password, salt), Base64.NO_WRAP))
            .apply()
    }

    fun checkPassword(candidate: String): Boolean {
        val saltS = prefs.getString("pw_salt", null) ?: return false
        val hashS = prefs.getString("pw_hash", null) ?: return false
        return try {
            val salt = Base64.decode(saltS, Base64.NO_WRAP)
            val expected = Base64.decode(hashS, Base64.NO_WRAP)
            MessageDigest.isEqual(expected, hash(candidate, salt))
        } catch (_: Exception) { false }
    }

    private fun hash(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, 20_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
