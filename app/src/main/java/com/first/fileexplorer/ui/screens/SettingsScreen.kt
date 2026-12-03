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
                "选择导入图片时的默认处理方式。图库来源在获得读取权限后可直接引用；文件管理器来源可长期引用；不支持的来源会自动复制。拍摄的照片始终保存在应用内。",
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
                                    ImportMode.REFERENCE -> "引用模式"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                when (mode) {
                                    ImportMode.COPY -> "把图片复制一份到应用私有空间。原图被删除也不影响，占用额外存储空间。"
                                    ImportMode.REFERENCE -> "只记住图片位置，不复制文件。不占额外空间，但原图被删除或移动后可能无法打开。"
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
