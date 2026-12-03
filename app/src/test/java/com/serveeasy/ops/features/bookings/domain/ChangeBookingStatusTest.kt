package com.serveeasy.ops.features.bookings.domain

import com.serveeasy.ops.core.common.AppError
import com.serveeasy.ops.core.common.AppResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangeBookingStatusTest {
    private val repository = FakeRepository()
    private val changeStatus = ChangeBookingStatus(repository)

    @Test fun transitionRulesCoverEveryStatus() {
        assertEquals(listOf(BookingStatus.CONFIRMED, BookingStatus.CANCELLED), BookingStatus.PENDING.nextStatuses())
        assertEquals(listOf(BookingStatus.IN_PROGRESS, BookingStatus.CANCELLED), BookingStatus.CONFIRMED.nextStatuses())
        assertEquals(listOf(BookingStatus.COMPLETED), BookingStatus.IN_PROGRESS.nextStatuses())
        assertTrue(BookingStatus.COMPLETED.nextStatuses().isEmpty())
        assertTrue(BookingStatus.CANCELLED.nextStatuses().isEmpty())
    }

    @Test fun invalidTransitionNeverCallsRepository() =
        runBlocking {
            val result = changeStatus(booking(BookingStatus.COMPLETED), BookingStatus.PENDING)
            assertEquals(AppResult.Failure(AppError.InvalidTransition), result)
            assertFalse(repository.called)
        }

    @Test fun pendingChangeCannotBeReplacedBeforeItSyncs() =
        runBlocking {
            val pending = booking(BookingStatus.CONFIRMED).copy(pendingSync = true)
            val result = changeStatus(pending, BookingStatus.IN_PROGRESS)
            assertEquals(AppResult.Failure(AppError.PendingSync), result)
            assertFalse(repository.called)
        }

    @Test fun validTransitionSendsBookingAndVersionToRepository() =
        runBlocking {
            val original = booking(BookingStatus.CONFIRMED)
            val result = changeStatus(original, BookingStatus.IN_PROGRESS)
            assertTrue(result is AppResult.Success)
            assertEquals(original, repository.receivedBooking)
            assertEquals(BookingStatus.IN_PROGRESS, repository.receivedStatus)
        }

    private fun booking(status: BookingStatus) =
        Booking(
            "booking-1",
            "Asha",
            "Repair",
            "Kathmandu",
            "2026-12-02",
            "09:00-10:00",
            "",
            status,
            4,
            emptyList(),
        )

    private class FakeRepository : BookingRepository {
        override val changes: Flow<Unit> = emptyFlow()
        var called = false
        var receivedBooking: Booking? = null
        var receivedStatus: BookingStatus? = null

        override suspend fun list(
            filter: BookingFilter,
            page: Int,
        ): AppResult<BookingPage> = error("Unused")

        override suspend fun get(id: String): AppResult<Booking> = error("Unused")

        override suspend fun changeStatus(
            booking: Booking,
            status: BookingStatus,
        ): AppResult<Booking> {
            called = true
            receivedBooking = booking
            receivedStatus = status
            return AppResult.Success(booking.copy(status = status))
        }
    }
}
