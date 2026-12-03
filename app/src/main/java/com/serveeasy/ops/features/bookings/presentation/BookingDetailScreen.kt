package com.serveeasy.ops.features.bookings.presentation

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.serveeasy.ops.features.bookings.domain.BookingStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingDetailScreen(
    id: String,
    state: BookingDetailUiState,
    viewModel: BookingDetailViewModel,
    isStaff: Boolean,
    onBack: () -> Unit,
    onOpenMap: () -> Unit,
) {
    val context = LocalContext.current
    var permissionAsked by rememberSaveable { mutableStateOf(false) }
    var permissionError by rememberSaveable { mutableStateOf(false) }
    val locationPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            permissionAsked = true
            permissionError = result.values.none { it }
            if (!permissionError) viewModel.changeStatus(BookingStatus.IN_PROGRESS)
        }
    val hasLocationPermission =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val permanentlyDenied =
        permissionAsked &&
            permissionError &&
            (context as? Activity)?.let { activity ->
                !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) &&
                    !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)
            } == true
    PullToRefreshBox(isRefreshing = state.loading, onRefresh = { viewModel.load(id) }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onBack) { Text("Back") }
                    Text("Booking detail", style = MaterialTheme.typography.headlineMedium)
                    SyncLabel(state.lastSyncedAt)
                    if (state.booking?.fromCache == true) Text("Showing saved booking data", color = MaterialTheme.colorScheme.primary)
                    if (state.loading && state.booking == null) CircularProgressIndicator()
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                    if (permissionError) {
                        Text(
                            "Allow location to share your position while this booking is in progress.",
                            color = MaterialTheme.colorScheme.error,
                        )
                        if (permanentlyDenied) {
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
                    if (state.error != null) OutlinedButton(onClick = { viewModel.load(id) }) { Text("Retry") }
                }
            }
            state.booking?.let { booking ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            DetailLine("Customer", booking.customerName)
                            DetailLine("Service", booking.serviceName)
                            DetailLine("Address", booking.address)
                            OutlinedButton(onClick = onOpenMap) { Text("Open map and location") }
                            DetailLine("Slot", "${booking.date} · ${booking.slot}")
                            DetailLine("Notes", booking.notes.ifBlank { "None" })
                            DetailLine("Status", booking.status.label)
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (booking.pendingSync) {
                                Text(
                                    "Pending sync. Further changes are available after syncing.",
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            booking.syncIssue?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            Text("Change status", style = MaterialTheme.typography.titleMedium)
                            if (!booking.pendingSync) {
                                booking.status.nextStatuses().forEach { next ->
                                    Button(
                                        onClick = {
                                            if (isStaff && next == BookingStatus.IN_PROGRESS && !hasLocationPermission) {
                                                locationPermission.launch(
                                                    arrayOf(
                                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                                    ),
                                                )
                                            } else {
                                                viewModel.changeStatus(next)
                                            }
                                        },
                                        enabled = !state.saving,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("Mark ${next.label}") }
                                }
                            }
                            if (state.saving) CircularProgressIndicator()
                            Text("Status history", style = MaterialTheme.typography.titleMedium)
                            if (booking.statusHistory.isEmpty()) Text("No previous status changes")
                        }
                    }
                }
                items(booking.statusHistory) { change ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(change.status.label)
                        Text(change.changedAt.take(16).replace('T', ' '))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(
    label: String,
    value: String,
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}
