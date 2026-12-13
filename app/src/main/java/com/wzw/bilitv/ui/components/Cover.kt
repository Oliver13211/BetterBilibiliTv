package com.wzw.bilitv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.wzw.bilitv.data.api.BiliUrls
import com.wzw.bilitv.data.settings.SettingsStore

/**
 * 封面图model: 极速档返回null(Coil不加载图, 弱机省解码/带宽)。
 * 普通档正常https规范化。
 */
fun coverModel(url: String?): String? =
    if (SettingsStore.speedMode) null else BiliUrls.img(url)

/**
 * 封面槽位: 普通档加载真图; 极速档显示设计占位(渐变底+标题首字),
 * 不留空白。
 */
@Composable
fun CoverImage(
    url: String?,
    title: String,
    modifier: Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
) {
    val model = coverModel(url)
    if (model == null) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(BiliPalette.SurfaceHi, Color(0xFF15181C), Color(0xFF1D2126)),
                    ),
                    shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title.take(2).ifBlank { "B" },
                style = MaterialTheme.typography.titleMedium,
                color = BiliPalette.TextSec,
            )
        }
    } else {
        AsyncImage(
            model = model,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(shape),
        )
    }
}

/**
 * 液态玻璃面板效果(自实现, 开源玻璃拟态风格):
 * 半透明白渐变 + 镜面外描边 + 内高光, 开关=SettingsStore.glassEffect。
 * 说明: 视频层为SurfaceView, Compose无法对其backdrop blur, 故玻璃感
 * 由半透明+镜面边实现(电视上视觉等效)。
 */
fun Modifier.glassPanel(shape: Shape = RoundedCornerShape(12.dp)): Modifier = composed {
    if (!SettingsStore.glassEffect) return@composed this
    this
        .background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.04f)),
            ),
            shape,
        )
        .border(1.dp, Color.White.copy(alpha = 0.30f), shape)
}
