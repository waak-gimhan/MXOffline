package com.mxoffline.player.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mxoffline.player.core.datastore.UserPreferencesRepository
import com.mxoffline.player.core.model.OrientationMode
import com.mxoffline.player.core.model.ThemeMode
import com.mxoffline.player.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<UserPreferences> = preferencesRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDefaultSpeed(speed: Float) {
        viewModelScope.launch { preferencesRepository.setDefaultPlaybackSpeed(speed) }
    }

    fun setDefaultOrientation(orientation: OrientationMode) {
        viewModelScope.launch { preferencesRepository.setDefaultOrientation(orientation) }
    }

    fun setDefaultSubtitleLanguage(code: String) {
        viewModelScope.launch { preferencesRepository.setDefaultSubtitleLanguage(code) }
    }

    fun setSubtitleFontSize(sizeSp: Float) {
        viewModelScope.launch { preferencesRepository.setSubtitleFontSize(sizeSp) }
    }

    fun setAutoPlayNextEpisode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoPlayNextEpisode(enabled) }
    }

    fun setResumePlayback(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setResumePlaybackEnabled(enabled) }
    }
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
            )
        }

        item {
            SettingsCard(title = "Appearance") {
                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = {
                                Text(
                                    mode.name.lowercase()
                                        .replaceFirstChar { it.titlecase(Locale.US) },
                                )
                            },
                        )
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Playback Preferences") {
                SettingsToggleRow(
                    title = "Resume from last position",
                    subtitle = "Continue movies and episodes where you stopped",
                    checked = prefs.resumePlaybackEnabled,
                    onCheckedChange = viewModel::setResumePlayback,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Auto-play next episode",
                    subtitle = "Automatically advance within the current season",
                    checked = prefs.autoPlayNextEpisode,
                    onCheckedChange = viewModel::setAutoPlayNextEpisode,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Default Speed: ${String.format(Locale.US, "%.2fx", prefs.defaultPlaybackSpeed)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = prefs.defaultPlaybackSpeed,
                    onValueChange = viewModel::setDefaultSpeed,
                    valueRange = 0.5f..2.5f,
                    steps = 7,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Preferred Orientation",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrientationMode.entries.forEach { orientation ->
                        FilterChip(
                            selected = prefs.defaultOrientation == orientation,
                            onClick = { viewModel.setDefaultOrientation(orientation) },
                            label = { Text(orientation.label) },
                        )
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Subtitles") {
                Text(
                    text = "Default Subtitle Language",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("en" to "English", "es" to "Spanish", "fr" to "French", "off" to "Off")
                        .forEach { (code, label) ->
                            FilterChip(
                                selected = prefs.defaultSubtitleLanguage == code,
                                onClick = { viewModel.setDefaultSubtitleLanguage(code) },
                                label = { Text(label) },
                            )
                        }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Subtitle Size: ${prefs.subtitleFontSizeSp.toInt()} sp",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = prefs.subtitleFontSizeSp,
                    onValueChange = viewModel::setSubtitleFontSize,
                    valueRange = 12f..32f,
                )
            }
        }

        item {
            SettingsCard(title = "Offline Privacy") {
                Text(
                    text = "All media indexing, thumbnails, and playback history stay on your device. Personal video files are never uploaded.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
