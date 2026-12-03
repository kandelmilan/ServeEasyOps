package com.serveeasy.ops.features.dashboard.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.serveeasy.ops.core.common.AppResult
import com.serveeasy.ops.features.bookings.domain.BookingRepository
import com.serveeasy.ops.features.bookings.presentation.message
import com.serveeasy.ops.features.dashboard.domain.GetTodayBookingCounts
import com.serveeasy.ops.features.dashboard.domain.TodayBookingCounts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

data class DashboardUiState(
    val counts: TodayBookingCounts? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val fromCache: Boolean = false,
    val lastSyncedAt: Instant? = null,
)

@HiltViewModel
class DashboardViewModel
    @Inject
    constructor(
        private val getCounts: GetTodayBookingCounts,
        private val repository: BookingRepository,
    ) : ViewModel() {
        private val _state = MutableStateFlow(DashboardUiState())
        val state = _state.asStateFlow()

        init {
            viewModelScope.launch { repository.changes.collect { if (_state.value.counts != null) refresh() } }
        }

        fun refresh() {
            viewModelScope.launch {
                _state.value = _state.value.copy(loading = true, error = null)
                when (val result = getCounts()) {
                    is AppResult.Success ->
                        _state.value =
                            _state.value.copy(
                                counts = result.value,
                                loading = false,
                                fromCache = result.value.fromCache,
                                lastSyncedAt = result.value.lastSyncedAt,
                            )
                    is AppResult.Failure -> _state.value = _state.value.copy(loading = false, error = result.cause.message())
                }
            }
        }
    }
