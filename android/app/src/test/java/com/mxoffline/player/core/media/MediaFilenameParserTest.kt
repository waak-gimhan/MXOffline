package com.mxoffline.player.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFilenameParserTest {

    @Test
    fun parsesStandardSxxExxEpisodeWithTitle() {
        val parsed = MediaFilenameParser.parse("Breaking.Bad.S02E05.Breakage.1080p.BluRay.x264.mkv")
        assertTrue(parsed is ParsedMedia.Episode)
        val ep = parsed as ParsedMedia.Episode
        assertEquals("Breaking Bad", ep.seriesTitle)
        assertEquals(2, ep.seasonNumber)
        assertEquals(5, ep.episodeNumber)
        assertEquals("Breakage", ep.episodeTitle)
    }

    @Test
    fun parses1x02AndSeasonEpisodeFormats() {
        val p1 = MediaFilenameParser.parse("Dark.1x03.Past.and.Present.mp4") as ParsedMedia.Episode
        assertEquals("Dark", p1.seriesTitle)
        assertEquals(1, p1.seasonNumber)
        assertEquals(3, p1.episodeNumber)
        assertEquals("Past and Present", p1.episodeTitle)

        val p2 = MediaFilenameParser.parse("Chernobyl Season 1 Episode 4 The Happiness of All Mankind.mkv") as ParsedMedia.Episode
        assertEquals("Chernobyl", p2.seriesTitle)
        assertEquals(1, p2.seasonNumber)
        assertEquals(4, p2.episodeNumber)
        assertEquals("The Happiness of All Mankind", p2.episodeTitle)
    }

    @Test
    fun infersSeriesFromParentFoldersWhenFilenameHasOnlySeasonEpisode() {
        val parsed = MediaFilenameParser.parse(
            fileName = "S03E07.mkv",
            parentFolderName = "Season 3",
            grandParentFolderName = "The Expanse",
        ) as ParsedMedia.Episode
        assertEquals("The Expanse", parsed.seriesTitle)
        assertEquals(3, parsed.seasonNumber)
        assertEquals(7, parsed.episodeNumber)
        assertEquals("Episode 7", parsed.episodeTitle)

        val folderFallback = MediaFilenameParser.parse(
            fileName = "04 - The One With the Cake.avi",
            parentFolderName = "Season 10",
            grandParentFolderName = "Friends",
        ) as ParsedMedia.Episode
        assertEquals("Friends", folderFallback.seriesTitle)
        assertEquals(10, folderFallback.seasonNumber)
        assertEquals(4, folderFallback.episodeNumber)
        assertEquals("The One With the Cake", folderFallback.episodeTitle)
    }

    @Test
    fun parsesMovieTitleAndYearAndStripsReleaseTags() {
        val movie = MediaFilenameParser.parse("Interstellar.2014.2160p.UHD.BluRay.x265.HDR-YTS.mkv") as ParsedMedia.Movie
        assertEquals("Interstellar", movie.title)
        assertEquals(2014, movie.year)

        val movieNoYear = MediaFilenameParser.parse("[Sample] Big_Buck_Bunny_1080p.webm") as ParsedMedia.Movie
        assertEquals("Big Buck Bunny", movieNoYear.title)
        assertNull(movieNoYear.year)
    }

    @Test
    fun detectsSupportedVideoExtensionsAndMimeTypes() {
        assertTrue(MediaFilenameParser.isSupportedVideoFile("movie.mkv", null))
        assertTrue(MediaFilenameParser.isSupportedVideoFile("clip.avi", "video/x-msvideo"))
        assertTrue(MediaFilenameParser.isSupportedVideoFile("stream", "video/mp4"))
        assertFalse(MediaFilenameParser.isSupportedVideoFile("subtitles.srt", "application/x-subrip"))
        assertFalse(MediaFilenameParser.isSupportedVideoFile("cover.jpg", "image/jpeg"))
    }
}
