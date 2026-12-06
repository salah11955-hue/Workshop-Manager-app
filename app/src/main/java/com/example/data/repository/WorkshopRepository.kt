package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.AppointmentEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.DamageMarkersCodec
import com.example.data.local.DtcCodesCodec
import com.example.data.local.DviItemsCodec
import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryPartEntity
import com.example.data.local.PackageItemsCodec
import com.example.data.local.PaymentRecordsCodec
import com.example.data.local.PhotoItemsCodec
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ServicePackageEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.TaskItemsCodec
import com.example.data.local.TechnicianEntity
import com.example.data.local.VehicleEntity
import com.example.data.local.WorkTimerSessionsCodec
import com.example.model.AppointmentStatus
import com.example.model.DistanceUnit
import com.example.model.DtcCodeItem
import com.example.model.DviCheckItem
import com.example.model.ExpenseCategory
import com.example.model.InspectionPhotoItem
import com.example.model.InvoiceCalculator
import com.example.model.OdometerConverter
import com.example.model.OrderType
import com.example.model.PaymentMethod
import com.example.model.PaymentRecord
import com.example.model.PaymentStatus
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
import com.example.model.ServicePackageItemDto
import com.example.model.SyncDirection
import com.example.model.VehicleDamageMarker
import com.example.model.WorkTimerSession
import com.example.model.WorkshopOrderCodeGenerator
import com.example.util.VinDecoder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar
import java.util.UUID

class WorkshopRepository(private val database: AppDatabase) {
    private val appointmentDao = database.appointmentDao()
    private val repairOrderDao = database.repairOrderDao()
    private val customerDao = database.customerDao()
    private val vehicleDao = database.vehicleDao()
    private val inventoryPartDao = database.inventoryPartDao()
    private val servicePackageDao = database.servicePackageDao()
    private val technicianDao = database.technicianDao()
    private val expenseDao = database.expenseDao()
    private val staffMemberDao = database.staffMemberDao()
    private val syncLogDao = database.syncLogDao()
    private val orderCodeMutex = Mutex()

    val activeAppointments: Flow<List<AppointmentEntity>> = appointmentDao.observeActiveAppointments()
    val activeRepairOrders: Flow<List<RepairOrderEntity>> = repairOrderDao.observeActiveRepairOrders()
    val activeCustomers: Flow<List<CustomerEntity>> = customerDao.observeActiveCustomers()
    val activeVehicles: Flow<List<VehicleEntity>> = vehicleDao.observeActiveVehicles()
    val activeInventoryParts: Flow<List<InventoryPartEntity>> = inventoryPartDao.observeActiveParts()
    val activeServicePackages: Flow<List<ServicePackageEntity>> = servicePackageDao.observeActivePackages()
    val activeTechnicians: Flow<List<TechnicianEntity>> = technicianDao.observeActiveTechnicians()
    val activeExpenses: Flow<List<ExpenseEntity>> = expenseDao.observeActiveExpenses()
    val activeStaffMembers: Flow<List<StaffMemberEntity>> = staffMemberDao.observeActiveStaff()
    val recentSyncLogs: Flow<List<SyncLogEntity>> = syncLogDao.observeRecentLogs()

    suspend fun saveAppointment(appointment: AppointmentEntity): Long {
        val now = System.currentTimeMillis()
        val toSave = appointment.copy(
            updatedAt = now,
            createdAt = if (appointment.id == 0L) now else appointment.createdAt
        )
        val id = appointmentDao.insertOrReplace(toSave)
        ensureCustomerAndVehicleRecords(
            customerName = toSave.customerName,
            customerPhone = toSave.customerPhone,
            vehicleMakeModel = toSave.vehicleMakeModel,
            plateNumber = toSave.plateNumber,
            vinNumber = "",
            mileageKm = 0
        )
        return id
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
        val prefix = if (order.orderType == OrderType.ESTIMATE) "EST" else "WO"
        val tasks = TaskItemsCodec.decode(order.partsJson)
        val payments = PaymentRecordsCodec.decode(order.paymentsJson)
        val effectivePaid = InvoiceCalculator.resolvePaidAmount(payments, order.paidAmount)
        val totals = InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = order.laborCost,
            discountAmount = order.discountAmount,
            taxRatePercent = order.taxRatePercent,
            paidAmount = effectivePaid
        )
        val id = orderCodeMutex.withLock {
            val code = order.orderCode.ifBlank {
                WorkshopOrderCodeGenerator.nextCode(repairOrderDao.getAllOrderCodes(), prefix)
            }
            val toSave = order.copy(
                orderCode = code,
                paidAmount = totals.paidAmount,
                paymentStatus = totals.computedPaymentStatus,
                partsCostTotal = totals.partsCostBasis,
                updatedAt = now,
                startedAt = if (order.id == 0L) now else order.startedAt,
                stageUpdatedAt = if (order.id == 0L) now else order.stageUpdatedAt
            )
            repairOrderDao.insertOrReplace(toSave)
        }
        ensureCustomerAndVehicleRecords(
            customerName = order.customerName,
            customerPhone = order.customerPhone,
            vehicleMakeModel = order.vehicleMakeModel,
            plateNumber = order.plateNumber,
            vinNumber = order.vinNumber,
            mileageKm = order.mileageKm
        )
        return id
    }

    suspend fun mergeIntoOpenRepairOrder(
        existingOrder: RepairOrderEntity,
        newDraftOrder: RepairOrderEntity
    ): Long {
        val now = System.currentTimeMillis()
        val existingTasks = TaskItemsCodec.decode(existingOrder.partsJson)
        val draftTasks = TaskItemsCodec.decode(newDraftOrder.partsJson)
        val newIssueText = newDraftOrder.issueSummary.trim()
        val addedIssueTask = if (newIssueText.isNotBlank()) {
            listOf(
                RepairTaskItem(
                    id = UUID.randomUUID().toString(),
                    title = "إضافة: $newIssueText",
                    cost = 0.0,
                    isDone = false
                )
            )
        } else {
            emptyList()
        }
        val combinedTasks = existingTasks + addedIssueTask + draftTasks
        val combinedLabor = (existingOrder.laborCost + newDraftOrder.laborCost.coerceAtLeast(0.0)).coerceAtLeast(0.0)
        val totals = InvoiceCalculator.calculate(
            tasks = combinedTasks,
            laborCost = combinedLabor,
            discountAmount = existingOrder.discountAmount,
            taxRatePercent = existingOrder.taxRatePercent,
            paidAmount = existingOrder.paidAmount
        )

        val mergedIssue = listOf(existingOrder.issueSummary.trim(), newIssueText)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" + ")

        val mergedNotes = listOf(existingOrder.mechanicNotes.trim(), newDraftOrder.mechanicNotes.trim())
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")

        val existingPhotos = PhotoItemsCodec.decode(existingOrder.photosJson)
        val draftPhotos = PhotoItemsCodec.decode(newDraftOrder.photosJson)
        val mergedPhotosJson = PhotoItemsCodec.encode(existingPhotos + draftPhotos)

        val updated = existingOrder.copy(
            issueSummary = mergedIssue,
            mechanicNotes = mergedNotes,
            partsJson = TaskItemsCodec.encode(combinedTasks),
            photosJson = mergedPhotosJson,
            laborCost = combinedLabor,
            paymentStatus = totals.computedPaymentStatus,
            partsCostTotal = totals.partsCostBasis,
            vinNumber = existingOrder.vinNumber.ifBlank { newDraftOrder.vinNumber.trim().uppercase() },
            mileageKm = maxOf(existingOrder.mileageKm, newDraftOrder.mileageKm),
            nextServiceKm = maxOf(existingOrder.nextServiceKm, newDraftOrder.nextServiceKm),
            priority = if (newDraftOrder.priority == RepairPriority.URGENT) RepairPriority.URGENT else existingOrder.priority,
            technicianName = existingOrder.technicianName.ifBlank { newDraftOrder.technicianName },
            updatedAt = now
        )
        val id = repairOrderDao.insertOrReplace(updated)
        ensureCustomerAndVehicleRecords(
            customerName = updated.customerName,
            customerPhone = updated.customerPhone,
            vehicleMakeModel = updated.vehicleMakeModel,
            plateNumber = updated.plateNumber,
            vinNumber = updated.vinNumber,
            mileageKm = updated.mileageKm
        )
        return id
    }

    suspend fun convertEstimateToRepairOrder(order: RepairOrderEntity) {
        val now = System.currentTimeMillis()
        if (order.orderType == OrderType.ESTIMATE) {
            TaskItemsCodec.decode(order.partsJson).forEach { task ->
                val partUuid = task.inventoryPartUuid
                if (!partUuid.isNullOrBlank()) {
                    inventoryPartDao.adjustStock(partUuid, -task.quantity.coerceAtLeast(1), now)
                }
            }
        }
        orderCodeMutex.withLock {
            val newCode = if (order.orderCode.startsWith("WO-")) {
                order.orderCode
            } else {
                WorkshopOrderCodeGenerator.nextCode(repairOrderDao.getAllOrderCodes(), "WO")
            }
            repairOrderDao.update(
                order.copy(
                    orderType = OrderType.REPAIR_ORDER,
                    orderCode = newCode,
                    stageUpdatedAt = now,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun updateRepairStage(
        order: RepairOrderEntity,
        newStage: RepairStage,
        technicianName: String? = null,
        bayNumber: String? = null
    ) {
        val now = System.currentTimeMillis()
        val resolvedTech = technicianName?.trim()?.takeIf { it.isNotBlank() } ?: order.technicianName
        val resolvedBay = bayNumber?.trim()?.takeIf { it.isNotBlank() } ?: order.bayNumber
        // If moving to DELIVERED and timer is running, stop, accumulate elapsed time, and log session
        val runningSince = order.activeTimerStartedAt
        val existingSessions = WorkTimerSessionsCodec.decode(order.timerLogsJson)
        val (accumulated, nextSessions, nextTimer, nextTimerOwner) = if (newStage == RepairStage.DELIVERED && runningSince != null) {
            val delta = (now - runningSince).coerceAtLeast(0L)
            val owner = order.activeTimerStaffName.ifBlank { resolvedTech.ifBlank { "الفني المناوب" } }
            val session = WorkTimerSession(
                id = UUID.randomUUID().toString(),
                technicianName = owner,
                startedAt = runningSince,
                endedAt = now,
                durationMillis = delta
            )
            TimerCloseResult(
                trackedMillis = order.trackedWorkMillis + delta,
                sessionsJson = WorkTimerSessionsCodec.encode(existingSessions + session),
                activeStartedAt = null,
                activeOwner = ""
            )
        } else {
            TimerCloseResult(
                trackedMillis = order.trackedWorkMillis,
                sessionsJson = order.timerLogsJson,
                activeStartedAt = order.activeTimerStartedAt,
                activeOwner = order.activeTimerStaffName
            )
        }

        repairOrderDao.update(
            order.copy(
                stage = newStage,
                technicianName = resolvedTech,
                bayNumber = resolvedBay,
                activeTimerStartedAt = nextTimer,
                activeTimerStaffName = nextTimerOwner,
                trackedWorkMillis = accumulated,
                timerLogsJson = nextSessions,
                stageUpdatedAt = now,
                updatedAt = now
            )
        )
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

    private data class TimerCloseResult(
        val trackedMillis: Long,
        val sessionsJson: String,
        val activeStartedAt: Long?,
        val activeOwner: String
    )

    suspend fun updateOrderTechnicianAndBay(
        order: RepairOrderEntity,
        technicianName: String,
        bayNumber: String = order.bayNumber
    ) {
        val now = System.currentTimeMillis()
        val cleanTech = technicianName.trim()
        val cleanBay = bayNumber.trim().ifBlank { order.bayNumber }
        repairOrderDao.update(
            order.copy(
                technicianName = cleanTech,
                bayNumber = cleanBay,
                updatedAt = now
            )
        )
    }

    suspend fun toggleWorkTimer(
        order: RepairOrderEntity,
        technicianName: String = ""
    ) {
        val now = System.currentTimeMillis()
        val started = order.activeTimerStartedAt
        val updated = if (started == null) {
            val owner = technicianName.trim()
                .ifBlank { order.technicianName.trim() }
                .ifBlank { "الفني المناوب" }
            order.copy(
                activeTimerStartedAt = now,
                activeTimerStaffName = owner,
                updatedAt = now
            )
        } else {
            val delta = (now - started).coerceAtLeast(0L)
            val owner = order.activeTimerStaffName.trim()
                .ifBlank { technicianName.trim() }
                .ifBlank { order.technicianName.trim() }
                .ifBlank { "الفني المناوب" }
            val currentSessions = WorkTimerSessionsCodec.decode(order.timerLogsJson)
            val newSession = WorkTimerSession(
                id = UUID.randomUUID().toString(),
                technicianName = owner,
                startedAt = started,
                endedAt = now,
                durationMillis = delta
            )
            order.copy(
                activeTimerStartedAt = null,
                activeTimerStaffName = "",
                trackedWorkMillis = order.trackedWorkMillis + delta,
                timerLogsJson = WorkTimerSessionsCodec.encode(currentSessions + newSession),
                updatedAt = now
            )
        }
        repairOrderDao.update(updated)
    }

    suspend fun addOrderPayment(
        order: RepairOrderEntity,
        amount: Double,
        method: PaymentMethod = PaymentMethod.CASH,
        note: String = "",
        recordedBy: String = ""
    ) {
        val cleanAmount = amount.coerceAtLeast(0.0)
        if (cleanAmount <= 0.0) return
        val now = System.currentTimeMillis()
        val existingPayments = PaymentRecordsCodec.decode(order.paymentsJson).toMutableList()
        if (existingPayments.isEmpty() && order.paidAmount > 0.01) {
            existingPayments += PaymentRecord(
                id = UUID.randomUUID().toString(),
                amount = order.paidAmount,
                method = PaymentMethod.CASH,
                note = "دفعة سابقة مسجلة",
                recordedAt = order.updatedAt,
                recordedBy = order.technicianName.ifBlank { recordedBy }
            )
        }
        existingPayments += PaymentRecord(
            id = UUID.randomUUID().toString(),
            amount = cleanAmount,
            method = method,
            note = note.trim(),
            recordedAt = now,
            recordedBy = recordedBy.trim()
        )
        val totalPaid = existingPayments.sumOf { it.amount.coerceAtLeast(0.0) }
        val tasks = TaskItemsCodec.decode(order.partsJson)
        val totals = InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = order.laborCost,
            discountAmount = order.discountAmount,
            taxRatePercent = order.taxRatePercent,
            paidAmount = totalPaid
        )
        repairOrderDao.update(
            order.copy(
                paymentsJson = PaymentRecordsCodec.encode(existingPayments),
                paidAmount = totals.paidAmount,
                paymentStatus = totals.computedPaymentStatus,
                updatedAt = now
            )
        )
    }

    suspend fun removeOrderPayment(order: RepairOrderEntity, paymentId: String) {
        val now = System.currentTimeMillis()
        val updatedPayments = PaymentRecordsCodec.decode(order.paymentsJson)
            .filterNot { it.id == paymentId }
        val totalPaid = updatedPayments.sumOf { it.amount.coerceAtLeast(0.0) }
        val tasks = TaskItemsCodec.decode(order.partsJson)
        val totals = InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = order.laborCost,
            discountAmount = order.discountAmount,
            taxRatePercent = order.taxRatePercent,
            paidAmount = totalPaid
        )
        repairOrderDao.update(
            order.copy(
                paymentsJson = PaymentRecordsCodec.encode(updatedPayments),
                paidAmount = totals.paidAmount,
                paymentStatus = totals.computedPaymentStatus,
                updatedAt = now
            )
        )
    }

    suspend fun convertOrderOdometerUnit(
        order: RepairOrderEntity,
        currentMileage: Int,
        currentNextService: Int,
        targetUnit: DistanceUnit
    ): Pair<Int, Int> {
        val convertedMileage = OdometerConverter.convert(
            value = currentMileage,
            from = order.odometerUnit,
            to = targetUnit
        )
        val convertedNextService = OdometerConverter.convert(
            value = currentNextService,
            from = order.odometerUnit,
            to = targetUnit
        )
        if (order.id != 0L && (order.odometerUnit != targetUnit || order.mileageKm != convertedMileage || order.nextServiceKm != convertedNextService)) {
            repairOrderDao.update(
                order.copy(
                    mileageKm = convertedMileage,
                    nextServiceKm = convertedNextService,
                    odometerUnit = targetUnit,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        return convertedMileage to convertedNextService
    }

    suspend fun updateRepairTasksAndBilling(
        order: RepairOrderEntity,
        tasks: List<RepairTaskItem>,
        laborCost: Double = order.laborCost,
        discountAmount: Double = order.discountAmount,
        taxRatePercent: Double = order.taxRatePercent,
        paidAmount: Double = order.paidAmount,
        mechanicNotes: String = order.mechanicNotes,
        vinNumber: String = order.vinNumber,
        mileageKm: Int = order.mileageKm,
        nextServiceKm: Int = order.nextServiceKm,
        warrantyDays: Int = order.warrantyDays,
        odometerUnit: DistanceUnit = order.odometerUnit,
        technicianName: String = order.technicianName
    ) {
        val now = System.currentTimeMillis()
        val existingPayments = PaymentRecordsCodec.decode(order.paymentsJson)
        val resolvedPaid = if (existingPayments.isNotEmpty()) {
            InvoiceCalculator.resolvePaidAmount(existingPayments, paidAmount)
        } else {
            paidAmount
        }
        val totals = InvoiceCalculator.calculate(
            tasks = tasks,
            laborCost = laborCost,
            discountAmount = discountAmount,
            taxRatePercent = taxRatePercent,
            paidAmount = resolvedPaid
        )
        repairOrderDao.update(
            order.copy(
                partsJson = TaskItemsCodec.encode(tasks),
                laborCost = laborCost.coerceAtLeast(0.0),
                discountAmount = totals.discountAmount,
                taxRatePercent = totals.taxRatePercent,
                paidAmount = totals.paidAmount,
                paymentStatus = totals.computedPaymentStatus,
                partsCostTotal = totals.partsCostBasis,
                mechanicNotes = mechanicNotes,
                vinNumber = vinNumber.trim(),
                mileageKm = mileageKm.coerceAtLeast(0),
                nextServiceKm = nextServiceKm.coerceAtLeast(0),
                warrantyDays = warrantyDays.coerceAtLeast(0),
                odometerUnit = odometerUnit,
                technicianName = technicianName.trim(),
                updatedAt = now
            )
        )
        ensureCustomerAndVehicleRecords(
            customerName = order.customerName,
            customerPhone = order.customerPhone,
            vehicleMakeModel = order.vehicleMakeModel,
            plateNumber = order.plateNumber,
            vinNumber = vinNumber.trim(),
            mileageKm = mileageKm
        )
    }

    suspend fun addInventoryPartTaskToOrder(
        order: RepairOrderEntity,
        part: InventoryPartEntity,
        quantity: Int = 1
    ) {
        val qty = quantity.coerceAtLeast(1)
        val current = TaskItemsCodec.decode(order.partsJson)
        val newTask = RepairTaskItem(
            id = UUID.randomUUID().toString(),
            title = if (part.partNumber.isNotBlank()) "${part.name} (${part.partNumber})" else part.name,
            cost = part.sellingPrice,
            isDone = false,
            inventoryPartUuid = part.syncUuid,
            quantity = qty,
            unitCostBasis = part.costPrice
        )
        if (order.orderType == OrderType.REPAIR_ORDER) {
            inventoryPartDao.adjustStock(part.syncUuid, -qty)
        }
        updateRepairTasksAndBilling(order, current + newTask)
    }

    suspend fun removeTaskItemAndRestoreStock(order: RepairOrderEntity, taskId: String) {
        val current = TaskItemsCodec.decode(order.partsJson)
        val target = current.find { it.id == taskId }
        if (target != null && target.inventoryPartUuid != null && order.orderType == OrderType.REPAIR_ORDER) {
            inventoryPartDao.adjustStock(target.inventoryPartUuid, target.quantity.coerceAtLeast(1))
        }
        val updated = current.filterNot { it.id == taskId }
        updateRepairTasksAndBilling(order, updated)
    }

    suspend fun applyServicePackageToOrder(order: RepairOrderEntity, pkg: ServicePackageEntity) {
        val current = TaskItemsCodec.decode(order.partsJson)
        val templateItems = PackageItemsCodec.decode(pkg.itemsJson)
        val addedTasks = templateItems.map { item ->
            RepairTaskItem(
                id = UUID.randomUUID().toString(),
                title = item.title,
                cost = item.cost,
                isDone = false,
                quantity = item.quantity.coerceAtLeast(1),
                unitCostBasis = item.unitCostBasis
            )
        }
        val newLabor = if (order.laborCost <= 0.0) pkg.defaultLaborCost else order.laborCost + pkg.defaultLaborCost
        updateRepairTasksAndBilling(
            order = order,
            tasks = current + addedTasks,
            laborCost = newLabor
        )
    }

    suspend fun updateRepairDviAndDamage(
        order: RepairOrderEntity,
        dviItems: List<DviCheckItem>,
        damageMarkers: List<VehicleDamageMarker>,
        dtcCodes: List<DtcCodeItem> = DtcCodesCodec.decode(order.dtcCodesJson),
        inspectionNotes: String = order.inspectionNotes
    ) {
        repairOrderDao.update(
            order.copy(
                dviJson = DviItemsCodec.encode(dviItems),
                damageMarkersJson = DamageMarkersCodec.encode(damageMarkers),
                dtcCodesJson = DtcCodesCodec.encode(dtcCodes),
                inspectionNotes = inspectionNotes.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateRepairPhotos(order: RepairOrderEntity, photos: List<InspectionPhotoItem>) {
        repairOrderDao.update(
            order.copy(
                photosJson = PhotoItemsCodec.encode(photos),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteRepairOrder(id: Long) {
        val existing = repairOrderDao.getById(id)
        val now = System.currentTimeMillis()
        if (existing != null && existing.orderType == OrderType.REPAIR_ORDER && !existing.isDeleted) {
            TaskItemsCodec.decode(existing.partsJson).forEach { task ->
                val partUuid = task.inventoryPartUuid
                if (!partUuid.isNullOrBlank()) {
                    inventoryPartDao.adjustStock(partUuid, task.quantity.coerceAtLeast(1), now)
                }
            }
        }
        repairOrderDao.softDeleteById(id, now)
    }

    suspend fun convertAppointmentToRepairOrder(
        appointment: AppointmentEntity,
        bayNumber: String = "رافعة 1",
        technicianName: String = "الفني المناوب",
        defaultTaxPercent: Double = 15.0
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
        val totals = InvoiceCalculator.calculate(
            tasks = initialTasks,
            laborCost = 0.0,
            discountAmount = 0.0,
            taxRatePercent = defaultTaxPercent,
            paidAmount = 0.0
        )
        val orderId = orderCodeMutex.withLock {
            val order = RepairOrderEntity(
                orderCode = WorkshopOrderCodeGenerator.nextCode(repairOrderDao.getAllOrderCodes(), "WO"),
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
                taxRatePercent = defaultTaxPercent,
                paymentStatus = totals.computedPaymentStatus,
                startedAt = now,
                stageUpdatedAt = now,
                updatedAt = now
            )
            repairOrderDao.insertOrReplace(order)
        }
        appointmentDao.update(
            appointment.copy(
                status = AppointmentStatus.IN_SERVICE,
                updatedAt = now
            )
        )
        return orderId
    }

    // CRM Operations
    suspend fun saveCustomer(customer: CustomerEntity): Long {
        val now = System.currentTimeMillis()
        return customerDao.insertOrReplace(
            customer.copy(
                createdAt = if (customer.id == 0L) now else customer.createdAt,
                updatedAt = now
            )
        )
    }

    suspend fun deleteCustomer(id: Long) = customerDao.softDeleteById(id)

    suspend fun saveVehicle(vehicle: VehicleEntity): Long {
        val now = System.currentTimeMillis()
        return vehicleDao.insertOrReplace(
            vehicle.copy(
                vinNumber = vehicle.vinNumber.trim().uppercase(),
                createdAt = if (vehicle.id == 0L) now else vehicle.createdAt,
                updatedAt = now
            )
        )
    }

    suspend fun deleteVehicle(id: Long) = vehicleDao.softDeleteById(id)

    private suspend fun ensureCustomerAndVehicleRecords(
        customerName: String,
        customerPhone: String,
        vehicleMakeModel: String,
        plateNumber: String,
        vinNumber: String,
        mileageKm: Int
    ) {
        val cleanName = customerName.trim()
        val cleanPhone = customerPhone.trim()
        if (cleanName.isBlank()) return
        val now = System.currentTimeMillis()

        val existingCustomer = when {
            cleanPhone.isNotBlank() -> customerDao.findByPhone(cleanPhone)
            else -> customerDao.findByName(cleanName)
        }
        val customerSyncUuid = if (existingCustomer != null) {
            existingCustomer.syncUuid
        } else {
            val uuid = UUID.randomUUID().toString()
            customerDao.insertOrReplace(
                CustomerEntity(
                    syncUuid = uuid,
                    name = cleanName,
                    phone = cleanPhone,
                    createdAt = now,
                    updatedAt = now
                )
            )
            uuid
        }

        val cleanMake = vehicleMakeModel.trim()
        val cleanPlate = plateNumber.trim()
        val normPlate = cleanPlate.replace("\\s+".toRegex(), "").uppercase()
        val cleanVin = vinNumber.trim().uppercase()
        if (cleanMake.isBlank() && normPlate.isBlank() && cleanVin.isBlank()) return

        val existingVehicle = when {
            cleanVin.isNotBlank() -> vehicleDao.findByVin(cleanVin)
            normPlate.isNotBlank() -> vehicleDao.findByNormalizedPlate(normPlate)
            else -> null
        }
        if (existingVehicle != null) {
            val updatedMileage = maxOf(existingVehicle.lastMileageKm, mileageKm)
            val updatedVin = existingVehicle.vinNumber.ifBlank { cleanVin }
            if (updatedMileage != existingVehicle.lastMileageKm || updatedVin != existingVehicle.vinNumber) {
                vehicleDao.insertOrReplace(
                    existingVehicle.copy(
                        customerSyncUuid = existingVehicle.customerSyncUuid.ifBlank { customerSyncUuid },
                        vinNumber = updatedVin,
                        lastMileageKm = updatedMileage,
                        updatedAt = now
                    )
                )
            }
        } else {
            val decoded = VinDecoder.decode(cleanVin)
            vehicleDao.insertOrReplace(
                VehicleEntity(
                    customerSyncUuid = customerSyncUuid,
                    makeModel = cleanMake.ifBlank { decoded?.summaryLabel ?: "مركبة" },
                    plateNumber = cleanPlate,
                    vinNumber = cleanVin,
                    modelYear = decoded?.modelYear ?: 0,
                    lastMileageKm = mileageKm.coerceAtLeast(0),
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    // Inventory & Packages
    suspend fun saveInventoryPart(part: InventoryPartEntity): Long {
        return inventoryPartDao.insertOrReplace(part.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun adjustInventoryStock(partSyncUuid: String, delta: Int) {
        inventoryPartDao.adjustStock(partSyncUuid, delta)
    }

    suspend fun deleteInventoryPart(id: Long) = inventoryPartDao.softDeleteById(id)

    suspend fun saveServicePackage(pkg: ServicePackageEntity): Long {
        return servicePackageDao.insertOrReplace(pkg.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteServicePackage(id: Long) = servicePackageDao.softDeleteById(id)

    // Technicians & Expenses
    suspend fun saveTechnician(tech: TechnicianEntity): Long {
        return technicianDao.insertOrReplace(tech.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteTechnician(id: Long) = technicianDao.softDeleteById(id)

    suspend fun saveExpense(expense: ExpenseEntity): Long {
        return expenseDao.insertOrReplace(expense.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteExpense(id: Long) = expenseDao.softDeleteById(id)

    // Staff Members & Granular Permissions
    suspend fun saveStaffMember(staff: StaffMemberEntity): Long {
        val now = System.currentTimeMillis()
        return staffMemberDao.insertOrReplace(
            staff.copy(
                fullName = staff.fullName.trim(),
                phone = staff.phone.trim(),
                password = staff.password.trim(),
                createdAt = if (staff.id == 0L) now else staff.createdAt,
                updatedAt = now
            )
        )
    }

    suspend fun setStaffSuspended(staffId: Long, suspended: Boolean) {
        staffMemberDao.setSuspended(staffId, suspended, System.currentTimeMillis())
    }

    suspend fun updateStaffPassword(staffId: Long, newPassword: String) {
        staffMemberDao.updatePassword(staffId, newPassword.trim(), System.currentTimeMillis())
    }

    suspend fun deleteStaffMember(staffId: Long) = staffMemberDao.softDeleteById(staffId)

    // Sync getters/upserts
    suspend fun getAllAppointmentsForSync(): List<AppointmentEntity> = appointmentDao.getAllIncludingDeleted()
    suspend fun getAllRepairOrdersForSync(): List<RepairOrderEntity> = repairOrderDao.getAllIncludingDeleted()
    suspend fun getAllCustomersForSync(): List<CustomerEntity> = customerDao.getAllIncludingDeleted()
    suspend fun getAllVehiclesForSync(): List<VehicleEntity> = vehicleDao.getAllIncludingDeleted()
    suspend fun getAllInventoryPartsForSync(): List<InventoryPartEntity> = inventoryPartDao.getAllIncludingDeleted()
    suspend fun getAllServicePackagesForSync(): List<ServicePackageEntity> = servicePackageDao.getAllIncludingDeleted()
    suspend fun getAllTechniciansForSync(): List<TechnicianEntity> = technicianDao.getAllIncludingDeleted()
    suspend fun getAllExpensesForSync(): List<ExpenseEntity> = expenseDao.getAllIncludingDeleted()
    suspend fun getAllStaffForSync(): List<StaffMemberEntity> = staffMemberDao.getAllIncludingDeleted()

    suspend fun upsertAppointmentBySyncUuid(incoming: AppointmentEntity) {
        val existing = appointmentDao.getBySyncUuid(incoming.syncUuid)
        appointmentDao.insertOrReplace(if (existing != null) incoming.copy(id = existing.id) else incoming.copy(id = 0))
    }

    suspend fun upsertRepairOrderBySyncUuid(incoming: RepairOrderEntity) {
        orderCodeMutex.withLock {
            val existing = repairOrderDao.getBySyncUuid(incoming.syncUuid)
            val resolvedCode = incoming.orderCode.ifBlank {
                existing?.orderCode?.ifBlank { null }
                    ?: WorkshopOrderCodeGenerator.nextCode(
                        repairOrderDao.getAllOrderCodes(),
                        if (incoming.orderType == OrderType.ESTIMATE) "EST" else "WO"
                    )
            }
            val merged = if (existing != null) {
                incoming.copy(
                    id = existing.id,
                    orderCode = resolvedCode,
                    photosJson = if (incoming.photosJson == "[]") existing.photosJson else incoming.photosJson
                )
            } else {
                incoming.copy(id = 0, orderCode = resolvedCode)
            }
            repairOrderDao.insertOrReplace(merged)
        }
    }

    suspend fun upsertCustomerBySyncUuid(incoming: CustomerEntity) {
        val existing = customerDao.getBySyncUuid(incoming.syncUuid)
        if (existing == null || incoming.updatedAt > existing.updatedAt) {
            customerDao.insertOrReplace(incoming.copy(id = existing?.id ?: 0L))
        }
    }

    suspend fun upsertVehicleBySyncUuid(incoming: VehicleEntity) {
        val existing = vehicleDao.getBySyncUuid(incoming.syncUuid)
        if (existing == null || incoming.updatedAt > existing.updatedAt) {
            vehicleDao.insertOrReplace(incoming.copy(id = existing?.id ?: 0L))
        }
    }

    suspend fun upsertInventoryPartBySyncUuid(incoming: InventoryPartEntity) {
        val existing = inventoryPartDao.getBySyncUuid(incoming.syncUuid)
        if (existing == null || incoming.updatedAt > existing.updatedAt) {
            inventoryPartDao.insertOrReplace(incoming.copy(id = existing?.id ?: 0L))
        }
    }

    suspend fun upsertServicePackageBySyncUuid(incoming: ServicePackageEntity) {
        val existing = servicePackageDao.getBySyncUuid(incoming.syncUuid)
        if (existing == null || incoming.updatedAt > existing.updatedAt) {
            servicePackageDao.insertOrReplace(incoming.copy(id = existing?.id ?: 0L))
        }
    }

    suspend fun upsertTechnicianBySyncUuid(incoming: TechnicianEntity) {
        val existing = technicianDao.getBySyncUuid(incoming.syncUuid)
        if (existing == null || incoming.updatedAt > existing.updatedAt) {
            technicianDao.insertOrReplace(incoming.copy(id = existing?.id ?: 0L))
        }
    }

    suspend fun upsertExpenseBySyncUuid(incoming: ExpenseEntity) {
        val existing = expenseDao.getBySyncUuid(incoming.syncUuid)
        if (existing == null || incoming.updatedAt > existing.updatedAt) {
            expenseDao.insertOrReplace(incoming.copy(id = existing?.id ?: 0L))
        }
    }

    suspend fun upsertStaffBySyncUuid(incoming: StaffMemberEntity) {
        val existing = staffMemberDao.getBySyncUuid(incoming.syncUuid)
        if (existing == null || incoming.updatedAt > existing.updatedAt) {
            staffMemberDao.insertOrReplace(incoming.copy(id = existing?.id ?: 0L))
        }
    }

    suspend fun replaceAllFromSync(
        appointments: List<AppointmentEntity>,
        repairOrders: List<RepairOrderEntity>,
        customers: List<CustomerEntity> = emptyList(),
        vehicles: List<VehicleEntity> = emptyList(),
        inventoryParts: List<InventoryPartEntity> = emptyList(),
        servicePackages: List<ServicePackageEntity> = emptyList(),
        technicians: List<TechnicianEntity> = emptyList(),
        expenses: List<ExpenseEntity> = emptyList(),
        staffMembers: List<StaffMemberEntity> = emptyList()
    ) {
        repairOrderDao.replaceAllData(
            appointments = appointments.map { it.copy(id = 0) },
            repairOrders = repairOrders.map { it.copy(id = 0) },
            customers = customers.map { it.copy(id = 0) },
            vehicles = vehicles.map { it.copy(id = 0) },
            inventoryParts = inventoryParts.map { it.copy(id = 0) },
            servicePackages = servicePackages.map { it.copy(id = 0) },
            technicians = technicians.map { it.copy(id = 0) },
            expenses = expenses.map { it.copy(id = 0) },
            staffMembers = staffMembers.map { it.copy(id = 0) },
            appointmentDao = appointmentDao,
            customerDao = customerDao,
            vehicleDao = vehicleDao,
            inventoryPartDao = inventoryPartDao,
            servicePackageDao = servicePackageDao,
            technicianDao = technicianDao,
            expenseDao = expenseDao,
            staffMemberDao = staffMemberDao
        )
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

    suspend fun seedHyundaiFordCatalogDefaults() {
        val now = System.currentTimeMillis()
        val defaultParts = listOf(
            InventoryPartEntity(
                partNumber = "FL-500S",
                name = "فلتر زيت محرك Motorcraft أصلي",
                brand = "Motorcraft (فورد)",
                category = "زيوت وفلاتر",
                quantityOnHand = 18,
                minStockLevel = 5,
                costPrice = 32.0,
                sellingPrice = 55.0,
                supplierName = "مؤسسة قطع فورد الخليج",
                updatedAt = now
            ),
            InventoryPartEntity(
                partNumber = "26300-35505",
                name = "فلتر زيت محرك Hyundai Mobis أصلي",
                brand = "Hyundai Mobis",
                category = "زيوت وفلاتر",
                quantityOnHand = 24,
                minStockLevel = 6,
                costPrice = 24.0,
                sellingPrice = 45.0,
                supplierName = "مستودع هونداي المركزي",
                updatedAt = now
            ),
            InventoryPartEntity(
                partNumber = "XO-5W30-QSP",
                name = "زيت تخليقي بالكامل 5W-30 (لتر)",
                brand = "Motorcraft / OEM",
                category = "زيوت وفلاتر",
                quantityOnHand = 40,
                minStockLevel = 12,
                costPrice = 26.0,
                sellingPrice = 42.0,
                supplierName = "شركة الزيوت الحديثة",
                updatedAt = now
            ),
            InventoryPartEntity(
                partNumber = "58101-L1A00",
                name = "طقم فحمات فرامل أمامية سوناتا / أوبتيما",
                brand = "Hyundai Mobis",
                category = "الفرامل",
                quantityOnHand = 4,
                minStockLevel = 3,
                costPrice = 240.0,
                sellingPrice = 380.0,
                supplierName = "مستودع هونداي المركزي",
                updatedAt = now
            ),
            InventoryPartEntity(
                partNumber = "BRF-1850",
                name = "طقم فحمات أمامية فورد إكسبلورر / توروس",
                brand = "Motorcraft (فورد)",
                category = "الفرامل",
                quantityOnHand = 2,
                minStockLevel = 3,
                costPrice = 290.0,
                sellingPrice = 460.0,
                supplierName = "مؤسسة قطع فورد الخليج",
                updatedAt = now
            )
        )
        val defaultPackages = listOf(
            ServicePackageEntity(
                title = "صيانة 10,000 كم (فورد Motorcraft)",
                description = "زيت تخليقي 5W-30 + فلتر زيت Motorcraft + فحص سوائل وفرامل",
                defaultLaborCost = 80.0,
                itemsJson = PackageItemsCodec.encode(
                    listOf(
                        ServicePackageItemDto("زيت تخليقي 5W-30 (6 لتر)", 250.0, 1, 156.0),
                        ServicePackageItemDto("فلتر زيت Motorcraft FL-500S", 55.0, 1, 32.0)
                    )
                ),
                updatedAt = now
            ),
            ServicePackageEntity(
                title = "صيانة 10,000 كم (هيونداي / كيا)",
                description = "زيت تخليقي + فلتر أصلي Mobis + فحص كمبيوتر سريع",
                defaultLaborCost = 70.0,
                itemsJson = PackageItemsCodec.encode(
                    listOf(
                        ServicePackageItemDto("زيت محرك تخليقي 5W-30 (5 لتر)", 210.0, 1, 130.0),
                        ServicePackageItemDto("فلتر زيت Hyundai Mobis أصلي", 45.0, 1, 24.0)
                    )
                ),
                updatedAt = now
            ),
            ServicePackageEntity(
                title = "فحص كمبيوتر شامل وتشخيص أعطال",
                description = "فحص أنظمة المحرك، القير، ABS، والإيرباج بجهاز الفحص المعتمد",
                defaultLaborCost = 150.0,
                itemsJson = PackageItemsCodec.encode(
                    listOf(
                        ServicePackageItemDto("تقرير فحص إلكتروني OBD", 50.0, 1, 0.0)
                    )
                ),
                updatedAt = now
            ),
            ServicePackageEntity(
                title = "صيانة نظام التكييف وتعبئة الفريون",
                description = "سحب وتفريغ الرطوبة + فحص التهريب + فريون أمريكي R134a أصلي",
                defaultLaborCost = 120.0,
                itemsJson = PackageItemsCodec.encode(
                    listOf(
                        ServicePackageItemDto("تعبئة فريون أصلي مع زيت كمبروسر", 220.0, 1, 95.0),
                        ServicePackageItemDto("فلتر مكيف كربوني", 85.0, 1, 45.0)
                    )
                ),
                updatedAt = now
            )
        )
        val defaultTechs = listOf(
            TechnicianEntity(name = "م. طارق المنصور", specialty = "ميكانيكا وتشخيص فورد", phone = "0501112233", hourlyCost = 45.0, updatedAt = now),
            TechnicianEntity(name = "م. سعيد الغامدي", specialty = "ميكانيكا وكهرباء هونداي", phone = "0552223344", hourlyCost = 40.0, updatedAt = now),
            TechnicianEntity(name = "م. فيصل الحربي", specialty = "تكييف وفحص كمبيوتر", phone = "0543334455", hourlyCost = 38.0, updatedAt = now)
        )
        val missingParts = defaultParts.filter { part ->
            part.partNumber.isBlank() || inventoryPartDao.findByPartNumber(part.partNumber) == null
        }
        val missingPackages = defaultPackages.filter { pkg ->
            servicePackageDao.findByTitle(pkg.title) == null
        }
        val missingTechs = defaultTechs.filter { tech ->
            technicianDao.findByName(tech.name) == null
        }
        if (missingParts.isNotEmpty()) inventoryPartDao.insertAll(missingParts)
        if (missingPackages.isNotEmpty()) servicePackageDao.insertAll(missingPackages)
        if (missingTechs.isNotEmpty()) technicianDao.insertAll(missingTechs)
    }

    suspend fun insertDemoWorkshopData() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)

        val appt1Time = cal.timeInMillis + 60 * 60 * 1000L
        val appt2Time = cal.timeInMillis + 3 * 60 * 60 * 1000L
        val appt3Time = cal.timeInMillis + 26 * 60 * 60 * 1000L

        val cust1Uuid = UUID.randomUUID().toString()
        val cust2Uuid = UUID.randomUUID().toString()
        val cust3Uuid = UUID.randomUUID().toString()
        val cust4Uuid = UUID.randomUUID().toString()

        customerDao.insertAll(
            listOf(
                CustomerEntity(syncUuid = cust1Uuid, name = "خالد العتيبي", phone = "0504128890", createdAt = now, updatedAt = now),
                CustomerEntity(syncUuid = cust2Uuid, name = "فهد الدوسري", phone = "0558392014", createdAt = now, updatedAt = now),
                CustomerEntity(syncUuid = cust3Uuid, name = "سلطان القحطاني", phone = "0542291105", createdAt = now, updatedAt = now),
                CustomerEntity(syncUuid = cust4Uuid, name = "عبدالله الحربي", phone = "0567743312", createdAt = now, updatedAt = now)
            )
        )

        vehicleDao.insertAll(
            listOf(
                VehicleEntity(customerSyncUuid = cust2Uuid, makeModel = "هيونداي سوناتا 2021", plateNumber = "ب س ر 1930", vinNumber = "KMHL14JA5MA102938", modelYear = 2021, lastMileageKm = 82400, createdAt = now, updatedAt = now),
                VehicleEntity(customerSyncUuid = cust3Uuid, makeModel = "فورد إكسبلورر 2020", plateNumber = "ك م ط 7742", vinNumber = "1FM5K8DH8LGA48210", modelYear = 2020, lastMileageKm = 94100, createdAt = now, updatedAt = now),
                VehicleEntity(customerSyncUuid = cust4Uuid, makeModel = "فورد توروس 2022", plateNumber = "أ م ن 5510", vinNumber = "3FA6P0HD1NR204911", modelYear = 2022, lastMileageKm = 61200, createdAt = now, updatedAt = now)
            )
        )

        seedHyundaiFordCatalogDefaults()

        expenseDao.insertAll(
            listOf(
                ExpenseEntity(title = "فاتورة مستودع قطع فورد", category = ExpenseCategory.PARTS_PURCHASE, amount = 1450.0, supplierOrNote = "مؤسسة قطع فورد الخليج", incurredAt = now - 2 * 86_400_000L, updatedAt = now),
                ExpenseEntity(title = "معدات فحص وضغط إطارات", category = ExpenseCategory.TOOLS_EQUIPMENT, amount = 380.0, supplierOrNote = "متجر العدد الصناعية", incurredAt = now - 86_400_000L, updatedAt = now)
            )
        )

        val demoAppointments = listOf(
            AppointmentEntity(
                customerName = "خالد العتيبي",
                customerPhone = "0504128890",
                vehicleMakeModel = "هيونداي أزيرا 2022",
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
                orderCode = "WO-1000",
                customerName = "عبدالله الحربي",
                customerPhone = "0567743312",
                vehicleMakeModel = "فورد توروس 2022",
                plateNumber = "أ م ن 5510",
                bayNumber = "رافعة 2",
                technicianName = "م. طارق المنصور",
                stage = RepairStage.IN_PROGRESS,
                priority = RepairPriority.URGENT,
                issueSummary = "تبديل طقم فرامل أمامي وخرط هوبات",
                mechanicNotes = "تم فك الكليبر الأمامي وجاري تركيب الفحمات الأصلية",
                partsJson = TaskItemsCodec.encode(
                    listOf(
                        RepairTaskItem("t1", "طقم فحمات أمامية Motorcraft", 460.0, true, quantity = 1, unitCostBasis = 290.0),
                        RepairTaskItem("t2", "خرط هوبات أمامية", 160.0, false, quantity = 1, unitCostBasis = 0.0),
                        RepairTaskItem("t3", "زيت فرامل DOT4", 55.0, false, quantity = 1, unitCostBasis = 25.0)
                    )
                ),
                partsCostTotal = 315.0,
                laborCost = 220.0,
                vinNumber = "3FA6P0HD1NR204911",
                mileageKm = 61200,
                nextServiceKm = 71200,
                warrantyDays = 90,
                discountAmount = 50.0,
                taxRatePercent = 15.0,
                paidAmount = 500.0,
                paymentStatus = PaymentStatus.PARTIAL,
                trackedWorkMillis = 48 * 60 * 1000L,
                startedAt = now - 95 * 60 * 1000L,
                stageUpdatedAt = now - 28 * 60 * 1000L,
                estimatedCompletionAt = now + 90 * 60 * 1000L,
                updatedAt = now - 28 * 60 * 1000L
            ),
            RepairOrderEntity(
                orderCode = "EST-1000",
                orderType = OrderType.ESTIMATE,
                customerName = "ماجد الشمري",
                customerPhone = "0539012287",
                vehicleMakeModel = "فورد إكسبديشن 2019",
                plateNumber = "ر ق ي 3028",
                bayNumber = "مسار الفحص",
                technicianName = "م. فيصل الحربي",
                stage = RepairStage.DIAGNOSIS,
                priority = RepairPriority.NORMAL,
                issueSummary = "عرض سعر: تهريب ماء رديتر وتبديل طرمبة ماء",
                mechanicNotes = "بانتظار موافقة العميل على عرض السعر قبل طلب القطع",
                partsJson = TaskItemsCodec.encode(
                    listOf(
                        RepairTaskItem("t4", "طرمبة ماء أصلية Motorcraft", 540.0, false, quantity = 1, unitCostBasis = 360.0),
                        RepairTaskItem("t5", "سائل تبريد أصلي", 95.0, false, quantity = 1, unitCostBasis = 55.0)
                    )
                ),
                partsCostTotal = 415.0,
                laborCost = 300.0,
                vinNumber = "1FMJU1JT5KEA32110",
                mileageKm = 132000,
                nextServiceKm = 142000,
                warrantyDays = 60,
                taxRatePercent = 15.0,
                paidAmount = 0.0,
                paymentStatus = PaymentStatus.UNPAID,
                startedAt = now - 4 * 3600 * 1000L,
                stageUpdatedAt = now - 75 * 60 * 1000L,
                updatedAt = now - 75 * 60 * 1000L
            ),
            RepairOrderEntity(
                orderCode = "WO-1001",
                customerName = "ياسر الغامدي",
                customerPhone = "0508823419",
                vehicleMakeModel = "هيونداي إلنترا 2023",
                plateNumber = "و هـ ل 9184",
                bayNumber = "رافعة 3",
                technicianName = "م. سعيد الغامدي",
                stage = RepairStage.READY,
                priority = RepairPriority.NORMAL,
                issueSummary = "تغيير زيت محرك 10,000 كم وفحص الإطارات",
                mechanicNotes = "اكتملت الصيانة والتجربة، السيارة جاهزة للتسليم",
                partsJson = TaskItemsCodec.encode(
                    listOf(
                        RepairTaskItem("t6", "زيت محرك تخليقي 5W-30", 210.0, true, quantity = 1, unitCostBasis = 130.0),
                        RepairTaskItem("t7", "فلتر زيت Hyundai Mobis", 45.0, true, quantity = 1, unitCostBasis = 24.0),
                        RepairTaskItem("t8", "وزن أذرعة وميزان", 120.0, true, quantity = 1, unitCostBasis = 0.0)
                    )
                ),
                partsCostTotal = 154.0,
                laborCost = 80.0,
                vinNumber = "KMHLN4DG7PU401822",
                mileageKm = 40200,
                nextServiceKm = 50200,
                warrantyDays = 30,
                taxRatePercent = 15.0,
                paidAmount = 523.25,
                paymentStatus = PaymentStatus.PAID,
                trackedWorkMillis = 36 * 60 * 1000L,
                startedAt = now - 3 * 3600 * 1000L,
                stageUpdatedAt = now - 12 * 60 * 1000L,
                estimatedCompletionAt = now,
                updatedAt = now - 12 * 60 * 1000L
            )
        )

        appointmentDao.insertAll(demoAppointments)
        repairOrderDao.insertAll(demoOrders)
    }
}
