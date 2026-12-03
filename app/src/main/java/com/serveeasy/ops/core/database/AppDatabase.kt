package com.serveeasy.ops.core.database

import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.RoomDatabase
import com.serveeasy.ops.features.bookings.data.BookingDao
import com.serveeasy.ops.features.bookings.data.BookingEntity
import com.serveeasy.ops.features.bookings.data.PendingStatusEntity

@Entity(tableName = "sync_metadata")
data class SyncMetadata(
    @PrimaryKey val key: String,
    val value: String,
)

@Database(entities = [SyncMetadata::class, BookingEntity::class, PendingStatusEntity::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookingDao(): BookingDao
}
