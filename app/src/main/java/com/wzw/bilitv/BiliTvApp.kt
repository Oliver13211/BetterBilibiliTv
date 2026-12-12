package com.wzw.bilitv

import android.app.Application
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.auth.AuthStore
import com.wzw.bilitv.data.phone.PhoneInput

/** 全局单例持有者: 网络/鉴权/播放器仓库 */
class BiliTvApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        ApiClient.init()
        AuthStore.init(this)
        PhoneInput.start()
    }

    companion object {
        lateinit var instance: BiliTvApp
            private set
    }
}
