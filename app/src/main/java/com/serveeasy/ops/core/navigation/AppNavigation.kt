package com.serveeasy.ops.core.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.HomeRepairService
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.serveeasy.ops.features.auth.domain.Role
import com.serveeasy.ops.features.bookings.presentation.BookingDetailScreen
import com.serveeasy.ops.features.bookings.presentation.BookingDetailViewModel
import com.serveeasy.ops.features.bookings.presentation.BookingsScreen
import com.serveeasy.ops.features.bookings.presentation.BookingsViewModel
import com.serveeasy.ops.features.dashboard.presentation.DashboardScreen
import com.serveeasy.ops.features.dashboard.presentation.DashboardViewModel
import com.serveeasy.ops.features.location.presentation.MapScreen
import com.serveeasy.ops.features.location.presentation.MapViewModel
import com.serveeasy.ops.features.notifications.presentation.NotificationViewModel
import com.serveeasy.ops.features.notifications.presentation.NotificationsScreen

private enum class Destination(
    val label: String,
) {
    Dashboard("Dashboard"),
    Bookings("Bookings"),
    Map("Map"),
    Services("Services"),
}

@Composable
fun AppNavigation(
    onSignOut: () -> Unit,
    role: Role,
    bookingToOpen: String?,
    onBookingOpened: () -> Unit,
    openServices: () -> Unit,
    dashboard: DashboardViewModel,
    bookings: BookingsViewModel,
    detail: BookingDetailViewModel,
    notifications: NotificationViewModel,
    map: MapViewModel,
) {
    val controller = rememberNavController()
    LaunchedEffect(bookingToOpen) {
        if (!bookingToOpen.isNullOrBlank()) {
            controller.navigate("booking/$bookingToOpen")
            onBookingOpened()
        }
    }
    val current =
        controller
            .currentBackStackEntryAsState()
            .value
            ?.destination
            ?.route
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("ServeEasy Ops", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Row {
                IconButton(onClick = { controller.navigate("notifications") { launchSingleTop = true } }) {
                    Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                }
                TextButton(onClick = onSignOut) { Text("Sign out") }
            }
        }
        }, bottomBar = {
        NavigationBar(
            containerColor = Color.White,
            tonalElevation = 0.dp,
        ) {
            Destination.entries.forEach { destination ->
                NavigationBarItem(
                    selected =
                        current == destination.name ||
                            (destination == Destination.Bookings && current?.startsWith("booking/") == true) ||
                            (destination == Destination.Map && current?.startsWith("map/") == true),
                    onClick = {
                        if (destination == Destination.Services) {
                            openServices()
                        } else {
                            controller.navigate(destination.name) {
                                popUpTo(Destination.Dashboard.name) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    icon = {
                        Icon(
                            when (destination) {
                                Destination.Dashboard -> Icons.Outlined.Dashboard
                                Destination.Bookings -> Icons.AutoMirrored.Outlined.EventNote
                                Destination.Map -> Icons.Outlined.Map
                                Destination.Services -> Icons.Outlined.HomeRepairService
                            },
                            contentDescription = destination.label,
                        )
                    },
                    label = { Text(destination.label) },
                )
            }
        }
        },
    ) { padding ->
        NavHost(controller, startDestination = Destination.Dashboard.name, modifier = Modifier.fillMaxSize().padding(padding)) {
            composable(Destination.Dashboard.name) {
                val state = dashboard.state.collectAsStateWithLifecycle().value
                LaunchedEffect(Unit) { dashboard.refresh() }
                DashboardScreen(state, dashboard::refresh) { controller.navigate(Destination.Bookings.name) }
            }
            composable(Destination.Bookings.name) {
                val state = bookings.state.collectAsStateWithLifecycle().value
                LaunchedEffect(Unit) { bookings.load() }
                BookingsScreen(state, bookings) { id -> controller.navigate("booking/$id") }
            }
            composable("booking/{id}") { entry ->
                val id = entry.arguments?.getString("id") ?: return@composable
                val state = detail.state.collectAsStateWithLifecycle().value
                LaunchedEffect(id) { detail.load(id) }
                BookingDetailScreen(id, state, detail, isStaff = role == Role.STAFF, onBack = {
                    controller.popBackStack()
                    bookings.load()
                }, onOpenMap = { controller.navigate("map/$id") })
            }
            composable(Destination.Map.name) {
                val state = map.state.collectAsStateWithLifecycle().value
                LaunchedEffect(Unit) { map.refresh() }
                MapScreen(null, role == Role.STAFF, state, map::refresh) { id -> controller.navigate("booking/$id") }
            }
            composable("notifications") {
                val saved = notifications.notifications.collectAsStateWithLifecycle().value
                NotificationsScreen(saved) { id -> controller.navigate("booking/$id") }
            }
            composable("map/{id}") { entry ->
                val state = map.state.collectAsStateWithLifecycle().value
                val selectedId = entry.arguments?.getString("id")
                LaunchedEffect(selectedId) { map.refresh(selectedId) }
                MapScreen(selectedId, role == Role.STAFF, state, { map.refresh(selectedId) }) { id -> controller.navigate("booking/$id") }
            }
        }
    }
}
