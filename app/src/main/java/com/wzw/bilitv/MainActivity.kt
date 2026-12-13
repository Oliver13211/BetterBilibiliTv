package com.wzw.bilitv

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.wzw.bilitv.data.player.KeyBus
import com.wzw.bilitv.ui.nav.AppNav
import com.wzw.bilitv.ui.theme.BiliTvTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 莫奈取色: 背景色/强调色跟用户设置
        com.wzw.bilitv.ui.components.ThemeState.accent =
            androidx.compose.ui.graphics.Color(com.wzw.bilitv.data.settings.SettingsStore.accentColor)
        com.wzw.bilitv.ui.components.ThemeState.bg =
            androidx.compose.ui.graphics.Color(com.wzw.bilitv.data.settings.SettingsStore.bgColor)
        setContent {
            BiliTvTheme {
                // 应用恒为暗色: 玻璃材质跟随暗色材料(否则系统亮色主题下玻璃发灰)
                androidx.compose.runtime.CompositionLocalProvider(
                    io.github.itshedimisawi.vitro.LocalGlassDarkTheme provides true,
                ) {
                    var ready by androidx.compose.runtime.remember {
                        androidx.compose.runtime.mutableStateOf(false)
                    }
                    if (ready) {
                        AppNav()
                    } else {
                        com.wzw.bilitv.ui.components.SplashScreen { ready = true }
                    }
                }
            }
        }
    }

    /**
     * 遥控器按键 Activity 级拦截(复刻云视听小电视):
     * - MENU: 设置面板
     * - OK/确认: 暂停/恢复
     * - 左/右: 快退/快进; 上/下: 切换视频
     * PlayerView 持有焦点时 Compose 的 onPreviewKeyEvent 收不到按键, 必须在此截获。
     * 菜单打开时方向键/OK 归菜单焦点导航, 不拦截。
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && KeyBus.playerActive) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_MENU -> {
                    KeyBus.menuTick++
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    if (!KeyBus.menuOpen) {
                        KeyBus.okTick++
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (!KeyBus.menuOpen) {
                        KeyBus.seekDir = if (event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) 1 else -1
                        KeyBus.seekTick++
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (!KeyBus.menuOpen) {
                        KeyBus.zapDir = if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) 1 else -1
                        KeyBus.zapTick++
                        return true
                    }
                }
            }
        }
        if (event.action == KeyEvent.ACTION_DOWN && !KeyBus.playerActive) {
            KeyBus.homeKeyTick++ // 首页唤回列表等, 不消费
        }
        return super.dispatchKeyEvent(event)
    }
}
