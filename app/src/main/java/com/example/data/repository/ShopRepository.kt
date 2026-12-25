package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.*
import com.example.data.remote.FirestoreSyncManager
import com.example.data.remote.SyncStatusUi
import com.example.localization.AppLanguage
import com.example.reminders.BusinessProfile
import com.example.reminders.ReminderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.shopPrefs by preferencesDataStore(name = "aravalli_xsale_prefs")

enum class UserRole { OWNER, STAFF }

class ShopRepository(
    private val context: Context,
    private val database: AravalliDatabase,
    private val syncManager: FirestoreSyncManager?
) {
    private val langKey = stringPreferencesKey("app_language")
    private val roleKey = stringPreferencesKey("active_role")
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")

    // Business Profile (persisted in DataStore so Room schema stays unchanged)
    private val profileShopNameKey = stringPreferencesKey("profile_shop_name")
    private val profileOwnersKey = stringPreferencesKey("profile_owners")
    private val profileAddressKey = stringPreferencesKey("profile_address")
    private val profilePhoneKey = stringPreferencesKey("profile_phone")
    private val profileWebsiteKey = stringPreferencesKey("profile_website")
    private val profileGstKey = stringPreferencesKey("profile_gst")
    private val profileCustomLogoPathKey = stringPreferencesKey("profile_custom_logo_path")

    // All-Day Silent In-App Reminder preferences
    private val remEnabledKey = booleanPreferencesKey("silent_rem_enabled")
    private val remIntervalKey = intPreferencesKey("silent_rem_interval_min")
    private val remStartMinKey = intPreferencesKey("silent_rem_start_min")
    private val remEndMinKey = intPreferencesKey("silent_rem_end_min")
    private val remCatUdharKey = booleanPreferencesKey("silent_rem_cat_udhar")
    private val remCatMeasurementsKey = booleanPreferencesKey("silent_rem_cat_measurements")
    private val remCatUnsharedPdfKey = booleanPreferencesKey("silent_rem_cat_unshared_pdf")
    private val remCatSyncKey = booleanPreferencesKey("silent_rem_cat_sync")
    private val remSnoozeUntilKey = longPreferencesKey("silent_rem_snooze_until")
    private val remLastBannerShownKey = longPreferencesKey("silent_rem_last_banner_shown")
    private val remDoneIdsKey = stringSetPreferencesKey("silent_rem_done_ids")

    val appContext: Context get() = context.applicationContext

    val syncStatus: StateFlow<SyncStatusUi>? get() = syncManager?.syncStatus

    val languageFlow: Flow<AppLanguage> = context.shopPrefs.data.map { prefs ->
        when (prefs[langKey]) {
            AppLanguage.EN.code -> AppLanguage.EN
            AppLanguage.GU.code -> AppLanguage.GU
            else -> AppLanguage.HI
        }
    }

    val darkModeFlow: Flow<Boolean> = context.shopPrefs.data.map { prefs ->
        prefs[darkModeKey] ?: false
    }

    val businessProfileFlow: Flow<BusinessProfile> = context.shopPrefs.data.map { prefs ->
        BusinessProfile(
            shopName = prefs[profileShopNameKey]?.takeIf { it.isNotBlank() } ?: BusinessProfile.DEFAULT_SHOP_NAME,
            owners = prefs[profileOwnersKey]?.takeIf { it.isNotBlank() } ?: BusinessProfile.DEFAULT_OWNERS,
            address = prefs[profileAddressKey]?.takeIf { it.isNotBlank() } ?: BusinessProfile.DEFAULT_ADDRESS,
            phone = prefs[profilePhoneKey]?.takeIf { it.isNotBlank() } ?: BusinessProfile.DEFAULT_PHONE,
            website = prefs[profileWebsiteKey]?.takeIf { it.isNotBlank() } ?: BusinessProfile.DEFAULT_WEBSITE,
            gstNumber = prefs[profileGstKey].orEmpty(),
            customLogoPath = prefs[profileCustomLogoPathKey]?.takeIf { it.isNotBlank() }
        )
    }

    val reminderSettingsFlow: Flow<ReminderSettings> = context.shopPrefs.data.map { prefs ->
        ReminderSettings(
            enabled = prefs[remEnabledKey] ?: true,
            intervalMinutes = prefs[remIntervalKey] ?: 60,
            startMinutesOfDay = prefs[remStartMinKey] ?: (9 * 60),
            endMinutesOfDay = prefs[remEndMinKey] ?: (20 * 60),
            udharDueEnabled = prefs[remCatUdharKey] ?: true,
            pendingMeasurementsEnabled = prefs[remCatMeasurementsKey] ?: true,
            unsharedPdfBillsEnabled = prefs[remCatUnsharedPdfKey] ?: true,
            syncStatusEnabled = prefs[remCatSyncKey] ?: true
        )
    }

    val reminderSnoozeUntilFlow: Flow<Long> = context.shopPrefs.data.map { prefs ->
        prefs[remSnoozeUntilKey] ?: 0L
    }

    val reminderLastShownFlow: Flow<Long> = context.shopPrefs.data.map { prefs ->
        prefs[remLastBannerShownKey] ?: 0L
    }

    val reminderDoneIdsFlow: Flow<Set<String>> = context.shopPrefs.data.map { prefs ->
        prefs[remDoneIdsKey].orEmpty()
    }

    // No PIN/admin role lock UI; always returns OWNER so existing features stay unrestricted.
    val roleFlow: Flow<UserRole> = context.shopPrefs.data.map { UserRole.OWNER }

    suspend fun setLanguage(language: AppLanguage, userId: String? = null) {
        context.shopPrefs.edit { it[langKey] = language.code }
        if (!userId.isNullOrBlank()) {
            val existing = database.shopSettingsDao().getSettings(userId)
                ?: ShopSettingsEntity(id = "profile", userId = userId)
            database.shopSettingsDao().upsert(
                existing.copy(
                    language = language.code,
                    updatedAtMillis = System.currentTimeMillis(),
                    syncStatus = SyncState.PENDING_UPLOAD
                )
            )
            syncManager?.triggerSync(userId)
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.shopPrefs.edit { it[darkModeKey] = enabled }
    }

    suspend fun saveBusinessProfile(profile: BusinessProfile, userId: String? = null) {
        context.shopPrefs.edit { prefs ->
            prefs[profileShopNameKey] = profile.shopName.ifBlank { BusinessProfile.DEFAULT_SHOP_NAME }
            prefs[profileOwnersKey] = profile.owners.ifBlank { BusinessProfile.DEFAULT_OWNERS }
            prefs[profileAddressKey] = profile.address.ifBlank { BusinessProfile.DEFAULT_ADDRESS }
            prefs[profilePhoneKey] = profile.phone.ifBlank { BusinessProfile.DEFAULT_PHONE }
            prefs[profileWebsiteKey] = profile.website.ifBlank { BusinessProfile.DEFAULT_WEBSITE }
            prefs[profileGstKey] = profile.gstNumber
            if (profile.customLogoPath.isNullOrBlank()) {
                prefs.remove(profileCustomLogoPathKey)
            } else {
                prefs[profileCustomLogoPathKey] = profile.customLogoPath
            }
        }
        if (!userId.isNullOrBlank()) {
            val existing = database.shopSettingsDao().getSettings(userId)
                ?: ShopSettingsEntity(id = "profile", userId = userId)
            database.shopSettingsDao().upsert(
                existing.copy(
                    shopName = profile.shopName.ifBlank { BusinessProfile.DEFAULT_SHOP_NAME },
                    shopLocation = profile.address.ifBlank { BusinessProfile.DEFAULT_ADDRESS },
                    shopPhone = profile.phone.ifBlank { BusinessProfile.DEFAULT_PHONE },
                    ownerName = profile.owners.ifBlank { BusinessProfile.DEFAULT_OWNERS },
                    gstNumber = profile.gstNumber,
                    updatedAtMillis = System.currentTimeMillis(),
                    syncStatus = SyncState.PENDING_UPLOAD
                )
            )
            syncManager?.triggerSync(userId)
        }
    }

    suspend fun setCustomLogoPath(path: String?) {
        context.shopPrefs.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(profileCustomLogoPathKey)
            } else {
                prefs[profileCustomLogoPathKey] = path
            }
        }
    }

    suspend fun updateReminderSettings(settings: ReminderSettings) {
        context.shopPrefs.edit { prefs ->
            prefs[remEnabledKey] = settings.enabled
            prefs[remIntervalKey] = settings.intervalMinutes
            prefs[remStartMinKey] = settings.startMinutesOfDay
            prefs[remEndMinKey] = settings.endMinutesOfDay
            prefs[remCatUdharKey] = settings.udharDueEnabled
            prefs[remCatMeasurementsKey] = settings.pendingMeasurementsEnabled
            prefs[remCatUnsharedPdfKey] = settings.unsharedPdfBillsEnabled
            prefs[remCatSyncKey] = settings.syncStatusEnabled
        }
    }

    suspend fun snoozeRemindersUntil(millis: Long) {
        context.shopPrefs.edit { it[remSnoozeUntilKey] = millis }
    }

    suspend fun recordBannerShown(millis: Long) {
        context.shopPrefs.edit { it[remLastBannerShownKey] = millis }
    }

    suspend fun markReminderDone(id: String) {
        context.shopPrefs.edit { prefs ->
            val current = prefs[remDoneIdsKey].orEmpty().toMutableSet()
            current.add(id)
            prefs[remDoneIdsKey] = current
        }
    }

    suspend fun clearDoneReminders() {
        context.shopPrefs.edit { it.remove(remDoneIdsKey) }
    }

    suspend fun setActiveRole(role: UserRole) {
        context.shopPrefs.edit { it[roleKey] = UserRole.OWNER.name }
    }

    fun startSync(userId: String) {
        syncManager?.startSyncForUser(userId)
    }

    fun stopSync() {
        syncManager?.stopSync()
    }

    val isCloudConfigured: Boolean get() = syncManager != null

    suspend fun syncNow(userId: String): Result<Unit> =
        syncManager?.syncNow(userId)
            ?: Result.failure(IllegalStateException("Firebase Cloud Sync is not active in this build"))

    // --- OBSERVE STREAMS (OFFLINE-FIRST FROM ROOM) ---
    fun observeShopSettings(userId: String): Flow<ShopSettingsEntity?> = database.shopSettingsDao().observeSettings(userId)
    fun observeCustomers(userId: String): Flow<List<CustomerEntity>> = database.customerDao().observeAll(userId)
    fun observeSales(userId: String): Flow<List<SaleEntity>> = database.saleDao().observeAll(userId)
    fun observePayments(userId: String): Flow<List<PaymentEntity>> = database.paymentDao().observeAll(userId)
    fun observeExpenses(userId: String): Flow<List<ExpenseEntity>> = database.expenseDao().observeAll(userId)
    fun observeStaff(userId: String): Flow<List<StaffEntity>> = database.staffDao().observeAll(userId)
    fun observeAttendance(userId: String): Flow<List<AttendanceEntity>> = database.attendanceDao().observeAll(userId)
    fun observeCarpenterWorks(userId: String): Flow<List<CarpenterWorkEntity>> = database.carpenterWorkDao().observeAll(userId)
    fun observeMeasurements(userId: String): Flow<List<MeasurementEntity>> = database.measurementDao().observeAll(userId)
    fun observeCatalog(userId: String): Flow<List<CatalogItemEntity>> = database.catalogItemDao().observeAll(userId)
    fun observeEstimates(userId: String): Flow<List<InteriorEstimateEntity>> = database.interiorEstimateDao().observeAll(userId)

    // --- SEED DEFAULT CATALOG & SETTINGS (DETERMINISTIC IDS = ZERO DUPLICATES) ---
    suspend fun ensureInitialDefaults(userId: String, ownerName: String) {
        if (database.shopSettingsDao().getSettings(userId) == null) {
            database.shopSettingsDao().upsert(
                ShopSettingsEntity(
                    id = "profile",
                    userId = userId,
                    shopName = BusinessProfile.DEFAULT_SHOP_NAME,
                    shopLocation = BusinessProfile.DEFAULT_ADDRESS,
                    shopPhone = BusinessProfile.DEFAULT_PHONE,
                    ownerName = BusinessProfile.DEFAULT_OWNERS,
                    ownerPinHash = "",
                    staffEnabled = true,
                    language = "hi",
                    updatedAtMillis = System.currentTimeMillis(),
                    syncStatus = SyncState.PENDING_UPLOAD
                )
            )
        }
        if (database.catalogItemDao().countForUser(userId) == 0) {
            val now = System.currentTimeMillis()
            val defaults = listOf(
                CatalogItemEntity(
                    id = "cat_seed_pvc_kitchen",
                    userId = userId,
                    name = "Waterproof PVC Modular Kitchen",
                    category = "PVC Kitchen",
                    finish = "Walnut & Gloss Ivory",
                    dimensions = "18mm PVC Foam Board",
                    pricePerUnit = 1350.0,
                    unit = "Sq.Ft",
                    imageKey = "kitchen",
                    description = "100% waterproof & termite-proof modular kitchen with SS 304 tandem baskets and soft-close hinges.",
                    inStock = true,
                    createdAtMillis = now,
                    updatedAtMillis = now
                ),
                CatalogItemEntity(
                    id = "cat_seed_pvc_wardrobe",
                    userId = userId,
                    name = "Designer PVC Bedroom Wardrobe",
                    category = "PVC Wardrobe",
                    finish = "Warm Oak & Matte Charcoal",
                    dimensions = "7ft x 6ft Standard",
                    pricePerUnit = 1150.0,
                    unit = "Sq.Ft",
                    imageKey = "wardrobe",
                    description = "Full-height waterproof PVC wardrobe with loft storage, sliding/hinged doors, and brushed steel handles.",
                    inStock = true,
                    createdAtMillis = now,
                    updatedAtMillis = now
                ),
                CatalogItemEntity(
                    id = "cat_seed_tv_unit",
                    userId = userId,
                    name = "Wall-Mounted PVC TV Console",
                    category = "TV Unit",
                    finish = "Teak Woodgrain & Slate",
                    dimensions = "6ft x 5ft",
                    pricePerUnit = 16500.0,
                    unit = "Set",
                    imageKey = "wardrobe",
                    description = "Modern floating TV panel with concealed wiring channel, cove LED strip, and drawer storage.",
                    inStock = true,
                    createdAtMillis = now,
                    updatedAtMillis = now
                ),
                CatalogItemEntity(
                    id = "cat_seed_ss_railing",
                    userId = userId,
                    name = "SS 304 Stainless Steel & Glass Railing",
                    category = "Steel Railing",
                    finish = "Mirror / Brush Satin 304",
                    dimensions = "3ft Height • 12mm Glass",
                    pricePerUnit = 950.0,
                    unit = "Rft",
                    imageKey = "railing",
                    description = "Heavy gauge 304 Jindal stainless steel staircase and balcony railing with 12mm toughened glass.",
                    inStock = true,
                    createdAtMillis = now,
                    updatedAtMillis = now
                ),
                CatalogItemEntity(
                    id = "cat_seed_alu_balcony",
                    userId = userId,
                    name = "Aluminium Toughened Glass Balcony",
                    category = "Glass Balcony",
                    finish = "Matte Black / Champagne Powder Coat",
                    dimensions = "Custom Height • 10mm/12mm Glass",
                    pricePerUnit = 580.0,
                    unit = "Sq.Ft",
                    imageKey = "railing",
                    description = "Weatherproof heavy-duty aluminium profile balcony enclosure with clear or tinted toughened glass.",
                    inStock = true,
                    createdAtMillis = now,
                    updatedAtMillis = now
                ),
                CatalogItemEntity(
                    id = "cat_seed_pvc_door",
                    userId = userId,
                    name = "Flush Waterproof PVC Bathroom Door",
                    category = "PVC Door",
                    finish = "Digital Teak / Marble Print",
                    dimensions = "30in x 78in",
                    pricePerUnit = 4200.0,
                    unit = "Piece",
                    imageKey = "workshop",
                    description = "Zero-maintenance waterproof PVC door with matching frame and SS hardware.",
                    inStock = true,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            database.catalogItemDao().upsertAll(defaults)
        }
        syncManager?.triggerSync(userId)
    }

    // --- SHOP SETTINGS ---
    suspend fun saveShopSettings(settings: ShopSettingsEntity) {
        database.shopSettingsDao().upsert(
            settings.copy(
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncState.PENDING_UPLOAD
            )
        )
        syncManager?.triggerSync(settings.userId)
    }

    // --- CUSTOMERS ---
    suspend fun saveCustomer(customer: CustomerEntity) {
        val now = System.currentTimeMillis()
        val existing = database.customerDao().getById(customer.id)
        database.customerDao().upsert(
            customer.copy(
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                syncStatus = SyncState.PENDING_UPLOAD,
                syncedRemotely = existing?.syncedRemotely ?: false,
                deleted = false
            )
        )
        syncManager?.triggerSync(customer.userId)
    }

    suspend fun deleteCustomer(customer: CustomerEntity) {
        database.customerDao().upsert(
            customer.copy(
                deleted = true,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncState.PENDING_DELETE
            )
        )
        syncManager?.triggerSync(customer.userId)
    }

    // --- SALES & AUTOMATIC LINKED INITIAL PAYMENT (ZERO DUPLICATES VIA DETERMINISTIC ID) ---
    suspend fun saveSale(sale: SaleEntity) {
        val now = System.currentTimeMillis()
        val existing = database.saleDao().getById(sale.id)
        val computedSubtotal = sale.items.sumOf { it.qty * it.rate }
        val taxable = (computedSubtotal - sale.discount).coerceAtLeast(0.0)
        val gstAmount = taxable * (sale.gstPercent / 100.0)
        val total = taxable + gstAmount
        val due = (total - sale.paidAmount).coerceAtLeast(0.0)

        val finalSale = sale.copy(
            subtotal = computedSubtotal,
            gstAmount = gstAmount,
            totalAmount = total,
            dueAmount = due,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            syncStatus = SyncState.PENDING_UPLOAD,
            syncedRemotely = existing?.syncedRemotely ?: false,
            deleted = false
        )
        database.saleDao().upsert(finalSale)

        // Sync deterministic initial receipt payment so Dashboard Received & Khata are always 100% consistent
        val initPaymentId = "pay_init_${finalSale.id}"
        val existingInitPay = database.paymentDao().getById(initPaymentId)
        if (finalSale.paidAmount > 0.0) {
            val payMode = if (finalSale.paymentMode in setOf("CASH", "UPI", "BANK", "CHEQUE")) finalSale.paymentMode else "CASH"
            database.paymentDao().upsert(
                PaymentEntity(
                    id = initPaymentId,
                    userId = finalSale.userId,
                    customerId = finalSale.customerId.ifBlank { "walkin" },
                    customerName = finalSale.customerName.ifBlank { "Walk-in" },
                    saleId = finalSale.id,
                    amount = finalSale.paidAmount,
                    type = "RECEIVED",
                    mode = payMode,
                    dateMillis = finalSale.saleDateMillis,
                    note = "Bill ${finalSale.invoiceNumber}",
                    createdAtMillis = existingInitPay?.createdAtMillis ?: now,
                    updatedAtMillis = now,
                    syncStatus = SyncState.PENDING_UPLOAD,
                    syncedRemotely = existingInitPay?.syncedRemotely ?: false,
                    deleted = false
                )
            )
        } else if (existingInitPay != null) {
            database.paymentDao().upsert(
                existingInitPay.copy(
                    deleted = true,
                    updatedAtMillis = now,
                    syncStatus = SyncState.PENDING_DELETE
                )
            )
        }
        syncManager?.triggerSync(finalSale.userId)
    }

    suspend fun deleteSale(sale: SaleEntity) {
        val now = System.currentTimeMillis()
        database.saleDao().upsert(
            sale.copy(deleted = true, updatedAtMillis = now, syncStatus = SyncState.PENDING_DELETE)
        )
        val initPay = database.paymentDao().getById("pay_init_${sale.id}")
        if (initPay != null) {
            database.paymentDao().upsert(
                initPay.copy(deleted = true, updatedAtMillis = now, syncStatus = SyncState.PENDING_DELETE)
            )
        }
        syncManager?.triggerSync(sale.userId)
    }

    // --- PAYMENTS (LEN-DEN & PAYMENT HISTORY) ---
    suspend fun savePayment(payment: PaymentEntity) {
        val now = System.currentTimeMillis()
        val existing = database.paymentDao().getById(payment.id)
        database.paymentDao().upsert(
            payment.copy(
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                syncStatus = SyncState.PENDING_UPLOAD,
                syncedRemotely = existing?.syncedRemotely ?: false,
                deleted = false
            )
        )
        syncManager?.triggerSync(payment.userId)
    }

    suspend fun deletePayment(payment: PaymentEntity) {
        database.paymentDao().upsert(
            payment.copy(
                deleted = true,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncState.PENDING_DELETE
            )
        )
        syncManager?.triggerSync(payment.userId)
    }

    // --- EXPENSES & PURCHASES ---
    suspend fun saveExpense(expense: ExpenseEntity) {
        val now = System.currentTimeMillis()
        val existing = database.expenseDao().getById(expense.id)
        database.expenseDao().upsert(
            expense.copy(
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                syncStatus = SyncState.PENDING_UPLOAD,
                syncedRemotely = existing?.syncedRemotely ?: false,
                deleted = false
            )
        )
        syncManager?.triggerSync(expense.userId)
    }

    suspend fun deleteExpense(expense: ExpenseEntity) {
        database.expenseDao().upsert(
            expense.copy(
                deleted = true,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncState.PENDING_DELETE
            )
        )
        syncManager?.triggerSync(expense.userId)
    }

    // --- STAFF & ATTENDANCE ---
    suspend fun saveStaff(staff: StaffEntity) {
        val now = System.currentTimeMillis()
        val existing = database.staffDao().getById(staff.id)
        database.staffDao().upsert(
            staff.copy(
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                syncStatus = SyncState.PENDING_UPLOAD,
                syncedRemotely = existing?.syncedRemotely ?: false,
                deleted = false
            )
        )
        syncManager?.triggerSync(staff.userId)
    }

    suspend fun deleteStaff(staff: StaffEntity) {
        database.staffDao().upsert(
            staff.copy(
                deleted = true,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncState.PENDING_DELETE
            )
        )
        syncManager?.triggerSync(staff.userId)
    }

    suspend fun markAttendance(
        userId: String,
        staff: StaffEntity,
        dateKey: String,
        status: String,
        overtimeHours: Double = 0.0,
        advancePaid: Double = 0.0,
        note: String = ""
    ) {
        val now = System.currentTimeMillis()
        val deterministicId = "att_${staff.id}_${dateKey}"
        val existing = database.attendanceDao().getById(deterministicId)
        database.attendanceDao().upsert(
            AttendanceEntity(
                id = deterministicId,
                userId = userId,
                staffId = staff.id,
                staffName = staff.name,
                dateKey = dateKey,
                status = status,
                overtimeHours = overtimeHours,
                advancePaid = advancePaid,
                note = note,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                syncStatus = SyncState.PENDING_UPLOAD,
                syncedRemotely = existing?.syncedRemotely ?: false,
                deleted = false
            )
        )
        syncManager?.triggerSync(userId)
    }

    // --- CARPENTER WORK ---
    suspend fun saveCarpenterWork(work: CarpenterWorkEntity) {
        val now = System.currentTimeMillis()
        val existing = database.carpenterWorkDao().getById(work.id)
        val total = if (work.workType == "FIXED") work.totalAmount else work.quantityOrSqft * work.rate
        database.carpenterWorkDao().upsert(
            work.copy(
                totalAmount = total,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                syncStatus = SyncState.PENDING_UPLOAD,
                syncedRemotely = existing?.syncedRemotely ?: false,
                deleted = false
            )
        )
        syncManager?.triggerSync(work.userId)
    }

    suspend fun deleteCarpenterWork(work: CarpenterWorkEntity) {
        database.carpenterWorkDao().upsert(
            work.copy(
                deleted = true,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncState.PENDING_DELETE
            )
        )
        syncManager?.triggerSync(work.userId)
    }

    // --- MEASUREMENTS (STEEL RAILING & ALUMINIUM GLASS BALCONY) ---
    suspend fun saveMeasurement(measurement: MeasurementEntity) {
        val now = System.currentTimeMillis()
        val existing = database.measurementDao().getById(measurement.id)
        val totalAreaOrRft = if (measurement.totalAreaOrRft > 0.0) {
            measurement.totalAreaOrRft
        } else if (measurement.category == "STEEL_RAILING") {
            measurement.lengthFt * measurement.quantity
        } else {
            measurement.lengthFt * measurement.heightFt * measurement.quantity
        }
        val totalAmount = if (com.example.util.MeasurementMetadata.isMultiItemBill(measurement)) {
            val parsed = com.example.util.MeasurementMetadata.parse(measurement)
            val itemsSum = if (parsed.items.isNotEmpty()) parsed.itemsTotal else (totalAreaOrRft * measurement.rate)
            itemsSum + measurement.extraCharges
        } else {
            (totalAreaOrRft * measurement.rate) + measurement.extraCharges
        }
        database.measurementDao().upsert(
            measurement.copy(
                totalAreaOrRft = totalAreaOrRft,
                totalAmount = totalAmount,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                syncStatus = SyncState.PENDING_UPLOAD,
                syncedRemotely = existing?.syncedRemotely ?: false,
                deleted = false
            )
        )
        syncManager?.triggerSync(measurement.userId)
    }

    suspend fun deleteMeasurement(measurement: MeasurementEntity) {
        database.measurementDao().upsert(
            measurement.copy(
                deleted = true,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncState.PENDING_DELETE
            )
        )
        syncManager?.triggerSync(measurement.userId)
    }

    // --- PVC FURNITURE CATALOG ---
    suspend fun saveCatalogItem(item: CatalogItemEntity) {
        val now = System.currentTimeMillis()
        val existing = database.catalogItemDao().getById(item.id)
        database.catalogItemDao().upsert(
            item.copy(
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                syncStatus = SyncState.PENDING_UPLOAD,
                syncedRemotely = existing?.syncedRemotely ?: false,
                deleted = false
            )
        )
        syncManager?.triggerSync(item.userId)
    }

    suspend fun deleteCatalogItem(item: CatalogItemEntity) {
        database.catalogItemDao().upsert(
            item.copy(
                deleted = true,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncState.PENDING_DELETE
            )
        )
        syncManager?.triggerSync(item.userId)
    }

    // --- MODULAR KITCHEN & INTERIOR ESTIMATES ---
    suspend fun saveEstimate(estimate: InteriorEstimateEntity) {
        val now = System.currentTimeMillis()
        val existing = database.interiorEstimateDao().getById(estimate.id)
        val subtotal = estimate.items.sumOf { it.areaSqft * it.rate }
        val taxable = (subtotal - estimate.discount).coerceAtLeast(0.0)
        val total = taxable + (taxable * estimate.gstPercent / 100.0)
        database.interiorEstimateDao().upsert(
            estimate.copy(
                subtotal = subtotal,
                totalAmount = total,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now,
                syncStatus = SyncState.PENDING_UPLOAD,
                syncedRemotely = existing?.syncedRemotely ?: false,
                deleted = false
            )
        )
        syncManager?.triggerSync(estimate.userId)
    }

    suspend fun deleteEstimate(estimate: InteriorEstimateEntity) {
        database.interiorEstimateDao().upsert(
            estimate.copy(
                deleted = true,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncState.PENDING_DELETE
            )
        )
        syncManager?.triggerSync(estimate.userId)
    }

    // --- FULL JSON BACKUP & DEDUPLICATED RESTORE (FEATURE 16) ---
    suspend fun exportBackupJson(userId: String): String {
        val converters = AravalliConverters()
        val root = JSONObject()
        root.put("app", "ARAVALLI XSALE")
        root.put("version", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())

        root.put("customers", JSONArray().apply {
            database.customerDao().getAllActive(userId).forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("phone", c.phone)
                    put("address", c.address); put("notes", c.notes)
                    put("openingBalance", c.openingBalance)
                    put("createdAtMillis", c.createdAtMillis); put("updatedAtMillis", c.updatedAtMillis)
                })
            }
        })
        root.put("sales", JSONArray().apply {
            database.saleDao().getAllActive(userId).forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("invoiceNumber", s.invoiceNumber)
                    put("customerId", s.customerId); put("customerName", s.customerName)
                    put("customerPhone", s.customerPhone); put("saleDateMillis", s.saleDateMillis)
                    put("itemsJson", converters.fromSaleLineItems(s.items))
                    put("subtotal", s.subtotal); put("discount", s.discount)
                    put("gstPercent", s.gstPercent); put("gstAmount", s.gstAmount)
                    put("totalAmount", s.totalAmount); put("paidAmount", s.paidAmount)
                    put("dueAmount", s.dueAmount); put("paymentMode", s.paymentMode)
                    put("notes", s.notes); put("createdAtMillis", s.createdAtMillis); put("updatedAtMillis", s.updatedAtMillis)
                })
            }
        })
        root.put("payments", JSONArray().apply {
            database.paymentDao().getAllActive(userId).forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("customerId", p.customerId); put("customerName", p.customerName)
                    put("saleId", p.saleId); put("amount", p.amount); put("type", p.type)
                    put("mode", p.mode); put("dateMillis", p.dateMillis); put("note", p.note)
                    put("createdAtMillis", p.createdAtMillis); put("updatedAtMillis", p.updatedAtMillis)
                })
            }
        })
        root.put("expenses", JSONArray().apply {
            database.expenseDao().getAllActive(userId).forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id); put("title", e.title); put("entryType", e.entryType)
                    put("category", e.category); put("vendorName", e.vendorName)
                    put("amount", e.amount); put("paymentMode", e.paymentMode)
                    put("dateMillis", e.dateMillis); put("note", e.note)
                    put("createdAtMillis", e.createdAtMillis); put("updatedAtMillis", e.updatedAtMillis)
                })
            }
        })
        root.put("staff", JSONArray().apply {
            database.staffDao().getAllActive(userId).forEach { st ->
                put(JSONObject().apply {
                    put("id", st.id); put("name", st.name); put("phone", st.phone)
                    put("role", st.role); put("dailyWage", st.dailyWage)
                    put("monthlySalary", st.monthlySalary); put("active", st.active)
                    put("joinedDateMillis", st.joinedDateMillis)
                    put("createdAtMillis", st.createdAtMillis); put("updatedAtMillis", st.updatedAtMillis)
                })
            }
        })
        root.put("attendance", JSONArray().apply {
            database.attendanceDao().getAllActive(userId).forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("staffId", a.staffId); put("staffName", a.staffName)
                    put("dateKey", a.dateKey); put("status", a.status)
                    put("overtimeHours", a.overtimeHours); put("advancePaid", a.advancePaid)
                    put("note", a.note); put("createdAtMillis", a.createdAtMillis); put("updatedAtMillis", a.updatedAtMillis)
                })
            }
        })
        root.put("carpenter_works", JSONArray().apply {
            database.carpenterWorkDao().getAllActive(userId).forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id); put("carpenterName", w.carpenterName); put("phone", w.phone)
                    put("customerName", w.customerName); put("workDescription", w.workDescription)
                    put("workType", w.workType); put("quantityOrSqft", w.quantityOrSqft)
                    put("rate", w.rate); put("totalAmount", w.totalAmount); put("paidAmount", w.paidAmount)
                    put("dateMillis", w.dateMillis); put("status", w.status); put("note", w.note)
                    put("createdAtMillis", w.createdAtMillis); put("updatedAtMillis", w.updatedAtMillis)
                })
            }
        })
        root.put("measurements", JSONArray().apply {
            database.measurementDao().getAllActive(userId).forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id); put("category", m.category); put("customerName", m.customerName)
                    put("customerPhone", m.customerPhone); put("siteLocation", m.siteLocation)
                    put("materialSpec", m.materialSpec); put("lengthFt", m.lengthFt)
                    put("heightFt", m.heightFt); put("quantity", m.quantity)
                    put("totalAreaOrRft", m.totalAreaOrRft); put("rate", m.rate)
                    put("extraCharges", m.extraCharges); put("totalAmount", m.totalAmount)
                    put("dateMillis", m.dateMillis); put("notes", m.notes)
                    put("createdAtMillis", m.createdAtMillis); put("updatedAtMillis", m.updatedAtMillis)
                })
            }
        })
        root.put("catalog_items", JSONArray().apply {
            database.catalogItemDao().getAllActive(userId).forEach { it ->
                put(JSONObject().apply {
                    put("id", it.id); put("name", it.name); put("category", it.category)
                    put("finish", it.finish); put("dimensions", it.dimensions)
                    put("pricePerUnit", it.pricePerUnit); put("unit", it.unit)
                    put("imageKey", it.imageKey); put("description", it.description)
                    put("inStock", it.inStock); put("createdAtMillis", it.createdAtMillis)
                    put("updatedAtMillis", it.updatedAtMillis)
                })
            }
        })
        root.put("interior_estimates", JSONArray().apply {
            database.interiorEstimateDao().getAllActive(userId).forEach { est ->
                put(JSONObject().apply {
                    put("id", est.id); put("estimateNumber", est.estimateNumber)
                    put("customerName", est.customerName); put("customerPhone", est.customerPhone)
                    put("projectType", est.projectType); put("layoutType", est.layoutType)
                    put("materialGrade", est.materialGrade)
                    put("itemsJson", converters.fromEstimateLineItems(est.items))
                    put("subtotal", est.subtotal); put("discount", est.discount)
                    put("gstPercent", est.gstPercent); put("totalAmount", est.totalAmount)
                    put("dateMillis", est.dateMillis); put("status", est.status)
                    put("notes", est.notes); put("createdAtMillis", est.createdAtMillis)
                    put("updatedAtMillis", est.updatedAtMillis)
                })
            }
        })
        return root.toString(2)
    }

    suspend fun importBackupJson(userId: String, rawJson: String): Result<Int> {
        return try {
            val converters = AravalliConverters()
            val root = JSONObject(rawJson)
            var restoredCount = 0

            root.optJSONArray("customers")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { newRecordId("cust") }
                    val existing = database.customerDao().getById(id)
                    database.customerDao().upsert(
                        CustomerEntity(
                            id = id, userId = userId,
                            name = o.optString("name"), phone = o.optString("phone"),
                            address = o.optString("address"), notes = o.optString("notes"),
                            openingBalance = o.optDouble("openingBalance", 0.0),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.PENDING_UPLOAD,
                            syncedRemotely = existing?.syncedRemotely ?: false
                        )
                    )
                    restoredCount++
                }
            }
            root.optJSONArray("sales")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { newRecordId("sale") }
                    val existing = database.saleDao().getById(id)
                    database.saleDao().upsert(
                        SaleEntity(
                            id = id, userId = userId,
                            invoiceNumber = o.optString("invoiceNumber"),
                            customerId = o.optString("customerId"),
                            customerName = o.optString("customerName"),
                            customerPhone = o.optString("customerPhone"),
                            saleDateMillis = o.optLong("saleDateMillis", System.currentTimeMillis()),
                            items = converters.toSaleLineItems(o.optString("itemsJson")),
                            subtotal = o.optDouble("subtotal", 0.0),
                            discount = o.optDouble("discount", 0.0),
                            gstPercent = o.optDouble("gstPercent", 0.0),
                            gstAmount = o.optDouble("gstAmount", 0.0),
                            totalAmount = o.optDouble("totalAmount", 0.0),
                            paidAmount = o.optDouble("paidAmount", 0.0),
                            dueAmount = o.optDouble("dueAmount", 0.0),
                            paymentMode = o.optString("paymentMode", "CASH"),
                            notes = o.optString("notes"),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.PENDING_UPLOAD,
                            syncedRemotely = existing?.syncedRemotely ?: false
                        )
                    )
                    restoredCount++
                }
            }
            root.optJSONArray("payments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { newRecordId("pay") }
                    val existing = database.paymentDao().getById(id)
                    database.paymentDao().upsert(
                        PaymentEntity(
                            id = id, userId = userId,
                            customerId = o.optString("customerId"),
                            customerName = o.optString("customerName"),
                            saleId = o.optString("saleId"),
                            amount = o.optDouble("amount", 0.0),
                            type = o.optString("type", "RECEIVED"),
                            mode = o.optString("mode", "CASH"),
                            dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                            note = o.optString("note"),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.PENDING_UPLOAD,
                            syncedRemotely = existing?.syncedRemotely ?: false
                        )
                    )
                    restoredCount++
                }
            }
            root.optJSONArray("expenses")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { newRecordId("exp") }
                    val existing = database.expenseDao().getById(id)
                    database.expenseDao().upsert(
                        ExpenseEntity(
                            id = id, userId = userId,
                            title = o.optString("title"), entryType = o.optString("entryType", "EXPENSE"),
                            category = o.optString("category", "Other"), vendorName = o.optString("vendorName"),
                            amount = o.optDouble("amount", 0.0), paymentMode = o.optString("paymentMode", "CASH"),
                            dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                            note = o.optString("note"),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.PENDING_UPLOAD,
                            syncedRemotely = existing?.syncedRemotely ?: false
                        )
                    )
                    restoredCount++
                }
            }
            root.optJSONArray("staff")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { newRecordId("stf") }
                    val existing = database.staffDao().getById(id)
                    database.staffDao().upsert(
                        StaffEntity(
                            id = id, userId = userId,
                            name = o.optString("name"), phone = o.optString("phone"),
                            role = o.optString("role", "Fitter"),
                            dailyWage = o.optDouble("dailyWage", 0.0),
                            monthlySalary = o.optDouble("monthlySalary", 0.0),
                            active = o.optBoolean("active", true),
                            joinedDateMillis = o.optLong("joinedDateMillis", System.currentTimeMillis()),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.PENDING_UPLOAD,
                            syncedRemotely = existing?.syncedRemotely ?: false
                        )
                    )
                    restoredCount++
                }
            }
            root.optJSONArray("attendance")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { newRecordId("att") }
                    val existing = database.attendanceDao().getById(id)
                    database.attendanceDao().upsert(
                        AttendanceEntity(
                            id = id, userId = userId,
                            staffId = o.optString("staffId"), staffName = o.optString("staffName"),
                            dateKey = o.optString("dateKey"), status = o.optString("status", "PRESENT"),
                            overtimeHours = o.optDouble("overtimeHours", 0.0),
                            advancePaid = o.optDouble("advancePaid", 0.0),
                            note = o.optString("note"),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.PENDING_UPLOAD,
                            syncedRemotely = existing?.syncedRemotely ?: false
                        )
                    )
                    restoredCount++
                }
            }
            root.optJSONArray("carpenter_works")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { newRecordId("crp") }
                    val existing = database.carpenterWorkDao().getById(id)
                    database.carpenterWorkDao().upsert(
                        CarpenterWorkEntity(
                            id = id, userId = userId,
                            carpenterName = o.optString("carpenterName"), phone = o.optString("phone"),
                            customerName = o.optString("customerName"), workDescription = o.optString("workDescription"),
                            workType = o.optString("workType", "SQFT"),
                            quantityOrSqft = o.optDouble("quantityOrSqft", 0.0),
                            rate = o.optDouble("rate", 0.0), totalAmount = o.optDouble("totalAmount", 0.0),
                            paidAmount = o.optDouble("paidAmount", 0.0),
                            dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                            status = o.optString("status", "IN_PROGRESS"), note = o.optString("note"),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.PENDING_UPLOAD,
                            syncedRemotely = existing?.syncedRemotely ?: false
                        )
                    )
                    restoredCount++
                }
            }
            root.optJSONArray("measurements")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { newRecordId("msr") }
                    val existing = database.measurementDao().getById(id)
                    database.measurementDao().upsert(
                        MeasurementEntity(
                            id = id, userId = userId,
                            category = o.optString("category", "STEEL_RAILING"),
                            customerName = o.optString("customerName"), customerPhone = o.optString("customerPhone"),
                            siteLocation = o.optString("siteLocation"), materialSpec = o.optString("materialSpec"),
                            lengthFt = o.optDouble("lengthFt", 0.0), heightFt = o.optDouble("heightFt", 3.0),
                            quantity = o.optInt("quantity", 1),
                            totalAreaOrRft = o.optDouble("totalAreaOrRft", 0.0),
                            rate = o.optDouble("rate", 0.0), extraCharges = o.optDouble("extraCharges", 0.0),
                            totalAmount = o.optDouble("totalAmount", 0.0),
                            dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                            notes = o.optString("notes"),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.PENDING_UPLOAD,
                            syncedRemotely = existing?.syncedRemotely ?: false
                        )
                    )
                    restoredCount++
                }
            }
            root.optJSONArray("catalog_items")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { newRecordId("cat") }
                    val existing = database.catalogItemDao().getById(id)
                    database.catalogItemDao().upsert(
                        CatalogItemEntity(
                            id = id, userId = userId,
                            name = o.optString("name"), category = o.optString("category", "PVC Kitchen"),
                            finish = o.optString("finish"), dimensions = o.optString("dimensions"),
                            pricePerUnit = o.optDouble("pricePerUnit", 0.0), unit = o.optString("unit", "Sq.Ft"),
                            imageKey = o.optString("imageKey", "kitchen"), description = o.optString("description"),
                            inStock = o.optBoolean("inStock", true),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.PENDING_UPLOAD,
                            syncedRemotely = existing?.syncedRemotely ?: false
                        )
                    )
                    restoredCount++
                }
            }
            root.optJSONArray("interior_estimates")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank { newRecordId("est") }
                    val existing = database.interiorEstimateDao().getById(id)
                    database.interiorEstimateDao().upsert(
                        InteriorEstimateEntity(
                            id = id, userId = userId,
                            estimateNumber = o.optString("estimateNumber"),
                            customerName = o.optString("customerName"), customerPhone = o.optString("customerPhone"),
                            projectType = o.optString("projectType", "MODULAR_KITCHEN"),
                            layoutType = o.optString("layoutType", "L-Shape"),
                            materialGrade = o.optString("materialGrade"),
                            items = converters.toEstimateLineItems(o.optString("itemsJson")),
                            subtotal = o.optDouble("subtotal", 0.0), discount = o.optDouble("discount", 0.0),
                            gstPercent = o.optDouble("gstPercent", 18.0), totalAmount = o.optDouble("totalAmount", 0.0),
                            dateMillis = o.optLong("dateMillis", System.currentTimeMillis()),
                            status = o.optString("status", "DRAFT"), notes = o.optString("notes"),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncState.PENDING_UPLOAD,
                            syncedRemotely = existing?.syncedRemotely ?: false
                        )
                    )
                    restoredCount++
                }
            }

            syncManager?.triggerSync(userId)
            Result.success(restoredCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
