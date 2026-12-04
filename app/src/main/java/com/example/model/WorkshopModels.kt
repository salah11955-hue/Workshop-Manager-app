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

enum class AppThemeMode(val arabicLabel: String) {
    SYSTEM("حسب النظام"),
    LIGHT("فاتح"),
    DARK("داكن")
}

@JsonClass(generateAdapter = true)
data class RepairTaskItem(
    val id: String,
    val title: String,
    val cost: Double = 0.0,
    val isDone: Boolean = false
)

data class WorkshopSettings(
    val workshopName: String = "ورشة الإتقان لصيانة السيارات",
    val deviceLabel: String = "جهاز الاستقبال",
    val currencyLabel: String = "ر.س",
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM
)
