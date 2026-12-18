package com.mxoffline.player.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tv_series",
    indices = [
        Index(value = ["normalizedTitle"], unique = true),
    ],
)
data class TvSeriesEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val normalizedTitle: String,
    val description: String? = null,
    val posterPath: String? = null,
    val dateAdded: Long,
)

@Entity(
    tableName = "seasons",
    foreignKeys = [
        ForeignKey(
            entity = TvSeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["seriesId", "seasonNumber"], unique = true),
    ],
)
data class SeasonEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val seriesId: Long,
    val seasonNumber: Int,
    val title: String,
)

@Entity(
    tableName = "episodes",
    foreignKeys = [
        ForeignKey(
            entity = MediaFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaFileId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SeasonEntity::class,
            parentColumns = ["id"],
            childColumns = ["seasonId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["mediaFileId"], unique = true),
        Index(value = ["seasonId", "episodeNumber"]),
    ],
)
data class EpisodeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mediaFileId: Long,
    val seasonId: Long,
    val episodeNumber: Int,
    val title: String,
    val description: String? = null,
    val customThumbnailPath: String? = null,
    val isUserEdited: Boolean = false,
)
