package com.serveeasy.ops.features.location.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.serveeasy.ops.core.common.AppResult
import com.serveeasy.ops.features.bookings.domain.Booking
import com.serveeasy.ops.features.bookings.domain.BookingFilter
import com.serveeasy.ops.features.bookings.domain.BookingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class MapUiState(
    val bookings: List<Booking> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val showingSavedFallback: Boolean = false,
)

@HiltViewModel
class MapViewModel
    @Inject
    constructor(
        private val repository: BookingRepository,
    ) : ViewModel() {
        private val _state = MutableStateFlow(MapUiState())
        val state = _state.asStateFlow()
        private var loadJob: Job? = null
        private var selectedBookingId: String? = null

        init {
            viewModelScope.launch { repository.changes.collect { refresh(selectedBookingId) } }
        }

        fun refresh(selectedBookingId: String? = null) {
            this.selectedBookingId = selectedBookingId
            loadJob?.cancel()
            loadJob =
                viewModelScope.launch {
                    _state.value = _state.value.copy(loading = true, error = null)
                    val today = LocalDate.now().toString()
                    suspend fun loadPages(filter: BookingFilter): List<Booking>? {
                        val loaded = mutableListOf<Booking>()
                        var page = 1
                        while (true) {
                            when (val result = repository.list(filter, page)) {
                                is AppResult.Success -> {
                                    loaded += result.value.items
                                    if (page >= result.value.totalPages) return loaded
                                    page++
                                }
                                is AppResult.Failure -> return null
                            }
                        }
                    }
                    val todayBookings = loadPages(BookingFilter(from = today, to = today))
                    if (todayBookings == null) {
                        _state.value = MapUiState(error = "Could not load booking locations.")
                        return@launch
                    }
                    val showingSavedFallback = todayBookings.isEmpty()
                    val bookings = if (showingSavedFallback) {
                        loadPages(BookingFilter()) ?: run {
                            _state.value = MapUiState(error = "Could not load booking locations.")
                            return@launch
                        }
                    } else {
                        todayBookings
                    }.toMutableList()
                    if (selectedBookingId != null && bookings.none { it.id == selectedBookingId }) {
                        val selected = repository.get(selectedBookingId)
                        if (selected is AppResult.Success) bookings += selected.value
                    }
                    _state.value = MapUiState(bookings, showingSavedFallback = showingSavedFallback)
                }
        }
    }
