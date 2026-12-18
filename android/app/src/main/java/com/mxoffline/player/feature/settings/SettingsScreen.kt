package com.mxoffline.player.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mxoffline.player.core.datastore.CompanionSessionState
import com.mxoffline.player.core.datastore.UserPreferencesRepository
import com.mxoffline.player.core.model.OrientationMode
import com.mxoffline.player.core.model.ThemeMode
import com.mxoffline.player.core.model.UserPreferences
import com.mxoffline.player.core.network.CompanionAccountRepository
import com.mxoffline.player.core.network.WatchlistItemDto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val companionAccountRepository: CompanionAccountRepository,
) : ViewModel() {

    val uiState: StateFlow<UserPreferences> = preferencesRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences(),
    )

    val companionSession: StateFlow<CompanionSessionState> = companionAccountRepository.session

    private val _companionMessage = MutableStateFlow<String?>(null)
    val companionMessage: StateFlow<String?> = _companionMessage.asStateFlow()

    private val _watchlist = MutableStateFlow<List<WatchlistItemDto>>(emptyList())
    val watchlist: StateFlow<List<WatchlistItemDto>> = _watchlist.asStateFlow()

    fun updateServerUrl(url: String) {
        companionAccountRepository.updateServerUrl(url)
        _companionMessage.value = "Saved companion server URL."
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            companionAccountRepository.login(email, password)
                .onSuccess {
                    _companionMessage.value = "Signed in."
                    syncWatchlist()
                }
                .onFailure { _companionMessage.value = it.message ?: "Sign in failed." }
        }
    }

    fun register(email: String, password: String, displayName: String) {
        viewModelScope.launch {
            companionAccountRepository.register(email, password, displayName)
                .onSuccess {
                    _companionMessage.value = "Account created."
                    syncWatchlist()
                }
                .onFailure { _companionMessage.value = it.message ?: "Registration failed." }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            companionAccountRepository.logout()
            _watchlist.value = emptyList()
            _companionMessage.value = "Signed out."
        }
    }

    fun syncWatchlist() {
        viewModelScope.launch {
            companionAccountRepository.fetchWatchlist()
                .onSuccess { items ->
                    _watchlist.value = items
                    _companionMessage.value = "Synced ${items.size} watchlist item(s)."
                }
                .onFailure { _companionMessage.value = it.message ?: "Watchlist sync failed." }
        }
    }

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

    fun setSubtitleBottomPadding(paddingDp: Int) {
        viewModelScope.launch { preferencesRepository.setSubtitleBottomPadding(paddingDp) }
    }

    fun setSubtitleColorHex(colorHex: Long) {
        viewModelScope.launch { preferencesRepository.setSubtitleColorHex(colorHex) }
    }

    fun setSubtitleBgOpacity(opacity: Float) {
        viewModelScope.launch { preferencesRepository.setSubtitleBgOpacity(opacity) }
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
    val session by viewModel.companionSession.collectAsStateWithLifecycle()
    val companionMsg by viewModel.companionMessage.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()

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
                Text(
                    text = "Bottom Position: ${prefs.subtitleBottomPaddingDp} dp",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = prefs.subtitleBottomPaddingDp.toFloat(),
                    onValueChange = { viewModel.setSubtitleBottomPadding(it.roundToInt()) },
                    valueRange = 12f..120f,
                )
                Text(
                    text = "Background Opacity: ${(prefs.subtitleBgOpacity * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = prefs.subtitleBgOpacity,
                    onValueChange = viewModel::setSubtitleBgOpacity,
                    valueRange = 0f..0.85f,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Default Subtitle Color",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0xFFFFFFFFL, 0xFFFFEB3BL, 0xFF00E5FFL, 0xFF81C784L).forEach { hex ->
                        val selected = prefs.subtitleColorHex == hex
                        Surface(
                            color = Color(hex),
                            shape = CircleShape,
                            border = if (selected) {
                                BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                BorderStroke(1.dp, Color.Gray)
                            },
                            modifier = Modifier
                                .size(30.dp)
                                .clickable { viewModel.setSubtitleColorHex(hex) },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (selected) {
                                    Text("✓", color = Color.Black, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Companion Website & Watchlist Sync") {
                var serverUrl by remember(session.serverBaseUrl) { mutableStateOf(session.serverBaseUrl) }
                var email by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var displayName by remember { mutableStateOf("") }
                var registerMode by remember { mutableStateOf(false) }

                Text(
                    text = "Optional online server for subtitle discovery and watchlist sync. Local playback always works offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("Companion Server URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { viewModel.updateServerUrl(serverUrl) }) {
                    Text("Save Server URL")
                }

                Spacer(modifier = Modifier.height(12.dp))
                if (!session.isSignedIn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !registerMode,
                            onClick = { registerMode = false },
                            label = { Text("Sign In") },
                        )
                        FilterChip(
                            selected = registerMode,
                            onClick = { registerMode = true },
                            label = { Text("Register") },
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (registerMode) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (registerMode) {
                                viewModel.register(email, password, displayName)
                            } else {
                                viewModel.signIn(email, password)
                            }
                        },
                        enabled = email.isNotBlank() && password.length >= 8 && (!registerMode || displayName.isNotBlank()),
                    ) {
                        Text(if (registerMode) "Create Companion Account" else "Sign In")
                    }
                } else {
                    Text(
                        text = "Signed in as ${session.userDisplayName ?: session.userEmail.orEmpty()}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = viewModel::syncWatchlist) {
                            Text("Sync Watchlist")
                        }
                        OutlinedButton(onClick = viewModel::signOut) {
                            Text("Sign Out")
                        }
                    }
                    if (watchlist.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        watchlist.take(5).forEach { item ->
                            Text(
                                text = "• ${item.title} (${item.status})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                companionMsg?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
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
