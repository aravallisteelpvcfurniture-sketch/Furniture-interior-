package com.example.reminders

import android.content.Context
import android.net.Uri
import com.example.AppRoutes
import com.example.data.local.MeasurementEntity
import com.example.data.local.SaleEntity
import com.example.data.remote.SyncStatusUi
import com.example.util.formatRupees
import com.example.viewmodel.CustomerBalanceSummary
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale

data class BusinessProfile(
    val shopName: String = DEFAULT_SHOP_NAME,
    val owners: String = DEFAULT_OWNERS,
    val address: String = DEFAULT_ADDRESS,
    val phone: String = DEFAULT_PHONE,
    val website: String = DEFAULT_WEBSITE,
    val gstNumber: String = "",
    val customLogoPath: String? = null
) {
    companion object {
        const val DEFAULT_SHOP_NAME = "Aravalli Steel & PVC Furniture"
        const val DEFAULT_OWNERS = "Harish bhai Patel & Dinesh bhai Patel"
        const val DEFAULT_ADDRESS = "Shyam Arcade, 14, Meghraj Road, Modasa, Gujarat 383315"
        const val DEFAULT_PHONE = "9574514191"
        const val DEFAULT_WEBSITE = "https://aravallisteelpvc.free.nf"
    }
}

enum class ReminderCategory {
    UDHAR_DUE,
    PENDING_MEASUREMENTS,
    UNSHARED_PDF_BILLS,
    SYNC_STATUS
}

data class ReminderSettings(
    val enabled: Boolean = true,
    val intervalMinutes: Int = 60, // 30, 60, 120, 240
    val startMinutesOfDay: Int = 9 * 60, // 09:00
    val endMinutesOfDay: Int = 20 * 60, // 20:00
    val udharDueEnabled: Boolean = true,
    val pendingMeasurementsEnabled: Boolean = true,
    val unsharedPdfBillsEnabled: Boolean = true,
    val syncStatusEnabled: Boolean = true
) {
    companion object {
        val ALLOWED_INTERVALS = listOf(30, 60, 120, 240)
    }
}

data class SilentReminderItem(
    val id: String,
    val category: ReminderCategory,
    val title: String,
    val subtitle: String,
    val targetRoute: String
)

/**
 * Pure in-app silent reminder scheduler & business logo storage helper.
 * Uses ZERO NotificationChannel, NotificationManager, or POST_NOTIFICATIONS APIs.
 */
object SilentReminderManager {

    private const val PREFS_NAME = "aravalli_silent_reminders"
    private const val KEY_SHARED_PDF_SALE_IDS = "shared_pdf_sale_ids"
    private const val CUSTOM_LOGO_FILENAME = "custom_business_logo.jpg"

    fun currentMinutesOfDay(timeMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun formatMinutesAsTime(minutesOfDay: Int): String {
        val clamped = ((minutesOfDay % (24 * 60)) + (24 * 60)) % (24 * 60)
        val hh = clamped / 60
        val mm = clamped % 60
        return String.format(Locale.US, "%02d:%02d", hh, mm)
    }

    fun isWithinActiveHours(
        nowMinutes: Int,
        startMinutes: Int,
        endMinutes: Int
    ): Boolean {
        return if (startMinutes <= endMinutes) {
            nowMinutes in startMinutes..endMinutes
        } else {
            // Overnight window wrap (e.g., 22:00 to 06:00)
            nowMinutes >= startMinutes || nowMinutes <= endMinutes
        }
    }

    fun shouldSurfaceReminderBanner(
        settings: ReminderSettings,
        dueCount: Int,
        nowMillis: Long,
        nowMinutes: Int,
        snoozeUntilMillis: Long,
        lastShownAtMillis: Long,
        forceCheck: Boolean = false
    ): Boolean {
        if (!settings.enabled || dueCount <= 0) return false
        if (forceCheck) return true
        if (!isWithinActiveHours(nowMinutes, settings.startMinutesOfDay, settings.endMinutesOfDay)) {
            return false
        }
        if (nowMillis < snoozeUntilMillis) return false
        val intervalMs = settings.intervalMinutes.coerceAtLeast(30) * 60_000L
        return (nowMillis - lastShownAtMillis) >= intervalMs
    }

    fun buildDueReminders(
        settings: ReminderSettings,
        balances: List<CustomerBalanceSummary>,
        measurements: List<MeasurementEntity>,
        sales: List<SaleEntity>,
        sharedPdfSaleIds: Set<String>,
        syncStatus: SyncStatusUi,
        doneIds: Set<String>
    ): List<SilentReminderItem> {
        if (!settings.enabled) return emptyList()
        val items = mutableListOf<SilentReminderItem>()

        // 1. Udhar / Payment due
        if (settings.udharDueEnabled) {
            val pending = balances.filter { it.netUdhar > 0.0 }.sortedByDescending { it.netUdhar }
            if (pending.isNotEmpty()) {
                val top = pending.first()
                val id = "rem_udhar_${pending.size}_${top.customer.id}"
                if (id !in doneIds) {
                    val total = pending.sumOf { it.netUdhar }
                    items.add(
                        SilentReminderItem(
                            id = id,
                            category = ReminderCategory.UDHAR_DUE,
                            title = "${pending.size} Udhar Due (${formatRupees(total)})",
                            subtitle = "Top: ${top.customer.name} • ${formatRupees(top.netUdhar)}",
                            targetRoute = AppRoutes.KHATA
                        )
                    )
                }
            }
        }

        // 2. Pending site measurements (SS 304/202 railing, 12mm toughened glass, Domal windows, Realplast/RAMA PVC)
        if (settings.pendingMeasurementsEnabled) {
            measurements.take(5).forEach { m ->
                val id = "rem_msr_${m.id}"
                if (id !in doneIds) {
                    val isAlum = m.category.contains("ALUMINIUM", ignoreCase = true)
                    val route = if (isAlum) AppRoutes.MEASUREMENTS_BALCONY else AppRoutes.MEASUREMENTS
                    val tag = if (isAlum) "Domal / 12mm Glass" else "SS 304/202 Railing / PVC"
                    items.add(
                        SilentReminderItem(
                            id = id,
                            category = ReminderCategory.PENDING_MEASUREMENTS,
                            title = "${m.customerName.ifBlank { "Site" }} • $tag",
                            subtitle = "${m.siteLocation.ifBlank { "Modasa" }} • ${formatRupees(m.totalAmount)}",
                            targetRoute = route
                        )
                    )
                }
            }
        }

        // 3. Unshared PDF bills
        if (settings.unsharedPdfBillsEnabled) {
            val unshared = sales.filter { it.id !in sharedPdfSaleIds }.take(5)
            unshared.forEach { sale ->
                val id = "rem_pdf_${sale.id}"
                if (id !in doneIds) {
                    items.add(
                        SilentReminderItem(
                            id = id,
                            category = ReminderCategory.UNSHARED_PDF_BILLS,
                            title = "Unshared PDF: ${sale.invoiceNumber}",
                            subtitle = "${sale.customerName} • ${formatRupees(sale.totalAmount)}",
                            targetRoute = AppRoutes.SALES
                        )
                    )
                }
            }
        }

        // 4. Room / Firestore sync status
        if (settings.syncStatusEnabled) {
            if (!syncStatus.lastError.isNullOrBlank()) {
                val id = "rem_sync_err_${syncStatus.lastError.hashCode()}"
                if (id !in doneIds) {
                    items.add(
                        SilentReminderItem(
                            id = id,
                            category = ReminderCategory.SYNC_STATUS,
                            title = "Sync Attention Needed",
                            subtitle = syncStatus.lastError,
                            targetRoute = AppRoutes.BACKUP
                        )
                    )
                }
            } else if (syncStatus.isCloudEnabled && syncStatus.pendingCount > 0) {
                val id = "rem_sync_pending_${syncStatus.pendingCount}"
                if (id !in doneIds) {
                    items.add(
                        SilentReminderItem(
                            id = id,
                            category = ReminderCategory.SYNC_STATUS,
                            title = "${syncStatus.pendingCount} Records Pending Cloud Sync",
                            subtitle = if (syncStatus.isOnline) "Tap to sync Room → Firestore" else "Offline — saved safely in Room",
                            targetRoute = AppRoutes.BACKUP
                        )
                    )
                }
            }
        }

        return items
    }

    // Lightweight SharedPreferences tracker so PdfGenerator marks bills shared without extra coroutine boilerplate
    fun markSalePdfShared(context: Context, saleId: String) {
        if (saleId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = prefs.getStringSet(KEY_SHARED_PDF_SALE_IDS, emptySet()).orEmpty().toMutableSet()
        updated.add(saleId)
        prefs.edit().putStringSet(KEY_SHARED_PDF_SALE_IDS, updated).apply()
    }

    fun getSharedPdfSaleIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_SHARED_PDF_SALE_IDS, emptySet()).orEmpty().toSet()
    }

    // Safe local copy of user-picked logo into internal app storage (zero storage permissions needed)
    fun saveCustomLogoFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            val outFile = File(context.filesDir, CUSTOM_LOGO_FILENAME)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            outFile.absolutePath
        }.getOrNull()
    }

    fun clearCustomLogoFile(context: Context) {
        runCatching {
            val file = File(context.filesDir, CUSTOM_LOGO_FILENAME)
            if (file.exists()) file.delete()
        }
    }
}
