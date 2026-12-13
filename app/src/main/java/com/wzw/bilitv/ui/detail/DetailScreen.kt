package com.wzw.bilitv.ui.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.feed.FeedCache
import com.wzw.bilitv.data.feed.PlayItem
import com.wzw.bilitv.data.api.ApiResponse
import com.wzw.bilitv.data.api.FollowingCache
import com.wzw.bilitv.data.api.ViewInfo
import com.wzw.bilitv.data.auth.AuthStore
import com.wzw.bilitv.ui.components.rememberTvFocus
import com.wzw.bilitv.data.player.Quality
import com.google.gson.JsonElement
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 详情页: 信息 + 多P选集 + 清晰度 + 互动(点赞/收藏/关注/投币, 状态回填) + 播放
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    aid: Long,
    onBack: () -> Unit,
    onPlay: (aid: Long, cid: Long, qn: Int) -> Unit,
    onOpenSpace: (Long) -> Unit,
) {
    var info by remember { mutableStateOf<ViewInfo?>(null) }
    var qn by remember { mutableStateOf(80) }
    var actionMsg by remember { mutableStateOf<String?>(null) }
    var liked by remember { mutableStateOf<Boolean?>(null) }   // null=未知(未登录/加载中)
    var followed by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(aid) {
        val v = runCatching { ApiClient.api.view(aid).data }.getOrNull()
        info = v
        // 关注状态回填: followings列表(cookie鉴权可用)。
        // otherStates(TV档)不认SESSDATA cookie恒false, 弃用。
        val mid = v?.owner?.mid ?: 0L
        if (mid != 0L && AuthStore.csrf().isNotEmpty()) {
            val myMid = runCatching { ApiClient.api.nav().data?.mid }.getOrNull() ?: 0L
            followed = FollowingCache.isFollowing(myMid, mid)
        }
        // 点赞状态: 无认cookie的端点, 乐观UI(会话内有效)
    }

    LaunchedEffect(actionMsg) {
        if (actionMsg != null) {
            delay(2_500)
            actionMsg = null
        }
    }

    fun report(resp: ApiResponse<JsonElement>?, okMsg: String) {
        actionMsg = when {
            resp == null -> "网络错误"
            resp.code == 0 -> okMsg
            resp.code == -101 -> "请先登录"
            else -> "失败(${resp.code})"
        }
    }

    val v = info
    val pages = v?.pages ?: emptyList()
    // 单视频有分批: 写parts, 播放器菜单单独一行"分批", 不和切换列表混
    FeedCache.parts = if (pages.size > 1) {
        pages.map { PlayItem(aid, it.cid, it.part.ifBlank { "P" }) }
    } else emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
        }
        Text(v?.title ?: "加载中…", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = v?.let { "UP: ${it.owner.name}  ·  ${it.stat.view}次播放  ·  点按进UP主页" } ?: "",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable {
                val m = v?.owner?.mid ?: 0L
                if (m != 0L) onOpenSpace(m)
            },
        )
        Text(
            text = v?.desc ?: "",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )

        // 互动按钮(状态回填)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 16.dp),
        ) {
            OutlinedButton(onClick = {
                scope.launch {
                    val target = if (liked == true) 0 else 1
                    val resp = runCatching {
                        ApiClient.api.like(aid, target, AuthStore.csrf())
                    }.getOrNull()
                    if (resp?.code == 0) {
                        liked = target == 1
                        actionMsg = if (target == 1) "点赞成功" else "已取消点赞"
                    } else {
                        report(resp, "")
                    }
                }
            }) {
                Text(if (liked == true) "已点赞 ✓" else "点赞")
            }

            OutlinedButton(onClick = {
                scope.launch {
                    val nav = runCatching { ApiClient.api.nav().data }.getOrNull()
                    if (nav?.isLogin != true) {
                        actionMsg = "请先登录"
                        return@launch
                    }
                    val folders = runCatching { ApiClient.api.favFolders() }
                        .getOrNull()?.data
                    val folder = folders?.firstOrNull()
                    if (folder == null) {
                        actionMsg = "未找到收藏夹, 请先在手机B站创建"
                        return@launch
                    }
                    val resp = runCatching {
                        ApiClient.api.favAddTv(
                            action = 1,
                            aid = aid,
                            otype = 1,
                            fid = folder.fid,
                            csrf = AuthStore.csrf(),
                        )
                    }.getOrNull()
                    when (resp?.code) {
                        0 -> actionMsg = "已收藏到「${folder.name}」"
                        // TV档写端点需access_key(TV登录令牌), web扫码登录拿不到
                        -400 -> actionMsg = "TV端收藏写入需TV令牌, 暂可在手机端收藏后在此查看"
                        else -> report(resp, "")
                    }
                }
            }) { Text("收藏") }

            OutlinedButton(onClick = {
                val mid = v?.owner?.mid ?: 0L
                if (mid == 0L) {
                    actionMsg = "信息未加载"
                    return@OutlinedButton
                }
                scope.launch {
                    val target = if (followed == true) 2 else 1
                    val resp = runCatching {
                        ApiClient.api.follow(mid, target, 1, AuthStore.csrf())
                    }.getOrNull()
                    if (resp?.code == 0) {
                        followed = target == 1
                        FollowingCache.invalidate()
                        actionMsg = if (target == 1) "已关注" else "已取消关注"
                    } else {
                        report(resp, "")
                    }
                }
            }) {
                Text(if (followed == true) "已关注 ✓" else "关注")
            }

            OutlinedButton(onClick = {
                scope.launch {
                    report(
                        runCatching { ApiClient.api.coin(aid, 1, 0, AuthStore.csrf()) }.getOrNull(),
                        "投币成功",
                    )
                }
            }) { Text("投币") }
        }

        actionMsg?.let { msg ->
            Text(
                text = msg,
                color = Color(0xFFFFB74D),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        // 多P选集
        if (pages.size > 1) {
            Text(
                text = "选集 (${pages.size}P)",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                pages.forEachIndexed { i, page ->
                    val label = page.part.takeIf { it.isNotBlank() && it != "default-CV0" }
                        ?.take(10)
                    val focus = rememberTvFocus()
                    Surface(
                        onClick = { onPlay(aid, page.cid, qn) },
                        modifier = focus.modifier,
                        border = focus.border,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "P${i + 1}" + if (label != null) " $label" else "",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        Text("清晰度", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            Quality.options.forEach { q ->
                FilterChip(
                    selected = qn == q.qn,
                    onClick = { qn = q.qn },
                    label = { Text(q.label) },
                )
            }
        }

        Button(
            onClick = {
                val cid = pages.firstOrNull()?.cid ?: 0L
                if (cid != 0L) onPlay(aid, cid, qn)
            },
            modifier = Modifier
                .padding(top = 24.dp)
                .fillMaxWidth(0.5f),
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Text(" 播放", modifier = Modifier.padding(start = 8.dp))
        }
    }
}