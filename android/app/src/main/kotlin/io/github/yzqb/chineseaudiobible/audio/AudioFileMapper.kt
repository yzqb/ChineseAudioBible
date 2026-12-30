package io.github.yzqb.chineseaudiobible.audio

object AudioFileMapper {

    private val STANDARD_NAME_REGEX = Regex("""^(\d{2})_(\d{3})\.mp3$""", RegexOption.IGNORE_CASE)

    fun formatAudioFileName(bookId: Int, chapter: Int): String =
        "%02d_%03d.mp3".format(bookId, chapter)

    fun resolveToCanonicalFileName(fileName: String): String? {
        val base = fileName.substringAfterLast('/').substringAfterLast('\\').trim()
        STANDARD_NAME_REGEX.matchEntire(base)?.let { m ->
            val bookId = m.groupValues[1].toIntOrNull() ?: return null
            val chapter = m.groupValues[2].toIntOrNull() ?: return null
            if (bookId in 1..66 && chapter in 1..150) {
                return formatAudioFileName(bookId, chapter)
            }
        }
        return null
    }

    fun parseBookIdFromCanonical(fileName: String): Int? {
        val m = STANDARD_NAME_REGEX.matchEntire(fileName) ?: return null
        return m.groupValues[1].toIntOrNull()
    }
}
