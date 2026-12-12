package com.wzw.bilitv.ui.components

import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

/** 全局统一配色(取色规范): 一个强调色 + 中性灰阶, 不再混用 */
object BiliPalette {
    val Accent = Color(0xFFFB7299) // B站粉: 选中/焦点/强调, 唯一强调色
    val AccentDim = Color(0x59FB7299) // 35%粉: 选中底
    val Bg = Color(0xFF101214) // 页面底
    val Surface = Color(0xFF1A1D21) // 卡片底
    val SurfaceHi = Color(0xFF262A2F) // 悬停/次级底
    val Panel = Color(0xD9101418) // 浮层半透明底(菜单/提示)
    val TextPri = Color(0xFFE8EAED)
    val TextSec = Color(0xFF9AA0A6)
    val Error = Color(0xFFFF8A80)
}

/**
 * TV遥控器焦点环: 焦点时粉色描边+底色微亮, 失焦还原。
 * 所有可聚焦交互项统一挂这个, 解决"遥控器操作效果差/不知道焦点在哪"。
 */
fun Modifier.tvFocus(shape: RoundedCornerShape = RoundedCornerShape(10.dp)): Modifier =
    composed {
        var focused by remember { mutableStateOf(false) }
        this
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) BiliPalette.Accent else Color.Transparent,
                shape = shape,
            )
    }
