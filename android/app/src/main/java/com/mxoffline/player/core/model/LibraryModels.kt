package com.mxoffline.player.core.model

data class MediaCardItem(
    val mediaFileId: Long,
    val contentUri: String,
    val title: String,
    val subtitle: String? = null,
    val thumbnailPath: String? = null,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val progressPercent: Float = 0f,
    val isFavorite: Boolean = false,
    val mediaType: MediaType = MediaType.OTHER,
    val resolutionLabel: String? = null,
    val dateAdded: Long = 0L,
)

data class SeriesSummary(
    val seriesId: Long,
    val title: String,
    val description: String?,
    val posterPath: String?,
    val seasonCount: Int,
    val episodeCount: Int,
)

data class EpisodeItem(
    val episodeId: Long,
    val mediaFileId: Long,
    val contentUri: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val description: String?,
    val thumbnailPath: String?,
    val durationMs: Long,
    val progressPercent: Float,
    val isCompleted: Boolean,
)

data class PlaylistSummary(
    val playlistId: Long,
    val name: String,
    val description: String?,
    val itemCount: Int,
    val isSmartCollection: Boolean,
)

data class WatchedFolderItem(
    val treeUri: String,
    val displayName: String,
    val lastScannedAt: Long,
    val autoScanEnabled: Boolean,
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultPlaybackSpeed: Float = 1.0f,
    val defaultOrientation: OrientationMode = OrientationMode.AUTO,
    val defaultSubtitleLanguage: String = "en",
    val subtitleFontSizeSp: Float = 18f,
    val subtitleBottomPaddingDp: Int = 32,
    val subtitleColorHex: Long = 0xFFFFFFFF,
    val subtitleBgOpacity: Float = 0.45f,
    val autoPlayNextEpisode: Boolean = true,
    val resumePlaybackEnabled: Boolean = true,
)
