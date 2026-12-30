package io.github.yzqb.chineseaudiobible.ui.reader

import io.github.yzqb.chineseaudiobible.data.model.Book

data class CrossRefTarget(
    val displayLabel: String,
    val bookId: Int,
    val chapter: Int,
    val verse: Int
)

/**
 * Parses Chinese Union Version parallel cross-reference strings (both Simplified & Traditional),
 * e.g. "（代上1·1—4）", "（出23·14—19；申7·1—5；16·1—17）", "（赛38·1—8；21—22；代下32·24—26）",
 * "*王下18‧13－37；19‧14－19，35－37*", and same-book references like "（4·1—14·22）".
 */
object CrossRefParser {

    private val SPLIT_REGEX = Regex("[；;]")
    private val CHAPTER_VERSE_REGEX = Regex("^(\\d+)[·‧:：](\\d+)")
    private val VERSE_ONLY_REGEX = Regex("^(\\d+)")

    fun parse(raw: String, currentBookId: Int, books: List<Book>): List<CrossRefTarget> {
        if (raw.isBlank() || books.isEmpty()) return emptyList()

        val abbrMap = HashMap<String, Int>(books.size * 2)
        val chapterCountMap = HashMap<Int, Int>(books.size)
        for (book in books) {
            if (book.abbrSc.isNotEmpty()) abbrMap[book.abbrSc] = book.id
            if (book.abbrTc.isNotEmpty()) abbrMap[book.abbrTc] = book.id
            chapterCountMap[book.id] = book.chapterCount
        }
        val sortedAbbrs = abbrMap.keys.sortedByDescending { it.length }

        val inner = raw.trim().trim('（', '）', '(', ')', '*', ' ')
        if (inner.isEmpty()) return emptyList()

        val parts = SPLIT_REGEX.split(inner)
            .map { it.trim().trim('*', ' ') }
            .filter { it.isNotEmpty() }

        val results = mutableListOf<CrossRefTarget>()
        var curBookId: Int? = currentBookId
        var curChapter: Int? = null

        for (part in parts) {
            val matchedAbbr = sortedAbbrs.firstOrNull { part.startsWith(it) }
            if (matchedAbbr != null) {
                val rest = part.substring(matchedAbbr.length).trimStart()
                val cvMatch = CHAPTER_VERSE_REGEX.find(rest)
                val chMatch = VERSE_ONLY_REGEX.find(rest)
                val bid = abbrMap[matchedAbbr]
                if (bid != null && (cvMatch != null || chMatch != null)) {
                    val ch = (cvMatch?.groupValues?.get(1) ?: chMatch!!.groupValues[1]).toIntOrNull()
                    val vs = cvMatch?.groupValues?.get(2)?.toIntOrNull() ?: 1
                    val maxCh = chapterCountMap[bid] ?: 0
                    if (ch != null && ch in 1..maxCh) {
                        curBookId = bid
                        curChapter = ch
                        results.add(CrossRefTarget(part, bid, ch, vs.coerceAtLeast(1)))
                        continue
                    }
                }
            }

            val cvMatch = CHAPTER_VERSE_REGEX.find(part)
            if (cvMatch != null && curBookId != null) {
                val ch = cvMatch.groupValues[1].toIntOrNull()
                val vs = cvMatch.groupValues[2].toIntOrNull() ?: 1
                val maxCh = chapterCountMap[curBookId] ?: 0
                if (ch != null && ch in 1..maxCh) {
                    curChapter = ch
                    results.add(CrossRefTarget(part, curBookId, ch, vs.coerceAtLeast(1)))
                    continue
                }
            }

            val vMatch = VERSE_ONLY_REGEX.find(part)
            if (vMatch != null && curBookId != null && curChapter != null) {
                val vs = vMatch.groupValues[1].toIntOrNull() ?: 1
                val maxCh = chapterCountMap[curBookId] ?: 0
                if (curChapter in 1..maxCh) {
                    results.add(CrossRefTarget(part, curBookId, curChapter, vs.coerceAtLeast(1)))
                }
            }
        }

        return results
    }
}
