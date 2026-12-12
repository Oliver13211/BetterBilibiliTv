package com.wzw.bilitv.ui.home

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.api.BiliUrls
import com.wzw.bilitv.data.api.NavData
import com.wzw.bilitv.data.api.VideoCard
import com.wzw.bilitv.data.feed.FeedCache
import com.wzw.bilitv.data.player.PlayerRepo
import com.wzw.bilitv.ui.components.tvFocus
import kotlinx.coroutines.delay

/**
 * 首页(云视听小电视风格):
 * 左侧视频列表(D-pad上下选), 右侧半幅实时预览选中视频,
 * 按确定键直接进全屏播放。
 */
@Composable
fun HomeScreen(
    onSearch: () -> Unit,
    onLogin: () -> Unit,
    onMine: () -> Unit,
    onPlay: (aid: Long, cid: Long) -> Unit,
    onOpenPgc: (Long) -> Unit,
) {
    var navInfo by remember { mutableStateOf<NavData?>(null) }
    var videos by remember { mutableStateOf<List<VideoCard>>(emptyList()) }
    var feedFailed by remember { mutableStateOf(false) }
    var selectedIndex by remember { mutableStateOf(0) }
    var channel by remember { mutableStateOf<Int?>(null) } // null=推荐, 其余=分区category
    var previewLoading by remember { mutableStateOf(false) }

    val previewPlayer = remember { PlayerRepo.createPlayer() }

    LaunchedEffect(Unit) {
        navInfo = runCatching { ApiClient.api.nav().data }.getOrNull()
        val list = runCatching { ApiClient.api.popular(24).data?.list }.getOrNull()
        videos = list.orEmpty()
        feedFailed = list == null
        FeedCache.videos = videos // 播放器"快速切换视频"数据源
    }

    // 选中变化 -> 右侧预览(低清晰度快速起播); LaunchedEffect自动取消过期的加载
    LaunchedEffect(selectedIndex, videos.size) {
        val v = videos.getOrNull(selectedIndex) ?: return@LaunchedEffect
        if (v.cid == 0L) return@LaunchedEffect
        previewLoading = true
        delay(200) // 防抖: 快速翻列表时不频繁发请求
        PlayerRepo.load(previewPlayer, v.aid, v.cid, 32) { }
        previewLoading = false
    }

    DisposableEffect(Unit) {
        onDispose { previewPlayer.release() }
    }

    // 切到分区tab时暂停预览, 切回推荐恢复
    LaunchedEffect(channel) {
        if (channel != null) previewPlayer.pause() else if (videos.isNotEmpty()) {
            videos.getOrNull(selectedIndex)?.takeIf { it.cid != 0L }?.let {
                PlayerRepo.load(previewPlayer, it.aid, it.cid, 32) { }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "BiliTV",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Box(modifier = Modifier.weight(1f))
            val info = navInfo
            if (info?.isLogin == true) {
                Text(
                    text = "已登录: ${info.uname}" + if (info.vipStatus > 0) " (大会员)" else "",
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                OutlinedButton(onClick = onLogin) { Text("登录") }
            }
            OutlinedButton(onClick = onMine) { Text("我的") }
            IconButton(onClick = onSearch) {
                Icon(Icons.Filled.Search, contentDescription = "搜索")
            }
        }

        ChannelTabs(selected = channel, onSelect = { channel = it })

        if (channel == null) Row(modifier = Modifier.fillMaxSize()) {
            // 左列: 视频列表
            LazyColumn(
                modifier = Modifier
                    .width(430.dp)
                    .fillMaxHeight(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 24.dp, end = 12.dp, top = 4.dp, bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (feedFailed) {
                    item { Text("推荐加载失败, 请用搜索", color = Color(0xFFFF8A8A)) }
                }
                itemsIndexed(videos, key = { _, v -> v.aid }) { index, v ->
                    VideoRow(
                        video = v,
                        selected = index == selectedIndex,
                        onFocusChanged = { focused ->
                            if (focused) selectedIndex = index
                        },
                        onClick = {
                            if (v.cid != 0L) onPlay(v.aid, v.cid)
                        },
                    )
                }
            }

            // 右侧: 半幅预览
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(end = 24.dp, top = 4.dp, bottom = 24.dp),
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { it.player = previewPlayer },
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp)),
                )
                if (previewLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(48.dp),
                    )
                }
                videos.getOrNull(selectedIndex)?.let { v ->
                    Text(
                        text = v.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                    )
                }
            }
        } else {
            ZoneGrid(category = channel!!, onOpenPgc = onOpenPgc)
        }
    }
}

@Composable
private fun VideoRow(
    video: VideoCard,
    selected: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .tvFocus()
            .onFocusChanged { onFocusChanged(it.isFocused) },
        color = if (selected) MaterialTheme.colorScheme.surfaceVariant
        else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AsyncImage(
                model = BiliUrls.img(video.pic),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 128.dp, height = 76.dp)
                    .clip(RoundedCornerShape(6.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(
                    text = "${video.owner.name} · ${video.tname}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}