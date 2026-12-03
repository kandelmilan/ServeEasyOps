package com.serveeasy.ops.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore("settings")

@Singleton
class SettingsStore
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val darkThemeKey = booleanPreferencesKey("dark_theme")
        val darkTheme: Flow<Boolean> = context.dataStore.data.map { it[darkThemeKey] ?: false }

        suspend fun setDarkTheme(enabled: Boolean) {
            context.dataStore.edit { it[darkThemeKey] = enabled }
        }
    }
