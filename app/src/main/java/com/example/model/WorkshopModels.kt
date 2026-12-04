package com.example.model

import com.squareup.moshi.JsonClass

enum class AppointmentStatus(val arabicLabel: String) {
    CONFIRMED("مؤكد"),
    ARRIVED("وصل للورشة"),
    IN_SERVICE("قيد الصيانة"),
    COMPLETED("مكتمل"),
    CANCELLED("ملغى")
}

enum class RepairStage(val arabicLabel: String, val stepIndex: Int, val shortLabel: String) {
    INTAKE("الاستلام والفحص الأولي", 0, "استلام"),
    DIAGNOSIS("التشخيص والفحص الفني", 1, "تشخيص"),
    IN_PROGRESS("قيد الإصلاح والعمل", 2, "إصلاح"),
    WAITING_PARTS("بانتظار قطع الغيار", 3, "قطع غيار"),
    QUALITY_CHECK("فحص الجودة والتجربة", 4, "جودة"),
    READY("جاهز للتسليم", 5, "جاهز"),
    DELIVERED("تم التسليم للعميل", 6, "تم التسليم");

    fun nextStage(): RepairStage? {
        val all = entries
        val idx = all.indexOf(this)
        return if (idx in 0 until all.lastIndex) all[idx + 1] else null
    }

    fun isActiveInBay(): Boolean = this != DELIVERED
}

enum class RepairPriority(val arabicLabel: String) {
    NORMAL("عادي"),
    URGENT("عاجل")
}

enum class PaymentStatus(val arabicLabel: String) {
    UNPAID("غير مدفوع"),
    PARTIAL("دفعة مقدمة"),
    PAID("مدفوع بالكامل")
}

enum class PhotoPhase(val arabicLabel: String) {
    BEFORE("قبل الإصلاح"),
    AFTER("بعد الإصلاح")
}

enum class SyncDirection(val arabicLabel: String) {
    EXPORT("تصدير ومشاركة"),
    IMPORT("استيراد ودمج")
}

enum class SyncMergeMode(val arabicLabel: String, val description: String) {
    SMART_LATEST_WINS(
        "دمج ذكي (الأحدث يفوز)",
        "يضيف السجلات الجديدة ويحدّث الموجودة فقط إذا كانت نسخة الملف أحدث زمنياً"
    ),
    REPLACE_ALL(
        "استبدال كامل",
        "يستبدل جميع المواعيد وأوامر الإصلاح المحلية بمحتوى الملف المستورد"
    )
}

enum class SyncScope(val arabicLabel: String, val description: String) {
    FULL("كل البيانات", "تصدير جميع المواعيد وأوامر الإصلاح"),
    DELTA_SINCE_LAST("التعديلات الجديدة فقط (Delta)", "يرسل السجلات المضافة أو المعدلة منذ آخر مزامنة فقط لتسريع البلوتوث"),
    TODAY_ONLY("سجلات اليوم فقط", "يرسل مواعيد وإصلاحات اليوم النشطة فقط")
}

enum class AppThemeMode(val arabicLabel: String) {
    SYSTEM("حسب النظام"),
    LIGHT("فاتح"),
    DARK("داكن")
}

enum class DistanceUnit(val shortLabel: String, val arabicLabel: String, val defaultServiceInterval: Int) {
    KM("كم", "كيلومتر (كم)", 10_000),
    MILES("ميل", "ميل (mi)", 6_000)
}

@JsonClass(generateAdapter = true)
data class RepairTaskItem(
    val id: String,
    val title: String,
    val cost: Double = 0.0,
    val isDone: Boolean = false
)

@JsonClass(generateAdapter = true)
data class InspectionPhotoItem(
    val id: String,
    val filePath: String,
    val phase: PhotoPhase = PhotoPhase.BEFORE,
    val caption: String = "",
    val capturedAt: Long = System.currentTimeMillis()
)

data class InvoiceTotals(
    val partsSubtotal: Double,
    val laborCost: Double,
    val subtotalBeforeDiscount: Double,
    val discountAmount: Double,
    val taxableAmount: Double,
    val taxRatePercent: Double,
    val taxAmount: Double,
    val grandTotal: Double,
    val paidAmount: Double,
    val remainingAmount: Double,
    val computedPaymentStatus: PaymentStatus
)

object InvoiceCalculator {
    fun calculate(
        tasks: List<RepairTaskItem>,
        laborCost: Double,
        discountAmount: Double,
        taxRatePercent: Double,
        paidAmount: Double
    ): InvoiceTotals {
        val partsSubtotal = tasks.sumOf { it.cost.coerceAtLeast(0.0) }
        val cleanLabor = laborCost.coerceAtLeast(0.0)
        val beforeDiscount = partsSubtotal + cleanLabor
        val cleanDiscount = discountAmount.coerceIn(0.0, beforeDiscount)
        val taxable = (beforeDiscount - cleanDiscount).coerceAtLeast(0.0)
        val cleanTaxRate = taxRatePercent.coerceIn(0.0, 100.0)
        val taxAmount = taxable * (cleanTaxRate / 100.0)
        val grandTotal = taxable + taxAmount
        val cleanPaid = paidAmount.coerceAtLeast(0.0)
        val remaining = (grandTotal - cleanPaid).coerceAtLeast(0.0)
        val status = when {
            grandTotal <= 0.0 -> PaymentStatus.PAID
            cleanPaid >= grandTotal - 0.01 -> PaymentStatus.PAID
            cleanPaid > 0.01 -> PaymentStatus.PARTIAL
            else -> PaymentStatus.UNPAID
        }
        return InvoiceTotals(
            partsSubtotal = partsSubtotal,
            laborCost = cleanLabor,
            subtotalBeforeDiscount = beforeDiscount,
            discountAmount = cleanDiscount,
            taxableAmount = taxable,
            taxRatePercent = cleanTaxRate,
            taxAmount = taxAmount,
            grandTotal = grandTotal,
            paidAmount = cleanPaid,
            remainingAmount = remaining,
            computedPaymentStatus = status
        )
    }
}

data class WorkshopSettings(
    val workshopName: String = "ورشة الإتقان لصيانة السيارات",
    val deviceLabel: String = "جهاز الاستقبال",
    val currencyLabel: String = "ر.س",
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val defaultTaxPercent: Double = 15.0,
    val lastSyncTimestamp: Long = 0L
)

object WorkshopBays {
    val standardBays = listOf(
        "رافعة 1",
        "رافعة 2",
        "رافعة 3",
        "رافعة 4",
        "قسم الكهرباء",
        "مسار الفحص"
    )
}
