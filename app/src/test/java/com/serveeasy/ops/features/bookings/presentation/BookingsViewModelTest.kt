package com.serveeasy.ops.features.bookings.presentation

import androidx.lifecycle.SavedStateHandle
import com.serveeasy.ops.core.common.AppResult
import com.serveeasy.ops.features.bookings.domain.Booking
import com.serveeasy.ops.features.bookings.domain.BookingFilter
import com.serveeasy.ops.features.bookings.domain.BookingPage
import com.serveeasy.ops.features.bookings.domain.BookingRepository
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BookingsViewModelTest {
    @Test fun invalidDateRangeDoesNotLoadBookings() {
        val repository = FakeRepository()
        val viewModel = BookingsViewModel(repository, SavedStateHandle())
        viewModel.setFrom("2026-12-03")
        viewModel.setTo("2026-12-02")

        viewModel.applyFilters()

        assertNotNull(viewModel.state.value.filterError)
        assertEquals(0, repository.loadCalls)
    }

    @Test fun filterInputRestoresAfterViewModelRecreation() {
        val savedState = SavedStateHandle()
        val first = BookingsViewModel(FakeRepository(), savedState)
        first.setQuery("Asha")
        first.setStatus(BookingStatus.CONFIRMED)
        first.setFrom("2026-12-02")

        val restored = BookingsViewModel(FakeRepository(), savedState)

        assertEquals("Asha", restored.state.value.query)
        assertEquals(BookingStatus.CONFIRMED, restored.state.value.status)
        assertEquals("2026-12-02", restored.state.value.from)
    }

    private class FakeRepository : BookingRepository {
        var loadCalls = 0
        override val changes: Flow<Unit> = emptyFlow()

        override suspend fun list(
            filter: BookingFilter,
            page: Int,
        ): AppResult<BookingPage> {
            loadCalls++
            return AppResult.Success(BookingPage(emptyList(), page, 0, 0))
        }

        override suspend fun get(id: String): AppResult<Booking> = error("Not used")

        override suspend fun changeStatus(
            booking: Booking,
            status: BookingStatus,
        ): AppResult<Booking> = error("Not used")
    }
}
