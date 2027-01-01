package io.github.yzqb.chineseaudiobible.ui.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yzqb.chineseaudiobible.audio.AudioLoadFailureReason
import io.github.yzqb.chineseaudiobible.audio.PackStatus
import io.github.yzqb.chineseaudiobible.data.model.AppSettings
import io.github.yzqb.chineseaudiobible.data.model.BibleDivision
import io.github.yzqb.chineseaudiobible.data.model.Book
import io.github.yzqb.chineseaudiobible.data.model.PageMarginSize
import io.github.yzqb.chineseaudiobible.data.model.Testament
import io.github.yzqb.chineseaudiobible.data.model.Verse
import io.github.yzqb.chineseaudiobible.player.PlaybackUiState
import io.github.yzqb.chineseaudiobible.player.SleepTimerMode
import io.github.yzqb.chineseaudiobible.ui.BibleViewModel
import io.github.yzqb.chineseaudiobible.ui.components.ExpressiveConnectedButtonGroup
import io.github.yzqb.chineseaudiobible.ui.components.JustifiedScriptureText
import io.github.yzqb.chineseaudiobible.ui.components.SwipeableSnackbarHost
import io.github.yzqb.chineseaudiobible.ui.components.WavyMediaScrubber
import io.github.yzqb.chineseaudiobible.ui.components.preventSheetDismissUntilTopGesture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin

// Unified Material 3 vertical clearance between floating media dock and reading content / floating pills
private val DockTopClearance = 12.dp

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class
)
@Composable
fun ReaderScreen(
    viewModel: BibleViewModel,
    isForeground: Boolean = true,
    onRequestNotificationPermission: () -> Unit = {},
    onOpenSearch: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val readerState by viewModel.readerState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val otPackStatus by viewModel.otPackStatus.collectAsStateWithLifecycle()
    val ntPackStatus by viewModel.ntPackStatus.collectAsStateWithLifecycle()

    val isTc = settings.isTraditional
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    var showBookPicker by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var selectedVerseForActions by remember { mutableStateOf<Verse?>(null) }
    var selectedFootnotesVerse by remember { mutableStateOf<Verse?>(null) }
    var missingAudioSnackbarTestament by remember { mutableStateOf<Testament?>(null) }
    var playerDockHeightPx by remember { mutableIntStateOf(0) }
    var readerBoxBottomY by remember { mutableFloatStateOf(0f) }
    var dockSlotBottomY by remember { mutableFloatStateOf(0f) }

    val dockBottomInsetPx = if (readerBoxBottomY > 0f && dockSlotBottomY > 0f) {
        (readerBoxBottomY - dockSlotBottomY).roundToInt().coerceAtLeast(0)
    } else {
        0
    }
    val dockOccludedPx = if (playerDockHeightPx > 0) {
        playerDockHeightPx + dockBottomInsetPx
    } else {
        0
    }

    val prevChapterTarget = remember(
        readerState.books,
        readerState.currentBook,
        readerState.currentChapter,
        isTc
    ) {
        resolvePreviousChapterTarget(
            books = readerState.books,
            currentBook = readerState.currentBook,
            currentChapter = readerState.currentChapter,
            isTraditional = isTc
        )
    }
    val nextChapterTarget = remember(
        readerState.books,
        readerState.currentBook,
        readerState.currentChapter,
        isTc
    ) {
        resolveNextChapterTarget(
            books = readerState.books,
            currentBook = readerState.currentBook,
            currentChapter = readerState.currentChapter,
            isTraditional = isTc
        )
    }

    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var autoScrollPausedByDrag by remember { mutableStateOf(false) }

    // System Back returns to previous cross-reference origin before exiting the app
    BackHandler(enabled = isForeground && readerState.jumpBackStack.isNotEmpty()) {
        viewModel.returnToPreviousJumpOrigin()
    }

    val topAppBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    LaunchedEffect(readerState.currentBook?.id, readerState.currentChapter) {
        topAppBarScrollBehavior.state.heightOffset = 0f
    }

    // Boundary pull-to-chapter physics state (synchronous drag tracking + M3 spring rebound)
    val density = LocalDensity.current
    val maxVisualPullPx = with(density) { 98.dp.toPx() }
    val triggerVisualPx = with(density) { 62.dp.toPx() }
    val pullDampK = maxVisualPullPx * 0.85f
    fun dampedPull(raw: Float): Float {
        if (raw == 0f) return 0f
        val sign = if (raw > 0f) 1f else -1f
        val absRaw = abs(raw)
        return sign * maxVisualPullPx * (absRaw / (absRaw + pullDampK))
    }

    var gestureCanPullTop by remember { mutableStateOf(false) }
    var gestureCanPullBottom by remember { mutableStateOf(false) }
    var rawPullPx by remember { mutableFloatStateOf(0f) }
    var pullOffsetPx by remember { mutableFloatStateOf(0f) }
    var pullHapticArmed by remember { mutableStateOf(false) }
    var pullReboundJob by remember { mutableStateOf<Job?>(null) }

    // Directional chapter entrance animation triggered by pull-to-chapter
    var pendingSlideDirection by remember { mutableIntStateOf(0) }
    val chapterEntranceOffset = remember { Animatable(0f) }
    val chapterEntranceAlpha = remember { Animatable(1f) }
    val slideDistancePx = with(density) { 36.dp.toPx() }
    val defaultSpatialFloat = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val fastSpatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val fastEffectsFloat = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    LaunchedEffect(readerState.currentBook?.id, readerState.currentChapter) {
        val dir = pendingSlideDirection
        if (dir != 0) {
            pendingSlideDirection = 0
            chapterEntranceOffset.snapTo(dir * slideDistancePx)
            chapterEntranceAlpha.snapTo(0.35f)
            launch { chapterEntranceOffset.animateTo(0f, animationSpec = fastSpatialFloat) }
            launch { chapterEntranceAlpha.animateTo(1f, animationSpec = fastEffectsFloat) }
        }
    }

    val prevTargetState by rememberUpdatedState(prevChapterTarget)
    val nextTargetState by rememberUpdatedState(nextChapterTarget)

    // Auto-hide bottom player dock when paused and scrolling down through scripture
    var isPlayerDockVisible by remember { mutableStateOf(true) }
    val isPlayingState by rememberUpdatedState(playback.isPlaying)
    val hideThresholdPx = with(density) { 28.dp.toPx() }
    val showThresholdPx = with(density) { 20.dp.toPx() }
    val playerDockScrollConnection = remember(hideThresholdPx, showThresholdPx) {
        var scrollAccum = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (abs(pullOffsetPx) > 0.5f) return Offset.Zero
                if (isPlayingState) {
                    scrollAccum = 0f
                    if (!isPlayerDockVisible) isPlayerDockVisible = true
                    return Offset.Zero
                }
                val dy = consumed.y
                if (dy != 0f) {
                    if ((dy < 0f && scrollAccum > 0f) || (dy > 0f && scrollAccum < 0f)) {
                        scrollAccum = 0f
                    }
                    scrollAccum += dy
                    if (scrollAccum < -hideThresholdPx && isPlayerDockVisible) {
                        isPlayerDockVisible = false
                        scrollAccum = 0f
                    } else if (scrollAccum > showThresholdPx && !isPlayerDockVisible) {
                        isPlayerDockVisible = true
                        scrollAccum = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(playback.isPlaying, readerState.currentBook?.id, readerState.currentChapter) {
        isPlayerDockVisible = true
    }

    LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 32) {
            isPlayerDockVisible = true
        }
    }

    val bookmarkedKeys = remember(bookmarks) {
        bookmarks.map { Triple(it.bookId, it.chapter, it.verse) }.toSet()
    }

    val isPlayingCurrentChapter =
        playback.playingBookId == readerState.currentBook?.id &&
            playback.playingChapter == readerState.currentChapter
    val activeVerseNum = if (isPlayingCurrentChapter) playback.activeVerse else null

    val headerOffset = if (readerState.chapterInfo?.superscription(isTc) != null) 2 else 1

    // Deterministic visibility check: is the active reading verse currently inside the viewport?
    val activeVerseTargetIndex by remember(activeVerseNum, readerState.verses, headerOffset) {
        derivedStateOf {
            val vNum = activeVerseNum ?: return@derivedStateOf null
            if (vNum == 0) return@derivedStateOf 1
            val idx = readerState.verses.indexOfFirst { it.verse == vNum }
            if (idx >= 0) idx + headerOffset else null
        }
    }

    val overscrollChapterConnection = remember(maxVisualPullPx, triggerVisualPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                // Reverse drag while pulling down at top -> smoothly push back toward 0
                if (rawPullPx > 0f && available.y < 0f) {
                    val consumedY = available.y.coerceAtLeast(-rawPullPx)
                    rawPullPx = (rawPullPx + consumedY).coerceAtLeast(0f)
                    pullOffsetPx = dampedPull(rawPullPx)
                    if (pullOffsetPx < triggerVisualPx * 0.85f) pullHapticArmed = false
                    return Offset(0f, consumedY)
                }
                // Reverse drag while pulling up at bottom -> smoothly push back toward 0
                if (rawPullPx < 0f && available.y > 0f) {
                    val consumedY = available.y.coerceAtMost(-rawPullPx)
                    rawPullPx = (rawPullPx + consumedY).coerceAtMost(0f)
                    pullOffsetPx = dampedPull(rawPullPx)
                    if (abs(pullOffsetPx) < triggerVisualPx * 0.85f) pullHapticArmed = false
                    return Offset(0f, consumedY)
                }
                // Continue pulling in the active pull direction directly before parent consumes
                if (rawPullPx > 0f && available.y > 0f && prevTargetState != null) {
                    rawPullPx += available.y
                    pullOffsetPx = dampedPull(rawPullPx)
                    if (pullOffsetPx >= triggerVisualPx && !pullHapticArmed) {
                        pullHapticArmed = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    return Offset(0f, available.y)
                }
                if (rawPullPx < 0f && available.y < 0f && nextTargetState != null) {
                    rawPullPx += available.y
                    pullOffsetPx = dampedPull(rawPullPx)
                    if (abs(pullOffsetPx) >= triggerVisualPx && !pullHapticArmed) {
                        pullHapticArmed = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                // If normal scrolling happened during this gesture, lock out boundary pull until next touch-down
                if (abs(consumed.y) > 0.5f && rawPullPx == 0f) {
                    gestureCanPullTop = false
                    gestureCanPullBottom = false
                    return Offset.Zero
                }
                if (available.y > 0f && gestureCanPullTop && !listState.canScrollBackward && prevTargetState != null) {
                    rawPullPx += available.y
                    pullOffsetPx = dampedPull(rawPullPx)
                    if (pullOffsetPx >= triggerVisualPx && !pullHapticArmed) {
                        pullHapticArmed = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    return Offset(0f, available.y)
                }
                if (available.y < 0f && gestureCanPullBottom && !listState.canScrollForward && nextTargetState != null) {
                    rawPullPx += available.y
                    pullOffsetPx = dampedPull(rawPullPx)
                    if (abs(pullOffsetPx) >= triggerVisualPx && !pullHapticArmed) {
                        pullHapticArmed = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                // Absorb fling velocity whenever boundary pull was active so the list does not jitter
                return if (abs(pullOffsetPx) > 0.5f) available else Velocity.Zero
            }
        }
    }

    LaunchedEffect(isDragged) {
        if (isDragged && isPlayingCurrentChapter) {
            autoScrollPausedByDrag = true
        }
    }

    val isActiveVerseVisible by remember(listState, activeVerseTargetIndex, isPlayerDockVisible, dockOccludedPx) {
        derivedStateOf {
            val target = activeVerseTargetIndex ?: return@derivedStateOf true
            val layoutInfo = listState.layoutInfo
            val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
                ?: return@derivedStateOf false
            val minVisiblePx = with(density) { 120.dp.toPx() }.toInt()
            val dockPx = if (isPlayerDockVisible) dockOccludedPx else 0
            val safeBottom = (layoutInfo.viewportEndOffset - dockPx).coerceAtLeast(minVisiblePx)
            val itemTop = item.offset
            val itemBottom = item.offset + item.size
            itemBottom > layoutInfo.viewportStartOffset && itemTop < safeBottom
        }
    }

    // Re-enable auto-scroll automatically when the active verse scrolls back into view
    LaunchedEffect(isActiveVerseVisible) {
        if (isActiveVerseVisible && !isDragged) {
            autoScrollPausedByDrag = false
        }
    }

    LaunchedEffect(Unit) {
        viewModel.missingAudioEvents.collect { errorEvent ->
            val testament = errorEvent.testament
            val label = testament.label(isTc)
            val msg = when (errorEvent.reason) {
                AudioLoadFailureReason.NO_NETWORK -> if (isTc) {
                    "目前無網路連線，無法載入${label}音訊"
                } else {
                    "当前无网络连接，无法加载${label}音频"
                }
                AudioLoadFailureReason.TIMEOUT -> if (isTc) {
                    "${label}音訊載入逾時，請檢查網路或切換線路"
                } else {
                    "${label}音频加载超时，请检查网络或切换线路"
                }
                AudioLoadFailureReason.FAILED -> if (isTc) {
                    "無法載入${label}音訊，請檢查網路或切換線路"
                } else {
                    "无法加载${label}音频，请检查网络或切换线路"
                }
            }
            val action = if (isTc) "去設定" else "去设置"
            missingAudioSnackbarTestament = testament
            val res = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = action,
                duration = SnackbarDuration.Long
            )
            if (missingAudioSnackbarTestament == testament) {
                missingAudioSnackbarTestament = null
            }
            if (res == SnackbarResult.ActionPerformed) {
                onOpenSettings()
            }
        }
    }

    LaunchedEffect(otPackStatus, ntPackStatus, readerState.hasCurrentChapterAudio) {
        val pending = missingAudioSnackbarTestament ?: return@LaunchedEffect
        val installed = when (pending) {
            Testament.OT -> otPackStatus is PackStatus.Installed
            Testament.NT -> ntPackStatus is PackStatus.Installed
        }
        if (installed || readerState.hasCurrentChapterAudio) {
            snackbarHostState.currentSnackbarData?.dismiss()
            missingAudioSnackbarTestament = null
        }
    }

    LaunchedEffect(readerState.scrollToVerseRequest, readerState.verses) {
        val targetVerse = readerState.scrollToVerseRequest ?: return@LaunchedEffect
        val idx = readerState.verses.indexOfFirst { it.verse == targetVerse }
        if (idx >= 0) {
            listState.scrollToItem((idx + headerOffset).coerceAtLeast(0))
            viewModel.consumeScrollToVerseRequest()
        } else if (targetVerse == 1 && readerState.verses.isNotEmpty()) {
            listState.scrollToItem(0)
            viewModel.consumeScrollToVerseRequest()
        }
    }

    // Persist reading position whenever scrolling settles
    LaunchedEffect(listState, readerState.verses, headerOffset) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { inProgress -> !inProgress }
            .collect {
                val verses = readerState.verses
                if (verses.isEmpty()) return@collect
                val firstVerseIdx = (listState.firstVisibleItemIndex - headerOffset).coerceIn(0, verses.lastIndex)
                viewModel.saveVisibleVerse(verses[firstVerseIdx].verse)
            }
    }

    // Auto-scroll smoothly to active verse while playing, using real measured dock top edge
    LaunchedEffect(
        activeVerseTargetIndex,
        isPlayingCurrentChapter,
        playback.isPlaying,
        settings.autoScrollToActiveVerse,
        isPlayerDockVisible,
        dockOccludedPx
    ) {
        if (!settings.autoScrollToActiveVerse || !isPlayingCurrentChapter || !playback.isPlaying) return@LaunchedEffect
        if (autoScrollPausedByDrag || isDragged) return@LaunchedEffect
        val target = activeVerseTargetIndex ?: return@LaunchedEffect
        val layoutInfo = listState.layoutInfo
        val minVisiblePx = with(density) { 120.dp.toPx() }.toInt()
        val dockPx = if (isPlayerDockVisible) dockOccludedPx else 0
        val safeBottom = (layoutInfo.viewportEndOffset - dockPx).coerceAtLeast(minVisiblePx)
        val topMarginPx = with(density) { 24.dp.toPx() }.toInt()
        val bottomMarginPx = with(density) { DockTopClearance.toPx() }.toInt()
        val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
        val availableHeight = (safeBottom - bottomMarginPx) - (layoutInfo.viewportStartOffset + topMarginPx)
        val comfortablyVisible = when {
            item == null -> false
            item.size > availableHeight -> {
                val maxTopOffset = layoutInfo.viewportStartOffset + topMarginPx +
                    with(density) { 48.dp.toPx() }.toInt()
                item.offset in layoutInfo.viewportStartOffset..maxTopOffset
            }
            else -> {
                item.offset >= layoutInfo.viewportStartOffset + topMarginPx &&
                    (item.offset + item.size) <= safeBottom - bottomMarginPx
            }
        }
        if (!comfortablyVisible) {
            val desiredTopOffset = (safeBottom * 0.20f).toInt()
            listState.animateScrollToItem(index = target, scrollOffset = -desiredTopOffset)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SwipeableSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 148.dp)
            )
        },
        topBar = {
            TopAppBar(
                scrollBehavior = topAppBarScrollBehavior,
                windowInsets = WindowInsets.statusBars,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    val bookName = readerState.currentBook?.name(isTc) ?: (if (isTc) "聖經" else "圣经")
                    val unit = if (readerState.currentBook?.id == 19) "篇" else "章"
                    val pickerDesc = if (isTc) "切換書卷與章節，目前 $bookName 第 ${readerState.currentChapter} $unit" else "切换书卷与章节，当前 $bookName 第 ${readerState.currentChapter} $unit"
                    Surface(
                        onClick = { showBookPicker = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.semantics {
                            role = Role.Button
                            contentDescription = pickerDesc
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$bookName · 第 ${readerState.currentChapter} $unit",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Rounded.ArrowDropDown,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenBookmarks) {
                        Icon(
                            Icons.Rounded.Bookmarks,
                            contentDescription = if (isTc) "書籤" else "书签"
                        )
                    }
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Rounded.Search, contentDescription = if (isTc) "搜尋" else "搜索")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = if (isTc) "設定" else "设置")
                    }
                }
            )
        }
    ) { innerPadding ->
        val animatedStartMargin by animateDpAsState(
            targetValue = settings.pageMargin.startDp.dp,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "reader_start_margin"
        )
        val animatedEndMargin by animateDpAsState(
            targetValue = settings.pageMargin.endDp.dp,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "reader_end_margin"
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .onGloballyPositioned { coords ->
                    readerBoxBottomY = coords.boundsInRoot().bottom
                }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val latestOrigin = readerState.jumpBackStack.lastOrNull()
                AnimatedVisibility(
                    visible = latestOrigin != null,
                    enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(),
                    exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut()
                ) {
                    latestOrigin?.let { origin ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.returnToPreviousJumpOrigin() }
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isTc) {
                                        "返回 ${origin.label(true)}"
                                    } else {
                                        "返回 ${origin.label(false)}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.clearJumpBackStack() }
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = if (isTc) "關閉" else "关闭",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                pullReboundJob?.cancel()
                                pullReboundJob = null
                                rawPullPx = 0f
                                pullOffsetPx = 0f
                                pullHapticArmed = false
                                gestureCanPullTop = !listState.canScrollBackward &&
                                    topAppBarScrollBehavior.state.heightOffset >= -1f &&
                                    prevTargetState != null
                                gestureCanPullBottom = !listState.canScrollForward &&
                                    nextTargetState != null

                                do {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                } while (event.changes.any { it.pressed })

                                val finalVisual = pullOffsetPx
                                val prevT = prevTargetState
                                val nextT = nextTargetState
                                rawPullPx = 0f
                                gestureCanPullTop = false
                                gestureCanPullBottom = false
                                pullHapticArmed = false

                                if (finalVisual >= triggerVisualPx && prevT != null) {
                                    pendingSlideDirection = -1
                                    pullOffsetPx = 0f
                                    viewModel.goToPreviousChapter(syncAudio = false)
                                } else if (finalVisual <= -triggerVisualPx && nextT != null) {
                                    pendingSlideDirection = 1
                                    pullOffsetPx = 0f
                                    viewModel.goToNextChapter(syncAudio = false)
                                } else if (abs(finalVisual) > 0.5f) {
                                    pullReboundJob = scope.launch {
                                        Animatable(finalVisual).animateTo(
                                            targetValue = 0f,
                                            animationSpec = defaultSpatialFloat
                                        ) {
                                            pullOffsetPx = value
                                        }
                                    }
                                } else {
                                    pullOffsetPx = 0f
                                }
                            }
                        }
                ) {
                val listBottomPadding = if (dockOccludedPx > 0) {
                    with(density) { dockOccludedPx.toDp() } + DockTopClearance
                } else {
                    176.dp + innerPadding.calculateBottomPadding()
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = pullOffsetPx + chapterEntranceOffset.value
                            alpha = chapterEntranceAlpha.value
                        }
                        .nestedScroll(overscrollChapterConnection)
                        .nestedScroll(playerDockScrollConnection),
                    contentPadding = PaddingValues(
                        start = 0.dp,
                        end = 0.dp,
                        top = 8.dp,
                        bottom = listBottomPadding
                    )
                ) {
                item(key = "chapter_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = animatedStartMargin, end = animatedEndMargin)
                    ) {
                        readerState.chapterInfo?.sectionHeader(isTc)?.let { hdr ->
                            Text(
                                text = hdr,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                }

                val chInfo = readerState.chapterInfo
                val supText = chInfo?.superscription(isTc)
                if (chInfo != null && supText != null) {
                    item(key = "superscription") {
                        val isSupActive = activeVerseNum == 0
                        val bg by animateColorAsState(
                            targetValue = if (isSupActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            label = "sup_bg"
                        )
                        Surface(
                            onClick = {
                                autoScrollPausedByDrag = false
                                viewModel.playFromSuperscription(chInfo)
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = bg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = animatedStartMargin, end = animatedEndMargin)
                                .padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = supText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                if (chInfo.superscriptionStartMs != null) {
                                    Icon(
                                        Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                items(
                    items = readerState.verses,
                    key = { it.id }
                ) { verse ->
                    val isActive = activeVerseNum == verse.verse
                    val isSearchHighlighted = readerState.highlightedVerse == verse.verse
                    val isBookmarked = Triple(verse.bookId, verse.chapter, verse.verse) in bookmarkedKeys
                    VerseItemRow(
                        verse = verse,
                        books = readerState.books,
                        settings = settings,
                        startMargin = animatedStartMargin,
                        endMargin = animatedEndMargin,
                        isActive = isActive,
                        isSearchHighlighted = isSearchHighlighted,
                        isBookmarked = isBookmarked,
                        onClick = {
                            autoScrollPausedByDrag = false
                            isPlayerDockVisible = true
                            if (playback.isPlaying) {
                                onRequestNotificationPermission()
                            }
                            viewModel.playFromVerse(verse)
                        },
                        onLongClick = { selectedVerseForActions = verse },
                        onOpenFootnotes = { selectedFootnotesVerse = verse },
                        onJumpCrossRef = { target ->
                            viewModel.jumpToCrossRef(
                                fromVerse = verse,
                                targetBookId = target.bookId,
                                targetChapter = target.chapter,
                                targetVerse = target.verse
                            )
                        }
                    )
                }
                }

                // Material 3 Expressive floating pull-to-previous-chapter pill (pure background, zero overlap)
                if (pullOffsetPx > 1f && prevChapterTarget != null) {
                    val gapHeightDp = with(density) { pullOffsetPx.toDp() }
                    val progress = (pullOffsetPx / triggerVisualPx).coerceIn(0f, 1f)
                    ExpressivePullChapterIndicator(
                        target = prevChapterTarget,
                        isTop = true,
                        progress = progress,
                        isReady = pullOffsetPx >= triggerVisualPx,
                        isTraditional = isTc,
                        gapHeightDp = gapHeightDp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                    )
                }

                // Material 3 Expressive floating pull-to-next-chapter pill (aligned via measured dock top + DockTopClearance)
                if (pullOffsetPx < -1f && nextChapterTarget != null) {
                    val absPull = -pullOffsetPx
                    val gapHeightDp = with(density) { absPull.toDp() }
                    val progress = (absPull / triggerVisualPx).coerceIn(0f, 1f)
                    val pullBottomModifier = if (isPlayerDockVisible && dockOccludedPx > 0) {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = with(density) { dockOccludedPx.toDp() } + DockTopClearance)
                            .fillMaxWidth()
                    } else {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp)
                            .fillMaxWidth()
                    }
                    ExpressivePullChapterIndicator(
                        target = nextChapterTarget,
                        isTop = false,
                        progress = progress,
                        isReady = absPull >= triggerVisualPx,
                        isTraditional = isTc,
                        gapHeightDp = gapHeightDp,
                        modifier = pullBottomModifier
                    )
                }
                }
            }

            // 3-Row Podcast-Style Floating Audio Player Dock (auto-hides on scroll down while paused)
            AnimatedVisibility(
                visible = isPlayerDockVisible,
                enter = slideInVertically(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                ) { it + 80 } + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = slideOutVertically(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                ) { it + 80 } + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .onGloballyPositioned { coords ->
                        if (coords.size.height > 0) {
                            dockSlotBottomY = coords.boundsInRoot().bottom
                        }
                    }
            ) {
                val isPullingNextChapter = pullOffsetPx < -1f && nextChapterTarget != null
                FloatingAudioPlayerDock(
                    playback = playback,
                    seekIncrementSeconds = settings.seekIncrementSeconds,
                    isPlayingCurrentChapter = isPlayingCurrentChapter,
                    isTraditional = isTc,
                    showJumpToActive = !isPullingNextChapter && (
                        (isPlayingCurrentChapter && activeVerseTargetIndex != null && !isActiveVerseVisible) ||
                            (playback.playingBookId != null && !isPlayingCurrentChapter)
                        ),
                    onDockHeightChanged = { playerDockHeightPx = it },
                    onJumpToActive = {
                        autoScrollPausedByDrag = false
                        if (isPlayingCurrentChapter) {
                            val target = activeVerseTargetIndex ?: return@FloatingAudioPlayerDock
                            val layoutInfo = listState.layoutInfo
                            val minVisiblePx = with(density) { 120.dp.toPx() }.toInt()
                            val dockPx = if (isPlayerDockVisible) dockOccludedPx else 0
                            val safeBottom = (layoutInfo.viewportEndOffset - dockPx).coerceAtLeast(minVisiblePx)
                            val desiredTopOffset = (safeBottom * 0.20f).toInt()
                            scope.launch {
                                listState.animateScrollToItem(index = target, scrollOffset = -desiredTopOffset)
                            }
                        } else {
                            viewModel.jumpToPlayingChapter()
                        }
                    },
                    onSeekTo = { viewModel.seekTo(it) },
                    onPrevChapter = {
                        if (prevChapterTarget != null) {
                            pendingSlideDirection = -1
                        }
                        viewModel.goToPreviousChapter(syncAudio = true)
                    },
                    onSeekBack = { viewModel.seekBackward() },
                    onTogglePlay = {
                        autoScrollPausedByDrag = false
                        if (!playback.isPlaying) {
                            onRequestNotificationPermission()
                        }
                        viewModel.togglePlayPause()
                    },
                    onSeekForward = { viewModel.seekForward() },
                    onNextChapter = {
                        if (nextChapterTarget != null) {
                            pendingSlideDirection = 1
                        }
                        viewModel.goToNextChapter(syncAudio = true)
                    },
                    onOpenSpeed = { showSpeedSheet = true },
                    onOpenSleepTimer = { showSleepSheet = true }
                )
            }
        }
    }

    if (showBookPicker) {
        BookChapterPickerSheet(
            books = readerState.books,
            currentBookId = readerState.currentBook?.id ?: 1,
            currentChapter = readerState.currentChapter,
            isTraditional = isTc,
            onSelect = { bid, ch ->
                showBookPicker = false
                viewModel.loadChapter(bid, ch, scrollToVerse = 1)
            },
            onDismiss = { showBookPicker = false }
        )
    }

    // Independent Speed Control Sheet
    if (showSpeedSheet) {
        SpeedControlSheet(
            currentSpeed = playback.playbackSpeed,
            isTraditional = isTc,
            onSetSpeed = { viewModel.setPlaybackSpeed(it) },
            onDismiss = { showSpeedSheet = false }
        )
    }

    // Independent Sleep Timer Sheet (stays open on selection just like SpeedControlSheet)
    if (showSleepSheet) {
        SleepTimerSheet(
            sleepMode = playback.sleepMode,
            sleepRemainingMs = playback.sleepRemainingMs,
            isTraditional = isTc,
            onSelectMode = { mode -> viewModel.setSleepTimer(mode) },
            onDismiss = { showSleepSheet = false }
        )
    }

    selectedVerseForActions?.let { verse ->
        val isBookmarked = Triple(verse.bookId, verse.chapter, verse.verse) in bookmarkedKeys
        ModalBottomSheet(onDismissRequest = { selectedVerseForActions = null }) {
            val bookName = readerState.currentBook?.name(isTc).orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "$bookName ${verse.chapter}:${verse.verseLabel}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
                ListItem(
                    onClick = {
                        selectedVerseForActions = null
                        autoScrollPausedByDrag = false
                        onRequestNotificationPermission()
                        viewModel.playFromVerse(verse, forcePlay = true)
                    },
                    leadingContent = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) }
                ) {
                    Text(if (isTc) "從本節開始播放" else "从本节开始播放")
                }
                ListItem(
                    onClick = {
                        selectedVerseForActions = null
                        viewModel.toggleBookmark(verse.bookId, verse.chapter, verse.verse) { added ->
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (added) {
                                        if (isTc) "已添加書籤" else "已添加书签"
                                    } else {
                                        if (isTc) "已移除書籤" else "已移除书签"
                                    }
                                )
                            }
                        }
                    },
                    leadingContent = {
                        Icon(
                            if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null
                        )
                    }
                ) {
                    Text(
                        if (isBookmarked) {
                            if (isTc) "移除書籤" else "移除书签"
                        } else {
                            if (isTc) "添加書籤" else "添加书签"
                        }
                    )
                }
                ListItem(
                    onClick = {
                        selectedVerseForActions = null
                        val clipText = "$bookName ${verse.chapter}:${verse.verseLabel} ${verse.text(isTc)}"
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("scripture", clipText))
                        scope.launch {
                            snackbarHostState.showSnackbar(if (isTc) "已複製到剪貼簿" else "已复制到剪贴板")
                        }
                    },
                    leadingContent = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) }
                ) {
                    Text(if (isTc) "複製經文" else "复制经文")
                }
                if (verse.footnotes(isTc).isNotEmpty()) {
                    ListItem(
                        onClick = {
                            selectedVerseForActions = null
                            selectedFootnotesVerse = verse
                        },
                        leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) }
                    ) {
                        Text(if (isTc) "查看腳註" else "查看脚注")
                    }
                }
            }
        }
    }

    selectedFootnotesVerse?.let { verse ->
        ModalBottomSheet(onDismissRequest = { selectedFootnotesVerse = null }) {
            val bookName = readerState.currentBook?.name(isTc).orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "$bookName ${verse.chapter}:${verse.verseLabel} · " + if (isTc) "腳註" else "脚注",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(12.dp))
                val notes = verse.footnotes(isTc)
                val notePrefix = if (isTc) "註" else "注"
                notes.forEachIndexed { idx, note ->
                    val tag = if (notes.size <= 1) "[$notePrefix]" else "[$notePrefix${idx + 1}]"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "$tag $note",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
private fun VerseItemRow(
    verse: Verse,
    books: List<Book>,
    settings: AppSettings,
    startMargin: Dp,
    endMargin: Dp,
    isActive: Boolean,
    isSearchHighlighted: Boolean,
    isBookmarked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenFootnotes: () -> Unit,
    onJumpCrossRef: (CrossRefTarget) -> Unit
) {
    val isTc = settings.isTraditional
    val highlightAlpha by animateFloatAsState(
        targetValue = when {
            isActive -> 0.55f
            isSearchHighlighted -> 0.72f
            else -> 0f
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "verse_highlight_alpha"
    )
    val highlightBaseColor by animateColorAsState(
        targetValue = if (isSearchHighlighted && !isActive) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "verse_highlight_color"
    )

    val topSpacing = when {
        verse.stanzaBreakBefore -> 14.dp
        verse.isParagraphStart -> 10.dp
        else -> 2.dp
    }

    val selahColor = MaterialTheme.colorScheme.tertiary
    val footnoteColor = MaterialTheme.colorScheme.primary
    val verseNumColor by animateColorAsState(
        targetValue = when {
            isActive -> MaterialTheme.colorScheme.primary
            isSearchHighlighted -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f)
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "verse_num_color"
    )
    val richStr = verse.rich(isTc)

    val annotated = remember(
        richStr,
        settings.showProperNameUnderline,
        selahColor,
        footnoteColor,
        isTc
    ) {
        RichScriptureParser.buildVerseAnnotatedString(
            rich = richStr,
            showProperNameUnderline = settings.showProperNameUnderline,
            selahColor = selahColor,
            footnoteColor = footnoteColor,
            isTraditional = isTc
        )
    }

    // Bounded M3 container: touch ripple (state layer) and active/search highlight
    // share the exact same horizontally centered RoundedCornerShape(16.dp) bounds,
    // encompassing cross-refs, speaker labels (e.g. 新郎/新娘), inline superscript verse
    // numbers, scripture text, inline Selah/footnote markers, and the footnote action button.
    val animatedHighlightPad by animateDpAsState(
        targetValue = settings.pageMargin.highlightHorizontalDp.dp,
        label = "verse_highlight_pad"
    )
    val innerStartMargin = (startMargin - animatedHighlightPad).coerceAtLeast(8.dp)
    val innerEndMargin = (endMargin - animatedHighlightPad).coerceAtLeast(8.dp)
    val textStartPad = if (verse.isPoetry) (innerStartMargin + 10.dp) else innerStartMargin
    val highlightBgColor = if (highlightAlpha > 0.005f) {
        highlightBaseColor.copy(alpha = highlightAlpha)
    } else {
        Color.Transparent
    }

    val (verseAnnotated, prefixLen) = remember(
        verse.verseLabel,
        annotated,
        settings.fontSizeSp,
        verseNumColor,
        isActive,
        isSearchHighlighted,
        isBookmarked
    ) {
        RichScriptureParser.buildVerseWithInlineNumber(
            verseLabel = verse.verseLabel,
            body = annotated,
            bodyFontSizeSp = settings.fontSizeSp,
            verseNumColor = verseNumColor,
            isEmphasized = isActive || isSearchHighlighted,
            hasBookmarkPrefix = isBookmarked
        )
    }

    val bookmarkTint = MaterialTheme.colorScheme.tertiary
    val bookmarkInlineSize = RichScriptureParser.inlineVerseNumberSize(settings.fontSizeSp)
    val inlineBookmarkContent = remember(isBookmarked, bookmarkTint, bookmarkInlineSize) {
        if (!isBookmarked) {
            emptyMap()
        } else {
            mapOf(
                RichScriptureParser.INLINE_BOOKMARK_ID to InlineTextContent(
                    placeholder = Placeholder(
                        width = bookmarkInlineSize * 1.15f,
                        height = bookmarkInlineSize,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextTop
                    )
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = bookmarkTint,
                            modifier = Modifier.fillMaxSize(0.92f)
                        )
                    }
                }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topSpacing)
            .padding(horizontal = animatedHighlightPad)
            .clip(RoundedCornerShape(16.dp))
            .background(highlightBgColor)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = textStartPad,
                    end = innerEndMargin,
                    top = 7.dp,
                    bottom = 7.dp
                )
        ) {
            if (settings.showCrossRefs) {
                verse.crossRef(isTc)?.let { xref ->
                    val targets = remember(xref, verse.bookId, books) {
                        CrossRefParser.parse(xref, verse.bookId, books)
                    }
                    if (targets.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(bottom = 5.dp)
                        ) {
                            targets.forEach { target ->
                                Surface(
                                    onClick = { onJumpCrossRef(target) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = target.displayLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Icon(
                                            Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = xref,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }
            verse.speaker(isTc)?.let { sp ->
                Text(
                    text = sp,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }

            JustifiedScriptureText(
                text = verseAnnotated,
                fontSize = settings.fontSizeSp.sp,
                lineHeight = settings.effectiveLineHeightSp().sp,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight(settings.fontWeight.weightValue),
                justify = !verse.isPoetry,
                nonJustifiedPrefixLength = prefixLen,
                inlineContent = inlineBookmarkContent
            )
            if (verse.footnotes(isTc).isNotEmpty()) {
                TextButton(
                    onClick = onOpenFootnotes,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isTc) "查看 ${verse.footnotes(isTc).size} 條腳註" else "查看 ${verse.footnotes(isTc).size} 条脚注",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FloatingAudioPlayerDock(
    modifier: Modifier = Modifier,
    playback: PlaybackUiState,
    seekIncrementSeconds: Int,
    isPlayingCurrentChapter: Boolean,
    isTraditional: Boolean,
    showJumpToActive: Boolean,
    onDockHeightChanged: (Int) -> Unit = {},
    onJumpToActive: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPrevChapter: () -> Unit,
    onSeekBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekForward: () -> Unit,
    onNextChapter: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSleepTimer: () -> Unit
) {
    val hasChapterDuration = playback.playingBookId != null && playback.durationMs > 0L
    val hasLoadedAudio = hasChapterDuration && !playback.isBuffering
    val activePosMs = if (hasChapterDuration) playback.positionMs else 0L
    val activeDurMs = if (hasChapterDuration) playback.durationMs else 0L
    val canScrub = hasLoadedAudio
    val haptic = LocalHapticFeedback.current

    var isScrubbing by remember { mutableStateOf(false) }
    var isScrubCancelled by remember { mutableStateOf(false) }
    var scrubPreviewMs by remember { mutableLongStateOf(0L) }

    val displayedPosMs = if (isScrubbing && !isScrubCancelled) scrubPreviewMs else activePosMs

    val playCorner by animateDpAsState(
        targetValue = if (playback.isPlaying) 14.dp else 26.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "play_morph"
    )

    val scrubPillBg by animateColorAsState(
        targetValue = if (isScrubCancelled) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "scrub_pill_bg"
    )

    val showFloatingPill = isScrubbing || showJumpToActive
    val pillFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val pillScaleSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Unified M3 Expressive floating pill slot centered directly above the player dock:
        // - While scrubbing: two-stage cancel hint ("↑ 上滑取消跳转" -> "✕ 松开取消跳转")
        // - Otherwise when active playback is off-screen: clickable "回到播放位置" pill
        AnimatedVisibility(
            visible = showFloatingPill,
            enter = fadeIn(pillFadeSpec) +
                scaleIn(
                    initialScale = 0.88f,
                    animationSpec = pillScaleSpec
                ) +
                slideInVertically(
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
                ) { it / 2 },
            exit = fadeOut(pillFadeSpec) +
                scaleOut(
                    targetScale = 0.88f,
                    animationSpec = pillScaleSpec
                ) +
                slideOutVertically(
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
                ) { it / 2 }
        ) {
            AnimatedContent(
                targetState = isScrubbing,
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    (fadeIn(pillFadeSpec) + scaleIn(initialScale = 0.92f, animationSpec = pillScaleSpec)) togetherWith
                        (fadeOut(pillFadeSpec) + scaleOut(targetScale = 0.92f, animationSpec = pillScaleSpec))
                },
                label = "dock_floating_pill_mode"
            ) { scrubbingMode ->
                // Match exact capsule height & coordinates between clickable and non-clickable pills
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = DockTopClearance
                        )
                    ) {
                        if (scrubbingMode) {
                            Surface(
                                shape = CircleShape,
                                color = scrubPillBg,
                                tonalElevation = 4.dp,
                                shadowElevation = 3.dp,
                                modifier = Modifier.height(40.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isScrubCancelled) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (isTraditional) "放開取消跳轉" else "松开取消跳转",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    } else {
                                        Icon(
                                            Icons.Rounded.ArrowUpward,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (isTraditional) "上滑取消跳轉" else "上滑取消跳转",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onJumpToActive()
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                tonalElevation = 4.dp,
                                shadowElevation = 3.dp,
                                modifier = Modifier.height(40.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.MyLocation,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "回到播放位置",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coords -> onDockHeightChanged(coords.size.height) },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                // Row 1: Timeline on left; Speed & Timer on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${formatDurationMs(displayedPosMs)} / ${formatDurationMs(activeDurMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isScrubbing && !isScrubCancelled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (isScrubbing && !isScrubCancelled) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val speedDesc = if (isTraditional) {
                            "調整播放倍速，目前 ${trimSpeed(playback.playbackSpeed)} 倍"
                        } else {
                            "调整播放倍速，当前 ${trimSpeed(playback.playbackSpeed)} 倍"
                        }
                        Surface(
                            onClick = onOpenSpeed,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.semantics {
                                role = Role.Button
                                contentDescription = speedDesc
                            }
                        ) {
                            Text(
                                text = "${trimSpeed(playback.playbackSpeed)}x",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        val sleepActive = playback.sleepMode != SleepTimerMode.Off
                        Surface(
                            onClick = onOpenSleepTimer,
                            shape = CircleShape,
                            color = if (sleepActive) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Timer,
                                    contentDescription = if (isTraditional) "定時關閉" else "定时关闭",
                                    modifier = Modifier.size(15.dp),
                                    tint = if (sleepActive) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                if (sleepActive) {
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = when (playback.sleepMode) {
                                            SleepTimerMode.EndOfChapter -> "播完本章"
                                            is SleepTimerMode.Minutes -> formatDurationMs(playback.sleepRemainingMs)
                                            SleepTimerMode.Off -> ""
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

            // Row 2: Material 3 Expressive Wavy Scrubber (drag-to-scrub, no tap-to-seek, drag-up-to-cancel)
            WavyMediaScrubber(
                positionMs = activePosMs,
                durationMs = activeDurMs,
                isPlaying = playback.isPlaying && hasLoadedAudio,
                enabled = canScrub,
                onScrubPreviewChanged = { scrubbing, previewMs, cancelled ->
                    isScrubbing = scrubbing
                    scrubPreviewMs = previewMs
                    isScrubCancelled = cancelled
                },
                onSeekCommit = { targetMs -> onSeekTo(targetMs) }
            )

            // Row 3: 5 Podcast Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevChapter()
                    }
                ) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        contentDescription = "上一章",
                        modifier = Modifier.size(26.dp)
                    )
                }

                SeekStepButton(
                    seconds = seekIncrementSeconds,
                    isForward = false,
                    isTraditional = isTraditional,
                    enabled = hasLoadedAudio,
                    onClick = onSeekBack
                )

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePlay()
                    },
                    shape = RoundedCornerShape(playCorner),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val iconEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                        val iconSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                        val buttonVisualState = when {
                            playback.isBuffering -> 2
                            playback.isPlaying -> 1
                            else -> 0
                        }
                        AnimatedContent(
                            targetState = buttonVisualState,
                            transitionSpec = {
                                (fadeIn(iconEffects) +
                                    scaleIn(
                                        initialScale = 0.72f,
                                        animationSpec = iconSpatial
                                    )) togetherWith
                                    (fadeOut(iconEffects) +
                                        scaleOut(
                                            targetScale = 0.72f,
                                            animationSpec = iconSpatial
                                        ))
                            },
                            label = "play_pause_icon"
                        ) { stateCode ->
                            when (stateCode) {
                                2 -> LoadingIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                                1 -> Icon(
                                    imageVector = Icons.Rounded.Pause,
                                    contentDescription = if (isTraditional) "暫停" else "暂停",
                                    modifier = Modifier.size(30.dp)
                                )
                                else -> Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "播放",
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                }

                SeekStepButton(
                    seconds = seekIncrementSeconds,
                    isForward = true,
                    isTraditional = isTraditional,
                    enabled = hasLoadedAudio,
                    onClick = onSeekForward
                )

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNextChapter()
                        }
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = "下一章",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SeekStepButton(
    seconds: Int,
    isForward: Boolean,
    isTraditional: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val kickRotation = remember { Animatable(0f) }
    val fastSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    val presetIcon = when {
        !isForward && seconds == 5 -> Icons.Rounded.Replay5
        !isForward && seconds == 10 -> Icons.Rounded.Replay10
        isForward && seconds == 5 -> Icons.Rounded.Forward5
        isForward && seconds == 10 -> Icons.Rounded.Forward10
        else -> null
    }
    val stepDesc = if (isForward) {
        if (isTraditional) "快進 $seconds 秒" else "快进 $seconds 秒"
    } else {
        "快退 $seconds 秒"
    }
    IconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
                kickRotation.snapTo(if (isForward) 26f else -26f)
                kickRotation.animateTo(0f, animationSpec = fastSpatial)
            }
            onClick()
        },
        enabled = enabled
    ) {
        if (presetIcon != null) {
            Icon(
                imageVector = presetIcon,
                contentDescription = stepDesc,
                modifier = Modifier
                    .size(26.dp)
                    .graphicsLayer { rotationZ = kickRotation.value }
            )
        } else {
            // Clean custom-seconds badge (e.g. 15s or user custom)
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isForward) Icons.Rounded.Update else Icons.Rounded.Replay,
                    contentDescription = stepDesc,
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer { rotationZ = kickRotation.value }
                )
                Text(
                    text = "$seconds",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveSheetOptionTile(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp
) {
    val cornerRadius by animateDpAsState(
        targetValue = if (isSelected) (height / 2) else 16.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "sheet_tile_corner"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "sheet_tile_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "sheet_tile_fg"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .height(height)
            .semantics {
                role = Role.RadioButton
                selected = isSelected
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = isSelected,
                enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()),
                exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpeedControlSheet(
    currentSpeed: Float,
    isTraditional: Boolean,
    onSetSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val clampedCurrent = currentSpeed.coerceIn(0.5f, 3.0f)
    val isModified = abs(clampedCurrent - 1.0f) >= 0.01f
    var lastDragHapticMs by remember { mutableLongStateOf(0L) }

    val speedSliderState = remember {
        SliderState(
            value = clampedCurrent,
            steps = 0, // Clean M3E continuous track; snapped to 0.1x precision in onValueChange
            trackRange = 0.5f..3.0f
        )
    }
    val sliderSpringSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(clampedCurrent, speedSliderState.isDragging) {
        if (!speedSliderState.isDragging && abs(speedSliderState.value - clampedCurrent) > 0.002f) {
            animate(
                initialValue = speedSliderState.value,
                targetValue = clampedCurrent,
                animationSpec = sliderSpringSpec
            ) { value, _ ->
                if (!speedSliderState.isDragging) {
                    speedSliderState.value = value.coerceIn(0.5f, 3.0f)
                }
            }
        }
    }

    val rows = remember {
        listOf(
            listOf(0.75f, 1.0f, 1.25f),
            listOf(1.5f, 1.75f, 2.0f)
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "播放倍速",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                AnimatedVisibility(
                    visible = isModified,
                    enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleIn(
                        initialScale = 0.88f,
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
                    ),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleOut(
                        targetScale = 0.88f,
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
                    )
                ) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetSpeed(1.0f)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(if (isTraditional) "恢復原速" else "恢复原速")
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "${trimSpeed(clampedCurrent)}x",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalIconButton(
                    onClick = {
                        val next = (floor(clampedCurrent * 10f - 0.01f) / 10f).coerceAtLeast(0.5f)
                        if (abs(next - clampedCurrent) >= 0.005f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetSpeed(next)
                        }
                    },
                    enabled = clampedCurrent > 0.501f
                ) {
                    Icon(
                        Icons.Rounded.Remove,
                        contentDescription = "降低 0.1 倍速"
                    )
                }
                Slider(
                    state = speedSliderState,
                    onValueChange = { raw ->
                        val clampedRaw = raw.coerceIn(0.5f, 3.0f)
                        speedSliderState.value = clampedRaw
                        val snapped = (round(clampedRaw * 10f) / 10f).coerceIn(0.5f, 3.0f)
                        if (abs(snapped - clampedCurrent) >= 0.01f) {
                            val now = System.currentTimeMillis()
                            if (now - lastDragHapticMs >= 45L) {
                                lastDragHapticMs = now
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSetSpeed(snapped)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = if (isTraditional) {
                                "目前 ${trimSpeed(clampedCurrent)} 倍速"
                            } else {
                                "当前 ${trimSpeed(clampedCurrent)} 倍速"
                            }
                        }
                )
                FilledTonalIconButton(
                    onClick = {
                        val next = (ceil(clampedCurrent * 10f + 0.01f) / 10f).coerceAtMost(3.0f)
                        if (abs(next - clampedCurrent) >= 0.005f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetSpeed(next)
                        }
                    },
                    enabled = clampedCurrent < 2.999f
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "提高 0.1 倍速"
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 58.dp)
                    .offset(y = (-4).dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "0.5x",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "3.0x",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { spd ->
                            val isSelected = abs(clampedCurrent - spd) < 0.01f
                            ExpressiveSheetOptionTile(
                                label = "${trimSpeed(spd)}x",
                                isSelected = isSelected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetSpeed(spd)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SleepTimerSheet(
    sleepMode: SleepTimerMode,
    sleepRemainingMs: Long,
    isTraditional: Boolean,
    onSelectMode: (SleepTimerMode) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showCustomPicker by remember { mutableStateOf(false) }
    val initialCustom = if (sleepMode is SleepTimerMode.Minutes) {
        sleepMode.minutes.coerceIn(1, 180)
    } else {
        45
    }
    var customMinutes by remember { mutableIntStateOf(initialCustom) }
    var lastDragHapticMs by remember { mutableLongStateOf(0L) }
    val customSliderState = remember {
        SliderState(
            value = initialCustom.toFloat(),
            steps = 0, // Continuous clean track; snapped to 1-min precision in onValueChange
            trackRange = 1f..180f
        )
    }
    LaunchedEffect(customMinutes) {
        if (!customSliderState.isDragging) {
            customSliderState.value = customMinutes.toFloat().coerceIn(1f, 180f)
        }
    }

    val sleepBackProgress = remember { Animatable(0f) }
    var sleepBackEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val sleepSheetScope = rememberCoroutineScope()
    val sleepBackContext = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = !showCustomPicker
        )
    ) {
        PredictiveBackHandler(enabled = showCustomPicker) { backEventFlow ->
            val reduceMotion = try {
                android.provider.Settings.Global.getFloat(
                    sleepBackContext.contentResolver,
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
            } catch (_: Exception) {
                false
            }
            val easing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
            try {
                backEventFlow.collect { event ->
                    sleepBackEdge = event.swipeEdge
                    if (!reduceMotion) {
                        sleepBackProgress.snapTo(easing.transform(event.progress.coerceIn(0f, 1f)))
                    }
                }
                showCustomPicker = false
                sleepBackProgress.snapTo(0f)
            } catch (_: CancellationException) {
                sleepSheetScope.launch {
                    sleepBackProgress.animateTo(
                        0f,
                        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
            }
        }

        val sleepSlideSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
        val sleepFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        AnimatedContent(
            targetState = showCustomPicker,
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally(sleepSlideSpec) { it / 5 } +
                        fadeIn(sleepFadeSpec)) togetherWith
                        (slideOutHorizontally(sleepSlideSpec) { -it / 5 } +
                            fadeOut(sleepFadeSpec))
                } else {
                    (slideInHorizontally(sleepSlideSpec) { -it / 5 } +
                        fadeIn(sleepFadeSpec)) togetherWith
                        (slideOutHorizontally(sleepSlideSpec) { it / 5 } +
                            fadeOut(sleepFadeSpec))
                }
            },
            label = "sleep_sheet_page"
        ) { inCustomPicker ->
        if (!inCustomPicker) {
            val presetMinutesSet = remember { setOf(10, 15, 30, 45, 60) }
            val customMinutesActive = (sleepMode as? SleepTimerMode.Minutes)
                ?.takeIf { it.minutes !in presetMinutesSet }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isTraditional) "定時關閉" else "定时关闭",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (sleepMode is SleepTimerMode.Minutes && sleepRemainingMs > 0L) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = (if (isTraditional) "剩餘 " else "剩余 ") + formatDurationMs(sleepRemainingMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Row 1 (2 columns): 关闭 | 播完本章
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExpressiveSheetOptionTile(
                            label = if (isTraditional) "關閉" else "关闭",
                            isSelected = sleepMode == SleepTimerMode.Off,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMode(SleepTimerMode.Off)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveSheetOptionTile(
                            label = "播完本章",
                            isSelected = sleepMode == SleepTimerMode.EndOfChapter,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMode(SleepTimerMode.EndOfChapter)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 2 (3 columns): 10 分钟 | 15 分钟 | 30 分钟
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(10, 15, 30).forEach { mins ->
                            val mode = SleepTimerMode.Minutes(mins)
                            ExpressiveSheetOptionTile(
                                label = if (isTraditional) "$mins 分鐘" else "$mins 分钟",
                                isSelected = sleepMode == mode,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectMode(mode)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Row 3 (3 columns): 45 分钟 | 1 小时 | 自定义…
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExpressiveSheetOptionTile(
                            label = if (isTraditional) "45 分鐘" else "45 分钟",
                            isSelected = sleepMode == SleepTimerMode.Minutes(45),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMode(SleepTimerMode.Minutes(45))
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ExpressiveSheetOptionTile(
                            label = if (isTraditional) "1 小時" else "1 小时",
                            isSelected = sleepMode == SleepTimerMode.Minutes(60),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMode(SleepTimerMode.Minutes(60))
                            },
                            modifier = Modifier.weight(1f)
                        )
                        val customTileLabel = if (customMinutesActive != null) {
                            formatMinutesLabel(customMinutesActive.minutes, isTraditional)
                        } else {
                            if (isTraditional) "自訂…" else "自定义…"
                        }
                        ExpressiveSheetOptionTile(
                            label = customTileLabel,
                            isSelected = customMinutesActive != null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showCustomPicker = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            // Custom duration subpage with Predictive Back & Shared Axis X
            val stopTimeText = remember(customMinutes) {
                val target = LocalTime.now().plusMinutes(customMinutes.toLong())
                target.format(DateTimeFormatter.ofPattern("HH:mm"))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = sleepBackProgress.value.coerceIn(0f, 1f)
                        val dir = if (sleepBackEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                        translationX = dir * 28.dp.toPx() * p
                        val s = 1f - 0.04f * p
                        scaleX = s
                        scaleY = s
                        alpha = 1f - 0.25f * p
                    }
                    .padding(horizontal = 24.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showCustomPicker = false },
                        modifier = Modifier.offset(x = (-12).dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                    Text(
                        text = if (isTraditional) "自訂時間" else "自定义时间",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.offset(x = (-8).dp)
                    )
                }
                Spacer(Modifier.height(12.dp))

                Text(
                    text = formatMinutesLabel(customMinutes, isTraditional),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isTraditional) "將在 $stopTimeText 自動停止播放" else "将在 $stopTimeText 自动停止播放",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            val next = (customMinutes - 1).coerceAtLeast(1)
                            if (next != customMinutes) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                customMinutes = next
                            }
                        },
                        enabled = customMinutes > 1
                    ) {
                        Icon(
                            Icons.Rounded.Remove,
                            contentDescription = if (isTraditional) "減少 1 分鐘" else "减少 1 分钟"
                        )
                    }
                    Slider(
                        state = customSliderState,
                        onValueChange = { raw ->
                            val snapped = raw.roundToInt().coerceIn(1, 180)
                            customSliderState.value = raw.coerceIn(1f, 180f)
                            if (snapped != customMinutes) {
                                customMinutes = snapped
                                val now = System.currentTimeMillis()
                                if (now - lastDragHapticMs >= 45L) {
                                    lastDragHapticMs = now
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalIconButton(
                        onClick = {
                            val next = (customMinutes + 1).coerceAtMost(180)
                            if (next != customMinutes) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                customMinutes = next
                            }
                        },
                        enabled = customMinutes < 180
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = if (isTraditional) "增加 1 分鐘" else "增加 1 分钟"
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectMode(SleepTimerMode.Minutes(customMinutes))
                            showCustomPicker = false
                        }
                    ) {
                        Text(if (isTraditional) "確定" else "确定")
                    }
                }
            }
        }
        }
    }
}

private fun formatMinutesLabel(totalMinutes: Int, isTraditional: Boolean): String {
    val hrs = totalMinutes / 60
    val mins = totalMinutes % 60
    val hrUnit = if (isTraditional) "小時" else "小时"
    val minUnit = if (isTraditional) "分鐘" else "分钟"
    return when {
        hrs > 0 && mins > 0 -> "$hrs $hrUnit $mins $minUnit"
        hrs > 0 -> "$hrs $hrUnit"
        else -> "$mins $minUnit"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BookChapterPickerSheet(
    books: List<Book>,
    currentBookId: Int,
    currentChapter: Int,
    isTraditional: Boolean,
    onSelect: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    var selectedTestament by remember {
        mutableStateOf(if (currentBookId <= 39) Testament.OT else Testament.NT)
    }
    var pickedBook by remember {
        mutableStateOf<Book?>(null)
    }

    val pickerBackProgress = remember { Animatable(0f) }
    var pickerBackEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    val pickerScope = rememberCoroutineScope()
    val pickerContext = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0) },
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = pickedBook == null
        )
    ) {
        PredictiveBackHandler(enabled = pickedBook != null) { backEventFlow ->
            val reduceMotion = try {
                android.provider.Settings.Global.getFloat(
                    pickerContext.contentResolver,
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
            } catch (_: Exception) {
                false
            }
            val easing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
            try {
                backEventFlow.collect { event ->
                    pickerBackEdge = event.swipeEdge
                    if (!reduceMotion) {
                        pickerBackProgress.snapTo(easing.transform(event.progress.coerceIn(0f, 1f)))
                    }
                }
                pickedBook = null
                pickerBackProgress.snapTo(0f)
            } catch (_: CancellationException) {
                pickerScope.launch {
                    pickerBackProgress.animateTo(
                        0f,
                        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
            }
        }
        val navBarBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp, max = 640.dp)
                .padding(horizontal = 16.dp)
        ) {
            val pickerSlideSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
            val pickerFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(
                targetState = pickedBook,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                transitionSpec = {
                    if (targetState != null) {
                        (slideInHorizontally(pickerSlideSpec) { it / 5 } +
                            fadeIn(pickerFadeSpec)) togetherWith
                            (slideOutHorizontally(pickerSlideSpec) { -it / 5 } +
                                fadeOut(pickerFadeSpec))
                    } else {
                        (slideInHorizontally(pickerSlideSpec) { -it / 5 } +
                            fadeIn(pickerFadeSpec)) togetherWith
                            (slideOutHorizontally(pickerSlideSpec) { it / 5 } +
                                fadeOut(pickerFadeSpec))
                    }
                },
                label = "book_chapter_picker_page"
            ) { currentPickedBook ->
            if (currentPickedBook == null) {
                Column(modifier = Modifier.fillMaxSize()) {
                ExpressiveConnectedButtonGroup(
                    options = Testament.entries.map { it to it.label(isTraditional) },
                    selected = selectedTestament,
                    onSelect = { selectedTestament = it }
                )
                Spacer(Modifier.height(12.dp))

                AnimatedContent(
                    targetState = selectedTestament,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        if (forward) {
                            (slideInHorizontally(pickerSlideSpec) { it / 8 } +
                                fadeIn(pickerFadeSpec)) togetherWith
                                (slideOutHorizontally(pickerSlideSpec) { -it / 8 } +
                                    fadeOut(pickerFadeSpec))
                        } else {
                            (slideInHorizontally(pickerSlideSpec) { -it / 8 } +
                                fadeIn(pickerFadeSpec)) togetherWith
                                (slideOutHorizontally(pickerSlideSpec) { it / 8 } +
                                    fadeOut(pickerFadeSpec))
                        }
                    },
                    label = "book_picker_testament_page"
                ) { testament ->
                val bookGridState = rememberLazyGridState()
                val bookOverscroll = rememberOverscrollEffect()
                val groupedDivisions = remember(books, testament) {
                    val byId = books.associateBy { it.id }
                    BibleDivision.entries
                        .filter { it.testament == testament }
                        .mapNotNull { div ->
                            val divBooks = div.bookIds.mapNotNull { byId[it] }
                            if (divBooks.isEmpty()) null else div to divBooks
                        }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .preventSheetDismissUntilTopGesture(bookOverscroll)
                ) {
                LazyVerticalGrid(
                    state = bookGridState,
                    overscrollEffect = bookOverscroll,
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    contentPadding = PaddingValues(bottom = navBarBottomPad + 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    groupedDivisions.forEachIndexed { divIdx, (division, divBooks) ->
                        item(
                            key = "div_${division.name}",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Text(
                                text = division.label(isTraditional),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(
                                    start = 4.dp,
                                    top = if (divIdx == 0) 2.dp else 10.dp,
                                    bottom = 2.dp
                                )
                            )
                        }
                        items(divBooks, key = { it.id }) { book ->
                            val isCurrent = book.id == currentBookId
                            Surface(
                                onClick = {
                                    if (book.chapterCount == 1) {
                                        onSelect(book.id, 1)
                                    } else {
                                        pickedBook = book
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = book.abbr(isTraditional),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrent) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = book.name(isTraditional),
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                }
                }
                }
            } else {
                val b = currentPickedBook
                val chapterGridState = rememberLazyGridState()
                val chapterOverscroll = rememberOverscrollEffect()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = pickerBackProgress.value.coerceIn(0f, 1f)
                            val dir = if (pickerBackEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                            translationX = dir * 28.dp.toPx() * p
                            val s = 1f - 0.04f * p
                            scaleX = s
                            scaleY = s
                            alpha = 1f - 0.25f * p
                        }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { pickedBook = null },
                            modifier = Modifier.offset(x = (-12).dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回"
                            )
                        }
                        Text(
                            text = b.name(isTraditional),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.offset(x = (-8).dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .preventSheetDismissUntilTopGesture(chapterOverscroll)
                    ) {
                    LazyVerticalGrid(
                        state = chapterGridState,
                        overscrollEffect = chapterOverscroll,
                        columns = GridCells.Adaptive(minSize = 58.dp),
                        contentPadding = PaddingValues(bottom = navBarBottomPad + 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items((1..b.chapterCount).toList()) { ch ->
                            val isCur = b.id == currentBookId && ch == currentChapter
                            Surface(
                                onClick = { onSelect(b.id, ch) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isCur) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                ) {
                                    Text(
                                        text = "$ch",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isCur) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
            }
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val min = (totalSec % 3600L) / 60L
    val sec = totalSec % 60L
    return if (hrs > 0L) {
        "%02d:%02d:%02d".format(hrs, min, sec)
    } else {
        "%02d:%02d".format(min, sec)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressivePullChapterIndicator(
    target: AdjacentChapterTarget,
    isTop: Boolean,
    progress: Float,
    isReady: Boolean,
    isTraditional: Boolean,
    gapHeightDp: Dp,
    modifier: Modifier = Modifier
) {
    val pillBg by animateColorAsState(
        targetValue = if (isReady) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "m3e_pull_pill_bg"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (isReady) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "m3e_pull_badge_bg"
    )
    val badgeFg by animateColorAsState(
        targetValue = if (isReady) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "m3e_pull_badge_fg"
    )
    val hintColor by animateColorAsState(
        targetValue = if (isReady) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "m3e_pull_hint_color"
    )
    val titleColor by animateColorAsState(
        targetValue = if (isReady) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "m3e_pull_title_color"
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (isReady) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_pull_arrow_rot"
    )
    val cookieMorph by animateFloatAsState(
        targetValue = if (isReady) 1f else (progress * 0.35f),
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_pull_cookie_morph"
    )
    val cookieRotationDeg by animateFloatAsState(
        targetValue = if (isReady) 20f else (progress * 14f),
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_pull_cookie_rot"
    )
    val ringAlpha by animateFloatAsState(
        targetValue = if (isReady) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "m3e_pull_ring_alpha"
    )
    val pillScale by animateFloatAsState(
        targetValue = if (isReady) 1.03f else (0.86f + 0.14f * progress),
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "m3e_pull_pill_scale"
    )

    val revealAlpha = ((gapHeightDp.value - 6f) / 26f).coerceIn(0f, 1f)
    val ringTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f * ringAlpha)
    val ringProgressColor = MaterialTheme.colorScheme.primary.copy(alpha = ringAlpha)
    val cookiePath = remember { Path() }

    val containerModifier = if (isTop) {
        modifier
            .height(gapHeightDp.coerceAtLeast(1.dp))
            .clipToBounds()
    } else {
        modifier
    }
    val gentleFloatPx = if (isTop) {
        0f
    } else {
        -((gapHeightDp.value - 48f).coerceAtLeast(0f) * 0.16f)
    }

    Box(
        modifier = containerModifier,
        contentAlignment = if (isTop) Alignment.Center else Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    alpha = revealAlpha
                    scaleX = pillScale
                    scaleY = pillScale
                    if (!isTop) {
                        translationY = gentleFloatPx.dp.toPx()
                    }
                }
                .padding(horizontal = 20.dp, vertical = if (isTop) 6.dp else 0.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = pillBg,
                tonalElevation = 4.dp,
                shadowElevation = 3.dp
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(
                    start = 8.dp,
                    end = 18.dp,
                    top = if (target.isCrossBook) 7.dp else 6.dp,
                    bottom = if (target.isCrossBook) 7.dp else 6.dp
                )
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(36.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val strokePx = 2.4.dp.toPx()

                        if (ringAlpha > 0.01f) {
                            val arcRadius = (size.minDimension - strokePx) / 2f
                            val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
                            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                            drawArc(
                                color = ringTrackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringProgressColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }

                        // Material 3 Expressive Circle -> 9-sided Cookie shape morph
                        val baseRadius = (13.2.dp + (4.0.dp * cookieMorph)).toPx()
                        val amp = 0.145f * cookieMorph
                        val rotRad = (cookieRotationDeg * PI / 180.0)
                        val steps = 90
                        cookiePath.reset()
                        for (i in 0 until steps) {
                            val theta = (2.0 * PI * i / steps) + rotRad
                            val r = baseRadius * (1.0 + amp * cos(9.0 * theta)).toFloat()
                            val px = cx + r * cos(theta).toFloat()
                            val py = cy + r * sin(theta).toFloat()
                            if (i == 0) cookiePath.moveTo(px, py) else cookiePath.lineTo(px, py)
                        }
                        cookiePath.close()
                        drawPath(path = cookiePath, color = badgeBg)
                    }

                    Icon(
                        imageVector = if (isTop) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer { rotationZ = arrowRotation }
                    )
                }

                Spacer(Modifier.width(10.dp))

                if (!target.isCrossBook) {
                    val singleLineText = if (isTop) {
                        if (isReady) {
                            if (isTraditional) "放開返回${target.label}" else "松开返回${target.label}"
                        } else {
                            if (isTraditional) "繼續下拉返回${target.label}" else "继续下拉返回${target.label}"
                        }
                    } else {
                        if (isReady) {
                            if (isTraditional) "放開進入${target.label}" else "松开进入${target.label}"
                        } else {
                            if (isTraditional) "繼續上拉進入${target.label}" else "继续上拉进入${target.label}"
                        }
                    }
                    Text(
                        text = singleLineText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isReady) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isReady) titleColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    val actionHint = if (isTop) {
                        if (isReady) {
                            if (isTraditional) "放開返回" else "松开返回"
                        } else {
                            if (isTraditional) "繼續下拉返回" else "继续下拉返回"
                        }
                    } else {
                        if (isReady) {
                            if (isTraditional) "放開進入" else "松开进入"
                        } else {
                            if (isTraditional) "繼續上拉進入" else "继续上拉进入"
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = actionHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = hintColor,
                            maxLines = 1
                        )
                        Text(
                            text = target.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            }
        }
    }
}

private data class AdjacentChapterTarget(
    val label: String,
    val isCrossBook: Boolean
)

private fun resolvePreviousChapterTarget(
    books: List<Book>,
    currentBook: Book?,
    currentChapter: Int,
    isTraditional: Boolean
): AdjacentChapterTarget? {
    val book = currentBook ?: return null
    if (currentChapter > 1) {
        val unit = if (book.id == 19) "篇" else "章"
        return AdjacentChapterTarget(label = "上一$unit", isCrossBook = false)
    }
    if (book.id <= 1) return null
    val prevBook = books.firstOrNull { it.id == book.id - 1 } ?: return null
    val unit = if (prevBook.id == 19) "篇" else "章"
    return AdjacentChapterTarget(
        label = "${prevBook.name(isTraditional)} · 第 ${prevBook.chapterCount} $unit",
        isCrossBook = true
    )
}

private fun resolveNextChapterTarget(
    books: List<Book>,
    currentBook: Book?,
    currentChapter: Int,
    isTraditional: Boolean
): AdjacentChapterTarget? {
    val book = currentBook ?: return null
    if (currentChapter < book.chapterCount) {
        val unit = if (book.id == 19) "篇" else "章"
        return AdjacentChapterTarget(label = "下一$unit", isCrossBook = false)
    }
    if (book.id >= 66) return null
    val nextBook = books.firstOrNull { it.id == book.id + 1 } ?: return null
    val unit = if (nextBook.id == 19) "篇" else "章"
    return AdjacentChapterTarget(
        label = "${nextBook.name(isTraditional)} · 第 1 $unit",
        isCrossBook = true
    )
}

private fun trimSpeed(speed: Float): String {
    val rounded = kotlin.math.round(speed * 100f) / 100f
    return if (rounded == rounded.toInt().toFloat()) {
        "${rounded.toInt()}.0"
    } else {
        rounded.toString().trimEnd('0').trimEnd('.')
    }
}
