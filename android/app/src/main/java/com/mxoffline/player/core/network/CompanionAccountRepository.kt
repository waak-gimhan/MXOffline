package com.mxoffline.player.core.network

import com.mxoffline.player.core.datastore.CompanionAuthStore
import com.mxoffline.player.core.datastore.CompanionSessionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CompanionAccountRepository @Inject constructor(
    private val authStore: CompanionAuthStore,
    private val apiClient: CompanionApiClient,
) {
    val session: StateFlow<CompanionSessionState> = authStore.session

    fun updateServerUrl(url: String) {
        authStore.setServerBaseUrl(url)
    }

    suspend fun login(email: String, password: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val tokens = apiClient.service().login(LoginRequestDto(email.trim(), password))
            authStore.saveSession(
                accessToken = tokens.accessToken,
                refreshToken = tokens.refreshToken,
                email = tokens.user.email,
                displayName = tokens.user.displayName,
            )
        }
    }

    suspend fun register(email: String, password: String, displayName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val tokens = apiClient.service().register(
                    RegisterRequestDto(
                        email = email.trim(),
                        password = password,
                        displayName = displayName.trim(),
                    ),
                )
                authStore.saveSession(
                    accessToken = tokens.accessToken,
                    refreshToken = tokens.refreshToken,
                    email = tokens.user.email,
                    displayName = tokens.user.displayName,
                )
            }
        }

    suspend fun logout() = withContext(Dispatchers.IO) {
        val refresh = authStore.session.value.refreshToken
        if (!refresh.isNullOrBlank()) {
            runCatching { apiClient.service().logout(RefreshRequestDto(refresh)) }
        }
        authStore.clearSession()
    }

    suspend fun fetchWatchlist(): Result<List<WatchlistItemDto>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = authStore.session.value.accessToken
                ?: error("Sign in required to sync watchlist.")
            apiClient.service().getWatchlist("Bearer $token")
        }
    }

    suspend fun upsertWatchlist(title: String, mediaType: String, status: String): Result<WatchlistItemDto> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = authStore.session.value.accessToken
                    ?: error("Sign in required to sync watchlist.")
                apiClient.service().upsertWatchlist(
                    bearerToken = "Bearer $token",
                    body = WatchlistUpsertDto(title = title, mediaType = mediaType, status = status),
                )
            }
        }
}
