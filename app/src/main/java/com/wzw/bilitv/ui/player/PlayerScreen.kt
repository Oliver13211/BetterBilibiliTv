package com.wzw.bilitv.ui.player

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.wzw.bilitv.data.api.VideoCard
import com.wzw.bilitv.data.danmaku.DanmakuItem
import com.wzw.bilitv.data.danmaku.DanmakuRepo
import com.wzw.bilitv.data.feed.FeedCache
import com.wzw.bilitv.data.player.KeyBus
import com.wzw.bilitv.data.player.PlayerRepo
import com.wzw.bilitv.data.player.Quality
import com.wzw.bilitv.ui.components.DanmakuLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 播放页(云视听小电视风格):
 * - 视频画面上无常驻按钮; 菜单键(KEYCODE_MENU)呼出右侧半透明设置面板
 * - 清晰度切换(保留进度) / 弹幕开关 / 快进快退
 * - 快速切换视频: 播放中按 上/下 键直接切到播放列表(首页feed)上一个/下一个
 * 无菜单键的遥控器: 面板亦可由菜单键以外的BACK关闭, 起播时有按键提示。
 */
@Composable
fun PlayerScreen(
    aid: Long,
    cid: Long,
    qn: Int,
    onBack: () -> Unit,
) {
    val player = remember { PlayerRepo.createPlayer() }
    val scope = rememberCoroutineScope()
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var currentQn by remember { mutableStateOf(qn) }
    var danmaku by remember { mutableStateOf<List<DanmakuItem>>(emptyList()) }
    var danmakuOn by remember { mutableStateOf(true) }
    var curAid by remember { mutableStateOf(aid) }
    var curCid by remember { mutableStateOf(cid) }

    // 快速切换视频: 播放列表(首页feed) + 当前索引
    val playlist = FeedCache.videos
    val curIndex = playlist.indexOfFirst { it.aid == curAid }
    val canZap = playlist.size > 1 && curIndex >= 0

    fun zap(delta: Int) {
        if (!canZap) return
        val next = (curIndex + delta).coerceIn(0, playlist.lastIndex)
        if (next == curIndex) return
        val v = playlist[next]
        if (v.cid == 0L) return
        curAid = v.aid
        curCid = v.cid
        errorMsg = null
        statusMsg = "▶ ${v.title}"
    }

    // 弹幕拉取(按cid)
    LaunchedEffect(curCid) {
        danmaku = DanmakuRepo.fetch(curCid)
    }

    // 起播/切视频: 加载流
    LaunchedEffect(curAid, curCid) {
        PlayerRepo.load(player, curAid, curCid, currentQn) { msg -> errorMsg = msg }
    }

    // 菜单键/上下键经 KeyBus(Activity级拦截)转发
    LaunchedEffect(KeyBus.menuTick) {
        if (KeyBus.menuTick > 0) menuOpen = !menuOpen
    }
    LaunchedEffect(KeyBus.zapTick) {
        if (KeyBus.zapTick > 0) zap(KeyBus.zapDir)
    }
    LaunchedEffect(menuOpen) { KeyBus.menuOpen = menuOpen }

    BackHandler(enabled = menuOpen) { menuOpen = false }

    LaunchedEffect(statusMsg) {
        if (statusMsg != null) {
            delay(2_500)
            statusMsg = null
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                android.util.Log.e(
                    "BiliTV-PLAY",
                    "PlayerError: ${error.errorCodeName} code=${error.errorCode} ${error.message}",
                    error,
                )
                errorMsg = "播放出错: ${error.errorCodeName}"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize(),
        )

        // 弹幕层(盖在视频上, UI控件之下)
        DanmakuLayer(
            player = player,
            danmaku = danmaku,
            enabled = danmakuOn,
            modifier = Modifier.fillMaxSize(),
        )

        // 起播按键提示(3秒后消失, 画面上无常驻按钮)
        var hintVisible by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(3_500)
            hintVisible = false
        }
        if (hintVisible) {
            val hintText = if (canZap) "菜单键: 设置 · 上/下键: 切换视频" else "菜单键: 设置"
            Text(
                text = hintText,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 48.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // 瞬时状态提示
        statusMsg?.let { msg ->
            Text(
                text = msg,
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 32.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // 错误提示
        errorMsg?.let { msg ->
            Text(
                text = msg,
                color = Color(0xFFFF8A8A),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                    .padding(16.dp),
            )
        }

        // 半透明设置菜单(原版样式: 右侧面板, 视频保持可见)
        if (menuOpen) {
            PlayerMenu(
                currentQn = currentQn,
                onQn = { newQn ->
                    menuOpen = false
                    val pos = player.currentPosition
                    scope.launch {
                        PlayerRepo.load(player, curAid, curCid, newQn) { msg -> errorMsg = msg }
                        player.seekTo(pos)
                        currentQn = newQn
                        statusMsg = "已切换: " +
                            (Quality.options.firstOrNull { it.qn == newQn }?.label ?: "$newQn")
                    }
                },
                onSeek = { ms ->
                    player.seekTo((player.currentPosition + ms).coerceAtLeast(0))
                    statusMsg = if (ms > 0) "快进 ${ms / 1000}秒" else "快退 ${-ms / 1000}秒"
                },
                danmakuOn = danmakuOn,
                onDanmakuToggle = { danmakuOn = !danmakuOn },
                playlist = playlist,
                curIndex = curIndex,
                onSwitchTo = { index ->
                    val v = playlist.getOrNull(index) ?: return@PlayerMenu
                    menuOpen = false
                    if (v.cid != 0L && v.aid != curAid) {
                        curAid = v.aid
                        curCid = v.cid
                        errorMsg = null
                        statusMsg = "▶ ${v.title}"
                    }
                },
                onClose = { menuOpen = false },
            )
        }
    }
}

/** 原版风格半透明菜单: 右侧面板, 无全屏遮罩, 视频继续可见。 */
@Composable
private fun PlayerMenu(
    currentQn: Int,
    onQn: (Int) -> Unit,
    onSeek: (Long) -> Unit,
    danmakuOn: Boolean,
    onDanmakuToggle: () -> Unit,
    playlist: List<VideoCard>,
    curIndex: Int,
    onSwitchTo: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val firstItemFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstItemFocus.requestFocus() }
    }

    val panelBg = Color(0xD9101418) // 半透明深色(视频隐约可见)
    val rowBg = Color.White.copy(alpha = 0.08f)
    val rowBgSelected = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)

    Box(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(400.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            color = panelBg,
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "播放设置",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))

                // ---- 清晰度 ----
                MenuSectionTitle("清晰度")
                Quality.options.forEachIndexed { i, q ->
                    val selected = q.qn == currentQn
                    MenuRow(
                        label = q.label + if (selected) "  ✓" else "",
                        selected = selected,
                        bg = if (selected) rowBgSelected else rowBg,
                        focusFirst = i == 0,
                        firstFocus = firstItemFocus,
                        onClick = { onQn(q.qn) },
                    )
                }
                Spacer(Modifier.height(6.dp))

                // ---- 弹幕 ----
                MenuSectionTitle("弹幕")
                MenuRow(
                    label = if (danmakuOn) "弹幕: 开" else "弹幕: 关",
                    selected = false,
                    bg = rowBg,
                    onClick = onDanmakuToggle,
                )
                Spacer(Modifier.height(6.dp))

                // ---- 快进快退 ----
                MenuSectionTitle("播放控制")
                MenuRow(label = "快退 10 秒", selected = false, bg = rowBg, onClick = { onSeek(-10_000) })
                MenuRow(label = "快进 10 秒", selected = false, bg = rowBg, onClick = { onSeek(10_000) })
                MenuRow(label = "快退 1 分钟", selected = false, bg = rowBg, onClick = { onSeek(-60_000) })
                MenuRow(label = "快进 1 分钟", selected = false, bg = rowBg, onClick = { onSeek(60_000) })
                Spacer(Modifier.height(6.dp))

                // ---- 快速切换视频 ----
                if (playlist.size > 1) {
                    MenuSectionTitle(
                        if (curIndex >= 0) "切换视频 (当前第 ${curIndex + 1}/${playlist.size})"
                        else "切换视频",
                    )
                    playlist.forEachIndexed { i, v ->
                        val selected = i == curIndex
                        MenuRow(
                            label = v.title,
                            selected = selected,
                            bg = if (selected) rowBgSelected else rowBg,
                            onClick = { onSwitchTo(i) },
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }

                MenuRow(label = "关闭", selected = false, bg = rowBg, onClick = onClose)
            }
        }
    }
}

@Composable
private fun MenuSectionTitle(text: String) {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.55f),
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
    )
}

@Composable
private fun MenuRow(
    label: String,
    selected: Boolean,
    bg: Color,
    onClick: () -> Unit,
    focusFirst: Boolean = false,
    firstFocus: FocusRequester? = null,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusFirst && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier),
        color = bg,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            color = if (selected) Color.White else Color.White.copy(alpha = 0.88f),
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
