package com.first.fileexplorer.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import kotlin.math.min

/**
 * 按 [rotation]（0/90/180/270）旋转图片，并让旋转后的画面完整铺进容器。
 *
 * 单纯给 Image 加 rotate 不会重新测量，旋转 90° 后容易超出屏幕或被裁切；
 * 这里先按原方向 Fit，再按“旋转后 Fit”的比例补一个缩放系数，保证画面不裁切、不变形。
 */
@Composable
fun RotatedFitImage(
    bitmap: ImageBitmap,
    rotation: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null,
) {
    val angle = ((rotation % 360) + 360) % 360
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val width = bitmap.width.toFloat().coerceAtLeast(1f)
        val height = bitmap.height.toFloat().coerceAtLeast(1f)
        val swap = angle % 180 != 0
        val rotatedWidth = if (swap) height else width
        val rotatedHeight = if (swap) width else height
        val availableWidth = constraints.maxWidth.toFloat()
        val availableHeight = constraints.maxHeight.toFloat()
        val base = min(availableWidth / width, availableHeight / height)
        val target = min(availableWidth / rotatedWidth, availableHeight / rotatedHeight)
        val correction = if (base > 0f && target.isFinite()) target / base else 1f

        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = angle.toFloat()
                    scaleX = correction
                    scaleY = correction
                },
            contentScale = ContentScale.Fit,
            colorFilter = colorFilter,
        )
    }
}

/** 纵向连续阅读时，按旋转后的宽高比给分镜留出高度。 */
fun rotatedAspectRatio(bitmap: ImageBitmap, rotation: Int): Float {
    val angle = ((rotation % 360) + 360) % 360
    val width = bitmap.width.toFloat().coerceAtLeast(1f)
    val height = bitmap.height.toFloat().coerceAtLeast(1f)
    return if (angle % 180 != 0) height / width else width / height
}
