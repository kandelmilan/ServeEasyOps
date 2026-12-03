package com.serveeasy.ops.features.bookings.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.serveeasy.ops.core.database.AppDatabase
import com.serveeasy.ops.features.bookings.domain.BookingStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BookingStoreTest {
    private lateinit var database: AppDatabase
    private lateinit var store: BookingStore

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        store = BookingStore(database, database.bookingDao())
    }

    @After fun tearDown() {
        database.close()
    }

    @Test fun queuedChangeSurvivesStoreRestartAndNewerServerEvent() =
        runBlocking {
            val original = store.saveServer("staff-1", dto(version = 1, status = "PENDING"))
            store.queue("staff-1", original, BookingStatus.CONFIRMED)

            val reopened = BookingStore(database, database.bookingDao())
            val pending = reopened.get("staff-1", "booking-1")
            assertNotNull(pending)
            assertEquals(BookingStatus.CONFIRMED, pending?.status)
            assertTrue(pending!!.pendingSync)
            assertEquals(1, reopened.pending("staff-1").size)

            reopened.saveServer("staff-1", dto(version = 2, status = "CANCELLED"))
            reopened.saveServer("staff-1", dto(version = 1, status = "PENDING"))
            val afterEvents = reopened.get("staff-1", "booking-1")!!
            assertEquals(2, afterEvents.version)
            assertEquals(BookingStatus.CONFIRMED, afterEvents.status)
            assertTrue(afterEvents.pendingSync)
        }

    @Test fun conflictRestoresServerBookingAndKeepsIssueVisible() =
        runBlocking {
            val original = store.saveServer("admin-1", dto(version = 1, status = "PENDING"))
            store.queue("admin-1", original, BookingStatus.CONFIRMED)
            store.conflict("admin-1", dto(version = 2, status = "CANCELLED"))

            val latest = store.get("admin-1", "booking-1")!!
            assertEquals(BookingStatus.CANCELLED, latest.status)
            assertFalse(latest.pendingSync)
            assertNotNull(latest.syncIssue)
            assertTrue(store.pending("admin-1").isEmpty())
            assertEquals(null, store.get("staff-1", "booking-1"))
        }

    @Test fun daoFiltersByUserStatusAndDate() =
        runBlocking {
            val dao = database.bookingDao()
            dao.save(row("staff-1", "one", "PENDING", "2026-12-02"))
            dao.save(row("staff-1", "two", "CONFIRMED", "2026-12-03"))
            dao.save(row("admin-1", "three", "PENDING", "2026-12-02"))

            val rows = dao.list("staff-1", "Asha", "PENDING", "2026-12-02", "2026-12-02", 0)
            assertEquals(listOf("one"), rows.map { it.id })
            assertEquals(1, dao.count("staff-1", "", "PENDING", null, null))
            assertEquals(2, dao.cachedCount("staff-1"))
        }

    private fun row(
        user: String,
        id: String,
        status: String,
        date: String,
    ) = BookingEntity(
        user,
        id,
        "Asha Sharma",
        "Repair",
        "Kathmandu",
        date,
        "09:00",
        "",
        status,
        1,
        "[]",
        null,
        null,
        System.currentTimeMillis(),
    )

    private fun dto(
        version: Int,
        status: String,
    ) = BookingDto(
        "booking-1",
        "Asha Sharma",
        "Repair",
        "Kathmandu",
        "2026-12-02",
        "09:00-10:00",
        "",
        status,
        version,
        emptyList(),
    )
}
