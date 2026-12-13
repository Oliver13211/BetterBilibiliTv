package com.wzw.bilitv.ui.components

import com.wzw.bilitv.data.api.BiliUrls
import com.wzw.bilitv.data.settings.SettingsStore

/**
 * 封面图model: 极速档返回null(Coil不加载图, 弱机省解码/带宽)。
 * 普通档正常https规范化。
 */
fun coverModel(url: String?): String? =
    if (SettingsStore.speedMode) null else BiliUrls.img(url)
