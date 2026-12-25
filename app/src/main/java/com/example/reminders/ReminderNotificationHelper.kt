package com.example.reminders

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

/**
 * Status-bar notification helper dedicated STRICTLY to business reminders:
 * - Due Udhar / payments
 * - Pending site measurements
 *
 * Raw Firebase AI Logic / App Check errors, sync status messages, and unshared PDF bills
 * are NEVER posted to the status bar or counted in badges.
 */
object ReminderNotificationHelper {

    const val CHANNEL_ID = "aravalli_reminders"
    const val CHANNEL_NAME = "Business Reminders"
    const val EXTRA_TARGET_ROUTE = "extra_target_route"

    private const val GROUP_KEY = "com.example.aravalli.BUSINESS_REMINDERS"
    private const val SUMMARY_NOTIFICATION_ID = 9100
    private const val BASE_ITEM_NOTIFICATION_ID = 9101
    private const val MAX_INDIVIDUAL_NOTIFICATIONS = 5

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Due udhar payments and pending site measurement reminders"
                    setShowBadge(true)
                    enableLights(true)
                    enableVibration(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun hasPostNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun areNotificationsEnabled(context: Context): Boolean {
        return hasPostNotificationPermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun openAppInfoSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun buildLaunchIntent(context: Context, targetRoute: String): Intent {
        return Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TARGET_ROUTE, targetRoute)
        }
    }

    fun extractTargetRoute(intent: Intent?): String? {
        return intent?.getStringExtra(EXTRA_TARGET_ROUTE)?.takeIf { it.isNotBlank() }
    }

    private fun buildContentPendingIntent(
        context: Context,
        requestCode: Int,
        targetRoute: String
    ): PendingIntent {
        val launchIntent = buildLaunchIntent(context, targetRoute)
        return PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Syncs active status-bar BigTextStyle notifications and launcher app-icon badge count
     * strictly for due udhar/payment and pending site measurement items.
     */
    fun syncBusinessReminders(
        context: Context,
        allDueItems: List<SilentReminderItem>,
        unreadBusinessCount: Int
    ) {
        ensureChannel(context)
        val businessItems = allDueItems.filter {
            it.category == ReminderCategory.UDHAR_DUE ||
                it.category == ReminderCategory.PENDING_MEASUREMENTS
        }

        if (unreadBusinessCount <= 0 || businessItems.isEmpty()) {
            cancelAllReminders(context)
            return
        }

        if (!areNotificationsEnabled(context)) return

        val manager = NotificationManagerCompat.from(context)
        val displayItems = businessItems.take(MAX_INDIVIDUAL_NOTIFICATIONS)

        try {
            // Post individual full-text BigTextStyle reminders
            displayItems.forEachIndexed { index, item ->
                val notifId = BASE_ITEM_NOTIFICATION_ID + index
                val fullText = item.fullMessage.ifBlank { "${item.title}\n${item.subtitle}" }
                val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_aravalli)
                    .setContentTitle(item.title)
                    .setContentText(fullText)
                    .setStyle(
                        NotificationCompat.BigTextStyle()
                            .setBigContentTitle(item.title)
                            .bigText(fullText)
                    )
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setNumber(unreadBusinessCount)
                    .setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
                    .setGroup(GROUP_KEY)
                    .setOnlyAlertOnce(true)
                    .setAutoCancel(true)
                    .setContentIntent(buildContentPendingIntent(context, notifId, item.targetRoute))
                    .build()

                manager.notify(notifId, notification)
            }

            // Cancel any leftover notification slots when active reminders shrink
            for (i in displayItems.size until MAX_INDIVIDUAL_NOTIFICATIONS) {
                manager.cancel(BASE_ITEM_NOTIFICATION_ID + i)
            }

            // Summary notification keeps launcher badge count synced accurately
            val summaryTitle = if (unreadBusinessCount == 1) {
                "1 Pending Business Reminder"
            } else {
                "$unreadBusinessCount Pending Business Reminders"
            }
            val summaryBody = displayItems.joinToString("\n\n") { item ->
                "• ${item.fullMessage.ifBlank { "${item.title} — ${item.subtitle}" }}"
            }
            val summaryRoute = displayItems.firstOrNull()?.targetRoute ?: AppRoutes.KHATA
            val summaryNotification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_aravalli)
                .setContentTitle(summaryTitle)
                .setContentText(displayItems.first().fullMessage.ifBlank { displayItems.first().subtitle })
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle(summaryTitle)
                        .bigText(summaryBody)
                )
                .setNumber(unreadBusinessCount)
                .setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
                .setGroup(GROUP_KEY)
                .setGroupSummary(true)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setContentIntent(buildContentPendingIntent(context, SUMMARY_NOTIFICATION_ID, summaryRoute))
                .build()

            manager.notify(SUMMARY_NOTIFICATION_ID, summaryNotification)
        } catch (_: SecurityException) {
            // Permission revoked mid-flight; silently ignore
        }
    }

    /**
     * Triggers an immediate full-text BigTextStyle preview notification for verification.
     */
    fun sendTestFullTextReminder(
        context: Context,
        activeItem: SilentReminderItem?,
        badgeCount: Int
    ): Boolean {
        ensureChannel(context)
        if (!areNotificationsEnabled(context)) return false

        val title = activeItem?.title ?: "Sample Udhar Reminder"
        val fullText = activeItem?.fullMessage?.takeIf { it.isNotBlank() }
            ?: "Customer: Ramesh Patel\nAmount: ₹12,500 due\nWork Type: SS 304 Railing & 12mm Toughened Glass\nDue Date: Today (Check Khata in Aravalli XSale)"
        val route = activeItem?.targetRoute ?: AppRoutes.KHATA
        val count = badgeCount.coerceAtLeast(1)

        return try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_aravalli)
                .setContentTitle(title)
                .setContentText(fullText)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle(title)
                        .bigText(fullText)
                )
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setNumber(count)
                .setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
                .setAutoCancel(true)
                .setContentIntent(buildContentPendingIntent(context, SUMMARY_NOTIFICATION_ID + 50, route))
                .build()

            NotificationManagerCompat.from(context).notify(SUMMARY_NOTIFICATION_ID + 50, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelAllReminders(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(SUMMARY_NOTIFICATION_ID)
        for (i in 0 until MAX_INDIVIDUAL_NOTIFICATIONS) {
            manager.cancel(BASE_ITEM_NOTIFICATION_ID + i)
        }
    }
}
