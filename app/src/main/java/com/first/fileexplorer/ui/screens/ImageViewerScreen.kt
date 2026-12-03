@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.first.fileexplorer.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.ui.components.ConfirmDialog
import com.first.fileexplorer.ui.components.NameDialog
import com.first.fileexplorer.util.formatSize
import com.first.fileexplorer.util.rememberLocalImage

@Composable
fun ImageViewerScreen(actions: AppActions, ids: List<String>, startIndex: Int) {
    val context = LocalContext.current
    val items = LibraryRepository.itemsByIds(ids)
    var index by remember { mutableIntStateOf(startIndex.coerceIn(0, (items.lastIndex).coerceAtLeast(0))) }
    var showAlbumDialog by remember { mutableStateOf(false) }
    var creatingAlbum by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }

    if (items.isEmpty()) {
        AlertDialog(
            onDismissRequest = actions.back,
            title = { Text("图片不存在") },
            confirmButton = { TextButton(onClick = actions.back) { Text("返回") } },
        )
        return
    }

    val current = items[index.coerceIn(items.indices)]
    val image = rememberLocalImage(current.path, 1800)
    val safeIndex = index.coerceIn(items.indices)

    fun move(delta: Int) {
        val next = safeIndex + delta
        if (next in items.indices) index = next
    }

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
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = actions.back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { LibraryRepository.toggleFavorite(current.id) }) {
                        Icon(
                            if (current.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "收藏",
                            tint = if (current.favorite) Color(0xFFFF8A80) else Color.White,
                        )
                    }
                    IconButton(onClick = {
                        val shareUri = if (current.isReference || current.path.startsWith("content://")) {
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
                .pointerInput(Unit) {
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            when {
                                total < -80 -> move(1)
                                total > 80 -> move(-1)
                            }
                        },
                    ) { _, dragAmount -> total += dragAmount }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (image.bitmap != null) {
                Image(
                    bitmap = image.bitmap,
                    contentDescription = current.name,
                    modifier = Modifier.fillMaxSize(),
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
                if (items.size == 1) actions.back() else index = (index - 1).coerceAtLeast(0)
            },
            onDismiss = { confirmDelete = false },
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
