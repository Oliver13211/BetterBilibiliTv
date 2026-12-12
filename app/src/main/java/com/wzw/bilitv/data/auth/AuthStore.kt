package com.wzw.bilitv.data.auth

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import okhttp3.Cookie
import okhttp3.HttpUrl

/**
 * 会话cookie仓库(SESSDATA等)。
 * 加密存储: EncryptedSharedPreferences (Android Keystore AES256-GCM)。
 * Keystore异常的设备自动降级明文并告警; 旧版明文数据自动迁移并清除。
 */
object AuthStore {
    private const val TAG = "BiliTV-AUTH"
    private const val PREFS = "bili_auth_enc"
    private const val OLD_PREFS = "bili_auth"
    private const val KEY_COOKIES = "cookies"

    // key = 下发cookie时的host, 仅用于组织; 匹配按域名后缀
    private val store = mutableMapOf<String, MutableList<Cookie>>()
    private lateinit var prefs: SharedPreferences

    fun init(app: Context) {
        prefs = createEncryptedPrefs(app)
        migrateLegacyIfNeeded(app)
        restore()
    }

    private fun createEncryptedPrefs(app: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(app)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                app,
                PREFS,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "EncryptedSharedPreferences 不可用, 降级明文: ${t.message}")
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }
    }

    /** 旧版明文 bili_auth -> 加密存储, 迁移后清除明文 */
    private fun migrateLegacyIfNeeded(app: Context) {
        try {
            val old = app.getSharedPreferences(OLD_PREFS, Context.MODE_PRIVATE)
            val legacy = old.getString(KEY_COOKIES, null)
            if (!legacy.isNullOrBlank() && prefs.getString(KEY_COOKIES, null).isNullOrBlank()) {
                prefs.edit().putString(KEY_COOKIES, legacy).apply()
                Log.i(TAG, "旧明文cookie已迁移至加密存储")
            }
            old.edit().clear().apply()
        } catch (_: Throwable) {
        }
    }

    /** 从头开始: 清空cookie/凭证 */
    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun restore() {
        val raw = prefs.getString(KEY_COOKIES, null) ?: return
        raw.split("\n").forEach { line ->
            val p = line.split("|")
            if (p.size < 5) return@forEach
            val expiresAt = p[4].toLongOrNull() ?: return@forEach
            // 显式过期(0<expiresAt<now)的跳过; 0/负值视为会话cookie保留
            if (expiresAt > 0 && expiresAt < System.currentTimeMillis()) return@forEach
            val builder = Cookie.Builder()
                .name(p[0])
                .value(p[1])
                .domain(p[2])
                .path(p[3])
            if (expiresAt > 0) builder.expiresAt(expiresAt)
            val cookie = builder.build()
            val list = store.getOrPut(p[2]) { mutableListOf() }
            list.removeAll { it.name == cookie.name }
            list.add(cookie)
        }
    }

    fun onCookies(url: HttpUrl, cookies: List<Cookie>) {
        val list = store.getOrPut(url.host) { mutableListOf() }
        cookies.forEach { c ->
            list.removeAll { it.name == c.name }
            list.add(c)
        }
        persist()
    }

    private fun persist() {
        val raw = store.values.flatten().joinToString("\n") { c ->
            listOf(c.name, c.value, c.domain, c.path, c.expiresAt.toString())
                .joinToString("|")
        }
        prefs.edit().putString(KEY_COOKIES, raw).apply()
    }

    /** 按域名后缀匹配: SESSDATA 挂在 .bilibili.com 域, api.bilibili.com 也要能带上 */
    fun cookiesFor(url: HttpUrl): List<Cookie> =
        store.values.flatten().filter { it.matches(url) }

    fun hasBuvid(): Boolean =
        store.values.flatten().any { it.name.equals("buvid3", true) }

    /** 写操作接口需要的 csrf token (bili_jct cookie) */
    fun csrf(): String =
        store.values.flatten().firstOrNull { it.name.equals("bili_jct", true) }?.value.orEmpty()

    /** SESSDATA 原值(某些TV端点当access_key用) */
    fun sessdata(): String =
        store.values.flatten().firstOrNull { it.name.equals("SESSDATA", true) }?.value.orEmpty()

    fun logout() {
        store.clear()
        prefs.edit().remove(KEY_COOKIES).apply()
    }
}