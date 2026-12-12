package com.wzw.bilitv.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

// B站品牌粉 + TV暗色优先
private val BiliPink = Color(0xFFFB7299)
private val BiliBlue = Color(0xFF23ADE5)
private val TvBg = Color(0xFF121212)
private val TvSurface = Color(0xFF1E1E1E)
private val TvSurfaceHigh = Color(0xFF2A2A2A)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = BiliPink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7A2E48),
    onPrimaryContainer = Color(0xFFFFD9E2),
    secondary = BiliBlue,
    onSecondary = Color.Black,
    background = TvBg,
    onBackground = Color(0xFFE6E6E6),
    surface = TvSurface,
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = TvSurfaceHigh,
    onSurfaceVariant = Color(0xFFBFBFBF),
    outline = Color(0xFF5C5C5C),
)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = BiliPink,
    secondary = BiliBlue,
)

@Composable
fun BiliTvTheme(
    darkTheme: Boolean = true, // TV 场景固定暗色优先
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme || isSystemInDarkTheme()) DarkScheme else LightScheme
    MaterialTheme(colorScheme = scheme) {
        // 裸Text默认色在暗色背景下会发黑看不见, 统一兜底为onBackground
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
            content()
        }
    }
}
