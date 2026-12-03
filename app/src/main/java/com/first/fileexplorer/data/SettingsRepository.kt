package com.first.fileexplorer.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object SettingsRepository {
    private const val PREF_NAME = "settings"
    private const val KEY_IMAGE_IMPORT_MODE = "image_import_mode"

    private var context: Context? = null

    var imageImportMode by mutableStateOf(ImportMode.COPY)
        private set

    fun init(context: Context) {
        this.context = context.applicationContext
        val saved = prefs.getString(KEY_IMAGE_IMPORT_MODE, ImportMode.COPY.name)
        imageImportMode = runCatching { ImportMode.valueOf(saved!!) }
            .getOrDefault(ImportMode.COPY)
    }

    fun updateImageImportMode(mode: ImportMode) {
        imageImportMode = mode
        prefs.edit().putString(KEY_IMAGE_IMPORT_MODE, mode.name).apply()
    }

    private val prefs
        get() = (context ?: error("SettingsRepository 尚未初始化"))
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
}
