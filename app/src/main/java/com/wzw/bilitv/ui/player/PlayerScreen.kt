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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.wzw.bilitv.data.danmaku.DanmakuItem
import com.wzw.bilitv.data.danmaku.DanmakuRepo
import com.wzw.bilitv.data.player.PlayerRepo
import com.wzw.bilitv.data.player.Quality
import com.wzw.bilitv.ui.components.DanmakuLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 播放页: Media3 + 菜单键(KEYCODE_MENU)呼出设置菜单:
 * 清晰度切换(重载流并保留进度) / 快进快退。
 * 无菜单键的遥控器可用右上角"菜单"按钮。
 */
@Composable
fun PlayerScreen(
    aid: Long,
    cid: Long,
    qn: Int,
    onBack: () -> Unit,
) {
    val player = remember(aid, cid) {
        PlayerRepo.createPlayer()
    }
    val scope = rememberCoroutineScope()
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var currentQn by remember { mutableStateOf(qn) }
    var danmaku by remember { mutableStateOf<List<DanmakuItem>>(emptyList()) }
    var danmakuOn by remember { mutableStateOf(true) }

    // 弹幕拉取(按cid)
    LaunchedEffect(cid) {
        danmaku = DanmakuRepo.fetch(cid)
    }

    BackHandler(enabled = menuOpen) { menuOpen = false }

    LaunchedEffect(statusMsg) {
        if (statusMsg != null) {
            delay(2_000)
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
        scope.launch {
            PlayerRepo.load(player, aid, cid, qn) { msg -> errorMsg = msg }
        }
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Menu && event.type == KeyEventType.KeyDown) {
                    menuOpen = !menuOpen
                    true
                } else {
                    false
                }
            },
    ) {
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

        // 顶栏: 返回 + 菜单按钮
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            OutlinedButton(onClick = { menuOpen = true }) {
                Text("菜单")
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
                    .padding(top = 64.dp)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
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

        // 设置菜单
        if (menuOpen) {
            PlayerMenu(
                currentQn = currentQn,
                onQn = { newQn ->
                    menuOpen = false
                    val pos = player.currentPosition
                    scope.launch {
                        PlayerRepo.load(player, aid, cid, newQn) { msg -> errorMsg = msg }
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
                onClose = { menuOpen = false },
            )
        }
    }
}

@Composable
private fun PlayerMenu(
    currentQn: Int,
    onQn: (Int) -> Unit,
    onSeek: (Long) -> Unit,
    danmakuOn: Boolean,
    onDanmakuToggle: () -> Unit,
    onClose: () -> Unit,
) {
    val firstItemFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstItemFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable { onClose() },
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(380.dp)
                .padding(16.dp),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(14.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("设置菜单", style = MaterialTheme.typography.titleLarge)

                Text("清晰度", style = MaterialTheme.typography.titleSmall)
                Quality.options.forEachIndexed { i, q ->
                    val selected = q.qn == currentQn
                    Surface(
                        onClick = { onQn(q.qn) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (i == 0) Modifier.focusRequester(firstItemFocus) else Modifier),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = q.label + if (selected) "  ✓" else "",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Text("播放控制", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onSeek(-10_000) }, modifier = Modifier.weight(1f)) {
                        Text("快退10秒")
                    }
                    Button(onClick = { onSeek(10_000) }, modifier = Modifier.weight(1f)) {
                        Text("快进10秒")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onSeek(-60_000) }, modifier = Modifier.weight(1f)) {
                        Text("快退1分")
                    }
                    Button(onClick = { onSeek(60_000) }, modifier = Modifier.weight(1f)) {
                        Text("快进1分")
                    }
                }

                Text("弹幕", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(onClick = onDanmakuToggle, modifier = Modifier.fillMaxWidth()) {
                    Text(if (danmakuOn) "弹幕: 开 (点击关闭)" else "弹幕: 关 (点击开启)")
                }

                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text("关闭")
                }
            }
        }
    }
}