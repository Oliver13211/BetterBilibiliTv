package com.wzw.bilitv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import io.github.itshedimisawi.vitro.GlassBackdrop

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
fun Modifier.glassPanel(backdrop: GlassBackdrop?, shape: CornerBasedShape): Modifier {
    if (!SettingsStore.glassEffect || backdrop == null) {
        return this.background(Color.Black.copy(alpha = 0.55f), shape)
    }
    // 玻璃质感 = 半透明压暗底 + 顶部高光 + 明显描边(组件带描边和玻璃质感背景)。
    // vitro 真模糊在 Android13+ 铺满背景层(clip 裁不住), 自绘 RenderEffect 模糊在
    // 当前 compose 版本 API 太碎(抽象 RenderEffect 无 createBlurEffect、DrawScope 无 drawLayer),
    // 都不可靠; 磨砂+描边+高光在所有设备稳定可读。
    return this
        .background(Color.Black.copy(alpha = 0.42f), shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.04f),
                    Color.Transparent,
                ),
            ),
            shape,
        )
        .border(1.5.dp, Color.White.copy(alpha = 0.35f), shape)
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