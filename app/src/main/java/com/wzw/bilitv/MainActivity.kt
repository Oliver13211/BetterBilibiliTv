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
        setContent {
            BiliTvTheme {
                AppNav()
            }
        }
    }

    /**
     * 遥控器按键 Activity 级拦截:
     * PlayerView 持有焦点时 Compose 的 onPreviewKeyEvent 收不到按键,
     * 故 MENU(设置菜单) 与 上/下(快速切换视频) 在此截获并经 KeyBus 转发。
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_MENU -> {
                    KeyBus.menuTick++
                    return true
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
        return super.dispatchKeyEvent(event)
    }
}
