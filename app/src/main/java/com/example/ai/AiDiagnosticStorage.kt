package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private val Context.aiDiagnosticPrefsDataStore by preferencesDataStore(name = "ai_diagnostic_prefs")

data class UserApiKeyConfig(
    val apiKey: String = "",
    val preferredModel: String = ""
) {
    val isConfigured: Boolean get() = apiKey.isNotBlank()
}

data class PdfRenderResult(
    val imagePath: String,
    val localPdfPath: String,
    val pageIndex: Int,
    val totalPages: Int
)

object AiDiagnosticStorage {

    private val KEY_USER_GEMINI_API_KEY = stringPreferencesKey("user_gemini_api_key")
    private val KEY_PREFERRED_GEMINI_MODEL = stringPreferencesKey("preferred_gemini_model")

    suspend fun loadUserApiKeyConfig(context: Context): UserApiKeyConfig = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = context.applicationContext.aiDiagnosticPrefsDataStore.data.first()
            UserApiKeyConfig(
                apiKey = prefs[KEY_USER_GEMINI_API_KEY].orEmpty().trim(),
                preferredModel = prefs[KEY_PREFERRED_GEMINI_MODEL].orEmpty().trim()
            )
        }.getOrDefault(UserApiKeyConfig())
    }

    suspend fun saveUserApiKeyConfig(
        context: Context,
        apiKey: String,
        preferredModel: String
    ) = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = preferredModel.trim()
        context.applicationContext.aiDiagnosticPrefsDataStore.edit { prefs ->
            if (cleanKey.isBlank()) {
                prefs.remove(KEY_USER_GEMINI_API_KEY)
            } else {
                prefs[KEY_USER_GEMINI_API_KEY] = cleanKey
            }
            if (cleanModel.isBlank()) {
                prefs.remove(KEY_PREFERRED_GEMINI_MODEL)
            } else {
                prefs[KEY_PREFERRED_GEMINI_MODEL] = cleanModel
            }
        }
    }

    suspend fun clearUserApiKeyConfig(context: Context) = withContext(Dispatchers.IO) {
        context.applicationContext.aiDiagnosticPrefsDataStore.edit { prefs ->
            prefs.remove(KEY_USER_GEMINI_API_KEY)
            prefs.remove(KEY_PREFERRED_GEMINI_MODEL)
        }
    }

    fun maskApiKey(key: String): String {
        val clean = key.trim()
        if (clean.length <= 8) return if (clean.isEmpty()) "" else "••••"
        return "${clean.take(6)}••••${clean.takeLast(4)}"
    }

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val sessionListType = Types.newParameterizedType(
        List::class.java,
        SavedDiagnosticSession::class.java
    )
    private val sessionsAdapter = moshi.adapter<List<SavedDiagnosticSession>>(sessionListType).lenient()

    private fun sessionsFile(context: Context): File {
        val dir = File(context.filesDir, "ai_diagnostic").apply { mkdirs() }
        return File(dir, "sessions.json")
    }

    private fun diagramsDir(context: Context): File =
        File(context.filesDir, "ai_diagnostic/diagrams").apply { mkdirs() }

    private fun pdfsDir(context: Context): File =
        File(context.filesDir, "ai_diagnostic/pdfs").apply { mkdirs() }

    suspend fun loadSessions(context: Context): List<SavedDiagnosticSession> = withContext(Dispatchers.IO) {
        runCatching {
            val file = sessionsFile(context)
            if (!file.exists()) return@withContext emptyList()
            val raw = file.readText(Charsets.UTF_8)
            sessionsAdapter.fromJson(raw).orEmpty().sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    suspend fun saveSessions(context: Context, sessions: List<SavedDiagnosticSession>) = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = sessions.sortedByDescending { it.updatedAt }.take(40)
            val json = sessionsAdapter.toJson(trimmed)
            sessionsFile(context).writeText(json, Charsets.UTF_8)
        }
    }

    suspend fun copyDiagramImageFromUri(context: Context, sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBitmap = try {
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input)
                }
            } catch (sec: SecurityException) {
                throw IllegalStateException(
                    "تعذر الوصول إلى الصورة بسبب قيود صلاحيات هذا المجلد. انقل الصورة إلى المعرض أو التنزيلات وحاول مجدداً.",
                    sec
                )
            } ?: throw IllegalArgumentException("تعذر قراءة ملف الصورة المحدد")

            val scaled = scaleBitmapIfNeeded(rawBitmap, maxDimension = 1800)
            if (scaled !== rawBitmap) rawBitmap.recycle()

            val destFile = File(diagramsDir(context), "diag_${UUID.randomUUID()}.jpg")
            FileOutputStream(destFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            scaled.recycle()
            destFile.absolutePath
        }
    }

    suspend fun renderPdfPageToImage(
        context: Context,
        pdfUri: Uri,
        pageIndex: Int = 0
    ): Result<PdfRenderResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cachedPdf = File(pdfsDir(context), "wiring_${UUID.randomUUID()}.pdf")
            try {
                val copied = context.contentResolver.openInputStream(pdfUri)?.use { input ->
                    FileOutputStream(cachedPdf).use { out ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalArgumentException("تعذر فتح ملف المخطط PDF")
                if (copied <= 0L) {
                    cachedPdf.delete()
                    throw IllegalArgumentException("ملف PDF المحدد فارغ أو تعذر قراءته")
                }
            } catch (sec: SecurityException) {
                cachedPdf.delete()
                throw IllegalStateException(
                    "تعذر الوصول إلى ملف PDF في هذا المجلد بسبب قيود النظام. انسخ الملف إلى مجلد التنزيلات (Downloads) أو اختره عبر تطبيق مدير الملفات.",
                    sec
                )
            }

            renderLocalPdfPageToImage(context, cachedPdf.absolutePath, pageIndex).getOrThrow()
        }
    }

    suspend fun renderLocalPdfPageToImage(
        context: Context,
        localPdfPath: String,
        pageIndex: Int = 0
    ): Result<PdfRenderResult> = withContext(Dispatchers.IO) {
        runCatching {
            val localFile = File(localPdfPath)
            if (!localFile.exists() || localFile.length() <= 0L) {
                throw IllegalArgumentException("تعذر العثور على نسخة ملف PDF المحلية. أعد اختيار الملف.")
            }

            val pfd = ParcelFileDescriptor.open(localFile, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                try {
                    PdfRenderer(descriptor).use { renderer ->
                        val pageCount = renderer.pageCount
                        if (pageCount <= 0) throw IllegalArgumentException("ملف PDF لا يحتوي على صفحات")
                        val safeIndex = pageIndex.coerceIn(0, pageCount - 1)
                        renderer.openPage(safeIndex).use { page ->
                            val scale = (1800f / maxOf(page.width, page.height).coerceAtLeast(1)).coerceIn(1.2f, 3.0f)
                            val widthPx = (page.width * scale).toInt().coerceIn(800, 2200)
                            val heightPx = (page.height * scale).toInt().coerceIn(800, 2200)
                            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
                            Canvas(bitmap).drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val outFile = File(diagramsDir(context), "pdf_p${safeIndex + 1}_${UUID.randomUUID()}.jpg")
                            FileOutputStream(outFile).use { fos ->
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                            }
                            bitmap.recycle()
                            PdfRenderResult(
                                imagePath = outFile.absolutePath,
                                localPdfPath = localPdfPath,
                                pageIndex = safeIndex,
                                totalPages = pageCount
                            )
                        }
                    }
                } catch (e: SecurityException) {
                    throw IllegalArgumentException("ملف PDF محمي بكلمة مرور ولا يمكن فتحه مباشرة.", e)
                } catch (e: java.io.IOException) {
                    throw IllegalArgumentException("الملف المختار ليس ملف PDF صالحاً أو أنه تالف.", e)
                }
            }
        }
    }

    suspend fun loadBitmapForAi(filePath: String, maxDimension: Int = 1600): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(filePath)
            if (!file.exists()) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDimension * 2 ||
                (bounds.outHeight / sampleSize) > maxDimension * 2
            ) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@withContext null
            val scaled = scaleBitmapIfNeeded(decoded, maxDimension)
            if (scaled !== decoded) decoded.recycle()
            scaled
        }.getOrNull()
    }

    private fun scaleBitmapIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
        val w = source.width
        val h = source.height
        val maxSide = maxOf(w, h)
        if (maxSide <= maxDimension || maxSide <= 0) return source
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
