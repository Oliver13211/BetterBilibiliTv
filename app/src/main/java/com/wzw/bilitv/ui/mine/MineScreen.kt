package com.wzw.bilitv.ui.mine

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import com.wzw.bilitv.ui.components.tvFocus

/**
 * 个人中心(平铺式): 头像/昵称/会员标 + 观看历史 + 我的收藏 一屏直出,
 * 不藏二级tab; 收藏夹点开为内容列表(下钻)。
 */
@Composable
fun MineScreen(
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
) {
    var navInfo by remember { mutableStateOf<NavData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var history by remember { mutableStateOf<List<HistoryItem>>(emptyList()) }
    var folders by remember { mutableStateOf<List<FavFolder>>(emptyList()) }
    var openFolder by remember { mutableStateOf<FavFolder?>(null) }
    var resources by remember { mutableStateOf<List<FavResource>>(emptyList()) }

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

    // 实测: resource/list 的 media_id 要用文件夹的 fid(不是id), 两接口间id/fid互换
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconButton(onClick = {
                if (openFolder != null) openFolder = null else onBack()
            }) {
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
                // 头像 + 昵称 + 会员标
                AsyncImage(
                    model = BiliUrls.img(navInfo?.face),
                    contentDescription = navInfo?.uname,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape),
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
            if (openFolder == null) {
                SectionTitle("观看历史")
                history.forEach { h ->
                    ListRow(
                        coverUrl = BiliUrls.img(h.cover),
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
                        onClick = { onOpenDetail(h.history.oid) },
                    )
                }
                if (history.isEmpty()) EmptyHint("暂无观看历史")

                SectionTitle("我的收藏")
                folders.forEach { f ->
                    ListRow(
                        coverUrl = BiliUrls.img(f.cover),
                        title = f.name,
                        subtitle = "打开文件夹",
                        onClick = { openFolder = f },
                    )
                }
                if (folders.isEmpty()) EmptyHint("暂无收藏文件夹")
            } else {
                SectionTitle("收藏: ${openFolder?.name}")
                resources.forEach { r ->
                    ListRow(
                        coverUrl = BiliUrls.img(r.cover),
                        title = r.title,
                        subtitle = r.intro.take(40),
                        onClick = { onOpenDetail(r.id) },
                    )
                }
                if (resources.isEmpty()) EmptyHint("文件夹为空")
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium,
        color = BiliPalette.TextPri,
    )
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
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
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .tvFocus(),
        color = BiliPalette.Surface,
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
