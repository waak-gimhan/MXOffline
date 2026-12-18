package com.mxoffline.player.core.player

import com.mxoffline.player.core.database.entity.SubtitleEntity
import com.mxoffline.player.core.model.AspectRatioMode
import com.mxoffline.player.core.model.OrientationMode
import com.mxoffline.player.core.network.RemoteSubtitleDto

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?,
    val codec: String?,
    val isSelected: Boolean,
)

data class PlayerUiState(
    val mediaFileId: Long = 0L,
    val title: String = "",
    val subtitleLine: String? = null,
    val isLoading: Boolean = true,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val isLocked: Boolean = false,
    val isControlsVisible: Boolean = true,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val subtitlesDisabled: Boolean = false,
    val externalSubtitles: List<SubtitleEntity> = emptyList(),
    val activeExternalSubtitleId: Long? = null,
    val activeExternalCueText: String? = null,
    val subtitleSyncOffsetMs: Long = 0L,
    val subtitleFontSizeSp: Float = 18f,
    val subtitleBottomPaddingDp: Int = 32,
    val subtitleColorHex: Long = 0xFFFFFFFF,
    val subtitleBgOpacity: Float = 0.45f,
    val subtitleStatusMessage: String? = null,
    val isSearchingOnlineSubtitles: Boolean = false,
    val onlineSubtitleResults: List<RemoteSubtitleDto> = emptyList(),
    val onlineSubtitleError: String? = null,
    val previousEpisodeMediaId: Long? = null,
    val nextEpisodeMediaId: Long? = null,
    val resumedFromMs: Long? = null,
    val errorMessage: String? = null,
)
