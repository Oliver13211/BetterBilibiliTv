package com.wzw.bilitv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** 全局统一配色(取色规范): 一个强调色 + 中性灰阶, 不再混用 */
/** 莫奈取色: 背景色/强调色用户可设置(设置页), 全局状态驱动重组 */
object ThemeState {
    var accent by mutableStateOf(Color(0xFFFB7299))
    var bg by mutableStateOf(Color(0xFF101214))
}

object BiliPalette {
    val Accent: Color get() = ThemeState.accent // 强调色(用户可设置)
    val AccentDim: Color get() = ThemeState.accent.copy(alpha = 0.35f) // 选中底
    val Bg: Color get() = ThemeState.bg // 页面底(用户可设置)
    val Surface = Color(0xFF1A1D21) // 卡片底
    val SurfaceHi = Color(0xFF262A2F) // 悬停/次级底
    val Panel = Color(0xD9101418) // 浮层半透明底(菜单/提示)
    val TextPri = Color(0xFFE8EAED)
    val TextSec = Color(0xFF9AA0A6)
    val Error = Color(0xFFFF8A80)
}

/**
 * TV焦点状态: 焦点描边用 Surface 的 border 参数绘制(与填充同节点同形状),
 * 保证"环=填充"精确对齐; 旧版外置border会在填充外大一圈。
 */
class TvFocus internal constructor(
    val modifier: Modifier,
    val border: BorderStroke?,
)

@Composable
fun rememberTvFocus(): TvFocus {
    var focused by remember { mutableStateOf(false) }
    val modifier = Modifier.onFocusChanged { focused = it.isFocused }
    val border =
        if (focused) BorderStroke(2.dp, BiliPalette.Accent) else null
    return TvFocus(modifier, border)
}
