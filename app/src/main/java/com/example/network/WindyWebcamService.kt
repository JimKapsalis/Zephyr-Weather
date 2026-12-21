package com.example.network

import com.squareup.moshi.FromJson
import com.squareup.moshi.Json
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.ToJson
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Query

/**
 * Retrofit client for Windy Webcams API v3 (https://api.windy.com/webcams/api/v3/webcams).
 * Image URLs returned by the free tier contain short-lived tokens (10 minutes).
 */
interface WindyWebcamApiService {
    @Headers("Cache-Control: no-cache", "Pragma: no-cache")
    @GET("webcams/api/v3/webcams")
    suspend fun getNearbyWebcams(
        @Header("x-windy-api-key") apiKey: String,
        @Query("nearby") nearby: String,
        @Query("include") include: String = "images,location,player,urls",
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0,
        @Query("lang") lang: String? = "en"
    ): WindyWebcamsResponse
}

/**
 * Resilient Moshi adapter for [WindyWebcamPlayerDto] that safely parses Windy API v3 player fields
 * whether `live` / `day` / `month` / `year` arrive as a plain String URL OR a nested JSON object
 * (such as `{"embed": "https://...", "type": "hls"}`).
 */
class WindyWebcamPlayerAdapter : JsonAdapter<WindyWebcamPlayerDto>() {
    @FromJson
    override fun fromJson(reader: JsonReader): WindyWebcamPlayerDto? {
        if (reader.peek() == JsonReader.Token.NULL) {
            reader.nextNull<Unit>()
            return null
        }
        if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
            reader.skipValue()
            return null
        }
        var day: String? = null
        var month: String? = null
        var year: String? = null
        var live: String? = null
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "day" -> day = readFlexibleUrl(reader)
                "month" -> month = readFlexibleUrl(reader)
                "year" -> year = readFlexibleUrl(reader)
                "live" -> live = readFlexibleUrl(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return WindyWebcamPlayerDto(day = day, month = month, year = year, live = live)
    }

    @ToJson
    override fun toJson(writer: JsonWriter, value: WindyWebcamPlayerDto?) {
        if (value == null) {
            writer.nullValue()
            return
        }
        writer.beginObject()
        value.day?.let { writer.name("day").value(it) }
        value.month?.let { writer.name("month").value(it) }
        value.year?.let { writer.name("year").value(it) }
        value.live?.let { writer.name("live").value(it) }
        writer.endObject()
    }

    private fun readFlexibleUrl(reader: JsonReader): String? {
        return when (reader.peek()) {
            JsonReader.Token.NULL -> {
                reader.nextNull<Unit>()
                null
            }
            JsonReader.Token.STRING, JsonReader.Token.NUMBER -> reader.nextString()
            JsonReader.Token.BEGIN_OBJECT -> {
                var extracted: String? = null
                reader.beginObject()
                while (reader.hasNext()) {
                    val key = reader.nextName()
                    if ((key == "embed" || key == "url" || key == "live" || key == "day") &&
                        reader.peek() == JsonReader.Token.STRING
                    ) {
                        val candidate = reader.nextString()
                        if (extracted.isNullOrBlank() && candidate.isNotBlank()) {
                            extracted = candidate
                        }
                    } else {
                        reader.skipValue()
                    }
                }
                reader.endObject()
                extracted
            }
            else -> {
                reader.skipValue()
                null
            }
        }
    }
}

object WindyWebcamNetwork {
    internal val moshi: com.squareup.moshi.Moshi = com.squareup.moshi.Moshi.Builder()
        .add(WindyWebcamPlayerDto::class.java, WindyWebcamPlayerAdapter().nullSafe())
        .build()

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
    val toDay: String? = null,
    val full: String? = null
)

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
