package com.mxoffline.player.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.mxoffline.player.core.database.entity.FavoriteEntity
import com.mxoffline.player.core.database.entity.MediaFileEntity
import com.mxoffline.player.core.database.entity.MovieEntity
import com.mxoffline.player.core.model.MediaType
import kotlinx.coroutines.flow.Flow

data class MediaCardRow(
    val mediaFileId: Long,
    val contentUri: String,
    val title: String,
    val subtitle: String?,
    val thumbnailPath: String?,
    val durationMs: Long,
    val lastPositionMs: Long?,
    val progressPercent: Float?,
    val isFavorite: Boolean,
    val mediaType: MediaType,
    val width: Int,
    val height: Int,
    val dateAdded: Long,
)

@Dao
interface MediaDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMediaFile(file: MediaFileEntity): Long

    @Transaction
    suspend fun upsertMediaFile(file: MediaFileEntity): Long {
        val existing = findByUri(file.contentUri)
        return if (existing == null) {
            insertMediaFile(file)
        } else {
            updateMediaFile(file.copy(id = existing.id, dateAdded = existing.dateAdded))
            existing.id
        }
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMovie(movie: MovieEntity): Long

    @Update
    suspend fun updateMovie(movie: MovieEntity)

    @Query("SELECT * FROM movies WHERE mediaFileId = :mediaFileId LIMIT 1")
    suspend fun findMovieByMediaFileId(mediaFileId: Long): MovieEntity?

    @Transaction
    suspend fun upsertMovie(movie: MovieEntity): Long {
        val existing = findMovieByMediaFileId(movie.mediaFileId)
        return if (existing == null) {
            insertMovie(movie)
        } else {
            updateMovie(movie.copy(id = existing.id))
            existing.id
        }
    }

    @Update
    suspend fun updateMediaFile(file: MediaFileEntity)

    @Query("DELETE FROM movies WHERE mediaFileId = :mediaFileId")
    suspend fun deleteMovieByMediaFileId(mediaFileId: Long)

    @Query("SELECT * FROM media_files WHERE contentUri = :uri LIMIT 1")
    suspend fun findByUri(uri: String): MediaFileEntity?

    @Query("SELECT * FROM media_files WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): MediaFileEntity?

    @Query("SELECT * FROM media_files WHERE treeUri = :treeUri")
    suspend fun getByTreeUri(treeUri: String): List<MediaFileEntity>

    @Query("UPDATE media_files SET isAvailable = :available WHERE id = :id")
    suspend fun setAvailability(id: Long, available: Boolean)

    @Query("DELETE FROM media_files WHERE isAvailable = 0")
    suspend fun deleteUnavailable(): Int

    @Query("SELECT COUNT(*) FROM media_files WHERE isAvailable = 0")
    fun observeUnavailableCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM media_files WHERE isAvailable = 1")
    fun observeTotalAvailableCount(): Flow<Int>

    @Query(
        """
        SELECT mf.id AS mediaFileId,
               mf.contentUri,
               COALESCE(m.title, mf.displayTitle) AS title,
               CASE WHEN m.year IS NOT NULL THEN CAST(m.year AS TEXT) ELSE mf.containerFormat END AS subtitle,
               COALESCE(m.customThumbnailPath, m.posterPath, mf.thumbnailPath) AS thumbnailPath,
               mf.durationMs,
               wh.lastPositionMs,
               wh.progressPercent,
               CASE WHEN f.mediaFileId IS NOT NULL THEN 1 ELSE 0 END AS isFavorite,
               mf.mediaType,
               mf.width,
               mf.height,
               mf.dateAdded
        FROM media_files mf
        LEFT JOIN movies m ON m.mediaFileId = mf.id
        LEFT JOIN watch_history wh ON wh.mediaFileId = mf.id
        LEFT JOIN favorites f ON f.mediaFileId = mf.id
        WHERE mf.isAvailable = 1
          AND wh.lastPositionMs > 0
          AND wh.isCompleted = 0
        ORDER BY wh.lastPlayedAt DESC
        LIMIT :limit
        """,
    )
    fun observeContinueWatching(limit: Int = 20): Flow<List<MediaCardRow>>

    @Query(
        """
        SELECT mf.id AS mediaFileId,
               mf.contentUri,
               COALESCE(m.title, mf.displayTitle) AS title,
               mf.containerFormat AS subtitle,
               COALESCE(m.customThumbnailPath, mf.thumbnailPath) AS thumbnailPath,
               mf.durationMs,
               wh.lastPositionMs,
               wh.progressPercent,
               CASE WHEN f.mediaFileId IS NOT NULL THEN 1 ELSE 0 END AS isFavorite,
               mf.mediaType,
               mf.width,
               mf.height,
               mf.dateAdded
        FROM media_files mf
        LEFT JOIN movies m ON m.mediaFileId = mf.id
        LEFT JOIN watch_history wh ON wh.mediaFileId = mf.id
        LEFT JOIN favorites f ON f.mediaFileId = mf.id
        WHERE mf.isAvailable = 1
        ORDER BY mf.dateAdded DESC
        LIMIT :limit
        """,
    )
    fun observeRecentlyAdded(limit: Int = 20): Flow<List<MediaCardRow>>

    @Query(
        """
        SELECT mf.id AS mediaFileId,
               mf.contentUri,
               COALESCE(m.title, mf.displayTitle) AS title,
               mf.containerFormat AS subtitle,
               COALESCE(m.customThumbnailPath, mf.thumbnailPath) AS thumbnailPath,
               mf.durationMs,
               wh.lastPositionMs,
               wh.progressPercent,
               CASE WHEN f.mediaFileId IS NOT NULL THEN 1 ELSE 0 END AS isFavorite,
               mf.mediaType,
               mf.width,
               mf.height,
               mf.dateAdded
        FROM media_files mf
        INNER JOIN watch_history wh ON wh.mediaFileId = mf.id
        LEFT JOIN movies m ON m.mediaFileId = mf.id
        LEFT JOIN favorites f ON f.mediaFileId = mf.id
        WHERE mf.isAvailable = 1
        ORDER BY wh.lastPlayedAt DESC
        LIMIT :limit
        """,
    )
    fun observeRecentlyPlayed(limit: Int = 20): Flow<List<MediaCardRow>>

    @Query(
        """
        SELECT mf.id AS mediaFileId,
               mf.contentUri,
               COALESCE(m.title, mf.displayTitle) AS title,
               CASE WHEN m.year IS NOT NULL THEN CAST(m.year AS TEXT) ELSE mf.containerFormat END AS subtitle,
               COALESCE(m.customThumbnailPath, m.posterPath, mf.thumbnailPath) AS thumbnailPath,
               mf.durationMs,
               wh.lastPositionMs,
               wh.progressPercent,
               CASE WHEN f.mediaFileId IS NOT NULL THEN 1 ELSE 0 END AS isFavorite,
               mf.mediaType,
               mf.width,
               mf.height,
               mf.dateAdded
        FROM media_files mf
        LEFT JOIN movies m ON m.mediaFileId = mf.id
        LEFT JOIN watch_history wh ON wh.mediaFileId = mf.id
        LEFT JOIN favorites f ON f.mediaFileId = mf.id
        WHERE mf.isAvailable = 1 AND mf.mediaType = 'MOVIE'
        ORDER BY mf.dateAdded DESC
        """,
    )
    fun observeMovies(): Flow<List<MediaCardRow>>

    @Query(
        """
        SELECT mf.id AS mediaFileId,
               mf.contentUri,
               COALESCE(m.title, mf.displayTitle) AS title,
               mf.containerFormat AS subtitle,
               COALESCE(m.customThumbnailPath, mf.thumbnailPath) AS thumbnailPath,
               mf.durationMs,
               wh.lastPositionMs,
               wh.progressPercent,
               1 AS isFavorite,
               mf.mediaType,
               mf.width,
               mf.height,
               mf.dateAdded
        FROM media_files mf
        INNER JOIN favorites f ON f.mediaFileId = mf.id
        LEFT JOIN movies m ON m.mediaFileId = mf.id
        LEFT JOIN watch_history wh ON wh.mediaFileId = mf.id
        WHERE mf.isAvailable = 1
        ORDER BY f.addedAt DESC
        """,
    )
    fun observeFavorites(): Flow<List<MediaCardRow>>

    @Query(
        """
        SELECT mf.id AS mediaFileId,
               mf.contentUri,
               COALESCE(m.title, mf.displayTitle) AS title,
               mf.containerFormat AS subtitle,
               COALESCE(m.customThumbnailPath, mf.thumbnailPath) AS thumbnailPath,
               mf.durationMs,
               wh.lastPositionMs,
               wh.progressPercent,
               CASE WHEN f.mediaFileId IS NOT NULL THEN 1 ELSE 0 END AS isFavorite,
               mf.mediaType,
               mf.width,
               mf.height,
               mf.dateAdded
        FROM media_files mf
        LEFT JOIN movies m ON m.mediaFileId = mf.id
        LEFT JOIN watch_history wh ON wh.mediaFileId = mf.id
        LEFT JOIN favorites f ON f.mediaFileId = mf.id
        WHERE mf.isAvailable = 1
        ORDER BY mf.dateAdded DESC
        """,
    )
    fun observeAllAvailableMedia(): Flow<List<MediaCardRow>>

    @Query(
        """
        SELECT mf.id AS mediaFileId,
               mf.contentUri,
               COALESCE(m.title, mf.displayTitle) AS title,
               mf.containerFormat AS subtitle,
               COALESCE(m.customThumbnailPath, mf.thumbnailPath) AS thumbnailPath,
               mf.durationMs,
               wh.lastPositionMs,
               wh.progressPercent,
               CASE WHEN f.mediaFileId IS NOT NULL THEN 1 ELSE 0 END AS isFavorite,
               mf.mediaType,
               mf.width,
               mf.height,
               mf.dateAdded
        FROM media_files mf
        LEFT JOIN movies m ON m.mediaFileId = mf.id
        LEFT JOIN watch_history wh ON wh.mediaFileId = mf.id
        LEFT JOIN favorites f ON f.mediaFileId = mf.id
        WHERE mf.isAvailable = 1
          AND (mf.displayTitle LIKE '%' || :query || '%'
               OR mf.fileName LIKE '%' || :query || '%'
               OR m.title LIKE '%' || :query || '%')
        ORDER BY mf.displayTitle ASC
        """,
    )
    fun searchMedia(query: String): Flow<List<MediaCardRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaFileId = :mediaFileId")
    suspend fun removeFavorite(mediaFileId: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaFileId = :mediaFileId)")
    suspend fun isFavorite(mediaFileId: Long): Boolean
}
