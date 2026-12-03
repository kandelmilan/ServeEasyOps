package com.serveeasy.ops.features.notifications.domain

data class SavedNotification(
    val id: String,
    val title: String,
    val body: String,
    val bookingId: String?,
    val receivedAt: Long,
)
