package com.example.invoice

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.InvoiceCalculator
import com.example.util.ArabicFormatters
import java.io.File
import java.io.FileOutputStream

object InvoicePdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 points at 72 DPI
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun generateOrderInvoicePdf(
        context: Context,
        order: RepairOrderEntity,
        workshopName: String,
        currency: String
    ): Result<Uri> = runCatching {
        val cairoTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT

        val tasks = TaskItemsCodec.decode(order.partsJson)
        val totals = InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = order.laborCost,
            discountAmount = order.discountAmount,
            taxRatePercent = order.taxRatePercent,
            paidAmount = order.paidAmount
        )

        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val navyPaint = Paint().apply { color = Color.parseColor("#11273C") }
        val orangePaint = Paint().apply { color = Color.parseColor("#E85D04") }
        val cardBgPaint = Paint().apply { color = Color.parseColor("#F4F6F9") }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val headerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
        }
        val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 11f
            typeface = cairoTypeface
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#11273C")
            textSize = 13f
            typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 11.5f
            typeface = cairoTypeface
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
            typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
        }
        val totalAccentPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E85D04")
            textSize = 14f
            typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
        }

        // Top Header Band
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, navyPaint)
        canvas.drawRect(0f, 96f, PAGE_WIDTH.toFloat(), 102f, orangePaint)

        var y = 22f
        val contentWidth = (PAGE_WIDTH - MARGIN * 2).toInt()
        drawRtlText(canvas, workshopName, MARGIN, y, contentWidth, headerTitlePaint)
        y += 28f
        drawRtlText(
            canvas,
            "فاتورة وتقرير صيانة معتمد • رقم الأمر: ${order.orderCode} • التاريخ: ${ArabicFormatters.formatDateTime(System.currentTimeMillis())}",
            MARGIN,
            y,
            contentWidth,
            headerSubPaint
        )

        y = 122f

        // Customer & Vehicle Card
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 114f, 10f, 10f, cardBgPaint)
        var cardY = y + 12f
        drawRtlText(canvas, "بيانات العميل والمركبة", MARGIN + 12f, cardY, contentWidth - 24, sectionTitlePaint)
        cardY += 22f
        drawRtlText(
            canvas,
            "العميل: ${order.customerName}    |    الجوال: ${order.customerPhone.ifBlank { "—" }}",
            MARGIN + 12f,
            cardY,
            contentWidth - 24,
            bodyPaint
        )
        cardY += 20f
        drawRtlText(
            canvas,
            "المركبة: ${order.vehicleMakeModel}    |    اللوحة: ${order.plateNumber.ifBlank { "—" }}",
            MARGIN + 12f,
            cardY,
            contentWidth - 24,
            bodyPaint
        )
        cardY += 20f
        val mileageText = if (order.mileageKm > 0) "${order.mileageKm} كم" else "—"
        val nextMileageText = if (order.nextServiceKm > 0) "${order.nextServiceKm} كم" else "—"
        drawRtlText(
            canvas,
            "رقم الشاسيه: ${order.vinNumber.ifBlank { "—" }}  |  العداد: $mileageText  |  الصيانة القادمة: $nextMileageText",
            MARGIN + 12f,
            cardY,
            contentWidth - 24,
            bodyPaint
        )

        y += 130f

        // Work summary
        drawRtlText(canvas, "وصف العطل والأعمال المنفذة", MARGIN, y, contentWidth, sectionTitlePaint)
        y += 20f
        y += drawRtlText(canvas, order.issueSummary, MARGIN, y, contentWidth, bodyPaint) + 8f
        if (order.mechanicNotes.isNotBlank()) {
            y += drawRtlText(canvas, "تقرير الفني: ${order.mechanicNotes}", MARGIN, y, contentWidth, bodyPaint) + 8f
        }
        drawRtlText(
            canvas,
            "المرحلة: ${order.stage.arabicLabel}  •  الضمان: ${order.warrantyDays} يوم",
            MARGIN,
            y,
            contentWidth,
            boldBodyPaint
        )
        y += 26f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 14f

        // Itemized Parts & Labor
        drawRtlText(canvas, "تفاصيل القطع والمصنعية", MARGIN, y, contentWidth, sectionTitlePaint)
        y += 24f

        if (tasks.isEmpty()) {
            drawRtlText(canvas, "• لم تُضف قطع غيار منفصلة", MARGIN, y, contentWidth, bodyPaint)
            y += 20f
        } else {
            tasks.take(14).forEach { item ->
                if (y < PAGE_HEIGHT - 220f) {
                    val statusTag = if (item.isDone) "✓" else "•"
                    drawRtlText(
                        canvas,
                        "$statusTag ${item.title} — ${ArabicFormatters.formatCurrency(item.cost, currency)}",
                        MARGIN,
                        y,
                        contentWidth,
                        bodyPaint
                    )
                    y += 19f
                }
            }
        }

        drawRtlText(
            canvas,
            "• أجور اليد والمصنعية — ${ArabicFormatters.formatCurrency(totals.laborCost, currency)}",
            MARGIN,
            y,
            contentWidth,
            bodyPaint
        )
        y += 24f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 14f

        // Totals Summary Box
        val boxTop = y
        canvas.drawRoundRect(MARGIN, boxTop, PAGE_WIDTH - MARGIN, boxTop + 148f, 10f, 10f, cardBgPaint)
        var sumY = boxTop + 12f
        drawRtlText(
            canvas,
            "المجموع قبل الخصم: ${ArabicFormatters.formatCurrency(totals.subtotalBeforeDiscount, currency)}",
            MARGIN + 12f,
            sumY,
            contentWidth - 24,
            bodyPaint
        )
        sumY += 20f
        drawRtlText(
            canvas,
            "الخصم: ${ArabicFormatters.formatCurrency(totals.discountAmount, currency)}   |   الضريبة (${totals.taxRatePercent.toInt()}%): ${ArabicFormatters.formatCurrency(totals.taxAmount, currency)}",
            MARGIN + 12f,
            sumY,
            contentWidth - 24,
            bodyPaint
        )
        sumY += 24f
        drawRtlText(
            canvas,
            "الإجمالي النهائي: ${ArabicFormatters.formatCurrency(totals.grandTotal, currency)}",
            MARGIN + 12f,
            sumY,
            contentWidth - 24,
            totalAccentPaint
        )
        sumY += 26f
        drawRtlText(
            canvas,
            "المدفوع: ${ArabicFormatters.formatCurrency(totals.paidAmount, currency)}   |   المتبقي: ${ArabicFormatters.formatCurrency(totals.remainingAmount, currency)}",
            MARGIN + 12f,
            sumY,
            contentWidth - 24,
            boldBodyPaint
        )
        sumY += 22f
        drawRtlText(
            canvas,
            "حالة السداد: ${totals.computedPaymentStatus.arabicLabel}",
            MARGIN + 12f,
            sumY,
            contentWidth - 24,
            boldBodyPaint
        )

        document.finishPage(page)

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeCode = order.orderCode.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(exportDir, "invoice_$safeCode.pdf")
        FileOutputStream(outFile).use { fos ->
            document.writeTo(fos)
        }
        document.close()

        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
    }

    fun buildSharePdfIntent(
        context: Context,
        pdfUri: Uri,
        orderCode: String,
        workshopName: String
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, pdfUri)
            putExtra(Intent.EXTRA_SUBJECT, "فاتورة صيانة $orderCode - $workshopName")
            putExtra(Intent.EXTRA_TEXT, "مرفق فاتورة وتقرير الصيانة رقم $orderCode من $workshopName")
            clipData = ClipData.newUri(context.contentResolver, "InvoicePDF", pdfUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "مشاركة أو طباعة الفاتورة PDF")
    }

    private fun drawRtlText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Int,
        paint: TextPaint
    ): Float {
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }
}
