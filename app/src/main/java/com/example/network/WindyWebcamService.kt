package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

/**
 * Retrofit client for Windy Webcams API v3 (https://api.windy.com/webcams/api/v3/webcams).
 * Image URLs returned by the free tier contain short-lived tokens (10 minutes).
 */
interface WindyWebcamApiService {
    @GET("webcams/api/v3/webcams")
    suspend fun getNearbyWebcams(
        @Header("x-windy-api-key") apiKey: String,
        @Query("nearby") nearby: String,
        @Query("include") include: String = "images,location,player,urls",
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0,
        @Query("lang") lang: String = "en"
    ): WindyWebcamsResponse
}

object WindyWebcamNetwork {
    private val moshi = com.squareup.moshi.Moshi.Builder().build()

    val service: WindyWebcamApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.windy.com/")
            .client(NetworkModule.sharedOkHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(WindyWebcamApiService::class.java)
    }
}

@JsonClass(generateAdapter = true)
data class WindyWebcamsResponse(
    val total: Int? = null,
    val webcams: List<WindyWebcamDto>? = null,
    val result: WindyWebcamsLegacyResultDto? = null
)

@JsonClass(generateAdapter = true)
data class WindyWebcamsLegacyResultDto(
    val total: Int? = null,
    val webcams: List<WindyWebcamDto>? = null
)

@JsonClass(generateAdapter = true)
data class WindyWebcamDto(
    val webcamId: String? = null,
    val id: String? = null,
    val title: String? = null,
    val status: String? = null,
    val lastUpdatedOn: String? = null,
    val updatedAt: String? = null,
    val location: WindyWebcamLocationDto? = null,
    val images: WindyWebcamImagesDto? = null,
    val player: WindyWebcamPlayerDto? = null,
    val urls: WindyWebcamUrlsDto? = null
)

@JsonClass(generateAdapter = true)
data class WindyWebcamLocationDto(
    val city: String? = null,
    val region: String? = null,
    val country: String? = null,
    @Json(name = "country_code") val countryCodeSnake: String? = null,
    val countryCode: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timezone: String? = null
)

@JsonClass(generateAdapter = true)
data class WindyWebcamImagesDto(
    val current: WindyWebcamImageSetDto? = null,
    val daylight: WindyWebcamImageSetDto? = null
)

@JsonClass(generateAdapter = true)
data class WindyWebcamImageSetDto(
    val icon: String? = null,
    val preview: String? = null,
    val thumbnail: String? = null,
    val full: String? = null
)

@JsonClass(generateAdapter = true)
data class WindyWebcamPlayerDto(
    val day: String? = null,
    val month: String? = null,
    val year: String? = null,
    val live: String? = null
)

@JsonClass(generateAdapter = true)
data class WindyWebcamUrlsDto(
    val detail: String? = null
)
