package io.github.yzqb.chineseaudiobible.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import io.github.yzqb.chineseaudiobible.data.model.Testament
import io.github.yzqb.chineseaudiobible.ui.BibleViewModel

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
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var showLicenseDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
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
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Offline Audio Packs (OT before NT, clean titles, GitHub / gh-proxy switch)
            item {
                SectionHeader(if (isTc) "離線音訊包" else "离线音频包")
                Spacer(Modifier.height(8.dp))
                AudioPackCard(
                    spec = AudioPackConfig.OT,
                    status = otStatus,
                    isTraditional = isTc,
                    onDownload = { viewModel.startPackDownload(Testament.OT) },
                    onPause = { viewModel.pausePackDownload(Testament.OT) },
                    onDelete = { viewModel.deletePack(Testament.OT) }
                )
                Spacer(Modifier.height(10.dp))
                AudioPackCard(
                    spec = AudioPackConfig.NT,
                    status = ntStatus,
                    isTraditional = isTc,
                    onDownload = { viewModel.startPackDownload(Testament.NT) },
                    onPause = { viewModel.pausePackDownload(Testament.NT) },
                    onDelete = { viewModel.deletePack(Testament.NT) }
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (isTc) "下載來源" else "下载源",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = settings.audioSource == AudioDownloadSource.GITHUB,
                                onClick = { viewModel.setAudioSource(AudioDownloadSource.GITHUB) },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) { Text("GitHub") }
                            SegmentedButton(
                                selected = settings.audioSource == AudioDownloadSource.GH_PROXY,
                                onClick = { viewModel.setAudioSource(AudioDownloadSource.GH_PROXY) },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) { Text(if (isTc) "鏡像加速 (gh-proxy)" else "镜像加速 (gh-proxy)") }
                        }
                    }
                }
            }

            // Section 2: App Theme
            item {
                SectionHeader(if (isTc) "應用主題" else "应用主题")
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (isTc) "主題模式" else "主题模式",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        val themeOptions = listOf(
                            AppThemeMode.SYSTEM to (if (isTc) "跟隨系統" else "跟随系统"),
                            AppThemeMode.LIGHT to (if (isTc) "淺色" else "浅色"),
                            AppThemeMode.DARK to (if (isTc) "深色" else "深色")
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            themeOptions.forEachIndexed { idx, (mode, label) ->
                                SegmentedButton(
                                    selected = settings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, themeOptions.size)
                                ) { Text(label) }
                            }
                        }

                        if (supportsDynamicColor) {
                            Spacer(Modifier.height(12.dp))
                            SettingSwitchRow(
                                title = "Dynamic Color",
                                checked = settings.useDynamicColor,
                                onCheckedChange = { viewModel.setUseDynamicColor(it) }
                            )
                        }

                        if (!supportsDynamicColor || !settings.useDynamicColor) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (isTc) "配色風格" else "配色风格",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = settings.paletteStyle == ColorPaletteStyle.STANDARD,
                                    onClick = { viewModel.setPaletteStyle(ColorPaletteStyle.STANDARD) },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                                ) { Text(if (isTc) "標準" else "标准") }
                                SegmentedButton(
                                    selected = settings.paletteStyle == ColorPaletteStyle.EYE_CARE,
                                    onClick = { viewModel.setPaletteStyle(ColorPaletteStyle.EYE_CARE) },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                                ) { Text(if (isTc) "護眼" else "护眼") }
                            }
                        }
                    }
                }
            }

            // Section 3: Reading & Appearance
            item {
                SectionHeader(if (isTc) "閱讀與外觀" else "阅读与外观")
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "文字版本",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = !isTc,
                                onClick = { viewModel.setTraditional(false) },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) { Text(if (isTc) "簡體中文" else "简体中文") }
                            SegmentedButton(
                                selected = isTc,
                                onClick = { viewModel.setTraditional(true) },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) { Text(if (isTc) "繁體中文" else "繁体中文") }
                        }

                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isTc) "經文字號" else "经文字号",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${settings.fontSizeSp.toInt()} sp",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.fontSizeSp,
                            onValueChange = { viewModel.setFontSizeSp(it) },
                            valueRange = 14f..28f
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isTc) {
                                    "起初，神創造天地。地是空虛混沌，淵面黑暗；神的靈運行在水面上。"
                                } else {
                                    "起初，神创造天地。地是空虚混沌，渊面黑暗；神的灵运行在水面上。"
                                },
                                fontSize = settings.fontSizeSp.sp,
                                lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isTc) "行距倍數" else "行距倍数",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "%.2fx".format(settings.lineHeightMultiplier),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = settings.lineHeightMultiplier,
                            onValueChange = { viewModel.setLineHeightMultiplier(it) },
                            valueRange = 1.4f..2.0f
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        SettingSwitchRow(
                            title = if (isTc) "顯示人名地名專名線" else "显示人名地名专名线",
                            checked = settings.showProperNameUnderline,
                            onCheckedChange = { viewModel.setShowProperNameUnderline(it) }
                        )
                        SettingSwitchRow(
                            title = if (isTc) "顯示平行經文引用" else "显示平行经文引用",
                            checked = settings.showCrossRefs,
                            onCheckedChange = { viewModel.setShowCrossRefs(it) }
                        )
                        SettingSwitchRow(
                            title = if (isTc) "朗讀時自動捲動跟隨" else "朗读时自动滚动跟随",
                            checked = settings.autoScrollToActiveVerse,
                            onCheckedChange = { viewModel.setAutoScrollToActiveVerse(it) }
                        )
                        SettingSwitchRow(
                            title = if (isTc) "播完自動連播下一章" else "播完自动连播下一章",
                            checked = settings.autoContinueNextChapter,
                            onCheckedChange = { viewModel.setAutoContinueNextChapter(it) }
                        )
                    }
                }
            }

            // Section 4: About / Source Code / Open Source License
            item {
                SectionHeader(if (isTc) "關於" else "关于")
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
                            headlineContent = { Text(if (isTc) "有聲聖經" else "有声圣经") },
                            supportingContent = { Text("v${BuildConfig.VERSION_NAME}") }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
                            headlineContent = { Text("Source code") },
                            supportingContent = { Text("github.com/yzqb/chineseaudiobible") },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AudioPackConfig.REPO_URL))
                                context.startActivity(intent)
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = { Icon(Icons.Rounded.Description, contentDescription = null) },
                            headlineContent = { Text("Open source license") },
                            supportingContent = { Text("MIT License") },
                            modifier = Modifier.clickable { showLicenseDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = { Text("Open source license") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = """
MIT License

Copyright (c) 2026 yzqb

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT.

---
Third-party Open Source Libraries (Apache-2.0):
• AndroidX Core, Activity, Lifecycle, DataStore
• Jetpack Compose & Material 3
• AndroidX Media3 (ExoPlayer & MediaSession)
• OkHttp & Kotlinx Coroutines

Scripture Text:
• Chinese Union Version (eBible.org cmn-cu89s / cmn-cu89t, Public Domain)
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
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AudioPackCard(
    spec: AudioPackSpec,
    status: PackStatus,
    isTraditional: Boolean,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onDelete: () -> Unit
) {
    val label = spec.testament.label(isTraditional)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isTraditional) "${label}音訊包" else "${label}音频包",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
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
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除")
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
                    PackStatus.Verifying, is PackStatus.Extracting -> {
                        Text(
                            text = if (status is PackStatus.Verifying) {
                                if (isTraditional) "校驗中…" else "校验中…"
                            } else {
                                if (isTraditional) "解壓中…" else "解压中…"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    is PackStatus.NotInstalled, is PackStatus.Error -> {
                        val partial = when (status) {
                            is PackStatus.NotInstalled -> status.partialBytes
                            is PackStatus.Error -> status.partialBytes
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
                is PackStatus.Extracting -> {
                    Spacer(Modifier.height(10.dp))
                    LinearWavyProgressIndicator(
                        progress = { status.progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isTraditional) "正在解壓 ${status.doneFiles} / ${status.totalFiles}" else "正在解压 ${status.doneFiles} / ${status.totalFiles}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                is PackStatus.Error -> {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = status.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                else -> Unit
            }
        }
    }
}
