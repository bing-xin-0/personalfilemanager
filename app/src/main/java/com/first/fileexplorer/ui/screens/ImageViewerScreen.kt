@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.first.fileexplorer.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.ui.components.ConfirmDialog
import com.first.fileexplorer.ui.components.LightSystemBarIcons
import com.first.fileexplorer.ui.components.NameDialog
import com.first.fileexplorer.ui.components.ResourceLocationDialog
import com.first.fileexplorer.util.formatSize
import com.first.fileexplorer.util.rememberLocalImage
import kotlin.math.abs

@Composable
fun ImageViewerScreen(
    actions: AppActions,
    ids: List<String>,
    startIndex: Int,
    /** 以覆盖层方式打开时的关闭回调，默认走页面返回。 */
    onClose: () -> Unit = actions.back,
) {
    val context = LocalContext.current
    val items = LibraryRepository.itemsByIds(ids)
    var index by remember { mutableIntStateOf(startIndex.coerceIn(0, (items.lastIndex).coerceAtLeast(0))) }
    var showAlbumDialog by remember { mutableStateOf(false) }
    var creatingAlbum by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var showLocation by remember { mutableStateOf(false) }

    if (items.isEmpty()) {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text("图片不存在") },
            confirmButton = { TextButton(onClick = onClose) { Text("返回") } },
        )
        return
    }

    LightSystemBarIcons()

    val current = items[index.coerceIn(items.indices)]
    val image = rememberLocalImage(current.path, 2048)
    val safeIndex = index.coerceIn(items.indices)

    // 缩放与平移：双指缩放、双击放大 / 还原，放大后单指拖动查看局部。
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(safeIndex) {
        scale = 1f
        offset = Offset.Zero
    }

    val move: (Int) -> Unit = { delta ->
        val next = safeIndex + delta
        if (next in items.indices) index = next
    }
    // pointerInput(Unit) 的闭包只在首次组合时创建，用 rememberUpdatedState 读取最新的索引。
    val currentMove = rememberUpdatedState(move)

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xE6000000),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
                title = {
                    Column {
                        Text(current.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${safeIndex + 1}/${items.size} · ${
                                if (current.isReference) "引用原图" else formatSize(current.size)
                            }" + if (scale > 1.01f) " · ${(scale * 100).toInt()}%" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showLocation = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = "文件位置")
                    }
                    IconButton(onClick = { LibraryRepository.toggleFavorite(current.id) }) {
                        Icon(
                            if (current.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "收藏",
                            tint = if (current.favorite) Color(0xFFFF8A80) else Color.White,
                        )
                    }
                    IconButton(onClick = {
                        val shareUri = if (current.path.startsWith("content://")) {
                            // 引用模式直接分享相册原图；修复引用后 path 也可能变成本地文件路径。
                            Uri.parse(current.path)
                        } else {
                            val file = java.io.File(current.path)
                            if (!file.exists()) {
                                actions.toast("文件不存在")
                                return@IconButton
                            }
                            FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file,
                            )
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = current.mime.ifBlank { "image/*" }
                            putExtra(Intent.EXTRA_STREAM, shareUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, "分享图片"))
                        }.onFailure { actions.toast("没有可用的分享应用") }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "分享")
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "删除")
                    }
                },
            )
        },
        bottomBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xE6000000))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { move(-1) }, enabled = safeIndex > 0) {
                    Text("上一张", color = Color.White)
                }
                TextButton(onClick = { renaming = true }) { Text("重命名", color = Color.White) }
                TextButton(onClick = { showAlbumDialog = true }) { Text("加入图集", color = Color.White) }
                TextButton(onClick = {
                    val comic = LibraryRepository.createComic(current.name, listOf(current.id))
                    actions.navigate(Screen.ComicDetail(comic.id))
                }) { Text("做成漫画", color = Color.White) }
                TextButton(onClick = { move(1) }, enabled = safeIndex < items.lastIndex) {
                    Text("下一张", color = Color.White)
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.Black)
                .clipToBounds()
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
                                        // 让双指中心下的画面位置保持不动。
                                        offset = (offset - focus) * (newScale / scale) + focus
                                        scale = newScale
                                    }
                                    zoomed = true
                                }
                                if (zoomed || scale > 1f) {
                                    offset = clampPan(offset + panChange, scale, size)
                                } else {
                                    totalPan += panChange
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        // 未缩放时横向滑动才切换图片，放大后拖动只用于查看局部。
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
                            offset = clampPan(offset, scale, size)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { position ->
                            if (scale > 1.01f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                val target = 3f
                                val center = Offset(size.width / 2f, size.height / 2f)
                                offset = clampPan((position - center) * (1f - target), target, size)
                                scale = target
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (image.bitmap != null) {
                Image(
                    bitmap = image.bitmap,
                    contentDescription = current.name,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text(
                    if (image.failed) "原图不可用，可能已被删除或移动"
                    else "加载中…",
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
        }
    }

    if (renaming) {
        NameDialog(
            title = "重命名图片",
            label = "名称",
            initial = current.name,
            onConfirm = { LibraryRepository.renameItem(current.id, it) },
            onDismiss = { renaming = false },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "删除图片",
            message = if (current.isReference)
                "确定从资源库中移除《${current.name}》吗？引用模式下不会删除相册里的原图。"
            else
                "确定删除《${current.name}》吗？它也会从图片集和漫画中移除。",
            onConfirm = {
                LibraryRepository.deleteItem(current.id)
                // items 是删除前的快照：删除中间项后保留当前位置，自然显示下一张。
                if (items.size == 1) onClose()
                else index = safeIndex.coerceAtMost(items.size - 2).coerceAtLeast(0)
            },
            onDismiss = { confirmDelete = false },
        )
    }

    if (showLocation) {
        ResourceLocationDialog(
            item = current,
            onDismiss = { showLocation = false },
            onToast = actions.toast,
        )
    }

    if (showAlbumDialog) {
        AlertDialog(
            onDismissRequest = { showAlbumDialog = false },
            title = { Text("加入图片集") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    LibraryRepository.albums.forEach { album ->
                        TextButton(
                            onClick = {
                                LibraryRepository.addImagesToAlbum(album.id, listOf(current.id))
                                showAlbumDialog = false
                                actions.toast("已加入《${album.name}》")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(album.name, modifier = Modifier.fillMaxWidth()) }
                    }
                    TextButton(
                        onClick = { showAlbumDialog = false; creatingAlbum = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("＋ 新建图片集并加入", modifier = Modifier.fillMaxWidth()) }
                }
            },
            confirmButton = { TextButton(onClick = { showAlbumDialog = false }) { Text("关闭") } },
        )
    }

    if (creatingAlbum) {
        NameDialog(
            title = "新建图片集",
            label = "图片集名称",
            onConfirm = { name ->
                val album = LibraryRepository.createAlbum(name)
                LibraryRepository.addImagesToAlbum(album.id, listOf(current.id))
                actions.toast("已创建并加入")
            },
            onDismiss = { creatingAlbum = false },
        )
    }
}

/** 放大后限制平移范围，避免把画面拖出可视区域。 */
private fun clampPan(offset: Offset, scale: Float, size: IntSize): Offset {
    val maxX = ((scale - 1f) * size.width / 2f).coerceAtLeast(0f)
    val maxY = ((scale - 1f) * size.height / 2f).coerceAtLeast(0f)
    return Offset(
        offset.x.coerceIn(-maxX, maxX),
        offset.y.coerceIn(-maxY, maxY),
    )
}
