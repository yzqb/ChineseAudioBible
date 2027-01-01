package io.github.yzqb.chineseaudiobible.ui.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yzqb.chineseaudiobible.data.db.tokenizeSearchQuery
import io.github.yzqb.chineseaudiobible.data.db.verseKey
import io.github.yzqb.chineseaudiobible.data.model.BibleDivision
import io.github.yzqb.chineseaudiobible.data.model.Book
import io.github.yzqb.chineseaudiobible.data.model.SearchScope
import io.github.yzqb.chineseaudiobible.data.model.Testament
import io.github.yzqb.chineseaudiobible.ui.BibleViewModel
import io.github.yzqb.chineseaudiobible.ui.components.ExpressiveConnectedButtonGroup
import io.github.yzqb.chineseaudiobible.ui.components.preventSheetDismissUntilTopGesture

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchScreen(
    viewModel: BibleViewModel,
    onBack: () -> Unit,
    onNavigateToVerse: (bookId: Int, chapter: Int, verse: Int) -> Unit
) {
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val readerState by viewModel.readerState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val isTc = settings.isTraditional

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    var showScopeSheet by remember { mutableStateOf(false) }

    val books = readerState.books
    val currentBook = readerState.currentBook
    val bookmarkedKeySet = remember(bookmarks) {
        bookmarks.mapTo(HashSet()) { verseKey(it.bookId, it.chapter, it.verse) }
    }

    // Select all existing query text with selection end at the end when re-entering SearchScreen
    var textFieldValue by remember {
        val q = searchState.query
        mutableStateOf(TextFieldValue(text = q, selection = TextRange(0, q.length)))
    }
    LaunchedEffect(searchState.query) {
        if (textFieldValue.text != searchState.query) {
            textFieldValue = TextFieldValue(
                text = searchState.query,
                selection = TextRange(searchState.query.length)
            )
        }
    }

    // Auto-focus search field and pop up IME immediately upon entering SearchScreen
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    // Hide keyboard automatically when scrolling through search results
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            keyboardController?.hide()
        }
    }

    val tokens = remember(searchState.query) {
        tokenizeSearchQuery(searchState.query)
    }

    val isCurrentBookScope = currentBook != null &&
        searchState.scope is SearchScope.ByBook &&
        (searchState.scope as SearchScope.ByBook).bookId == currentBook.id
    val isCustomSheetScope = when (val sc = searchState.scope) {
        is SearchScope.ByTestament -> true
        is SearchScope.ByDivision -> true
        is SearchScope.ByBook -> !isCurrentBookScope
        SearchScope.All -> false
    }
    val defaultScopeLabel = if (isTc) "篩選範圍" else "筛选范围"
    val scopeChipLabel = when (val sc = searchState.scope) {
        is SearchScope.ByTestament -> sc.testament.label(isTc)
        is SearchScope.ByDivision -> sc.division.label(isTc)
        is SearchScope.ByBook -> {
            if (isCurrentBookScope) {
                defaultScopeLabel
            } else {
                books.firstOrNull { it.id == sc.bookId }?.name(isTc) ?: defaultScopeLabel
            }
        }
        SearchScope.All -> defaultScopeLabel
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = {
                        keyboardController?.hide()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text(if (isTc) "全文搜尋" else "全文搜索") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .imePadding()
        ) {
            OutlinedTextField(
                value = textFieldValue,
                onValueChange = { newValue ->
                    textFieldValue = newValue
                    if (newValue.text != searchState.query) {
                        viewModel.updateSearchQuery(newValue.text)
                    }
                },
                placeholder = {
                    Text(if (isTc) "輸入關鍵字" else "输入关键词")
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = textFieldValue.text.isNotEmpty(),
                        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleIn(
                            initialScale = 0.8f,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
                        ),
                        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + scaleOut(
                            targetScale = 0.8f,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
                        )
                    ) {
                        IconButton(
                            onClick = {
                                textFieldValue = TextFieldValue("")
                                viewModel.updateSearchQuery("")
                                focusRequester.requestFocus()
                                keyboardController?.show()
                            }
                        ) {
                            Icon(Icons.Rounded.Clear, contentDescription = "清除")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .focusRequester(focusRequester)
            )

            Spacer(Modifier.height(10.dp))

            // Single horizontal M3 Expressive FilterChip row (no extra vertical footprint)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "scope_picker") {
                    ExpressiveSearchFilterChip(
                        selected = isCustomSheetScope,
                        label = scopeChipLabel,
                        hasDropdown = true,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            keyboardController?.hide()
                            showScopeSheet = true
                        }
                    )
                }
                if (currentBook != null) {
                    item(key = "current_book") {
                        ExpressiveSearchFilterChip(
                            selected = isCurrentBookScope,
                            label = (if (isTc) "當前：" else "当前：") + currentBook.name(isTc),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.updateSearchScope(
                                    if (isCurrentBookScope) SearchScope.All
                                    else SearchScope.ByBook(currentBook.id)
                                )
                            }
                        )
                    }
                }
                item(key = "bookmarks_only") {
                    ExpressiveSearchFilterChip(
                        selected = searchState.bookmarksOnly,
                        label = if (isTc) "僅書籤" else "仅书签",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleSearchBookmarksOnly()
                        }
                    )
                }
                item(key = "include_footnotes") {
                    ExpressiveSearchFilterChip(
                        selected = searchState.includeFootnotes,
                        label = if (isTc) "含腳註" else "含脚注",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleSearchIncludeFootnotes()
                        }
                    )
                }
            }

            // Live count & active filter summary bar
            val showSummaryBar = (searchState.query.isNotBlank() && !searchState.isSearching) ||
                searchState.hasActiveFilters
            AnimatedVisibility(
                visible = showSummaryBar,
                enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                    fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
            ) {
                val scopeSummaryLabel = describeScope(searchState.scope, books, isTc)
                val summaryText = buildString {
                    if (searchState.query.isNotBlank() && !searchState.isSearching) {
                        if (scopeSummaryLabel != null) {
                            append(if (isTc) "在「$scopeSummaryLabel」中找到 " else "在「$scopeSummaryLabel」中找到 ")
                        } else {
                            append(if (isTc) "共找到 " else "共找到 ")
                        }
                        append(searchState.totalCount)
                        append(if (isTc) " 節" else " 节")
                        if (searchState.totalCount > searchState.results.size && searchState.results.isNotEmpty()) {
                            append(
                                if (isTc) "（顯示前 ${searchState.results.size} 節）"
                                else "（显示前 ${searchState.results.size} 节）"
                            )
                        }
                        if (tokens.size > 1) {
                            append(if (isTc) " · 空格多詞" else " · 空格多词")
                        }
                    } else if (searchState.hasActiveFilters) {
                        val parts = buildList {
                            if (scopeSummaryLabel != null) add(scopeSummaryLabel)
                            if (searchState.bookmarksOnly) add(if (isTc) "僅書籤" else "仅书签")
                            if (searchState.includeFootnotes) add(if (isTc) "含腳註" else "含脚注")
                        }
                        append((if (isTc) "已選篩選：" else "已选筛选：") + parts.joinToString(" · "))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (searchState.hasActiveFilters) {
                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.clearSearchFilters()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(
                                text = if (isTc) "清除篩選" else "清除筛选",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = searchState.isSearching,
                enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                    fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
            ) {
                LinearWavyProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.height(6.dp))

            val itemSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
            val itemEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

            if (searchState.query.isNotBlank() && !searchState.isSearching && searchState.results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val emptyMsg = when {
                            searchState.bookmarksOnly && bookmarks.isEmpty() ->
                                if (isTc) "目前尚無已收藏的書籤" else "当前暂无已收藏的书签"
                            searchState.hasActiveFilters ->
                                if (isTc) "目前篩選條件下未找到相關經文" else "当前筛选条件下未找到相关经文"
                            else ->
                                if (isTc) "未找到相關經文" else "未找到相关经文"
                        }
                        Text(
                            text = emptyMsg,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (searchState.hasActiveFilters) {
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = { viewModel.clearSearchFilters() }) {
                                Text(if (isTc) "清除篩選並搜尋全部" else "清除筛选并搜索全部")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = innerPadding.calculateBottomPadding() + 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = searchState.results,
                        key = { "${it.bookId}_${it.chapter}_${it.verse}" }
                    ) { item ->
                        val isBookmarked = verseKey(item.bookId, item.chapter, item.verse) in bookmarkedKeySet
                        val hitColor = MaterialTheme.colorScheme.onPrimaryContainer
                        val hitBg = MaterialTheme.colorScheme.primaryContainer
                        val matchedFootnote = remember(item, tokens, searchState.includeFootnotes, isTc) {
                            if (!searchState.includeFootnotes || tokens.isEmpty()) {
                                null
                            } else {
                                item.footnotes(isTc).firstOrNull { note ->
                                    tokens.any { tok -> note.contains(tok, ignoreCase = true) }
                                }
                            }
                        }

                        Surface(
                            onClick = {
                                keyboardController?.hide()
                                onNavigateToVerse(item.bookId, item.chapter, item.verse)
                            },
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    fadeInSpec = itemEffectsSpec,
                                    placementSpec = itemSpatialSpec,
                                    fadeOutSpec = itemEffectsSpec
                                )
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${item.bookName(isTc)} ${item.chapter}:${item.verse}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (isBookmarked) {
                                        Icon(
                                            Icons.Rounded.Bookmark,
                                            contentDescription = if (isTc) "已收藏書籤" else "已收藏书签",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                val text = item.text(isTc)
                                val highlighted = remember(text, tokens, hitColor, hitBg) {
                                    highlightSearchTokens(text, tokens, hitColor, hitBg)
                                }
                                Text(
                                    text = highlighted,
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
                                if (matchedFootnote != null) {
                                    Spacer(Modifier.height(8.dp))
                                    val fnPrefix = if (isTc) "腳註命中：" else "脚注命中："
                                    val fnAnnotated = remember(matchedFootnote, tokens, hitColor, hitBg, fnPrefix) {
                                        buildAnnotatedString {
                                            append(fnPrefix)
                                            append(highlightSearchTokens(matchedFootnote, tokens, hitColor, hitBg))
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = fnAnnotated,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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

    if (showScopeSheet) {
        SearchScopeSheet(
            currentScope = searchState.scope,
            books = books,
            isTraditional = isTc,
            onSelectScope = { scope ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.updateSearchScope(scope)
            },
            onDismiss = { showScopeSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveSearchFilterChip(
    selected: Boolean,
    label: String,
    hasDropdown: Boolean = false,
    onClick: () -> Unit
) {
    // M3 Expressive shape morph: 12dp rounded rect unselected -> full pill when selected
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 20.dp else 12.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "filter_chip_corner"
    )
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(cornerRadius),
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                )
            }
        } else {
            null
        },
        trailingIcon = if (hasDropdown) {
            {
                Icon(
                    Icons.Rounded.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            null
        }
    )
}

private enum class TopScopeTab {
    ALL,
    OT,
    NT
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
private fun SearchScopeSheet(
    currentScope: SearchScope,
    books: List<Book>,
    isTraditional: Boolean,
    onSelectScope: (SearchScope) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    val initialTab = when (currentScope) {
        SearchScope.All -> TopScopeTab.ALL
        is SearchScope.ByTestament -> {
            if (currentScope.testament == Testament.OT) TopScopeTab.OT else TopScopeTab.NT
        }
        is SearchScope.ByDivision -> {
            if (currentScope.division.testament == Testament.OT) TopScopeTab.OT else TopScopeTab.NT
        }
        is SearchScope.ByBook -> {
            when (books.firstOrNull { it.id == currentScope.bookId }?.testament) {
                Testament.OT -> TopScopeTab.OT
                Testament.NT -> TopScopeTab.NT
                null -> TopScopeTab.ALL
            }
        }
    }
    var browsingTab by remember { mutableStateOf(initialTab) }

    val selectedTopTab: TopScopeTab? = when (currentScope) {
        SearchScope.All -> TopScopeTab.ALL
        is SearchScope.ByTestament -> {
            if (currentScope.testament == Testament.OT) TopScopeTab.OT else TopScopeTab.NT
        }
        else -> null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 640.dp)
                .padding(horizontal = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isTraditional) "篩選範圍" else "筛选范围",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                AnimatedVisibility(
                    visible = currentScope != SearchScope.All,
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
                            browsingTab = TopScopeTab.ALL
                            onSelectScope(SearchScope.All)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(if (isTraditional) "恢復全部" else "恢复全部")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            ExpressiveConnectedButtonGroup(
                options = listOf(
                    TopScopeTab.ALL to "全部",
                    TopScopeTab.OT to (if (isTraditional) "舊約 (39)" else "旧约 (39)"),
                    TopScopeTab.NT to (if (isTraditional) "新約 (27)" else "新约 (27)")
                ),
                selected = selectedTopTab,
                onSelect = { tab ->
                    browsingTab = tab
                    when (tab) {
                        TopScopeTab.ALL -> onSelectScope(SearchScope.All)
                        TopScopeTab.OT -> onSelectScope(SearchScope.ByTestament(Testament.OT))
                        TopScopeTab.NT -> onSelectScope(SearchScope.ByTestament(Testament.NT))
                    }
                }
            )
            Spacer(Modifier.height(12.dp))

            val tabSlideSpec = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
            val tabFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(
                targetState = browsingTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    if (forward) {
                        (slideInHorizontally(tabSlideSpec) { it / 8 } +
                            fadeIn(tabFadeSpec)) togetherWith
                            (slideOutHorizontally(tabSlideSpec) { -it / 8 } +
                                fadeOut(tabFadeSpec))
                    } else {
                        (slideInHorizontally(tabSlideSpec) { -it / 8 } +
                            fadeIn(tabFadeSpec)) togetherWith
                            (slideOutHorizontally(tabSlideSpec) { it / 8 } +
                                fadeOut(tabFadeSpec))
                    }
                },
                label = "search_scope_tab_content"
            ) { activeTab ->
                val tabTestament = when (activeTab) {
                    TopScopeTab.ALL -> null
                    TopScopeTab.OT -> Testament.OT
                    TopScopeTab.NT -> Testament.NT
                }
                val groupedDivisions = remember(books, tabTestament) {
                    val byId = books.associateBy { it.id }
                    BibleDivision.entries
                        .filter { tabTestament == null || it.testament == tabTestament }
                        .mapNotNull { div ->
                            val divBooks = div.bookIds.mapNotNull { byId[it] }
                            if (divBooks.isEmpty()) null else div to divBooks
                        }
                }
                val scrollState = rememberScrollState()
                val scopeOverscroll = rememberOverscrollEffect()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .preventSheetDismissUntilTopGesture(scopeOverscroll)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState, overscrollEffect = scopeOverscroll)
                            .navigationBarsPadding()
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        groupedDivisions.forEachIndexed { divIdx, (division, divBooks) ->
                            val isDivisionSelected = currentScope == SearchScope.ByDivision(division)
                            if (divBooks.size > 1) {
                                val divCorner by animateDpAsState(
                                    targetValue = if (isDivisionSelected) 18.dp else 10.dp,
                                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                    label = "div_header_corner"
                                )
                                val divBg by animateColorAsState(
                                    targetValue = if (isDivisionSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "div_header_bg"
                                )
                                val divFg by animateColorAsState(
                                    targetValue = if (isDivisionSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    label = "div_header_fg"
                                )
                                Surface(
                                    onClick = { onSelectScope(SearchScope.ByDivision(division)) },
                                    shape = RoundedCornerShape(divCorner),
                                    color = divBg,
                                    modifier = Modifier.padding(top = if (divIdx == 0) 2.dp else 8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        AnimatedVisibility(
                                            visible = isDivisionSelected,
                                            enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                                                expandHorizontally(MaterialTheme.motionScheme.fastSpatialSpec()),
                                            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                                                shrinkHorizontally(MaterialTheme.motionScheme.fastSpatialSpec())
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = divFg,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                            }
                                        }
                                        Text(
                                            text = division.label(isTraditional),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = divFg
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = division.label(isTraditional),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        start = 4.dp,
                                        top = if (divIdx == 0) 2.dp else 8.dp
                                    )
                                )
                            }

                            val rows = remember(divBooks) { divBooks.chunked(3) }
                            rows.forEach { rowBooks ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowBooks.forEach { book ->
                                        val isSelectedBook = currentScope == SearchScope.ByBook(book.id)
                                        val isInSelectedDivision = currentScope is SearchScope.ByDivision &&
                                            book.id in currentScope.division.bookIds
                                        val containerColor by animateColorAsState(
                                            targetValue = when {
                                                isSelectedBook -> MaterialTheme.colorScheme.primary
                                                isInSelectedDivision -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                                            },
                                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                            label = "book_scope_bg"
                                        )
                                        val contentColor by animateColorAsState(
                                            targetValue = when {
                                                isSelectedBook -> MaterialTheme.colorScheme.onPrimary
                                                isInSelectedDivision -> MaterialTheme.colorScheme.onPrimaryContainer
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                            label = "book_scope_fg"
                                        )
                                        val corner by animateDpAsState(
                                            targetValue = if (isSelectedBook) 22.dp else 14.dp,
                                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                            label = "book_scope_corner"
                                        )
                                        Surface(
                                            onClick = { onSelectScope(SearchScope.ByBook(book.id)) },
                                            shape = RoundedCornerShape(corner),
                                            color = containerColor,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 6.dp)
                                            ) {
                                                Text(
                                                    text = book.name(isTraditional),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (isSelectedBook || isInSelectedDivision) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Normal
                                                    },
                                                    color = contentColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    repeat(3 - rowBooks.size) {
                                        Spacer(Modifier.weight(1f))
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

private fun describeScope(
    scope: SearchScope,
    books: List<Book>,
    isTraditional: Boolean
): String? = when (scope) {
    SearchScope.All -> null
    is SearchScope.ByTestament -> scope.testament.label(isTraditional)
    is SearchScope.ByDivision -> scope.division.label(isTraditional)
    is SearchScope.ByBook -> books.firstOrNull { it.id == scope.bookId }?.name(isTraditional)
}

private fun highlightSearchTokens(
    text: String,
    tokens: List<String>,
    hitColor: Color,
    hitBg: Color
): AnnotatedString = buildAnnotatedString {
    if (tokens.isEmpty() || text.isEmpty()) {
        append(text)
        return@buildAnnotatedString
    }
    val mask = BooleanArray(text.length)
    tokens.forEach { tok ->
        if (tok.isEmpty()) return@forEach
        var idx = text.indexOf(tok, startIndex = 0, ignoreCase = true)
        while (idx >= 0) {
            val end = (idx + tok.length).coerceAtMost(text.length)
            for (i in idx until end) mask[i] = true
            idx = text.indexOf(tok, startIndex = idx + tok.length, ignoreCase = true)
        }
    }
    var i = 0
    while (i < text.length) {
        val hit = mask[i]
        var j = i + 1
        while (j < text.length && mask[j] == hit) j++
        val segment = text.substring(i, j)
        if (hit) {
            withStyle(
                SpanStyle(
                    color = hitColor,
                    background = hitBg,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(segment)
            }
        } else {
            append(segment)
        }
        i = j
    }
}
