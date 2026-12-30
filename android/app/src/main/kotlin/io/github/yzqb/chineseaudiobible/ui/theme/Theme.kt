package io.github.yzqb.chineseaudiobible.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import io.github.yzqb.chineseaudiobible.data.model.AppThemeMode
import io.github.yzqb.chineseaudiobible.data.model.ColorPaletteStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AudioBibleTheme(
    themeMode: AppThemeMode,
    useDynamicColor: Boolean,
    paletteStyle: ColorPaletteStyle,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val context = LocalContext.current

    val colorScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        when (paletteStyle) {
            ColorPaletteStyle.STANDARD -> if (isDark) DarkBibleColorScheme else LightBibleColorScheme
            ColorPaletteStyle.EYE_CARE -> if (isDark) EyeCareDarkBibleColorScheme else SepiaBibleColorScheme
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = BibleTypography,
        content = content
    )
}
