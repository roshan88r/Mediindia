package com.example.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.outlined.Emergency
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.components.ApiKeySetupCard
import com.example.ui.components.HospitalDetailSheet
import com.example.ui.screens.EmergencyScreen
import com.example.ui.screens.HospitalListScreen
import com.example.ui.screens.MapExploreScreen
import com.example.ui.util.IntentActions

@Composable
fun MediMapApp() {
    val context = LocalContext.current
    val viewModel: HospitalViewModel = viewModel(
        factory = HospitalViewModel.provideFactory(context)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
    }

    val requestOrLocateGps: () -> Unit = {
        if (uiState.hasLocationPermission) {
            viewModel.locateUserAndSearch()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }
    }

    BackHandler(enabled = uiState.showGoogleSetupDialog) {
        viewModel.dismissGoogleSetupDialog()
    }

    BackHandler(enabled = !uiState.showGoogleSetupDialog && uiState.selectedHospital != null) {
        viewModel.dismissHospitalDetail()
    }

    BackHandler(
        enabled = !uiState.showGoogleSetupDialog &&
            uiState.selectedHospital == null &&
            uiState.activeTab != MediMapTab.MAP
    ) {
        viewModel.selectTab(MediMapTab.MAP)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        if (isExpanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    MediMapTab.entries.forEach { tab ->
                        val selected = uiState.activeTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}"),
                            icon = {
                                Icon(
                                    imageVector = tabIcon(tab, selected),
                                    contentDescription = stringResource(tabLabelRes(tab))
                                )
                            },
                            label = { Text(stringResource(tabLabelRes(tab))) }
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    if (uiState.activeTab == MediMapTab.EMERGENCY) {
                        EmergencyScreen(
                            onDialHelpline = { number -> IntentActions.dialPhoneNumber(context, number) },
                            onFindNearestEmergencyHospitals = viewModel::findNearestEmergencyHospitals
                        )
                    } else {
                        Row(modifier = Modifier.fillMaxSize()) {
                            HospitalListScreen(
                                uiState = uiState,
                                onQueryChange = viewModel::onSearchQueryChanged,
                                onSubmitSearch = viewModel::submitSearch,
                                onClearSearch = viewModel::clearSearch,
                                onSelectFilter = viewModel::selectFilter,
                                onSelectRadius = viewModel::selectRadius,
                                onSelectSortOrder = viewModel::selectSortOrder,
                                onSelectCity = viewModel::selectCityPreset,
                                onRequestLocation = requestOrLocateGps,
                                onOpenHospitalDetail = { hospital ->
                                    viewModel.highlightHospital(hospital)
                                    viewModel.openHospitalDetail(hospital)
                                },
                                onCallHospital = { hospital ->
                                    hospital.phoneNumber?.let { IntentActions.dialPhoneNumber(context, it) }
                                },
                                onNavigateHospital = { hospital ->
                                    IntentActions.openGoogleMapsNavigation(context, hospital)
                                },
                                onRetry = viewModel::retrySearch,
                                modifier = Modifier
                                    .width(400.dp)
                                    .fillMaxHeight()
                            )

                            MapExploreScreen(
                                uiState = uiState,
                                onQueryChange = viewModel::onSearchQueryChanged,
                                onSubmitSearch = viewModel::submitSearch,
                                onClearSearch = viewModel::clearSearch,
                                onSelectFilter = viewModel::selectFilter,
                                onSelectRadius = viewModel::selectRadius,
                                onSelectSortOrder = viewModel::selectSortOrder,
                                onSelectCity = viewModel::selectCityPreset,
                                onRequestLocation = requestOrLocateGps,
                                onMapCameraIdle = viewModel::onMapCameraIdle,
                                onSearchVisibleArea = viewModel::searchVisibleMapArea,
                                onHighlightHospital = { viewModel.highlightHospital(it) },
                                onOpenHospitalDetail = viewModel::openHospitalDetail,
                                onCallHospital = { hospital ->
                                    hospital.phoneNumber?.let { IntentActions.dialPhoneNumber(context, it) }
                                },
                                onNavigateHospital = { hospital ->
                                    IntentActions.openGoogleMapsNavigation(context, hospital)
                                },
                                onOpenGoogleSetup = viewModel::openGoogleSetupDialog,
                                onRetry = viewModel::retrySearch,
                                showBottomCarousel = false,
                                showTopSearchOverlay = false,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        MediMapTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                modifier = Modifier.testTag("nav_bar_${tab.name.lowercase()}"),
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = stringResource(tabLabelRes(tab))
                                    )
                                },
                                label = { Text(stringResource(tabLabelRes(tab))) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                    when (uiState.activeTab) {
                        MediMapTab.MAP -> MapExploreScreen(
                            uiState = uiState,
                            onQueryChange = viewModel::onSearchQueryChanged,
                            onSubmitSearch = viewModel::submitSearch,
                            onClearSearch = viewModel::clearSearch,
                            onSelectFilter = viewModel::selectFilter,
                            onSelectRadius = viewModel::selectRadius,
                            onSelectSortOrder = viewModel::selectSortOrder,
                            onSelectCity = viewModel::selectCityPreset,
                            onRequestLocation = requestOrLocateGps,
                            onMapCameraIdle = viewModel::onMapCameraIdle,
                            onSearchVisibleArea = viewModel::searchVisibleMapArea,
                            onHighlightHospital = { viewModel.highlightHospital(it) },
                            onOpenHospitalDetail = viewModel::openHospitalDetail,
                            onCallHospital = { hospital ->
                                hospital.phoneNumber?.let { IntentActions.dialPhoneNumber(context, it) }
                            },
                            onNavigateHospital = { hospital ->
                                IntentActions.openGoogleMapsNavigation(context, hospital)
                            },
                            onOpenGoogleSetup = viewModel::openGoogleSetupDialog,
                            onRetry = viewModel::retrySearch
                        )

                        MediMapTab.LIST -> HospitalListScreen(
                            uiState = uiState,
                            onQueryChange = viewModel::onSearchQueryChanged,
                            onSubmitSearch = viewModel::submitSearch,
                            onClearSearch = viewModel::clearSearch,
                            onSelectFilter = viewModel::selectFilter,
                            onSelectRadius = viewModel::selectRadius,
                            onSelectSortOrder = viewModel::selectSortOrder,
                            onSelectCity = viewModel::selectCityPreset,
                            onRequestLocation = requestOrLocateGps,
                            onOpenHospitalDetail = viewModel::openHospitalDetail,
                            onCallHospital = { hospital ->
                                hospital.phoneNumber?.let { IntentActions.dialPhoneNumber(context, it) }
                            },
                            onNavigateHospital = { hospital ->
                                IntentActions.openGoogleMapsNavigation(context, hospital)
                            },
                            onRetry = viewModel::retrySearch
                        )

                        MediMapTab.EMERGENCY -> EmergencyScreen(
                            onDialHelpline = { number -> IntentActions.dialPhoneNumber(context, number) },
                            onFindNearestEmergencyHospitals = viewModel::findNearestEmergencyHospitals
                        )
                    }
                }
            }
        }
    }

    uiState.selectedHospital?.let { hospital ->
        HospitalDetailSheet(
            hospital = hospital,
            onDismiss = viewModel::dismissHospitalDetail,
            onCallClick = {
                hospital.phoneNumber?.let { IntentActions.dialPhoneNumber(context, it) }
            },
            onDirectionsClick = {
                IntentActions.openGoogleMapsNavigation(context, hospital)
            },
            onWebsiteClick = {
                hospital.websiteUri?.let { IntentActions.openWebsite(context, it) }
            },
            onShareClick = {
                IntentActions.shareHospital(context, hospital)
            }
        )
    }

    if (uiState.showGoogleSetupDialog) {
        Dialog(onDismissRequest = viewModel::dismissGoogleSetupDialog) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ApiKeySetupCard(
                        customMessage = uiState.googleAuthNotice
                            ?: "Authorize Maps SDK for Android & Places API (New) on your MAPS_API_KEY in Google Cloud Console, then switch to Native Google Maps below.",
                        onRetry = {
                            viewModel.retrySearch()
                            viewModel.dismissGoogleSetupDialog()
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.setUseNativeGoogleMap(false)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("use_osm_map_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Standard Map")
                        }

                        Button(
                            onClick = {
                                viewModel.setUseNativeGoogleMap(true)
                                viewModel.retrySearch()
                            },
                            enabled = uiState.isApiKeyConfigured,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("use_google_sdk_map_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Google SDK Map")
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: MediMapTab, selected: Boolean) = when (tab) {
    MediMapTab.MAP -> if (selected) Icons.Filled.Map else Icons.Outlined.Map
    MediMapTab.LIST -> if (selected) Icons.Filled.List else Icons.Outlined.List
    MediMapTab.EMERGENCY -> if (selected) Icons.Filled.Emergency else Icons.Outlined.Emergency
}

private fun tabLabelRes(tab: MediMapTab) = when (tab) {
    MediMapTab.MAP -> R.string.nav_map
    MediMapTab.LIST -> R.string.nav_list
    MediMapTab.EMERGENCY -> R.string.nav_emergency
}
