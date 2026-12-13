package com.wzw.bilitv.data.feed

/** 中性播放项: feed/剧集/UP/分批共用, 播放器切换列表认它 */
data class PlayItem(
    val aid: Long,
    val cid: Long,
    val title: String,
    val sub: String = "",
)

/**
 * 播放上下文缓存:
 * - videos: 首页feed原始数据(列表渲染用)
 * - playlist: 上下文化切换列表 —— 推荐(无尽加载)/某季全部集/某UP全部视频;
 *   从哪个页面进播放器, 切换列表就是哪个页面的内容(进来出来)
 * - parts: 当前单视频的分批(多P), 播放器菜单单独一行显示, 不和切换列表混
 * 单会话内存态, 不持久化。
 */
object FeedCache {
    var videos: List<com.wzw.bilitv.data.api.VideoCard> = emptyList()
    var playlist: List<PlayItem> = emptyList()
    var playlistLabel: String = "推荐"
    var parts: List<PlayItem> = emptyList()
}