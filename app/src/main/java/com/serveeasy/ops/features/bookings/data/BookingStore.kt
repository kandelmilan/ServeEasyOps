package com.serveeasy.ops.features.bookings.data

import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.serveeasy.ops.core.database.AppDatabase
import com.serveeasy.ops.features.bookings.domain.Booking
import com.serveeasy.ops.features.bookings.domain.BookingFilter
import com.serveeasy.ops.features.bookings.domain.BookingPage
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import com.serveeasy.ops.features.bookings.domain.StatusChange
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookingStore
    @Inject
    constructor(
        private val database: AppDatabase,
        private val dao: BookingDao,
    ) {
        private val gson = Gson()
        private val historyType = object : TypeToken<List<StatusChangeDto>>() {}.type

        suspend fun saveServer(
            userId: String,
            booking: BookingDto,
        ): Booking =
            database.withTransaction {
                merge(userId, booking)
                requireNotNull(dao.get(userId, booking.id)).toDomain()
            }

        suspend fun savePage(
            userId: String,
            bookings: List<BookingDto>,
        ): List<Booking> =
            database.withTransaction {
                bookings.forEach { merge(userId, it) }
                bookings.mapNotNull { dao.get(userId, it.id)?.toDomain() }
            }

        suspend fun get(
            userId: String,
            id: String,
            fromCache: Boolean = true,
        ): Booking? = dao.get(userId, id)?.toDomain(fromCache)

        suspend fun page(
            userId: String,
            filter: BookingFilter,
            page: Int,
        ): BookingPage {
            val total = dao.count(userId, filter.query, filter.status?.name, filter.from, filter.to)
            val rows = dao.list(userId, filter.query, filter.status?.name, filter.from, filter.to, (page - 1) * 10)
            return BookingPage(
                rows.map { it.toDomain(fromCache = true) },
                page,
                total,
                (total + 9) / 10,
                fromCache = true,
                lastSyncedAt = rows.maxOfOrNull { Instant.ofEpochMilli(it.fetchedAt) },
            )
        }

        suspend fun hasCache(userId: String): Boolean = dao.cachedCount(userId) > 0

        suspend fun pending(userId: String): List<PendingStatusEntity> = dao.pending(userId)

        suspend fun queue(
            userId: String,
            booking: Booking,
            target: BookingStatus,
        ): Booking? =
            database.withTransaction {
                val current = dao.get(userId, booking.id) ?: return@withTransaction null
                if (current.pendingStatus != null) return@withTransaction null
                dao.savePending(PendingStatusEntity(userId, booking.id, target.name, booking.version, System.currentTimeMillis()))
                val queued = current.copy(pendingStatus = target.name, syncIssue = null)
                dao.save(queued)
                queued.toDomain(fromCache = true)
            }

        suspend fun complete(
            userId: String,
            booking: BookingDto,
        ): Booking =
            database.withTransaction {
                dao.deletePending(userId, booking.id)
                val current = merge(userId, booking)
                val completed = current.copy(pendingStatus = null, syncIssue = null)
                dao.save(completed)
                completed.toDomain()
            }

        suspend fun conflict(
            userId: String,
            booking: BookingDto,
        ) = database.withTransaction {
            dao.deletePending(userId, booking.id)
            val current = merge(userId, booking)
            dao.save(current.copy(pendingStatus = null, syncIssue = "Queued status change conflicted with a newer server update."))
        }

        suspend fun fail(
            userId: String,
            bookingId: String,
            message: String,
        ) = database.withTransaction {
            dao.deletePending(userId, bookingId)
            val current = dao.get(userId, bookingId) ?: return@withTransaction
            dao.save(current.copy(pendingStatus = null, syncIssue = message))
        }

        private suspend fun merge(
            userId: String,
            incoming: BookingDto,
        ): BookingEntity {
            val current = dao.get(userId, incoming.id)
            if (current != null && incoming.version < current.version) return current
            val row =
                BookingEntity(
                    userId,
                    incoming.id,
                    incoming.customerName,
                    incoming.serviceName,
                    incoming.address,
                    incoming.date,
                    incoming.slot,
                    incoming.notes,
                    incoming.status,
                    incoming.version,
                    gson.toJson(incoming.statusHistory),
                    current?.pendingStatus,
                    current?.syncIssue,
                    System.currentTimeMillis(),
                    incoming.latitude,
                    incoming.longitude,
                )
            dao.save(row)
            return row
        }

        private fun BookingEntity.toDomain(fromCache: Boolean = false): Booking {
            val history = gson.fromJson<List<StatusChangeDto>>(historyJson, historyType).orEmpty()
            return Booking(
                id,
                customerName,
                serviceName,
                address,
                date,
                slot,
                notes,
                BookingStatus.valueOf(pendingStatus ?: status),
                version,
                history.map { StatusChange(BookingStatus.valueOf(it.status), it.changedAt) },
                pendingSync = pendingStatus != null,
                syncIssue = syncIssue,
                lastSyncedAt = Instant.ofEpochMilli(fetchedAt),
                fromCache = fromCache,
                latitude = latitude,
                longitude = longitude,
            )
        }
    }
