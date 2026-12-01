package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.krrsDataStore: DataStore<Preferences> by preferencesDataStore(name = "krrs_settings")

data class AppPreferences(
    val rememberMe: Boolean = true,
    val meetingReminders: Boolean = true,
    val financeAlerts: Boolean = true,
    val announcementAlerts: Boolean = true
)

class PreferencesManager(context: Context) {
    private val dataStore = context.applicationContext.krrsDataStore

    val preferencesFlow: Flow<AppPreferences> = dataStore.data.map { prefs ->
        AppPreferences(
            rememberMe = prefs[KEY_REMEMBER_ME] ?: true,
            meetingReminders = prefs[KEY_MEETING_REMINDERS] ?: true,
            financeAlerts = prefs[KEY_FINANCE_ALERTS] ?: true,
            announcementAlerts = prefs[KEY_ANNOUNCEMENT_ALERTS] ?: true
        )
    }

    suspend fun setRememberMe(enabled: Boolean) {
        dataStore.edit { it[KEY_REMEMBER_ME] = enabled }
    }

    suspend fun setMeetingReminders(enabled: Boolean) {
        dataStore.edit { it[KEY_MEETING_REMINDERS] = enabled }
    }

    suspend fun setFinanceAlerts(enabled: Boolean) {
        dataStore.edit { it[KEY_FINANCE_ALERTS] = enabled }
    }

    suspend fun setAnnouncementAlerts(enabled: Boolean) {
        dataStore.edit { it[KEY_ANNOUNCEMENT_ALERTS] = enabled }
    }

    private companion object {
        val KEY_REMEMBER_ME = booleanPreferencesKey("remember_me")
        val KEY_MEETING_REMINDERS = booleanPreferencesKey("meeting_reminders")
        val KEY_FINANCE_ALERTS = booleanPreferencesKey("finance_alerts")
        val KEY_ANNOUNCEMENT_ALERTS = booleanPreferencesKey("announcement_alerts")
    }
}
