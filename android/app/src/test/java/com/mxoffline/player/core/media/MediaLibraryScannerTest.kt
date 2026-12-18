package com.mxoffline.player.core.media

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mxoffline.player.core.data.MediaLibraryRepository
import com.mxoffline.player.core.database.AppDatabase
import com.mxoffline.player.core.database.entity.WatchHistoryEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MediaLibraryScannerTest {

    private lateinit var db: AppDatabase
    private lateinit var scanner: MediaLibraryScanner
    private lateinit var repository: MediaLibraryRepository

    private val fakeExtractor = object : VideoMetadataExtractor {
        override suspend fun extract(uri: Uri): ExtractedVideoMetadata = ExtractedVideoMetadata(
            durationMs = 2_700_000L,
            width = 1920,
            height = 1080,
            mimeType = "video/x-matroska",
            videoCodec = "H.264",
            audioCodec = "AC-3",
            thumbnailPath = "/tmp/thumb.jpg",
        )
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        scanner = MediaLibraryScanner(
            enumerator = SafDocumentEnumerator(context),
            metadataExtractor = fakeExtractor,
            mediaDao = db.mediaDao(),
            seriesDao = db.seriesDao(),
            watchedFolderDao = db.watchedFolderDao(),
        )
        repository = MediaLibraryRepository(
            mediaDao = db.mediaDao(),
            seriesDao = db.seriesDao(),
            playlistDao = db.playlistDao(),
            watchedFolderDao = db.watchedFolderDao(),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun indexesMoviesAndEpisodesAndPreservesManualEditsOnRescan() = runTest {
        val treeUri = "content://tree/media"
        val movieDoc = DiscoveredVideoDocument(
            contentUri = "content://tree/media/inception.mkv",
            treeUri = treeUri,
            fileName = "Inception.2010.1080p.mkv",
            mimeType = "video/x-matroska",
            fileSizeBytes = 1_500_000_000L,
            lastModified = 100L,
            parentFolderName = "Movies",
            grandParentFolderName = null,
        )
        val epDoc = DiscoveredVideoDocument(
            contentUri = "content://tree/media/severance_s01e01.mkv",
            treeUri = treeUri,
            fileName = "Severance.S01E01.Good.News.About.Hell.mkv",
            mimeType = "video/x-matroska",
            fileSizeBytes = 800_000_000L,
            lastModified = 200L,
            parentFolderName = "Season 1",
            grandParentFolderName = "Severance",
        )

        val (indexed, unavailable) = scanner.indexFolderDocuments(treeUri, listOf(movieDoc, epDoc))
        assertEquals(2, indexed)
        assertEquals(0, unavailable)

        val movies = repository.observeMovies().first()
        assertEquals(1, movies.size)
        assertEquals("Inception", movies[0].title)
        assertEquals("1080p", movies[0].resolutionLabel)

        val series = repository.observeSeries().first()
        assertEquals(1, series.size)
        assertEquals("Severance", series[0].title)
        assertEquals(1, series[0].seasonCount)
        assertEquals(1, series[0].episodeCount)

        // Add watch history and manually edit movie title; rescan must keep both!
        val movieId = movies[0].mediaFileId
        db.watchHistoryDao().upsertProgress(
            WatchHistoryEntity(
                mediaFileId = movieId,
                lastPositionMs = 500_000L,
                durationMs = 2_700_000L,
                progressPercent = 0.185f,
                isCompleted = false,
                lastPlayedAt = 999L,
            ),
        )
        repository.updateMovieMetadata(movieId, "Inception (Director Cut)", 2010, "Custom note")

        // Rescan with only movieDoc -> epDoc becomes unavailable, movie keeps custom title + watch history!
        val (indexed2, unavailable2) = scanner.indexFolderDocuments(treeUri, listOf(movieDoc))
        assertEquals(1, indexed2)
        assertEquals(1, unavailable2)

        val updatedMovies = repository.observeMovies().first()
        assertEquals("Inception (Director Cut)", updatedMovies[0].title)
        assertEquals(500_000L, updatedMovies[0].lastPositionMs)
        assertEquals(1, db.mediaDao().observeUnavailableCount().first())

        val removed = repository.removeUnavailableFiles()
        assertEquals(1, removed)
        assertFalse(db.seriesDao().observeSeriesSummaries().first().isNotEmpty())
        assertTrue(repository.observeMovies().first().isNotEmpty())
    }
}
