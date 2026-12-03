@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.first.fileexplorer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.first.fileexplorer.data.ImageSet
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.data.ResourceItem
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.ui.components.ConfirmDialog
import com.first.fileexplorer.ui.components.LocalImage
import com.first.fileexplorer.ui.components.NameDialog
import com.first.fileexplorer.ui.components.TabScaffold

@Composable
fun AlbumsScreen(actions: AppActions) {
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<ImageSet?>(null) }
    var deleting by remember { mutableStateOf<ImageSet?>(null) }

    val albums = LibraryRepository.albums

    TabScaffold(Screen.Albums, actions) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TopAppBar(
                title = { Text("图片集") },
                actions = {
                    IconButton(onClick = { creating = true }) {
                        Icon(Icons.Default.Add, contentDescription = "新建图片集")
                    }
                },
            )
            if (albums.isEmpty()) {
                androidx.compose.foundation.layout.Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("▦", style = MaterialTheme.typography.displayMedium)
                    Text("还没有图片集", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "把喜欢的照片收进同一个图片集，随时以幻灯片方式翻看。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = { creating = true }) { Text("新建图片集") }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(160.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(albums, key = { it.id }) { album ->
                        AlbumCard(
                            album = album,
                            cover = LibraryRepository.itemsByIds(album.itemIds).firstOrNull(),
                            onClick = { actions.navigate(Screen.AlbumDetail(album.id)) },
                            onRename = { renaming = album },
                            onDelete = { deleting = album },
                        )
                    }
                }
            }
        }
    }

    if (creating) {
        NameDialog(
            title = "新建图片集",
            label = "图片集名称",
            onConfirm = { LibraryRepository.createAlbum(it) },
            onDismiss = { creating = false },
        )
    }
    renaming?.let { album ->
        NameDialog(
            title = "重命名图片集",
            label = "名称",
            initial = album.name,
            onConfirm = { LibraryRepository.renameAlbum(album.id, it) },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { album ->
        ConfirmDialog(
            title = "删除图片集",
            message = "确定删除《${album.name}》吗？图片本身不会删除。",
            onConfirm = { LibraryRepository.deleteAlbum(album.id); actions.toast("已删除图片集") },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun AlbumCard(
    album: ImageSet,
    cover: ResourceItem?,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Box {
            if (cover != null) {
                LocalImage(
                    cover.path,
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.15f),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.15f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("▦", style = MaterialTheme.typography.displaySmall, color = Color.Gray)
                }
            }
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(10.dp),
            ) {
                Text(
                    album.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                )
                Text(
                    "${album.itemIds.size} 张图片",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            Row(Modifier.align(Alignment.TopEnd)) {
                IconButton(onClick = onRename) {
                    Icon(Icons.Default.Edit, contentDescription = "重命名", tint = Color.White)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "删除", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun AlbumDetailScreen(actions: AppActions, albumId: String) {
    val album = LibraryRepository.album(albumId)
    var picking by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<ResourceItem?>(null) }

    if (album == null) {
        AlertDialog(
            onDismissRequest = actions.back,
            title = { Text("图片集不存在") },
            confirmButton = { TextButton(onClick = actions.back) { Text("返回") } },
        )
        return
    }

    val images = LibraryRepository.itemsByIds(album.itemIds)

    androidx.compose.material3.Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(album.name) },
                navigationIcon = {
                    IconButton(onClick = actions.back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (images.isNotEmpty()) {
                        IconButton(onClick = {
                            actions.navigate(Screen.ImageViewer(images.map { it.id }, 0))
                        }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "幻灯片播放")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            androidx.compose.material3.FloatingActionButton(onClick = { picking = true }) {
                Icon(Icons.Default.Add, contentDescription = "添加图片")
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "共 ${images.size} 张 · 点击图片查看，长按可移除",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (images.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("▦", style = MaterialTheme.typography.displayMedium)
                    Text("这个图片集还是空的")
                    TextButton(onClick = { picking = true }) { Text("添加图片") }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(110.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(images, key = { it.id }) { image ->
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                actions.navigate(
                                    Screen.ImageViewer(images.map { it.id }, images.indexOf(image)),
                                )
                            },
                        ) {
                            Box {
                                LocalImage(
                                    image.path,
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                )
                                IconButton(
                                    onClick = { removing = image },
                                    modifier = Modifier.align(Alignment.TopEnd),
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "从图片集移除",
                                        tint = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (picking) {
        com.first.fileexplorer.ui.components.ImagePickerDialog(
            images = LibraryRepository.imageItems(),
            title = "添加图片到《${album.name}》",
            onConfirm = { ids ->
                LibraryRepository.addImagesToAlbum(album.id, ids)
                actions.toast("已添加 ${ids.size} 张图片")
            },
            onDismiss = { picking = false },
        )
    }
    removing?.let { image ->
        ConfirmDialog(
            title = "从图片集移除",
            message = "只从图片集中移除《${image.name}》，不会删除原图。",
            confirmText = "移除",
            onConfirm = { LibraryRepository.removeImageFromAlbum(album.id, image.id) },
            onDismiss = { removing = null },
        )
    }
}
