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
                    val bookings = mutableListOf<Booking>()
                    var page = 1
                    do {
                        when (val result = repository.list(BookingFilter(from = today, to = today), page)) {
                            is AppResult.Success -> {
                                bookings += result.value.items
                                if (page >= result.value.totalPages) break
                                page++
                            }
                            is AppResult.Failure -> {
                                _state.value = MapUiState(bookings, error = "Could not load booking locations.")
                                return@launch
                            }
                        }
                    } while (true)
                    if (selectedBookingId != null && bookings.none { it.id == selectedBookingId }) {
                        val selected = repository.get(selectedBookingId)
                        if (selected is AppResult.Success) bookings += selected.value
                    }
                    _state.value = MapUiState(bookings)
                }
        }
    }
