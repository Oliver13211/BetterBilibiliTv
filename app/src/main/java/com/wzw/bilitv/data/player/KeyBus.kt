package com.wzw.bilitv.data.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 遥控器按键总线: Activity级拦截后写入, 播放器页监听tick响应。
 * 原因: PlayerView(AndroidView)持有焦点时, Compose侧 onPreviewKeyEvent 收不到按键,
 * 必须在 Activity.dispatchKeyEvent 截获。
 *
 * 按键映射(复刻云视听小电视):
 * - OK/确认: 暂停/恢复 + 控制条显隐
 * - 左/右: 快退/快进10秒
 * - 上/下: 快速切换视频
 * - 菜单: 半透明设置面板
 */
object KeyBus {
    /** 菜单键按下计数(toggle信号) */
    var menuTick by mutableStateOf(0)

    /** OK键按下计数(暂停/恢复) */
    var okTick by mutableStateOf(0)

    /** 快进快退: 方向(+1右/-1左) + 按下计数 */
    var seekDir by mutableStateOf(1)
    var seekTick by mutableStateOf(0)

    /** 快速切换视频: 方向(+1下/-1上) + 按下计数 */
    var zapDir by mutableStateOf(1)
    var zapTick by mutableStateOf(0)

    /** 播放器菜单是否打开(打开时方向键归菜单焦点导航) */
    var menuOpen: Boolean = false

    /** 播放器页是否活跃: 仅此时拦截OK/方向键, 其余页面归Compose焦点导航 */
    var playerActive: Boolean = false

    /** 非播放器页任意按键tick: 首页据此唤回列表(不消费事件) */
    var homeKeyTick by mutableStateOf(0)
}
