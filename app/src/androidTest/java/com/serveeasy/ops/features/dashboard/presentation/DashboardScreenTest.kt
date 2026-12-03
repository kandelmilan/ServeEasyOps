package com.serveeasy.ops.features.dashboard.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DashboardScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun errorOffersRetryAndBookingsNavigation() {
        var retried = false
        var openedBookings = false
        compose.setContent {
            DashboardScreen(
                DashboardUiState(error = "Could not load bookings"),
                onRefresh = { retried = true },
                onOpenBookings = { openedBookings = true },
            )
        }

        compose.onNodeWithText("Could not load bookings").assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("View bookings").performClick()
        assertTrue(retried)
        assertTrue(openedBookings)
    }
}
