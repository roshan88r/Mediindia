package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Hospital
import com.example.data.model.HospitalFilter
import com.example.data.model.IndianCityPreset
import com.example.data.model.SearchRadius
import com.example.data.model.SortOrder
import com.example.ui.HospitalUiState
import com.example.ui.SearchUiState
import com.example.ui.components.EmptyHospitalsCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.HospitalCard
import com.example.ui.components.HospitalSearchAndFilterPanel
import com.example.ui.components.InteractiveTileMap
import com.example.ui.components.LocationPermissionBanner
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState

@Composable
fun MapExploreScreen(
    uiState: HospitalUiState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String?) -> Unit,
    onClearSearch: () -> Unit,
    onSelectFilter: (HospitalFilter) -> Unit,
    onSelectRadius: (SearchRadius) -> Unit,
    onSelectSortOrder: (SortOrder) -> Unit,
    onSelectCity: (IndianCityPreset) -> Unit,
    onRequestLocation: () -> Unit,
    onMapCameraIdle: (LatLng) -> Unit,
    onSearchVisibleArea: () -> Unit,
    onHighlightHospital: (Hospital) -> Unit,
    onOpenHospitalDetail: (Hospital) -> Unit,
    onCallHospital: (Hospital) -> Unit,
    onNavigateHospital: (Hospital) -> Unit,
    onOpenGoogleSetup: () -> Unit,
    onRetry: () -> Unit,
    showBottomCarousel: Boolean = true,
    showTopSearchOverlay: Boolean = true,
    modifier: Modifier = Modifier
) {
    val hospitals = (uiState.searchState as? SearchUiState.Success)?.hospitals.orEmpty()
    val carouselState = rememberLazyListState()

    LaunchedEffect(uiState.highlightedHospitalId, hospitals) {
        val targetIndex = hospitals.indexOfFirst { it.id == uiState.highlightedHospitalId }
        if (targetIndex >= 0 && showBottomCarousel) {
            carouselState.animateScrollToItem(targetIndex)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (uiState.useNativeGoogleMap && uiState.isApiKeyConfigured) {
            NativeGoogleMapView(
                uiState = uiState,
                hospitals = hospitals,
                onMapCameraIdle = onMapCameraIdle,
                onHighlightHospital = onHighlightHospital,
                onOpenHospitalDetail = onOpenHospitalDetail
            )
        } else {
            InteractiveTileMap(
                initialCenter = uiState.activeCenter,
                cameraEvent = uiState.cameraEvent,
                hospitals = hospitals,
                highlightedHospitalId = uiState.highlightedHospitalId,
                userGpsLocation = uiState.userGpsLocation,
                onCameraIdle = onMapCameraIdle,
                onMarkerClick = { hospital ->
                    onHighlightHospital(hospital)
                }
            )
        }

        // Top floating search & filter bar
        if (showTopSearchOverlay) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HospitalSearchAndFilterPanel(
                    query = uiState.searchQuery,
                    activeLocationLabel = uiState.activeLocationLabel,
                    isUsingLiveGps = uiState.isUsingLiveGps,
                    selectedFilter = uiState.selectedFilter,
                    selectedRadius = uiState.selectedRadius,
                    sortOrder = uiState.sortOrder,
                    recentSearches = uiState.recentSearches,
                    onQueryChange = onQueryChange,
                    onSubmitSearch = onSubmitSearch,
                    onClearSearch = onClearSearch,
                    onSelectFilter = onSelectFilter,
                    onSelectRadius = onSelectRadius,
                    onSelectSortOrder = onSelectSortOrder,
                    onSelectCity = onSelectCity,
                    onUseGpsClick = onRequestLocation
                )

                if (!uiState.hasLocationPermission) {
                    LocationPermissionBanner(
                        onRequestLocation = onRequestLocation,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                AnimatedVisibility(
                    visible = uiState.showSearchThisArea,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut() + slideOutVertically(),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    FilledTonalButton(
                        onClick = onSearchVisibleArea,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("search_this_area_button"),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_search_area))
                    }
                }

                if (uiState.searchState is SearchUiState.Loading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .height(3.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Bottom overlay: Status pill + Map Engine Setup + My Location FAB + Synced Hospital Carousel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.searchState is SearchUiState.Success) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shadowElevation = 4.dp
                        ) {
                            Text(
                                text = "${hospitals.size} hospitals nearby",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenGoogleSetup,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = 4.dp,
                        modifier = Modifier.testTag("map_engine_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = "Map provider settings",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (uiState.useNativeGoogleMap) "Google Map" else "Map Setup",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                FloatingActionButton(
                    onClick = onRequestLocation,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("my_location_fab"),
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    if (uiState.isLocatingGps) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = stringResource(R.string.cd_my_location)
                        )
                    }
                }
            }

            if (showBottomCarousel) {
                when (val state = uiState.searchState) {
                    is SearchUiState.Success -> {
                        if (state.hospitals.isEmpty()) {
                            EmptyHospitalsCard(
                                onExpandRadius = { onSelectRadius(SearchRadius.KM_25) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        } else {
                            LazyRow(
                                state = carouselState,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("map_hospital_carousel")
                            ) {
                                items(state.hospitals, key = { it.id }) { hospital ->
                                    HospitalCard(
                                        hospital = hospital,
                                        isHighlighted = hospital.id == uiState.highlightedHospitalId,
                                        onCardClick = {
                                            onHighlightHospital(hospital)
                                            onOpenHospitalDetail(hospital)
                                        },
                                        onCallClick = { onCallHospital(hospital) },
                                        onDirectionsClick = { onNavigateHospital(hospital) },
                                        compact = true,
                                        modifier = Modifier.width(310.dp)
                                    )
                                }
                            }
                        }
                    }
                    is SearchUiState.Error -> {
                        ErrorStateCard(
                            message = state.message,
                            onRetry = onRetry,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    SearchUiState.Loading -> Unit
                }
            }
        }
    }
}

@Composable
private fun NativeGoogleMapView(
    uiState: HospitalUiState,
    hospitals: List<Hospital>,
    onMapCameraIdle: (LatLng) -> Unit,
    onHighlightHospital: (Hospital) -> Unit,
    onOpenHospitalDetail: (Hospital) -> Unit
) {
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(uiState.activeCenter, 13.5f)
    }
    var hasMovedOnce by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.cameraEvent?.id) {
        val event = uiState.cameraEvent ?: return@LaunchedEffect
        cameraPositionState.animate(
            update = CameraUpdateFactory.newLatLngZoom(event.target, event.zoom),
            durationMs = 550
        )
    }

    LaunchedEffect(cameraPositionState.isMoving) {
        if (cameraPositionState.isMoving) {
            hasMovedOnce = true
        } else if (hasMovedOnce) {
            onMapCameraIdle(cameraPositionState.position.target)
        }
    }

    GoogleMap(
        modifier = Modifier
            .fillMaxSize()
            .testTag("google_map_view"),
        cameraPositionState = cameraPositionState,
        properties = MapProperties(
            isMyLocationEnabled = uiState.hasLocationPermission
        ),
        uiSettings = MapUiSettings(
            myLocationButtonEnabled = false,
            zoomControlsEnabled = false,
            compassEnabled = true,
            mapToolbarEnabled = false
        )
    ) {
        hospitals.forEach { hospital ->
            val isSelected = hospital.id == uiState.highlightedHospitalId
            val markerState = remember(hospital.id, hospital.latitude, hospital.longitude) {
                MarkerState(position = hospital.latLng)
            }
            val hue = when {
                isSelected -> BitmapDescriptorFactory.HUE_AZURE
                hospital.isOpen24Hours -> BitmapDescriptorFactory.HUE_RED
                else -> BitmapDescriptorFactory.HUE_CYAN
            }

            Marker(
                state = markerState,
                title = hospital.name,
                snippet = if (hospital.isOpen24Hours) "Open 24×7" else hospital.address,
                icon = BitmapDescriptorFactory.defaultMarker(hue),
                zIndex = if (isSelected) 2f else 1f,
                onClick = {
                    onHighlightHospital(hospital)
                    false
                },
                onInfoWindowClick = {
                    onOpenHospitalDetail(hospital)
                }
            )
        }
    }
}
