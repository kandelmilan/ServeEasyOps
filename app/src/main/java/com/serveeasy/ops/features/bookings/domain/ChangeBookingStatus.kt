package com.serveeasy.ops.features.bookings.domain

import com.serveeasy.ops.core.common.AppError
import com.serveeasy.ops.core.common.AppResult
import javax.inject.Inject

class ChangeBookingStatus
    @Inject
    constructor(
        private val repository: BookingRepository,
    ) {
        suspend operator fun invoke(
            booking: Booking,
            status: BookingStatus,
        ): AppResult<Booking> {
            if (booking.pendingSync) return AppResult.Failure(AppError.PendingSync)
            if (status !in booking.status.nextStatuses()) {
                return AppResult.Failure(AppError.InvalidTransition)
            }
            return repository.changeStatus(booking, status)
        }
    }
