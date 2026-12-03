@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.first.fileexplorer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.data.ResourceItem
import com.first.fileexplorer.data.ResourceType
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.ui.components.ConfirmDialog
import com.first.fileexplorer.ui.components.EmptyState
import com.first.fileexplorer.ui.components.LocalImage
import com.first.fileexplorer.ui.components.NameDialog
import com.first.fileexplorer.ui.components.ResourceLocationDialog
import com.first.fileexplorer.ui.components.TabScaffold
import com.first.fileexplorer.util.NovelParser
import com.first.fileexplorer.util.formatDate

private enum class LibraryFilter { ALL, IMAGE, TEXT }

@Composable
fun LibraryScreen(actions: AppActions) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    var menuExpanded by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<ResourceItem?>(null) }
    var renameFor by remember { mutableStateOf<ResourceItem?>(null) }
    var deleteFor by remember { mutableStateOf<ResourceItem?>(null) }
    var infoFor by remember { mutableStateOf<ResourceItem?>(null) }

    val allItems = LibraryRepository.items
    val visible = allItems.filter { item ->
        val matchesFilter = when (filter) {
            LibraryFilter.ALL -> true
            LibraryFilter.IMAGE -> item.type == ResourceType.IMAGE
            LibraryFilter.TEXT -> item.type == ResourceType.TEXT
        }
        val keyword = query.trim()
        matchesFilter && (
            keyword.isBlank() || item.name.contains(keyword, true) ||
                item.text.contains(keyword, true)
            )
    }
    val imageIds = visible.filter { it.type == ResourceType.IMAGE }.map { it.id }

    TabScaffold(Screen.Library, actions) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("搜索名称或正文") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.Add, contentDescription = "添加资源")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("拍摄照片") },
                                leadingIcon = { Icon(Icons.Default.CameraAlt, null) },
                                onClick = { menuExpanded = false; actions.capture() },
                            )
                            DropdownMenuItem(
                                text = { Text("导入图片") },
                                leadingIcon = { Icon(Icons.Default.Image, null) },
                                onClick = { menuExpanded = false; actions.pickImages() },
                            )
                            DropdownMenuItem(
                                text = { Text("导入文本文件") },
                                leadingIcon = { Icon(Icons.Default.Description, null) },
                                onClick = { menuExpanded = false; actions.pickText() },
                            )
                            DropdownMenuItem(
                                text = { Text("新建文字") },
                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                onClick = { menuExpanded = false; actions.navigate(Screen.TextEditor()) },
                            )
                        }
                    }
                },
            )

            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = filter == LibraryFilter.ALL,
                    onClick = { filter = LibraryFilter.ALL },
                    label = { Text("全部 ${allItems.size}") },
                )
                FilterChip(
                    selected = filter == LibraryFilter.IMAGE,
                    onClick = { filter = LibraryFilter.IMAGE },
                    label = { Text("图片 ${LibraryRepository.imageItems().size}") },
                )
                FilterChip(
                    selected = filter == LibraryFilter.TEXT,
                    onClick = { filter = LibraryFilter.TEXT },
                    label = { Text("文本 ${LibraryRepository.textItems().size}") },
                )
            }

            if (visible.isEmpty()) {
                EmptyState(
                    glyph = if (query.isBlank()) "▤" else "⌕",
                    title = if (query.isBlank()) "资源库还是空的" else "没有找到匹配的内容",
                    description = if (query.isBlank())
                        "导入照片、拍摄照片或写一段文字，它们都会出现在这里。"
                    else "试试其他关键词，或切换筛选条件。",
                    actionText = if (query.isBlank()) "添加资源" else null,
                    onAction = { menuExpanded = true },
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(132.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(visible, key = { it.id }) { item ->
                        when (item.type) {
                            ResourceType.IMAGE -> ImageResourceCard(
                                item = item,
                                onClick = {
                                    actions.navigate(
                                        Screen.ImageViewer(imageIds, imageIds.indexOf(item.id)),
                                    )
                                },
                                onMenu = { menuFor = item },
                            )
                            ResourceType.TEXT -> TextResourceCard(
                                item = item,
                                onClick = { actions.navigate(Screen.NovelHome(item.id)) },
                                onMenu = { menuFor = item },
                            )
                        }
                    }
                }
            }
        }
    }

    menuFor?.let { item ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { menuFor = null },
            title = { Text(item.name) },
            text = {
                Column {
                    androidx.compose.material3.TextButton(
                        onClick = { infoFor = item; menuFor = null },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("  文件位置", modifier = Modifier.fillMaxWidth())
                    }
                    androidx.compose.material3.TextButton(
                        onClick = { renameFor = item; menuFor = null },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("重命名", modifier = Modifier.fillMaxWidth()) }
                    if (item.type == ResourceType.TEXT) {
                        androidx.compose.material3.TextButton(
                            onClick = { menuFor = null; actions.navigate(Screen.TextEditor(item.id)) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("编辑正文", modifier = Modifier.fillMaxWidth()) }
                    }
                    androidx.compose.material3.TextButton(
                        onClick = { LibraryRepository.toggleFavorite(item.id); menuFor = null },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            if (item.favorite) "取消收藏" else "收藏",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    androidx.compose.material3.TextButton(
                        onClick = { deleteFor = item; menuFor = null },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("删除", modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { menuFor = null }) { Text("关闭") }
            },
        )
    }

    renameFor?.let { item ->
        NameDialog(
            title = "重命名",
            label = "新名称",
            initial = item.name,
            onConfirm = { LibraryRepository.renameItem(item.id, it) },
            onDismiss = { renameFor = null },
        )
    }

    deleteFor?.let { item ->
        ConfirmDialog(
            title = "删除资源",
            message = if (item.isReference) {
                "确定删除《${item.name}》吗？只会移除资源库中的记录，相册里的原图不受影响。"
            } else {
                "确定删除《${item.name}》吗？应用内的图片文件会被删除且无法恢复，同时会从图片集和漫画中移除。"
            },
            onConfirm = { LibraryRepository.deleteItem(item.id); actions.toast("已删除") },
            onDismiss = { deleteFor = null },
        )
    }

    infoFor?.let { item ->
        ResourceLocationDialog(
            item = item,
            onDismiss = { infoFor = null },
            onToast = actions.toast,
        )
    }
}

@Composable
private fun ImageResourceCard(item: ResourceItem, onClick: () -> Unit, onMenu: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Box {
            LocalImage(
                item.path,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            )
            IconButton(
                onClick = onMenu,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(32.dp),
            ) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = "更多",
                    tint = androidx.compose.ui.graphics.Color.White,
                )
            }
            Text(
                item.name,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
            )
        }
    }
}

@Composable
private fun TextResourceCard(item: ResourceItem, onClick: () -> Unit, onMenu: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp),
                )
                IconButton(onClick = onMenu, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "更多", modifier = Modifier.size(18.dp))
                }
            }
            Text(
                item.text.replace(Regex("\\s+"), " ").take(48),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                "${NovelParser.wordCount(item.text)} 字 · ${formatDate(item.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
