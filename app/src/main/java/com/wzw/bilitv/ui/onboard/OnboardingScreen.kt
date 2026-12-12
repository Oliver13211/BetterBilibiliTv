package com.wzw.bilitv.ui.onboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.rememberTvFocus

/**
 * 首次使用引导: 三段免责声明 → 登录 → 首选项。
 * 第一段同意按钮需等待10秒。
 */
@Composable
fun OnboardingScreen(
    onContinue: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "哔哩TV",
            style = MaterialTheme.typography.headlineLarge,
            color = BiliPalette.Accent,
        )
        Spacer(Modifier.height(24.dp))
        when (step) {
            0 -> DisclaimerCard(
                title = "声明一 · 接口与客户端性质",
                body = "本项目仅使用 B站 公开接口（web/TV 端点），自行编写客户端。\n" +
                    "本质上是模仿一台正常的手机 B站 设备在电视上播放，\n" +
                    "没有任何破解、反篡改、伪装官方客户端等行为。\n" +
                    "第三方客户端属 ToS 灰区，账号风险自负。",
                waitSeconds = 10,
                confirmLabel = "我已阅读并同意",
                onConfirm = { step = 1 },
            )
            1 -> DisclaimerCard(
                title = "声明二 · 账号数据",
                body = "本项目不会偷你的账号数据：\n" +
                    "登录凭证（SESSDATA/bili_jct）加密存储在本机，\n" +
                    "不上传、不共享、不统计。\n" +
                    "也不会偷你的大会员权益——权益由 B站 服务器按你的账号下发。",
                waitSeconds = 0,
                confirmLabel = "继续",
                onConfirm = { step = 2 },
            )
            else -> DisclaimerCard(
                title = "声明三 · 播放与权益",
                body = "清晰度/弹幕/历史等能力完全来自 B站 接口与你的账号权益：\n" +
                    "大会员看 4K/高码率，普通账号按 B站 规则下发。\n" +
                    "客户端不做任何权益绕过。\n" +
                    "确认后扫码登录，开始使用。",
                waitSeconds = 0,
                confirmLabel = "去登录",
                onConfirm = onContinue,
            )
        }
    }
}

@Composable
private fun DisclaimerCard(
    title: String,
    body: String,
    waitSeconds: Int,
    confirmLabel: String,
    onConfirm: () -> Unit,
) {
    var remain by remember { mutableIntStateOf(waitSeconds) }
    LaunchedEffect(waitSeconds) {
        while (remain > 0) {
            kotlinx.coroutines.delay(1000)
            remain--
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BiliPalette.Surface,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = BiliPalette.TextPri)
            Spacer(Modifier.height(12.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = BiliPalette.TextSec,
                lineHeight = MaterialTheme.typography.bodyMedium.lineHeight,
            )
            Spacer(Modifier.height(20.dp))
            val focus = rememberTvFocus()
            Surface(
                onClick = onConfirm,
                enabled = remain <= 0,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .then(focus.modifier),
                border = focus.border,
                color = if (remain <= 0) BiliPalette.Accent else BiliPalette.SurfaceHi,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    if (remain > 0) "$confirmLabel (${remain}s)" else confirmLabel,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp),
                    color = if (remain <= 0) androidx.compose.ui.graphics.Color.White else BiliPalette.TextSec,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 登录成功后首选项: 默认清晰度 + 弹幕自动开 → 进入主页 */
@Composable
fun PostLoginScreen(onDone: () -> Unit) {
    var qn by remember { mutableIntStateOf(com.wzw.bilitv.data.settings.SettingsStore.defaultQn) }
    var dmAuto by remember { mutableStateOf(com.wzw.bilitv.data.settings.SettingsStore.danmakuAuto) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "登录成功",
            style = MaterialTheme.typography.headlineMedium,
            color = BiliPalette.Accent,
        )
        Spacer(Modifier.height(24.dp))
        Text("默认播放清晰度", style = MaterialTheme.typography.titleMedium, color = BiliPalette.TextPri)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.wzw.bilitv.data.player.Quality.options.forEach { q ->
                val sel = qn == q.qn
                val focus = rememberTvFocus()
                Surface(
                    onClick = { qn = q.qn },
                    modifier = focus.modifier,
                    border = focus.border,
                    color = if (sel) BiliPalette.Accent else BiliPalette.SurfaceHi,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        q.label,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = if (sel) androidx.compose.ui.graphics.Color.White else BiliPalette.TextPri,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        val focusDm = rememberTvFocus()
        Surface(
            onClick = { dmAuto = !dmAuto },
            modifier = Modifier.then(focusDm.modifier),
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
        Spacer(Modifier.height(28.dp))
        val focusGo = rememberTvFocus()
        Surface(
            onClick = {
                com.wzw.bilitv.data.settings.SettingsStore.defaultQn = qn
                com.wzw.bilitv.data.settings.SettingsStore.danmakuAuto = dmAuto
                com.wzw.bilitv.data.settings.SettingsStore.firstRunDone = true
                onDone()
            },
            modifier = focusGo.modifier,
            border = focusGo.border,
            color = BiliPalette.Accent,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                "进入主页",
                modifier = Modifier.padding(horizontal = 40.dp, vertical = 12.dp),
                color = androidx.compose.ui.graphics.Color.White,
            )
        }
    }
}
