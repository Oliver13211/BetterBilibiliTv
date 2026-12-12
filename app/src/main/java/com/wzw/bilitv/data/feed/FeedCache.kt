package com.wzw.bilitv.data.feed

import com.wzw.bilitv.data.api.VideoCard

/**
 * 当前播放列表缓存: 首页feed加载后写入, 播放器"快速切换视频"(上下键)据此取下一个视频。
 * 单会话内存态, 不持久化。
 */
object FeedCache {
    var videos: List<VideoCard> = emptyList()
}
