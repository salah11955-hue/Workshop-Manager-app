package com.example.sync

import com.example.data.local.AppointmentEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.AppointmentStatus
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

const val SYNC_BUNDLE_FORMAT = "workshop_manager_sync_v1"

@JsonClass(generateAdapter = true)
data class WorkshopSyncBundle(
    val format: String = SYNC_BUNDLE_FORMAT,
    val schemaVersion: Int = 1,
    val workshopName: String,
    val sourceDevice: String,
    val exportedAt: Long,
    val appointments: List<SyncAppointmentDto>,
    val repairOrders: List<SyncRepairOrderDto>
)

@JsonClass(generateAdapter = true)
data class SyncAppointmentDto(
    val syncUuid: String,
    val customerName: String,
    val customerPhone: String,
    val vehicleMakeModel: String,
    val plateNumber: String,
    val serviceType: String,
    val scheduledAtMillis: Long,
    val status: String,
    val notes: String,
    val estimatedCost: Double,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SyncRepairOrderDto(
    val syncUuid: String,
    val orderCode: String,
    val appointmentUuid: String? = null,
    val customerName: String,
    val customerPhone: String,
    val vehicleMakeModel: String,
    val plateNumber: String,
    val bayNumber: String,
    val technicianName: String,
    val stage: String,
    val priority: String,
    val issueSummary: String,
    val mechanicNotes: String,
    val partsJson: String,
    val laborCost: Double,
    val startedAt: Long,
    val stageUpdatedAt: Long,
    val estimatedCompletionAt: Long? = null,
    val updatedAt: Long,
    val isDeleted: Boolean = false
)

data class SyncPreviewSummary(
    val bundle: WorkshopSyncBundle,
    val newAppointments: Int,
    val updatedAppointments: Int,
    val newRepairOrders: Int,
    val updatedRepairOrders: Int,
    val skippedOlderOrSame: Int,
    val channelLabel: String
) {
    val totalChangesInSmartMode: Int
        get() = newAppointments + updatedAppointments + newRepairOrders + updatedRepairOrders
}

object SyncBundleCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(WorkshopSyncBundle::class.java).indent("  ")

    fun encode(bundle: WorkshopSyncBundle): String = adapter.toJson(bundle)

    fun decode(rawJson: String): Result<WorkshopSyncBundle> = runCatching {
        val parsed = adapter.fromJson(rawJson)
            ?: throw IllegalArgumentException("تعذر قراءة بيانات ملف المزامنة")
        if (parsed.format != SYNC_BUNDLE_FORMAT) {
            throw IllegalArgumentException("صيغة الملف غير متوافقة مع مدير الورشة")
        }
        parsed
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

        return SyncPreviewSummary(
            bundle = bundle,
            newAppointments = newAppts,
            updatedAppointments = updatedAppts,
            newRepairOrders = newOrders,
            updatedRepairOrders = updatedOrders,
            skippedOlderOrSame = skipped,
            channelLabel = channelLabel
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
        isDeleted = isDeleted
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
        isDeleted = isDeleted
    )

    fun buildCsvReport(
        appointments: List<AppointmentEntity>,
        orders: List<RepairOrderEntity>,
        currency: String
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM for proper Arabic display in Excel
        sb.append('\uFEFF')
        sb.appendLine("النوع,الرمز,العميل,الجوال,المركبة,اللوحة,الحالة/المرحلة,الوصف,التكلفة التقديرية ($currency)")
        for (order in orders.filter { !it.isDeleted }) {
            val partsCost = TaskItemsCodec.decode(order.partsJson).sumOf { it.cost }
            val total = partsCost + order.laborCost
            sb.appendLine(
                listOf(
                    "أمر إصلاح",
                    order.orderCode,
                    order.customerName,
                    order.customerPhone,
                    order.vehicleMakeModel,
                    order.plateNumber,
                    order.stage.arabicLabel,
                    order.issueSummary,
                    String.format(java.util.Locale.US, "%.2f", total)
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
                    String.format(java.util.Locale.US, "%.2f", appt.estimatedCost)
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
