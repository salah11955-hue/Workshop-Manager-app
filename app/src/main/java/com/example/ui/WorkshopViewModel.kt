package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AppointmentEntity
import com.example.data.local.PhotoItemsCodec
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.data.preferences.WorkshopPreferences
import com.example.data.repository.WorkshopRepository
import com.example.invoice.InvoicePdfGenerator
import com.example.media.PhotoStorageManager
import com.example.model.AppointmentStatus
import com.example.model.InvoiceCalculator
import com.example.model.PhotoPhase
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
import com.example.model.SyncDirection
import com.example.model.SyncMergeMode
import com.example.model.SyncScope
import com.example.model.WorkshopBays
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
    private val vehicleQuery = MutableStateFlow("")
    private val pendingPreview = MutableStateFlow<com.example.sync.SyncPreviewSummary?>(null)
    private val isBusy = MutableStateFlow(false)
    private val nowTicker = MutableStateFlow(System.currentTimeMillis())

    private val _events = MutableSharedFlow<WorkshopUiEvent>()
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                nowTicker.value = System.currentTimeMillis()
            }
        }
    }

    private val dataFlow = combine(
        repository.activeAppointments,
        repository.activeRepairOrders,
        repository.recentSyncLogs,
        preferences.settingsFlow,
        nowTicker
    ) { appointments, orders, logs, settings, now ->
        DataSnapshot(appointments, orders, logs, settings, now)
    }

    private val filterFlow = combine(
        appointmentQuery,
        appointmentFilter,
        repairQuery,
        repairFilter,
        vehicleQuery
    ) { aQuery, aFilter, rQuery, rFilter, vQuery ->
        FilterSnapshot(aQuery, aFilter, rQuery, rFilter, vQuery)
    }

    val uiState: StateFlow<WorkshopUiState> = combine(
        dataFlow,
        filterFlow,
        pendingPreview,
        isBusy
    ) { data, filters, preview, busy ->
        val stats = WorkshopDashboardStats(
            activeRepairsCount = data.orders.count { it.stage.isActiveInBay() },
            readyForPickupCount = data.orders.count { it.stage == RepairStage.READY },
            waitingPartsCount = data.orders.count { it.stage == RepairStage.WAITING_PARTS },
            todayAppointmentsCount = data.appointments.count {
                it.status != AppointmentStatus.CANCELLED &&
                    ArabicFormatters.isSameDay(it.scheduledAtMillis, data.now)
            },
            urgentRepairsCount = data.orders.count {
                it.stage.isActiveInBay() && it.priority == RepairPriority.URGENT
            }
        )

        val bayOccupancy = buildBayOccupancy(data.orders)
        val revenueAnalytics = computeRevenueAnalytics(data.orders, data.now)
        val vehicleHistories = buildVehicleHistories(data.orders, data.appointments)

        WorkshopUiState(
            appointments = data.appointments,
            repairOrders = data.orders,
            syncLogs = data.logs,
            settings = data.settings,
            stats = stats,
            bayOccupancy = bayOccupancy,
            revenueAnalytics = revenueAnalytics,
            vehicleHistories = vehicleHistories,
            appointmentSearchQuery = filters.appointmentQuery,
            appointmentStatusFilter = filters.appointmentFilter,
            repairSearchQuery = filters.repairQuery,
            repairStageFilter = filters.repairFilter,
            vehicleSearchQuery = filters.vehicleQuery,
            pendingSyncPreview = preview,
            nowMillis = data.now,
            isBusy = busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WorkshopUiState()
    )

    fun setAppointmentQuery(query: String) {
        appointmentQuery.value = query
    }

    fun setAppointmentFilter(status: AppointmentStatus?) {
        appointmentFilter.value = status
    }

    fun setRepairQuery(query: String) {
        repairQuery.value = query
    }

    fun setRepairFilter(stage: RepairStage?) {
        repairFilter.value = stage
    }

    fun setVehicleQuery(query: String) {
        vehicleQuery.value = query
    }

    fun saveAppointment(appointment: AppointmentEntity) {
        viewModelScope.launch {
            repository.saveAppointment(appointment)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ الموعد بنجاح"))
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
            repository.convertAppointmentToRepairOrder(
                appointment = appointment,
                bayNumber = bayNumber,
                technicianName = technicianName,
                defaultTaxPercent = uiState.value.settings.defaultTaxPercent
            )
            _events.emit(WorkshopUiEvent.ShowMessage("تم فتح أمر إصلاح لسيارة ${appointment.vehicleMakeModel}"))
        }
    }

    fun saveRepairOrder(order: RepairOrderEntity) {
        viewModelScope.launch {
            val withDefaultTax = if (order.id == 0L) {
                order.copy(taxRatePercent = uiState.value.settings.defaultTaxPercent)
            } else {
                order
            }
            repository.saveRepairOrder(withDefaultTax)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ أمر الإصلاح"))
        }
    }

    fun advanceRepairStage(order: RepairOrderEntity) {
        val next = order.stage.nextStage() ?: return
        setRepairStage(order, next)
    }

    fun setRepairStage(order: RepairOrderEntity, stage: RepairStage) {
        viewModelScope.launch {
            repository.updateRepairStage(order, stage)
            nowTicker.value = System.currentTimeMillis()
            _events.emit(WorkshopUiEvent.ShowMessage("تم نقل ${order.vehicleMakeModel} إلى: ${stage.arabicLabel}"))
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

    fun removeTaskItem(order: RepairOrderEntity, taskId: String) {
        viewModelScope.launch {
            val current = TaskItemsCodec.decode(order.partsJson)
            val updated = current.filterNot { it.id == taskId }
            repository.updateRepairTasksAndBilling(order, updated)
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
        warrantyDays: Int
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
                warrantyDays = warrantyDays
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
        }
    }

    fun generateAndShareInvoicePdf(order: RepairOrderEntity) {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val context = getApplication<Application>()
                val settings = uiState.value.settings
                val pdfResult = withContext(Dispatchers.IO) {
                    InvoicePdfGenerator.generateOrderInvoicePdf(
                        context = context,
                        order = order,
                        workshopName = settings.workshopName,
                        currency = settings.currencyLabel,
                        distanceUnit = settings.distanceUnit
                    )
                }
                pdfResult.onSuccess { uri ->
                    val intent = InvoicePdfGenerator.buildSharePdfIntent(
                        context = context,
                        pdfUri = uri,
                        orderCode = order.orderCode,
                        workshopName = settings.workshopName
                    )
                    _events.emit(WorkshopUiEvent.LaunchChooser(intent))
                }.onFailure { err ->
                    _events.emit(WorkshopUiEvent.ShowMessage("تعذر توليد الفاتورة PDF: ${err.message}"))
                }
            } finally {
                isBusy.value = false
            }
        }
    }

    fun deleteRepairOrder(id: Long) {
        viewModelScope.launch {
            repository.deleteRepairOrder(id)
            _events.emit(WorkshopUiEvent.ShowMessage("تم حذف أمر الإصلاح"))
        }
    }

    fun shareCustomerStatus(order: RepairOrderEntity) {
        viewModelScope.launch {
            val s = uiState.value.settings
            val intent = WorkshopSyncManager.buildCustomerStatusShareIntent(
                order = order,
                workshopName = s.workshopName,
                currency = s.currencyLabel,
                distanceUnit = s.distanceUnit
            )
            _events.emit(WorkshopUiEvent.LaunchChooser(intent))
        }
    }

    fun shareSyncViaQuickShareOrBluetooth(scope: SyncScope = SyncScope.FULL) {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val context = getApplication<Application>()
                val settings = uiState.value.settings
                val now = System.currentTimeMillis()
                val allAppts = repository.getAllAppointmentsForSync()
                val allOrders = repository.getAllRepairOrdersForSync()
                val (scopedAppts, scopedOrders) = SyncBundleCodec.filterForScope(
                    scope = scope,
                    appointments = allAppts,
                    orders = allOrders,
                    lastSyncTimestamp = settings.lastSyncTimestamp,
                    nowMillis = now
                )

                val totalRecords = scopedAppts.size + scopedOrders.size
                if (scope == SyncScope.DELTA_SINCE_LAST && totalRecords == 0) {
                    _events.emit(WorkshopUiEvent.ShowMessage("لا توجد تعديلات جديدة منذ آخر مزامنة"))
                    return@launch
                }

                val bundle = WorkshopSyncBundle(
                    syncScope = scope.name,
                    workshopName = settings.workshopName,
                    sourceDevice = settings.deviceLabel,
                    exportedAt = now,
                    appointments = scopedAppts.map { it.toDto() },
                    repairOrders = scopedOrders.map { it.toDto() }
                )

                val uri = withContext(Dispatchers.IO) {
                    WorkshopSyncManager.exportBundleToShareUri(context, bundle)
                }
                repository.logSyncEvent(
                    direction = SyncDirection.EXPORT,
                    channel = "Quick Share / بلوتوث (${scope.arabicLabel})",
                    peerDeviceName = settings.deviceLabel,
                    recordsCount = totalRecords,
                    detailsSummary = "${bundle.appointments.size} موعد، ${bundle.repairOrders.size} أمر إصلاح"
                )
                preferences.recordLastSyncTimestamp(now)
                val chooser = WorkshopSyncManager.buildLocalShareChooserIntent(
                    context = context,
                    fileUri = uri,
                    workshopName = settings.workshopName
                )
                _events.emit(WorkshopUiEvent.LaunchChooser(chooser))
            } catch (e: Exception) {
                _events.emit(WorkshopUiEvent.ShowMessage("تعذر تجهيز ملف المزامنة: ${e.message ?: "خطأ غير معروف"}"))
            } finally {
                isBusy.value = false
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val context = getApplication<Application>()
                val settings = uiState.value.settings
                val now = System.currentTimeMillis()
                val bundle = WorkshopSyncBundle(
                    syncScope = SyncScope.FULL.name,
                    workshopName = settings.workshopName,
                    sourceDevice = settings.deviceLabel,
                    exportedAt = now,
                    appointments = repository.getAllAppointmentsForSync().map { it.toDto() },
                    repairOrders = repository.getAllRepairOrdersForSync().map { it.toDto() }
                )
                val json = SyncBundleCodec.encode(bundle)
                val result = withContext(Dispatchers.IO) {
                    WorkshopSyncManager.writeTextToUri(context, uri, json)
                }
                result.onSuccess {
                    val count = bundle.appointments.size + bundle.repairOrders.size
                    repository.logSyncEvent(
                        direction = SyncDirection.EXPORT,
                        channel = "حفظ نسخة محلية",
                        peerDeviceName = settings.deviceLabel,
                        recordsCount = count,
                        detailsSummary = "نسخة JSON (${bundle.appointments.size} موعد، ${bundle.repairOrders.size} إصلاح)"
                    )
                    preferences.recordLastSyncTimestamp(now)
                    _events.emit(WorkshopUiEvent.ShowMessage("تم حفظ النسخة الاحتياطية بنجاح"))
                }.onFailure { err ->
                    _events.emit(WorkshopUiEvent.ShowMessage("فشل الحفظ: ${err.message}"))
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
                val context = getApplication<Application>()
                val settings = uiState.value.settings
                val appointments = repository.getAllAppointmentsForSync()
                val orders = repository.getAllRepairOrdersForSync()
                val csv = SyncBundleCodec.buildCsvReport(appointments, orders, settings.currencyLabel)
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
                    val preview = SyncBundleCodec.analyzeDiff(
                        bundle = bundle,
                        localAppointments = localAppts,
                        localOrders = localOrders,
                        channelLabel = channelLabel
                    )
                    pendingPreview.value = preview
                }.onFailure { err ->
                    _events.emit(
                        WorkshopUiEvent.ShowMessage(
                            "الملف غير صالح للمزامنة: ${err.message ?: "تنسيق غير مدعوم"}"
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
                when (mode) {
                    SyncMergeMode.SMART_LATEST_WINS -> {
                        val localApptMap = repository.getAllAppointmentsForSync().associateBy { it.syncUuid }
                        val localOrderMap = repository.getAllRepairOrdersForSync().associateBy { it.syncUuid }

                        for (dto in bundle.appointments) {
                            val local = localApptMap[dto.syncUuid]
                            if (local == null) {
                                if (!dto.isDeleted) {
                                    repository.upsertAppointmentBySyncUuid(dto.toEntity())
                                    appliedCount++
                                }
                            } else if (dto.updatedAt > local.updatedAt) {
                                repository.upsertAppointmentBySyncUuid(dto.toEntity())
                                appliedCount++
                            }
                        }

                        for (dto in bundle.repairOrders) {
                            val local = localOrderMap[dto.syncUuid]
                            if (local == null) {
                                if (!dto.isDeleted) {
                                    repository.upsertRepairOrderBySyncUuid(dto.toEntity())
                                    appliedCount++
                                }
                            } else if (dto.updatedAt > local.updatedAt) {
                                repository.upsertRepairOrderBySyncUuid(dto.toEntity())
                                appliedCount++
                            }
                        }
                    }
                    SyncMergeMode.REPLACE_ALL -> {
                        val appts = bundle.appointments.map { it.toEntity() }
                        val orders = bundle.repairOrders.map { it.toEntity() }
                        repository.replaceAllFromSync(appts, orders)
                        appliedCount = appts.count { !it.isDeleted } + orders.count { !it.isDeleted }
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
            _events.emit(WorkshopUiEvent.ShowMessage("تمت إضافة بيانات ورشة تجريبية"))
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

    private fun computeRevenueAnalytics(orders: List<RepairOrderEntity>, nowMillis: Long): RevenueAnalytics {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentYear = cal.get(Calendar.YEAR)
        val currentMonth = cal.get(Calendar.MONTH)

        var todayBilled = 0.0
        var todayCollected = 0.0
        var monthBilled = 0.0
        var monthCollected = 0.0
        var receivables = 0.0
        var paidCount = 0
        var unpaidOrPartial = 0

        for (order in orders) {
            val tasks = TaskItemsCodec.decode(order.partsJson)
            val totals = InvoiceCalculator.calculate(
                tasks = tasks,
                laborCost = order.laborCost,
                discountAmount = order.discountAmount,
                taxRatePercent = order.taxRatePercent,
                paidAmount = order.paidAmount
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
            }

            receivables += totals.remainingAmount
            if (totals.remainingAmount <= 0.01 && totals.grandTotal > 0.0) {
                paidCount++
            } else if (totals.remainingAmount > 0.01) {
                unpaidOrPartial++
            }
        }

        return RevenueAnalytics(
            todayBilledTotal = todayBilled,
            todayCollectedTotal = todayCollected,
            monthBilledTotal = monthBilled,
            monthCollectedTotal = monthCollected,
            totalPendingReceivables = receivables,
            paidOrdersCount = paidCount,
            unpaidOrPartialCount = unpaidOrPartial
        )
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
                latestMileageKm = sorted.maxOf { it.mileageKm },
                nextServiceKm = latest.nextServiceKm
            )
        }.sortedByDescending { it.orders.first().startedAt }
    }

    private data class DataSnapshot(
        val appointments: List<AppointmentEntity>,
        val orders: List<RepairOrderEntity>,
        val logs: List<com.example.data.local.SyncLogEntity>,
        val settings: WorkshopSettings,
        val now: Long
    )

    private data class FilterSnapshot(
        val appointmentQuery: String,
        val appointmentFilter: AppointmentStatus?,
        val repairQuery: String,
        val repairFilter: RepairStage?,
        val vehicleQuery: String
    )
}
