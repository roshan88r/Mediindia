package com.example.data.model

import com.google.android.gms.maps.model.LatLng

data class Hospital(
    val id: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double,
    val rating: Double?,
    val userRatingCount: Int?,
    val phoneNumber: String?,
    val isOpenNow: Boolean?,
    val isOpen24Hours: Boolean,
    val weekdayHours: List<String>,
    val websiteUri: String?,
    val googleMapsUri: String?,
    val primaryTypeLabel: String?,
    val wheelchairAccessible: Boolean,
    val businessStatus: String?
) {
    val latLng: LatLng get() = LatLng(latitude, longitude)
}

enum class HospitalFilter(
    val label: String,
    val searchKeyword: String?
) {
    ALL("All Hospitals", null),
    OPEN_NOW("Open Now", null),
    EMERGENCY_24X7("24×7 Emergency", "24 hour emergency hospital"),
    GOVERNMENT("Government", "government hospital"),
    MULTI_SPECIALTY("Multi-Specialty", "multispecialty hospital"),
    MATERNITY("Maternity", "maternity hospital"),
    CARDIAC("Cardiac", "cardiology heart hospital"),
    EYE_CARE("Eye Care", "eye hospital"),
    PEDIATRIC("Pediatric", "children pediatric hospital")
}

enum class SortOrder(val label: String) {
    NEAREST("Nearest"),
    TOP_RATED("Top Rated")
}

enum class SearchRadius(val meters: Double, val label: String) {
    KM_2(2_000.0, "2 km"),
    KM_5(5_000.0, "5 km"),
    KM_10(10_000.0, "10 km"),
    KM_25(25_000.0, "25 km")
}

data class IndianCityPreset(
    val name: String,
    val state: String,
    val latitude: Double,
    val longitude: Double
) {
    val latLng: LatLng get() = LatLng(latitude, longitude)
}

val INDIAN_CITY_PRESETS = listOf(
    IndianCityPreset("New Delhi", "Delhi", 28.6139, 77.2090),
    IndianCityPreset("Mumbai", "Maharashtra", 19.0760, 72.8777),
    IndianCityPreset("Bengaluru", "Karnataka", 12.9716, 77.5946),
    IndianCityPreset("Hyderabad", "Telangana", 17.3850, 78.4867),
    IndianCityPreset("Chennai", "Tamil Nadu", 13.0827, 80.2707),
    IndianCityPreset("Kolkata", "West Bengal", 22.5726, 88.3639),
    IndianCityPreset("Pune", "Maharashtra", 18.5204, 73.8567),
    IndianCityPreset("Ahmedabad", "Gujarat", 23.0225, 72.5714),
    IndianCityPreset("Jaipur", "Rajasthan", 26.9124, 75.7873),
    IndianCityPreset("Lucknow", "Uttar Pradesh", 26.8467, 80.9462),
    IndianCityPreset("Kochi", "Kerala", 9.9312, 76.2673),
    IndianCityPreset("Chandigarh", "Chandigarh", 30.7333, 76.7794)
)

data class IndiaHelpline(
    val number: String,
    val title: String,
    val subtitle: String,
    val isCritical: Boolean = false
)

val INDIA_EMERGENCY_HELPLINES = listOf(
    IndiaHelpline(
        number = "112",
        title = "National Emergency",
        subtitle = "Single pan-India emergency response (Police, Ambulance, Fire)",
        isCritical = true
    ),
    IndiaHelpline(
        number = "108",
        title = "Emergency Ambulance",
        subtitle = "Free 24×7 emergency medical & trauma ambulance across Indian states",
        isCritical = true
    ),
    IndiaHelpline(
        number = "102",
        title = "Maternal & Infant Ambulance",
        subtitle = "Dedicated ambulance service for pregnant women & newborns",
        isCritical = true
    ),
    IndiaHelpline(
        number = "104",
        title = "National Health Helpline",
        subtitle = "24×7 medical advice, doctor guidance & health information",
        isCritical = false
    ),
    IndiaHelpline(
        number = "1075",
        title = "Ministry of Health Helpline",
        subtitle = "Central health advisory & public medical assistance",
        isCritical = false
    ),
    IndiaHelpline(
        number = "18005990019",
        title = "KIRAN Mental Health",
        subtitle = "24×7 toll-free national mental health rehabilitation helpline",
        isCritical = false
    )
)
