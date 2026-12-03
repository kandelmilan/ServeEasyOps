package com.serveeasy.ops.features.bookings.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Entity(tableName = "bookings", primaryKeys = ["userId", "id"])
data class BookingEntity(
    val userId: String,
    val id: String,
    val customerName: String,
    val serviceName: String,
    val address: String,
    val date: String,
    val slot: String,
    val notes: String,
    val status: String,
    val version: Int,
    val historyJson: String,
    val pendingStatus: String?,
    val syncIssue: String?,
    val fetchedAt: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Entity(tableName = "pending_booking_status", primaryKeys = ["userId", "bookingId"])
data class PendingStatusEntity(
    val userId: String,
    val bookingId: String,
    val targetStatus: String,
    val expectedVersion: Int,
    val createdAt: Long,
)

@Dao
interface BookingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(booking: BookingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePending(change: PendingStatusEntity)

    @Query("SELECT * FROM bookings WHERE userId = :userId AND id = :id")
    suspend fun get(
        userId: String,
        id: String,
    ): BookingEntity?

    @Query("SELECT COUNT(*) FROM bookings WHERE userId = :userId")
    suspend fun cachedCount(userId: String): Int

    @Query(
        """SELECT * FROM bookings WHERE userId = :userId
        AND (:query = '' OR customerName LIKE '%' || :query || '%')
        AND (:status IS NULL OR COALESCE(pendingStatus, status) = :status)
        AND (:fromDate IS NULL OR date >= :fromDate)
        AND (:toDate IS NULL OR date <= :toDate)
        ORDER BY date DESC, id LIMIT 10 OFFSET :offset""",
    )
    suspend fun list(
        userId: String,
        query: String,
        status: String?,
        fromDate: String?,
        toDate: String?,
        offset: Int,
    ): List<BookingEntity>

    @Query(
        """SELECT COUNT(*) FROM bookings WHERE userId = :userId
        AND (:query = '' OR customerName LIKE '%' || :query || '%')
        AND (:status IS NULL OR COALESCE(pendingStatus, status) = :status)
        AND (:fromDate IS NULL OR date >= :fromDate)
        AND (:toDate IS NULL OR date <= :toDate)""",
    )
    suspend fun count(
        userId: String,
        query: String,
        status: String?,
        fromDate: String?,
        toDate: String?,
    ): Int

    @Query("SELECT * FROM pending_booking_status WHERE userId = :userId ORDER BY createdAt")
    suspend fun pending(userId: String): List<PendingStatusEntity>

    @Query("DELETE FROM pending_booking_status WHERE userId = :userId AND bookingId = :bookingId")
    suspend fun deletePending(
        userId: String,
        bookingId: String,
    )
}
