package com.first.fileexplorer.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.first.fileexplorer.util.buildChapters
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

enum class ImportMode { COPY, MOVE, REFERENCE }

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
    /** 原图在手机存储中的真实路径，取不到时为空；用于「文件位置」展示和兜底读取。 */
    val originPath: String = "",
    /** 引用模式下原图在 MediaStore 中的 ID；重启后据此重建可读的 content URI。 */
    val mediaId: Long = -1L,
    /** 文本作品可选的插图资源 ID。 */
    val imageIds: List<String> = emptyList(),
    /** 作品简介，作品首页展示。 */
    val intro: String = "",
)

/** 导入结果：items 为新资源；pendingDelete 是移动模式下待删除的原图（已规范化为 MediaStore URI）。 */
data class ImportSummary(
    val items: List<ResourceItem> = emptyList(),
    val pendingDelete: List<Uri> = emptyList(),
)

/** 「文件位置」弹窗需要的信息。 */
data class StorageLocation(
    /** 描述：复制到应用内 / 引用相册原图 / 应用内文本。 */
    val mode: String,
    /** 应用私有目录中的文件路径，引用模式为空。 */
    val appPath: String,
    /** 手机存储中的原图路径，未知时为空。 */
    val originPath: String,
    val originMissing: Boolean,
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
    /**
     * 手动分章：按顺序记录每章的页数，非空时优先于 [pagesPerChapter]。
     * 允许出现 0 页的章节（刚添加、还没放图片）。
     */
    val chapterSizes: List<Int> = emptyList(),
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

    /** 本次进程内已确认可读的引用地址，避免整章上百页时每次回前台都重复打开文件。 */
    private val verifiedReferencePaths = mutableSetOf<String>()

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
    ): ImportSummary {
        val imported = mutableListOf<ResourceItem>()
        uris.forEach { uri ->
            val item = importImage(uri, mode) ?: return@forEach
            imported += item
        }
        if (imported.isNotEmpty()) {
            items = imported + items
            persist()
        }
        // 移动模式：原图在图片成功落地后才请求删除，复制失败的照片不会被误删。
        val pendingDelete = if (mode == ImportMode.MOVE) {
            imported.mapNotNull { deleteUriFor(it) }.distinct()
        } else {
            emptyList()
        }
        return ImportSummary(imported, pendingDelete)
    }

    /**
     * 复制 / 移动：把图片字节流写入应用私有目录；
     * 引用：取得持久读取权限后只保存 URI，不复制文件。
     * 引用失败（来源不支持长期授权）时自动回退为复制。
     */
    fun importImage(uri: Uri, mode: ImportMode = ImportMode.COPY): ResourceItem? {
        val ctx = appContext
        val mime = runCatching { ctx.contentResolver.getType(uri) }.getOrNull() ?: "image/jpeg"
        if (!mime.startsWith("image/")) return null
        val displayName = displayName(uri)?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            ?: "图片"
        // 记录原图真实位置与 MediaStore ID：既用于「文件位置」，也让引用在重启后能重新定位。
        val source = resolveSourceInfo(uri)

        if (mode == ImportMode.REFERENCE) {
            // 系统文档选择器可以取得持久 URI 权限；图库返回的 MediaStore URI
            // 则依靠已授予的读取图片权限长期访问。
            val persistable = runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }.isSuccess
            // 相册权限本身不够：只有能换算出 MediaStore ID（或本来就是相册 URI）时，
            // 才能在进程重启后重建可读地址；其他来源的临时授权一律回退为复制。
            val mediaPermissionGranted = hasMediaPermission() &&
                (uri.authority == MediaStore.AUTHORITY || source.mediaId > 0)
            val readable = isReadablePath(uri.toString())
            if ((persistable || mediaPermissionGranted) && readable) {
                // 有持久授权的文档 URI 最稳，优先保留；否则换成标准 MediaStore URI，
                // 它只跟图片 ID 有关，进程重启后依然可读。
                val canonical = source.mediaId.takeIf { it > 0 }?.let { canonicalImageUri(it).toString() }
                val path = when {
                    persistable -> uri.toString()
                    canonical != null && isReadablePath(canonical) -> canonical
                    else -> uri.toString()
                }
                return ResourceItem(
                    type = ResourceType.IMAGE,
                    name = displayName,
                    path = path,
                    mime = mime,
                    size = uriSize(uri),
                    isReference = true,
                    originPath = source.path,
                    mediaId = source.mediaId,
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
            originPath = source.path,
            mediaId = source.mediaId,
        )
    }

    /**
     * 把一张引用图片转存为应用内副本。
     * 用于「原图快被删了」或「以后要长期保留这一页」的场景，转存后不再依赖相册授权。
     */
    fun materializeReference(id: String): ResourceItem? {
        val target = item(id) ?: return null
        if (!target.isReference) return null
        val source = sequenceOf(
            target.path,
            target.mediaId.takeIf { it > 0 }?.let { canonicalImageUri(it).toString() }.orEmpty(),
            target.originPath,
        ).firstOrNull { it.isNotBlank() && isReadablePath(it) } ?: return null

        val extension = when {
            target.mime.contains("png") -> "png"
            target.mime.contains("webp") -> "webp"
            target.mime.contains("gif") -> "gif"
            target.mime.contains("heic") -> "heic"
            else -> "jpg"
        }
        val destination = File(mediaDir, "${UUID.randomUUID()}.$extension")
        val copied = runCatching {
            if (source.startsWith("content://")) {
                appContext.contentResolver.openInputStream(Uri.parse(source))?.use { input ->
                    destination.outputStream().use { output -> input.copyTo(output) }
                } != null
            } else {
                File(source).copyTo(destination, overwrite = true)
                true
            }
        }.getOrDefault(false)
        if (!copied || destination.length() == 0L) {
            destination.delete()
            return null
        }
        val updated = target.copy(
            path = destination.path,
            isReference = false,
            size = destination.length(),
        )
        items = items.map { if (it.id == id) updated else it }
        persist()
        return updated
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
            if (comic.id != comicId) return@map comic
            val newIds = itemIds.filterNot { comic.panelIds.contains(it) }
            if (newIds.isEmpty()) return@map comic
            // 手动分章时，追加的图片归入最后一章。
            val sizes = comic.chapterSizes.toMutableList().also {
                if (it.isNotEmpty()) it[it.lastIndex] += newIds.size
            }
            comic.copy(panelIds = comic.panelIds + newIds, chapterSizes = sizes)
        }
        persist()
    }

    fun removePanel(comicId: String, itemId: String) {
        comics = comics.map { comic ->
            if (comic.id != comicId) return@map comic
            val pageIndex = comic.panelIds.indexOf(itemId)
            if (pageIndex < 0) return@map comic
            comic.copy(
                panelIds = comic.panelIds.filterNot { it == itemId },
                chapterSizes = resizeChapterAt(comic.chapterSizes, pageIndex, -1),
            )
        }
        persist()
    }

    /** 一键倒序：把整篇漫画的分镜顺序反转，手动分章时章节顺序也一并反转。 */
    fun reversePanels(comicId: String) {
        comics = comics.map { comic ->
            if (comic.id == comicId) {
                comic.copy(
                    panelIds = comic.panelIds.reversed(),
                    chapterSizes = comic.chapterSizes.reversed(),
                )
            } else comic
        }
        persist()
    }

    /** 切换为手动分章，并把当前自动分章的结果作为初始章节。 */
    fun enableManualChapters(comicId: String) {
        comics = comics.map { comic ->
            if (comic.id != comicId || comic.chapterSizes.isNotEmpty()) return@map comic
            val sizes = buildChapters(comic.panelIds.size, comic.pagesPerChapter)
                .map { it.pageCount }
                .ifEmpty { listOf(0) }
            comic.copy(chapterSizes = sizes)
        }
        persist()
    }

    /** 关闭手动分章，回到按每章页数自动分章。 */
    fun disableManualChapters(comicId: String) {
        comics = comics.map { comic ->
            if (comic.id == comicId) comic.copy(chapterSizes = emptyList()) else comic
        }
        persist()
    }

    /** 在末尾新增一个空章节，之后可以往这一章里添加图片。 */
    fun addChapter(comicId: String) {
        comics = comics.map { comic ->
            if (comic.id == comicId) comic.copy(chapterSizes = comic.chapterSizes + 0) else comic
        }
        persist()
    }

    /** 删除一个章节：它的页数并入相邻章节，图片本身不会丢失。 */
    fun removeChapter(comicId: String, chapterIndex: Int) {
        comics = comics.map { comic ->
            if (comic.id != comicId) return@map comic
            val sizes = comic.chapterSizes
            if (sizes.size <= 1 || chapterIndex !in sizes.indices) return@map comic
            val merged = sizes.toMutableList()
            if (chapterIndex > 0) {
                merged[chapterIndex - 1] += merged[chapterIndex]
                merged.removeAt(chapterIndex)
            } else {
                merged[1] += merged[0]
                merged.removeAt(0)
            }
            comic.copy(chapterSizes = merged)
        }
        persist()
    }

    /** 把图片加入指定章节的末尾；章节页数同步增加，后面的章节顺延。 */
    fun addPanelsToChapter(comicId: String, chapterIndex: Int, itemIds: List<String>) {
        comics = comics.map { comic ->
            if (comic.id != comicId) return@map comic
            val sizes = comic.chapterSizes
            if (chapterIndex !in sizes.indices) return@map comic
            val newIds = itemIds.filterNot { comic.panelIds.contains(it) }
            if (newIds.isEmpty()) return@map comic
            val insertAt = sizes.take(chapterIndex).sum() + sizes[chapterIndex]
            val panels = comic.panelIds.toMutableList().apply { addAll(insertAt, newIds) }
            val newSizes = sizes.toMutableList().also { it[chapterIndex] += newIds.size }
            comic.copy(panelIds = panels, chapterSizes = newSizes)
        }
        persist()
    }

    /** 调整某一页所在章节的页数；手动分章未启用时原样返回。 */
    private fun resizeChapterAt(sizes: List<Int>, pageIndex: Int, delta: Int): List<Int> {
        if (sizes.isEmpty()) return sizes
        var start = 0
        return sizes.map { size ->
            val end = start + size
            val hit = pageIndex in start until end
            start = end
            if (hit) (size + delta).coerceAtLeast(0) else size
        }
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

    private data class SourceInfo(val path: String = "", val mediaId: Long = -1L)

    private fun hasMediaPermission(): Boolean {
        val permissionName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val granted = ContextCompat.checkSelfPermission(appContext, permissionName) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) return true
        // Android 14 允许“仅选择部分照片”，此时 READ_MEDIA_IMAGES 为拒绝，
        // 但选中的照片仍能通过 MediaStore URI 读取，不能因此回退成复制。
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            ) == PackageManager.PERMISSION_GRANTED
    }

    /** content URI 只读一个字节即可判断授权是否还有效；本地文件看 canRead。 */
    private fun isReadablePath(path: String): Boolean = runCatching {
        if (path.startsWith("content://")) {
            val opened = appContext.contentResolver.openInputStream(Uri.parse(path))
                ?.use { it.read() } ?: -1
            opened >= 0
        } else {
            path.isNotBlank() && File(path).canRead()
        }
    }.getOrDefault(false)

    private fun canonicalImageUri(id: Long): Uri =
        ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)

    /**
     * 从任意来源的图片 URI 反查真实路径与 MediaStore ID。
     * 图库常返回文档提供器的 URI（授权只在本次会话有效），拿到 ID 后就能在重启后重建可读 URI。
     */
    private fun resolveSourceInfo(uri: Uri): SourceInfo {
        var path = ""
        var id = -1L
        // 系统照片选择器（Photo Picker）返回的 /picker/ URI 里的数字只在选择器内部有效，
        // 不能当成 MediaStore 图片 ID：否则会指向另一张照片，移动模式甚至可能删错图。
        val fromPhotoPicker = uri.path?.contains("/picker/") == true
        if (!fromPhotoPicker) {
            runCatching {
                appContext.contentResolver.query(
                    uri,
                    arrayOf(MediaStore.MediaColumns.DATA, MediaStore.MediaColumns._ID),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val dataIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                        if (dataIndex >= 0) path = cursor.getString(dataIndex).orEmpty()
                        val idIndex = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                        if (idIndex >= 0) id = cursor.getLong(idIndex)
                    }
                }
            }
        }
        if (id <= 0 && !fromPhotoPicker && uri.authority == MediaStore.AUTHORITY) {
            id = uri.lastPathSegment?.toLongOrNull() ?: -1L
        }
        // 系统相册的文档 URI 形如 .../document/image%3A12345，冒号后的数字就是相册 ID。
        if (id <= 0) id = idFromMediaDocument(uri)
        if (id <= 0 && !fromPhotoPicker && path.isNotBlank()) id = mediaIdByPath(path)
        // 只有系统相册/文档选择器返回的 URI 才用「文件名 + 大小」匹配，
        // 避免把文件管理器、云盘里的临时文件误认成相册中的同名照片。
        val canMatchByName = !fromPhotoPicker && (
            uri.authority == MediaStore.AUTHORITY ||
                uri.authority == "com.android.providers.media.documents"
            )
        if (id <= 0 && canMatchByName) id = mediaIdByNameAndSize(displayName(uri), uriSize(uri))
        if (path.isBlank() && id > 0) path = dataPathById(id)
        return SourceInfo(path, id)
    }

    /** 系统相册文档 URI 的 documentId 形如 image:12345，取冒号后的数字。 */
    private fun idFromMediaDocument(uri: Uri): Long {
        if (uri.authority != "com.android.providers.media.documents") return -1L
        val documentId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            ?: uri.lastPathSegment
            ?: return -1L
        return documentId.substringAfterLast(':').toLongOrNull() ?: -1L
    }

    private fun mediaIdByPath(path: String): Long = runCatching {
        appContext.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DATA} = ?",
            arrayOf(path),
            null,
        )?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else -1L }
    }.getOrDefault(-1L) ?: -1L

    /** 文档提供器不暴露 _data 时，用文件名 + 大小在相册里找对应条目。 */
    private fun mediaIdByNameAndSize(name: String?, size: Long): Long {
        if (name.isNullOrBlank()) return -1L
        return runCatching {
            val selection = if (size > 0) {
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.SIZE} = ?"
            } else {
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
            }
            val args = if (size > 0) arrayOf(name, size.toString()) else arrayOf(name)
            appContext.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns._ID),
                selection,
                args,
                "${MediaStore.MediaColumns.DATE_ADDED} DESC",
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else -1L }
        }.getOrDefault(-1L) ?: -1L
    }

    private fun dataPathById(id: Long): String = runCatching {
        appContext.contentResolver.query(
            canonicalImageUri(id),
            arrayOf(MediaStore.MediaColumns.DATA),
            null,
            null,
            null,
        )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else "" }
    }.getOrDefault("") ?: ""

    /** 移动模式要删除的原图：统一换成标准 MediaStore URI，系统删除请求只接受这种形式。 */
    private fun deleteUriFor(item: ResourceItem): Uri? = when {
        item.mediaId > 0 -> canonicalImageUri(item.mediaId)
        item.path.startsWith("content://media/") -> Uri.parse(item.path)
        else -> null
    }

    /**
     * 回到前台时修复引用：进程被回收或权限变化后，旧 URI 可能失效，
     * 用 MediaStore ID 或原图路径重新定位，避免图片显示为“不可用”。
     */
    fun refreshReferencePaths() {
        if (items.none { it.isReference }) return
        var changed = false
        items = items.map { item ->
            if (!item.isReference) return@map item
            var current = item
            // 旧版本只存了临时 URI：从里面解析出相册 ID / 真实路径，之后就能一直用。
            if (current.mediaId <= 0 && current.path.startsWith("content://")) {
                val info = resolveSourceInfo(Uri.parse(current.path))
                if (info.mediaId > 0 || info.path.isNotBlank()) {
                    current = current.copy(
                        mediaId = info.mediaId.takeIf { it > 0 } ?: current.mediaId,
                        originPath = current.originPath.ifBlank { info.path },
                    )
                    changed = true
                }
            }
            // 本次进程里已经确认可读的地址不再重复打开文件：整章上百页时避免每次回前台都卡一下。
            if (current.path in verifiedReferencePaths) return@map current
            if (isReadablePath(current.path)) {
                verifiedReferencePaths += current.path
                return@map current
            }
            val canonical = current.mediaId.takeIf { it > 0 }?.let { canonicalImageUri(it).toString() }
            val resolved = when {
                canonical != null && isReadablePath(canonical) -> canonical
                current.originPath.isNotBlank() && File(current.originPath).canRead() -> current.originPath
                else -> null
            } ?: return@map current
            verifiedReferencePaths += resolved
            changed = true
            current.copy(path = resolved)
        }
        if (changed) persist()
    }

    /** 「文件位置」弹窗的数据：应用内文件与手机存储中的原图分开给出。 */
    fun storageLocation(item: ResourceItem): StorageLocation {
        // 引用修复后 path 可能是原图的文件路径，不能当成应用内文件展示。
        val appPath = if (item.isReference) {
            ""
        } else {
            item.path.takeIf { it.isNotBlank() && !it.startsWith("content://") }.orEmpty()
        }
        val origin = when {
            item.originPath.isNotBlank() -> item.originPath
            item.isReference && item.mediaId > 0 -> dataPathById(item.mediaId)
            item.isReference && !item.path.startsWith("content://") -> item.path
            else -> ""
        }
        val mode = when {
            item.type == ResourceType.TEXT -> "应用内文本文件"
            item.isReference -> "引用相册原图（未复制）"
            else -> "已保存在应用私有目录"
        }
        return StorageLocation(
            mode = mode,
            appPath = appPath,
            originPath = origin,
            originMissing = origin.isNotBlank() && !File(origin).exists(),
        )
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
                    originPath = json.optString("originPath", ""),
                    mediaId = json.optLong("mediaId", -1L),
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
                    chapterSizes = json.optJSONArray("chapterSizes")?.let { array ->
                        (0 until array.length()).map { array.optInt(it, 0) }.filter { it >= 0 }
                    } ?: emptyList(),
                    seamless = json.optBoolean("seamless", false),
                    intro = json.optString("intro", ""),
                    createdAt = json.optLong("createdAt", System.currentTimeMillis()),
                )
            }

            // 引用图片先尝试重新定位（进程被回收后 URI 可能失效），
            // 漫画 / 小说用到的引用再落地成本地文件，保证阅读稳定。
            refreshReferencePaths()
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
                    if (item.originPath.isNotBlank()) put("originPath", item.originPath)
                    if (item.mediaId > 0) put("mediaId", item.mediaId)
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
                    if (comic.chapterSizes.isNotEmpty()) put("chapterSizes", JSONArray(comic.chapterSizes))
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
