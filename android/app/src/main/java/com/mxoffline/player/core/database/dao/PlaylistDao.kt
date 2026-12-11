package com.mxoffline.player.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mxoffline.player.core.database.entity.PlaylistEntity
import com.mxoffline.player.core.database.entity.PlaylistMediaCrossRef
import kotlinx.coroutines.flow.Flow

data class PlaylistSummaryRow(
    val playlistId: Long,
    val name: String,
    val description: String?,
    val itemCount: Int,
    val isSmartCollection: Boolean,
)

@Dao
interface PlaylistDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addMediaToPlaylist(ref: PlaylistMediaCrossRef)

    @Query("DELETE FROM playlist_media_cross_ref WHERE playlistId = :playlistId AND mediaFileId = :mediaFileId")
    suspend fun removeMediaFromPlaylist(playlistId: Long, mediaFileId: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query(
        """
        SELECT p.id AS playlistId,
               p.name,
               p.description,
               COUNT(pm.mediaFileId) AS itemCount,
               p.isSmartCollection
        FROM playlists p
        LEFT JOIN playlist_media_cross_ref pm ON pm.playlistId = p.id
        GROUP BY p.id
        ORDER BY p.createdAt DESC
        """,
    )
    fun observePlaylists(): Flow<List<PlaylistSummaryRow>>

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
        FROM playlist_media_cross_ref pm
        INNER JOIN media_files mf ON mf.id = pm.mediaFileId
        LEFT JOIN movies m ON m.mediaFileId = mf.id
        LEFT JOIN watch_history wh ON wh.mediaFileId = mf.id
        LEFT JOIN favorites f ON f.mediaFileId = mf.id
        WHERE pm.playlistId = :playlistId AND mf.isAvailable = 1
        ORDER BY pm.sortOrder ASC, mf.displayTitle ASC
        """,
    )
    fun observePlaylistMedia(playlistId: Long): Flow<List<MediaCardRow>>
}
