package com.serveeasy.ops.core.database

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DatabaseMigrationTest {
    @Test fun existingVersionOneDatabaseOpensWithBookingTables() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            context.deleteDatabase("serveeasy.db")
            val oldDatabase = context.openOrCreateDatabase("serveeasy.db", Context.MODE_PRIVATE, null)
            oldDatabase.execSQL("CREATE TABLE sync_metadata (`key` TEXT NOT NULL PRIMARY KEY, `value` TEXT NOT NULL)")
            oldDatabase.version = 1
            oldDatabase.close()

            val migrated = DatabaseModule.database(context)
            try {
                assertEquals(0, migrated.bookingDao().cachedCount("admin-1"))
                assertEquals(3, migrated.openHelper.readableDatabase.version)
            } finally {
                migrated.close()
                context.deleteDatabase("serveeasy.db")
            }
        }
}
