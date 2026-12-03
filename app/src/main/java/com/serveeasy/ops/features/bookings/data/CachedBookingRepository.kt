package com.serveeasy.ops.features.bookings.data

import com.serveeasy.ops.core.common.AppError
import com.serveeasy.ops.core.common.AppResult
import com.serveeasy.ops.features.auth.domain.SessionManager
import com.serveeasy.ops.features.auth.domain.SessionState
import com.serveeasy.ops.features.bookings.domain.Booking
import com.serveeasy.ops.features.bookings.domain.BookingFilter
import com.serveeasy.ops.features.bookings.domain.BookingPage
import com.serveeasy.ops.features.bookings.domain.BookingRepository
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import retrofit2.HttpException
import java.io.IOException
import java.time.Instant
import javax.inject.Inject

class CachedBookingRepository
    @Inject
    constructor(
        private val api: BookingApi,
        private val store: BookingStore,
        private val session: SessionManager,
        private val scheduler: BookingSyncScheduler,
        private val liveUpdates: BookingLiveUpdates,
    ) : BookingRepository {
        override val changes: Flow<Unit> = liveUpdates.changes

        override suspend fun list(
            filter: BookingFilter,
            page: Int,
        ): AppResult<BookingPage> {
            val userId = userId() ?: return AppResult.Failure(AppError.Unauthorized)
            schedulePending(userId)
            return try {
                val response = api.list(filter.query.ifBlank { null }, filter.status?.name, filter.from, filter.to, page)
                val saved = store.savePage(userId, response.items)
                AppResult.Success(
                    BookingPage(
                        saved,
                        response.page,
                        response.total,
                        response.totalPages,
                        lastSyncedAt = Instant.now(),
                    ),
                )
            } catch (error: IOException) {
                if (store.hasCache(userId)) {
                    AppResult.Success(store.page(userId, filter, page))
                } else {
                    AppResult.Failure(AppError.Offline)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                AppResult.Failure(error.toAppError())
            }
        }

        override suspend fun get(id: String): AppResult<Booking> {
            val userId = userId() ?: return AppResult.Failure(AppError.Unauthorized)
            schedulePending(userId)
            return try {
                AppResult.Success(store.saveServer(userId, api.get(id)))
            } catch (error: IOException) {
                store.get(userId, id)?.let { AppResult.Success(it) } ?: AppResult.Failure(AppError.Offline)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                AppResult.Failure(error.toAppError())
            }
        }

        override suspend fun changeStatus(
            booking: Booking,
            status: BookingStatus,
        ): AppResult<Booking> {
            val userId = userId() ?: return AppResult.Failure(AppError.Unauthorized)
            return try {
                val response = api.changeStatus(booking.id, ChangeStatusRequest(status.name, booking.version))
                AppResult.Success(store.complete(userId, response))
            } catch (error: IOException) {
                val queued =
                    store.queue(userId, booking, status)
                        ?: return AppResult.Failure(AppError.PendingSync)
                scheduler.schedule()
                liveUpdates.notifyChange()
                AppResult.Success(queued)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                AppResult.Failure(error.toAppError())
            }
        }

        private fun userId(): String? = (session.state.value as? SessionState.SignedIn)?.user?.id

        private suspend fun schedulePending(userId: String) {
            if (store.pending(userId).isNotEmpty()) scheduler.schedule()
        }

        private fun Exception.toAppError(): AppError =
            when (this) {
                is HttpException -> if (code() == 401) AppError.Unauthorized else AppError.Http(code(), message())
                else -> AppError.Unexpected(this)
            }
    }
