package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.StreamQuality
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.btvDataStore: DataStore<Preferences> by preferencesDataStore(name = "btv_prefs")

data class LocalAppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = true,
    val defaultQuality: StreamQuality = StreamQuality.AUTO,
    val autoPlayStreams: Boolean = true,
    val compactNewsLayout: Boolean = false,
    val newsNotificationsEnabled: Boolean = true
)

class LocalPreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val AUTO_PLAY = booleanPreferencesKey("auto_play")
        val COMPACT_NEWS = booleanPreferencesKey("compact_news")
        val NEWS_ALERTS = booleanPreferencesKey("news_alerts")
    }

    val preferencesFlow: Flow<LocalAppPreferences> = context.btvDataStore.data.map { prefs ->
        LocalAppPreferences(
            themeMode = ThemeMode.fromRaw(prefs[Keys.THEME_MODE]),
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: true,
            defaultQuality = StreamQuality.fromKey(prefs[Keys.DEFAULT_QUALITY]),
            autoPlayStreams = prefs[Keys.AUTO_PLAY] ?: true,
            compactNewsLayout = prefs[Keys.COMPACT_NEWS] ?: false,
            newsNotificationsEnabled = prefs[Keys.NEWS_ALERTS] ?: true
        )
    }

    suspend fun updateTheme(themeMode: ThemeMode) {
        context.btvDataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    suspend fun updateDynamicColor(enabled: Boolean) {
        context.btvDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun updateDefaultQuality(quality: StreamQuality) {
        context.btvDataStore.edit { it[Keys.DEFAULT_QUALITY] = quality.ytQualityKey }
    }

    suspend fun updateAutoPlay(enabled: Boolean) {
        context.btvDataStore.edit { it[Keys.AUTO_PLAY] = enabled }
    }

    suspend fun updateCompactNews(enabled: Boolean) {
        context.btvDataStore.edit { it[Keys.COMPACT_NEWS] = enabled }
    }

    suspend fun updateNewsAlerts(enabled: Boolean) {
        context.btvDataStore.edit { it[Keys.NEWS_ALERTS] = enabled }
    }

    suspend fun syncFromCloud(
        themeMode: ThemeMode,
        dynamicColorEnabled: Boolean,
        autoPlayStreams: Boolean,
        compactNewsLayout: Boolean,
        newsNotificationsEnabled: Boolean
    ) {
        context.btvDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = dynamicColorEnabled
            prefs[Keys.AUTO_PLAY] = autoPlayStreams
            prefs[Keys.COMPACT_NEWS] = compactNewsLayout
            prefs[Keys.NEWS_ALERTS] = newsNotificationsEnabled
        }
    }
}
