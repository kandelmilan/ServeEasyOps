package com.serveeasy.ops.features.notifications.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.serveeasy.ops.MainActivity
import com.serveeasy.ops.features.bookings.data.BookingRefreshScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class OpsMessagingService : FirebaseMessagingService() {
    @Inject lateinit var registrar: DeviceRegistrar

    @Inject lateinit var notificationStore: NotificationStore

    @Inject lateinit var bookingRefresh: BookingRefreshScheduler
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        scope.launch { runCatching { registrar.register(token) } }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val bookingId = message.data[MainActivity.EXTRA_BOOKING_ID]
        val type = message.data["type"]
        val cancelled = type == "booking.cancelled"
        val title = message.notification?.title ?: message.data["title"] ?: if (cancelled) "Booking cancelled" else "New booking"
        val body = message.notification?.body ?: message.data["body"] ?: "Open ServeEasy Ops to see the latest details."
        notificationStore.save(
            message.messageId ?: java.util.UUID
                .randomUUID()
                .toString(),
            title,
            body,
            bookingId,
        )
        if (bookingId != null) bookingRefresh.schedule(bookingId)
        val manager = getSystemService(NotificationManager::class.java)
        val channelId = if (cancelled) CANCELLED_CHANNEL_ID else NEW_CHANNEL_ID
        createChannels(this)
        val intent =
            Intent(Intent.ACTION_VIEW, bookingId?.let { Uri.parse("serveeasy-ops://bookings/$it") }, this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        val pendingIntent =
            PendingIntent.getActivity(
                this,
                (message.messageId ?: bookingId ?: title).hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            Notification
                .Builder(this, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()
        manager.notify((message.messageId ?: bookingId ?: title).hashCode(), notification)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NEW_CHANNEL_ID = "new_bookings"
        private const val CANCELLED_CHANNEL_ID = "cancelled_bookings"

        fun createChannels(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(NEW_CHANNEL_ID, "New bookings", NotificationManager.IMPORTANCE_DEFAULT))
            manager.createNotificationChannel(
                NotificationChannel(CANCELLED_CHANNEL_ID, "Cancelled bookings", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
    }
}
