package com.serveeasy.ops.features.bookings.data

import com.google.gson.Gson
import com.serveeasy.ops.BuildConfig
import com.serveeasy.ops.features.auth.domain.SessionManager
import com.serveeasy.ops.features.auth.domain.SessionState
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import com.serveeasy.ops.features.location.data.LocationSharingController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class BookingLiveUpdates
    @Inject
    constructor(
        private val client: OkHttpClient,
        private val session: SessionManager,
        private val store: BookingStore,
        private val locationSharing: LocationSharingController,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val _changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val changes = _changes.asSharedFlow()
        private val gson = Gson()

        init {
            scope.launch {
                session.state.collectLatest { state ->
                    if (state is SessionState.SignedIn) connectWhileSignedIn(state.user.id)
                }
            }
        }

        fun notifyChange() {
            _changes.tryEmit(Unit)
        }

        private suspend fun connectWhileSignedIn(userId: String) {
            var retryDelay = 1_000L
            while (currentCoroutineContext().isActive) {
                val token = session.currentToken() ?: return
                val url =
                    BuildConfig.BASE_URL
                        .replaceFirst("http://", "ws://")
                        .replaceFirst("https://", "wss://") + "ws/admin/bookings"
                val request =
                    Request
                        .Builder()
                        .url(url)
                        .header("Authorization", "Bearer $token")
                        .build()
                suspendCancellableCoroutine<Unit> { continuation ->
                    val finished = AtomicBoolean(false)
                    val socket =
                        client.newWebSocket(
                            request,
                            object : WebSocketListener() {
                                override fun onMessage(
                                    webSocket: WebSocket,
                                    text: String,
                                ) {
                                    val event =
                                        try {
                                            gson.fromJson(text, BookingEvent::class.java)
                                        } catch (_: Exception) {
                                            null
                                        }
                                    if (event == null ||
                                        event.type !in listOf("booking.created", "booking.updated", "booking.cancelled") ||
                                        event.booking == null
                                    ) {
                                        return
                                    }
                                    scope.launch {
                                        if (session.currentToken() != token ||
                                            (session.state.value as? SessionState.SignedIn)?.user?.id != userId
                                        ) {
                                            return@launch
                                        }
                                        try {
                                            store.saveServer(userId, event.booking)
                                            runCatching {
                                                locationSharing.stopIfFinished(
                                                    event.booking.id,
                                                    BookingStatus.valueOf(event.booking.status),
                                                )
                                            }
                                            notifyChange()
                                        } catch (error: CancellationException) {
                                            throw error
                                        } catch (_: Exception) {
                                            // A later refresh can restore a malformed or missed event.
                                        }
                                    }
                                }

                                override fun onFailure(
                                    webSocket: WebSocket,
                                    t: Throwable,
                                    response: Response?,
                                ) {
                                    if (finished.compareAndSet(false, true) && continuation.isActive) continuation.resume(Unit)
                                }

                                override fun onClosed(
                                    webSocket: WebSocket,
                                    code: Int,
                                    reason: String,
                                ) {
                                    if (finished.compareAndSet(false, true) && continuation.isActive) continuation.resume(Unit)
                                }
                            },
                        )
                    continuation.invokeOnCancellation { socket.cancel() }
                }
                delay(retryDelay)
                retryDelay = (retryDelay * 2).coerceAtMost(30_000L)
            }
        }

        private data class BookingEvent(
            val type: String?,
            val booking: BookingDto?,
        )
    }
