package com.habital.app

import android.app.Application
import com.habital.app.data.audio.AmbientAudioEngine
import com.habital.app.data.backup.SafBackupManager
import com.habital.app.data.campaigns.AssetCampaignRepository
import com.habital.app.data.local.HabitalDatabase
import com.habital.app.data.notifications.ReminderScheduler
import com.habital.app.data.preferences.UserPreferences
import com.habital.app.data.repository.HabitRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HabitalApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: HabitalDatabase
        private set

    lateinit var campaignRepository: AssetCampaignRepository
        private set

    lateinit var userPreferences: UserPreferences
        private set

    lateinit var backupManager: SafBackupManager
        private set

    lateinit var reminderScheduler: ReminderScheduler
        private set

    lateinit var ambientAudioEngine: AmbientAudioEngine
        private set

    lateinit var habitRepository: HabitRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = HabitalDatabase.create(this)
        campaignRepository = AssetCampaignRepository(this)
        userPreferences = UserPreferences(this)
        backupManager = SafBackupManager(database)
        reminderScheduler = ReminderScheduler(this)
        ambientAudioEngine = AmbientAudioEngine()
        habitRepository = HabitRepository(
            database = database,
            campaignRepository = campaignRepository,
            backupManager = backupManager,
            userPreferences = userPreferences,
        )

        appScope.launch {
            habitRepository.ensureActiveCampaignInitialized()
        }
    }
}
