package io.github.yzqb.chineseaudiobible.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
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

enum class SleepTimerOption(val minutes: Int?) {
    OFF(null),
    MIN_15(15),
    MIN_30(30),
    MIN_45(45),
    MIN_60(60),
    END_OF_CHAPTER(0)
}

data class PlaybackUiState(
    val playingBookId: Int? = null,
    val playingChapter: Int? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val activeVerse: Int? = null,
    val playbackSpeed: Float = 1.0f,
    val sleepOption: SleepTimerOption = SleepTimerOption.OFF,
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
    private var lastPersistTime = 0L

    private var cachedSpans: List<VerseTimeSpan> = emptyList()
    private var cachedSupStart: Long? = null
    private var cachedSupEnd: Long? = null
    private var booksCache: List<Book> = emptyList()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val _missingAudioEvents = MutableSharedFlow<Testament>(extraBufferCapacity = 1)
    val missingAudioEvents: SharedFlow<Testament> = _missingAudioEvents.asSharedFlow()

    private val _chapterChangedEvents = MutableSharedFlow<Pair<Int, Int>>(extraBufferCapacity = 1)
    val chapterChangedEvents: SharedFlow<Pair<Int, Int>> = _chapterChangedEvents.asSharedFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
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
                if (mc != null && mc.isConnected) {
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

    fun playChapterOrSeek(
        bookId: Int,
        chapter: Int,
        seekMs: Long? = null,
        isTraditional: Boolean
    ) {
        scope.launch {
            val file = audioPackManager.getChapterAudioFile(bookId, chapter)
            if (file == null) {
                _missingAudioEvents.tryEmit(AudioPackConfig.testamentForBook(bookId))
                return@launch
            }
            val mc = ensureConnected()
            val cur = _state.value
            val sameChapter = cur.playingBookId == bookId && cur.playingChapter == chapter && mc.mediaItemCount > 0

            if (!sameChapter) {
                loadChapterMetadata(bookId, chapter)
                val book = getBooks().firstOrNull { it.id == bookId }
                val bookTitle = book?.name(isTraditional) ?: "圣经"
                val unit = if (bookId == 19) "篇" else "章"
                val chapterTitle = "$bookTitle 第 $chapter $unit"
                val artist = if (isTraditional) "中文和合本有聲聖經" else "中文和合本有声圣经"

                val item = MediaItem.Builder()
                    .setUri(Uri.fromFile(file))
                    .setMediaId("${bookId}_$chapter")
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(chapterTitle)
                            .setArtist(artist)
                            .setAlbumTitle(bookTitle)
                            .build()
                    )
                    .build()

                val chInfo = bibleDatabase.getChapterInfo(bookId, chapter)
                mc.setMediaItem(item, seekMs ?: 0L)
                mc.prepare()
                _state.update {
                    it.copy(
                        playingBookId = bookId,
                        playingChapter = chapter,
                        positionMs = seekMs ?: 0L,
                        durationMs = chInfo?.durationMs ?: 0L
                    )
                }
            } else if (seekMs != null) {
                mc.seekTo(seekMs.coerceAtLeast(0L))
            }

            mc.play()
            persistCurrentPosition()
        }
    }

    fun togglePlayPause(currentViewBookId: Int, currentViewChapter: Int, isTraditional: Boolean) {
        scope.launch {
            val cur = _state.value
            val mc = controller
            if (mc != null && mc.isConnected && cur.playingBookId == currentViewBookId && cur.playingChapter == currentViewChapter && mc.mediaItemCount > 0) {
                if (mc.isPlaying) {
                    mc.pause()
                } else {
                    if (mc.playbackState == Player.STATE_ENDED) {
                        mc.seekTo(0L)
                    }
                    mc.play()
                }
            } else {
                val settings = userPreferences.settingsFlow.first()
                val resumeMs = if (settings.lastBookId == currentViewBookId && settings.lastChapter == currentViewChapter) {
                    settings.lastPositionMs
                } else {
                    0L
                }
                playChapterOrSeek(currentViewBookId, currentViewChapter, resumeMs, isTraditional)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
        persistCurrentPosition()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        controller?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
        scope.launch { userPreferences.setPlaybackSpeed(clamped) }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepJob?.cancel()
        sleepJob = null
        when (option) {
            SleepTimerOption.OFF -> {
                _state.update { it.copy(sleepOption = SleepTimerOption.OFF, sleepRemainingMs = 0L) }
            }
            SleepTimerOption.END_OF_CHAPTER -> {
                _state.update { it.copy(sleepOption = SleepTimerOption.END_OF_CHAPTER, sleepRemainingMs = 0L) }
            }
            else -> {
                val totalMs = (option.minutes ?: 15) * 60_000L
                val deadline = System.currentTimeMillis() + totalMs
                _state.update { it.copy(sleepOption = option, sleepRemainingMs = totalMs) }
                sleepJob = scope.launch {
                    while (isActive) {
                        val rem = deadline - System.currentTimeMillis()
                        if (rem <= 0L) {
                            controller?.pause()
                            _state.update { it.copy(sleepOption = SleepTimerOption.OFF, sleepRemainingMs = 0L) }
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
            if (cur.sleepOption == SleepTimerOption.END_OF_CHAPTER) {
                setSleepTimer(SleepTimerOption.OFF)
                return@launch
            }
            val settings = userPreferences.settingsFlow.first()
            if (!settings.autoContinueNextChapter) return@launch

            val bid = cur.playingBookId ?: return@launch
            val ch = cur.playingChapter ?: return@launch
            val next = findNextChapter(bid, ch) ?: return@launch
            val (nextBook, nextCh) = next
            if (audioPackManager.getChapterAudioFile(nextBook, nextCh) != null) {
                _chapterChangedEvents.tryEmit(nextBook to nextCh)
                playChapterOrSeek(nextBook, nextCh, 0L, settings.isTraditional)
            }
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

    fun release() {
        pollJob?.cancel()
        sleepJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
    }
}
