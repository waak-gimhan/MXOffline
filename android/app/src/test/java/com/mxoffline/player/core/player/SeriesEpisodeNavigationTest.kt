package com.mxoffline.player.core.player

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mxoffline.player.core.database.AppDatabase
import com.mxoffline.player.core.database.entity.EpisodeEntity
import com.mxoffline.player.core.database.entity.MediaFileEntity
import com.mxoffline.player.core.database.entity.SeasonEntity
import com.mxoffline.player.core.database.entity.TvSeriesEntity
import com.mxoffline.player.core.model.MediaType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SeriesEpisodeNavigationTest {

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
    fun ordersEpisodesAcrossSeasonsForNextAndPreviousPlayback() = runTest {
        val seriesId = db.seriesDao().insertSeries(
            TvSeriesEntity(title = "Test Show", normalizedTitle = "test show", dateAdded = 100L),
        )
        val s1 = db.seriesDao().insertSeason(SeasonEntity(seriesId = seriesId, seasonNumber = 1, title = "Season 1"))
        val s2 = db.seriesDao().insertSeason(SeasonEntity(seriesId = seriesId, seasonNumber = 2, title = "Season 2"))

        val m1 = insertEpisodeMedia("s1e1", s1, 1)
        val m2 = insertEpisodeMedia("s1e2", s1, 2)
        val m3 = insertEpisodeMedia("s2e1", s2, 1)

        val ordered = db.seriesDao().getOrderedSeriesMediaIdsForEpisode(m2)
        assertEquals(listOf(m1, m2, m3), ordered)
        val (prev, next) = PlaybackProgressCalculator.findAdjacentEpisodeIds(ordered, m2)
        assertEquals(m1, prev)
        assertEquals(m3, next)
    }

    private suspend fun insertEpisodeMedia(tag: String, seasonId: Long, epNum: Int): Long {
        val mediaId = db.mediaDao().upsertMediaFile(
            MediaFileEntity(
                contentUri = "content://test/$tag.mkv",
                treeUri = "content://tree/series",
                fileName = "$tag.mkv",
                displayTitle = tag,
                mimeType = "video/x-matroska",
                containerFormat = "MKV",
                videoCodec = "H.264",
                audioCodec = "AC-3",
                width = 1920,
                height = 1080,
                durationMs = 2_400_000L,
                fileSizeBytes = 100_000L,
                thumbnailPath = null,
                mediaType = MediaType.EPISODE,
                dateAdded = 100L,
                lastModified = 100L,
            ),
        )
        db.seriesDao().upsertEpisode(
            EpisodeEntity(
                mediaFileId = mediaId,
                seasonId = seasonId,
                episodeNumber = epNum,
                title = "Episode $epNum",
            ),
        )
        return mediaId
    }
}
