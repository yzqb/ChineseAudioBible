package io.github.yzqb.chineseaudiobible

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.yzqb.chineseaudiobible.ui.BibleViewModel
import io.github.yzqb.chineseaudiobible.ui.bookmarks.BookmarksScreen
import io.github.yzqb.chineseaudiobible.ui.reader.ReaderScreen
import io.github.yzqb.chineseaudiobible.ui.search.SearchScreen
import io.github.yzqb.chineseaudiobible.ui.settings.SettingsScreen
import io.github.yzqb.chineseaudiobible.ui.theme.AudioBibleTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class AppDestination {
    READER,
    SEARCH,
    BOOKMARKS,
    SETTINGS
}

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Media playback works regardless; granting enables pull-down media controls on Android 13+ */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val vm: BibleViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            var destination by rememberSaveable { mutableStateOf(AppDestination.READER) }
            var lastOverlayDest by rememberSaveable { mutableStateOf(AppDestination.SETTINGS) }

            val backProgress = remember { Animatable(0f) }
            var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(destination) {
                if (destination != AppDestination.READER) {
                    lastOverlayDest = destination
                    backProgress.snapTo(0f)
                }
            }

            AudioBibleTheme(
                themeMode = settings.themeMode,
                useDynamicColor = settings.useDynamicColor,
                paletteStyle = settings.paletteStyle
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Persistent ReaderScreen underneath preserves scroll position & reveals live during Predictive Back
                    ReaderScreen(
                        viewModel = vm,
                        isForeground = destination == AppDestination.READER,
                        onOpenSearch = { destination = AppDestination.SEARCH },
                        onOpenBookmarks = { destination = AppDestination.BOOKMARKS },
                        onOpenSettings = { destination = AppDestination.SETTINGS }
                    )

                    // Subtle scrim behind overlay that brightens smoothly as user swipes back
                    AnimatedVisibility(
                        visible = destination != AppDestination.READER,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(160))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.24f * (1f - backProgress.value)))
                        )
                    }

                    // Secondary destination overlay with Material 3 Predictive Back scale, corner radius & edge shift
                    AnimatedVisibility(
                        visible = destination != AppDestination.READER,
                        enter = fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 10 },
                        exit = fadeOut(tween(160)) + scaleOut(
                            targetScale = 0.88f,
                            animationSpec = tween(160)
                        )
                    ) {
                        PredictiveBackHandler(enabled = destination != AppDestination.READER) { backEventFlow ->
                            try {
                                backEventFlow.collect { event ->
                                    swipeEdge = event.swipeEdge
                                    backProgress.snapTo(event.progress)
                                }
                                destination = AppDestination.READER
                            } catch (_: CancellationException) {
                                scope.launch {
                                    backProgress.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        }

                        val activeOverlay = if (destination != AppDestination.READER) destination else lastOverlayDest
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = backProgress.value.coerceIn(0f, 1f)
                                    val scale = 1f - 0.10f * p
                                    val shiftSign = if (swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = shiftSign * 24.dp.toPx() * p
                                    shape = RoundedCornerShape((28f * p).dp)
                                    clip = p > 0.001f
                                    shadowElevation = (12.dp * p).toPx()
                                }
                                .clickable(
                                    enabled = true,
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() }
                                ) {}
                        ) {
                            when (activeOverlay) {
                                AppDestination.SEARCH -> SearchScreen(
                                    viewModel = vm,
                                    onBack = { destination = AppDestination.READER },
                                    onNavigateToVerse = { bid, ch, vs ->
                                        vm.loadChapter(bid, ch, scrollToVerse = vs, highlightVerse = vs)
                                        destination = AppDestination.READER
                                    }
                                )
                                AppDestination.BOOKMARKS -> BookmarksScreen(
                                    viewModel = vm,
                                    onBack = { destination = AppDestination.READER },
                                    onNavigateToVerse = { bid, ch, vs ->
                                        vm.loadChapter(bid, ch, scrollToVerse = vs, highlightVerse = vs)
                                        destination = AppDestination.READER
                                    }
                                )
                                AppDestination.SETTINGS -> SettingsScreen(
                                    viewModel = vm,
                                    onBack = { destination = AppDestination.READER }
                                )
                                AppDestination.READER -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}
