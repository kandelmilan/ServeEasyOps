package com.serveeasy.ops.features.dashboard.domain

import com.serveeasy.ops.core.common.AppResult
import com.serveeasy.ops.features.bookings.domain.BookingFilter
import com.serveeasy.ops.features.bookings.domain.BookingRepository
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

data class TodayBookingCounts(
    val total: Int,
    val byStatus: Map<BookingStatus, Int>,
    val fromCache: Boolean,
    val lastSyncedAt: Instant?,
)

class GetTodayBookingCounts
    @Inject
    constructor(
        private val repository: BookingRepository,
    ) {
        suspend operator fun invoke(): AppResult<TodayBookingCounts> {
            val today = LocalDate.now().toString()
            val totals = mutableMapOf<BookingStatus, Int>()
            var fromCache = false
            var lastSyncedAt: Instant? = null
            for (status in BookingStatus.entries) {
                when (val result = repository.list(BookingFilter(status = status, from = today, to = today))) {
                    is AppResult.Success -> {
                        totals[status] = result.value.total
                        fromCache = fromCache || result.value.fromCache
                        val fetched = result.value.lastSyncedAt
                        if (fetched != null && (lastSyncedAt == null || fetched > lastSyncedAt)) lastSyncedAt = fetched
                    }
                    is AppResult.Failure -> return result
                }
            }
            return AppResult.Success(TodayBookingCounts(totals.values.sum(), totals, fromCache, lastSyncedAt))
        }
    }
