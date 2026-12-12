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

// B站品牌粉 + TV暗色优先(与 BiliPalette 统一取色)
private val BiliPink = Color(0xFFFB7299)
private val BiliBlue = Color(0xFF23ADE5)
private val TvBg = Color(0xFF101214)
private val TvSurface = Color(0xFF1A1D21)
private val TvSurfaceHigh = Color(0xFF262A2F)
private val TvTextPri = Color(0xFFE8EAED)
private val TvTextSec = Color(0xFF9AA0A6)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = BiliPink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7A2E48),
    onPrimaryContainer = Color(0xFFFFD9E2),
    secondary = BiliBlue,
    onSecondary = Color.Black,
    background = TvBg,
    onBackground = TvTextPri,
    surface = TvSurface,
    onSurface = TvTextPri,
    surfaceVariant = TvSurfaceHigh,
    onSurfaceVariant = TvTextSec,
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
