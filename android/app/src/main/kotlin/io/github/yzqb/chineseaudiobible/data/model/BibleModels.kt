package io.github.yzqb.chineseaudiobible.data.model

enum class Testament(val code: String) {
    OT("OT"),
    NT("NT");

    fun label(isTraditional: Boolean): String = when (this) {
        OT -> if (isTraditional) "舊約" else "旧约"
        NT -> if (isTraditional) "新約" else "新约"
    }
}

enum class BibleDivision(
    val bookIds: IntRange,
    val labelSc: String,
    val labelTc: String,
    val testament: Testament
) {
    PENTATEUCH(1..5, "摩西五经", "摩西五經", Testament.OT),
    HISTORY(6..17, "历史书", "歷史書", Testament.OT),
    POETRY_WISDOM(18..22, "诗歌智慧书", "詩歌智慧書", Testament.OT),
    MAJOR_PROPHETS(23..27, "大先知书", "大先知書", Testament.OT),
    MINOR_PROPHETS(28..39, "小先知书", "小先知書", Testament.OT),
    GOSPELS(40..43, "福音书", "福音書", Testament.NT),
    ACTS(44..44, "使徒行传", "使徒行傳", Testament.NT),
    PAULINE_EPISTLES(45..57, "保罗书信", "保羅書信", Testament.NT),
    GENERAL_EPISTLES(58..65, "普通书信", "普通書信", Testament.NT),
    REVELATION(66..66, "启示录", "啟示錄", Testament.NT);

    fun label(isTraditional: Boolean): String = if (isTraditional) labelTc else labelSc
}

sealed interface SearchScope {
    data object All : SearchScope
    data class ByTestament(val testament: Testament) : SearchScope
    data class ByDivision(val division: BibleDivision) : SearchScope
    data class ByBook(val bookId: Int) : SearchScope
}

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class ColorPaletteStyle {
    STANDARD,
    EYE_CARE
}

enum class AudioDownloadSource {
    GITHUB,
    GH_PROXY
}

enum class ScriptureFontWeight(val weightValue: Int) {
    NORMAL(400),
    MEDIUM(500),
    SEMI_BOLD(600);

    fun label(isTraditional: Boolean): String = when (this) {
        NORMAL -> if (isTraditional) "標準" else "标准"
        MEDIUM -> if (isTraditional) "較粗" else "较粗"
        SEMI_BOLD -> "粗"
    }
}

enum class PageMarginSize(
    val startDp: Int,
    val endDp: Int,
    val highlightHorizontalDp: Int
) {
    NARROW(16, 16, 4),
    MEDIUM(24, 24, 8),
    WIDE(36, 36, 16);

    fun label(isTraditional: Boolean): String = when (this) {
        NARROW -> "窄"
        MEDIUM -> if (isTraditional) "適中" else "适中"
        WIDE -> if (isTraditional) "寬" else "宽"
    }
}

data class Book(
    val id: Int,
    val code: String,
    val testament: Testament,
    val nameSc: String,
    val nameTc: String,
    val abbrSc: String,
    val abbrTc: String,
    val chapterCount: Int
) {
    fun name(isTraditional: Boolean): String = if (isTraditional) nameTc else nameSc
    fun abbr(isTraditional: Boolean): String = if (isTraditional) abbrTc else abbrSc
}

data class ChapterInfo(
    val id: Int,
    val bookId: Int,
    val chapter: Int,
    val audioFile: String,
    val durationMs: Long,
    val verseCount: Int,
    val superscriptionSc: String?,
    val superscriptionTc: String?,
    val superscriptionStartMs: Long?,
    val superscriptionEndMs: Long?,
    val sectionHeaderSc: String?,
    val sectionHeaderTc: String?
) {
    fun superscription(isTraditional: Boolean): String? = if (isTraditional) superscriptionTc else superscriptionSc
    fun sectionHeader(isTraditional: Boolean): String? = if (isTraditional) sectionHeaderTc else sectionHeaderSc
}

data class Verse(
    val id: Int,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val verseLabel: String = verse.toString(),
    val textSc: String,
    val textTc: String,
    val richSc: String,
    val richTc: String,
    val isParagraphStart: Boolean,
    val isPoetry: Boolean,
    val stanzaBreakBefore: Boolean,
    val crossRefSc: String?,
    val crossRefTc: String?,
    val speakerSc: String?,
    val speakerTc: String?,
    val footnotesSc: List<String>,
    val footnotesTc: List<String>,
    val startMs: Long,
    val endMs: Long
) {
    fun text(isTraditional: Boolean): String = if (isTraditional) textTc else textSc
    fun rich(isTraditional: Boolean): String = if (isTraditional) richTc else richSc
    fun crossRef(isTraditional: Boolean): String? = if (isTraditional) crossRefTc else crossRefSc
    fun speaker(isTraditional: Boolean): String? = if (isTraditional) speakerTc else speakerSc
    fun footnotes(isTraditional: Boolean): List<String> = if (isTraditional) footnotesTc else footnotesSc
}

data class BookmarkItem(
    val id: Long,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val createdAt: Long,
    val bookNameSc: String = "",
    val bookNameTc: String = "",
    val textSc: String = "",
    val textTc: String = ""
) {
    fun bookName(isTraditional: Boolean): String = if (isTraditional) bookNameTc else bookNameSc
    fun text(isTraditional: Boolean): String = if (isTraditional) textTc else textSc
}

data class SearchResult(
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val bookNameSc: String,
    val bookNameTc: String,
    val textSc: String,
    val textTc: String,
    val footnotesSc: List<String> = emptyList(),
    val footnotesTc: List<String> = emptyList()
) {
    fun bookName(isTraditional: Boolean): String = if (isTraditional) bookNameTc else bookNameSc
    fun text(isTraditional: Boolean): String = if (isTraditional) textTc else textSc
    fun footnotes(isTraditional: Boolean): List<String> = if (isTraditional) footnotesTc else footnotesSc
}

data class SearchResponse(
    val totalCount: Int,
    val results: List<SearchResult>
)

data class AppSettings(
    val isTraditional: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
    val paletteStyle: ColorPaletteStyle = ColorPaletteStyle.STANDARD,
    val audioSource: AudioDownloadSource = AudioDownloadSource.GITHUB,
    val fontSizeSp: Float = 18f,
    val fontWeight: ScriptureFontWeight = ScriptureFontWeight.NORMAL,
    val lineHeightMultiplier: Float = 1.4f,
    val pageMargin: PageMarginSize = PageMarginSize.MEDIUM,
    val showProperNameUnderline: Boolean = true,
    val showCrossRefs: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val seekIncrementSeconds: Int = 10,
    val autoContinueNextChapter: Boolean = true,
    val autoScrollToActiveVerse: Boolean = true,
    val keepScreenOnWhilePlaying: Boolean = true,
    val lastBookId: Int = 1,
    val lastChapter: Int = 1,
    val lastVerse: Int = 1,
    val lastPositionMs: Long = 0L
) {
    /** Maps user-facing 1.0x..2.0x spacing to safe CJK visual line height (1.25em..2.15em). */
    fun effectiveLineHeightSp(): Float {
        val visualMult = 1.25f + (lineHeightMultiplier.coerceIn(1.0f, 2.0f) - 1.0f) * 0.90f
        return fontSizeSp * visualMult
    }
}
