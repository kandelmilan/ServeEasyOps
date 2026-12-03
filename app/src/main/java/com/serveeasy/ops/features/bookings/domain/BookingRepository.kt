package com.serveeasy.ops.features.bookings.domain

import com.serveeasy.ops.core.common.AppResult
import kotlinx.coroutines.flow.Flow

interface BookingRepository {
    val changes: Flow<Unit>

    suspend fun list(
        filter: BookingFilter,
        page: Int = 1,
    ): AppResult<BookingPage>

    suspend fun get(id: String): AppResult<Booking>

    suspend fun changeStatus(
        booking: Booking,
        status: BookingStatus,
    ): AppResult<Booking>
}
