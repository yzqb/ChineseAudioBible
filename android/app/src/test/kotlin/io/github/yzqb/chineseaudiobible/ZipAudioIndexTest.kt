package io.github.yzqb.chineseaudiobible.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipAudioIndexTest {

    @Test
    fun indexStoredZip_locatesExactByteOffsetsAndSupportsRandomSeek() {
        val tmpZip = File.createTempFile("stored_audio_test_", ".zip")
        try {
            val payload1 = ByteArray(2048) { (it % 251).toByte() }
            val payload2 = ByteArray(4096) { ((it * 7) % 239).toByte() }

            ZipOutputStream(tmpZip.outputStream()).use { zos ->
                zos.setMethod(ZipOutputStream.STORED)
                writeStoredEntry(zos, "01_001.opus", payload1)
                writeStoredEntry(zos, "19_023.opus", payload2)
            }

            val index = ZipAudioIndex.indexStoredZip(tmpZip)
            assertEquals(2, index.size)

            val e1 = index["01_001.opus"]
            val e2 = index["19_023.opus"]
            assertNotNull(e1)
            assertNotNull(e2)
            assertEquals(payload1.size.toLong(), e1!!.length)
            assertEquals(payload2.size.toLong(), e2!!.length)

            RandomAccessFile(tmpZip, "r").use { raf ->
                val read1 = ByteArray(payload1.size)
                raf.seek(e1.dataOffset)
                raf.readFully(read1)
                assertArrayEquals(payload1, read1)

                // Mid-file seek test on entry 2
                val seekOffset = 1234
                val sliceLen = 500
                val read2Slice = ByteArray(sliceLen)
                raf.seek(e2.dataOffset + seekOffset)
                raf.readFully(read2Slice)
                assertArrayEquals(payload2.copyOfRange(seekOffset, seekOffset + sliceLen), read2Slice)
            }
        } finally {
            tmpZip.delete()
        }
    }

    private fun writeStoredEntry(zos: ZipOutputStream, name: String, data: ByteArray) {
        val crc = CRC32().apply { update(data) }.value
        val entry = ZipEntry(name).apply {
            method = ZipEntry.STORED
            size = data.size.toLong()
            compressedSize = data.size.toLong()
            this.crc = crc
        }
        zos.putNextEntry(entry)
        zos.write(data)
        zos.closeEntry()
    }
}
