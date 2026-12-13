package com.wzw.bilitv.ui.home

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.api.BiliUrls
import com.wzw.bilitv.data.api.NavData
import com.wzw.bilitv.data.api.VideoCard
import com.wzw.bilitv.data.feed.FeedCache
import com.wzw.bilitv.data.feed.PlayItem
import com.wzw.bilitv.data.player.PlayerRepo
import com.wzw.bilitv.data.settings.SettingsStore
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.coverModel
import com.wzw.bilitv.ui.components.glassPanel
import com.wzw.bilitv.ui.components.BiliLogo
import com.wzw.bilitv.ui.components.CoverImage
import com.wzw.bilitv.ui.components.PlayerSurface
import com.wzw.bilitv.ui.components.rememberTvFocus
import kotlinx.coroutines.launch
import io.github.itshedimisawi.vitro.glassBackdrop
import io.github.itshedimisawi.vitro.rememberGlassBackdrop

/**
 * 首页(云视听小电视式): 视频全屏播放选中项, 左半栏半透明列表浮层;
 * 闲置5秒列表退去→视频全屏; 任意按键列表回来。
 * 推荐流60秒自动刷新(保持选中aid)。
 */
@Composable
fun HomeScreen(
    onSearch: () -> Unit,
    onLogin: () -> Unit,
    onMine: () -> Unit,
    onPlay: (aid: Long, cid: Long) -> Unit,
    onOpenPgc: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var navInfo by remember { mutableStateOf<NavData?>(null) }
    var videos by remember { mutableStateOf<List<VideoCard>>(emptyList()) }
    var feedFailed by remember { mutableStateOf(false) }
    var selectedIndex by remember { mutableStateOf(0) }
    var channel by remember { mutableStateOf<Int?>(null) }
    var listVisible by remember { mutableStateOf(true) }
    var previewLoading by remember { mutableStateOf(false) }
    var idleKey by remember { mutableStateOf(0) }

    val speed = SettingsStore.speedMode
    val previewPlayer = remember { PlayerRepo.createPlayer() }
    val glassBackdrop = rememberGlassBackdrop()
    val scope = rememberCoroutineScope()

    var feedPn by remember { mutableStateOf(1) }
    var feedLoadingMore by remember { mutableStateOf(false) }

    suspend fun loadFeed(append: Boolean = false) {
        val pn = if (append) feedPn + 1 else 1
        val list = runCatching {
            ApiClient.api.popular(if (speed) 12 else 24, pn).data?.list
        }.getOrNull()
        if (list != null) {
            val keepAid = videos.getOrNull(selectedIndex)?.aid
            videos = if (append) {
                videos + list.filter { nv -> videos.none { it.aid == nv.aid } }
            } else {
                list
            }
            feedPn = pn
            feedFailed = false
            if (!append) {
                val idx = videos.indexOfFirst { it.aid == keepAid }
                if (idx >= 0) selectedIndex = idx
            }
            FeedCache.videos = videos
            // 切换列表上下文化: 推荐页 = 无尽加载的推荐流
            FeedCache.playlist = videos.map {
                PlayItem(it.aid, it.cid, it.title, "${it.owner.name} · ${it.tname}")
            }
            FeedCache.playlistLabel = "推荐"
        } else if (!append) {
            feedFailed = true
        }
    }

    suspend fun loadMore() {
        if (feedLoadingMore) return
        feedLoadingMore = true
        loadFeed(append = true)
        feedLoadingMore = false
    }

    LaunchedEffect(Unit) {
        navInfo = runCatching { ApiClient.api.nav().data }.getOrNull()
        loadFeed()
    }

    // 60秒自动刷新推荐
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            if (channel == null && !speed && feedPn == 1) loadFeed()
        }
    }

    // 选中变化 -> 全屏预览(低清快速起播); 极速档不预览
    LaunchedEffect(selectedIndex, videos.size) {
        if (speed) return@LaunchedEffect
        val v = videos.getOrNull(selectedIndex) ?: return@LaunchedEffect
        if (v.cid == 0L) return@LaunchedEffect
        previewLoading = true
        // 1秒悬停防抖: 连按方向键时旧协程被取消, 停手1秒才起播, 不卡爆电视
        kotlinx.coroutines.delay(1_000)
        PlayerRepo.load(previewPlayer, v.aid, v.cid, 64) { }
        previewLoading = false
    }

    // 切分区频道: 停推荐预览(别在后台出声); 回推荐: 恢复
    LaunchedEffect(channel) {
        if (channel != null) previewPlayer.pause() else previewPlayer.play()
    }

    // 任意按键唤回列表(Activity级兜底, PlayerView抢焦点时Compose收不到)
    LaunchedEffect(com.wzw.bilitv.data.player.KeyBus.homeKeyTick) {
        if (com.wzw.bilitv.data.player.KeyBus.homeKeyTick > 0) {
            listVisible = true
            idleKey++
        }
    }

    // 无尽加载: 列表滚到底部附近就追加下一页推荐
    val listState = rememberLazyListState()
    val nearEnd by derivedStateOf {
        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        videos.isNotEmpty() && last >= videos.size - 4
    }
    LaunchedEffect(nearEnd) {
        if (nearEnd) loadMore()
    }

    // 闲置5秒列表退去
    LaunchedEffect(idleKey, listVisible) {
        if (listVisible) {
            kotlinx.coroutines.delay(5_000)
            listVisible = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            previewPlayer.pause()
            previewPlayer.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .glassBackdrop(glassBackdrop)
            .pointerInput(Unit) {
                detectTapGestures {
                    listVisible = true
                    idleKey++
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    listVisible = true
                    idleKey++
                }
                false
            },
    ) {
        // 全屏视频(极速档隐藏, 改显详情)
        if (!speed) PlayerSurface(previewPlayer, Modifier.fillMaxSize())

        // 极速档: 右侧详情面板(代替预览)
        if (speed) {
            videos.getOrNull(selectedIndex)?.let { v ->
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxWidth(0.5f)
                        .fillMaxHeight()
                        .padding(end = 24.dp, top = 120.dp, bottom = 24.dp)
                        .glassPanel(glassBackdrop, RoundedCornerShape(12.dp))
                        .padding(20.dp),
                ) {
                    Text(
                        v.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = BiliPalette.TextPri,
                        maxLines = 3,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${v.owner.name} · ${v.tname}",
                        style = MaterialTheme.typography.bodySmall,
                        color = BiliPalette.TextSec,
                    )
                    Text(
                        "${v.stat.view}次播放",
                        style = MaterialTheme.typography.bodySmall,
                        color = BiliPalette.TextSec,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "极速档: 详情模式 · 设置可切回普通档",
                        style = MaterialTheme.typography.bodySmall,
                        color = BiliPalette.TextSec,
                    )
                }
            }
        }

        if (previewLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp),
            )
        }

        // 列表退去时: 透明捕获层(触摸唤回列表; z序在顶栏之下, 顶栏保持可点)
        if (!listVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures {
                            listVisible = true
                            idleKey++
                        }
                    },
            )
        }

        // 顶栏(半透明渐变底)
        Box(modifier = Modifier.align(Alignment.TopStart).fillMaxWidth()) {
            // 玻璃做装饰层垫在内容下面: vitro玻璃节点会抢tap,
            // 挂在可点容器上整块点不动(踩过坑)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (channel != null) Modifier.background(BiliPalette.Bg)
                        else Modifier.glassPanel(glassBackdrop, RoundedCornerShape(0.dp)),
                    ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BiliLogo(Modifier.size(34.dp))
                Text(
                    text = "哔哩TV",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BiliPalette.Accent,
                )
            }
            Box(modifier = Modifier.weight(1f))
            val info = navInfo
            if (info?.isLogin == true) {
                // 头像 + B站小电视图标(大会员), 不再堆文字
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AsyncImage(
                        model = BiliUrls.img(info.face),
                        contentDescription = info.uname,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape),
                    )
                    if (info.vipStatus > 0) {
                        Icon(
                            Icons.Filled.LiveTv,
                            contentDescription = "大会员",
                            tint = BiliPalette.Accent,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            } else {
                OutlinedButton(onClick = onLogin) { Text("登录") }
            }
            OutlinedButton(onClick = onMine) { Text("我的") }
            IconButton(onClick = onOpenSettings) { Text("⚙") }
            IconButton(onClick = { scope.launch { loadFeed() } }) {
                Icon(Icons.Filled.Refresh, contentDescription = "刷新推荐")
            }
                IconButton(onClick = onSearch) {
                    Icon(Icons.Filled.Search, contentDescription = "搜索")
                }
            }
        }

        AnimatedVisibility(
            visible = listVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (channel != null) Modifier.background(Color(0xFF0B0E11))
                        else Modifier,
                    ),
            ) {
                // 频道tab
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, top = 64.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ChannelTabs(selected = channel, onSelect = { channel = it })
                }

                if (channel == null) {
                    // 左半栏半透明列表
                    Box(
                        modifier = Modifier
                            .width(430.dp)
                            .fillMaxHeight()
                            .padding(start = 16.dp, top = 8.dp, bottom = 16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .glassPanel(glassBackdrop, RoundedCornerShape(12.dp)),
                        )
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (feedFailed) {
                                item { Text("推荐加载失败, 请用搜索", color = BiliPalette.Error) }
                            }
                            itemsIndexed(videos, key = { _, v -> v.aid }) { index, v ->
                                VideoRow(
                                    video = v,
                                    selected = index == selectedIndex,
                                    onFocusChanged = { focused ->
                                        if (focused) selectedIndex = index
                                    },
                                    onClick = { if (v.cid != 0L) onPlay(v.aid, v.cid) },
                                )
                            }
                        }
                    }
                } else {
                    // 分区: 全屏海报网格(带半透明底)
                    // 分区实底黑: 推荐视频不穿过来顶掉黑底(串屏投诉根因之一)
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 8.dp),
                        color = BiliPalette.Bg,
                    ) {
                        ZoneGrid(category = channel!!, onOpenPgc = onOpenPgc)
                    }
                }
            }
        }

        if (!listVisible && channel == null) {
            videos.getOrNull(selectedIndex)?.let { v ->
                Text(
                    text = v.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(24.dp)
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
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
    val focus = rememberTvFocus()
    // 标准档动效: 选中底色过渡 + 微放大; 极速档保持静态(省功耗)
    val anim = !SettingsStore.speedMode
    val rowBg by animateColorAsState(
        if (selected) BiliPalette.AccentDim else Color.Transparent,
        label = "rowBg",
    )
    val rowScale by animateFloatAsState(
        if (selected && anim) 1.03f else 1f,
        label = "rowScale",
    )
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
            }
            .then(focus.modifier)
            .onFocusChanged { onFocusChanged(it.isFocused) },
        border = focus.border,
        color = rowBg,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CoverImage(
                video.pic,
                video.title,
                Modifier.size(width = 116.dp, height = 68.dp),
                RoundedCornerShape(6.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BiliPalette.TextPri,
                )
                Text(
                    text = "${video.owner.name} · ${video.tname}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = BiliPalette.TextSec,
                )
            }
        }
    }
}
