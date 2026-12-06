package com.example.ui

import android.content.Intent
import com.example.data.local.AppointmentEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryPartEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ServicePackageEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.TechnicianEntity
import com.example.data.local.VehicleEntity
import com.example.model.AppointmentStatus
import com.example.model.DistanceUnit
import com.example.model.OrderType
import com.example.model.RepairStage
import com.example.model.UserRole
import com.example.model.WorkshopPermission
import com.example.model.WorkshopSettings
import com.example.sync.SyncPreviewSummary

enum class WorkshopTab(val route: String) {
    DASHBOARD("dashboard"),
    BAYS("bays"),
    APPOINTMENTS("appointments"),
    REPAIRS("repairs"),
    FINANCE("finance"),
    SYNC("sync")
}

enum class OpsSection(val arabicLabel: String) {
    BAYS_AND_PROFIT("الرافعات والمركبات"),
    CUSTOMERS_CRM("العملاء والمركبات"),
    INVENTORY_PACKAGES("المخزون والباقات"),
    TEAM_EXPENSES("فريق الفنيين")
}

data class WorkshopDashboardStats(
    val activeRepairsCount: Int = 0,
    val openEstimatesCount: Int = 0,
    val readyForPickupCount: Int = 0,
    val waitingPartsCount: Int = 0,
    val todayAppointmentsCount: Int = 0,
    val urgentRepairsCount: Int = 0,
    val lowStockPartsCount: Int = 0,
    val dueRemindersCount: Int = 0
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
    val monthPartsCost: Double = 0.0,
    val monthExpenses: Double = 0.0,
    val monthNetProfit: Double = 0.0,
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
    val nextServiceKm: Int,
    val odometerUnit: DistanceUnit = DistanceUnit.KM
)

data class MaintenanceReminderItem(
    val id: String,
    val customerName: String,
    val customerPhone: String,
    val vehicleMakeModel: String,
    val plateNumber: String,
    val title: String,
    val subtitle: String,
    val isUrgent: Boolean
)

data class WorkshopUiState(
    val appointments: List<AppointmentEntity> = emptyList(),
    val repairOrders: List<RepairOrderEntity> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val vehicles: List<VehicleEntity> = emptyList(),
    val inventoryParts: List<InventoryPartEntity> = emptyList(),
    val servicePackages: List<ServicePackageEntity> = emptyList(),
    val technicians: List<TechnicianEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val staffMembers: List<StaffMemberEntity> = emptyList(),
    val syncLogs: List<SyncLogEntity> = emptyList(),
    val settings: WorkshopSettings = WorkshopSettings(),
    val activeStaffMember: StaffMemberEntity? = null,
    val activePermissions: Set<WorkshopPermission> = WorkshopPermission.entries.toSet(),
    val isAppLocked: Boolean = false,
    val lockErrorMessage: String? = null,
    val stats: WorkshopDashboardStats = WorkshopDashboardStats(),
    val bayOccupancy: List<BayOccupancyItem> = emptyList(),
    val revenueAnalytics: RevenueAnalytics = RevenueAnalytics(),
    val vehicleHistories: List<VehicleHistoryGroup> = emptyList(),
    val reminders: List<MaintenanceReminderItem> = emptyList(),
    val appointmentSearchQuery: String = "",
    val appointmentStatusFilter: AppointmentStatus? = null,
    val repairSearchQuery: String = "",
    val repairStageFilter: RepairStage? = null,
    val repairOrderTypeFilter: OrderType = OrderType.REPAIR_ORDER,
    val vehicleSearchQuery: String = "",
    val pendingSyncPreview: SyncPreviewSummary? = null,
    val nowMillis: Long = System.currentTimeMillis(),
    val isBusy: Boolean = false
) {
    fun hasPermission(permission: WorkshopPermission): Boolean = permission in activePermissions

    val isAdminSession: Boolean
        get() = settings.activeRole == UserRole.ADMIN && activeStaffMember == null

    val activeDisplayName: String
        get() = activeStaffMember?.fullName?.takeIf { it.isNotBlank() }
            ?: settings.activeStaffName.takeIf { it.isNotBlank() }
            ?: settings.activeRole.arabicLabel.substringBefore(" (")
}

sealed interface WorkshopUiEvent {
    data class LaunchChooser(val intent: Intent) : WorkshopUiEvent
    data class ShowMessage(val text: String) : WorkshopUiEvent
}
