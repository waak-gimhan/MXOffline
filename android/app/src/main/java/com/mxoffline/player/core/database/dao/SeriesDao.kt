package com.mxoffline.player.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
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

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEpisode(episode: EpisodeEntity): Long

    @Query("SELECT * FROM episodes WHERE mediaFileId = :mediaFileId LIMIT 1")
    suspend fun findEpisodeByMediaFileId(mediaFileId: Long): EpisodeEntity?

    @Query("SELECT * FROM episodes WHERE id = :episodeId LIMIT 1")
    suspend fun findEpisodeById(episodeId: Long): EpisodeEntity?

    @Transaction
    suspend fun upsertEpisode(episode: EpisodeEntity): Long {
        val existing = findEpisodeByMediaFileId(episode.mediaFileId)
        return if (existing == null) {
            insertEpisode(episode)
        } else {
            updateEpisode(episode.copy(id = existing.id))
            existing.id
        }
    }

    @Update
    suspend fun updateEpisode(episode: EpisodeEntity)

    @Query("DELETE FROM episodes WHERE mediaFileId = :mediaFileId")
    suspend fun deleteEpisodeByMediaFileId(mediaFileId: Long)

    @Query("DELETE FROM seasons WHERE id NOT IN (SELECT DISTINCT seasonId FROM episodes)")
    suspend fun deleteEmptySeasons()

    @Query("DELETE FROM tv_series WHERE id NOT IN (SELECT DISTINCT seriesId FROM seasons)")
    suspend fun deleteEmptySeries()

    @Query(
        """
        SELECT ts.id AS seriesId,
               ts.title,
               ts.description,
               COALESCE(
                   ts.posterPath,
                   (SELECT COALESCE(e2.customThumbnailPath, mf2.thumbnailPath)
                    FROM episodes e2
                    INNER JOIN seasons s2 ON s2.id = e2.seasonId
                    INNER JOIN media_files mf2 ON mf2.id = e2.mediaFileId
                    WHERE s2.seriesId = ts.id AND mf2.isAvailable = 1
                    ORDER BY s2.seasonNumber ASC, e2.episodeNumber ASC
                    LIMIT 1)
               ) AS posterPath,
               COUNT(DISTINCT CASE WHEN mf.id IS NOT NULL THEN s.id END) AS seasonCount,
               COUNT(DISTINCT CASE WHEN mf.id IS NOT NULL THEN e.id END) AS episodeCount
        FROM tv_series ts
        INNER JOIN seasons s ON s.seriesId = ts.id
        INNER JOIN episodes e ON e.seasonId = s.id
        INNER JOIN media_files mf ON mf.id = e.mediaFileId AND mf.isAvailable = 1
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

    @Query(
        """
        SELECT e.mediaFileId
        FROM episodes e
        INNER JOIN seasons s ON s.id = e.seasonId
        INNER JOIN media_files mf ON mf.id = e.mediaFileId
        WHERE s.seriesId = (
            SELECT s2.seriesId
            FROM episodes e2
            INNER JOIN seasons s2 ON s2.id = e2.seasonId
            WHERE e2.mediaFileId = :mediaFileId
            LIMIT 1
        ) AND mf.isAvailable = 1
        ORDER BY s.seasonNumber ASC, e.episodeNumber ASC
        """,
    )
    suspend fun getOrderedSeriesMediaIdsForEpisode(mediaFileId: Long): List<Long>
}
