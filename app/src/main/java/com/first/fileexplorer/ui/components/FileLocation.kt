package com.first.fileexplorer.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.data.ResourceItem
import com.first.fileexplorer.util.formatSize

/**
 * 「文件位置」：分开说明应用内文件与手机存储中的原图，
 * 路径可以长按选择，也可以点右侧按钮一键复制。
 */
@Composable
fun ResourceLocationDialog(
    item: ResourceItem,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val location = remember(item.id, item.path, item.originPath) {
        LibraryRepository.storageLocation(item)
    }
    val clipboard = LocalClipboardManager.current
    val copyPath: (String) -> Unit = { path ->
        clipboard.setText(AnnotatedString(path))
        onToast("路径已复制")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("文件位置") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                InfoRow("存储方式", location.mode)
                if (item.size > 0) InfoRow("文件大小", formatSize(item.size))
                if (item.width > 0 && item.height > 0) {
                    InfoRow("图片尺寸", "${item.width} × ${item.height}")
                }
                if (location.appPath.isNotBlank()) {
                    PathBlock(
                        title = "应用内文件",
                        path = location.appPath,
                        note = "应用私有目录，相册和文件管理器一般看不到；卸载应用时会一起删除。",
                        onCopy = copyPath,
                    )
                }
                if (location.originPath.isNotBlank()) {
                    PathBlock(
                        title = if (item.isReference) "相册原图" else "原图来源",
                        path = location.originPath,
                        note = when {
                            location.originMissing ->
                                "这个位置已经找不到原图了：可能用「移动模式」导入后删除了原图，也可能被手动移动或删除。"
                            item.isReference -> "引用模式没有复制这张图，原图被删除或改名后就无法显示。"
                            else -> "导入时记录的原图位置，应用内另存了一份副本。"
                        },
                        onCopy = copyPath,
                    )
                } else if (item.isReference) {
                    PathBlock(
                        title = "相册原图",
                        path = item.path,
                        note = "没有取到真实文件路径，只记录了系统访问地址。",
                        onCopy = copyPath,
                    )
                }
                if (item.isReference) {
                    Text(
                        "引用不占额外空间，但依赖相册原图；需要长期保存时可以在这里转存一份到应用内。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                    TextButton(
                        onClick = {
                            val converted = LibraryRepository.materializeReference(item.id)
                            if (converted != null) {
                                onToast("已转存为应用内副本")
                                onDismiss()
                            } else {
                                onToast("原图已无法读取，转存失败")
                            }
                        },
                        modifier = Modifier.padding(top = 2.dp),
                    ) { Text("转存为应用内副本") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp),
        )
        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PathBlock(
    title: String,
    path: String,
    note: String,
    onCopy: (String) -> Unit,
) {
    Column(Modifier.padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onCopy(path) }, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Default.ContentCopy,
                    contentDescription = "复制路径",
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        SelectionContainer {
            Text(
                path,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            note,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
