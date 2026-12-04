package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.model.InspectionPhotoItem
import com.example.model.PhotoPhase
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object PhotoStorageManager {

    private const val PHOTOS_DIR = "inspection_photos"
    private const val MAX_DIMENSION_PX = 1280

    fun savePickedPhoto(
        context: Context,
        sourceUri: Uri,
        phase: PhotoPhase,
        caption: String = ""
    ): Result<InspectionPhotoItem> = runCatching {
        val dir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
        val photoId = UUID.randomUUID().toString()
        val outFile = File(dir, "insp_${photoId}.jpg")

        val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: throw IllegalStateException("تعذر قراءة الصورة المختارة")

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

    fun deletePhotoFile(filePath: String) {
        if (filePath.isBlank()) return
        runCatching {
            val f = File(filePath)
            if (f.exists() && f.parentFile?.name == PHOTOS_DIR) {
                f.delete()
            }
        }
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
