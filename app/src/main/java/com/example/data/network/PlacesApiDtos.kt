package com.example.data.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class NearbySearchRequest(
    val includedTypes: List<String> = listOf("hospital"),
    val maxResultCount: Int = 20,
    val rankPreference: String = "DISTANCE",
    val languageCode: String = "en",
    val regionCode: String = "IN",
    val locationRestriction: LocationRestriction
)

@JsonClass(generateAdapter = true)
data class TextSearchRequest(
    val textQuery: String,
    val includedType: String? = "hospital",
    val maxResultCount: Int = 20,
    val languageCode: String = "en",
    val regionCode: String = "IN",
    val openNow: Boolean? = null,
    val locationBias: LocationBias? = null
)

@JsonClass(generateAdapter = true)
data class LocationRestriction(
    val circle: CircleSpec
)

@JsonClass(generateAdapter = true)
data class LocationBias(
    val circle: CircleSpec
)

@JsonClass(generateAdapter = true)
data class CircleSpec(
    val center: LatLngDto,
    val radius: Double
)

@JsonClass(generateAdapter = true)
data class LatLngDto(
    val latitude: Double,
    val longitude: Double
)

@JsonClass(generateAdapter = true)
data class PlacesSearchResponse(
    val places: List<PlaceDto>? = emptyList()
)

@JsonClass(generateAdapter = true)
data class PlaceDto(
    val id: String? = null,
    val displayName: LocalizedTextDto? = null,
    val formattedAddress: String? = null,
    val location: LatLngDto? = null,
    val rating: Double? = null,
    val userRatingCount: Int? = null,
    val nationalPhoneNumber: String? = null,
    val internationalPhoneNumber: String? = null,
    val currentOpeningHours: OpeningHoursDto? = null,
    val regularOpeningHours: OpeningHoursDto? = null,
    val websiteUri: String? = null,
    val googleMapsUri: String? = null,
    val primaryType: String? = null,
    val primaryTypeDisplayName: LocalizedTextDto? = null,
    val types: List<String>? = null,
    val businessStatus: String? = null,
    val accessibilityOptions: AccessibilityOptionsDto? = null
)

@JsonClass(generateAdapter = true)
data class LocalizedTextDto(
    val text: String? = null,
    val languageCode: String? = null
)

@JsonClass(generateAdapter = true)
data class OpeningHoursDto(
    val openNow: Boolean? = null,
    val weekdayDescriptions: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class AccessibilityOptionsDto(
    val wheelchairAccessibleEntrance: Boolean? = null,
    val wheelchairAccessibleParking: Boolean? = null
)
