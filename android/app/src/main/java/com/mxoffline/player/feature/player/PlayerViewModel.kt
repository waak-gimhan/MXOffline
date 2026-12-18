package com.mxoffline.player.feature.player

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import com.mxoffline.player.core.database.dao.MediaDao
import com.mxoffline.player.core.database.dao.SeriesDao
import com.mxoffline.player.core.database.dao.WatchHistoryDao
import com.mxoffline.player.core.database.entity.SubtitleEntity
import com.mxoffline.player.core.database.entity.WatchHistoryEntity
import com.mxoffline.player.core.datastore.UserPreferencesRepository
import com.mxoffline.player.core.model.AspectRatioMode
import com.mxoffline.player.core.model.MediaType
import com.mxoffline.player.core.model.OrientationMode
import com.mxoffline.player.core.model.UserPreferences
import com.mxoffline.player.core.network.RemoteSubtitleDto
import com.mxoffline.player.core.player.MxPlayerController
import com.mxoffline.player.core.player.PlaybackProgressCalculator
import com.mxoffline.player.core.player.PlayerUiState
import com.mxoffline.player.core.player.TrackOption
import com.mxoffline.player.core.subtitle.LocalSubtitleRepository
import com.mxoffline.player.core.subtitle.OnlineSubtitleRepository
import com.mxoffline.player.core.subtitle.SubtitleCue
import com.mxoffline.player.core.subtitle.SubtitleParserAndValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.abs

@HiltViewModel
class PlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val mediaDao: MediaDao,
    private val seriesDao: SeriesDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val localSubtitleRepository: LocalSubtitleRepository,
    private val onlineSubtitleRepository: OnlineSubtitleRepository,
) : ViewModel() {

    private val initialMediaId: Long = checkNotNull(savedStateHandle["mediaFileId"])

    private val _uiState = MutableStateFlow(PlayerUiState(mediaFileId = initialMediaId))
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var currentPrefs: UserPreferences = UserPreferences()
    private var progressTickerJob: Job? = null
    private var subtitleObserverJob: Job? = null
    private var lastSavedPositionMs: Long = -1L
    private var activeExternalCues: List<SubtitleCue> = emptyList()

    private val controller: MxPlayerController = MxPlayerController(
        context = context,
        onStateChanged = { snapshot ->
            val currentExternalId = _uiState.value.activeExternalSubtitleId
            val effectiveCueText = computeExternalCueText(
                positionMs = snapshot.currentPositionMs,
                offsetMs = _uiState.value.subtitleSyncOffsetMs,
                activeExternalId = currentExternalId,
            )
            _uiState.update { state ->
                state.copy(
                    isPlaying = snapshot.isPlaying,
                    isBuffering = snapshot.isBuffering,
                    currentPositionMs = snapshot.currentPositionMs,
                    durationMs = if (snapshot.durationMs > 0L) snapshot.durationMs else state.durationMs,
                    bufferedPositionMs = snapshot.bufferedPositionMs,
                    audioTracks = snapshot.audioTracks,
                    subtitleTracks = snapshot.subtitleTracks,
                    subtitlesDisabled = snapshot.subtitlesDisabled && currentExternalId == null,
                    activeExternalCueText = effectiveCueText,
                )
            }
        },
        onPlaybackEnded = {
            viewModelScope.launch {
                persistProgress(force = true)
                val nextId = _uiState.value.nextEpisodeMediaId
                if (nextId != null && currentPrefs.autoPlayNextEpisode) {
                    loadMedia(nextId)
                } else {
                    _uiState.update { it.copy(isControlsVisible = true) }
                }
            }
        },
        onError = { message ->
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isBuffering = false,
                    errorMessage = message,
                    isControlsVisible = true,
                )
            }
        },
    )

    val exoPlayer: ExoPlayer
        get() = controller.player

    init {
        observeUserSubtitleStyles()
        loadMedia(initialMediaId)
        startProgressTicker()
    }

    private fun observeUserSubtitleStyles() {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                currentPrefs = prefs
                _uiState.update {
                    it.copy(
                        subtitleFontSizeSp = prefs.subtitleFontSizeSp,
                        subtitleBottomPaddingDp = prefs.subtitleBottomPaddingDp,
                        subtitleColorHex = prefs.subtitleColorHex,
                        subtitleBgOpacity = prefs.subtitleBgOpacity,
                    )
                }
            }
        }
    }

    fun loadMedia(mediaFileId: Long) {
        viewModelScope.launch {
            if (_uiState.value.mediaFileId != mediaFileId && _uiState.value.durationMs > 0L) {
                persistProgress(force = true)
            }

            activeExternalCues = emptyList()
            _uiState.update {
                it.copy(
                    mediaFileId = mediaFileId,
                    isLoading = true,
                    errorMessage = null,
                    resumedFromMs = null,
                    activeExternalSubtitleId = null,
                    activeExternalCueText = null,
                    subtitleSyncOffsetMs = 0L,
                    subtitleStatusMessage = null,
                )
            }

            currentPrefs = preferencesRepository.preferences.first()
            val media = mediaDao.findById(mediaFileId)
            if (media == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Media file was not found in local library.")
                }
                return@launch
            }

            observeSubtitlesForCurrentMedia(mediaFileId)

            val history = watchHistoryDao.getProgress(mediaFileId)
            val duration = media.durationMs
            val shouldResume = history != null && PlaybackProgressCalculator.shouldResumeFromPosition(
                savedPositionMs = history.lastPositionMs,
                durationMs = if (duration > 0L) duration else history.durationMs,
                isCompleted = history.isCompleted,
                resumeEnabled = currentPrefs.resumePlaybackEnabled,
            )
            val startPos = if (shouldResume) history!!.lastPositionMs else 0L

            val (prevId, nextId) = if (media.mediaType == MediaType.EPISODE) {
                val orderedIds = seriesDao.getOrderedSeriesMediaIdsForEpisode(mediaFileId)
                PlaybackProgressCalculator.findAdjacentEpisodeIds(orderedIds, mediaFileId)
            } else {
                null to null
            }

            val subtitleMeta = listOfNotNull(
                if (media.height > 0) "${media.height}p" else null,
                media.containerFormat,
                media.videoCodec,
                media.audioCodec,
            ).joinToString(" • ").ifBlank { null }

            _uiState.update {
                it.copy(
                    mediaFileId = media.id,
                    title = media.displayTitle,
                    subtitleLine = subtitleMeta,
                    isLoading = false,
                    durationMs = media.durationMs,
                    playbackSpeed = currentPrefs.defaultPlaybackSpeed,
                    orientationMode = currentPrefs.defaultOrientation,
                    previousEpisodeMediaId = prevId,
                    nextEpisodeMediaId = nextId,
                    resumedFromMs = if (startPos > 0L) startPos else null,
                )
            }

            lastSavedPositionMs = -1L
            controller.loadUri(
                uri = Uri.parse(media.contentUri),
                startPositionMs = startPos,
                playbackSpeed = currentPrefs.defaultPlaybackSpeed,
                defaultSubtitleLanguage = currentPrefs.defaultSubtitleLanguage,
            )
        }
    }

    private fun observeSubtitlesForCurrentMedia(mediaFileId: Long) {
        subtitleObserverJob?.cancel()
        subtitleObserverJob = viewModelScope.launch {
            localSubtitleRepository.observeSubtitlesForMedia(mediaFileId).collect { list ->
                _uiState.update { it.copy(externalSubtitles = list) }
                val activeId = _uiState.value.activeExternalSubtitleId
                if (activeId == null &&
                    list.isNotEmpty() &&
                    !currentPrefs.defaultSubtitleLanguage.equals("off", ignoreCase = true)
                ) {
                    val preferred = list.firstOrNull {
                        it.languageCode.equals(currentPrefs.defaultSubtitleLanguage, ignoreCase = true) || it.isDefault
                    }
                    if (preferred != null && _uiState.value.subtitleTracks.none { it.isSelected }) {
                        selectExternalSubtitle(preferred)
                    }
                }
            }
        }
    }

    fun importLocalSubtitle(uri: Uri) {
        val mediaId = _uiState.value.mediaFileId
        if (mediaId <= 0L) return
        viewModelScope.launch {
            val result = localSubtitleRepository.importFromUri(mediaFileId = mediaId, uri = uri)
            result.onSuccess { imported ->
                selectExternalSubtitle(imported)
                _uiState.update {
                    it.copy(subtitleStatusMessage = "Loaded ${imported.languageLabel}")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(subtitleStatusMessage = err.message ?: "Invalid subtitle file")
                }
            }
        }
    }

    fun selectExternalSubtitle(subtitle: SubtitleEntity) {
        viewModelScope.launch {
            val cues = localSubtitleRepository.loadCues(subtitle)
            activeExternalCues = cues
            controller.disableSubtitles()
            val cueText = computeExternalCueText(
                positionMs = controller.player.currentPosition.coerceAtLeast(0L),
                offsetMs = subtitle.syncOffsetMs,
                activeExternalId = subtitle.id,
            )
            _uiState.update {
                it.copy(
                    activeExternalSubtitleId = subtitle.id,
                    subtitleSyncOffsetMs = subtitle.syncOffsetMs,
                    activeExternalCueText = cueText,
                    subtitlesDisabled = false,
                )
            }
        }
    }

    fun deleteExternalSubtitle(subtitle: SubtitleEntity) {
        viewModelScope.launch {
            if (_uiState.value.activeExternalSubtitleId == subtitle.id) {
                activeExternalCues = emptyList()
                _uiState.update {
                    it.copy(
                        activeExternalSubtitleId = null,
                        activeExternalCueText = null,
                        subtitlesDisabled = true,
                    )
                }
            }
            localSubtitleRepository.deleteSubtitle(subtitle)
        }
    }

    fun adjustSubtitleOffset(deltaMs: Long) {
        val activeId = _uiState.value.activeExternalSubtitleId ?: return
        val newOffset = (_uiState.value.subtitleSyncOffsetMs + deltaMs).coerceIn(-30_000L, 30_000L)
        applySubtitleOffset(activeId, newOffset)
    }

    fun resetSubtitleOffset() {
        val activeId = _uiState.value.activeExternalSubtitleId ?: return
        applySubtitleOffset(activeId, 0L)
    }

    private fun applySubtitleOffset(subtitleId: Long, newOffsetMs: Long) {
        val cueText = computeExternalCueText(
            positionMs = controller.player.currentPosition.coerceAtLeast(0L),
            offsetMs = newOffsetMs,
            activeExternalId = subtitleId,
        )
        _uiState.update {
            it.copy(
                subtitleSyncOffsetMs = newOffsetMs,
                activeExternalCueText = cueText,
            )
        }
        viewModelScope.launch {
            localSubtitleRepository.updateSyncOffset(subtitleId, newOffsetMs)
        }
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

    fun clearSubtitleStatusMessage() {
        _uiState.update { it.copy(subtitleStatusMessage = null) }
    }

    fun searchOnlineSubtitles(query: String, languageCode: String?) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearchingOnlineSubtitles = true,
                    onlineSubtitleError = null,
                    onlineSubtitleResults = emptyList(),
                )
            }
            val result = onlineSubtitleRepository.searchSubtitles(
                query = query,
                languageCode = languageCode,
            )
            result.onSuccess { items ->
                _uiState.update {
                    it.copy(
                        isSearchingOnlineSubtitles = false,
                        onlineSubtitleResults = items,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSearchingOnlineSubtitles = false,
                        onlineSubtitleError = err.message ?: "Unable to reach companion website. Offline playback continues normally.",
                    )
                }
            }
        }
    }

    fun downloadAndAttachOnlineSubtitle(remote: RemoteSubtitleDto, onDone: () -> Unit = {}) {
        val mediaId = _uiState.value.mediaFileId
        if (mediaId <= 0L) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingOnlineSubtitles = true, onlineSubtitleError = null) }
            val result = onlineSubtitleRepository.downloadAndAttachSubtitle(mediaId, remote)
            result.onSuccess { saved ->
                _uiState.update {
                    it.copy(
                        isSearchingOnlineSubtitles = false,
                        subtitleStatusMessage = "Downloaded ${saved.languageLabel}",
                    )
                }
                selectExternalSubtitle(saved)
                onDone()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSearchingOnlineSubtitles = false,
                        onlineSubtitleError = err.message ?: "Subtitle download failed.",
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        controller.togglePlayPause()
        viewModelScope.launch { persistProgress(force = true) }
    }

    fun pausePlayback() {
        if (controller.player.isPlaying) {
            controller.player.pause()
        }
        viewModelScope.launch { persistProgress(force = true) }
    }

    fun seekTo(positionMs: Long) {
        controller.seekTo(positionMs)
        viewModelScope.launch { persistProgress(force = true) }
    }

    fun seekBy(deltaMs: Long) {
        controller.seekBy(deltaMs)
    }

    fun restartFromBeginning() {
        _uiState.update { it.copy(resumedFromMs = null) }
        seekTo(0L)
    }

    fun dismissResumeChip() {
        _uiState.update { it.copy(resumedFromMs = null) }
    }

    fun setPlaybackSpeed(speed: Float) {
        controller.setPlaybackSpeed(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        _uiState.update { it.copy(aspectRatioMode = mode) }
    }

    fun cycleOrientation() {
        val modes = OrientationMode.entries
        val next = modes[(modes.indexOf(_uiState.value.orientationMode) + 1) % modes.size]
        _uiState.update { it.copy(orientationMode = next) }
    }

    fun toggleLock() {
        _uiState.update { state ->
            val nowLocked = !state.isLocked
            state.copy(isLocked = nowLocked, isControlsVisible = !nowLocked)
        }
    }

    fun setControlsVisible(visible: Boolean) {
        _uiState.update { it.copy(isControlsVisible = visible) }
    }

    fun toggleControlsVisible() {
        _uiState.update { it.copy(isControlsVisible = !it.isControlsVisible) }
    }

    fun selectAudioTrack(option: TrackOption) {
        controller.selectTrack(C.TRACK_TYPE_AUDIO, option)
    }

    fun selectSubtitleTrack(option: TrackOption) {
        activeExternalCues = emptyList()
        _uiState.update {
            it.copy(
                activeExternalSubtitleId = null,
                activeExternalCueText = null,
                subtitlesDisabled = false,
            )
        }
        controller.selectTrack(C.TRACK_TYPE_TEXT, option)
    }

    fun disableSubtitles() {
        activeExternalCues = emptyList()
        _uiState.update {
            it.copy(
                activeExternalSubtitleId = null,
                activeExternalCueText = null,
                subtitlesDisabled = true,
            )
        }
        controller.disableSubtitles()
    }

    fun playNextEpisode() {
        _uiState.value.nextEpisodeMediaId?.let { loadMedia(it) }
    }

    fun playPreviousEpisode() {
        _uiState.value.previousEpisodeMediaId?.let { loadMedia(it) }
    }

    fun retry() {
        loadMedia(_uiState.value.mediaFileId)
    }

    private fun computeExternalCueText(
        positionMs: Long,
        offsetMs: Long,
        activeExternalId: Long?,
    ): String? {
        if (activeExternalId == null) return null
        return SubtitleParserAndValidator.findActiveCueText(
            cues = activeExternalCues,
            playbackPositionMs = positionMs,
            syncOffsetMs = offsetMs,
        )
    }

    private fun startProgressTicker() {
        progressTickerJob?.cancel()
        progressTickerJob = viewModelScope.launch {
            while (true) {
                val hasExternalSub = _uiState.value.activeExternalSubtitleId != null
                delay(if (hasExternalSub) 100L else 500L)
                if (controller.player.isPlaying) {
                    controller.refreshSnapshot()
                    persistProgress(force = false)
                }
            }
        }
    }

    private suspend fun persistProgress(force: Boolean) {
        val state = _uiState.value
        val mediaId = state.mediaFileId
        if (mediaId <= 0L) return
        val pos = controller.player.currentPosition.coerceAtLeast(0L)
        val dur = controller.player.duration.takeIf { it > 0L } ?: state.durationMs
        if (dur <= 0L) return
        if (!force && abs(pos - lastSavedPositionMs) < 2_000L) return

        lastSavedPositionMs = pos
        val percent = PlaybackProgressCalculator.computeProgressPercent(pos, dur)
        val completed = PlaybackProgressCalculator.isPlaybackCompleted(pos, dur)
        watchHistoryDao.upsertProgress(
            WatchHistoryEntity(
                mediaFileId = mediaId,
                lastPositionMs = pos,
                durationMs = dur,
                progressPercent = percent,
                isCompleted = completed,
                lastPlayedAt = System.currentTimeMillis(),
            ),
        )
    }

    override fun onCleared() {
        progressTickerJob?.cancel()
        subtitleObserverJob?.cancel()
        val mediaId = _uiState.value.mediaFileId
        val pos = controller.player.currentPosition.coerceAtLeast(0L)
        val dur = controller.player.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
        if (mediaId > 0L && dur > 0L) {
            kotlinx.coroutines.runBlocking {
                watchHistoryDao.upsertProgress(
                    WatchHistoryEntity(
                        mediaFileId = mediaId,
                        lastPositionMs = pos,
                        durationMs = dur,
                        progressPercent = PlaybackProgressCalculator.computeProgressPercent(pos, dur),
                        isCompleted = PlaybackProgressCalculator.isPlaybackCompleted(pos, dur),
                        lastPlayedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
        controller.release()
        super.onCleared()
    }
}
