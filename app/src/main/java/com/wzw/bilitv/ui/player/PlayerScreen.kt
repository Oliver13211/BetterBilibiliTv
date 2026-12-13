package com.wzw.bilitv.ui.player

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.focus.focusRequester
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
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.danmaku.DanmakuItem
import com.wzw.bilitv.data.danmaku.DanmakuRepo
import com.wzw.bilitv.data.feed.FeedCache
import com.wzw.bilitv.data.feed.PlayItem
import com.wzw.bilitv.data.player.KeyBus
import com.wzw.bilitv.data.player.PlayerRepo
import com.wzw.bilitv.data.player.Quality
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.DanmakuLayer
import com.wzw.bilitv.ui.components.PlayerSurface
import com.wzw.bilitv.ui.components.glassPanel
import io.github.itshedimisawi.vitro.GlassBackdrop
import io.github.itshedimisawi.vitro.glassBackdrop
import io.github.itshedimisawi.vitro.rememberGlassBackdrop
import com.wzw.bilitv.ui.components.rememberTvFocus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 播放页(复刻云视听小电视体验):
 * - 画面默认干净(视频+弹幕), 无常驻按钮
 * - OK: 暂停/恢复; 暂停时显示底部半透明控制条(进度+时间), 恢复自动隐藏
 * - 左/右: 快退/快进10秒; 上/下: 快速切换视频; 菜单键: 半透明设置面板
 * 按键经 KeyBus(Activity级拦截)转发 —— PlayerView持焦点时Compose收不到键。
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
    var danmakuOn by remember { mutableStateOf(com.wzw.bilitv.data.settings.SettingsStore.danmakuAuto) }
    var curAid by remember { mutableStateOf(aid) }
    var curCid by remember { mutableStateOf(cid) }
    var controlsVisible by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }
    var paused by remember { mutableStateOf(false) }
    var posMs by remember { mutableStateOf(0L) }
    var durMs by remember { mutableStateOf(0L) }

    // 快速切换视频: 上下文化播放列表(从哪个页面进来就是哪个页面的列表)
    val playlist = FeedCache.playlist
    val curIndex = playlist.indexOfFirst { it.aid == curAid && it.cid == curCid }
        .takeIf { it >= 0 }
        ?: playlist.indexOfFirst { it.aid == curAid }
    val canZap = playlist.size > 1 && curIndex >= 0

    // 有些列表(如UP视频)只有aid没有cid: 播之前查一次
    suspend fun resolveCid(aid: Long): Long =
        runCatching { ApiClient.api.view(aid).data?.pages?.firstOrNull()?.cid }
            .getOrNull() ?: 0L

    fun zap(delta: Int) {
        if (!canZap) return
        val next = (curIndex + delta).coerceIn(0, playlist.lastIndex)
        if (next == curIndex) return
        val v = playlist[next]
        scope.launch {
            val c = if (v.cid != 0L) v.cid else resolveCid(v.aid)
            if (c == 0L) return@launch
            curAid = v.aid
            curCid = c
            errorMsg = null
            statusMsg = "▶ ${v.title}"
        }
    }

    // 弹幕拉取(按cid)
    LaunchedEffect(curCid) {
        danmaku = DanmakuRepo.fetch(curCid)
    }

    // 起播/切视频: 加载流 + 历史进度续播
    LaunchedEffect(curAid, curCid) {
        controlsVisible = false
        var progress = 0
        val job = launch {
            progress = runCatching {
                ApiClient.api.history(20).data?.list
                    ?.firstOrNull { it.history.oid == curAid }?.progress
            }.getOrNull() ?: 0
        }
        PlayerRepo.load(player, curAid, curCid, currentQn) { msg -> errorMsg = msg }
        job.join()
        if (progress in 1..99) {
            val dur = player.duration
            if (dur > 0) player.seekTo(dur * progress / 100)
        }
    }

    // 播放状态同步
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                paused = !isPlaying
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l) }
    }

    // 控制条可见时轮询进度
    LaunchedEffect(controlsVisible) {
        while (controlsVisible) {
            posMs = player.currentPosition
            durMs = player.duration.coerceAtLeast(0)
            delay(500)
        }
    }

    // OK: 暂停/恢复 + 控制条显隐
    LaunchedEffect(KeyBus.okTick) {
        if (KeyBus.okTick > 0) {
            if (player.isPlaying) {
                player.pause()
                controlsVisible = true
            } else {
                player.play()
                controlsVisible = false
            }
        }
    }

    // 左右: 快退/快进10秒
    LaunchedEffect(KeyBus.seekTick) {
        if (KeyBus.seekTick > 0) {
            val ms = 10_000L * KeyBus.seekDir
            player.seekTo((player.currentPosition + ms).coerceAtLeast(0))
            statusMsg = if (ms > 0) "快进 10 秒" else "快退 10 秒"
            controlsVisible = true
        }
    }

    // 控制条3.5秒自动隐藏(播放中)
    LaunchedEffect(controlsVisible, paused) {
        if (controlsVisible && !paused) {
            delay(3_500)
            controlsVisible = false
        }
    }

    // 菜单键/上下键经 KeyBus转发
    LaunchedEffect(KeyBus.menuTick) {
        if (KeyBus.menuTick > 0) menuOpen = !menuOpen
    }
    LaunchedEffect(KeyBus.zapTick) {
        if (KeyBus.zapTick > 0) zap(KeyBus.zapDir)
    }
    LaunchedEffect(menuOpen) { KeyBus.menuOpen = menuOpen }
    // 仅播放器页活跃时Activity才拦截方向键/OK(其余页面归Compose焦点导航)
    LaunchedEffect(Unit) {
        KeyBus.playerActive = true
    }
    DisposableEffect(Unit) {
        onDispose { KeyBus.playerActive = false }
    }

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

    val glassBackdrop = rememberGlassBackdrop()
    Box(modifier = Modifier.fillMaxSize().glassBackdrop(glassBackdrop)) {
        PlayerSurface(player, Modifier.fillMaxSize())

        // 弹幕层(盖在视频上, UI控件之下)
        DanmakuLayer(
            player = player,
            danmaku = danmaku,
            enabled = danmakuOn,
            modifier = Modifier.fillMaxSize(),
        )

        // 起播按键提示(3.5秒后消失)
        var hintVisible by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(3_500)
            hintVisible = false
        }
        if (hintVisible) {
            Text(
                text = "OK:暂停 · 左右:快进快退 · 上下:换视频 · 菜单键:设置",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 48.dp)
                    .background(BiliPalette.Panel, RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // 底部半透明控制条(暂停/快进快退时显示)
        if (controlsVisible) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Color.Black.copy(alpha = 0.62f),
                    )
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (paused) "▶" else "⏸",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(fmt(posMs), color = Color.White, style = MaterialTheme.typography.bodySmall)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(2.dp)),
                    ) {
                        val frac = if (durMs > 0) (posMs.toFloat() / durMs).coerceIn(0f, 1f) else 0f
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .fillMaxHeight()
                                .background(BiliPalette.Accent, RoundedCornerShape(2.dp)),
                        )
                    }
                    Text(fmt(durMs), color = Color.White, style = MaterialTheme.typography.bodySmall)
                }
            }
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
                    .background(BiliPalette.Panel, RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // 错误提示
        errorMsg?.let { msg ->
            Text(
                text = msg,
                color = BiliPalette.Error,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(BiliPalette.Panel, RoundedCornerShape(8.dp))
                    .padding(16.dp),
            )
        }

        // 半透明设置菜单(原版样式: 右侧面板, 视频保持可见)
        if (menuOpen) {
            PlayerMenu(
                glassBackdrop = glassBackdrop,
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
                speed = speed,
                onSpeed = { s ->
                    speed = s
                    player.setPlaybackSpeed(s)
                },
                playlist = playlist,
                curIndex = curIndex,
                curCid = curCid,
                onSwitchTo = { index ->
                    val v = playlist.getOrNull(index) ?: return@PlayerMenu
                    menuOpen = false
                    if (v.aid != curAid || v.cid != curCid) {
                        scope.launch {
                            val c = if (v.cid != 0L) v.cid else resolveCid(v.aid)
                            if (c == 0L) return@launch
                            curAid = v.aid
                            curCid = c
                            errorMsg = null
                            statusMsg = "▶ ${v.title}"
                        }
                    }
                },
                onSwitchPart = { c ->
                    menuOpen = false
                    if (c != curCid) {
                        curCid = c
                        errorMsg = null
                        statusMsg = "▶ P${FeedCache.parts.indexOfFirst { it.cid == c } + 1}"
                    }
                },
                onClose = { menuOpen = false },
            )
        }
    }
}

private fun fmt(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}

/** 原版风格半透明菜单: 右侧面板, 无全屏遮罩, 视频继续可见。 */
@Composable
private fun PlayerMenu(
    currentQn: Int,
    onQn: (Int) -> Unit,
    onSeek: (Long) -> Unit,
    danmakuOn: Boolean,
    onDanmakuToggle: () -> Unit,
    speed: Float,
    onSpeed: (Float) -> Unit,
    playlist: List<PlayItem>,
    curIndex: Int,
    curCid: Long,
    onSwitchTo: (Int) -> Unit,
    onSwitchPart: (Long) -> Unit,
    onClose: () -> Unit,
    glassBackdrop: GlassBackdrop?,
) {
    val firstItemFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstItemFocus.requestFocus() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 底部菜单(云视听小电视式: 功能条在屏幕下方, 不挡画面)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            // 玻璃装饰层垫底, chip在玻璃上面才点得动
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .glassPanel(glassBackdrop, RoundedCornerShape(16.dp)),
            )
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "播放设置",
                        color = BiliPalette.TextPri,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.weight(1f))
                    MenuChip(label = "关闭", selected = false, onClick = onClose)
                }
                Spacer(Modifier.height(8.dp))

                MenuSectionTitle("清晰度")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Quality.options.forEachIndexed { i, q ->
                        MenuChip(
                            label = q.label + if (q.qn == currentQn) "  ✓" else "",
                            selected = q.qn == currentQn,
                            focusFirst = i == 0,
                            firstFocus = firstItemFocus,
                            onClick = { onQn(q.qn) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                MenuSectionTitle("弹幕 / 倍速")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MenuChip(
                        label = if (danmakuOn) "弹幕: 开" else "弹幕: 关",
                        selected = false,
                        onClick = onDanmakuToggle,
                    )
                    listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                        MenuChip(
                            label = if (s == 1f) "1.0x (正常)" else "${s}x",
                            selected = speed == s,
                            onClick = { onSpeed(s) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                MenuSectionTitle("播放控制")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MenuChip("快退 10 秒", false, onClick = { onSeek(-10_000) })
                    MenuChip("快进 10 秒", false, onClick = { onSeek(10_000) })
                    MenuChip("快退 1 分钟", false, onClick = { onSeek(-60_000) })
                    MenuChip("快进 1 分钟", false, onClick = { onSeek(60_000) })
                }

                if (playlist.size > 1) {
                    Spacer(Modifier.height(8.dp))
                    MenuSectionTitle(
                        if (curIndex >= 0) "切换视频 (当前第 ${curIndex + 1}/${playlist.size})"
                        else "切换视频",
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        playlist.forEachIndexed { i, v ->
                            MenuChip(
                                label = v.title,
                                selected = i == curIndex,
                                onClick = { onSwitchTo(i) },
                            )
                        }
                    }
                }

                // 单视频的分批(多P): 单独一行, 不和切换列表混
                if (FeedCache.parts.size > 1) {
                    Spacer(Modifier.height(8.dp))
                    MenuSectionTitle("分批 (${FeedCache.parts.size}P)")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FeedCache.parts.forEachIndexed { i, p ->
                            MenuChip(
                                label = "P${i + 1}",
                                selected = p.cid == curCid,
                                onClick = { onSwitchPart(p.cid) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 底部菜单chip: 焦点环 + 选中高亮 */
@Composable
private fun MenuChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusFirst: Boolean = false,
    firstFocus: FocusRequester? = null,
) {
    val focus = rememberTvFocus()
    Surface(
        onClick = onClick,
        modifier = Modifier
            .then(focus.modifier)
            .then(
                if (focusFirst && firstFocus != null) {
                    Modifier.focusRequester(firstFocus)
                } else {
                    Modifier
                },
            ),
        border = focus.border,
        color = if (selected) BiliPalette.Accent else BiliPalette.SurfaceHi,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            color = if (selected) Color.White else BiliPalette.TextPri,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
        )
    }
}

@Composable
private fun MenuSectionTitle(text: String) {
    Text(
        text = text,
        color = BiliPalette.TextSec,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
    )
}

@Composable
private fun MenuRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusFirst: Boolean = false,
    firstFocus: FocusRequester? = null,
) {
    val focus = rememberTvFocus()
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .then(focus.modifier)
            .then(if (focusFirst && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier),
        border = focus.border,
        color = if (selected) BiliPalette.AccentDim else BiliPalette.SurfaceHi,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            color = if (selected) Color.White else BiliPalette.TextPri,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
