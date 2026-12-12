package com.wzw.bilitv.data.api

import com.wzw.bilitv.data.auth.AuthStore

/**
 * 关注状态缓存: 拉取我的关注列表(followings, cookie鉴权可用),
 * 查UP主mid是否在列表中。用户级数据, 内存缓存10分钟, 跨视频复用。
 *
 * 背景: TV端点otherStates不认SESSDATA cookie(恒false), 关注状态只能这样查。
 */
object FollowingCache {
    private var cachedMid = 0L
    private var cachedSet: Set<Long>? = null
    private var cachedAt = 0L
    private const val TTL_MS = 600_000L

    /** null = 无法判定(未登录/请求失败) */
    suspend fun isFollowing(myMid: Long, targetMid: Long): Boolean? {
        if (myMid == 0L || targetMid == 0L) return null
        val set = loadSet(myMid) ?: return null
        return targetMid in set
    }

    /** 关注/取关后调用, 强制下次重拉 */
    fun invalidate() {
        cachedSet = null
        cachedAt = 0L
    }

    private suspend fun loadSet(myMid: Long): Set<Long>? {
        val now = System.currentTimeMillis()
        val cached = cachedSet
        if (cachedMid == myMid && cached != null && now - cachedAt < TTL_MS) {
            return cached
        }
        val all = HashSet<Long>()
        var pn = 1
        while (pn <= 10) {
            val data = runCatching { ApiClient.api.followings(myMid, pn, 50) }
                .getOrNull()?.data ?: break
            data.list.forEach { all.add(it.mid) }
            if (data.list.isEmpty() || all.size >= data.total) break
            pn++
        }
        if (all.isEmpty()) return null
        cachedMid = myMid
        cachedSet = all
        cachedAt = now
        return all
    }
}