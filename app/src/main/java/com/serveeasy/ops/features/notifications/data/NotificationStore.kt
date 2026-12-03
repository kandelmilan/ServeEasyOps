package com.serveeasy.ops.features.notifications.data

import android.content.Context
import com.serveeasy.ops.features.notifications.domain.SavedNotification
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val preferences by lazy { context.getSharedPreferences("notifications", Context.MODE_PRIVATE) }
        private val _notifications = MutableStateFlow<List<SavedNotification>>(emptyList())
        val notifications = _notifications.asStateFlow()
        private var loaded = false

        suspend fun load() =
            withContext(Dispatchers.IO) {
                synchronized(this@NotificationStore) { ensureLoaded() }
            }

        @Synchronized
        fun save(
            id: String,
            title: String,
            body: String,
            bookingId: String?,
        ) {
            ensureLoaded()
            if (_notifications.value.any { it.id == id }) return
            val updated =
                (
                    listOf(SavedNotification(id, title, body, bookingId, System.currentTimeMillis())) +
                        _notifications.value
                ).take(50)
            val json = JSONArray()
            updated.forEach { item ->
                json.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("body", item.body)
                        put("bookingId", item.bookingId)
                        put("receivedAt", item.receivedAt)
                    },
                )
            }
            preferences.edit().putString("items", json.toString()).apply()
            _notifications.value = updated
        }

        @Synchronized
        fun clear() {
            preferences.edit().remove("items").apply()
            _notifications.value = emptyList()
            loaded = true
        }

        private fun ensureLoaded() {
            if (loaded) return
            _notifications.value = read()
            loaded = true
        }

        private fun read(): List<SavedNotification> =
            try {
                val json = JSONArray(preferences.getString("items", "[]"))
                (0 until json.length()).map { index ->
                    val item = json.getJSONObject(index)
                    SavedNotification(
                        id = item.getString("id"),
                        title = item.getString("title"),
                        body = item.getString("body"),
                        bookingId = item.optString("bookingId").takeIf { it.isNotBlank() && it != "null" },
                        receivedAt = item.getLong("receivedAt"),
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
    }
