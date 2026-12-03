package com.serveeasy.ops.features.bookings.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.serveeasy.ops.features.bookings.domain.Booking
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val syncFormat = DateTimeFormatter.ofPattern("MMM d, h:mm a")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookingsScreen(
    state: BookingsUiState,
    viewModel: BookingsViewModel,
    onBookingClick: (String) -> Unit,
) {
    PullToRefreshBox(isRefreshing = state.loading, onRefresh = { viewModel.load() }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Bookings", style = MaterialTheme.typography.headlineMedium)
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        label = { Text("Search customer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        listOf(null, *BookingStatus.entries.toTypedArray()).forEach { status ->
                            FilterChip(
                                selected = state.status == status,
                                onClick = { viewModel.setStatus(status) },
                                label = { Text(status?.label ?: "All") },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = state.from,
                        onValueChange = viewModel::setFrom,
                        label = { Text("From (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.to,
                        onValueChange = viewModel::setTo,
                        label = { Text("To (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.filterError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(onClick = viewModel::applyFilters) { Text("Apply filters") }
                    SyncLabel(state.lastSyncedAt)
                    if (state.fromCache) {
                        Text(
                            "Showing saved bookings. Changes will sync when online.",
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (state.loading && state.bookings.isEmpty()) CircularProgressIndicator()
                    if (!state.loading && state.error == null && state.bookings.isEmpty()) Text("No bookings match these filters.")
                    if (state.error != null) OutlinedButton(onClick = { viewModel.load() }) { Text("Retry") }
                    if (state.bookings.isNotEmpty()) Text("${state.total} bookings", style = MaterialTheme.typography.titleMedium)
                }
            }
            items(state.bookings, key = { it.id }) { booking ->
                BookingCard(booking, onClick = { onBookingClick(booking.id) })
            }
            if (state.totalPages > 1) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OutlinedButton(
                            onClick = { viewModel.load(state.page - 1) },
                            enabled = state.page > 1 && !state.loading,
                        ) { Text("Previous") }
                        Text("${state.page} / ${state.totalPages}", modifier = Modifier.padding(top = 12.dp))
                        OutlinedButton(
                            onClick = { viewModel.load(state.page + 1) },
                            enabled =
                                state.page < state.totalPages && !state.loading,
                        ) { Text("Next") }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingCard(
    booking: Booking,
    onClick: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(booking.customerName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                    Text(
                        booking.status.label,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Text(booking.serviceName, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${booking.date} · ${booking.slot}", style = MaterialTheme.typography.bodySmall)
            if (booking.pendingSync) Text("Pending sync", color = MaterialTheme.colorScheme.secondary)
            booking.syncIssue?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
internal fun SyncLabel(time: Instant?) {
    Text(
        if (time == null) "Not synced yet" else "Last synced ${syncFormat.format(time.atZone(ZoneId.systemDefault()))}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
