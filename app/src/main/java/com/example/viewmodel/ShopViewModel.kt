package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.remote.SyncStatusUi
import com.example.data.repository.ShopRepository
import com.example.data.repository.UserRole
import com.example.localization.AppLanguage
import com.example.localization.menuStringsFor
import com.example.reminders.BusinessProfile
import com.example.reminders.ReminderCategory
import com.example.reminders.ReminderNotificationHelper
import com.example.reminders.ReminderSettings
import com.example.reminders.SilentReminderItem
import com.example.reminders.SilentReminderManager
import com.example.util.formatMonthDisplay
import com.example.util.formatMonthKey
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

    val isDarkMode: StateFlow<Boolean> = repository.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val businessProfile: StateFlow<BusinessProfile> = repository.businessProfileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessProfile())

    val reminderSettings: StateFlow<ReminderSettings> = repository.reminderSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReminderSettings())

    val reminderSnoozeUntil: StateFlow<Long> = repository.reminderSnoozeUntilFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val reminderLastShownAt: StateFlow<Long> = repository.reminderLastShownFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val reminderDoneIds: StateFlow<Set<String>> = repository.reminderDoneIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _sharedPdfSaleIds = MutableStateFlow(
        SilentReminderManager.getSharedPdfSaleIds(repository.appContext)
    )
    private val _reminderBannerVisible = MutableStateFlow(false)
    val reminderBannerVisible: StateFlow<Boolean> = _reminderBannerVisible.asStateFlow()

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

    val dueReminders: StateFlow<List<SilentReminderItem>> = combine(
        combine(reminderSettings, customerBalances, measurements) { settings, balances, msrs ->
            Triple(settings, balances, msrs)
        },
        combine(sales, _sharedPdfSaleIds, syncStatus, reminderDoneIds) { saleList, sharedIds, sync, doneIds ->
            arrayOf(saleList, sharedIds, sync, doneIds)
        }
    ) { (settings, balances, msrs), extras ->
        @Suppress("UNCHECKED_CAST")
        val saleList = extras[0] as List<SaleEntity>
        @Suppress("UNCHECKED_CAST")
        val sharedIds = extras[1] as Set<String>
        val sync = extras[2] as SyncStatusUi
        @Suppress("UNCHECKED_CAST")
        val doneIds = extras[3] as Set<String>
        SilentReminderManager.buildDueReminders(
            settings = settings,
            balances = balances,
            measurements = msrs,
            sales = saleList,
            sharedPdfSaleIds = sharedIds,
            syncStatus = sync,
            doneIds = doneIds
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Strict unread badge count computed ONLY from active/un-dismissed due udhar and
     * pending site measurement items (excludes unshared PDFs, sync errors, and AI/App Check errors).
     */
    val unreadReminderCount: StateFlow<Int> = dueReminders
        .map { items -> SilentReminderManager.countUnreadBusinessReminders(items) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        viewModelScope.launch {
            repository.ensureInitialDefaults(currentUserId, userDisplayName)
            repository.startSync(currentUserId)
        }
        // Keep status-bar BigTextStyle reminders and launcher badge count synced strictly to business items
        viewModelScope.launch {
            combine(dueReminders, reminderSettings) { items, settings ->
                Pair(items, settings.enabled)
            }
                .distinctUntilChanged()
                .collect { (items, enabled) ->
                    if (!enabled) {
                        ReminderNotificationHelper.cancelAllReminders(repository.appContext)
                    } else {
                        val unreadCount = SilentReminderManager.countUnreadBusinessReminders(items)
                        ReminderNotificationHelper.syncBusinessReminders(
                            context = repository.appContext,
                            allDueItems = items,
                            unreadBusinessCount = unreadCount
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

    fun setLanguage(newLanguage: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguage(newLanguage, currentUserId)
            emitMessage(menuStringsFor(newLanguage).languageChangedMsg)
        }
    }

    fun toggleLanguage() {
        val next = when (language.value) {
            AppLanguage.HI -> AppLanguage.EN
            AppLanguage.EN -> AppLanguage.GU
            AppLanguage.GU -> AppLanguage.HI
        }
        setLanguage(next)
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDarkMode(enabled)
        }
    }

    fun saveBusinessProfile(profile: BusinessProfile) {
        viewModelScope.launch {
            repository.saveBusinessProfile(profile, currentUserId)
            emitMessage(menuStringsFor(language.value).profileSavedMsg)
        }
    }

    fun uploadCustomLogo(uri: Uri) {
        viewModelScope.launch {
            val savedPath = SilentReminderManager.saveCustomLogoFromUri(repository.appContext, uri)
            if (!savedPath.isNullOrBlank()) {
                repository.setCustomLogoPath(savedPath)
                emitMessage(menuStringsFor(language.value).logoUpdatedMsg)
            }
        }
    }

    fun resetLogoToDefault() {
        viewModelScope.launch {
            SilentReminderManager.clearCustomLogoFile(repository.appContext)
            repository.setCustomLogoPath(null)
            emitMessage(menuStringsFor(language.value).logoResetMsg)
        }
    }

    fun updateReminderSettings(settings: ReminderSettings) {
        viewModelScope.launch {
            repository.updateReminderSettings(settings)
            if (!settings.enabled) {
                _reminderBannerVisible.value = false
            }
        }
    }

    fun refreshSharedPdfSales() {
        _sharedPdfSaleIds.value = SilentReminderManager.getSharedPdfSaleIds(repository.appContext)
    }

    fun evaluateSilentReminders(forcePreview: Boolean = false) {
        refreshSharedPdfSales()
        val settings = reminderSettings.value
        val items = dueReminders.value
        val now = System.currentTimeMillis()
        val nowMin = SilentReminderManager.currentMinutesOfDay(now)
        val shouldShow = SilentReminderManager.shouldSurfaceReminderBanner(
            settings = settings,
            dueCount = items.size,
            nowMillis = now,
            nowMinutes = nowMin,
            snoozeUntilMillis = reminderSnoozeUntil.value,
            lastShownAtMillis = reminderLastShownAt.value,
            forceCheck = forcePreview
        )
        if (shouldShow) {
            _reminderBannerVisible.value = true
            viewModelScope.launch {
                if (!forcePreview) {
                    repository.recordBannerShown(now)
                }
            }
            val top = items.firstOrNull()
            if (top != null) {
                val ms = menuStringsFor(language.value)
                emitMessage("${ms.bannerPrefix}: ${top.title}")
            }
        } else if (!settings.enabled || items.isEmpty()) {
            _reminderBannerVisible.value = false
        }
    }

    fun dismissReminderBanner() {
        _reminderBannerVisible.value = false
    }

    fun snoozeRemindersOneHour() {
        viewModelScope.launch {
            repository.snoozeRemindersUntil(System.currentTimeMillis() + 60 * 60_000L)
            _reminderBannerVisible.value = false
            emitMessage(menuStringsFor(language.value).remindersSnoozedMsg)
        }
    }

    fun markReminderDone(id: String) {
        viewModelScope.launch {
            repository.markReminderDone(id)
            emitMessage(menuStringsFor(language.value).reminderDoneMsg)
            if (dueReminders.value.size <= 1) {
                _reminderBannerVisible.value = false
            }
        }
    }

    fun clearDoneReminders() {
        viewModelScope.launch {
            repository.clearDoneReminders()
        }
    }

    fun syncStatusBarRemindersNow() {
        val items = dueReminders.value
        val enabled = reminderSettings.value.enabled
        if (!enabled) {
            ReminderNotificationHelper.cancelAllReminders(repository.appContext)
        } else {
            ReminderNotificationHelper.syncBusinessReminders(
                context = repository.appContext,
                allDueItems = items,
                unreadBusinessCount = SilentReminderManager.countUnreadBusinessReminders(items)
            )
        }
    }

    fun sendTestFullTextReminder(): Boolean {
        val activeBusinessItem = dueReminders.value.firstOrNull {
            it.category == ReminderCategory.UDHAR_DUE ||
                it.category == ReminderCategory.PENDING_MEASUREMENTS
        }
        val sent = ReminderNotificationHelper.sendTestFullTextReminder(
            context = repository.appContext,
            activeItem = activeBusinessItem,
            badgeCount = unreadReminderCount.value
        )
        val ms = menuStringsFor(language.value)
        emitMessage(if (sent) ms.testReminderSentMsg else ms.statusBarDisabledLabel)
        return sent
    }

    fun syncNow() {
        viewModelScope.launch {
            if (!repository.isCloudConfigured) {
                emitMessage(
                    when (language.value) {
                        AppLanguage.HI -> "Firebase लॉगिन सक्रिय नहीं है — डेटा अभी केवल फोन में सेव हो रहा है"
                        AppLanguage.GU -> "Firebase લોગિન ચાલુ નથી — ડેટા ફક્ત ફોનમાં સેવ થાય છે"
                        AppLanguage.EN -> "Firebase login inactive — data is saved on this phone only"
                    }
                )
                return@launch
            }
            val result = repository.syncNow(currentUserId)
            if (result.isSuccess) {
                emitMessage(
                    when (language.value) {
                        AppLanguage.HI -> "क्लाउड सिंक पूर्ण हुआ"
                        AppLanguage.GU -> "ક્લાઉડ સિંક પૂર્ણ થયું"
                        AppLanguage.EN -> "Cloud sync completed"
                    }
                )
            } else {
                val errMsg = result.exceptionOrNull()?.localizedMessage ?: "Sync pending (offline)"
                emitMessage(errMsg)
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
        repository.saveSale(sale.copy(userId = currentUserId))
        emitMessage(if (language.value == AppLanguage.HI) "बिक्री बिल सेव हो गया" else "Sale invoice saved")
    }

    fun deleteSale(sale: SaleEntity) = viewModelScope.launch {
        repository.deleteSale(sale)
        emitMessage(if (language.value == AppLanguage.HI) "बिल हटाया गया" else "Invoice deleted")
    }

    fun savePayment(payment: PaymentEntity) = viewModelScope.launch {
        repository.savePayment(payment.copy(userId = currentUserId))
        emitMessage(if (language.value == AppLanguage.HI) "भुगतान एंट्री सेव हो गई" else "Payment recorded")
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
    }

    fun saveCarpenterWork(work: CarpenterWorkEntity) = viewModelScope.launch {
        repository.saveCarpenterWork(work.copy(userId = currentUserId))
        emitMessage(if (language.value == AppLanguage.HI) "कारपेंटर हिसाब सेव हो गया" else "Carpenter job saved")
    }

    fun addCarpenterPayout(work: CarpenterWorkEntity, amount: Double) = viewModelScope.launch {
        if (amount <= 0.0) return@launch
        val newPaid = work.paidAmount + amount
        val newStatus = if (newPaid >= work.totalAmount) "COMPLETED" else work.status
        repository.saveCarpenterWork(work.copy(paidAmount = newPaid, status = newStatus))
        emitMessage(if (language.value == AppLanguage.HI) "भुगतान अपडेट हुआ" else "Payout added")
    }

    fun deleteCarpenterWork(work: CarpenterWorkEntity) = viewModelScope.launch {
        repository.deleteCarpenterWork(work)
        emitMessage(if (language.value == AppLanguage.HI) "कारपेंटर एंट्री हटाई गई" else "Carpenter work deleted")
    }

    fun saveMeasurement(measurement: MeasurementEntity) = viewModelScope.launch {
        repository.saveMeasurement(measurement.copy(userId = currentUserId))
        emitMessage(if (language.value == AppLanguage.HI) "माप सेव हो गया" else "Measurement saved")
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
        repository.saveCatalogItem(item.copy(userId = currentUserId))
        emitMessage(if (language.value == AppLanguage.HI) "कैटलॉग उत्पाद सेव हो गया" else "Catalog item saved")
    }

    fun deleteCatalogItem(item: CatalogItemEntity) = viewModelScope.launch {
        repository.deleteCatalogItem(item)
        emitMessage(if (language.value == AppLanguage.HI) "उत्पाद हटाया गया" else "Catalog item deleted")
    }

    fun saveEstimate(estimate: InteriorEstimateEntity) = viewModelScope.launch {
        repository.saveEstimate(estimate.copy(userId = currentUserId))
        emitMessage(if (language.value == AppLanguage.HI) "इंटीरियर एस्टीमेट सेव हो गया" else "Interior estimate saved")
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
                when (language.value) {
                    AppLanguage.HI -> "$count रिकॉर्ड सफलतापूर्वक रिस्टोर हुए (कोई डुप्लीकेट नहीं)"
                    AppLanguage.GU -> "$count રેકોર્ડ સફળતાપૂર્વક રિસ્ટોર થયા (કોઈ ડુપ્લિકેટ નહીં)"
                    AppLanguage.EN -> "Restored $count records cleanly (zero duplicates)"
                }
            )
        }.onFailure { err ->
            emitMessage(err.localizedMessage ?: "Invalid backup file")
        }
    }
}
