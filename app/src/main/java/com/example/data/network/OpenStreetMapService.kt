package com.example.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class OverpassResponse(
    val elements: List<OverpassElement>? = emptyList()
)

@JsonClass(generateAdapter = true)
data class OverpassElement(
    val type: String? = null,
    val id: Long? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val center: OverpassCenter? = null,
    val tags: Map<String, String>? = null
)

@JsonClass(generateAdapter = true)
data class OverpassCenter(
    val lat: Double,
    val lon: Double
)

@JsonClass(generateAdapter = true)
data class NominatimPlaceDto(
    @Json(name = "place_id") val placeId: Long? = null,
    @Json(name = "lat") val lat: String? = null,
    @Json(name = "lon") val lon: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "display_name") val displayName: String? = null,
    @Json(name = "type") val type: String? = null,
    @Json(name = "extratags") val extraTags: Map<String, String>? = null
)

interface OpenStreetMapApiService {

    @FormUrlEncoded
    @POST
    suspend fun queryOverpass(
        @Url url: String,
        @Field("data") query: String
    ): OverpassResponse

    @GET("https://nominatim.openstreetmap.org/search")
    suspend fun searchNominatim(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("countrycodes") countryCodes: String = "in",
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("extratags") extraTags: Int = 1,
        @Query("limit") limit: Int = 20
    ): List<NominatimPlaceDto>

    companion object {
        const val OVERPASS_PRIMARY_URL = "https://overpass-api.de/api/interpreter"
        const val OVERPASS_MIRROR_URL = "https://overpass.kumi.systems/api/interpreter"
        const val USER_AGENT = "MediMapIndia-Android/1.0 (https://medimap.india.app)"

        fun create(): OpenStreetMapApiService {
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json")
                        .build()
                    chain.proceed(request)
                }
                .build()

            val moshi = Moshi.Builder().build()

            return Retrofit.Builder()
                .baseUrl("https://nominatim.openstreetmap.org/")
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(OpenStreetMapApiService::class.java)
        }
    }
}
