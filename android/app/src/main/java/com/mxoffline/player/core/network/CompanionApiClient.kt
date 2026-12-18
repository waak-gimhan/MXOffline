package com.mxoffline.player.core.network

import com.mxoffline.player.core.datastore.CompanionAuthStore
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CompanionApiClient @Inject constructor(
    private val authStore: CompanionAuthStore,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedUrl: String? = null

    @Volatile
    private var cachedService: CompanionApiService? = null

    fun service(overrideBaseUrl: String? = null): CompanionApiService {
        val rawUrl = (overrideBaseUrl ?: authStore.session.value.serverBaseUrl)
            .trim()
            .trimEnd('/')
        val normalizedBase = "$rawUrl/"

        val existing = cachedService
        if (existing != null && cachedUrl == normalizedBase) {
            return existing
        }

        synchronized(this) {
            val recheck = cachedService
            if (recheck != null && cachedUrl == normalizedBase) {
                return recheck
            }
            val retrofit = Retrofit.Builder()
                .baseUrl(normalizedBase)
                .client(okHttpClient)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
            val service = retrofit.create(CompanionApiService::class.java)
            cachedUrl = normalizedBase
            cachedService = service
            return service
        }
    }
}
