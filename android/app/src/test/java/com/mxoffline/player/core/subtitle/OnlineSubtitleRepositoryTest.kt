package com.mxoffline.player.core.subtitle

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mxoffline.player.core.database.AppDatabase
import com.mxoffline.player.core.database.entity.MediaFileEntity
import com.mxoffline.player.core.datastore.CompanionAuthStore
import com.mxoffline.player.core.model.MediaType
import com.mxoffline.player.core.model.SubtitleSource
import com.mxoffline.player.core.network.CompanionApiClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
class OnlineSubtitleRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var db: AppDatabase
    private lateinit var onlineRepo: OnlineSubtitleRepository
    private lateinit var localRepo: LocalSubtitleRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        server = MockWebServer()
        server.start()

        val authStore = CompanionAuthStore(context)
        authStore.setServerBaseUrl(server.url("/").toString())
        val apiClient = CompanionApiClient(authStore)

        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localRepo = LocalSubtitleRepository(context, db.subtitleDao())
        onlineRepo = OnlineSubtitleRepository(apiClient, localRepo)
    }

    @After
    fun tearDown() {
        db.close()
        server.shutdown()
    }

    @Test
    fun searchesAndDownloadsValidatedSubtitleWithChecksumVerification() = runTest {
        val mediaId = db.mediaDao().upsertMediaFile(
            MediaFileEntity(
                contentUri = "content://test/bunny.mp4",
                treeUri = "content://tree/movies",
                fileName = "Big.Buck.Bunny.mp4",
                displayTitle = "Big Buck Bunny",
                mimeType = "video/mp4",
                containerFormat = "MP4",
                videoCodec = "H.264",
                audioCodec = "AAC",
                width = 1920,
                height = 1080,
                durationMs = 600_000L,
                fileSizeBytes = 50_000_000L,
                thumbnailPath = null,
                mediaType = MediaType.MOVIE,
                dateAdded = 100L,
                lastModified = 100L,
            ),
        )

        val srtBody = "1\n00:00:01,000 --> 00:00:04,000\nBig Buck Bunny!\n"
        val sha = MessageDigest.getInstance("SHA-256")
            .digest(srtBody.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "total": 1,
                  "items": [
                    {
                      "id": "sub-123",
                      "media_type": "movie",
                      "title": "Big Buck Bunny",
                      "language_code": "en",
                      "language_label": "English",
                      "format": "srt",
                      "sha256": "$sha",
                      "license_type": "CC-BY-3.0",
                      "download_count": 42,
                      "created_at": "2026-12-18T00:00:00Z"
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(
            MockResponse()
                .setBody(srtBody)
                .addHeader("X-Subtitle-Sha256", sha),
        )

        val results = onlineRepo.searchSubtitles("Big Buck Bunny", languageCode = "en").getOrThrow()
        assertEquals(1, results.size)
        assertEquals("sub-123", results[0].id)

        val saved = onlineRepo.downloadAndAttachSubtitle(mediaId, results[0]).getOrThrow()
        assertEquals(SubtitleSource.WEBSITE, saved.source)
        assertEquals("sub-123", saved.remoteSubtitleId)
        assertEquals(1, localRepo.observeSubtitlesForMedia(mediaId).first().size)
    }

    @Test
    fun rejectsDownloadedSubtitleWhenChecksumMismatches() = runTest {
        val mediaId = db.mediaDao().upsertMediaFile(
            MediaFileEntity(
                contentUri = "content://test/bunny2.mp4",
                treeUri = "content://tree/movies",
                fileName = "Big.Buck.Bunny.2.mp4",
                displayTitle = "Big Buck Bunny 2",
                mimeType = "video/mp4",
                containerFormat = "MP4",
                videoCodec = "H.264",
                audioCodec = "AAC",
                width = 1920,
                height = 1080,
                durationMs = 600_000L,
                fileSizeBytes = 50_000_000L,
                thumbnailPath = null,
                mediaType = MediaType.MOVIE,
                dateAdded = 100L,
                lastModified = 100L,
            ),
        )

        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "total": 1,
                  "items": [
                    {
                      "id": "sub-bad",
                      "media_type": "movie",
                      "title": "Big Buck Bunny",
                      "language_code": "en",
                      "language_label": "English",
                      "format": "srt",
                      "sha256": "0000000000000000000000000000000000000000000000000000000000000000",
                      "license_type": "CC-BY-3.0",
                      "download_count": 1,
                      "created_at": "2026-12-18T00:00:00Z"
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(
            MockResponse().setBody("1\n00:00:01,000 --> 00:00:03,000\nTampered\n"),
        )

        val results = onlineRepo.searchSubtitles("Big Buck Bunny").getOrThrow()
        val downloadResult = onlineRepo.downloadAndAttachSubtitle(mediaId, results[0])
        assertTrue(downloadResult.isFailure)
        assertTrue(downloadResult.exceptionOrNull() is SecurityException)
    }
}
