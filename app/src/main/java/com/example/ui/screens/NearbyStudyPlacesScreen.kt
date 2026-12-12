package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.auth.findActivity
import com.example.data.IslamabadStudyData
import com.example.model.PlaceCategory
import com.example.model.PlaceWithScore
import com.example.model.PlacesSource
import com.example.model.PlacesViewState
import com.example.model.StudyPlace
import com.example.ui.components.IslamabadInteractiveMap
import com.example.ui.components.ManualLocationDialog
import com.example.ui.components.PlacesFilterChip
import com.example.ui.components.StudyPlaceCard
import com.example.ui.components.SuggestedSpotBannerCard
import com.example.ui.theme.ChivoMonoFontFamily
import com.example.ui.theme.LocalExtendedColors
import com.example.viewmodel.PlacesUiState
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NearbyStudyPlacesScreen(
    placesState: PlacesUiState,
    filteredPlaces: List<PlaceWithScore>,
    topSuggestedPlace: PlaceWithScore?,
    favouriteIds: Set<String>,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (PlaceCategory?) -> Unit,
    onToggleOpenNow: () -> Unit,
    onToggleWifi: () -> Unit,
    onToggleOutlets: () -> Unit,
    onToggleQuiet: () -> Unit,
    onSelectViewState: (PlacesViewState) -> Unit,
    onSetLocating: (Boolean) -> Unit,
    onLocationResolved: (Double, Double, String) -> Unit,
    onLocationDenied: (String, Boolean) -> Unit,
    onApplyManualLocation: (Double, Double, String) -> Unit,
    onRefreshPlaces: () -> Unit,
    onResetFilters: () -> Unit,
    onSelectMapPin: (String) -> Unit,
    onToggleMapView: (Boolean) -> Unit,
    onSelectPlace: (StudyPlace, Double) -> Unit,
    onStartFocusAtPlace: (StudyPlace) -> Unit,
    onToggleFavourite: (StudyPlace, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fusedClient = remember(context) {
        LocationServices.getFusedLocationProviderClient(context)
    }

    var manualDialogOpen by remember { mutableStateOf(false) }
    var autoRequestedLocation by rememberSaveable { mutableStateOf(false) }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    // Step C: Fetch fresh high-accuracy coordinates and update UI
    @SuppressLint("MissingPermission")
    fun fetchFreshCoordinates() {
        onSetLocating(true)
        scope.launch {
            val tokenSource = CancellationTokenSource()
            try {
                val activeLoc = withTimeoutOrNull(8500L) {
                    fusedClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        tokenSource.token,
                    ).await()
                }
                val resolved = activeLoc ?: withTimeoutOrNull(2500L) {
                    fusedClient.lastLocation.await()
                }
                if (resolved != null) {
                    onLocationResolved(resolved.latitude, resolved.longitude, "GPS Active")
                } else {
                    onLocationDenied(
                        "GPS timed out before acquiring a fix. Tap Retry GPS or select a manual location.",
                        false,
                    )
                }
            } catch (_: SecurityException) {
                onLocationDenied(
                    "Location permission is required. Enable GPS or select a manual location.",
                    false,
                )
            } catch (_: Exception) {
                onLocationDenied(
                    "Unable to acquire device coordinates right now. Tap Retry GPS or select a manual location.",
                    false,
                )
            } finally {
                tokenSource.cancel()
            }
        }
    }

    // Step B resolution callback: Android native "Turn on device location" dialog result
    val resolutionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            fetchFreshCoordinates()
        } else {
            onLocationDenied(
                "Device GPS remained turned off. Tap Retry GPS to enable location or select a manual location.",
                false,
            )
        }
    }

    // Step B: Check device GPS settings and prompt native resolution dialog if turned off
    fun checkGpsSettingsAndFetch() {
        onSetLocating(true)
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L).build()
        val settingsRequest = LocationSettingsRequest.Builder()
            .addLocationRequest(locationRequest)
            .setAlwaysShow(true)
            .build()

        LocationServices.getSettingsClient(context)
            .checkLocationSettings(settingsRequest)
            .addOnSuccessListener {
                fetchFreshCoordinates()
            }
            .addOnFailureListener { exception ->
                if (exception is ResolvableApiException) {
                    try {
                        val intentSenderRequest = IntentSenderRequest.Builder(exception.resolution).build()
                        resolutionLauncher.launch(intentSenderRequest)
                    } catch (_: Exception) {
                        onLocationDenied(
                            "Unable to display system GPS prompt. Turn on location or use Manual Location.",
                            false,
                        )
                    }
                } else {
                    // Fallback when settings dialog is unavailable on this hardware profile
                    fetchFreshCoordinates()
                }
            }
    }

    // Step A: Request FINE + COARSE runtime location permissions
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            checkGpsSettingsAndFetch()
        } else {
            val activity = context.findActivity()
            val showRationale = activity != null && (
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ) || ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
            val permanentlyDenied = activity != null && !showRationale
            onLocationDenied(
                if (permanentlyDenied) {
                    "Location permission was permanently denied. Open App Settings to allow location or pick a manual location."
                } else {
                    "Location permission denied. Tap Retry GPS to grant access or pick a manual location."
                },
                permanentlyDenied,
            )
        }
    }

    fun startLocationFlow() {
        if (hasLocationPermission()) {
            checkGpsSettingsAndFetch()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    // Trigger Two-Step Location & GPS Activation automatically when opening Study Spots
    LaunchedEffect(Unit) {
        if (!autoRequestedLocation && !placesState.gpsActive && placesState.userLat == null) {
            autoRequestedLocation = true
            startLocationFlow()
        }
    }

    val isLoading = placesState.isLocating ||
        placesState.isFetchingPlaces ||
        placesState.viewState == PlacesViewState.LOADING
    val effectiveEmpty = placesState.viewState == PlacesViewState.EMPTY ||
        (placesState.viewState == PlacesViewState.NORMAL && !isLoading && filteredPlaces.isEmpty())

    val displayLat = placesState.userLat ?: IslamabadStudyData.DEFAULT_ISB_LAT
    val displayLng = placesState.userLng ?: IslamabadStudyData.DEFAULT_ISB_LNG
    val extendedColors = LocalExtendedColors.current

    BoxWithConstraints(modifier = modifier) {
        val isWide = maxWidth >= 720.dp
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header + GPS Status Pill + Manual Location Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Study Spots",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.4f, %.4f · %s",
                            displayLat,
                            displayLng,
                            if (placesState.gpsActive) "Live GPS" else "Haversine Nearest-First",
                        ),
                        fontFamily = ChivoMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { manualDialogOpen = true }
                            .testTag("manual_location_button"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EditLocationAlt,
                                contentDescription = "Set manual location",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    val pillBg = when {
                        placesState.gpsActive -> MaterialTheme.colorScheme.tertiaryContainer
                        placesState.gpsStatusLabel == "Location Off" -> extendedColors.amberContainer.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.surfaceContainer
                    }
                    val pillBorder = when {
                        placesState.gpsActive -> MaterialTheme.colorScheme.tertiary
                        placesState.gpsStatusLabel == "Location Off" -> extendedColors.amber.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    val pillContent = when {
                        placesState.gpsActive -> MaterialTheme.colorScheme.onTertiaryContainer
                        placesState.gpsStatusLabel == "Location Off" -> extendedColors.onAmberContainer
                        else -> MaterialTheme.colorScheme.primary
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { startLocationFlow() }
                            .testTag("gps_location_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (placesState.gpsActive) {
                                    Icons.Filled.GpsFixed
                                } else {
                                    Icons.Filled.MyLocation
                                },
                                contentDescription = "Activate GPS location",
                                tint = pillContent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = placesState.gpsStatusLabel,
                                fontFamily = ChivoMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = pillContent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Places API / Curated Directory Notice Chip
            placesState.placesApiNotice?.let { notice ->
                val isCurated = placesState.placesSource != PlacesSource.LIVE_API
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isCurated) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TextButton(
                            onClick = onRefreshPlaces,
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh Places API",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Refresh", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Search Box
            OutlinedTextField(
                value = placesState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = "Search libraries, cafés, addresses, Wi-Fi...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("places_search_input"),
            )

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlacesFilterChip(
                    label = "All",
                    selected = placesState.activeCategory == null,
                    onClick = { onSelectCategory(null) },
                )
                PlaceCategory.entries.forEach { cat ->
                    PlacesFilterChip(
                        label = cat.filterLabel,
                        selected = placesState.activeCategory == cat,
                        onClick = { onSelectCategory(cat) },
                    )
                }
            }

            // Amenity & Open Status Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlacesFilterChip(
                    label = "Open Now",
                    selected = placesState.filterOpenNow,
                    onClick = onToggleOpenNow,
                    leadingIcon = Icons.Filled.Schedule,
                )
                PlacesFilterChip(
                    label = "Wi-Fi",
                    selected = placesState.filterWifi,
                    onClick = onToggleWifi,
                    leadingIcon = Icons.Filled.Wifi,
                )
                PlacesFilterChip(
                    label = "Power Outlets",
                    selected = placesState.filterOutlets,
                    onClick = onToggleOutlets,
                    leadingIcon = Icons.Filled.Power,
                )
                PlacesFilterChip(
                    label = "Quiet",
                    selected = placesState.filterQuiet,
                    onClick = onToggleQuiet,
                    leadingIcon = Icons.Filled.VolumeOff,
                )
            }

            // View State Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "State:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(end = 4.dp),
                )
                PlacesViewState.entries.forEach { st ->
                    val active = placesState.viewState == st
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) {
                            MaterialTheme.colorScheme.surfaceContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = if (active) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        } else null,
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectViewState(st) },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = st.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            // State Panels
            when {
                isLoading -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 3.dp,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (placesState.isLocating) {
                                        "Checking GPS & reading coordinates..."
                                    } else {
                                        "Discovering nearby study spots..."
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Fetching Libraries, Study Centres, and Cafés & sorting by Haversine distance.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    repeat(3) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.62f)
                                        .height(14.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.42f)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                )
                            }
                        }
                    }
                }

                placesState.viewState == PlacesViewState.GPS_OFF -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOff,
                                contentDescription = null,
                                tint = extendedColors.amber,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "Location Off or Permission Needed",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = placesState.locationError
                                    ?: "Enable device GPS to compute Haversine distances and find the best nearby study spot.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { startLocationFlow() },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("retry_gps_button"),
                                ) {
                                    Text("Retry GPS", style = MaterialTheme.typography.labelLarge)
                                }
                                OutlinedButton(
                                    onClick = { manualDialogOpen = true },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Manual Location", style = MaterialTheme.typography.labelLarge)
                                }
                                if (placesState.permissionPermanentlyDenied) {
                                    OutlinedButton(
                                        onClick = { openAppSettings() },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("open_app_settings_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open App Settings", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }

                placesState.viewState == PlacesViewState.OFFLINE -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "You're Offline",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Could not reach live Places API. Retry or load curated nearby study spots.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        onSelectViewState(PlacesViewState.NORMAL)
                                        onRefreshPlaces()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Retry API", style = MaterialTheme.typography.labelLarge)
                                }
                                OutlinedButton(
                                    onClick = { onSelectViewState(PlacesViewState.NORMAL) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Use Curated", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                effectiveEmpty -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = "No Matching Study Spots",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "No places matched your search, category, or amenity filters.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = onResetFilters,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Reset Filters", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                else -> {
                    topSuggestedPlace?.let { suggested ->
                        SuggestedSpotBannerCard(
                            suggested = suggested,
                            isSaved = favouriteIds.contains(suggested.place.id),
                            onStartFocusHere = onStartFocusAtPlace,
                            onOpenDetails = onSelectPlace,
                            onToggleFavourite = onToggleFavourite,
                        )
                    }

                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            IslamabadInteractiveMap(
                                places = filteredPlaces,
                                selectedPinId = placesState.selectedMapPinId,
                                suggestedPlaceId = topSuggestedPlace?.place?.id,
                                onPinClick = { place, dist ->
                                    onSelectMapPin(place.id)
                                    onSelectPlace(place, dist)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(400.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1.3f),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                filteredPlaces.forEach { item ->
                                    StudyPlaceCard(
                                        item = item,
                                        saved = favouriteIds.contains(item.place.id),
                                        isSuggestedTop = topSuggestedPlace?.place?.id == item.place.id,
                                        onClick = { onSelectPlace(item.place, item.distanceKm) },
                                        onToggleFavourite = { onToggleFavourite(item.place, item.distanceKm) },
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                PlacesFilterChip(
                                    label = "List View",
                                    selected = !placesState.isMapView,
                                    onClick = { onToggleMapView(false) },
                                    leadingIcon = Icons.AutoMirrored.Filled.ViewList,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("places_list_view_button"),
                                )
                                PlacesFilterChip(
                                    label = "Map View",
                                    selected = placesState.isMapView,
                                    onClick = { onToggleMapView(true) },
                                    leadingIcon = Icons.Filled.Map,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("places_map_view_button"),
                                )
                            }
                        }

                        if (placesState.isMapView) {
                            IslamabadInteractiveMap(
                                places = filteredPlaces,
                                selectedPinId = placesState.selectedMapPinId,
                                suggestedPlaceId = topSuggestedPlace?.place?.id,
                                onPinClick = { place, _ ->
                                    onSelectMapPin(place.id)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(310.dp),
                            )
                            val pinnedItem = filteredPlaces.firstOrNull {
                                it.place.id == placesState.selectedMapPinId
                            } ?: filteredPlaces.firstOrNull()
                            pinnedItem?.let { selectedItem ->
                                StudyPlaceCard(
                                    item = selectedItem,
                                    saved = favouriteIds.contains(selectedItem.place.id),
                                    isSuggestedTop = topSuggestedPlace?.place?.id == selectedItem.place.id,
                                    onClick = { onSelectPlace(selectedItem.place, selectedItem.distanceKm) },
                                    onToggleFavourite = { onToggleFavourite(selectedItem.place, selectedItem.distanceKm) },
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                filteredPlaces.forEach { item ->
                                    StudyPlaceCard(
                                        item = item,
                                        saved = favouriteIds.contains(item.place.id),
                                        isSuggestedTop = topSuggestedPlace?.place?.id == item.place.id,
                                        onClick = { onSelectPlace(item.place, item.distanceKm) },
                                        onToggleFavourite = { onToggleFavourite(item.place, item.distanceKm) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (manualDialogOpen) {
        ManualLocationDialog(
            initialLat = displayLat,
            initialLng = displayLng,
            onDismiss = { manualDialogOpen = false },
            onApplyLocation = { lat, lng, label ->
                manualDialogOpen = false
                onApplyManualLocation(lat, lng, label)
            },
        )
    }
}
