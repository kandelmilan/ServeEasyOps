package com.serveeasy.ops

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.messaging.FirebaseMessaging
import com.serveeasy.ops.core.bridge.CatalogueBridge
import com.serveeasy.ops.core.navigation.AppNavigation
import com.serveeasy.ops.core.theme.AppBackground
import com.serveeasy.ops.core.theme.ServeEasyTheme
import com.serveeasy.ops.features.auth.domain.SessionState
import com.serveeasy.ops.features.auth.presentation.AuthViewModel
import com.serveeasy.ops.features.auth.presentation.LoginScreen
import com.serveeasy.ops.features.auth.presentation.RestoreScreen
import com.serveeasy.ops.features.bookings.presentation.BookingDetailViewModel
import com.serveeasy.ops.features.bookings.presentation.BookingsViewModel
import com.serveeasy.ops.features.dashboard.presentation.DashboardViewModel
import com.serveeasy.ops.features.location.data.LocationSharingService
import com.serveeasy.ops.features.location.presentation.MapViewModel
import com.serveeasy.ops.features.notifications.data.DeviceRegistrar
import com.serveeasy.ops.features.notifications.data.NotificationStore
import com.serveeasy.ops.features.notifications.presentation.NotificationViewModel
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.embedding.engine.FlutterEngineCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var deviceRegistrar: DeviceRegistrar

    @Inject lateinit var notificationStore: NotificationStore

    @Inject lateinit var catalogueBridge: Lazy<CatalogueBridge>
    private val bookingToOpen = mutableStateOf<String?>(null)
    private val authViewModel: AuthViewModel by viewModels()
    private val dashboardViewModel: DashboardViewModel by viewModels()
    private val bookingsViewModel: BookingsViewModel by viewModels()
    private val bookingDetailViewModel: BookingDetailViewModel by viewModels()
    private val notificationViewModel: NotificationViewModel by viewModels()
    private val mapViewModel: MapViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bookingToOpen.value = bookingIdFrom(intent)
        saveOpenedNotification(intent)
        setContent {
            ServeEasyTheme {
                AppBackground {
                    val session by authViewModel.session.state.collectAsStateWithLifecycle()
                    val login by authViewModel.login.collectAsStateWithLifecycle()
                    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
                    LaunchedEffect(session) {
                        if (session is SessionState.SignedOut) {
                            stopService(Intent(this@MainActivity, LocationSharingService::class.java))
                        }
                        if (session is SessionState.SignedIn && FirebaseApp.getApps(this@MainActivity).isNotEmpty()) {
                            FirebaseAnalytics.getInstance(this@MainActivity).logEvent("session_started", null)
                            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                                lifecycleScope.launch { runCatching { deviceRegistrar.register(token) } }
                            }
                            if (Build.VERSION.SDK_INT >= 33 &&
                                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                    when (val current = session) {
                        SessionState.Loading ->
                            Box(
                                Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) { CircularProgressIndicator() }
                        SessionState.SignedOut ->
                            LoginScreen(
                                login,
                                authViewModel::setEmail,
                                authViewModel::setPassword,
                                authViewModel::login,
                            )
                        is SessionState.RestoreError ->
                            RestoreScreen(
                                current.message,
                                authViewModel::restoreSession,
                                authViewModel::signOut,
                            )
                        is SessionState.SignedIn ->
                            AppNavigation(
                                onSignOut = {
                                    notificationViewModel.clear()
                                    authViewModel.signOut()
                                },
                                role = current.user.role,
                                bookingToOpen = bookingToOpen.value,
                                onBookingOpened = { bookingToOpen.value = null },
                                openServices = ::openCatalogue,
                                dashboard = dashboardViewModel,
                                bookings = bookingsViewModel,
                                detail = bookingDetailViewModel,
                                notifications = notificationViewModel,
                                map = mapViewModel,
                            )
                    }
                }
            }
        }
    }

    private fun openCatalogue() {
        if (FlutterEngineCache.getInstance().get("catalogue") == null) {
            val engine = FlutterEngine(this)
            catalogueBridge.get().attach(engine)
            engine.dartExecutor.executeDartEntrypoint(
                io.flutter.embedding.engine.dart.DartExecutor.DartEntrypoint
                    .createDefault(),
            )
            FlutterEngineCache.getInstance().put("catalogue", engine)
        }
        startActivity(FlutterActivity.withCachedEngine("catalogue").build(this))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        bookingToOpen.value = bookingIdFrom(intent)
        saveOpenedNotification(intent)
    }

    private fun saveOpenedNotification(intent: Intent) {
        val title = intent.getStringExtra("title") ?: return
        val body = intent.getStringExtra("body") ?: return
        val id =
            intent.getStringExtra("google.message_id") ?: java.util.UUID
                .randomUUID()
                .toString()
        val bookingId = bookingIdFrom(intent)
        lifecycleScope.launch(Dispatchers.IO) { notificationStore.save(id, title, body, bookingId) }
    }

    private fun bookingIdFrom(intent: Intent): String? {
        val uri: Uri? = intent.data
        if (uri?.scheme == "serveeasy-ops" && uri.host == "bookings") {
            return uri.pathSegments.singleOrNull()
        }
        return intent.getStringExtra(EXTRA_BOOKING_ID)
    }

    companion object {
        const val EXTRA_BOOKING_ID = "bookingId"
    }
}
