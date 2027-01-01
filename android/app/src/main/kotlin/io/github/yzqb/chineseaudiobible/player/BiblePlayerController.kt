package io.github.yzqb.chineseaudiobible.player

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import io.github.yzqb.chineseaudiobible.audio.AudioLoadException
import io.github.yzqb.chineseaudiobible.audio.AudioLoadFailureReason
import io.github.yzqb.chineseaudiobible.audio.AudioPackConfig
import io.github.yzqb.chineseaudiobible.audio.AudioPackManager
import io.github.yzqb.chineseaudiobible.data.db.BibleDatabase
import io.github.yzqb.chineseaudiobible.data.model.Book
import io.github.yzqb.chineseaudiobible.data.model.Testament
import io.github.yzqb.chineseaudiobible.data.prefs.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface SleepTimerMode {
    data object Off : SleepTimerMode
    data object EndOfChapter : SleepTimerMode
    data class Minutes(val minutes: Int) : SleepTimerMode
}

data class AudioLoadErrorEvent(
    val testament: Testament,
    val reason: AudioLoadFailureReason
)

data class PlaybackUiState(
    val playingBookId: Int? = null,
    val playingChapter: Int? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeVerse: Int? = null,
    val playbackSpeed: Float = 1.0f,
    val sleepMode: SleepTimerMode = SleepTimerMode.Off,
    val sleepRemainingMs: Long = 0L
)

class BiblePlayerController(
    private val context: Context,
    private val bibleDatabase: BibleDatabase,
    private val audioPackManager: AudioPackManager,
    private val userPreferences: UserPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controller: MediaController? = null
    private var pollJob: Job? = null
    private var sleepJob: Job? = null
    private var chapterLoadJob: Job? = null
    private var lastPersistTime = 0L

    private var cachedSpans: List<VerseTimeSpan> = emptyList()
    private var cachedSupStart: Long? = null
    private var cachedSupEnd: Long? = null
    private var booksCache: List<Book> = emptyList()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val _missingAudioEvents = MutableSharedFlow<AudioLoadErrorEvent>(extraBufferCapacity = 1)
    val missingAudioEvents: SharedFlow<AudioLoadErrorEvent> = _missingAudioEvents.asSharedFlow()

    private val _chapterChangedEvents = MutableSharedFlow<Pair<Int, Int>>(extraBufferCapacity = 1)
    val chapterChangedEvents: SharedFlow<Pair<Int, Int>> = _chapterChangedEvents.asSharedFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (_state.value.isBuffering || (controller?.mediaItemCount ?: 0) == 0) {
                return
            }
            _state.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) {
                persistCurrentPosition()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                handleChapterEnded()
            }
        }
    }

    suspend fun ensureConnected(): MediaController {
        controller?.let { if (it.isConnected) return it }
        val token = SessionToken(context, ComponentName(context, BiblePlaybackService::class.java))
        val mc = MediaController.Builder(context, token).buildAsync().await()
        mc.addListener(playerListener)
        controller = mc
        val settings = userPreferences.settingsFlow.first()
        mc.setPlaybackSpeed(settings.playbackSpeed)
        _state.update { it.copy(playbackSpeed = settings.playbackSpeed) }
        startPolling()
        return mc
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && mc.isConnected && !_state.value.isBuffering && mc.mediaItemCount > 0) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    val active = VerseTimestampLocator.locateActiveVerse(
                        positionMs = pos,
                        spans = cachedSpans,
                        superscriptionStartMs = cachedSupStart,
                        superscriptionEndMs = cachedSupEnd
                    )
                    _state.update {
                        it.copy(
                            isPlaying = mc.isPlaying,
                            positionMs = pos,
                            durationMs = dur,
                            activeVerse = active
                        )
                    }
                    val now = System.currentTimeMillis()
                    if (mc.isPlaying && now - lastPersistTime >= 5000L) {
                        lastPersistTime = now
                        persistCurrentPosition()
                    }
                }
                delay(100L)
            }
        }
    }

    fun hydrateChapterPreview(
        bookId: Int,
        chapter: Int,
        durationMs: Long,
        savedPositionMs: Long,
        playbackSpeed: Float? = null
    ) {
        val cur = _state.value
        val hasLoadedSession = cur.isPlaying || cur.isBuffering || (controller?.mediaItemCount ?: 0) > 0
        if (hasLoadedSession) {
            if (playbackSpeed != null) {
                _state.update { it.copy(playbackSpeed = playbackSpeed) }
            }
            return
        }
        val safeDur = durationMs.coerceAtLeast(0L)
        val safePos = if (safeDur > 0L) {
            savedPositionMs.coerceIn(0L, safeDur)
        } else {
            savedPositionMs.coerceAtLeast(0L)
        }
        _state.update {
            it.copy(
                playingBookId = bookId,
                playingChapter = chapter,
                isPlaying = false,
                isBuffering = false,
                positionMs = safePos,
                durationMs = safeDur,
                activeVerse = null,
                playbackSpeed = playbackSpeed ?: it.playbackSpeed
            )
        }
    }

    fun stopAndReset() {
        chapterLoadJob?.cancel()
        chapterLoadJob = null
        controller?.let { mc ->
            if (mc.isConnected) {
                mc.stop()
                mc.clearMediaItems()
            }
        }
        audioPackManager.setActivePlayingChapter(null, null)
        _state.update {
            it.copy(
                playingBookId = null,
                playingChapter = null,
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
                activeVerse = null
            )
        }
    }

    fun playChapterOrSeek(
        bookId: Int,
        chapter: Int,
        seekMs: Long? = null,
        isTraditional: Boolean,
        autoPlay: Boolean = true
    ) {
        chapterLoadJob?.cancel()
        val prevState = _state.value
        val switchingChapter = prevState.playingBookId != bookId || prevState.playingChapter != chapter
        val targetMs = (seekMs ?: 0L).coerceAtLeast(0L)

        // Stop old chapter audio immediately when switching playback to another chapter,
        // even before the new chapter finishes resolving or downloading.
        if (switchingChapter) {
            controller?.let { mc ->
                if (mc.isConnected) {
                    mc.stop()
                    mc.clearMediaItems()
                }
            }
            audioPackManager.setActivePlayingChapter(null, null)
        }

        chapterLoadJob = scope.launch {
            val settings = userPreferences.settingsFlow.first()
            val chInfo = bibleDatabase.getChapterInfo(bookId, chapter)
            var uri = audioPackManager.getChapterAudioUri(bookId, chapter)
            if (uri == null) {
                // Tier 3: online stream-into-cache (shows buffering indicator while fetching ~450 KB)
                _state.update {
                    it.copy(
                        playingBookId = bookId,
                        playingChapter = chapter,
                        isBuffering = true,
                        isPlaying = false,
                        positionMs = targetMs,
                        durationMs = chInfo?.durationMs ?: 0L,
                        activeVerse = null
                    )
                }
                val fetched = audioPackManager.resolveOrFetchChapterAudio(
                    bookId = bookId,
                    chapter = chapter,
                    source = settings.audioSource
                )
                uri = fetched.getOrNull()
                if (uri == null) {
                    _state.update {
                        it.copy(
                            playingBookId = null,
                            playingChapter = null,
                            isBuffering = false,
                            isPlaying = false,
                            positionMs = 0L,
                            durationMs = 0L,
                            activeVerse = null
                        )
                    }
                    val reason = (fetched.exceptionOrNull() as? AudioLoadException)?.reason
                        ?: AudioLoadFailureReason.FAILED
                    _missingAudioEvents.tryEmit(
                        AudioLoadErrorEvent(
                            testament = AudioPackConfig.testamentForBook(bookId),
                            reason = reason
                        )
                    )
                    return@launch
                }
            }

            val mc = ensureConnected()
            val cur = _state.value
            val sameChapter = !switchingChapter &&
                cur.playingBookId == bookId &&
                cur.playingChapter == chapter &&
                mc.mediaItemCount > 0 &&
                !cur.isBuffering

            audioPackManager.setActivePlayingChapter(bookId, chapter)

            if (!sameChapter) {
                loadChapterMetadata(bookId, chapter)
                val book = getBooks().firstOrNull { it.id == bookId }
                val bookTitle = book?.name(isTraditional) ?: "圣经"
                val unit = if (bookId == 19) "篇" else "章"
                val chapterTitle = "$bookTitle 第 $chapter $unit"
                val artist = if (isTraditional) "中文和合本有聲聖經" else "中文和合本有声圣经"

                val item = MediaItem.Builder()
                    .setUri(uri)
                    .setMediaId("${bookId}_$chapter")
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(chapterTitle)
                            .setArtist(artist)
                            .setAlbumTitle(bookTitle)
                            .build()
                    )
                    .build()

                mc.playWhenReady = autoPlay
                mc.setMediaItem(item, targetMs)
                mc.prepare()
                val active = VerseTimestampLocator.locateActiveVerse(
                    positionMs = targetMs,
                    spans = cachedSpans,
                    superscriptionStartMs = cachedSupStart,
                    superscriptionEndMs = cachedSupEnd
                )
                _state.update {
                    it.copy(
                        playingBookId = bookId,
                        playingChapter = chapter,
                        positionMs = targetMs,
                        durationMs = chInfo?.durationMs ?: 0L,
                        activeVerse = active,
                        isPlaying = autoPlay,
                        isBuffering = false
                    )
                }
            } else if (seekMs != null) {
                mc.seekTo(targetMs)
                val active = VerseTimestampLocator.locateActiveVerse(
                    positionMs = targetMs,
                    spans = cachedSpans,
                    superscriptionStartMs = cachedSupStart,
                    superscriptionEndMs = cachedSupEnd
                )
                _state.update {
                    it.copy(
                        positionMs = targetMs,
                        activeVerse = active,
                        isBuffering = false
                    )
                }
            } else {
                _state.update { it.copy(isBuffering = false) }
            }

            if (autoPlay) {
                mc.play()
            }
            persistCurrentPosition()

            // Silently pre-cache next chapter when playing online without offline pack
            if (!audioPackManager.hasOfflinePackForChapter(bookId, chapter)) {
                findNextChapter(bookId, chapter)?.let { (nextBook, nextCh) ->
                    audioPackManager.prefetchChapterAsync(nextBook, nextCh, settings.audioSource)
                }
            }
        }
    }

    fun togglePlayPause(currentViewBookId: Int, currentViewChapter: Int, isTraditional: Boolean) {
        scope.launch {
            val cur = _state.value
            if (cur.isBuffering) {
                stopAndReset()
                return@launch
            }
            val mc = controller
            if (mc != null && mc.isConnected && mc.isPlaying) {
                mc.pause()
                return@launch
            }
            if (mc != null && mc.isConnected && cur.playingBookId != null && mc.mediaItemCount > 0) {
                if (mc.playbackState == Player.STATE_ENDED) {
                    mc.seekTo(0L)
                }
                mc.play()
            } else {
                val resumeMs = if (
                    cur.playingBookId == currentViewBookId &&
                    cur.playingChapter == currentViewChapter &&
                    cur.positionMs > 0L
                ) {
                    cur.positionMs
                } else {
                    val settings = userPreferences.settingsFlow.first()
                    if (settings.lastBookId == currentViewBookId && settings.lastChapter == currentViewChapter) {
                        settings.lastPositionMs
                    } else {
                        0L
                    }
                }
                playChapterOrSeek(currentViewBookId, currentViewChapter, resumeMs, isTraditional)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val cur = _state.value
        val maxDur = cur.durationMs.takeIf { it > 0L }
        val clamped = if (maxDur != null) {
            positionMs.coerceIn(0L, maxDur)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        val mc = controller
        if (mc != null && mc.isConnected && mc.mediaItemCount > 0) {
            mc.seekTo(clamped)
        }
        _state.update { it.copy(positionMs = clamped) }
        persistCurrentPosition()
    }

    fun seekBy(deltaMs: Long) {
        val cur = _state.value
        val maxDur = cur.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (cur.positionMs + deltaMs).coerceIn(0L, maxDur)
        seekTo(target)
    }

    fun skipToPreviousChapter() {
        scope.launch {
            val cur = _state.value
            val bid = cur.playingBookId ?: return@launch
            val ch = cur.playingChapter ?: return@launch
            val prev = findPreviousChapter(bid, ch) ?: return@launch
            val wasPlaying = (controller?.isPlaying ?: cur.isPlaying) || cur.isBuffering
            val settings = userPreferences.settingsFlow.first()
            _chapterChangedEvents.tryEmit(prev)
            if (wasPlaying) {
                playChapterOrSeek(prev.first, prev.second, 0L, settings.isTraditional, autoPlay = true)
            } else {
                stopAndReset()
            }
        }
    }

    fun skipToNextChapter() {
        scope.launch {
            val cur = _state.value
            val bid = cur.playingBookId ?: return@launch
            val ch = cur.playingChapter ?: return@launch
            val next = findNextChapter(bid, ch) ?: return@launch
            val wasPlaying = (controller?.isPlaying ?: cur.isPlaying) || cur.isBuffering
            val settings = userPreferences.settingsFlow.first()
            _chapterChangedEvents.tryEmit(next)
            if (wasPlaying) {
                playChapterOrSeek(next.first, next.second, 0L, settings.isTraditional, autoPlay = true)
            } else {
                stopAndReset()
            }
        }
    }

    private suspend fun findPreviousChapter(bookId: Int, chapter: Int): Pair<Int, Int>? {
        val books = getBooks()
        return if (chapter > 1) {
            bookId to (chapter - 1)
        } else {
            val prevBook = books.firstOrNull { it.id == bookId - 1 } ?: return null
            prevBook.id to prevBook.chapterCount
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = (kotlin.math.round(speed * 20f) / 20f).coerceIn(0.5f, 3.0f)
        controller?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
        scope.launch { userPreferences.setPlaybackSpeed(clamped) }
    }

    fun setSleepTimer(mode: SleepTimerMode) {
        sleepJob?.cancel()
        sleepJob = null
        when (mode) {
            SleepTimerMode.Off -> {
                _state.update { it.copy(sleepMode = SleepTimerMode.Off, sleepRemainingMs = 0L) }
            }
            SleepTimerMode.EndOfChapter -> {
                _state.update { it.copy(sleepMode = SleepTimerMode.EndOfChapter, sleepRemainingMs = 0L) }
            }
            is SleepTimerMode.Minutes -> {
                val safeMins = mode.minutes.coerceIn(1, 360)
                val totalMs = safeMins * 60_000L
                val deadline = System.currentTimeMillis() + totalMs
                _state.update { it.copy(sleepMode = SleepTimerMode.Minutes(safeMins), sleepRemainingMs = totalMs) }
                sleepJob = scope.launch {
                    while (isActive) {
                        val rem = deadline - System.currentTimeMillis()
                        if (rem <= 0L) {
                            controller?.pause()
                            _state.update { it.copy(sleepMode = SleepTimerMode.Off, sleepRemainingMs = 0L) }
                            break
                        }
                        _state.update { it.copy(sleepRemainingMs = rem) }
                        delay(1000L)
                    }
                }
            }
        }
    }

    private fun handleChapterEnded() {
        scope.launch {
            val cur = _state.value
            if (cur.sleepMode == SleepTimerMode.EndOfChapter) {
                setSleepTimer(SleepTimerMode.Off)
                return@launch
            }
            val settings = userPreferences.settingsFlow.first()
            if (!settings.autoContinueNextChapter) return@launch

            val bid = cur.playingBookId ?: return@launch
            val ch = cur.playingChapter ?: return@launch
            val next = findNextChapter(bid, ch) ?: return@launch
            val (nextBook, nextCh) = next
            _chapterChangedEvents.tryEmit(nextBook to nextCh)
            playChapterOrSeek(nextBook, nextCh, 0L, settings.isTraditional)
        }
    }

    private suspend fun findNextChapter(bookId: Int, chapter: Int): Pair<Int, Int>? {
        val books = getBooks()
        val book = books.firstOrNull { it.id == bookId } ?: return null
        return if (chapter < book.chapterCount) {
            bookId to (chapter + 1)
        } else {
            val nextBook = books.firstOrNull { it.id == bookId + 1 } ?: return null
            nextBook.id to 1
        }
    }

    private suspend fun loadChapterMetadata(bookId: Int, chapter: Int) {
        val info = bibleDatabase.getChapterInfo(bookId, chapter)
        val verses = bibleDatabase.getVerses(bookId, chapter)
        cachedSpans = verses.map { VerseTimeSpan(it.verse, it.startMs, it.endMs) }
        cachedSupStart = info?.superscriptionStartMs
        cachedSupEnd = info?.superscriptionEndMs
    }

    private suspend fun getBooks(): List<Book> {
        if (booksCache.isEmpty()) {
            booksCache = bibleDatabase.getAllBooks()
        }
        return booksCache
    }

    private fun persistCurrentPosition() {
        val cur = _state.value
        val bid = cur.playingBookId ?: return
        val ch = cur.playingChapter ?: return
        val pos = controller?.currentPosition ?: cur.positionMs
        scope.launch {
            userPreferences.savePlaybackLocation(bid, ch, cur.activeVerse, pos)
        }
    }

    fun onTaskRemoved() {
        persistCurrentPosition()
        chapterLoadJob?.cancel()
        chapterLoadJob = null
        pollJob?.cancel()
        pollJob = null
        sleepJob?.cancel()
        sleepJob = null
        controller?.let { mc ->
            mc.removeListener(playerListener)
            mc.release()
        }
        controller = null
        audioPackManager.setActivePlayingChapter(null, null)
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                sleepMode = SleepTimerMode.Off,
                sleepRemainingMs = 0L
            )
        }
    }

    fun release() {
        pollJob?.cancel()
        sleepJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
    }
}
