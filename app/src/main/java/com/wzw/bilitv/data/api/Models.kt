package com.wzw.bilitv.data.api

import com.google.gson.annotations.SerializedName

data class ApiResponse<T>(
    val code: Int,
    val message: String,
    val data: T? = null,
)

// ---- 搜索 ----
data class SearchData(val result: List<SearchVideo> = emptyList())

data class SearchVideo(
    @SerializedName("id") val aid: Long? = null,
    @SerializedName("mid") val mid: Long = 0,
    @SerializedName("author") val author: String = "",
    @SerializedName("title") val titleHtml: String = "",
    @SerializedName("pic") val pic: String = "",
    @SerializedName("play") val play: String = "",
)

// ---- 视频详情 ----
data class ViewInfo(
    @SerializedName("aid") val aid: Long = 0,
    @SerializedName("cid") val cid: Long = 0,
    @SerializedName("bvid") val bvid: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("desc") val desc: String = "",
    @SerializedName("owner") val owner: Owner = Owner(),
    @SerializedName("stat") val stat: Stat = Stat(),
    @SerializedName("pages") val pages: List<Page> = emptyList(),
)

data class Owner(@SerializedName("name") val name: String = "", @SerializedName("mid") val mid: Long = 0)
data class Stat(@SerializedName("view") val view: Long = 0)
data class Page(
    @SerializedName("cid") val cid: Long = 0,
    @SerializedName("part") val part: String = "",
)

// ---- playurl ----
data class PlayurlData(
    @SerializedName("quality") val quality: Int = 0,
    @SerializedName("accept_quality") val acceptQuality: List<Int> = emptyList(),
    @SerializedName("durl") val durl: List<Durl> = emptyList(),
    @SerializedName("dash") val dash: Dash? = null,
)

data class Durl(
    @SerializedName("url") val url: String = "",
    @SerializedName("size") val size: Long = 0,
)

data class Dash(
    @SerializedName("video") val video: List<DashStream> = emptyList(),
    @SerializedName("audio") val audio: List<DashStream> = emptyList(),
)

data class DashStream(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("baseUrl") val baseUrl: String = "",
    @SerializedName("bandwidth") val bandwidth: Long = 0,
    @SerializedName("codecs") val codecs: String = "",
    @SerializedName("width") val width: Int = 0,
    @SerializedName("height") val height: Int = 0,
)

// ---- 扫码登录 ----
data class QrGenerate(
    @SerializedName("url") val url: String = "",
    @SerializedName("qrcode_key") val qrcodeKey: String = "",
)

/**
 * poll 响应是双层结构: 外层 code 恒为 0(OK), 真实状态在 data.code:
 * 0=确认登录 86090=已扫码待确认 86101=未扫码 86038=二维码失效
 */
data class QrPoll(
    @SerializedName("code") val code: Int = 0,
    @SerializedName("message") val message: String = "",
    @SerializedName("data") val data: QrPollData? = null,
)

data class QrPollData(
    @SerializedName("url") val url: String = "",
    @SerializedName("refresh_token") val refreshToken: String = "",
    @SerializedName("timestamp") val timestamp: Long = 0,
    @SerializedName("code") val code: Int = 0,
    @SerializedName("message") val message: String = "",
)

// ---- 用户信息(nav) ----
data class NavData(
    @SerializedName("isLogin") val isLogin: Boolean = false,
    @SerializedName("mid") val mid: Long = 0,
    @SerializedName("uname") val uname: String = "",
    @SerializedName("face") val face: String = "",
    @SerializedName("vipStatus") val vipStatus: Int = 0, // 0无 1月度 2年度 3十年
)

// ---- 首页热门流 ----
data class PopularData(
    @SerializedName("list") val list: List<VideoCard> = emptyList(),
)

data class VideoCard(
    @SerializedName("aid") val aid: Long = 0,
    @SerializedName("cid") val cid: Long = 0,
    @SerializedName("tname") val tname: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("pic") val pic: String = "",
    @SerializedName("owner") val owner: VideoOwner = VideoOwner(),
    @SerializedName("stat") val stat: VideoStat = VideoStat(),
)

data class VideoOwner(@SerializedName("name") val name: String = "")
data class VideoStat(@SerializedName("view") val view: Long = 0)

// ---- 设备指纹(spi) ----
data class SpiData(
    @SerializedName("b_3") val b3: String = "",
    @SerializedName("b_4") val b4: String = "",
)

// ---- 互动状态(otherStates) ----
data class OtherStatesData(
    @SerializedName("has_like") val hasLike: Boolean = false,
    @SerializedName("has_follow") val hasFollow: Boolean = false,
)

// ---- 「N人正在看」(x/player/online/total, 传bvid+cid) ----
// total 是B站格式化好的字符串(如"1.2万"); show_switch.total=false 表示B站选择隐藏。
data class OnlineTotalData(
    @SerializedName("total") val total: String = "",
    @SerializedName("show_switch") val showSwitch: ShowSwitch = ShowSwitch(),
)
data class ShowSwitch(@SerializedName("total") val total: Boolean = false)

// ---- 我的关注列表(followings, cookie鉴权可用) ----
data class FollowingsData(
    @SerializedName("total") val total: Int = 0,
    @SerializedName("list") val list: List<FollowingItem> = emptyList(),
)

data class FollowingItem(
    @SerializedName("mid") val mid: Long = 0,
    @SerializedName("attribute") val attribute: Int = 0,
    @SerializedName("mtime") val mtime: Long = 0,
)

// ---- 观看历史(history/cursor, 实测结构) ----
data class HistoryData(
    @SerializedName("list") val list: List<HistoryItem> = emptyList(),
)

data class HistoryItem(
    @SerializedName("title") val title: String = "",
    @SerializedName("cover") val cover: String = "",
    @SerializedName("uri") val uri: String = "",
    @SerializedName("history") val history: HistoryRef = HistoryRef(),
    @SerializedName("author_name") val authorName: String = "",
    @SerializedName("author_mid") val authorMid: Long = 0,
    @SerializedName("view_at") val viewAt: Long = 0,
    @SerializedName("progress") val progress: Int = 0,
    @SerializedName("duration") val duration: Long = 0,
    @SerializedName("videos") val videos: Int = 0,
    @SerializedName("is_fav") val isFav: Int = 0,
)

data class HistoryRef(
    @SerializedName("oid") val oid: Long = 0, // 即aid
    @SerializedName("cid") val cid: Long = 0,
    @SerializedName("bvid") val bvid: String = "",
    @SerializedName("page") val page: Int = 0,
)

// ---- 收藏 ----
data class FavFolder(
    @SerializedName("id") val id: Long = 0, // media_id, 查内容用
    @SerializedName("fid") val fid: Long = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("cover") val cover: String = "",
    @SerializedName("favored") val favored: Boolean = false,
)

data class FavResourceData(
    @SerializedName("medias") val medias: List<FavResource> = emptyList(),
)

data class FavResource(
    @SerializedName("id") val id: Long = 0, // 视频=aid
    @SerializedName("type") val type: Int = 0, // 2=视频
    @SerializedName("title") val title: String = "",
    @SerializedName("cover") val cover: String = "",
    @SerializedName("intro") val intro: String = "",
)

// ---- 分区频道 (PGC: 番剧/电视剧/综艺/纪录片/电影/国创) ----
data class ZoneData(
    val title: String = "",
    val num: Int = 0,
    val total: Int = 0,
    val result: List<PgcCard> = emptyList(),
)

data class PgcCard(
    @SerializedName("card_id") val cardId: Long = 0, // = season_id
    val title: String = "",
    val subtitle: String = "",
    @SerializedName("subtitle2") val subtitle2: String = "", // 更新信息
    @SerializedName("horizontal_url") val horizontalUrl: String = "",
    @SerializedName("vertical_url") val verticalUrl: String = "",
    val desc: String = "",
    val labels: List<PgcLabel> = emptyList(),
)

data class PgcLabel(val text: String = "")

// ---- 番剧单季 (pgc/view/web/season, 响应包在result) ----
data class SeasonResp(val code: Int = 0, val message: String = "", val result: SeasonInfo? = null)

data class SeasonInfo(
    @SerializedName("season_id") val seasonId: Long = 0,
    @SerializedName("season_title") val seasonTitle: String = "",
    @SerializedName("media_id") val mediaId: Long = 0,
    val evaluate: String = "",
    val cover: String = "",
    @SerializedName("new_ep") val newEp: SeasonEp? = null,
    val episodes: List<SeasonEp> = emptyList(),
)

data class SeasonEp(
    val aid: Long = 0,
    val cid: Long = 0,
    val title: String = "",
    @SerializedName("long_title") val longTitle: String = "",
    val cover: String = "",
    val duration: Long = 0, // 微秒
    @SerializedName("pub_time") val pubTime: Long = 0,
)

// ---- UP主页 (space) ----
data class UpCardData(
    @SerializedName("card") val card: UpCard? = null,
)

data class UpCard(
    val mid: Long = 0,
    val name: String = "",
    val face: String = "",
    val sign: String = "",
    val fans: String = "",
)

data class SpaceData(
    val list: SpaceVideoList? = null,
)

data class SpaceVideoList(
    val vlist: List<SpaceVideo> = emptyList(),
)

data class SpaceVideo(
    val aid: Long = 0,
    val bvid: String = "",
    val title: String = "",
    val description: String = "",
    val pic: String = "",
    val play: Int = 0,
    @SerializedName("video_review") val dm: Int = 0,
    @SerializedName("pubtime") val pubtime: Long = 0,
)

// ---- 分区筛选标签 (x/tv/v2/pgc/labels) ----
data class ZoneLabelsData(val filters: List<ZoneFilter> = emptyList())

data class ZoneFilter(
    val field: String = "",
    val name: String = "",
    val values: List<ZoneFilterValue> = emptyList(),
)

// value.type: 2=classification_id 3=cond 4=sort_type (照TV原版ZoneIndexFragment映射)
data class ZoneFilterValue(val name: String = "", val keyword: String = "", val type: Int = 0)
