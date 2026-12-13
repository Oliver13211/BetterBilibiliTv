package com.wzw.bilitv.ui.space

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.feed.FeedCache
import com.wzw.bilitv.data.feed.PlayItem
import com.wzw.bilitv.data.api.BiliUrls
import com.wzw.bilitv.data.api.SpaceVideo
import com.wzw.bilitv.data.api.UpCard
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.coverModel
import com.wzw.bilitv.ui.components.CoverImage
import com.wzw.bilitv.ui.components.rememberTvFocus

/**
 * UP主页: 卡片信息(头像/昵称/签名) + 投稿列表。
 * 点视频 → 详情页。
 */
@Composable
fun SpaceScreen(
    mid: Long,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
) {
    var card by remember { mutableStateOf<UpCard?>(null) }
    var videos by remember { mutableStateOf<List<SpaceVideo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(mid) {
        loading = true
        card = runCatching { ApiClient.api.upCard(mid).data?.card }.getOrNull()
        videos = runCatching {
            var list: List<SpaceVideo>? = null
            repeat(3) { attempt ->
                if (attempt > 0) kotlinx.coroutines.delay(1500L * attempt)
                val resp = ApiClient.api.spaceVideos(mid)
                if (resp.code == 0) list = resp.data?.list?.vlist
            }
            list.orEmpty()
        }.getOrNull().orEmpty()
        // 切换列表上下文化: 该UP全部视频(有限)
        if (videos.isNotEmpty()) {
            FeedCache.playlist = videos.map { PlayItem(it.aid, 0L, it.title, "${it.play}次播放") }
            FeedCache.playlistLabel = "UP的视频"
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text("UP主页", style = MaterialTheme.typography.titleLarge)
        }

        if (loading) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) { CircularProgressIndicator() }
            return@Column
        }

        // UP信息头
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AsyncImage(
                model = BiliUrls.img(card?.face),
                contentDescription = card?.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    card?.name ?: "未知UP",
                    style = MaterialTheme.typography.headlineSmall,
                )
                if (!card?.sign.isNullOrBlank()) {
                    Text(
                        card!!.sign,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val fans = card?.fans?.takeIf { it.isNotBlank() }
                if (fans != null) {
                    Text(
                        "粉丝: $fans · 投稿 ${videos.size}+",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(
            "投稿",
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            style = MaterialTheme.typography.titleMedium,
        )

        if (!loading && videos.isEmpty()) {
            Text(
                "投稿加载失败(接口限流), 稍后再试",
                modifier = Modifier.padding(horizontal = 24.dp),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFF8A8A),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 24.dp, end = 24.dp, bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(videos, key = { it.aid }) { v ->
                SpaceVideoRow(v, onClick = { onOpenDetail(v.aid) })
            }
        }
    }
}

@Composable
private fun SpaceVideoRow(v: SpaceVideo, onClick: () -> Unit) {
    val focus = rememberTvFocus()
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .then(focus.modifier),
        border = focus.border,
        color = BiliPalette.Surface,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(v.pic, v.title, Modifier.size(width = 140.dp, height = 88.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                v.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                buildString {
                    append("${v.play}次播放")
                    if (v.dm > 0) append(" · ${v.dm}弹幕")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        }
    }
}
