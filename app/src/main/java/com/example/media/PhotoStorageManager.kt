package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.InspectionPhotoItem
import com.example.model.PhotoPhase
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object PhotoStorageManager {

    private const val PHOTOS_DIR = "inspection_photos"
    private const val PROFILE_PHOTOS_DIR = "profile_photos"
    private const val CAMERA_CACHE_DIR = "camera"
    private const val MAX_DIMENSION_PX = 1280
    private const val MAX_PROFILE_DIMENSION_PX = 512

    fun createCameraTempUri(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 2 * 60 * 60 * 1000L
        dir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }
        val tempFile = File(dir, "cam_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return tempFile to uri
    }

    fun savePickedPhoto(
        context: Context,
        sourceUri: Uri,
        phase: PhotoPhase,
        caption: String = ""
    ): Result<InspectionPhotoItem> = runCatching {
        val dir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
        val photoId = UUID.randomUUID().toString()
        val outFile = File(dir, "insp_${photoId}.jpg")

        val decoded = decodeOrientedBitmap(context, sourceUri)
            ?: throw IllegalStateException("تعذر قراءة الصورة المختارة")

        val scaled = scaleDownIfNeeded(decoded, MAX_DIMENSION_PX)
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        if (scaled !== decoded) {
            scaled.recycle()
        }
        decoded.recycle()

        InspectionPhotoItem(
            id = photoId,
            filePath = outFile.absolutePath,
            phase = phase,
            caption = caption.trim(),
            capturedAt = System.currentTimeMillis()
        )
    }

    fun saveProfilePhoto(
        context: Context,
        sourceUri: Uri
    ): Result<String> = runCatching {
        val dir = File(context.filesDir, PROFILE_PHOTOS_DIR).apply { mkdirs() }
        val photoId = UUID.randomUUID().toString()
        val outFile = File(dir, "avatar_${photoId}.jpg")

        val decoded = decodeOrientedBitmap(context, sourceUri)
            ?: throw IllegalStateException("تعذر قراءة صورة الملف الشخصي")

        val scaled = scaleDownIfNeeded(decoded, MAX_PROFILE_DIMENSION_PX)
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
        }
        if (scaled !== decoded) {
            scaled.recycle()
        }
        decoded.recycle()

        outFile.absolutePath
    }

    fun deletePhotoFile(filePath: String) {
        if (filePath.isBlank()) return
        runCatching {
            val f = File(filePath)
            val parentName = f.parentFile?.name
            if (f.exists() && (parentName == PHOTOS_DIR || parentName == PROFILE_PHOTOS_DIR || parentName == CAMERA_CACHE_DIR)) {
                f.delete()
            }
        }
    }

    private fun decodeOrientedBitmap(context: Context, sourceUri: Uri): Bitmap? {
        val rotationDegrees = context.contentResolver.openInputStream(sourceUri)?.use { exifStream ->
            runCatching {
                val exif = ExifInterface(exifStream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)
        } ?: 0f

        val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null

        if (rotationDegrees == 0f) return decoded

        val matrix = Matrix().apply { postRotate(rotationDegrees) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) {
            decoded.recycle()
        }
        return rotated
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w.toFloat(), maxDim.toFloat() / h.toFloat())
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
