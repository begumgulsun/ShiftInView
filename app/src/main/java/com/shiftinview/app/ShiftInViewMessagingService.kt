package com.shiftinview.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ShiftInViewMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        ShiftInViewDeviceRegistration.saveCurrentToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "ShiftInView"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: return
        showNotification(title, body, message.data)
    }

    private fun showNotification(
        title: String,
        body: String,
        data: Map<String, String>
    ) {
        val manager = getSystemService(NotificationManager::class.java)
        val type = data["type"] ?: TYPE_GENERAL
        val channelId = channelIdFor(type)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                channelName(channelId),
                if (type == TYPE_BREAKING) {
                    NotificationManager.IMPORTANCE_HIGH
                } else {
                    NotificationManager.IMPORTANCE_DEFAULT
                }
            )
            manager.createNotificationChannel(channel)
        }

        val destination = ShiftInViewNotificationRouter.intentFor(this, data)
        val requestCode = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val pendingIntent = PendingIntent.getActivity(
            this,
            requestCode,
            destination,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(applicationInfo.icon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(requestCode, notification)
    }

    private fun channelIdFor(type: String): String = when (type) {
        TYPE_BREAKING -> CHANNEL_HIGH_SIGNAL
        TYPE_DIGEST -> CHANNEL_DIGESTS
        TYPE_ROOM -> CHANNEL_RESEARCH
        TYPE_FORECAST -> CHANNEL_FORECASTS
        TYPE_SOCIAL -> CHANNEL_SOCIAL
        else -> CHANNEL_UPDATES
    }

    private fun channelName(channelId: String): String = when (channelId) {
        CHANNEL_HIGH_SIGNAL -> ShiftInViewI18n.t(this, "High-signal updates")
        CHANNEL_DIGESTS -> ShiftInViewI18n.t(this, "Daily & Weekly Shift")
        CHANNEL_RESEARCH -> ShiftInViewI18n.t(this, "Research")
        CHANNEL_FORECASTS -> ShiftInViewI18n.t(this, "Forecasts")
        CHANNEL_SOCIAL -> ShiftInViewI18n.t(this, "Social & mentions")
        else -> ShiftInViewI18n.t(this, "ShiftInView updates")
    }

    private companion object {
        const val TYPE_GENERAL = "general"
        const val TYPE_BREAKING = "breaking"
        const val TYPE_DIGEST = "digest"
        const val TYPE_ROOM = "room"
        const val TYPE_FORECAST = "forecast"
        const val TYPE_SOCIAL = "social"

        const val CHANNEL_HIGH_SIGNAL = "shiftinview_high_signal"
        const val CHANNEL_DIGESTS = "shiftinview_digests"
        const val CHANNEL_RESEARCH = "shiftinview_research"
        const val CHANNEL_FORECASTS = "shiftinview_forecasts"
        const val CHANNEL_SOCIAL = "shiftinview_social"
        const val CHANNEL_UPDATES = "shiftinview_updates"
    }
}
