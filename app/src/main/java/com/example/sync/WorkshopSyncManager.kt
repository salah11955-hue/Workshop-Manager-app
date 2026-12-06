package com.example.sync

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.DistanceUnit
import com.example.model.InvoiceCalculator
import java.io.File
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WorkshopSyncManager {

    fun exportBundleToShareUri(context: Context, bundle: WorkshopSyncBundle): Uri {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        exportDir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(bundle.exportedAt))
        val prefix = if (bundle.syncScope == "FULL") "workshop_sync" else "workshop_delta"
        val outFile = File(exportDir, "${prefix}_$stamp.json")
        outFile.writeText(SyncBundleCodec.encode(bundle), Charsets.UTF_8)

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
    }

    fun buildLocalShareChooserIntent(
        context: Context,
        fileUri: Uri,
        workshopName: String
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_STREAM, fileUri)
            putExtra(Intent.EXTRA_SUBJECT, "مزامنة بيانات $workshopName")
            putExtra(
                Intent.EXTRA_TEXT,
                "ملف مزامنة ورشة الصيانة ($workshopName) - افتحه في تطبيق مدير الورشة"
            )
            clipData = ClipData.newUri(context.contentResolver, "WorkshopSync", fileUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "إرسال عبر Quick Share أو البلوتوث")
    }

    fun buildCustomerStatusShareIntent(
        order: RepairOrderEntity,
        workshopName: String,
        currency: String,
        distanceUnit: DistanceUnit = order.odometerUnit
    ): Intent {
        val resolvedUnit = order.odometerUnit
        val tasks = TaskItemsCodec.decode(order.partsJson)
        val payments = com.example.data.local.PaymentRecordsCodec.decode(order.paymentsJson)
        val resolvedPaid = InvoiceCalculator.resolvePaidAmount(payments, order.paidAmount)
        val totals = InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = order.laborCost,
            discountAmount = order.discountAmount,
            taxRatePercent = order.taxRatePercent,
            paidAmount = resolvedPaid
        )
        val doneCount = tasks.count { it.isDone }
        val message = buildString {
            appendLine("🔧 $workshopName")
            appendLine("تحديث حالة الصيانة (${order.orderCode})")
            appendLine("━━━━━━━━━━━━━━")
            appendLine("السيارة: ${order.vehicleMakeModel} (${order.plateNumber})")
            appendLine("المرحلة الحالية: ${order.stage.arabicLabel}")
            if (order.technicianName.isNotBlank()) {
                appendLine("الفني المسؤول: ${order.technicianName} (${order.bayNumber})")
            }
            if (order.mileageKm > 0) {
                appendLine("قراءة العداد: ${order.mileageKm} ${resolvedUnit.shortLabel}")
            }
            if (tasks.isNotEmpty()) {
                appendLine("الأعمال المنجزة: $doneCount من ${tasks.size}")
            }
            if (order.mechanicNotes.isNotBlank()) {
                appendLine("ملاحظات الفني: ${order.mechanicNotes}")
            }
            if (totals.grandTotal > 0.0) {
                appendLine("الإجمالي شامل الضريبة: ${String.format(Locale.US, "%.0f", totals.grandTotal)} $currency")
                if (totals.paidAmount > 0.0) {
                    appendLine("المدفوع: ${String.format(Locale.US, "%.0f", totals.paidAmount)} $currency")
                }
                if (totals.remainingAmount > 0.0) {
                    appendLine("المبلغ المتبقي: ${String.format(Locale.US, "%.0f", totals.remainingAmount)} $currency")
                }
            }
            if (order.nextServiceKm > 0) {
                appendLine("تنبيه الصيانة القادمة عند: ${order.nextServiceKm} ${resolvedUnit.shortLabel}")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        return Intent.createChooser(intent, "مشاركة حالة الإصلاح مع العميل")
    }

    fun readSyncBundleFromUri(context: Context, uri: Uri): Result<WorkshopSyncBundle> {
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes()
            } ?: throw IllegalStateException("تعذر فتح الملف المحدد")

            if (bytes.isEmpty()) {
                throw IllegalArgumentException("الملف المحدد فارغ")
            }

            val rawText = decodeTextBytes(bytes)
            SyncBundleCodec.decode(rawText).getOrThrow()
        }
    }

    private fun decodeTextBytes(bytes: ByteArray): String {
        val charset: Charset
        val offset: Int
        when {
            bytes.size >= 3 &&
                bytes[0] == 0xEF.toByte() &&
                bytes[1] == 0xBB.toByte() &&
                bytes[2] == 0xBF.toByte() -> {
                charset = Charsets.UTF_8
                offset = 3
            }
            bytes.size >= 2 &&
                bytes[0] == 0xFE.toByte() &&
                bytes[1] == 0xFF.toByte() -> {
                charset = Charsets.UTF_16BE
                offset = 2
            }
            bytes.size >= 2 &&
                bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xFE.toByte() -> {
                charset = Charsets.UTF_16LE
                offset = 2
            }
            else -> {
                charset = Charsets.UTF_8
                offset = 0
            }
        }
        return String(bytes, offset, bytes.size - offset, charset)
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> {
        return runCatching {
            val stream = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                ?: context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("تعذر الكتابة في المسار المحدد")
            stream.use { out ->
                out.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(content)
                }
            }
        }
    }

    fun suggestedBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "workshop_backup_$stamp.json"
    }

    fun suggestedCsvFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "workshop_report_$stamp.csv"
    }
}
