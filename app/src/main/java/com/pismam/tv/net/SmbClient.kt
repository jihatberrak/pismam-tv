package com.pismam.tv.net

import com.pismam.tv.data.MediaEntry
import com.pismam.tv.data.SourceConfig
import jcifs.CIFSContext
import jcifs.config.PropertyConfiguration
import jcifs.context.BaseContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbAuthException
import jcifs.smb.SmbFile
import java.util.Properties

/** Windows PC paylaşımına (SMB/CIFS) bağlantı ve dosya listeleme. */
object SmbClient {

    fun context(cfg: SourceConfig, domain: String): CIFSContext {
        val props = Properties().apply {
            // Windows 10/11 varsayılanı SMB 2/3. SMB1 kapalıdır.
            setProperty("jcifs.smb.client.minVersion", "SMB202")
            setProperty("jcifs.smb.client.maxVersion", "SMB311")
            setProperty("jcifs.smb.client.connTimeout", "15000")
            setProperty("jcifs.smb.client.responseTimeout", "30000")
        }
        val base = BaseContext(PropertyConfiguration(props))
        return if (cfg.anonymous) {
            base.withAnonymousCredentials()
        } else {
            base.withCredentials(NtlmPasswordAuthenticator(domain, cfg.username, cfg.password))
        }
    }

    /**
     * Klasördeki video ve resim dosyaları (alt klasörlere inmez), ada göre sıralı.
     * Alan adı belirtilmemişse önce boş, sonra sunucu adıyla dener.
     * Dönen ikilide çalışan alan adı da yer alır; oynatıcı ve kopyalama bunu kullanır.
     */
    fun listMedia(cfg: SourceConfig): Pair<List<MediaEntry>, String> {
        val domains = if (cfg.domain.isNotBlank()) listOf(cfg.domain) else listOf("", cfg.host)
        var lastError: SmbAuthException? = null
        for (domain in domains) {
            try {
                return listWith(cfg, domain) to domain
            } catch (e: SmbAuthException) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Paylaşım listelenemedi")
    }

    private fun listWith(cfg: SourceConfig, domain: String): List<MediaEntry> {
        val dir = SmbFile(cfg.baseUrl, context(cfg, domain))
        return dir.listFiles()
            .filter { it.isFile && MediaEntry.isMedia(it.name) }
            .map { MediaEntry(it.name, it.length()) }
            .sortedBy { it.name }
    }
}
