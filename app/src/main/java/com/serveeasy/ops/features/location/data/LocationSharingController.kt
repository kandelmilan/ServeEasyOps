package com.serveeasy.ops.features.location.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.serveeasy.ops.features.auth.domain.Role
import com.serveeasy.ops.features.auth.domain.SessionManager
import com.serveeasy.ops.features.auth.domain.SessionState
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocationSharingController
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val session: SessionManager,
    ) {
        fun onLocalStatusChanged(
            bookingId: String,
            status: BookingStatus,
        ) {
            if (status == BookingStatus.COMPLETED || status == BookingStatus.CANCELLED) {
                stopIfFinished(bookingId, status)
                return
            }
            if (status != BookingStatus.IN_PROGRESS || LocationSharingService.activeBookingId.value == bookingId) return
            if ((session.state.value as? SessionState.SignedIn)?.user?.role != Role.STAFF) return
            if (!hasPermission()) return
            context.startForegroundService(
                Intent(context, LocationSharingService::class.java).apply {
                    putExtra(LocationSharingService.EXTRA_BOOKING_ID, bookingId)
                },
            )
        }

        fun stopIfFinished(
            bookingId: String,
            status: BookingStatus,
        ) {
            if (status !in listOf(BookingStatus.COMPLETED, BookingStatus.CANCELLED)) return
            if (LocationSharingService.activeBookingId.value != bookingId) return
            context.stopService(Intent(context, LocationSharingService::class.java))
        }

        private fun hasPermission(): Boolean =
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
