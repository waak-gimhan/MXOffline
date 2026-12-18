package com.mxoffline.player.core.data

import com.mxoffline.player.core.database.dao.EpisodeDetailRow
import com.mxoffline.player.core.database.dao.MediaCardRow
import com.mxoffline.player.core.database.dao.MediaDao
import com.mxoffline.player.core.database.dao.PlaylistDao
import com.mxoffline.player.core.database.dao.PlaylistSummaryRow
import com.mxoffline.player.core.database.dao.SeriesDao
import com.mxoffline.player.core.database.dao.SeriesSummaryRow
import com.mxoffline.player.core.database.dao.WatchedFolderDao
import com.mxoffline.player.core.database.entity.EpisodeEntity
import com.mxoffline.player.core.database.entity.FavoriteEntity
import com.mxoffline.player.core.database.entity.MovieEntity
import com.mxoffline.player.core.database.entity.PlaylistEntity
import com.mxoffline.player.core.database.entity.PlaylistMediaCrossRef
import com.mxoffline.player.core.database.entity.SeasonEntity
import com.mxoffline.player.core.database.entity.TvSeriesEntity
import com.mxoffline.player.core.database.entity.WatchedFolderEntity
import com.mxoffline.player.core.media.MediaFilenameParser
import com.mxoffline.player.core.model.EpisodeItem
import com.mxoffline.player.core.model.MediaCardItem
import com.mxoffline.player.core.model.MediaType
import com.mxoffline.player.core.model.PlaylistSummary
import com.mxoffline.player.core.model.SeriesSummary
import com.mxoffline.player.core.model.WatchedFolderItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale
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

    fun observeAllAvailableMedia(): Flow<List<MediaCardItem>> =
        mediaDao.observeAllAvailableMedia().map { rows -> rows.map { it.toDomain() } }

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

    suspend fun addMediaToPlaylist(playlistId: Long, mediaFileId: Long) {
        playlistDao.addMediaToPlaylist(
            PlaylistMediaCrossRef(
                playlistId = playlistId,
                mediaFileId = mediaFileId,
                sortOrder = 0,
            ),
        )
    }

    suspend fun removeMediaFromPlaylist(playlistId: Long, mediaFileId: Long) {
        playlistDao.removeMediaFromPlaylist(playlistId, mediaFileId)
    }

    suspend fun updateMovieMetadata(
        mediaFileId: Long,
        title: String,
        year: Int?,
        description: String?,
    ) {
        val cleanTitle = title.trim().ifBlank { return }
        val media = mediaDao.findById(mediaFileId) ?: return
        mediaDao.updateMediaFile(media.copy(displayTitle = cleanTitle, mediaType = MediaType.MOVIE))
        seriesDao.deleteEpisodeByMediaFileId(mediaFileId)
        seriesDao.deleteEmptySeasons()
        seriesDao.deleteEmptySeries()

        val existingMovie = mediaDao.findMovieByMediaFileId(mediaFileId)
        mediaDao.upsertMovie(
            MovieEntity(
                id = existingMovie?.id ?: 0L,
                mediaFileId = mediaFileId,
                title = cleanTitle,
                year = year,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                posterPath = existingMovie?.posterPath,
                customThumbnailPath = existingMovie?.customThumbnailPath,
                isUserEdited = true,
            ),
        )
    }

    suspend fun updateEpisodeMetadata(
        episodeId: Long,
        seriesTitle: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String,
        description: String?,
    ) {
        val existingEp = seriesDao.findEpisodeById(episodeId) ?: return
        val cleanSeries = seriesTitle.trim().ifBlank { return }
        val cleanEpTitle = episodeTitle.trim().ifBlank { "Episode $episodeNumber" }
        val safeSeason = seasonNumber.coerceAtLeast(1)
        val safeEpisode = episodeNumber.coerceAtLeast(1)
        val normalized = MediaFilenameParser.normalizeTitle(cleanSeries)

        val targetSeriesId = seriesDao.findSeriesByNormalizedTitle(normalized)?.id
            ?: seriesDao.insertSeries(
                TvSeriesEntity(
                    title = cleanSeries,
                    normalizedTitle = normalized,
                    dateAdded = System.currentTimeMillis(),
                ),
            ).let { id ->
                if (id != -1L) id else seriesDao.findSeriesByNormalizedTitle(normalized)!!.id
            }

        val targetSeasonId = seriesDao.findSeason(targetSeriesId, safeSeason)?.id
            ?: seriesDao.insertSeason(
                SeasonEntity(
                    seriesId = targetSeriesId,
                    seasonNumber = safeSeason,
                    title = "Season $safeSeason",
                ),
            ).let { id ->
                if (id != -1L) id else seriesDao.findSeason(targetSeriesId, safeSeason)!!.id
            }

        seriesDao.updateEpisode(
            existingEp.copy(
                seasonId = targetSeasonId,
                episodeNumber = safeEpisode,
                title = cleanEpTitle,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                isUserEdited = true,
            ),
        )
        mediaDao.findById(existingEp.mediaFileId)?.let { mf ->
            mediaDao.updateMediaFile(
                mf.copy(
                    displayTitle = "$cleanSeries S%02dE%02d".format(Locale.US, safeSeason, safeEpisode),
                    mediaType = MediaType.EPISODE,
                ),
            )
        }
        seriesDao.deleteEmptySeasons()
        seriesDao.deleteEmptySeries()
    }

    suspend fun reclassifyAsEpisode(
        mediaFileId: Long,
        seriesTitle: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String,
    ) {
        val cleanSeries = seriesTitle.trim().ifBlank { return }
        val safeSeason = seasonNumber.coerceAtLeast(1)
        val safeEpisode = episodeNumber.coerceAtLeast(1)
        val cleanEpTitle = episodeTitle.trim().ifBlank { "Episode $safeEpisode" }
        val normalized = MediaFilenameParser.normalizeTitle(cleanSeries)

        mediaDao.deleteMovieByMediaFileId(mediaFileId)
        val targetSeriesId = seriesDao.findSeriesByNormalizedTitle(normalized)?.id
            ?: seriesDao.insertSeries(
                TvSeriesEntity(
                    title = cleanSeries,
                    normalizedTitle = normalized,
                    dateAdded = System.currentTimeMillis(),
                ),
            ).let { id ->
                if (id != -1L) id else seriesDao.findSeriesByNormalizedTitle(normalized)!!.id
            }
        val targetSeasonId = seriesDao.findSeason(targetSeriesId, safeSeason)?.id
            ?: seriesDao.insertSeason(
                SeasonEntity(
                    seriesId = targetSeriesId,
                    seasonNumber = safeSeason,
                    title = "Season $safeSeason",
                ),
            ).let { id ->
                if (id != -1L) id else seriesDao.findSeason(targetSeriesId, safeSeason)!!.id
            }

        seriesDao.upsertEpisode(
            EpisodeEntity(
                mediaFileId = mediaFileId,
                seasonId = targetSeasonId,
                episodeNumber = safeEpisode,
                title = cleanEpTitle,
                isUserEdited = true,
            ),
        )
        mediaDao.findById(mediaFileId)?.let { mf ->
            mediaDao.updateMediaFile(
                mf.copy(
                    displayTitle = "$cleanSeries S%02dE%02d".format(Locale.US, safeSeason, safeEpisode),
                    mediaType = MediaType.EPISODE,
                ),
            )
        }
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
