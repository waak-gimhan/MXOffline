package com.mxoffline.player.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String,
)

@Serializable
data class RegisterRequestDto(
    val email: String,
    val password: String,
    @SerialName("display_name") val displayName: String,
)

@Serializable
data class RefreshRequestDto(
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class TokenPairDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("token_type") val tokenType: String,
    val user: UserDto,
)

@Serializable
data class RemoteSubtitleDto(
    val id: String,
    @SerialName("media_type") val mediaType: String,
    val title: String,
    @SerialName("series_id") val seriesId: Int? = null,
    @SerialName("season_number") val seasonNumber: Int? = null,
    @SerialName("episode_number") val episodeNumber: Int? = null,
    @SerialName("language_code") val languageCode: String,
    @SerialName("language_label") val languageLabel: String,
    val format: String,
    val sha256: String,
    @SerialName("license_type") val licenseType: String,
    val attribution: String? = null,
    @SerialName("download_count") val downloadCount: Int = 0,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class SubtitleSearchResponseDto(
    val total: Int,
    val items: List<RemoteSubtitleDto>,
)

@Serializable
data class WatchlistUpsertDto(
    val title: String,
    @SerialName("media_type") val mediaType: String,
    val status: String,
    @SerialName("series_id") val seriesId: Int? = null,
)

@Serializable
data class WatchlistItemDto(
    val id: Int,
    val title: String,
    @SerialName("media_type") val mediaType: String,
    val status: String,
    @SerialName("series_id") val seriesId: Int? = null,
    @SerialName("updated_at") val updatedAt: String,
)
