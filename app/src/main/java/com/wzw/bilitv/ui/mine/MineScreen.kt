package com.wzw.bilitv.ui.mine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.wzw.bilitv.data.api.FavFolder
import com.wzw.bilitv.data.api.FavResource
import com.wzw.bilitv.data.api.HistoryItem
import com.wzw.bilitv.data.api.NavData
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.CoverImage
import com.wzw.bilitv.ui.components.StackedCovers
import com.wzw.bilitv.ui.components.coverModel
import com.wzw.bilitv.ui.components.rememberTvFocus

/**
 * 个人中心(平铺式): 头像/昵称/会员标 + 历史预览5条 + 收藏预览5个,
 * 各带"查看全部"进二级页(含搜索)。底部: 设置/关于/从头开始。
 */
@Composable
fun MineScreen(
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenHistoryAll: () -> Unit,
    onOpenFavAll: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var navInfo by remember { mutableStateOf<NavData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var history by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    var folders by remember { mutableStateOf<List<FavFolder>>(emptyList()) }
    var folderCovers by remember { mutableStateOf<Map<Long, List<String>>>(emptyMap()) }

    LaunchedEffect(Unit) {
        val nav = runCatching { ApiClient.api.nav().data }.getOrNull()
        navInfo = nav
        if (nav?.isLogin == true) {
            history = runCatching { ApiClient.api.history(20).data?.list }
                .getOrNull().orEmpty()
            folders = runCatching { ApiClient.api.favFolders().data }.getOrNull().orEmpty()
        }
        loading = false
    }

    // 每个收藏夹拉最新5个视频封面, 做卡片堆叠封面
    LaunchedEffect(folders) {
        val m = mutableMapOf<Long, List<String>>()
        folders.take(5).forEach { f ->
            val covers = runCatching {
                ApiClient.api.favResources(f.fid).data?.medias?.take(5)?.map { it.cover }
            }.getOrNull().orEmpty()
            if (covers.isNotEmpty()) m[f.fid] = covers
        }
        folderCovers = m
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
            } else if (navInfo?.isLogin != true) {
                Text(
                    "未登录 — 回首页点「登录」扫码",
                    style = MaterialTheme.typography.titleMedium,
                    color = BiliPalette.TextSec,
                )
            } else {
                AsyncImage(
                    model = BiliUrls.img(navInfo?.face),
                    contentDescription = navInfo?.uname,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(CircleShape),
                )
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            navInfo?.uname.orEmpty(),
                            style = MaterialTheme.typography.titleLarge,
                            color = BiliPalette.TextPri,
                        )
                        if ((navInfo?.vipStatus ?: 0) > 0) {
                            Surface(
                                color = BiliPalette.AccentDim,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    "大会员",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                    Text(
                        "历史 ${history.size} 条 · 收藏夹 ${folders.size} 个",
                        style = MaterialTheme.typography.bodySmall,
                        color = BiliPalette.TextSec,
                    )
                }
            }
        }

        if (navInfo?.isLogin == true) {
            SectionHead("观看历史", onOpenHistoryAll)
            history.take(5).forEach { h ->
                ListRow(
                    coverUrl = coverModel(h.cover),
                    title = h.title,
                    subtitle = buildString {
                        if (h.progress > 0) append("进度 ${h.progress}%")
                        if (h.authorName.isNotEmpty()) {
                            if (isNotEmpty()) append(" · ")
                            append(h.authorName)
                        }
                    }.ifEmpty { "点击继续观看" },
                    onClick = { onOpenDetail(h.history.oid) },
                )
            }
            if (history.isEmpty()) EmptyHint("暂无观看历史")

            SectionHead("我的收藏", onOpenFavAll)
            folders.take(5).forEach { f ->
                ListRow(
                    coverUrl = coverModel(f.cover),
                    stack = folderCovers[f.fid].orEmpty(),
                    title = f.name,
                    subtitle = "打开文件夹",
                    onClick = onOpenFavAll,
                )
            }
            if (folders.isEmpty()) EmptyHint("暂无收藏文件夹")

            SectionHead("账号")
            val focusSet = rememberTvFocus()
            Surface(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth().then(focusSet.modifier),
                border = focusSet.border,
                color = BiliPalette.Surface,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("设置 / 频道管理 / 关于 / 从头开始", modifier = Modifier.padding(14.dp), color = BiliPalette.TextPri)
            }
        }
    }
}

@Composable
private fun SectionHead(text: String, onMore: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = BiliPalette.TextPri)
        if (onMore != null) {
            val focus = rememberTvFocus()
            Surface(
                onClick = onMore,
                modifier = focus.modifier,
                border = focus.border,
                color = Color.Transparent,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    "查看全部 ›",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = BiliPalette.Accent,
                )
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text,
        modifier = Modifier.padding(vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = BiliPalette.TextSec,
    )
}

@Composable
private fun ListRow(
    coverUrl: String?,
    title: String,
    subtitle: String,
    stack: List<String> = emptyList(),
    onClick: () -> Unit,
) {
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
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (stack.isNotEmpty()) {
                StackedCovers(stack, title, Modifier.size(width = 128.dp, height = 76.dp))
            } else {
                CoverImage(coverUrl, title, Modifier.size(width = 128.dp, height = 76.dp), RoundedCornerShape(6.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BiliPalette.TextPri,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = BiliPalette.TextSec,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 历史全部(二级页, 带本地搜索) */
@Composable
fun HistoryAllScreen(
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
) {
    var loading by remember { mutableStateOf(true) }
    var items by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        items = runCatching { ApiClient.api.history(60).data?.list }
            .getOrNull().orEmpty()
        loading = false
    }

    val filtered = items.filter {
        query.isBlank() || it.title.contains(query, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text("全部历史", style = MaterialTheme.typography.headlineSmall)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("搜索历史") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        )
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.padding(24.dp))
        } else {
            filtered.forEach { h ->
                ListRow(
                    coverUrl = BiliUrls.img(h.cover),
                    title = h.title,
                    subtitle = buildString {
                        if (h.progress > 0) append("进度 ${h.progress}%")
                        if (h.authorName.isNotEmpty()) {
                            if (isNotEmpty()) append(" · ")
                            append(h.authorName)
                        }
                    }.ifEmpty { "点击继续观看" },
                    onClick = { onOpenDetail(h.history.oid) },
                )
            }
            if (filtered.isEmpty()) EmptyHint("无匹配历史")
        }
    }
}

/** 收藏全部(二级页): 文件夹列表(带搜索) → 文件夹内容(带搜索) */
@Composable
fun FavAllScreen(
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
) {
    var loading by remember { mutableStateOf(true) }
    var folders by remember { mutableStateOf<List<FavFolder>>(emptyList()) }
    var openFolder by remember { mutableStateOf<FavFolder?>(null) }
    var resources by remember { mutableStateOf<List<FavResource>>(emptyList()) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        folders = runCatching { ApiClient.api.favFolders().data }.getOrNull().orEmpty()
        loading = false
    }
    LaunchedEffect(openFolder?.fid) {
        val f = openFolder ?: return@LaunchedEffect
        resources = runCatching { ApiClient.api.favResources(f.fid).data?.medias }
            .getOrNull().orEmpty()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                if (openFolder != null) openFolder = null else onBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                openFolder?.let { "收藏: ${it.name}" } ?: "全部收藏",
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(if (openFolder == null) "搜索文件夹" else "搜索收藏内容") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        )
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.padding(24.dp))
        } else if (openFolder == null) {
            folders.filter {
                query.isBlank() || it.name.contains(query, ignoreCase = true)
            }.forEach { f ->
                ListRow(
                    coverUrl = BiliUrls.img(f.cover),
                    title = f.name,
                    subtitle = "打开文件夹",
                    onClick = { openFolder = f; query = "" },
                )
            }
        } else {
            resources.filter {
                query.isBlank() || it.title.contains(query, ignoreCase = true)
            }.forEach { r ->
                ListRow(
                    coverUrl = coverModel(r.cover),
                    title = r.title,
                    subtitle = r.intro.take(40),
                    onClick = { onOpenDetail(r.id) },
                )
            }
        }
    }
}
