package io.github.yzqb.chineseaudiobible.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VerseTimestampLocatorTest {

    private val spans = listOf(
        VerseTimeSpan(1, 8450L, 12610L),
        VerseTimeSpan(2, 14330L, 20640L),
        VerseTimeSpan(3, 22460L, 28020L)
    )

    @Test
    fun locateActiveVerse_returnsNullDuringIntro() {
        assertNull(VerseTimestampLocator.locateActiveVerse(1200L, spans, 3370L, 4275L))
    }

    @Test
    fun locateActiveVerse_returnsZeroDuringSuperscription() {
        assertEquals(0, VerseTimestampLocator.locateActiveVerse(3500L, spans, 3370L, 4275L))
        assertEquals(0, VerseTimestampLocator.locateActiveVerse(6000L, spans, 3370L, 4275L))
    }

    @Test
    fun locateActiveVerse_tracksExactVersesAndPauses() {
        assertEquals(1, VerseTimestampLocator.locateActiveVerse(8450L, spans, 3370L, 4275L))
        assertEquals(1, VerseTimestampLocator.locateActiveVerse(13500L, spans, 3370L, 4275L))
        assertEquals(2, VerseTimestampLocator.locateActiveVerse(14330L, spans, 3370L, 4275L))
        assertEquals(3, VerseTimestampLocator.locateActiveVerse(29000L, spans, 3370L, 4275L))
    }
}
