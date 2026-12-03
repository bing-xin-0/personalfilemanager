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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.data.ResourceItem
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.ui.components.EmptyState
import com.first.fileexplorer.ui.components.LocalImage
import com.first.fileexplorer.ui.components.SectionHeader
import com.first.fileexplorer.ui.components.TabScaffold
import com.first.fileexplorer.util.NovelParser
import com.first.fileexplorer.util.formatDate

@Composable
fun HomeScreen(actions: AppActions) {
    val images = LibraryRepository.imageItems()
    val texts = LibraryRepository.textItems()
    val albums = LibraryRepository.albums
    val comics = LibraryRepository.comics

    TabScaffold(Screen.Home, actions) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                TopAppBar(
                    title = {
                        Column {
                            Text("我的资源管理器", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "照片 · 文字 · 图片集 · 漫画",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = actions.capture) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "拍摄")
                        }
                        IconButton(onClick = { actions.navigate(Screen.Settings) }) {
                            Icon(Icons.Default.Settings, contentDescription = "设置")
                        }
                    },
                )
            }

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
                        Text("随手收好每一个灵感", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "导入照片、写一段文字，再用小说或漫画的方式重新阅读。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        Row(
                            Modifier.padding(top = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            androidx.compose.material3.FilledTonalButton(onClick = actions.capture) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Text("  拍一张", style = MaterialTheme.typography.labelLarge)
                            }
                            androidx.compose.material3.OutlinedButton(onClick = { actions.navigate(Screen.TextEditor()) }) {
                                Icon(Icons.Default.Edit, contentDescription = null)
                                Text("  写一段", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatCard("${images.size}", "张图片", Modifier.weight(1f))
                    StatCard("${texts.size}", "篇文本", Modifier.weight(1f))
                    StatCard("${albums.size}", "个图集", Modifier.weight(1f))
                    StatCard("${comics.size}", "部漫画", Modifier.weight(1f))
                }
            }

            item { SectionHeader("快捷操作") }
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickAction("导入图片", Icons.Default.Image, actions.pickImages, Modifier.weight(1f))
                    QuickAction("导入文本", Icons.Default.Edit, actions.pickText, Modifier.weight(1f))
                    QuickAction("新建图集", Icons.Default.Add, {
                        actions.navigate(Screen.Albums)
                    }, Modifier.weight(1f))
                }
            }

            item {
                SectionHeader(
                    "最近图片",
                    "查看全部",
                    { actions.switchTab(Screen.Library) },
                )
            }
            if (images.isEmpty()) {
                item {
                    EmptyState(
                        glyph = "▧",
                        title = "还没有图片",
                        description = "拍摄或从相册导入照片，之后就能做图片集和漫画了。",
                        actionText = "导入图片",
                        onAction = actions.pickImages,
                    )
                }
            } else {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(images.take(8)) { image ->
                            val index = images.indexOf(image)
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                onClick = { actions.navigate(Screen.ImageViewer(images.map { it.id }, index)) },
                            ) {
                                Box {
                                    LocalImage(
                                        image.path,
                                        Modifier
                                            .width(110.dp)
                                            .aspectRatio(0.85f),
                                    )
                                    Text(
                                        image.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp),
                                        color = androidx.compose.ui.graphics.Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    "继续阅读",
                    "管理文本",
                    { actions.switchTab(Screen.Library) },
                )
            }
            if (texts.isEmpty()) {
                item {
                    EmptyState(
                        glyph = "✎",
                        title = "还没有文本",
                        description = "写一段随手记，就能用小说阅读器舒服地看。",
                        actionText = "写一段文字",
                        onAction = { actions.navigate(Screen.TextEditor()) },
                    )
                }
            } else {
                items(texts.take(4)) { text -> TextPreviewCard(text, actions) }
            }

            item {
                androidx.compose.material3.TextButton(
                    onClick = { actions.navigate(Screen.Comics) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    androidx.compose.material3.Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Text("  用照片做一部漫画")
                }
            }
        }
    }
}

@Composable
private fun StatCard(number: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(number, style = MaterialTheme.typography.titleLarge)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(onClick = onClick, modifier = modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun TextPreviewCard(text: ResourceItem, actions: AppActions) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        onClick = { actions.navigate(Screen.NovelReader(text.id)) },
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(text.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text.text.replace(Regex("\\s+"), " ").take(60),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                "${NovelParser.wordCount(text.text)} 字 · ${formatDate(text.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
