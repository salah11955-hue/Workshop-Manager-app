package com.example.data.local

import androidx.room.TypeConverter
import com.example.model.AppointmentStatus
import com.example.model.InspectionPhotoItem
import com.example.model.PaymentStatus
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
import com.example.model.SyncDirection
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class Converters {
    @TypeConverter
    fun fromAppointmentStatus(value: AppointmentStatus): String = value.name

    @TypeConverter
    fun toAppointmentStatus(value: String): AppointmentStatus =
        runCatching { AppointmentStatus.valueOf(value) }.getOrDefault(AppointmentStatus.CONFIRMED)

    @TypeConverter
    fun fromRepairStage(value: RepairStage): String = value.name

    @TypeConverter
    fun toRepairStage(value: String): RepairStage =
        runCatching { RepairStage.valueOf(value) }.getOrDefault(RepairStage.INTAKE)

    @TypeConverter
    fun fromRepairPriority(value: RepairPriority): String = value.name

    @TypeConverter
    fun toRepairPriority(value: String): RepairPriority =
        runCatching { RepairPriority.valueOf(value) }.getOrDefault(RepairPriority.NORMAL)

    @TypeConverter
    fun fromPaymentStatus(value: PaymentStatus): String = value.name

    @TypeConverter
    fun toPaymentStatus(value: String): PaymentStatus =
        runCatching { PaymentStatus.valueOf(value) }.getOrDefault(PaymentStatus.UNPAID)

    @TypeConverter
    fun fromSyncDirection(value: SyncDirection): String = value.name

    @TypeConverter
    fun toSyncDirection(value: String): SyncDirection =
        runCatching { SyncDirection.valueOf(value) }.getOrDefault(SyncDirection.EXPORT)
}

object TaskItemsCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val listType = Types.newParameterizedType(List::class.java, RepairTaskItem::class.java)
    private val adapter = moshi.adapter<List<RepairTaskItem>>(listType)

    fun decode(json: String): List<RepairTaskItem> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<RepairTaskItem>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}

object PhotoItemsCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val listType = Types.newParameterizedType(List::class.java, InspectionPhotoItem::class.java)
    private val adapter = moshi.adapter<List<InspectionPhotoItem>>(listType)

    fun decode(json: String): List<InspectionPhotoItem> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<InspectionPhotoItem>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}
