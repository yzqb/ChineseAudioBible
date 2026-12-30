package io.github.yzqb.chineseaudiobible.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioFileMapperTest {

    @Test
    fun resolveToCanonicalFileName_validatesStandardEntries() {
        assertEquals("01_001.mp3", AudioFileMapper.resolveToCanonicalFileName("01_001.mp3"))
        assertEquals("19_023.mp3", AudioFileMapper.resolveToCanonicalFileName("audio/19_023.mp3"))
        assertEquals("66_022.mp3", AudioFileMapper.resolveToCanonicalFileName("66_022.mp3"))
        assertNull(AudioFileMapper.resolveToCanonicalFileName("README.txt"))
        assertNull(AudioFileMapper.resolveToCanonicalFileName("99_001.mp3"))
    }
}
