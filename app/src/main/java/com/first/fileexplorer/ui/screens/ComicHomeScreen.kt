package com.first.fileexplorer.ui.screens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.first.fileexplorer.data.ComicEffect
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.data.ReadingDirection
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.ui.components.WorkHome
import com.first.fileexplorer.util.chaptersFor

/**
 * 漫画作品首页：先看封面、简介和分章信息，再决定是否开始观看。
 */
@Composable
fun ComicHomeScreen(actions: AppActions, comicId: String) {
    val comic = LibraryRepository.comic(comicId)
    if (comic == null) {
        AlertDialog(
            onDismissRequest = actions.back,
            title = { Text("漫画不存在") },
            confirmButton = { TextButton(onClick = actions.back) { Text("返回") } },
        )
        return
    }
    val panels = LibraryRepository.itemsByIds(comic.panelIds)
    val chapters = chaptersFor(panels.size, comic.pagesPerChapter, comic.chapterSizes)
    val badges = buildList {
        add("${panels.size} 格")
        add(
            when {
                comic.chapterSizes.isNotEmpty() ->
                    if (chapters.isEmpty()) "手动分章" else "${chapters.size} 章 · 手动"
                comic.pagesPerChapter > 0 -> "${chapters.size} 章"
                else -> "未分章"
            },
        )
        add(if (comic.direction == ReadingDirection.VERTICAL) "纵向下滑" else "横向翻页")
        if (comic.direction == ReadingDirection.VERTICAL && comic.seamless) add("无框")
        add(
            when (comic.effect) {
                ComicEffect.ORIGINAL -> "原图"
                ComicEffect.MONOCHROME -> "黑白"
                ComicEffect.INK -> "高对比"
            },
        )
    }
    WorkHome(
        title = comic.name,
        category = "漫画",
        coverPath = panels.firstOrNull()?.path,
        coverGlyph = "◧",
        badges = badges,
        intro = comic.intro,
        actionLabel = if (panels.isEmpty()) "去添加分镜" else "开始观看",
        onStart = {
            actions.navigate(
                if (panels.isEmpty()) Screen.ComicDetail(comic.id) else Screen.ComicReader(comic.id),
            )
        },
        onEdit = { actions.navigate(Screen.ComicDetail(comic.id)) },
        onBack = actions.back,
    )
}
