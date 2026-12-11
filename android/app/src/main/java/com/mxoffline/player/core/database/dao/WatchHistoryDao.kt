package com.mxoffline.player.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mxoffline.player.core.database.entity.WatchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(history: WatchHistoryEntity)

    @Query("SELECT * FROM watch_history WHERE mediaFileId = :mediaFileId LIMIT 1")
    suspend fun getProgress(mediaFileId: Long): WatchHistoryEntity?

    @Query("SELECT * FROM watch_history WHERE mediaFileId = :mediaFileId LIMIT 1")
    fun observeProgress(mediaFileId: Long): Flow<WatchHistoryEntity?>

    @Query("DELETE FROM watch_history WHERE mediaFileId = :mediaFileId")
    suspend fun clearProgress(mediaFileId: Long)
}
