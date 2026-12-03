@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.first.fileexplorer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Rotate90DegreesCcw
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.first.fileexplorer.data.Comic
import com.first.fileexplorer.data.ComicEffect
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.data.ReadingDirection
import com.first.fileexplorer.data.ResourceItem
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.ui.components.ConfirmDialog
import com.first.fileexplorer.ui.components.ImagePickerDialog
import com.first.fileexplorer.ui.components.LightSystemBarIcons
import com.first.fileexplorer.ui.components.LocalImage
import com.first.fileexplorer.ui.components.NameDialog
import com.first.fileexplorer.ui.components.RotatedFitImage
import com.first.fileexplorer.ui.components.TabScaffold
import com.first.fileexplorer.ui.components.rotatedAspectRatio
import com.first.fileexplorer.util.ComicChapter
import com.first.fileexplorer.util.buildChapters
import com.first.fileexplorer.util.chapterIndexOf
import com.first.fileexplorer.util.chaptersFor
import com.first.fileexplorer.util.comicColorFilter
import com.first.fileexplorer.util.rememberLocalImage
import kotlinx.coroutines.launch

@Composable
fun ComicsScreen(actions: AppActions) {
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Comic?>(null) }
    var query by remember { mutableStateOf("") }
    val comics = LibraryRepository.comics.filter { it.name.contains(query.trim(), true) }

    TabScaffold(Screen.Features, actions) { padding ->
        Scaffold(
            modifier = Modifier.padding(padding),
            topBar = {
                TopAppBar(
                    title = {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("搜索漫画名称") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    actions = {
                        IconButton(onClick = { creating = true }) {
                            Icon(Icons.Default.Add, contentDescription = "新建漫画")
                        }
                    },
                )
            },
            floatingActionButton = {
                androidx.compose.material3.FloatingActionButton(onClick = { creating = true }) {
                    Icon(Icons.Default.Add, contentDescription = "新建漫画")
                }
            },
        ) { inner ->
            if (comics.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(inner)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("◧", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        if (query.isBlank()) "把照片排成一部漫画" else "没有找到匹配的漫画",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        if (query.isBlank())
                            "选择拍摄的照片，调整分镜顺序，再加上黑白或高对比效果，就能像看漫画一样翻页。"
                        else "换个关键词试试。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = { creating = true }) { Text("新建漫画") }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(inner),
                ) {
                    gridItems(comics, key = { it.id }) { comic ->
                        ComicCard(
                            comic = comic,
                            cover = LibraryRepository.item(comic.panelIds.firstOrNull().orEmpty()),
                            onClick = { actions.navigate(Screen.ComicHome(comic.id)) },
                            onDelete = { deleting = comic },
                        )
                    }
                }
            }
        }
    }

    if (creating) {
        NameDialog(
            title = "新建漫画",
            label = "漫画名称",
            onConfirm = { name ->
                val comic = LibraryRepository.createComic(name, emptyList())
                actions.navigate(Screen.ComicDetail(comic.id))
            },
            onDismiss = { creating = false },
        )
    }
    deleting?.let { comic ->
        ConfirmDialog(
            title = "删除漫画",
            message = "确定删除《${comic.name}》吗？分镜中的照片不会删除。",
            onConfirm = { LibraryRepository.deleteComic(comic.id); actions.toast("已删除漫画") },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun ComicCard(
    comic: Comic,
    cover: ResourceItem?,
    onClick: () -> Unit,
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
                        .aspectRatio(0.8f),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.8f)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) { Text("◧", style = MaterialTheme.typography.titleLarge) }
            }
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(10.dp),
            ) {
                Text(comic.name, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1)
                Text(
                    "${comic.panelIds.size} 格 · ${if (comic.direction == ReadingDirection.VERTICAL) "下滑" else "横翻"} · ${
                        when (comic.effect) {
                            ComicEffect.ORIGINAL -> "原图"
                            ComicEffect.MONOCHROME -> "黑白"
                            ComicEffect.INK -> "高对比"
                        }
                    }",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Icon(Icons.Default.Delete, contentDescription = "删除", tint = Color.White)
            }
        }
    }
}

@Composable
fun ComicDetailScreen(actions: AppActions, comicId: String) {
    val comic = LibraryRepository.comic(comicId)
    if (comic == null) {
        AlertDialog(
            onDismissRequest = actions.back,
            title = { Text("漫画不存在") },
            confirmButton = { TextButton(onClick = actions.back) { Text("返回") } },
        )
        return
    }
    var name by remember(comicId) { mutableStateOf(comic.name) }
    var intro by remember(comicId) { mutableStateOf(comic.intro) }
    var picking by remember { mutableStateOf(false) }
    // 手动分章时记录正在往哪一章添加图片。
    var pickingChapter by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var editingPages by remember { mutableStateOf(false) }
    // 手动分章时被收起的章节索引：大章节收起后不用一路滑过所有图片就能到达下一章。
    val collapsedChapters = remember(comicId) { mutableStateListOf<Int>() }
    val collapsedNow = collapsedChapters.toSet()

    fun saveMeta() {
        LibraryRepository.updateComic(comic.id, name = name, intro = intro)
    }

    // 系统返回同样保存名称与简介，避免编辑后按返回丢失。
    BackHandler { saveMeta(); actions.back() }
    val panels = LibraryRepository.itemsByIds(comic.panelIds)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("编辑漫画") },
                navigationIcon = {
                    IconButton(onClick = { saveMeta(); actions.back() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        saveMeta()
                        actions.navigate(Screen.ComicReader(comic.id))
                    }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "阅读")
                    }
                },
            )
        },
    ) { padding ->
        // 整个编辑页放进一个可滚动列表：内容再多也能滚到最底部的删除入口。
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        ) {
            item("meta") {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("漫画名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = intro,
                        onValueChange = { intro = it },
                        label = { Text("简介") },
                        placeholder = { Text("会显示在作品首页，可以留空") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                    )
                    Text("阅读方向", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = comic.direction == ReadingDirection.VERTICAL,
                            onClick = { LibraryRepository.updateComic(comic.id, direction = ReadingDirection.VERTICAL) },
                            label = { Text("纵向下滑") },
                        )
                        FilterChip(
                            selected = comic.direction == ReadingDirection.HORIZONTAL,
                            onClick = { LibraryRepository.updateComic(comic.id, direction = ReadingDirection.HORIZONTAL) },
                            label = { Text("横向翻页") },
                        )
                    }
                    // 无框版只对纵向阅读有意义：上下分镜紧贴，去掉缝隙和边框。
                    if (comic.direction == ReadingDirection.VERTICAL) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("无框版", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "上下图片紧贴，没有缝隙和边框",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = comic.seamless,
                                onCheckedChange = { LibraryRepository.updateComic(comic.id, seamless = it) },
                            )
                        }
                    }
                    Text("画面效果", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ComicEffect.entries.forEach { effect ->
                            FilterChip(
                                selected = comic.effect == effect,
                                onClick = { LibraryRepository.updateComic(comic.id, effect = effect) },
                                label = {
                                    Text(
                                        when (effect) {
                                            ComicEffect.ORIGINAL -> "原图"
                                            ComicEffect.MONOCHROME -> "黑白"
                                            ComicEffect.INK -> "高对比"
                                        },
                                    )
                                },
                            )
                        }
                    }
                    Text("分章", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp))
                    if (comic.chapterSizes.isEmpty()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (comic.pagesPerChapter > 0) {
                                    "按页数自动 · 每章 ${comic.pagesPerChapter} 页，共 ${buildChapters(panels.size, comic.pagesPerChapter).size} 章"
                                } else {
                                    "未分章，整篇作为一章"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { editingPages = true }) { Text("每章页数") }
                        }
                        TextButton(onClick = { LibraryRepository.enableManualChapters(comic.id) }) {
                            Text("改为按章节添加")
                        }
                    } else {
                        val chapterCount = comic.chapterSizes.size
                        val allCollapsed = (0 until chapterCount).all { it in collapsedNow }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "按章节添加 · 共 $chapterCount 章",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    if (allCollapsed) "已全部收起" else "点章节标题可收起",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                )
                            }
                            TextButton(
                                onClick = {
                                    if (allCollapsed) {
                                        collapsedChapters.clear()
                                    } else {
                                        collapsedChapters.clear()
                                        collapsedChapters.addAll(0 until chapterCount)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Text(
                                    if (allCollapsed) "全部展开" else "全部收起",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            TextButton(
                                onClick = { LibraryRepository.disableManualChapters(comic.id) },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Text("改为按页数", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "分镜顺序（共 ${panels.size} 格）",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                LibraryRepository.reversePanels(comic.id)
                                actions.toast("已倒序排列，再次点击可恢复")
                            },
                            enabled = panels.size > 1,
                        ) {
                            Icon(
                                Icons.Default.SwapVert,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("  一键倒序")
                        }
                    }
                    if (comic.chapterSizes.isEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { picking = true },
                                modifier = Modifier.weight(1f),
                            ) { Text("从资源库选择") }
                            FilledTonalButton(
                                onClick = {
                                    actions.importImagesFor("comic") { ids ->
                                        if (ids.isEmpty()) return@importImagesFor
                                        LibraryRepository.addPanels(comic.id, ids)
                                        actions.toast("已导入 ${ids.size} 格分镜")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Text("  直接导入图片")
                            }
                        }
                    }
                }
            }
            if (comic.chapterSizes.isNotEmpty()) {
                // 手动分章：按章节分组显示，每章都能单独添加图片。
                var offset = 0
                comic.chapterSizes.forEachIndexed { chapterIndex, size ->
                    val chapterPanels = if (offset >= panels.size) {
                        emptyList()
                    } else {
                        panels.subList(offset, (offset + size).coerceAtMost(panels.size))
                    }
                    offset += size
                    val collapsed = chapterIndex in collapsedNow
                    item("chapter-$chapterIndex") {
                        ChapterHeader(
                            chapterIndex = chapterIndex,
                            pageCount = chapterPanels.size,
                            collapsed = collapsed,
                            canRemove = comic.chapterSizes.size > 1,
                            onToggle = {
                                if (!collapsedChapters.remove(chapterIndex)) {
                                    collapsedChapters.add(chapterIndex)
                                }
                            },
                            onPick = { pickingChapter = chapterIndex },
                            onImport = {
                                actions.importImagesFor("comic-chapter-$chapterIndex") { ids ->
                                    if (ids.isEmpty()) return@importImagesFor
                                    LibraryRepository.addPanelsToChapter(comic.id, chapterIndex, ids)
                                    actions.toast("已添加 ${ids.size} 页到第 ${chapterIndex + 1} 章")
                                }
                            },
                            onRemove = {
                                // 删章后后面的章节索引整体前移，收起状态一起跟着调整。
                                collapsedChapters.remove(chapterIndex)
                                for (i in collapsedChapters.indices) {
                                    if (collapsedChapters[i] > chapterIndex) collapsedChapters[i] -= 1
                                }
                                LibraryRepository.removeChapter(comic.id, chapterIndex)
                            },
                        )
                    }
                    // 收起的章节不再渲染图片项，列表长度立刻变短，能直接滑到下一章。
                    if (!collapsed) {
                        listItems(chapterPanels, key = { it.id }) { panel ->
                            val indexInChapter = chapterPanels.indexOfFirst { it.id == panel.id }
                            PanelCard(
                                panel = panel,
                                indexLabel = indexInChapter + 1,
                                canMoveUp = indexInChapter > 0,
                                canMoveDown = indexInChapter < chapterPanels.lastIndex,
                                onMoveUp = { LibraryRepository.movePanel(comic.id, panel.id, -1) },
                                onMoveDown = { LibraryRepository.movePanel(comic.id, panel.id, 1) },
                                onRemove = { LibraryRepository.removePanel(comic.id, panel.id) },
                            )
                        }
                    }
                }
                item("add-chapter") {
                    OutlinedButton(
                        onClick = { LibraryRepository.addChapter(comic.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("  添加新章节")
                    }
                }
            } else if (panels.isEmpty()) {
                item("empty") {
                    Text(
                        "还没有分镜，添加照片后就可以开始阅读了。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                    )
                }
            } else {
                listItems(panels, key = { it.id }) { panel ->
                    val index = comic.panelIds.indexOf(panel.id)
                    PanelCard(
                        panel = panel,
                        indexLabel = index + 1,
                        canMoveUp = index > 0,
                        canMoveDown = index < panels.lastIndex,
                        onMoveUp = { LibraryRepository.movePanel(comic.id, panel.id, -1) },
                        onMoveDown = { LibraryRepository.movePanel(comic.id, panel.id, 1) },
                        onRemove = { LibraryRepository.removePanel(comic.id, panel.id) },
                    )
                }
            }
            item("delete") {
                TextButton(
                    onClick = { deleting = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                ) { Text("删除这部漫画", color = MaterialTheme.colorScheme.error) }
            }
        }
    }

    if (picking) {
        ImagePickerDialog(
            images = LibraryRepository.imageItems(),
            title = "添加分镜",
            onConfirm = { ids ->
                LibraryRepository.addPanels(comic.id, ids)
                actions.toast("已添加 ${ids.size} 格")
            },
            onDismiss = { picking = false },
        )
    }
    pickingChapter?.let { chapterIndex ->
        ImagePickerDialog(
            images = LibraryRepository.imageItems(),
            title = "添加到第 ${chapterIndex + 1} 章",
            onConfirm = { ids ->
                LibraryRepository.addPanelsToChapter(comic.id, chapterIndex, ids)
                if (ids.isNotEmpty()) actions.toast("已添加 ${ids.size} 页")
                pickingChapter = null
            },
            onDismiss = { pickingChapter = null },
        )
    }
    if (deleting) {
        ConfirmDialog(
            title = "删除漫画",
            message = "确定删除《${comic.name}》吗？照片本身会保留。",
            onConfirm = { LibraryRepository.deleteComic(comic.id); actions.back() },
            onDismiss = { deleting = false },
        )
    }
    if (editingPages) {
        PagesPerChapterDialog(
            initial = comic.pagesPerChapter,
            totalPages = panels.size,
            onConfirm = { pages ->
                LibraryRepository.updateComic(comic.id, pagesPerChapter = pages)
                editingPages = false
            },
            onDismiss = { editingPages = false },
        )
    }
}

/** 手动分章时每章的标题行：点击收起 / 展开，右侧是资源库、拍摄导入与删除本章。 */
@Composable
private fun ChapterHeader(
    chapterIndex: Int,
    pageCount: Int,
    collapsed: Boolean,
    canRemove: Boolean,
    onToggle: () -> Unit,
    onPick: () -> Unit,
    onImport: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (collapsed) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onToggle)
            .padding(start = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (collapsed) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
            contentDescription = if (collapsed) "展开本章" else "收起本章",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(
            Modifier
                .weight(1f)
                .padding(start = 4.dp),
        ) {
            Text("第 ${chapterIndex + 1} 章", style = MaterialTheme.typography.labelLarge)
            Text(
                buildString {
                    append(if (pageCount == 0) "还没有图片" else "$pageCount 页")
                    if (collapsed) append(" · 已收起")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onPick) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = "从资源库添加")
        }
        IconButton(onClick = onImport) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "拍摄或导入")
        }
        IconButton(onClick = onRemove, enabled = canRemove) {
            Icon(
                Icons.Default.Delete,
                contentDescription = "删除本章",
                tint = if (canRemove) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
            )
        }
    }
}

/** 编辑页里的一格分镜：缩略图、序号与上移 / 下移 / 移除。 */
@Composable
private fun PanelCard(
    panel: ResourceItem,
    indexLabel: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            LocalImage(
                panel.path,
                Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Text(
                "$indexLabel. ${panel.name}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                maxLines = 2,
            )
            IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "上移")
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "下移")
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Delete, contentDescription = "移除")
            }
        }
    }
}

@Composable
fun ComicReaderScreen(actions: AppActions, comicId: String) {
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
    val vertical = comic.direction == ReadingDirection.VERTICAL
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val currentIndex = listState.firstVisibleItemIndex.coerceIn(0, panels.lastIndex.coerceAtLeast(0))
    val filter = comicColorFilter(comic.effect)
    // 横屏 = 整篇漫画统一顺时针旋转 90°，再点一次回到竖屏。
    val rotation = if (comic.landscape) 90 else 0
    val chapters = remember(panels.size, comic.pagesPerChapter, comic.chapterSizes) {
        chaptersFor(panels.size, comic.pagesPerChapter, comic.chapterSizes)
    }
    val chapterIndex = chapterIndexOf(currentIndex, chapters)
    val currentChapter = chapters.getOrNull(chapterIndex)
    val hasNextChapter = chapterIndex < chapters.lastIndex
    // 停在当前章节最后一页时，“下一格”变成“下一章”。
    val atChapterEnd = currentChapter != null && currentIndex >= currentChapter.end
    LightSystemBarIcons()

    // 查看器以覆盖层方式打开，返回时仍停留在原来的分镜位置。
    var viewingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var showChapters by rememberSaveable { mutableStateOf(false) }
    var editingPages by rememberSaveable { mutableStateOf(false) }

    fun toggleLandscape() {
        LibraryRepository.toggleComicLandscape(comic.id)
    }

    fun goTo(index: Int) {
        if (panels.isEmpty()) return
        scope.launch { listState.animateScrollToItem(index.coerceIn(panels.indices)) }
    }

    fun openViewer(panel: ResourceItem) {
        val index = panels.indexOfFirst { it.id == panel.id }
        if (index >= 0) viewingIndex = index
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color(0xFF101013),
            topBar = {
                androidx.compose.material3.TopAppBar(
                    colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF18181C),
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White,
                    ),
                    title = {
                        Column {
                            Text(
                                comic.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (panels.isEmpty()) {
                                    "还没有分镜"
                                } else {
                                    "第 ${currentIndex + 1} / ${panels.size} 格" +
                                        (if (comic.landscape) " · 横屏" else " · 竖屏") +
                                        (if (comic.seamless && vertical) " · 无框" else "")
                                },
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
                        IconButton(onClick = { toggleLandscape() }, enabled = panels.isNotEmpty()) {
                            Icon(
                                if (comic.landscape) {
                                    Icons.Default.Rotate90DegreesCcw
                                } else {
                                    Icons.Default.Rotate90DegreesCw
                                },
                                contentDescription = if (comic.landscape) "恢复竖屏" else "横屏查看",
                            )
                        }
                        IconButton(onClick = { actions.navigate(Screen.ComicDetail(comic.id)) }) {
                            Icon(Icons.Default.Edit, contentDescription = "编辑漫画")
                        }
                    },
                )
            },
            bottomBar = {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF18181C))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { goTo(currentIndex - 1) }, enabled = currentIndex > 0) {
                        Text(
                            "上一格",
                            color = if (currentIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
                        )
                    }
                    // 原来的提示文字位置改成章节入口，点开可选择章节或设置每章页数。
                    TextButton(onClick = { showChapters = true }, enabled = panels.isNotEmpty()) {
                        Text(
                            if (chapters.size > 1) "第 ${chapterIndex + 1}/${chapters.size} 章" else "章节",
                            color = if (panels.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                        Icon(
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = "选择章节",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    TextButton(
                        onClick = {
                            if (atChapterEnd && hasNextChapter) {
                                goTo(chapters[chapterIndex + 1].start)
                            } else {
                                goTo(currentIndex + 1)
                            }
                        },
                        enabled = currentIndex < panels.lastIndex,
                    ) {
                        Text(
                            if (atChapterEnd && hasNextChapter) "下一章" else "下一格",
                            color = if (currentIndex < panels.lastIndex) Color.White else Color.White.copy(alpha = 0.35f),
                        )
                    }
                }
            },
        ) { padding ->
            if (panels.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("◧", style = MaterialTheme.typography.headlineLarge, color = Color.White.copy(alpha = 0.5f))
                    Text("这部漫画还没有分镜", color = Color.White)
                    TextButton(onClick = { actions.navigate(Screen.ComicDetail(comic.id)) }) {
                        Text("去添加照片", color = Color.White)
                    }
                }
            } else if (vertical) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .background(Color.Black),
                    // 无框版上下紧贴，普通模式保留 4dp 呼吸感。
                    verticalArrangement = if (comic.seamless) Arrangement.Top else Arrangement.spacedBy(4.dp),
                ) {
                    listItems(panels, key = { it.id }) { panel ->
                        ComicPanel(
                            panel = panel,
                            filter = filter,
                            rotation = rotation,
                            fillViewport = false,
                            seamless = comic.seamless,
                            onClick = { openViewer(panel) },
                        )
                    }
                }
            } else {
                LazyRow(
                    state = listState,
                    flingBehavior = rememberSnapFlingBehavior(listState),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .background(Color.Black),
                ) {
                    listItems(panels, key = { it.id }) { panel ->
                        // 每一格占满整个可视区域，小图 / 横图会被居中放大，而不是贴在上方留白。
                        Box(Modifier.fillParentMaxSize()) {
                            ComicPanel(
                                panel = panel,
                                filter = filter,
                                rotation = rotation,
                                fillViewport = true,
                                onClick = { openViewer(panel) },
                            )
                        }
                    }
                }
            }
        }

        val viewing = viewingIndex
        if (viewing != null && panels.isNotEmpty()) {
            ComicViewerScreen(
                comicId = comic.id,
                startIndex = viewing,
                onClose = { viewingIndex = null },
            )
        }
    }

    if (showChapters) {
        ChapterDialog(
            chapters = chapters,
            currentPage = currentIndex,
            pagesPerChapter = comic.pagesPerChapter,
            manual = comic.chapterSizes.isNotEmpty(),
            onSelect = { page -> showChapters = false; goTo(page) },
            onEditPages = { showChapters = false; editingPages = true },
            onDismiss = { showChapters = false },
        )
    }
    if (editingPages) {
        PagesPerChapterDialog(
            initial = comic.pagesPerChapter,
            totalPages = panels.size,
            onConfirm = { pages ->
                LibraryRepository.updateComic(comic.id, pagesPerChapter = pages)
                editingPages = false
                showChapters = true
            },
            onDismiss = {
                editingPages = false
                showChapters = true
            },
        )
    }
}

/** 章节选择：列出每章页码范围，当前章节高亮，可直接跳转。 */
@Composable
private fun ChapterDialog(
    chapters: List<ComicChapter>,
    currentPage: Int,
    pagesPerChapter: Int,
    manual: Boolean,
    onSelect: (Int) -> Unit,
    onEditPages: () -> Unit,
    onDismiss: () -> Unit,
) {
    val current = chapterIndexOf(currentPage, chapters)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("章节") },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when {
                            manual -> "按章节添加 · 共 ${chapters.size} 章"
                            pagesPerChapter > 0 -> "每章 $pagesPerChapter 页 · 共 ${chapters.size} 章"
                            else -> "未分章 · 全篇 ${chapters.sumOf { it.pageCount }} 页"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (!manual) {
                        TextButton(onClick = onEditPages) { Text("每章页数") }
                    }
                }
                LazyColumn(Modifier.heightIn(max = (chapters.size * 44).coerceIn(44, 320).dp)) {
                    chapters.forEachIndexed { index, chapter ->
                        item(key = chapter.start) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (index == current) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable { onSelect(chapter.start) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "第 ${index + 1} 章",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (index == current) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "第 ${chapter.start + 1}–${chapter.end + 1} 页",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

/** 设定每章页数，留空或 0 表示不分章。 */
@Composable
private fun PagesPerChapterDialog(
    initial: Int,
    totalPages: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(if (initial > 0) initial.toString() else "") }
    val pages = text.toIntOrNull()?.coerceIn(0, 999) ?: 0
    val chapterCount = buildChapters(totalPages, pages).size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("每章页数") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter { it.isDigit() }.take(3) },
                    label = { Text("页数") },
                    placeholder = { Text("留空表示不分章") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    if (pages > 0) {
                        "共 $totalPages 页，将分成 $chapterCount 章"
                    } else {
                        "不分章，整篇作为一章"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(pages) }) { Text("确定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun ComicPanel(
    panel: ResourceItem,
    filter: androidx.compose.ui.graphics.ColorFilter?,
    rotation: Int,
    fillViewport: Boolean,
    seamless: Boolean = false,
    onClick: () -> Unit,
) {
    val image = rememberLocalImage(panel.path, if (fillViewport) 2048 else 1600)
    val bitmap = image.bitmap
    // 无框版：去掉边框和内边距，让相邻分镜的画面直接相接。
    val framed = !fillViewport && !seamless
    Box(
        Modifier
            .then(
                if (fillViewport) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (bitmap != null) {
                                Modifier.aspectRatio(rotatedAspectRatio(bitmap, rotation))
                            } else {
                                Modifier.heightIn(min = 220.dp)
                            },
                        )
                },
            )
            .background(Color(0xFF08080A))
            .then(if (framed) Modifier.border(1.dp, Color(0xFF2A2A30)) else Modifier)
            .then(if (framed) Modifier.padding(6.dp) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            RotatedFitImage(
                bitmap = bitmap,
                rotation = rotation,
                contentDescription = panel.name,
                modifier = Modifier.fillMaxSize(),
                colorFilter = filter,
            )
        } else {
            Text(
                if (image.failed) "原图不可用" else "加载中…",
                color = Color.White.copy(alpha = 0.5f),
            )
        }
    }
}
