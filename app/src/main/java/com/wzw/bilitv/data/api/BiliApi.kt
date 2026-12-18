package com.wzw.bilitv.data.api

import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * 主API (api.bilibili.com)。
 * 注意: playurl 带 platform=android —— 第三方客户端按手机档客户端身份请求,
 * 权益由服务器按账号+客户端档位判定; 服务器不给的档位客户端变不出来。
 */
interface BiliApi {
    @GET("x/web-interface/search/type")
    suspend fun search(
        @Query("search_type") type: String = "video",
        @Query("keyword") keyword: String,
        @Query("page") page: Int = 1,
    ): ApiResponse<SearchData>

    @GET("x/web-interface/view")
    suspend fun view(@Query("aid") aid: Long): ApiResponse<ViewInfo>

    @GET("x/player/playurl")
    suspend fun playurl(
        @Query("avid") aid: Long,
        @Query("cid") cid: Long,
        @Query("qn") qn: Int,
        @Query("fnval") fnval: Int = 4048,
        @Query("platform") platform: String = "android",
        @Query("high_quality") highQuality: Int = 1,
        @Query("fourk") fourk: Int = 1,
    ): ApiResponse<PlayurlData>

    /** 「N人正在看」实时在线数(传bvid+cid; 番剧单集要用自己的bvid/cid, 只给ep_id会-400) */
    @GET("x/player/online/total")
    suspend fun onlineTotal(
        @Query("bvid") bvid: String,
        @Query("cid") cid: Long,
    ): ApiResponse<OnlineTotalData>

    /** 用户信息: 验证会话cookie是否生效 */
    @GET("x/web-interface/nav")
    suspend fun nav(): ApiResponse<NavData>

    /** 综合热门(首页推荐流), 需WBI签名 */
    @GET("x/web-interface/popular")
    suspend fun popular(
        @Query("ps") ps: Int = 24,
        @Query("pn") pn: Int = 1,
    ): ApiResponse<PopularData>

    /** 设备指纹: 领 buvid3/buvid4 cookie (搜索等接口的风控前置条件) */
    @GET("x/frontend/finger/spi")
    suspend fun spi(): ApiResponse<SpiData>

    /**
     * 点赞/关注状态查询。
     * 注意: 参数名实测必须是 avid/fid/sid —— TV源码里的 aid/follow_mid 服务器返回空body。
     * 实测cookie鉴权下恒返回false(TV版用access_key), 关注状态改用 web-interface/relation。
     */
    @GET("x/tv/feed/otherStates")
    suspend fun otherStates(
        @Query("avid") aid: Long,
        @Query("fid") followMid: Long,
        @Query("sid") sid: Long = 0,
    ): ApiResponse<OtherStatesData>

    /** 我的关注列表(cookie鉴权可用; 关注状态回填的数据源) */
    @GET("x/relation/followings")
    suspend fun followings(
        @Query("vmid") vmid: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 50,
    ): ApiResponse<FollowingsData>

    // ---- 个人中心 ----
    /** 观看历史(实测: 带type参数会-400, 只传ps) */
    @GET("x/web-interface/history/cursor")
    suspend fun history(
        @Query("ps") ps: Int = 20,
    ): ApiResponse<HistoryData>

    /** 收藏文件夹列表(TV端点认cookie鉴权; v3/created/list实测-400已废) */
    @GET("x/tv/favorites/folders")
    suspend fun favFolders(
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 20,
    ): ApiResponse<List<FavFolder>>

    /** 收藏文件夹内容 */
    @GET("x/v3/fav/resource/list")
    suspend fun favResources(
        @Query("media_id") mediaId: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 20,
    ): ApiResponse<FavResourceData>

    // ---- 互动(写操作, 需登录+csrf) ----
    /** 点赞 like=1赞 / 0取消 */
    @POST("x/web-interface/archive/like")
    suspend fun like(
        @Query("aid") aid: Long,
        @Query("like") like: Int,
        @Query("csrf") csrf: String,
    ): ApiResponse<com.google.gson.JsonElement>

    /** 关注 act=1关注 / 2取消 */
    @POST("x/relation/modify")
    suspend fun follow(
        @Query("fid") fid: Long,
        @Query("act") act: Int,
        @Query("replied") replied: Int,
        @Query("csrf") csrf: String,
    ): ApiResponse<com.google.gson.JsonElement>

    /** 投币 multiply=1或2 */
    @POST("x/web-interface/coin/add")
    suspend fun coin(
        @Query("aid") aid: Long,
        @Query("multiply") multiply: Int,
        @Query("select_like") selectLike: Int,
        @Query("csrf") csrf: String,
    ): ApiResponse<com.google.gson.JsonElement>

    /** 加入收藏(TV端点, 认cookie; v3/add/update已死返回HTML。fid=文件夹fid非id) */
    @FormUrlEncoded
    @POST("x/tv/favorites/act")
    suspend fun favAddTv(
        @Field("action") action: Int, // 1=收藏 2=取消
        @Field("aid") aid: Long,
        @Field("otype") otype: Int, // 1=视频
        @Field("fid") fid: Long,
        @Field("csrf") csrf: String,
        @Field("resource_from") resourceFrom: String = "fav.tv.detail",
    ): ApiResponse<com.google.gson.JsonElement>

    // ---- 分区频道 (TV端点, 认cookie) ----
    /** 分区内容: category 1=番剧 2=电影 3=纪录片 4=国创 5=电视剧 6=综艺; 筛选参数照TV原版 */
    @GET("x/tv/index/v2/pgc")
    suspend fun zoneContent(
        @Query("category") category: Int,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 30,
        @Query("classification_id") classificationId: String? = null,
        @Query("cond") cond: String? = null,
        @Query("sort_type") sortType: String? = null,
    ): ApiResponse<ZoneData>

    /** 分区筛选标签 */
    @GET("x/tv/v2/pgc/labels")
    suspend fun zoneLabels(@Query("category") category: Int): ApiResponse<ZoneLabelsData>

    /** 番剧单季选集(响应包在result, 非data) */
    @GET("pgc/view/web/season")
    suspend fun season(@Query("season_id") seasonId: Long): SeasonResp

    // ---- UP主页 ----
    /** UP卡片信息 */
    @GET("x/web-interface/card")
    suspend fun upCard(@Query("mid") mid: Long): ApiResponse<UpCardData>

    /** UP视频列表(老端点, 实测wbi版-352风控而此版认cookie) */
    @GET("x/space/arc/search")
    suspend fun spaceVideos(
        @Query("mid") mid: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 30,
        @Query("order") order: String = "pubtime",
        @Query("order_type") orderType: Int = 1,
    ): ApiResponse<SpaceData>
}

/** passport (passport.bilibili.com): 扫码登录 */
interface PassportApi {
    @GET("x/passport-login/web/qrcode/generate")
    suspend fun qrGenerate(): ApiResponse<QrGenerate>

    @GET("x/passport-login/web/qrcode/poll")
    suspend fun qrPoll(@Query("qrcode_key") qrcodeKey: String): ApiResponse<QrPoll>
}
