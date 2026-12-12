package com.wzw.bilitv

import android.app.Application
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.auth.AuthStore
import com.wzw.bilitv.data.phone.PhoneInput

/** 全局单例持有者: 网络/鉴权/播放器仓库 */
class BiliTvApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        instance = this
        ApiClient.init()
        AuthStore.init(this)
        PhoneInput.start()
        Coil.setImageLoader(newImageLoader())
    }

    /**
     * 图片加载器: 走IPv4强制DNS + UA/Referer的专用OkHttp客户端。
     * 默认客户端在部分家庭网络下IPv6黑洞导致封面/海报全挂。
     */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient(ApiClient.imageClient)
            .crossfade(false)
            .build()

    companion object {
        lateinit var instance: BiliTvApp
            private set
    }
}
