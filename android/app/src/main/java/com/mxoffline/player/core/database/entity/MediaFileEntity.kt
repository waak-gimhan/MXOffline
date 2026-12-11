package com.mxoffline.player.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mxoffline.player.core.model.MediaType

@Entity(
    tableName = "media_files",
    indices = [
        Index(value = ["contentUri"], unique = true),
        Index(value = ["treeUri"]),
        Index(value = ["mediaType"]),
        Index(value = ["dateAdded"]),
    ],
)
data class MediaFileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val contentUri: String,
    val treeUri: String,
    val fileName: String,
    val displayTitle: String,
    val mimeType: String?,
    val containerFormat: String?,
    val videoCodec: String?,
    val audioCodec: String?,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val thumbnailPath: String?,
    val mediaType: MediaType,
    val dateAdded: Long,
    val lastModified: Long,
    val isAvailable: Boolean = true,
)
