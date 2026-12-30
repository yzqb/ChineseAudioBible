package io.github.yzqb.chineseaudiobible

import io.github.yzqb.chineseaudiobible.data.db.escapeLikePattern
import io.github.yzqb.chineseaudiobible.data.db.tokenizeSearchQuery
import io.github.yzqb.chineseaudiobible.data.db.verseKey
import io.github.yzqb.chineseaudiobible.data.model.BibleDivision
import io.github.yzqb.chineseaudiobible.data.model.Testament
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryTest {

    @Test
    fun tokenizeSplitsWhitespaceAndDeduplicates() {
        assertEquals(listOf("神", "爱", "世人"), tokenizeSearchQuery("  神   爱\t世人  "))
        assertEquals(listOf("神", "爱"), tokenizeSearchQuery("神 爱 神"))
        assertEquals(listOf("神爱世人"), tokenizeSearchQuery("神爱世人"))
        assertTrue(tokenizeSearchQuery("   ").isEmpty())
    }

    @Test
    fun escapeLikePatternEscapesWildcards() {
        assertEquals("a\\%b\\_c\\\\d", escapeLikePattern("a%b_c\\d"))
    }

    @Test
    fun verseKeyIsUniqueAcrossBibleRanges() {
        val k1 = verseKey(1, 1, 1)
        val k2 = verseKey(19, 119, 176)
        val k3 = verseKey(66, 22, 21)
        assertEquals(1_001_001L, k1)
        assertEquals(19_119_176L, k2)
        assertEquals(66_022_021L, k3)
    }

    @Test
    fun bibleDivisionsCoverAll66BooksExactlyOnce() {
        val covered = BibleDivision.entries.flatMap { it.bookIds.toList() }
        assertEquals((1..66).toList(), covered)
        val otBooks = BibleDivision.entries.filter { it.testament == Testament.OT }.flatMap { it.bookIds.toList() }
        val ntBooks = BibleDivision.entries.filter { it.testament == Testament.NT }.flatMap { it.bookIds.toList() }
        assertEquals((1..39).toList(), otBooks)
        assertEquals((40..66).toList(), ntBooks)
    }
}
