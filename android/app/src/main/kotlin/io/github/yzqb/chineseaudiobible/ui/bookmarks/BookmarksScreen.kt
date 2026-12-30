package io.github.yzqb.chineseaudiobible.ui.bookmarks

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yzqb.chineseaudiobible.data.model.AppSettings
import io.github.yzqb.chineseaudiobible.data.model.BookmarkItem
import io.github.yzqb.chineseaudiobible.ui.BibleViewModel
import io.github.yzqb.chineseaudiobible.ui.components.SwipeableSnackbarHost
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class
)
@Composable
fun BookmarksScreen(
    viewModel: BibleViewModel,
    onBack: () -> Unit,
    onNavigateToVerse: (bookId: Int, chapter: Int, verse: Int) -> Unit
) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isTc = settings.isTraditional

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var pendingBatchDelete by remember { mutableStateOf(false) }

    fun exitSelectionMode() {
        selectionMode = false
        selectedIds = emptySet()
    }

    BackHandler(enabled = selectionMode) {
        exitSelectionMode()
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SwipeableSnackbarHost(snackbarHostState) },
        topBar = {
            val topBarFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(
                targetState = selectionMode,
                transitionSpec = {
                    fadeIn(topBarFadeSpec) togetherWith fadeOut(topBarFadeSpec)
                },
                label = "bookmarks_topbar_mode"
            ) { inSelectionMode ->
                if (inSelectionMode) {
                    TopAppBar(
                        scrollBehavior = scrollBehavior,
                        navigationIcon = {
                            IconButton(onClick = { exitSelectionMode() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "取消")
                            }
                        },
                        title = {
                            Text(
                                if (isTc) "已選 ${selectedIds.size} 項" else "已选 ${selectedIds.size} 项"
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIds = if (selectedIds.size == bookmarks.size) {
                                        emptySet()
                                    } else {
                                        bookmarks.map { it.id }.toSet()
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.SelectAll,
                                    contentDescription = if (isTc) "全選" else "全选"
                                )
                            }
                            IconButton(
                                onClick = { if (selectedIds.isNotEmpty()) pendingBatchDelete = true },
                                enabled = selectedIds.isNotEmpty()
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = if (isTc) "批次刪除" else "批量删除"
                                )
                            }
                        }
                    )
                } else {
                    TopAppBar(
                        scrollBehavior = scrollBehavior,
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                            }
                        },
                        title = { Text(if (isTc) "書籤" else "书签") },
                        actions = {
                            if (bookmarks.isNotEmpty()) {
                                IconButton(onClick = { selectionMode = true }) {
                                    Icon(
                                        Icons.Rounded.Checklist,
                                        contentDescription = if (isTc) "批次管理" else "批量管理"
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        if (bookmarks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isTc) "暫無書籤，長按任意經文即可添加" else "暂无书签，长按任意经文即可添加",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
            val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(bookmarks, key = { it.id }) { item ->
                    val isSelected = item.id in selectedIds

                    if (selectionMode) {
                        BookmarkRowCard(
                            item = item,
                            settings = settings,
                            selectionMode = true,
                            isSelected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                            },
                            modifier = Modifier.animateItem(
                                fadeInSpec = effectsSpec,
                                placementSpec = spatialSpec,
                                fadeOutSpec = effectsSpec
                            )
                        )
                    } else {
                        // Material 3 1.5.0 non-deprecated SwipeToDismissBox with post-animation onDismiss
                        val dismissState = rememberSwipeToDismissBoxState(
                            positionalThreshold = { totalDistance -> totalDistance * 0.35f }
                        )
                        val isArmed = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart ||
                            dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd

                        LaunchedEffect(isArmed) {
                            if (isArmed) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }

                        val bgColor by animateColorAsState(
                            targetValue = if (isArmed) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "dismiss_bg"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isArmed) 1.18f else 0.82f,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "dismiss_icon_scale"
                        )
                        val iconAlpha by animateFloatAsState(
                            targetValue = if (isArmed) 1f else 0.45f,
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "dismiss_icon_alpha"
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (isArmed) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "dismiss_icon_tint"
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = true,
                            enableDismissFromEndToStart = true,
                            onDismiss = { direction ->
                                if (direction == SwipeToDismissBoxValue.EndToStart ||
                                    direction == SwipeToDismissBoxValue.StartToEnd
                                ) {
                                    viewModel.removeBookmark(item.id)
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val res = snackbarHostState.showSnackbar(
                                            message = if (isTc) "已刪除書籤" else "已删除书签",
                                            actionLabel = if (isTc) "復原" else "撤销",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (res == SnackbarResult.ActionPerformed) {
                                            viewModel.restoreBookmark(item)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.animateItem(
                                fadeInSpec = effectsSpec,
                                placementSpec = spatialSpec,
                                fadeOutSpec = effectsSpec
                            ),
                            backgroundContent = {
                                val contentAlignment = when (dismissState.dismissDirection) {
                                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                                    else -> Alignment.CenterEnd
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(bgColor)
                                        .padding(horizontal = 22.dp),
                                    contentAlignment = contentAlignment
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = if (isTc) "刪除" else "删除",
                                        tint = iconTint,
                                        modifier = Modifier
                                            .scale(iconScale)
                                            .alpha(iconAlpha)
                                    )
                                }
                            },
                            content = {
                                BookmarkRowCard(
                                    item = item,
                                    settings = settings,
                                    selectionMode = false,
                                    isSelected = false,
                                    onClick = { onNavigateToVerse(item.bookId, item.chapter, item.verse) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectionMode = true
                                        selectedIds = setOf(item.id)
                                    }
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (pendingBatchDelete) {
        AlertDialog(
            onDismissRequest = { pendingBatchDelete = false },
            title = { Text(if (isTc) "批次刪除書籤" else "批量删除书签") },
            text = {
                Text(
                    if (isTc) {
                        "確定要刪除選中的 ${selectedIds.size} 條書籤嗎？"
                    } else {
                        "确定要删除选中的 ${selectedIds.size} 条书签吗？"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeBookmarks(selectedIds)
                        pendingBatchDelete = false
                        exitSelectionMode()
                    }
                ) {
                    Text(
                        if (isTc) "刪除" else "删除",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBatchDelete = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BookmarkRowCard(
    item: BookmarkItem,
    settings: AppSettings,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTc = settings.isTraditional
    val cardColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "bookmark_card_bg"
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardColor,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = selectionMode,
                enter = expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) +
                    fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() }
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.bookName(isTc)} ${item.chapter}:${item.verse}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.text(isTc),
                    style = TextStyle(
                        fontSize = settings.fontSizeSp.sp,
                        lineHeight = settings.effectiveLineHeightSp().sp,
                        fontWeight = FontWeight(settings.fontWeight.weightValue),
                        color = MaterialTheme.colorScheme.onSurface,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both
                        )
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
