package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.data.local.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

data class SyncStatusUi(
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val pendingCount: Int = 0,
    val lastSyncedAtMillis: Long = 0L,
    val lastError: String? = null,
    val isCloudEnabled: Boolean = true
)

private const val FALLBACK_FIRESTORE_DB_ID =
    "ai-studio-android-aravalli-c62cc3d0-fc67-41ab-ad7e-cc674a3e1350"

private fun resolveFirestoreDatabaseId(appContext: Context): String {
    val resId = appContext.resources.getIdentifier(
        "firestore_database_id",
        "string",
        appContext.packageName
    )
    return if (resId != 0) {
        appContext.getString(resId).ifBlank { FALLBACK_FIRESTORE_DB_ID }
    } else {
        FALLBACK_FIRESTORE_DB_ID
    }
}

class FirestoreSyncManager(
    private val context: Context,
    private val database: AravalliDatabase,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, database: AravalliDatabase) : this(
        context = context.applicationContext,
        database = database,
        firestore = FirebaseFirestore.getInstance(resolveFirestoreDatabaseId(context.applicationContext))
    )

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val listenerJobs = mutableListOf<Job>()
    private var activeUserId: String? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val _syncStatus = MutableStateFlow(SyncStatusUi(isOnline = checkNetworkOnline()))
    val syncStatus: StateFlow<SyncStatusUi> = _syncStatus.asStateFlow()

    private fun checkNetworkOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun startSyncForUser(userId: String) {
        if (userId.isBlank()) return
        if (activeUserId == userId && listenerJobs.isNotEmpty()) return
        stopSync()
        activeUserId = userId
        registerConnectivityMonitor(userId)
        attachRealtimeListeners(userId)
        triggerSync(userId)
    }

    fun stopSync() {
        listenerJobs.forEach { it.cancel() }
        listenerJobs.clear()
        unregisterConnectivityMonitor()
        activeUserId = null
    }

    private fun registerConnectivityMonitor(userId: String) {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _syncStatus.value = _syncStatus.value.copy(isOnline = true, lastError = null)
                    triggerSync(userId)
                }

                override fun onLost(network: Network) {
                    _syncStatus.value = _syncStatus.value.copy(isOnline = checkNetworkOnline())
                }
            }
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        } catch (e: Exception) {
            Log.w(TAG, "Connectivity monitor unavailable: ${e.message}")
        }
    }

    private fun unregisterConnectivityMonitor() {
        val cb = networkCallback ?: return
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            cm?.unregisterNetworkCallback(cb)
        } catch (_: Exception) {
        } finally {
            networkCallback = null
        }
    }

    fun triggerSync(userId: String) {
        if (userId.isBlank()) return
        syncScope.launch {
            syncNow(userId)
        }
    }

    suspend fun refreshPendingCount(userId: String): Int {
        if (userId.isBlank()) return 0
        val count = database.customerDao().getPendingSync(userId).size +
            database.saleDao().getPendingSync(userId).size +
            database.paymentDao().getPendingSync(userId).size +
            database.expenseDao().getPendingSync(userId).size +
            database.staffDao().getPendingSync(userId).size +
            database.attendanceDao().getPendingSync(userId).size +
            database.carpenterWorkDao().getPendingSync(userId).size +
            database.measurementDao().getPendingSync(userId).size +
            database.catalogItemDao().getPendingSync(userId).size +
            database.interiorEstimateDao().getPendingSync(userId).size
        _syncStatus.value = _syncStatus.value.copy(pendingCount = count)
        return count
    }

    suspend fun syncNow(userId: String): Result<Unit> = syncMutex.withLock {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            return Result.failure(IllegalStateException("User must be signed in with Google before syncing."))
        }
        val online = checkNetworkOnline()
        val pendingBefore = refreshPendingCount(userId)
        if (!online) {
            _syncStatus.value = _syncStatus.value.copy(isOnline = false, isSyncing = false, pendingCount = pendingBefore)
            return Result.success(Unit)
        }
        _syncStatus.value = _syncStatus.value.copy(isOnline = true, isSyncing = true, lastError = null)
        return try {
            pushShopSettings(userId)
            pushCustomers(userId)
            pushSales(userId)
            pushPayments(userId)
            pushExpenses(userId)
            pushStaff(userId)
            pushAttendance(userId)
            pushCarpenterWorks(userId)
            pushMeasurements(userId)
            pushCatalogItems(userId)
            pushInteriorEstimates(userId)

            val pendingAfter = refreshPendingCount(userId)
            _syncStatus.value = _syncStatus.value.copy(
                isOnline = true,
                isSyncing = false,
                pendingCount = pendingAfter,
                lastSyncedAtMillis = System.currentTimeMillis(),
                lastError = null
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId")
            val pendingAfter = refreshPendingCount(userId)
            _syncStatus.value = _syncStatus.value.copy(
                isSyncing = false,
                pendingCount = pendingAfter,
                lastError = e.localizedMessage ?: "Sync error"
            )
            Result.failure(e)
        }
    }

    private suspend fun upsertRemoteDoc(
        collectionPath: String,
        docId: String,
        syncedRemotely: Boolean,
        createMap: Map<String, Any>,
        updateMap: Map<String, Any>
    ): Boolean {
        val docRef = firestore.collection(collectionPath).document(docId)
        return try {
            if (!syncedRemotely) {
                docRef.set(createMap).await()
            } else {
                try {
                    docRef.update(updateMap).await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(createMap).await()
                    } else {
                        throw e
                    }
                }
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (syncedRemotely) OperationType.UPDATE else OperationType.CREATE, docRef.path)
            false
        }
    }

    private suspend fun deleteRemoteDoc(collectionPath: String, docId: String): Boolean {
        val docRef = firestore.collection(collectionPath).document(docId)
        return try {
            docRef.delete().await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            false
        }
    }

    private suspend fun pushShopSettings(userId: String) {
        val settings = database.shopSettingsDao().getSettings(userId) ?: return
        if (settings.syncStatus == SyncState.SYNCED) return
        val createMap = mapOf(
            "userId" to userId,
            "shopName" to settings.shopName.take(120).ifBlank { "Aravalli Steel PVC Furniture" },
            "shopLocation" to settings.shopLocation.take(200),
            "shopPhone" to settings.shopPhone.take(30),
            "gstNumber" to settings.gstNumber.take(30),
            "ownerName" to settings.ownerName.take(100),
            "ownerPinHash" to settings.ownerPinHash.take(128),
            "staffEnabled" to settings.staffEnabled,
            "language" to if (settings.language == "hi") "hi" else "en",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val updateMap = mapOf(
            "shopName" to settings.shopName.take(120).ifBlank { "Aravalli Steel PVC Furniture" },
            "shopLocation" to settings.shopLocation.take(200),
            "shopPhone" to settings.shopPhone.take(30),
            "gstNumber" to settings.gstNumber.take(30),
            "ownerName" to settings.ownerName.take(100),
            "ownerPinHash" to settings.ownerPinHash.take(128),
            "staffEnabled" to settings.staffEnabled,
            "language" to if (settings.language == "hi") "hi" else "en",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (upsertRemoteDoc("users/$userId/shop_settings", settings.id, settings.syncedRemotely, createMap, updateMap)) {
            database.shopSettingsDao().upsert(settings.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
        }
    }

    private suspend fun pushCustomers(userId: String) {
        val path = "users/$userId/customers"
        database.customerDao().getPendingSync(userId).forEach { row ->
            if (row.deleted || row.syncStatus == SyncState.PENDING_DELETE) {
                if (!row.syncedRemotely || deleteRemoteDoc(path, row.id)) {
                    database.customerDao().hardDelete(row.id)
                }
            } else {
                val createMap = mapOf(
                    "userId" to userId,
                    "name" to row.name.take(120).ifBlank { "Customer" },
                    "phone" to row.phone.take(30),
                    "address" to row.address.take(300),
                    "notes" to row.notes.take(500),
                    "openingBalance" to row.openingBalance,
                    "createdAtMillis" to row.createdAtMillis,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateMap = mapOf(
                    "name" to row.name.take(120).ifBlank { "Customer" },
                    "phone" to row.phone.take(30),
                    "address" to row.address.take(300),
                    "notes" to row.notes.take(500),
                    "openingBalance" to row.openingBalance,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (upsertRemoteDoc(path, row.id, row.syncedRemotely, createMap, updateMap)) {
                    database.customerDao().upsert(row.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
                }
            }
        }
    }

    private suspend fun pushSales(userId: String) {
        val path = "users/$userId/sales"
        database.saleDao().getPendingSync(userId).forEach { row ->
            if (row.deleted || row.syncStatus == SyncState.PENDING_DELETE) {
                if (!row.syncedRemotely || deleteRemoteDoc(path, row.id)) {
                    database.saleDao().hardDelete(row.id)
                }
            } else {
                val itemMaps = row.items.take(50).map { item ->
                    mapOf(
                        "name" to item.name.take(120),
                        "qty" to item.qty,
                        "unit" to item.unit.take(20),
                        "rate" to item.rate,
                        "total" to item.total
                    )
                }
                val mode = if (row.paymentMode in setOf("CASH", "UPI", "BANK", "CREDIT")) row.paymentMode else "CASH"
                val createMap = mapOf(
                    "userId" to userId,
                    "invoiceNumber" to row.invoiceNumber.take(40).ifBlank { "AX-001" },
                    "customerId" to row.customerId.take(128),
                    "customerName" to row.customerName.take(120).ifBlank { "Walk-in" },
                    "customerPhone" to row.customerPhone.take(30),
                    "saleDateMillis" to row.saleDateMillis,
                    "items" to itemMaps,
                    "subtotal" to row.subtotal.coerceAtLeast(0.0),
                    "discount" to row.discount.coerceAtLeast(0.0),
                    "gstPercent" to row.gstPercent.coerceIn(0.0, 100.0),
                    "gstAmount" to row.gstAmount.coerceAtLeast(0.0),
                    "totalAmount" to row.totalAmount.coerceAtLeast(0.0),
                    "paidAmount" to row.paidAmount.coerceAtLeast(0.0),
                    "dueAmount" to row.dueAmount,
                    "paymentMode" to mode,
                    "notes" to row.notes.take(500),
                    "createdAtMillis" to row.createdAtMillis,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateMap = createMap.filterKeys { it != "userId" && it != "createdAtMillis" && it != "createdAt" }
                if (upsertRemoteDoc(path, row.id, row.syncedRemotely, createMap, updateMap)) {
                    database.saleDao().upsert(row.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
                }
            }
        }
    }

    private suspend fun pushPayments(userId: String) {
        val path = "users/$userId/payments"
        database.paymentDao().getPendingSync(userId).forEach { row ->
            if (row.deleted || row.syncStatus == SyncState.PENDING_DELETE) {
                if (!row.syncedRemotely || deleteRemoteDoc(path, row.id)) {
                    database.paymentDao().hardDelete(row.id)
                }
            } else {
                val type = if (row.type in setOf("RECEIVED", "GIVEN")) row.type else "RECEIVED"
                val mode = if (row.mode in setOf("CASH", "UPI", "BANK", "CHEQUE")) row.mode else "CASH"
                val createMap = mapOf(
                    "userId" to userId,
                    "customerId" to row.customerId.take(128).ifBlank { "walkin" },
                    "customerName" to row.customerName.take(120).ifBlank { "Customer" },
                    "saleId" to row.saleId.take(128),
                    "amount" to row.amount.coerceAtLeast(1.0),
                    "type" to type,
                    "mode" to mode,
                    "dateMillis" to row.dateMillis,
                    "note" to row.note.take(500),
                    "createdAtMillis" to row.createdAtMillis,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateMap = createMap.filterKeys { it != "userId" && it != "createdAtMillis" && it != "createdAt" }
                if (upsertRemoteDoc(path, row.id, row.syncedRemotely, createMap, updateMap)) {
                    database.paymentDao().upsert(row.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
                }
            }
        }
    }

    private suspend fun pushExpenses(userId: String) {
        val path = "users/$userId/expenses"
        database.expenseDao().getPendingSync(userId).forEach { row ->
            if (row.deleted || row.syncStatus == SyncState.PENDING_DELETE) {
                if (!row.syncedRemotely || deleteRemoteDoc(path, row.id)) {
                    database.expenseDao().hardDelete(row.id)
                }
            } else {
                val entryType = if (row.entryType in setOf("PURCHASE", "EXPENSE")) row.entryType else "EXPENSE"
                val mode = if (row.paymentMode in setOf("CASH", "UPI", "BANK", "CREDIT")) row.paymentMode else "CASH"
                val createMap = mapOf(
                    "userId" to userId,
                    "title" to row.title.take(150).ifBlank { "Expense" },
                    "entryType" to entryType,
                    "category" to row.category.take(60).ifBlank { "Other" },
                    "vendorName" to row.vendorName.take(120),
                    "amount" to row.amount.coerceAtLeast(1.0),
                    "paymentMode" to mode,
                    "dateMillis" to row.dateMillis,
                    "note" to row.note.take(500),
                    "createdAtMillis" to row.createdAtMillis,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateMap = createMap.filterKeys { it != "userId" && it != "createdAtMillis" && it != "createdAt" }
                if (upsertRemoteDoc(path, row.id, row.syncedRemotely, createMap, updateMap)) {
                    database.expenseDao().upsert(row.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
                }
            }
        }
    }

    private suspend fun pushStaff(userId: String) {
        val path = "users/$userId/staff"
        database.staffDao().getPendingSync(userId).forEach { row ->
            if (row.deleted || row.syncStatus == SyncState.PENDING_DELETE) {
                if (!row.syncedRemotely || deleteRemoteDoc(path, row.id)) {
                    database.staffDao().hardDelete(row.id)
                }
            } else {
                val createMap = mapOf(
                    "userId" to userId,
                    "name" to row.name.take(120).ifBlank { "Staff" },
                    "phone" to row.phone.take(30),
                    "role" to row.role.take(60).ifBlank { "Helper" },
                    "dailyWage" to row.dailyWage.coerceAtLeast(0.0),
                    "monthlySalary" to row.monthlySalary.coerceAtLeast(0.0),
                    "active" to row.active,
                    "joinedDateMillis" to row.joinedDateMillis,
                    "createdAtMillis" to row.createdAtMillis,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateMap = createMap.filterKeys { it != "userId" && it != "createdAtMillis" && it != "createdAt" }
                if (upsertRemoteDoc(path, row.id, row.syncedRemotely, createMap, updateMap)) {
                    database.staffDao().upsert(row.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
                }
            }
        }
    }

    private suspend fun pushAttendance(userId: String) {
        val path = "users/$userId/attendance"
        database.attendanceDao().getPendingSync(userId).forEach { row ->
            if (row.deleted || row.syncStatus == SyncState.PENDING_DELETE) {
                if (!row.syncedRemotely || deleteRemoteDoc(path, row.id)) {
                    database.attendanceDao().hardDelete(row.id)
                }
            } else {
                val status = if (row.status in setOf("PRESENT", "HALF_DAY", "ABSENT", "LEAVE")) row.status else "PRESENT"
                val createMap = mapOf(
                    "userId" to userId,
                    "staffId" to row.staffId.take(128).ifBlank { "unknown" },
                    "staffName" to row.staffName.take(120).ifBlank { "Staff" },
                    "dateKey" to row.dateKey.take(10),
                    "status" to status,
                    "overtimeHours" to row.overtimeHours.coerceIn(0.0, 24.0),
                    "advancePaid" to row.advancePaid.coerceAtLeast(0.0),
                    "note" to row.note.take(300),
                    "createdAtMillis" to row.createdAtMillis,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateMap = mapOf(
                    "staffName" to row.staffName.take(120).ifBlank { "Staff" },
                    "status" to status,
                    "overtimeHours" to row.overtimeHours.coerceIn(0.0, 24.0),
                    "advancePaid" to row.advancePaid.coerceAtLeast(0.0),
                    "note" to row.note.take(300),
                    "updatedAtMillis" to row.updatedAtMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (upsertRemoteDoc(path, row.id, row.syncedRemotely, createMap, updateMap)) {
                    database.attendanceDao().upsert(row.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
                }
            }
        }
    }

    private suspend fun pushCarpenterWorks(userId: String) {
        val path = "users/$userId/carpenter_works"
        database.carpenterWorkDao().getPendingSync(userId).forEach { row ->
            if (row.deleted || row.syncStatus == SyncState.PENDING_DELETE) {
                if (!row.syncedRemotely || deleteRemoteDoc(path, row.id)) {
                    database.carpenterWorkDao().hardDelete(row.id)
                }
            } else {
                val workType = if (row.workType in setOf("SQFT", "FIXED", "DAILY")) row.workType else "SQFT"
                val status = if (row.status in setOf("IN_PROGRESS", "COMPLETED")) row.status else "IN_PROGRESS"
                val createMap = mapOf(
                    "userId" to userId,
                    "carpenterName" to row.carpenterName.take(120).ifBlank { "Carpenter" },
                    "phone" to row.phone.take(30),
                    "customerName" to row.customerName.take(120),
                    "workDescription" to row.workDescription.take(300).ifBlank { "Furniture Work" },
                    "workType" to workType,
                    "quantityOrSqft" to row.quantityOrSqft.coerceAtLeast(0.0),
                    "rate" to row.rate.coerceAtLeast(0.0),
                    "totalAmount" to row.totalAmount.coerceAtLeast(0.0),
                    "paidAmount" to row.paidAmount.coerceAtLeast(0.0),
                    "dateMillis" to row.dateMillis,
                    "status" to status,
                    "note" to row.note.take(500),
                    "createdAtMillis" to row.createdAtMillis,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateMap = createMap.filterKeys { it != "userId" && it != "createdAtMillis" && it != "createdAt" }
                if (upsertRemoteDoc(path, row.id, row.syncedRemotely, createMap, updateMap)) {
                    database.carpenterWorkDao().upsert(row.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
                }
            }
        }
    }

    private suspend fun pushMeasurements(userId: String) {
        val path = "users/$userId/measurements"
        database.measurementDao().getPendingSync(userId).forEach { row ->
            if (row.deleted || row.syncStatus == SyncState.PENDING_DELETE) {
                if (!row.syncedRemotely || deleteRemoteDoc(path, row.id)) {
                    database.measurementDao().hardDelete(row.id)
                }
            } else {
                val cat = if (row.category in setOf("STEEL_RAILING", "ALUMINIUM_GLASS_BALCONY")) row.category else "STEEL_RAILING"
                val createMap = mapOf(
                    "userId" to userId,
                    "category" to cat,
                    "customerName" to row.customerName.take(120).ifBlank { "Customer" },
                    "customerPhone" to row.customerPhone.take(30),
                    "siteLocation" to row.siteLocation.take(200),
                    "materialSpec" to row.materialSpec.take(200).ifBlank { "SS 304" },
                    "lengthFt" to row.lengthFt.coerceAtLeast(0.0),
                    "heightFt" to row.heightFt.coerceAtLeast(0.0),
                    "quantity" to row.quantity.coerceIn(1, 10000),
                    "totalAreaOrRft" to row.totalAreaOrRft.coerceAtLeast(0.0),
                    "rate" to row.rate.coerceAtLeast(0.0),
                    "extraCharges" to row.extraCharges.coerceAtLeast(0.0),
                    "totalAmount" to row.totalAmount.coerceAtLeast(0.0),
                    "dateMillis" to row.dateMillis,
                    "notes" to row.notes.take(500),
                    "createdAtMillis" to row.createdAtMillis,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateMap = createMap.filterKeys { it != "userId" && it != "createdAtMillis" && it != "createdAt" }
                if (upsertRemoteDoc(path, row.id, row.syncedRemotely, createMap, updateMap)) {
                    database.measurementDao().upsert(row.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
                }
            }
        }
    }

    private suspend fun pushCatalogItems(userId: String) {
        val path = "users/$userId/catalog_items"
        database.catalogItemDao().getPendingSync(userId).forEach { row ->
            if (row.deleted || row.syncStatus == SyncState.PENDING_DELETE) {
                if (!row.syncedRemotely || deleteRemoteDoc(path, row.id)) {
                    database.catalogItemDao().hardDelete(row.id)
                }
            } else {
                val createMap = mapOf(
                    "userId" to userId,
                    "name" to row.name.take(120).ifBlank { "PVC Furniture" },
                    "category" to row.category.take(60).ifBlank { "PVC Kitchen" },
                    "finish" to row.finish.take(100),
                    "dimensions" to row.dimensions.take(100),
                    "pricePerUnit" to row.pricePerUnit.coerceAtLeast(0.0),
                    "unit" to row.unit.take(30).ifBlank { "Sq.Ft" },
                    "imageKey" to row.imageKey.take(60),
                    "description" to row.description.take(500),
                    "inStock" to row.inStock,
                    "createdAtMillis" to row.createdAtMillis,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateMap = createMap.filterKeys { it != "userId" && it != "createdAtMillis" && it != "createdAt" }
                if (upsertRemoteDoc(path, row.id, row.syncedRemotely, createMap, updateMap)) {
                    database.catalogItemDao().upsert(row.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
                }
            }
        }
    }

    private suspend fun pushInteriorEstimates(userId: String) {
        val path = "users/$userId/interior_estimates"
        database.interiorEstimateDao().getPendingSync(userId).forEach { row ->
            if (row.deleted || row.syncStatus == SyncState.PENDING_DELETE) {
                if (!row.syncedRemotely || deleteRemoteDoc(path, row.id)) {
                    database.interiorEstimateDao().hardDelete(row.id)
                }
            } else {
                val itemMaps = row.items.take(50).map { item ->
                    mapOf(
                        "name" to item.name.take(120),
                        "areaSqft" to item.areaSqft,
                        "rate" to item.rate,
                        "total" to item.total
                    )
                }
                val projType = if (row.projectType in setOf("MODULAR_KITCHEN", "FULL_INTERIOR", "WARDROBE_TV")) row.projectType else "MODULAR_KITCHEN"
                val status = if (row.status in setOf("DRAFT", "APPROVED", "CONVERTED")) row.status else "DRAFT"
                val createMap = mapOf(
                    "userId" to userId,
                    "estimateNumber" to row.estimateNumber.take(40).ifBlank { "EST-001" },
                    "customerName" to row.customerName.take(120).ifBlank { "Customer" },
                    "customerPhone" to row.customerPhone.take(30),
                    "projectType" to projType,
                    "layoutType" to row.layoutType.take(60),
                    "materialGrade" to row.materialGrade.take(100),
                    "items" to itemMaps,
                    "subtotal" to row.subtotal.coerceAtLeast(0.0),
                    "discount" to row.discount.coerceAtLeast(0.0),
                    "gstPercent" to row.gstPercent.coerceIn(0.0, 100.0),
                    "totalAmount" to row.totalAmount.coerceAtLeast(0.0),
                    "dateMillis" to row.dateMillis,
                    "status" to status,
                    "notes" to row.notes.take(500),
                    "createdAtMillis" to row.createdAtMillis,
                    "updatedAtMillis" to row.updatedAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateMap = createMap.filterKeys { it != "userId" && it != "createdAtMillis" && it != "createdAt" }
                if (upsertRemoteDoc(path, row.id, row.syncedRemotely, createMap, updateMap)) {
                    database.interiorEstimateDao().upsert(row.copy(syncStatus = SyncState.SYNCED, syncedRemotely = true))
                }
            }
        }
    }

    private fun attachRealtimeListeners(userId: String) {
        fun observeCollection(subCollection: String, onDocs: suspend (List<DocumentSnapshot>) -> Unit) {
            val path = "users/$userId/$subCollection"
            val job = syncScope.launch {
                firestore.collection("users").document(userId).collection(subCollection)
                    .snapshots()
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val ex = firestoreError ?: (error as? Exception)
                        if (ex != null && auth.currentUser?.uid == userId) {
                            handleFirestoreError(ex, OperationType.LIST, path)
                        }
                    }
                    .collect { snapshot ->
                        onDocs(snapshot.documents)
                    }
            }
            listenerJobs.add(job)
        }

        observeCollection("shop_settings") { docs ->
            docs.firstOrNull { it.id == "profile" }?.let { doc ->
                val data = doc.data ?: return@let
                val local = database.shopSettingsDao().getSettings(userId)
                if (local == null || local.syncStatus == SyncState.SYNCED) {
                    database.shopSettingsDao().upsert(
                        ShopSettingsEntity(
                            id = "profile",
                            userId = userId,
                            shopName = (data["shopName"] as? String) ?: "Aravalli Steel PVC Furniture",
                            shopLocation = (data["shopLocation"] as? String) ?: "Modasa, Gujarat",
                            shopPhone = (data["shopPhone"] as? String) ?: "",
                            gstNumber = (data["gstNumber"] as? String) ?: "",
                            ownerName = (data["ownerName"] as? String) ?: "Owner",
                            ownerPinHash = (data["ownerPinHash"] as? String) ?: "1234",
                            staffEnabled = (data["staffEnabled"] as? Boolean) ?: true,
                            language = (data["language"] as? String) ?: "hi",
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true
                        )
                    )
                }
            }
        }

        observeCollection("customers") { docs ->
            docs.forEach { doc ->
                val data = doc.data ?: return@forEach
                val remoteUpdated = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                val local = database.customerDao().getById(doc.id)
                if (local == null || (local.syncStatus == SyncState.SYNCED && remoteUpdated >= local.updatedAtMillis)) {
                    database.customerDao().upsert(
                        CustomerEntity(
                            id = doc.id,
                            userId = userId,
                            name = (data["name"] as? String) ?: "",
                            phone = (data["phone"] as? String) ?: "",
                            address = (data["address"] as? String) ?: "",
                            notes = (data["notes"] as? String) ?: "",
                            openingBalance = (data["openingBalance"] as? Number)?.toDouble() ?: 0.0,
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            updatedAtMillis = remoteUpdated,
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true,
                            deleted = false
                        )
                    )
                }
            }
        }

        observeCollection("sales") { docs ->
            docs.forEach { doc ->
                val data = doc.data ?: return@forEach
                val remoteUpdated = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                val local = database.saleDao().getById(doc.id)
                if (local == null || (local.syncStatus == SyncState.SYNCED && remoteUpdated >= local.updatedAtMillis)) {
                    val rawItems = (data["items"] as? List<*>) ?: emptyList<Any>()
                    val items = rawItems.mapNotNull { entry ->
                        val m = entry as? Map<*, *> ?: return@mapNotNull null
                        SaleLineItem(
                            name = (m["name"] as? String) ?: "",
                            qty = (m["qty"] as? Number)?.toDouble() ?: 1.0,
                            unit = (m["unit"] as? String) ?: "Piece",
                            rate = (m["rate"] as? Number)?.toDouble() ?: 0.0,
                            total = (m["total"] as? Number)?.toDouble() ?: 0.0
                        )
                    }
                    database.saleDao().upsert(
                        SaleEntity(
                            id = doc.id,
                            userId = userId,
                            invoiceNumber = (data["invoiceNumber"] as? String) ?: "",
                            customerId = (data["customerId"] as? String) ?: "",
                            customerName = (data["customerName"] as? String) ?: "",
                            customerPhone = (data["customerPhone"] as? String) ?: "",
                            saleDateMillis = (data["saleDateMillis"] as? Number)?.toLong() ?: 0L,
                            items = items,
                            subtotal = (data["subtotal"] as? Number)?.toDouble() ?: 0.0,
                            discount = (data["discount"] as? Number)?.toDouble() ?: 0.0,
                            gstPercent = (data["gstPercent"] as? Number)?.toDouble() ?: 0.0,
                            gstAmount = (data["gstAmount"] as? Number)?.toDouble() ?: 0.0,
                            totalAmount = (data["totalAmount"] as? Number)?.toDouble() ?: 0.0,
                            paidAmount = (data["paidAmount"] as? Number)?.toDouble() ?: 0.0,
                            dueAmount = (data["dueAmount"] as? Number)?.toDouble() ?: 0.0,
                            paymentMode = (data["paymentMode"] as? String) ?: "CASH",
                            notes = (data["notes"] as? String) ?: "",
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            updatedAtMillis = remoteUpdated,
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true,
                            deleted = false
                        )
                    )
                }
            }
        }

        observeCollection("payments") { docs ->
            docs.forEach { doc ->
                val data = doc.data ?: return@forEach
                val remoteUpdated = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                val local = database.paymentDao().getById(doc.id)
                if (local == null || (local.syncStatus == SyncState.SYNCED && remoteUpdated >= local.updatedAtMillis)) {
                    database.paymentDao().upsert(
                        PaymentEntity(
                            id = doc.id,
                            userId = userId,
                            customerId = (data["customerId"] as? String) ?: "",
                            customerName = (data["customerName"] as? String) ?: "",
                            saleId = (data["saleId"] as? String) ?: "",
                            amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                            type = (data["type"] as? String) ?: "RECEIVED",
                            mode = (data["mode"] as? String) ?: "CASH",
                            dateMillis = (data["dateMillis"] as? Number)?.toLong() ?: 0L,
                            note = (data["note"] as? String) ?: "",
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            updatedAtMillis = remoteUpdated,
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true,
                            deleted = false
                        )
                    )
                }
            }
        }

        observeCollection("expenses") { docs ->
            docs.forEach { doc ->
                val data = doc.data ?: return@forEach
                val remoteUpdated = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                val local = database.expenseDao().getById(doc.id)
                if (local == null || (local.syncStatus == SyncState.SYNCED && remoteUpdated >= local.updatedAtMillis)) {
                    database.expenseDao().upsert(
                        ExpenseEntity(
                            id = doc.id,
                            userId = userId,
                            title = (data["title"] as? String) ?: "",
                            entryType = (data["entryType"] as? String) ?: "EXPENSE",
                            category = (data["category"] as? String) ?: "Other",
                            vendorName = (data["vendorName"] as? String) ?: "",
                            amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                            paymentMode = (data["paymentMode"] as? String) ?: "CASH",
                            dateMillis = (data["dateMillis"] as? Number)?.toLong() ?: 0L,
                            note = (data["note"] as? String) ?: "",
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            updatedAtMillis = remoteUpdated,
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true,
                            deleted = false
                        )
                    )
                }
            }
        }

        observeCollection("staff") { docs ->
            docs.forEach { doc ->
                val data = doc.data ?: return@forEach
                val remoteUpdated = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                val local = database.staffDao().getById(doc.id)
                if (local == null || (local.syncStatus == SyncState.SYNCED && remoteUpdated >= local.updatedAtMillis)) {
                    database.staffDao().upsert(
                        StaffEntity(
                            id = doc.id,
                            userId = userId,
                            name = (data["name"] as? String) ?: "",
                            phone = (data["phone"] as? String) ?: "",
                            role = (data["role"] as? String) ?: "Fitter",
                            dailyWage = (data["dailyWage"] as? Number)?.toDouble() ?: 0.0,
                            monthlySalary = (data["monthlySalary"] as? Number)?.toDouble() ?: 0.0,
                            active = (data["active"] as? Boolean) ?: true,
                            joinedDateMillis = (data["joinedDateMillis"] as? Number)?.toLong() ?: 0L,
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            updatedAtMillis = remoteUpdated,
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true,
                            deleted = false
                        )
                    )
                }
            }
        }

        observeCollection("attendance") { docs ->
            docs.forEach { doc ->
                val data = doc.data ?: return@forEach
                val remoteUpdated = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                val local = database.attendanceDao().getById(doc.id)
                if (local == null || (local.syncStatus == SyncState.SYNCED && remoteUpdated >= local.updatedAtMillis)) {
                    database.attendanceDao().upsert(
                        AttendanceEntity(
                            id = doc.id,
                            userId = userId,
                            staffId = (data["staffId"] as? String) ?: "",
                            staffName = (data["staffName"] as? String) ?: "",
                            dateKey = (data["dateKey"] as? String) ?: "",
                            status = (data["status"] as? String) ?: "PRESENT",
                            overtimeHours = (data["overtimeHours"] as? Number)?.toDouble() ?: 0.0,
                            advancePaid = (data["advancePaid"] as? Number)?.toDouble() ?: 0.0,
                            note = (data["note"] as? String) ?: "",
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            updatedAtMillis = remoteUpdated,
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true,
                            deleted = false
                        )
                    )
                }
            }
        }

        observeCollection("carpenter_works") { docs ->
            docs.forEach { doc ->
                val data = doc.data ?: return@forEach
                val remoteUpdated = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                val local = database.carpenterWorkDao().getById(doc.id)
                if (local == null || (local.syncStatus == SyncState.SYNCED && remoteUpdated >= local.updatedAtMillis)) {
                    database.carpenterWorkDao().upsert(
                        CarpenterWorkEntity(
                            id = doc.id,
                            userId = userId,
                            carpenterName = (data["carpenterName"] as? String) ?: "",
                            phone = (data["phone"] as? String) ?: "",
                            customerName = (data["customerName"] as? String) ?: "",
                            workDescription = (data["workDescription"] as? String) ?: "",
                            workType = (data["workType"] as? String) ?: "SQFT",
                            quantityOrSqft = (data["quantityOrSqft"] as? Number)?.toDouble() ?: 0.0,
                            rate = (data["rate"] as? Number)?.toDouble() ?: 0.0,
                            totalAmount = (data["totalAmount"] as? Number)?.toDouble() ?: 0.0,
                            paidAmount = (data["paidAmount"] as? Number)?.toDouble() ?: 0.0,
                            dateMillis = (data["dateMillis"] as? Number)?.toLong() ?: 0L,
                            status = (data["status"] as? String) ?: "IN_PROGRESS",
                            note = (data["note"] as? String) ?: "",
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            updatedAtMillis = remoteUpdated,
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true,
                            deleted = false
                        )
                    )
                }
            }
        }

        observeCollection("measurements") { docs ->
            docs.forEach { doc ->
                val data = doc.data ?: return@forEach
                val remoteUpdated = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                val local = database.measurementDao().getById(doc.id)
                if (local == null || (local.syncStatus == SyncState.SYNCED && remoteUpdated >= local.updatedAtMillis)) {
                    database.measurementDao().upsert(
                        MeasurementEntity(
                            id = doc.id,
                            userId = userId,
                            category = (data["category"] as? String) ?: "STEEL_RAILING",
                            customerName = (data["customerName"] as? String) ?: "",
                            customerPhone = (data["customerPhone"] as? String) ?: "",
                            siteLocation = (data["siteLocation"] as? String) ?: "",
                            materialSpec = (data["materialSpec"] as? String) ?: "",
                            lengthFt = (data["lengthFt"] as? Number)?.toDouble() ?: 0.0,
                            heightFt = (data["heightFt"] as? Number)?.toDouble() ?: 3.0,
                            quantity = (data["quantity"] as? Number)?.toInt() ?: 1,
                            totalAreaOrRft = (data["totalAreaOrRft"] as? Number)?.toDouble() ?: 0.0,
                            rate = (data["rate"] as? Number)?.toDouble() ?: 0.0,
                            extraCharges = (data["extraCharges"] as? Number)?.toDouble() ?: 0.0,
                            totalAmount = (data["totalAmount"] as? Number)?.toDouble() ?: 0.0,
                            dateMillis = (data["dateMillis"] as? Number)?.toLong() ?: 0L,
                            notes = (data["notes"] as? String) ?: "",
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            updatedAtMillis = remoteUpdated,
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true,
                            deleted = false
                        )
                    )
                }
            }
        }

        observeCollection("catalog_items") { docs ->
            docs.forEach { doc ->
                val data = doc.data ?: return@forEach
                val remoteUpdated = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                val local = database.catalogItemDao().getById(doc.id)
                if (local == null || (local.syncStatus == SyncState.SYNCED && remoteUpdated >= local.updatedAtMillis)) {
                    database.catalogItemDao().upsert(
                        CatalogItemEntity(
                            id = doc.id,
                            userId = userId,
                            name = (data["name"] as? String) ?: "",
                            category = (data["category"] as? String) ?: "PVC Kitchen",
                            finish = (data["finish"] as? String) ?: "",
                            dimensions = (data["dimensions"] as? String) ?: "",
                            pricePerUnit = (data["pricePerUnit"] as? Number)?.toDouble() ?: 0.0,
                            unit = (data["unit"] as? String) ?: "Sq.Ft",
                            imageKey = (data["imageKey"] as? String) ?: "kitchen",
                            description = (data["description"] as? String) ?: "",
                            inStock = (data["inStock"] as? Boolean) ?: true,
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            updatedAtMillis = remoteUpdated,
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true,
                            deleted = false
                        )
                    )
                }
            }
        }

        observeCollection("interior_estimates") { docs ->
            docs.forEach { doc ->
                val data = doc.data ?: return@forEach
                val remoteUpdated = (data["updatedAtMillis"] as? Number)?.toLong() ?: 0L
                val local = database.interiorEstimateDao().getById(doc.id)
                if (local == null || (local.syncStatus == SyncState.SYNCED && remoteUpdated >= local.updatedAtMillis)) {
                    val rawItems = (data["items"] as? List<*>) ?: emptyList<Any>()
                    val items = rawItems.mapNotNull { entry ->
                        val m = entry as? Map<*, *> ?: return@mapNotNull null
                        EstimateLineItem(
                            name = (m["name"] as? String) ?: "",
                            areaSqft = (m["areaSqft"] as? Number)?.toDouble() ?: 0.0,
                            rate = (m["rate"] as? Number)?.toDouble() ?: 0.0,
                            total = (m["total"] as? Number)?.toDouble() ?: 0.0
                        )
                    }
                    database.interiorEstimateDao().upsert(
                        InteriorEstimateEntity(
                            id = doc.id,
                            userId = userId,
                            estimateNumber = (data["estimateNumber"] as? String) ?: "",
                            customerName = (data["customerName"] as? String) ?: "",
                            customerPhone = (data["customerPhone"] as? String) ?: "",
                            projectType = (data["projectType"] as? String) ?: "MODULAR_KITCHEN",
                            layoutType = (data["layoutType"] as? String) ?: "L-Shape",
                            materialGrade = (data["materialGrade"] as? String) ?: "",
                            items = items,
                            subtotal = (data["subtotal"] as? Number)?.toDouble() ?: 0.0,
                            discount = (data["discount"] as? Number)?.toDouble() ?: 0.0,
                            gstPercent = (data["gstPercent"] as? Number)?.toDouble() ?: 18.0,
                            totalAmount = (data["totalAmount"] as? Number)?.toDouble() ?: 0.0,
                            dateMillis = (data["dateMillis"] as? Number)?.toLong() ?: 0L,
                            status = (data["status"] as? String) ?: "DRAFT",
                            notes = (data["notes"] as? String) ?: "",
                            createdAtMillis = (data["createdAtMillis"] as? Number)?.toLong() ?: 0L,
                            updatedAtMillis = remoteUpdated,
                            syncStatus = SyncState.SYNCED,
                            syncedRemotely = true,
                            deleted = false
                        )
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "FirestoreSyncManager"
    }
}
