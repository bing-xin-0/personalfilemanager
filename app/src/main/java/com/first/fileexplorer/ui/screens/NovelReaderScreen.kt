package com.first.fileexplorer.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.ui.AppActions
import com.first.fileexplorer.ui.Screen
import com.first.fileexplorer.util.NovelParser
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class ReaderTheme { PAPER, WHITE, NIGHT }

@Composable
fun NovelReaderScreen(actions: AppActions, itemId: String) {
    val item = LibraryRepository.item(itemId)
    if (item == null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = actions.back,
            title = { Text("文本不存在") },
            confirmButton = { TextButton(onClick = actions.back) { Text("返回") } },
        )
        return
    }

    val chapters = remember(item.text) { NovelParser.parse(item.text) }
    var chapterIndex by remember { mutableIntStateOf(0) }
    var fontSize by remember { mutableStateOf(20f) }
    var theme by remember { mutableStateOf(ReaderTheme.PAPER) }
    var settingsOpen by remember { mutableStateOf(false) }
    var chapterMenuOpen by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    // edge-to-edge 下正文铺满屏幕，状态栏图标明暗需跟随阅读主题，退出时还原。
    val view = LocalView.current
    DisposableEffect(theme) {
        val controller = (view.context as? Activity)?.let { activity ->
            WindowCompat.getInsetsController(activity.window, view)
        }
        val previousLightStatusBars = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = theme != ReaderTheme.NIGHT
        onDispose {
            if (previousLightStatusBars != null) {
                controller?.isAppearanceLightStatusBars = previousLightStatusBars
            }
        }
    }

    LaunchedEffect(chapterIndex) { scrollState.scrollTo(0) }

    val background = when (theme) {
        ReaderTheme.PAPER -> Color(0xFFF6F0E3)
        ReaderTheme.WHITE -> Color(0xFFFFFFFF)
        ReaderTheme.NIGHT -> Color(0xFF18191D)
    }
    val foreground = when (theme) {
        ReaderTheme.NIGHT -> Color(0xFFD9D6CE)
        else -> Color(0xFF302B24)
    }
    val secondary = foreground.copy(alpha = 0.62f)
    val chapter = chapters[chapterIndex.coerceIn(chapters.indices)]
    val safeChapterIndex = chapterIndex.coerceIn(chapters.indices)
    val progress = if (chapters.size > 1) (safeChapterIndex + 1f) / chapters.size else 1f

    Box(
        Modifier
            .fillMaxSize()
            .background(background)
            .systemBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = actions.back) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = foreground)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        item.name,
                        color = foreground,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${NovelParser.wordCount(item.text)} 字 · ${chapters.size} 章",
                        color = secondary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                IconButton(onClick = { actions.navigate(Screen.TextEditor(item.id)) }) {
                    Icon(Icons.Default.Edit, contentDescription = "编辑", tint = foreground)
                }
                Box {
                    IconButton(onClick = { chapterMenuOpen = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "目录与设置", tint = foreground)
                    }
                    DropdownMenu(
                        expanded = chapterMenuOpen,
                        onDismissRequest = { chapterMenuOpen = false },
                    ) {
                        chapters.forEachIndexed { index, chapterItem ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        chapterItem.title,
                                        color = if (index == safeChapterIndex) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                onClick = { chapterIndex = index; chapterMenuOpen = false },
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = secondary.copy(alpha = 0.2f),
            )

            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 28.dp, vertical = 24.dp),
            ) {
                Text(
                    chapter.title,
                    color = foreground,
                    fontFamily = FontFamily.Serif,
                    fontSize = (fontSize + 4).sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 22.dp),
                )

                val illustrations = LibraryRepository.itemsByIds(item.imageIds)
                // 旧数据没有内嵌标记时，仍把插图放在开头，避免丢失。
                if (!NovelParser.hasInlineImages(item.text) && illustrations.isNotEmpty()) {
                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp),
                    ) {
                        items(
                            illustrations,
                            key = { it.id },
                        ) { illustration ->
                            androidx.compose.material3.Card(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                onClick = {
                                    actions.navigate(
                                        Screen.ImageViewer(
                                            illustrations.map { it.id },
                                            illustrations.indexOf(illustration),
                                        ),
                                    )
                                },
                            ) {
                                com.first.fileexplorer.ui.components.LocalImage(
                                    illustration.path,
                                    Modifier
                                        .width(128.dp)
                                        .height(92.dp),
                                )
                            }
                        }
                    }
                }

                chapter.blocks.forEach { block ->
                    when (block) {
                        is com.first.fileexplorer.util.NovelBlock.Text -> Text(
                            text = "\u00A0\u00A0\u00A0\u00A0${block.value}",
                            color = foreground,
                            fontFamily = FontFamily.Serif,
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize * 1.85f).sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                        )

                        is com.first.fileexplorer.util.NovelBlock.Image -> {
                            val image = LibraryRepository.item(block.id)
                            if (image != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    androidx.compose.material3.Card(
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                        onClick = {
                                            actions.navigate(
                                                Screen.ImageViewer(
                                                    listOf(image.id),
                                                    0,
                                                ),
                                            )
                                        },
                                    ) {
                                        com.first.fileexplorer.ui.components.LocalImage(
                                            image.path,
                                            Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 360.dp),
                                            maxDimension = 1400,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                        )
                                    }
                                    Text(
                                        "插图 · 点击放大",
                                        color = secondary,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(40.dp))
            }

            if (settingsOpen) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(background)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    HorizontalDivider(color = secondary.copy(alpha = 0.25f))
                    Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("字号", color = secondary, style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = fontSize,
                            onValueChange = { fontSize = it },
                            valueRange = 14f..32f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary),
                        )
                        Text("${fontSize.roundToInt()}", color = secondary, style = MaterialTheme.typography.labelMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReaderTheme.entries.forEach { option ->
                            FilterChip(
                                selected = theme == option,
                                onClick = { theme = option },
                                label = {
                                    Text(
                                        when (option) {
                                            ReaderTheme.PAPER -> "纸色"
                                            ReaderTheme.WHITE -> "纯白"
                                            ReaderTheme.NIGHT -> "夜间"
                                        },
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(),
                            )
                        }
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .background(background)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { chapterIndex = (safeChapterIndex - 1).coerceAtLeast(0) },
                    enabled = safeChapterIndex > 0,
                ) { Text("上一章", color = if (safeChapterIndex > 0) foreground else secondary) }
                TextButton(
                    onClick = {
                        scope.launch {
                            val target = (scrollState.value + scrollState.viewportSize * 0.82f)
                                .roundToInt()
                                .coerceAtMost(scrollState.maxValue)
                            scrollState.animateScrollTo(target)
                        }
                    },
                ) { Text("翻页 ↓", color = foreground) }
                TextButton(onClick = { settingsOpen = !settingsOpen }) {
                    Text("排版", color = foreground)
                }
                TextButton(
                    onClick = { chapterIndex = (safeChapterIndex + 1).coerceAtMost(chapters.lastIndex) },
                    enabled = safeChapterIndex < chapters.lastIndex,
                ) {
                    Text(
                        "下一章",
                        color = if (safeChapterIndex < chapters.lastIndex) foreground else secondary,
                    )
                }
            }
        }
    }
}
