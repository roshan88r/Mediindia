package com.example.data.repository

import com.example.BuildConfig
import com.example.data.location.LocationRepository
import com.example.data.model.Hospital
import com.example.data.model.HospitalFilter
import com.example.data.model.SortOrder
import com.example.data.network.CircleSpec
import com.example.data.network.LatLngDto
import com.example.data.network.LocationBias
import com.example.data.network.LocationRestriction
import com.example.data.network.NearbySearchRequest
import com.example.data.network.NominatimPlaceDto
import com.example.data.network.OpenStreetMapApiService
import com.example.data.network.OverpassElement
import com.example.data.network.PlaceDto
import com.example.data.network.PlacesApiService
import com.example.data.network.TextSearchRequest
import com.google.android.gms.maps.model.LatLng
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException
import java.util.Locale

enum class HospitalDataSource(val label: String) {
    GOOGLE_PLACES("Google Maps Platform"),
    OPEN_STREET_MAP("OpenStreetMap Live")
}

sealed interface HospitalSearchResult {
    data class Success(
        val hospitals: List<Hospital>,
        val dataSource: HospitalDataSource,
        val googleAuthNotice: String? = null
    ) : HospitalSearchResult

    data class Error(val message: String, val isApiKeyError: Boolean = false) : HospitalSearchResult
}

class HospitalRepository(
    private val placesApiService: PlacesApiService,
    private val osmApiService: OpenStreetMapApiService,
    private val apiKeyProvider: () -> String = { BuildConfig.MAPS_API_KEY }
) {

    fun isApiKeyConfigured(): Boolean {
        val key = apiKeyProvider().trim()
        return key.isNotEmpty() &&
            key != "MY_MAPS_API_KEY" &&
            !key.startsWith("YOUR_")
    }

    suspend fun searchHospitals(
        center: LatLng,
        radiusMeters: Double,
        query: String,
        filter: HospitalFilter,
        sortOrder: SortOrder
    ): HospitalSearchResult {
        var googleAuthNotice: String? = null

        // 1. Primary source: Google Places API (New) when API key is configured
        if (isApiKeyConfigured()) {
            try {
                val googleHospitals = searchGooglePlaces(
                    apiKey = apiKeyProvider().trim(),
                    center = center,
                    radiusMeters = radiusMeters,
                    query = query.trim(),
                    filter = filter,
                    sortOrder = sortOrder
                )
                return HospitalSearchResult.Success(
                    hospitals = googleHospitals,
                    dataSource = HospitalDataSource.GOOGLE_PLACES
                )
            } catch (e: HttpException) {
                val code = e.code()
                val detail = extractGoogleErrorMessage(e)
                if (code == 400 || code == 401 || code == 403) {
                    googleAuthNotice = buildString {
                        append("Google Maps Platform authorization failed (HTTP $code). ")
                        if (!detail.isNullOrBlank()) {
                            append(detail)
                            append(" ")
                        }
                        append("Showing live OpenStreetMap hospitals until Maps SDK for Android & Places API (New) are enabled on your key.")
                    }
                } else {
                    googleAuthNotice = detail ?: "Google Places temporarily unavailable (HTTP $code). Showing live OpenStreetMap hospitals."
                }
            } catch (_: IOException) {
                return HospitalSearchResult.Error(
                    message = "No internet connection. Check your network and try again."
                )
            } catch (_: Exception) {
                googleAuthNotice = "Google Places unavailable. Showing live OpenStreetMap hospitals."
            }
        } else {
            googleAuthNotice = "Add MAPS_API_KEY in AI Studio Secrets with Maps SDK for Android & Places API (New) enabled to use Google Places."
        }

        // 2. Live real-data fallback: OpenStreetMap Overpass + Nominatim across India
        return try {
            val osmHospitals = searchOpenStreetMap(
                center = center,
                radiusMeters = radiusMeters,
                query = query.trim(),
                filter = filter,
                sortOrder = sortOrder
            )
            HospitalSearchResult.Success(
                hospitals = osmHospitals,
                dataSource = HospitalDataSource.OPEN_STREET_MAP,
                googleAuthNotice = googleAuthNotice
            )
        } catch (_: IOException) {
            HospitalSearchResult.Error(
                message = "No internet connection. Check your network and try again."
            )
        } catch (e: Exception) {
            HospitalSearchResult.Error(
                message = e.localizedMessage ?: "Unable to fetch nearby hospitals right now. Please retry."
            )
        }
    }

    private suspend fun searchGooglePlaces(
        apiKey: String,
        center: LatLng,
        radiusMeters: Double,
        query: String,
        filter: HospitalFilter,
        sortOrder: SortOrder
    ): List<Hospital> {
        val response = if (query.isNotEmpty() || filter.searchKeyword != null) {
            val composedQuery = buildTextQuery(query, filter)
            placesApiService.searchText(
                apiKey = apiKey,
                request = TextSearchRequest(
                    textQuery = composedQuery,
                    includedType = "hospital",
                    maxResultCount = 20,
                    regionCode = "IN",
                    openNow = if (filter == HospitalFilter.OPEN_NOW) true else null,
                    locationBias = LocationBias(
                        circle = CircleSpec(
                            center = LatLngDto(center.latitude, center.longitude),
                            radius = if (query.isEmpty()) radiusMeters else radiusMeters.coerceAtLeast(25_000.0)
                        )
                    )
                )
            )
        } else {
            placesApiService.searchNearby(
                apiKey = apiKey,
                request = NearbySearchRequest(
                    includedTypes = listOf("hospital"),
                    maxResultCount = 20,
                    rankPreference = if (sortOrder == SortOrder.NEAREST) "DISTANCE" else "POPULARITY",
                    regionCode = "IN",
                    locationRestriction = LocationRestriction(
                        circle = CircleSpec(
                            center = LatLngDto(center.latitude, center.longitude),
                            radius = radiusMeters
                        )
                    )
                )
            )
        }

        val mapped = response.places
            .orEmpty()
            .mapNotNull { it.toHospital(center) }
            .filter { it.businessStatus != "CLOSED_PERMANENTLY" }

        return applyFilterAndSort(mapped, filter, sortOrder)
    }

    private suspend fun searchOpenStreetMap(
        center: LatLng,
        radiusMeters: Double,
        query: String,
        filter: HospitalFilter,
        sortOrder: SortOrder
    ): List<Hospital> {
        if (query.isNotEmpty()) {
            val composedQuery = buildTextQuery(query, filter)
            val nominatimResults = osmApiService.searchNominatim(query = composedQuery)
            val mapped = nominatimResults.mapNotNull { it.toHospital(center) }
            if (mapped.isNotEmpty()) {
                return applyFilterAndSort(mapped, filter, sortOrder)
            }
        }

        val radiusInt = radiusMeters.toInt().coerceIn(1500, 25000)
        val latStr = String.format(Locale.US, "%.6f", center.latitude)
        val lonStr = String.format(Locale.US, "%.6f", center.longitude)

        val overpassQuery = """
            [out:json][timeout:18];
            (
              node["amenity"="hospital"](around:$radiusInt,$latStr,$lonStr);
              way["amenity"="hospital"](around:$radiusInt,$latStr,$lonStr);
              relation["amenity"="hospital"](around:$radiusInt,$latStr,$lonStr);
            );
            out center tags 40;
        """.trimIndent()

        val response = try {
            osmApiService.queryOverpass(OpenStreetMapApiService.OVERPASS_PRIMARY_URL, overpassQuery)
        } catch (_: Exception) {
            osmApiService.queryOverpass(OpenStreetMapApiService.OVERPASS_MIRROR_URL, overpassQuery)
        }

        val rawList = response.elements
            .orEmpty()
            .mapNotNull { it.toHospital(center) }
            .distinctBy { it.name.lowercase(Locale.US) }

        val specialtyFiltered = if (filter.searchKeyword != null) {
            val matching = rawList.filter { hospital ->
                matchesSpecialtyFilter(hospital, filter)
            }
            // If OSM tags don't annotate specialty on every node, keep nearby hospitals sorted with matches first
            if (matching.isNotEmpty()) matching else rawList
        } else {
            rawList
        }

        val queryFiltered = if (query.isNotEmpty()) {
            val tokens = query.lowercase(Locale.US).split(" ").filter { it.length >= 2 }
            val matches = specialtyFiltered.filter { h ->
                val haystack = "${h.name} ${h.address} ${h.primaryTypeLabel.orEmpty()}".lowercase(Locale.US)
                tokens.any { haystack.contains(it) }
            }
            if (matches.isNotEmpty()) matches else specialtyFiltered
        } else {
            specialtyFiltered
        }

        return applyFilterAndSort(queryFiltered, filter, sortOrder)
    }

    private fun matchesSpecialtyFilter(hospital: Hospital, filter: HospitalFilter): Boolean {
        val text = "${hospital.name} ${hospital.primaryTypeLabel.orEmpty()} ${hospital.address}".lowercase(Locale.US)
        return when (filter) {
            HospitalFilter.ALL -> true
            HospitalFilter.OPEN_NOW -> hospital.isOpenNow == true || hospital.isOpen24Hours
            HospitalFilter.EMERGENCY_24X7 -> hospital.isOpen24Hours || text.contains("emergency") || text.contains("trauma")
            HospitalFilter.GOVERNMENT -> text.contains("government") || text.contains("govt") ||
                text.contains("aiims") || text.contains("civil") || text.contains("district") ||
                text.contains("general hospital") || text.contains("esi") || text.contains("safdarjung")
            HospitalFilter.MULTI_SPECIALTY -> text.contains("multi") || text.contains("super") || text.contains("apollo") ||
                text.contains("fortis") || text.contains("max") || text.contains("manipal") || text.contains("medanta")
            HospitalFilter.MATERNITY -> text.contains("maternity") || text.contains("women") || text.contains("gynae") || text.contains("mother")
            HospitalFilter.CARDIAC -> text.contains("heart") || text.contains("cardiac") || text.contains("cardio")
            HospitalFilter.EYE_CARE -> text.contains("eye") || text.contains("ophthalm") || text.contains("vision") || text.contains("netra")
            HospitalFilter.PEDIATRIC -> text.contains("child") || text.contains("pediatric") || text.contains("paediatric") || text.contains("shishu")
        }
    }

    private fun applyFilterAndSort(
        input: List<Hospital>,
        filter: HospitalFilter,
        sortOrder: SortOrder
    ): List<Hospital> {
        var list = input
        if (filter == HospitalFilter.OPEN_NOW) {
            val openOnly = list.filter { it.isOpenNow == true || it.isOpen24Hours }
            if (openOnly.isNotEmpty()) list = openOnly
        }
        return if (filter == HospitalFilter.EMERGENCY_24X7) {
            list.sortedWith(
                compareByDescending<Hospital> { it.isOpen24Hours }
                    .thenBy { if (sortOrder == SortOrder.NEAREST) it.distanceKm else -(it.rating ?: 0.0) }
            )
        } else {
            when (sortOrder) {
                SortOrder.NEAREST -> list.sortedBy { it.distanceKm }
                SortOrder.TOP_RATED -> list.sortedWith(
                    compareByDescending<Hospital> { it.rating ?: 0.0 }
                        .thenByDescending { it.userRatingCount ?: 0 }
                        .thenBy { it.distanceKm }
                )
            }
        }
    }

    private fun extractGoogleErrorMessage(e: HttpException): String? {
        return try {
            val raw = e.response()?.errorBody()?.string() ?: return null
            JSONObject(raw).optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildTextQuery(userQuery: String, filter: HospitalFilter): String {
        val parts = mutableListOf<String>()
        if (userQuery.isNotEmpty()) {
            parts.add(userQuery)
            if (!userQuery.contains("hospital", ignoreCase = true) &&
                !userQuery.contains("clinic", ignoreCase = true) &&
                !userQuery.contains("aiims", ignoreCase = true) &&
                !userQuery.contains("medical", ignoreCase = true)
            ) {
                parts.add("hospital")
            }
        }
        filter.searchKeyword?.let { keyword ->
            if (userQuery.isEmpty() || !userQuery.contains(keyword, ignoreCase = true)) {
                parts.add(keyword)
            }
        }
        if (parts.none { it.contains("india", ignoreCase = true) } && userQuery.isNotEmpty()) {
            parts.add("India")
        }
        return parts.joinToString(" ").trim()
    }

    private fun PlaceDto.toHospital(referenceCenter: LatLng): Hospital? {
        val placeId = id ?: return null
        val lat = location?.latitude ?: return null
        val lng = location.longitude
        val name = displayName?.text?.takeIf { it.isNotBlank() } ?: return null

        val hoursList = currentOpeningHours?.weekdayDescriptions
            ?: regularOpeningHours?.weekdayDescriptions
            ?: emptyList()

        val is24Hours = hoursList.any { line ->
            line.contains("Open 24 hours", ignoreCase = true)
        }

        val openNow = currentOpeningHours?.openNow ?: regularOpeningHours?.openNow

        val distanceKm = LocationRepository.haversineDistanceKm(
            referenceCenter.latitude,
            referenceCenter.longitude,
            lat,
            lng
        )

        return Hospital(
            id = placeId,
            name = name,
            address = formattedAddress ?: "India",
            latitude = lat,
            longitude = lng,
            distanceKm = distanceKm,
            rating = rating,
            userRatingCount = userRatingCount,
            phoneNumber = nationalPhoneNumber ?: internationalPhoneNumber,
            isOpenNow = openNow,
            isOpen24Hours = is24Hours,
            weekdayHours = hoursList,
            websiteUri = websiteUri,
            googleMapsUri = googleMapsUri,
            primaryTypeLabel = primaryTypeDisplayName?.text,
            wheelchairAccessible = accessibilityOptions?.wheelchairAccessibleEntrance == true,
            businessStatus = businessStatus
        )
    }

    private fun OverpassElement.toHospital(referenceCenter: LatLng): Hospital? {
        val elementId = id ?: return null
        val lat = this.lat ?: center?.lat ?: return null
        val lon = this.lon ?: center?.lon ?: return null
        val tagMap = tags ?: return null
        val name = tagMap["name"]?.takeIf { it.isNotBlank() }
            ?: tagMap["name:en"]?.takeIf { it.isNotBlank() }
            ?: return null

        val addressParts = listOfNotNull(
            tagMap["addr:full"],
            listOfNotNull(tagMap["addr:housenumber"], tagMap["addr:street"])
                .joinToString(" ")
                .takeIf { it.isNotBlank() },
            tagMap["addr:suburb"] ?: tagMap["addr:neighbourhood"],
            tagMap["addr:city"] ?: tagMap["addr:district"],
            tagMap["addr:state"],
            tagMap["addr:postcode"]
        ).distinct()
        val address = addressParts.joinToString(", ").ifBlank { "India" }

        val openingHoursRaw = tagMap["opening_hours"]
        val isEmergency = tagMap["emergency"].equals("yes", ignoreCase = true)
        val is24Hours = openingHoursRaw?.contains("24/7", ignoreCase = true) == true || isEmergency
        val phone = tagMap["phone"] ?: tagMap["contact:phone"] ?: tagMap["emergency:phone"]
        val website = tagMap["website"] ?: tagMap["contact:website"]
        val specialty = tagMap["healthcare:speciality"]
            ?.replace("_", " ")
            ?.replace(";", ", ")
            ?.replaceFirstChar { it.uppercase() }
            ?: tagMap["operator:type"]?.takeIf { it.equals("government", ignoreCase = true) || it.equals("public", ignoreCase = true) }
                ?.let { "Government Hospital" }
            ?: if (isEmergency) "Emergency Hospital" else "Hospital"

        val distanceKm = LocationRepository.haversineDistanceKm(
            referenceCenter.latitude,
            referenceCenter.longitude,
            lat,
            lon
        )

        return Hospital(
            id = "osm_${type.orEmpty()}_$elementId",
            name = name,
            address = address,
            latitude = lat,
            longitude = lon,
            distanceKm = distanceKm,
            rating = null,
            userRatingCount = null,
            phoneNumber = phone,
            isOpenNow = if (is24Hours) true else null,
            isOpen24Hours = is24Hours,
            weekdayHours = openingHoursRaw?.let { listOf("Hours: $it") } ?: emptyList(),
            websiteUri = website,
            googleMapsUri = "https://www.google.com/maps/search/?api=1&query=$lat,$lon",
            primaryTypeLabel = specialty,
            wheelchairAccessible = tagMap["wheelchair"].equals("yes", ignoreCase = true),
            businessStatus = "OPERATIONAL"
        )
    }

    private fun NominatimPlaceDto.toHospital(referenceCenter: LatLng): Hospital? {
        val pid = placeId ?: return null
        val latD = lat?.toDoubleOrNull() ?: return null
        val lonD = lon?.toDoubleOrNull() ?: return null
        val title = name?.takeIf { it.isNotBlank() }
            ?: displayName?.substringBefore(",")?.takeIf { it.isNotBlank() }
            ?: return null

        val tags = extraTags.orEmpty()
        val openingHoursRaw = tags["opening_hours"]
        val is24Hours = openingHoursRaw?.contains("24/7", ignoreCase = true) == true ||
            tags["emergency"].equals("yes", ignoreCase = true)

        val distanceKm = LocationRepository.haversineDistanceKm(
            referenceCenter.latitude,
            referenceCenter.longitude,
            latD,
            lonD
        )

        return Hospital(
            id = "nom_$pid",
            name = title,
            address = displayName ?: "India",
            latitude = latD,
            longitude = lonD,
            distanceKm = distanceKm,
            rating = null,
            userRatingCount = null,
            phoneNumber = tags["phone"] ?: tags["contact:phone"],
            isOpenNow = if (is24Hours) true else null,
            isOpen24Hours = is24Hours,
            weekdayHours = openingHoursRaw?.let { listOf("Hours: $it") } ?: emptyList(),
            websiteUri = tags["website"] ?: tags["contact:website"],
            googleMapsUri = "https://www.google.com/maps/search/?api=1&query=$latD,$lonD",
            primaryTypeLabel = type?.replace("_", " ")?.replaceFirstChar { it.uppercase() } ?: "Hospital",
            wheelchairAccessible = tags["wheelchair"].equals("yes", ignoreCase = true),
            businessStatus = "OPERATIONAL"
        )
    }
}
