package com.example.data.local

import androidx.room.TypeConverter
import com.example.model.AppointmentStatus
import com.example.model.DistanceUnit
import com.example.model.DtcCodeItem
import com.example.model.DviCheckItem
import com.example.model.ExpenseCategory
import com.example.model.InspectionPhotoItem
import com.example.model.OrderType
import com.example.model.PaymentRecord
import com.example.model.PaymentStatus
import com.example.model.RepairPriority
import com.example.model.RepairStage
import com.example.model.RepairTaskItem
import com.example.model.ServicePackageItemDto
import com.example.model.SyncDirection
import com.example.model.UserRole
import com.example.model.VehicleDamageMarker
import com.example.model.WorkTimerSession
import com.example.model.WorkshopPermission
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
    fun fromOrderType(value: OrderType): String = value.name

    @TypeConverter
    fun toOrderType(value: String): OrderType =
        runCatching { OrderType.valueOf(value) }.getOrDefault(OrderType.REPAIR_ORDER)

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
    fun fromExpenseCategory(value: ExpenseCategory): String = value.name

    @TypeConverter
    fun toExpenseCategory(value: String): ExpenseCategory =
        runCatching { ExpenseCategory.valueOf(value) }.getOrDefault(ExpenseCategory.OTHER)

    @TypeConverter
    fun fromSyncDirection(value: SyncDirection): String = value.name

    @TypeConverter
    fun toSyncDirection(value: String): SyncDirection =
        runCatching { SyncDirection.valueOf(value) }.getOrDefault(SyncDirection.EXPORT)

    @TypeConverter
    fun fromUserRole(value: UserRole): String = value.name

    @TypeConverter
    fun toUserRole(value: String): UserRole =
        runCatching { UserRole.valueOf(value) }.getOrDefault(UserRole.TECHNICIAN)

    @TypeConverter
    fun fromDistanceUnit(value: DistanceUnit): String = value.name

    @TypeConverter
    fun toDistanceUnit(value: String): DistanceUnit =
        runCatching { DistanceUnit.valueOf(value) }.getOrDefault(DistanceUnit.KM)
}

private object SharedMoshi {
    val instance: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
}

object TaskItemsCodec {
    private val listType = Types.newParameterizedType(List::class.java, RepairTaskItem::class.java)
    private val adapter = SharedMoshi.instance.adapter<List<RepairTaskItem>>(listType).lenient()

    fun decode(json: String): List<RepairTaskItem> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<RepairTaskItem>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}

object PhotoItemsCodec {
    private val listType = Types.newParameterizedType(List::class.java, InspectionPhotoItem::class.java)
    private val adapter = SharedMoshi.instance.adapter<List<InspectionPhotoItem>>(listType).lenient()

    fun decode(json: String): List<InspectionPhotoItem> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<InspectionPhotoItem>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}

object DviItemsCodec {
    private val listType = Types.newParameterizedType(List::class.java, DviCheckItem::class.java)
    private val adapter = SharedMoshi.instance.adapter<List<DviCheckItem>>(listType).lenient()

    fun decode(json: String): List<DviCheckItem> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<DviCheckItem>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}

object DamageMarkersCodec {
    private val listType = Types.newParameterizedType(List::class.java, VehicleDamageMarker::class.java)
    private val adapter = SharedMoshi.instance.adapter<List<VehicleDamageMarker>>(listType).lenient()

    fun decode(json: String): List<VehicleDamageMarker> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<VehicleDamageMarker>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}

object PackageItemsCodec {
    private val listType = Types.newParameterizedType(List::class.java, ServicePackageItemDto::class.java)
    private val adapter = SharedMoshi.instance.adapter<List<ServicePackageItemDto>>(listType).lenient()

    fun decode(json: String): List<ServicePackageItemDto> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<ServicePackageItemDto>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}

object PermissionsCodec {
    private val listType = Types.newParameterizedType(List::class.java, WorkshopPermission::class.java)
    private val adapter = SharedMoshi.instance.adapter<List<WorkshopPermission>>(listType).lenient()

    fun decode(json: String): List<WorkshopPermission> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<WorkshopPermission>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}

object PaymentRecordsCodec {
    private val listType = Types.newParameterizedType(List::class.java, PaymentRecord::class.java)
    private val adapter = SharedMoshi.instance.adapter<List<PaymentRecord>>(listType).lenient()

    fun decode(json: String): List<PaymentRecord> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<PaymentRecord>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}

object DtcCodesCodec {
    private val listType = Types.newParameterizedType(List::class.java, DtcCodeItem::class.java)
    private val adapter = SharedMoshi.instance.adapter<List<DtcCodeItem>>(listType).lenient()

    fun decode(json: String): List<DtcCodeItem> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<DtcCodeItem>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}

object WorkTimerSessionsCodec {
    private val listType = Types.newParameterizedType(List::class.java, WorkTimerSession::class.java)
    private val adapter = SharedMoshi.instance.adapter<List<WorkTimerSession>>(listType).lenient()

    fun decode(json: String): List<WorkTimerSession> {
        if (json.isBlank()) return emptyList()
        return runCatching { adapter.fromJson(json) ?: emptyList() }.getOrDefault(emptyList())
    }

    fun encode(items: List<WorkTimerSession>): String {
        return runCatching { adapter.toJson(items) }.getOrDefault("[]")
    }
}
