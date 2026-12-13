package com.wzw.bilitv.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.api.BiliUrls
import com.wzw.bilitv.data.api.PgcCard
import com.wzw.bilitv.data.api.ZoneFilter
import com.wzw.bilitv.data.api.ZoneFilterValue
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.coverModel
import com.wzw.bilitv.ui.components.glassPanel
import com.wzw.bilitv.ui.components.CoverImage
import com.wzw.bilitv.ui.components.rememberTvFocus

/** 分区频道定义(category id实测: 1番剧 2电影 3纪录片 4国创 5电视剧 6综艺) */
val ZONES = listOf(
    1 to "番剧",
    5 to "电视剧",
    7 to "综艺", // 实测: 服务端把综艺搬到category=7(6已坏/截断)
    3 to "纪录片",
    2 to "电影",
    4 to "国创",
)

/** 频道tab栏: 推荐 + 用户已配置频道。selected=null 表示推荐。 */
@Composable
fun ChannelTabs(
    selected: Int?,
    onSelect: (Int?) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TabChip(label = "推荐", selected = selected == null) { onSelect(null) }
        ZONES.filter { it.first in SettingsChannels.visible() }.forEach { (id, name) ->
            TabChip(label = name, selected = selected == id) { onSelect(id) }
        }
    }
}

/** 频道可见性/排序(用户配置) */
object SettingsChannels {
    fun visible(): List<Int> = com.wzw.bilitv.data.settings.SettingsStore.channels
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val focus = rememberTvFocus()
    val tabCol by animateColorAsState(
        if (selected) BiliPalette.Accent else BiliPalette.SurfaceHi,
        label = "tabCol",
    )
    Surface(
        onClick = onClick,
        modifier = focus.modifier,
        border = focus.border,
        color = tabCol,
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

/**
 * 分区页(云视听小电视式): 上方"近期热门"横向海报 + 筛选条件 + 下方全部栏目(分页加载)。
 */
@Composable
fun ZoneGrid(
    category: Int,
    onOpenPgc: (Long) -> Unit,
) {
    var hot by remember { mutableStateOf<List<PgcCard>>(emptyList()) }
    var all by remember { mutableStateOf<List<PgcCard>>(emptyList()) }
    var pn by remember { mutableStateOf(1) }
    var total by remember { mutableStateOf(0) }
    var filters by remember { mutableStateOf<List<ZoneFilter>>(emptyList()) }
    var sel by remember { mutableStateOf<Map<Int, ZoneFilterValue>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun fetch(page: Int, append: Boolean) {
        var classId: String? = null
        var cond: String? = null
        var sort: String? = null
        sel.forEach { (fi, v) ->
            val t = v.type
            val kw = v.keyword
            if (kw.isNotBlank() && kw != "-1") {
                when (t) {
                    2 -> classId = kw
                    3 -> cond = kw
                    4 -> sort = kw
                }
            }
        }
        // 自适应ps: B站对部分分区大响应切流(截断), 失败折半重试; 极速档更保守
        var ps = if (com.wzw.bilitv.data.settings.SettingsStore.speedMode) 10 else 20
        var outcome = runCatching {
            ApiClient.api.zoneContent(
                category = category, pn = page, ps = ps,
                classificationId = classId, cond = cond, sortType = sort,
            )
        }
        while (outcome.isFailure && ps > 5) {
            ps /= 2
            outcome = runCatching {
                ApiClient.api.zoneContent(
                    category = category, pn = page, ps = ps,
                    classificationId = classId, cond = cond, sortType = sort,
                )
            }
        }
        val resp = outcome.getOrNull()
        outcome.exceptionOrNull()?.let {
            android.util.Log.e("BiliTV-DBG", "zone cat=$category err=${it.javaClass.simpleName}: ${it.message}")
        }
        val data = resp?.data
        android.util.Log.d(
            "BiliTV-DBG",
            "zone cat=$category page=$page code=${resp?.code} total=${data?.total} n=${data?.result?.size}",
        )
        if (data != null) {
            total = data.total
            if (page == 1) {
                all = data.result
                if (hot.isEmpty()) hot = data.result.take(10)
            } else {
                all = all + data.result
            }
        }
    }

    LaunchedEffect(category) {
        loading = true
        hot = emptyList()
        all = emptyList()
        pn = 1
        sel = emptyMap()
        filters = runCatching { ApiClient.api.zoneLabels(category).data?.filters }
            .getOrNull().orEmpty()
        fetch(1, false)
        loading = false
    }

    if (loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    // 统一列宽: 热门横排和全部网格用同一海报宽度, 不再一大一小
    val colW = (maxWidth - 48.dp - 60.dp) / 6
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        // 近期热门
        Text(
            "近期热门",
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            color = BiliPalette.TextPri,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            hot.forEach { c ->
                Box(modifier = Modifier.width(colW)) {
                    PgcCardItem(c, onClick = { onOpenPgc(c.cardId) })
                }
            }
        }

        // 条件找片入口 → 二级页面
        val selNames = filters.mapIndexedNotNull { fi, _ -> sel[fi]?.name }
        val focusFilter = rememberTvFocus()
        Surface(
            onClick = { filterOpen = true },
            modifier = Modifier
                .padding(top = 10.dp)
                .then(focusFilter.modifier),
            border = focusFilter.border,
            color = BiliPalette.SurfaceHi,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                if (selNames.isEmpty()) "条件找片" else "条件找片: ${selNames.joinToString(" · ")}",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = BiliPalette.TextPri,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Text(
            "全部 · 共 $total 部",
            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            color = BiliPalette.TextPri,
        )

        // 全部栏目: 每行6个
        all.chunked(6).forEach { rowCards ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowCards.forEach { c ->
                    Box(modifier = Modifier.width(colW)) {
                        PgcCardItem(c, onClick = { onOpenPgc(c.cardId) })
                    }
                }
            }
        }

        // 加载更多
        if (all.size < total) {
            val focus = rememberTvFocus()
            Surface(
                onClick = {
                    if (!loadingMore) {
                        loadingMore = true
                        pn++
                        scope.launch {
                            fetch(pn, true)
                            loadingMore = false
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 24.dp)
                    .then(focus.modifier),
                border = focus.border,
                color = BiliPalette.SurfaceHi,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    if (loadingMore) "加载中…" else "加载更多",
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 10.dp),
                    color = BiliPalette.TextPri,
                )
            }
        }
    }

    // 条件找片二级页面
    if (filterOpen) {
        FilterPage(
            filters = filters,
            sel = sel,
            onSelChange = { sel = it },
            onClose = { filterOpen = false },
            onApply = {
                filterOpen = false
                pn = 1
                scope.launch { fetch(1, false) }
            },
        )
    }
    }
}

/** 条件找片二级页面: 全屏筛选面板, 应用后重新拉列表 */
@Composable
private fun FilterPage(
    filters: List<ZoneFilter>,
    sel: Map<Int, ZoneFilterValue>,
    onSelChange: (Map<Int, ZoneFilterValue>) -> Unit,
    onClose: () -> Unit,
    onApply: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BiliPalette.Bg)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val focusBack = rememberTvFocus()
            Surface(
                onClick = onClose,
                modifier = focusBack.modifier,
                border = focusBack.border,
                color = BiliPalette.SurfaceHi,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    "‹ 返回",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    color = BiliPalette.TextPri,
                )
            }
            Text(
                "条件找片",
                modifier = Modifier.padding(start = 12.dp),
                style = MaterialTheme.typography.titleMedium,
                color = BiliPalette.TextPri,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "选条件点「应用」重新找片, 「返回」不改列表。",
            style = MaterialTheme.typography.bodySmall,
            color = BiliPalette.TextSec,
        )
        filters.forEachIndexed { fi, f ->
            if (f.values.size > 1) {
                Text(
                    f.name,
                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = BiliPalette.TextSec,
                )
                f.values.chunked(5).forEach { rowVals ->
                    Row(
                        modifier = Modifier.padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowVals.forEach { v ->
                            val on = sel[fi]?.keyword == v.keyword
                            FilterChip(
                                label = v.name,
                                selected = on,
                                onClick = {
                                    onSelChange(if (on) sel - fi else sel + (fi to v))
                                },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val focusReset = rememberTvFocus()
            Surface(
                onClick = { onSelChange(emptyMap()) },
                modifier = focusReset.modifier,
                border = focusReset.border,
                color = BiliPalette.SurfaceHi,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    "重置",
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 10.dp),
                    color = BiliPalette.TextPri,
                )
            }
            val focusApply = rememberTvFocus()
            Surface(
                onClick = onApply,
                modifier = focusApply.modifier,
                border = focusApply.border,
                color = BiliPalette.Accent,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    "应用",
                    modifier = Modifier.padding(horizontal = 48.dp, vertical = 10.dp),
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val focus = rememberTvFocus()
    Surface(
        onClick = onClick,
        modifier = focus.modifier,
        border = focus.border,
        color = if (selected) BiliPalette.Accent else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            color = if (selected) Color.White else BiliPalette.TextSec,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun PgcCardItem(c: PgcCard, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // 焦点环=Surface border, 与海报填充同节点精确对齐
        val focus = rememberTvFocus()
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .then(focus.modifier),
            border = focus.border,
            color = Color.Transparent,
            shape = RoundedCornerShape(8.dp),
        ) {
            CoverImage(c.verticalUrl, c.title, Modifier.fillMaxSize())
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
