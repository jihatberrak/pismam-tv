package com.pismam.tv.data

import android.content.Context
import org.json.JSONArray

/** Ağ paylaşımı (Windows PC) bağlantı bilgileri. */
data class SourceConfig(
    val host: String = "",
    val share: String = "",
    /** Paylaşım içindeki alt klasör, örn. "reklam/yaz". Boş olabilir. */
    val folder: String = "",
    val domain: String = "",
    val anonymous: Boolean = false,
    val username: String = "",
    val password: String = ""
) {
    val isConfigured: Boolean
        get() = host.isNotBlank() && share.isNotBlank()

    companion object {
        /**
         * "\\192.168.1.10\VIDEOLAR\reklam" (ya da "//…", "smb://…") biçimini
         * sunucu / paylaşım / klasör parçalarına ayırır. Geçersizse null döner.
         */
        fun parseSharePath(input: String): Triple<String, String, String>? {
            var s = input.trim()
            if (s.startsWith("smb:", ignoreCase = true)) s = s.substring(4)
            s = s.replace('/', '\\').trimStart('\\')
            val parts = s.split('\\').filter { it.isNotBlank() }
            if (parts.size < 2) return null
            val folder = parts.drop(2).joinToString("/")
            return Triple(parts[0], parts[1], folder)
        }
    }

    /** Kullanıcının gördüğü biçim: \\192.168.1.10\VIDEOLAR\reklam\yaz */
    val sharePath: String
        get() {
            val parts = listOf(host.trim(), share.trim()) + folder.trim('/', '\\', ' ').split('/', '\\').filter { it.isNotBlank() }
            return "\\\\" + parts.filter { it.isNotBlank() }.joinToString("\\")
        }

    /** Örn: smb://192.168.1.20/Videolar/reklam/yaz/ */
    val baseUrl: String
        get() {
            val f = folder.trim('/', '\\', ' ').replace('\\', '/')
            val shareName = share.trim().trim('/')
            return "smb://${host.trim()}/$shareName/" + if (f.isNotEmpty()) "$f/" else ""
        }
}

/**
 * Ayarları cihazın uygulama alanında (SharedPreferences) saklar.
 * Videolar burada tutulmaz; yalnızca kaynak bilgisi ve oynatma sırası.
 */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadSource(): SourceConfig = SourceConfig(
        host = prefs.getString(KEY_HOST, "").orEmpty(),
        share = prefs.getString(KEY_SHARE, "").orEmpty(),
        folder = prefs.getString(KEY_FOLDER, "").orEmpty(),
        domain = prefs.getString(KEY_DOMAIN, "").orEmpty(),
        anonymous = prefs.getBoolean(KEY_ANONYMOUS, false),
        username = prefs.getString(KEY_USER, "").orEmpty(),
        password = prefs.getString(KEY_PASS, "").orEmpty()
    )

    fun saveSource(c: SourceConfig) {
        prefs.edit()
            .putString(KEY_HOST, c.host)
            .putString(KEY_SHARE, c.share)
            .putString(KEY_FOLDER, c.folder)
            .putString(KEY_DOMAIN, c.domain)
            .putBoolean(KEY_ANONYMOUS, c.anonymous)
            .putString(KEY_USER, c.username)
            .putString(KEY_PASS, c.password)
            .apply()
    }

    /** Oynatma sırasındaki dosya adları (paylaşım klasörüne göre). */
    fun loadPlaylist(): List<String> {
        val raw = prefs.getString(KEY_PLAYLIST, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun savePlaylist(names: List<String>) {
        prefs.edit().putString(KEY_PLAYLIST, JSONArray(names).toString()).apply()
    }

    fun loadPlayback(): PlaybackSettings = PlaybackSettings(
        copyLocal = prefs.getBoolean(KEY_COPY_LOCAL, false),
        imageSeconds = prefs.getInt(KEY_IMAGE_SECONDS, 10),
        animation = Anim.fromKey(prefs.getString(KEY_ANIMATION, Anim.FADE.key).orEmpty()),
        orientation = Orient.fromKey(prefs.getString(KEY_ORIENTATION, Orient.LANDSCAPE.key).orEmpty())
    )

    fun savePlayback(p: PlaybackSettings) {
        prefs.edit()
            .putBoolean(KEY_COPY_LOCAL, p.copyLocal)
            .putInt(KEY_IMAGE_SECONDS, p.imageSeconds)
            .putString(KEY_ANIMATION, p.animation.key)
            .putString(KEY_ORIENTATION, p.orientation.key)
            .apply()
    }

    companion object {
        private const val KEY_COPY_LOCAL = "copy_local"
        private const val KEY_IMAGE_SECONDS = "image_seconds"
        private const val KEY_ANIMATION = "animation"
        private const val KEY_ORIENTATION = "orientation"
        private const val PREFS = "pismam_tv"
        private const val KEY_HOST = "host"
        private const val KEY_SHARE = "share"
        private const val KEY_FOLDER = "folder"
        private const val KEY_DOMAIN = "domain"
        private const val KEY_ANONYMOUS = "anonymous"
        private const val KEY_USER = "username"
        private const val KEY_PASS = "password"
        private const val KEY_PLAYLIST = "playlist"
    }
}
