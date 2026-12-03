package com.serveeasy.ops.features.notifications.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationStoreTest {
    @Test fun savingBeforeLoadKeepsEarlierNotifications() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val preferences = context.getSharedPreferences("notifications", Context.MODE_PRIVATE)
            val previous =
                JSONObject()
                    .put("id", "old")
                    .put("title", "Earlier booking")
                    .put("body", "A booking was created")
                    .put("receivedAt", 1L)
            preferences.edit().putString("items", JSONArray().put(previous).toString()).commit()

            val store = NotificationStore(context)
            store.save("new", "Cancelled booking", "A booking was cancelled", null)
            store.load()

            assertEquals(listOf("new", "old"), store.notifications.value.map { it.id })
            store.clear()
        }
}
