package com.pismam.tv.data

/** Resim geçişi animasyonları. */
enum class Anim(val key: String, val label: String) {
    NONE("none", "Yok"),
    FADE("fade", "Solma"),
    SLIDE("slide", "Kaydırma"),
    ZOOM("zoom", "Yakınlaşma");

    companion object {
        fun fromKey(key: String): Anim = values().firstOrNull { it.key == key } ?: FADE
    }
}

/** Ekran yönü (kullanıcı seçer, otomatik döndürme yok). */
enum class Orient(val key: String, val label: String) {
    LANDSCAPE("landscape", "Yatay"),
    PORTRAIT("portrait", "Dikey");

    companion object {
        fun fromKey(key: String): Orient = values().firstOrNull { it.key == key } ?: LANDSCAPE
    }
}

/** Oynatma ayarları: cihaza kopyalama, resim süresi, animasyon, ekran yönü. */
data class PlaybackSettings(
    val copyLocal: Boolean = false,
    val imageSeconds: Int = 10,
    val animation: Anim = Anim.FADE,
    val orientation: Orient = Orient.LANDSCAPE
)

/** Paylaşımdaki bir dosya (video ya da resim). */
data class MediaEntry(val name: String, val size: Long) {
    val isImage: Boolean get() = extension(name) in IMAGE_EXTENSIONS
    val isVideo: Boolean get() = extension(name) in VIDEO_EXTENSIONS

    companion object {
        val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "m4v", "ts", "mpg", "mpeg", "webm", "wmv", "flv"
        )
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp")

        fun extension(name: String): String = name.substringAfterLast('.', "").lowercase()

        fun isMedia(name: String): Boolean = extension(name) in VIDEO_EXTENSIONS || extension(name) in IMAGE_EXTENSIONS
    }
}
