package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AppointmentEntity::class,
        RepairOrderEntity::class,
        SyncLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appointmentDao(): AppointmentDao
    abstract fun repairOrderDao(): RepairOrderDao
    abstract fun syncLogDao(): SyncLogDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN vinNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN mileageKm INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN nextServiceKm INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN warrantyDays INTEGER NOT NULL DEFAULT 30")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN photosJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN discountAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN taxRatePercent REAL NOT NULL DEFAULT 15.0")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN paidAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN paymentStatus TEXT NOT NULL DEFAULT 'UNPAID'")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "workshop_manager.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
