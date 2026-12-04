package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.AppointmentEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.TaskItemsCodec
import com.example.model.AppointmentStatus
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
import com.example.model.SyncDirection
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import java.util.UUID

class WorkshopRepository(private val database: AppDatabase) {
    private val appointmentDao = database.appointmentDao()
    private val repairOrderDao = database.repairOrderDao()
    private val syncLogDao = database.syncLogDao()

    val activeAppointments: Flow<List<AppointmentEntity>> = appointmentDao.observeActiveAppointments()
    val activeRepairOrders: Flow<List<RepairOrderEntity>> = repairOrderDao.observeActiveRepairOrders()
    val recentSyncLogs: Flow<List<SyncLogEntity>> = syncLogDao.observeRecentLogs()

    suspend fun saveAppointment(appointment: AppointmentEntity): Long {
        val now = System.currentTimeMillis()
        val toSave = appointment.copy(
            updatedAt = now,
            createdAt = if (appointment.id == 0L) now else appointment.createdAt
        )
        return appointmentDao.insertOrReplace(toSave)
    }

    suspend fun updateAppointmentStatus(appointment: AppointmentEntity, newStatus: AppointmentStatus) {
        appointmentDao.update(
            appointment.copy(
                status = newStatus,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteAppointment(id: Long) {
        appointmentDao.softDeleteById(id)
    }

    suspend fun saveRepairOrder(order: RepairOrderEntity): Long {
        val now = System.currentTimeMillis()
        val code = order.orderCode.ifBlank { generateOrderCode(now) }
        val toSave = order.copy(
            orderCode = code,
            updatedAt = now,
            startedAt = if (order.id == 0L) now else order.startedAt,
            stageUpdatedAt = if (order.id == 0L) now else order.stageUpdatedAt
        )
        return repairOrderDao.insertOrReplace(toSave)
    }

    suspend fun updateRepairStage(order: RepairOrderEntity, newStage: RepairStage) {
        val now = System.currentTimeMillis()
        repairOrderDao.update(
            order.copy(
                stage = newStage,
                stageUpdatedAt = now,
                updatedAt = now
            )
        )
        // Automatically update linked appointment if present
        order.appointmentUuid?.let { apptUuid ->
            appointmentDao.getBySyncUuid(apptUuid)?.let { linked ->
                val mappedStatus = when (newStage) {
                    RepairStage.DELIVERED -> AppointmentStatus.COMPLETED
                    else -> AppointmentStatus.IN_SERVICE
                }
                if (linked.status != mappedStatus) {
                    appointmentDao.update(linked.copy(status = mappedStatus, updatedAt = now))
                }
            }
        }
    }

    suspend fun updateRepairTasks(
        order: RepairOrderEntity,
        tasks: List<RepairTaskItem>,
        laborCost: Double = order.laborCost,
        mechanicNotes: String = order.mechanicNotes
    ) {
        val now = System.currentTimeMillis()
        repairOrderDao.update(
            order.copy(
                partsJson = TaskItemsCodec.encode(tasks),
                laborCost = laborCost,
                mechanicNotes = mechanicNotes,
                updatedAt = now
            )
        )
    }

    suspend fun deleteRepairOrder(id: Long) {
        repairOrderDao.softDeleteById(id)
    }

    suspend fun convertAppointmentToRepairOrder(
        appointment: AppointmentEntity,
        bayNumber: String = "رافعة 1",
        technicianName: String = "الفني المناوب"
    ): Long {
        val now = System.currentTimeMillis()
        val initialTasks = listOf(
            RepairTaskItem(
                id = UUID.randomUUID().toString(),
                title = appointment.serviceType,
                cost = appointment.estimatedCost,
                isDone = false
            )
        )
        val order = RepairOrderEntity(
            orderCode = generateOrderCode(now),
            appointmentUuid = appointment.syncUuid,
            customerName = appointment.customerName,
            customerPhone = appointment.customerPhone,
            vehicleMakeModel = appointment.vehicleMakeModel,
            plateNumber = appointment.plateNumber,
            bayNumber = bayNumber,
            technicianName = technicianName,
            stage = RepairStage.INTAKE,
            priority = RepairPriority.NORMAL,
            issueSummary = appointment.serviceType + if (appointment.notes.isNotBlank()) " — ${appointment.notes}" else "",
            mechanicNotes = appointment.notes,
            partsJson = TaskItemsCodec.encode(initialTasks),
            laborCost = 0.0,
            startedAt = now,
            stageUpdatedAt = now,
            updatedAt = now
        )
        val orderId = repairOrderDao.insertOrReplace(order)
        appointmentDao.update(
            appointment.copy(
                status = AppointmentStatus.IN_SERVICE,
                updatedAt = now
            )
        )
        return orderId
    }

    suspend fun getAllAppointmentsForSync(): List<AppointmentEntity> =
        appointmentDao.getAllIncludingDeleted()

    suspend fun getAllRepairOrdersForSync(): List<RepairOrderEntity> =
        repairOrderDao.getAllIncludingDeleted()

    suspend fun upsertAppointmentBySyncUuid(incoming: AppointmentEntity) {
        val existing = appointmentDao.getBySyncUuid(incoming.syncUuid)
        val merged = if (existing != null) {
            incoming.copy(id = existing.id)
        } else {
            incoming.copy(id = 0)
        }
        appointmentDao.insertOrReplace(merged)
    }

    suspend fun upsertRepairOrderBySyncUuid(incoming: RepairOrderEntity) {
        val existing = repairOrderDao.getBySyncUuid(incoming.syncUuid)
        val merged = if (existing != null) {
            incoming.copy(id = existing.id)
        } else {
            incoming.copy(id = 0)
        }
        repairOrderDao.insertOrReplace(merged)
    }

    suspend fun replaceAllFromSync(
        appointments: List<AppointmentEntity>,
        repairOrders: List<RepairOrderEntity>
    ) {
        val cleanAppointments = appointments.map { it.copy(id = 0) }
        val cleanOrders = repairOrders.map { it.copy(id = 0) }
        repairOrderDao.replaceAllData(cleanAppointments, cleanOrders, appointmentDao)
    }

    suspend fun logSyncEvent(
        direction: SyncDirection,
        channel: String,
        peerDeviceName: String,
        recordsCount: Int,
        detailsSummary: String
    ) {
        syncLogDao.insert(
            SyncLogEntity(
                direction = direction,
                channel = channel,
                peerDeviceName = peerDeviceName,
                recordsCount = recordsCount,
                detailsSummary = detailsSummary,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearSyncLogs() {
        syncLogDao.clearAll()
    }

    suspend fun insertDemoWorkshopData() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)

        val appt1Time = cal.timeInMillis + 60 * 60 * 1000L
        val appt2Time = cal.timeInMillis + 3 * 60 * 60 * 1000L
        val appt3Time = cal.timeInMillis + 26 * 60 * 60 * 1000L

        val demoAppointments = listOf(
            AppointmentEntity(
                customerName = "خالد العتيبي",
                customerPhone = "0504128890",
                vehicleMakeModel = "تويوتا كامري 2022",
                plateNumber = "ح ن د 4821",
                serviceType = "صيانة دورية 60,000 كم",
                scheduledAtMillis = appt1Time,
                status = AppointmentStatus.CONFIRMED,
                notes = "فحص فرامل أمامية وتغيير زيت القير",
                estimatedCost = 650.0,
                createdAt = now - 7200_000L,
                updatedAt = now - 3600_000L
            ),
            AppointmentEntity(
                customerName = "فهد الدوسري",
                customerPhone = "0558392014",
                vehicleMakeModel = "هيونداي سوناتا 2021",
                plateNumber = "ب س ر 1930",
                serviceType = "فحص كمبيوتر وحساسات المحرك",
                scheduledAtMillis = appt2Time,
                status = AppointmentStatus.ARRIVED,
                notes = "إضاءة لمبة المكينة عند السرعات العالية",
                estimatedCost = 250.0,
                createdAt = now - 5400_000L,
                updatedAt = now - 900_000L
            ),
            AppointmentEntity(
                customerName = "سلطان القحطاني",
                customerPhone = "0542291105",
                vehicleMakeModel = "فورد إكسبلورر 2020",
                plateNumber = "ك م ط 7742",
                serviceType = "صيانة نظام التكييف وتعبئة فريون",
                scheduledAtMillis = appt3Time,
                status = AppointmentStatus.CONFIRMED,
                notes = "ضعف التبريد أثناء الوقوف",
                estimatedCost = 420.0,
                createdAt = now - 3600_000L,
                updatedAt = now - 1800_000L
            )
        )

        val demoOrders = listOf(
            RepairOrderEntity(
                orderCode = "WO-4081",
                customerName = "عبدالله الحربي",
                customerPhone = "0567743312",
                vehicleMakeModel = "لكزس ES350 2021",
                plateNumber = "أ م ن 5510",
                bayNumber = "رافعة 2",
                technicianName = "م. طارق",
                stage = RepairStage.IN_PROGRESS,
                priority = RepairPriority.URGENT,
                issueSummary = "تبديل طقم فرامل أمامي وخرط هوبات",
                mechanicNotes = "تم فك الكليبر الأمامي وجاري تركيب الفحمات الأصلية",
                partsJson = TaskItemsCodec.encode(
                    listOf(
                        RepairTaskItem("t1", "طقم فحمات أمامية أصلي", 480.0, true),
                        RepairTaskItem("t2", "خرط هوبات أمامية", 160.0, false),
                        RepairTaskItem("t3", "زيت فرامل DOT4", 55.0, false)
                    )
                ),
                laborCost = 220.0,
                startedAt = now - 95 * 60 * 1000L,
                stageUpdatedAt = now - 28 * 60 * 1000L,
                estimatedCompletionAt = now + 90 * 60 * 1000L,
                updatedAt = now - 28 * 60 * 1000L
            ),
            RepairOrderEntity(
                orderCode = "WO-4082",
                customerName = "ماجد الشمري",
                customerPhone = "0539012287",
                vehicleMakeModel = "نيسان باترول 2019",
                plateNumber = "ر ق ي 3028",
                bayNumber = "رافعة 4",
                technicianName = "م. سعيد",
                stage = RepairStage.WAITING_PARTS,
                priority = RepairPriority.NORMAL,
                issueSummary = "تهريب ماء رديتر وتبديل طرمبة ماء",
                mechanicNotes = "بانتظار وصول طرمبة الماء الأصلية من المستودع",
                partsJson = TaskItemsCodec.encode(
                    listOf(
                        RepairTaskItem("t4", "طرمبة ماء أصلية", 540.0, false),
                        RepairTaskItem("t5", "سائل تبريد أصلي", 95.0, true)
                    )
                ),
                laborCost = 300.0,
                startedAt = now - 4 * 3600 * 1000L,
                stageUpdatedAt = now - 75 * 60 * 1000L,
                estimatedCompletionAt = now + 4 * 3600 * 1000L,
                updatedAt = now - 75 * 60 * 1000L
            ),
            RepairOrderEntity(
                orderCode = "WO-4083",
                customerName = "ياسر الغامدي",
                customerPhone = "0508823419",
                vehicleMakeModel = "هوندا أكورد 2023",
                plateNumber = "و هـ ل 9184",
                bayNumber = "مسار الفحص",
                technicianName = "م. طارق",
                stage = RepairStage.READY,
                priority = RepairPriority.NORMAL,
                issueSummary = "تغيير زيت محرك 10,000 كم وفحص الإطارات",
                mechanicNotes = "اكتملت الصيانة والتجربة، السيارة جاهزة للتسليم",
                partsJson = TaskItemsCodec.encode(
                    listOf(
                        RepairTaskItem("t6", "زيت محرك تخليقي 0W-20", 210.0, true),
                        RepairTaskItem("t7", "فلتر زيت أصلي", 45.0, true),
                        RepairTaskItem("t8", "وزن أذرعة وميزان", 120.0, true)
                    )
                ),
                laborCost = 80.0,
                startedAt = now - 3 * 3600 * 1000L,
                stageUpdatedAt = now - 12 * 60 * 1000L,
                estimatedCompletionAt = now,
                updatedAt = now - 12 * 60 * 1000L
            )
        )

        appointmentDao.insertAll(demoAppointments)
        repairOrderDao.insertAll(demoOrders)
    }

    private fun generateOrderCode(now: Long): String {
        val suffix = ((now / 1000L) % 9000L + 1000L).toInt()
        return "WO-$suffix"
    }
}
