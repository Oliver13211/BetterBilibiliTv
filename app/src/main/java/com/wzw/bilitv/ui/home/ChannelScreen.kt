package com.wzw.bilitv.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import com.wzw.bilitv.data.api.BiliUrls
import com.wzw.bilitv.data.api.PgcCard
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.tvFocus

/** 分区频道定义(category id实测: 1番剧 2电影 3纪录片 4国创 5电视剧 6综艺) */
val ZONES = listOf(
    1 to "番剧",
    5 to "电视剧",
    6 to "综艺",
    3 to "纪录片",
    2 to "电影",
    4 to "国创",
)

/** 频道tab栏: 推荐 + 各分区。selected=null 表示推荐。 */
@Composable
fun ChannelTabs(
    selected: Int?,
    onSelect: (Int?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TabChip(label = "推荐", selected = selected == null) { onSelect(null) }
        ZONES.forEach { (id, name) ->
            TabChip(label = name, selected = selected == id) { onSelect(id) }
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.tvFocus(RoundedCornerShape(16.dp)),
        color = if (selected) BiliPalette.Accent else BiliPalette.SurfaceHi,
        shape = RoundedCornerShape(16.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
            color = if (selected) Color.White else BiliPalette.TextPri,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

/** 分区内容: PGC海报网格。点卡片进单季详情。 */
@Composable
fun ZoneGrid(
    category: Int,
    onOpenPgc: (Long) -> Unit,
) {
    var cards by remember { mutableStateOf<List<PgcCard>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(category) {
        loading = true
        cards = runCatching { ApiClient.api.zoneContent(category).data?.result }
            .getOrNull().orEmpty()
        loading = false
    }

    if (loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(6),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(cards, key = { it.cardId }) { c ->
            PgcCardItem(c, onClick = { onOpenPgc(c.cardId) })
        }
    }
}

@Composable
private fun PgcCardItem(c: PgcCard, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // 焦点环只包海报(填充), 不包下方文字 —— 避免"选择框大了一圈"
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .tvFocus(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick),
        ) {
            AsyncImage(
                model = BiliUrls.img(c.verticalUrl),
                contentDescription = c.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp)),
            )
        }
        Text(
            text = c.title,
            modifier = Modifier.padding(top = 6.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            color = BiliPalette.TextPri,
        )
        val sub = c.labels.firstOrNull()?.text ?: c.subtitle2
        if (!sub.isNullOrBlank()) {
            Text(
                text = sub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = BiliPalette.TextSec,
            )
        }
    }
}
