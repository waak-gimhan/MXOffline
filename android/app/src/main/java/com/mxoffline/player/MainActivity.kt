package com.mxoffline.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mxoffline.player.core.datastore.UserPreferencesRepository
import com.mxoffline.player.core.model.UserPreferences
import com.mxoffline.player.core.ui.theme.MxOfflineTheme
import com.mxoffline.player.navigation.MxOfflineAppShell
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by userPreferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())

            MxOfflineTheme(themeMode = prefs.themeMode) {
                MxOfflineAppShell()
            }
        }
    }
}
