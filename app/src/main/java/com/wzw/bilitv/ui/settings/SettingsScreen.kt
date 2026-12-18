package com.wzw.bilitv.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wzw.bilitv.data.player.Quality
import com.wzw.bilitv.data.settings.SettingsStore
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.makeQrBitmap
import com.wzw.bilitv.ui.components.rememberTvFocus
import androidx.compose.ui.graphics.asImageBitmap
import com.wzw.bilitv.ui.home.ZONES

/** 设置: 默认画质 / 弹幕自动开 / 频道管理 / 关于 / 从头开始 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onAbout: () -> Unit,
    onReset: () -> Unit,
) {
    var qn by remember { mutableStateOf(SettingsStore.defaultQn) }
    var dmAuto by remember { mutableStateOf(SettingsStore.danmakuAuto) }
    var glass by remember { mutableStateOf(com.wzw.bilitv.data.settings.SettingsStore.glassEffect) }
    var progressAlways by remember { mutableStateOf(com.wzw.bilitv.data.settings.SettingsStore.progressAlways) }
    var showWatching by remember { mutableStateOf(com.wzw.bilitv.data.settings.SettingsStore.showWatching) }
    var channels by remember { mutableStateOf(SettingsStore.channels) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("设置", style = MaterialTheme.typography.headlineSmall)
        }

        SectionTitle("默认播放清晰度")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Quality.options.forEach { q ->
                val sel = qn == q.qn
                val focus = rememberTvFocus()
                Surface(
                    onClick = { qn = q.qn; SettingsStore.defaultQn = q.qn },
                    modifier = focus.modifier,
                    border = focus.border,
                    color = if (sel) BiliPalette.Accent else BiliPalette.SurfaceHi,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        q.label,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = if (sel) Color.White else BiliPalette.TextPri,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        SectionTitle("质量档位")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            var speed by remember { mutableStateOf(com.wzw.bilitv.data.settings.SettingsStore.speedMode) }
            listOf(false to "普通档", true to "极速档").forEach { (sp, name) ->
                val sel = speed == sp
                val focus = rememberTvFocus()
                Surface(
                    onClick = {
                        speed = sp
                        com.wzw.bilitv.data.settings.SettingsStore.speedMode = sp
                    },
                    modifier = focus.modifier,
                    border = focus.border,
                    color = if (sel) BiliPalette.Accent else BiliPalette.SurfaceHi,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        name,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = if (sel) Color.White else BiliPalette.TextPri,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        SectionTitle("效果")
        val focusGlass = rememberTvFocus()
        Surface(
            onClick = {
                com.wzw.bilitv.data.settings.SettingsStore.glassEffect =
                    !com.wzw.bilitv.data.settings.SettingsStore.glassEffect
                glass = !glass
            },
            modifier = Modifier.fillMaxWidth().then(focusGlass.modifier),
            border = focusGlass.border,
            color = BiliPalette.Surface,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                "液态玻璃效果: ${if (glass) "开" else "关"}",
                modifier = Modifier.padding(14.dp),
                color = BiliPalette.TextPri,
            )
        }

        SectionTitle("播放器显示")
        val focusProgress = rememberTvFocus()
        Surface(
            onClick = {
                com.wzw.bilitv.data.settings.SettingsStore.progressAlways =
                    !com.wzw.bilitv.data.settings.SettingsStore.progressAlways
                progressAlways = !progressAlways
            },
            modifier = Modifier.fillMaxWidth().then(focusProgress.modifier),
            border = focusProgress.border,
            color = BiliPalette.Surface,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                "进度条常驻: ${if (progressAlways) "开" else "关"}（播放时也显示进度）",
                modifier = Modifier.padding(14.dp),
                color = BiliPalette.TextPri,
            )
        }
        Spacer(Modifier.height(8.dp))
        val focusWatching = rememberTvFocus()
        Surface(
            onClick = {
                com.wzw.bilitv.data.settings.SettingsStore.showWatching =
                    !com.wzw.bilitv.data.settings.SettingsStore.showWatching
                showWatching = !showWatching
            },
            modifier = Modifier.fillMaxWidth().then(focusWatching.modifier),
            border = focusWatching.border,
            color = BiliPalette.Surface,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                "显示「N人正在看」: ${if (showWatching) "开" else "关"}",
                modifier = Modifier.padding(14.dp),
                color = BiliPalette.TextPri,
            )
        }

        SectionTitle("主题色 (莫奈取色)")
        Text(
            "强调色",
            style = MaterialTheme.typography.labelMedium,
            color = BiliPalette.TextSec,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                0xFFFB7299L to "哔哩粉",
                0xFF23ADE5L to "海蓝",
                0xFF00C48CL to "薄荷",
                0xFF9B7BFFL to "葡紫",
                0xFFFF9F43L to "日落橙",
                0xFFFF5B5BL to "绯红",
            ).forEach { (c, _) ->
                Swatch(
                    color = Color(c),
                    selected = SettingsStore.accentColor == c,
                    onClick = {
                        SettingsStore.accentColor = c
                        com.wzw.bilitv.ui.components.ThemeState.accent = Color(c)
                    },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "背景色",
            style = MaterialTheme.typography.labelMedium,
            color = BiliPalette.TextSec,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                0xFF101214L,
                0xFF0D1520L,
                0xFF0C1712L,
                0xFF150D1CL,
                0xFF161616L,
                0xFF000000L,
            ).forEach { c ->
                Swatch(
                    color = Color(c),
                    selected = SettingsStore.bgColor == c,
                    onClick = {
                        SettingsStore.bgColor = c
                        com.wzw.bilitv.ui.components.ThemeState.bg = Color(c)
                    },
                )
            }
        }

        SectionTitle("音质")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            var aq by remember { mutableStateOf(SettingsStore.audioQuality) }
            com.wzw.bilitv.data.player.AudioQuality.options.forEach { o ->
                val sel = aq == o.id
                val focus = rememberTvFocus()
                Surface(
                    onClick = { aq = o.id; SettingsStore.audioQuality = o.id },
                    modifier = focus.modifier,
                    border = focus.border,
                    color = if (sel) BiliPalette.Accent else BiliPalette.SurfaceHi,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        o.label,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = if (sel) Color.White else BiliPalette.TextPri,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        SectionTitle("弹幕")
        val focusDm = rememberTvFocus()
        Surface(
            onClick = { dmAuto = !dmAuto; SettingsStore.danmakuAuto = dmAuto },
            modifier = Modifier.fillMaxWidth().then(focusDm.modifier),
            border = focusDm.border,
            color = BiliPalette.Surface,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                "自动开启弹幕: ${if (dmAuto) "开" else "关"}",
                modifier = Modifier.padding(14.dp),
                color = BiliPalette.TextPri,
            )
        }

        SectionTitle("频道管理 (上下移动排序, 点击显示/隐藏)")
        channels.forEachIndexed { i, id ->
            val name = ZONES.firstOrNull { it.first == id }?.second ?: "$id"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val focusUp = rememberTvFocus()
                Surface(
                    onClick = {
                        if (i > 0) {
                            val list = channels.toMutableList()
                            val t = list[i - 1]; list[i - 1] = list[i]; list[i] = t
                            channels = list; SettingsStore.channels = list
                        }
                    },
                    modifier = focusUp.modifier,
                    border = focusUp.border,
                    color = BiliPalette.SurfaceHi,
                    shape = RoundedCornerShape(8.dp),
                ) { Text("↑", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }

                val focusVis = rememberTvFocus()
                Surface(
                    onClick = {
                        val list = channels.toMutableList()
                        if (list.size > 1) {
                            list.removeAt(i)
                            channels = list; SettingsStore.channels = list
                        }
                    },
                    modifier = Modifier.weight(1f).then(focusVis.modifier),
                    border = focusVis.border,
                    color = BiliPalette.Surface,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        name,
                        modifier = Modifier.padding(12.dp),
                        color = BiliPalette.TextPri,
                    )
                }

                val focusDown = rememberTvFocus()
                Surface(
                    onClick = {
                        if (i < channels.lastIndex) {
                            val list = channels.toMutableList()
                            val t = list[i + 1]; list[i + 1] = list[i]; list[i] = t
                            channels = list; SettingsStore.channels = list
                        }
                    },
                    modifier = focusDown.modifier,
                    border = focusDown.border,
                    color = BiliPalette.SurfaceHi,
                    shape = RoundedCornerShape(8.dp),
                ) { Text("↓", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
            }
        }
        // 可添加回的频道
        val hidden = ZONES.map { it.first }.filter { it !in channels }
        if (hidden.isNotEmpty()) {
            SectionTitle("添加频道")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                hidden.forEach { id ->
                    val name = ZONES.first { it.first == id }.second
                    val focusAdd = rememberTvFocus()
                    Surface(
                        onClick = {
                            val list = channels + id
                            channels = list; SettingsStore.channels = list
                        },
                        modifier = focusAdd.modifier,
                        border = focusAdd.border,
                        color = BiliPalette.SurfaceHi,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            "+ $name",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            color = BiliPalette.TextPri,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        SectionTitle("其他")
        val focusAbout = rememberTvFocus()
        Surface(
            onClick = onAbout,
            modifier = Modifier.fillMaxWidth().then(focusAbout.modifier),
            border = focusAbout.border,
            color = BiliPalette.Surface,
            shape = RoundedCornerShape(10.dp),
        ) { Text("关于", modifier = Modifier.padding(14.dp), color = BiliPalette.TextPri) }

        val focusReset = rememberTvFocus()
        Surface(
            onClick = onReset,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).then(focusReset.modifier),
            border = focusReset.border,
            color = BiliPalette.Surface,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                "从头开始使用 (清设置+退出登录)",
                modifier = Modifier.padding(14.dp),
                color = BiliPalette.Error,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium,
        color = BiliPalette.TextPri,
    )
}

/** 关于页 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("关于", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            "哔哩TV\n\n" +
                "面向电视的第三方 B站 客户端。\n" +
                "仅使用 B站 公开接口, 模仿正常手机 B站 设备在电视上播放,\n" +
                "无破解/反篡改/伪装行为。\n\n" +
                "登录凭证加密存储本机, 不上传不共享。\n" +
                "账号权益(大会员/4K)由 B站 服务器下发。\n\n" +
                "开源协议: GPL-3.0",
            style = MaterialTheme.typography.bodyMedium,
            color = BiliPalette.TextSec,
            modifier = Modifier.padding(top = 16.dp),
        )
        Spacer(Modifier.height(24.dp))
        Text(
            "GitHub 项目",
            style = MaterialTheme.typography.titleMedium,
            color = BiliPalette.TextPri,
        )
        Text(
            "Oliver13211 / BetterBilibiliTv",
            style = MaterialTheme.typography.bodyMedium,
            color = BiliPalette.Accent,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(
            modifier = Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val qr = remember { makeQrBitmap("https://github.com/Oliver13211/BetterBilibiliTv") }
            Image(
                bitmap = qr.asImageBitmap(),
                contentDescription = "GitHub仓库二维码",
                modifier = Modifier.size(140.dp),
            )
            Text(
                "手机扫码进仓库主页\nReleases 里可直接下 APK",
                style = MaterialTheme.typography.bodySmall,
                color = BiliPalette.TextSec,
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "作者邮箱反馈",
            style = MaterialTheme.typography.titleMedium,
            color = BiliPalette.TextPri,
        )
        var copied by remember { mutableStateOf(false) }
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        val focusMail = rememberTvFocus()
        Surface(
            onClick = {
                clipboard.setText(androidx.compose.ui.text.AnnotatedString("2995306790@qq.com"))
                copied = true
            },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).then(focusMail.modifier),
            border = focusMail.border,
            color = BiliPalette.Surface,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                if (copied) "已复制: 2995306790@qq.com" else "2995306790@qq.com (点按复制)",
                modifier = Modifier.padding(14.dp),
                color = BiliPalette.Accent,
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "made with ❤️ and Qwen4 35b a3b",
            style = MaterialTheme.typography.bodySmall,
            color = BiliPalette.TextSec,
        )
    }
}

/** 莫奈取色色块: 圆形色板 + 选中白环 */
@Composable
private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    val focus = rememberTvFocus()
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(40.dp)
            .then(focus.modifier),
        border = if (selected) BorderStroke(2.dp, Color.White) else focus.border,
        color = color,
        shape = CircleShape,
    ) { }
}
