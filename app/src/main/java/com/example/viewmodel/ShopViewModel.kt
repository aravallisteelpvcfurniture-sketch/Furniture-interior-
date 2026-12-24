package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.AppRoutes
import com.example.data.local.*
import com.example.data.remote.SyncStatusUi
import com.example.data.repository.ShopRepository
import com.example.data.repository.UserRole
import com.example.localization.AppLanguage
import com.example.notifications.NotificationHelper
import com.example.util.formatMonthDisplay
import com.example.util.formatMonthKey
import com.example.util.formatRupees
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

data class CustomerBalanceSummary(
    val customer: CustomerEntity,
    val totalBilled: Double,
    val totalReceived: Double,
    val totalGiven: Double,
    val netUdhar: Double
)

data class LedgerEntry(
    val id: String,
    val dateMillis: Long,
    val title: String,
    val subtitle: String,
    val debit: Double,  // Adds to Udhar (Bill / Given)
    val credit: Double, // Reduces Udhar (Received)
    val runningBalance: Double
)

data class MonthlyChartPoint(
    val label: String,
    val sales: Double,
    val expenses: Double
)

data class DashboardMetrics(
    val totalSales: Double = 0.0,
    val totalReceived: Double = 0.0,
    val totalUdhar: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val netCashflow: Double = 0.0,
    val customerCount: Int = 0,
    val billsCount: Int = 0
)

class ShopViewModel(
    private val repository: ShopRepository,
    val currentUserId: String,
    private val userDisplayName: String
) : ViewModel() {

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    val language: StateFlow<AppLanguage> = repository.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppLanguage.HI)

    val activeRole: StateFlow<UserRole> = repository.roleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserRole.OWNER)

    val syncStatus: StateFlow<SyncStatusUi> = repository.syncStatus
        ?: MutableStateFlow(SyncStatusUi(isOnline = false, isCloudEnabled = false))

    val shopSettings: StateFlow<ShopSettingsEntity?> = repository.observeShopSettings(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val customers: StateFlow<List<CustomerEntity>> = repository.observeCustomers(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sales: StateFlow<List<SaleEntity>> = repository.observeSales(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = repository.observePayments(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.observeExpenses(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val staffList: StateFlow<List<StaffEntity>> = repository.observeStaff(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendanceList: StateFlow<List<AttendanceEntity>> = repository.observeAttendance(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val carpenterWorks: StateFlow<List<CarpenterWorkEntity>> = repository.observeCarpenterWorks(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val measurements: StateFlow<List<MeasurementEntity>> = repository.observeMeasurements(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val catalogItems: StateFlow<List<CatalogItemEntity>> = repository.observeCatalog(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val interiorEstimates: StateFlow<List<InteriorEstimateEntity>> = repository.observeEstimates(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customerBalances: StateFlow<List<CustomerBalanceSummary>> = combine(
        customers, sales, payments
    ) { custList, saleList, payList ->
        custList.map { c ->
            val billed = saleList.filter { it.customerId == c.id }.sumOf { it.totalAmount }
            val rec = payList.filter { it.customerId == c.id && it.type == "RECEIVED" }.sumOf { it.amount }
            val given = payList.filter { it.customerId == c.id && it.type == "GIVEN" }.sumOf { it.amount }
            val net = c.openingBalance + billed + given - rec
            CustomerBalanceSummary(c, billed, rec, given, net)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        sales, payments, expenses, customerBalances
    ) { saleList, payList, expList, balances ->
        val totalSales = saleList.sumOf { it.totalAmount }
        val totalReceived = payList.filter { it.type == "RECEIVED" }.sumOf { it.amount }
        val walkinDue = saleList.filter { it.customerId.isBlank() || it.customerId == "walkin" }.sumOf { it.dueAmount }
        val totalUdhar = balances.sumOf { it.netUdhar.coerceAtLeast(0.0) } + walkinDue
        val totalExpenses = expList.sumOf { it.amount }
        DashboardMetrics(
            totalSales = totalSales,
            totalReceived = totalReceived,
            totalUdhar = totalUdhar,
            totalExpenses = totalExpenses,
            netCashflow = totalReceived - totalExpenses,
            customerCount = balances.size,
            billsCount = saleList.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    val monthlyChartPoints: StateFlow<List<MonthlyChartPoint>> = combine(sales, expenses) { saleList, expList ->
        val cal = Calendar.getInstance()
        val points = mutableListOf<MonthlyChartPoint>()
        for (i in 5 downTo 0) {
            val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -i) }
            val key = formatMonthKey(c.timeInMillis)
            val label = formatMonthDisplay(c.timeInMillis).take(3)
            val mSales = saleList.filter { formatMonthKey(it.saleDateMillis) == key }.sumOf { it.totalAmount }
            val mExp = expList.filter { formatMonthKey(it.dateMillis) == key }.sumOf { it.amount }
            points.add(MonthlyChartPoint(label, mSales, mExp))
        }
        points
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureInitialDefaults(currentUserId, userDisplayName)
            repository.startSync(currentUserId)
        }
        // Once-per-day pending Udhar reminder summary (no spam)
        viewModelScope.launch {
            customerBalances.collect { balances ->
                val pendingList = balances.filter { it.netUdhar > 0.0 }
                if (pendingList.isNotEmpty()) {
                    val total = pendingList.sumOf { it.netUdhar }
                    NotificationHelper.notifyPendingUdharSummaryIfNeeded(
                        context = repository.appContext,
                        pendingCustomersCount = pendingList.size,
                        totalUdharFormatted = formatRupees(total)
                    )
                }
            }
        }
        // Sync status transition alerts only (success after real sync or error)
        viewModelScope.launch {
            var lastSyncedAt = 0L
            var lastErrorMsg: String? = null
            syncStatus.collect { status ->
                if (!status.isCloudEnabled) return@collect
                if (status.lastSyncedAtMillis > 0L && status.lastSyncedAtMillis != lastSyncedAt) {
                    val hadPreviousState = lastSyncedAt > 0L || !lastErrorMsg.isNullOrBlank()
                    lastSyncedAt = status.lastSyncedAtMillis
                    lastErrorMsg = null
                    if (hadPreviousState) {
                        NotificationHelper.notifySyncStatus(
                            context = repository.appContext,
                            isSuccess = true,
                            detail = "All local Room data synced to Firestore cloud."
                        )
                    }
                } else if (!status.lastError.isNullOrBlank() && status.lastError != lastErrorMsg) {
                    lastErrorMsg = status.lastError
                    NotificationHelper.notifySyncStatus(
                        context = repository.appContext,
                        isSuccess = false,
                        detail = status.lastError
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.stopSync()
    }

    fun stopSyncBeforeSignOut() {
        repository.stopSync()
    }

    fun emitMessage(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }

    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.HI) AppLanguage.EN else AppLanguage.HI
        viewModelScope.launch {
            repository.setLanguage(next, currentUserId)
        }
    }

    fun switchToStaffMode() {
        viewModelScope.launch {
            repository.setActiveRole(UserRole.STAFF)
            emitMessage(if (language.value == AppLanguage.HI) "स्टाफ मोड सक्रिय" else "Switched to Staff Mode")
        }
    }

    fun verifyAndSwitchToOwner(pin: String): Boolean {
        val savedPin = shopSettings.value?.ownerPinHash?.ifBlank { "1234" } ?: "1234"
        return if (pin == savedPin) {
            viewModelScope.launch {
                repository.setActiveRole(UserRole.OWNER)
                emitMessage(if (language.value == AppLanguage.HI) "ओनर मोड अनलॉक हुआ" else "Owner Mode unlocked")
            }
            true
        } else {
            false
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            if (!repository.isCloudConfigured) {
                emitMessage(
                    if (language.value == AppLanguage.HI)
                        "Firebase लॉगिन सक्रिय नहीं है — डेटा अभी केवल फोन में सेव हो रहा है"
                    else
                        "Firebase login inactive — data is saved on this phone only"
                )
                return@launch
            }
            val result = repository.syncNow(currentUserId)
            if (result.isSuccess) {
                emitMessage(if (language.value == AppLanguage.HI) "क्लाउड सिंक पूर्ण हुआ" else "Cloud sync completed")
                NotificationHelper.notifySyncStatus(
                    context = repository.appContext,
                    isSuccess = true,
                    detail = "Room & Firestore cloud sync completed successfully.",
                    forceNotify = true
                )
            } else {
                val errMsg = result.exceptionOrNull()?.localizedMessage ?: "Sync pending (offline)"
                emitMessage(errMsg)
                NotificationHelper.notifySyncStatus(
                    context = repository.appContext,
                    isSuccess = false,
                    detail = errMsg,
                    forceNotify = true
                )
            }
        }
    }

    fun getCustomerLedger(customer: CustomerEntity): List<LedgerEntry> {
        val items = mutableListOf<LedgerEntry>()
        if (customer.openingBalance != 0.0) {
            items.add(
                LedgerEntry(
                    id = "opening_${customer.id}",
                    dateMillis = customer.createdAtMillis,
                    title = if (language.value == AppLanguage.HI) "पुराना शेष (Opening)" else "Opening Balance",
                    subtitle = "",
                    debit = if (customer.openingBalance > 0) customer.openingBalance else 0.0,
                    credit = if (customer.openingBalance < 0) -customer.openingBalance else 0.0,
                    runningBalance = 0.0
                )
            )
        }
        sales.value.filter { it.customerId == customer.id }.forEach { s ->
            items.add(
                LedgerEntry(
                    id = s.id,
                    dateMillis = s.saleDateMillis,
                    title = "${if (language.value == AppLanguage.HI) "बिल" else "Bill"} ${s.invoiceNumber}",
                    subtitle = s.items.joinToString(", ") { it.name }.take(48),
                    debit = s.totalAmount,
                    credit = 0.0,
                    runningBalance = 0.0
                )
            )
        }
        payments.value.filter { it.customerId == customer.id }.forEach { p ->
            val isReceived = p.type == "RECEIVED"
            items.add(
                LedgerEntry(
                    id = p.id,
                    dateMillis = p.dateMillis,
                    title = if (isReceived) {
                        if (language.value == AppLanguage.HI) "जमा (${p.mode})" else "Received (${p.mode})"
                    } else {
                        if (language.value == AppLanguage.HI) "दिया / उधार (${p.mode})" else "Given (${p.mode})"
                    },
                    subtitle = p.note,
                    debit = if (!isReceived) p.amount else 0.0,
                    credit = if (isReceived) p.amount else 0.0,
                    runningBalance = 0.0
                )
            )
        }
        var balance = 0.0
        return items.sortedBy { it.dateMillis }.map { entry ->
            balance += entry.debit - entry.credit
            entry.copy(runningBalance = balance)
        }.reversed()
    }

    fun nextInvoiceNumber(): String {
        val count = sales.value.size + 1001
        return "AX-$count"
    }

    fun nextEstimateNumber(): String {
        val count = interiorEstimates.value.size + 501
        return "EST-$count"
    }

    // --- CRUD OPERATIONS ---
    fun saveCustomer(customer: CustomerEntity) = viewModelScope.launch {
        repository.saveCustomer(customer.copy(userId = currentUserId))
        emitMessage(if (language.value == AppLanguage.HI) "ग्राहक सेव हो गया" else "Customer saved")
    }

    fun deleteCustomer(customer: CustomerEntity) = viewModelScope.launch {
        repository.deleteCustomer(customer)
        emitMessage(if (language.value == AppLanguage.HI) "ग्राहक हटाया गया" else "Customer deleted")
    }

    fun saveSale(sale: SaleEntity) = viewModelScope.launch {
        val toSave = sale.copy(userId = currentUserId)
        repository.saveSale(toSave)
        emitMessage(if (language.value == AppLanguage.HI) "बिक्री बिल सेव हो गया" else "Sale invoice saved")
        val computedDue = (toSave.totalAmount - toSave.paidAmount).coerceAtLeast(0.0)
        if (computedDue > 0.0 || toSave.dueAmount > 0.0) {
            val due = maxOf(computedDue, toSave.dueAmount)
            NotificationHelper.notifyUdharReminder(
                context = repository.appContext,
                title = "Pending Bill / Udhar Alert",
                message = "${toSave.invoiceNumber} • ${toSave.customerName} has ${formatRupees(due)} due."
            )
        }
    }

    fun deleteSale(sale: SaleEntity) = viewModelScope.launch {
        repository.deleteSale(sale)
        emitMessage(if (language.value == AppLanguage.HI) "बिल हटाया गया" else "Invoice deleted")
    }

    fun savePayment(payment: PaymentEntity) = viewModelScope.launch {
        val toSave = payment.copy(userId = currentUserId)
        repository.savePayment(toSave)
        emitMessage(if (language.value == AppLanguage.HI) "भुगतान एंट्री सेव हो गई" else "Payment recorded")
        if (toSave.type == "GIVEN") {
            NotificationHelper.notifyUdharReminder(
                context = repository.appContext,
                title = "Udhar Entry Recorded",
                message = "${toSave.customerName.ifBlank { "Customer" }}: ${formatRupees(toSave.amount)} added to Khata."
            )
        }
    }

    fun deletePayment(payment: PaymentEntity) = viewModelScope.launch {
        repository.deletePayment(payment)
        emitMessage(if (language.value == AppLanguage.HI) "भुगतान एंट्री हटाई गई" else "Payment deleted")
    }

    fun saveExpense(expense: ExpenseEntity) = viewModelScope.launch {
        repository.saveExpense(expense.copy(userId = currentUserId))
        emitMessage(if (language.value == AppLanguage.HI) "खर्च / खरीद सेव हो गई" else "Expense saved")
    }

    fun deleteExpense(expense: ExpenseEntity) = viewModelScope.launch {
        repository.deleteExpense(expense)
        emitMessage(if (language.value == AppLanguage.HI) "एंट्री हटाई गई" else "Expense deleted")
    }

    fun saveStaff(staff: StaffEntity) = viewModelScope.launch {
        repository.saveStaff(staff.copy(userId = currentUserId))
        emitMessage(if (language.value == AppLanguage.HI) "स्टाफ सेव हो गया" else "Staff member saved")
    }

    fun deleteStaff(staff: StaffEntity) = viewModelScope.launch {
        repository.deleteStaff(staff)
        emitMessage(if (language.value == AppLanguage.HI) "स्टाफ हटाया गया" else "Staff removed")
    }

    fun markAttendance(
        staff: StaffEntity,
        dateKey: String,
        status: String,
        overtimeHours: Double = 0.0,
        advancePaid: Double = 0.0,
        note: String = ""
    ) = viewModelScope.launch {
        repository.markAttendance(currentUserId, staff, dateKey, status, overtimeHours, advancePaid, note)
        val statusLabel = when (status) {
            "PRESENT" -> "Present"
            "HALF_DAY" -> "Half Day"
            "ABSENT" -> "Absent"
            "LEAVE" -> "Leave"
            else -> status
        }
        val advSuffix = if (advancePaid > 0.0) " • Adv ${formatRupees(advancePaid)}" else ""
        NotificationHelper.notifyStaffOrCarpenter(
            context = repository.appContext,
            title = "Staff Attendance Updated",
            message = "${staff.name}: $statusLabel ($dateKey)$advSuffix",
            targetRoute = AppRoutes.STAFF
        )
    }

    fun saveCarpenterWork(work: CarpenterWorkEntity) = viewModelScope.launch {
        val toSave = work.copy(userId = currentUserId)
        repository.saveCarpenterWork(toSave)
        emitMessage(if (language.value == AppLanguage.HI) "कारपेंटर हिसाब सेव हो गया" else "Carpenter job saved")
        val pending = (toSave.totalAmount - toSave.paidAmount).coerceAtLeast(0.0)
        NotificationHelper.notifyStaffOrCarpenter(
            context = repository.appContext,
            title = "Carpenter Hisab Saved",
            message = "${toSave.carpenterName} • ${toSave.workDescription} (Pending: ${formatRupees(pending)})",
            targetRoute = AppRoutes.CARPENTER
        )
    }

    fun addCarpenterPayout(work: CarpenterWorkEntity, amount: Double) = viewModelScope.launch {
        if (amount <= 0.0) return@launch
        val newPaid = work.paidAmount + amount
        val newStatus = if (newPaid >= work.totalAmount) "COMPLETED" else work.status
        repository.saveCarpenterWork(work.copy(paidAmount = newPaid, status = newStatus))
        emitMessage(if (language.value == AppLanguage.HI) "भुगतान अपडेट हुआ" else "Payout added")
        val pending = (work.totalAmount - newPaid).coerceAtLeast(0.0)
        NotificationHelper.notifyStaffOrCarpenter(
            context = repository.appContext,
            title = "Carpenter Payout Logged",
            message = "${work.carpenterName}: Paid ${formatRupees(amount)} (Balance: ${formatRupees(pending)})",
            targetRoute = AppRoutes.CARPENTER
        )
    }

    fun deleteCarpenterWork(work: CarpenterWorkEntity) = viewModelScope.launch {
        repository.deleteCarpenterWork(work)
        emitMessage(if (language.value == AppLanguage.HI) "कारपेंटर एंट्री हटाई गई" else "Carpenter work deleted")
    }

    fun saveMeasurement(measurement: MeasurementEntity) = viewModelScope.launch {
        val toSave = measurement.copy(userId = currentUserId)
        repository.saveMeasurement(toSave)
        emitMessage(if (language.value == AppLanguage.HI) "माप सेव हो गया" else "Measurement saved")
        val typeLabel = if (toSave.category.contains("ALUMINIUM", ignoreCase = true)) {
            "Aluminium / Domal Window"
        } else {
            "SS Railing / Steel"
        }
        val targetRoute = if (toSave.category.contains("ALUMINIUM", ignoreCase = true)) {
            AppRoutes.MEASUREMENTS_BALCONY
        } else {
            AppRoutes.MEASUREMENTS
        }
        NotificationHelper.notifyMeasurementFollowUp(
            context = repository.appContext,
            title = "Site Measurement Saved",
            message = "$typeLabel • ${toSave.customerName} (${formatRupees(toSave.totalAmount)}) — tap for follow-up.",
            targetRoute = targetRoute
        )
    }

    fun deleteMeasurement(measurement: MeasurementEntity) = viewModelScope.launch {
        repository.deleteMeasurement(measurement)
        emitMessage(if (language.value == AppLanguage.HI) "माप हटाया गया" else "Measurement deleted")
    }

    fun convertMeasurementToSale(measurement: MeasurementEntity) = viewModelScope.launch {
        val parsed = com.example.util.MeasurementMetadata.parse(measurement)
        val items = mutableListOf<SaleLineItem>()
        if (parsed.items.isNotEmpty()) {
            parsed.items.forEach { billItem ->
                items.add(
                    SaleLineItem(
                        name = com.example.util.MeasurementMetadata.buildSingleItemSpec(billItem),
                        qty = billItem.measuredQty,
                        unit = billItem.unitMode.unitLabel,
                        rate = billItem.rate,
                        total = billItem.total
                    )
                )
            }
        } else {
            items.add(
                SaleLineItem(
                    name = measurement.materialSpec.ifBlank { parsed.categoryLabel },
                    qty = measurement.totalAreaOrRft,
                    unit = parsed.unitMode.unitLabel,
                    rate = measurement.rate,
                    total = measurement.totalAreaOrRft * measurement.rate
                )
            )
        }
        if (parsed.fittingCharge > 0) {
            items.add(SaleLineItem(name = "Fitting", qty = 1.0, unit = "Job", rate = parsed.fittingCharge, total = parsed.fittingCharge))
        }
        if (parsed.labourCharge > 0) {
            items.add(SaleLineItem(name = "Labour", qty = 1.0, unit = "Job", rate = parsed.labourCharge, total = parsed.labourCharge))
        }
        if (parsed.transportCharge > 0) {
            items.add(SaleLineItem(name = "Transport", qty = 1.0, unit = "Job", rate = parsed.transportCharge, total = parsed.transportCharge))
        }
        if (parsed.otherCharge > 0) {
            items.add(SaleLineItem(name = "Other Charges", qty = 1.0, unit = "Job", rate = parsed.otherCharge, total = parsed.otherCharge))
        }
        val matchingCustomer = customers.value.firstOrNull {
            it.name.equals(measurement.customerName, ignoreCase = true) ||
                (measurement.customerPhone.isNotBlank() && it.phone == measurement.customerPhone)
        }
        repository.saveSale(
            SaleEntity(
                userId = currentUserId,
                invoiceNumber = nextInvoiceNumber(),
                customerId = matchingCustomer?.id ?: "",
                customerName = measurement.customerName,
                customerPhone = measurement.customerPhone,
                saleDateMillis = System.currentTimeMillis(),
                items = items,
                subtotal = measurement.totalAmount,
                totalAmount = measurement.totalAmount,
                paidAmount = 0.0,
                dueAmount = measurement.totalAmount,
                paymentMode = "CREDIT",
                notes = "Converted from measurement: ${measurement.siteLocation}"
            )
        )
        emitMessage(if (language.value == AppLanguage.HI) "माप से बिक्री बिल बन गया!" else "Converted measurement to Sale Bill!")
    }

    fun saveCatalogItem(item: CatalogItemEntity) = viewModelScope.launch {
        val toSave = item.copy(userId = currentUserId)
        repository.saveCatalogItem(toSave)
        emitMessage(if (language.value == AppLanguage.HI) "कैटलॉग उत्पाद सेव हो गया" else "Catalog item saved")
        NotificationHelper.notifyCatalogOrApkUpdate(
            context = repository.appContext,
            title = "Catalog Updated",
            message = "${toSave.name} (${formatRupees(toSave.pricePerUnit)}) saved in Catalog.",
            targetRoute = AppRoutes.CATALOG
        )
    }

    fun deleteCatalogItem(item: CatalogItemEntity) = viewModelScope.launch {
        repository.deleteCatalogItem(item)
        emitMessage(if (language.value == AppLanguage.HI) "उत्पाद हटाया गया" else "Catalog item deleted")
    }

    fun saveEstimate(estimate: InteriorEstimateEntity) = viewModelScope.launch {
        val toSave = estimate.copy(userId = currentUserId)
        repository.saveEstimate(toSave)
        emitMessage(if (language.value == AppLanguage.HI) "इंटीरियर एस्टीमेट सेव हो गया" else "Interior estimate saved")
        NotificationHelper.notifyMeasurementFollowUp(
            context = repository.appContext,
            title = "PVC Furniture Quotation Ready",
            message = "${toSave.estimateNumber} • ${toSave.customerName} (${formatRupees(toSave.totalAmount)}) saved.",
            targetRoute = AppRoutes.ESTIMATES
        )
    }

    fun deleteEstimate(estimate: InteriorEstimateEntity) = viewModelScope.launch {
        repository.deleteEstimate(estimate)
        emitMessage(if (language.value == AppLanguage.HI) "एस्टीमेट हटाया गया" else "Estimate deleted")
    }

    fun convertEstimateToSale(estimate: InteriorEstimateEntity) = viewModelScope.launch {
        val saleItems = estimate.items.map {
            val unit = if (it.name.contains("[Nag]")) "Nag" else "Sq.Ft"
            SaleLineItem(name = it.name, qty = it.areaSqft, unit = unit, rate = it.rate, total = it.total)
        }
        val matchingCustomer = customers.value.firstOrNull {
            it.name.equals(estimate.customerName, ignoreCase = true) ||
                (estimate.customerPhone.isNotBlank() && it.phone == estimate.customerPhone)
        }
        repository.saveSale(
            SaleEntity(
                userId = currentUserId,
                invoiceNumber = nextInvoiceNumber(),
                customerId = matchingCustomer?.id ?: "",
                customerName = estimate.customerName,
                customerPhone = estimate.customerPhone,
                saleDateMillis = System.currentTimeMillis(),
                items = saleItems,
                subtotal = estimate.subtotal,
                discount = estimate.discount,
                gstPercent = estimate.gstPercent,
                paidAmount = 0.0,
                paymentMode = "CREDIT",
                notes = "Converted from ${estimate.estimateNumber} (${estimate.layoutType})"
            )
        )
        repository.saveEstimate(estimate.copy(status = "CONVERTED"))
        emitMessage(if (language.value == AppLanguage.HI) "एस्टीमेट को बिल में बदल दिया गया!" else "Estimate converted to Sale Bill!")
    }

    fun saveShopProfile(
        shopName: String,
        shopLocation: String,
        shopPhone: String,
        gstNumber: String,
        ownerName: String,
        ownerPin: String
    ) = viewModelScope.launch {
        val current = shopSettings.value ?: ShopSettingsEntity(id = "profile", userId = currentUserId)
        repository.saveShopSettings(
            current.copy(
                userId = currentUserId,
                shopName = shopName.ifBlank { "Aravalli Steel PVC Furniture" },
                shopLocation = shopLocation.ifBlank { "Modasa, Gujarat" },
                shopPhone = shopPhone,
                gstNumber = gstNumber,
                ownerName = ownerName.ifBlank { "Owner" },
                ownerPinHash = ownerPin.ifBlank { current.ownerPinHash }
            )
        )
        emitMessage(if (language.value == AppLanguage.HI) "दुकान सेटिंग्स सेव हो गईं" else "Shop profile updated")
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson(currentUserId)

    fun importBackupJson(rawJson: String) = viewModelScope.launch {
        val result = repository.importBackupJson(currentUserId, rawJson)
        result.onSuccess { count ->
            emitMessage(
                if (language.value == AppLanguage.HI) "$count रिकॉर्ड सफलतापूर्वक रिस्टोर हुए (कोई डुप्लीकेट नहीं)"
                else "Restored $count records cleanly (zero duplicates)"
            )
            NotificationHelper.notifySyncStatus(
                context = repository.appContext,
                isSuccess = true,
                detail = "Local Room backup restored ($count records, zero duplicates).",
                forceNotify = true
            )
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Invalid backup file"
            emitMessage(msg)
            NotificationHelper.notifySyncStatus(
                context = repository.appContext,
                isSuccess = false,
                detail = "Backup restore failed: $msg",
                forceNotify = true
            )
        }
    }
}
