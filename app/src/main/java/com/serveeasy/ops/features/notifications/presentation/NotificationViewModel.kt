package com.serveeasy.ops.features.notifications.presentation

import androidx.lifecycle.ViewModel
import com.serveeasy.ops.features.notifications.data.NotificationStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class NotificationViewModel
    @Inject
    constructor(
        private val store: NotificationStore,
    ) : ViewModel() {
        val notifications = store.notifications

        fun clear() = store.clear()
    }
