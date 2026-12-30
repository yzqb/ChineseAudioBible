package io.github.yzqb.chineseaudiobible.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yzqb.chineseaudiobible.data.model.Testament
import io.github.yzqb.chineseaudiobible.ui.BibleViewModel
import io.github.yzqb.chineseaudiobible.ui.components.ExpressiveConnectedButtonGroup

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchScreen(
    viewModel: BibleViewModel,
    onBack: () -> Unit,
    onNavigateToVerse: (bookId: Int, chapter: Int, verse: Int) -> Unit
) {
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isTc = settings.isTraditional

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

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
                .padding(horizontal = 16.dp)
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
                    .focusRequester(focusRequester)
            )

            Spacer(Modifier.height(10.dp))

            ExpressiveConnectedButtonGroup(
                options = listOf(
                    null to "全部",
                    Testament.OT to Testament.OT.label(isTc),
                    Testament.NT to Testament.NT.label(isTc)
                ),
                selected = searchState.testamentFilter,
                onSelect = { viewModel.updateSearchFilter(it) }
            )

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
                        .padding(top = 10.dp)
                )
            }
            Spacer(Modifier.height(10.dp))

            val itemSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
            val itemEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

            if (searchState.query.isNotBlank() && !searchState.isSearching && searchState.results.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isTc) "未找到相關經文" else "未找到相关经文",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = searchState.results,
                        key = { "${it.bookId}_${it.chapter}_${it.verse}" }
                    ) { item ->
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
                                Text(
                                    text = "${item.bookName(isTc)} ${item.chapter}:${item.verse}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                val text = item.text(isTc)
                                val q = searchState.query.trim()
                                val highlighted = buildAnnotatedString {
                                    if (q.isEmpty()) {
                                        append(text)
                                    } else {
                                        var cursor = 0
                                        while (cursor < text.length) {
                                            val idx = text.indexOf(q, startIndex = cursor, ignoreCase = true)
                                            if (idx < 0) {
                                                append(text.substring(cursor))
                                                break
                                            }
                                            if (idx > cursor) {
                                                append(text.substring(cursor, idx))
                                            }
                                            withStyle(
                                                SpanStyle(
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    background = MaterialTheme.colorScheme.primaryContainer,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            ) {
                                                append(text.substring(idx, idx + q.length))
                                            }
                                            cursor = idx + q.length
                                        }
                                    }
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
                            }
                        }
                    }
                }
            }
        }
    }
}
