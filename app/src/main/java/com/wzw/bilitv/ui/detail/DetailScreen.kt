package com.wzw.bilitv.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import com.google.gson.JsonElement
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.api.ApiResponse
import com.wzw.bilitv.data.api.ViewInfo
import com.wzw.bilitv.data.auth.AuthStore
import com.wzw.bilitv.data.player.Quality
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 详情页: 信息 + 清晰度 + 互动(点赞/收藏/关注/投币) + 播放 */
@Composable
fun DetailScreen(
    aid: Long,
    onBack: () -> Unit,
    onPlay: (aid: Long, cid: Long, qn: Int) -> Unit,
) {
    var info by remember { mutableStateOf<ViewInfo?>(null) }
    var qn by remember { mutableStateOf(80) }
    var actionMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(aid) {
        info = runCatching { ApiClient.api.view(aid).data }.getOrNull()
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
        }
        val v = info
        Text(v?.title ?: "加载中…", style = MaterialTheme.typography.headlineSmall)
        Text(
            text = v?.let { "UP: ${it.owner.name}  ·  ${it.stat.view}次播放" } ?: "",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = v?.desc ?: "",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )

        // 互动按钮
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 16.dp),
        ) {
            OutlinedButton(onClick = {
                scope.launch {
                    report(
                        runCatching { ApiClient.api.like(aid, 1, AuthStore.csrf()) }.getOrNull(),
                        "点赞成功",
                    )
                }
            }) { Text("点赞") }

            OutlinedButton(onClick = {
                scope.launch {
                    val nav = runCatching { ApiClient.api.nav().data }.getOrNull()
                    if (nav?.isLogin != true) {
                        actionMsg = "请先登录"
                        return@launch
                    }
                    val folders = runCatching { ApiClient.api.favFolders(nav.mid).data?.list }
                        .getOrNull()
                    val folder = folders?.firstOrNull()
                    if (folder == null) {
                        actionMsg = "未找到收藏夹, 请先在手机B站创建"
                        return@launch
                    }
                    report(
                        runCatching {
                            ApiClient.api.favAdd(
                                aid = aid,
                                mediaId = folder.id,
                                addMedia = 1,
                                title = v?.title ?: "",
                                tagName = "",
                                csrf = AuthStore.csrf(),
                            )
                        }.getOrNull(),
                        "已收藏到「${folder.name}」",
                    )
                }
            }) { Text("收藏") }

            OutlinedButton(onClick = {
                val mid = v?.owner?.mid ?: 0L
                if (mid == 0L) {
                    actionMsg = "信息未加载"
                    return@OutlinedButton
                }
                scope.launch {
                    report(
                        runCatching { ApiClient.api.follow(mid, 1, 1, AuthStore.csrf()) }.getOrNull(),
                        "已关注",
                    )
                }
            }) { Text("关注") }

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
                val cid = v?.pages?.firstOrNull()?.cid ?: 0L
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