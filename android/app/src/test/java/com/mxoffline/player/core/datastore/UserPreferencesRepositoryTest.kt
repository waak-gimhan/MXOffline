package com.mxoffline.player.core.datastore

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mxoffline.player.core.model.OrientationMode
import com.mxoffline.player.core.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UserPreferencesRepositoryTest {

    @Test
    fun updatesAndReadsThemeSpeedOrientationAndSubtitles() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)

        val defaults = repo.preferences.first()
        assertEquals(ThemeMode.DARK, defaults.themeMode)
        assertEquals(1.0f, defaults.defaultPlaybackSpeed, 0.001f)

        repo.setThemeMode(ThemeMode.LIGHT)
        repo.setDefaultPlaybackSpeed(1.5f)
        repo.setDefaultOrientation(OrientationMode.LANDSCAPE)
        repo.setDefaultSubtitleLanguage("ES")
        repo.setSubtitleFontSize(22f)
        repo.setAutoPlayNextEpisode(false)

        val updated = repo.preferences.first()
        assertEquals(ThemeMode.LIGHT, updated.themeMode)
        assertEquals(1.5f, updated.defaultPlaybackSpeed, 0.001f)
        assertEquals(OrientationMode.LANDSCAPE, updated.defaultOrientation)
        assertEquals("es", updated.defaultSubtitleLanguage)
        assertEquals(22f, updated.subtitleFontSizeSp, 0.001f)
        assertFalse(updated.autoPlayNextEpisode)
    }
}
