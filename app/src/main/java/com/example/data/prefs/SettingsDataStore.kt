package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "campusfind_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val nearbyLostAlerts: Boolean = true,
    val friendRequestAlerts: Boolean = true,
    val chatAlerts: Boolean = true,
    val showResolvedInFeed: Boolean = true,
    val discoverableByUsername: Boolean = true
)

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NEARBY_LOST_ALERTS = booleanPreferencesKey("nearby_lost_alerts")
        val FRIEND_REQUEST_ALERTS = booleanPreferencesKey("friend_request_alerts")
        val CHAT_ALERTS = booleanPreferencesKey("chat_alerts")
        val SHOW_RESOLVED_IN_FEED = booleanPreferencesKey("show_resolved_in_feed")
        val DISCOVERABLE_BY_USERNAME = booleanPreferencesKey("discoverable_by_username")
    }

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            themeMode = ThemeMode.fromRaw(prefs[Keys.THEME_MODE]),
            nearbyLostAlerts = prefs[Keys.NEARBY_LOST_ALERTS] ?: true,
            friendRequestAlerts = prefs[Keys.FRIEND_REQUEST_ALERTS] ?: true,
            chatAlerts = prefs[Keys.CHAT_ALERTS] ?: true,
            showResolvedInFeed = prefs[Keys.SHOW_RESOLVED_IN_FEED] ?: true,
            discoverableByUsername = prefs[Keys.DISCOVERABLE_BY_USERNAME] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setNearbyLostAlerts(enabled: Boolean) {
        dataStore.edit { it[Keys.NEARBY_LOST_ALERTS] = enabled }
    }

    suspend fun setFriendRequestAlerts(enabled: Boolean) {
        dataStore.edit { it[Keys.FRIEND_REQUEST_ALERTS] = enabled }
    }

    suspend fun setChatAlerts(enabled: Boolean) {
        dataStore.edit { it[Keys.CHAT_ALERTS] = enabled }
    }

    suspend fun setShowResolvedInFeed(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_RESOLVED_IN_FEED] = enabled }
    }

    suspend fun setDiscoverableByUsername(enabled: Boolean) {
        dataStore.edit { it[Keys.DISCOVERABLE_BY_USERNAME] = enabled }
    }
}
