package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "weblink_prefs")

enum class ThemeMode(val code: Int) {
    SYSTEM(0),
    LIGHT(1),
    DARK(2);

    companion object {
        fun fromCode(code: Int): ThemeMode = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

data class UserSettings(
    val homeUrl: String = DEFAULT_APP_URL,
    val notificationsEnabled: Boolean = true,
    val offlineCacheEnabled: Boolean = true,
    val desktopMode: Boolean = false,
    val openExternalInBrowser: Boolean = true,
    val keepLastUrl: Boolean = true,
    val lastVisitedUrl: String = DEFAULT_APP_URL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
) {
    companion object {
        const val DEFAULT_APP_URL =
            "https://ais-pre-77ptnutui6ejdezzoocnhn-833594716849.europe-west2.run.app/"
    }
}

class AppPreferences(private val context: Context) {
    private object Keys {
        val HOME_URL = stringPreferencesKey("home_url")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val OFFLINE_CACHE_ENABLED = booleanPreferencesKey("offline_cache_enabled")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        val OPEN_EXTERNAL_IN_BROWSER = booleanPreferencesKey("open_external_in_browser")
        val KEEP_LAST_URL = booleanPreferencesKey("keep_last_url")
        val LAST_VISITED_URL = stringPreferencesKey("last_visited_url")
        val THEME_MODE = intPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val home = prefs[Keys.HOME_URL]?.takeIf { it.isNotBlank() } ?: UserSettings.DEFAULT_APP_URL
        UserSettings(
            homeUrl = home,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            offlineCacheEnabled = prefs[Keys.OFFLINE_CACHE_ENABLED] ?: true,
            desktopMode = prefs[Keys.DESKTOP_MODE] ?: false,
            openExternalInBrowser = prefs[Keys.OPEN_EXTERNAL_IN_BROWSER] ?: true,
            keepLastUrl = prefs[Keys.KEEP_LAST_URL] ?: true,
            lastVisitedUrl = prefs[Keys.LAST_VISITED_URL]?.takeIf { it.isNotBlank() } ?: home,
            themeMode = ThemeMode.fromCode(prefs[Keys.THEME_MODE] ?: 0)
        )
    }

    suspend fun setHomeUrl(url: String) {
        context.dataStore.edit { it[Keys.HOME_URL] = url }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setOfflineCacheEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OFFLINE_CACHE_ENABLED] = enabled }
    }

    suspend fun setDesktopMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DESKTOP_MODE] = enabled }
    }

    suspend fun setOpenExternalInBrowser(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OPEN_EXTERNAL_IN_BROWSER] = enabled }
    }

    suspend fun setKeepLastUrl(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_LAST_URL] = enabled }
    }

    suspend fun setLastVisitedUrl(url: String) {
        context.dataStore.edit { it[Keys.LAST_VISITED_URL] = url }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.code }
    }
}
