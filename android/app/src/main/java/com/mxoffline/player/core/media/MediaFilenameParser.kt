package com.mxoffline.player.core.media

import java.util.Locale

sealed class ParsedMedia {
    data class Episode(
        val seriesTitle: String,
        val seasonNumber: Int,
        val episodeNumber: Int,
        val episodeTitle: String,
    ) : ParsedMedia()

    data class Movie(
        val title: String,
        val year: Int?,
    ) : ParsedMedia()
}

object MediaFilenameParser {

    val SUPPORTED_VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "m4v", "ts", "mts", "m2ts", "flv", "wmv", "3gp",
    )

    private data class EpisodePattern(val regex: Regex, val hasSeriesGroup: Boolean)

    private val EPISODE_PATTERNS = listOf(
        // Show.Name.S01E02.Episode.Title or S01.E02 or S01 - E02
        EpisodePattern(
            Regex("""^(?<series>.+?)[.\s_-]+[Ss](?<season>\d{1,2})[.\s_-]*[Ee](?<episode>\d{1,3})(?<rest>.*)$"""),
            hasSeriesGroup = true,
        ),
        // S01E02 at start of filename (when series name is in parent folder)
        EpisodePattern(
            Regex("""^[Ss](?<season>\d{1,2})[.\s_-]*[Ee](?<episode>\d{1,3})(?<rest>.*)$"""),
            hasSeriesGroup = false,
        ),
        // Show.Name.1x02.Episode.Title
        EpisodePattern(
            Regex("""^(?<series>.+?)[.\s_-]+(?<season>\d{1,2})[xX](?<episode>\d{1,3})(?<rest>.*)$"""),
            hasSeriesGroup = true,
        ),
        // Season 1 Episode 2
        EpisodePattern(
            Regex("""^(?<series>.+?)[.\s_-]+[Ss]eason[.\s_-]*(?<season>\d{1,2})[.\s_-]+[Ee]pisode[.\s_-]*(?<episode>\d{1,3})(?<rest>.*)$"""),
            hasSeriesGroup = true,
        ),
    )

    private val SEASON_FOLDER_REGEX = Regex("""^(?:[Ss]eason[.\s_-]*|[Ss])(\d{1,2})$""")
    private val LEADING_EPISODE_REGEX = Regex("""^(?:[Ee](?:pisode)?[.\s_-]*)?(\d{1,3})(?:[.\s_-]+(.*))?$""")
    private val YEAR_REGEX = Regex("""(?:^|[.\s_(\[-])((?:19|20)\d{2})(?:$|[.\s_)\]-])""")

    private val RELEASE_NOISE_REGEX = Regex(
        """(?i)\b(2160p|1080p|720p|480p|4k|uhd|hdr|hdr10|dv|dolby\.?vision|x264|x265|h\.?264|h\.?265|hevc|av1|vp9|xvid|divx|bluray|blu-ray|bdrip|brrip|web-dl|webdl|webrip|hdrip|dvdrip|remux|proper|repack|extended|unrated|directors\.?cut|aac|ac3|eac3|dts|dts-hd|truehd|atmos|10bit|8bit|mp3|flac|yify|rarbg|yts|etrg|amzn|nf|hulu|dsnp)\b""",
    )

    private val BRACKET_TAG_REGEX = Regex("""\[[^\]]*]|\([^)]*(?:1080p|720p|x264|x265|hevc|web|bluray)[^)]*\)""", RegexOption.IGNORE_CASE)
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    fun isSupportedVideoFile(fileName: String, mimeType: String?): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        if (ext in SUPPORTED_VIDEO_EXTENSIONS) return true
        return mimeType?.startsWith("video/", ignoreCase = true) == true
    }

    fun containerFormatFromName(fileName: String, mimeType: String?): String {
        val ext = fileName.substringAfterLast('.', "").uppercase(Locale.US)
        if (ext.isNotBlank() && ext != fileName.uppercase(Locale.US)) return ext
        return mimeType?.substringAfter('/')?.uppercase(Locale.US) ?: "VIDEO"
    }

    fun normalizeTitle(title: String): String =
        title.lowercase(Locale.US)
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()

    fun parse(
        fileName: String,
        parentFolderName: String? = null,
        grandParentFolderName: String? = null,
    ): ParsedMedia {
        val baseName = fileName.substringBeforeLast('.')

        for (pattern in EPISODE_PATTERNS) {
            val match = pattern.regex.matchEntire(baseName)
            if (match != null) {
                val rawSeries = if (pattern.hasSeriesGroup) {
                    match.groups["series"]?.value.orEmpty()
                } else {
                    ""
                }
                val seasonNum = match.groups["season"]?.value?.toIntOrNull() ?: 1
                val episodeNum = match.groups["episode"]?.value?.toIntOrNull() ?: 1
                val rest = match.groups["rest"]?.value.orEmpty()

                val seriesTitle = cleanTitle(rawSeries).ifBlank {
                    inferSeriesFromFolders(parentFolderName, grandParentFolderName)
                }
                val episodeTitle = cleanEpisodeTitle(rest, episodeNum)
                return ParsedMedia.Episode(
                    seriesTitle = seriesTitle.ifBlank { "Unknown Series" },
                    seasonNumber = seasonNum.coerceAtLeast(1),
                    episodeNumber = episodeNum.coerceAtLeast(1),
                    episodeTitle = episodeTitle,
                )
            }
        }

        // Folder-context fallback: e.g. "Breaking Bad/Season 2/03 - Bit by a Dead Bee.mkv"
        val folderSeasonMatch = parentFolderName?.trim()?.let { SEASON_FOLDER_REGEX.matchEntire(it) }
        if (folderSeasonMatch != null) {
            val seasonNum = folderSeasonMatch.groupValues[1].toIntOrNull() ?: 1
            val epMatch = LEADING_EPISODE_REGEX.matchEntire(baseName.trim())
            val epNum = epMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
            val rawEpTitle = epMatch?.groupValues?.getOrNull(2).orEmpty()
            val seriesTitle = cleanTitle(grandParentFolderName.orEmpty()).ifBlank { "Unknown Series" }
            return ParsedMedia.Episode(
                seriesTitle = seriesTitle,
                seasonNumber = seasonNum.coerceAtLeast(1),
                episodeNumber = epNum.coerceAtLeast(1),
                episodeTitle = cleanEpisodeTitle(rawEpTitle, epNum),
            )
        }

        val yearMatch = YEAR_REGEX.findAll(baseName).lastOrNull()
        val year = yearMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        val titlePortion = if (yearMatch != null) {
            baseName.substring(0, yearMatch.range.first)
        } else {
            baseName
        }
        val cleanedMovieTitle = cleanTitle(titlePortion).ifBlank { cleanTitle(baseName) }.ifBlank { baseName }
        return ParsedMedia.Movie(
            title = cleanedMovieTitle,
            year = year,
        )
    }

    private fun inferSeriesFromFolders(parent: String?, grandParent: String?): String {
        val trimmedParent = parent?.trim().orEmpty()
        if (trimmedParent.isNotEmpty() && !SEASON_FOLDER_REGEX.matches(trimmedParent)) {
            val cleaned = cleanTitle(trimmedParent)
            if (cleaned.isNotBlank()) return cleaned
        }
        return cleanTitle(grandParent.orEmpty())
    }

    private fun cleanEpisodeTitle(raw: String, episodeNumber: Int): String {
        val cleaned = cleanTitle(raw)
        return if (cleaned.isBlank()) "Episode $episodeNumber" else cleaned
    }

    fun cleanTitle(raw: String): String {
        var text = raw
        text = BRACKET_TAG_REGEX.replace(text, " ")
        text = text.replace('.', ' ').replace('_', ' ')
        val noiseMatch = RELEASE_NOISE_REGEX.find(text)
        if (noiseMatch != null && noiseMatch.range.first > 0) {
            text = text.substring(0, noiseMatch.range.first)
        } else {
            text = RELEASE_NOISE_REGEX.replace(text, " ")
        }
        text = text.trim(' ', '-', '_', '.', '(', ')', '[', ']')
        text = MULTI_SPACE_REGEX.replace(text, " ").trim()
        return text
    }
}
