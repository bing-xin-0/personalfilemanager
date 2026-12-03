package com.first.fileexplorer.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

enum class ResourceType { IMAGE, TEXT }

enum class ReadingDirection { VERTICAL, HORIZONTAL }

enum class ComicEffect { ORIGINAL, MONOCHROME, INK }

enum class ImportMode { COPY, REFERENCE }

data class ResourceItem(
    val id: String = UUID.randomUUID().toString(),
    val type: ResourceType,
    val name: String,
    val path: String = "",
    val mime: String = "",
    val text: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val size: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val favorite: Boolean = false,
    /** true 表示 path 保存的是相册文件的 content URI，不占用应用私有存储空间。 */
    val isReference: Boolean = false,
    /** 文本作品可选的插图资源 ID。 */
    val imageIds: List<String> = emptyList(),
    /** 作品简介，作品首页展示。 */
    val intro: String = "",
)

data class ImageSet(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val itemIds: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
)

data class Comic(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val panelIds: List<String> = emptyList(),
    val direction: ReadingDirection = ReadingDirection.VERTICAL,
    val effect: ComicEffect = ComicEffect.ORIGINAL,
    /** true 表示整篇漫画统一顺时针旋转 90°，再点一次恢复。 */
    val landscape: Boolean = false,
    /** 每章页数，0 表示不分章。 */
    val pagesPerChapter: Int = 0,
    /** 纵向阅读时的无框版：分镜上下紧贴，没有缝隙和边框。 */
    val seamless: Boolean = false,
    /** 作品简介，作品首页展示。 */
    val intro: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * 应用内资源库：图片、文本、图片集和漫画分镜统一保存在应用私有目录中，
 * 索引以 JSON 形式落盘，避免依赖外部数据库。
 */
object LibraryRepository {
    private var context: Context? = null

    var items by mutableStateOf<List<ResourceItem>>(emptyList())
        private set
    var albums by mutableStateOf<List<ImageSet>>(emptyList())
        private set
    var comics by mutableStateOf<List<Comic>>(emptyList())
        private set

    /** 读写失败时暴露给 UI 提示，避免静默丢数据。 */
    var storageError by mutableStateOf<String?>(null)
        private set

    fun clearStorageError() {
        storageError = null
    }

    private val appContext: Context
        get() = context ?: error("LibraryRepository 尚未初始化")

    private val indexFile: File
        get() = File(appContext.filesDir, "library.json")

    private val mediaDir: File
        get() = File(appContext.filesDir, "media").apply { if (!exists()) mkdirs() }

    fun init(context: Context) {
        this.context = context.applicationContext
        load()
    }

    fun imageItems(): List<ResourceItem> = items.filter { it.type == ResourceType.IMAGE }

    fun textItems(): List<ResourceItem> = items.filter { it.type == ResourceType.TEXT }

    fun item(id: String): ResourceItem? = items.firstOrNull { it.id == id }

    fun itemsByIds(ids: List<String>): List<ResourceItem> =
        ids.mapNotNull { item(it) }

    fun album(id: String): ImageSet? = albums.firstOrNull { it.id == id }

    fun comic(id: String): Comic? = comics.firstOrNull { it.id == id }

    fun importImages(
        uris: List<Uri>,
        mode: ImportMode = ImportMode.COPY,
    ): List<ResourceItem> {
        val imported = uris.mapNotNull { uri -> importImage(uri, mode) }
        if (imported.isNotEmpty()) {
            items = imported + items
            persist()
        }
        return imported
    }

    /**
     * 复制模式：把图片字节流写入应用私有目录；
     * 引用模式：取得持久读取权限后只保存 URI，不复制文件。
     * 若系统不允许长期持有该 URI 的权限，会自动回退为复制模式。
     */
    fun importImage(uri: Uri, mode: ImportMode = ImportMode.COPY): ResourceItem? {
        val ctx = appContext
        val mime = runCatching { ctx.contentResolver.getType(uri) }.getOrNull() ?: "image/jpeg"
        if (!mime.startsWith("image/")) return null
        val displayName = displayName(uri)?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            ?: "图片"

        if (mode == ImportMode.REFERENCE) {
            // 系统文档选择器可以取得持久 URI 权限；图库返回的 MediaStore URI
            // 则依靠已授予的读取图片权限长期访问。
            val persistable = runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }.isSuccess
            val mediaPermissionGranted = if (uri.authority == "media") {
                val permissionName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.READ_MEDIA_IMAGES
                } else {
                    Manifest.permission.READ_EXTERNAL_STORAGE
                }
                ContextCompat.checkSelfPermission(ctx, permissionName) ==
                    PackageManager.PERMISSION_GRANTED
            } else false
            val readable = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { it.read() } ?: -1
            }.getOrDefault(-1) >= 0
            if ((persistable || mediaPermissionGranted) && readable) {
                return ResourceItem(
                    type = ResourceType.IMAGE,
                    name = displayName,
                    path = uri.toString(),
                    mime = mime,
                    size = uriSize(uri),
                    isReference = true,
                )
            }
        }

        val extension = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("gif") -> "gif"
            mime.contains("heic") -> "heic"
            else -> "jpg"
        }
        val destination = File(mediaDir, "${UUID.randomUUID()}.$extension")
        val copied = runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            } != null
        }.getOrDefault(false)
        if (!copied || destination.length() == 0L) {
            destination.delete()
            return null
        }
        return ResourceItem(
            type = ResourceType.IMAGE,
            name = displayName,
            path = destination.path,
            mime = mime,
            size = destination.length(),
        )
    }

    /**
     * 相机拍照专用：直接把相机写出的照片文件移动（或保留）为资源库文件，
     * 不再经过 content URI 复制，避免照片在复制失败时被误删。
     */
    fun importCameraPhoto(file: File): ResourceItem? {
        if (!file.exists() || file.length() == 0L) return null
        val destination = File(mediaDir, "${UUID.randomUUID()}.jpg")
        val stored = if (runCatching { file.renameTo(destination) }.getOrDefault(false)) {
            destination
        } else {
            file
        }
        val item = ResourceItem(
            type = ResourceType.IMAGE,
            name = "拍摄照片",
            path = stored.path,
            mime = "image/jpeg",
            size = stored.length(),
        )
        items = listOf(item) + items
        persist()
        return item
    }

    fun importText(uri: Uri): ResourceItem? {
        val ctx = appContext
        val bytes = runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return null
        val content = decodeText(bytes)
        val name = displayName(uri)?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            ?: "导入的文本"
        return createText(name, content)
    }

    /** 先识别 BOM，再用严格 UTF-8 解码；失败则回退 GBK，兼容常见中文文本。 */
    private fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val strictUtf8 = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
        if (strictUtf8 != null) return strictUtf8
        return runCatching {
            Charset.forName("GBK").newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrDefault(String(bytes, Charsets.UTF_8))
    }

    fun createText(title: String, content: String, intro: String = ""): ResourceItem {
        val file = File(mediaDir, "${UUID.randomUUID()}.txt")
        val written = runCatching { file.writeText(content, Charsets.UTF_8) }.isSuccess
        val item = ResourceItem(
            type = ResourceType.TEXT,
            name = title.ifBlank { "未命名文本" },
            path = file.path,
            mime = "text/plain",
            text = content,
            size = content.toByteArray(Charsets.UTF_8).size.toLong(),
            intro = intro.trim(),
        )
        items = listOf(item) + items
        persist()
        if (!written) storageError = "文本写入失败，请检查存储空间"
        return item
    }

    fun updateText(id: String, title: String, content: String, intro: String? = null) {
        var writeFailed = false
        items = items.map { item ->
            if (item.id == id && item.type == ResourceType.TEXT) {
                val path = runCatching {
                    val file = if (item.path.isNotBlank()) File(item.path) else File(mediaDir, "${item.id}.txt")
                    file.writeText(content, Charsets.UTF_8)
                    file.path
                }.getOrElse { _ ->
                    writeFailed = true
                    item.path
                }
                item.copy(
                    name = title.ifBlank { "未命名文本" },
                    text = content,
                    path = path,
                    size = content.toByteArray(Charsets.UTF_8).size.toLong(),
                    intro = intro?.trim() ?: item.intro,
                )
            } else item
        }
        persist()
        if (writeFailed) storageError = "文本写入失败，请检查存储空间"
    }

    fun updateTextImages(id: String, imageIds: List<String>) {
        items = items.map { item ->
            if (item.id == id && item.type == ResourceType.TEXT) {
                item.copy(imageIds = imageIds.distinct())
            } else item
        }
        persist()
    }

    fun renameItem(id: String, name: String) {
        items = items.map { if (it.id == id) it.copy(name = name.ifBlank { it.name }) else it }
        persist()
    }

    fun toggleFavorite(id: String) {
        items = items.map { if (it.id == id) it.copy(favorite = !it.favorite) else it }
        persist()
    }

    fun deleteItem(id: String) {
        val target = item(id) ?: return
        // 引用模式只删除资源库中的记录，绝不触碰相册里的原图。
        if (!target.isReference && target.path.isNotBlank()) {
            runCatching { File(target.path).delete() }
        }
        items = items.filterNot { it.id == id }
        albums = albums.map { it.copy(itemIds = it.itemIds.filterNot { pid -> pid == id }) }
        comics = comics.map { it.copy(panelIds = it.panelIds.filterNot { pid -> pid == id }) }
        persist()
    }

    fun createAlbum(name: String): ImageSet {
        val album = ImageSet(name = name.ifBlank { "未命名图片集" })
        albums = listOf(album) + albums
        persist()
        return album
    }

    fun renameAlbum(id: String, name: String) {
        albums = albums.map { if (it.id == id) it.copy(name = name.ifBlank { it.name }) else it }
        persist()
    }

    fun deleteAlbum(id: String) {
        albums = albums.filterNot { it.id == id }
        persist()
    }

    fun addImagesToAlbum(albumId: String, itemIds: List<String>) {
        albums = albums.map { album ->
            if (album.id == albumId) {
                album.copy(itemIds = album.itemIds + itemIds.filterNot { album.itemIds.contains(it) })
            } else album
        }
        persist()
    }

    fun removeImageFromAlbum(albumId: String, itemId: String) {
        albums = albums.map { album ->
            if (album.id == albumId) album.copy(itemIds = album.itemIds.filterNot { it == itemId }) else album
        }
        persist()
    }

    fun createComic(name: String, panelIds: List<String>): Comic {
        val comic = Comic(name = name.ifBlank { "未命名漫画" }, panelIds = panelIds)
        comics = listOf(comic) + comics
        persist()
        return comic
    }

    fun updateComic(
        id: String,
        name: String? = null,
        direction: ReadingDirection? = null,
        effect: ComicEffect? = null,
        pagesPerChapter: Int? = null,
        intro: String? = null,
        seamless: Boolean? = null,
    ) {
        comics = comics.map { comic ->
            if (comic.id != id) comic else comic.copy(
                name = name?.ifBlank { comic.name } ?: comic.name,
                direction = direction ?: comic.direction,
                effect = effect ?: comic.effect,
                pagesPerChapter = pagesPerChapter?.coerceIn(0, 999) ?: comic.pagesPerChapter,
                intro = intro?.trim() ?: comic.intro,
                seamless = seamless ?: comic.seamless,
            )
        }
        persist()
    }

    fun renameComic(id: String, name: String) = updateComic(id, name = name)

    /** 整篇漫画在“竖屏”和“横屏”之间切换：横屏即整体顺时针旋转 90°。 */
    fun toggleComicLandscape(comicId: String) {
        comics = comics.map { comic ->
            if (comic.id == comicId) comic.copy(landscape = !comic.landscape) else comic
        }
        persist()
    }

    fun deleteComic(id: String) {
        comics = comics.filterNot { it.id == id }
        persist()
    }

    fun addPanels(comicId: String, itemIds: List<String>) {
        comics = comics.map { comic ->
            if (comic.id == comicId) {
                comic.copy(panelIds = comic.panelIds + itemIds.filterNot { comic.panelIds.contains(it) })
            } else comic
        }
        persist()
    }

    fun removePanel(comicId: String, itemId: String) {
        comics = comics.map { comic ->
            if (comic.id == comicId) comic.copy(panelIds = comic.panelIds.filterNot { it == itemId }) else comic
        }
        persist()
    }

    /** 一键倒序：把整篇漫画的分镜顺序反转。 */
    fun reversePanels(comicId: String) {
        comics = comics.map { comic ->
            if (comic.id == comicId) comic.copy(panelIds = comic.panelIds.reversed()) else comic
        }
        persist()
    }

    fun movePanel(comicId: String, itemId: String, offset: Int) {
        comics = comics.map { comic ->
            if (comic.id != comicId) return@map comic
            val list = comic.panelIds.toMutableList()
            val index = list.indexOf(itemId)
            val target = index + offset
            if (index >= 0 && target in list.indices) {
                val moved = list.removeAt(index)
                list.add(target, moved)
                comic.copy(panelIds = list)
            } else comic
        }
        persist()
    }

    private fun displayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
        }
    }.getOrNull()

    private fun uriSize(uri: Uri): Long = runCatching {
        appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (column >= 0 && cursor.moveToFirst()) cursor.getLong(column) else 0L
        }
    }.getOrNull() ?: 0L

    /** 把引用模式的图片落地为应用内文件，用于修复漫画分镜和小说插图失效。 */
    private fun materializeReference(item: ResourceItem): ResourceItem? {
        if (!item.isReference || !item.path.startsWith("content://")) return null
        val uri = Uri.parse(item.path)
        val mime = item.mime.ifBlank { "image/jpeg" }
        val extension = when {
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("gif") -> "gif"
            mime.contains("heic") -> "heic"
            else -> "jpg"
        }
        val destination = File(mediaDir, "${UUID.randomUUID()}.$extension")
        val copied = runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            } != null
        }.getOrDefault(false)
        if (!copied || destination.length() == 0L) {
            destination.delete()
            return null
        }
        return item.copy(path = destination.path, isReference = false, size = destination.length())
    }

    private fun readTextFile(path: String): String? = runCatching {
        if (path.isNotBlank() && File(path).exists()) File(path).readText(Charsets.UTF_8) else null
    }.getOrNull()

    private fun writeTextFile(path: String, content: String): Boolean = runCatching {
        if (path.isBlank()) return@runCatching false
        File(path).parentFile?.mkdirs()
        File(path).writeText(content, Charsets.UTF_8)
        true
    }.getOrDefault(false)

    private fun load() {
        if (!indexFile.exists()) return
        runCatching {
            val root = JSONObject(indexFile.readText(Charsets.UTF_8))
            items = root.optJSONArray("items").orEmpty().map { json ->
                val type = if (json.optString("type") == "TEXT") ResourceType.TEXT else ResourceType.IMAGE
                val path = json.optString("path", "")
                // 新索引不再存正文：优先从独立 txt 恢复；旧索引仍从 text 字段迁移并补写文件。
                val legacyText = json.optString("text", "")
                val text = if (type == ResourceType.TEXT) {
                    readTextFile(path) ?: legacyText.also { restored ->
                        if (restored.isNotBlank()) writeTextFile(path, restored)
                    }
                } else ""
                ResourceItem(
                    id = json.optString("id", UUID.randomUUID().toString()),
                    type = type,
                    name = json.optString("name", "未命名"),
                    path = path,
                    mime = json.optString("mime", ""),
                    text = text,
                    createdAt = json.optLong("createdAt", System.currentTimeMillis()),
                    size = json.optLong("size", 0L),
                    width = json.optInt("width", 0),
                    height = json.optInt("height", 0),
                    favorite = json.optBoolean("favorite", false),
                    isReference = json.optBoolean("isReference", false),
                    imageIds = json.optJSONArray("imageIds").asStringList(),
                    intro = json.optString("intro", ""),
                )
            }
            albums = root.optJSONArray("albums").orEmpty().map { json ->
                ImageSet(
                    id = json.optString("id", UUID.randomUUID().toString()),
                    name = json.optString("name", "未命名图片集"),
                    itemIds = json.optJSONArray("itemIds").asStringList(),
                    createdAt = json.optLong("createdAt", System.currentTimeMillis()),
                )
            }
            comics = root.optJSONArray("comics").orEmpty().map { json ->
                Comic(
                    id = json.optString("id", UUID.randomUUID().toString()),
                    name = json.optString("name", "未命名漫画"),
                    panelIds = json.optJSONArray("panelIds").asStringList(),
                    direction = if (json.optString("direction") == "HORIZONTAL")
                        ReadingDirection.HORIZONTAL else ReadingDirection.VERTICAL,
                    effect = when (json.optString("effect")) {
                        "MONOCHROME" -> ComicEffect.MONOCHROME
                        "INK" -> ComicEffect.INK
                        else -> ComicEffect.ORIGINAL
                    },
                    // 旧版本按分镜记录旋转，升级后只要有一格是 90°/270° 就视为整篇横屏。
                    landscape = json.optBoolean("landscape", false) || hasOddPanelRotation(json),
                    pagesPerChapter = json.optInt("pagesPerChapter", 0).coerceIn(0, 999),
                    seamless = json.optBoolean("seamless", false),
                    intro = json.optString("intro", ""),
                    createdAt = json.optLong("createdAt", System.currentTimeMillis()),
                )
            }

            // 旧数据中漫画/小说使用的引用图片，启动时尝试转为本地文件，避免后台清理后失效。
            val featureIds = comics.flatMap { it.panelIds }.toSet() +
                items.filter { it.type == ResourceType.TEXT }.flatMap { it.imageIds }
            var migrated = false
            items = items.map { item ->
                if (item.isReference && item.id in featureIds) {
                    materializeReference(item)?.also { migrated = true } ?: item
                } else item
            }
            if (migrated) persist()
        }.onFailure {
            storageError = "资源索引读取失败，数据可能损坏"
        }
    }

    private fun persist() {
        val root = JSONObject()
        val itemArray = JSONArray()
        items.forEach { item ->
            itemArray.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("type", item.type.name)
                    put("name", item.name)
                    put("path", item.path)
                    put("mime", item.mime)
                    put("createdAt", item.createdAt)
                    put("size", item.size)
                    put("width", item.width)
                    put("height", item.height)
                    put("favorite", item.favorite)
                    put("isReference", item.isReference)
                    put("imageIds", JSONArray(item.imageIds))
                    if (item.intro.isNotBlank()) put("intro", item.intro)
                },
            )
        }
        root.put("items", itemArray)

        val albumArray = JSONArray()
        albums.forEach { album ->
            albumArray.put(
                JSONObject().apply {
                    put("id", album.id)
                    put("name", album.name)
                    put("itemIds", JSONArray(album.itemIds))
                    put("createdAt", album.createdAt)
                },
            )
        }
        root.put("albums", albumArray)

        val comicArray = JSONArray()
        comics.forEach { comic ->
            comicArray.put(
                JSONObject().apply {
                    put("id", comic.id)
                    put("name", comic.name)
                    put("panelIds", JSONArray(comic.panelIds))
                    put("direction", comic.direction.name)
                    put("effect", comic.effect.name)
                    put("landscape", comic.landscape)
                    put("pagesPerChapter", comic.pagesPerChapter)
                    put("seamless", comic.seamless)
                    if (comic.intro.isNotBlank()) put("intro", comic.intro)
                    put("createdAt", comic.createdAt)
                },
            )
        }
        root.put("comics", comicArray)

        // 先写临时文件再原子替换，避免进程被杀或写入中断时留下半截索引。
        val temp = File(appContext.filesDir, "library.json.tmp")
        val written = runCatching {
            temp.writeText(root.toString(), Charsets.UTF_8)
            try {
                Files.move(
                    temp.toPath(),
                    indexFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (unsupported: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), indexFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            true
        }.getOrDefault(false)
        if (written) {
            storageError = null
        } else {
            runCatching { temp.delete() }
            storageError = "资源索引保存失败，请检查存储空间"
        }
    }

    private fun JSONArray?.orEmpty(): List<JSONObject> =
        this?.let { array -> (0 until array.length()).mapNotNull { array.optJSONObject(it) } } ?: emptyList()

    /** ID 数组里存的是字符串，不能用解析对象的 orEmpty()。 */
    private fun JSONArray?.asStringList(): List<String> =
        this?.let { array ->
            (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
        } ?: emptyList()

    /** 兼容旧版按分镜保存的 rotations 字段：存在 90°/270° 即视为整篇横屏。 */
    private fun hasOddPanelRotation(comicJson: JSONObject): Boolean {
        val rotations = comicJson.optJSONObject("rotations") ?: return false
        val keys = rotations.keys()
        while (keys.hasNext()) {
            if (rotations.optInt(keys.next()) % 180 != 0) return true
        }
        return false
    }
}
