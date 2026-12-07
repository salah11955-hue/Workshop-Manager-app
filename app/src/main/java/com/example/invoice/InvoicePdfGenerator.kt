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
        distanceUnit: DistanceUnit = DistanceUnit.KM,
        settings: com.example.model.WorkshopSettings = com.example.model.WorkshopSettings()
    ): Result<Uri> = runCatching {
        val cairoTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT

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
            val invoiceFooterCaption = if (order.orderType == com.example.model.OrderType.ESTIMATE) {
                "عرض سعر وتقدير تكلفة أولي من $workshopName — يسعدنا خدمتكم دائماً."
            } else {
                "شكراً لتعاملكم مع $workshopName — يرجى الاحتفاظ بهذه الفاتورة للمتابعة والضمان."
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
            val techPart = if (order.technicianName.isNotBlank()) "  •  الفني: ${order.technicianName}" else ""
            canvas.drawText(
                rtl("المرحلة الحالية: ${order.stage.arabicLabel}  •  الضمان: ${order.warrantyDays} يوم$techPart"),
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
                drawWorkshopBrandedFooter(
                    canvas = activeCanvas,
                    logoBitmap = rawLogoBitmap,
                    workshopName = workshopName,
                    settings = settings,
                    cairoTypeface = cairoTypeface,
                    pageNumber = pageNumber,
                    captionText = invoiceFooterCaption
                )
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
            y = boxTop + boxHeight + 18f

            // 6b. Itemized Payment Installments (when multiple payments are recorded)
            if (payments.isNotEmpty()) {
                if (y > PAGE_HEIGHT - 145f) {
                    y = openNextPage()
                }
                activeCanvas.drawText(rtl("سجل الدفعات المستلمة (${payments.size})"), rightEdge, y, sectionTitlePaint)
                y += 10f
                activeCanvas.drawRoundRect(leftEdge, y, rightEdge, y + 22f, 6f, 6f, tableHeaderPaint)
                activeCanvas.drawText(rtl("الدفعة / الطريقة والتاريخ"), rightEdge - 10f, y + 15f, boldRightPaint)
                activeCanvas.drawText(rtl("المبلغ ($currency)"), leftEdge + 10f, y + 15f, valueLeftPaint)
                y += 24f

                payments.forEachIndexed { idx, payment ->
                    if (y > PAGE_HEIGHT - 125f) {
                        y = openNextPage()
                    }
                    if (idx % 2 == 1) {
                        activeCanvas.drawRect(leftEdge, y, rightEdge, y + 20f, altRowPaint)
                    }
                    val details = buildString {
                        append("${idx + 1}. ${payment.method.arabicLabel}")
                        append(" • ${ArabicFormatters.formatDateTime(payment.recordedAt)}")
                        if (payment.recordedBy.isNotBlank()) append(" • ${payment.recordedBy}")
                        if (payment.note.isNotBlank()) append(" (${payment.note})")
                    }
                    val ellipsized = TextUtils.ellipsize(
                        rtl(details),
                        bodyRightPaint,
                        fullWidth - 135f,
                        TextUtils.TruncateAt.END
                    ).toString()
                    activeCanvas.drawText(ellipsized, rightEdge - 10f, y + 14f, bodyRightPaint)
                    activeCanvas.drawText(
                        ArabicFormatters.formatCurrency(payment.amount, currency),
                        leftEdge + 10f,
                        y + 14f,
                        valueLeftPaint
                    )
                    y += 20f
                }
            }

            // 7. Branded workshop footer banner
            drawWorkshopBrandedFooter(
                canvas = activeCanvas,
                logoBitmap = rawLogoBitmap,
                workshopName = workshopName,
                settings = settings,
                cairoTypeface = cairoTypeface,
                pageNumber = pageNumber,
                captionText = invoiceFooterCaption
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
        distanceUnit: DistanceUnit = DistanceUnit.KM,
        settings: com.example.model.WorkshopSettings = com.example.model.WorkshopSettings()
    ): Result<Uri> = runCatching {
        val cairoTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT

        val dviItems = com.example.data.local.DviItemsCodec.decode(order.dviJson)
        val damageMarkers = com.example.data.local.DamageMarkersCodec.decode(order.damageMarkersJson)
        val dtcCodes = com.example.data.local.DtcCodesCodec.decode(order.dtcCodesJson)
        val rawLogoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_workshop_logo_experts)
        }.getOrNull()

        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            var currentPage = document.startPage(pageInfo)
            var activeCanvas = currentPage.canvas
            var pageNumber = 1

            val rightEdge = PAGE_WIDTH - MARGIN
            val leftEdge = MARGIN
            val fullWidth = rightEdge - leftEdge

            val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#11273C") }
            val orangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E85D04") }
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 244, 246, 249) }
            val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 226, 232, 240) }
            val altRowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(175, 248, 250, 252) }
            val boxStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }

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
                textSize = 12.8f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val bodyRightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 10.5f
                typeface = cairoTypeface
                textAlign = Paint.Align.RIGHT
            }
            val boldRightPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 10.8f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val codeLeftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B91C1C")
                textSize = 10.8f
                typeface = Typeface.MONOSPACE
                isFakeBoldText = true
                textAlign = Paint.Align.LEFT
            }
            val statusLeftPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 10.5f
                typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 9.5f
                typeface = cairoTypeface
                textAlign = Paint.Align.RIGHT
            }

            fun drawWatermark(targetCanvas: Canvas) {
                rawLogoBitmap?.let { logo ->
                    createSubtleWatermarkBitmap(logo, targetSize = 280)?.let { wm ->
                        targetCanvas.drawBitmap(
                            wm,
                            (PAGE_WIDTH - wm.width) / 2f,
                            (PAGE_HEIGHT - wm.height) / 2f + 25f,
                            null
                        )
                        wm.recycle()
                    }
                }
            }

            val dviFooterCaption = "$workshopName • تقرير الفحص الشامل (DVI) لأمر رقم ${order.orderCode}"

            fun openNextDviPage(): Float {
                drawWorkshopBrandedFooter(
                    canvas = activeCanvas,
                    logoBitmap = rawLogoBitmap,
                    workshopName = workshopName,
                    settings = settings,
                    cairoTypeface = cairoTypeface,
                    pageNumber = pageNumber,
                    captionText = dviFooterCaption
                )
                document.finishPage(currentPage)
                pageNumber++
                val nextInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                currentPage = document.startPage(nextInfo)
                activeCanvas = currentPage.canvas
                drawWatermark(activeCanvas)
                activeCanvas.drawText(
                    rtl("$workshopName • فحص الهيكل والأعطال ${order.orderCode} (صفحة $pageNumber)"),
                    rightEdge,
                    34f,
                    boldRightPaint
                )
                activeCanvas.drawLine(leftEdge, 42f, rightEdge, 42f, linePaint)
                return 60f
            }

            drawWatermark(activeCanvas)

            activeCanvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, navyPaint)
            activeCanvas.drawRect(0f, 92f, PAGE_WIDTH.toFloat(), 97f, orangePaint)

            var textRightEdge = rightEdge
            if (rawLogoBitmap != null) {
                val logoSize = 52f
                val logoLeft = rightEdge - logoSize
                drawCircularLogo(activeCanvas, rawLogoBitmap, logoLeft, 20f, logoSize)
                textRightEdge = logoLeft - 14f
            }

            activeCanvas.drawText(rtl(workshopName), textRightEdge, 42f, headerTitlePaint)
            activeCanvas.drawText(
                rtl("تقرير الفحص الشامل (DVI) ومخطط الهيكل والأعطال • ${order.orderCode}"),
                textRightEdge,
                66f,
                headerSubPaint
            )

            var y = 112f
            activeCanvas.drawRoundRect(leftEdge, y, rightEdge, y + 62f, 8f, 8f, cardBgPaint)
            val techLabel = order.technicianName.ifBlank { "غير معين" }
            activeCanvas.drawText(
                rtl("المركبة: ${order.vehicleMakeModel}  |  اللوحة: ${order.plateNumber.ifBlank { "—" }}  |  الفني: $techLabel"),
                rightEdge - 12f,
                y + 23f,
                bodyRightPaint
            )
            val kmStr = if (order.mileageKm > 0) "${order.mileageKm} ${distanceUnit.shortLabel}" else "—"
            activeCanvas.drawText(
                rtl("العميل: ${order.customerName}  |  العداد: $kmStr  |  الشاسيه: ${order.vinNumber.ifBlank { "—" }}"),
                rightEdge - 12f,
                y + 44f,
                bodyRightPaint
            )
            y += 78f

            // 1. Top-Down Vehicle Body Schematic + Damage Legend + Damage Markers
            activeCanvas.drawText(rtl("مخطط فحص الهيكل الخارجي عند الاستلام"), rightEdge, y, sectionTitlePaint)
            y += 10f

            val diagramBoxHeight = 198f
            activeCanvas.drawRoundRect(leftEdge, y, rightEdge, y + diagramBoxHeight, 10f, 10f, cardBgPaint)
            activeCanvas.drawRoundRect(leftEdge, y, rightEdge, y + diagramBoxHeight, 10f, 10f, boxStrokePaint)

            val diagramLeft = rightEdge - 218f
            val diagramWidth = 204f
            drawCarBodySchematicOnPdf(
                canvas = activeCanvas,
                boxLeft = diagramLeft,
                boxTop = y + 8f,
                boxWidth = diagramWidth,
                boxHeight = diagramBoxHeight - 16f,
                markers = damageMarkers,
                labelTypeface = cairoTypeface
            )

            // Right/Left side beside schematic: Severity Legend + Damage Summary
            val infoRight = diagramLeft - 14f
            val infoWidth = infoRight - (leftEdge + 12f)
            var infoY = y + 22f
            activeCanvas.drawText(rtl("دليل الألوان والحالة:"), infoRight, infoY, boldRightPaint)
            infoY += 16f
            val legendItems = listOf(
                Color.parseColor("#D97706") to "خدش سطحي",
                Color.parseColor("#E85D04") to "طعجة / صدمة",
                Color.parseColor("#2563EB") to "رش / دهان",
                Color.parseColor("#DC2626") to "كسر / مفقود"
            )
            legendItems.forEach { (dotColor, label) ->
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
                activeCanvas.drawCircle(infoRight - 6f, infoY - 4f, 4.5f, dotPaint)
                activeCanvas.drawText(rtl(label), infoRight - 16f, infoY, bodyRightPaint)
                infoY += 15f
            }
            infoY += 6f
            activeCanvas.drawText(rtl("الملاحظات المسجلة (${damageMarkers.size}):"), infoRight, infoY, boldRightPaint)
            infoY += 15f
            if (damageMarkers.isEmpty()) {
                infoY = drawWrappedRightText(
                    activeCanvas,
                    rtl("• الهيكل سليم ولم تُسجَّل ملاحظات خدوش أو صدمات."),
                    infoRight,
                    infoY,
                    infoWidth,
                    bodyRightPaint
                )
            } else {
                damageMarkers.take(4).forEach { marker ->
                    val line = "• ${marker.zoneLabel}: ${marker.severity.arabicLabel}" +
                        if (marker.note.isNotBlank()) " — ${marker.note}" else ""
                    val truncated = TextUtils.ellipsize(
                        rtl(line),
                        bodyRightPaint,
                        infoWidth,
                        TextUtils.TruncateAt.END
                    ).toString()
                    activeCanvas.drawText(truncated, infoRight, infoY, bodyRightPaint)
                    infoY += 14f
                }
                if (damageMarkers.size > 4) {
                    activeCanvas.drawText(
                        rtl("... (+${damageMarkers.size - 4} ملاحظات بالأسفل)"),
                        infoRight,
                        infoY,
                        footerPaint
                    )
                }
            }

            y += diagramBoxHeight + 14f

            if (damageMarkers.size > 4) {
                damageMarkers.drop(4).forEach { marker ->
                    if (y > PAGE_HEIGHT - 125f) y = openNextDviPage()
                    val line = "• ${marker.zoneLabel}: ${marker.severity.arabicLabel}" +
                        if (marker.note.isNotBlank()) " — ${marker.note}" else ""
                    y = drawWrappedRightText(activeCanvas, rtl(line), rightEdge - 8f, y, fullWidth - 16f, bodyRightPaint)
                }
                y += 6f
            }

            // 2. OBD / DTC Fault Codes Table
            if (y > PAGE_HEIGHT - 155f) y = openNextDviPage()
            activeCanvas.drawText(rtl("أكواد الأعطال الإلكترونية (OBD / DTC)"), rightEdge, y, sectionTitlePaint)
            y += 10f
            if (dtcCodes.isEmpty()) {
                activeCanvas.drawText(rtl("• لا توجد أكواد أعطال إلكترونية مسجلة."), rightEdge - 8f, y + 12f, bodyRightPaint)
                y += 24f
            } else {
                activeCanvas.drawRoundRect(leftEdge, y, rightEdge, y + 22f, 6f, 6f, tableHeaderPaint)
                activeCanvas.drawText(rtl("وصف العطل"), rightEdge - 10f, y + 15f, boldRightPaint)
                activeCanvas.drawText(rtl("الكود"), leftEdge + 10f, y + 15f, statusLeftPaint.apply { color = Color.parseColor("#11273C") })
                y += 24f
                dtcCodes.forEachIndexed { idx, dtc ->
                    if (y > PAGE_HEIGHT - 125f) y = openNextDviPage()
                    if (idx % 2 == 1) {
                        activeCanvas.drawRect(leftEdge, y, rightEdge, y + 20f, altRowPaint)
                    }
                    val desc = TextUtils.ellipsize(
                        rtl(dtc.description.ifBlank { "بدون وصف إضافي" }),
                        bodyRightPaint,
                        fullWidth - 110f,
                        TextUtils.TruncateAt.END
                    ).toString()
                    activeCanvas.drawText(desc, rightEdge - 10f, y + 14f, bodyRightPaint)
                    activeCanvas.drawText(dtc.code, leftEdge + 10f, y + 14f, codeLeftPaint)
                    y += 20f
                }
                y += 8f
            }

            // 3. Dedicated Inspection & Body Notes Box
            if (y > PAGE_HEIGHT - 165f) y = openNextDviPage()
            activeCanvas.drawText(rtl("ملاحظات الفحص والهيكل"), rightEdge, y, sectionTitlePaint)
            y += 8f
            val combinedNotes = buildString {
                if (order.inspectionNotes.isNotBlank()) {
                    appendLine(order.inspectionNotes.trim())
                }
                if (order.mechanicNotes.isNotBlank()) {
                    if (isNotEmpty()) appendLine()
                    append("ملاحظات الفني: ${order.mechanicNotes.trim()}")
                }
                if (isEmpty()) {
                    append("لا توجد ملاحظات إضافية مسجلة.")
                }
            }
            val notesStartY = y
            val textTopY = notesStartY + 18f
            val measuredEndY = drawWrappedRightText(
                canvas = activeCanvas,
                text = combinedNotes,
                rightX = rightEdge - 12f,
                startY = textTopY,
                maxWidth = fullWidth - 24f,
                paint = bodyRightPaint
            )
            val boxBottom = (measuredEndY + 6f).coerceAtLeast(notesStartY + 46f)
            activeCanvas.drawRoundRect(leftEdge, notesStartY, rightEdge, boxBottom, 8f, 8f, boxStrokePaint)
            y = boxBottom + 16f

            // 4. Multi-Point DVI Checklist
            if (y > PAGE_HEIGHT - 140f) y = openNextDviPage()
            activeCanvas.drawText(rtl("نتائج فحص النقاط الأساسية (DVI)"), rightEdge, y, sectionTitlePaint)
            y += 12f

            if (dviItems.isEmpty()) {
                activeCanvas.drawText(rtl("• لم تُسجَّل نقاط فحص DVI بعد."), rightEdge - 8f, y + 12f, bodyRightPaint)
            } else {
                dviItems.forEachIndexed { idx, item ->
                    if (y > PAGE_HEIGHT - 125f) {
                        y = openNextDviPage()
                    }
                    if (idx % 2 == 1) {
                        activeCanvas.drawRect(leftEdge, y, rightEdge, y + 21f, altRowPaint)
                    }
                    val titleLine = if (item.note.isNotBlank()) "${item.title} (${item.note})" else item.title
                    val ellipsized = TextUtils.ellipsize(
                        rtl("• $titleLine"),
                        bodyRightPaint,
                        fullWidth - 110f,
                        TextUtils.TruncateAt.END
                    ).toString()
                    activeCanvas.drawText(ellipsized, rightEdge - 10f, y + 14f, bodyRightPaint)
                    statusLeftPaint.color = when (item.condition) {
                        com.example.model.DviCondition.GOOD -> Color.parseColor("#047857")
                        com.example.model.DviCondition.ATTENTION -> Color.parseColor("#B45309")
                        com.example.model.DviCondition.URGENT -> Color.parseColor("#B91C1C")
                        com.example.model.DviCondition.UNCHECKED -> Color.parseColor("#64748B")
                    }
                    activeCanvas.drawText(rtl(item.condition.arabicLabel), leftEdge + 10f, y + 14f, statusLeftPaint)
                    y += 21f
                }
            }

            drawWorkshopBrandedFooter(
                canvas = activeCanvas,
                logoBitmap = rawLogoBitmap,
                workshopName = workshopName,
                settings = settings,
                cairoTypeface = cairoTypeface,
                pageNumber = pageNumber,
                captionText = dviFooterCaption
            )

            document.finishPage(currentPage)

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeCode = order.orderCode.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val outFile = File(exportDir, "dvi_$safeCode.pdf")
            FileOutputStream(outFile).use { fos -> document.writeTo(fos) }

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } finally {
            runCatching { rawLogoBitmap?.recycle() }
            runCatching { document.close() }
        }
    }

    internal fun drawCarBodySchematicOnPdf(
        canvas: Canvas,
        boxLeft: Float,
        boxTop: Float,
        boxWidth: Float,
        boxHeight: Float,
        markers: List<com.example.model.VehicleDamageMarker>,
        labelTypeface: Typeface
    ) {
        val blueprintBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFFFFF") }
        val blueprintBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(boxLeft, boxTop, boxLeft + boxWidth, boxTop + boxHeight, 8f, 8f, blueprintBg)
        canvas.drawRoundRect(boxLeft, boxTop, boxLeft + boxWidth, boxTop + boxHeight, 8f, 8f, blueprintBorder)

        val carW = (boxWidth * 0.44f).coerceIn(72f, 96f)
        val carH = boxHeight * 0.78f
        val left = boxLeft + (boxWidth - carW) / 2f
        val top = boxTop + (boxHeight - carH) / 2f
        val right = left + carW
        val bottom = top + carH
        val centerX = boxLeft + boxWidth / 2f

        val tirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B") }
        val tireW = carW * 0.11f
        val tireH = carH * 0.16f
        val frontTireY = top + carH * 0.15f
        val rearTireY = bottom - carH * 0.30f
        canvas.drawRoundRect(left - tireW * 0.55f, frontTireY, left + tireW * 0.45f, frontTireY + tireH, 3f, 3f, tirePaint)
        canvas.drawRoundRect(right - tireW * 0.45f, frontTireY, right + tireW * 0.55f, frontTireY + tireH, 3f, 3f, tirePaint)
        canvas.drawRoundRect(left - tireW * 0.55f, rearTireY, left + tireW * 0.45f, rearTireY + tireH, 3f, 3f, tirePaint)
        canvas.drawRoundRect(right - tireW * 0.45f, rearTireY, right + tireW * 0.55f, rearTireY + tireH, 3f, 3f, tirePaint)

        // Side mirrors
        val mirrorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#11273C") }
        val mirrorY = top + carH * 0.32f
        val mirrorW = carW * 0.11f
        val mirrorH = carH * 0.055f
        canvas.drawRoundRect(left - mirrorW * 0.8f, mirrorY, left + mirrorW * 0.2f, mirrorY + mirrorH, 2.5f, 2.5f, mirrorPaint)
        canvas.drawRoundRect(right - mirrorW * 0.2f, mirrorY, right + mirrorW * 0.8f, mirrorY + mirrorH, 2.5f, 2.5f, mirrorPaint)

        // Body silhouette
        val bodyPath = Path().apply {
            moveTo(left + carW * 0.18f, top)
            lineTo(right - carW * 0.18f, top)
            quadTo(right, top, right, top + carH * 0.10f)
            lineTo(right, bottom - carH * 0.08f)
            quadTo(right, bottom, right - carW * 0.16f, bottom)
            lineTo(left + carW * 0.16f, bottom)
            quadTo(left, bottom, left, bottom - carH * 0.08f)
            lineTo(left, top + carH * 0.10f)
            quadTo(left, top, left + carW * 0.18f, top)
            close()
        }
        val bodyFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
        val bodyStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#11273C")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawPath(bodyPath, bodyFill)
        canvas.drawPath(bodyPath, bodyStroke)

        // Headlights & Taillights
        val headlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
        val taillightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DC2626") }
        val lightW = carW * 0.18f
        val lightH = carH * 0.045f
        canvas.drawRoundRect(left + carW * 0.08f, top + 3f, left + carW * 0.08f + lightW, top + 3f + lightH, 3f, 3f, headlightPaint)
        canvas.drawRoundRect(right - carW * 0.08f - lightW, top + 3f, right - carW * 0.08f, top + 3f + lightH, 3f, 3f, headlightPaint)
        canvas.drawRoundRect(left + carW * 0.08f, bottom - lightH - 3f, left + carW * 0.08f + lightW, bottom - 3f, 3f, 3f, taillightPaint)
        canvas.drawRoundRect(right - carW * 0.08f - lightW, bottom - lightH - 3f, right - carW * 0.08f, bottom - 3f, 3f, 3f, taillightPaint)

        // Windshield
        val glassFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#475569") }
        val glassStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#11273C")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val windshield = Path().apply {
            moveTo(left + carW * 0.16f, top + carH * 0.27f)
            lineTo(right - carW * 0.16f, top + carH * 0.27f)
            lineTo(right - carW * 0.12f, top + carH * 0.41f)
            lineTo(left + carW * 0.12f, top + carH * 0.41f)
            close()
        }
        canvas.drawPath(windshield, glassFill)
        canvas.drawPath(windshield, glassStroke)

        // Roof
        val roofFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F5F9") }
        canvas.drawRoundRect(left + carW * 0.13f, top + carH * 0.42f, right - carW * 0.13f, top + carH * 0.67f, 6f, 6f, roofFill)
        canvas.drawRoundRect(left + carW * 0.13f, top + carH * 0.42f, right - carW * 0.13f, top + carH * 0.67f, 6f, 6f, glassStroke)

        // Rear glass
        val rearGlass = Path().apply {
            moveTo(left + carW * 0.14f, top + carH * 0.68f)
            lineTo(right - carW * 0.14f, top + carH * 0.68f)
            lineTo(right - carW * 0.18f, top + carH * 0.80f)
            lineTo(left + carW * 0.18f, top + carH * 0.80f)
            close()
        }
        canvas.drawPath(rearGlass, glassFill)
        canvas.drawPath(rearGlass, glassStroke)

        // Directional labels
        val dirPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#11273C")
            textSize = 8.5f
            typeface = Typeface.create(labelTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(rtl("المقدمة ▲"), centerX, boxTop + 12f, dirPaint)
        canvas.drawText(rtl("▼ الخلف"), centerX, boxTop + boxHeight - 4f, dirPaint)
        canvas.drawText(rtl("يسار"), boxLeft + 20f, boxTop + boxHeight / 2f + 3f, dirPaint)
        canvas.drawText(rtl("يمين"), boxLeft + boxWidth - 20f, boxTop + boxHeight / 2f + 3f, dirPaint)

        // Damage pins matching VehicleZone coordinates
        markers.forEach { marker ->
            val pinColor = when (marker.severity) {
                com.example.model.DamageSeverity.SCRATCH -> Color.parseColor("#D97706")
                com.example.model.DamageSeverity.DENT -> Color.parseColor("#E85D04")
                com.example.model.DamageSeverity.PAINT -> Color.parseColor("#2563EB")
                com.example.model.DamageSeverity.BROKEN -> Color.parseColor("#DC2626")
            }
            val (px, py) = when (marker.zoneId) {
                com.example.model.VehicleZone.FRONT_BUMPER.zoneId -> centerX to (top + 7f)
                com.example.model.VehicleZone.HOOD.zoneId -> centerX to (top + carH * 0.17f)
                com.example.model.VehicleZone.WINDSHIELD.zoneId -> centerX to (top + carH * 0.34f)
                com.example.model.VehicleZone.ROOF.zoneId -> centerX to (top + carH * 0.54f)
                com.example.model.VehicleZone.LEFT_SIDE.zoneId -> (left + 3f) to (top + carH * 0.52f)
                com.example.model.VehicleZone.RIGHT_SIDE.zoneId -> (right - 3f) to (top + carH * 0.52f)
                com.example.model.VehicleZone.REAR_TRUNK.zoneId -> centerX to (top + carH * 0.86f)
                com.example.model.VehicleZone.REAR_BUMPER.zoneId -> centerX to (bottom - 7f)
                else -> centerX to (top + carH / 2f)
            }
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pinColor
                alpha = 70
            }
            val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pinColor }
            canvas.drawCircle(px, py, 9f, haloPaint)
            canvas.drawCircle(px, py, 5.5f, whitePaint)
            canvas.drawCircle(px, py, 4f, corePaint)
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
        val threshold = if (reserveSummaryBox) PAGE_HEIGHT - 285f else PAGE_HEIGHT - 125f
        return currentY > threshold
    }

    internal fun drawWorkshopBrandedFooter(
        canvas: Canvas,
        logoBitmap: Bitmap?,
        workshopName: String,
        settings: com.example.model.WorkshopSettings,
        cairoTypeface: Typeface,
        pageNumber: Int,
        captionText: String
    ) {
        val boxLeft = MARGIN
        val boxRight = PAGE_WIDTH - MARGIN
        val boxTop = PAGE_HEIGHT - 88f
        val boxBottom = PAGE_HEIGHT - 14f
        val dividerX = boxLeft + 240f

        // Micro caption & page indicator safely above the footer card
        val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.4f
            typeface = cairoTypeface
            textAlign = Paint.Align.RIGHT
        }
        val pagePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.4f
            typeface = cairoTypeface
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(rtl(captionText), boxRight, boxTop - 6f, captionPaint)
        canvas.drawText(rtl("صفحة $pageNumber"), boxLeft, boxTop - 6f, pagePaint)

        // Dark navy footer card matching workshop identity banner
        val cardRect = RectF(boxLeft, boxTop, boxRight, boxBottom)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A1D33")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#22D3EE")
            alpha = 190
            strokeWidth = 1.1f
        }
        canvas.drawRoundRect(cardRect, 9f, 9f, bgPaint)
        canvas.drawRoundRect(cardRect, 9f, 9f, borderPaint)

        // Left half: clear workshop logo + Arabic/English title + tagline
        val logoSize = 56f
        val logoLeft = boxLeft + 10f
        val logoTop = boxTop + 9f
        var brandLeft = boxLeft + 12f
        if (logoBitmap != null) {
            val logoRect = RectF(logoLeft, logoTop, logoLeft + logoSize, logoTop + logoSize)
            canvas.save()
            val clipPath = Path().apply {
                addRoundRect(logoRect, 8f, 8f, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            canvas.drawBitmap(
                logoBitmap,
                null,
                logoRect,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            canvas.restore()
            val logoStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.parseColor("#38BDF8")
                alpha = 150
                strokeWidth = 1f
            }
            canvas.drawRoundRect(logoRect, 8f, 8f, logoStroke)
            brandLeft = logoLeft + logoSize + 8f
        }

        val brandRight = dividerX - 6f
        val brandWidth = (brandRight - brandLeft).coerceAtLeast(80f)
        val brandCenterX = (brandLeft + brandRight) / 2f

        val arTitle = if (workshopName.contains("خبراء هونداي")) {
            "خبراء هونداي وفورد"
        } else {
            workshopName.ifBlank { "خبراء هونداي وفورد" }
        }
        val arTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10.4f
            typeface = Typeface.create(cairoTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val enTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = 7.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val taglinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 6.7f
            typeface = cairoTypeface
            textAlign = Paint.Align.CENTER
        }

        val arEllipsized = TextUtils.ellipsize(
            rtl(arTitle),
            arTitlePaint,
            brandWidth,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(arEllipsized, brandCenterX, boxTop + 25f, arTitlePaint)
        canvas.drawText("HYUNDAI & FORD EXPERTS", brandCenterX, boxTop + 37f, enTitlePaint)

        val tagline = settings.workshopTagline.ifBlank {
            "لصيانة وفحص السيارات بأحدث الأجهزة الإلكترونية"
        }
        drawCenteredWrappedText(
            canvas = canvas,
            text = tagline,
            centerX = brandCenterX,
            startY = boxTop + 49f,
            maxWidth = brandWidth,
            paint = taglinePaint,
            maxLines = 2
        )

        // Vertical divider
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            alpha = 115
            strokeWidth = 0.9f
        }
        canvas.drawLine(dividerX, boxTop + 10f, dividerX, boxBottom - 10f, divPaint)

        // Right half: location pin, phones, and email with crisp vector badges
        val iconCx = dividerX + 18f
        val textLeft = iconCx + 12f
        val textMaxWidth = (boxRight - 10f - textLeft).coerceAtLeast(100f)

        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
        }
        val iconGlyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A1D33")
            style = Paint.Style.FILL
        }
        val iconStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A1D33")
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // Row 1: Address
        val row1Cy = boxTop + 18f
        canvas.drawCircle(iconCx, row1Cy, 6.2f, badgeBgPaint)
        val pinPath = Path().apply {
            moveTo(iconCx, row1Cy + 3.6f)
            lineTo(iconCx - 2.3f, row1Cy - 0.2f)
            quadTo(iconCx - 2.8f, row1Cy - 3.3f, iconCx, row1Cy - 3.3f)
            quadTo(iconCx + 2.8f, row1Cy - 3.3f, iconCx + 2.3f, row1Cy - 0.2f)
            close()
        }
        canvas.drawPath(pinPath, iconGlyphPaint)
        canvas.drawCircle(iconCx, row1Cy - 1.1f, 0.9f, badgeBgPaint)

        val addressPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 8.1f
            typeface = cairoTypeface
            textAlign = Paint.Align.LEFT
        }
        val addressValue = settings.workshopAddress.ifBlank {
            "صنعاء - بيت معياد - شارع 45 - قبل مطعم الخطيب"
        }
        val addrEllipsized = TextUtils.ellipsize(
            rtl(addressValue),
            addressPaint,
            textMaxWidth,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(addrEllipsized, textLeft, row1Cy + 2.8f, addressPaint)

        // Row 2: Phones
        val row2Cy = boxTop + 39f
        canvas.drawCircle(iconCx, row2Cy, 6.2f, badgeBgPaint)
        val phonePath = Path().apply {
            moveTo(iconCx - 2.5f, row2Cy - 2.6f)
            lineTo(iconCx - 1.1f, row2Cy - 2.6f)
            lineTo(iconCx - 0.8f, row2Cy - 0.9f)
            lineTo(iconCx - 1.5f, row2Cy - 0.2f)
            quadTo(iconCx - 0.3f, row2Cy + 1.2f, iconCx + 0.9f, row2Cy + 1.6f)
            lineTo(iconCx + 1.6f, row2Cy + 0.9f)
            lineTo(iconCx + 2.8f, row2Cy + 1.5f)
            lineTo(iconCx + 2.5f, row2Cy + 2.9f)
            quadTo(iconCx - 2.3f, row2Cy + 2.5f, iconCx - 2.5f, row2Cy - 2.6f)
            close()
        }
        canvas.drawPath(phonePath, iconGlyphPaint)

        val primaryPhonePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val secondaryPhonesPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 8.2f
            typeface = Typeface.SANS_SERIF
            textAlign = Paint.Align.LEFT
        }
        val primaryPhone = settings.workshopPrimaryPhone.ifBlank { "775008077" }
        val secondaryPhones = settings.workshopSecondaryPhones.ifBlank { "775254589 - 775001082" }
        canvas.drawText(
            TextUtils.ellipsize(primaryPhone, primaryPhonePaint, textMaxWidth, TextUtils.TruncateAt.END).toString(),
            textLeft,
            row2Cy + 1f,
            primaryPhonePaint
        )
        canvas.drawText(
            TextUtils.ellipsize(secondaryPhones, secondaryPhonesPaint, textMaxWidth, TextUtils.TruncateAt.END).toString(),
            textLeft,
            row2Cy + 11.2f,
            secondaryPhonesPaint
        )

        // Row 3: Email
        val row3Cy = boxTop + 62f
        canvas.drawCircle(iconCx, row3Cy, 6.2f, badgeBgPaint)
        val envRect = RectF(iconCx - 3.3f, row3Cy - 2.3f, iconCx + 3.3f, row3Cy + 2.3f)
        canvas.drawRect(envRect, iconStrokePaint)
        canvas.drawLine(envRect.left, envRect.top, iconCx, row3Cy + 0.4f, iconStrokePaint)
        canvas.drawLine(envRect.right, envRect.top, iconCx, row3Cy + 0.4f, iconStrokePaint)

        val emailPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            textSize = 8.3f
            typeface = Typeface.SANS_SERIF
            textAlign = Paint.Align.LEFT
        }
        val emailValue = settings.workshopEmail.ifBlank { "khobara.hy@gmail.com" }
        canvas.drawText(
            TextUtils.ellipsize(emailValue, emailPaint, textMaxWidth, TextUtils.TruncateAt.END).toString(),
            textLeft,
            row3Cy + 2.8f,
            emailPaint
        )
    }

    private fun drawCenteredWrappedText(
        canvas: Canvas,
        text: String,
        centerX: Float,
        startY: Float,
        maxWidth: Float,
        paint: TextPaint,
        maxLines: Int = 2
    ) {
        var remaining = text.trim()
        var y = startY
        var lineIndex = 0
        val lineHeight = paint.fontSpacing.coerceAtLeast(8.8f)
        while (remaining.isNotEmpty() && lineIndex < maxLines) {
            val isLastLine = lineIndex == maxLines - 1
            if (isLastLine) {
                val ellipsized = TextUtils.ellipsize(
                    rtl(remaining),
                    paint,
                    maxWidth,
                    TextUtils.TruncateAt.END
                ).toString()
                canvas.drawText(ellipsized, centerX, y, paint)
                break
            }
            val count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
            var splitAt = count
            if (count < remaining.length) {
                val lastSpace = remaining.lastIndexOf(' ', count - 1)
                if (lastSpace > count / 3) {
                    splitAt = lastSpace
                }
            }
            val line = remaining.substring(0, splitAt).trim()
            canvas.drawText(rtl(line), centerX, y, paint)
            y += lineHeight
            remaining = remaining.substring(splitAt).trim()
            lineIndex++
        }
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
