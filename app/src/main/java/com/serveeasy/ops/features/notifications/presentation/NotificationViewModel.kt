package com.serveeasy.ops.features.notifications.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.serveeasy.ops.features.notifications.data.NotificationStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationViewModel
    @Inject
    constructor(
        private val store: NotificationStore,
    ) : ViewModel() {
        val notifications = store.notifications

        init {
            viewModelScope.launch { store.load() }
        }

        fun clear() {
            viewModelScope.launch(Dispatchers.IO) { store.clear() }
        }
    }
