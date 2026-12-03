package com.serveeasy.ops.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.serveeasy.ops.features.bookings.data.BookingDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    private val migration1To2 =
        object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS bookings (
                userId TEXT NOT NULL, id TEXT NOT NULL, customerName TEXT NOT NULL,
                serviceName TEXT NOT NULL, address TEXT NOT NULL, date TEXT NOT NULL,
                slot TEXT NOT NULL, notes TEXT NOT NULL, status TEXT NOT NULL,
                version INTEGER NOT NULL, historyJson TEXT NOT NULL, pendingStatus TEXT,
                syncIssue TEXT, fetchedAt INTEGER NOT NULL, PRIMARY KEY(userId, id))""",
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS pending_booking_status (
                userId TEXT NOT NULL, bookingId TEXT NOT NULL, targetStatus TEXT NOT NULL,
                expectedVersion INTEGER NOT NULL, createdAt INTEGER NOT NULL,
                PRIMARY KEY(userId, bookingId))""",
                )
            }
        }
    private val migration2To3 =
        object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bookings ADD COLUMN latitude REAL")
                db.execSQL("ALTER TABLE bookings ADD COLUMN longitude REAL")
            }
        }

    @Provides @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): AppDatabase =
        Room
            .databaseBuilder(context, AppDatabase::class.java, "serveeasy.db")
            .addMigrations(migration1To2, migration2To3)
            .build()

    @Provides fun bookingDao(database: AppDatabase): BookingDao = database.bookingDao()
}
