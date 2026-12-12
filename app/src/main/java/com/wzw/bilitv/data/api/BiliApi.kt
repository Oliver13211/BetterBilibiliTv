package com.wzw.bilitv.data.api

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
    ): ApiResponse<PlayurlData>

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
     */
    @GET("x/tv/feed/otherStates")
    suspend fun otherStates(
        @Query("avid") aid: Long,
        @Query("fid") followMid: Long,
        @Query("sid") sid: Long = 0,
    ): ApiResponse<OtherStatesData>

    // ---- 个人中心 ----
    /** 观看历史 */
    @GET("x/web-interface/history/cursor")
    suspend fun history(
        @Query("ps") ps: Int = 20,
        @Query("type") type: Int = 0,
    ): ApiResponse<HistoryData>

    /** 收藏文件夹列表(up_id=自己的mid) */
    @GET("x/v3/fav/folder/created/list")
    suspend fun favFolders(
        @Query("up_id") upId: Long,
        @Query("pn") pn: Int = 1,
        @Query("ps") ps: Int = 20,
    ): ApiResponse<FavFolderListData>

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

    /** 加入收藏(media_id=文件夹id) */
    @POST("x/v3/fav/add/update")
    suspend fun favAdd(
        @Query("aid") aid: Long,
        @Query("media_id") mediaId: Long,
        @Query("add_media") addMedia: Int,
        @Query("title") title: String,
        @Query("tag_name") tagName: String,
        @Query("csrf") csrf: String,
    ): ApiResponse<com.google.gson.JsonElement>
}

/** passport (passport.bilibili.com): 扫码登录 */
interface PassportApi {
    @GET("x/passport-login/web/qrcode/generate")
    suspend fun qrGenerate(): ApiResponse<QrGenerate>

    @GET("x/passport-login/web/qrcode/poll")
    suspend fun qrPoll(@Query("qrcode_key") qrcodeKey: String): ApiResponse<QrPoll>
}
