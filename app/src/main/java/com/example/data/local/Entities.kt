package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.AppointmentStatus
import com.example.model.PaymentStatus
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.SyncDirection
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
    // v2 fields: vehicle history, warranty, inspection photos, invoice & payment
    val vinNumber: String = "",
    val mileageKm: Int = 0,
    val nextServiceKm: Int = 0,
    val warrantyDays: Int = 30,
    val photosJson: String = "[]",
    val discountAmount: Double = 0.0,
    val taxRatePercent: Double = 15.0,
    val paidAmount: Double = 0.0,
    val paymentStatus: PaymentStatus = PaymentStatus.UNPAID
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
