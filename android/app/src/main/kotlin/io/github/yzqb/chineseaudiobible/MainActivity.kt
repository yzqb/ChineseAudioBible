package io.github.yzqb.chineseaudiobible

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.RoundedCorner
import android.view.View
import android.view.WindowManager
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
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
import kotlin.math.abs
import kotlin.math.sign

private enum class AppDestination {
    READER,
    SEARCH,
    BOOKMARKS,
    SETTINGS
}

private data class DeviceCornerRadiiDp(
    val topStart: Float = 32f,
    val topEnd: Float = 32f,
    val bottomEnd: Float = 32f,
    val bottomStart: Float = 32f
)

// Official Android Predictive Back interpolators (developer.android.com/design/ui/mobile/guides/patterns/predictive-back)
private val SystemPredictiveBackEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
private val StandardDecelerateEasing = CubicBezierEasing(0f, 0f, 0f, 1f)

private fun readDeviceCornerRadiiDp(
    view: View,
    density: Density,
    layoutDirection: LayoutDirection
): DeviceCornerRadiiDp {
    val fallback = 32f
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return DeviceCornerRadiiDp(fallback, fallback, fallback, fallback)
    }
    val insets = view.rootWindowInsets ?: return DeviceCornerRadiiDp(fallback, fallback, fallback, fallback)
    fun cornerDp(position: Int): Float {
        val px = insets.getRoundedCorner(position)?.radius ?: 0
        return if (px > 0) with(density) { px.toDp().value } else fallback
    }
    val tl = cornerDp(RoundedCorner.POSITION_TOP_LEFT)
    val tr = cornerDp(RoundedCorner.POSITION_TOP_RIGHT)
    val br = cornerDp(RoundedCorner.POSITION_BOTTOM_RIGHT)
    val bl = cornerDp(RoundedCorner.POSITION_BOTTOM_LEFT)
    return if (layoutDirection == LayoutDirection.Rtl) {
        DeviceCornerRadiiDp(topStart = tr, topEnd = tl, bottomEnd = bl, bottomStart = br)
    } else {
        DeviceCornerRadiiDp(topStart = tl, topEnd = tr, bottomEnd = br, bottomStart = bl)
    }
}

private fun isReduceMotionEnabled(context: Context): Boolean {
    return try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    } catch (_: Exception) {
        false
    }
}

class MainActivity : ComponentActivity() {

    private var hasRequestedNotificationPermission = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Media playback works regardless; granting enables pull-down media controls on Android 13+ */ }

    private fun requestNotificationPermissionIfNeeded() {
        if (hasRequestedNotificationPermission) return
        hasRequestedNotificationPermission = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val vm: BibleViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val playback by vm.playbackState.collectAsStateWithLifecycle()
            val context = LocalContext.current

            val shouldKeepScreenOn = settings.keepScreenOnWhilePlaying && playback.isPlaying
            DisposableEffect(shouldKeepScreenOn) {
                if (shouldKeepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            val view = LocalView.current
            val density = LocalDensity.current
            val layoutDirection = LocalLayoutDirection.current
            val scope = rememberCoroutineScope()

            var destination by rememberSaveable { mutableStateOf(AppDestination.READER) }
            var renderedOverlay by remember { mutableStateOf<AppDestination?>(null) }
            var isCommittingExit by remember { mutableStateOf(false) }

            val enterProgress = remember { Animatable(0f) }
            val backProgress = remember { Animatable(0f) }
            val commitExitProgress = remember { Animatable(0f) }
            val backYShiftPx = remember { Animatable(0f) }
            var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
            var deviceCorners by remember { mutableStateOf(DeviceCornerRadiiDp()) }

            // Restore renderedOverlay if activity was recreated while on a secondary destination
            LaunchedEffect(destination) {
                if (destination != AppDestination.READER && renderedOverlay == null) {
                    deviceCorners = readDeviceCornerRadiiDp(view, density, layoutDirection)
                    renderedOverlay = destination
                    enterProgress.snapTo(1f)
                    backProgress.snapTo(0f)
                    commitExitProgress.snapTo(0f)
                    backYShiftPx.snapTo(0f)
                }
            }

            AudioBibleTheme(
                themeMode = settings.themeMode,
                useDynamicColor = settings.useDynamicColor,
                paletteStyle = settings.paletteStyle
            ) {
                val fastSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

                fun openDestination(target: AppDestination) {
                    if (target == AppDestination.READER) return
                    deviceCorners = readDeviceCornerRadiiDp(view, density, layoutDirection)
                    isCommittingExit = false
                    destination = target
                    renderedOverlay = target
                    scope.launch {
                        backProgress.snapTo(0f)
                        commitExitProgress.snapTo(0f)
                        backYShiftPx.snapTo(0f)
                        if (isReduceMotionEnabled(context)) {
                            enterProgress.snapTo(1f)
                        } else {
                            enterProgress.snapTo(0f)
                            enterProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = fastSpatial
                            )
                        }
                    }
                }

                fun commitCloseOverlay(fromPredictiveGesture: Boolean) {
                    if (isCommittingExit || renderedOverlay == null) return
                    isCommittingExit = true
                    destination = AppDestination.READER
                    scope.launch {
                        if (isReduceMotionEnabled(context)) {
                            renderedOverlay = null
                            enterProgress.snapTo(0f)
                            backProgress.snapTo(0f)
                            commitExitProgress.snapTo(0f)
                            backYShiftPx.snapTo(0f)
                            isCommittingExit = false
                            return@launch
                        }
                        if (!fromPredictiveGesture) {
                            deviceCorners = readDeviceCornerRadiiDp(view, density, layoutDirection)
                            swipeEdge = BackEventCompat.EDGE_LEFT
                        } else if (backProgress.value < 0.45f) {
                            // Absorb fast fling velocity by briefly animating toward preview state
                            launch {
                                backProgress.animateTo(
                                    targetValue = 0.55f,
                                    animationSpec = fastSpatial
                                )
                            }
                        }
                        commitExitProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = fastEffects
                        )
                        renderedOverlay = null
                        enterProgress.snapTo(0f)
                        backProgress.snapTo(0f)
                        commitExitProgress.snapTo(0f)
                        backYShiftPx.snapTo(0f)
                        isCommittingExit = false
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val screenWidthPx = with(density) { maxWidth.toPx() }
                    val screenHeightPx = with(density) { maxHeight.toPx() }
                    // Official Android Predictive Back shift formulas leaving an 8dp edge margin at 90% scale
                    val maxXShiftPx = with(density) {
                        ((maxWidth.value / 20f) - 8f).coerceAtLeast(8f).dp.toPx()
                    }
                    val maxYShiftPx = with(density) {
                        ((maxHeight.value / 20f) - 8f).coerceAtLeast(8f).dp.toPx()
                    }

                    val reduceMotion = isReduceMotionEnabled(context)
                    val p = backProgress.value.coerceIn(0f, 1f)
                    val c = commitExitProgress.value.coerceIn(0f, 1f)
                    val e = enterProgress.value.coerceIn(0f, 1f)
                    val dir = if (swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                    val coverAmount = if (renderedOverlay != null) {
                        ((1f - p * 0.75f) * (1f - c) * e).coerceIn(0f, 1f)
                    } else {
                        0f
                    }

                    // Persistent ReaderScreen underneath with parallax depth reveal during Predictive Back
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (!reduceMotion && renderedOverlay != null) {
                                    val underScale = 1f - 0.03f * coverAmount
                                    scaleX = underScale
                                    scaleY = underScale
                                    translationX = -dir * 16.dp.toPx() * coverAmount
                                }
                            }
                    ) {
                        ReaderScreen(
                            viewModel = vm,
                            isForeground = destination == AppDestination.READER && renderedOverlay == null,
                            onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
                            onOpenSearch = { openDestination(AppDestination.SEARCH) },
                            onOpenBookmarks = { openDestination(AppDestination.BOOKMARKS) },
                            onOpenSettings = { openDestination(AppDestination.SETTINGS) }
                        )
                    }

                    // Scrim separating underlying ReaderScreen from floating detached overlay
                    if (renderedOverlay != null && coverAmount > 0.001f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.28f * coverAmount))
                        )
                    }

                    // Secondary destination overlay implementing Mode A official Android Predictive Back
                    val activeOverlay = renderedOverlay
                    if (activeOverlay != null) {
                        PredictiveBackHandler(enabled = destination != AppDestination.READER && !isCommittingExit) { backEventFlow ->
                            deviceCorners = readDeviceCornerRadiiDp(view, density, layoutDirection)
                            var initialTouchY = -1f
                            val skipMotion = isReduceMotionEnabled(context)
                            try {
                                backEventFlow.collect { event ->
                                    swipeEdge = event.swipeEdge
                                    if (!skipMotion) {
                                        if (initialTouchY < 0f) {
                                            initialTouchY = event.touchY
                                        }
                                        val easedP = SystemPredictiveBackEasing.transform(
                                            event.progress.coerceIn(0f, 1f)
                                        )
                                        backProgress.snapTo(easedP)

                                        if (screenHeightPx > 0f) {
                                            val rawDeltaY = event.touchY - initialTouchY
                                            val normY = (abs(rawDeltaY) / (screenHeightPx * 0.5f)).coerceIn(0f, 1f)
                                            val easedY = StandardDecelerateEasing.transform(normY)
                                            backYShiftPx.snapTo(sign(rawDeltaY) * easedY * maxYShiftPx)
                                        }
                                    }
                                }
                                commitCloseOverlay(fromPredictiveGesture = true)
                            } catch (_: CancellationException) {
                                // Subtle overshoot spring absorbs gesture tension on cancel
                                scope.launch {
                                    launch {
                                        backProgress.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = 0.78f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                    launch {
                                        backYShiftPx.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = 0.78f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (reduceMotion) {
                                        alpha = e * (1f - c)
                                    } else {
                                        val enterOffsetX = if (e < 1f) 24.dp.toPx() * (1f - e) else 0f
                                        val scale = (1f - 0.10f * p) * (1f - 0.06f * c)
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = enterOffsetX + dir * (maxXShiftPx * p + 48.dp.toPx() * c)
                                        translationY = backYShiftPx.value
                                        val isDetached = p > 0.001f || c > 0.001f
                                        if (isDetached) {
                                            shape = RoundedCornerShape(
                                                topStart = deviceCorners.topStart.dp,
                                                topEnd = deviceCorners.topEnd.dp,
                                                bottomEnd = deviceCorners.bottomEnd.dp,
                                                bottomStart = deviceCorners.bottomStart.dp
                                            )
                                            clip = true
                                            shadowElevation = (16.dp * maxOf(p, c)).toPx()
                                        } else {
                                            clip = false
                                            shadowElevation = 0f
                                        }
                                        alpha = e * (1f - c)
                                    }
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
                                    onBack = { commitCloseOverlay(fromPredictiveGesture = false) },
                                    onNavigateToVerse = { bid, ch, vs ->
                                        vm.loadChapter(bid, ch, scrollToVerse = vs, highlightVerse = vs)
                                        commitCloseOverlay(fromPredictiveGesture = false)
                                    }
                                )
                                AppDestination.BOOKMARKS -> BookmarksScreen(
                                    viewModel = vm,
                                    onBack = { commitCloseOverlay(fromPredictiveGesture = false) },
                                    onNavigateToVerse = { bid, ch, vs ->
                                        vm.loadChapter(bid, ch, scrollToVerse = vs, highlightVerse = vs)
                                        commitCloseOverlay(fromPredictiveGesture = false)
                                    }
                                )
                                AppDestination.SETTINGS -> SettingsScreen(
                                    viewModel = vm,
                                    onBack = { commitCloseOverlay(fromPredictiveGesture = false) }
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
