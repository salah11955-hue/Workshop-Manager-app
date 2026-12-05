package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppointmentDao {
    @Query("SELECT * FROM appointments WHERE isDeleted = 0 ORDER BY scheduledAtMillis ASC")
    fun observeActiveAppointments(): Flow<List<AppointmentEntity>>

    @Query("SELECT * FROM appointments")
    suspend fun getAllIncludingDeleted(): List<AppointmentEntity>

    @Query("SELECT * FROM appointments WHERE syncUuid = :uuid LIMIT 1")
    suspend fun getBySyncUuid(uuid: String): AppointmentEntity?

    @Query("SELECT * FROM appointments WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AppointmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: AppointmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<AppointmentEntity>)

    @Update
    suspend fun update(entity: AppointmentEntity)

    @Query("UPDATE appointments SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteById(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM appointments")
    suspend fun deleteAllHard()
}

@Dao
interface RepairOrderDao {
    @Query("SELECT * FROM repair_orders WHERE isDeleted = 0 ORDER BY stageUpdatedAt DESC")
    fun observeActiveRepairOrders(): Flow<List<RepairOrderEntity>>

    @Query("SELECT * FROM repair_orders")
    suspend fun getAllIncludingDeleted(): List<RepairOrderEntity>

    @Query("SELECT orderCode FROM repair_orders")
    suspend fun getAllOrderCodes(): List<String>

    @Query("SELECT * FROM repair_orders WHERE syncUuid = :uuid LIMIT 1")
    suspend fun getBySyncUuid(uuid: String): RepairOrderEntity?

    @Query("SELECT * FROM repair_orders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RepairOrderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: RepairOrderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<RepairOrderEntity>)

    @Update
    suspend fun update(entity: RepairOrderEntity)

    @Query("UPDATE repair_orders SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteById(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM repair_orders")
    suspend fun deleteAllHard()

    @Transaction
    suspend fun replaceAllData(
        appointments: List<AppointmentEntity>,
        repairOrders: List<RepairOrderEntity>,
        customers: List<CustomerEntity>,
        vehicles: List<VehicleEntity>,
        inventoryParts: List<InventoryPartEntity>,
        servicePackages: List<ServicePackageEntity>,
        technicians: List<TechnicianEntity>,
        expenses: List<ExpenseEntity>,
        staffMembers: List<StaffMemberEntity>,
        appointmentDao: AppointmentDao,
        customerDao: CustomerDao,
        vehicleDao: VehicleDao,
        inventoryPartDao: InventoryPartDao,
        servicePackageDao: ServicePackageDao,
        technicianDao: TechnicianDao,
        expenseDao: ExpenseDao,
        staffMemberDao: StaffMemberDao
    ) {
        appointmentDao.deleteAllHard()
        deleteAllHard()
        customerDao.deleteAllHard()
        vehicleDao.deleteAllHard()
        inventoryPartDao.deleteAllHard()
        servicePackageDao.deleteAllHard()
        technicianDao.deleteAllHard()
        expenseDao.deleteAllHard()
        staffMemberDao.deleteAllHard()

        if (appointments.isNotEmpty()) appointmentDao.insertAll(appointments)
        if (repairOrders.isNotEmpty()) insertAll(repairOrders)
        if (customers.isNotEmpty()) customerDao.insertAll(customers)
        if (vehicles.isNotEmpty()) vehicleDao.insertAll(vehicles)
        if (inventoryParts.isNotEmpty()) inventoryPartDao.insertAll(inventoryParts)
        if (servicePackages.isNotEmpty()) servicePackageDao.insertAll(servicePackages)
        if (technicians.isNotEmpty()) technicianDao.insertAll(technicians)
        if (expenses.isNotEmpty()) expenseDao.insertAll(expenses)
        if (staffMembers.isNotEmpty()) staffMemberDao.insertAll(staffMembers)
    }
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    fun observeActiveCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers")
    suspend fun getAllIncludingDeleted(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE syncUuid = :uuid LIMIT 1")
    suspend fun getBySyncUuid(uuid: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE isDeleted = 0 AND phone = :phone LIMIT 1")
    suspend fun findByPhone(phone: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE isDeleted = 0 AND name = :name LIMIT 1")
    suspend fun findByName(name: String): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: CustomerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<CustomerEntity>)

    @Query("UPDATE customers SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteById(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM customers")
    suspend fun deleteAllHard()
}

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    fun observeActiveVehicles(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles")
    suspend fun getAllIncludingDeleted(): List<VehicleEntity>

    @Query("SELECT * FROM vehicles WHERE syncUuid = :uuid LIMIT 1")
    suspend fun getBySyncUuid(uuid: String): VehicleEntity?

    @Query("SELECT * FROM vehicles WHERE isDeleted = 0 AND vinNumber != '' AND UPPER(vinNumber) = UPPER(:vin) LIMIT 1")
    suspend fun findByVin(vin: String): VehicleEntity?

    @Query("SELECT * FROM vehicles WHERE isDeleted = 0 AND plateNumber != '' AND REPLACE(UPPER(plateNumber), ' ', '') = :normalizedPlate LIMIT 1")
    suspend fun findByNormalizedPlate(normalizedPlate: String): VehicleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: VehicleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<VehicleEntity>)

    @Query("UPDATE vehicles SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteById(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM vehicles")
    suspend fun deleteAllHard()
}

@Dao
interface InventoryPartDao {
    @Query("SELECT * FROM inventory_parts WHERE isDeleted = 0 ORDER BY name ASC")
    fun observeActiveParts(): Flow<List<InventoryPartEntity>>

    @Query("SELECT * FROM inventory_parts")
    suspend fun getAllIncludingDeleted(): List<InventoryPartEntity>

    @Query("SELECT * FROM inventory_parts WHERE syncUuid = :uuid LIMIT 1")
    suspend fun getBySyncUuid(uuid: String): InventoryPartEntity?

    @Query("SELECT * FROM inventory_parts WHERE isDeleted = 0 AND UPPER(partNumber) = UPPER(:partNumber) LIMIT 1")
    suspend fun findByPartNumber(partNumber: String): InventoryPartEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: InventoryPartEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<InventoryPartEntity>)

    @Query("UPDATE inventory_parts SET quantityOnHand = MAX(0, quantityOnHand + :delta), updatedAt = :now WHERE syncUuid = :uuid")
    suspend fun adjustStock(uuid: String, delta: Int, now: Long = System.currentTimeMillis())

    @Query("UPDATE inventory_parts SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteById(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM inventory_parts")
    suspend fun deleteAllHard()
}

@Dao
interface ServicePackageDao {
    @Query("SELECT * FROM service_packages WHERE isDeleted = 0 ORDER BY title ASC")
    fun observeActivePackages(): Flow<List<ServicePackageEntity>>

    @Query("SELECT * FROM service_packages")
    suspend fun getAllIncludingDeleted(): List<ServicePackageEntity>

    @Query("SELECT * FROM service_packages WHERE syncUuid = :uuid LIMIT 1")
    suspend fun getBySyncUuid(uuid: String): ServicePackageEntity?

    @Query("SELECT * FROM service_packages WHERE isDeleted = 0 AND title = :title LIMIT 1")
    suspend fun findByTitle(title: String): ServicePackageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: ServicePackageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ServicePackageEntity>)

    @Query("UPDATE service_packages SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteById(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM service_packages")
    suspend fun deleteAllHard()
}

@Dao
interface TechnicianDao {
    @Query("SELECT * FROM technicians WHERE isDeleted = 0 ORDER BY name ASC")
    fun observeActiveTechnicians(): Flow<List<TechnicianEntity>>

    @Query("SELECT * FROM technicians")
    suspend fun getAllIncludingDeleted(): List<TechnicianEntity>

    @Query("SELECT * FROM technicians WHERE syncUuid = :uuid LIMIT 1")
    suspend fun getBySyncUuid(uuid: String): TechnicianEntity?

    @Query("SELECT * FROM technicians WHERE isDeleted = 0 AND name = :name LIMIT 1")
    suspend fun findByName(name: String): TechnicianEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: TechnicianEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<TechnicianEntity>)

    @Query("UPDATE technicians SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteById(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM technicians")
    suspend fun deleteAllHard()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE isDeleted = 0 ORDER BY incurredAt DESC")
    fun observeActiveExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses")
    suspend fun getAllIncludingDeleted(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE syncUuid = :uuid LIMIT 1")
    suspend fun getBySyncUuid(uuid: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ExpenseEntity>)

    @Query("UPDATE expenses SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteById(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM expenses")
    suspend fun deleteAllHard()
}

@Dao
interface StaffMemberDao {
    @Query("SELECT * FROM staff_members WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeActiveStaff(): Flow<List<StaffMemberEntity>>

    @Query("SELECT * FROM staff_members")
    suspend fun getAllIncludingDeleted(): List<StaffMemberEntity>

    @Query("SELECT * FROM staff_members WHERE syncUuid = :uuid LIMIT 1")
    suspend fun getBySyncUuid(uuid: String): StaffMemberEntity?

    @Query("SELECT * FROM staff_members WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): StaffMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entity: StaffMemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<StaffMemberEntity>)

    @Query("UPDATE staff_members SET isSuspended = :suspended, updatedAt = :now WHERE id = :id")
    suspend fun setSuspended(id: Long, suspended: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE staff_members SET password = :newPassword, updatedAt = :now WHERE id = :id")
    suspend fun updatePassword(id: Long, newPassword: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE staff_members SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteById(id: Long, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM staff_members")
    suspend fun deleteAllHard()
}

@Dao
interface SyncLogDao {
    @Query("SELECT * FROM sync_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeRecentLogs(): Flow<List<SyncLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: SyncLogEntity): Long

    @Query("DELETE FROM sync_logs")
    suspend fun clearAll()
}
