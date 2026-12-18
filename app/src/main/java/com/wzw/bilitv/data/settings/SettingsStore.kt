package com.wzw.bilitv.data.settings

import android.content.Context
import com.wzw.bilitv.BiliTvApp

/**
 * 本地设置(SharedPreferences): 默认画质/弹幕自动开/频道排序与可见性/首启引导。
 * 轻量无依赖,  TV设备够用。
 */
object SettingsStore {
    private const val PREF = "bili_settings"

    private fun sp() = BiliTvApp.instance.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    var defaultQn: Int
        get() = sp().getInt("default_qn", 80)
        set(v) = sp().edit().putInt("default_qn", v).apply()

    var danmakuAuto: Boolean
        get() = sp().getBoolean("danmaku_auto", true)
        set(v) = sp().edit().putBoolean("danmaku_auto", v).apply()

    /** 强调色(莫奈取色) */
    var accentColor: Long
        get() = sp().getLong("accent_color", 0xFFFB7299)
        set(v) = sp().edit().putLong("accent_color", v).apply()

    /** 背景色(莫奈取色) */
    var bgColor: Long
        get() = sp().getLong("bg_color", 0xFF101214)
        set(v) = sp().edit().putLong("bg_color", v).apply()

    /** 音质: standard / hires(Hi-Res无损) / dolby(杜比) */
    var audioQuality: String
        get() = sp().getString("audio_quality", "standard") ?: "standard"
        set(v) = sp().edit().putString("audio_quality", v).apply()

    /** 液态玻璃效果开关(新手引导或设置里选) */
    var glassEffect: Boolean
        get() = sp().getBoolean("glass_effect", true)
        set(v) = sp().edit().putBoolean("glass_effect", v).apply()

    /** 极速档: 去封面/右侧详情/保守加载(新手引导或设置里选) */
    var speedMode: Boolean
        get() = sp().getBoolean("speed_mode", false)
        set(v) = sp().edit().putBoolean("speed_mode", v).apply()

    /** 进度条常驻: 播放器画面底部常驻细进度条(播放中也显示) */
    var progressAlways: Boolean
        get() = sp().getBoolean("progress_always", false)
        set(v) = sp().edit().putBoolean("progress_always", v).apply()

    /** 显示「N人正在看」: 播放器左上角常驻在线人数 */
    var showWatching: Boolean
        get() = sp().getBoolean("show_watching", false)
        set(v) = sp().edit().putBoolean("show_watching", v).apply()

    /** 可见频道category id, 按用户排序 */
    var channels: List<Int>
        get() {
            val s = sp().getString("channels", null)
            return if (s.isNullOrBlank()) listOf(1, 5, 7, 3, 2, 4)
            else s.split(",").mapNotNull { it.toIntOrNull() }
        }
        set(v) = sp().edit().putString("channels", v.joinToString(",")).apply()

    var firstRunDone: Boolean
        get() = sp().getBoolean("first_run_done", false)
        set(v) = sp().edit().putBoolean("first_run_done", v).apply()

    /** 从头开始: 清设置+清登录态 */
    fun resetAll(onCleared: () -> Unit) {
        sp().edit().clear().apply()
        com.wzw.bilitv.data.auth.AuthStore.clear()
        onCleared()
    }
}
