package com.wzw.bilitv.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.wzw.bilitv.data.api.ApiClient
import com.wzw.bilitv.data.api.FollowingCache
import com.wzw.bilitv.data.auth.AuthStore
import com.wzw.bilitv.data.danmaku.DanmakuItem
import com.wzw.bilitv.data.danmaku.DanmakuRepo
import com.wzw.bilitv.data.feed.FeedCache
import com.wzw.bilitv.data.feed.PlayItem
import com.wzw.bilitv.data.player.KeyBus
import com.wzw.bilitv.data.player.PlayerRepo
import com.wzw.bilitv.data.player.Quality
import com.wzw.bilitv.data.settings.SettingsStore
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.DanmakuLayer
import com.wzw.bilitv.ui.components.PlayerSurface
import com.wzw.bilitv.ui.components.glassPanel
import com.wzw.bilitv.ui.components.rememberTvFocus
import io.github.itshedimisawi.vitro.GlassBackdrop
import io.github.itshedimisawi.vitro.glassBackdrop
import io.github.itshedimisawi.vitro.rememberGlassBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 播放页(复刻云视听小电视体验):
 * - 画面默认干净(视频+弹幕), 无常驻按钮
 * - 统一悬浮面板: OK暂停唤出/恢复收起, 菜单键开关注
 * - 面板内容: 信息+关注/点赞/投币/收藏、进度条、清晰度、弹幕/倍速/快进快退、切换视频、分批
 * - 可选(设置): 进度条常驻、显示「N人正在看」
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
    var panelOpen by remember { mutableStateOf(false) }
    var currentQn by remember { mutableStateOf(qn) }
    var danmaku by remember { mutableStateOf<List<DanmakuItem>>(emptyList()) }
    var danmakuOn by remember { mutableStateOf(SettingsStore.danmakuAuto) }
    var curAid by remember { mutableStateOf(aid) }
    var curCid by remember { mutableStateOf(cid) }
    var speed by remember { mutableStateOf(1f) }
    var paused by remember { mutableStateOf(false) }
    var posMs by remember { mutableStateOf(0L) }
    var durMs by remember { mutableStateOf(0L) }

    // 互动状态(关注/点赞/投币/收藏)
    var upMid by remember { mutableStateOf(0L) }
    var upName by remember { mutableStateOf("") }
    var videoTitle by remember { mutableStateOf("") }
    var bvid by remember { mutableStateOf("") }
    var liked by remember { mutableStateOf<Boolean?>(null) } // null=未知(接口限制, 会话内乐观)
    var followed by remember { mutableStateOf<Boolean?>(null) }
    var watchingCount by remember { mutableStateOf<String?>(null) }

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
        panelOpen = false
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

    // 视频信息(标题/UP/bvid) + 关注状态回填 + 「N人正在看」
    LaunchedEffect(curAid, curCid) {
        val v = runCatching { ApiClient.api.view(curAid).data }.getOrNull()
        videoTitle = v?.title?.ifBlank { null }
            ?: playlist.firstOrNull { it.aid == curAid }?.title ?: ""
        upMid = v?.owner?.mid ?: 0L
        upName = v?.owner?.name ?: ""
        bvid = v?.bvid ?: ""
        liked = null
        if (upMid != 0L && AuthStore.csrf().isNotEmpty()) {
            val myMid = runCatching { ApiClient.api.nav().data?.mid }.getOrNull() ?: 0L
            followed = FollowingCache.isFollowing(myMid, upMid)
        } else {
            followed = null
        }
        // 「N人正在看」: 仅设置开且有bvid时拉(拿不到就隐藏)
        watchingCount = if (SettingsStore.showWatching && bvid.isNotEmpty()) {
            val t = runCatching { ApiClient.api.onlineTotal(bvid, curCid).data }.getOrNull()
            if (t != null && t.showSwitch.total && t.total.isNotEmpty()) t.total else null
        } else {
            null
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

    // 面板可见或进度条常驻时轮询进度
    LaunchedEffect(panelOpen, SettingsStore.progressAlways) {
        while (panelOpen || SettingsStore.progressAlways) {
            posMs = player.currentPosition
            durMs = player.duration.coerceAtLeast(0)
            delay(500)
        }
    }

    // OK: 暂停/恢复 + 面板显隐
    LaunchedEffect(KeyBus.okTick) {
        if (KeyBus.okTick > 0) {
            if (player.isPlaying) {
                player.pause()
                panelOpen = true
            } else {
                player.play()
                panelOpen = false
            }
        }
    }

    // 左右: 快退/快进10秒
    LaunchedEffect(KeyBus.seekTick) {
        if (KeyBus.seekTick > 0) {
            val ms = 10_000L * KeyBus.seekDir
            player.seekTo((player.currentPosition + ms).coerceAtLeast(0))
            statusMsg = if (ms > 0) "快进 10 秒" else "快退 10 秒"
        }
    }

    // 菜单键/上下键经 KeyBus转发
    LaunchedEffect(KeyBus.menuTick) {
        if (KeyBus.menuTick > 0) panelOpen = !panelOpen
    }
    LaunchedEffect(KeyBus.zapTick) {
        if (KeyBus.zapTick > 0) zap(KeyBus.zapDir)
    }
    LaunchedEffect(panelOpen) { KeyBus.menuOpen = panelOpen }
    // 仅播放器页活跃时Activity才拦截方向键/OK(其余页面归Compose焦点导航)
    LaunchedEffect(Unit) {
        KeyBus.playerActive = true
    }
    DisposableEffect(Unit) {
        onDispose { KeyBus.playerActive = false }
    }

    BackHandler(enabled = panelOpen) { panelOpen = false }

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
                text = "OK:暂停唤出面板 · 左右:快进快退 · 上下:换视频 · 菜单键:面板",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 48.dp)
                    .background(BiliPalette.Panel, RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // 「N人正在看」(左上角, 设置开且有数据)
        if (SettingsStore.showWatching) {
            watchingCount?.let { wc ->
                Text(
                    text = "${wc}人正在看",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                        .background(BiliPalette.Panel, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        // 常驻细进度条(设置开, 面板打开时隐藏——面板已有完整进度行)
        if (SettingsStore.progressAlways && !panelOpen) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(fmt(posMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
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
                Text(fmt(durMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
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

        // 统一悬浮面板
        if (panelOpen) {
            PlayerPanel(
                glassBackdrop = glassBackdrop,
                title = videoTitle,
                upName = upName,
                paused = paused,
                onTogglePlay = {
                    if (player.isPlaying) {
                        player.pause() // 暂停后面板保持打开
                    } else {
                        player.play()
                        panelOpen = false // 恢复并收起
                    }
                },
                liked = liked,
                followed = followed,
                onLike = {
                    scope.launch {
                        val target = if (liked == true) 0 else 1
                        val resp = runCatching {
                            ApiClient.api.like(curAid, target, AuthStore.csrf())
                        }.getOrNull()
                        liked = if (resp?.code == 0) target == 1 else liked
                        statusMsg = when {
                            resp == null -> "网络错误"
                            resp.code == 0 -> if (target == 1) "点赞成功" else "已取消点赞"
                            resp.code == -101 -> "请先登录"
                            else -> "点赞失败(${resp.code})"
                        }
                    }
                },
                onFollow = {
                    if (upMid == 0L) {
                        statusMsg = "信息未加载"
                    } else {
                        scope.launch {
                            val target = if (followed == true) 2 else 1
                            val resp = runCatching {
                                ApiClient.api.follow(upMid, target, 1, AuthStore.csrf())
                            }.getOrNull()
                            if (resp?.code == 0) {
                                followed = target == 1
                                FollowingCache.invalidate()
                            }
                            statusMsg = when {
                                resp == null -> "网络错误"
                                resp.code == 0 -> if (target == 1) "已关注" else "已取消关注"
                                resp.code == -101 -> "请先登录"
                                else -> "关注失败(${resp.code})"
                            }
                        }
                    }
                },
                onCoin = {
                    scope.launch {
                        val resp = runCatching {
                            ApiClient.api.coin(curAid, 1, 0, AuthStore.csrf())
                        }.getOrNull()
                        statusMsg = when {
                            resp == null -> "网络错误"
                            resp.code == 0 -> "投币成功"
                            resp.code == -101 -> "请先登录"
                            else -> "投币失败(${resp.code})"
                        }
                    }
                },
                onFav = {
                    scope.launch {
                        val nav = runCatching { ApiClient.api.nav().data }.getOrNull()
                        if (nav?.isLogin != true) {
                            statusMsg = "请先登录"
                            return@launch
                        }
                        val folders = runCatching { ApiClient.api.favFolders() }.getOrNull()?.data
                        val folder = folders?.firstOrNull()
                        if (folder == null) {
                            statusMsg = "未找到收藏夹, 请先在手机B站创建"
                            return@launch
                        }
                        val resp = runCatching {
                            ApiClient.api.favAddTv(
                                action = 1,
                                aid = curAid,
                                otype = 1,
                                fid = folder.fid,
                                csrf = AuthStore.csrf(),
                            )
                        }.getOrNull()
                        statusMsg = when (resp?.code) {
                            0 -> "已收藏到「${folder.name}」"
                            // TV档写端点需access_key(TV登录令牌), web扫码登录拿不到
                            -400 -> "TV端收藏写入需TV令牌, 暂可在手机端收藏后在此查看"
                            null -> "网络错误"
                            else -> "收藏失败(${resp.code})"
                        }
                    }
                },
                posMs = posMs,
                durMs = durMs,
                currentQn = currentQn,
                onQn = { newQn ->
                    val pos = player.currentPosition
                    scope.launch {
                        PlayerRepo.load(player, curAid, curCid, newQn) { msg -> errorMsg = msg }
                        player.seekTo(pos)
                        currentQn = newQn
                        statusMsg = "已切换: " +
                            (Quality.options.firstOrNull { it.qn == newQn }?.label ?: "$newQn")
                    }
                },
                danmakuOn = danmakuOn,
                onDanmakuToggle = { danmakuOn = !danmakuOn },
                speed = speed,
                onSpeed = { s ->
                    speed = s
                    player.setPlaybackSpeed(s)
                },
                onSeek = { ms ->
                    player.seekTo((player.currentPosition + ms).coerceAtLeast(0))
                    statusMsg = if (ms > 0) "快进 ${ms / 1000}秒" else "快退 ${-ms / 1000}秒"
                },
                playlist = playlist,
                curIndex = curIndex,
                curCid = curCid,
                onSwitchTo = { index ->
                    val v = playlist.getOrNull(index)
                    panelOpen = false
                    if (v != null && (v.aid != curAid || v.cid != curCid)) {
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
                    panelOpen = false
                    if (c != curCid) {
                        curCid = c
                        errorMsg = null
                        statusMsg = "▶ P${FeedCache.parts.indexOfFirst { it.cid == c } + 1}"
                    }
                },
                onClose = { panelOpen = false },
            )
        }
    }
}

private fun fmt(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}

/**
 * 统一悬浮面板(云视听小电视式): 玻璃只做内容下面的装饰层, chip在玻璃上面才点得动。
 * 行序(上下焦点): 信息+互动 / 进度 / 清晰度 / 弹幕倍速快进快退 / 切换视频 / 分批。
 */
@Composable
private fun PlayerPanel(
    glassBackdrop: GlassBackdrop?,
    title: String,
    upName: String,
    paused: Boolean,
    onTogglePlay: () -> Unit,
    liked: Boolean?,
    followed: Boolean?,
    onLike: () -> Unit,
    onFollow: () -> Unit,
    onCoin: () -> Unit,
    onFav: () -> Unit,
    posMs: Long,
    durMs: Long,
    currentQn: Int,
    onQn: (Int) -> Unit,
    danmakuOn: Boolean,
    onDanmakuToggle: () -> Unit,
    speed: Float,
    onSpeed: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    playlist: List<PlayItem>,
    curIndex: Int,
    curCid: Long,
    onSwitchTo: (Int) -> Unit,
    onSwitchPart: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val firstItemFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstItemFocus.requestFocus() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
        // 玻璃装饰层垫底, 内容盖在上面(玻璃挂可点容器自己身上会整块点不动)。
        // matchParentSize: 玻璃只包内容大小(Box尺寸由Column定), 不用fillMaxSize否则撑到全屏。
        Box(
            modifier = Modifier
                .matchParentSize()
                .glassPanel(glassBackdrop, RoundedCornerShape(16.dp)),
        )
        Column(modifier = Modifier.padding(18.dp)) {
            // 行1: 信息 + 互动(关注/点赞/投币/收藏, 三连拆三)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title.ifBlank { "加载中…" },
                        color = BiliPalette.TextPri,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (upName.isNotEmpty()) {
                        Text(
                            "UP: $upName",
                            color = BiliPalette.TextSec,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                MenuChip(
                    label = if (followed == true) "已关注 ✓" else "关注",
                    selected = followed == true,
                    onClick = onFollow,
                )
                Spacer(Modifier.width(8.dp))
                MenuChip(
                    label = if (liked == true) "已点赞 ✓" else "点赞",
                    selected = liked == true,
                    onClick = onLike,
                )
                Spacer(Modifier.width(8.dp))
                MenuChip(label = "投币", selected = false, onClick = onCoin)
                Spacer(Modifier.width(8.dp))
                MenuChip(label = "收藏", selected = false, onClick = onFav)
            }
            Spacer(Modifier.height(10.dp))

            // 行2: 进度条(播放/暂停 + 时间 + 进度)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MenuChip(
                    label = if (paused) "▶ 继续" else "⏸ 暂停",
                    selected = false,
                    focusFirst = true,
                    firstFocus = firstItemFocus,
                    onClick = onTogglePlay,
                )
                Text(fmt(posMs), color = BiliPalette.TextPri, style = MaterialTheme.typography.bodySmall)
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
                Text(fmt(durMs), color = BiliPalette.TextPri, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(10.dp))

            // 行3: 清晰度
            MenuSectionTitle("清晰度")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Quality.options.forEach { q ->
                    MenuChip(
                        label = q.label + if (q.qn == currentQn) "  ✓" else "",
                        selected = q.qn == currentQn,
                        onClick = { onQn(q.qn) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            // 行4: 弹幕 / 倍速 / 快进快退
            MenuSectionTitle("弹幕 / 倍速 / 快进快退")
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
                MenuChip("快退 10 秒", false, onClick = { onSeek(-10_000) })
                MenuChip("快进 10 秒", false, onClick = { onSeek(10_000) })
            }

            // 行5: 切换视频
            if (playlist.size > 1) {
                Spacer(Modifier.height(10.dp))
                MenuSectionTitle(
                    if (curIndex >= 0) "切换视频 (当前第 ${curIndex + 1}/${playlist.size})"
                    else "切换视频",
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    playlist.forEachIndexed { i, v ->
                        MenuChip(label = v.title, selected = i == curIndex, onClick = { onSwitchTo(i) })
                    }
                }
            }

            // 行6: 分批(多P)
            if (FeedCache.parts.size > 1) {
                Spacer(Modifier.height(10.dp))
                MenuSectionTitle("分批 (${FeedCache.parts.size}P)")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FeedCache.parts.forEachIndexed { i, p ->
                        MenuChip(label = "P${i + 1}", selected = p.cid == curCid, onClick = { onSwitchPart(p.cid) })
                    }
                }
            }
        }
        }
    }
}

/** 面板chip: 焦点环 + 选中高亮 */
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