package com.wzw.bilitv.data.api

/**
 * B站资源URL规范化。
 * 封面等CDN地址常为 http:// 或协议相对 //, Android 9+ 默认禁明文流量,
 * 统一升 https( bilibili 图片CDN全支持 )。
 */
object BiliUrls {
    fun img(url: String?): String? {
        if (url.isNullOrEmpty()) return null
        return when {
            url.startsWith("//") -> "https:$url"
            url.startsWith("http://") -> "https://" + url.removePrefix("http://")
            else -> url
        }
    }
}