package com.mxoffline.player.core.network

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface CompanionApiService {
    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequestDto): TokenPairDto

    @POST("api/v1/auth/register")
    suspend fun register(@Body body: RegisterRequestDto): TokenPairDto

    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequestDto): TokenPairDto

    @POST("api/v1/auth/logout")
    suspend fun logout(@Body body: RefreshRequestDto): Response<Unit>

    @GET("api/v1/subtitles/search")
    suspend fun searchSubtitles(
        @Query("q") query: String,
        @Query("media_type") mediaType: String? = null,
        @Query("season") season: Int? = null,
        @Query("episode") episode: Int? = null,
        @Query("language_code") languageCode: String? = null,
        @Query("limit") limit: Int = 25,
    ): SubtitleSearchResponseDto

    @Streaming
    @GET("api/v1/subtitles/{subtitleId}/download")
    suspend fun downloadSubtitle(@Path("subtitleId") subtitleId: String): Response<ResponseBody>

    @GET("api/v1/watchlist")
    suspend fun getWatchlist(@Header("Authorization") bearerToken: String): List<WatchlistItemDto>

    @POST("api/v1/watchlist")
    suspend fun upsertWatchlist(
        @Header("Authorization") bearerToken: String,
        @Body body: WatchlistUpsertDto,
    ): WatchlistItemDto

    @DELETE("api/v1/watchlist/{itemId}")
    suspend fun deleteWatchlist(
        @Header("Authorization") bearerToken: String,
        @Path("itemId") itemId: Int,
    ): Response<Unit>
}
