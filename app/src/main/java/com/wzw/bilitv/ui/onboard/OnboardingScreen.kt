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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wzw.bilitv.data.settings.SettingsStore
import com.wzw.bilitv.ui.components.BiliPalette
import com.wzw.bilitv.ui.components.rememberTvFocus

/**
 * 首次使用引导:
 * 1. 合并版免责声明(10秒倒计时, tick驱动实时刷新) + 同意
 * 2. 质量档位选择: 普通档 / 极速档
 * 然后 → 登录 → 首选项 → 主页。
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
        Spacer(Modifier.height(20.dp))
        if (step == 0) {
            MergedDisclaimer(
                waitSeconds = 10,
                confirmLabel = "我已阅读并同意",
                onConfirm = { step = 1 },
            )
        } else {
            TierChoice(onChosen = { speed ->
                SettingsStore.speedMode = speed
                onContinue()
            })
        }
    }
}

/** 合并版免责声明: 三段合一, 10秒倒计时(tick驱动, 实时刷新) */
@Composable
private fun MergedDisclaimer(
    waitSeconds: Int,
    confirmLabel: String,
    onConfirm: () -> Unit,
) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (tick < waitSeconds) {
            kotlinx.coroutines.delay(1000)
            tick++
        }
    }
    val remain = (waitSeconds - tick).coerceAtLeast(0)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BiliPalette.Surface,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("使用说明与免责声明", style = MaterialTheme.typography.titleLarge, color = BiliPalette.TextPri)
            Spacer(Modifier.height(12.dp))
            Text(
                "感谢你使用哔哩TV!\n\n" +
                    "先说清楚几件事, 免得你用着不踏实:\n\n" +
                    "1. 这是个粉丝做的第三方客户端, 不是B站官方出品。\n" +
                    "它只是用B站公开接口, 像一台普通手机那样登录、播放,\n" +
                    "没破解、没改包、也没假装自己是官方。\n\n" +
                    "2. 你的账号只存在这台电视上(加密存的),\n" +
                    "不上传、不统计、不共享。大会员权益是B站服务器给的, 我们没偷。\n\n" +
                    "3. 实话实说, 第三方客户端按B站用户协议算灰色地带,\n" +
                    "极端情况下账号有风险(概率很小, 但先说在前头)。\n\n" +
                    "就这些, 挺简单的。看完下面的倒计时就能用了。",
                style = MaterialTheme.typography.bodyMedium,
                color = BiliPalette.TextSec,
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
                    color = if (remain <= 0) Color.White else BiliPalette.TextSec,
                )
            }
        }
    }
}

/** 质量档位选择 + 液态玻璃开关 → 确认 */
@Composable
private fun TierChoice(onChosen: (Boolean) -> Unit) {
    var speed by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf(false) }
    var glass by remember { mutableStateOf(SettingsStore.glassEffect) }
    Text(
        "选择质量档位",
        style = MaterialTheme.typography.titleLarge,
        color = BiliPalette.TextPri,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        "可随时在 设置 中更改",
        style = MaterialTheme.typography.bodySmall,
        color = BiliPalette.TextSec,
    )
    Spacer(Modifier.height(20.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        TierCard(
            modifier = Modifier.weight(1f),
            title = "普通档",
            selected = chosen && !speed,
            lines = listOf("封面海报全载", "推荐页右侧实时预览", "完整加载策略"),
            onClick = { speed = false; chosen = true },
        )
        TierCard(
            modifier = Modifier.weight(1f),
            title = "极速档",
            selected = chosen && speed,
            lines = listOf("封面占位不加载图", "右侧改显详情文字", "保守加载·弱机流畅"),
            onClick = { speed = true; chosen = true },
        )
    }
    Spacer(Modifier.height(20.dp))
    val focusGlass = rememberTvFocus()
    Surface(
        onClick = { glass = !glass; SettingsStore.glassEffect = glass },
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
    Spacer(Modifier.height(16.dp))
    val focusGo = rememberTvFocus()
    Surface(
        onClick = { onChosen(speed) },
        enabled = chosen,
        modifier = focusGo.modifier,
        border = focusGo.border,
        color = if (chosen) BiliPalette.Accent else BiliPalette.SurfaceHi,
        shape = RoundedCornerShape(10.dp),
    ) {
        Text(
            if (chosen) "继续" else "先选一个档位",
            modifier = Modifier.padding(horizontal = 40.dp, vertical = 12.dp),
            color = if (chosen) Color.White else BiliPalette.TextSec,
        )
    }
}

@Composable
private fun TierCard(
    modifier: Modifier = Modifier,
    title: String,
    lines: List<String>,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val focus = rememberTvFocus()
    Surface(
        onClick = onClick,
        modifier = modifier.then(focus.modifier),
        border = focus.border,
        color = if (selected) BiliPalette.AccentDim else BiliPalette.Surface,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = BiliPalette.Accent)
            Spacer(Modifier.height(10.dp))
            lines.forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = BiliPalette.TextSec,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
    }
}

/** 登录成功后首选项: 默认清晰度 + 弹幕自动开 → 进入主页 */
@Composable
fun PostLoginScreen(onDone: () -> Unit) {
    var qn by remember { mutableIntStateOf(SettingsStore.defaultQn) }
    var dmAuto by remember { mutableStateOf(SettingsStore.danmakuAuto) }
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
                        color = if (sel) Color.White else BiliPalette.TextPri,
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
                SettingsStore.defaultQn = qn
                SettingsStore.danmakuAuto = dmAuto
                SettingsStore.firstRunDone = true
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
                color = Color.White,
            )
        }
    }
}
