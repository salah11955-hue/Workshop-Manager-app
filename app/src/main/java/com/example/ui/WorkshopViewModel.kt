package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AppointmentEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryPartEntity
import com.example.data.local.PaymentRecordsCodec
import com.example.data.local.PermissionsCodec
import com.example.data.local.PhotoItemsCodec
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ServicePackageEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.TaskItemsCodec
import com.example.data.local.TechnicianEntity
import com.example.data.local.VehicleEntity
import com.example.data.preferences.WorkshopPreferences
import com.example.data.repository.WorkshopRepository
import com.example.invoice.InvoicePdfGenerator
import com.example.media.PhotoStorageManager
import com.example.model.AppointmentStatus
import com.example.model.DistanceUnit
import com.example.model.DtcCodeItem
import com.example.model.DviCheckItem
import com.example.model.InvoiceCalculator
import com.example.model.OrderType
import com.example.model.PaymentMethod
import com.example.model.PhotoPhase
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
import com.example.model.SyncDirection
import com.example.model.SyncMergeMode
import com.example.model.SyncScope
import com.example.model.UserRole
import com.example.model.VehicleDamageMarker
import com.example.model.WorkshopBays
import com.example.model.WorkshopPermission
import com.example.model.WorkshopSettings
import com.example.sync.SyncBundleCodec
import com.example.sync.SyncBundleCodec.toDto
import com.example.sync.SyncBundleCodec.toEntity
import com.example.sync.WorkshopSyncBundle
import com.example.sync.WorkshopSyncManager
import com.example.util.ArabicFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.UUID

class WorkshopViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = WorkshopRepository(database)
    private val preferences = WorkshopPreferences(application)

    private val appointmentQuery = MutableStateFlow("")
    private val appointmentFilter = MutableStateFlow<AppointmentStatus?>(null)
    private val repairQuery = MutableStateFlow("")
    private val repairFilter = MutableStateFlow<RepairStage?>(null)
    private val repairOrderTypeFilter = MutableStateFlow(OrderType.REPAIR_ORDER)
    private val vehicleQuery = MutableStateFlow("")
    private val pendingPreview = MutableStateFlow<com.example.sync.SyncPreviewSummary?>(null)
    private val isBusy = MutableStateFlow(false)
    private val nowTicker = MutableStateFlow(System.currentTimeMillis())
    private val isSessionUnlocked = MutableStateFlow(false)
    private val lockErrorMessage = MutableStateFlow<String?>(null)

    private val _events = MutableSharedFlow<WorkshopUiEvent>()
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                nowTicker.value = System.currentTimeMillis()
            }
        }
    }

    private val coreDataFlow = combine(
        repository.activeAppointments,
        repository.activeRepairOrders,
        repository.recentSyncLogs,
        preferences.settingsFlow,
        nowTicker
    ) { appointments, orders, logs, settings, now ->
        CoreSnapshot(appointments, orders, logs, settings, now)
    }

    private val opsDataFlow = combine(
        repository.activeCustomers,
        repository.activeVehicles,
        repository.activeInventoryParts,
        repository.activeServicePackages,
        repository.activeTechnicians,
        repository.activeExpenses,
        repository.activeStaffMembers
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        OpsSnapshot(
            customers = arr[0] as List<CustomerEntity>,
            vehicles = arr[1] as List<VehicleEntity>,
            parts = arr[2] as List<InventoryPartEntity>,
            packages = arr[3] as List<ServicePackageEntity>,
            technicians = arr[4] as List<TechnicianEntity>,
            expenses = arr[5] as List<ExpenseEntity>,
            staffMembers = arr[6] as List<StaffMemberEntity>
        )
    }

    private val filterFlow = combine(
        combine(appointmentQuery, appointmentFilter, repairQuery) { aq, af, rq ->
            Triple(aq, af, rq)
        },
        combine(repairFilter, repairOrderTypeFilter, vehicleQuery) { rf, otf, vq ->
            Triple(rf, otf, vq)
        }
    ) { left, right ->
        FilterSnapshot(
            appointmentQuery = left.first,
            appointmentFilter = left.second,
            repairQuery = left.third,
            repairFilter = right.first,
            orderTypeFilter = right.second,
            vehicleQuery = right.third
        )
    }

    private val authUiFlow = combine(isSessionUnlocked, lockErrorMessage, pendingPreview, isBusy) { unlocked, err, preview, busy ->
        AuthAndBusySnapshot(unlocked, err, preview, busy)
    }

    val uiState: StateFlow<WorkshopUiState> = combine(
        coreDataFlow,
        opsDataFlow,
        filterFlow,
        authUiFlow
    ) { core, ops, filters, authState ->
        val workOrders = core.orders.filter { it.orderType == OrderType.REPAIR_ORDER }
        val estimates = core.orders.filter { it.orderType == OrderType.ESTIMATE }

        val bayOccupancy = buildBayOccupancy(workOrders)
        val revenueAnalytics = computeRevenueAnalytics(workOrders, ops.expenses, core.now)
        val vehicleHistories = buildVehicleHistories(core.orders, core.appointments)
        val reminders = buildMaintenanceReminders(workOrders, core.settings.distanceUnit, core.now)
        val lowStockCount = ops.parts.count { it.quantityOnHand <= it.minStockLevel }

        val activeStaffMember = core.settings.activeStaffUuid
            .takeIf { it.isNotBlank() }
            ?.let { uuid -> ops.staffMembers.find { it.syncUuid == uuid } }

        val staffInvalidOrSuspended = core.settings.activeStaffUuid.isNotBlank() &&
            (activeStaffMember == null || activeStaffMember.isSuspended)

        val lockRequired = core.settings.appLockEnabled &&
            (core.settings.effectiveAdminPassword.isNotBlank() || ops.staffMembers.isNotEmpty())
        val isAppLocked = staffInvalidOrSuspended || (lockRequired && !authState.sessionUnlocked)

        val activePermissions: Set<WorkshopPermission> = when {
            activeStaffMember != null && !activeStaffMember.isSuspended -> {
                PermissionsCodec.decode(activeStaffMember.permissionsJson)
                    .toSet()
                    .ifEmpty { WorkshopPermission.defaultForRole(activeStaffMember.role) }
            }
            core.settings.activeStaffUuid.isBlank() -> {
                WorkshopPermission.defaultForRole(core.settings.activeRole)
            }
            else -> emptySet()
        }

        val stats = WorkshopDashboardStats(
            activeRepairsCount = workOrders.count { it.stage.isActiveInBay() },
            openEstimatesCount = estimates.count { it.stage.isActiveInBay() },
            readyForPickupCount = workOrders.count { it.stage == RepairStage.READY },
            waitingPartsCount = workOrders.count { it.stage == RepairStage.WAITING_PARTS },
            todayAppointmentsCount = core.appointments.count {
                it.status != AppointmentStatus.CANCELLED &&
                    ArabicFormatters.isSameDay(it.scheduledAtMillis, core.now)
            },
            urgentRepairsCount = workOrders.count {
                it.stage.isActiveInBay() && it.priority == RepairPriority.URGENT
            },
            lowStockPartsCount = lowStockCount,
            dueRemindersCount = reminders.size
        )

        WorkshopUiState(
            appointments = core.appointments,
            repairOrders = core.orders,
            customers = ops.customers,
            vehicles = ops.vehicles,
            inventoryParts = ops.parts,
            servicePackages = ops.packages,
            technicians = ops.technicians,
            expenses = ops.expenses,
            staffMembers = ops.staffMembers,
            syncLogs = core.logs,
            settings = core.settings,
            activeStaffMember = activeStaffMember,
            activePermissions = activePermissions,
            isAppLocked = isAppLocked,
            lockErrorMessage = authState.lockError ?: if (staffInvalidOrSuspended) {
                "تم تعليق حساب الموظف مؤقتاً، يرجى تسجيل الدخول بحساب آخر أو الإدارة"
            } else null,
            stats = stats,
            bayOccupancy = bayOccupancy,
            revenueAnalytics = revenueAnalytics,
            vehicleHistories = vehicleHistories,
            reminders = reminders,
            appointmentSearchQuery = filters.appointmentQuery,
            appointmentStatusFilter = filters.appointmentFilter,
            repairSearchQuery = filters.repairQuery,
            repairStageFilter = filters.repairFilter,
            repairOrderTypeFilter = filters.orderTypeFilter,
            vehicleSearchQuery = filters.vehicleQuery,
            pendingSyncPreview = authState.preview,
            nowMillis = core.now,
            isBusy = authState.busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WorkshopUiState()
    )

    fun setAppointmentQuery(query: String) { appointmentQuery.value = query }
    fun setAppointmentFilter(status: AppointmentStatus?) { appointmentFilter.value = status }
    fun setRepairQuery(query: String) { repairQuery.value = query }
    fun setRepairFilter(stage: RepairStage?) { repairFilter.value = stage }
    fun setOrderTypeFilter(type: OrderType) { repairOrderTypeFilter.value = type }
    fun setVehicleQuery(query: String) { vehicleQuery.value = query }

    fun saveAppointment(appointment: AppointmentEntity) {
        viewModelScope.launch {
            runCatching { repository.saveAppointment(appointment) }
                .onSuccess { _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ الموعد بنجاح")) }
                .onFailure { _events.emit(WorkshopUiEvent.ShowMessage("تعذر حفظ الموعد: ${it.message ?: "خطأ غير متوقع"}")) }
        }
    }

    fun updateAppointmentStatus(appointment: AppointmentEntity, status: AppointmentStatus) {
        viewModelScope.launch {
            repository.updateAppointmentStatus(appointment, status)
            _events.emit(WorkshopUiEvent.ShowMessage("تم تحديث حالة الموعد إلى: ${status.arabicLabel}"))
        }
    }

    fun deleteAppointment(id: Long) {
        viewModelScope.launch {
            repository.deleteAppointment(id)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حذف الموعد"))
        }
    }

    fun convertAppointmentToRepair(
        appointment: AppointmentEntity,
        bayNumber: String = "رافعة 1",
        technicianName: String = "الفني المناوب"
    ) {
        viewModelScope.launch {
            runCatching {
                repository.convertAppointmentToRepairOrder(
                    appointment = appointment,
                    bayNumber = bayNumber,
                    technicianName = technicianName,
                    defaultTaxPercent = uiState.value.settings.defaultTaxPercent
                )
            }.onSuccess {
                repairOrderTypeFilter.value = OrderType.REPAIR_ORDER
                _events.emit(WorkshopUiEvent.ShowMessage("تم فتح أمر إصلاح لسيارة ${appointment.vehicleMakeModel}"))
            }.onFailure {
                _events.emit(WorkshopUiEvent.ShowMessage("تعذر فتح أمر الإصلاح: ${it.message}"))
            }
        }
    }

    fun saveRepairOrder(order: RepairOrderEntity) {
        viewModelScope.launch {
            val withDefaultTax = if (order.id == 0L) {
                order.copy(taxRatePercent = uiState.value.settings.defaultTaxPercent)
            } else {
                order
            }
            runCatching { repository.saveRepairOrder(withDefaultTax) }
                .onSuccess {
                    repairOrderTypeFilter.value = order.orderType
                    val label = if (order.orderType == OrderType.ESTIMATE) "تم حفظ عرض السعر بنجاح" else "تم حفظ أمر الإصلاح بنجاح"
                    _events.emit(WorkshopUiEvent.ShowMessage(label))
                }
                .onFailure {
                    _events.emit(WorkshopUiEvent.ShowMessage("تعذر الحفظ: ${it.message ?: "خطأ في البيانات"}"))
                }
        }
    }

    fun mergeNewRepairIntoExistingOrder(
        existingOrder: RepairOrderEntity,
        newDraftOrder: RepairOrderEntity,
        onMerged: ((Long) -> Unit)? = null
    ) {
        viewModelScope.launch {
            runCatching {
                repository.mergeIntoOpenRepairOrder(existingOrder, newDraftOrder)
            }.onSuccess { mergedId ->
                repairOrderTypeFilter.value = OrderType.REPAIR_ORDER
                _events.emit(WorkshopUiEvent.ShowMessage("تمت إضافة الإصلاح إلى الأمر المفتوح (${existingOrder.orderCode})"))
                onMerged?.invoke(mergedId)
            }.onFailure {
                _events.emit(WorkshopUiEvent.ShowMessage("تعذر الدمج مع الأمر السابق: ${it.message}"))
            }
        }
    }

    fun convertEstimateToOrder(order: RepairOrderEntity) {
        viewModelScope.launch {
            repository.convertEstimateToRepairOrder(order)
            repairOrderTypeFilter.value = OrderType.REPAIR_ORDER
            _events.emit(WorkshopUiEvent.ShowMessage("تم اعتماد عرض السعر وتحويله إلى أمر إصلاح"))
        }
    }

    fun advanceRepairStage(
        order: RepairOrderEntity,
        technicianName: String? = null,
        bayNumber: String? = null
    ) {
        val next = order.stage.nextStage() ?: return
        setRepairStage(order, next, technicianName, bayNumber)
    }

    fun setRepairStage(
        order: RepairOrderEntity,
        stage: RepairStage,
        technicianName: String? = null,
        bayNumber: String? = null
    ) {
        viewModelScope.launch {
            repository.updateRepairStage(order, stage, technicianName, bayNumber)
            nowTicker.value = System.currentTimeMillis()
            _events.emit(WorkshopUiEvent.ShowMessage("تم نقل ${order.vehicleMakeModel} إلى: ${stage.arabicLabel}"))
        }
    }

    fun updateOrderTechnicianAndBay(
        order: RepairOrderEntity,
        technicianName: String,
        bayNumber: String = order.bayNumber
    ) {
        viewModelScope.launch {
            repository.updateOrderTechnicianAndBay(order, technicianName, bayNumber)
            _events.emit(
                WorkshopUiEvent.ShowMessage(
                    "تم تعيين الفني: ${technicianName.trim().ifBlank { "غير محدد" }}"
                )
            )
        }
    }

    fun toggleWorkTimer(
        order: RepairOrderEntity,
        technicianName: String = ""
    ) {
        viewModelScope.launch {
            val resolvedActor = technicianName.trim()
                .ifBlank { order.technicianName.trim() }
                .ifBlank { uiState.value.activeDisplayName }
            repository.toggleWorkTimer(order, resolvedActor)
            nowTicker.value = System.currentTimeMillis()
            val msg = if (order.activeTimerStartedAt == null) {
                "تم فتح مؤقت العمل باسم: $resolvedActor"
            } else {
                "تم إيقاف مؤقت العمل وتسجيل الوقت"
            }
            _events.emit(WorkshopUiEvent.ShowMessage(msg))
        }
    }

    fun addOrderPayment(
        order: RepairOrderEntity,
        amount: Double,
        method: PaymentMethod,
        note: String = ""
    ) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            val recorder = uiState.value.activeDisplayName
            repository.addOrderPayment(
                order = order,
                amount = amount,
                method = method,
                note = note,
                recordedBy = recorder
            )
            _events.emit(WorkshopUiEvent.ShowMessage("تم تسجيل دفعة بقيمة ${String.format(java.util.Locale.US, "%.0f", amount)} ${uiState.value.settings.currencyLabel}"))
        }
    }

    fun removeOrderPayment(order: RepairOrderEntity, paymentId: String) {
        viewModelScope.launch {
            repository.removeOrderPayment(order, paymentId)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حذف الدفعة وتحديث الرصيد"))
        }
    }

    fun convertOrderOdometerUnit(
        order: RepairOrderEntity,
        currentMileage: Int,
        currentNextService: Int,
        targetUnit: DistanceUnit,
        onConverted: (Int, Int) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val (convertedMileage, convertedNextService) = repository.convertOrderOdometerUnit(
                order = order,
                currentMileage = currentMileage,
                currentNextService = currentNextService,
                targetUnit = targetUnit
            )
            onConverted(convertedMileage, convertedNextService)
            _events.emit(WorkshopUiEvent.ShowMessage("تم تحويل العداد تلقائياً إلى ${targetUnit.arabicLabel}"))
        }
    }

    fun toggleTaskDone(order: RepairOrderEntity, taskId: String) {
        viewModelScope.launch {
            val current = TaskItemsCodec.decode(order.partsJson)
            val updated = current.map {
                if (it.id == taskId) it.copy(isDone = !it.isDone) else it
            }
            repository.updateRepairTasksAndBilling(order, updated)
        }
    }

    fun addTaskItem(order: RepairOrderEntity, title: String, cost: Double) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val current = TaskItemsCodec.decode(order.partsJson)
            val updated = current + RepairTaskItem(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                cost = cost.coerceAtLeast(0.0),
                isDone = false
            )
            repository.updateRepairTasksAndBilling(order, updated)
        }
    }

    fun addInventoryPartToOrder(order: RepairOrderEntity, part: InventoryPartEntity, quantity: Int = 1) {
        viewModelScope.launch {
            repository.addInventoryPartTaskToOrder(order, part, quantity)
            _events.emit(WorkshopUiEvent.ShowMessage("تمت إضافة ${part.name} وتحديث المخزون"))
        }
    }

    fun removeTaskItem(order: RepairOrderEntity, taskId: String) {
        viewModelScope.launch {
            repository.removeTaskItemAndRestoreStock(order, taskId)
        }
    }

    fun applyServicePackage(order: RepairOrderEntity, pkg: ServicePackageEntity) {
        viewModelScope.launch {
            repository.applyServicePackageToOrder(order, pkg)
            _events.emit(WorkshopUiEvent.ShowMessage("تم تطبيق باقة: ${pkg.title}"))
        }
    }

    fun saveDviAndDamage(
        order: RepairOrderEntity,
        dviItems: List<DviCheckItem>,
        damageMarkers: List<VehicleDamageMarker>,
        dtcCodes: List<DtcCodeItem> = com.example.data.local.DtcCodesCodec.decode(order.dtcCodesJson),
        inspectionNotes: String = order.inspectionNotes
    ) {
        viewModelScope.launch {
            repository.updateRepairDviAndDamage(
                order = order,
                dviItems = dviItems,
                damageMarkers = damageMarkers,
                dtcCodes = dtcCodes,
                inspectionNotes = inspectionNotes
            )
            _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ الفحص الرقمي وأكواد الأعطال ومخطط الهيكل"))
        }
    }

    fun updateOrderBillingAndDetails(
        order: RepairOrderEntity,
        notes: String,
        laborCost: Double,
        discountAmount: Double,
        taxRatePercent: Double,
        paidAmount: Double,
        vinNumber: String,
        mileageKm: Int,
        nextServiceKm: Int,
        warrantyDays: Int,
        odometerUnit: DistanceUnit = order.odometerUnit,
        technicianName: String = order.technicianName
    ) {
        viewModelScope.launch {
            val current = TaskItemsCodec.decode(order.partsJson)
            repository.updateRepairTasksAndBilling(
                order = order,
                tasks = current,
                laborCost = laborCost,
                discountAmount = discountAmount,
                taxRatePercent = taxRatePercent,
                paidAmount = paidAmount,
                mechanicNotes = notes,
                vinNumber = vinNumber,
                mileageKm = mileageKm,
                nextServiceKm = nextServiceKm,
                warrantyDays = warrantyDays,
                odometerUnit = odometerUnit,
                technicianName = technicianName
            )
            _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ التقرير والفاتورة"))
        }
    }

    fun attachInspectionPhotos(
        order: RepairOrderEntity,
        uris: List<Uri>,
        phase: PhotoPhase,
        caption: String = ""
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            isBusy.value = true
            try {
                val context = getApplication<Application>()
                val existing = PhotoItemsCodec.decode(order.photosJson)
                val added = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        PhotoStorageManager.savePickedPhoto(context, uri, phase, caption).getOrNull()
                    }
                }
                if (added.isNotEmpty()) {
                    repository.updateRepairPhotos(order, existing + added)
                    _events.emit(WorkshopUiEvent.ShowMessage("تم إرفاق ${added.size} صورة (${phase.arabicLabel})"))
                } else {
                    _events.emit(WorkshopUiEvent.ShowMessage("تعذر حفظ الصور المختارة"))
                }
            } finally {
                isBusy.value = false
            }
        }
    }

    fun removeInspectionPhoto(order: RepairOrderEntity, photoId: String) {
        viewModelScope.launch {
            val current = PhotoItemsCodec.decode(order.photosJson)
            val target = current.find { it.id == photoId }
            val updated = current.filterNot { it.id == photoId }
            repository.updateRepairPhotos(order, updated)
            target?.let {
                withContext(Dispatchers.IO) {
                    PhotoStorageManager.deletePhotoFile(it.filePath)
                }
            }
            _events.emit(WorkshopUiEvent.ShowMessage("تم حذف الصورة"))
        }
    }

    fun replaceInspectionPhoto(order: RepairOrderEntity, oldPhotoId: String, newUri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val context = getApplication<Application>()
                val current = PhotoItemsCodec.decode(order.photosJson)
                val target = current.find { it.id == oldPhotoId } ?: return@launch
                val replacement = withContext(Dispatchers.IO) {
                    PhotoStorageManager.savePickedPhoto(
                        context = context,
                        sourceUri = newUri,
                        phase = target.phase,
                        caption = target.caption
                    ).getOrNull()
                }
                if (replacement != null) {
                    val updated = current.map { if (it.id == oldPhotoId) replacement else it }
                    repository.updateRepairPhotos(order, updated)
                    withContext(Dispatchers.IO) {
                        PhotoStorageManager.deletePhotoFile(target.filePath)
                    }
                    _events.emit(WorkshopUiEvent.ShowMessage("تم استبدال الصورة بنجاح (${target.phase.arabicLabel})"))
                } else {
                    _events.emit(WorkshopUiEvent.ShowMessage("تعذر حفظ الصورة البديلة"))
                }
            } finally {
                isBusy.value = false
            }
        }
    }

    fun deleteRepairOrder(id: Long) {
        viewModelScope.launch {
            repository.deleteRepairOrder(id)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حذف الأمر"))
        }
    }

    // CRM, Inventory, Packages, Technicians, Expenses CRUD
    fun saveCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.saveCustomer(customer)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ بيانات العميل"))
        }
    }

    fun deleteCustomer(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomer(id)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حذف العميل"))
        }
    }

    fun saveVehicle(vehicle: VehicleEntity) {
        viewModelScope.launch {
            repository.saveVehicle(vehicle)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ بيانات المركبة"))
        }
    }

    fun saveInventoryPart(part: InventoryPartEntity) {
        viewModelScope.launch {
            repository.saveInventoryPart(part)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ قطعة الغيار في المخزون"))
        }
    }

    fun adjustInventoryStock(partSyncUuid: String, delta: Int) {
        viewModelScope.launch {
            repository.adjustInventoryStock(partSyncUuid, delta)
        }
    }

    fun deleteInventoryPart(id: Long) {
        viewModelScope.launch {
            repository.deleteInventoryPart(id)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حذف القطعة"))
        }
    }

    fun saveServicePackage(pkg: ServicePackageEntity) {
        viewModelScope.launch {
            repository.saveServicePackage(pkg)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ باقة الصيانة"))
        }
    }

    fun deleteServicePackage(id: Long) {
        viewModelScope.launch {
            repository.deleteServicePackage(id)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حذف الباقة"))
        }
    }

    fun seedHyundaiFordDefaults() {
        viewModelScope.launch {
            repository.seedHyundaiFordCatalogDefaults()
            _events.emit(WorkshopUiEvent.ShowMessage("تمت إضافة كتالوج قطع وباقات هونداي وفورد"))
        }
    }

    fun saveTechnician(tech: TechnicianEntity) {
        viewModelScope.launch {
            repository.saveTechnician(tech)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ بيانات الفني"))
        }
    }

    fun deleteTechnician(id: Long) {
        viewModelScope.launch {
            repository.deleteTechnician(id)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حذف الفني"))
        }
    }

    fun saveExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.saveExpense(expense)
            _events.emit(WorkshopUiEvent.ShowMessage("تم تسجيل المصروف"))
        }
    }

    fun deleteExpense(id: Long) {
        viewModelScope.launch {
            repository.deleteExpense(id)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حذف المصروف"))
        }
    }

    // PDF & Sharing
    fun generateAndShareInvoicePdf(order: RepairOrderEntity) {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val context = getApplication<Application>()
                val settings = uiState.value.settings
                val result = withContext(Dispatchers.IO) {
                    InvoicePdfGenerator.generateOrderInvoicePdf(
                        context = context,
                        order = order,
                        workshopName = settings.workshopName,
                        currency = settings.currencyLabel,
                        distanceUnit = order.odometerUnit,
                        settings = settings
                    )
                }
                result.onSuccess { uri ->
                    val intent = InvoicePdfGenerator.buildSharePdfIntent(
                        context = context,
                        pdfUri = uri,
                        orderCode = order.orderCode,
                        workshopName = settings.workshopName
                    )
                    _events.emit(WorkshopUiEvent.LaunchChooser(intent))
                }.onFailure { err ->
                    _events.emit(WorkshopUiEvent.ShowMessage("تعذر إنشاء PDF: ${err.message}"))
                }
            } finally {
                isBusy.value = false
            }
        }
    }

    fun generateAndShareDviPdf(order: RepairOrderEntity) {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val context = getApplication<Application>()
                val settings = uiState.value.settings
                val result = withContext(Dispatchers.IO) {
                    InvoicePdfGenerator.generateDviInspectionPdf(
                        context = context,
                        order = order,
                        workshopName = settings.workshopName,
                        distanceUnit = order.odometerUnit,
                        settings = settings
                    )
                }
                result.onSuccess { uri ->
                    val intent = InvoicePdfGenerator.buildSharePdfIntent(
                        context = context,
                        pdfUri = uri,
                        orderCode = "DVI-${order.orderCode}",
                        workshopName = settings.workshopName
                    )
                    _events.emit(WorkshopUiEvent.LaunchChooser(intent))
                }.onFailure { err ->
                    _events.emit(WorkshopUiEvent.ShowMessage("تعذر إنشاء تقرير الفحص: ${err.message}"))
                }
            } finally {
                isBusy.value = false
            }
        }
    }

    fun shareCustomerStatus(order: RepairOrderEntity) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val intent = WorkshopSyncManager.buildCustomerStatusShareIntent(
                order = order,
                workshopName = settings.workshopName,
                currency = settings.currencyLabel,
                distanceUnit = order.odometerUnit
            )
            _events.emit(WorkshopUiEvent.LaunchChooser(intent))
        }
    }

    fun shareMaintenanceReminder(reminder: MaintenanceReminderItem) {
        viewModelScope.launch {
            val workshopName = uiState.value.settings.workshopName
            val text = buildString {
                appendLine("🔧 $workshopName")
                appendLine("مرحباً ${reminder.customerName}،")
                appendLine("تذكير بخصوص مركبتكم: ${reminder.vehicleMakeModel} (${reminder.plateNumber})")
                appendLine("📌 ${reminder.title}")
                appendLine(reminder.subtitle)
                appendLine("نسعد بخدمتكم لحجز موعد الصيانة.")
            }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            _events.emit(WorkshopUiEvent.LaunchChooser(Intent.createChooser(send, "إرسال تذكير للعميل")))
        }
    }

    // App Lock, Roles & Staff Permissions Management
    fun clearLockError() {
        lockErrorMessage.value = null
    }

    fun unlockAsAdmin(password: String) {
        viewModelScope.launch {
            val expected = uiState.value.settings.effectiveAdminPassword
            if (expected.isNotBlank() && password.trim() != expected) {
                lockErrorMessage.value = "كلمة مرور الإدارة غير صحيحة"
                return@launch
            }
            lockErrorMessage.value = null
            isSessionUnlocked.value = true
            preferences.updateActiveRole(UserRole.ADMIN, "", "المدير العام")
            _events.emit(WorkshopUiEvent.ShowMessage("مرحباً بك بصلاحيات المدير العام"))
        }
    }

    fun unlockAsStaff(staff: StaffMemberEntity, password: String) {
        viewModelScope.launch {
            if (staff.isSuspended) {
                lockErrorMessage.value = "تم تعليق مهام ${staff.fullName} مؤقتاً من قبل الإدارة"
                return@launch
            }
            if (staff.password.isNotBlank() && password.trim() != staff.password) {
                lockErrorMessage.value = "كلمة مرور الموظف غير صحيحة"
                return@launch
            }
            lockErrorMessage.value = null
            isSessionUnlocked.value = true
            preferences.updateActiveRole(staff.role, staff.syncUuid, staff.fullName)
            _events.emit(WorkshopUiEvent.ShowMessage("تم الدخول: ${staff.fullName} (${staff.role.arabicLabel})"))
        }
    }

    fun lockAppNow() {
        viewModelScope.launch {
            if (!uiState.value.settings.appLockEnabled && uiState.value.staffMembers.isEmpty()) {
                _events.emit(WorkshopUiEvent.ShowMessage("فعّل كلمة مرور التطبيق أولاً لقفل الشاشة"))
                return@launch
            }
            lockErrorMessage.value = null
            isSessionUnlocked.value = false
        }
    }

    fun saveAppLockSettings(enabled: Boolean, newPassword: String) {
        viewModelScope.launch {
            val clean = newPassword.trim()
            if (enabled && clean.isBlank() && uiState.value.settings.effectiveAdminPassword.isBlank()) {
                _events.emit(WorkshopUiEvent.ShowMessage("يرجى إدخال كلمة مرور قبل تفعيل القفل"))
                return@launch
            }
            val finalPass = clean.ifBlank { uiState.value.settings.effectiveAdminPassword }
            preferences.updateAppLock(enabled, finalPass)
            if (enabled) isSessionUnlocked.value = true
            _events.emit(
                WorkshopUiEvent.ShowMessage(
                    if (enabled) "تم تفعيل وحفظ كلمة مرور التطبيق" else "تم إيقاف قفل الدخول"
                )
            )
        }
    }

    fun saveStaffMember(staff: StaffMemberEntity) {
        viewModelScope.launch {
            runCatching { repository.saveStaffMember(staff) }
                .onSuccess {
                    _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ بيانات الموظف «${staff.fullName}» وصلاحياته"))
                }
                .onFailure {
                    _events.emit(WorkshopUiEvent.ShowMessage("تعذر حفظ بيانات الموظف: ${it.message}"))
                }
        }
    }

    fun updateStaffPassword(staffId: Long, newPassword: String) {
        viewModelScope.launch {
            runCatching { repository.updateStaffPassword(staffId, newPassword) }
                .onSuccess { _events.emit(WorkshopUiEvent.ShowMessage("تم تحديث كلمة مرور الموظف")) }
                .onFailure { _events.emit(WorkshopUiEvent.ShowMessage("تعذر تحديث كلمة المرور: ${it.message}")) }
        }
    }

    fun setStaffSuspended(staffId: Long, suspended: Boolean) {
        viewModelScope.launch {
            runCatching { repository.setStaffSuspended(staffId, suspended) }
                .onSuccess {
                    _events.emit(
                        WorkshopUiEvent.ShowMessage(
                            if (suspended) "تم تعليق مهام الموظف مؤقتاً" else "تم إعادة تفعيل مهام الموظف"
                        )
                    )
                }
                .onFailure {
                    _events.emit(WorkshopUiEvent.ShowMessage("تعذر تحديث حالة الموظف: ${it.message}"))
                }
        }
    }

    fun deleteStaffMember(staffId: Long) {
        viewModelScope.launch {
            runCatching { repository.deleteStaffMember(staffId) }
                .onSuccess { _events.emit(WorkshopUiEvent.ShowMessage("تم حذف حساب الموظف")) }
                .onFailure { _events.emit(WorkshopUiEvent.ShowMessage("تعذر حذف الموظف: ${it.message}")) }
        }
    }

    fun switchRole(targetRole: UserRole, enteredPin: String = "") {
        viewModelScope.launch {
            val configuredPin = uiState.value.settings.effectiveAdminPassword
            if (targetRole == UserRole.ADMIN && configuredPin.isNotBlank() && enteredPin.trim() != configuredPin) {
                _events.emit(WorkshopUiEvent.ShowMessage("كلمة مرور الإدارة غير صحيحة"))
                return@launch
            }
            preferences.updateActiveRole(targetRole, "", "")
            _events.emit(WorkshopUiEvent.ShowMessage("تم التبديل إلى: ${targetRole.arabicLabel}"))
        }
    }

    fun switchToStaffProfile(staff: StaffMemberEntity, enteredPassword: String = "") {
        viewModelScope.launch {
            if (staff.isSuspended) {
                _events.emit(WorkshopUiEvent.ShowMessage("حساب الموظف معلّق مؤقتاً"))
                return@launch
            }
            if (staff.password.isNotBlank() && enteredPassword.trim() != staff.password) {
                _events.emit(WorkshopUiEvent.ShowMessage("كلمة مرور الموظف غير صحيحة"))
                return@launch
            }
            preferences.updateActiveRole(staff.role, staff.syncUuid, staff.fullName)
            _events.emit(WorkshopUiEvent.ShowMessage("تم التبديل للموظف: ${staff.fullName}"))
        }
    }

    fun saveAdminPin(newPin: String) {
        viewModelScope.launch {
            preferences.updateAdminPin(newPin)
            _events.emit(
                WorkshopUiEvent.ShowMessage(
                    if (newPin.isBlank()) "تم إلغاء كلمة مرور الإدارة" else "تم حفظ كلمة مرور الإدارة"
                )
            )
        }
    }

    // Local Backup, Sync & CSV
    private suspend fun buildFullBundle(scope: SyncScope): WorkshopSyncBundle {
        val settings = uiState.value.settings
        val allAppts = repository.getAllAppointmentsForSync()
        val allOrders = repository.getAllRepairOrdersForSync()
        val (filteredAppts, filteredOrders) = SyncBundleCodec.filterForScope(
            scope = scope,
            appointments = allAppts,
            orders = allOrders,
            lastSyncTimestamp = settings.lastSyncTimestamp
        )
        return WorkshopSyncBundle(
            syncScope = scope.name,
            workshopName = settings.workshopName,
            sourceDevice = settings.deviceLabel,
            exportedAt = System.currentTimeMillis(),
            appointments = filteredAppts.map { it.toDto() },
            repairOrders = filteredOrders.map { it.toDto() },
            customers = if (scope == SyncScope.FULL) repository.getAllCustomersForSync().map { it.toDto() } else emptyList(),
            vehicles = if (scope == SyncScope.FULL) repository.getAllVehiclesForSync().map { it.toDto() } else emptyList(),
            inventoryParts = if (scope == SyncScope.FULL) repository.getAllInventoryPartsForSync().map { it.toDto() } else emptyList(),
            servicePackages = if (scope == SyncScope.FULL) repository.getAllServicePackagesForSync().map { it.toDto() } else emptyList(),
            technicians = if (scope == SyncScope.FULL) repository.getAllTechniciansForSync().map { it.toDto() } else emptyList(),
            expenses = if (scope == SyncScope.FULL) repository.getAllExpensesForSync().map { it.toDto() } else emptyList(),
            staffMembers = if (scope == SyncScope.FULL) repository.getAllStaffForSync().map { it.toDto() } else emptyList()
        )
    }

    fun shareSyncViaQuickShareOrBluetooth(scope: SyncScope = SyncScope.FULL) {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val bundle = withContext(Dispatchers.IO) { buildFullBundle(scope) }
                val totalRecords = bundle.appointments.size + bundle.repairOrders.size +
                    bundle.customers.size + bundle.vehicles.size + bundle.inventoryParts.size
                if (totalRecords == 0) {
                    _events.emit(WorkshopUiEvent.ShowMessage("لا توجد سجلات جديدة للمشاركة في النطاق المحدد"))
                    return@launch
                }

                val context = getApplication<Application>()
                val shareUri = withContext(Dispatchers.IO) {
                    WorkshopSyncManager.exportBundleToShareUri(context, bundle)
                }

                repository.logSyncEvent(
                    direction = SyncDirection.EXPORT,
                    channel = "Quick Share / بلوتوث (${scope.arabicLabel})",
                    peerDeviceName = uiState.value.settings.deviceLabel,
                    recordsCount = totalRecords,
                    detailsSummary = "مشاركة ${bundle.appointments.size} موعد و ${bundle.repairOrders.size} أمر"
                )
                preferences.recordLastSyncTimestamp(bundle.exportedAt)

                val chooser = WorkshopSyncManager.buildLocalShareChooserIntent(
                    context = context,
                    fileUri = shareUri,
                    workshopName = uiState.value.settings.workshopName
                )
                _events.emit(WorkshopUiEvent.LaunchChooser(chooser))
            } finally {
                isBusy.value = false
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val bundle = withContext(Dispatchers.IO) { buildFullBundle(SyncScope.FULL) }
                val json = SyncBundleCodec.encode(bundle)
                val context = getApplication<Application>()
                val result = withContext(Dispatchers.IO) {
                    WorkshopSyncManager.writeTextToUri(context, uri, json)
                }
                result.onSuccess {
                    val count = bundle.appointments.size + bundle.repairOrders.size +
                        bundle.customers.size + bundle.inventoryParts.size
                    repository.logSyncEvent(
                        direction = SyncDirection.EXPORT,
                        channel = "نسخة احتياطية كاملة على الجهاز",
                        peerDeviceName = uiState.value.settings.deviceLabel,
                        recordsCount = count,
                        detailsSummary = "تم حفظ $count سجل على الجهاز بنجاح"
                    )
                    _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ النسخة الاحتياطية الكاملة في الموقع المحدد"))
                }.onFailure { err ->
                    _events.emit(WorkshopUiEvent.ShowMessage("فشل حفظ النسخة: ${err.message}"))
                }
            } finally {
                isBusy.value = false
            }
        }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val appointments = repository.getAllAppointmentsForSync()
                val orders = repository.getAllRepairOrdersForSync()
                val expenses = repository.getAllExpensesForSync()
                val csv = SyncBundleCodec.buildCsvReport(
                    appointments = appointments,
                    orders = orders,
                    currency = uiState.value.settings.currencyLabel,
                    expenses = expenses
                )
                val context = getApplication<Application>()
                val result = withContext(Dispatchers.IO) {
                    WorkshopSyncManager.writeTextToUri(context, uri, csv)
                }
                result.onSuccess {
                    _events.emit(WorkshopUiEvent.ShowMessage("تم تصدير تقرير CSV بنجاح"))
                }.onFailure { err ->
                    _events.emit(WorkshopUiEvent.ShowMessage("فشل تصدير CSV: ${err.message}"))
                }
            } finally {
                isBusy.value = false
            }
        }
    }

    fun inspectIncomingSyncUri(uri: Uri, channelLabel: String) {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val context = getApplication<Application>()
                val bundleResult = withContext(Dispatchers.IO) {
                    WorkshopSyncManager.readSyncBundleFromUri(context, uri)
                }
                bundleResult.onSuccess { bundle ->
                    val localAppts = repository.getAllAppointmentsForSync()
                    val localOrders = repository.getAllRepairOrdersForSync()
                    val summary = SyncBundleCodec.analyzeDiff(
                        bundle = bundle,
                        localAppointments = localAppts,
                        localOrders = localOrders,
                        channelLabel = channelLabel
                    )
                    pendingPreview.value = summary
                }.onFailure { err ->
                    _events.emit(
                        WorkshopUiEvent.ShowMessage(
                            "تعذر قراءة الملف: ${err.message ?: "ملف غير صالح"}"
                        )
                    )
                }
            } finally {
                isBusy.value = false
            }
        }
    }

    fun dismissSyncPreview() {
        pendingPreview.value = null
    }

    fun confirmPendingSync(mode: SyncMergeMode) {
        val preview = pendingPreview.value ?: return
        viewModelScope.launch {
            isBusy.value = true
            try {
                val bundle = preview.bundle
                var appliedCount = 0

                withContext(Dispatchers.IO) {
                    when (mode) {
                        SyncMergeMode.REPLACE_ALL -> {
                            repository.replaceAllFromSync(
                                appointments = bundle.appointments.map { it.toEntity() },
                                repairOrders = bundle.repairOrders.map { it.toEntity() },
                                customers = bundle.customers.map { it.toEntity() },
                                vehicles = bundle.vehicles.map { it.toEntity() },
                                inventoryParts = bundle.inventoryParts.map { it.toEntity() },
                                servicePackages = bundle.servicePackages.map { it.toEntity() },
                                technicians = bundle.technicians.map { it.toEntity() },
                                expenses = bundle.expenses.map { it.toEntity() },
                                staffMembers = bundle.staffMembers.map { it.toEntity() }
                            )
                            appliedCount = bundle.appointments.size + bundle.repairOrders.size +
                                bundle.customers.size + bundle.inventoryParts.size + bundle.staffMembers.size
                        }
                        SyncMergeMode.SMART_LATEST_WINS -> {
                            val localAppts = repository.getAllAppointmentsForSync().associateBy { it.syncUuid }
                            val localOrders = repository.getAllRepairOrdersForSync().associateBy { it.syncUuid }

                            for (dto in bundle.appointments) {
                                val existing = localAppts[dto.syncUuid]
                                if (existing == null) {
                                    if (!dto.isDeleted) {
                                        repository.upsertAppointmentBySyncUuid(dto.toEntity())
                                        appliedCount++
                                    }
                                } else if (dto.updatedAt > existing.updatedAt) {
                                    repository.upsertAppointmentBySyncUuid(dto.toEntity())
                                    appliedCount++
                                }
                            }
                            for (dto in bundle.repairOrders) {
                                val existing = localOrders[dto.syncUuid]
                                if (existing == null) {
                                    if (!dto.isDeleted) {
                                        repository.upsertRepairOrderBySyncUuid(dto.toEntity())
                                        appliedCount++
                                    }
                                } else if (dto.updatedAt > existing.updatedAt) {
                                    repository.upsertRepairOrderBySyncUuid(dto.toEntity())
                                    appliedCount++
                                }
                            }
                            bundle.customers.forEach { repository.upsertCustomerBySyncUuid(it.toEntity()) }
                            bundle.vehicles.forEach { repository.upsertVehicleBySyncUuid(it.toEntity()) }
                            bundle.inventoryParts.forEach { repository.upsertInventoryPartBySyncUuid(it.toEntity()) }
                            bundle.servicePackages.forEach { repository.upsertServicePackageBySyncUuid(it.toEntity()) }
                            bundle.technicians.forEach { repository.upsertTechnicianBySyncUuid(it.toEntity()) }
                            bundle.expenses.forEach { repository.upsertExpenseBySyncUuid(it.toEntity()) }
                            bundle.staffMembers.forEach { repository.upsertStaffBySyncUuid(it.toEntity()) }
                        }
                    }
                }

                repository.logSyncEvent(
                    direction = SyncDirection.IMPORT,
                    channel = preview.channelLabel,
                    peerDeviceName = bundle.sourceDevice,
                    recordsCount = appliedCount,
                    detailsSummary = "${mode.arabicLabel}: تحديث/إضافة $appliedCount سجل"
                )
                preferences.recordLastSyncTimestamp(System.currentTimeMillis())
                pendingPreview.value = null
                _events.emit(WorkshopUiEvent.ShowMessage("تمت المزامنة بنجاح ($appliedCount سجل)"))
            } finally {
                isBusy.value = false
            }
        }
    }

    fun updateSettings(settings: WorkshopSettings) {
        viewModelScope.launch {
            preferences.updateSettings(settings)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ إعدادات الورشة"))
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            repository.insertDemoWorkshopData()
            _events.emit(WorkshopUiEvent.ShowMessage("تمت إضافة بيانات ورشة تجريبية شاملة"))
        }
    }

    fun clearSyncLogs() {
        viewModelScope.launch {
            repository.clearSyncLogs()
        }
    }

    private fun buildBayOccupancy(orders: List<RepairOrderEntity>): List<BayOccupancyItem> {
        val active = orders.filter { it.stage.isActiveInBay() }
        val customBays = active.map { it.bayNumber.trim() }.filter { it.isNotBlank() }
        val allBays = (WorkshopBays.standardBays + customBays).distinct()
        return allBays.map { bay ->
            BayOccupancyItem(
                bayName = bay,
                activeOrders = active.filter { it.bayNumber.equals(bay, ignoreCase = true) }
            )
        }
    }

    private fun computeRevenueAnalytics(
        orders: List<RepairOrderEntity>,
        expenses: List<ExpenseEntity>,
        nowMillis: Long
    ): RevenueAnalytics {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentYear = cal.get(Calendar.YEAR)
        val currentMonth = cal.get(Calendar.MONTH)

        var todayBilled = 0.0
        var todayCollected = 0.0
        var monthBilled = 0.0
        var monthCollected = 0.0
        var monthPartsCost = 0.0
        var receivables = 0.0
        var paidCount = 0
        var unpaidOrPartial = 0

        for (order in orders) {
            val tasks = TaskItemsCodec.decode(order.partsJson)
            val resolvedPaid = InvoiceCalculator.resolvePaidAmount(
                PaymentRecordsCodec.decode(order.paymentsJson),
                order.paidAmount
            )
            val totals = InvoiceCalculator.calculate(
                tasks = tasks,
                laborCost = order.laborCost,
                discountAmount = order.discountAmount,
                taxRatePercent = order.taxRatePercent,
                paidAmount = resolvedPaid
            )

            if (ArabicFormatters.isSameDay(order.startedAt, nowMillis) ||
                ArabicFormatters.isSameDay(order.updatedAt, nowMillis)
            ) {
                todayBilled += totals.grandTotal
                todayCollected += totals.paidAmount
            }

            val orderCal = Calendar.getInstance().apply { timeInMillis = order.startedAt }
            if (orderCal.get(Calendar.YEAR) == currentYear && orderCal.get(Calendar.MONTH) == currentMonth) {
                monthBilled += totals.grandTotal
                monthCollected += totals.paidAmount
                monthPartsCost += totals.partsCostBasis
            }

            receivables += totals.remainingAmount
            if (totals.remainingAmount <= 0.01 && totals.grandTotal > 0.0) {
                paidCount++
            } else if (totals.remainingAmount > 0.01) {
                unpaidOrPartial++
            }
        }

        val monthExpenses = expenses.filter { exp ->
            val expCal = Calendar.getInstance().apply { timeInMillis = exp.incurredAt }
            expCal.get(Calendar.YEAR) == currentYear && expCal.get(Calendar.MONTH) == currentMonth
        }.sumOf { it.amount.coerceAtLeast(0.0) }

        val netProfit = monthCollected - monthPartsCost - monthExpenses

        return RevenueAnalytics(
            todayBilledTotal = todayBilled,
            todayCollectedTotal = todayCollected,
            monthBilledTotal = monthBilled,
            monthCollectedTotal = monthCollected,
            monthPartsCost = monthPartsCost,
            monthExpenses = monthExpenses,
            monthNetProfit = netProfit,
            totalPendingReceivables = receivables,
            paidOrdersCount = paidCount,
            unpaidOrPartialCount = unpaidOrPartial
        )
    }

    private fun buildMaintenanceReminders(
        orders: List<RepairOrderEntity>,
        distanceUnit: DistanceUnit,
        nowMillis: Long
    ): List<MaintenanceReminderItem> {
        val reminders = mutableListOf<MaintenanceReminderItem>()
        val deliveredOrders = orders.filter { it.stage == RepairStage.DELIVERED || it.stage == RepairStage.READY }
        val dayMs = 24L * 60L * 60L * 1000L

        deliveredOrders.take(15).forEach { order ->
            val daysSince = ((nowMillis - order.updatedAt).coerceAtLeast(0L) / dayMs).toInt()
            // Warranty expiring within 7 days
            if (order.warrantyDays in 1..365) {
                val daysLeft = order.warrantyDays - daysSince
                if (daysLeft in 0..7) {
                    reminders += MaintenanceReminderItem(
                        id = "war_${order.id}",
                        customerName = order.customerName,
                        customerPhone = order.customerPhone,
                        vehicleMakeModel = order.vehicleMakeModel,
                        plateNumber = order.plateNumber,
                        title = "تنبيه انتهاء الضمان (متبقي $daysLeft يوم)",
                        subtitle = "الأمر ${order.orderCode} • فحص مجاني قبل انتهاء الضمان",
                        isUrgent = daysLeft <= 2
                    )
                }
            }
            // Periodic maintenance reminder after 75+ days OR if nextServiceKm set
            if (order.nextServiceKm > 0 && daysSince >= 75) {
                reminders += MaintenanceReminderItem(
                    id = "srv_${order.id}",
                    customerName = order.customerName,
                    customerPhone = order.customerPhone,
                    vehicleMakeModel = order.vehicleMakeModel,
                    plateNumber = order.plateNumber,
                    title = "استحقاق الصيانة الدورية (${order.nextServiceKm} ${order.odometerUnit.shortLabel})",
                    subtitle = "مضى $daysSince يوماً على آخر خدمة (${order.issueSummary})",
                    isUrgent = daysSince >= 100
                )
            }
        }
        return reminders.take(8)
    }

    private fun buildVehicleHistories(
        orders: List<RepairOrderEntity>,
        appointments: List<AppointmentEntity>
    ): List<VehicleHistoryGroup> {
        val grouped = orders.groupBy { order ->
            val cleanVin = order.vinNumber.trim().uppercase()
            val cleanPlate = order.plateNumber.replace("\\s+".toRegex(), "").uppercase()
            when {
                cleanVin.isNotBlank() -> "VIN:$cleanVin"
                cleanPlate.isNotBlank() -> "PLATE:$cleanPlate"
                else -> "CAR:${order.vehicleMakeModel.trim()}_${order.customerPhone.trim()}"
            }
        }

        return grouped.map { (key, vehicleOrders) ->
            val sorted = vehicleOrders.sortedByDescending { it.startedAt }
            val latest = sorted.first()
            val normPlate = latest.plateNumber.replace("\\s+".toRegex(), "").uppercase()
            val apptsCount = appointments.count {
                normPlate.isNotBlank() && it.plateNumber.replace("\\s+".toRegex(), "").uppercase() == normPlate
            }
            val totalSpent = sorted.sumOf { o ->
                val tasks = TaskItemsCodec.decode(o.partsJson)
                InvoiceCalculator.calculate(
                    tasks = tasks,
                    laborCost = o.laborCost,
                    discountAmount = o.discountAmount,
                    taxRatePercent = o.taxRatePercent,
                    paidAmount = o.paidAmount
                ).grandTotal
            }
            VehicleHistoryGroup(
                normalizedKey = key,
                plateNumber = latest.plateNumber,
                vinNumber = sorted.firstOrNull { it.vinNumber.isNotBlank() }?.vinNumber ?: "",
                vehicleMakeModel = latest.vehicleMakeModel,
                customerName = latest.customerName,
                customerPhone = latest.customerPhone,
                orders = sorted,
                appointmentsCount = apptsCount,
                totalSpent = totalSpent,
                latestMileageKm = latest.mileageKm,
                nextServiceKm = latest.nextServiceKm,
                odometerUnit = latest.odometerUnit
            )
        }.sortedByDescending { it.orders.first().startedAt }
    }

    private data class CoreSnapshot(
        val appointments: List<AppointmentEntity>,
        val orders: List<RepairOrderEntity>,
        val logs: List<com.example.data.local.SyncLogEntity>,
        val settings: WorkshopSettings,
        val now: Long
    )

    private data class OpsSnapshot(
        val customers: List<CustomerEntity>,
        val vehicles: List<VehicleEntity>,
        val parts: List<InventoryPartEntity>,
        val packages: List<ServicePackageEntity>,
        val technicians: List<TechnicianEntity>,
        val expenses: List<ExpenseEntity>,
        val staffMembers: List<StaffMemberEntity>
    )

    private data class FilterSnapshot(
        val appointmentQuery: String,
        val appointmentFilter: AppointmentStatus?,
        val repairQuery: String,
        val repairFilter: RepairStage?,
        val orderTypeFilter: OrderType,
        val vehicleQuery: String
    )

    private data class AuthAndBusySnapshot(
        val sessionUnlocked: Boolean,
        val lockError: String?,
        val preview: com.example.sync.SyncPreviewSummary?,
        val busy: Boolean
    )
}
