package com.wzw.bilitv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.wzw.bilitv.data.api.BiliUrls
import com.wzw.bilitv.data.settings.SettingsStore
import io.github.itshedimisawi.vitro.Glass
import io.github.itshedimisawi.vitro.GlassBackdrop
import io.github.itshedimisawi.vitro.glassEffect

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
 * 收藏夹封面: 用最新5个视频封面像卡片一样堆叠(错位+微旋转, 最新在最上层)。
 * 极速档不展示封面, 走占位。
 */
@Composable
fun StackedCovers(covers: List<String>, title: String, modifier: Modifier) {
    if (SettingsStore.speedMode || covers.isEmpty()) {
        CoverImage(null, title, modifier)
        return
    }
    Box(modifier) {
        val shown = covers.take(5)
        // 从最底层画起: 越旧的越靠后偏移, 最新的盖在最上面
        shown.reversed().forEachIndexed { i, url ->
            val layer = shown.size - 1 - i
            CoverImage(
                url,
                title,
                Modifier
                    .size(width = 104.dp, height = 64.dp)
                    .align(Alignment.TopStart)
                    .offset(x = (layer * 6).dp, y = (layer * 4).dp)
                    .rotate((layer - 2) * 1.5f),
                RoundedCornerShape(6.dp),
            )
        }
    }
}

/**
 * 液态玻璃面板: 开源库 vitro (Apache-2.0, Apple Liquid Glass 的 Compose 实现,
 * AGSL 真模糊/折射/高光, 旧版本自动降级)。
 * 开关关或没有backdrop时退回半透明黑底。
 * 用法: 屏幕根节点 .glassBackdrop(backdrop) 标记背景内容, 面板用本修饰符。
 */
fun Modifier.glassPanel(backdrop: GlassBackdrop?, shape: CornerBasedShape): Modifier =
    if (!SettingsStore.glassEffect || backdrop == null) {
        this.background(Color.Black.copy(alpha = 0.55f), shape)
    } else {
        // 加强配方: 更大模糊半径+折射+高光+饱和, 电视远看也明显是玻璃
        this.glassEffect(
            backdrop,
            Glass.Regular.copy(
                blurRadius = 48.dp,
                refractionAmount = 1.8.dp,
                highlightIntensity = 1.8f,
                saturation = 1.35f,
                shadowOpacity = 0.45f,
                // 关键: 玻璃默认interactive会抢tap做按压反馈, 关掉否则整块点不动
                isInteractive = false,
            ),
            shape,
        )
    }

/** 二维码位图(关于页扫码进仓库) */
fun makeQrBitmap(text: String, size: Int = 320): android.graphics.Bitmap {
    val matrix = com.google.zxing.qrcode.QRCodeWriter().encode(
        text,
        com.google.zxing.BarcodeFormat.QR_CODE,
        size,
        size,
    )
    val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    for (x in 0 until size) {
        for (y in 0 until size) {
            bmp.setPixel(x, y, if (matrix.get(x, y)) 0xFF101418.toInt() else 0xFFFFFFFF.toInt())
        }
    }
    return bmp
}