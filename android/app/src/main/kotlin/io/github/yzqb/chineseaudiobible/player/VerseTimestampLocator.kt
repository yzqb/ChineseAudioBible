package io.github.yzqb.chineseaudiobible.player

data class VerseTimeSpan(
    val verse: Int,
    val startMs: Long,
    val endMs: Long
)

object VerseTimestampLocator {

    fun locateActiveVerse(
        positionMs: Long,
        spans: List<VerseTimeSpan>,
        superscriptionStartMs: Long? = null,
        superscriptionEndMs: Long? = null
    ): Int? {
        if (spans.isEmpty()) return null

        if (superscriptionStartMs != null && superscriptionEndMs != null) {
            if (positionMs in superscriptionStartMs until spans.first().startMs) {
                return 0
            }
        }

        if (positionMs < spans.first().startMs) {
            return null
        }

        var lo = 0
        var hi = spans.lastIndex
        var ans = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (spans[mid].startMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return spans[ans].verse
    }
}
