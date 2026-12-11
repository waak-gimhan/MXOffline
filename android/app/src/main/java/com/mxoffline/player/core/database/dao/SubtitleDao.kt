package com.mxoffline.player.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mxoffline.player.core.database.entity.SubtitleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubtitleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubtitle(subtitle: SubtitleEntity): Long

    @Query("SELECT * FROM subtitles WHERE mediaFileId = :mediaFileId ORDER BY isDefault DESC, id ASC")
    fun observeSubtitlesForMedia(mediaFileId: Long): Flow<List<SubtitleEntity>>

    @Query("UPDATE subtitles SET syncOffsetMs = :offsetMs WHERE id = :subtitleId")
    suspend fun updateSyncOffset(subtitleId: Long, offsetMs: Long)

    @Query("DELETE FROM subtitles WHERE id = :subtitleId")
    suspend fun deleteSubtitle(subtitleId: Long)
}
