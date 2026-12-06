package com.example.sync

import com.example.data.local.AppointmentEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryPartEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ServicePackageEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.TaskItemsCodec
import com.example.data.local.TechnicianEntity
import com.example.data.local.VehicleEntity
import com.example.model.AppointmentStatus
import com.example.model.DistanceUnit
import com.example.model.ExpenseCategory
import com.example.model.InvoiceCalculator
import com.example.model.OrderType
import com.example.model.PaymentStatus
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.SyncScope
import com.example.model.UserRole
import com.example.util.ArabicFormatters
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.UUID

const val SYNC_BUNDLE_FORMAT = "workshop_manager_sync_v1"

@JsonClass(generateAdapter = true)
data class WorkshopSyncBundle(
    val format: String = SYNC_BUNDLE_FORMAT,
    val schemaVersion: Int = 4,
    val syncScope: String = SyncScope.FULL.name,
    val workshopName: String = "ورشة الصيانة",
    val sourceDevice: String = "جهاز الورشة",
    val exportedAt: Long = System.currentTimeMillis(),
    val appointments: List<SyncAppointmentDto> = emptyList(),
    val repairOrders: List<SyncRepairOrderDto> = emptyList(),
    val customers: List<SyncCustomerDto> = emptyList(),
    val vehicles: List<SyncVehicleDto> = emptyList(),
    val inventoryParts: List<SyncInventoryPartDto> = emptyList(),
    val servicePackages: List<SyncServicePackageDto> = emptyList(),
    val technicians: List<SyncTechnicianDto> = emptyList(),
    val expenses: List<SyncExpenseDto> = emptyList(),
    val staffMembers: List<SyncStaffMemberDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SyncAppointmentDto(
    val syncUuid: String,
    val customerName: String,
    val customerPhone: String = "",
    val vehicleMakeModel: String,
    val plateNumber: String = "",
    val serviceType: String = "",
    val scheduledAtMillis: Long = System.currentTimeMillis(),
    val status: String = AppointmentStatus.CONFIRMED.name,
    val notes: String = "",
    val estimatedCost: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SyncRepairOrderDto(
    val syncUuid: String,
    val orderCode: String = "",
    val appointmentUuid: String? = null,
    val customerName: String,
    val customerPhone: String = "",
    val vehicleMakeModel: String,
    val plateNumber: String = "",
    val bayNumber: String = "رافعة 1",
    val technicianName: String = "",
    val stage: String = RepairStage.INTAKE.name,
    val priority: String = RepairPriority.NORMAL.name,
    val issueSummary: String = "",
    val mechanicNotes: String = "",
    val partsJson: String = "[]",
    val laborCost: Double = 0.0,
    val startedAt: Long = System.currentTimeMillis(),
    val stageUpdatedAt: Long = System.currentTimeMillis(),
    val estimatedCompletionAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    // v2 fields
    val vinNumber: String = "",
    val mileageKm: Int = 0,
    val nextServiceKm: Int = 0,
    val warrantyDays: Int = 30,
    val discountAmount: Double = 0.0,
    val taxRatePercent: Double = 15.0,
    val paidAmount: Double = 0.0,
    val paymentStatus: String = PaymentStatus.UNPAID.name,
    // v3 fields
    val orderType: String = OrderType.REPAIR_ORDER.name,
    val dviJson: String = "[]",
    val damageMarkersJson: String = "[]",
    val trackedWorkMillis: Long = 0L,
    val partsCostTotal: Double = 0.0,
    // v4 sync fields
    val odometerUnit: String = DistanceUnit.KM.name,
    val paymentsJson: String = "[]",
    val dtcCodesJson: String = "[]",
    val inspectionNotes: String = "",
    val activeTimerStaffName: String = "",
    val timerLogsJson: String = "[]"
)

@JsonClass(generateAdapter = true)
data class SyncCustomerDto(
    val syncUuid: String,
    val name: String,
    val phone: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SyncVehicleDto(
    val syncUuid: String,
    val customerSyncUuid: String = "",
    val makeModel: String,
    val plateNumber: String = "",
    val vinNumber: String = "",
    val modelYear: Int = 0,
    val lastMileageKm: Int = 0,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SyncInventoryPartDto(
    val syncUuid: String,
    val partNumber: String = "",
    val name: String,
    val brand: String = "",
    val category: String = "عام",
    val quantityOnHand: Int = 0,
    val minStockLevel: Int = 3,
    val costPrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val supplierName: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SyncServicePackageDto(
    val syncUuid: String,
    val title: String,
    val description: String = "",
    val defaultLaborCost: Double = 0.0,
    val itemsJson: String = "[]",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SyncTechnicianDto(
    val syncUuid: String,
    val name: String,
    val specialty: String = "ميكانيكا وكهرباء",
    val phone: String = "",
    val hourlyCost: Double = 0.0,
    val isActive: Boolean = true,
    val photoPath: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SyncExpenseDto(
    val syncUuid: String,
    val title: String,
    val category: String = ExpenseCategory.OTHER.name,
    val amount: Double = 0.0,
    val supplierOrNote: String = "",
    val incurredAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SyncStaffMemberDto(
    val syncUuid: String,
    val fullName: String,
    val phone: String = "",
    val role: String = UserRole.TECHNICIAN.name,
    val password: String = "",
    val permissionsJson: String = "[]",
    val isSuspended: Boolean = false,
    val photoPath: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

data class SyncPreviewSummary(
    val bundle: WorkshopSyncBundle,
    val newAppointments: Int,
    val updatedAppointments: Int,
    val newRepairOrders: Int,
    val updatedRepairOrders: Int,
    val skippedOlderOrSame: Int,
    val channelLabel: String,
    val additionalRecordsCount: Int = 0
) {
    val totalChangesInSmartMode: Int
        get() = newAppointments + updatedAppointments + newRepairOrders + updatedRepairOrders + additionalRecordsCount
}

object SyncBundleCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(WorkshopSyncBundle::class.java).lenient().indent("  ")
    private val mapType = Types.newParameterizedType(
        Map::class.java,
        String::class.java,
        Any::class.java
    )
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType).lenient()

    fun encode(bundle: WorkshopSyncBundle): String = adapter.toJson(bundle)

    fun decode(rawJson: String): Result<WorkshopSyncBundle> = runCatching {
        val cleaned = sanitizeJsonPayload(rawJson)
        val rawMap = runCatching { mapAdapter.fromJson(cleaned) }.getOrNull()
            ?: throw IllegalArgumentException("تعذر قراءة بيانات JSON من الملف المحدد")

        val formatVal = rawMap["format"] as? String
        val hasAppointments = rawMap.containsKey("appointments")
        val hasOrders = rawMap.containsKey("repairOrders") ||
            rawMap.containsKey("repair_orders") ||
            rawMap.containsKey("orders")

        val isKnownFormat = if (formatVal.isNullOrBlank()) {
            hasAppointments || hasOrders
        } else {
            formatVal == SYNC_BUNDLE_FORMAT || formatVal.startsWith("workshop_manager_sync")
        }

        if (!isKnownFormat) {
            throw IllegalArgumentException("صيغة الملف غير متوافقة مع مدير الورشة")
        }

        runCatching { adapter.fromJson(cleaned) }.getOrNull()
            ?: parseFromGenericMap(rawMap)
    }

    private fun sanitizeJsonPayload(raw: String): String {
        val noBom = raw.replace("\uFEFF", "").replace("\u0000", "").trim()
        val firstBrace = noBom.indexOf('{')
        val lastBrace = noBom.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return noBom.substring(firstBrace, lastBrace + 1)
        }
        return noBom
    }

    private fun parseFromGenericMap(root: Map<String, Any?>): WorkshopSyncBundle {
        val now = System.currentTimeMillis()
        val rawAppointments = (root["appointments"] as? List<*>) ?: emptyList<Any?>()
        val rawOrders = ((root["repairOrders"]
            ?: root["repair_orders"]
            ?: root["orders"]) as? List<*>) ?: emptyList<Any?>()

        val appointments = rawAppointments.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            SyncAppointmentDto(
                syncUuid = obj.str("syncUuid", "").ifBlank {
                    obj.str("sync_uuid", "").ifBlank { UUID.randomUUID().toString() }
                },
                customerName = obj.str("customerName", "عميل"),
                customerPhone = obj.str("customerPhone", ""),
                vehicleMakeModel = obj.str("vehicleMakeModel", "مركبة"),
                plateNumber = obj.str("plateNumber", ""),
                serviceType = obj.str("serviceType", ""),
                scheduledAtMillis = obj.longVal("scheduledAtMillis", now),
                status = obj.str("status", AppointmentStatus.CONFIRMED.name),
                notes = obj.str("notes", ""),
                estimatedCost = obj.doubleVal("estimatedCost", 0.0),
                createdAt = obj.longVal("createdAt", now),
                updatedAt = obj.longVal("updatedAt", now),
                isDeleted = obj.boolVal("isDeleted", false)
            )
        }

        val repairOrders = rawOrders.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            SyncRepairOrderDto(
                syncUuid = obj.str("syncUuid", "").ifBlank {
                    obj.str("sync_uuid", "").ifBlank { UUID.randomUUID().toString() }
                },
                orderCode = obj.str("orderCode", ""),
                appointmentUuid = obj["appointmentUuid"]?.toString()?.takeIf { it.isNotBlank() && it != "null" },
                customerName = obj.str("customerName", "عميل"),
                customerPhone = obj.str("customerPhone", ""),
                vehicleMakeModel = obj.str("vehicleMakeModel", "مركبة"),
                plateNumber = obj.str("plateNumber", ""),
                bayNumber = obj.str("bayNumber", "رافعة 1"),
                technicianName = obj.str("technicianName", ""),
                stage = obj.str("stage", RepairStage.INTAKE.name),
                priority = obj.str("priority", RepairPriority.NORMAL.name),
                issueSummary = obj.str("issueSummary", ""),
                mechanicNotes = obj.str("mechanicNotes", ""),
                partsJson = obj.str("partsJson", "[]").ifBlank { "[]" },
                laborCost = obj.doubleVal("laborCost", 0.0),
                startedAt = obj.longVal("startedAt", now),
                stageUpdatedAt = obj.longVal("stageUpdatedAt", now),
                estimatedCompletionAt = obj.nullableLongVal("estimatedCompletionAt"),
                updatedAt = obj.longVal("updatedAt", now),
                isDeleted = obj.boolVal("isDeleted", false),
                vinNumber = obj.str("vinNumber", ""),
                mileageKm = obj.intVal("mileageKm", 0),
                nextServiceKm = obj.intVal("nextServiceKm", 0),
                warrantyDays = obj.intVal("warrantyDays", 30),
                discountAmount = obj.doubleVal("discountAmount", 0.0),
                taxRatePercent = obj.doubleVal("taxRatePercent", 15.0),
                paidAmount = obj.doubleVal("paidAmount", 0.0),
                paymentStatus = obj.str("paymentStatus", PaymentStatus.UNPAID.name),
                orderType = obj.str("orderType", OrderType.REPAIR_ORDER.name),
                dviJson = obj.str("dviJson", "[]").ifBlank { "[]" },
                damageMarkersJson = obj.str("damageMarkersJson", "[]").ifBlank { "[]" },
                trackedWorkMillis = obj.longVal("trackedWorkMillis", 0L),
                partsCostTotal = obj.doubleVal("partsCostTotal", 0.0),
                odometerUnit = obj.str("odometerUnit", DistanceUnit.KM.name),
                paymentsJson = obj.str("paymentsJson", "[]").ifBlank { "[]" },
                dtcCodesJson = obj.str("dtcCodesJson", "[]").ifBlank { "[]" },
                inspectionNotes = obj.str("inspectionNotes", ""),
                activeTimerStaffName = obj.str("activeTimerStaffName", ""),
                timerLogsJson = obj.str("timerLogsJson", "[]").ifBlank { "[]" }
            )
        }

        return WorkshopSyncBundle(
            format = root.str("format", SYNC_BUNDLE_FORMAT).ifBlank { SYNC_BUNDLE_FORMAT },
            schemaVersion = root.intVal("schemaVersion", 3),
            syncScope = root.str("syncScope", SyncScope.FULL.name),
            workshopName = root.str("workshopName", "ورشة الصيانة"),
            sourceDevice = root.str("sourceDevice", "جهاز آخر"),
            exportedAt = root.longVal("exportedAt", now),
            appointments = appointments,
            repairOrders = repairOrders
        )
    }

    private fun Map<*, *>.str(key: String, fallback: String): String {
        val value = this[key] ?: return fallback
        return value.toString()
    }

    private fun Map<*, *>.longVal(key: String, fallback: Long): Long {
        val value = this[key] ?: return fallback
        return when (value) {
            is Number -> value.toLong()
            is String -> value.toDoubleOrNull()?.toLong() ?: fallback
            else -> fallback
        }
    }

    private fun Map<*, *>.nullableLongVal(key: String): Long? {
        val value = this[key] ?: return null
        return when (value) {
            is Number -> value.toLong()
            is String -> value.toDoubleOrNull()?.toLong()
            else -> null
        }
    }

    private fun Map<*, *>.intVal(key: String, fallback: Int): Int {
        val value = this[key] ?: return fallback
        return when (value) {
            is Number -> value.toInt()
            is String -> value.toDoubleOrNull()?.toInt() ?: fallback
            else -> fallback
        }
    }

    private fun Map<*, *>.doubleVal(key: String, fallback: Double): Double {
        val value = this[key] ?: return fallback
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull() ?: fallback
            else -> fallback
        }
    }

    private fun Map<*, *>.boolVal(key: String, fallback: Boolean): Boolean {
        val value = this[key] ?: return fallback
        return when (value) {
            is Boolean -> value
            is String -> value.equals("true", ignoreCase = true)
            else -> fallback
        }
    }

    fun filterForScope(
        scope: SyncScope,
        appointments: List<AppointmentEntity>,
        orders: List<RepairOrderEntity>,
        lastSyncTimestamp: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<List<AppointmentEntity>, List<RepairOrderEntity>> {
        return when (scope) {
            SyncScope.FULL -> appointments to orders
            SyncScope.DELTA_SINCE_LAST -> {
                val filteredAppts = appointments.filter { it.updatedAt > lastSyncTimestamp }
                val filteredOrders = orders.filter { it.updatedAt > lastSyncTimestamp }
                filteredAppts to filteredOrders
            }
            SyncScope.TODAY_ONLY -> {
                val filteredAppts = appointments.filter {
                    !it.isDeleted && ArabicFormatters.isSameDay(it.scheduledAtMillis, nowMillis)
                }
                val filteredOrders = orders.filter {
                    !it.isDeleted && (
                        it.stage.isActiveInBay() ||
                            ArabicFormatters.isSameDay(it.updatedAt, nowMillis)
                        )
                }
                filteredAppts to filteredOrders
            }
        }
    }

    fun analyzeDiff(
        bundle: WorkshopSyncBundle,
        localAppointments: List<AppointmentEntity>,
        localOrders: List<RepairOrderEntity>,
        channelLabel: String
    ): SyncPreviewSummary {
        val localApptMap = localAppointments.associateBy { it.syncUuid }
        val localOrderMap = localOrders.associateBy { it.syncUuid }

        var newAppts = 0
        var updatedAppts = 0
        var skipped = 0

        for (dto in bundle.appointments) {
            val local = localApptMap[dto.syncUuid]
            when {
                local == null -> if (!dto.isDeleted) newAppts++ else skipped++
                dto.updatedAt > local.updatedAt -> updatedAppts++
                else -> skipped++
            }
        }

        var newOrders = 0
        var updatedOrders = 0
        for (dto in bundle.repairOrders) {
            val local = localOrderMap[dto.syncUuid]
            when {
                local == null -> if (!dto.isDeleted) newOrders++ else skipped++
                dto.updatedAt > local.updatedAt -> updatedOrders++
                else -> skipped++
            }
        }

        val extraCount = bundle.customers.count { !it.isDeleted } +
            bundle.vehicles.count { !it.isDeleted } +
            bundle.inventoryParts.count { !it.isDeleted } +
            bundle.servicePackages.count { !it.isDeleted } +
            bundle.technicians.count { !it.isDeleted } +
            bundle.expenses.count { !it.isDeleted } +
            bundle.staffMembers.count { !it.isDeleted }

        return SyncPreviewSummary(
            bundle = bundle,
            newAppointments = newAppts,
            updatedAppointments = updatedAppts,
            newRepairOrders = newOrders,
            updatedRepairOrders = updatedOrders,
            skippedOlderOrSame = skipped,
            channelLabel = channelLabel,
            additionalRecordsCount = extraCount
        )
    }

    fun AppointmentEntity.toDto(): SyncAppointmentDto = SyncAppointmentDto(
        syncUuid = syncUuid,
        customerName = customerName,
        customerPhone = customerPhone,
        vehicleMakeModel = vehicleMakeModel,
        plateNumber = plateNumber,
        serviceType = serviceType,
        scheduledAtMillis = scheduledAtMillis,
        status = status.name,
        notes = notes,
        estimatedCost = estimatedCost,
        createdAt = createdAt,
        updatedAt = updatedAt,
        isDeleted = isDeleted
    )

    fun SyncAppointmentDto.toEntity(): AppointmentEntity = AppointmentEntity(
        syncUuid = syncUuid,
        customerName = customerName,
        customerPhone = customerPhone,
        vehicleMakeModel = vehicleMakeModel,
        plateNumber = plateNumber,
        serviceType = serviceType,
        scheduledAtMillis = scheduledAtMillis,
        status = runCatching { AppointmentStatus.valueOf(status) }.getOrDefault(AppointmentStatus.CONFIRMED),
        notes = notes,
        estimatedCost = estimatedCost,
        createdAt = createdAt,
        updatedAt = updatedAt,
        isDeleted = isDeleted
    )

    fun RepairOrderEntity.toDto(): SyncRepairOrderDto = SyncRepairOrderDto(
        syncUuid = syncUuid,
        orderCode = orderCode,
        appointmentUuid = appointmentUuid,
        customerName = customerName,
        customerPhone = customerPhone,
        vehicleMakeModel = vehicleMakeModel,
        plateNumber = plateNumber,
        bayNumber = bayNumber,
        technicianName = technicianName,
        stage = stage.name,
        priority = priority.name,
        issueSummary = issueSummary,
        mechanicNotes = mechanicNotes,
        partsJson = partsJson,
        laborCost = laborCost,
        startedAt = startedAt,
        stageUpdatedAt = stageUpdatedAt,
        estimatedCompletionAt = estimatedCompletionAt,
        updatedAt = updatedAt,
        isDeleted = isDeleted,
        vinNumber = vinNumber,
        mileageKm = mileageKm,
        nextServiceKm = nextServiceKm,
        warrantyDays = warrantyDays,
        discountAmount = discountAmount,
        taxRatePercent = taxRatePercent,
        paidAmount = paidAmount,
        paymentStatus = paymentStatus.name,
        orderType = orderType.name,
        dviJson = dviJson,
        damageMarkersJson = damageMarkersJson,
        trackedWorkMillis = trackedWorkMillis,
        partsCostTotal = partsCostTotal,
        odometerUnit = odometerUnit.name,
        paymentsJson = paymentsJson,
        dtcCodesJson = dtcCodesJson,
        inspectionNotes = inspectionNotes,
        activeTimerStaffName = activeTimerStaffName,
        timerLogsJson = timerLogsJson
    )

    fun SyncRepairOrderDto.toEntity(): RepairOrderEntity = RepairOrderEntity(
        syncUuid = syncUuid,
        orderCode = orderCode,
        appointmentUuid = appointmentUuid,
        customerName = customerName,
        customerPhone = customerPhone,
        vehicleMakeModel = vehicleMakeModel,
        plateNumber = plateNumber,
        bayNumber = bayNumber,
        technicianName = technicianName,
        stage = runCatching { RepairStage.valueOf(stage) }.getOrDefault(RepairStage.INTAKE),
        priority = runCatching { RepairPriority.valueOf(priority) }.getOrDefault(RepairPriority.NORMAL),
        issueSummary = issueSummary,
        mechanicNotes = mechanicNotes,
        partsJson = partsJson,
        laborCost = laborCost,
        startedAt = startedAt,
        stageUpdatedAt = stageUpdatedAt,
        estimatedCompletionAt = estimatedCompletionAt,
        updatedAt = updatedAt,
        isDeleted = isDeleted,
        vinNumber = vinNumber,
        mileageKm = mileageKm,
        nextServiceKm = nextServiceKm,
        warrantyDays = warrantyDays,
        discountAmount = discountAmount,
        taxRatePercent = taxRatePercent,
        paidAmount = paidAmount,
        paymentStatus = runCatching { PaymentStatus.valueOf(paymentStatus) }.getOrDefault(PaymentStatus.UNPAID),
        orderType = runCatching { OrderType.valueOf(orderType) }.getOrDefault(OrderType.REPAIR_ORDER),
        dviJson = dviJson,
        damageMarkersJson = damageMarkersJson,
        trackedWorkMillis = trackedWorkMillis,
        partsCostTotal = partsCostTotal,
        odometerUnit = runCatching { DistanceUnit.valueOf(odometerUnit) }.getOrDefault(DistanceUnit.KM),
        paymentsJson = paymentsJson,
        dtcCodesJson = dtcCodesJson,
        inspectionNotes = inspectionNotes,
        activeTimerStaffName = activeTimerStaffName,
        timerLogsJson = timerLogsJson
    )

    fun CustomerEntity.toDto() = SyncCustomerDto(syncUuid, name, phone, notes, createdAt, updatedAt, isDeleted)
    fun SyncCustomerDto.toEntity() = CustomerEntity(syncUuid = syncUuid, name = name, phone = phone, notes = notes, createdAt = createdAt, updatedAt = updatedAt, isDeleted = isDeleted)

    fun VehicleEntity.toDto() = SyncVehicleDto(syncUuid, customerSyncUuid, makeModel, plateNumber, vinNumber, modelYear, lastMileageKm, notes, createdAt, updatedAt, isDeleted)
    fun SyncVehicleDto.toEntity() = VehicleEntity(syncUuid = syncUuid, customerSyncUuid = customerSyncUuid, makeModel = makeModel, plateNumber = plateNumber, vinNumber = vinNumber, modelYear = modelYear, lastMileageKm = lastMileageKm, notes = notes, createdAt = createdAt, updatedAt = updatedAt, isDeleted = isDeleted)

    fun InventoryPartEntity.toDto() = SyncInventoryPartDto(syncUuid, partNumber, name, brand, category, quantityOnHand, minStockLevel, costPrice, sellingPrice, supplierName, updatedAt, isDeleted)
    fun SyncInventoryPartDto.toEntity() = InventoryPartEntity(syncUuid = syncUuid, partNumber = partNumber, name = name, brand = brand, category = category, quantityOnHand = quantityOnHand, minStockLevel = minStockLevel, costPrice = costPrice, sellingPrice = sellingPrice, supplierName = supplierName, updatedAt = updatedAt, isDeleted = isDeleted)

    fun ServicePackageEntity.toDto() = SyncServicePackageDto(syncUuid, title, description, defaultLaborCost, itemsJson, updatedAt, isDeleted)
    fun SyncServicePackageDto.toEntity() = ServicePackageEntity(syncUuid = syncUuid, title = title, description = description, defaultLaborCost = defaultLaborCost, itemsJson = itemsJson, updatedAt = updatedAt, isDeleted = isDeleted)

    fun TechnicianEntity.toDto() = SyncTechnicianDto(syncUuid, name, specialty, phone, hourlyCost, isActive, photoPath, updatedAt, isDeleted)
    fun SyncTechnicianDto.toEntity() = TechnicianEntity(syncUuid = syncUuid, name = name, specialty = specialty, phone = phone, hourlyCost = hourlyCost, isActive = isActive, photoPath = photoPath, updatedAt = updatedAt, isDeleted = isDeleted)

    fun ExpenseEntity.toDto() = SyncExpenseDto(syncUuid, title, category.name, amount, supplierOrNote, incurredAt, updatedAt, isDeleted)
    fun SyncExpenseDto.toEntity() = ExpenseEntity(
        syncUuid = syncUuid,
        title = title,
        category = runCatching { ExpenseCategory.valueOf(category) }.getOrDefault(ExpenseCategory.OTHER),
        amount = amount,
        supplierOrNote = supplierOrNote,
        incurredAt = incurredAt,
        updatedAt = updatedAt,
        isDeleted = isDeleted
    )

    fun StaffMemberEntity.toDto() = SyncStaffMemberDto(
        syncUuid = syncUuid,
        fullName = fullName,
        phone = phone,
        role = role.name,
        password = password,
        permissionsJson = permissionsJson,
        isSuspended = isSuspended,
        photoPath = photoPath,
        createdAt = createdAt,
        updatedAt = updatedAt,
        isDeleted = isDeleted
    )

    fun SyncStaffMemberDto.toEntity() = StaffMemberEntity(
        syncUuid = syncUuid,
        fullName = fullName,
        phone = phone,
        role = runCatching { UserRole.valueOf(role) }.getOrDefault(UserRole.TECHNICIAN),
        password = password,
        permissionsJson = permissionsJson,
        isSuspended = isSuspended,
        photoPath = photoPath,
        createdAt = createdAt,
        updatedAt = updatedAt,
        isDeleted = isDeleted
    )

    fun buildCsvReport(
        appointments: List<AppointmentEntity>,
        orders: List<RepairOrderEntity>,
        currency: String,
        expenses: List<ExpenseEntity> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("النوع,الرمز,العميل/البند,الجوال/الفئة,المركبة,اللوحة,الحالة/المرحلة,الوصف,الإجمالي ($currency),المدفوع ($currency),حالة الدفع")
        for (order in orders.filter { !it.isDeleted }) {
            val tasks = TaskItemsCodec.decode(order.partsJson)
            val resolvedPaid = InvoiceCalculator.resolvePaidAmount(
                com.example.data.local.PaymentRecordsCodec.decode(order.paymentsJson),
                order.paidAmount
            )
            val totals = InvoiceCalculator.calculate(
                tasks = tasks,
                laborCost = order.laborCost,
                discountAmount = order.discountAmount,
                taxRatePercent = order.taxRatePercent,
                paidAmount = resolvedPaid
            )
            sb.appendLine(
                listOf(
                    order.orderType.arabicLabel,
                    order.orderCode,
                    order.customerName,
                    order.customerPhone,
                    order.vehicleMakeModel,
                    order.plateNumber,
                    order.stage.arabicLabel,
                    order.issueSummary,
                    String.format(java.util.Locale.US, "%.2f", totals.grandTotal),
                    String.format(java.util.Locale.US, "%.2f", totals.paidAmount),
                    totals.computedPaymentStatus.arabicLabel
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        for (appt in appointments.filter { !it.isDeleted }) {
            sb.appendLine(
                listOf(
                    "موعد",
                    appt.syncUuid.take(8),
                    appt.customerName,
                    appt.customerPhone,
                    appt.vehicleMakeModel,
                    appt.plateNumber,
                    appt.status.arabicLabel,
                    appt.serviceType,
                    String.format(java.util.Locale.US, "%.2f", appt.estimatedCost),
                    "0.00",
                    "—"
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        for (exp in expenses.filter { !it.isDeleted }) {
            sb.appendLine(
                listOf(
                    "مصروف",
                    exp.syncUuid.take(8),
                    exp.title,
                    exp.category.arabicLabel,
                    "—",
                    "—",
                    "مسجل",
                    exp.supplierOrNote,
                    String.format(java.util.Locale.US, "-%.2f", exp.amount),
                    String.format(java.util.Locale.US, "-%.2f", exp.amount),
                    "مصروف"
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\"", "\"\"").replace("\n", " ")
        return "\"$cleaned\""
    }
}
