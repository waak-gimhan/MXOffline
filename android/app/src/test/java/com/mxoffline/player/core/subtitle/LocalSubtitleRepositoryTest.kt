package com.mxoffline.player.core.subtitle

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mxoffline.player.core.database.AppDatabase
import com.mxoffline.player.core.database.entity.MediaFileEntity
import com.mxoffline.player.core.model.MediaType
import com.mxoffline.player.core.model.SubtitleFormat
import com.mxoffline.player.core.model.SubtitleSource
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
import java.io.File
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
class LocalSubtitleRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: LocalSubtitleRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = LocalSubtitleRepository(context, db.subtitleDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun savesValidSubtitlePersistsOffsetAndDeletesCleanly() = runTest {
        val mediaId = db.mediaDao().upsertMediaFile(
            MediaFileEntity(
                contentUri = "content://test/video.mkv",
                treeUri = "content://tree/videos",
                fileName = "video.mkv",
                displayTitle = "Video",
                mimeType = "video/x-matroska",
                containerFormat = "MKV",
                videoCodec = "H.264",
                audioCodec = "AAC",
                width = 1920,
                height = 1080,
                durationMs = 120_000L,
                fileSizeBytes = 1_000_000L,
                thumbnailPath = null,
                mediaType = MediaType.MOVIE,
                dateAdded = 100L,
                lastModified = 100L,
            ),
        )

        val srt = "1\n00:00:02,000 --> 00:00:04,000\nOffline subtitle test\n"
        val saved = repo.saveValidatedBytes(
            mediaFileId = mediaId,
            rawBytes = srt.toByteArray(StandardCharsets.UTF_8),
            fileName = "video.en.srt",
            languageCode = "en",
            languageLabel = "English",
            source = SubtitleSource.LOCAL,
            remoteSubtitleId = null,
        ).getOrThrow()

        assertEquals(SubtitleFormat.SRT, saved.format)
        assertTrue(File(saved.localFilePath).exists())

        repo.updateSyncOffset(saved.id, -400L)
        val storedList = repo.observeSubtitlesForMedia(mediaId).first()
        assertEquals(1, storedList.size)
        assertEquals(-400L, storedList[0].syncOffsetMs)

        val cues = repo.loadCues(storedList[0])
        assertEquals(1, cues.size)
        assertEquals("Offline subtitle test", cues[0].text)

        repo.deleteSubtitle(storedList[0])
        assertFalse(File(saved.localFilePath).exists())
        assertTrue(repo.observeSubtitlesForMedia(mediaId).first().isEmpty())
    }
}
