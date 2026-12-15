package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

object SyncState {
    const val PENDING_UPLOAD = "PENDING_UPLOAD"
    const val SYNCED = "SYNCED"
    const val PENDING_DELETE = "PENDING_DELETE"
}

fun newRecordId(prefix: String): String =
    "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

data class SaleLineItem(
    val name: String = "",
    val qty: Double = 1.0,
    val unit: String = "Piece",
    val rate: Double = 0.0,
    val total: Double = qty * rate
)

data class EstimateLineItem(
    val name: String = "",
    val areaSqft: Double = 0.0,
    val rate: Double = 0.0,
    val total: Double = areaSqft * rate
)

@Entity(tableName = "shop_settings")
data class ShopSettingsEntity(
    @PrimaryKey val id: String = "profile",
    val userId: String = "",
    val shopName: String = "Aravalli Steel PVC Furniture",
    val shopLocation: String = "Modasa, Gujarat",
    val shopPhone: String = "",
    val gstNumber: String = "",
    val ownerName: String = "Owner",
    val ownerPinHash: String = "1234",
    val staffEnabled: Boolean = true,
    val language: String = "hi",
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: String = newRecordId("cust"),
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val notes: String = "",
    val openingBalance: Double = 0.0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false,
    val deleted: Boolean = false
)

@Entity(tableName = "sales")
data class SaleEntity(
    @PrimaryKey val id: String = newRecordId("sale"),
    val userId: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val saleDateMillis: Long = System.currentTimeMillis(),
    val items: List<SaleLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val gstPercent: Double = 0.0,
    val gstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAmount: Double = 0.0,
    val paymentMode: String = "CASH",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false,
    val deleted: Boolean = false
)

@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey val id: String = newRecordId("pay"),
    val userId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val saleId: String = "",
    val amount: Double = 0.0,
    val type: String = "RECEIVED", // RECEIVED or GIVEN
    val mode: String = "CASH",     // CASH, UPI, BANK, CHEQUE
    val dateMillis: Long = System.currentTimeMillis(),
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false,
    val deleted: Boolean = false
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String = newRecordId("exp"),
    val userId: String = "",
    val title: String = "",
    val entryType: String = "EXPENSE", // PURCHASE or EXPENSE
    val category: String = "Other",
    val vendorName: String = "",
    val amount: Double = 0.0,
    val paymentMode: String = "CASH",
    val dateMillis: Long = System.currentTimeMillis(),
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false,
    val deleted: Boolean = false
)

@Entity(tableName = "staff")
data class StaffEntity(
    @PrimaryKey val id: String = newRecordId("stf"),
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val role: String = "Fitter",
    val dailyWage: Double = 0.0,
    val monthlySalary: Double = 0.0,
    val active: Boolean = true,
    val joinedDateMillis: Long = System.currentTimeMillis(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false,
    val deleted: Boolean = false
)

@Entity(tableName = "attendance")
data class AttendanceEntity(
    @PrimaryKey val id: String = newRecordId("att"),
    val userId: String = "",
    val staffId: String = "",
    val staffName: String = "",
    val dateKey: String = "", // yyyy-MM-dd
    val status: String = "PRESENT", // PRESENT, HALF_DAY, ABSENT, LEAVE
    val overtimeHours: Double = 0.0,
    val advancePaid: Double = 0.0,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false,
    val deleted: Boolean = false
)

@Entity(tableName = "carpenter_works")
data class CarpenterWorkEntity(
    @PrimaryKey val id: String = newRecordId("crp"),
    val userId: String = "",
    val carpenterName: String = "",
    val phone: String = "",
    val customerName: String = "",
    val workDescription: String = "",
    val workType: String = "SQFT", // SQFT, FIXED, DAILY
    val quantityOrSqft: Double = 0.0,
    val rate: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dateMillis: Long = System.currentTimeMillis(),
    val status: String = "IN_PROGRESS", // IN_PROGRESS, COMPLETED
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false,
    val deleted: Boolean = false
)

@Entity(tableName = "measurements")
data class MeasurementEntity(
    @PrimaryKey val id: String = newRecordId("msr"),
    val userId: String = "",
    val category: String = "STEEL_RAILING", // STEEL_RAILING or ALUMINIUM_GLASS_BALCONY
    val customerName: String = "",
    val customerPhone: String = "",
    val siteLocation: String = "",
    val materialSpec: String = "",
    val lengthFt: Double = 0.0,
    val heightFt: Double = 3.0,
    val quantity: Int = 1,
    val totalAreaOrRft: Double = 0.0,
    val rate: Double = 0.0,
    val extraCharges: Double = 0.0,
    val totalAmount: Double = 0.0,
    val dateMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false,
    val deleted: Boolean = false
)

@Entity(tableName = "catalog_items")
data class CatalogItemEntity(
    @PrimaryKey val id: String = newRecordId("cat"),
    val userId: String = "",
    val name: String = "",
    val category: String = "PVC Kitchen",
    val finish: String = "",
    val dimensions: String = "",
    val pricePerUnit: Double = 0.0,
    val unit: String = "Sq.Ft",
    val imageKey: String = "kitchen",
    val description: String = "",
    val inStock: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false,
    val deleted: Boolean = false
)

@Entity(tableName = "interior_estimates")
data class InteriorEstimateEntity(
    @PrimaryKey val id: String = newRecordId("est"),
    val userId: String = "",
    val estimateNumber: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val projectType: String = "MODULAR_KITCHEN", // MODULAR_KITCHEN, FULL_INTERIOR, WARDROBE_TV
    val layoutType: String = "L-Shape",
    val materialGrade: String = "18mm Waterproof PVC",
    val items: List<EstimateLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val gstPercent: Double = 18.0,
    val totalAmount: Double = 0.0,
    val dateMillis: Long = System.currentTimeMillis(),
    val status: String = "DRAFT", // DRAFT, APPROVED, CONVERTED
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncStatus: String = SyncState.PENDING_UPLOAD,
    val syncedRemotely: Boolean = false,
    val deleted: Boolean = false
)
