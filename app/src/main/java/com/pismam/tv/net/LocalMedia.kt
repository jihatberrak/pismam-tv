package com.pismam.tv.net

import android.content.Context
import android.os.StatFs
import com.pismam.tv.data.MediaEntry
import com.pismam.tv.data.SourceConfig
import jcifs.smb.SmbFile
import java.io.File
import java.util.Locale

/** Cihaz üzerindeki yerel medya önbelleği (filesDir/media). */
object LocalMedia {

    /** Sistemin ve uygulamanın kullanması için ayrılan yedek alan. */
    private const val RESERVE_BYTES = 100L * 1024 * 1024

    fun dir(ctx: Context): File = File(ctx.filesDir, "media").apply { mkdirs() }

    fun file(ctx: Context, name: String): File = File(dir(ctx), name)

    /** Kopyalama için kullanılabilir boş alan (yedek alan düşülmüş). */
    fun freeBytes(ctx: Context): Long {
        val free = StatFs(ctx.filesDir.path).availableBytes
        return (free - RESERVE_BYTES).coerceAtLeast(0L)
    }

    fun isCached(ctx: Context, entry: MediaEntry): Boolean {
        val f = file(ctx, entry.name)
        return f.exists() && f.length() == entry.size
    }

    /** Henüz yerelde olmayan dosyaların toplam boyutu. */
    fun bytesToCopy(ctx: Context, entries: List<MediaEntry>): Long =
        entries.filter { !isCached(ctx, it) }.sumOf { it.size }

    /** Eksik dosyaları paylaşımdan yerel klasöre kopyalar. */
    fun copy(
        ctx: Context,
        cfg: SourceConfig,
        domain: String,
        entries: List<MediaEntry>,
        onProgress: (String) -> Unit
    ) {
        val smb = SmbClient.context(cfg, domain)
        val todo = entries.filter { !isCached(ctx, it) }
        todo.forEachIndexed { index, entry ->
            onProgress("Kopyalanıyor (${index + 1}/${todo.size}): ${entry.name}")
            val target = file(ctx, entry.name)
            val part = File(target.path + ".part")
            SmbFile(cfg.baseUrl + entry.name, smb).openInputStream().use { input ->
                part.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
            }
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
        }
    }

    /** Listede olmayan yerel dosyaları siler. */
    fun cleanup(ctx: Context, keep: Collection<String>) {
        dir(ctx).listFiles()?.forEach { if (it.name !in keep) it.delete() }
    }

    /** Boyutu okunabilir biçimde yazar: 12.3 GB ya da 480 MB. */
    fun format(bytes: Long): String = when {
        bytes >= 1L shl 30 -> String.format(Locale.US, "%.1f GB", bytes / 1073741824.0)
        else -> String.format(Locale.US, "%.0f MB", bytes / 1048576.0)
    }
}
