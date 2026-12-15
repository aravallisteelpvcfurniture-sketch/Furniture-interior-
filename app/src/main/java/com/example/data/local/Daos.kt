package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ShopSettingsDao {
    @Query("SELECT * FROM shop_settings WHERE userId = :userId LIMIT 1")
    fun observeSettings(userId: String): Flow<ShopSettingsEntity?>

    @Query("SELECT * FROM shop_settings WHERE userId = :userId LIMIT 1")
    suspend fun getSettings(userId: String): ShopSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: ShopSettingsEntity)
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers WHERE userId = :userId AND deleted = 0 ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(userId: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE userId = :userId AND deleted = 0")
    suspend fun getAllActive(userId: String): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(userId: String): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CustomerEntity>)

    @Query("DELETE FROM customers WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface SaleDao {
    @Query("SELECT * FROM sales WHERE userId = :userId AND deleted = 0 ORDER BY saleDateMillis DESC, createdAtMillis DESC")
    fun observeAll(userId: String): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE userId = :userId AND deleted = 0")
    suspend fun getAllActive(userId: String): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SaleEntity?

    @Query("SELECT * FROM sales WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(userId: String): List<SaleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SaleEntity>)

    @Query("DELETE FROM sales WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE userId = :userId AND deleted = 0 ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeAll(userId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE userId = :userId AND deleted = 0")
    suspend fun getAllActive(userId: String): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PaymentEntity?

    @Query("SELECT * FROM payments WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(userId: String): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PaymentEntity>)

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE userId = :userId AND deleted = 0 ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeAll(userId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE userId = :userId AND deleted = 0")
    suspend fun getAllActive(userId: String): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(userId: String): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface StaffDao {
    @Query("SELECT * FROM staff WHERE userId = :userId AND deleted = 0 ORDER BY active DESC, name COLLATE NOCASE ASC")
    fun observeAll(userId: String): Flow<List<StaffEntity>>

    @Query("SELECT * FROM staff WHERE userId = :userId AND deleted = 0")
    suspend fun getAllActive(userId: String): List<StaffEntity>

    @Query("SELECT * FROM staff WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): StaffEntity?

    @Query("SELECT * FROM staff WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(userId: String): List<StaffEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StaffEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<StaffEntity>)

    @Query("DELETE FROM staff WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance WHERE userId = :userId AND deleted = 0 ORDER BY dateKey DESC, staffName ASC")
    fun observeAll(userId: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE userId = :userId AND deleted = 0")
    suspend fun getAllActive(userId: String): List<AttendanceEntity>

    @Query("SELECT * FROM attendance WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AttendanceEntity?

    @Query("SELECT * FROM attendance WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(userId: String): List<AttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AttendanceEntity>)

    @Query("DELETE FROM attendance WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface CarpenterWorkDao {
    @Query("SELECT * FROM carpenter_works WHERE userId = :userId AND deleted = 0 ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeAll(userId: String): Flow<List<CarpenterWorkEntity>>

    @Query("SELECT * FROM carpenter_works WHERE userId = :userId AND deleted = 0")
    suspend fun getAllActive(userId: String): List<CarpenterWorkEntity>

    @Query("SELECT * FROM carpenter_works WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CarpenterWorkEntity?

    @Query("SELECT * FROM carpenter_works WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(userId: String): List<CarpenterWorkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CarpenterWorkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CarpenterWorkEntity>)

    @Query("DELETE FROM carpenter_works WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements WHERE userId = :userId AND deleted = 0 ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeAll(userId: String): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements WHERE userId = :userId AND deleted = 0")
    suspend fun getAllActive(userId: String): List<MeasurementEntity>

    @Query("SELECT * FROM measurements WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MeasurementEntity?

    @Query("SELECT * FROM measurements WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(userId: String): List<MeasurementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MeasurementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<MeasurementEntity>)

    @Query("DELETE FROM measurements WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface CatalogItemDao {
    @Query("SELECT * FROM catalog_items WHERE userId = :userId AND deleted = 0 ORDER BY category ASC, name COLLATE NOCASE ASC")
    fun observeAll(userId: String): Flow<List<CatalogItemEntity>>

    @Query("SELECT * FROM catalog_items WHERE userId = :userId AND deleted = 0")
    suspend fun getAllActive(userId: String): List<CatalogItemEntity>

    @Query("SELECT COUNT(*) FROM catalog_items WHERE userId = :userId")
    suspend fun countForUser(userId: String): Int

    @Query("SELECT * FROM catalog_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CatalogItemEntity?

    @Query("SELECT * FROM catalog_items WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(userId: String): List<CatalogItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CatalogItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CatalogItemEntity>)

    @Query("DELETE FROM catalog_items WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface InteriorEstimateDao {
    @Query("SELECT * FROM interior_estimates WHERE userId = :userId AND deleted = 0 ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeAll(userId: String): Flow<List<InteriorEstimateEntity>>

    @Query("SELECT * FROM interior_estimates WHERE userId = :userId AND deleted = 0")
    suspend fun getAllActive(userId: String): List<InteriorEstimateEntity>

    @Query("SELECT * FROM interior_estimates WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): InteriorEstimateEntity?

    @Query("SELECT * FROM interior_estimates WHERE userId = :userId AND syncStatus != 'SYNCED'")
    suspend fun getPendingSync(userId: String): List<InteriorEstimateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: InteriorEstimateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<InteriorEstimateEntity>)

    @Query("DELETE FROM interior_estimates WHERE id = :id")
    suspend fun hardDelete(id: String)
}
