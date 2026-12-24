package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.AppRoutes
import com.example.MainActivity
import com.example.R
import com.google.firebase.FirebaseApp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AlertCategory(
    val prefKey: String,
    val notificationId: Int,
    val defaultRoute: String
) {
    UDHAR_PAYMENT("alert_cat_udhar", 1001, AppRoutes.KHATA),
    PDF_WHATSAPP("alert_cat_pdf_whatsapp", 1002, AppRoutes.SALES),
    STAFF_CARPENTER("alert_cat_staff_carpenter", 1003, AppRoutes.STAFF),
    MEASUREMENT_FOLLOWUP("alert_cat_measurement", 1004, AppRoutes.MEASUREMENTS),
    CLOUD_SYNC("alert_cat_cloud_sync", 1005, AppRoutes.BACKUP),
    CATALOG_APK("alert_cat_catalog_apk", 1006, AppRoutes.CATALOG)
}

/**
 * Central helper for local alerts, single notification channel management,
 * runtime POST_NOTIFICATIONS checks, tap-to-open deep-link intents,
 * App Info navigation, and FCM token persistence in Aravalli XSale.
 */
object NotificationHelper {
    const val CHANNEL_ID = "aravalli_xsale_alerts"
    const val CHANNEL_NAME = "Aravalli XSale Alerts"
    const val CHANNEL_DESCRIPTION =
        "Udhar reminders, PDF bills, staff & carpenter hisab, site measurements, sync status, and catalog/APK updates"

    const val EXTRA_TARGET_ROUTE = "extra_target_route"

    private const val PREFS_NAME = "aravalli_notifications"
    private const val KEY_PROMPTED_STARTUP = "post_notif_prompted"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val KEY_LAST_UDHAR_SUMMARY_DAY = "last_udhar_summary_day"
    private const val KEY_LAST_SYNC_SIGNATURE = "last_sync_signature"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESCRIPTION
                enableVibration(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val grantedRuntime = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return grantedRuntime && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun hasPromptedAtStartup(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PROMPTED_STARTUP, false)

    fun markPromptedAtStartup(context: Context) {
        prefs(context).edit().putBoolean(KEY_PROMPTED_STARTUP, true).apply()
    }

    fun isCategoryEnabled(context: Context, category: AlertCategory): Boolean =
        prefs(context).getBoolean(category.prefKey, true)

    fun setCategoryEnabled(context: Context, category: AlertCategory, enabled: Boolean) {
        prefs(context).edit().putBoolean(category.prefKey, enabled).apply()
    }

    fun saveFcmToken(context: Context, token: String) {
        prefs(context).edit().putString(KEY_FCM_TOKEN, token).apply()
    }

    fun getSavedFcmToken(context: Context): String? =
        prefs(context).getString(KEY_FCM_TOKEN, null)

    fun isFirebaseConfigured(context: Context): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        } catch (_: Exception) {
            false
        }
    }

    fun buildLaunchIntent(context: Context, targetRoute: String?): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!targetRoute.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_ROUTE, targetRoute)
            }
        }
    }

    fun extractTargetRoute(intent: Intent?): String? {
        return intent?.getStringExtra(EXTRA_TARGET_ROUTE)?.takeIf { it.isNotBlank() }
    }

    fun showAlertNotification(
        context: Context,
        title: String,
        message: String,
        targetRoute: String? = null,
        category: AlertCategory? = null,
        notificationId: Int = category?.notificationId ?: ((System.currentTimeMillis() and 0x7FFFFFFF).toInt())
    ): Boolean {
        createNotificationChannel(context)
        if (category != null && !isCategoryEnabled(context, category)) {
            return false
        }
        if (!hasNotificationPermission(context)) {
            return false
        }

        val resolvedRoute = targetRoute ?: category?.defaultRoute
        val launchIntent = buildLaunchIntent(context, resolvedRoute)
        val contentIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_aravalli)
            .setContentTitle(title.ifBlank { "Aravalli XSale" })
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    // --- 1. Udhar & Payment Reminders ---
    fun notifyUdharReminder(
        context: Context,
        title: String,
        message: String
    ): Boolean = showAlertNotification(
        context = context,
        title = title,
        message = message,
        targetRoute = AppRoutes.KHATA,
        category = AlertCategory.UDHAR_PAYMENT,
        notificationId = AlertCategory.UDHAR_PAYMENT.notificationId
    )

    fun notifyPendingUdharSummaryIfNeeded(
        context: Context,
        pendingCustomersCount: Int,
        totalUdharFormatted: String,
        todayKey: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
        force: Boolean = false
    ): Boolean {
        if (pendingCustomersCount <= 0) return false
        val p = prefs(context)
        if (!force && p.getString(KEY_LAST_UDHAR_SUMMARY_DAY, null) == todayKey) {
            return false
        }
        val sent = notifyUdharReminder(
            context = context,
            title = "Udhar Payment Reminder",
            message = "$pendingCustomersCount customers have pending balance ($totalUdharFormatted). Tap to open Khata."
        )
        if (sent) {
            p.edit().putString(KEY_LAST_UDHAR_SUMMARY_DAY, todayKey).apply()
        }
        return sent
    }

    // --- 2. PDF Bill & WhatsApp Share Status ---
    fun notifyPdfShareStatus(
        context: Context,
        title: String,
        message: String,
        targetRoute: String = AppRoutes.SALES
    ): Boolean = showAlertNotification(
        context = context,
        title = title,
        message = message,
        targetRoute = targetRoute,
        category = AlertCategory.PDF_WHATSAPP,
        notificationId = AlertCategory.PDF_WHATSAPP.notificationId
    )

    // --- 3. Carpenter & Staff Hisab ---
    fun notifyStaffOrCarpenter(
        context: Context,
        title: String,
        message: String,
        targetRoute: String = AppRoutes.STAFF
    ): Boolean = showAlertNotification(
        context = context,
        title = title,
        message = message,
        targetRoute = targetRoute,
        category = AlertCategory.STAFF_CARPENTER,
        notificationId = AlertCategory.STAFF_CARPENTER.notificationId
    )

    // --- 4. Site Measurement & Follow-Up ---
    fun notifyMeasurementFollowUp(
        context: Context,
        title: String,
        message: String,
        targetRoute: String = AppRoutes.MEASUREMENTS
    ): Boolean = showAlertNotification(
        context = context,
        title = title,
        message = message,
        targetRoute = targetRoute,
        category = AlertCategory.MEASUREMENT_FOLLOWUP,
        notificationId = AlertCategory.MEASUREMENT_FOLLOWUP.notificationId
    )

    // --- 5. Room & Firestore Cloud Sync Status (no spam) ---
    fun notifySyncStatus(
        context: Context,
        isSuccess: Boolean,
        detail: String,
        forceNotify: Boolean = false
    ): Boolean {
        val signature = "${if (isSuccess) "OK" else "ERR"}|${detail.trim()}"
        val p = prefs(context)
        if (!forceNotify && p.getString(KEY_LAST_SYNC_SIGNATURE, null) == signature) {
            return false
        }
        val title = if (isSuccess) "Cloud Sync Complete" else "Cloud Sync Needs Attention"
        val sent = showAlertNotification(
            context = context,
            title = title,
            message = detail,
            targetRoute = AppRoutes.BACKUP,
            category = AlertCategory.CLOUD_SYNC,
            notificationId = AlertCategory.CLOUD_SYNC.notificationId
        )
        if (sent) {
            p.edit().putString(KEY_LAST_SYNC_SIGNATURE, signature).apply()
        }
        return sent
    }

    // --- 6. Catalog & APK Build Update Reminders ---
    fun notifyCatalogOrApkUpdate(
        context: Context,
        title: String,
        message: String,
        targetRoute: String = AppRoutes.CATALOG
    ): Boolean = showAlertNotification(
        context = context,
        title = title,
        message = message,
        targetRoute = targetRoute,
        category = AlertCategory.CATALOG_APK,
        notificationId = AlertCategory.CATALOG_APK.notificationId
    )

    fun openAppNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppInfoIntent(context)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { openAppInfoSettings(context) }
    }

    fun openAppInfoSettings(context: Context) {
        runCatching {
            context.startActivity(buildAppInfoIntent(context))
        }
    }

    private fun buildAppInfoIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
