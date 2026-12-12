package com.wzw.bilitv.data.phone

import android.util.Log
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentLinkedQueue
import fi.iki.elonen.NanoHTTPD

/**
 * 手机输入桥: TV端起一个迷你HTTP服务, 手机浏览器打开
 * http://<tv-ip>:39999/ 输入文字(可用手机输入法的中文/语音),
 * 点发送 -> POST /send -> 进队列 -> TV端轮询取走。
 * 解决TV遥控器输入法没有中文候选的痛点。
 */
object PhoneInput {
    private const val TAG = "BiliTV-PHONE"
    private const val PORT = 39999
    private val queue = ConcurrentLinkedQueue<String>()

    @Volatile
    private var server: NanoHTTPD? = null

    fun start() {
        if (server != null) return
        try {
            val srv = object : NanoHTTPD(PORT) {
                override fun serve(session: IHTTPSession): Response {
                    return when {
                        session.uri == "/" -> newChunkedResponse(
                            Response.Status.OK,
                            "text/html; charset=utf-8",
                            ByteArrayInputStream(PAGE.toByteArray(Charsets.UTF_8)),
                        )

                        session.uri == "/send" -> {
                            val len = session.headers["content-length"]?.toIntOrNull() ?: 0
                            if (len in 1..4096) {
                                val buf = ByteArray(len)
                                var off = 0
                                while (off < len) {
                                    val n = session.inputStream.read(buf, off, len - off)
                                    if (n <= 0) break
                                    off += n
                                }
                                val text = String(buf, 0, off, Charsets.UTF_8).trim()
                                if (text.isNotEmpty()) {
                                    queue.add(text)
                                    Log.i(TAG, "收到手机输入: ${text.take(30)}")
                                }
                            }
                            newFixedLengthResponse("OK")
                        }

                        else -> newFixedLengthResponse(
                            Response.Status.NOT_FOUND, "text/plain", "404",
                        )
                    }
                }
            }
            srv.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
            server = srv
            Log.i(TAG, "手机输入服务已启动: http://${localIp()}:$PORT/")
        } catch (t: Throwable) {
            Log.e(TAG, "启动失败: ${t.message}")
        }
    }

    /** TV端轮询: 取一条手机输入, 没有则null */
    fun poll(): String? = queue.poll()

    fun inputUrl(): String = "http://${localIp()}:$PORT/"

    fun localIp(): String {
        try {
            NetworkInterface.getNetworkInterfaces().toList().forEach { ni ->
                if (!ni.isLoopback && ni.isUp) {
                    ni.inetAddresses.toList().forEach { addr ->
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            return addr.hostAddress ?: "127.0.0.1"
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return "127.0.0.1"
    }

    private val PAGE = """
        <!DOCTYPE html>
        <html>
        <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width,initial-scale=1">
        <title>BiliTV 手机输入</title>
        <style>
        body{font-family:-apple-system,sans-serif;padding:24px;background:#121212;color:#eee;max-width:600px;margin:0 auto}
        h3{color:#FB7299}
        textarea{width:100%;height:140px;font-size:20px;border-radius:10px;padding:12px;box-sizing:border-box;background:#1E1E1E;color:#eee;border:1px solid #444}
        button{width:100%;padding:16px;font-size:20px;margin-top:14px;background:#FB7299;color:#fff;border:none;border-radius:10px}
        #st{text-align:center;margin-top:12px;color:#7CFC00;min-height:24px}
        .tip{color:#888;font-size:13px;margin-top:8px}
        </style>
        </head>
        <body>
        <h3>BiliTV 手机输入</h3>
        <textarea id="t" placeholder="在这里输入…点键盘话筒图标可语音输入" autofocus></textarea>
        <button onclick="send()">发送到电视 →</button>
        <div id="st"></div>
        <div class="tip">提示: 手机输入法自带中文/语音, 输入完点发送, 电视上立即出现。</div>
        <script>
        function send(){
          var t=document.getElementById('t').value;
          if(!t.trim())return;
          fetch('/send',{method:'POST',body:t}).then(function(){
            document.getElementById('st').textContent='已发送 ✓';
            document.getElementById('t').value='';
          }).catch(function(){
            document.getElementById('st').textContent='发送失败, 确认手机和电视在同一WiFi';
          });
        }
        document.getElementById('t').addEventListener('keydown',function(e){
          if(e.key==='Enter'&&(e.metaKey||e.ctrlKey))send();
        });
        </script>
        </body>
        </html>
    """.trimIndent()
}