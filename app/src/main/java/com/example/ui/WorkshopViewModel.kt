package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AppointmentEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.TaskItemsCodec
import com.example.data.preferences.WorkshopPreferences
import com.example.data.repository.WorkshopRepository
import com.example.model.AppointmentStatus
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
import com.example.model.SyncDirection
import com.example.model.SyncMergeMode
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
import java.util.UUID

class WorkshopViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = WorkshopRepository(database)
    private val preferences = WorkshopPreferences(application)

    private val appointmentQuery = MutableStateFlow("")
    private val appointmentFilter = MutableStateFlow<AppointmentStatus?>(null)
    private val repairQuery = MutableStateFlow("")
    private val repairFilter = MutableStateFlow<RepairStage?>(null)
    private val pendingPreview = MutableStateFlow<com.example.sync.SyncPreviewSummary?>(null)
    private val isBusy = MutableStateFlow(false)
    private val nowTicker = MutableStateFlow(System.currentTimeMillis())

    private val _events = MutableSharedFlow<WorkshopUiEvent>()
    val events = _events.asSharedFlow()

    init {
        // Real-time ticker so repair stage elapsed durations stay accurate on screen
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
        pendingPreview
    ) { aQuery, aFilter, rQuery, rFilter, preview ->
        FilterSnapshot(aQuery, aFilter, rQuery, rFilter, preview)
    }

    val uiState: StateFlow<WorkshopUiState> = combine(
        dataFlow,
        filterFlow,
        isBusy
    ) { data, filters, busy ->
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
        WorkshopUiState(
            appointments = data.appointments,
            repairOrders = data.orders,
            syncLogs = data.logs,
            settings = data.settings,
            stats = stats,
            appointmentSearchQuery = filters.appointmentQuery,
            appointmentStatusFilter = filters.appointmentFilter,
            repairSearchQuery = filters.repairQuery,
            repairStageFilter = filters.repairFilter,
            pendingSyncPreview = filters.pendingPreview,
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
            repository.convertAppointmentToRepairOrder(appointment, bayNumber, technicianName)
            _events.emit(WorkshopUiEvent.ShowMessage("تم فتح أمر إصلاح لسيارة ${appointment.vehicleMakeModel}"))
        }
    }

    fun saveRepairOrder(order: RepairOrderEntity) {
        viewModelScope.launch {
            repository.saveRepairOrder(order)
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
            repository.updateRepairTasks(order, updated)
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
            repository.updateRepairTasks(order, updated)
        }
    }

    fun removeTaskItem(order: RepairOrderEntity, taskId: String) {
        viewModelScope.launch {
            val current = TaskItemsCodec.decode(order.partsJson)
            val updated = current.filterNot { it.id == taskId }
            repository.updateRepairTasks(order, updated)
        }
    }

    fun updateOrderNotesAndLabor(order: RepairOrderEntity, notes: String, laborCost: Double) {
        viewModelScope.launch {
            val current = TaskItemsCodec.decode(order.partsJson)
            repository.updateRepairTasks(order, current, laborCost.coerceAtLeast(0.0), notes)
            _events.emit(WorkshopUiEvent.ShowMessage("تم تحديث التقرير والتكلفة"))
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
                currency = s.currencyLabel
            )
            _events.emit(WorkshopUiEvent.LaunchChooser(intent))
        }
    }

    fun shareSyncViaQuickShareOrBluetooth() {
        viewModelScope.launch {
            isBusy.value = true
            try {
                val context = getApplication<Application>()
                val settings = uiState.value.settings
                val bundle = buildCurrentBundle(settings)
                val uri = withContext(Dispatchers.IO) {
                    WorkshopSyncManager.exportBundleToShareUri(context, bundle)
                }
                val totalRecords = bundle.appointments.size + bundle.repairOrders.size
                repository.logSyncEvent(
                    direction = SyncDirection.EXPORT,
                    channel = "Quick Share / بلوتوث",
                    peerDeviceName = settings.deviceLabel,
                    recordsCount = totalRecords,
                    detailsSummary = "${bundle.appointments.size} موعد، ${bundle.repairOrders.size} أمر إصلاح"
                )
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
                val bundle = buildCurrentBundle(settings)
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

    private suspend fun buildCurrentBundle(settings: WorkshopSettings): WorkshopSyncBundle {
        val appointments = repository.getAllAppointmentsForSync()
        val orders = repository.getAllRepairOrdersForSync()
        return WorkshopSyncBundle(
            workshopName = settings.workshopName,
            sourceDevice = settings.deviceLabel,
            exportedAt = System.currentTimeMillis(),
            appointments = appointments.map { it.toDto() },
            repairOrders = orders.map { it.toDto() }
        )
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
        val pendingPreview: com.example.sync.SyncPreviewSummary?
    )
}
