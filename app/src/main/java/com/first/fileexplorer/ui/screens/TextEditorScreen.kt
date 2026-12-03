@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.first.fileexplorer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.ui.components.ImagePickerDialog
import com.first.fileexplorer.ui.components.LocalImage
import com.first.fileexplorer.util.NovelParser

@Composable
fun TextEditorScreen(actions: AppActions, itemId: String?) {
    val existing = itemId?.let { LibraryRepository.item(it) }
    var title by remember(itemId) { mutableStateOf(existing?.name ?: "") }
    var contentField by remember(itemId) {
        mutableStateOf(TextFieldValue(existing?.text ?: ""))
    }
    var imageIds by remember(itemId) { mutableStateOf(existing?.imageIds ?: emptyList()) }
    var intro by remember(itemId) { mutableStateOf(existing?.intro ?: "") }
    var showLibraryPicker by remember { mutableStateOf(false) }

    fun insertImages(ids: List<String>) {
        if (ids.isEmpty()) return
        val field = contentField
        val start = field.selection.start.coerceIn(0, field.text.length)
        val end = field.selection.end.coerceIn(start, field.text.length)
        val insertion = buildString {
            ids.forEachIndexed { index, id ->
                if (index == 0 && start > 0 && !field.text.substring(0, start).endsWith("\n")) {
                    append('\n')
                }
                append("[[img:$id]]\n")
            }
        }
        val newText = field.text.substring(0, start) + insertion + field.text.substring(end)
        contentField = field.copy(
            text = newText,
            selection = TextRange(start + insertion.length),
        )
        imageIds = imageIds + ids
    }

    fun save(openReader: Boolean) {
        val id = if (existing != null) {
            LibraryRepository.updateText(existing.id, title, contentField.text, intro)
            existing.id
        } else {
            LibraryRepository.createText(title, contentField.text, intro).id
        }
        LibraryRepository.updateTextImages(id, imageIds)
        actions.toast("已保存")
        if (openReader) actions.navigate(Screen.NovelReader(id))
        else actions.back()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "写点什么" else "编辑文本") },
                navigationIcon = {
                    IconButton(onClick = actions.back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = { save(false) }) { Text("保存") }
                    IconButton(onClick = { save(true) }) {
                        Icon(Icons.Default.Check, contentDescription = "保存并阅读")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                // edge-to-edge 下软键盘不会压缩窗口，让内容随键盘上移，正文不会被挡住。
                .imePadding(),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("标题") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = intro,
                onValueChange = { intro = it },
                label = { Text("简介") },
                placeholder = { Text("会显示在作品首页，可以留空") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
            // 正文占满剩余高度，插图相关操作放到下方，键盘弹出时也能看到正在写的内容。
            OutlinedTextField(
                value = contentField,
                onValueChange = { contentField = it },
                label = { Text("正文") },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 10.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif),
            )
            Text(
                "${NovelParser.wordCount(contentField.text)} 字 · 保存后可在小说阅读器中观看",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            Text(
                "空行分段；写“第一章 ……”自动分章；把光标放到想放插图的位置再插入图片。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.padding(top = 8.dp)) {
                FilledTonalButton(
                    onClick = {
                        actions.importImagesFor("novel-insert") { insertImages(it) }
                    },
                ) { Text("光标处导入图片") }
                OutlinedButton(
                    onClick = { showLibraryPicker = true },
                    modifier = Modifier.padding(start = 8.dp),
                ) { Text("从资源库选图") }
            }
            if (imageIds.isNotEmpty()) {
                Text(
                    "已插入的插图（点 × 移除）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 6.dp),
                ) {
                    items(imageIds) { imageId ->
                        val image = LibraryRepository.item(imageId)
                        if (image != null) {
                            Box {
                                LocalImage(
                                    image.path,
                                    Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(22.dp),
                                    onClick = {
                                        imageIds = imageIds.filterNot { it == imageId }
                                        contentField = contentField.copy(
                                            text = contentField.text.replace("[[img:$imageId]]", ""),
                                        )
                                    },
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "移除插图",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            FilledTonalButton(
                onClick = { save(true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 16.dp),
            ) { Text("保存并用小说样式阅读") }
        }
    }

    if (showLibraryPicker) {
        ImagePickerDialog(
            images = LibraryRepository.imageItems(),
            title = "在光标处插入插图",
            onConfirm = { insertImages(it) },
            onDismiss = { showLibraryPicker = false },
        )
    }
}
