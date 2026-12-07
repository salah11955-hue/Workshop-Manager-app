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

enum class OrderType(val arabicLabel: String, val badgeLabel: String) {
    REPAIR_ORDER("أمر إصلاح", "أمر عمل"),
    ESTIMATE("عرض سعر / كشف", "عرض سعر")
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

enum class PaymentMethod(val arabicLabel: String) {
    CASH("نقدي"),
    CARD_MADA("شبكة / مدى"),
    BANK_TRANSFER("تحويل بنكي"),
    OTHER("أخرى")
}

enum class PhotoPhase(val arabicLabel: String, val shortLabel: String) {
    BEFORE("قبل الإصلاح / الهيكل", "هيكل / استلام"),
    ODOMETER("صورة العداد", "العداد"),
    FUEL_GAUGE("مؤشر الوقود", "الوقود"),
    AFTER("بعد الإصلاح", "بعد الإصلاح")
}

enum class DviCondition(val arabicLabel: String, val shortLabel: String) {
    UNCHECKED("غير مفحوص", "—"),
    GOOD("سليم", "سليم"),
    ATTENTION("يحتاج متابعة", "متابعة"),
    URGENT("تالف / عاجل", "عاجل")
}

enum class DamageSeverity(val arabicLabel: String) {
    SCRATCH("خدش سطحي"),
    DENT("طعجة / صدمة"),
    PAINT("رش / دهان"),
    BROKEN("كسر / مفقود")
}

enum class VehicleZone(val zoneId: String, val arabicLabel: String) {
    FRONT_BUMPER("front_bumper", "الصدام الأمامي"),
    HOOD("hood", "كبوت المحرك"),
    WINDSHIELD("windshield", "الزجاج الأمامي"),
    ROOF("roof", "السقف"),
    LEFT_SIDE("left_side", "الجانب الأيسر والأبواب"),
    RIGHT_SIDE("right_side", "الجانب الأيمن والأبواب"),
    REAR_TRUNK("rear_trunk", "الشنطة الخلفية"),
    REAR_BUMPER("rear_bumper", "الصدام الخلفي")
}

enum class ExpenseCategory(val arabicLabel: String) {
    PARTS_PURCHASE("مشتريات قطع غيار"),
    SALARIES("رواتب وعمولات"),
    RENT_UTILITIES("إيجار وكهرباء ومياه"),
    TOOLS_EQUIPMENT("أدوات ومعدات"),
    OTHER("مصروفات تشغيلية أخرى")
}

enum class UserRole(val arabicLabel: String, val description: String) {
    ADMIN("المدير العام (كامل الصلاحيات)", "وصول كامل لإدارة الورشة والموظفين والمالية والإعدادات"),
    RECEPTION("الاستقبال", "إدارة المواعيد، العملاء، أوامر الإصلاح وعروض الأسعار"),
    TECHNICIAN("الفني", "متابعة مراحل الإصلاح، الفحص الرقمي DVI، الصور، ومؤقت العمل"),
    INVENTORY_MANAGER("مسؤول المخازن", "إدارة المخزون وقطع الغيار وباقات الصيانة والتنبيهات")
}

enum class WorkshopPermission(val arabicLabel: String, val description: String) {
    MANAGE_APPOINTMENTS("إدارة المواعيد", "إضافة وتعديل وتحويل مواعيد العملاء"),
    CREATE_EDIT_REPAIRS("فتح وتعديل أوامر الإصلاح", "إنشاء أوامر إصلاح وعروض أسعار وتعديلها"),
    UPDATE_REPAIR_PROGRESS("المراحل والفحص DVI والصور", "تغيير مرحلة العمل وتعبئة الفحص وإرفاق الصور"),
    VIEW_CUSTOMERS_VEHICLES("العملاء وسجل المركبات", "إضافة وتعديل ملفات العملاء والمركبات"),
    MANAGE_INVENTORY("إدارة المخزون والباقات", "إضافة قطع الغيار وصرفها وتعديل الكميات"),
    VIEW_FINANCIALS_INVOICES("الفواتير والمبالغ المالية", "عرض الأسعار والأجور والخصم والطباعة PDF"),
    DELETE_RECORDS("حذف السجلات والأوامر", "صلاحية حذف الأوامر والمواعيد والقطع"),
    MANAGE_EXPENSES_PROFITS("المصروفات وصافي الربح", "عرض الإيرادات والأرباح وتسجيل المصروفات"),
    MANAGE_BACKUP_SYNC("النسخ والمزامنة والإعدادات", "إجراء النسخ الاحتياطي وتعديل إعدادات الورشة");

    companion object {
        fun defaultForRole(role: UserRole): Set<WorkshopPermission> = when (role) {
            UserRole.ADMIN -> entries.toSet()
            UserRole.RECEPTION -> setOf(
                MANAGE_APPOINTMENTS,
                CREATE_EDIT_REPAIRS,
                UPDATE_REPAIR_PROGRESS,
                VIEW_CUSTOMERS_VEHICLES,
                VIEW_FINANCIALS_INVOICES
            )
            UserRole.TECHNICIAN -> setOf(
                UPDATE_REPAIR_PROGRESS
            )
            UserRole.INVENTORY_MANAGER -> setOf(
                MANAGE_INVENTORY,
                VIEW_CUSTOMERS_VEHICLES,
                VIEW_FINANCIALS_INVOICES
            )
        }
    }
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
        "يستبدل جميع البيانات المحلية بمحتوى الملف المستورد"
    )
}

enum class SyncScope(val arabicLabel: String, val description: String) {
    FULL("كل البيانات", "تصدير جميع المواعيد وأوامر الإصلاح والعملاء والمخزون"),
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
    val isDone: Boolean = false,
    val inventoryPartUuid: String? = null,
    val quantity: Int = 1,
    val unitCostBasis: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class InspectionPhotoItem(
    val id: String,
    val filePath: String,
    val phase: PhotoPhase = PhotoPhase.BEFORE,
    val caption: String = "",
    val capturedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class DviCheckItem(
    val id: String,
    val category: String,
    val title: String,
    val condition: DviCondition = DviCondition.UNCHECKED,
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class VehicleDamageMarker(
    val id: String,
    val zoneId: String,
    val zoneLabel: String,
    val severity: DamageSeverity = DamageSeverity.SCRATCH,
    val note: String = ""
)

@JsonClass(generateAdapter = true)
data class ServicePackageItemDto(
    val title: String,
    val cost: Double = 0.0,
    val quantity: Int = 1,
    val unitCostBasis: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class PaymentRecord(
    val id: String,
    val amount: Double,
    val method: PaymentMethod = PaymentMethod.CASH,
    val note: String = "",
    val recordedAt: Long = System.currentTimeMillis(),
    val recordedBy: String = ""
)

@JsonClass(generateAdapter = true)
data class DtcCodeItem(
    val id: String,
    val code: String,
    val description: String = ""
)

@JsonClass(generateAdapter = true)
data class WorkTimerSession(
    val id: String,
    val technicianName: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationMillis: Long
)

object OdometerConverter {
    const val KM_PER_MILE = 1.60934

    fun convert(value: Int, from: DistanceUnit, to: DistanceUnit): Int {
        if (value <= 0 || from == to) return value.coerceAtLeast(0)
        return when {
            from == DistanceUnit.KM && to == DistanceUnit.MILES ->
                kotlin.math.round(value / KM_PER_MILE).toInt().coerceAtLeast(1)
            from == DistanceUnit.MILES && to == DistanceUnit.KM ->
                kotlin.math.round(value * KM_PER_MILE).toInt().coerceAtLeast(1)
            else -> value
        }
    }
}

object DefaultDviChecklist {
    fun standardPoints(): List<DviCheckItem> = listOf(
        DviCheckItem("dvi_oil", "المحرك والسوائل", "زيت المحرك والفلتر"),
        DviCheckItem("dvi_coolant", "المحرك والسوائل", "ماء الرديتر ودورة التبريد"),
        DviCheckItem("dvi_trans_oil", "المحرك والسوائل", "زيت القير (ناقل الحركة)"),
        DviCheckItem("dvi_battery", "الكهرباء والتشغيل", "البطارية والدينمو"),
        DviCheckItem("dvi_lights", "الكهرباء والتشغيل", "الأنوار والإشارات"),
        DviCheckItem("dvi_ac", "الكهرباء والتشغيل", "كفاءة التكييف والفريون"),
        DviCheckItem("dvi_brakes_f", "الفرامل والتعليق", "الفحمات والهوبات الأمامية"),
        DviCheckItem("dvi_brakes_r", "الفرامل والتعليق", "الفحمات والهوبات الخلفية"),
        DviCheckItem("dvi_suspension", "الفرامل والتعليق", "المساعدات والمقصات والأذرعة"),
        DviCheckItem("dvi_tires", "الإطارات والسلامة", "حالة الإطارات وضغط الهواء"),
        DviCheckItem("dvi_wipers", "الإطارات والسلامة", "المساحات وزيت الفرامل"),
        DviCheckItem("dvi_obd", "الفحص الإلكتروني", "قراءة كمبيوتر السيارة (OBD)")
    )
}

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
    val computedPaymentStatus: PaymentStatus,
    val partsCostBasis: Double = 0.0
)

object InvoiceCalculator {
    fun calculate(
        tasks: List<RepairTaskItem>,
        laborCost: Double,
        discountAmount: Double,
        taxRatePercent: Double,
        paidAmount: Double
    ): InvoiceTotals {
        val partsSubtotal = tasks.sumOf {
            (it.cost.coerceAtLeast(0.0) * it.quantity.coerceAtLeast(1))
        }
        val costBasis = tasks.sumOf {
            (it.unitCostBasis.coerceAtLeast(0.0) * it.quantity.coerceAtLeast(1))
        }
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
            computedPaymentStatus = status,
            partsCostBasis = costBasis
        )
    }

    fun resolvePaidAmount(payments: List<PaymentRecord>, legacyPaidAmount: Double): Double {
        return if (payments.isNotEmpty()) {
            payments.sumOf { it.amount.coerceAtLeast(0.0) }
        } else {
            legacyPaidAmount.coerceAtLeast(0.0)
        }
    }
}

data class WorkshopSettings(
    val workshopName: String = "خبراء هونداي وفورد لصيانة السيارات",
    val workshopTagline: String = "لصيانة وفحص السيارات بأحدث الأجهزة الإلكترونية",
    val workshopAddress: String = "صنعاء - بيت معياد - شارع 45 - قبل مطعم الخطيب",
    val workshopPrimaryPhone: String = "775008077",
    val workshopSecondaryPhones: String = "775254589 - 775001082",
    val workshopEmail: String = "khobara.hy@gmail.com",
    val deviceLabel: String = "جهاز الاستقبال",
    val currencyLabel: String = "ر.س",
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val defaultTaxPercent: Double = 15.0,
    val lastSyncTimestamp: Long = 0L,
    val adminPin: String = "",
    val activeRole: UserRole = UserRole.ADMIN,
    val appLockEnabled: Boolean = false,
    val appPassword: String = "",
    val activeStaffUuid: String = "",
    val activeStaffName: String = ""
) {
    val effectiveAdminPassword: String
        get() = appPassword.ifBlank { adminPin }
}

object WorkshopOrderMatcher {
    fun normalizePlate(plate: String): String =
        plate.replace("\\s+".toRegex(), "").uppercase()

    fun normalizeVin(vin: String): String =
        vin.replace("\\s+".toRegex(), "").uppercase()

    fun normalizePhone(phone: String): String =
        phone.filter { it.isDigit() }

    fun findOpenOrderForVehicle(
        orders: List<com.example.data.local.RepairOrderEntity>,
        plateNumber: String,
        vinNumber: String,
        customerPhone: String,
        vehicleMakeModel: String
    ): com.example.data.local.RepairOrderEntity? {
        val cleanVin = normalizeVin(vinNumber)
        val cleanPlate = normalizePlate(plateNumber)
        val cleanPhone = normalizePhone(customerPhone)
        val cleanModel = vehicleMakeModel.trim().lowercase()

        return orders.firstOrNull { existing ->
            if (existing.isDeleted || existing.orderType != OrderType.REPAIR_ORDER || !existing.stage.isActiveInBay()) {
                return@firstOrNull false
            }
            val existingVin = normalizeVin(existing.vinNumber)
            val existingPlate = normalizePlate(existing.plateNumber)
            val existingPhone = normalizePhone(existing.customerPhone)
            val existingModel = existing.vehicleMakeModel.trim().lowercase()

            when {
                cleanVin.length >= 4 && existingVin == cleanVin -> true
                cleanPlate.length >= 2 && existingPlate == cleanPlate -> true
                cleanPhone.length >= 6 && existingPhone == cleanPhone &&
                    cleanModel.isNotBlank() && existingModel == cleanModel -> true
                else -> false
            }
        }
    }
}

object WorkshopOrderCodeGenerator {
    const val INITIAL_ORDER_NUMBER = 1000

    fun nextCode(existingCodes: List<String>, prefix: String = "WO"): String {
        val regex = Regex("^${Regex.escape(prefix)}-(\\d+)$")
        val maxExisting = existingCodes
            .mapNotNull { code ->
                regex.matchEntire(code.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
            .maxOrNull()
        val nextNumber = if (maxExisting == null || maxExisting < INITIAL_ORDER_NUMBER) {
            INITIAL_ORDER_NUMBER
        } else {
            maxExisting + 1
        }
        return "$prefix-$nextNumber"
    }
}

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
