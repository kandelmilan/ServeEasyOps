package com.serveeasy.ops.features.notifications.data

import android.content.Context
import com.serveeasy.ops.features.notifications.domain.SavedNotification
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
        private val preferences = context.getSharedPreferences("notifications", Context.MODE_PRIVATE)
        private val _notifications = MutableStateFlow(read())
        val notifications = _notifications.asStateFlow()

        @Synchronized
        fun save(
            id: String,
            title: String,
            body: String,
            bookingId: String?,
        ) {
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
