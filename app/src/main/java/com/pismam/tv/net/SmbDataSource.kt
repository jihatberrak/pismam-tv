package com.pismam.tv.net

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import jcifs.CIFSContext
import jcifs.smb.SmbFile
import java.io.InputStream

/**
 * ExoPlayer için SMB veri kaynağı. Dosyayı cihaza kopyalamadan,
 * ağ üzerinden parça parça okur. Arama (seek) için akışı ileri sarar.
 */
class SmbDataSource(private val smbContext: CIFSContext) : BaseDataSource(/* isNetwork = */ true) {

    private var uri: Uri? = null
    private var stream: InputStream? = null
    private var bytesRemaining: Long = 0L

    private val LENGTH_UNSET: Long = C.LENGTH_UNSET.toLong()

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        uri = dataSpec.uri

        val file = SmbFile(dataSpec.uri.toString(), smbContext)
        val fileLength = file.length()
        val input = file.openInputStream()

        // Başlangıç konumuna (seek) kadar ileri git
        var toSkip = dataSpec.position
        while (toSkip > 0) {
            val skipped = input.skip(toSkip)
            if (skipped <= 0) break
            toSkip -= skipped
        }
        if (toSkip > 0) {
            input.close()
            throw java.io.IOException("SMB: arama konumuna gidilemedi")
        }

        stream = input
        bytesRemaining = when {
            dataSpec.length != LENGTH_UNSET -> dataSpec.length
            fileLength > 0 -> fileLength - dataSpec.position
            else -> LENGTH_UNSET
        }

        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val input = stream ?: return C.RESULT_END_OF_INPUT

        var toRead = length
        if (bytesRemaining != LENGTH_UNSET) {
            toRead = minOf(length.toLong(), bytesRemaining).toInt()
        }

        val read = input.read(buffer, offset, toRead)
        if (read == -1) return C.RESULT_END_OF_INPUT

        if (bytesRemaining != LENGTH_UNSET) bytesRemaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        val input = stream
        stream = null
        uri = null
        if (input != null) {
            try {
                input.close()
            } finally {
                transferEnded()
            }
        }
    }
}
