package com.habital.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.habital.app.data.preferences.UserPreferencesData
import com.habital.app.ui.HabitalApp
import com.habital.app.ui.theme.HabitalTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as HabitalApplication
        setContent {
            val prefs by app.userPreferences.preferences.collectAsState(
                initial = UserPreferencesData(),
            )
            HabitalTheme(themeMode = prefs.themeMode) {
                HabitalApp(app = app)
            }
        }
    }
}
