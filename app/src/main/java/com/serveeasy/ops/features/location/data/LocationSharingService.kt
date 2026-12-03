package com.serveeasy.ops.features.location.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import com.serveeasy.ops.MainActivity
import com.serveeasy.ops.features.auth.domain.Role
import com.serveeasy.ops.features.auth.domain.SessionManager
import com.serveeasy.ops.features.auth.domain.SessionState
import com.serveeasy.ops.features.bookings.data.BookingApi
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class LocationSharingService :
    Service(),
    LocationListener {
    @Inject lateinit var repository: LocationRepository

    @Inject lateinit var bookingApi: BookingApi

    @Inject lateinit var session: SessionManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var locationManager: LocationManager

    @Volatile private var bookingId: String? = null

    @Volatile private var latestLocation: Location? = null
    private var postingJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(LocationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, "Location sharing", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val id = intent?.getStringExtra(EXTRA_BOOKING_ID)
        val user = (session.state.value as? SessionState.SignedIn)?.user
        if (id.isNullOrBlank() || user?.role != Role.STAFF || !hasLocationPermission()) {
            stopSelf()
            return START_NOT_STICKY
        }
        bookingId = id
        activeBookingId.value = id
        val notification = notification(id)
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        try {
            locationManager.removeUpdates(this)
            val providers =
                listOfNotNull(
                    LocationManager.NETWORK_PROVIDER.takeIf { locationManager.isProviderEnabled(it) },
                    LocationManager.GPS_PROVIDER.takeIf {
                        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
                            locationManager.isProviderEnabled(it)
                    },
                )
            if (providers.isEmpty()) {
                stopSelf()
                return START_NOT_STICKY
            }
            providers.forEach { provider ->
                locationManager.requestLocationUpdates(provider, UPDATE_INTERVAL_MS, 0f, this)
                locationManager.getLastKnownLocation(provider)?.let(::onLocationChanged)
            }
            postingJob?.cancel()
            postingJob = scope.launch { postLocations() }
        } catch (_: SecurityException) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onLocationChanged(location: Location) {
        if (location.time >= (latestLocation?.time ?: 0L)) latestLocation = location
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onStatusChanged(
        provider: String?,
        status: Int,
        extras: Bundle?,
    ) = Unit

    override fun onProviderEnabled(provider: String) = Unit

    override fun onProviderDisabled(provider: String) = Unit

    private suspend fun postLocations() {
        while (scope.isActive) {
            val id = bookingId ?: return
            val location = latestLocation
            if ((session.state.value as? SessionState.SignedIn)?.user?.role != Role.STAFF) {
                stopSelf()
                return
            }
            val currentStatus = runCatching { BookingStatus.valueOf(bookingApi.get(id).status) }.getOrNull()
            if (currentStatus == BookingStatus.COMPLETED || currentStatus == BookingStatus.CANCELLED) {
                stopSelf()
                return
            }
            if (location == null || System.currentTimeMillis() - location.time >= MAX_FIX_AGE_MS) {
                delay(10_000L)
                continue
            }
            runCatching { repository.send(id, location.latitude, location.longitude) }
            delay(UPDATE_INTERVAL_MS)
        }
    }

    override fun onDestroy() {
        activeBookingId.value = null
        runCatching { locationManager.removeUpdates(this) }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun hasLocationPermission(): Boolean =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun notification(id: String): Notification {
        val openApp =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        return Notification
            .Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Sharing location")
            .setContentText("Booking $id")
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
    }

    companion object {
        val activeBookingId = MutableStateFlow<String?>(null)
        const val ACTION_STOP = "com.serveeasy.ops.STOP_LOCATION"
        const val EXTRA_BOOKING_ID = "bookingId"
        private const val CHANNEL_ID = "location_sharing"
        private const val NOTIFICATION_ID = 101
        private const val UPDATE_INTERVAL_MS = 60_000L
        private const val MAX_FIX_AGE_MS = 120_000L
    }
}
