package com.mxoffline.player.core.subtitle

import com.mxoffline.player.core.model.SubtitleFormat
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class ParsedSubtitleDocument(
    val format: SubtitleFormat,
    val normalizedUtf8Text: String,
    val cues: List<SubtitleCue>,
)

object SubtitleParserAndValidator {

    const val MAX_SUBTITLE_BYTES = 5 * 1024 * 1024 // 5 MB

    private val SRT_TIMING_REGEX = Regex(
        """^\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3}).*$""",
    )
    private val VTT_TIMING_REGEX = Regex(
        """^\s*(?:(\d{1,2}):)?(\d{2}):(\d{2})[.,](\d{3})\s*-->\s*(?:(\d{1,2}):)?(\d{2}):(\d{2})[.,](\d{3}).*$""",
    )
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val ASS_OVERRIDE_REGEX = Regex("""\{\\[^}]*}""")

    fun decodeToUtf8String(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // Handle UTF-8 BOM
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        // Handle UTF-16 BOMs
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }
        return try {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            String(bytes, charset("windows-1252"))
        }
    }

    fun validateAndParse(
        rawBytes: ByteArray,
        fileName: String? = null,
        hintedFormat: SubtitleFormat? = null,
    ): Result<ParsedSubtitleDocument> {
        if (rawBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Subtitle file is empty."))
        }
        if (rawBytes.size > MAX_SUBTITLE_BYTES) {
            return Result.failure(IllegalArgumentException("Subtitle file exceeds 5 MB limit."))
        }

        val text = decodeToUtf8String(rawBytes)
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trimStart('\uFEFF')

        val detectedFormat = detectFormat(text, fileName, hintedFormat)
            ?: return Result.failure(IllegalArgumentException("Unsupported subtitle format. Only .srt and .vtt are supported."))

        val cues = when (detectedFormat) {
            SubtitleFormat.VTT -> parseVttCues(text)
            SubtitleFormat.SRT -> parseSrtCues(text)
        }

        if (cues.isEmpty()) {
            return Result.failure(IllegalArgumentException("No valid timed subtitle cues were found."))
        }

        return Result.success(
            ParsedSubtitleDocument(
                format = detectedFormat,
                normalizedUtf8Text = text,
                cues = cues.sortedBy { it.startMs },
            ),
        )
    }

    fun detectFormat(
        text: String,
        fileName: String? = null,
        hintedFormat: SubtitleFormat? = null,
    ): SubtitleFormat? {
        val trimmedStart = text.trimStart()
        if (trimmedStart.startsWith("WEBVTT", ignoreCase = true)) {
            return SubtitleFormat.VTT
        }
        val ext = fileName?.substringAfterLast('.', "")?.lowercase()
        return when (ext) {
            "vtt" -> SubtitleFormat.VTT
            "srt" -> SubtitleFormat.SRT
            else -> hintedFormat ?: if (SRT_TIMING_REGEX.containsMatchIn(text)) SubtitleFormat.SRT else null
        }
    }

    fun parseSrtCues(text: String): List<SubtitleCue> {
        val blocks = text.split(Regex("""\n{2,}"""))
        val cues = mutableListOf<SubtitleCue>()
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val timingIdx = lines.indexOfFirst { SRT_TIMING_REGEX.matches(it) }
            if (timingIdx < 0) continue
            val match = SRT_TIMING_REGEX.matchEntire(lines[timingIdx]) ?: continue
            val startMs = toMillis(
                match.groupValues[1].toLong(),
                match.groupValues[2].toLong(),
                match.groupValues[3].toLong(),
                match.groupValues[4].toLong(),
            )
            val endMs = toMillis(
                match.groupValues[5].toLong(),
                match.groupValues[6].toLong(),
                match.groupValues[7].toLong(),
                match.groupValues[8].toLong(),
            )
            if (endMs <= startMs) continue
            val body = cleanCueText(lines.drop(timingIdx + 1).joinToString("\n"))
            if (body.isNotBlank()) {
                cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = body))
            }
        }
        return cues
    }

    fun parseVttCues(text: String): List<SubtitleCue> {
        val blocks = text.split(Regex("""\n{2,}"""))
        val cues = mutableListOf<SubtitleCue>()
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val header = lines.first().trim()
            if (header.startsWith("WEBVTT", ignoreCase = true) ||
                header.startsWith("NOTE", ignoreCase = true) ||
                header.startsWith("STYLE", ignoreCase = true) ||
                header.startsWith("REGION", ignoreCase = true)
            ) {
                continue
            }
            val timingIdx = lines.indexOfFirst { VTT_TIMING_REGEX.matches(it) }
            if (timingIdx < 0) continue
            val match = VTT_TIMING_REGEX.matchEntire(lines[timingIdx]) ?: continue
            val startMs = toMillis(
                match.groupValues[1].toLongOrNull() ?: 0L,
                match.groupValues[2].toLong(),
                match.groupValues[3].toLong(),
                match.groupValues[4].toLong(),
            )
            val endMs = toMillis(
                match.groupValues[5].toLongOrNull() ?: 0L,
                match.groupValues[6].toLong(),
                match.groupValues[7].toLong(),
                match.groupValues[8].toLong(),
            )
            if (endMs <= startMs) continue
            val body = cleanCueText(lines.drop(timingIdx + 1).joinToString("\n"))
            if (body.isNotBlank()) {
                cues.add(SubtitleCue(startMs = startMs, endMs = endMs, text = body))
            }
        }
        return cues
    }

    fun findActiveCueText(
        cues: List<SubtitleCue>,
        playbackPositionMs: Long,
        syncOffsetMs: Long,
    ): String? {
        if (cues.isEmpty()) return null
        // Positive syncOffsetMs delays subtitles (+500ms means cue appears 500ms later in video).
        val effectiveCueTimeMs = playbackPositionMs - syncOffsetMs
        if (effectiveCueTimeMs < 0L) return null
        val active = cues.filter { effectiveCueTimeMs in it.startMs..it.endMs }
        if (active.isEmpty()) return null
        return active.joinToString("\n") { it.text }
    }

    private fun toMillis(hours: Long, minutes: Long, seconds: Long, millis: Long): Long =
        ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis

    private fun cleanCueText(raw: String): String =
        ASS_OVERRIDE_REGEX.replace(HTML_TAG_REGEX.replace(raw, ""), "").trim()
}
