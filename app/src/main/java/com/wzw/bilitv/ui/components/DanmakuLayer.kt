package com.wzw.bilitv.ui.components

import android.content.Context
import android.graphics.Canvas
import android.text.TextPaint
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import com.wzw.bilitv.data.danmaku.DanmakuItem

/**
 * 弹幕渲染View: 原生Canvas.drawText, 位置由setPosition驱动。
 * 位置不变时不invalidate —— 暂停零开销。
 */
class DanmakuView(context: Context) : View(context) {
    private var items: List<DanmakuItem> = emptyList()
    private var positionMs: Long = -1L
    private val paints = HashMap<Int, TextPaint>()

    fun setDanmaku(list: List<DanmakuItem>) {
        items = list
        invalidate()
    }

    fun setPosition(ms: Long) {
        if (ms != positionMs) {
            positionMs = ms
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pos = positionMs
        if (pos < 0 || items.isEmpty()) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val traverseMs = 9000f
        val baseTextSize = h * 0.045f
        for (d in items) {
            val elapsed = pos - d.timeMs
            if (elapsed < 0 || elapsed > traverseMs.toLong()) continue
            val paint = paints.getOrPut(d.color) {
                TextPaint().apply {
                    isAntiAlias = true
                    color = d.color or (0xFF shl 24) // 强制不透明
                    setShadowLayer(2f, 1f, 1f, 0xAA000000.toInt())
                }
            }
            paint.textSize = baseTextSize * (d.fontSize / 25f)
            val textW = paint.measureText(d.text)
            val progress = elapsed.toFloat() / traverseMs
            val x = w - progress * (w + textW) // 右进左出, 完全滑出屏幕
            val y = h * (0.06f + d.row * 0.065f)
            canvas.drawText(d.text, x, y, paint)
        }
    }
}

/**
 * 弹幕渲染层: 覆盖在PlayerView上。
 * 位置完全由 player.currentPosition 推导 —— seek/快进快退天然同步, 无累积状态。
 */
@Composable
fun DanmakuLayer(
    player: Player,
    danmaku: List<DanmakuItem>,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled || danmaku.isEmpty()) return

    val viewRef = remember { arrayOfNulls<DanmakuView>(1) }

    AndroidView(
        factory = { ctx -> DanmakuView(ctx).also { viewRef[0] = it } },
        update = { it.setDanmaku(danmaku) },
        modifier = modifier,
    )

    LaunchedEffect(player, danmaku) {
        while (true) {
            viewRef[0]?.setPosition(player.currentPosition)
            withFrameNanos { }
        }
    }
}