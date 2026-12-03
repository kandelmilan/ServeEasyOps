package com.serveeasy.ops.features.bookings.data

import com.serveeasy.ops.core.common.AppResult
import com.serveeasy.ops.features.auth.domain.AuthRepository
import com.serveeasy.ops.features.auth.domain.SessionManager
import com.serveeasy.ops.features.auth.domain.SessionState
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import com.serveeasy.ops.features.location.data.LocationSharingController
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookingSyncService
    @Inject
    constructor(
        private val api: BookingApi,
        private val store: BookingStore,
        private val session: SessionManager,
        private val liveUpdates: BookingLiveUpdates,
        private val locationSharing: LocationSharingController,
        private val authRepository: AuthRepository,
    ) {
        suspend fun refreshBooking(bookingId: String): Boolean {
            val user =
                (session.state.value as? SessionState.SignedIn)?.user ?: run {
                    if (!session.restoreToken()) return true
                    when (val result = authRepository.currentUser()) {
                        is AppResult.Success -> result.value.also(session::restored)
                        is AppResult.Failure -> return false
                    }
                }
            return try {
                val booking = api.get(bookingId)
                store.saveServer(user.id, booking)
                runCatching { locationSharing.stopIfFinished(booking.id, BookingStatus.valueOf(booking.status)) }
                liveUpdates.notifyChange()
                true
            } catch (error: CancellationException) {
                throw error
            } catch (error: HttpException) {
                error.code() in listOf(401, 403, 404)
            } catch (_: Exception) {
                false
            }
        }

        suspend fun syncPending(): Boolean {
            val user = (session.state.value as? SessionState.SignedIn)?.user ?: return true
            for (change in store.pending(user.id)) {
                if ((session.state.value as? SessionState.SignedIn)?.user?.id != user.id) return true
                try {
                    val updated =
                        api.changeStatus(
                            change.bookingId,
                            ChangeStatusRequest(change.targetStatus, change.expectedVersion),
                        )
                    store.complete(user.id, updated)
                    runCatching { locationSharing.stopIfFinished(updated.id, BookingStatus.valueOf(updated.status)) }
                    liveUpdates.notifyChange()
                } catch (error: HttpException) {
                    if (error.code() == 401) return true
                    if (error.code() !in listOf(400, 404, 409)) return false
                    try {
                        val latest = api.get(change.bookingId)
                        store.conflict(user.id, latest)
                        runCatching { locationSharing.stopIfFinished(latest.id, BookingStatus.valueOf(latest.status)) }
                        liveUpdates.notifyChange()
                    } catch (lookup: HttpException) {
                        if (lookup.code() != 404) return false
                        store.fail(user.id, change.bookingId, "Booking no longer exists on the server.")
                        liveUpdates.notifyChange()
                    } catch (_: IOException) {
                        return false
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: IOException) {
                    return false
                } catch (_: Exception) {
                    return false
                }
            }
            return true
        }
    }
