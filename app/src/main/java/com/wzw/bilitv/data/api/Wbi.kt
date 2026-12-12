package com.wzw.bilitv.data.api

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.security.MessageDigest

/**
 * B站 WBI 签名。popular/ranking 等 web-interface 接口不带 w_rid+wts 会吃 -352 风控。
 * 算法(与开源第三方客户端一致):
 * 1. nav 接口取 wbi_img 的 img_key/sub_key
 * 2. img_key+sub_key 按 MIXLIST 置换, 取前32位 = wbi key
 * 3. 请求参数+wts 按 key 排序编码成 query, MD5(query + wbi key) = w_rid
 */
object Wbi {
    private val MIXLIST = intArrayOf(
        46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
        27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
        37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
        22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52,
    )

    @Volatile
    private var wbiKey: String? = null

    /** fetchNavJson 由调用方提供(裸OkHttp请求nav), 仅首次调用时取key */
    fun getKey(fetchNavJson: () -> String): String {
        wbiKey?.let { return it }
        synchronized(this) {
            wbiKey?.let { return it }
            val json = JSONObject(fetchNavJson())
            val img = json.optJSONObject("data")?.optJSONObject("wbi_img")
                ?.optString("img_url").orEmpty()
            val sub = json.optJSONObject("data")?.optJSONObject("wbi_img")
                ?.optString("sub_url").orEmpty()
            val imgKey = img.substringAfterLast('/').substringBefore('.')
            val subKey = sub.substringAfterLast('/').substringBefore('.')
            check(imgKey.isNotEmpty() && subKey.isNotEmpty()) { "wbi_img missing" }
            val raw = imgKey + subKey
            val sb = StringBuilder()
            for (i in MIXLIST) {
                if (i < raw.length) sb.append(raw[i])
            }
            val key = sb.toString().take(32)
            wbiKey = key
            return key
        }
    }

    fun signUrl(url: HttpUrl, key: String): HttpUrl {
        val params = sortedMapOf<String, String>()
        for (name in url.queryParameterNames) {
            params[name] = url.queryParameter(name).orEmpty()
        }
        params["wts"] = (System.currentTimeMillis() / 1000).toString()
        val qs = params.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
        val wRid = md5(qs + key)
        return url.newBuilder().encodedQuery("$qs&w_rid=$wRid").build()
    }

    private fun enc(s: String): String =
        java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}

/**
 * 对 api.bilibili.com 的 web-interface 请求自动加 WBI 签名。
 * 豁免: nav(取key本身, 防递归) / playurl(手机档接口无需WBI) / passport-login。
 * 签名失败降级为无签名请求(部分接口仍可用)。
 */
class WbiInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val url = req.url
        val path = url.encodedPath
        val skip = path.contains("/nav") ||
            path.contains("/playurl") ||
            path.contains("/passport-login")
        return try {
            // 只签 api.bilibili.com: comment.bilibili.com(弹幕XML)等子域带签名参数会返回异常内容
            if (url.host != "api.bilibili.com" || skip) {
                return chain.proceed(req)
            }
            val key = Wbi.getKey {
                val r = Request.Builder()
                    .url("https://api.bilibili.com/x/web-interface/nav")
                    .header("User-Agent", ApiClient.UA)
                    .build()
                ApiClient.rawClient.newCall(r).execute().use { it.body?.string().orEmpty() }
            }
            chain.proceed(req.newBuilder().url(Wbi.signUrl(url, key)).build())
        } catch (t: Throwable) {
            android.util.Log.e("BiliTV-NET", "WBI sign failed: ${t.message}")
            chain.proceed(req)
        }
    }
}