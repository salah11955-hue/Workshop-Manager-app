package com.example.ui

import android.content.Intent
import com.example.data.local.AppointmentEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.SyncLogEntity
import com.example.model.AppointmentStatus
import com.example.model.RepairStage
import com.example.model.WorkshopSettings
import com.example.sync.SyncPreviewSummary

enum class WorkshopTab(val route: String) {
    DASHBOARD("dashboard"),
    BAYS("bays"),
    APPOINTMENTS("appointments"),
    REPAIRS("repairs"),
    SYNC("sync")
}

data class WorkshopDashboardStats(
    val activeRepairsCount: Int = 0,
    val readyForPickupCount: Int = 0,
    val waitingPartsCount: Int = 0,
    val todayAppointmentsCount: Int = 0,
    val urgentRepairsCount: Int = 0
)

data class BayOccupancyItem(
    val bayName: String,
    val activeOrders: List<RepairOrderEntity>
) {
    val isOccupied: Boolean get() = activeOrders.isNotEmpty()
}

data class RevenueAnalytics(
    val todayBilledTotal: Double = 0.0,
    val todayCollectedTotal: Double = 0.0,
    val monthBilledTotal: Double = 0.0,
    val monthCollectedTotal: Double = 0.0,
    val totalPendingReceivables: Double = 0.0,
    val paidOrdersCount: Int = 0,
    val unpaidOrPartialCount: Int = 0
)

data class VehicleHistoryGroup(
    val normalizedKey: String,
    val plateNumber: String,
    val vinNumber: String,
    val vehicleMakeModel: String,
    val customerName: String,
    val customerPhone: String,
    val orders: List<RepairOrderEntity>,
    val appointmentsCount: Int,
    val totalSpent: Double,
    val latestMileageKm: Int,
    val nextServiceKm: Int
)

data class WorkshopUiState(
    val appointments: List<AppointmentEntity> = emptyList(),
    val repairOrders: List<RepairOrderEntity> = emptyList(),
    val syncLogs: List<SyncLogEntity> = emptyList(),
    val settings: WorkshopSettings = WorkshopSettings(),
    val stats: WorkshopDashboardStats = WorkshopDashboardStats(),
    val bayOccupancy: List<BayOccupancyItem> = emptyList(),
    val revenueAnalytics: RevenueAnalytics = RevenueAnalytics(),
    val vehicleHistories: List<VehicleHistoryGroup> = emptyList(),
    val appointmentSearchQuery: String = "",
    val appointmentStatusFilter: AppointmentStatus? = null,
    val repairSearchQuery: String = "",
    val repairStageFilter: RepairStage? = null,
    val vehicleSearchQuery: String = "",
    val pendingSyncPreview: SyncPreviewSummary? = null,
    val nowMillis: Long = System.currentTimeMillis(),
    val isBusy: Boolean = false
)

sealed interface WorkshopUiEvent {
    data class LaunchChooser(val intent: Intent) : WorkshopUiEvent
    data class ShowMessage(val text: String) : WorkshopUiEvent
}
