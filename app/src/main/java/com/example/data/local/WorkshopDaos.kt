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
        appointmentDao: AppointmentDao
    ) {
        appointmentDao.deleteAllHard()
        deleteAllHard()
        if (appointments.isNotEmpty()) appointmentDao.insertAll(appointments)
        if (repairOrders.isNotEmpty()) insertAll(repairOrders)
    }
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
