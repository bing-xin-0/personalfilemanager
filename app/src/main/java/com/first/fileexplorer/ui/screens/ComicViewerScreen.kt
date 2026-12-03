package com.first.fileexplorer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.ui.components.LightSystemBarIcons
import com.first.fileexplorer.ui.components.RotatedFitImage
import com.first.fileexplorer.util.comicColorFilter
import com.first.fileexplorer.util.rememberLocalImage
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * 漫画专属的只读查看器：整屏只有图片，没有收藏 / 分享 / 删除 / 图集等操作。
 * 轻点画面可显示或隐藏唯一的返回按钮与页码，双击放大，双指缩放，未放大时左右滑动翻页。
 */
@Composable
fun ComicViewerScreen(
    comicId: String,
    startIndex: Int,
    onClose: () -> Unit,
) {
    val comic = LibraryRepository.comic(comicId)
    if (comic == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val panels = LibraryRepository.itemsByIds(comic.panelIds)
    if (panels.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    var index by rememberSaveable(comicId) {
        mutableStateOf(startIndex.coerceIn(0, panels.lastIndex))
    }
    val safeIndex = index.coerceIn(panels.indices)
    val panel = panels[safeIndex]
    val image = rememberLocalImage(panel.path, 2048)
    // 查看器跟随整篇漫画的横 / 竖状态，保证与阅读页看到的方向一致。
    val rotation = if (comic.landscape) 90 else 0
    val filter = comicColorFilter(comic.effect)

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(safeIndex) {
        scale = 1f
        offset = Offset.Zero
    }

    // 只保留返回键与页码，并且会自动淡出，让画面保持干净。
    var chromeVisible by remember { mutableStateOf(true) }
    LaunchedEffect(chromeVisible) {
        if (chromeVisible) {
            delay(2600)
            chromeVisible = false
        }
    }

    val move: (Int) -> Unit = { delta ->
        val next = safeIndex + delta
        if (next in panels.indices) index = next
    }
    val currentMove = rememberUpdatedState(move)

    LightSystemBarIcons()
    BackHandler(onBack = onClose)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clipToBounds(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var totalPan = Offset.Zero
                        var zoomed = false
                        var pastSlop = false
                        do {
                            val event = awaitPointerEvent()
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (!pastSlop) {
                                val zoomMotion = abs(1f - zoomChange) * size.height
                                pastSlop = zoomMotion > viewConfiguration.touchSlop ||
                                    panChange.getDistance() > viewConfiguration.touchSlop
                            }
                            if (pastSlop) {
                                if (zoomChange != 1f) {
                                    val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    if (newScale != scale && centroid != Offset.Unspecified) {
                                        val center = Offset(size.width / 2f, size.height / 2f)
                                        val focus = centroid - center
                                        offset = (offset - focus) * (newScale / scale) + focus
                                        scale = newScale
                                    }
                                    zoomed = true
                                }
                                if (zoomed || scale > 1f) {
                                    offset = clampZoomPan(offset + panChange, scale, size)
                                } else {
                                    totalPan += panChange
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        // 只在未放大时左右滑动翻页，放大后拖动用于查看局部。
                        if (!zoomed && scale <= 1.01f) {
                            when {
                                totalPan.x < -80 -> currentMove.value(1)
                                totalPan.x > 80 -> currentMove.value(-1)
                            }
                        }
                        if (scale <= 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            offset = clampZoomPan(offset, scale, size)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { chromeVisible = !chromeVisible },
                        onDoubleTap = { position ->
                            if (scale > 1.01f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                val target = 3f
                                val center = Offset(size.width / 2f, size.height / 2f)
                                offset = clampZoomPan((position - center) * (1f - target), target, size)
                                scale = target
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            val bitmap = image.bitmap
            if (bitmap != null) {
                RotatedFitImage(
                    bitmap = bitmap,
                    rotation = rotation,
                    contentDescription = panel.name,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                    colorFilter = filter,
                )
            } else {
                Text(
                    if (image.failed) "原图不可用，可能已被删除或移动" else "加载中…",
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
        }

        if (chromeVisible) {
            Box(Modifier.fillMaxSize()) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = Color.White,
                    )
                }
                Text(
                    text = "${safeIndex + 1} / ${panels.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 20.dp),
                )
            }
        }
    }
}

/** 放大后限制平移范围，避免把画面拖出可视区域。 */
private fun clampZoomPan(offset: Offset, scale: Float, size: IntSize): Offset {
    val maxX = ((scale - 1f) * size.width / 2f).coerceAtLeast(0f)
    val maxY = ((scale - 1f) * size.height / 2f).coerceAtLeast(0f)
    return Offset(
        offset.x.coerceIn(-maxX, maxX),
        offset.y.coerceIn(-maxY, maxY),
    )
}
