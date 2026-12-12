package com.wzw.bilitv.data.auth

import com.wzw.bilitv.data.api.ApiClient
import kotlinx.coroutines.delay
import kotlin.coroutines.cancellation.CancellationException

/**
 * 扫码登录流程: generate二维码 -> 轮询poll -> 成功后Set-Cookie自动进CookieJar。
 * 二维码渲染由UI层负责(把url画成QR图), 这里只管协议。
 * 注意: CancellationException 必须原样抛出, 不能被 catch 吞掉。
 */
object QrLoginManager {

    const val CODE_EXPIRED = 86038
    const val CODE_SCAN_SUCCESS = 86090 // 已扫码待确认
    const val CODE_CONFIRMED = 0        // 确认登录

    data class QrSession(val url: String, val key: String)

    private suspend inline fun <T> safeApi(crossinline block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    suspend fun generate(): QrSession? {
        val resp = safeApi { ApiClient.passport.qrGenerate() } ?: return null
        if (resp.code != 0) return null
        val d = resp.data ?: return null
        return QrSession(d.url, d.qrcodeKey)
    }

    /** 轮询直到确认/过期; 返回最终code。真实状态在 data.code, 外层code恒0 */
    suspend fun pollUntilDone(key: String, timeoutMs: Long = 180_000): Int {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val resp = safeApi { ApiClient.passport.qrPoll(key) }
            when (resp?.data?.code) {
                CODE_CONFIRMED -> return CODE_CONFIRMED // SESSDATA 随本响应 Set-Cookie 进 CookieJar
                CODE_EXPIRED -> return CODE_EXPIRED
                else -> { /* 86090已扫码待确认 / 86101未扫码, 继续轮询 */ }
            }
            delay(2_000)
        }
        return CODE_EXPIRED
    }
}