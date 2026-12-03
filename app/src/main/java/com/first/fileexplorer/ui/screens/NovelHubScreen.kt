@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.first.fileexplorer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.data.ResourceItem
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.ui.components.ConfirmDialog
import com.first.fileexplorer.ui.components.EmptyState
import com.first.fileexplorer.ui.components.SectionHeader
import com.first.fileexplorer.ui.components.TabScaffold
import com.first.fileexplorer.util.NovelParser
import com.first.fileexplorer.util.formatDate

@Composable
fun NovelHubScreen(actions: AppActions) {
    var deleteFor by remember { mutableStateOf<ResourceItem?>(null) }
    var query by remember { mutableStateOf("") }
    val texts = LibraryRepository.textItems()
        .filter { it.name.contains(query.trim(), true) }
        .sortedByDescending { it.createdAt }

    TabScaffold(Screen.Features, actions) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("搜索小说名称") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                actions = {
                    IconButton(onClick = { actions.navigate(Screen.TextEditor()) }) {
                        Icon(Icons.Default.Add, contentDescription = "写小说")
                    }
                },
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text("把随手写的文字变成小说", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "空行分段，写“第一章”自动分章；也可以给作品配上插图。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Row(
                                Modifier.padding(top = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilledTonalButton(onClick = { actions.navigate(Screen.TextEditor()) }) {
                                    Text("写一段")
                                }
                                OutlinedButton(onClick = actions.pickText) { Text("导入文本") }
                            }
                            TextButton(
                                onClick = {
                                    actions.importImagesFor("novel") { ids ->
                                        if (ids.isEmpty()) return@importImagesFor
                                        val item = LibraryRepository.createText("插图小说", "")
                                        LibraryRepository.updateTextImages(item.id, ids)
                                        actions.navigate(Screen.TextEditor(item.id))
                                    }
                                },
                            ) { Text("用图片开一篇（直接导入）") }
                        }
                    }
                }

                item {
                    SectionHeader("我的作品", "全部资源") { actions.switchTab(Screen.Library) }
                }

                if (texts.isEmpty()) {
                    item {
                        EmptyState(
                            glyph = "✎",
                            title = if (query.isBlank()) "还没有小说" else "没有找到匹配的小说",
                            description = if (query.isBlank())
                                "写一段文字或导入文本文件，就能用小说样式阅读了。"
                            else "换个关键词试试。",
                            actionText = if (query.isBlank()) "写一段" else null,
                            onAction = { actions.navigate(Screen.TextEditor()) },
                        )
                    }
                } else {
                    items(texts, key = { it.id }) { text ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            onClick = { actions.navigate(Screen.NovelReader(text.id)) },
                        ) {
                            Row(
                                Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                    Text(
                                        text.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${NovelParser.wordCount(text.text)} 字 · ${
                                            NovelParser.parse(text.text).size
                                        } 章 · ${text.imageIds.size} 张插图 · ${formatDate(text.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                                IconButton(onClick = { actions.navigate(Screen.TextEditor(text.id)) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "编辑")
                                }
                                IconButton(onClick = { deleteFor = text }) {
                                    Icon(Icons.Default.Delete, contentDescription = "删除")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteFor?.let { text ->
        ConfirmDialog(
            title = "删除作品",
            message = "确定删除《${text.name}》吗？",
            onConfirm = { LibraryRepository.deleteItem(text.id); actions.toast("已删除") },
            onDismiss = { deleteFor = null },
        )
    }
}
