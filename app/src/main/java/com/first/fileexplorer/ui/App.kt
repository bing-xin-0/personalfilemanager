package com.first.fileexplorer.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.first.fileexplorer.data.ImportMode
import com.first.fileexplorer.data.ImportSummary
import com.first.fileexplorer.data.LibraryRepository
import com.first.fileexplorer.data.ResourceItem
import com.first.fileexplorer.data.SettingsRepository
import com.first.fileexplorer.ui.screens.AlbumDetailScreen
import com.first.fileexplorer.ui.screens.AlbumsScreen
import com.first.fileexplorer.ui.screens.ComicDetailScreen
import com.first.fileexplorer.ui.screens.ComicHomeScreen
import com.first.fileexplorer.ui.screens.ComicReaderScreen
import com.first.fileexplorer.ui.screens.ComicsScreen
import com.first.fileexplorer.ui.screens.FeaturesScreen
import com.first.fileexplorer.ui.screens.HomeScreen
import com.first.fileexplorer.ui.screens.ImageViewerScreen
import com.first.fileexplorer.ui.screens.LibraryScreen
import com.first.fileexplorer.ui.screens.NovelHomeScreen
import com.first.fileexplorer.ui.screens.NovelHubScreen
import com.first.fileexplorer.ui.screens.NovelReaderScreen
import com.first.fileexplorer.ui.screens.SettingsScreen
import com.first.fileexplorer.ui.screens.TextEditorScreen
import java.io.File

sealed interface Screen {
    data object Home : Screen
    data object Library : Screen
    data object Albums : Screen
    data object Features : Screen
    data object Comics : Screen
    data object NovelHub : Screen
    data object Settings : Screen
    data class TextEditor(val itemId: String? = null) : Screen
    data class NovelHome(val itemId: String) : Screen
    data class NovelReader(val itemId: String) : Screen
    data class AlbumDetail(val albumId: String) : Screen
    data class ComicHome(val comicId: String) : Screen
    data class ComicDetail(val comicId: String) : Screen
    data class ComicReader(val comicId: String) : Screen
    data class ImageViewer(val ids: List<String>, val startIndex: Int = 0) : Screen
}

/** 页面栈本身不实现 Parcelable，用字符串编码保存到 Bundle，避免旋转屏幕后回到首页。 */
private object ScreenSaver {
    fun encode(screen: Screen): String = when (screen) {
        Screen.Home -> "home"
        Screen.Library -> "library"
        Screen.Albums -> "albums"
        Screen.Features -> "features"
        Screen.Comics -> "comics"
        Screen.NovelHub -> "novelhub"
        Screen.Settings -> "settings"
        is Screen.TextEditor -> "texteditor:${screen.itemId.orEmpty()}"
        is Screen.NovelHome -> "novelhome:${screen.itemId}"
        is Screen.NovelReader -> "novelreader:${screen.itemId}"
        is Screen.AlbumDetail -> "albumdetail:${screen.albumId}"
        is Screen.ComicHome -> "comichome:${screen.comicId}"
        is Screen.ComicDetail -> "comicdetail:${screen.comicId}"
        is Screen.ComicReader -> "comicreader:${screen.comicId}"
        is Screen.ImageViewer -> "imageviewer:${screen.startIndex}:${screen.ids.joinToString(",")}"
    }

    fun decode(value: String): Screen? {
        val separator = value.indexOf(':')
        val key = if (separator < 0) value else value.substring(0, separator)
        val payload = if (separator < 0) "" else value.substring(separator + 1)
        return when (key) {
            "home" -> Screen.Home
            "library" -> Screen.Library
            "albums" -> Screen.Albums
            "features" -> Screen.Features
            "comics" -> Screen.Comics
            "novelhub" -> Screen.NovelHub
            "settings" -> Screen.Settings
            "texteditor" -> Screen.TextEditor(payload.ifBlank { null })
            "novelhome" -> Screen.NovelHome(payload)
            "novelreader" -> Screen.NovelReader(payload)
            "albumdetail" -> Screen.AlbumDetail(payload)
            "comichome" -> Screen.ComicHome(payload)
            "comicdetail" -> Screen.ComicDetail(payload)
            "comicreader" -> Screen.ComicReader(payload)
            "imageviewer" -> {
                val parts = payload.split(":", limit = 2)
                val start = parts.getOrNull(0)?.toIntOrNull() ?: 0
                val ids = parts.getOrNull(1)?.split(",")?.filter { it.isNotBlank() }.orEmpty()
                if (ids.isEmpty()) null else Screen.ImageViewer(ids, start)
            }
            else -> null
        }
    }
}

private val BackStackSaver = listSaver<SnapshotStateList<Screen>, String>(
    save = { stack -> stack.map(ScreenSaver::encode) },
    restore = { saved ->
        mutableStateListOf<Screen>().apply {
            addAll(saved.mapNotNull(ScreenSaver::decode))
            if (isEmpty()) add(Screen.Home)
        }
    },
)

data class AppActions(
    val navigate: (Screen) -> Unit,
    val switchTab: (Screen) -> Unit,
    val back: () -> Unit,
    val pickImages: () -> Unit,
    /** 功能页直接导入图片：target 用于弹窗标题，回调返回新资源的 ID。 */
    val importImagesFor: (String, (List<String>) -> Unit) -> Unit,
    val pickText: () -> Unit,
    val capture: () -> Unit,
    val toast: (String) -> Unit,
)

@Composable
fun AppRoot() {
    val backStack = rememberSaveable(saver = BackStackSaver) { mutableStateListOf<Screen>(Screen.Home) }
    val current = backStack.last()

    fun navigate(screen: Screen) {
        backStack.add(screen)
    }

    fun switchTab(screen: Screen) {
        backStack.clear()
        backStack.add(screen)
    }

    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    BackHandler(enabled = backStack.size > 1) { back() }

    val context = LocalContext.current
    val cameraUri = remember { mutableStateOf<Uri?>(null) }
    val cameraFile = remember { mutableStateOf<File?>(null) }
    var showImageSourceDialog by remember { mutableStateOf(false) }
    var importTarget by remember { mutableStateOf<String?>(null) }
    var importCallback by remember { mutableStateOf<((List<String>) -> Unit)?>(null) }
    val toast: (String) -> Unit = { message ->
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(LibraryRepository.storageError) {
        LibraryRepository.storageError?.let { message ->
            toast(message)
            LibraryRepository.clearStorageError()
        }
    }

    fun reportImport(imported: List<ResourceItem>, requestedMode: ImportMode) {
        if (imported.isEmpty()) {
            toast("没有导入图片")
            return
        }
        val referenced = imported.count { it.isReference }
        val copied = imported.size - referenced
        toast(
            when {
                requestedMode == ImportMode.REFERENCE && copied > 0 && referenced > 0 ->
                    "已引用 $referenced 张，$copied 张因来源限制已复制"
                requestedMode == ImportMode.REFERENCE && copied > 0 ->
                    "该来源不支持长期引用，已复制 $copied 张图片"
                requestedMode == ImportMode.REFERENCE -> "已引用导入 $referenced 张图片"
                else -> "已复制导入 ${imported.size} 张图片"
            },
        )
    }

    // 移动模式的最后一步：照片已经安全写入应用内，再由系统弹窗确认删除相册原图。
    var moveCount by remember { mutableStateOf(0) }
    var moveKept by remember { mutableStateOf(0) }
    val moveDeleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val deleted = result.resultCode == Activity.RESULT_OK
        val keptPart = if (moveKept > 0) "，另有 $moveKept 张来源不支持移动，仅复制" else ""
        toast(
            if (deleted) {
                "已移动 $moveCount 张$keptPart"
            } else {
                "已导入 ${moveCount + moveKept} 张，原图保留（未确认删除）"
            },
        )
        moveCount = 0
        moveKept = 0
    }

    fun requestMoveDelete(uris: List<Uri>, count: Int, kept: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            toast("系统版本不支持删除原图，已复制 ${count + kept} 张")
            return
        }
        moveCount = count
        moveKept = kept
        runCatching {
            val pending = MediaStore.createDeleteRequest(context.contentResolver, uris)
            moveDeleteLauncher.launch(
                IntentSenderRequest.Builder(pending.intentSender).build(),
            )
        }.onFailure {
            moveCount = 0
            moveKept = 0
            toast("无法删除原图，已复制 ${count + kept} 张")
        }
    }

    fun handleImported(summary: ImportSummary, requestedMode: ImportMode) {
        val imported = summary.items
        when {
            imported.isEmpty() -> toast("没有导入图片")
            requestedMode == ImportMode.MOVE -> Unit // 等删除原图的结果出来后统一提示
            else -> reportImport(imported, requestedMode)
        }
        importCallback?.invoke(imported.map { it.id })
        importCallback = null
        importTarget = null
        if (requestedMode == ImportMode.MOVE && imported.isNotEmpty()) {
            val movable = summary.pendingDelete.size
            when {
                movable == 0 -> toast("该来源无法移动，已复制 ${imported.size} 张（原图保留）")
                else -> requestMoveDelete(summary.pendingDelete, movable, imported.size - movable)
            }
        }
    }

    fun dismissImageSourceDialog() {
        showImageSourceDialog = false
        importTarget = null
        importCallback = null
    }

    // 图库来源：用系统应用选择器打开，让用户直接选手机自带的相册 App。
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            importCallback = null
            importTarget = null
            return@rememberLauncherForActivityResult
        }
        val data = result.data ?: run {
            importCallback = null
            importTarget = null
            return@rememberLauncherForActivityResult
        }
        val uris = mutableListOf<Uri>()
        data.clipData?.let { clip ->
            for (index in 0 until clip.itemCount) uris.add(clip.getItemAt(index).uri)
        }
        data.data?.let { uris.add(it) }
        // 漫画分镜 / 小说插图使用单独的导入方式，默认引用，避免整章图片再复制一份。
        val mode = if (importTarget != null) {
            SettingsRepository.workImportMode
        } else {
            SettingsRepository.imageImportMode
        }
        handleImported(LibraryRepository.importImages(uris.distinct(), mode), mode)
    }

    fun launchGallery() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        runCatching {
            galleryLauncher.launch(Intent.createChooser(intent, "选择图片来源"))
        }.onFailure { toast("没有可用的图库应用") }
    }

    val mediaPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) toast("未获得相册权限，移动 / 引用会回退为复制")
        launchGallery()
    }

    fun openGallerySource() {
        // 已经拿到权限（含 Android 14 的“仅部分照片”）时不再重复弹窗，直接打开相册。
        val alreadyGranted = ContextCompat.checkSelfPermission(context, mediaPermission) ==
            PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                ) == PackageManager.PERMISSION_GRANTED)
        val mode = if (importTarget != null) {
            SettingsRepository.workImportMode
        } else {
            SettingsRepository.imageImportMode
        }
        if (mode != ImportMode.COPY && !alreadyGranted) {
            permissionLauncher.launch(mediaPermission)
        } else {
            launchGallery()
        }
    }

    // 文件管理器来源：系统文档选择器，可取得长期引用权限。
    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        val mode = if (importTarget != null) {
            SettingsRepository.workImportMode
        } else {
            SettingsRepository.imageImportMode
        }
        handleImported(LibraryRepository.importImages(uris, mode), mode)
    }

    val textPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val imported = LibraryRepository.importText(uri)
        toast(if (imported == null) "文本读取失败" else "已导入《${imported.name}》")
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        if (!success) {
            toast("已取消拍摄")
            importCallback = null
            importTarget = null
        } else {
            val imported = cameraFile.value?.let { LibraryRepository.importCameraPhoto(it) }
            cameraUri.value = null
            cameraFile.value = null
            if (imported == null) {
                toast("照片保存失败")
                importCallback?.invoke(emptyList())
                importCallback = null
                importTarget = null
            } else {
                val openViewer = importCallback == null
                handleImported(ImportSummary(listOf(imported)), ImportMode.COPY)
                // 普通拍照后直接展示新照片，让用户确认它已经进入资源管理器。
                if (openViewer) navigate(Screen.ImageViewer(listOf(imported.id), 0))
            }
        }
    }

    fun capture() {
        val folder = File(context.filesDir, "camera").apply { if (!exists()) mkdirs() }
        val file = File(folder, "${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraUri.value = uri
        cameraFile.value = file
        cameraLauncher.launch(uri)
    }

    val actions = AppActions(
        navigate = { navigate(it) },
        switchTab = { switchTab(it) },
        back = { back() },
        pickImages = {
            importTarget = null
            importCallback = null
            showImageSourceDialog = true
        },
        importImagesFor = { target, callback ->
            importTarget = target
            importCallback = callback
            showImageSourceDialog = true
        },
        pickText = { textPicker.launch(arrayOf("text/plain", "application/json", "*/*")) },
        capture = { capture() },
        toast = toast,
    )

    when (current) {
        Screen.Home -> HomeScreen(actions)
        Screen.Library -> LibraryScreen(actions)
        Screen.Albums -> AlbumsScreen(actions)
        Screen.Features -> FeaturesScreen(actions)
        Screen.Comics -> ComicsScreen(actions)
        Screen.NovelHub -> NovelHubScreen(actions)
        Screen.Settings -> SettingsScreen(actions)
        is Screen.TextEditor -> TextEditorScreen(actions, current.itemId)
        is Screen.NovelHome -> NovelHomeScreen(actions, current.itemId)
        is Screen.NovelReader -> NovelReaderScreen(actions, current.itemId)
        is Screen.AlbumDetail -> AlbumDetailScreen(actions, current.albumId)
        is Screen.ComicHome -> ComicHomeScreen(actions, current.comicId)
        is Screen.ComicDetail -> ComicDetailScreen(actions, current.comicId)
        is Screen.ComicReader -> ComicReaderScreen(actions, current.comicId)
        is Screen.ImageViewer -> ImageViewerScreen(actions, current.ids, current.startIndex)
    }

    if (showImageSourceDialog) {
        AlertDialog(
            onDismissRequest = { dismissImageSourceDialog() },
            title = {
                Text(
                    when (importTarget) {
                        "comic" -> "导入分镜"
                        "novel", "novel-insert" -> "插入插图"
                        else -> "选择图片来源"
                    },
                )
            },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    // 分镜 / 插图有单独的导入方式，弹窗里显示的是本次实际生效的方式。
                    val effectiveMode = if (importTarget != null) {
                        SettingsRepository.workImportMode
                    } else {
                        SettingsRepository.imageImportMode
                    }
                    TextButton(
                        onClick = { showImageSourceDialog = false; openGallerySource() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("图库 / 相册（可选择手机自带相册）", modifier = Modifier.fillMaxWidth())
                    }
                    TextButton(
                        onClick = {
                            showImageSourceDialog = false
                            documentPicker.launch(arrayOf("image/*"))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("文件管理器", modifier = Modifier.fillMaxWidth()) }
                    TextButton(
                        onClick = { showImageSourceDialog = false; capture() },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("拍照", modifier = Modifier.fillMaxWidth()) }
                    Text(
                        "当前导入方式：${
                            when (effectiveMode) {
                                ImportMode.COPY -> "复制"
                                ImportMode.MOVE -> "移动（会删除相册原图）"
                                ImportMode.REFERENCE -> "引用（不复制文件）"
                            }
                        }${if (importTarget != null) " · 分镜 / 插图设置" else ""}，可在设置中修改",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp, top = 8.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { dismissImageSourceDialog() }) { Text("取消") }
            },
        )
    }
}
