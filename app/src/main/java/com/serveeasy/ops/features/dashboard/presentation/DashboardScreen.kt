package com.serveeasy.ops.features.dashboard.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.serveeasy.ops.BuildConfig
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import com.serveeasy.ops.features.bookings.presentation.SyncLabel
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onRefresh: () -> Unit,
    onOpenBookings: () -> Unit,
) {
    PullToRefreshBox(isRefreshing = state.loading, onRefresh = onRefresh) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Overview", style = MaterialTheme.typography.headlineMedium)
                    Text("Today · ${LocalDate.now()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SyncLabel(state.lastSyncedAt)
                    if (state.fromCache) Text("Showing counts from saved bookings", color = MaterialTheme.colorScheme.primary)
                    if (state.loading && state.counts == null) CircularProgressIndicator()
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (state.error != null) OutlinedButton(onClick = onRefresh) { Text("Retry") }
                    OutlinedButton(onClick = onOpenBookings) { Text("View bookings") }
                    if (BuildConfig.DEBUG) {
                        OutlinedButton(onClick = { throw RuntimeException("ServeEasy Crashlytics test crash") }) {
                            Text("Test crash reporting")
                        }
                    }
                }
            }
            state.counts?.let { counts ->
                item { CountCard("Total bookings", counts.total, featured = true) }
                BookingStatus.entries.chunked(2).forEach { statuses ->
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            statuses.forEach { status ->
                                CountCard(status.label, counts.byStatus[status] ?: 0, Modifier.weight(1f))
                            }
                            if (statuses.size == 1) {
                                androidx.compose.foundation.layout
                                    .Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountCard(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
    featured: Boolean = false,
) {
    val colors =
        if (featured) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        }
    Card(modifier.fillMaxWidth(), colors = colors) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(
                count.toString(),
                style = if (featured) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
