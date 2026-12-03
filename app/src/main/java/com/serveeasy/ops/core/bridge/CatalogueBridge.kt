package com.serveeasy.ops.core.bridge

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.serveeasy.ops.BuildConfig
import com.serveeasy.ops.features.auth.domain.SessionManager
import com.serveeasy.ops.features.auth.domain.SessionState
import com.serveeasy.ops.features.bookings.data.BookingDao
import com.serveeasy.ops.features.bookings.data.BookingLiveUpdates
import dagger.hilt.android.qualifiers.ApplicationContext
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogueBridge
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val session: SessionManager,
        private val bookings: BookingDao,
        private val liveUpdates: BookingLiveUpdates,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private var channel: MethodChannel? = null
        private var statusJob: Job? = null
        private var networkCallback: ConnectivityManager.NetworkCallback? = null

        fun attach(engine: FlutterEngine) {
            if (channel != null) return
            channel =
                MethodChannel(engine.dartExecutor.binaryMessenger, "serveeasy/catalogue").also { bridge ->
                    bridge.setMethodCallHandler { call, result ->
                        when (call.method) {
                            "getSession" -> result.success(sessionMap())
                            "getPendingCount" ->
                                scope.launch {
                                    val user = (session.state.value as? SessionState.SignedIn)?.user
                                    result.success(if (user == null) 0 else bookings.pending(user.id).size)
                                }
                            "isConnected" -> result.success(isConnected())
                            "unauthorized" ->
                                scope.launch {
                                    session.signOut()
                                    result.success(null)
                                }
                            "serviceChanged" -> {
                                if (FirebaseApp.getApps(context).isNotEmpty()) {
                                    FirebaseAnalytics.getInstance(context).logEvent("service_saved", null)
                                }
                                liveUpdates.notifyChange()
                                result.success(null)
                            }
                            else -> result.notImplemented()
                        }
                    }
                }
            scope.launch {
                session.state.collectLatest { channel?.invokeMethod("sessionChanged", sessionMap()) }
            }
            EventChannel(engine.dartExecutor.binaryMessenger, "serveeasy/host_status")
                .setStreamHandler(
                    object : EventChannel.StreamHandler {
                        override fun onListen(
                            arguments: Any?,
                            events: EventChannel.EventSink,
                        ) {
                            statusJob?.cancel()
                            val manager = context.getSystemService(ConnectivityManager::class.java)
                            networkCallback?.let(manager::unregisterNetworkCallback)
                            networkCallback =
                                object : ConnectivityManager.NetworkCallback() {
                                    override fun onAvailable(network: android.net.Network) {
                                        scope.launch { sendStatus(events) }
                                    }

                                    override fun onLost(network: android.net.Network) {
                                        scope.launch { sendStatus(events) }
                                    }

                                    override fun onCapabilitiesChanged(
                                        network: android.net.Network,
                                        capabilities: NetworkCapabilities,
                                    ) {
                                        scope.launch { sendStatus(events) }
                                    }
                                }.also(manager::registerDefaultNetworkCallback)
                            statusJob =
                                scope.launch {
                                    sendStatus(events)
                                    launch { session.state.collect { sendStatus(events) } }
                                    liveUpdates.changes.collect { sendStatus(events) }
                                }
                        }

                        override fun onCancel(arguments: Any?) {
                            statusJob?.cancel()
                            statusJob = null
                            val manager = context.getSystemService(ConnectivityManager::class.java)
                            networkCallback?.let(manager::unregisterNetworkCallback)
                            networkCallback = null
                        }
                    },
                )
        }

        private suspend fun sendStatus(events: EventChannel.EventSink) {
            val user = (session.state.value as? SessionState.SignedIn)?.user
            events.success(
                mapOf(
                    "connected" to isConnected(),
                    "pending" to (if (user == null) 0 else bookings.pending(user.id).size),
                ),
            )
        }

        private fun sessionMap(): Map<String, String>? {
            val user = (session.state.value as? SessionState.SignedIn)?.user ?: return null
            val token = session.currentToken() ?: return null
            return mapOf("token" to token, "baseUrl" to BuildConfig.BASE_URL, "role" to user.role.name)
        }

        private fun isConnected(): Boolean {
            val manager = context.getSystemService(ConnectivityManager::class.java)
            val network = manager.activeNetwork ?: return false
            val capabilities = manager.getNetworkCapabilities(network) ?: return false
            return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }
