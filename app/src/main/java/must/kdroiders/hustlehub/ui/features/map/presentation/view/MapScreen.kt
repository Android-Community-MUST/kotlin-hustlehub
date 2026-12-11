package must.kdroiders.hustlehub.ui.features.map.presentation.view

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MapsComposeExperimentalApi
import com.google.maps.android.compose.clustering.Clustering
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch
import must.kdroiders.hustlehub.R
import must.kdroiders.hustlehub.core.network.ConnectivityViewModel
import must.kdroiders.hustlehub.sharedComposables.HustleButton
import must.kdroiders.hustlehub.sharedComposables.HustleButtonVariant
import must.kdroiders.hustlehub.sharedComposables.OfflineBanner
import must.kdroiders.hustlehub.ui.features.map.domain.model.MapPin
import must.kdroiders.hustlehub.ui.features.map.domain.util.distanceMeters
import must.kdroiders.hustlehub.ui.features.map.presentation.view.components.*
import must.kdroiders.hustlehub.ui.features.map.presentation.viewmodel.MapViewModel
import must.kdroiders.hustlehub.ui.features.service.domain.model.ServiceAvailability
import must.kdroiders.hustlehub.ui.features.service.domain.model.ServiceCategory
import must.kdroiders.hustlehub.ui.theme.LocalIsDarkTheme
import timber.log.Timber

private object MapDefaults {
    val MERU_UNIVERSITY = LatLng(0.12678026093702657, 37.71798703306698)
    const val DEFAULT_ZOOM = 16f
    const val MIN_ZOOM = 12f
    const val MAX_ZOOM = 20f
}

@SuppressLint("LocalContextGetResourceValueCall")
@OptIn(ExperimentalMaterial3Api::class, MapsComposeExperimentalApi::class)
@Composable
fun MapScreen(
    onNavigateToServiceDetail: (serviceId: String) -> Unit = {},
    onNavigateToChatDetail: (providerId: String) -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    modifier: Modifier = Modifier,
    mapViewModel: MapViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by mapViewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val connectivityViewModel: ConnectivityViewModel = hiltViewModel()
    val isConnected by connectivityViewModel.isConnected.collectAsStateWithLifecycle()

    // Map Settings State
    var mapType by remember { mutableStateOf(MapType.NORMAL) }
    var isLocationPermissionGranted by remember {
        mutableStateOf(
            checkLocationPermission(context),
        )
    }

    // Map loading state for instant visual radar feedback
    var isMapLoaded by remember { mutableStateOf(false) }

    var selectedPin by remember { mutableStateOf<MapPin?>(null) }
    var showBottomSheet by remember { mutableStateOf(false) }
    var clusterSheetPins by remember { mutableStateOf<List<MapPin>>(emptyList()) }
    var clusterSheetTitle by remember { mutableStateOf("") }
    var showClusterSheet by remember { mutableStateOf(false) }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(MapDefaults.MERU_UNIVERSITY, MapDefaults.DEFAULT_ZOOM)
    }
    val isCompactZoom by remember {
        derivedStateOf { cameraPositionState.position.zoom < 17f }
    }

    // Client to fetch user location for recentering
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    val isSystemInDark = LocalIsDarkTheme.current

    // Map Properties & UI settings
    val mapProperties = remember(mapType, isLocationPermissionGranted, isSystemInDark) {
        val styleJson = if (isSystemInDark) MapTheme.DARK_JSON else MapTheme.LIGHT_JSON
        val styleOptions = try {
            MapStyleOptions(styleJson)
        } catch (e: Exception) {
            Timber.e(e, "Error loading map style options")
            null
        }
        MapProperties(
            mapType = mapType,
            isMyLocationEnabled = isLocationPermissionGranted,
            mapStyleOptions = styleOptions,
            minZoomPreference = MapDefaults.MIN_ZOOM,
            maxZoomPreference = MapDefaults.MAX_ZOOM,
        )
    }

    val uiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            myLocationButtonEnabled = false,
            compassEnabled = false, // Disabled native compass since it gets covered by top search HUD
            mapToolbarEnabled = false,
        )
    }

    val locationPermRequiredMsg = stringResource(R.string.map_perm_required)
    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        isLocationPermissionGranted = granted
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar(locationPermRequiredMsg)
            }
        }
    }

    LaunchedEffect(Unit) {
        mapViewModel.refreshPins()
        if (!isLocationPermissionGranted) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    // Recenter camera and update location in ViewModel when permission is active
    LaunchedEffect(isLocationPermissionGranted) {
        if (isLocationPermissionGranted) {
            try {
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    location?.let {
                        val userLatLng = LatLng(it.latitude, it.longitude)
                        mapViewModel.updateUserLocation(userLatLng)
                        if (!uiState.isInitialCameraAnimationDone) {
                            scope.launch {
                                cameraPositionState.animate(
                                    CameraUpdateFactory.newLatLngZoom(
                                        userLatLng,
                                        MapDefaults.DEFAULT_ZOOM,
                                    ),
                                )
                                mapViewModel.setInitialCameraAnimationDone()
                            }
                        }
                    }
                }
            } catch (e: SecurityException) {
                Timber.e(e, "Security exception while fetching location")
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // 1. Map Renderer
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = uiSettings,
            onMapLoaded = { isMapLoaded = true },
            onMapClick = {
                selectedPin = null
                showBottomSheet = false
                showClusterSheet = false
            },
        ) {
            key(isCompactZoom) {
                Clustering(
                    items = uiState.pins,
                    onClusterClick = { cluster ->
                        val items = cluster.items.toList()
                        val boundsBuilder = LatLngBounds.Builder()
                        items.forEach { boundsBuilder.include(it.position) }
                        val bounds = boundsBuilder.build()
                        val spanMeters = distanceMeters(
                            bounds.southwest.latitude,
                            bounds.southwest.longitude,
                            bounds.northeast.latitude,
                            bounds.northeast.longitude,
                        )
                        if (spanMeters > 15.0 && cameraPositionState.position.zoom < 18f) {
                            scope.launch {
                                cameraPositionState.animate(
                                    CameraUpdateFactory.newLatLngBounds(bounds, 140),
                                )
                            }
                        } else {
                            clusterSheetPins = items
                            clusterSheetTitle = context.getString(R.string.map_cluster_providers_title, items.size)
                            showClusterSheet = true
                        }
                        true
                    },
                    onClusterItemClick = { pin ->
                        selectedPin = pin
                        showBottomSheet = true
                        true
                    },
                    clusterContent = { cluster ->
                        val glowColor = MaterialTheme.colorScheme.primary
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .border(3.dp, glowColor.copy(alpha = 0.35f), shape = CircleShape)
                                .background(glowColor, shape = CircleShape)
                                .border(2.dp, MaterialTheme.colorScheme.surface, shape = CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cluster.size.toString(),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    },
                    clusterItemContent = { pin ->
                        ProviderMarkerContent(
                            pin = pin,
                            compact = isCompactZoom && !pin.isPro,
                        )
                    },
                )
            }
        }

        // 2. Top Floating HUD (Search + Chips + Stats)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OfflineBanner(
                isOnline = isConnected,
                onRetry = { connectivityViewModel.retryConnectivityCheck() },
            )

            // Row 1: Search Bar & Notification Bell
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Search TextField (Glassmorphic look)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                            RoundedCornerShape(24.dp),
                        ).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )

                        // BasicTextField for search input
                        androidx.compose.foundation.text.BasicTextField(
                            value = uiState.searchQuery,
                            onValueChange = { query ->
                                mapViewModel.updateSearchQuery(query)
                            },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Search,
                            ),
                            modifier = Modifier.weight(1f),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (uiState.searchQuery.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.map_search_placeholder),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            ),
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                        )

                        // Filter slider icon
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = stringResource(R.string.cd_filters),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Notification Bell
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = onNavigateToNotifications) {
                        BadgedBox(
                            badge = {
                                if (uiState.notificationCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ) {
                                        Text(
                                            text = uiState.notificationCount.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                            ),
                                        )
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = stringResource(R.string.cd_notifications),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            // Row 2: Category Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Category Filter Chips
                val categories = remember { ServiceCategory.entries }

                categories.forEach { category ->
                    val isSelected = if (category == ServiceCategory.ALL) {
                        uiState.selectedCategory == null
                    } else {
                        uiState.selectedCategory == category
                    }

                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            val targetCategory = if (isSelected || category == ServiceCategory.ALL) null else category
                            mapViewModel.selectCategory(targetCategory)
                        },
                        label = { Text(category.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        leadingIcon = {
                            if (category != ServiceCategory.ALL) {
                                val (icon, _) = getCategoryIconAndColor(category)
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                            selectedBorderColor = Color.Transparent,
                            borderWidth = 1.dp,
                            selectedBorderWidth = 0.dp,
                        ),
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)),
                )
                Spacer(modifier = Modifier.width(4.dp))

                // Availability Filter Chip
                val isAvailableOnly = uiState.availability == ServiceAvailability.AVAILABLE
                FilterChip(
                    selected = isAvailableOnly,
                    onClick = {
                        mapViewModel.selectAvailability(
                            if (isAvailableOnly) null else ServiceAvailability.AVAILABLE,
                        )
                    },
                    label = { Text(stringResource(R.string.map_filter_available_only), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                    leadingIcon = {
                        if (isAvailableOnly) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isAvailableOnly,
                        borderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
                        selectedBorderColor = Color.Transparent,
                        borderWidth = 1.dp,
                        selectedBorderWidth = 0.dp,
                    ),
                )
            }

            // Row 3: Visible Provider Count Badge
            AnimatedContent(
                targetState = uiState.pins.size,
                transitionSpec = {
                    (slideInVertically { height -> height } + fadeIn()) togetherWith
                        (slideOutVertically { height -> -height } + fadeOut())
                },
                label = "ProviderCountAnimation",
            ) { count ->
                val openListCd = stringResource(R.string.cd_open_providers_list)
                val allTitle = stringResource(R.string.map_all_providers_title, count)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                        .semantics { contentDescription = openListCd }
                        .clickable(enabled = count > 0, role = Role.Button) {
                            clusterSheetPins = uiState.pins
                            clusterSheetTitle = allTitle
                            showClusterSheet = true
                        }.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                        )
                        Text(
                            text = if (count == 1) {
                                stringResource(R.string.map_showing_providers_singular, count)
                            } else {
                                stringResource(R.string.map_showing_providers_plural, count)
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                        if (count > 0) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        // 4. Custom Zoom, Compass and Layers Panel (Glassmorphic)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 180.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val refreshTransition = rememberInfiniteTransition(label = "map_refresh_spin")
            val spinAngle by refreshTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "map_refresh_angle",
            )
            val refreshRotation = if (uiState.isLoading) spinAngle else 0f
            MapControlFloatingButton(
                icon = Icons.Default.Refresh,
                contentDescription = stringResource(R.string.map_cd_refresh_pins),
                modifier = Modifier.rotate(refreshRotation),
                onClick = { mapViewModel.refreshPins() },
            )

            val currentBearing = cameraPositionState.position.bearing
            MapControlFloatingButton(
                icon = Icons.Default.Explore,
                contentDescription = stringResource(R.string.map_cd_reset_compass),
                modifier = Modifier.rotate(-currentBearing),
                onClick = {
                    scope.launch {
                        cameraPositionState.animate(
                            CameraUpdateFactory.newCameraPosition(
                                CameraPosition
                                    .Builder(cameraPositionState.position)
                                    .bearing(0f)
                                    .build(),
                            ),
                        )
                    }
                },
            )

            MapControlFloatingButton(
                icon = Icons.Default.Layers,
                contentDescription = stringResource(R.string.map_cd_toggle_type),
                onClick = {
                    mapType = if (mapType == MapType.NORMAL) MapType.HYBRID else MapType.NORMAL
                },
            )

            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
            ) {
                IconButton(
                    onClick = {
                        scope.launch {
                            cameraPositionState.animate(CameraUpdateFactory.zoomIn())
                        }
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.map_cd_zoom_in),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(
                    modifier = Modifier
                        .width(44.dp)
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
                )
                IconButton(
                    onClick = {
                        scope.launch {
                            cameraPositionState.animate(CameraUpdateFactory.zoomOut())
                        }
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = stringResource(R.string.map_cd_zoom_out),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // 5. Custom Recenter Action Panel (Bottom Right)
        val fetchingLocationMsg = stringResource(R.string.map_fetching_location)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Recenter to MUST
            MapControlFloatingButton(
                icon = Icons.Default.School,
                contentDescription = stringResource(R.string.map_cd_center_campus),
                onClick = {
                    scope.launch {
                        cameraPositionState.animate(
                            CameraUpdateFactory.newLatLngZoom(
                                MapDefaults.MERU_UNIVERSITY,
                                MapDefaults.DEFAULT_ZOOM,
                            ),
                        )
                    }
                },
            )

            // Center on user location
            MapControlFloatingButton(
                icon = Icons.Default.MyLocation,
                contentDescription = stringResource(R.string.map_cd_center_my_location),
                onClick = {
                    if (isLocationPermissionGranted) {
                        scope.launch {
                            try {
                                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                                    if (location != null) {
                                        scope.launch {
                                            cameraPositionState.animate(
                                                CameraUpdateFactory.newLatLngZoom(
                                                    LatLng(location.latitude, location.longitude),
                                                    MapDefaults.DEFAULT_ZOOM,
                                                ),
                                            )
                                        }
                                    } else {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(fetchingLocationMsg)
                                        }
                                    }
                                }
                            } catch (e: SecurityException) {
                                Timber.e(e, "Location access denied")
                            }
                        }
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    }
                },
            )
        }

        // 6. Modal Bottom Sheet for tapped Provider Details
        if (showBottomSheet && selectedPin != null) {
            val pin = selectedPin!!
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = {
                    showBottomSheet = false
                    selectedPin = null
                },
                sheetState = sheetState,
                dragHandle = { BottomSheetDefaults.DragHandle() },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                BottomSheetContent(
                    pin = pin,
                    userLocation = uiState.userLocation,
                    onNavigateToServiceDetail = onNavigateToServiceDetail,
                    onNavigateToChatDetail = onNavigateToChatDetail,
                    onDismiss = {
                        scope.launch { sheetState.hide() }.invokeOnCompletion {
                            if (!sheetState.isVisible) {
                                showBottomSheet = false
                                selectedPin = null
                            }
                        }
                    },
                )
            }
        }

        if (showClusterSheet && clusterSheetPins.isNotEmpty()) {
            val clusterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = {
                    showClusterSheet = false
                },
                sheetState = clusterSheetState,
                dragHandle = { BottomSheetDefaults.DragHandle() },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                ClusterProvidersSheetContent(
                    title = clusterSheetTitle,
                    pins = clusterSheetPins,
                    userLocation = uiState.userLocation,
                    onSelectPin = { pin ->
                        scope.launch { clusterSheetState.hide() }.invokeOnCompletion {
                            showClusterSheet = false
                            onNavigateToServiceDetail(pin.serviceId)
                        }
                    },
                    onMessageProvider = { providerId ->
                        scope.launch { clusterSheetState.hide() }.invokeOnCompletion {
                            showClusterSheet = false
                            onNavigateToChatDetail(providerId)
                        }
                    },
                )
            }
        }

        // 7. Permission Alert Card Overlay (Graceful Handling)
        AnimatedVisibility(
            visible = !isLocationPermissionGranted,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp)
                .padding(end = 76.dp), // Leave space for bottom right buttons
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                ),
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f),
                            ),
                        ),
                        shape = RoundedCornerShape(16.dp),
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = stringResource(R.string.map_cd_location_info),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.map_enable_location_title),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(R.string.map_enable_location_desc),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 16.sp,
                    )
                    HustleButton(
                        text = stringResource(R.string.action_grant_access),
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        },
                        variant = HustleButtonVariant.Primary,
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        // 7. Instant Radar Loading Overlay (Frame 1 instant feedback)
        AnimatedVisibility(
            visible = !isMapLoaded,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(400)),
        ) {
            MapRadarLoadingOverlay()
        }
    }
}
