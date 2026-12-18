package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ImageStorageManager(private val context: Context) {

    private val drawingsDir: File
        get() = File(context.filesDir, "drawings").apply { if (!exists()) mkdirs() }

    private val processedDir: File
        get() = File(drawingsDir, "processed").apply { if (!exists()) mkdirs() }

    private val stagesDir: File
        get() = File(drawingsDir, "stages").apply { if (!exists()) mkdirs() }

    private val captureCacheDir: File
        get() = File(context.cacheDir, "camera_captures").apply { if (!exists()) mkdirs() }

    fun createCameraCaptureUri(): Pair<Uri, File> {
        val tempFile = File(captureCacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return uri to tempFile
    }

    suspend fun importFromUri(uri: Uri, maxDimension: Int = 1800): Result<ImportedImage> =
        withContext(Dispatchers.IO) {
            runCatching {
                val suggestedName = queryDisplayName(uri)
                    ?.substringBeforeLast(".")
                    ?.replace("_", " ")
                    ?.replace("-", " ")
                    ?.trim()
                    ?.ifBlank { "New Drawing" }
                    ?: "New Drawing"

                val bitmap = decodeSampledBitmapFromUri(uri, maxDimension)
                    ?: error("Could not decode image. Supported formats: JPG, PNG, WebP.")

                val rotated = applyExifRotation(uri, bitmap)
                val targetFile = File(drawingsDir, "ref_${UUID.randomUUID()}.png")
                FileOutputStream(targetFile).use { out ->
                    rotated.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                if (rotated !== bitmap) bitmap.recycle()
                rotated.recycle()

                ImportedImage(
                    path = targetFile.absolutePath,
                    suggestedTitle = suggestedName.replaceFirstChar { it.uppercase() }
                )
            }
        }

    suspend fun importFromDrawableRes(resId: Int, fileName: String): String =
        withContext(Dispatchers.IO) {
            val targetFile = File(drawingsDir, fileName)
            if (targetFile.exists()) return@withContext targetFile.absolutePath
            val bitmap = BitmapFactory.decodeResource(context.resources, resId)
                ?: error("Missing drawable resource")
            val scaled = scaleDownIfNeeded(bitmap, 1600)
            FileOutputStream(targetFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            if (scaled !== bitmap) bitmap.recycle()
            bitmap.recycle()
            targetFile.absolutePath
        }

    suspend fun saveProcessedBitmap(drawingId: Long, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val target = File(processedDir, "proc_${drawingId}_${System.currentTimeMillis()}.png")
            // Clean older processed files for this drawingId
            processedDir.listFiles { _, name -> name.startsWith("proc_${drawingId}_") }
                ?.forEach { it.delete() }
            FileOutputStream(target).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            target.absolutePath
        }

    suspend fun saveStageBitmap(drawingId: Long, stageIndex: Int, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val target = File(stagesDir, "stage_${drawingId}_${stageIndex}.png")
            FileOutputStream(target).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            target.absolutePath
        }

    suspend fun deleteDrawingFiles(drawing: DrawingEntity) = withContext(Dispatchers.IO) {
        runCatching { File(drawing.originalPath).takeIf { it.exists() }?.delete() }
        drawing.processedPath?.let { path ->
            runCatching { File(path).takeIf { it.exists() }?.delete() }
        }
        drawing.guidedStages.forEach { path ->
            runCatching { File(path).takeIf { it.exists() }?.delete() }
        }
        Unit
    }

    suspend fun getTotalStorageBytes(): Long = withContext(Dispatchers.IO) {
        folderSize(drawingsDir) + folderSize(captureCacheDir)
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        var cleared = 0L
        captureCacheDir.listFiles()?.forEach { file ->
            cleared += file.length()
            file.delete()
        }
        cleared
    }

    suspend fun loadBitmapForProcessing(path: String, maxDimension: Int = 1024): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = File(path)
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sample = calculateInSampleSize(bounds, maxDimension, maxDimension)
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(path, options) ?: return@withContext null
            scaleDownIfNeeded(decoded, maxDimension)
        }

    private fun decodeSampledBitmapFromUri(uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds, maxDim, maxDim)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: return null
        return scaleDownIfNeeded(decoded, maxDim)
    }

    private fun applyExifRotation(uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    ExifInterface(input).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }
            } else {
                ExifInterface.ORIENTATION_NORMAL
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqW: Int, reqH: Int): Int {
        val height = options.outHeight
        val width = options.outWidth
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}

data class ImportedImage(
    val path: String,
    val suggestedTitle: String
)
