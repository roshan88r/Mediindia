package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.location.LocationRepository
import com.example.data.model.Hospital
import com.example.data.model.HospitalFilter
import com.example.data.model.INDIAN_CITY_PRESETS
import com.example.data.model.IndianCityPreset
import com.example.data.model.SearchRadius
import com.example.data.model.SortOrder
import com.example.data.network.OpenStreetMapApiService
import com.example.data.network.PlacesApiService
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.HospitalDataSource
import com.example.data.repository.HospitalRepository
import com.example.data.repository.HospitalSearchResult
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MediMapTab {
    MAP,
    LIST,
    EMERGENCY
}

sealed interface SearchUiState {
    data object Loading : SearchUiState
    data class Success(
        val hospitals: List<Hospital>,
        val dataSource: HospitalDataSource
    ) : SearchUiState

    data class Error(val message: String, val isApiKeyError: Boolean = false) : SearchUiState
}

data class CameraTargetEvent(
    val target: LatLng,
    val zoom: Float = 13.5f,
    val id: Long = System.nanoTime()
)

data class HospitalUiState(
    val activeTab: MediMapTab = MediMapTab.MAP,
    val searchQuery: String = "",
    val selectedFilter: HospitalFilter = HospitalFilter.ALL,
    val selectedRadius: SearchRadius = SearchRadius.KM_5,
    val sortOrder: SortOrder = SortOrder.NEAREST,
    val activeCenter: LatLng = INDIAN_CITY_PRESETS.first().latLng,
    val activeLocationLabel: String = INDIAN_CITY_PRESETS.first().name,
    val isUsingLiveGps: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isLocatingGps: Boolean = false,
    val userGpsLocation: LatLng? = null,
    val searchState: SearchUiState = SearchUiState.Loading,
    val selectedHospital: Hospital? = null,
    val highlightedHospitalId: String? = null,
    val showSearchThisArea: Boolean = false,
    val pendingMapCenter: LatLng? = null,
    val recentSearches: List<String> = emptyList(),
    val cameraEvent: CameraTargetEvent? = null,
    val isApiKeyConfigured: Boolean = true,
    val useNativeGoogleMap: Boolean = false,
    val googleAuthNotice: String? = null,
    val showGoogleSetupDialog: Boolean = false
)

class HospitalViewModel(
    private val hospitalRepository: HospitalRepository,
    private val locationRepository: LocationRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        HospitalUiState(
            hasLocationPermission = locationRepository.hasLocationPermission(),
            isApiKeyConfigured = hospitalRepository.isApiKeyConfigured()
        )
    )
    val uiState: StateFlow<HospitalUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val savedRadius = preferencesRepository.radiusFlow.first()
            val savedSort = preferencesRepository.sortOrderFlow.first()
            _uiState.update {
                it.copy(
                    selectedRadius = savedRadius,
                    sortOrder = savedSort
                )
            }

            if (locationRepository.hasLocationPermission()) {
                locateUserAndSearch()
            } else {
                triggerSearch()
            }
        }

        viewModelScope.launch {
            preferencesRepository.recentSearchesFlow.collect { recents ->
                _uiState.update { it.copy(recentSearches = recents) }
            }
        }
    }

    fun selectTab(tab: MediMapTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasLocationPermission = granted) }
        if (granted) {
            locateUserAndSearch()
        }
    }

    fun locateUserAndSearch() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLocatingGps = true) }
            val current = locationRepository.getCurrentLatLng()
            if (current != null) {
                _uiState.update {
                    it.copy(
                        userGpsLocation = current,
                        activeCenter = current,
                        activeLocationLabel = "Current GPS",
                        isUsingLiveGps = true,
                        isLocatingGps = false,
                        showSearchThisArea = false,
                        cameraEvent = CameraTargetEvent(target = current, zoom = 14f)
                    )
                }
                triggerSearch()
            } else {
                _uiState.update { it.copy(isLocatingGps = false) }
                if (_uiState.value.searchState is SearchUiState.Loading) {
                    triggerSearch()
                }
            }
        }
    }

    fun selectCityPreset(city: IndianCityPreset) {
        _uiState.update {
            it.copy(
                activeCenter = city.latLng,
                activeLocationLabel = city.name,
                isUsingLiveGps = false,
                searchQuery = "",
                showSearchThisArea = false,
                selectedHospital = null,
                highlightedHospitalId = null,
                cameraEvent = CameraTargetEvent(target = city.latLng, zoom = 13f)
            )
        }
        triggerSearch()
    }

    fun onSearchQueryChanged(newQuery: String) {
        _uiState.update { it.copy(searchQuery = newQuery) }
    }

    fun submitSearch(explicitQuery: String? = null) {
        val query = (explicitQuery ?: _uiState.value.searchQuery).trim()
        _uiState.update {
            it.copy(
                searchQuery = query,
                showSearchThisArea = false,
                selectedHospital = null
            )
        }
        if (query.length >= 2) {
            viewModelScope.launch {
                preferencesRepository.addRecentSearch(query)
            }
        }
        triggerSearch(recenterOnFirstResult = query.isNotEmpty())
    }

    fun clearSearch() {
        _uiState.update { it.copy(searchQuery = "", showSearchThisArea = false) }
        triggerSearch()
    }

    fun selectFilter(filter: HospitalFilter) {
        if (_uiState.value.selectedFilter == filter) return
        _uiState.update {
            it.copy(
                selectedFilter = filter,
                selectedHospital = null
            )
        }
        triggerSearch()
    }

    fun selectRadius(radius: SearchRadius) {
        if (_uiState.value.selectedRadius == radius) return
        _uiState.update { it.copy(selectedRadius = radius) }
        viewModelScope.launch { preferencesRepository.saveRadius(radius) }
        triggerSearch()
    }

    fun selectSortOrder(sortOrder: SortOrder) {
        if (_uiState.value.sortOrder == sortOrder) return
        _uiState.update { it.copy(sortOrder = sortOrder) }
        viewModelScope.launch { preferencesRepository.saveSortOrder(sortOrder) }
        triggerSearch()
    }

    fun setUseNativeGoogleMap(enabled: Boolean) {
        _uiState.update {
            it.copy(
                useNativeGoogleMap = enabled,
                showGoogleSetupDialog = false
            )
        }
    }

    fun openGoogleSetupDialog() {
        _uiState.update { it.copy(showGoogleSetupDialog = true) }
    }

    fun dismissGoogleSetupDialog() {
        _uiState.update { it.copy(showGoogleSetupDialog = false) }
    }

    fun onMapCameraIdle(center: LatLng) {
        val lastCenter = _uiState.value.activeCenter
        val movedKm = LocationRepository.haversineDistanceKm(
            lastCenter.latitude,
            lastCenter.longitude,
            center.latitude,
            center.longitude
        )
        if (movedKm > 1.2) {
            _uiState.update {
                it.copy(
                    showSearchThisArea = true,
                    pendingMapCenter = center
                )
            }
        }
    }

    fun searchVisibleMapArea() {
        val target = _uiState.value.pendingMapCenter ?: return
        _uiState.update {
            it.copy(
                activeCenter = target,
                activeLocationLabel = "Map area",
                isUsingLiveGps = false,
                showSearchThisArea = false,
                pendingMapCenter = null
            )
        }
        triggerSearch()
    }

    fun highlightHospital(hospital: Hospital, moveCamera: Boolean = true) {
        _uiState.update {
            it.copy(
                highlightedHospitalId = hospital.id,
                cameraEvent = if (moveCamera) {
                    CameraTargetEvent(target = hospital.latLng, zoom = 15f)
                } else {
                    it.cameraEvent
                }
            )
        }
    }

    fun openHospitalDetail(hospital: Hospital) {
        _uiState.update {
            it.copy(
                selectedHospital = hospital,
                highlightedHospitalId = hospital.id
            )
        }
    }

    fun dismissHospitalDetail() {
        _uiState.update { it.copy(selectedHospital = null) }
    }

    fun findNearestEmergencyHospitals() {
        _uiState.update {
            it.copy(
                activeTab = MediMapTab.MAP,
                selectedFilter = HospitalFilter.EMERGENCY_24X7,
                sortOrder = SortOrder.NEAREST,
                searchQuery = "",
                selectedHospital = null
            )
        }
        triggerSearch(recenterOnFirstResult = false)
    }

    fun retrySearch() {
        triggerSearch()
    }

    private fun triggerSearch(recenterOnFirstResult: Boolean = false) {
        searchJob?.cancel()
        val snapshot = _uiState.value
        _uiState.update { it.copy(searchState = SearchUiState.Loading) }

        searchJob = viewModelScope.launch {
            val result = hospitalRepository.searchHospitals(
                center = snapshot.activeCenter,
                radiusMeters = snapshot.selectedRadius.meters,
                query = snapshot.searchQuery,
                filter = snapshot.selectedFilter,
                sortOrder = snapshot.sortOrder
            )

            when (result) {
                is HospitalSearchResult.Success -> {
                    val firstHospital = result.hospitals.firstOrNull()
                    _uiState.update { state ->
                        state.copy(
                            searchState = SearchUiState.Success(
                                hospitals = result.hospitals,
                                dataSource = result.dataSource
                            ),
                            googleAuthNotice = result.googleAuthNotice,
                            highlightedHospitalId = firstHospital?.id,
                            cameraEvent = if (recenterOnFirstResult && firstHospital != null) {
                                CameraTargetEvent(target = firstHospital.latLng, zoom = 13.5f)
                            } else {
                                state.cameraEvent
                            }
                        )
                    }
                }
                is HospitalSearchResult.Error -> {
                    _uiState.update {
                        it.copy(
                            searchState = SearchUiState.Error(
                                message = result.message,
                                isApiKeyError = result.isApiKeyError
                            )
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HospitalViewModel(
                        hospitalRepository = HospitalRepository(
                            placesApiService = PlacesApiService.create(appContext),
                            osmApiService = OpenStreetMapApiService.create()
                        ),
                        locationRepository = LocationRepository(appContext),
                        preferencesRepository = UserPreferencesRepository(appContext)
                    ) as T
                }
            }
        }
    }
}
