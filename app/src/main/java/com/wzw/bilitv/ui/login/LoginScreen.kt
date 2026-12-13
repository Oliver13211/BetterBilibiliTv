package com.wzw.bilitv.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wzw.bilitv.data.auth.QrLoginManager
import com.wzw.bilitv.ui.components.QrImage
import kotlinx.coroutines.delay

private enum class Status { Loading, WaitingScan, Expired, Done, Error }

/** 扫码登录页: passport 出二维码 -> 手机B站扫(大会员账号) -> 轮询确认 */
@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onLoggedIn: () -> Unit,
    onSkip: () -> Unit,
) {
    var status by remember { mutableStateOf(Status.Loading) }
    var qrUrl by remember { mutableStateOf<String?>(null) }
    var flowKey by remember { mutableStateOf(0) }

    // flowKey 变化或重新进入 Composition(如 Activity 回前台重建)都会重跑流程;
    // generate 失败自动重试3次, 不再一次失败永远卡死
    LaunchedEffect(flowKey) {
        var attempt = 0
        while (attempt < 3) {
            attempt++
            status = Status.Loading
            val session = QrLoginManager.generate()
            if (session != null) {
                qrUrl = session.url
                status = Status.WaitingScan
                when (QrLoginManager.pollUntilDone(session.key)) {
                    QrLoginManager.CODE_CONFIRMED -> {
                        status = Status.Done
                        onLoggedIn()
                        return@LaunchedEffect
                    }
                    else -> {
                        status = Status.Expired
                        break
                    }
                }
            }
            delay(2_000) // 生成失败, 间隔重试
        }
        if (status != Status.Expired && status != Status.Done) {
            status = Status.Error
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.Start),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
        }
        Text("扫码登录", style = MaterialTheme.typography.headlineMedium)
        Text(
            text = "用手机 B站 App 扫描二维码登录（大会员账号）",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        when {
            status == Status.Loading -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            status == Status.Error -> Text("二维码生成失败，请检查网络", modifier = Modifier.padding(24.dp))
            else -> {
                qrUrl?.let { url ->
                    QrImage(
                        content = url,
                        modifier = Modifier
                            .size(280.dp)
                            .padding(16.dp),
                    )
                }
                Text(
                    text = when (status) {
                        Status.WaitingScan -> "等待扫码…"
                        Status.Expired -> "二维码已过期"
                        Status.Done -> "登录成功"
                        else -> ""
                    },
                )
                if (status == Status.Expired) {
                    Button(onClick = { flowKey++ }, modifier = Modifier.padding(top = 12.dp)) {
                        Text("刷新二维码")
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        val focusSkip = com.wzw.bilitv.ui.components.rememberTvFocus()
        Surface(
            onClick = onSkip,
            modifier = focusSkip.modifier,
            border = focusSkip.border,
            color = com.wzw.bilitv.ui.components.BiliPalette.SurfaceHi,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                "跳过登录, 先进主页",
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 10.dp),
                color = com.wzw.bilitv.ui.components.BiliPalette.TextPri,
            )
        }
    }
}