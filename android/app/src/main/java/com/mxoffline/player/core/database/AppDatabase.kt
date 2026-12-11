package com.mxoffline.player.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.mxoffline.player.core.database.dao.MediaDao
import com.mxoffline.player.core.database.dao.PlaylistDao
import com.mxoffline.player.core.database.dao.SeriesDao
import com.mxoffline.player.core.database.dao.SubtitleDao
import com.mxoffline.player.core.database.dao.UserSettingsDao
import com.mxoffline.player.core.database.dao.WatchHistoryDao
import com.mxoffline.player.core.database.dao.WatchedFolderDao
import com.mxoffline.player.core.database.entity.EpisodeEntity
import com.mxoffline.player.core.database.entity.FavoriteEntity
import com.mxoffline.player.core.database.entity.MediaFileEntity
import com.mxoffline.player.core.database.entity.MovieEntity
import com.mxoffline.player.core.database.entity.PlaylistEntity
import com.mxoffline.player.core.database.entity.PlaylistMediaCrossRef
import com.mxoffline.player.core.database.entity.SeasonEntity
import com.mxoffline.player.core.database.entity.SubtitleEntity
import com.mxoffline.player.core.database.entity.TvSeriesEntity
import com.mxoffline.player.core.database.entity.UserSettingsEntity
import com.mxoffline.player.core.database.entity.WatchHistoryEntity
import com.mxoffline.player.core.database.entity.WatchedFolderEntity

@Database(
    entities = [
        MediaFileEntity::class,
        MovieEntity::class,
        TvSeriesEntity::class,
        SeasonEntity::class,
        EpisodeEntity::class,
        SubtitleEntity::class,
        PlaylistEntity::class,
        PlaylistMediaCrossRef::class,
        WatchHistoryEntity::class,
        FavoriteEntity::class,
        UserSettingsEntity::class,
        WatchedFolderEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun seriesDao(): SeriesDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun subtitleDao(): SubtitleDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun watchedFolderDao(): WatchedFolderDao
    abstract fun userSettingsDao(): UserSettingsDao
}
