package io.github.yzqb.chineseaudiobible.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import io.github.yzqb.chineseaudiobible.audio.AudioPackManager
import java.io.EOFException
import java.io.FileNotFoundException
import java.io.RandomAccessFile

@OptIn(UnstableApi::class)
class ZipAudioDataSource(
    private val audioPackManager: AudioPackManager
) : BaseDataSource(/* isNetwork = */ false) {

    private var raf: RandomAccessFile? = null
    private var currentUri: Uri? = null
    private var bytesRemaining: Long = 0L
    private var opened: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        currentUri = uri
        transferInitializing(dataSpec)

        val canonicalName = uri.lastPathSegment
            ?: throw FileNotFoundException("Invalid zipaudio URI: $uri")
        val entry = audioPackManager.resolveZipEntry(canonicalName)
            ?: throw FileNotFoundException("Audio entry not found in ZIP: $canonicalName")

        if (dataSpec.position > entry.length) {
            throw EOFException("Seek position ${dataSpec.position} exceeds entry length ${entry.length}")
        }

        val file = RandomAccessFile(entry.zipFile, "r")
        file.seek(entry.dataOffset + dataSpec.position)
        raf = file

        val available = entry.length - dataSpec.position
        bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            minOf(dataSpec.length, available)
        } else {
            available
        }
        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining <= 0L) return C.RESULT_END_OF_INPUT

        val toRead = minOf(length.toLong(), bytesRemaining).toInt()
        val read = raf?.read(buffer, offset, toRead) ?: return C.RESULT_END_OF_INPUT
        if (read == -1) return C.RESULT_END_OF_INPUT

        bytesRemaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = currentUri

    override fun close() {
        currentUri = null
        try {
            raf?.close()
        } finally {
            raf = null
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }

    class RoutingFactory(
        private val audioPackManager: AudioPackManager,
        private val fallbackFactory: DataSource.Factory
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            val zipDs = ZipAudioDataSource(audioPackManager)
            val fallbackDs = fallbackFactory.createDataSource()
            return RoutingDataSource(zipDs, fallbackDs)
        }
    }
}

@OptIn(UnstableApi::class)
private class RoutingDataSource(
    private val zipDataSource: ZipAudioDataSource,
    private val fallbackDataSource: DataSource
) : DataSource {

    private var active: DataSource? = null

    override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
        zipDataSource.addTransferListener(transferListener)
        fallbackDataSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val target = if (dataSpec.uri.scheme == "zipaudio") zipDataSource else fallbackDataSource
        active = target
        return target.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return active?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
    }

    override fun getUri(): Uri? = active?.uri

    override fun close() {
        active?.close()
        active = null
    }
}
