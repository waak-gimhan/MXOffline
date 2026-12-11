package com.mxoffline.player.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mxoffline.player.core.database.entity.EpisodeEntity
import com.mxoffline.player.core.database.entity.SeasonEntity
import com.mxoffline.player.core.database.entity.TvSeriesEntity
import kotlinx.coroutines.flow.Flow

data class SeriesSummaryRow(
    val seriesId: Long,
    val title: String,
    val description: String?,
    val posterPath: String?,
    val seasonCount: Int,
    val episodeCount: Int,
)

data class EpisodeDetailRow(
    val episodeId: Long,
    val mediaFileId: Long,
    val contentUri: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val description: String?,
    val thumbnailPath: String?,
    val durationMs: Long,
    val progressPercent: Float?,
    val isCompleted: Boolean?,
)

@Dao
interface SeriesDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeries(series: TvSeriesEntity): Long

    @Update
    suspend fun updateSeries(series: TvSeriesEntity)

    @Query("SELECT * FROM tv_series WHERE normalizedTitle = :normalizedTitle LIMIT 1")
    suspend fun findSeriesByNormalizedTitle(normalizedTitle: String): TvSeriesEntity?

    @Query("SELECT * FROM tv_series WHERE id = :seriesId LIMIT 1")
    fun observeSeriesById(seriesId: Long): Flow<TvSeriesEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeason(season: SeasonEntity): Long

    @Query("SELECT * FROM seasons WHERE seriesId = :seriesId AND seasonNumber = :seasonNumber LIMIT 1")
    suspend fun findSeason(seriesId: Long, seasonNumber: Int): SeasonEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEpisode(episode: EpisodeEntity): Long

    @Update
    suspend fun updateEpisode(episode: EpisodeEntity)

    @Query(
        """
        SELECT ts.id AS seriesId,
               ts.title,
               ts.description,
               ts.posterPath,
               COUNT(DISTINCT s.id) AS seasonCount,
               COUNT(DISTINCT e.id) AS episodeCount
        FROM tv_series ts
        LEFT JOIN seasons s ON s.seriesId = ts.id
        LEFT JOIN episodes e ON e.seasonId = s.id
        LEFT JOIN media_files mf ON mf.id = e.mediaFileId AND mf.isAvailable = 1
        GROUP BY ts.id
        ORDER BY ts.title ASC
        """,
    )
    fun observeSeriesSummaries(): Flow<List<SeriesSummaryRow>>

    @Query(
        """
        SELECT e.id AS episodeId,
               e.mediaFileId,
               mf.contentUri,
               s.seasonNumber,
               e.episodeNumber,
               e.title,
               e.description,
               COALESCE(e.customThumbnailPath, mf.thumbnailPath) AS thumbnailPath,
               mf.durationMs,
               wh.progressPercent,
               wh.isCompleted
        FROM episodes e
        INNER JOIN seasons s ON s.id = e.seasonId
        INNER JOIN media_files mf ON mf.id = e.mediaFileId
        LEFT JOIN watch_history wh ON wh.mediaFileId = mf.id
        WHERE s.seriesId = :seriesId AND mf.isAvailable = 1
        ORDER BY s.seasonNumber ASC, e.episodeNumber ASC
        """,
    )
    fun observeEpisodesForSeries(seriesId: Long): Flow<List<EpisodeDetailRow>>
}
