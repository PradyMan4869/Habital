package com.habital.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.habital.app.data.audio.AmbientMixState
import com.habital.app.domain.model.AvatarClass
import com.habital.app.domain.model.EquipmentSlot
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
    val onboardingCompleted: Boolean = false,
    val avatarName: String = "Traveler",
    val avatarClass: AvatarClass = AvatarClass.SCOUT,
    val equippedWeaponId: String = "oak_staff",
    val equippedArmorId: String = "traveler_tunic",
    val equippedRelicId: String = "brass_lantern",
    val ambientEnabled: Boolean = false,
    val ambientRain: Float = 0f,
    val ambientWind: Float = 0f,
    val ambientCampfire: Float = 0f,
    val ambientCrickets: Float = 0f,
    val ambientWaves: Float = 0f,
    val ambientThunder: Float = 0f,
    val ambientStream: Float = 0f,
    val ambientChimes: Float = 0f,
) {
    fun toAmbientMixState(): AmbientMixState = AmbientMixState(
        enabled = ambientEnabled,
        rain = ambientRain,
        wind = ambientWind,
        campfire = ambientCampfire,
        crickets = ambientCrickets,
        waves = ambientWaves,
        thunder = ambientThunder,
        stream = ambientStream,
        chimes = ambientChimes,
    ).clamped()
}

class UserPreferences(
    private val context: Context,
) {
    val preferences: Flow<UserPreferencesData> = context.habitalDataStore.data.map { prefs ->
        val themeName = prefs[KEY_THEME_MODE]
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        val avatarClassName = prefs[KEY_AVATAR_CLASS]
        val avatarClass = AvatarClass.entries.firstOrNull { it.name == avatarClassName } ?: AvatarClass.SCOUT
        UserPreferencesData(
            themeMode = themeMode,
            notificationsEnabled = prefs[KEY_NOTIFICATIONS_ENABLED] ?: false,
            digestHour = (prefs[KEY_DIGEST_HOUR] ?: 20).coerceIn(0, 23),
            digestMinute = (prefs[KEY_DIGEST_MINUTE] ?: 0).coerceIn(0, 59),
            activeCampaignId = prefs[KEY_ACTIVE_CAMPAIGN_ID],
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            avatarName = prefs[KEY_AVATAR_NAME]?.takeIf { it.isNotBlank() } ?: "Traveler",
            avatarClass = avatarClass,
            equippedWeaponId = prefs[KEY_EQUIPPED_WEAPON_ID]?.takeIf { it.isNotBlank() } ?: "oak_staff",
            equippedArmorId = prefs[KEY_EQUIPPED_ARMOR_ID]?.takeIf { it.isNotBlank() } ?: "traveler_tunic",
            equippedRelicId = prefs[KEY_EQUIPPED_RELIC_ID]?.takeIf { it.isNotBlank() } ?: "brass_lantern",
            ambientEnabled = prefs[KEY_AMBIENT_ENABLED] ?: false,
            ambientRain = (prefs[KEY_AMBIENT_RAIN] ?: 0f).coerceIn(0f, 1f),
            ambientWind = (prefs[KEY_AMBIENT_WIND] ?: 0f).coerceIn(0f, 1f),
            ambientCampfire = (prefs[KEY_AMBIENT_CAMPFIRE] ?: 0f).coerceIn(0f, 1f),
            ambientCrickets = (prefs[KEY_AMBIENT_CRICKETS] ?: 0f).coerceIn(0f, 1f),
            ambientWaves = (prefs[KEY_AMBIENT_WAVES] ?: 0f).coerceIn(0f, 1f),
            ambientThunder = (prefs[KEY_AMBIENT_THUNDER] ?: 0f).coerceIn(0f, 1f),
            ambientStream = (prefs[KEY_AMBIENT_STREAM] ?: 0f).coerceIn(0f, 1f),
            ambientChimes = (prefs[KEY_AMBIENT_CHIMES] ?: 0f).coerceIn(0f, 1f),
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

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.habitalDataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setAvatarName(name: String) {
        val cleaned = name.trim().ifBlank { "Traveler" }
        context.habitalDataStore.edit { prefs ->
            prefs[KEY_AVATAR_NAME] = cleaned
        }
    }

    suspend fun setAvatarClass(avatarClass: AvatarClass) {
        context.habitalDataStore.edit { prefs ->
            prefs[KEY_AVATAR_CLASS] = avatarClass.name
        }
    }

    suspend fun setEquippedGear(slot: EquipmentSlot, gearId: String) {
        val cleaned = gearId.trim()
        if (cleaned.isEmpty()) return
        val key = when (slot) {
            EquipmentSlot.WEAPON -> KEY_EQUIPPED_WEAPON_ID
            EquipmentSlot.ARMOR -> KEY_EQUIPPED_ARMOR_ID
            EquipmentSlot.RELIC -> KEY_EQUIPPED_RELIC_ID
        }
        context.habitalDataStore.edit { prefs ->
            prefs[key] = cleaned
        }
    }

    suspend fun setAmbientMix(state: AmbientMixState) {
        val safe = state.clamped()
        context.habitalDataStore.edit { prefs ->
            prefs[KEY_AMBIENT_ENABLED] = safe.enabled
            prefs[KEY_AMBIENT_RAIN] = safe.rain
            prefs[KEY_AMBIENT_WIND] = safe.wind
            prefs[KEY_AMBIENT_CAMPFIRE] = safe.campfire
            prefs[KEY_AMBIENT_CRICKETS] = safe.crickets
            prefs[KEY_AMBIENT_WAVES] = safe.waves
            prefs[KEY_AMBIENT_THUNDER] = safe.thunder
            prefs[KEY_AMBIENT_STREAM] = safe.stream
            prefs[KEY_AMBIENT_CHIMES] = safe.chimes
        }
    }

    suspend fun setAmbientEnabled(enabled: Boolean) {
        context.habitalDataStore.edit { prefs ->
            prefs[KEY_AMBIENT_ENABLED] = enabled
        }
    }

    suspend fun clearAll() {
        context.habitalDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_DIGEST_HOUR = intPreferencesKey("digest_hour")
        private val KEY_DIGEST_MINUTE = intPreferencesKey("digest_minute")
        private val KEY_ACTIVE_CAMPAIGN_ID = stringPreferencesKey("active_campaign_id")
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_AVATAR_NAME = stringPreferencesKey("avatar_name")
        private val KEY_AVATAR_CLASS = stringPreferencesKey("avatar_class")
        private val KEY_EQUIPPED_WEAPON_ID = stringPreferencesKey("equipped_weapon_id")
        private val KEY_EQUIPPED_ARMOR_ID = stringPreferencesKey("equipped_armor_id")
        private val KEY_EQUIPPED_RELIC_ID = stringPreferencesKey("equipped_relic_id")
        private val KEY_AMBIENT_ENABLED = booleanPreferencesKey("ambient_enabled")
        private val KEY_AMBIENT_RAIN = floatPreferencesKey("ambient_rain")
        private val KEY_AMBIENT_WIND = floatPreferencesKey("ambient_wind")
        private val KEY_AMBIENT_CAMPFIRE = floatPreferencesKey("ambient_campfire")
        private val KEY_AMBIENT_CRICKETS = floatPreferencesKey("ambient_crickets")
        private val KEY_AMBIENT_WAVES = floatPreferencesKey("ambient_waves")
        private val KEY_AMBIENT_THUNDER = floatPreferencesKey("ambient_thunder")
        private val KEY_AMBIENT_STREAM = floatPreferencesKey("ambient_stream")
        private val KEY_AMBIENT_CHIMES = floatPreferencesKey("ambient_chimes")
    }
}
