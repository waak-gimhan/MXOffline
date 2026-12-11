package com.mxoffline.player.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mxoffline.player.core.model.SubtitleFormat
import com.mxoffline.player.core.model.SubtitleSource

@Entity(
    tableName = "subtitles",
    foreignKeys = [
        ForeignKey(
            entity = MediaFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaFileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["mediaFileId"]),
    ],
)
data class SubtitleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mediaFileId: Long,
    val localFilePath: String,
    val languageCode: String,
    val languageLabel: String,
    val format: SubtitleFormat,
    val source: SubtitleSource,
    val remoteSubtitleId: String? = null,
    val syncOffsetMs: Long = 0L,
    val isDefault: Boolean = false,
)
