package com.first.fileexplorer.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object SettingsRepository {
    private const val PREF_NAME = "settings"
    private const val KEY_IMAGE_IMPORT_MODE = "image_import_mode"
    private const val KEY_WORK_IMPORT_MODE = "work_import_mode"

    private var context: Context? = null

    var imageImportMode by mutableStateOf(ImportMode.COPY)
        private set

    /**
     * 漫画分镜 / 小说插图的导入方式：只支持复制与引用，默认引用。
     * 作品动辄几十上百页，复制会明显占用空间；来源不支持引用时会自动回退为复制。
     */
    var workImportMode by mutableStateOf(ImportMode.REFERENCE)
        private set

    fun init(context: Context) {
        this.context = context.applicationContext
        val saved = prefs.getString(KEY_IMAGE_IMPORT_MODE, ImportMode.COPY.name)
        imageImportMode = runCatching { ImportMode.valueOf(saved!!) }
            .getOrDefault(ImportMode.COPY)
        val savedWork = prefs.getString(KEY_WORK_IMPORT_MODE, ImportMode.REFERENCE.name)
        workImportMode = runCatching { ImportMode.valueOf(savedWork!!) }
            .getOrDefault(ImportMode.REFERENCE)
            .let { if (it == ImportMode.MOVE) ImportMode.REFERENCE else it }
    }

    fun updateImageImportMode(mode: ImportMode) {
        imageImportMode = mode
        prefs.edit().putString(KEY_IMAGE_IMPORT_MODE, mode.name).apply()
    }

    fun updateWorkImportMode(mode: ImportMode) {
        val safe = if (mode == ImportMode.MOVE) ImportMode.REFERENCE else mode
        workImportMode = safe
        prefs.edit().putString(KEY_WORK_IMPORT_MODE, safe.name).apply()
    }

    private val prefs
        get() = (context ?: error("SettingsRepository 尚未初始化"))
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
}
