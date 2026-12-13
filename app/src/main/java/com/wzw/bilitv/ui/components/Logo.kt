package com.wzw.bilitv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * 哔哩TV logo: B站小电视意象(天线+圆角机身+播放三角), Canvas 自绘,
 * 颜色跟强调色走(莫奈取色联动)。旧版纯文字太素, 这是重画过的。
 */
@Composable
fun BiliLogo(
    modifier: Modifier = Modifier,
    color: Color = BiliPalette.Accent,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f // 笔画粗细
        val bodyTop = h * 0.30f

        // 天线
        drawLine(
            color = color,
            start = Offset(w * 0.38f, bodyTop + sw),
            end = Offset(w * 0.24f, h * 0.08f),
            strokeWidth = sw,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.62f, bodyTop + sw),
            end = Offset(w * 0.76f, h * 0.08f),
            strokeWidth = sw,
            cap = StrokeCap.Round,
        )
        // 机身
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.06f, bodyTop),
            size = Size(w * 0.88f, h * 0.62f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = Stroke(width = sw),
        )
        // 播放三角
        val path = Path().apply {
            moveTo(w * 0.40f, h * 0.42f)
            lineTo(w * 0.40f, h * 0.78f)
            lineTo(w * 0.68f, h * 0.60f)
            close()
        }
        drawPath(path, color)
    }
}

/** 开屏: logo + 名字 + 一句话 + 署名。1.5秒后自动进应用。 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1_500)
        onDone()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BiliLogo(Modifier.size(140.dp))
        Spacer(Modifier.height(16.dp))
        Text(
            "哔哩TV",
            style = MaterialTheme.typography.headlineLarge,
            color = BiliPalette.Accent,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "在电视上, 好好看B站",
            style = MaterialTheme.typography.bodyMedium,
            color = BiliPalette.TextSec,
        )
        Spacer(Modifier.height(56.dp))
        Text(
            "made with ❤️ and Qwen4 35b a3b",
            style = MaterialTheme.typography.bodySmall,
            color = BiliPalette.TextSec,
        )
    }
}