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

data class WorkshopUiState(
    val appointments: List<AppointmentEntity> = emptyList(),
    val repairOrders: List<RepairOrderEntity> = emptyList(),
    val syncLogs: List<SyncLogEntity> = emptyList(),
    val settings: WorkshopSettings = WorkshopSettings(),
    val stats: WorkshopDashboardStats = WorkshopDashboardStats(),
    val appointmentSearchQuery: String = "",
    val appointmentStatusFilter: AppointmentStatus? = null,
    val repairSearchQuery: String = "",
    val repairStageFilter: RepairStage? = null,
    val pendingSyncPreview: SyncPreviewSummary? = null,
    val nowMillis: Long = System.currentTimeMillis(),
    val isBusy: Boolean = false
)

sealed interface WorkshopUiEvent {
    data class LaunchChooser(val intent: Intent) : WorkshopUiEvent
    data class ShowMessage(val text: String) : WorkshopUiEvent
}
