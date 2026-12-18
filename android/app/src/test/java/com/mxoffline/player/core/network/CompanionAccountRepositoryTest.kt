package com.mxoffline.player.core.network

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mxoffline.player.core.datastore.CompanionAuthStore
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CompanionAccountRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var accountRepo: CompanionAccountRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        server = MockWebServer()
        server.start()
        val authStore = CompanionAuthStore(context)
        authStore.setServerBaseUrl(server.url("/").toString())
        accountRepo = CompanionAccountRepository(authStore, CompanionApiClient(authStore))
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun loginWatchlistSyncAndLogoutFlowSucceeds() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "access_token": "jwt-access-123",
                  "refresh_token": "refresh-token-456",
                  "token_type": "bearer",
                  "user": {
                    "id": "u-1",
                    "email": "user@example.com",
                    "display_name": "Viewer",
                    "created_at": "2026-12-18T00:00:00Z"
                  }
                }
                """.trimIndent(),
            ),
        )
        server.enqueue(
            MockResponse().setBody(
                """
                [
                  {
                    "id": 1,
                    "title": "Severance",
                    "media_type": "series",
                    "status": "watching",
                    "updated_at": "2026-12-18T00:00:00Z"
                  }
                ]
                """.trimIndent(),
            ),
        )
        server.enqueue(MockResponse().setResponseCode(204))

        assertTrue(accountRepo.login("user@example.com", "Password123").isSuccess)
        assertTrue(accountRepo.session.value.isSignedIn)
        assertEquals("Viewer", accountRepo.session.value.userDisplayName)

        val watchlist = accountRepo.fetchWatchlist().getOrThrow()
        assertEquals(1, watchlist.size)
        assertEquals("Severance", watchlist[0].title)

        accountRepo.logout()
        assertFalse(accountRepo.session.value.isSignedIn)
    }
}
