package com.serveeasy.ops.features.location.presentation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import com.serveeasy.ops.BuildConfig
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import com.serveeasy.ops.features.location.data.LocationSharingService

@Composable
fun MapScreen(
    bookingId: String?,
    isStaff: Boolean,
    state: MapUiState,
    onRefresh: () -> Unit,
    onBookingClick: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val locationManager = remember(context) { context.getSystemService(LocationManager::class.java) }
    val activeBookingId by LocationSharingService.activeBookingId.collectAsStateWithLifecycle()
    var currentLocation by remember { mutableStateOf<Location?>(null) }
    var locationMessage by remember { mutableStateOf<String?>(null) }
    var mapLoaded by remember { mutableStateOf(false) }
    var permissionAsked by rememberSaveable { mutableStateOf(false) }
    var hasPermission by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED,
        )
    }
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    hasPermission =
                        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { result ->
            permissionAsked = true
            hasPermission = result.values.any { it }
        }
    val camera =
        rememberCameraPositionState {
            position = CameraPosition.fromLatLngZoom(LatLng(27.7172, 85.3240), 12f)
        }
    DisposableEffect(hasPermission) {
        if (!hasPermission) {
            onDispose { }
        } else {
            val hasFineLocation = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val provider =
                when {
                    hasFineLocation && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                    else -> null
                }
            val cancellation = CancellationSignal()
            val listener =
                object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        currentLocation = location
                    }

                    @Suppress("OVERRIDE_DEPRECATION")
                    override fun onStatusChanged(
                        provider: String?,
                        status: Int,
                        extras: Bundle?,
                    ) = Unit

                    override fun onProviderEnabled(provider: String) = Unit

                    override fun onProviderDisabled(provider: String) = Unit
                }
            if (provider == null) {
                locationMessage = "Turn on your phone's Location setting to see your position."
            } else {
                try {
                    if (Build.VERSION.SDK_INT >= 30) {
                        locationManager.getCurrentLocation(provider, cancellation, context.mainExecutor) { location ->
                            if (location == null) {
                                locationMessage = "Could not find your position. Try the location button on the map."
                            } else {
                                currentLocation = location
                            }
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        locationManager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                    }
                } catch (_: SecurityException) {
                    locationMessage = "Allow location access to show your position."
                }
            }
            onDispose {
                cancellation.cancel()
                locationManager.removeUpdates(listener)
            }
        }
    }
    LaunchedEffect(currentLocation, bookingId, mapLoaded) {
        if (bookingId != null || !mapLoaded) return@LaunchedEffect
        currentLocation?.let { location ->
            locationMessage = null
            camera.animate(CameraUpdateFactory.newLatLngZoom(LatLng(location.latitude, location.longitude), 16f))
        }
    }
    LaunchedEffect(bookingId, state.bookings, mapLoaded) {
        if (!mapLoaded) return@LaunchedEffect
        val booking = state.bookings.firstOrNull { it.id == bookingId }
        if (booking?.latitude != null && booking.longitude != null) {
            camera.animate(CameraUpdateFactory.newLatLngZoom(LatLng(booking.latitude, booking.longitude), 15f))
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Map", style = MaterialTheme.typography.headlineMedium)
        if (BuildConfig.HAS_MAPS_KEY) {
            GoogleMap(
                modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)),
                cameraPositionState = camera,
                onMapLoaded = { mapLoaded = true },
                properties = MapProperties(isMyLocationEnabled = hasPermission),
                uiSettings = MapUiSettings(myLocationButtonEnabled = hasPermission),
            ) {
                state.bookings.forEach { booking ->
                    val latitude = booking.latitude ?: return@forEach
                    val longitude = booking.longitude ?: return@forEach
                    val hue =
                        when (booking.status) {
                            BookingStatus.PENDING -> BitmapDescriptorFactory.HUE_ORANGE
                            BookingStatus.CONFIRMED -> BitmapDescriptorFactory.HUE_AZURE
                            BookingStatus.IN_PROGRESS -> BitmapDescriptorFactory.HUE_GREEN
                            BookingStatus.COMPLETED -> BitmapDescriptorFactory.HUE_VIOLET
                            BookingStatus.CANCELLED -> BitmapDescriptorFactory.HUE_RED
                        }
                    Marker(
                        state = MarkerState(position = LatLng(latitude, longitude)),
                        title = booking.customerName,
                        snippet = "${booking.serviceName} · ${booking.status.label}",
                        icon = BitmapDescriptorFactory.defaultMarker(hue),
                        onClick = {
                            onBookingClick(booking.id)
                            true
                        },
                    )
                }
            }
        } else {
            Text("Add a Google Maps API key to display the map.", modifier = Modifier.weight(1f))
        }
        if (state.loading) CircularProgressIndicator()
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = onRefresh) { Text("Retry") }
        }
        if (!state.loading && state.error == null && state.bookings.isEmpty()) {
            Text("No bookings with locations today.", style = MaterialTheme.typography.bodySmall)
        }
        if (state.showingSavedFallback && state.bookings.isNotEmpty()) {
            Text(
                "No bookings were dated today; showing saved booking locations.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.bookings.isNotEmpty()) {
            Text("${state.bookings.size} booking locations · Orange pending · Blue confirmed · Green in progress", style = MaterialTheme.typography.bodySmall)
        }
        locationMessage?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (hasPermission) {
            Text(
                "The blue dot is your phone's estimated position. Tap the target button to center it again.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!hasPermission) {
            Text("Allow location access to show your position and share updates for a booking.")
            OutlinedButton(onClick = {
                permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }) { Text("Allow location") }
            if (permissionAsked) {
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                }) { Text("Open app settings") }
            }
        }
        if (activeBookingId != null) {
            Text("Sharing location for $activeBookingId")
            Text(
                "Your phone sends its position about every 60 seconds until you stop sharing or the booking ends.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = {
                context.startService(
                    Intent(context, LocationSharingService::class.java).apply {
                        action = LocationSharingService.ACTION_STOP
                    },
                )
            }) { Text("Stop sharing") }
        } else if (isStaff &&
            bookingId != null &&
            hasPermission &&
            state.bookings.any { it.id == bookingId && it.status == BookingStatus.IN_PROGRESS }
        ) {
            Text(
                "Start sharing to send your phone's position for booking $bookingId.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = {
                context.startForegroundService(
                    Intent(context, LocationSharingService::class.java).apply {
                        putExtra(LocationSharingService.EXTRA_BOOKING_ID, bookingId)
                    },
                )
            }) { Text("Start location sharing") }
        } else if (bookingId == null) {
            Text("Open an in-progress booking to share your location.")
        } else if (isStaff && state.bookings.any { it.id == bookingId }) {
            Text("Location sharing is available while this booking is in progress.")
        } else if (!isStaff) {
            Text("Location sharing is available to staff accounts.")
        }
    }
}
