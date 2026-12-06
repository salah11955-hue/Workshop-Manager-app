package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.AppointmentStatus
import com.example.model.DistanceUnit
import com.example.model.ExpenseCategory
import com.example.model.OrderType
import com.example.model.PaymentStatus
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.SyncDirection
import com.example.model.UserRole
import java.util.UUID

@Entity(
    tableName = "appointments",
    indices = [Index(value = ["syncUuid"], unique = true)]
)
data class AppointmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncUuid: String = UUID.randomUUID().toString(),
    val customerName: String,
    val customerPhone: String,
    val vehicleMakeModel: String,
    val plateNumber: String,
    val serviceType: String,
    val scheduledAtMillis: Long,
    val status: AppointmentStatus = AppointmentStatus.CONFIRMED,
    val notes: String = "",
    val estimatedCost: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "repair_orders",
    indices = [Index(value = ["syncUuid"], unique = true)]
)
data class RepairOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncUuid: String = UUID.randomUUID().toString(),
    val orderCode: String,
    val appointmentUuid: String? = null,
    val customerName: String,
    val customerPhone: String,
    val vehicleMakeModel: String,
    val plateNumber: String,
    val bayNumber: String = "رافعة 1",
    val technicianName: String = "",
    val stage: RepairStage = RepairStage.INTAKE,
    val priority: RepairPriority = RepairPriority.NORMAL,
    val issueSummary: String,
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
    val photosJson: String = "[]",
    val discountAmount: Double = 0.0,
    val taxRatePercent: Double = 15.0,
    val paidAmount: Double = 0.0,
    val paymentStatus: PaymentStatus = PaymentStatus.UNPAID,
    // v3 fields: Estimates, DVI, Body Damage Map, Time Clock, Net Profit cost basis
    val orderType: OrderType = OrderType.REPAIR_ORDER,
    val dviJson: String = "[]",
    val damageMarkersJson: String = "[]",
    val activeTimerStartedAt: Long? = null,
    val trackedWorkMillis: Long = 0L,
    val partsCostTotal: Double = 0.0,
    // v5 fields: Odometer unit, multi-payments, DTC fault codes, inspection notes, timer owner/sessions
    val odometerUnit: DistanceUnit = DistanceUnit.KM,
    val paymentsJson: String = "[]",
    val dtcCodesJson: String = "[]",
    val inspectionNotes: String = "",
    val activeTimerStaffName: String = "",
    val timerLogsJson: String = "[]"
)

@Entity(
    tableName = "customers",
    indices = [Index(value = ["syncUuid"], unique = true)]
)
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncUuid: String = UUID.randomUUID().toString(),
    val name: String,
    val phone: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "vehicles",
    indices = [Index(value = ["syncUuid"], unique = true)]
)
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncUuid: String = UUID.randomUUID().toString(),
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

@Entity(
    tableName = "inventory_parts",
    indices = [Index(value = ["syncUuid"], unique = true)]
)
data class InventoryPartEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncUuid: String = UUID.randomUUID().toString(),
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

@Entity(
    tableName = "service_packages",
    indices = [Index(value = ["syncUuid"], unique = true)]
)
data class ServicePackageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncUuid: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val defaultLaborCost: Double = 0.0,
    val itemsJson: String = "[]",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "technicians",
    indices = [Index(value = ["syncUuid"], unique = true)]
)
data class TechnicianEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncUuid: String = UUID.randomUUID().toString(),
    val name: String,
    val specialty: String = "ميكانيكا وكهرباء",
    val phone: String = "",
    val hourlyCost: Double = 0.0,
    val isActive: Boolean = true,
    val photoPath: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "expenses",
    indices = [Index(value = ["syncUuid"], unique = true)]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncUuid: String = UUID.randomUUID().toString(),
    val title: String,
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val amount: Double = 0.0,
    val supplierOrNote: String = "",
    val incurredAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "staff_members",
    indices = [Index(value = ["syncUuid"], unique = true)]
)
data class StaffMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val syncUuid: String = UUID.randomUUID().toString(),
    val fullName: String,
    val phone: String = "",
    val role: UserRole = UserRole.TECHNICIAN,
    val password: String = "",
    val permissionsJson: String = "[]",
    val isSuspended: Boolean = false,
    val photoPath: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)

@Entity(tableName = "sync_logs")
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: SyncDirection,
    val channel: String,
    val peerDeviceName: String,
    val recordsCount: Int,
    val detailsSummary: String,
    val timestamp: Long = System.currentTimeMillis()
)
