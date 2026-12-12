package com.wzw.bilitv.data.api

import com.wzw.bilitv.data.auth.AuthStore
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    lateinit var api: BiliApi
        private set
    lateinit var passport: PassportApi
        private set

    /** WBI取key用的裸客户端(nav已豁免签名, 无递归) */
    lateinit var rawClient: OkHttpClient

    /** 图片专用客户端: IPv4 DNS + UA/Referer, 无buvid/WBI/cookie/netLog(轻) */
    lateinit var imageClient: OkHttpClient
        private set

    /**
     * 强制 IPv4: 该设备有 IPv6 全局地址但无 IPv6 出口路由(黑洞),
     * OkHttp 默认优先试 IPv6 会白等 connectTimeout 才回落 IPv4。
     */
    private val ipv4Dns = object : Dns {
        override fun lookup(hostname: String): List<java.net.InetAddress> {
            val all = java.net.InetAddress.getAllByName(hostname)
            val v4 = all.filterIsInstance<java.net.Inet4Address>()
            return v4.ifEmpty { all.toList() }
        }
    }

    private val headersInterceptor = Interceptor { chain ->
        val req = chain.request()
        // space接口风控(-352)要求space域Referer
        val referer = if (req.url.encodedPath.contains("/space/")) {
            "https://space.bilibili.com/${req.url.queryParameter("mid").orEmpty()}/"
        } else {
            "https://www.bilibili.com/"
        }
        chain.proceed(
            req.newBuilder()
                .header("User-Agent", UA)
                .header("Referer", referer)
                .build(),
        )
    }

    /**
     * HTTP/2 流重置重试: B站CDN/API间歇性 stream reset (INTERNAL_ERROR/CANCEL),
     * 不重试会导致分区空/播放中断/探针失败。IOException重试最多2次。
     */
    /**
     * HTTP/2 流重置重试: B站API间歇性 stream reset (INTERNAL_ERROR/CANCEL)。
     * 重置常发生在响应体读取阶段(proceed返回之后), 故对API域响应体在拦截器内
     * 完整缓冲(重试可捕获); 媒体CDN域直放(不缓冲, 保起播速度)。
     */
    private val retryInterceptor = Interceptor { chain ->
        val req = chain.request()
        val isApi = req.url.host.endsWith("bilibili.com")
        if (!isApi) return@Interceptor chain.proceed(req)
        var attempt = 0
        while (true) {
            try {
                val resp = chain.proceed(req)
                val body = resp.body
                if (body == null) return@Interceptor resp
                val bytes = body.bytes() // 完整读取: 体读取期的reset也落入重试范围
                return@Interceptor resp.newBuilder()
                    .body(okhttp3.ResponseBody.create(body.contentType(), bytes))
                    .build()
            } catch (t: Throwable) {
                if (attempt >= 2 || t !is java.io.IOException) throw t
                attempt++
                android.util.Log.w(
                    "BiliTV-NET",
                    "retry#${attempt} ${req.url.encodedPath} after ${t.javaClass.simpleName}",
                )
            }
        }

        @Suppress("UNREACHABLE_CODE")
        throw IllegalStateException("retry loop exited")
    }

    private val netLog = Interceptor { chain ->
        val req = chain.request()
        val start = System.currentTimeMillis()
        android.util.Log.d("BiliTV-NET", "--> ${req.method} ${req.url}")
        try {
            val resp = chain.proceed(req)
            android.util.Log.d(
                "BiliTV-NET",
                "<-- ${resp.code} ${System.currentTimeMillis() - start}ms ${req.url}",
            )
            resp
        } catch (t: Throwable) {
            android.util.Log.e(
                "BiliTV-NET",
                "XXX ${System.currentTimeMillis() - start}ms ${req.url}: ${t.javaClass.simpleName}: ${t.message}",
            )
            throw t
        }
    }

    /**
     * buvid 前置: 搜索等接口的风控要求 buvid3/buvid4 cookie, 没有就 412。
     * 首个 bilibili 请求前同步领取一次。
     * 豁免 spi/nav(防递归: WBI取key会发nav请求) + 重入保护。
     */
    @Volatile
    private var buvidFetching = false

    private val buvidInterceptor = Interceptor { chain ->
        val url = chain.request().url
        val path = url.encodedPath
        val needBuvid = url.host.endsWith("bilibili.com") &&
            !path.contains("/finger/spi") &&
            !path.contains("/web-interface/nav") &&
            !AuthStore.hasBuvid() &&
            !buvidFetching
        if (needBuvid) {
            synchronized(this) {
                if (!AuthStore.hasBuvid() && !buvidFetching) {
                    buvidFetching = true
                    try {
                        fetchBuvid()
                    } finally {
                        buvidFetching = false
                    }
                }
            }
        }
        chain.proceed(chain.request())
    }

    private fun fetchBuvid() {
        try {
            val resp = rawClient.newCall(
                okhttp3.Request.Builder()
                    .url("https://api.bilibili.com/x/frontend/finger/spi")
                    .header("User-Agent", UA)
                    .build(),
            ).execute().use { it.body?.string() }
            val json = org.json.JSONObject(resp ?: "")
            val b3 = json.optJSONObject("data")?.optString("b_3").orEmpty()
            val b4 = json.optJSONObject("data")?.optString("b_4").orEmpty()
            if (b3.isEmpty()) {
                android.util.Log.w("BiliTV-NET", "spi 未返回 buvid3")
                return
            }
            val far = System.currentTimeMillis() + 3600L * 24 * 365 * 100
            val cookies = listOf(
                okhttp3.Cookie.Builder().name("buvid3").value(b3)
                    .domain("bilibili.com").path("/").expiresAt(far).build(),
                okhttp3.Cookie.Builder().name("buvid4").value(b4)
                    .domain("bilibili.com").path("/").expiresAt(far).build(),
            )
            val fakeUrl = HttpUrl.Builder()
                .scheme("https")
                .host("www.bilibili.com")
                .build()
            AuthStore.onCookies(fakeUrl, cookies)
            android.util.Log.i("BiliTV-NET", "buvid 已领取并持久化")
        } catch (t: Throwable) {
            android.util.Log.e("BiliTV-NET", "buvid 领取失败: ${t.message}")
        }
    }

    fun init() {
        val client = OkHttpClient.Builder()
            .dns(ipv4Dns)
            // 强制HTTP/1.1: B站HTTP/2对部分请求确定性stream reset(INTERNAL_ERROR)
            .protocols(listOf(okhttp3.Protocol.HTTP_1_1))
            .addInterceptor(retryInterceptor)
            .addInterceptor(headersInterceptor)
            .addInterceptor(buvidInterceptor)
            .addInterceptor(WbiInterceptor())
            .addInterceptor(netLog)
            .cookieJar(object : CookieJar {
                override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                    AuthStore.onCookies(url, cookies)
                }

                override fun loadForRequest(url: HttpUrl): List<Cookie> = AuthStore.cookiesFor(url)
            })
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        rawClient = client
        imageClient = OkHttpClient.Builder()
            .dns(ipv4Dns)
            .protocols(listOf(okhttp3.Protocol.HTTP_1_1))
            .addInterceptor(retryInterceptor)
            .addInterceptor(headersInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        api = Retrofit.Builder()
            .baseUrl("https://api.bilibili.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(BiliApi::class.java)

        passport = Retrofit.Builder()
            .baseUrl("https://passport.bilibili.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PassportApi::class.java)
    }
}