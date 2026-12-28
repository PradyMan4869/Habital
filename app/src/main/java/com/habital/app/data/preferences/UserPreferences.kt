package com.habital.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.habital.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.habitalDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "habital_preferences",
)

data class UserPreferencesData(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = false,
    val digestHour: Int = 20,
    val digestMinute: Int = 0,
    val activeCampaignId: String? = null,
)

class UserPreferences(
    private val context: Context,
) {
    val preferences: Flow<UserPreferencesData> = context.habitalDataStore.data.map { prefs ->
        val themeName = prefs[KEY_THEME_MODE]
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        UserPreferencesData(
            themeMode = themeMode,
            notificationsEnabled = prefs[KEY_NOTIFICATIONS_ENABLED] ?: false,
            digestHour = (prefs[KEY_DIGEST_HOUR] ?: 20).coerceIn(0, 23),
            digestMinute = (prefs[KEY_DIGEST_MINUTE] ?: 0).coerceIn(0, 59),
            activeCampaignId = prefs[KEY_ACTIVE_CAMPAIGN_ID],
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.habitalDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.habitalDataStore.edit { prefs ->
            prefs[KEY_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setDigestTime(hour: Int, minute: Int) {
        context.habitalDataStore.edit { prefs ->
            prefs[KEY_DIGEST_HOUR] = hour.coerceIn(0, 23)
            prefs[KEY_DIGEST_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setActiveCampaignId(campaignId: String?) {
        context.habitalDataStore.edit { prefs ->
            if (campaignId == null) {
                prefs.remove(KEY_ACTIVE_CAMPAIGN_ID)
            } else {
                prefs[KEY_ACTIVE_CAMPAIGN_ID] = campaignId
            }
        }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_DIGEST_HOUR = intPreferencesKey("digest_hour")
        private val KEY_DIGEST_MINUTE = intPreferencesKey("digest_minute")
        private val KEY_ACTIVE_CAMPAIGN_ID = stringPreferencesKey("active_campaign_id")
    }
}
