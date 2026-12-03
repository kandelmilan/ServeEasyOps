package com.serveeasy.ops.features.notifications.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.serveeasy.ops.features.notifications.domain.SavedNotification
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun NotificationsScreen(
    notifications: List<SavedNotification>,
    onOpenBooking: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Notifications", style = MaterialTheme.typography.headlineMedium) }
        if (notifications.isEmpty()) {
            item {
                Text(
                    "No notifications yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(notifications, key = { it.id }) { notification ->
            NotificationCard(notification, onOpenBooking)
        }
    }
}

@Composable
private fun NotificationCard(
    notification: SavedNotification,
    onOpenBooking: (String) -> Unit,
) {
    val time =
        DateTimeFormatter
            .ofPattern("d MMM, h:mm a")
            .format(Instant.ofEpochMilli(notification.receivedAt).atZone(ZoneId.systemDefault()))
    Card(
        Modifier.fillMaxWidth().then(
            if (notification.bookingId != null) {
                Modifier.clickable { onOpenBooking(notification.bookingId) }
            } else {
                Modifier
            },
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(notification.title, style = MaterialTheme.typography.titleMedium)
            Text(notification.body, style = MaterialTheme.typography.bodyMedium)
            Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
