package com.mxoffline.player.core.data

import com.mxoffline.player.core.database.dao.EpisodeDetailRow
import com.mxoffline.player.core.database.dao.MediaCardRow
import com.mxoffline.player.core.database.dao.MediaDao
import com.mxoffline.player.core.database.dao.PlaylistDao
import com.mxoffline.player.core.database.dao.PlaylistSummaryRow
import com.mxoffline.player.core.database.dao.SeriesDao
import com.mxoffline.player.core.database.dao.SeriesSummaryRow
import com.mxoffline.player.core.database.dao.WatchedFolderDao
import com.mxoffline.player.core.database.entity.FavoriteEntity
import com.mxoffline.player.core.database.entity.PlaylistEntity
import com.mxoffline.player.core.database.entity.WatchedFolderEntity
import com.mxoffline.player.core.model.EpisodeItem
import com.mxoffline.player.core.model.MediaCardItem
import com.mxoffline.player.core.model.PlaylistSummary
import com.mxoffline.player.core.model.SeriesSummary
import com.mxoffline.player.core.model.WatchedFolderItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaLibraryRepository @Inject constructor(
    private val mediaDao: MediaDao,
    private val seriesDao: SeriesDao,
    private val playlistDao: PlaylistDao,
    private val watchedFolderDao: WatchedFolderDao,
) {
    fun observeContinueWatching(limit: Int = 20): Flow<List<MediaCardItem>> =
        mediaDao.observeContinueWatching(limit).map { rows -> rows.map { it.toDomain() } }

    fun observeRecentlyAdded(limit: Int = 20): Flow<List<MediaCardItem>> =
        mediaDao.observeRecentlyAdded(limit).map { rows -> rows.map { it.toDomain() } }

    fun observeRecentlyPlayed(limit: Int = 20): Flow<List<MediaCardItem>> =
        mediaDao.observeRecentlyPlayed(limit).map { rows -> rows.map { it.toDomain() } }

    fun observeMovies(): Flow<List<MediaCardItem>> =
        mediaDao.observeMovies().map { rows -> rows.map { it.toDomain() } }

    fun observeFavorites(): Flow<List<MediaCardItem>> =
        mediaDao.observeFavorites().map { rows -> rows.map { it.toDomain() } }

    fun searchMedia(query: String): Flow<List<MediaCardItem>> =
        mediaDao.searchMedia(query).map { rows -> rows.map { it.toDomain() } }

    fun observeSeries(): Flow<List<SeriesSummary>> =
        seriesDao.observeSeriesSummaries().map { rows -> rows.map { it.toDomain() } }

    fun observeSeriesTitle(seriesId: Long): Flow<String?> =
        seriesDao.observeSeriesById(seriesId).map { it?.title }

    fun observeEpisodesForSeries(seriesId: Long): Flow<List<EpisodeItem>> =
        seriesDao.observeEpisodesForSeries(seriesId).map { rows -> rows.map { it.toDomain() } }

    fun observePlaylists(): Flow<List<PlaylistSummary>> =
        playlistDao.observePlaylists().map { rows -> rows.map { it.toDomain() } }

    fun observePlaylistMedia(playlistId: Long): Flow<List<MediaCardItem>> =
        playlistDao.observePlaylistMedia(playlistId).map { rows -> rows.map { it.toDomain() } }

    fun observeWatchedFolders(): Flow<List<WatchedFolderItem>> =
        watchedFolderDao.observeFolders().map { rows ->
            rows.map {
                WatchedFolderItem(
                    treeUri = it.treeUri,
                    displayName = it.displayName,
                    lastScannedAt = it.lastScannedAt,
                    autoScanEnabled = it.autoScanEnabled,
                )
            }
        }

    fun observeTotalMediaCount(): Flow<Int> = mediaDao.observeTotalAvailableCount()

    fun observeUnavailableCount(): Flow<Int> = mediaDao.observeUnavailableCount()

    suspend fun toggleFavorite(mediaFileId: Long) {
        if (mediaDao.isFavorite(mediaFileId)) {
            mediaDao.removeFavorite(mediaFileId)
        } else {
            mediaDao.addFavorite(
                FavoriteEntity(
                    mediaFileId = mediaFileId,
                    addedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun createPlaylist(name: String, description: String? = null): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Playlist name cannot be blank" }
        return playlistDao.insertPlaylist(
            PlaylistEntity(
                name = trimmed,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                createdAt = System.currentTimeMillis(),
                isSmartCollection = false,
            ),
        )
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addWatchedFolder(treeUri: String, displayName: String) {
        watchedFolderDao.upsertFolder(
            WatchedFolderEntity(
                treeUri = treeUri,
                displayName = displayName,
                lastScannedAt = 0L,
                autoScanEnabled = true,
            ),
        )
    }

    suspend fun removeWatchedFolder(treeUri: String) {
        watchedFolderDao.deleteFolder(treeUri)
    }

    suspend fun removeUnavailableFiles(): Int = mediaDao.deleteUnavailable()
}

private fun MediaCardRow.toDomain(): MediaCardItem {
    val resolution = if (width > 0 && height > 0) "${height}p" else null
    return MediaCardItem(
        mediaFileId = mediaFileId,
        contentUri = contentUri,
        title = title,
        subtitle = subtitle,
        thumbnailPath = thumbnailPath,
        durationMs = durationMs,
        lastPositionMs = lastPositionMs ?: 0L,
        progressPercent = progressPercent ?: 0f,
        isFavorite = isFavorite,
        mediaType = mediaType,
        resolutionLabel = resolution,
        dateAdded = dateAdded,
    )
}

private fun SeriesSummaryRow.toDomain(): SeriesSummary = SeriesSummary(
    seriesId = seriesId,
    title = title,
    description = description,
    posterPath = posterPath,
    seasonCount = seasonCount,
    episodeCount = episodeCount,
)

private fun EpisodeDetailRow.toDomain(): EpisodeItem = EpisodeItem(
    episodeId = episodeId,
    mediaFileId = mediaFileId,
    contentUri = contentUri,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    title = title,
    description = description,
    thumbnailPath = thumbnailPath,
    durationMs = durationMs,
    progressPercent = progressPercent ?: 0f,
    isCompleted = isCompleted ?: false,
)

private fun PlaylistSummaryRow.toDomain(): PlaylistSummary = PlaylistSummary(
    playlistId = playlistId,
    name = name,
    description = description,
    itemCount = itemCount,
    isSmartCollection = isSmartCollection,
)
