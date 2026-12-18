package com.mxoffline.player.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "movies",
    foreignKeys = [
        ForeignKey(
            entity = MediaFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaFileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["mediaFileId"], unique = true),
        Index(value = ["title"]),
    ],
)
data class MovieEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mediaFileId: Long,
    val title: String,
    val year: Int? = null,
    val description: String? = null,
    val posterPath: String? = null,
    val customThumbnailPath: String? = null,
    val isUserEdited: Boolean = false,
)
