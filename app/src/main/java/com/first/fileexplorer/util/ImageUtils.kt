package com.first.fileexplorer.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.first.fileexplorer.data.ComicEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

data class LocalImageResult(
    val bitmap: ImageBitmap? = null,
    val failed: Boolean = false,
)

/** 按需缩放并异步解码图片：path 既可以是本地文件路径，也可以是引用模式的 content URI。 */
@Composable
fun rememberLocalImage(path: String, maxDimension: Int = 1200): LocalImageResult {
    val context = LocalContext.current
    var result by remember(path, maxDimension) { mutableStateOf(LocalImageResult()) }
    LaunchedEffect(path, maxDimension) {
        val bitmap = withContext(Dispatchers.IO) {
            decodeLocalImage(context, path, maxDimension)?.asImageBitmap()
        }
        result = LocalImageResult(bitmap = bitmap, failed = bitmap == null)
    }
    return result
}

fun decodeLocalImage(context: Context, path: String, maxDimension: Int): Bitmap? =
    if (path.startsWith("content://")) {
        decodeFromUri(context, Uri.parse(path), maxDimension)
    } else {
        decodeFromFile(path, maxDimension)
    }

private fun decodeFromFile(path: String, maxDimension: Int): Bitmap? {
    if (!File(path).exists()) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        val sample = sampleSize(longest, maxDimension)
        val decoded = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        ) ?: return@runCatching null
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        applyOrientation(decoded, orientation)
    }.getOrNull()
}

private fun decodeFromUri(context: Context, uri: Uri, maxDimension: Int): Bitmap? = runCatching {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, bounds)
    }
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    if (longest <= 0) return@runCatching null
    val decoded = resolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(
            input,
            null,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize(longest, maxDimension)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        )
    } ?: return@runCatching null
    val orientation = readOrientation(resolver.openInputStream(uri))
    applyOrientation(decoded, orientation)
}.getOrNull()

private fun sampleSize(longest: Int, maxDimension: Int): Int =
    if (longest > maxDimension) ceil(longest.toFloat() / maxDimension).toInt().coerceAtLeast(1) else 1

private fun readOrientation(stream: InputStream?): Int =
    stream?.use { input ->
        runCatching {
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL

private fun applyOrientation(decoded: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
        else -> return decoded
    }
    return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        .also { if (it !== decoded) decoded.recycle() }
}

fun comicColorFilter(effect: ComicEffect): ColorFilter? = when (effect) {
    ComicEffect.ORIGINAL -> null
    else -> {
        val contrast = if (effect == ComicEffect.INK) 1.45f else 1f
        val luminance = floatArrayOf(
            0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, 0f,
            0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, 0f,
            0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        ColorFilter.colorMatrix(ColorMatrix(luminance))
    }
}

fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.CHINA, "%.1f KB", bytes / 1024f)
    else -> String.format(Locale.CHINA, "%.1f MB", bytes / (1024f * 1024f))
}

fun formatDate(timestamp: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(timestamp))
