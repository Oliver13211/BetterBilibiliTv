package com.wzw.bilitv.ui.mine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.wzw.bilitv.data.api.FavFolder
import com.wzw.bilitv.data.api.FavResource
import com.wzw.bilitv.data.api.HistoryItem
import com.wzw.bilitv.data.auth.AuthStore

/** 个人中心: 观看历史 / 我的收藏(文件夹->内容) */
@Composable
fun MineScreen(
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
) {
    var tab by remember { mutableStateOf(0) } // 0=历史 1=收藏
    var loggedIn by remember { mutableStateOf<Boolean?>(null) }
    var loading by remember { mutableStateOf(true) }
    var history by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    var folders by remember { mutableStateOf<List<FavFolder>>(emptyList()) }
    var openFolder by remember { mutableStateOf<FavFolder?>(null) }
    var resources by remember { mutableStateOf<List<FavResource>>(emptyList()) }

    LaunchedEffect(Unit) {
        val nav = runCatching { ApiClient.api.nav().data }.getOrNull()
        if (nav?.isLogin == true) {
            loggedIn = true
            history = runCatching { ApiClient.api.history(20).data?.list }
                .getOrNull().orEmpty()
            folders = runCatching { ApiClient.api.favFolders().data }.getOrNull().orEmpty()
        } else {
            loggedIn = false
        }
        loading = false
    }

    // 实测: resource/list 的 media_id 要用文件夹的 fid(不是id), 两接口间id/fid互换
    LaunchedEffect(openFolder?.fid) {
        val f = openFolder ?: return@LaunchedEffect
        resources = runCatching { ApiClient.api.favResources(f.fid).data?.medias }
            .getOrNull().orEmpty()
    }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(onClick = {
                if (openFolder != null) openFolder = null else onBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = when {
                    openFolder != null -> "收藏: ${openFolder?.name}"
                    tab == 0 -> "个人中心 · 历史"
                    else -> "个人中心 · 收藏"
                },
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            Button(
                onClick = { tab = 0; openFolder = null },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (tab == 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (tab == 0) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                ),
            ) { Text("观看历史") }
            Button(
                onClick = { tab = 1; openFolder = null },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (tab == 1) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (tab == 1) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                ),
            ) { Text("我的收藏") }
        }

        when (loggedIn) {
            null -> if (loading) {
                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            }
            false -> Text(
                "未登录 — 请回首页点击「登录」扫码",
                modifier = Modifier.padding(top = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            true -> when {
                tab == 0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(history, key = { it.history.bvid.ifEmpty { it.history.oid.toString() } }) { h ->
                        HistoryRow(h, onClick = { onOpenDetail(h.history.oid) })
                    }
                }

                openFolder == null -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(folders, key = { it.id }) { f ->
                        FolderRow(f, onClick = { openFolder = f })
                    }
                    if (folders.isEmpty()) {
                        item {
                            Text(
                                "暂无收藏文件夹(或接口需登录态)",
                                modifier = Modifier.padding(top = 16.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(resources, key = { it.id }) { r ->
                        ResourceRow(r, onClick = { onOpenDetail(r.id) })
                    }
                    if (resources.isEmpty()) {
                        item {
                            Text(
                                "文件夹为空",
                                modifier = Modifier.padding(top = 16.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(h: HistoryItem, onClick: () -> Unit) {
    ListRow(
        coverUrl = h.cover.takeIf { it.isNotEmpty() }?.let {
            if (it.startsWith("//")) "https:$it" else it
        },
        title = h.title,
        subtitle = buildString {
            if (h.progress > 0) append("进度 ${h.progress}%")
            if (h.videos > 1) {
                if (isNotEmpty()) append(" · ")
                append("${h.videos}P")
            }
            if (h.authorName.isNotEmpty()) {
                if (isNotEmpty()) append(" · ")
                append(h.authorName)
            }
        }.ifEmpty { "点击继续观看" },
        onClick = onClick,
    )
}

@Composable
private fun FolderRow(f: FavFolder, onClick: () -> Unit) {
    ListRow(
        coverUrl = f.cover.takeIf { it.isNotEmpty() }?.let {
            if (it.startsWith("//")) "https:$it" else it
        },
        title = f.name,
        subtitle = "打开文件夹",
        onClick = onClick,
    )
}

@Composable
private fun ResourceRow(r: FavResource, onClick: () -> Unit) {
    ListRow(
        coverUrl = r.cover.takeIf { it.isNotEmpty() }?.let {
            if (it.startsWith("//")) "https:$it" else it
        },
        title = r.title,
        subtitle = r.intro.take(40),
        onClick = onClick,
    )
}

@Composable
private fun ListRow(
    coverUrl: String?,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = coverUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 128.dp, height = 76.dp)
                    .clip(RoundedCornerShape(6.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}