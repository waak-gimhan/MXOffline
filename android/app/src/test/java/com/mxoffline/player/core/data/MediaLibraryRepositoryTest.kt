package com.mxoffline.player.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.mxoffline.player.core.database.AppDatabase
import com.mxoffline.player.core.database.entity.MediaFileEntity
import com.mxoffline.player.core.model.MediaType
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
class MediaLibraryRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: MediaLibraryRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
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
    fun toggleFavoriteAndSearchWorkReactively() = runTest {
        val id = db.mediaDao().upsertMediaFile(
            MediaFileEntity(
                contentUri = "content://test/interstellar.mkv",
                treeUri = "content://tree/movies",
                fileName = "Interstellar.mkv",
                displayTitle = "Interstellar",
                mimeType = "video/x-matroska",
                containerFormat = "MKV",
                videoCodec = "hevc",
                audioCodec = "aac",
                width = 3840,
                height = 2160,
                durationMs = 10_140_000L,
                fileSizeBytes = 4_000_000_000L,
                thumbnailPath = null,
                mediaType = MediaType.MOVIE,
                dateAdded = 5000L,
                lastModified = 5000L,
            ),
        )

        repository.searchMedia("Inter").test {
            val initial = awaitItem()
            assertEquals(1, initial.size)
            assertEquals("2160p", initial[0].resolutionLabel)
            assertFalse(initial[0].isFavorite)

            repository.toggleFavorite(id)
            val favorited = awaitItem()
            assertTrue(favorited[0].isFavorite)

            cancelAndIgnoreRemainingEvents()
        }
    }
}
