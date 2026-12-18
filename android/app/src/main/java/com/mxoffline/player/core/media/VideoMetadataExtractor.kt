package com.mxoffline.player.core.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class ExtractedVideoMetadata(
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val thumbnailPath: String? = null,
)

interface VideoMetadataExtractor {
    suspend fun extract(uri: Uri): ExtractedVideoMetadata
}

@Singleton
class AndroidVideoMetadataExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
) : VideoMetadataExtractor {

    override suspend fun extract(uri: Uri): ExtractedVideoMetadata = withContext(Dispatchers.IO) {
        var durationMs = 0L
        var width = 0
        var height = 0
        var mimeType: String? = null
        var thumbnailPath: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)

            thumbnailPath = extractAndCacheThumbnail(retriever, uri, durationMs)
        } catch (_: Exception) {
            // Some containers or remote/virtual SAF providers fail MediaMetadataRetriever; keep indexing gracefully.
        } finally {
            runCatching { retriever.release() }
        }

        val (videoCodec, audioCodec) = extractCodecs(uri)

        ExtractedVideoMetadata(
            durationMs = durationMs,
            width = width,
            height = height,
            mimeType = mimeType,
            videoCodec = videoCodec,
            audioCodec = audioCodec,
            thumbnailPath = thumbnailPath,
        )
    }

    private fun extractAndCacheThumbnail(
        retriever: MediaMetadataRetriever,
        uri: Uri,
        durationMs: Long,
    ): String? {
        val thumbDir = File(context.filesDir, "thumbnails").apply { mkdirs() }
        val fileName = "${sha256(uri.toString())}.jpg"
        val outFile = File(thumbDir, fileName)
        if (outFile.exists() && outFile.length() > 0L) {
            return outFile.absolutePath
        }

        val targetTimeUs = if (durationMs > 5_000L) {
            (durationMs * 1_000L) / 5L
        } else {
            1_000_000L
        }

        val bitmap = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    targetTimeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    480,
                    270,
                ) ?: retriever.getScaledFrameAtTime(
                    0L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    480,
                    270,
                )
            } else {
                val raw = retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                raw?.let { scaleDown(it, 480) }
            }
        }.getOrNull() ?: return null

        return try {
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            outFile.absolutePath
        } catch (_: Exception) {
            null
        } finally {
            bitmap.recycle()
        }
    }

    private fun scaleDown(source: Bitmap, maxWidth: Int): Bitmap {
        if (source.width <= maxWidth) return source
        val ratio = maxWidth.toFloat() / source.width.toFloat()
        val targetHeight = (source.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, maxWidth, targetHeight, true)
        if (scaled !== source) {
            source.recycle()
        }
        return scaled
    }

    private fun extractCodecs(uri: Uri): Pair<String?, String?> {
        var videoCodec: String? = null
        var audioCodec: String? = null
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (videoCodec == null && mime.startsWith("video/")) {
                    videoCodec = friendlyCodecName(mime)
                } else if (audioCodec == null && mime.startsWith("audio/")) {
                    audioCodec = friendlyCodecName(mime)
                }
                if (videoCodec != null && audioCodec != null) break
            }
        } catch (_: Exception) {
            // MediaExtractor cannot demux every MKV/AVI variant; ExoPlayer/FFmpeg handles playback.
        } finally {
            runCatching { extractor.release() }
        }
        return videoCodec to audioCodec
    }

    private fun friendlyCodecName(mime: String): String = when (mime.lowercase()) {
        "video/avc" -> "H.264"
        "video/hevc" -> "HEVC"
        "video/av01" -> "AV1"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/x-vnd.on2.vp8" -> "VP8"
        "video/mp4v-es" -> "MPEG-4"
        "audio/mp4a-latm" -> "AAC"
        "audio/ac3" -> "AC-3"
        "audio/eac3", "audio/eac3-joc" -> "E-AC-3"
        "audio/vnd.dts", "audio/vnd.dts.hd" -> "DTS"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/mpeg" -> "MP3"
        "audio/flac" -> "FLAC"
        else -> mime.substringAfter('/').uppercase()
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}
