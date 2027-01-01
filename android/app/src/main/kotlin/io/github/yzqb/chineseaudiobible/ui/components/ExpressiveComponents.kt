package io.github.yzqb.chineseaudiobible.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Material 3 SnackbarHost supporting native horizontal swipe-to-dismiss (left or right).
 */
@Composable
fun SwipeableSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        key(data) {
            val dismissState = rememberSwipeToDismissBoxState()
            SwipeToDismissBox(
                state = dismissState,
                onDismiss = { data.dismiss() },
                enableDismissFromStartToEnd = true,
                enableDismissFromEndToStart = true,
                backgroundContent = {}
            ) {
                Snackbar(snackbarData = data)
            }
        }
    }
}

/**
 * Material 3 Expressive connected toggle button group with shape-morphing checked/pressed corners.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ExpressiveConnectedButtonGroup(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, (value, label) ->
            val shapes = when {
                options.size == 1 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            FilledTonalToggleButton(
                checked = selected == value,
                onCheckedChange = { if (it) onSelect(value) },
                shapes = shapes,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton }
            ) {
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Absorbs leftover downward fling momentum when an inner scrollable list actively flings back
 * to the top and slams into the top boundary, preventing accidental ModalBottomSheet dismissal
 * (especially noticeable on tablets where wide grids are short).
 * When [overscrollEffect] is supplied, the absorbed top-hit velocity is forwarded directly to it
 * so Android 12+ native Stretch Overscroll still plays at the top edge without dismissing the sheet.
 * All manual drags and top-start downward flicks pass straight through untouched so sheet
 * dismissal retains 100% native Material 3 physics.
 */
@Composable
fun Modifier.preventSheetDismissUntilTopGesture(
    overscrollEffect: OverscrollEffect? = null
): Modifier {
    val currentOverscroll by rememberUpdatedState(overscrollEffect)
    val connection = remember {
        object : NestedScrollConnection {
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                return if (consumed.y > 100f && available.y > 0f) {
                    val absorbed = Velocity(0f, available.y)
                    currentOverscroll?.applyToFling(absorbed) { Velocity.Zero }
                    absorbed
                } else {
                    Velocity.Zero
                }
            }
        }
    }
    return this.nestedScroll(connection)
}

/**
 * Material 3 Expressive wavy media scrubber:
 * - Animated sine wave on active track while playing; flattens smoothly when paused or scrubbing.
 * - Anti-mis-tap: plain tap does NOT jump; requires horizontal drag past touchSlop to start scrubbing.
 * - Drag-up-to-cancel: moving finger upward > 56dp cancels the seek (with haptic feedback & thumb snap-back).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WavyMediaScrubber(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    enabled: Boolean,
    onScrubPreviewChanged: (isScrubbing: Boolean, previewMs: Long, isCancelled: Boolean) -> Unit,
    onSeekCommit: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val currentPosState by rememberUpdatedState(positionMs)
    val currentDurState by rememberUpdatedState(durationMs)
    val onPreviewState by rememberUpdatedState(onScrubPreviewChanged)
    val onCommitState by rememberUpdatedState(onSeekCommit)

    var isScrubbing by remember { mutableStateOf(false) }
    var isCancelled by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableLongStateOf(0L) }

    val isWaveActive = isPlaying && !isScrubbing && enabled && durationMs > 0L
    val amplitudeDp by animateFloatAsState(
        targetValue = if (isWaveActive) 1.5f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "wave_amplitude"
    )

    var wavePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isWaveActive) {
        if (!isWaveActive) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    wavePhase = (wavePhase + dt * (1.6f * PI.toFloat())) % (2f * PI.toFloat())
                }
                lastNanos = frameNanos
            }
        }
    }

    val thumbWidth by animateDpAsState(
        targetValue = if (isScrubbing && !isCancelled) 6.dp else 4.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "thumb_w"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (isScrubbing && !isCancelled) 24.dp else 20.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "thumb_h"
    )

    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val disabledColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)

    val cancelUpThresholdPx = with(density) { 56.dp.toPx() }
    val resumeUpThresholdPx = with(density) { 40.dp.toPx() }
    val horizontalPadPx = with(density) { 8.dp.toPx() }

    val semanticDisplayedMs = if (isScrubbing && !isCancelled) scrubMs else positionMs
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .semantics {
                val maxMs = durationMs.coerceAtLeast(1L).toFloat()
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = semanticDisplayedMs.toFloat().coerceIn(0f, maxMs),
                    range = 0f..maxMs
                )
                setProgress { target ->
                    if (enabled && durationMs > 0L) {
                        onSeekCommit(target.toLong().coerceIn(0L, durationMs))
                        true
                    } else {
                        false
                    }
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val dur = currentDurState
                    if (dur <= 0L) return@awaitEachGesture

                    // Require horizontal drag past touchSlop (plain tap is ignored to prevent mis-taps)
                    val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                    } ?: return@awaitEachGesture

                    val trackStart = horizontalPadPx
                    val trackWidth = (size.width - horizontalPadPx * 2f).coerceAtLeast(1f)
                    fun xToMs(x: Float): Long {
                        val frac = ((x - trackStart) / trackWidth).coerceIn(0f, 1f)
                        return (frac * dur).toLong()
                    }

                    var localCancelled = false
                    var localScrubMs = xToMs(dragStart.position.x)
                    isScrubbing = true
                    isCancelled = false
                    scrubMs = localScrubMs
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPreviewState(true, localScrubMs, false)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            if (!localCancelled) {
                                onCommitState(localScrubMs)
                            }
                            isScrubbing = false
                            isCancelled = false
                            onPreviewState(false, currentPosState, false)
                            break
                        }
                        change.consume()

                        val upwardDist = down.position.y - change.position.y
                        if (!localCancelled && upwardDist > cancelUpThresholdPx) {
                            localCancelled = true
                            isCancelled = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPreviewState(true, currentPosState, true)
                        } else if (localCancelled && upwardDist < resumeUpThresholdPx) {
                            localCancelled = false
                            isCancelled = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }

                        if (!localCancelled) {
                            localScrubMs = xToMs(change.position.x)
                            scrubMs = localScrubMs
                            onPreviewState(true, localScrubMs, false)
                        }
                    }
                }
            }
    ) {
        val centerY = size.height / 2f
        val startX = horizontalPadPx
        val endX = (size.width - horizontalPadPx).coerceAtLeast(startX + 1f)
        val trackLen = endX - startX
        val strokePx = 3.5.dp.toPx()
        val gapPx = 6.dp.toPx()
        val wavelengthPx = 34.dp.toPx()
        val ampPx = amplitudeDp.dp.toPx()

        val displayedMs = if (isScrubbing && !isCancelled) scrubMs else positionMs
        val fraction = if (durationMs > 0L) {
            (displayedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val thumbX = startX + trackLen * fraction

        val trackActiveColor = when {
            !enabled -> disabledColor
            isCancelled -> activeColor.copy(alpha = 0.45f)
            else -> activeColor
        }
        val trackInactiveColor = if (enabled) inactiveColor else disabledColor.copy(alpha = 0.5f)

        // 1. Active track (left of thumb, with animated sine wave while playing)
        val activeEndX = (thumbX - gapPx).coerceAtMost(endX)
        if (activeEndX > startX) {
            if (ampPx <= 0.15f) {
                drawLine(
                    color = trackActiveColor,
                    start = Offset(startX, centerY),
                    end = Offset(activeEndX, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            } else {
                val path = Path()
                val stepPx = 2.dp.toPx().coerceAtLeast(1f)
                val taperPx = 10.dp.toPx()
                var x = startX
                var first = true
                while (x <= activeEndX) {
                    val distFromStart = (x - startX).coerceAtLeast(0f)
                    val distFromEnd = (activeEndX - x).coerceAtLeast(0f)
                    val edgeFactor = minOf(1f, distFromStart / taperPx, distFromEnd / taperPx)
                    val angle = ((x - startX) / wavelengthPx) * (2f * PI.toFloat()) - wavePhase
                    val y = centerY + sin(angle) * ampPx * edgeFactor
                    if (first) {
                        path.moveTo(x, y)
                        first = false
                    } else {
                        path.lineTo(x, y)
                    }
                    if (x == activeEndX) break
                    x = (x + stepPx).coerceAtMost(activeEndX)
                }
                drawPath(
                    path = path,
                    color = trackActiveColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        // 2. Inactive track (right of thumb, straight line)
        val inactiveStartX = (thumbX + gapPx).coerceAtLeast(startX)
        if (endX > inactiveStartX) {
            drawLine(
                color = trackInactiveColor,
                start = Offset(inactiveStartX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // 3. Material 3 Expressive vertical rounded pill thumb
        val tw = thumbWidth.toPx()
        val th = thumbHeight.toPx()
        drawRoundRect(
            color = trackActiveColor,
            topLeft = Offset(thumbX - tw / 2f, centerY - th / 2f),
            size = Size(tw, th),
            cornerRadius = CornerRadius(tw / 2f, tw / 2f)
        )
    }
}

/**
 * True CJK inter-character full justification in pure Jetpack Compose (works on all Android API 26+).
 * Preserves native line-breaking (Chinese punctuation kinsoku), proper-name underlines,
 * Selah styling, and footnote superscripts while aligning every interior line to a crisp right edge.
 */
@Composable
fun JustifiedScriptureText(
    text: AnnotatedString,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    color: Color,
    fontWeight: FontWeight = FontWeight.Normal,
    justify: Boolean = true,
    nonJustifiedPrefixLength: Int = 0,
    inlineContent: Map<String, InlineTextContent> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val baseStyle = TextStyle(
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = fontWeight,
        color = color,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.Both
        )
    )
    if (!justify) {
        Text(
            text = text,
            style = baseStyle,
            inlineContent = inlineContent,
            modifier = modifier.fillMaxWidth()
        )
        return
    }

    val placeholders = remember(text, inlineContent) {
        if (inlineContent.isEmpty()) {
            emptyList()
        } else {
            text.getStringAnnotations(
                tag = "androidx.compose.foundation.text.inlineContent",
                start = 0,
                end = text.length
            ).mapNotNull { ann ->
                inlineContent[ann.item]?.placeholder?.let { ph ->
                    AnnotatedString.Range(ph, ann.start, ann.end)
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val maxWidthPx = constraints.maxWidth
        if (maxWidthPx <= 0) {
            Text(
                text = text,
                style = baseStyle,
                inlineContent = inlineContent,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            val textMeasurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val layout = remember(text, baseStyle, maxWidthPx, placeholders) {
                textMeasurer.measure(
                    text = text,
                    style = baseStyle,
                    placeholders = placeholders,
                    constraints = Constraints(maxWidth = maxWidthPx)
                )
            }
            if (layout.lineCount <= 1) {
                Text(
                    text = text,
                    style = baseStyle,
                    inlineContent = inlineContent,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                val justifiedText = remember(layout, text, density, maxWidthPx, fontSize, nonJustifiedPrefixLength) {
                    val charPx = with(density) { fontSize.toPx() }
                    buildAnnotatedString {
                        var appendedAny = false
                        for (i in 0 until layout.lineCount) {
                            val start = layout.getLineStart(i)
                            val rawEnd = layout.getLineEnd(i, visibleEnd = true)
                            if (rawEnd <= start) continue
                            if (appendedAny) append('\n')
                            appendedAny = true
                            val rawLine = text.subSequence(start, rawEnd)
                            val isHardEnd = (i == layout.lineCount - 1) ||
                                (rawEnd < text.length && text[rawEnd] == '\n')
                            val lineStartInOut = length
                            append(rawLine)
                            val skipPrefix = if (i == 0) {
                                nonJustifiedPrefixLength.coerceIn(0, rawLine.length)
                            } else {
                                0
                            }
                            val stretchStart = lineStartInOut + skipPrefix
                            val stretchEnd = lineStartInOut + rawLine.length - 1
                            val gapCount = stretchEnd - stretchStart
                            if (!isHardEnd && gapCount >= 3) {
                                val lineWidthPx = layout.getLineRight(i) - layout.getLineLeft(i)
                                val remainingPx = (maxWidthPx.toFloat() - lineWidthPx).coerceAtLeast(0f)
                                if (remainingPx > 1f && remainingPx < charPx * 2.5f) {
                                    val extraSp = with(density) {
                                        ((remainingPx * 0.95f) / gapCount).toSp()
                                    }
                                    addStyle(
                                        SpanStyle(letterSpacing = extraSp),
                                        start = stretchStart,
                                        end = stretchEnd
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = justifiedText,
                    style = baseStyle,
                    inlineContent = inlineContent,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
