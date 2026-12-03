@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.first.fileexplorer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.first.fileexplorer.data.ImportMode
import com.first.fileexplorer.data.SettingsRepository
import com.first.fileexplorer.ui.AppActions

@Composable
fun SettingsScreen(actions: AppActions) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = actions.back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("图片导入方式", style = MaterialTheme.typography.titleMedium)
            Text(
                "选择导入图片时的默认处理方式。复制最安全但会占两份空间；移动只占一份空间，导入后会请你确认删除相册原图；引用不复制文件，但依赖相册读取权限。拍摄的照片始终保存在应用内。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ImportMode.entries.forEach { mode ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { SettingsRepository.updateImageImportMode(mode) },
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = SettingsRepository.imageImportMode == mode,
                            onClick = { SettingsRepository.updateImageImportMode(mode) },
                        )
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(
                                when (mode) {
                                    ImportMode.COPY -> "复制模式"
                                    ImportMode.MOVE -> "移动模式"
                                    ImportMode.REFERENCE -> "引用模式"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                when (mode) {
                                    ImportMode.COPY -> "把照片复制一份到应用内，相册原图保留。最稳妥，但同一张照片会占两份空间。"
                                    ImportMode.MOVE -> "导入后删除相册里的原图（Android 11 及以上会弹出系统确认），只占一份空间。删除后相册里就看不到这张照片了。"
                                    ImportMode.REFERENCE -> "只记住原图位置，不复制文件。适合漫画分镜、小说插图这类图片多的场景；需要相册读取权限，原图被删除、移动或权限被收回后会显示“图片不可用”，可在资源的「文件位置」中转存为应用内副本。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }

            Text(
                "分镜 / 插图导入",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                "漫画分镜和小说插图的导入方式。作品通常有几十上百页，引用不会额外占用存储；来源不支持长期引用时会自动改为复制。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            listOf(ImportMode.REFERENCE, ImportMode.COPY).forEach { mode ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { SettingsRepository.updateWorkImportMode(mode) },
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = SettingsRepository.workImportMode == mode,
                            onClick = { SettingsRepository.updateWorkImportMode(mode) },
                        )
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(
                                if (mode == ImportMode.REFERENCE) "引用（推荐）" else "复制",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (mode == ImportMode.REFERENCE) {
                                    "只记录相册中的位置，不复制文件。原图被删除后该页会显示“图片不可用”，可在资源的「文件位置」里转存为应用内副本。"
                                } else {
                                    "把每一页复制进应用内。原图删除也不受影响，但整章会额外占用一份空间。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
