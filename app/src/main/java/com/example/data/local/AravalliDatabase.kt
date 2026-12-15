package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        ShopSettingsEntity::class,
        CustomerEntity::class,
        SaleEntity::class,
        PaymentEntity::class,
        ExpenseEntity::class,
        StaffEntity::class,
        AttendanceEntity::class,
        CarpenterWorkEntity::class,
        MeasurementEntity::class,
        CatalogItemEntity::class,
        InteriorEstimateEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(AravalliConverters::class)
abstract class AravalliDatabase : RoomDatabase() {
    abstract fun shopSettingsDao(): ShopSettingsDao
    abstract fun customerDao(): CustomerDao
    abstract fun saleDao(): SaleDao
    abstract fun paymentDao(): PaymentDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun staffDao(): StaffDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun carpenterWorkDao(): CarpenterWorkDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun catalogItemDao(): CatalogItemDao
    abstract fun interiorEstimateDao(): InteriorEstimateDao

    companion object {
        @Volatile
        private var INSTANCE: AravalliDatabase? = null

        fun getInstance(context: Context): AravalliDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AravalliDatabase::class.java,
                    "aravalli_xsale_db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
