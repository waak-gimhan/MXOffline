package com.mxoffline.player.core.subtitle

import com.mxoffline.player.core.database.entity.SubtitleEntity
import com.mxoffline.player.core.model.SubtitleFormat
import com.mxoffline.player.core.model.SubtitleSource
import com.mxoffline.player.core.network.CompanionApiClient
import com.mxoffline.player.core.network.RemoteSubtitleDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OnlineSubtitleRepository @Inject constructor(
    private val apiClient: CompanionApiClient,
    private val localSubtitleRepository: LocalSubtitleRepository,
) {
    suspend fun searchSubtitles(
        query: String,
        mediaType: String? = null,
        season: Int? = null,
        episode: Int? = null,
        languageCode: String? = null,
    ): Result<List<RemoteSubtitleDto>> = withContext(Dispatchers.IO) {
        runCatching {
            apiClient.service().searchSubtitles(
                query = query.trim(),
                mediaType = mediaType,
                season = season,
                episode = episode,
                languageCode = languageCode?.trim()?.lowercase()?.takeIf { it.isNotBlank() },
            ).items
        }
    }

    suspend fun downloadAndAttachSubtitle(
        mediaFileId: Long,
        remote: RemoteSubtitleDto,
    ): Result<SubtitleEntity> = withContext(Dispatchers.IO) {
        try {
            val response = apiClient.service().downloadSubtitle(remote.id)
            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    IllegalStateException("Subtitle download failed (HTTP ${response.code()})."),
                )
            }
            val body = response.body()
                ?: return@withContext Result.failure(IllegalStateException("Empty subtitle download response."))

            val bytes = body.byteStream().use { stream ->
                val limited = ByteArray(SubtitleParserAndValidator.MAX_SUBTITLE_BYTES + 1)
                var totalRead = 0
                while (totalRead < limited.size) {
                    val read = stream.read(limited, totalRead, limited.size - totalRead)
                    if (read <= 0) break
                    totalRead += read
                }
                if (totalRead > SubtitleParserAndValidator.MAX_SUBTITLE_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Downloaded subtitle exceeds 5 MB limit."),
                    )
                }
                limited.copyOf(totalRead)
            }

            val actualSha = sha256Hex(bytes)
            val expectedSha = response.headers()["X-Subtitle-Sha256"] ?: remote.sha256
            if (expectedSha.isNotBlank() && !actualSha.equals(expectedSha, ignoreCase = true)) {
                return@withContext Result.failure(
                    SecurityException("Downloaded subtitle checksum mismatch."),
                )
            }

            val formatHint = if (remote.format.equals("vtt", ignoreCase = true)) {
                SubtitleFormat.VTT
            } else {
                SubtitleFormat.SRT
            }

            localSubtitleRepository.saveValidatedBytes(
                mediaFileId = mediaFileId,
                rawBytes = bytes,
                fileName = "${remote.title}.${remote.languageCode}.${remote.format}",
                languageCode = remote.languageCode,
                languageLabel = "${remote.languageLabel} (Web)",
                source = SubtitleSource.WEBSITE,
                remoteSubtitleId = remote.id,
                hintedFormat = formatHint,
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
}
