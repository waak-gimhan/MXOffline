package com.mxoffline.player.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mxoffline.player.core.database.entity.WatchedFolderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchedFolderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: WatchedFolderEntity)

    @Query("SELECT * FROM watched_folders ORDER BY displayName ASC")
    fun observeFolders(): Flow<List<WatchedFolderEntity>>

    @Query("SELECT * FROM watched_folders")
    suspend fun getAllFolders(): List<WatchedFolderEntity>

    @Query("UPDATE watched_folders SET lastScannedAt = :timestamp WHERE treeUri = :treeUri")
    suspend fun updateLastScanned(treeUri: String, timestamp: Long)

    @Query("DELETE FROM watched_folders WHERE treeUri = :treeUri")
    suspend fun deleteFolder(treeUri: String)
}
