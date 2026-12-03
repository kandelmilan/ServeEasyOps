package com.serveeasy.ops.features.bookings.domain

import java.time.Instant

enum class BookingStatus {
    PENDING,
    CONFIRMED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
    ;

    fun nextStatuses(): List<BookingStatus> =
        when (this) {
            PENDING -> listOf(CONFIRMED, CANCELLED)
            CONFIRMED -> listOf(IN_PROGRESS, CANCELLED)
            IN_PROGRESS -> listOf(COMPLETED)
            COMPLETED, CANCELLED -> emptyList()
        }

    val label: String get() =
        name
            .replace('_', ' ')
            .lowercase()
            .replaceFirstChar { it.uppercase() }
}

data class StatusChange(
    val status: BookingStatus,
    val changedAt: String,
)

data class Booking(
    val id: String,
    val customerName: String,
    val serviceName: String,
    val address: String,
    val date: String,
    val slot: String,
    val notes: String,
    val status: BookingStatus,
    val version: Int,
    val statusHistory: List<StatusChange>,
    val pendingSync: Boolean = false,
    val syncIssue: String? = null,
    val lastSyncedAt: Instant? = null,
    val fromCache: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

data class BookingFilter(
    val query: String = "",
    val status: BookingStatus? = null,
    val from: String? = null,
    val to: String? = null,
)

data class BookingPage(
    val items: List<Booking>,
    val page: Int,
    val total: Int,
    val totalPages: Int,
    val fromCache: Boolean = false,
    val lastSyncedAt: Instant? = null,
)
