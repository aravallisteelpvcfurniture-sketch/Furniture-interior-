package com.example.notifications

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Handles Firebase Cloud Messaging tokens and push messages when google-services.json is present.
 * Safe in offline builds without Firebase config because Android only invokes this service via FCM.
 */
class AravalliMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        NotificationHelper.saveFcmToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        NotificationHelper.createNotificationChannel(applicationContext)

        val title = message.notification?.title
            ?.takeIf { it.isNotBlank() }
            ?: message.data["title"]?.takeIf { it.isNotBlank() }
            ?: "Aravalli XSale"

        val body = message.notification?.body
            ?.takeIf { it.isNotBlank() }
            ?: message.data["body"]?.takeIf { it.isNotBlank() }
            ?: message.data["message"]?.takeIf { it.isNotBlank() }
            ?: return

        NotificationHelper.showAlertNotification(
            context = applicationContext,
            title = title,
            message = body
        )
    }
}
