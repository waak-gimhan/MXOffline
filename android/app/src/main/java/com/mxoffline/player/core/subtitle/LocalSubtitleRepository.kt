package com.mxoffline.player.core.subtitle

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.mxoffline.player.core.database.dao.SubtitleDao
import com.mxoffline.player.core.database.entity.SubtitleEntity
import com.mxoffline.player.core.model.SubtitleFormat
import com.mxoffline.player.core.model.SubtitleSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalSubtitleRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val subtitleDao: SubtitleDao,
) {
    fun observeSubtitlesForMedia(mediaFileId: Long): Flow<List<SubtitleEntity>> =
        subtitleDao.observeSubtitlesForMedia(mediaFileId)

    suspend fun importFromUri(
        mediaFileId: Long,
        uri: Uri,
        languageCode: String = "und",
        languageLabel: String? = null,
    ): Result<SubtitleEntity> = withContext(Dispatchers.IO) {
        try {
            val fileName = queryDisplayName(uri) ?: uri.lastPathSegment?.substringAfterLast('/')
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val limited = ByteArray(SubtitleParserAndValidator.MAX_SUBTITLE_BYTES + 1)
                var totalRead = 0
                while (totalRead < limited.size) {
                    val read = stream.read(limited, totalRead, limited.size - totalRead)
                    if (read <= 0) break
                    totalRead += read
                }
                if (totalRead > SubtitleParserAndValidator.MAX_SUBTITLE_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Subtitle file exceeds 5 MB limit."),
                    )
                }
                limited.copyOf(totalRead)
            } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read subtitle file."))

            val parsed = SubtitleParserAndValidator.validateAndParse(rawBytes, fileName = fileName)
                .getOrElse { return@withContext Result.failure(it) }

            val inferredLabel = languageLabel
                ?: fileName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                ?: "External (${parsed.format.name})"

            saveValidatedSubtitle(
                mediaFileId = mediaFileId,
                parsed = parsed,
                languageCode = languageCode,
                languageLabel = inferredLabel,
                source = SubtitleSource.LOCAL,
                remoteSubtitleId = null,
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun saveValidatedBytes(
        mediaFileId: Long,
        rawBytes: ByteArray,
        fileName: String?,
        languageCode: String,
        languageLabel: String,
        source: SubtitleSource,
        remoteSubtitleId: String?,
        hintedFormat: SubtitleFormat? = null,
    ): Result<SubtitleEntity> = withContext(Dispatchers.IO) {
        val parsed = SubtitleParserAndValidator.validateAndParse(
            rawBytes = rawBytes,
            fileName = fileName,
            hintedFormat = hintedFormat,
        ).getOrElse { return@withContext Result.failure(it) }

        saveValidatedSubtitle(
            mediaFileId = mediaFileId,
            parsed = parsed,
            languageCode = languageCode,
            languageLabel = languageLabel,
            source = source,
            remoteSubtitleId = remoteSubtitleId,
        )
    }

    private suspend fun saveValidatedSubtitle(
        mediaFileId: Long,
        parsed: ParsedSubtitleDocument,
        languageCode: String,
        languageLabel: String,
        source: SubtitleSource,
        remoteSubtitleId: String?,
    ): Result<SubtitleEntity> {
        val subDir = File(context.filesDir, "subtitles").apply { mkdirs() }
        val ext = parsed.format.name.lowercase(Locale.US)
        val outFile = File(subDir, "sub_${mediaFileId}_${UUID.randomUUID()}.$ext")
        outFile.writeText(parsed.normalizedUtf8Text, StandardCharsets.UTF_8)

        val entity = SubtitleEntity(
            mediaFileId = mediaFileId,
            localFilePath = outFile.absolutePath,
            languageCode = languageCode.trim().lowercase(Locale.US),
            languageLabel = languageLabel,
            format = parsed.format,
            source = source,
            remoteSubtitleId = remoteSubtitleId,
            syncOffsetMs = 0L,
            isDefault = false,
        )
        val insertedId = subtitleDao.insertSubtitle(entity)
        return Result.success(entity.copy(id = insertedId))
    }

    suspend fun loadCues(subtitle: SubtitleEntity): List<SubtitleCue> = withContext(Dispatchers.IO) {
        val file = File(subtitle.localFilePath)
        if (!file.exists()) return@withContext emptyList()
        val bytes = file.readBytes()
        SubtitleParserAndValidator.validateAndParse(
            rawBytes = bytes,
            fileName = file.name,
            hintedFormat = subtitle.format,
        ).getOrNull()?.cues ?: emptyList()
    }

    suspend fun updateSyncOffset(subtitleId: Long, offsetMs: Long) = withContext(Dispatchers.IO) {
        subtitleDao.updateSyncOffset(subtitleId, offsetMs.coerceIn(-30_000L, 30_000L))
    }

    suspend fun deleteSubtitle(subtitle: SubtitleEntity) = withContext(Dispatchers.IO) {
        runCatching { File(subtitle.localFilePath).delete() }
        subtitleDao.deleteSubtitle(subtitle.id)
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
}
