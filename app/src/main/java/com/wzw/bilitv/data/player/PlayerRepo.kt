package com.wzw.bilitv.data.player

import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.wzw.bilitv.BiliTvApp
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.api.DashStream

/** B站清晰度档位。服务器按账号权益下发, 客户端只负责请求与展示。 */
object Quality {
    data class Option(val qn: Int, val label: String)

    val options = listOf(
        Option(16, "360P"),
        Option(32, "480P"),
        Option(64, "720P"),
        Option(80, "1080P"),
        Option(112, "1080P高码率"),
        Option(116, "1080P 60帧"),
        Option(120, "4K"),
        Option(125, "HDR"),
        Option(126, "杜比视界"),
        Option(127, "8K"),
    )
}

/** 音质档位(对齐云视听小电视: 标准/Hi-Res无损/杜比)。服务器按权益下发, 客户端只选流。 */
object AudioQuality {
    data class Option(val id: String, val label: String)

    val options = listOf(
        Option("standard", "标准"),
        Option("hires", "Hi-Res无损"),
        Option("dolby", "杜比"),
    )
}

/**
 * 播放仓库: playurl 解析 -> Media3 播放。
 * - durl(渐进式MP4): 直接播
 * - dash(高画质档): 按编码偏好选流 + 音视频合并播
 * 所有分支都有日志与错误回调, 不再静默失败。
 */
object PlayerRepo {
    private const val TAG = "BiliTV-PLAY"

    fun createPlayer(): ExoPlayer = ExoPlayer.Builder(BiliTvApp.instance).build()

    suspend fun load(
        player: ExoPlayer,
        aid: Long,
        cid: Long,
        qn: Int,
        audioPref: String = com.wzw.bilitv.data.settings.SettingsStore.audioQuality,
        onError: (String) -> Unit,
    ) {
        val resp = runCatching { ApiClient.api.playurl(aid = aid, cid = cid, qn = qn) }
            .onFailure { Log.e(TAG, "playurl 请求异常", it) }
            .getOrNull()
        if (resp == null) {
            onError("网络请求失败, 请检查网络")
            return
        }
        if (resp.code != 0) {
            Log.e(TAG, "playurl 业务错误: code=${resp.code} message=${resp.message}")
            onError("接口错误 ${resp.code}: ${resp.message}")
            return
        }
        val data = resp.data
        if (data == null) {
            Log.e(TAG, "playurl code=0 但 data 为空")
            onError("无播放数据")
            return
        }
        Log.i(
            TAG,
            "playurl ok: 实际quality=${data.quality} accept=${data.acceptQuality} " +
                "请求qn=$qn durl段数=${data.durl.size} " +
                "dash视频流=${data.dash?.video?.size ?: 0} 音频流=${data.dash?.audio?.size ?: 0}",
        )

        // 1) 渐进式 MP4
        if (data.durl.isNotEmpty()) {
            Log.i(TAG, "走 durl 渐进式播放")
            player.setMediaItem(MediaItem.fromUri(data.durl.first().url))
            player.prepare()
            player.playWhenReady = true
            return
        }

        // 2) DASH
        val dash = data.dash
        if (dash == null) {
            Log.e(TAG, "durl 与 dash 均为空, 无法播放")
            onError("服务器未返回播放流")
            return
        }
        val video = pickVideo(dash.video)
        if (video == null) {
            Log.e(TAG, "dash 无可用视频流")
            onError("无可用视频流")
            return
        }
        val audio = pickAudio(dash.audio, audioPref)
        Log.i(
            TAG,
            "选流: video id=${video.id} codec=${video.codecs} " +
                "${video.width}x${video.height} bw=${video.bandwidth} | " +
                "audio id=${audio?.id} codec=${audio?.codecs} bw=${audio?.bandwidth} pref=$audioPref",
        )

        // 段请求复用 ApiClient 的 OkHttpClient: 自带 UA/Referer 头 + IPv4 DNS + 请求日志
        val factory = ProgressiveMediaSource.Factory(
            OkHttpDataSource.Factory(ApiClient.rawClient)
        )
        val sources = buildList {
            add(factory.createMediaSource(MediaItem.fromUri(video.baseUrl)))
            if (audio != null) {
                add(factory.createMediaSource(MediaItem.fromUri(audio.baseUrl)))
            }
        }
        player.setMediaSource(MergingMediaSource(*sources.toTypedArray()))
        player.prepare()
        player.playWhenReady = true
    }

    /**
     * 音质选流: Hi-Res要flac, 杜比要ec-3/ac-3, 标准取最高码率mp4a。
     * 服务器不给对应流时自动回落到最高码率, 不报错。
     */
    private fun pickAudio(streams: List<DashStream>, pref: String): DashStream? {
        if (streams.isEmpty()) return null

        fun byCodec(vararg prefixes: String): DashStream? =
            streams.filter { s -> prefixes.any { p -> s.codecs.startsWith(p, ignoreCase = true) } }
                .maxByOrNull { it.bandwidth }

        return when (pref) {
            "hires" -> byCodec("flac") ?: streams.maxByOrNull { it.bandwidth }
            "dolby" -> byCodec("ec-3", "eac-3", "ac-3") ?: streams.maxByOrNull { it.bandwidth }
            else -> streams.maxByOrNull { it.bandwidth }
        }
    }

    /**
     * 编码偏好: H.264 > HEVC > AV1, 同族内取最高码率。
     * 设备硬解支持不一(本显示器确认有 HEVC 硬解, AV1 存疑),
     * 盲选最高码率可能选中解不动的流 -> 黑屏/卡顿。
     */
    private fun pickVideo(streams: List<DashStream>): DashStream? {
        if (streams.isEmpty()) return null

        fun byFamily(vararg prefixes: String): DashStream? =
            streams.filter { s -> prefixes.any { p -> s.codecs.startsWith(p) } }
                .maxByOrNull { it.bandwidth }

        return byFamily("avc1")
            ?: byFamily("hvc1", "hev1")
            ?: byFamily("av01")
            ?: streams.maxByOrNull { it.bandwidth }
    }
}