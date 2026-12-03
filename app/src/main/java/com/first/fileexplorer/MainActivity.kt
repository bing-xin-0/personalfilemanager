package com.first.fileexplorer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.data.SettingsRepository
import com.first.fileexplorer.ui.AppRoot
import com.first.fileexplorer.ui.theme.FileExplorerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LibraryRepository.init(applicationContext)
        SettingsRepository.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            FileExplorerTheme(dynamicColor = false) {
                AppRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 引用模式的图片靠授权访问：回到前台时重新定位，权限恢复后图片会自动回来。
        LibraryRepository.refreshReferencePaths()
    }
}
