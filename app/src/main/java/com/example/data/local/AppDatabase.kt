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
        CustomerEntity::class,
        VehicleEntity::class,
        InventoryPartEntity::class,
        ServicePackageEntity::class,
        TechnicianEntity::class,
        ExpenseEntity::class,
        StaffMemberEntity::class,
        SyncLogEntity::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appointmentDao(): AppointmentDao
    abstract fun repairOrderDao(): RepairOrderDao
    abstract fun customerDao(): CustomerDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun inventoryPartDao(): InventoryPartDao
    abstract fun servicePackageDao(): ServicePackageDao
    abstract fun technicianDao(): TechnicianDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun staffMemberDao(): StaffMemberDao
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN orderType TEXT NOT NULL DEFAULT 'REPAIR_ORDER'")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN dviJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN damageMarkersJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN activeTimerStartedAt INTEGER")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN trackedWorkMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN partsCostTotal REAL NOT NULL DEFAULT 0.0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS customers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        syncUuid TEXT NOT NULL,
                        name TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_customers_syncUuid ON customers(syncUuid)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vehicles (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        syncUuid TEXT NOT NULL,
                        customerSyncUuid TEXT NOT NULL,
                        makeModel TEXT NOT NULL,
                        plateNumber TEXT NOT NULL,
                        vinNumber TEXT NOT NULL,
                        modelYear INTEGER NOT NULL,
                        lastMileageKm INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vehicles_syncUuid ON vehicles(syncUuid)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS inventory_parts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        syncUuid TEXT NOT NULL,
                        partNumber TEXT NOT NULL,
                        name TEXT NOT NULL,
                        brand TEXT NOT NULL,
                        category TEXT NOT NULL,
                        quantityOnHand INTEGER NOT NULL,
                        minStockLevel INTEGER NOT NULL,
                        costPrice REAL NOT NULL,
                        sellingPrice REAL NOT NULL,
                        supplierName TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_inventory_parts_syncUuid ON inventory_parts(syncUuid)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS service_packages (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        syncUuid TEXT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        defaultLaborCost REAL NOT NULL,
                        itemsJson TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_service_packages_syncUuid ON service_packages(syncUuid)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS technicians (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        syncUuid TEXT NOT NULL,
                        name TEXT NOT NULL,
                        specialty TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        hourlyCost REAL NOT NULL,
                        isActive INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_technicians_syncUuid ON technicians(syncUuid)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS expenses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        syncUuid TEXT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        amount REAL NOT NULL,
                        supplierOrNote TEXT NOT NULL,
                        incurredAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_expenses_syncUuid ON expenses(syncUuid)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS staff_members (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        syncUuid TEXT NOT NULL,
                        fullName TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        role TEXT NOT NULL,
                        password TEXT NOT NULL,
                        permissionsJson TEXT NOT NULL,
                        isSuspended INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_staff_members_syncUuid ON staff_members(syncUuid)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN odometerUnit TEXT NOT NULL DEFAULT 'KM'")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN paymentsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN dtcCodesJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN inspectionNotes TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN activeTimerStaffName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE repair_orders ADD COLUMN timerLogsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE technicians ADD COLUMN photoPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE staff_members ADD COLUMN photoPath TEXT NOT NULL DEFAULT ''")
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
