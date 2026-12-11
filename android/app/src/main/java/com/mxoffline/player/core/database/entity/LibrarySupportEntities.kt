package com.mxoffline.player.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mxoffline.player.core.model.OrientationMode
import com.mxoffline.player.core.model.ThemeMode

@Entity(
    tableName = "watch_history",
    foreignKeys = [
        ForeignKey(
            entity = MediaFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaFileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["lastPlayedAt"]),
    ],
)
data class WatchHistoryEntity(
    @PrimaryKey
    val mediaFileId: Long,
    val lastPositionMs: Long,
    val durationMs: Long,
    val progressPercent: Float,
    val isCompleted: Boolean,
    val lastPlayedAt: Long,
)

@Entity(
    tableName = "favorites",
    foreignKeys = [
        ForeignKey(
            entity = MediaFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaFileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class FavoriteEntity(
    @PrimaryKey
    val mediaFileId: Long,
    val addedAt: Long,
)

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey
    val id: Int = 1,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultPlaybackSpeed: Float = 1.0f,
    val defaultOrientation: OrientationMode = OrientationMode.AUTO,
    val defaultSubtitleLanguage: String = "en",
    val subtitleFontSizeSp: Float = 18f,
    val subtitleBottomPaddingDp: Int = 32,
    val subtitleColorHex: Long = 0xFFFFFFFF,
    val subtitleBgOpacity: Float = 0.45f,
    val autoPlayNextEpisode: Boolean = true,
    val resumePlaybackEnabled: Boolean = true,
)

@Entity(tableName = "watched_folders")
data class WatchedFolderEntity(
    @PrimaryKey
    val treeUri: String,
    val displayName: String,
    val lastScannedAt: Long,
    val autoScanEnabled: Boolean = true,
)
