package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Hospital
import com.example.data.model.HospitalFilter
import com.example.data.model.IndianCityPreset
import com.example.data.model.SearchRadius
import com.example.data.model.SortOrder
import com.example.ui.HospitalUiState
import com.example.ui.SearchUiState
import com.example.ui.components.ApiKeySetupCard
import com.example.ui.components.EmptyHospitalsCard
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.HospitalCard
import com.example.ui.components.HospitalSearchAndFilterPanel
import com.example.ui.components.LocationPermissionBanner

@Composable
fun HospitalListScreen(
    uiState: HospitalUiState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String?) -> Unit,
    onClearSearch: () -> Unit,
    onSelectFilter: (HospitalFilter) -> Unit,
    onSelectRadius: (SearchRadius) -> Unit,
    onSelectSortOrder: (SortOrder) -> Unit,
    onSelectCity: (IndianCityPreset) -> Unit,
    onRequestLocation: () -> Unit,
    onOpenHospitalDetail: (Hospital) -> Unit,
    onCallHospital: (Hospital) -> Unit,
    onNavigateHospital: (Hospital) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Nearby Hospitals",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.activeLocationLabel} • ${uiState.sortOrder.label} • ${uiState.selectedRadius.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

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
            onUseGpsClick = onRequestLocation,
            elevatedSurface = false,
            modifier = Modifier.padding(top = 8.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .testTag("hospital_list_lazy_column"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!uiState.hasLocationPermission) {
                    item(key = "location_banner") {
                        LocationPermissionBanner(onRequestLocation = onRequestLocation)
                    }
                }

                when (val state = uiState.searchState) {
                    SearchUiState.Loading -> {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is SearchUiState.Error -> {
                        item(key = "error") {
                            ErrorStateCard(
                                message = state.message,
                                onRetry = onRetry
                            )
                        }
                    }

                    is SearchUiState.Success -> {
                        if (state.hospitals.isEmpty()) {
                            item(key = "empty") {
                                EmptyHospitalsCard(
                                    onExpandRadius = { onSelectRadius(SearchRadius.KM_25) }
                                )
                            }
                        } else {
                            item(key = "count_header") {
                                Text(
                                    text = "Showing ${state.hospitals.size} hospitals • ${state.dataSource.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(state.hospitals, key = { it.id }) { hospital ->
                                HospitalCard(
                                    hospital = hospital,
                                    isHighlighted = hospital.id == uiState.highlightedHospitalId,
                                    onCardClick = { onOpenHospitalDetail(hospital) },
                                    onCallClick = { onCallHospital(hospital) },
                                    onDirectionsClick = { onNavigateHospital(hospital) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
