package com.mxoffline.player.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mxoffline.player.core.database.entity.EpisodeEntity
import com.mxoffline.player.core.database.entity.FavoriteEntity
import com.mxoffline.player.core.database.entity.MediaFileEntity
import com.mxoffline.player.core.database.entity.MovieEntity
import com.mxoffline.player.core.database.entity.PlaylistEntity
import com.mxoffline.player.core.database.entity.PlaylistMediaCrossRef
import com.mxoffline.player.core.database.entity.SeasonEntity
import com.mxoffline.player.core.database.entity.TvSeriesEntity
import com.mxoffline.player.core.database.entity.WatchHistoryEntity
import com.mxoffline.player.core.model.MediaType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppDatabaseTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun moviesAndContinueWatchingQueriesReturnExpectedRows() = runTest {
        val mediaId = db.mediaDao().upsertMediaFile(
            MediaFileEntity(
                contentUri = "content://test/movie1.mkv",
                treeUri = "content://tree/movies",
                fileName = "Inception.2010.mkv",
                displayTitle = "Inception",
                mimeType = "video/x-matroska",
                containerFormat = "MKV",
                videoCodec = "h264",
                audioCodec = "ac3",
                width = 1920,
                height = 1080,
                durationMs = 8_880_000L,
                fileSizeBytes = 2_000_000_000L,
                thumbnailPath = null,
                mediaType = MediaType.MOVIE,
                dateAdded = 1000L,
                lastModified = 1000L,
            ),
        )
        db.mediaDao().upsertMovie(
            MovieEntity(
                mediaFileId = mediaId,
                title = "Inception",
                year = 2010,
            ),
        )
        db.watchHistoryDao().upsertProgress(
            WatchHistoryEntity(
                mediaFileId = mediaId,
                lastPositionMs = 1_200_000L,
                durationMs = 8_880_000L,
                progressPercent = 0.135f,
                isCompleted = false,
                lastPlayedAt = 2000L,
            ),
        )
        db.mediaDao().addFavorite(FavoriteEntity(mediaFileId = mediaId, addedAt = 3000L))

        val movies = db.mediaDao().observeMovies().first()
        val continueWatching = db.mediaDao().observeContinueWatching().first()
        val favorites = db.mediaDao().observeFavorites().first()

        assertEquals(1, movies.size)
        assertEquals("Inception", movies[0].title)
        assertTrue(movies[0].isFavorite)
        assertEquals(1, continueWatching.size)
        assertEquals(1_200_000L, continueWatching[0].lastPositionMs)
        assertEquals(1, favorites.size)
    }

    @Test
    fun seriesSeasonEpisodeHierarchyQueriesCorrectly() = runTest {
        val mediaId = db.mediaDao().upsertMediaFile(
            MediaFileEntity(
                contentUri = "content://test/s01e02.mp4",
                treeUri = "content://tree/series",
                fileName = "Dark.S01E02.mp4",
                displayTitle = "Dark S01E02",
                mimeType = "video/mp4",
                containerFormat = "MP4",
                videoCodec = "h264",
                audioCodec = "aac",
                width = 1920,
                height = 1080,
                durationMs = 2_700_000L,
                fileSizeBytes = 500_000_000L,
                thumbnailPath = null,
                mediaType = MediaType.EPISODE,
                dateAdded = 1000L,
                lastModified = 1000L,
            ),
        )
        val seriesId = db.seriesDao().insertSeries(
            TvSeriesEntity(
                title = "Dark",
                normalizedTitle = "dark",
                dateAdded = 1000L,
            ),
        )
        val seasonId = db.seriesDao().insertSeason(
            SeasonEntity(
                seriesId = seriesId,
                seasonNumber = 1,
                title = "Season 1",
            ),
        )
        db.seriesDao().upsertEpisode(
            EpisodeEntity(
                mediaFileId = mediaId,
                seasonId = seasonId,
                episodeNumber = 2,
                title = "Lies",
            ),
        )

        val summaries = db.seriesDao().observeSeriesSummaries().first()
        val episodes = db.seriesDao().observeEpisodesForSeries(seriesId).first()

        assertEquals(1, summaries.size)
        assertEquals(1, summaries[0].seasonCount)
        assertEquals(1, summaries[0].episodeCount)
        assertEquals(1, episodes.size)
        assertEquals(2, episodes[0].episodeNumber)
        assertEquals("Lies", episodes[0].title)
    }

    @Test
    fun playlistCountsAndDeleteUnavailableWork() = runTest {
        val mediaId = db.mediaDao().upsertMediaFile(
            MediaFileEntity(
                contentUri = "content://test/clip.mp4",
                treeUri = "content://tree/clips",
                fileName = "clip.mp4",
                displayTitle = "Clip",
                mimeType = "video/mp4",
                containerFormat = "MP4",
                videoCodec = null,
                audioCodec = null,
                width = 1280,
                height = 720,
                durationMs = 60_000L,
                fileSizeBytes = 10_000_000L,
                thumbnailPath = null,
                mediaType = MediaType.OTHER,
                dateAdded = 100L,
                lastModified = 100L,
                isAvailable = false,
            ),
        )
        val playlistId = db.playlistDao().insertPlaylist(
            PlaylistEntity(name = "Watch Later", createdAt = 100L),
        )
        db.playlistDao().addMediaToPlaylist(
            PlaylistMediaCrossRef(playlistId = playlistId, mediaFileId = mediaId, sortOrder = 0),
        )

        assertEquals(1, db.playlistDao().observePlaylists().first()[0].itemCount)
        val deleted = db.mediaDao().deleteUnavailable()
        assertEquals(1, deleted)
        assertEquals(0, db.playlistDao().observePlaylists().first()[0].itemCount)
    }
}
