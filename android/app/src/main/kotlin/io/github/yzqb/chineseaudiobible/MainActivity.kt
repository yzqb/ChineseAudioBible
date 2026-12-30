package io.github.yzqb.chineseaudiobible

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.yzqb.chineseaudiobible.ui.BibleViewModel
import io.github.yzqb.chineseaudiobible.ui.bookmarks.BookmarksScreen
import io.github.yzqb.chineseaudiobible.ui.reader.ReaderScreen
import io.github.yzqb.chineseaudiobible.ui.search.SearchScreen
import io.github.yzqb.chineseaudiobible.ui.settings.SettingsScreen
import io.github.yzqb.chineseaudiobible.ui.theme.AudioBibleTheme

private enum class AppDestination {
    READER,
    SEARCH,
    BOOKMARKS,
    SETTINGS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: BibleViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            var destination by rememberSaveable { mutableStateOf(AppDestination.READER) }

            BackHandler(enabled = destination != AppDestination.READER) {
                destination = AppDestination.READER
            }

            AudioBibleTheme(
                themeMode = settings.themeMode,
                useDynamicColor = settings.useDynamicColor,
                paletteStyle = settings.paletteStyle
            ) {
                Crossfade(targetState = destination, label = "root_nav") { dest ->
                    when (dest) {
                        AppDestination.READER -> ReaderScreen(
                            viewModel = vm,
                            onOpenSearch = { destination = AppDestination.SEARCH },
                            onOpenBookmarks = { destination = AppDestination.BOOKMARKS },
                            onOpenSettings = { destination = AppDestination.SETTINGS }
                        )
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
                    }
                }
            }
        }
    }
}
