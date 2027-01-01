package io.github.yzqb.chineseaudiobible.ui

import android.app.Application
import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.yzqb.chineseaudiobible.AudioBibleApp
import io.github.yzqb.chineseaudiobible.audio.PackStatus
import io.github.yzqb.chineseaudiobible.data.db.verseKey
import io.github.yzqb.chineseaudiobible.data.model.AppSettings
import io.github.yzqb.chineseaudiobible.data.model.AppThemeMode
import io.github.yzqb.chineseaudiobible.data.model.AudioDownloadSource
import io.github.yzqb.chineseaudiobible.data.model.Book
import io.github.yzqb.chineseaudiobible.data.model.BookmarkItem
import io.github.yzqb.chineseaudiobible.data.model.ChapterInfo
import io.github.yzqb.chineseaudiobible.data.model.ColorPaletteStyle
import io.github.yzqb.chineseaudiobible.data.model.PageMarginSize
import io.github.yzqb.chineseaudiobible.data.model.ScriptureFontWeight
import io.github.yzqb.chineseaudiobible.data.model.SearchResult
import io.github.yzqb.chineseaudiobible.data.model.SearchScope
import io.github.yzqb.chineseaudiobible.data.model.Testament
import io.github.yzqb.chineseaudiobible.data.model.Verse
import io.github.yzqb.chineseaudiobible.player.PlaybackUiState
import io.github.yzqb.chineseaudiobible.player.SleepTimerMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReadingJumpOrigin(
    val bookId: Int,
    val bookNameSc: String,
    val bookNameTc: String,
    val chapter: Int,
    val verse: Int
) {
    fun label(isTraditional: Boolean): String {
        val name = if (isTraditional) bookNameTc else bookNameSc
        return "$name $chapter:$verse"
    }
}

data class ReaderUiState(
    val isLoading: Boolean = true,
    val books: List<Book> = emptyList(),
    val currentBook: Book? = null,
    val currentChapter: Int = 1,
    val chapterInfo: ChapterInfo? = null,
    val verses: List<Verse> = emptyList(),
    val scrollToVerseRequest: Int? = null,
    val highlightedVerse: Int? = null,
    val hasCurrentChapterAudio: Boolean = false,
    val jumpBackStack: List<ReadingJumpOrigin> = emptyList()
)

data class SearchUiState(
    val query: String = "",
    val scope: SearchScope = SearchScope.All,
    val includeFootnotes: Boolean = false,
    val bookmarksOnly: Boolean = false,
    val isSearching: Boolean = false,
    val totalCount: Int = 0,
    val results: List<SearchResult> = emptyList()
) {
    val hasActiveFilters: Boolean
        get() = scope != SearchScope.All || includeFootnotes || bookmarksOnly
}

class BibleViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AudioBibleApp
    private val bibleDb = app.bibleDatabase
    private val userDb = app.userDataDatabase
    private val prefs = app.userPreferences
    private val audioManager = app.audioPackManager
    private val player = app.playerController

    val settings: StateFlow<AppSettings> = prefs.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings()
    )

    val playbackState: StateFlow<PlaybackUiState> = player.state
    val bookmarks: StateFlow<List<BookmarkItem>> = userDb.bookmarks
    val otPackStatus: StateFlow<PackStatus> = audioManager.otStatus
    val ntPackStatus: StateFlow<PackStatus> = audioManager.ntStatus
    val missingAudioEvents = player.missingAudioEvents

    private val _readerState = MutableStateFlow(ReaderUiState())
    val readerState: StateFlow<ReaderUiState> = _readerState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private var searchJob: Job? = null
    private var highlightClearJob: Job? = null

    var settingsScrollIndex: Int = 0
        private set
    var settingsScrollOffset: Int = 0
        private set

    fun saveSettingsScrollPosition(index: Int, offset: Int) {
        settingsScrollIndex = index.coerceAtLeast(0)
        settingsScrollOffset = offset.coerceAtLeast(0)
    }

    init {
        viewModelScope.launch {
            val books = bibleDb.getAllBooks()
            val initialSettings = prefs.settingsFlow.first()
            applyAppLocale(initialSettings.isTraditional)
            _readerState.update { it.copy(books = books) }
            loadChapter(
                bookId = initialSettings.lastBookId,
                chapter = initialSettings.lastChapter,
                scrollToVerse = initialSettings.lastVerse.takeIf { it > 1 },
                highlightVerse = null,
                persistLocation = false,
                initialPositionMs = initialSettings.lastPositionMs,
                initialPlaybackSpeed = initialSettings.playbackSpeed
            )
            userDb.refreshBookmarks()
        }

        viewModelScope.launch {
            player.chapterChangedEvents.collect { (bookId, chapter) ->
                val curReader = _readerState.value
                val curPb = playbackState.value
                val wasFollowing = curReader.currentBook?.id == curPb.playingBookId &&
                    curReader.currentChapter == curPb.playingChapter
                if (wasFollowing) {
                    loadChapter(bookId, chapter, scrollToVerse = 1, highlightVerse = null)
                }
            }
        }

        viewModelScope.launch {
            otPackStatus.collect { refreshCurrentAudioFlag() }
        }
        viewModelScope.launch {
            ntPackStatus.collect { refreshCurrentAudioFlag() }
        }
        viewModelScope.launch {
            bookmarks.collect {
                if (_searchState.value.bookmarksOnly && _searchState.value.query.isNotBlank()) {
                    triggerSearch(debounceMs = 0L)
                }
            }
        }
    }

    fun loadChapter(
        bookId: Int,
        chapter: Int,
        scrollToVerse: Int? = null,
        highlightVerse: Int? = null,
        persistLocation: Boolean = true,
        initialPositionMs: Long = 0L,
        initialPlaybackSpeed: Float? = null
    ) {
        viewModelScope.launch {
            val books = _readerState.value.books.ifEmpty { bibleDb.getAllBooks() }
            val book = books.firstOrNull { it.id == bookId } ?: books.firstOrNull() ?: return@launch
            val safeChapter = chapter.coerceIn(1, book.chapterCount)
            val info = bibleDb.getChapterInfo(book.id, safeChapter)
            val verses = bibleDb.getVerses(book.id, safeChapter)
            val hasAudio = audioManager.hasChapterAudio(book.id, safeChapter)

            _readerState.update {
                it.copy(
                    isLoading = false,
                    books = books,
                    currentBook = book,
                    currentChapter = safeChapter,
                    chapterInfo = info,
                    verses = verses,
                    scrollToVerseRequest = scrollToVerse,
                    highlightedVerse = highlightVerse,
                    hasCurrentChapterAudio = hasAudio
                )
            }

            player.hydrateChapterPreview(
                bookId = book.id,
                chapter = safeChapter,
                durationMs = info?.durationMs ?: 0L,
                savedPositionMs = initialPositionMs,
                playbackSpeed = initialPlaybackSpeed
            )

            if (persistLocation) {
                prefs.saveReadingLocation(book.id, safeChapter, scrollToVerse ?: 1)
            }

            highlightClearJob?.cancel()
            if (highlightVerse != null) {
                highlightClearJob = viewModelScope.launch {
                    delay(4500L)
                    _readerState.update {
                        if (it.highlightedVerse == highlightVerse) it.copy(highlightedVerse = null) else it
                    }
                }
            }
        }
    }

    fun saveVisibleVerse(verse: Int) {
        val st = _readerState.value
        val bid = st.currentBook?.id ?: return
        viewModelScope.launch {
            prefs.saveReadingLocation(bid, st.currentChapter, verse)
        }
    }

    fun clearHighlightedVerse() {
        highlightClearJob?.cancel()
        _readerState.update { it.copy(highlightedVerse = null) }
    }

    fun consumeScrollToVerseRequest() {
        _readerState.update { it.copy(scrollToVerseRequest = null) }
    }

    fun jumpToCrossRef(fromVerse: Verse, targetBookId: Int, targetChapter: Int, targetVerse: Int) {
        val currentBook = _readerState.value.currentBook
        if (currentBook != null) {
            val origin = ReadingJumpOrigin(
                bookId = fromVerse.bookId,
                bookNameSc = currentBook.nameSc,
                bookNameTc = currentBook.nameTc,
                chapter = fromVerse.chapter,
                verse = fromVerse.verse
            )
            _readerState.update { state ->
                val updated = (state.jumpBackStack + origin).takeLast(12)
                state.copy(jumpBackStack = updated)
            }
        }
        loadChapter(
            bookId = targetBookId,
            chapter = targetChapter,
            scrollToVerse = targetVerse,
            highlightVerse = targetVerse
        )
    }

    fun returnToPreviousJumpOrigin() {
        val stack = _readerState.value.jumpBackStack
        val origin = stack.lastOrNull() ?: return
        _readerState.update { it.copy(jumpBackStack = stack.dropLast(1)) }
        loadChapter(
            bookId = origin.bookId,
            chapter = origin.chapter,
            scrollToVerse = origin.verse,
            highlightVerse = origin.verse
        )
    }

    fun clearJumpBackStack() {
        _readerState.update { it.copy(jumpBackStack = emptyList()) }
    }

    fun goToPreviousChapter(syncAudio: Boolean = true) {
        val state = _readerState.value
        val pb = playbackState.value
        val wasPlayingOrBuffering = pb.isPlaying || pb.isBuffering
        val playingBookId = pb.playingBookId
        val playingChapter = pb.playingChapter
        val anchorToAudio = syncAudio && wasPlayingOrBuffering && playingBookId != null && playingChapter != null
        val baseBookId = if (anchorToAudio) playingBookId else state.currentBook?.id ?: return
        val baseChapter = if (anchorToAudio) playingChapter else state.currentChapter
        val baseBook = state.books.firstOrNull { it.id == baseBookId } ?: state.currentBook ?: return
        val target: Pair<Int, Int> = if (baseChapter > 1) {
            baseBook.id to (baseChapter - 1)
        } else if (baseBook.id > 1) {
            val prevBook = state.books.firstOrNull { it.id == baseBook.id - 1 } ?: return
            prevBook.id to prevBook.chapterCount
        } else {
            return
        }
        if (syncAudio && !wasPlayingOrBuffering && pb.playingBookId != null) {
            player.stopAndReset()
        }
        loadChapter(target.first, target.second, scrollToVerse = 1)
        if (syncAudio && wasPlayingOrBuffering) {
            player.playChapterOrSeek(target.first, target.second, 0L, settings.value.isTraditional, autoPlay = true)
        }
    }

    fun goToNextChapter(syncAudio: Boolean = true) {
        val state = _readerState.value
        val pb = playbackState.value
        val wasPlayingOrBuffering = pb.isPlaying || pb.isBuffering
        val playingBookId = pb.playingBookId
        val playingChapter = pb.playingChapter
        val anchorToAudio = syncAudio && wasPlayingOrBuffering && playingBookId != null && playingChapter != null
        val baseBookId = if (anchorToAudio) playingBookId else state.currentBook?.id ?: return
        val baseChapter = if (anchorToAudio) playingChapter else state.currentChapter
        val baseBook = state.books.firstOrNull { it.id == baseBookId } ?: state.currentBook ?: return
        val target: Pair<Int, Int> = if (baseChapter < baseBook.chapterCount) {
            baseBook.id to (baseChapter + 1)
        } else if (baseBook.id < 66) {
            (baseBook.id + 1) to 1
        } else {
            return
        }
        if (syncAudio && !wasPlayingOrBuffering && pb.playingBookId != null) {
            player.stopAndReset()
        }
        loadChapter(target.first, target.second, scrollToVerse = 1)
        if (syncAudio && wasPlayingOrBuffering) {
            player.playChapterOrSeek(target.first, target.second, 0L, settings.value.isTraditional, autoPlay = true)
        }
    }

    fun jumpToPlayingChapter() {
        val pb = playbackState.value
        val bid = pb.playingBookId ?: return
        val ch = pb.playingChapter ?: return
        val targetVerse = pb.activeVerse?.coerceAtLeast(1) ?: 1
        loadChapter(bid, ch, scrollToVerse = targetVerse, highlightVerse = null)
    }

    fun hasBookAudio(bookId: Int): Boolean = audioManager.hasBookAudio(bookId)

    private fun refreshCurrentAudioFlag() {
        val st = _readerState.value
        val bid = st.currentBook?.id ?: return
        val hasAudio = audioManager.hasChapterAudio(bid, st.currentChapter)
        _readerState.update { it.copy(hasCurrentChapterAudio = hasAudio) }
    }

    // Playback actions
    fun togglePlayPause() {
        val st = _readerState.value
        val bid = st.currentBook?.id ?: return
        player.togglePlayPause(bid, st.currentChapter, settings.value.isTraditional)
    }

    fun playFromVerse(verse: Verse, forcePlay: Boolean = false) {
        clearHighlightedVerse()
        viewModelScope.launch {
            prefs.savePlaybackLocation(verse.bookId, verse.chapter, verse.verse, verse.startMs)
        }
        val shouldAutoPlay = forcePlay || playbackState.value.isPlaying
        player.playChapterOrSeek(
            bookId = verse.bookId,
            chapter = verse.chapter,
            seekMs = verse.startMs,
            isTraditional = settings.value.isTraditional,
            autoPlay = shouldAutoPlay
        )
    }

    fun playFromSuperscription(info: ChapterInfo, forcePlay: Boolean = false) {
        clearHighlightedVerse()
        val start = info.superscriptionStartMs ?: 0L
        val shouldAutoPlay = forcePlay || playbackState.value.isPlaying
        player.playChapterOrSeek(
            bookId = info.bookId,
            chapter = info.chapter,
            seekMs = start,
            isTraditional = settings.value.isTraditional,
            autoPlay = shouldAutoPlay
        )
    }

    fun seekTo(ms: Long) = player.seekTo(ms)

    fun seekBackward() {
        player.seekBy(-settings.value.seekIncrementSeconds * 1000L)
    }

    fun seekForward() {
        player.seekBy(settings.value.seekIncrementSeconds * 1000L)
    }

    fun setPlaybackSpeed(speed: Float) = player.setPlaybackSpeed(speed)
    fun setSleepTimer(mode: SleepTimerMode) = player.setSleepTimer(mode)

    // Bookmarks
    fun toggleBookmark(bookId: Int, chapter: Int, verse: Int, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val added = userDb.toggleBookmark(bookId, chapter, verse)
            onResult(added)
        }
    }

    fun removeBookmark(id: Long) {
        viewModelScope.launch { userDb.removeBookmark(id) }
    }

    fun restoreBookmark(item: BookmarkItem) {
        viewModelScope.launch { userDb.restoreBookmark(item) }
    }

    fun removeBookmarks(ids: Collection<Long>) {
        viewModelScope.launch { userDb.removeBookmarks(ids) }
    }

    // Search
    fun updateSearchQuery(query: String) {
        _searchState.update { it.copy(query = query) }
        triggerSearch(debounceMs = 200L)
    }

    fun updateSearchScope(scope: SearchScope) {
        _searchState.update { it.copy(scope = scope) }
        triggerSearch(debounceMs = 0L)
    }

    fun toggleSearchIncludeFootnotes() {
        _searchState.update { it.copy(includeFootnotes = !it.includeFootnotes) }
        triggerSearch(debounceMs = 0L)
    }

    fun toggleSearchBookmarksOnly() {
        _searchState.update { it.copy(bookmarksOnly = !it.bookmarksOnly) }
        triggerSearch(debounceMs = 0L)
    }

    fun clearSearchFilters() {
        _searchState.update {
            it.copy(
                scope = SearchScope.All,
                includeFootnotes = false,
                bookmarksOnly = false
            )
        }
        triggerSearch(debounceMs = 0L)
    }

    private fun triggerSearch(debounceMs: Long = 200L) {
        searchJob?.cancel()
        val st = _searchState.value
        val q = st.query.trim()
        if (q.isEmpty()) {
            _searchState.update { it.copy(isSearching = false, totalCount = 0, results = emptyList()) }
            return
        }
        val bookmarkKeys = if (st.bookmarksOnly) {
            bookmarks.value.mapTo(HashSet()) { verseKey(it.bookId, it.chapter, it.verse) }
        } else {
            null
        }
        searchJob = viewModelScope.launch {
            _searchState.update { it.copy(isSearching = true) }
            if (debounceMs > 0L) delay(debounceMs)
            val resp = bibleDb.searchVerses(
                query = q,
                scope = st.scope,
                includeFootnotes = st.includeFootnotes,
                bookmarkedKeys = bookmarkKeys
            )
            _searchState.update {
                it.copy(
                    isSearching = false,
                    totalCount = resp.totalCount,
                    results = resp.results
                )
            }
        }
    }

    // Settings
    fun setTraditional(isTc: Boolean) {
        applyAppLocale(isTc)
        viewModelScope.launch { prefs.setTraditional(isTc) }
    }

    private fun applyAppLocale(isTc: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = app.getSystemService(LocaleManager::class.java)
            val tag = if (isTc) "zh-Hant" else "zh-Hans"
            if (lm != null && lm.applicationLocales.toLanguageTags() != tag) {
                lm.applicationLocales = LocaleList.forLanguageTags(tag)
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefs.setUseDynamicColor(enabled) }
    }

    fun setPaletteStyle(style: ColorPaletteStyle) {
        viewModelScope.launch { prefs.setPaletteStyle(style) }
    }

    fun setAudioSource(source: AudioDownloadSource) {
        val changed = settings.value.audioSource != source
        viewModelScope.launch { prefs.setAudioSource(source) }
        if (changed) {
            audioManager.switchSourceIfDownloading(source)
        }
    }

    fun setSeekIncrementSeconds(seconds: Int) {
        viewModelScope.launch { prefs.setSeekIncrementSeconds(seconds) }
    }

    fun setFontSizeSp(sp: Float) {
        viewModelScope.launch { prefs.setFontSizeSp(sp) }
    }

    fun setFontWeight(weight: ScriptureFontWeight) {
        viewModelScope.launch { prefs.setFontWeight(weight) }
    }

    fun setLineHeightMultiplier(mult: Float) {
        viewModelScope.launch { prefs.setLineHeightMultiplier(mult) }
    }

    fun setPageMargin(margin: PageMarginSize) {
        viewModelScope.launch { prefs.setPageMargin(margin) }
    }

    fun resetTypographyDefaults() {
        viewModelScope.launch {
            prefs.setFontSizeSp(18f)
            prefs.setFontWeight(ScriptureFontWeight.NORMAL)
            prefs.setLineHeightMultiplier(1.4f)
            prefs.setPageMargin(PageMarginSize.MEDIUM)
        }
    }

    fun setShowProperNameUnderline(show: Boolean) {
        viewModelScope.launch { prefs.setShowProperNameUnderline(show) }
    }

    fun setShowCrossRefs(show: Boolean) {
        viewModelScope.launch { prefs.setShowCrossRefs(show) }
    }

    fun setAutoContinueNextChapter(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoContinueNextChapter(enabled) }
    }

    fun setAutoScrollToActiveVerse(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoScrollToActiveVerse(enabled) }
    }

    fun setKeepScreenOnWhilePlaying(enabled: Boolean) {
        viewModelScope.launch { prefs.setKeepScreenOnWhilePlaying(enabled) }
    }

    // Audio pack management
    fun startPackDownload(testament: Testament) {
        audioManager.startDownload(testament, settings.value.audioSource)
    }

    fun pausePackDownload(testament: Testament) {
        audioManager.pauseDownload(testament)
    }

    fun deletePack(testament: Testament) {
        audioManager.deletePack(testament)
    }
}
