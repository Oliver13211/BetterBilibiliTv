package com.wzw.bilitv.ui.pgc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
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
import com.wzw.bilitv.data.api.SeasonEp
import com.wzw.bilitv.data.api.SeasonInfo
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.coverModel
import com.wzw.bilitv.ui.components.CoverImage
import com.wzw.bilitv.ui.components.rememberTvFocus

/**
 * 番剧/PGC单季详情: 封面+简介+选集网格。
 * 点集 → onPlay(aid, cid) 走现有播放器(实测番剧单集UGC playurl可用)。
 */
@Composable
fun PgcDetailScreen(
    seasonId: Long,
    onBack: () -> Unit,
    onPlay: (aid: Long, cid: Long, qn: Int) -> Unit,
) {
    var info by remember { mutableStateOf<SeasonInfo?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(seasonId) {
        loading = true
        info = runCatching { ApiClient.api.season(seasonId).result }.getOrNull()
        // 切换列表上下文化: 本季全部集(有限, 进来出来)
        val eps = info?.episodes.orEmpty()
        if (eps.isNotEmpty()) {
            FeedCache.playlist = eps.mapIndexed { i, ep ->
                PlayItem(
                    ep.aid,
                    ep.cid,
                    ep.longTitle.ifBlank { ep.title.ifBlank { "EP${i + 1}" } },
                    info?.seasonTitle.orEmpty(),
                )
            }
            FeedCache.playlistLabel = info?.seasonTitle ?: "剧集"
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
            Text(
                text = info?.seasonTitle ?: "单季详情",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (loading) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) { CircularProgressIndicator() }
            return@Column
        }

        val s = info
        if (s == null) {
            Text(
                "加载失败",
                modifier = Modifier.padding(24.dp),
                color = Color(0xFFFF8A8A),
            )
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                CoverImage(
                    s.cover,
                    s.seasonTitle,
                    Modifier.size(width = 150.dp, height = 200.dp),
                    RoundedCornerShape(10.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.seasonTitle, style = MaterialTheme.typography.headlineSmall)
                    if (s.evaluate.isNotBlank()) {
                        Text(
                            s.evaluate,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    s.newEp?.let { ep ->
                        Text(
                            "更新至: ${ep.title} ${ep.longTitle}".trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        "共 ${s.episodes.size} 集",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                "选集",
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            // 分批渲染: 1283集一次全compose会卡死UI
            var visible by remember { mutableStateOf(60) }
            EpisodeGrid(s.episodes.take(visible)) { ep ->
                if (ep.cid != 0L) onPlay(ep.aid, ep.cid, 80)
            }
            if (visible < s.episodes.size) {
                val focus = rememberTvFocus()
                Surface(
                    onClick = { visible += 120 },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 12.dp, bottom = 24.dp)
                        .then(focus.modifier),
                    border = focus.border,
                    color = BiliPalette.SurfaceHi,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        "加载更多选集 (${visible}/${s.episodes.size})",
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                        color = BiliPalette.TextPri,
                    )
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = 24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EpisodeGrid(episodes: List<SeasonEp>, onPlay: (SeasonEp) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        episodes.forEachIndexed { i, ep ->
            val label = buildString {
                append("P${i + 1}")
                val name = ep.longTitle.ifBlank { ep.title }
                if (name.isNotBlank()) append(" $name")
            }
            val focus = rememberTvFocus()
            Surface(
                onClick = { onPlay(ep) },
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth(0.3f)
                    .then(focus.modifier),
                border = focus.border,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}
