package io.github.yzqb.chineseaudiobible

import io.github.yzqb.chineseaudiobible.data.model.Book
import io.github.yzqb.chineseaudiobible.data.model.Testament
import io.github.yzqb.chineseaudiobible.ui.reader.CrossRefParser
import org.junit.Assert.assertEquals
import org.junit.Test

class CrossRefParserTest {

    private val sampleBooks = listOf(
        Book(1, "GEN", Testament.OT, "创世记", "創世記", "创", "創", 50),
        Book(2, "EXO", Testament.OT, "出埃及记", "出埃及記", "出", "出", 40),
        Book(5, "DEU", Testament.OT, "申命记", "申命記", "申", "申", 34),
        Book(12, "2KI", Testament.OT, "列王纪下", "列王紀下", "王下", "王下", 25),
        Book(13, "1CH", Testament.OT, "历代志上", "歷代志上", "代上", "代上", 29),
        Book(14, "2CH", Testament.OT, "历代志下", "歷代志下", "代下", "代下", 36),
        Book(18, "JOB", Testament.OT, "约伯记", "約伯記", "伯", "伯", 42),
        Book(23, "ISA", Testament.OT, "以赛亚书", "以賽亞書", "赛", "賽", 66)
    )

    @Test
    fun parsesSimpleScAndTc() {
        val sc = CrossRefParser.parse("（代上1·1—4）", currentBookId = 1, books = sampleBooks)
        assertEquals(1, sc.size)
        assertEquals(13, sc[0].bookId)
        assertEquals(1, sc[0].chapter)
        assertEquals(1, sc[0].verse)

        val tc = CrossRefParser.parse("（代上1‧1－4）", currentBookId = 1, books = sampleBooks)
        assertEquals(1, tc.size)
        assertEquals(13, tc[0].bookId)
        assertEquals(1, tc[0].chapter)
        assertEquals(1, tc[0].verse)
    }

    @Test
    fun inheritsBookAndChapterAcrossSemicolons() {
        val multi = CrossRefParser.parse("（出23·14—19；申7·1—5；16·1—17）", currentBookId = 2, books = sampleBooks)
        assertEquals(3, multi.size)
        assertEquals(Triple(2, 23, 14), Triple(multi[0].bookId, multi[0].chapter, multi[0].verse))
        assertEquals(Triple(5, 7, 1), Triple(multi[1].bookId, multi[1].chapter, multi[1].verse))
        assertEquals(Triple(5, 16, 1), Triple(multi[2].bookId, multi[2].chapter, multi[2].verse))

        val verseInherit = CrossRefParser.parse("（赛38·1—8；21—22；代下32·24—26）", currentBookId = 12, books = sampleBooks)
        assertEquals(3, verseInherit.size)
        assertEquals(Triple(23, 38, 1), Triple(verseInherit[0].bookId, verseInherit[0].chapter, verseInherit[0].verse))
        assertEquals(Triple(23, 38, 21), Triple(verseInherit[1].bookId, verseInherit[1].chapter, verseInherit[1].verse))
        assertEquals(Triple(14, 32, 24), Triple(verseInherit[2].bookId, verseInherit[2].chapter, verseInherit[2].verse))
    }

    @Test
    fun parsesItalicWrappedAndSameBookRefs() {
        val italic = CrossRefParser.parse("*王下18‧13－37；19‧14－19，35－37；賽36‧1－22；37‧8－38*", currentBookId = 14, books = sampleBooks)
        assertEquals(4, italic.size)
        assertEquals(Triple(12, 18, 13), Triple(italic[0].bookId, italic[0].chapter, italic[0].verse))
        assertEquals(Triple(12, 19, 14), Triple(italic[1].bookId, italic[1].chapter, italic[1].verse))
        assertEquals(Triple(23, 36, 1), Triple(italic[2].bookId, italic[2].chapter, italic[2].verse))
        assertEquals(Triple(23, 37, 8), Triple(italic[3].bookId, italic[3].chapter, italic[3].verse))

        val sameBook = CrossRefParser.parse("（4·1—14·22）", currentBookId = 18, books = sampleBooks)
        assertEquals(1, sameBook.size)
        assertEquals(Triple(18, 4, 1), Triple(sameBook[0].bookId, sameBook[0].chapter, sameBook[0].verse))
    }
}
