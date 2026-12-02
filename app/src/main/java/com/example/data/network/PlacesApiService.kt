package com.example.data.network

import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

interface PlacesApiService {

    @POST("v1/places:searchNearby")
    suspend fun searchNearby(
        @Header("X-Goog-Api-Key") apiKey: String,
        @Header("X-Goog-FieldMask") fieldMask: String = HOSPITAL_FIELD_MASK,
        @Body request: NearbySearchRequest
    ): PlacesSearchResponse

    @POST("v1/places:searchText")
    suspend fun searchText(
        @Header("X-Goog-Api-Key") apiKey: String,
        @Header("X-Goog-FieldMask") fieldMask: String = HOSPITAL_FIELD_MASK,
        @Body request: TextSearchRequest
    ): PlacesSearchResponse

    companion object {
        private const val BASE_URL = "https://places.googleapis.com/"

        const val HOSPITAL_FIELD_MASK =
            "places.id," +
                "places.displayName," +
                "places.formattedAddress," +
                "places.location," +
                "places.rating," +
                "places.userRatingCount," +
                "places.nationalPhoneNumber," +
                "places.internationalPhoneNumber," +
                "places.currentOpeningHours," +
                "places.regularOpeningHours," +
                "places.websiteUri," +
                "places.googleMapsUri," +
                "places.primaryType," +
                "places.primaryTypeDisplayName," +
                "places.types," +
                "places.businessStatus," +
                "places.accessibilityOptions"

        fun create(context: android.content.Context): PlacesApiService {
            val appIdentity = AppSignatureHelper.getAppIdentity(context.applicationContext)
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val requestBuilder = chain.request().newBuilder()
                        .header("X-Android-Package", appIdentity.packageName)
                    appIdentity.sha1HeaderHex?.let { sha1Hex ->
                        requestBuilder.header("X-Android-Cert", sha1Hex)
                    }
                    chain.proceed(requestBuilder.build())
                }
                .addInterceptor(logging)
                .build()

            val moshi = Moshi.Builder().build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(PlacesApiService::class.java)
        }
    }
}
