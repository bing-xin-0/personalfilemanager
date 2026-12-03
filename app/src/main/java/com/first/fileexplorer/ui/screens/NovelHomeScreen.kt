package com.first.fileexplorer.ui.screens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.ui.components.WorkHome
import com.first.fileexplorer.util.NovelParser

/**
 * 小说作品首页：封面取第一张插图（没有则用首字占位），没有手写简介时用正文开头自动生成。
 */
@Composable
fun NovelHomeScreen(actions: AppActions, itemId: String) {
    val item = LibraryRepository.item(itemId)
    if (item == null) {
        AlertDialog(
            onDismissRequest = actions.back,
            title = { Text("文本不存在") },
            confirmButton = { TextButton(onClick = actions.back) { Text("返回") } },
        )
        return
    }
    val chapters = remember(item.text) { NovelParser.parse(item.text) }
    val coverPath = remember(item.imageIds) {
        item.imageIds.firstOrNull()?.let { LibraryRepository.item(it)?.path }
    }
    val badges = remember(item.text, item.imageIds.size) {
        listOf(
            "${NovelParser.wordCount(item.text)} 字",
            "${chapters.size} 章",
            "${item.imageIds.size} 张插图",
        )
    }
    val intro = remember(item.intro, item.text) {
        item.intro.ifBlank { NovelParser.excerpt(item.text) }
    }
    WorkHome(
        title = item.name,
        category = "小说",
        coverPath = coverPath,
        coverGlyph = item.name.take(1).ifBlank { "文" },
        badges = badges,
        intro = intro,
        actionLabel = "开始阅读",
        onStart = { actions.navigate(Screen.NovelReader(item.id)) },
        onEdit = { actions.navigate(Screen.TextEditor(item.id)) },
        onBack = actions.back,
    )
}
