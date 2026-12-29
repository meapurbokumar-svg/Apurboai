package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

private const val TAG = "ImageAttachmentStore"
private const val MAX_IMAGE_DIMENSION = 1280
private const val JPEG_QUALITY = 84

/**
 * Persists user-picked Photo Picker images into app-internal storage,
 * resizing and compressing them so inline Gemini multimodal requests stay fast
 * and well below the 20 MB payload limit.
 */
class ImageAttachmentStore(private val context: Context) {

    private val attachmentsDir: File
        get() = File(context.filesDir, "attachments").apply {
            if (!exists()) mkdirs()
        }

    suspend fun importFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bitmap = decodeAndResize(uri) ?: return@withContext null
            val rotated = applyExifRotation(uri, bitmap)
            val file = File(attachmentsDir, "img_${UUID.randomUUID()}.jpg")
            FileOutputStream(file).use { out ->
                rotated.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (rotated !== bitmap) {
                bitmap.recycle()
            }
            rotated.recycle()
            file.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import photo attachment", e)
            null
        }
    }

    suspend fun loadBitmapForModel(path: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val file = File(path)
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIMENSION)
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(path, options) ?: return@withContext null
            scaleDownIfNeeded(decoded, MAX_IMAGE_DIMENSION)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap for model: $path", e)
            null
        }
    }

    suspend fun deleteFile(path: String) = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.absolutePath == attachmentsDir.absolutePath) {
                file.delete()
            }
        }
    }

    suspend fun deleteAllFiles() = withContext(Dispatchers.IO) {
        runCatching {
            attachmentsDir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun decodeAndResize(uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIMENSION)
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: return null

        return scaleDownIfNeeded(decoded, MAX_IMAGE_DIMENSION)
    }

    private fun applyExifRotation(uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) {
                bitmap
            } else {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            }
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun calculateSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while (max(width / sample, height / sample) > maxDim * 1.5f) {
            sample *= 2
        }
        return sample
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        if (scaled !== bitmap) {
            bitmap.recycle()
        }
        return scaled
    }
}
