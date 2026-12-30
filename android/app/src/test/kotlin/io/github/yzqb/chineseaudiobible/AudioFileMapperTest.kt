package io.github.yzqb.chineseaudiobible.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioFileMapperTest {

    @Test
    fun resolveToCanonicalFileName_validatesStandardEntries() {
        assertEquals("01_001.opus", AudioFileMapper.resolveToCanonicalFileName("01_001.opus"))
        assertEquals("19_023.opus", AudioFileMapper.resolveToCanonicalFileName("audio/19_023.opus"))
        assertEquals("66_022.opus", AudioFileMapper.resolveToCanonicalFileName("66_022.opus"))
        assertNull(AudioFileMapper.resolveToCanonicalFileName("README.txt"))
        assertNull(AudioFileMapper.resolveToCanonicalFileName("99_001.opus"))
    }
}
