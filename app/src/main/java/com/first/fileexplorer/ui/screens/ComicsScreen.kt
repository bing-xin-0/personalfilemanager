@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.first.fileexplorer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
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
import com.first.fileexplorer.ui.components.TabScaffold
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
                            onClick = { actions.navigate(Screen.ComicDetail(comic.id)) },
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
    var picking by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val panels = LibraryRepository.itemsByIds(comic.panelIds)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("编辑漫画") },
                navigationIcon = {
                    IconButton(onClick = { LibraryRepository.updateComic(comic.id, name = name); actions.back() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        LibraryRepository.updateComic(comic.id, name = name)
                        actions.navigate(Screen.ComicReader(comic.id))
                    }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "阅读")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("漫画名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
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
            Text(
                "分镜顺序（共 ${panels.size} 格）",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            if (panels.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "还没有分镜，添加照片后就可以开始阅读了。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    listItems(panels, key = { it.id }) { panel ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                LocalImage(
                                    panel.path,
                                    Modifier
                                        .size(72.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                )
                                Text(
                                    "${comic.panelIds.indexOf(panel.id) + 1}. ${panel.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp),
                                    maxLines = 2,
                                )
                                IconButton(
                                    onClick = { LibraryRepository.movePanel(comic.id, panel.id, -1) },
                                    enabled = comic.panelIds.first() != panel.id,
                                ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "上移") }
                                IconButton(
                                    onClick = { LibraryRepository.movePanel(comic.id, panel.id, 1) },
                                    enabled = comic.panelIds.last() != panel.id,
                                ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "下移") }
                                IconButton(onClick = { LibraryRepository.removePanel(comic.id, panel.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "移除")
                                }
                            }
                        }
                    }
                }
            }
            TextButton(
                onClick = { deleting = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            ) { Text("删除这部漫画", color = MaterialTheme.colorScheme.error) }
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
    if (deleting) {
        ConfirmDialog(
            title = "删除漫画",
            message = "确定删除《${comic.name}》吗？照片本身会保留。",
            onConfirm = { LibraryRepository.deleteComic(comic.id); actions.back() },
            onDismiss = { deleting = false },
        )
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
    val panelIds = panels.map { it.id }
    val vertical = comic.direction == ReadingDirection.VERTICAL
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val currentIndex = listState.firstVisibleItemIndex.coerceIn(0, panels.lastIndex.coerceAtLeast(0))
    val filter = comicColorFilter(comic.effect)
    LightSystemBarIcons()
    // 查看器以覆盖层方式打开，返回时仍停留在原来的分镜位置。
    var viewingIndex by remember { mutableStateOf<Int?>(null) }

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
                            Text(comic.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (panels.isEmpty()) "还没有分镜" else "第 ${currentIndex + 1} / ${panels.size} 格",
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
                        IconButton(onClick = { actions.navigate(Screen.ComicDetail(comic.id)) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "编辑分镜")
                        }
                    },
                )
            },
            bottomBar = {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF18181C))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { goTo(currentIndex - 1) }, enabled = currentIndex > 0) {
                        Text("上一格", color = Color.White)
                    }
                    Text(
                        if (vertical) "点击图片可缩放查看" else "左右滑动翻页 · 点击图片可缩放",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    TextButton(onClick = { goTo(currentIndex + 1) }, enabled = currentIndex < panels.lastIndex) {
                        Text("下一格", color = Color.White)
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
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listItems(panels, key = { it.id }) { panel ->
                        ComicPanel(
                            panel = panel,
                            filter = filter,
                            fillViewport = false,
                            onClick = { openViewer(panel) },
                        )
                    }
                }
            } else {
                LazyRow(
                    state = listState,
                    reverseLayout = true,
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
                                fillViewport = true,
                                onClick = { openViewer(panel) },
                            )
                        }
                    }
                }
            }
        }

        val viewing = viewingIndex
        if (viewing != null && panelIds.isNotEmpty()) {
            BackHandler { viewingIndex = null }
            ImageViewerScreen(
                actions = actions,
                ids = panelIds,
                startIndex = viewing,
                onClose = { viewingIndex = null },
            )
        }
    }
}

@Composable
private fun ComicPanel(
    panel: ResourceItem,
    filter: androidx.compose.ui.graphics.ColorFilter?,
    fillViewport: Boolean,
    onClick: () -> Unit,
) {
    val image = rememberLocalImage(panel.path, if (fillViewport) 2048 else 1600)
    Box(
        Modifier
            .then(if (fillViewport) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .background(Color(0xFF08080A))
            .then(if (fillViewport) Modifier else Modifier.border(1.dp, Color(0xFF2A2A30)))
            .then(if (fillViewport) Modifier else Modifier.padding(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (image.bitmap != null) {
            Image(
                bitmap = image.bitmap,
                contentDescription = panel.name,
                modifier = if (fillViewport) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 600.dp)
                },
                contentScale = ContentScale.Fit,
                colorFilter = filter,
            )
        } else {
            Box(
                Modifier
                    .then(if (fillViewport) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                    .heightIn(min = 220.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (image.failed) "原图不可用" else "加载中…",
                    color = Color.White.copy(alpha = 0.5f),
                )
            }
        }
    }
}
