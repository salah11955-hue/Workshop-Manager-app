package com.example.invoice

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.DistanceUnit
import com.example.model.InvoiceCalculator
import com.example.util.ArabicFormatters
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

object InvoicePdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 points at 72 DPI
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun generateOrderInvoicePdf(
        context: Context,
        order: RepairOrderEntity,
        workshopName: String,
        currency: String,
        distanceUnit: DistanceUnit = DistanceUnit.KM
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

        val rawLogoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_workshop_logo_experts)
        }.getOrNull()

        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val rightEdge = PAGE_WIDTH - MARGIN
            val leftEdge = MARGIN
            val fullWidth = rightEdge - leftEdge

            val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#11273C") }
            val orangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E85D04") }
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 244, 246, 249) }
            val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 226, 232, 240) }
            val altRowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 248, 250, 252) }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }

            val headerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 19f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 10.5f
                typeface = cairoTypeface
                textAlign = Paint.Align.RIGHT
            }
            val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#11273C")
                textSize = 13f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val bodyRightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 11.2f
                typeface = cairoTypeface
                textAlign = Paint.Align.RIGHT
            }
            val boldRightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 11.5f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val valueLeftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 11.2f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
            val totalLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E85D04")
                textSize = 14f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val totalValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E85D04")
                textSize = 14f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 10f
                typeface = cairoTypeface
                textAlign = Paint.Align.RIGHT
            }

            // 1. Subtle centered workshop logo watermark behind all content
            rawLogoBitmap?.let { logo ->
                createSubtleWatermarkBitmap(logo, targetSize = 280)?.let { watermark ->
                    val wmLeft = (PAGE_WIDTH - watermark.width) / 2f
                    val wmTop = (PAGE_HEIGHT - watermark.height) / 2f + 25f
                    canvas.drawBitmap(watermark, wmLeft, wmTop, null)
                    watermark.recycle()
                }
            }

            // 2. Top Header Band with right-aligned workshop logo and RTL title
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 98f, navyPaint)
            canvas.drawRect(0f, 98f, PAGE_WIDTH.toFloat(), 103f, orangePaint)

            var textRightEdge = rightEdge
            if (rawLogoBitmap != null) {
                val logoSize = 56f
                val logoLeft = rightEdge - logoSize
                val logoTop = 21f
                drawCircularLogo(canvas, rawLogoBitmap, logoLeft, logoTop, logoSize)
                textRightEdge = logoLeft - 14f
            }

            canvas.drawText(rtl(workshopName), textRightEdge, 44f, headerTitlePaint)
            val dateText = ArabicFormatters.formatDateTime(System.currentTimeMillis())
            val docLabel = if (order.orderType == com.example.model.OrderType.ESTIMATE) {
                "عرض سعر وتقدير تكلفة"
            } else {
                "فاتورة وتقرير صيانة"
            }
            canvas.drawText(
                rtl("$docLabel • رقم الأمر: ${order.orderCode} • $dateText"),
                textRightEdge,
                68f,
                headerSubPaint
            )

            var y = 120f

            // 3. Customer & Vehicle Card (Right-aligned RTL)
            val cardTop = y
            val cardHeight = 114f
            canvas.drawRoundRect(leftEdge, cardTop, rightEdge, cardTop + cardHeight, 10f, 10f, cardBgPaint)
            val cardRight = rightEdge - 14f
            val cardLeft = leftEdge + 14f

            var cardY = cardTop + 22f
            canvas.drawText(rtl("بيانات العميل والمركبة"), cardRight, cardY, sectionTitlePaint)
            cardY += 22f
            canvas.drawText(
                rtl("العميل: ${order.customerName}"),
                cardRight,
                cardY,
                bodyRightPaint
            )
            canvas.drawText(
                rtl("الجوال: ${order.customerPhone.ifBlank { "—" }}"),
                cardLeft,
                cardY,
                valueLeftPaint.apply { textSize = 10.8f }
            )
            cardY += 20f
            canvas.drawText(
                rtl("المركبة: ${order.vehicleMakeModel}"),
                cardRight,
                cardY,
                bodyRightPaint
            )
            canvas.drawText(
                rtl("اللوحة: ${order.plateNumber.ifBlank { "—" }}"),
                cardLeft,
                cardY,
                valueLeftPaint
            )
            cardY += 20f
            val mileageText = if (order.mileageKm > 0) "${order.mileageKm} ${distanceUnit.shortLabel}" else "—"
            val nextMileageText = if (order.nextServiceKm > 0) "${order.nextServiceKm} ${distanceUnit.shortLabel}" else "—"
            canvas.drawText(
                rtl("العداد: $mileageText  |  الصيانة القادمة: $nextMileageText"),
                cardRight,
                cardY,
                bodyRightPaint
            )
            if (order.vinNumber.isNotBlank()) {
                canvas.drawText("VIN: ${order.vinNumber}", cardLeft, cardY, valueLeftPaint)
            }
            valueLeftPaint.textSize = 11.2f

            y = cardTop + cardHeight + 18f

            // 4. Work summary (strictly right-aligned)
            canvas.drawText(rtl("وصف العطل والأعمال المنفذة"), rightEdge, y, sectionTitlePaint)
            y += 18f
            y = drawWrappedRightText(canvas, rtl(order.issueSummary), rightEdge, y, fullWidth, bodyRightPaint) + 4f
            if (order.mechanicNotes.isNotBlank()) {
                y = drawWrappedRightText(
                    canvas,
                    rtl("تقرير الفني: ${order.mechanicNotes}"),
                    rightEdge,
                    y,
                    fullWidth,
                    bodyRightPaint
                ) + 4f
            }
            canvas.drawText(
                rtl("المرحلة الحالية: ${order.stage.arabicLabel}  •  فترة الضمان: ${order.warrantyDays} يوم"),
                rightEdge,
                y + 8f,
                boldRightPaint
            )
            y += 22f
            canvas.drawLine(leftEdge, y, rightEdge, y, linePaint)
            y += 18f

            // 5. Itemized Parts & Labor Table (Label on Right, Price on Left)
            canvas.drawText(rtl("تفاصيل القطع والمصنعية"), rightEdge, y, sectionTitlePaint)
            y += 10f

            canvas.drawRoundRect(leftEdge, y, rightEdge, y + 24f, 6f, 6f, tableHeaderPaint)
            canvas.drawText(rtl("البند / قطعة الغيار"), rightEdge - 10f, y + 16f, boldRightPaint)
            canvas.drawText(rtl("المبلغ ($currency)"), leftEdge + 10f, y + 16f, valueLeftPaint)
            y += 26f

            var currentPage = page
            var activeCanvas = canvas
            var pageNumber = 1

            fun openNextPage(): Float {
                document.finishPage(currentPage)
                pageNumber++
                val nextInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                currentPage = document.startPage(nextInfo)
                activeCanvas = currentPage.canvas
                rawLogoBitmap?.let { logo ->
                    createSubtleWatermarkBitmap(logo, targetSize = 280)?.let { wm ->
                        activeCanvas.drawBitmap(wm, (PAGE_WIDTH - wm.width) / 2f, (PAGE_HEIGHT - wm.height) / 2f + 25f, null)
                        wm.recycle()
                    }
                }
                activeCanvas.drawText(
                    rtl("$workshopName • ${order.orderCode} (صفحة $pageNumber)"),
                    rightEdge,
                    36f,
                    boldRightPaint
                )
                activeCanvas.drawLine(leftEdge, 44f, rightEdge, 44f, linePaint)
                return 64f
            }

            if (tasks.isEmpty()) {
                activeCanvas.drawText(rtl("• لا توجد قطع غيار مضافة"), rightEdge - 10f, y + 15f, bodyRightPaint)
                y += 22f
            } else {
                tasks.forEachIndexed { index, item ->
                    if (shouldStartContinuationPage(y, reserveSummaryBox = false)) {
                        y = openNextPage()
                        activeCanvas.drawRoundRect(leftEdge, y, rightEdge, y + 24f, 6f, 6f, tableHeaderPaint)
                        activeCanvas.drawText(rtl("البند / قطعة الغيار (تابع)"), rightEdge - 10f, y + 16f, boldRightPaint)
                        activeCanvas.drawText(rtl("المبلغ ($currency)"), leftEdge + 10f, y + 16f, valueLeftPaint)
                        y += 26f
                    }
                    if (index % 2 == 1) {
                        activeCanvas.drawRect(leftEdge, y, rightEdge, y + 20f, altRowPaint)
                    }
                    val lineTotal = computeTaskRowTotal(item)
                    val titleEllipsized = TextUtils.ellipsize(
                        rtl(formatTaskRowTitle(item)),
                        bodyRightPaint,
                        fullWidth - 135f,
                        TextUtils.TruncateAt.END
                    ).toString()
                    activeCanvas.drawText(titleEllipsized, rightEdge - 10f, y + 14f, bodyRightPaint)
                    activeCanvas.drawText(
                        ArabicFormatters.formatCurrency(lineTotal, currency),
                        leftEdge + 10f,
                        y + 14f,
                        valueLeftPaint
                    )
                    y += 20f
                }
            }

            if (shouldStartContinuationPage(y, reserveSummaryBox = true)) {
                y = openNextPage()
            }

            // Labor row
            activeCanvas.drawRect(leftEdge, y, rightEdge, y + 22f, altRowPaint)
            activeCanvas.drawText(rtl("• أجور اليد والمصنعية"), rightEdge - 10f, y + 15f, boldRightPaint)
            activeCanvas.drawText(
                ArabicFormatters.formatCurrency(totals.laborCost, currency),
                leftEdge + 10f,
                y + 15f,
                valueLeftPaint
            )
            y += 30f

            // 6. Totals Summary Box (Right labels, Left totals)
            val boxTop = y
            val boxHeight = 148f
            activeCanvas.drawRoundRect(leftEdge, boxTop, rightEdge, boxTop + boxHeight, 10f, 10f, cardBgPaint)
            val boxRight = rightEdge - 14f
            val boxLeft = leftEdge + 14f
            var sumY = boxTop + 22f

            activeCanvas.drawText(rtl("المجموع قبل الخصم"), boxRight, sumY, bodyRightPaint)
            activeCanvas.drawText(
                ArabicFormatters.formatCurrency(totals.subtotalBeforeDiscount, currency),
                boxLeft,
                sumY,
                valueLeftPaint
            )
            sumY += 20f

            activeCanvas.drawText(rtl("الخصم"), boxRight, sumY, bodyRightPaint)
            activeCanvas.drawText(
                "- ${ArabicFormatters.formatCurrency(totals.discountAmount, currency)}",
                boxLeft,
                sumY,
                valueLeftPaint
            )
            sumY += 20f

            activeCanvas.drawText(rtl("الضريبة (${totals.taxRatePercent.toInt()}%)"), boxRight, sumY, bodyRightPaint)
            activeCanvas.drawText(
                ArabicFormatters.formatCurrency(totals.taxAmount, currency),
                boxLeft,
                sumY,
                valueLeftPaint
            )
            sumY += 10f
            activeCanvas.drawLine(boxLeft, sumY, boxRight, sumY, linePaint)
            sumY += 20f

            activeCanvas.drawText(rtl("الإجمالي النهائي"), boxRight, sumY, totalLabelPaint)
            activeCanvas.drawText(
                ArabicFormatters.formatCurrency(totals.grandTotal, currency),
                boxLeft,
                sumY,
                totalValuePaint
            )
            sumY += 24f

            activeCanvas.drawText(
                rtl("المدفوع  (${totals.computedPaymentStatus.arabicLabel})"),
                boxRight,
                sumY,
                boldRightPaint
            )
            activeCanvas.drawText(
                ArabicFormatters.formatCurrency(totals.paidAmount, currency),
                boxLeft,
                sumY,
                valueLeftPaint
            )
            sumY += 20f

            activeCanvas.drawText(rtl("المبلغ المتبقي"), boxRight, sumY, boldRightPaint)
            activeCanvas.drawText(
                ArabicFormatters.formatCurrency(totals.remainingAmount, currency),
                boxLeft,
                sumY,
                valueLeftPaint
            )

            // 7. Right-aligned footer
            activeCanvas.drawText(
                rtl("شكراً لتعاملكم مع $workshopName — يرجى الاحتفاظ بهذه الفاتورة للمتابعة والضمان."),
                rightEdge,
                PAGE_HEIGHT - 26f,
                footerPaint
            )

            document.finishPage(currentPage)

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeCode = order.orderCode.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val outFile = File(exportDir, "invoice_$safeCode.pdf")
            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }

            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
        } finally {
            runCatching { rawLogoBitmap?.recycle() }
            runCatching { document.close() }
        }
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

    fun generateDviInspectionPdf(
        context: Context,
        order: RepairOrderEntity,
        workshopName: String,
        distanceUnit: DistanceUnit = DistanceUnit.KM
    ): Result<Uri> = runCatching {
        val cairoTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT

        val dviItems = com.example.data.local.DviItemsCodec.decode(order.dviJson)
        val damageMarkers = com.example.data.local.DamageMarkersCodec.decode(order.damageMarkersJson)
        val rawLogoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_workshop_logo_experts)
        }.getOrNull()

        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val rightEdge = PAGE_WIDTH - MARGIN
            val leftEdge = MARGIN
            val fullWidth = rightEdge - leftEdge

            val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#11273C") }
            val orangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E85D04") }
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 244, 246, 249) }
            val altRowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 248, 250, 252) }

            val headerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 10.5f
                typeface = cairoTypeface
                textAlign = Paint.Align.RIGHT
            }
            val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#11273C")
                textSize = 13f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val bodyRightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 10.8f
                typeface = cairoTypeface
                textAlign = Paint.Align.RIGHT
            }
            val statusLeftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 10.8f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }

            rawLogoBitmap?.let { logo ->
                createSubtleWatermarkBitmap(logo, targetSize = 280)?.let { watermark ->
                    canvas.drawBitmap(
                        watermark,
                        (PAGE_WIDTH - watermark.width) / 2f,
                        (PAGE_HEIGHT - watermark.height) / 2f + 25f,
                        null
                    )
                    watermark.recycle()
                }
            }

            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, navyPaint)
            canvas.drawRect(0f, 96f, PAGE_WIDTH.toFloat(), 101f, orangePaint)

            var textRightEdge = rightEdge
            if (rawLogoBitmap != null) {
                val logoSize = 54f
                val logoLeft = rightEdge - logoSize
                drawCircularLogo(canvas, rawLogoBitmap, logoLeft, 21f, logoSize)
                textRightEdge = logoLeft - 14f
                rawLogoBitmap.recycle()
            }

            canvas.drawText(rtl(workshopName), textRightEdge, 44f, headerTitlePaint)
            canvas.drawText(
                rtl("تقرير الفحص الفني الشامل (DVI) وحالة الهيكل • ${order.orderCode}"),
                textRightEdge,
                68f,
                headerSubPaint
            )

            var y = 120f
            canvas.drawRoundRect(leftEdge, y, rightEdge, y + 66f, 8f, 8f, cardBgPaint)
            canvas.drawText(
                rtl("المركبة: ${order.vehicleMakeModel}  |  اللوحة: ${order.plateNumber.ifBlank { "—" }}"),
                rightEdge - 12f,
                y + 24f,
                bodyRightPaint
            )
            val kmStr = if (order.mileageKm > 0) "${order.mileageKm} ${distanceUnit.shortLabel}" else "—"
            canvas.drawText(
                rtl("العميل: ${order.customerName}  |  العداد: $kmStr  |  الشاسيه: ${order.vinNumber.ifBlank { "—" }}"),
                rightEdge - 12f,
                y + 46f,
                bodyRightPaint
            )
            y += 84f

            canvas.drawText(rtl("نتائج فحص النقاط الأساسية"), rightEdge, y, sectionTitlePaint)
            y += 14f

            if (dviItems.isEmpty()) {
                canvas.drawText(rtl("• لم تُسجَّل نقاط فحص DVI بعد."), rightEdge - 8f, y + 12f, bodyRightPaint)
                y += 28f
            } else {
                dviItems.take(14).forEachIndexed { idx, item ->
                    if (y < PAGE_HEIGHT - 160f) {
                        if (idx % 2 == 1) {
                            canvas.drawRect(leftEdge, y, rightEdge, y + 22f, altRowPaint)
                        }
                        val titleLine = if (item.note.isNotBlank()) "${item.title} (${item.note})" else item.title
                        canvas.drawText(rtl("• $titleLine"), rightEdge - 10f, y + 15f, bodyRightPaint)
                        statusLeftPaint.color = when (item.condition) {
                            com.example.model.DviCondition.GOOD -> Color.parseColor("#047857")
                            com.example.model.DviCondition.ATTENTION -> Color.parseColor("#B45309")
                            com.example.model.DviCondition.URGENT -> Color.parseColor("#B91C1C")
                            com.example.model.DviCondition.UNCHECKED -> Color.parseColor("#64748B")
                        }
                        canvas.drawText(rtl(item.condition.arabicLabel), leftEdge + 10f, y + 15f, statusLeftPaint)
                        y += 22f
                    }
                }
            }

            y += 16f
            canvas.drawText(rtl("ملاحظات فحص الهيكل الخارجي عند الاستلام"), rightEdge, y, sectionTitlePaint)
            y += 16f
            if (damageMarkers.isEmpty()) {
                canvas.drawText(rtl("• الهيكل سليم ولم تُسجَّل ملاحظات خدوش أو صدمات."), rightEdge - 8f, y + 6f, bodyRightPaint)
                y += 22f
            } else {
                damageMarkers.take(8).forEach { marker ->
                    if (y < PAGE_HEIGHT - 60f) {
                        val line = "• ${marker.zoneLabel}: ${marker.severity.arabicLabel}" +
                            if (marker.note.isNotBlank()) " — ${marker.note}" else ""
                        y = drawWrappedRightText(canvas, rtl(line), rightEdge - 8f, y, fullWidth - 16f, bodyRightPaint)
                    }
                }
            }

            document.finishPage(page)

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeCode = order.orderCode.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val outFile = File(exportDir, "dvi_$safeCode.pdf")
            FileOutputStream(outFile).use { fos -> document.writeTo(fos) }

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } finally {
            runCatching { document.close() }
        }
    }

    private fun rtl(text: String): String = "\u200F$text"

    internal fun computeTaskRowTotal(item: com.example.model.RepairTaskItem): Double =
        item.cost.coerceAtLeast(0.0) * item.quantity.coerceAtLeast(1)

    internal fun formatTaskRowTitle(item: com.example.model.RepairTaskItem): String {
        val statusTag = if (item.isDone) "✓" else "•"
        val qtySuffix = if (item.quantity > 1) " (×${item.quantity})" else ""
        return "$statusTag ${item.title}$qtySuffix"
    }

    internal fun shouldStartContinuationPage(currentY: Float, reserveSummaryBox: Boolean): Boolean {
        val threshold = if (reserveSummaryBox) PAGE_HEIGHT - 220f else PAGE_HEIGHT - 80f
        return currentY > threshold
    }

    private fun drawWrappedRightText(
        canvas: Canvas,
        text: String,
        rightX: Float,
        startY: Float,
        maxWidth: Float,
        paint: TextPaint
    ): Float {
        var y = startY
        val lineHeight = paint.fontSpacing.coerceAtLeast(15f)
        val paragraphs = text.split('\n')
        for (paragraph in paragraphs) {
            var remaining = paragraph.trim()
            if (remaining.isEmpty()) {
                y += lineHeight * 0.6f
                continue
            }
            while (remaining.isNotEmpty()) {
                val count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
                var splitAt = count
                if (count < remaining.length) {
                    val lastSpace = remaining.lastIndexOf(' ', count - 1)
                    if (lastSpace > count / 3) {
                        splitAt = lastSpace
                    }
                }
                val line = remaining.substring(0, splitAt).trim()
                canvas.drawText(rtl(line), rightX, y, paint)
                y += lineHeight
                remaining = remaining.substring(splitAt).trim()
            }
        }
        return y
    }

    private fun drawCircularLogo(
        canvas: Canvas,
        bitmap: Bitmap,
        left: Float,
        top: Float,
        size: Float
    ) {
        canvas.save()
        val rect = RectF(left, top, left + size, top + size)
        val clipPath = Path().apply {
            addOval(rect, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawBitmap(bitmap, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#E85D04")
            strokeWidth = 1.6f
        }
        canvas.drawOval(rect, borderPaint)
    }

    /**
     * Converts the solid-navy workshop emblem JPG into a subtle monochrome watermark
     * with transparent background and ~6-8% emblem opacity so it never obscures text.
     */
    internal fun createSubtleWatermarkBitmap(source: Bitmap, targetSize: Int): Bitmap? = runCatching {
        if (source.width <= 0 || source.height <= 0) return null
        val argbSource = if (source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        }
        val scaled = Bitmap.createScaledBitmap(argbSource, targetSize, targetSize, true)
        val width = scaled.width
        val height = scaled.height
        val pixels = IntArray(width * height)
        scaled.getPixels(pixels, 0, width, 0, 0, width, height)
        if (scaled !== argbSource) scaled.recycle()
        if (argbSource !== source) argbSource.recycle()

        val cx = width / 2f
        val cy = height / 2f
        val maxRadius = (width.coerceAtMost(height) / 2f) - 2f

        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                val dx = x - cx
                val dy = y - cy
                val distFromCenter = sqrt(dx * dx + dy * dy)
                if (distFromCenter > maxRadius) {
                    pixels[idx] = Color.TRANSPARENT
                    continue
                }
                val c = pixels[idx]
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)
                val diff = max(abs(r - 17), max(abs(g - 39), abs(b - 60)))
                val isDarkBackdrop = diff < 24 || (r < 32 && g < 62 && b < 95)
                pixels[idx] = if (isDarkBackdrop) {
                    Color.TRANSPARENT
                } else {
                    val luminance = ((r + g + b) / 3f).coerceIn(0f, 255f)
                    val alpha = ((luminance / 255f) * 20f).toInt().coerceIn(7, 20)
                    Color.argb(alpha, 17, 39, 60)
                }
            }
        }

        Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }.getOrNull()
}
