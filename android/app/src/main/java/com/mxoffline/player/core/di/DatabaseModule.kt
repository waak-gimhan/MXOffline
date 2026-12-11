package com.mxoffline.player.core.di

import android.content.Context
import androidx.room.Room
import com.mxoffline.player.core.database.AppDatabase
import com.mxoffline.player.core.database.dao.MediaDao
import com.mxoffline.player.core.database.dao.PlaylistDao
import com.mxoffline.player.core.database.dao.SeriesDao
import com.mxoffline.player.core.database.dao.SubtitleDao
import com.mxoffline.player.core.database.dao.UserSettingsDao
import com.mxoffline.player.core.database.dao.WatchHistoryDao
import com.mxoffline.player.core.database.dao.WatchedFolderDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "mx_offline_player.db",
        ).build()

    @Provides
    fun provideMediaDao(db: AppDatabase): MediaDao = db.mediaDao()

    @Provides
    fun provideSeriesDao(db: AppDatabase): SeriesDao = db.seriesDao()

    @Provides
    fun providePlaylistDao(db: AppDatabase): PlaylistDao = db.playlistDao()

    @Provides
    fun provideSubtitleDao(db: AppDatabase): SubtitleDao = db.subtitleDao()

    @Provides
    fun provideWatchHistoryDao(db: AppDatabase): WatchHistoryDao = db.watchHistoryDao()

    @Provides
    fun provideWatchedFolderDao(db: AppDatabase): WatchedFolderDao = db.watchedFolderDao()

    @Provides
    fun provideUserSettingsDao(db: AppDatabase): UserSettingsDao = db.userSettingsDao()
}
