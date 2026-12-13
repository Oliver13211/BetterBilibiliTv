package com.wzw.bilitv.ui.components

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer

/**
 * 播放器表面: 用 TextureView, 不用 media3 PlayerView 的 SurfaceView。
 *
 * 为什么: SurfaceView 是独立图层, 部分电视(HyperOS等)上概率性穿到别的页面背后,
 * 顶掉黑色背景; TextureView 画在窗口表面里, 和 Compose 的 z 序天然正确, 串屏根治。
 *
 * 稳定性: setSurface/clearSurface 严格跟 surface 生命周期走; player 的 release
 * 由各屏幕的 DisposableEffect 负责, 这里不碰。
 */
@Composable
fun PlayerSurface(
    player: ExoPlayer,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                // 不抢焦点: 否则Compose的onPreviewKeyEvent收不到按键
                isFocusable = false
                isFocusableInTouchMode = false
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        runCatching { player.setVideoSurface(Surface(surface)) }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        runCatching { player.clearVideoSurface() }
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                    }
                }
            }
        },
        update = { },
        modifier = modifier,
    )
}