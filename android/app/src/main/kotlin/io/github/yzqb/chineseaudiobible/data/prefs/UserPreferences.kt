package io.github.yzqb.chineseaudiobible.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.yzqb.chineseaudiobible.data.model.AppSettings
import io.github.yzqb.chineseaudiobible.data.model.AppThemeMode
import io.github.yzqb.chineseaudiobible.data.model.AudioDownloadSource
import io.github.yzqb.chineseaudiobible.data.model.ColorPaletteStyle
import io.github.yzqb.chineseaudiobible.data.model.PageMarginSize
import io.github.yzqb.chineseaudiobible.data.model.ScriptureFontWeight
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "audio_bible_prefs")

class UserPreferences(private val context: Context) {

    private object Keys {
        val IS_TRADITIONAL = booleanPreferencesKey("is_traditional")
        val THEME_MODE = stringPreferencesKey("app_theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val PALETTE_STYLE = stringPreferencesKey("palette_style")
        val AUDIO_SOURCE = stringPreferencesKey("audio_source")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val FONT_WEIGHT = stringPreferencesKey("scripture_font_weight")
        val LINE_HEIGHT_MULT = floatPreferencesKey("line_height_mult")
        val PAGE_MARGIN = stringPreferencesKey("page_margin")
        val SHOW_PROPER_NAME_UNDERLINE = booleanPreferencesKey("show_proper_name_underline")
        val SHOW_CROSS_REFS = booleanPreferencesKey("show_cross_refs")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val SEEK_INCREMENT_SEC = intPreferencesKey("seek_increment_sec")
        val AUTO_CONTINUE = booleanPreferencesKey("auto_continue")
        val AUTO_SCROLL = booleanPreferencesKey("auto_scroll")
        val KEEP_SCREEN_ON_WHILE_PLAYING = booleanPreferencesKey("keep_screen_on_while_playing")
        val LAST_BOOK_ID = intPreferencesKey("last_book_id")
        val LAST_CHAPTER = intPreferencesKey("last_chapter")
        val LAST_VERSE = intPreferencesKey("last_verse")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            isTraditional = p[Keys.IS_TRADITIONAL] ?: false,
            themeMode = p[Keys.THEME_MODE]?.let { name ->
                AppThemeMode.entries.firstOrNull { it.name == name }
            } ?: AppThemeMode.SYSTEM,
            useDynamicColor = p[Keys.USE_DYNAMIC_COLOR] ?: true,
            paletteStyle = p[Keys.PALETTE_STYLE]?.let { name ->
                ColorPaletteStyle.entries.firstOrNull { it.name == name }
            } ?: ColorPaletteStyle.STANDARD,
            audioSource = p[Keys.AUDIO_SOURCE]?.let { name ->
                AudioDownloadSource.entries.firstOrNull { it.name == name }
            } ?: AudioDownloadSource.GITHUB,
            fontSizeSp = snapFontSize(p[Keys.FONT_SIZE_SP] ?: 18f),
            fontWeight = p[Keys.FONT_WEIGHT]?.let { name ->
                ScriptureFontWeight.entries.firstOrNull { it.name == name }
            } ?: ScriptureFontWeight.NORMAL,
            lineHeightMultiplier = snapLineHeight(p[Keys.LINE_HEIGHT_MULT] ?: 1.4f),
            pageMargin = p[Keys.PAGE_MARGIN]?.let { name ->
                PageMarginSize.entries.firstOrNull { it.name == name }
            } ?: PageMarginSize.MEDIUM,
            showProperNameUnderline = p[Keys.SHOW_PROPER_NAME_UNDERLINE] ?: true,
            showCrossRefs = p[Keys.SHOW_CROSS_REFS] ?: true,
            playbackSpeed = (p[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 3.0f),
            seekIncrementSeconds = normalizeSeekIncrement(p[Keys.SEEK_INCREMENT_SEC] ?: 10),
            autoContinueNextChapter = p[Keys.AUTO_CONTINUE] ?: true,
            autoScrollToActiveVerse = p[Keys.AUTO_SCROLL] ?: true,
            keepScreenOnWhilePlaying = p[Keys.KEEP_SCREEN_ON_WHILE_PLAYING] ?: true,
            lastBookId = p[Keys.LAST_BOOK_ID] ?: 1,
            lastChapter = p[Keys.LAST_CHAPTER] ?: 1,
            lastVerse = (p[Keys.LAST_VERSE] ?: 1).coerceAtLeast(1),
            lastPositionMs = p[Keys.LAST_POSITION_MS] ?: 0L
        )
    }

    suspend fun setTraditional(value: Boolean) {
        context.dataStore.edit { it[Keys.IS_TRADITIONAL] = value }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setPaletteStyle(style: ColorPaletteStyle) {
        context.dataStore.edit { it[Keys.PALETTE_STYLE] = style.name }
    }

    suspend fun setAudioSource(source: AudioDownloadSource) {
        context.dataStore.edit { it[Keys.AUDIO_SOURCE] = source.name }
    }

    suspend fun setFontSizeSp(sp: Float) {
        context.dataStore.edit { it[Keys.FONT_SIZE_SP] = snapFontSize(sp) }
    }

    suspend fun setFontWeight(weight: ScriptureFontWeight) {
        context.dataStore.edit { it[Keys.FONT_WEIGHT] = weight.name }
    }

    suspend fun setLineHeightMultiplier(mult: Float) {
        context.dataStore.edit { it[Keys.LINE_HEIGHT_MULT] = snapLineHeight(mult) }
    }

    suspend fun setPageMargin(margin: PageMarginSize) {
        context.dataStore.edit { it[Keys.PAGE_MARGIN] = margin.name }
    }

    suspend fun setShowProperNameUnderline(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_PROPER_NAME_UNDERLINE] = show }
    }

    suspend fun setShowCrossRefs(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_CROSS_REFS] = show }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 3.0f) }
    }

    suspend fun setSeekIncrementSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.SEEK_INCREMENT_SEC] = normalizeSeekIncrement(seconds) }
    }

    private fun snapFontSize(sp: Float): Float {
        val stepIndex = round((sp - 14f) / 2f).toInt().coerceIn(0, 8)
        return (14 + stepIndex * 2).toFloat()
    }

    private fun snapLineHeight(mult: Float): Float {
        val stepIdx = round((mult - 1.0f) / 0.2f).toInt().coerceIn(0, 5)
        return (10 + stepIdx * 2) / 10f
    }

    private fun normalizeSeekIncrement(seconds: Int): Int {
        val allowed = listOf(5, 10, 15)
        return allowed.minByOrNull { abs(it - seconds) } ?: 5
    }

    suspend fun setAutoContinueNextChapter(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CONTINUE] = enabled }
    }

    suspend fun setAutoScrollToActiveVerse(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SCROLL] = enabled }
    }

    suspend fun setKeepScreenOnWhilePlaying(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON_WHILE_PLAYING] = enabled }
    }

    suspend fun saveReadingLocation(bookId: Int, chapter: Int, verse: Int) {
        context.dataStore.edit {
            val chapterChanged = it[Keys.LAST_BOOK_ID] != bookId || it[Keys.LAST_CHAPTER] != chapter
            it[Keys.LAST_BOOK_ID] = bookId
            it[Keys.LAST_CHAPTER] = chapter
            it[Keys.LAST_VERSE] = verse.coerceAtLeast(1)
            if (chapterChanged) {
                it[Keys.LAST_POSITION_MS] = 0L
            }
        }
    }

    suspend fun savePlaybackLocation(bookId: Int, chapter: Int, verse: Int?, positionMs: Long) {
        context.dataStore.edit {
            it[Keys.LAST_BOOK_ID] = bookId
            it[Keys.LAST_CHAPTER] = chapter
            if (verse != null && verse > 0) {
                it[Keys.LAST_VERSE] = verse
            }
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }
}
