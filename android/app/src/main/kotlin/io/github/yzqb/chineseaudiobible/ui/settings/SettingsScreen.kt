package io.github.yzqb.chineseaudiobible.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.yzqb.chineseaudiobible.BuildConfig
import io.github.yzqb.chineseaudiobible.audio.AudioPackConfig
import io.github.yzqb.chineseaudiobible.audio.AudioPackSpec
import io.github.yzqb.chineseaudiobible.audio.PackStatus
import io.github.yzqb.chineseaudiobible.data.model.AppThemeMode
import io.github.yzqb.chineseaudiobible.data.model.AudioDownloadSource
import io.github.yzqb.chineseaudiobible.data.model.ColorPaletteStyle
import io.github.yzqb.chineseaudiobible.data.model.PageMarginSize
import io.github.yzqb.chineseaudiobible.data.model.ScriptureFontWeight
import io.github.yzqb.chineseaudiobible.data.model.Testament
import io.github.yzqb.chineseaudiobible.ui.BibleViewModel
import io.github.yzqb.chineseaudiobible.ui.components.ExpressiveConnectedButtonGroup
import io.github.yzqb.chineseaudiobible.ui.components.JustifiedScriptureText
import io.github.yzqb.chineseaudiobible.ui.reader.RichScriptureParser
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    viewModel: BibleViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val otStatus by viewModel.otPackStatus.collectAsStateWithLifecycle()
    val ntStatus by viewModel.ntPackStatus.collectAsStateWithLifecycle()
    val isTc = settings.isTraditional
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var showLicenseDialog by remember { mutableStateOf(false) }
    var pendingDeletePack by remember { mutableStateOf<AudioPackSpec?>(null) }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = viewModel.settingsScrollIndex,
        initialFirstVisibleItemScrollOffset = viewModel.settingsScrollOffset
    )
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (idx, off) ->
                viewModel.saveSettingsScrollPosition(idx, off)
            }
    }
    DisposableEffect(listState) {
        onDispose {
            viewModel.saveSettingsScrollPosition(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset
            )
        }
    }

    // Non-deprecated SliderState for discrete font size (14..30 step 2) & line height (1.0..2.0 step 0.2)
    val fontSliderState = remember {
        SliderState(
            value = settings.fontSizeSp.roundToInt().toFloat().coerceIn(14f, 30f),
            steps = 7,
            trackRange = 14f..30f
        )
    }
    LaunchedEffect(settings.fontSizeSp) {
        if (!fontSliderState.isDragging) {
            fontSliderState.value = settings.fontSizeSp.roundToInt().toFloat().coerceIn(14f, 30f)
        }
    }

    val lineSliderState = remember {
        SliderState(
            value = settings.lineHeightMultiplier.coerceIn(1.0f, 2.0f),
            steps = 4,
            trackRange = 1.0f..2.0f
        )
    }
    LaunchedEffect(settings.lineHeightMultiplier) {
        if (!lineSliderState.isDragging) {
            lineSliderState.value = settings.lineHeightMultiplier.coerceIn(1.0f, 2.0f)
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text(if (isTc) "設定" else "设置") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Audio Resources (M3 Expressive Segmented Cards)
            item {
                SectionHeader(if (isTc) "音訊資源" else "音频资源")
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    AudioPackCard(
                        spec = AudioPackConfig.OT,
                        status = otStatus,
                        isTraditional = isTc,
                        shape = segmentShape(SegmentPos.TOP),
                        onDownload = { viewModel.startPackDownload(Testament.OT) },
                        onPause = { viewModel.pausePackDownload(Testament.OT) },
                        onDelete = { pendingDeletePack = AudioPackConfig.OT }
                    )
                    AudioPackCard(
                        spec = AudioPackConfig.NT,
                        status = ntStatus,
                        isTraditional = isTc,
                        shape = segmentShape(SegmentPos.MIDDLE),
                        onDownload = { viewModel.startPackDownload(Testament.NT) },
                        onPause = { viewModel.pausePackDownload(Testament.NT) },
                        onDelete = { pendingDeletePack = AudioPackConfig.NT }
                    )
                    Surface(
                        shape = segmentShape(SegmentPos.BOTTOM),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = if (isTc) "音訊線路" else "音频线路",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            ExpressiveConnectedButtonGroup(
                                options = listOf(
                                    AudioDownloadSource.GITHUB to "GitHub",
                                    AudioDownloadSource.GH_PROXY to "gh-proxy"
                                ),
                                selected = settings.audioSource,
                                onSelect = { viewModel.setAudioSource(it) }
                            )
                        }
                    }
                }
            }

            // Section 2: Appearance Theme (M3 Expressive Segmented Cards)
            item {
                SectionHeader(if (isTc) "外觀主題" else "外观主题")
                Spacer(Modifier.height(8.dp))
                val showPaletteSegment = !supportsDynamicColor || !settings.useDynamicColor
                val dynamicBottomCorner by animateDpAsState(
                    targetValue = if (showPaletteSegment) 6.dp else 20.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "dynamic_seg_corner"
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = segmentShape(SegmentPos.TOP),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = if (isTc) "主題模式" else "主题模式",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            ExpressiveConnectedButtonGroup(
                                options = listOf(
                                    AppThemeMode.SYSTEM to (if (isTc) "跟隨系統" else "跟随系统"),
                                    AppThemeMode.LIGHT to (if (isTc) "淺色" else "浅色"),
                                    AppThemeMode.DARK to (if (isTc) "深色" else "深色")
                                ),
                                selected = settings.themeMode,
                                onSelect = { viewModel.setThemeMode(it) }
                            )
                        }
                    }

                    if (supportsDynamicColor) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 6.dp,
                                topEnd = 6.dp,
                                bottomStart = dynamicBottomCorner,
                                bottomEnd = dynamicBottomCorner
                            ),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SettingSwitchRow(
                                title = if (isTc) "動態配色" else "动态配色",
                                checked = settings.useDynamicColor,
                                onCheckedChange = { viewModel.setUseDynamicColor(it) },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showPaletteSegment,
                        enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                            fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                        exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) +
                            fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
                    ) {
                        Surface(
                            shape = segmentShape(SegmentPos.BOTTOM),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = if (isTc) "配色風格" else "配色风格",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(8.dp))
                                ExpressiveConnectedButtonGroup(
                                    options = listOf(
                                        ColorPaletteStyle.STANDARD to (if (isTc) "預設" else "默认"),
                                        ColorPaletteStyle.EYE_CARE to (if (isTc) "護眼" else "护眼")
                                    ),
                                    selected = settings.paletteStyle,
                                    onSelect = { viewModel.setPaletteStyle(it) }
                                )
                            }
                        }
                    }
                }
            }

            // Section 3: Reading & Typography (M3 Expressive Segmented Cards)
            item {
                SectionHeader(if (isTc) "閱讀排版" else "阅读排版")
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = segmentShape(SegmentPos.TOP),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "文字版本",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            ExpressiveConnectedButtonGroup(
                                options = listOf(
                                    false to (if (isTc) "簡體中文" else "简体中文"),
                                    true to (if (isTc) "繁體中文" else "繁体中文")
                                ),
                                selected = isTc,
                                onSelect = { viewModel.setTraditional(it) }
                            )
                        }
                    }

                    Surface(
                        shape = segmentShape(SegmentPos.MIDDLE),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Unified Live Typography Preview Card
                            val isTypographyModified =
                                settings.fontSizeSp.roundToInt() != 18 ||
                                    settings.fontWeight != ScriptureFontWeight.NORMAL ||
                                    abs(settings.lineHeightMultiplier - 1.4f) > 0.01f ||
                                    settings.pageMargin != PageMarginSize.MEDIUM
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                            Text(
                                text = if (isTc) "排版預覽" else "排版预览",
                                style = MaterialTheme.typography.titleMedium
                            )
                            AnimatedVisibility(
                                visible = isTypographyModified,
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
                                        viewModel.resetTypographyDefaults()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text(if (isTc) "恢復預設" else "恢复默认")
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))

                        val previewHorizontalPad by animateDpAsState(
                            targetValue = (settings.pageMargin.startDp - 4).coerceAtLeast(12).dp,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "preview_horizontal_margin"
                        )
                        val verseNumColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f)
                        val previewSampleText = if (isTc) {
                            "起初，神創造天地。地是空虛混沌，淵面黑暗；神的靈運行在水面上。"
                        } else {
                            "起初，神创造天地。地是空虚混沌，渊面黑暗；神的灵运行在水面上。"
                        }
                        val (previewAnnotated, previewPrefixLen) = remember(
                            previewSampleText,
                            settings.fontSizeSp,
                            verseNumColor
                        ) {
                            RichScriptureParser.buildVerseWithInlineNumber(
                                verseLabel = "1",
                                body = androidx.compose.ui.text.AnnotatedString(previewSampleText),
                                bodyFontSizeSp = settings.fontSizeSp,
                                verseNumColor = verseNumColor,
                                isEmphasized = false
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec())
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = previewHorizontalPad, vertical = 14.dp)
                            ) {
                                JustifiedScriptureText(
                                    text = previewAnnotated,
                                    fontSize = settings.fontSizeSp.sp,
                                    lineHeight = settings.effectiveLineHeightSp().sp,
                                    fontWeight = FontWeight(settings.fontWeight.weightValue),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    justify = true,
                                    nonJustifiedPrefixLength = previewPrefixLen,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Font Size (14..30, step 2, 9 stops)
                        Spacer(Modifier.height(16.dp))
                        val currentFontInt = settings.fontSizeSp.roundToInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isTc) "字號" else "字号",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "$currentFontInt",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    val next = (currentFontInt - 2).coerceAtLeast(14)
                                    if (next != currentFontInt) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setFontSizeSp(next.toFloat())
                                    }
                                },
                                enabled = currentFontInt > 14
                            ) {
                                Icon(
                                    Icons.Rounded.Remove,
                                    contentDescription = if (isTc) "減小字號" else "减小字号",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Slider(
                                state = fontSliderState,
                                onValueChange = { raw ->
                                    val stepIdx = round((raw - 14f) / 2f).toInt().coerceIn(0, 8)
                                    val snapped = 14 + stepIdx * 2
                                    fontSliderState.value = snapped.toFloat()
                                    if (snapped != currentFontInt) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setFontSizeSp(snapped.toFloat())
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalIconButton(
                                onClick = {
                                    val next = (currentFontInt + 2).coerceAtMost(30)
                                    if (next != currentFontInt) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setFontSizeSp(next.toFloat())
                                    }
                                },
                                enabled = currentFontInt < 30
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = if (isTc) "增大字號" else "增大字号",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Line Height (1.0x..2.0x, step 0.2x, 6 stops)
                        Spacer(Modifier.height(12.dp))
                        val currentLineStepIdx = round((settings.lineHeightMultiplier - 1.0f) / 0.2f).toInt().coerceIn(0, 5)
                        val currentLineMult = (10 + currentLineStepIdx * 2) / 10f
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isTc) "行距倍數" else "行距倍数",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "%.1fx".format(currentLineMult),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    val nextIdx = (currentLineStepIdx - 1).coerceAtLeast(0)
                                    if (nextIdx != currentLineStepIdx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setLineHeightMultiplier((10 + nextIdx * 2) / 10f)
                                    }
                                },
                                enabled = currentLineStepIdx > 0
                            ) {
                                Icon(
                                    Icons.Rounded.Remove,
                                    contentDescription = if (isTc) "減小行距" else "减小行距",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Slider(
                                state = lineSliderState,
                                onValueChange = { raw ->
                                    val snappedIdx = round((raw - 1.0f) / 0.2f).toInt().coerceIn(0, 5)
                                    val snappedMult = (10 + snappedIdx * 2) / 10f
                                    lineSliderState.value = snappedMult
                                    if (snappedIdx != currentLineStepIdx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setLineHeightMultiplier(snappedMult)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalIconButton(
                                onClick = {
                                    val nextIdx = (currentLineStepIdx + 1).coerceAtMost(5)
                                    if (nextIdx != currentLineStepIdx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setLineHeightMultiplier((10 + nextIdx * 2) / 10f)
                                    }
                                },
                                enabled = currentLineStepIdx < 5
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = if (isTc) "增大行距" else "增大行距",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Scripture Font Weight (Pixel-safe 400 / 500 / 600)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (isTc) "字重" else "字重",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        ExpressiveConnectedButtonGroup(
                            options = ScriptureFontWeight.entries.map { it to it.label(isTc) },
                            selected = settings.fontWeight,
                            onSelect = { w ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setFontWeight(w)
                            }
                        )

                        // Horizontal Page Margin (Text Column Width)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (isTc) "左右邊距" else "左右边距",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        ExpressiveConnectedButtonGroup(
                            options = PageMarginSize.entries.map { it to it.label(isTc) },
                            selected = settings.pageMargin,
                            onSelect = { viewModel.setPageMargin(it) }
                        )
                        }
                    }

                    Surface(
                        shape = segmentShape(SegmentPos.MIDDLE),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingSwitchRow(
                            title = if (isTc) "顯示人名地名專名線" else "显示人名地名专名线",
                            checked = settings.showProperNameUnderline,
                            onCheckedChange = { viewModel.setShowProperNameUnderline(it) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        shape = segmentShape(SegmentPos.BOTTOM),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingSwitchRow(
                            title = if (isTc) "顯示平行經文引用" else "显示平行经文引用",
                            checked = settings.showCrossRefs,
                            onCheckedChange = { viewModel.setShowCrossRefs(it) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Section 4: Playback Settings (M3 Expressive Segmented Cards)
            item {
                SectionHeader(if (isTc) "播放設定" else "播放设置")
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = segmentShape(SegmentPos.TOP),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = if (isTc) "快退 / 快進時長" else "快退 / 快进时长",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            ExpressiveConnectedButtonGroup(
                                options = listOf(5 to "5 秒", 10 to "10 秒", 15 to "15 秒"),
                                selected = settings.seekIncrementSeconds,
                                onSelect = { viewModel.setSeekIncrementSeconds(it) }
                            )
                        }
                    }

                    Surface(
                        shape = segmentShape(SegmentPos.MIDDLE),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingSwitchRow(
                            title = if (isTc) "播放時自動跟隨" else "播放时自动跟随",
                            checked = settings.autoScrollToActiveVerse,
                            onCheckedChange = { viewModel.setAutoScrollToActiveVerse(it) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        shape = segmentShape(SegmentPos.MIDDLE),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingSwitchRow(
                            title = if (isTc) "自動連播下一章" else "自动连播下一章",
                            checked = settings.autoContinueNextChapter,
                            onCheckedChange = { viewModel.setAutoContinueNextChapter(it) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        shape = segmentShape(SegmentPos.BOTTOM),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingSwitchRow(
                            title = if (isTc) "播放時保持螢幕常亮" else "播放时保持屏幕常亮",
                            checked = settings.keepScreenOnWhilePlaying,
                            onCheckedChange = { viewModel.setKeepScreenOnWhilePlaying(it) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Section 5: About (Material 3 Expressive segmented list items)
            item {
                SectionHeader(if (isTc) "關於" else "关于")
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ListItem(
                            onClick = { /* Reserved for future GitHub Releases update check */ },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
                            supportingContent = { Text("v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})") }
                        ) {
                            Text(if (isTc) "中文有聲聖經" else "中文有声圣经")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ListItem(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AudioPackConfig.REPO_URL))
                                context.startActivity(intent)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
                            supportingContent = { Text("github.com/yzqb/ChineseAudioBible") },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        ) {
                            Text(if (isTc) "原始碼" else "源代码")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ListItem(
                            onClick = { showLicenseDialog = true },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = { Icon(Icons.Rounded.Description, contentDescription = null) },
                            supportingContent = { Text("MIT License") }
                        ) {
                            Text(if (isTc) "開源授權" else "开源协议")
                        }
                    }
                }
            }
        }
    }

    // Confirmation dialog before deleting a downloaded offline audio pack or partial cache
    pendingDeletePack?.let { spec ->
        val label = spec.testament.label(isTc)
        val currentStatus = if (spec.testament == Testament.OT) otStatus else ntStatus
        val isInstalled = currentStatus is PackStatus.Installed
        val partialBytes = when (currentStatus) {
            is PackStatus.NotInstalled -> currentStatus.partialBytes
            is PackStatus.Error -> currentStatus.partialBytes
            else -> 0L
        }
        val sizeStr = "%.0f MB".format(spec.sizeMb)
        val partialStr = "%.1f MB".format(partialBytes / (1024.0 * 1024.0))
        AlertDialog(
            onDismissRequest = { pendingDeletePack = null },
            title = {
                Text(
                    if (isInstalled) {
                        if (isTc) "刪除離線音訊" else "删除离线音频"
                    } else {
                        if (isTc) "清除下載快取" else "清除下载缓存"
                    }
                )
            },
            text = {
                Text(
                    if (isInstalled) {
                        if (isTc) {
                            "確定要刪除${label}離線音訊（約 $sizeStr）嗎？刪除後將改回線上播放。"
                        } else {
                            "确定要删除${label}离线音频（约 $sizeStr）吗？删除后将改回在线播放。"
                        }
                    } else {
                        if (isTc) {
                            "確定要清除${label}未完成的下載快取（已下載 $partialStr）嗎？清除後將從頭重新下載。"
                        } else {
                            "确定要清除${label}未完成的下载缓存（已下载 $partialStr）吗？清除后将从头重新下载。"
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePack(spec.testament)
                        pendingDeletePack = null
                    }
                ) {
                    Text(
                        text = if (isInstalled) {
                            if (isTc) "刪除" else "删除"
                        } else {
                            "清除"
                        },
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePack = null }) {
                    Text("取消")
                }
            }
        )
    }

    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = { Text(if (isTc) "開源授權" else "开源协议") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = """
MIT License

Copyright (c) 2026 yzqb

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT.

---
${if (isTc) "第三方開源元件（Apache-2.0）：" else "第三方开源组件（Apache-2.0）："}
• AndroidX Core, Activity, Lifecycle, DataStore
• Jetpack Compose & Material 3
• AndroidX Media3 (ExoPlayer & MediaSession)
• OkHttp & Kotlinx Coroutines

${if (isTc) "經文文本：" else "经文文本："}
• ${if (isTc) "中文和合本（公有領域，來源 eBible.org）" else "中文和合本（公有领域，来源 eBible.org）"}
                        """.trimIndent(),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicenseDialog = false }) {
                    Text(if (isTc) "關閉" else "关闭")
                }
            }
        )
    }
}

private enum class SegmentPos { TOP, MIDDLE, BOTTOM, SINGLE }

private fun segmentShape(pos: SegmentPos): Shape = when (pos) {
    SegmentPos.TOP -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    SegmentPos.MIDDLE -> RoundedCornerShape(6.dp)
    SegmentPos.BOTTOM -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
    SegmentPos.SINGLE -> RoundedCornerShape(20.dp)
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp)
    )
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = { next ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(next)
                }
            )
            .then(modifier)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            thumbContent = if (checked) {
                {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            } else {
                null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AudioPackCard(
    spec: AudioPackSpec,
    status: PackStatus,
    isTraditional: Boolean,
    shape: Shape = MaterialTheme.shapes.large,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onDelete: () -> Unit
) {
    val label = spec.testament.label(isTraditional)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTraditional) "${label}離線音訊" else "${label}离线音频",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "%.1f MB".format(spec.sizeMb),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                when (status) {
                    is PackStatus.Installed -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isTraditional) "已下載" else "已下载",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = onDelete) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = if (isTraditional) "刪除" else "删除"
                                )
                            }
                        }
                    }
                    is PackStatus.Downloading -> {
                        FilledTonalButton(onClick = onPause) {
                            Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isTraditional) "暫停" else "暂停")
                        }
                    }
                    PackStatus.Verifying -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LoadingIndicator(modifier = Modifier.size(28.dp))
                            Text(
                                text = if (isTraditional) "校驗中…" else "校验中…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    is PackStatus.NotInstalled, is PackStatus.Error -> {
                        val partial = when (status) {
                            is PackStatus.NotInstalled -> status.partialBytes
                            is PackStatus.Error -> status.partialBytes
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (partial > 0L) {
                                IconButton(onClick = onDelete) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = if (isTraditional) "清除快取" else "清除缓存"
                                    )
                                }
                            }
                            Button(onClick = onDownload) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (partial > 0L) {
                                        if (isTraditional) "繼續下載" else "继续下载"
                                    } else {
                                        if (isTraditional) "下載" else "下载"
                                    }
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = status is PackStatus.Downloading || status is PackStatus.Verifying || status is PackStatus.Error,
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    when (status) {
                        is PackStatus.Downloading -> {
                            Spacer(Modifier.height(10.dp))
                            LinearWavyProgressIndicator(
                                progress = { status.progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(4.dp))
                            val mbDone = status.bytesDownloaded / (1024.0 * 1024.0)
                            val mbTotal = status.totalBytes / (1024.0 * 1024.0)
                            val speedMb = status.speedBytesPerSec / (1024.0 * 1024.0)
                            Text(
                                text = "%.1f / %.1f MB (%.1f MB/s)".format(mbDone, mbTotal, speedMb),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        PackStatus.Verifying -> {
                            Spacer(Modifier.height(10.dp))
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is PackStatus.Error -> {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = status.message(isTraditional),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}
