package io.github.yzqb.chineseaudiobible.audio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

data class ZipAudioEntry(
    val zipFile: File,
    val name: String,
    val dataOffset: Long,
    val length: Long
)

/**
 * Fast, zero-extraction index for uncompressed (ZIP_STORED) audio pack archives.
 * Parses standard PKZIP End-of-Central-Directory, Central Directory, and Local File Headers
 * to compute exact byte ranges [dataOffset, dataOffset + length) for direct random-access playback.
 */
object ZipAudioIndex {

    private const val EOCD_SIG = 0x06054b50
    private const val CDH_SIG = 0x02014b50
    private const val LFH_SIG = 0x04034b50

    fun indexStoredZip(zipFile: File): Map<String, ZipAudioEntry> {
        if (!zipFile.exists() || zipFile.length() < 22L) return emptyMap()
        val result = HashMap<String, ZipAudioEntry>(1024)

        RandomAccessFile(zipFile, "r").use { raf ->
            val fileLen = raf.length()
            val searchLen = minOf(fileLen, 65557L).toInt()
            val tailStart = fileLen - searchLen
            val tail = ByteArray(searchLen)
            raf.seek(tailStart)
            raf.readFully(tail)

            val tailBuf = ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN)
            var eocdPos = -1
            for (i in searchLen - 22 downTo 0) {
                if (tailBuf.getInt(i) == EOCD_SIG) {
                    eocdPos = i
                    break
                }
            }
            if (eocdPos < 0) return emptyMap()

            val totalEntries = tailBuf.getShort(eocdPos + 10).toInt() and 0xFFFF
            val cdSize = tailBuf.getInt(eocdPos + 12).toLong() and 0xFFFFFFFFL
            val cdOffset = tailBuf.getInt(eocdPos + 16).toLong() and 0xFFFFFFFFL
            if (cdOffset + cdSize > fileLen) return emptyMap()

            val cdBytes = ByteArray(cdSize.toInt())
            raf.seek(cdOffset)
            raf.readFully(cdBytes)
            val cdBuf = ByteBuffer.wrap(cdBytes).order(ByteOrder.LITTLE_ENDIAN)

            val lfhHeader = ByteArray(30)
            val lfhBuf = ByteBuffer.wrap(lfhHeader).order(ByteOrder.LITTLE_ENDIAN)

            var ptr = 0
            for (idx in 0 until totalEntries) {
                if (ptr + 46 > cdBytes.size) break
                if (cdBuf.getInt(ptr) != CDH_SIG) break

                val compressionMethod = cdBuf.getShort(ptr + 10).toInt() and 0xFFFF
                val compressedSize = cdBuf.getInt(ptr + 20).toLong() and 0xFFFFFFFFL
                val nameLen = cdBuf.getShort(ptr + 28).toInt() and 0xFFFF
                val extraLen = cdBuf.getShort(ptr + 30).toInt() and 0xFFFF
                val commentLen = cdBuf.getShort(ptr + 32).toInt() and 0xFFFF
                val localHeaderOffset = cdBuf.getInt(ptr + 42).toLong() and 0xFFFFFFFFL

                val rawName = String(cdBytes, ptr + 46, nameLen, StandardCharsets.UTF_8)
                ptr += 46 + nameLen + extraLen + commentLen

                // Only index uncompressed (STORED, method == 0) canonical MP3 files
                if (compressionMethod == 0 && compressedSize > 0L) {
                    val canonical = AudioFileMapper.resolveToCanonicalFileName(rawName)
                    if (canonical != null && localHeaderOffset + 30L <= fileLen) {
                        raf.seek(localHeaderOffset)
                        raf.readFully(lfhHeader)
                        if (lfhBuf.getInt(0) == LFH_SIG) {
                            val lfhNameLen = lfhBuf.getShort(26).toInt() and 0xFFFF
                            val lfhExtraLen = lfhBuf.getShort(28).toInt() and 0xFFFF
                            val dataOffset = localHeaderOffset + 30L + lfhNameLen + lfhExtraLen
                            if (dataOffset + compressedSize <= fileLen) {
                                result[canonical] = ZipAudioEntry(
                                    zipFile = zipFile,
                                    name = canonical,
                                    dataOffset = dataOffset,
                                    length = compressedSize
                                )
                            }
                        }
                    }
                }
            }
        }
        return result
    }
}
