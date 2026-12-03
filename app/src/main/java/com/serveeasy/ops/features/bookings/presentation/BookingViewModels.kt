package com.serveeasy.ops.features.bookings.presentation

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.serveeasy.ops.core.common.AppError
import com.serveeasy.ops.core.common.AppResult
import com.serveeasy.ops.features.bookings.domain.Booking
import com.serveeasy.ops.features.bookings.domain.BookingFilter
import com.serveeasy.ops.features.bookings.domain.BookingRepository
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import com.serveeasy.ops.features.bookings.domain.ChangeBookingStatus
import com.serveeasy.ops.features.location.data.LocationSharingController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

data class BookingsUiState(
    val bookings: List<Booking> = emptyList(),
    val query: String = "",
    val status: BookingStatus? = null,
    val from: String = "",
    val to: String = "",
    val page: Int = 1,
    val totalPages: Int = 0,
    val total: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
    val fromCache: Boolean = false,
    val filterError: String? = null,
    val lastSyncedAt: Instant? = null,
)

@HiltViewModel
class BookingsViewModel
    @Inject
    constructor(
        private val repository: BookingRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val _state =
            MutableStateFlow(
                BookingsUiState(
                    query = savedState["query"] ?: "",
                    status = (savedState.get<String>("status"))?.let { runCatching { BookingStatus.valueOf(it) }.getOrNull() },
                    from = savedState["from"] ?: "",
                    to = savedState["to"] ?: "",
                    page = savedState["page"] ?: 1,
                ),
            )
        val state = _state.asStateFlow()
        private var activeFilter =
            BookingFilter(
                _state.value.query,
                _state.value.status,
                _state.value.from.ifBlank { null },
                _state.value.to.ifBlank { null },
            )
        private var loadJob: Job? = null

        init {
            viewModelScope.launch { repository.changes.collect { if (_state.value.lastSyncedAt != null) load() } }
        }

        fun setQuery(value: String) {
            savedState["query"] = value
            _state.value = _state.value.copy(query = value)
        }

        fun setStatus(value: BookingStatus?) {
            savedState["status"] = value?.name
            _state.value = _state.value.copy(status = value)
        }

        fun setFrom(value: String) {
            savedState["from"] = value
            _state.value = _state.value.copy(from = value)
        }

        fun setTo(value: String) {
            savedState["to"] = value
            _state.value = _state.value.copy(to = value)
        }

        fun applyFilters() {
            val form = _state.value
            val from = form.from.trim().takeIf { it.isNotEmpty() }
            val to = form.to.trim().takeIf { it.isNotEmpty() }
            val start =
                try {
                    from?.let(LocalDate::parse)
                } catch (_: Exception) {
                    null
                }
            val end =
                try {
                    to?.let(LocalDate::parse)
                } catch (_: Exception) {
                    null
                }
            if ((from != null && start == null) || (to != null && end == null) || (start != null && end != null && start > end)) {
                _state.value = form.copy(filterError = "Enter valid dates (YYYY-MM-DD), with From before To.")
                return
            }
            activeFilter = BookingFilter(form.query.trim(), form.status, from, to)
            load(1)
        }

        fun load(page: Int = state.value.page) {
            savedState["page"] = page
            loadJob?.cancel()
            loadJob =
                viewModelScope.launch {
                    _state.value = _state.value.copy(loading = true, error = null, filterError = null)
                    when (val result = repository.list(activeFilter, page)) {
                        is AppResult.Success ->
                            _state.value =
                                _state.value.copy(
                                    bookings = result.value.items,
                                    page = result.value.page,
                                    totalPages = result.value.totalPages,
                                    total = result.value.total,
                                    loading = false,
                                    fromCache = result.value.fromCache,
                                    lastSyncedAt = result.value.lastSyncedAt,
                                )
                        is AppResult.Failure -> _state.value = _state.value.copy(loading = false, error = result.cause.message())
                    }
                }
        }
    }

data class BookingDetailUiState(
    val booking: Booking? = null,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val lastSyncedAt: Instant? = null,
)

@HiltViewModel
class BookingDetailViewModel
    @Inject
    constructor(
        private val repository: BookingRepository,
        private val changeStatus: ChangeBookingStatus,
        private val locationSharing: LocationSharingController,
        @ApplicationContext private val context: Context,
    ) : ViewModel() {
        private val _state = MutableStateFlow(BookingDetailUiState())
        val state = _state.asStateFlow()

        init {
            viewModelScope.launch {
                repository.changes.collect {
                    _state.value.booking
                        ?.id
                        ?.let(::load)
                }
            }
        }

        fun load(id: String) {
            viewModelScope.launch {
                _state.value =
                    _state.value.copy(
                        booking = _state.value.booking?.takeIf { it.id == id },
                        loading = true,
                        error = null,
                        message = null,
                    )
                when (val result = repository.get(id)) {
                    is AppResult.Success -> {
                        locationSharing.stopIfFinished(result.value.id, result.value.status)
                        _state.value =
                            _state.value.copy(
                                booking = result.value,
                                loading = false,
                                lastSyncedAt = result.value.lastSyncedAt,
                            )
                    }
                    is AppResult.Failure -> _state.value = _state.value.copy(loading = false, error = result.cause.message())
                }
            }
        }

        fun changeStatus(status: BookingStatus) {
            val booking = _state.value.booking ?: return
            if (_state.value.saving) return
            viewModelScope.launch {
                _state.value = _state.value.copy(saving = true, error = null, message = null)
                when (val result = changeStatus(booking, status)) {
                    is AppResult.Success -> {
                        locationSharing.onLocalStatusChanged(result.value.id, result.value.status)
                        if (FirebaseApp.getApps(context).isNotEmpty()) {
                            FirebaseAnalytics.getInstance(context).logEvent("booking_status_changed", null)
                        }
                        _state.value =
                            _state.value.copy(
                                booking = result.value,
                                saving = false,
                                lastSyncedAt = result.value.lastSyncedAt,
                                message =
                                    if (result.value.pendingSync) {
                                        "Saved on this device. Will sync when online."
                                    } else {
                                        "Status updated"
                                    },
                            )
                    }
                    is AppResult.Failure -> {
                        _state.value = _state.value.copy(saving = false, error = result.cause.message())
                        if (result.cause is AppError.Http && result.cause.code == 409) {
                            when (val latest = repository.get(booking.id)) {
                                is AppResult.Success ->
                                    _state.value =
                                        _state.value.copy(
                                            booking = latest.value,
                                            lastSyncedAt = latest.value.lastSyncedAt,
                                            error = "Booking changed on the server. Review it and try again.",
                                        )
                                is AppResult.Failure -> _state.value = _state.value.copy(error = latest.cause.message())
                            }
                        }
                    }
                }
            }
        }
    }

internal fun AppError.message(): String =
    when (this) {
        AppError.Unauthorized -> "Your session expired. Please sign in again."
        AppError.Offline -> "Offline. Check your connection and try again."
        AppError.InvalidTransition -> "This status change is not allowed."
        AppError.PendingSync -> "Wait for the previous status change to sync."
        is AppError.Http ->
            if (code ==
                409
            ) {
                "Booking changed on the server. Refresh and try again."
            } else {
                "Server error ($code). Please try again."
            }
        is AppError.Unexpected -> "Something went wrong. Please try again."
    }
