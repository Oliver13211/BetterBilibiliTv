package com.wzw.bilitv.data.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 遥控器按键总线: Activity级拦截 KEYCODE_MENU / DPAD_UP / DPAD_DOWN 后写入,
 * 播放器页监听tick响应。
 * 原因: PlayerView(AndroidView)持有焦点时, Compose侧 onPreviewKeyEvent 收不到按键,
 * 必须在 Activity.dispatchKeyEvent 截获。
 */
object KeyBus {
    /** 菜单键按下计数(toggle信号) */
    var menuTick by mutableStateOf(0)

    /** 快速切换视频: 方向(+1下/-1上) + 按下计数 */
    var zapDir by mutableStateOf(1)
    var zapTick by mutableStateOf(0)

    /** 播放器菜单是否打开(打开时上下键归菜单焦点导航) */
    var menuOpen: Boolean = false
}
