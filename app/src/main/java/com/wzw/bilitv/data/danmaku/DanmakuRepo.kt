package com.wzw.bilitv.data.danmaku

import android.util.Log
import com.wzw.bilitv.data.api.ApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

data class DanmakuItem(
    val text: String,
    val timeMs: Long,
    val color: Int,
    val fontSize: Float,
    var row: Int = 0, // 泳道号(防重叠)
)

/**
 * 弹幕获取: comment.bilibili.com/{cid}.xml (经典XML端点, 服务端gzip压缩由OkHttp透明解)。
 * <d p="时间,模式,字号,颜色,时间戳,...">文本</d>
 */
object DanmakuRepo {
    private const val TAG = "BiliTV-DM"
    private const val LANES = 8

    suspend fun fetch(cid: Long): List<DanmakuItem> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://comment.bilibili.com/$cid.xml")
                .header("User-Agent", ApiClient.UA)
                .header("Referer", "https://www.bilibili.com/")
                .build()
            ApiClient.rawClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "弹幕 http=${resp.code} cid=$cid")
                    return@use emptyList()
                }
                val items = parse(decodeBody(resp))
                assignLanes(items)
                Log.i(TAG, "弹幕拉取 ${items.size} 条 cid=$cid")
                items
            }
        } catch (t: Throwable) {
            Log.e(TAG, "弹幕拉取失败: ${t.message}")
            emptyList()
        }
    }

    /**
     * 弹幕服务器返回裸DEFLATE(无zlib头)且无视 Accept-Encoding: identity;
     * OkHttp透明解压只处理gzip, deflate必须手动解。
     * 首字节'<' = 明文(或OkHttp已透明解压的gzip), 否则尝试raw deflate。
     */
    private fun decodeBody(resp: okhttp3.Response): String {
        val bytes = resp.body?.bytes() ?: return ""
        if (bytes.isEmpty()) return ""
        if (bytes[0] == '<'.code.toByte()) {
            return String(bytes, Charsets.UTF_8)
        }
        val deflated = runCatching { rawDeflate(bytes) }.getOrNull()
        return deflated ?: String(bytes, Charsets.UTF_8)
    }

    private fun rawDeflate(data: ByteArray): String {
        val inflater = java.util.zip.Inflater(true) // nowrap=true: 裸deflate
        val os = java.io.ByteArrayOutputStream(data.size * 4)
        val buf = ByteArray(16 * 1024)
        inflater.setInput(data)
        while (!inflater.finished()) {
            val n = inflater.inflate(buf)
            if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
            os.write(buf, 0, n)
        }
        inflater.end()
        return String(os.toByteArray(), Charsets.UTF_8)
    }

    /**
     * 正则解析: 弹幕文本可能含裸&等非法XML字符, 严格XmlPullParser会炸,
     * 正则对脏数据鲁棒(与实测curl解析一致)。
     */
    private val DAN_REGEX = Regex("<d p=\"([^\"]*)\">([^<]*)</d>")

    private fun parse(xml: String): MutableList<DanmakuItem> {
        val items = mutableListOf<DanmakuItem>()
        if (xml.isBlank()) return items
        DAN_REGEX.findAll(xml).forEach { m ->
            val parts = m.groupValues[1].split(",")
            if (parts.size >= 4) {
                val timeSec = parts[0].toFloatOrNull() ?: 0f
                val size = parts[2].toFloatOrNull() ?: 25f
                val color = parts[3].toLongOrNull()?.toInt() ?: 0xFFFFFF.toInt()
                val text = unescape(m.groupValues[2])
                if (text.isNotBlank()) {
                    items.add(DanmakuItem(text, (timeSec * 1000).toLong(), color, size))
                }
            }
        }
        return items.sortedBy { it.timeMs }.toMutableList()
    }

    private fun unescape(s: String): String = s
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&amp;", "&")

    /** 贪心分配泳道: 每条弹幕占用泳道约2.5秒, 避免同屏重叠 */
    private fun assignLanes(items: MutableList<DanmakuItem>) {
        val freeAt = FloatArray(LANES)
        items.forEach { d ->
            val lane = freeAt.indices.minByOrNull { freeAt[it] } ?: 0
            d.row = lane
            freeAt[lane] = (d.timeMs / 1000f) + 2.5f
        }
    }
}