package com.logos.navigator.ui.map

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.logos.navigator.BuildConfig
import com.logos.navigator.R
import com.logos.navigator.data.model.DistanceUnit
import com.logos.navigator.data.model.IndoorUiState
import com.logos.navigator.data.model.LocationMode
import com.logos.navigator.data.model.MapPoint
import com.logos.navigator.data.model.RouteAction
import com.logos.navigator.data.model.RouteInstruction
import com.logos.navigator.data.model.Room
import com.logos.navigator.navigation.GpsAccuracyPolicy
import com.logos.navigator.navigation.SiteTransitionTimeEstimator
import com.logos.navigator.ui.MainViewModel
import com.logos.navigator.utils.categoryLabel
import com.logos.navigator.utils.formatDistance
import com.logos.navigator.utils.localizedDescription
import com.logos.navigator.utils.localizedName
import com.logos.navigator.utils.localizedTitle
import kotlinx.coroutines.delay
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    state: IndoorUiState,
    viewModel: MainViewModel,
    favoriteRoomIds: Set<String> = emptySet(),
    quickFavoriteRooms: List<Room> = emptyList(),
    onToggleFavorite: (Room) -> Unit = {},
    onOpenFavoriteRoom: (Room) -> Unit = {},
    onSaveCurrentRoute: (Room) -> Unit = {},
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val roomsOnSelectedFloor = remember(state.rooms, state.selectedFloor) {
        state.rooms.filter { it.floor == state.selectedFloor }
    }
    val navigationNodes = remember(state.navigation) { state.navigation?.nodes.orEmpty() }
    val navigationEdges = remember(state.navigation) { state.navigation?.edges.orEmpty() }
    val floorScales = remember(state.navigation) {
        state.navigation?.floors.orEmpty().associate { it.number to it.metersPerUnit }
    }
    val openDoorsPlaces = remember(state.rooms) {
        if (BuildConfig.OPEN_DOORS) OpenDoorsCatalog.roomsFor(state.rooms) else emptyList()
    }
    val openDoorsRoomIds = remember(openDoorsPlaces) { openDoorsPlaces.map { it.second.id }.toSet() }
    val snackbarHostState = remember { SnackbarHostState() }
    var mapView by remember { mutableStateOf<CanvasMapView?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var floorMenuExpanded by remember { mutableStateOf(false) }
    var quickActionsExpanded by remember { mutableStateOf(false) }
    var isPlacingManualPosition by remember { mutableStateOf(false) }
    var isRouteSheetVisible by remember { mutableStateOf(false) }
    var isOpenDoorsSheetVisible by remember { mutableStateOf(false) }
    var followGpsLocation by remember { mutableStateOf(true) }
    var rationaleVisible by remember { mutableStateOf(false) }
    var pendingCameraCenter by remember { mutableStateOf<MapPoint?>(null) }
    var gpsProviderEnabled by remember(context) { mutableStateOf(isGpsProviderEnabled(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) gpsProviderEnabled = isGpsProviderEnabled(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val fine = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            viewModel.setLocationMode(LocationMode.GPS)
        } else {
            viewModel.setLocationMode(LocationMode.MANUAL)
            viewModel.showMessage(context.getString(R.string.gps_permission_denied))
        }
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearMessage()
    }
    LaunchedEffect(state.destination?.id) {
        isRouteSheetVisible = state.destination != null
    }
    LaunchedEffect(state.selectedFloor, state.navigation, pendingCameraCenter, mapView) {
        val point = pendingCameraCenter
        val floorExists = state.navigation?.floors?.any { it.number == state.selectedFloor } == true
        if (point != null && point.floor == state.selectedFloor && floorExists && mapView != null) {
            delay(60)
            mapView?.centerOn(point)
            pendingCameraCenter = null
        }
    }
    LaunchedEffect(
        state.userPosition,
        state.locationMode,
        state.selectedFloor,
        state.isNavigationStarted,
        followGpsLocation,
        mapView,
    ) {
        val point = state.userPosition ?: return@LaunchedEffect
        val shouldFollowPosition = (state.locationMode == LocationMode.GPS && followGpsLocation) ||
            (state.locationMode == LocationMode.MANUAL && state.isNavigationStarted)
        if (shouldFollowPosition && point.floor == state.selectedFloor) mapView?.centerOn(point)
    }

    fun requestGpsPermissionOrStart() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            viewModel.setLocationMode(LocationMode.GPS)
        } else {
            val activity = context.findActivity()
            val shouldExplain = activity != null && (
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) ||
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            if (shouldExplain) rationaleVisible = true
            else locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            stringResource(R.string.map_screen_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Text(
                            stringResource(R.string.map_screen_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    Image(
                        painter = painterResource(R.drawable.logo),
                        contentDescription = stringResource(R.string.splash_description),
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp).size(40.dp).clip(RoundedCornerShape(12.dp)),
                    )
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.menu))
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.about_app)) },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = { menuExpanded = false; onOpenAbout() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share_location)) },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = { menuExpanded = false; shareLocation(context, viewModel) },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            when {
                state.isLoading -> LoadingPanel(Modifier.align(Alignment.Center), stringResource(R.string.loading_data))
                state.loadError != null -> ErrorPanel(
                    title = stringResource(R.string.map_load_error_title),
                    details = state.loadError,
                    onRetry = viewModel::retryLoading,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                else -> {
                    val floor = state.navigation?.floors?.firstOrNull { it.number == state.selectedFloor }
                    AndroidView(
                        factory = { viewContext -> CanvasMapView(viewContext).also { mapView = it } },
                        modifier = Modifier.fillMaxSize(),
                        update = { view ->
                            mapView = view
                            view.submit(
                                floor = floor,
                                rooms = roomsOnSelectedFloor,
                                nodes = navigationNodes,
                                edges = navigationEdges,
                                userPosition = state.userPosition,
                                accuracyMeters = state.gpsAccuracyMeters,
                                locationMode = state.locationMode,
                                route = state.route,
                                routeOriginPosition = state.routeOriginPosition,
                                destination = state.destination,
                                selectedRoom = state.selectedRoom,
                                settings = state.settings,
                                compassHeadingDegrees = state.compassHeadingDegrees,
                                onManualPosition = { x, y ->
                                    viewModel.setManualPosition(x, y)
                                    isPlacingManualPosition = false
                                    if (state.destination != null) isRouteSheetVisible = true
                                },
                                onRoomTap = viewModel::showRoom,
                                onTapCoordinate = viewModel::onMapTapCoordinate,
                                onUserPan = { followGpsLocation = false },
                                manualPositionSelectionMode = isPlacingManualPosition,
                                openDoorsRoomIds = openDoorsRoomIds,
                                onManualPositionInRoom = { room, x, y ->
                                    viewModel.setManualPositionInRoom(room, x, y)
                                    isPlacingManualPosition = false
                                    if (state.destination != null) isRouteSheetVisible = true
                                },
                                hasCompassHeading = state.hasCompassHeading,
                                mapOrientation = state.mapOrientations[state.selectedFloor],
                                floorScales = floorScales,
                                routeProgress = state.routeProgress,
                                isNavigationStarted = state.isNavigationStarted,
                            )
                        },
                    )

                    Column(
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalIconButton(
                            onClick = { mapView?.zoomIn() },
                            enabled = mapView != null,
                        ) {
                            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.zoom_in))
                        }
                        FilledTonalIconButton(
                            onClick = { mapView?.zoomOut() },
                            enabled = mapView != null,
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.zoom_out))
                        }
                    }

                    Column(
                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ModeSwitch(
                            selectedMode = state.locationMode,
                            onSelectGps = {
                                isPlacingManualPosition = false
                                if (state.destination != null) isRouteSheetVisible = true
                                if (state.locationMode != LocationMode.GPS || !state.isGpsActive) requestGpsPermissionOrStart()
                            },
                            onSelectManual = {
                                isPlacingManualPosition = false
                                if (state.destination != null) isRouteSheetVisible = true
                                viewModel.setLocationMode(LocationMode.MANUAL)
                            },
                        )
                        if (state.locationMode == LocationMode.MANUAL && state.userPosition != null && !isPlacingManualPosition) {
                            AssistChip(
                                onClick = {
                                    isPlacingManualPosition = true
                                    viewModel.showMessage(context.getString(R.string.manual_place_hint))
                                },
                                leadingIcon = { Icon(Icons.Default.MyLocation, contentDescription = null) },
                                label = { Text(stringResource(R.string.manual_move_location)) },
                            )
                        }
                        if (state.locationMode == LocationMode.GPS && !gpsProviderEnabled) {
                            GpsProviderWarning(
                                onOpenSettings = {
                                    runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                                },
                                modifier = Modifier.width(290.dp),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                val currentFloorTitle = state.navigation?.floors
                                    ?.firstOrNull { it.number == state.selectedFloor }
                                    ?.localizedTitle(context) ?: stringResource(R.string.floor_title_format, state.selectedFloor)
                                FilterChip(
                                    selected = true,
                                    onClick = { floorMenuExpanded = true },
                                    label = { Text(currentFloorTitle) },
                                    trailingIcon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null) },
                                )
                                DropdownMenu(expanded = floorMenuExpanded, onDismissRequest = { floorMenuExpanded = false }) {
                                    state.navigation?.floors.orEmpty().sortedBy { it.number }.forEach { floorOption ->
                                        DropdownMenuItem(
                                            text = { Text(floorOption.localizedTitle(context)) },
                                            onClick = {
                                                floorMenuExpanded = false
                                                viewModel.selectFloor(floorOption.number)
                                            },
                                        )
                                    }
                                }
                            }
                            Box {
                                AssistChip(
                                    onClick = { quickActionsExpanded = true },
                                    leadingIcon = { Icon(Icons.Default.MoreVert, contentDescription = null) },
                                    label = { Text(stringResource(R.string.quick_actions)) },
                                )
                                DropdownMenu(expanded = quickActionsExpanded, onDismissRequest = { quickActionsExpanded = false }) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.quick_nearest_restroom)) },
                                        leadingIcon = { Icon(painterResource(R.drawable.ic_restroom_24), contentDescription = null) },
                                        onClick = {
                                            quickActionsExpanded = false
                                            viewModel.navigateToNearest("restroom")
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.quick_nearest_stairs)) },
                                        leadingIcon = { Icon(painterResource(R.drawable.ic_stairs_24), contentDescription = null) },
                                        onClick = {
                                            quickActionsExpanded = false
                                            viewModel.navigateToNearest("stairs")
                                        },
                                    )
                                    if (BuildConfig.OPEN_DOORS) {
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.quick_open_doors)) },
                                            leadingIcon = { Icon(Icons.Default.Star, contentDescription = null) },
                                            onClick = {
                                                quickActionsExpanded = false
                                                isOpenDoorsSheetVisible = true
                                            },
                                        )
                                    }
                                    if (quickFavoriteRooms.isNotEmpty()) {
                                        HorizontalDivider()
                                        quickFavoriteRooms.take(5).forEach { room ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(
                                                            room.number?.let { context.getString(R.string.cabinet_number_format, it) }
                                                                ?: context.categoryLabel(room.category),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                        )
                                                        Text(room.localizedName(context), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                },
                                                leadingIcon = { Icon(Icons.Default.StarBorder, contentDescription = null) },
                                                onClick = {
                                                    quickActionsExpanded = false
                                                    onOpenFavoriteRoom(room)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (state.locationMode == LocationMode.GPS && state.userPosition != null) {
                            AssistChip(
                                onClick = {
                                    followGpsLocation = !followGpsLocation
                                    if (followGpsLocation) state.userPosition?.let { mapView?.centerOn(it) }
                                },
                                leadingIcon = { Icon(Icons.Default.MyLocation, contentDescription = null) },
                                label = {
                                    Text(
                                        stringResource(
                                            if (followGpsLocation) R.string.gps_following else R.string.gps_follow,
                                        ),
                                    )
                                },
                            )
                        }
                        when {
                            state.locationMode == LocationMode.GPS && state.gpsWarning != null -> GpsWarningCard(
                                warning = state.gpsWarning,
                                onManual = {
                                    isPlacingManualPosition = false
                                    viewModel.setLocationMode(LocationMode.MANUAL)
                                },
                                onRetryGps = if (state.isGpsActive) null else ::requestGpsPermissionOrStart,
                                modifier = Modifier.width(290.dp),
                            )
                            state.locationMode == LocationMode.GPS &&
                                GpsAccuracyPolicy.displayRadiusMeters(state.gpsAccuracyMeters) != null -> Text(
                                stringResource(
                                    R.string.location_accuracy,
                                    requireNotNull(GpsAccuracyPolicy.displayRadiusMeters(state.gpsAccuracyMeters)),
                                ),
                                modifier = Modifier
                                    .mapOverlayLabel()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            state.locationMode == LocationMode.MANUAL && isPlacingManualPosition -> Text(
                                stringResource(R.string.manual_place_hint),
                                modifier = Modifier
                                    .width(270.dp)
                                    .mapOverlayLabel()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            state.locationMode == LocationMode.MANUAL && state.userPosition == null -> Text(
                                stringResource(R.string.location_hint),
                                modifier = Modifier
                                    .width(270.dp)
                                    .mapOverlayLabel()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                style = MaterialTheme.typography.labelMedium,
                            )
                            state.locationMode == LocationMode.MANUAL && state.userPosition?.floor != state.selectedFloor -> Text(
                                stringResource(R.string.location_hint_other_floor, state.userPosition?.floor ?: state.selectedFloor),
                                modifier = Modifier
                                    .width(270.dp)
                                    .mapOverlayLabel()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        if (state.locationMode == LocationMode.GPS && state.userPosition != null && state.userPosition.floor != state.selectedFloor) {
                            Text(
                                stringResource(R.string.location_on_floor, state.userPosition.floor),
                                modifier = Modifier
                                    .mapOverlayLabel()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        // GPS cannot tell floors apart, so let the user say which floor they are on
                        // without having to build a route first.
                        if (state.locationMode == LocationMode.GPS && state.gpsCoordinates != null &&
                            state.userPosition?.floor != state.selectedFloor && state.destination == null
                        ) {
                            AssistChip(
                                onClick = { viewModel.confirmGpsFloor(state.selectedFloor) },
                                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                                label = { Text(stringResource(R.string.gps_i_am_on_this_floor, state.selectedFloor)) },
                            )
                        }
                    }

                    val transitionHint = viewModel.transitionHint(state.selectedFloor)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                when {
                                    state.locationMode == LocationMode.MANUAL && isPlacingManualPosition -> {
                                        isPlacingManualPosition = false
                                        if (state.destination != null) isRouteSheetVisible = true
                                    }
                                    state.locationMode == LocationMode.MANUAL && state.userPosition == null -> {
                                        isPlacingManualPosition = true
                                        viewModel.showMessage(context.getString(R.string.manual_place_hint))
                                    }
                                    else -> {
                                        val point = state.userPosition
                                        followGpsLocation = true
                                        if (point == null) {
                                            viewModel.goToMyLocation()
                                        } else if (point.floor != state.selectedFloor) {
                                            pendingCameraCenter = point
                                            viewModel.selectFloor(point.floor)
                                        } else {
                                            mapView?.centerOn(point)
                                        }
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    if (isPlacingManualPosition) Icons.Default.Close else Icons.Default.MyLocation,
                                    contentDescription = null,
                                )
                            },
                            text = {
                                Text(
                                    stringResource(
                                        when {
                                            isPlacingManualPosition -> R.string.cancel_manual_placement
                                            state.locationMode == LocationMode.MANUAL && state.userPosition == null -> R.string.manual_place_location
                                            else -> R.string.my_location
                                        },
                                    ),
                                )
                            },
                            expanded = !(state.destination != null && isRouteSheetVisible && state.selectedRoom == null) ||
                                isPlacingManualPosition,
                            shape = RoundedCornerShape(18.dp),
                            containerColor = if (isPlacingManualPosition) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            contentColor = if (isPlacingManualPosition) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            },
                        )
                        if (state.destination != null && state.selectedRoom == null && isRouteSheetVisible) {
                            RoutePanel(
                                state = state,
                                transitionHint = transitionHint,
                                onConfirmFloor = if (state.locationMode == LocationMode.GPS &&
                                    state.userPosition?.floor != state.selectedFloor
                                ) {
                                    { viewModel.confirmGpsFloor(state.selectedFloor) }
                                } else {
                                    null
                                },
                                onSelectStartLocation = {
                                    isRouteSheetVisible = false
                                    isPlacingManualPosition = true
                                    if (state.locationMode != LocationMode.MANUAL) viewModel.setLocationMode(LocationMode.MANUAL)
                                    viewModel.showMessage(context.getString(R.string.manual_place_hint))
                                },
                                onStartNavigation = {
                                    followGpsLocation = true
                                    viewModel.startNavigation()
                                },
                                onCancelRoute = viewModel::clearRoute,
                                onPreviousStep = viewModel::previousRouteStep,
                                onNextStep = viewModel::advanceRouteStep,
                                onShare = { shareLocation(context, viewModel) },
                                onSaveRoute = onSaveCurrentRoute,
                                distanceUnit = state.settings.distanceUnit,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (BuildConfig.OPEN_DOORS && isOpenDoorsSheetVisible) {
        OpenDoorsSheet(
            venues = openDoorsPlaces,
            onDismiss = { isOpenDoorsSheetVisible = false },
            onRoute = { room ->
                isOpenDoorsSheetVisible = false
                viewModel.navigateTo(room)
            },
        )
    }

    if (rationaleVisible) {
        AlertDialog(
            onDismissRequest = { rationaleVisible = false },
            title = { Text(stringResource(R.string.gps_permission_title)) },
            text = {
                Text(stringResource(R.string.gps_permission_rationale))
            },
            confirmButton = {
                Button(onClick = {
                    rationaleVisible = false
                    locationPermissionLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                    )
                }) { Text(stringResource(R.string.gps_permission_continue)) }
            },
            dismissButton = {
                TextButton(onClick = { rationaleVisible = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    state.selectedRoom?.let { room ->
        RoomDetailsSheet(
            room = room,
            openDoorsVenue = openDoorsPlaces.firstOrNull { it.second.id == room.id }?.first,
            isFavorite = room.id in favoriteRoomIds,
            canSetPosition = state.locationMode == LocationMode.MANUAL && room.routeAvailable &&
                !room.nodeId.isNullOrBlank() && (room.centerX ?: room.x) != null && (room.centerY ?: room.y) != null,
            onToggleFavorite = { onToggleFavorite(room) },
            onDismiss = viewModel::dismissRoomDetails,
            onSetPosition = {
                val x = room.centerX ?: room.x
                val y = room.centerY ?: room.y
                if (x != null && y != null) {
                    viewModel.setManualPositionInRoom(room, x.toFloat(), y.toFloat())
                    viewModel.showMessage(context.getString(R.string.manual_location_set))
                }
                viewModel.dismissRoomDetails()
            },
            onRoute = { viewModel.navigateTo(room) },
            onShare = { shareRoom(context, room) },
        )
    }
}

@Composable
private fun Modifier.mapOverlayLabel(): Modifier = this
    .clip(RoundedCornerShape(12.dp))
    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))

@Composable
private fun ModeSwitch(
    selectedMode: LocationMode,
    onSelectGps: () -> Unit,
    onSelectManual: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 3.dp,
    ) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ModeButton(stringResource(R.string.location_gps), selectedMode == LocationMode.GPS, onSelectGps)
            ModeButton(stringResource(R.string.location_manual), selectedMode == LocationMode.MANUAL, onSelectManual)
        }
    }
}

@Composable
private fun ModeButton(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = Modifier
            .clip(shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected },
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun GpsProviderWarning(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.98f)),
    ) {
        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(stringResource(R.string.gps_enable_message), style = MaterialTheme.typography.labelMedium)
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gps_enable_button))
            }
        }
    }
}

@Composable
private fun GpsWarningCard(
    warning: String,
    onManual: () -> Unit,
    onRetryGps: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.97f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(warning, style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onRetryGps != null) {
                    TextButton(onClick = onRetryGps) { Text(stringResource(R.string.gps_retry)) }
                }
                TextButton(onClick = onManual) { Text(stringResource(R.string.location_manual)) }
            }
        }
    }
}

@Composable
private fun RoutePanel(
    state: IndoorUiState,
    transitionHint: String?,
    onConfirmFloor: (() -> Unit)?,
    onSelectStartLocation: () -> Unit,
    onStartNavigation: () -> Unit,
    onCancelRoute: () -> Unit,
    onPreviousStep: () -> Unit,
    onNextStep: () -> Unit,
    onShare: () -> Unit,
    onSaveRoute: (Room) -> Unit,
    distanceUnit: DistanceUnit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val destination = state.destination ?: return
    val configuration = LocalConfiguration.current
    val maxStepsHeight = (configuration.screenHeightDp * 0.32f).dp
    var actionsExpanded by remember(destination.id) { mutableStateOf(false) }
    var showAllSteps by remember(destination.id) { mutableStateOf(false) }
    var collapsed by remember(destination.id) { mutableStateOf(false) }

    val displaySteps = state.routeSteps.withIndex().filter { (_, instruction) ->
        instruction.action != RouteAction.ARRIVAL &&
            (instruction.action != RouteAction.START || instruction.destinationName != null)
    }.toMutableList().apply {
        state.routeSteps.lastOrNull()
            ?.takeIf { instruction ->
                state.isNavigationStarted && state.currentRouteStepIndex == state.routeSteps.lastIndex &&
                    instruction.action == RouteAction.ARRIVAL
            }
            ?.let { add(IndexedValue(state.routeSteps.lastIndex, it)) }
    }
    val matchedCurrentStep = displaySteps.indexOfFirst { it.index == state.currentRouteStepIndex }
    val activeDisplayIndex = when {
        displaySteps.isEmpty() -> -1
        !state.isNavigationStarted -> 0
        matchedCurrentStep >= 0 -> matchedCurrentStep
        else -> displaySteps.indexOfLast { it.index <= state.currentRouteStepIndex }.coerceAtLeast(0)
    }
    val floorLabel = stringResource(R.string.floor_number_format, destination.floor)
    val destinationHeading = destination.number?.let { stringResource(R.string.route_destination_room, it) }
        ?: destination.localizedName(context)
    val destinationDetail = if (destination.number != null) {
        stringResource(R.string.route_room_floor_detail, floorLabel, destination.localizedName(context))
    } else {
        stringResource(R.string.route_room_floor_detail, floorLabel, context.categoryLabel(destination.category))
    }
    val remainingMeters = state.routeDistanceMeters?.let { total ->
        (total * (1.0 - state.routeProgress.coerceIn(0f, 1f))).coerceAtLeast(0.0)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 10.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        stringResource(R.string.route_sheet_eyebrow).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        destinationHeading,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        destinationDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box {
                    IconButton(onClick = { actionsExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.quick_actions))
                    }
                    DropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.change_start_location)) },
                            leadingIcon = { Icon(Icons.Default.MyLocation, contentDescription = null) },
                            onClick = {
                                actionsExpanded = false
                                onSelectStartLocation()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.save_route)) },
                            leadingIcon = { Icon(Icons.Default.BookmarkAdd, contentDescription = null) },
                            onClick = {
                                actionsExpanded = false
                                onSaveRoute(destination)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share_button)) },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            onClick = {
                                actionsExpanded = false
                                onShare()
                            },
                        )
                    }
                }
                IconButton(onClick = { collapsed = !collapsed }) {
                    Icon(
                        if (collapsed) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(if (collapsed) R.string.route_panel_expand else R.string.route_panel_collapse),
                    )
                }
            }

            if (state.routeDistanceMeters != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(
                            R.string.route_card_summary,
                            state.routeMinutes ?: 1,
                            context.formatDistance(state.routeDistanceMeters, distanceUnit),
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (state.isNavigationStarted && remainingMeters != null) {
                        val remainingSeconds = SiteTransitionTimeEstimator.remainingSeconds(
                            totalDistanceMeters = state.routeDistanceMeters ?: 0.0,
                            routeProgress = state.routeProgress,
                            walkingSpeedKmh = state.settings.walkingSpeedKmh.toDouble(),
                            route = state.route.orEmpty(),
                            steps = state.routeSteps,
                            at = LocalDateTime.now(),
                        )
                        val remainingMinutes = kotlin.math.ceil(remainingSeconds / 60.0).toInt().coerceAtLeast(0)
                        Text(
                            stringResource(
                                R.string.route_remaining_with_time,
                                context.formatDistance(remainingMeters, distanceUnit),
                                remainingMinutes,
                            ),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                        )
                    }
                }
                if (state.isNavigationStarted) {
                    LinearProgressIndicator(
                        progress = { state.routeProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(end = 8.dp).height(5.dp).clip(CircleShape),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }

            if (transitionHint != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        transitionHint,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    if (onConfirmFloor != null) {
                        TextButton(onClick = onConfirmFloor) { Text(stringResource(R.string.confirm_floor)) }
                    }
                }
            }

            if (!collapsed) {
                if (state.route == null) {
                    Text(
                        stringResource(
                            if (state.userPosition == null) R.string.route_card_location_missing
                            else R.string.route_card_no_path,
                        ),
                        modifier = Modifier.padding(end = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (activeDisplayIndex >= 0) {
                    val stepsToShow = if (showAllSteps) displaySteps else listOf(displaySteps[activeDisplayIndex])
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp)
                            .heightIn(max = maxStepsHeight)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        stepsToShow.forEach { indexedInstruction ->
                            val displayIndex = displaySteps.indexOfFirst { it.index == indexedInstruction.index }
                            RouteStepRow(
                                number = displayIndex + 1,
                                instruction = indexedInstruction.value,
                                label = routeInstructionLabel(context, indexedInstruction.value, state),
                                isCurrent = displayIndex == activeDisplayIndex && state.isNavigationStarted,
                                isDone = state.isNavigationStarted && displayIndex < activeDisplayIndex,
                                distanceUnit = distanceUnit,
                                singleLine = !showAllSteps,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (state.isNavigationStarted) {
                                stringResource(R.string.route_step_count, activeDisplayIndex + 1, displaySteps.size)
                            } else {
                                stringResource(R.string.route_preview_hint)
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.isNavigationStarted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TextButton(onClick = { showAllSteps = !showAllSteps }) {
                            Text(stringResource(if (showAllSteps) R.string.route_hide_steps else R.string.route_show_steps))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when {
                        state.route == null -> Button(
                            onClick = onSelectStartLocation,
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.route_choose_start), maxLines = 1)
                        }
                        !state.isNavigationStarted -> Button(
                            onClick = onStartNavigation,
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.start_navigation), maxLines = 1)
                        }
                        state.locationMode == LocationMode.MANUAL -> {
                            OutlinedButton(
                                onClick = onPreviousStep,
                                enabled = state.currentRouteStepIndex > 0,
                                modifier = Modifier.weight(1f),
                                shape = CircleShape,
                            ) {
                                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = null)
                                Text(stringResource(R.string.previous_step), maxLines = 1)
                            }
                            Button(
                                onClick = onNextStep,
                                enabled = state.currentRouteStepIndex < state.routeSteps.lastIndex,
                                modifier = Modifier.weight(1f),
                                shape = CircleShape,
                            ) {
                                Text(stringResource(R.string.next_step), maxLines = 1)
                                Icon(Icons.Default.KeyboardArrowRight, contentDescription = null)
                            }
                        }
                        else -> Spacer(Modifier.weight(1f))
                    }
                    OutlinedButton(
                        onClick = onCancelRoute,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cancel_route))
                        if (state.isNavigationStarted && state.locationMode != LocationMode.MANUAL) {
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.cancel_route), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteStepRow(
    number: Int,
    instruction: RouteInstruction,
    label: String,
    isCurrent: Boolean,
    isDone: Boolean,
    distanceUnit: DistanceUnit,
    singleLine: Boolean,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            RouteActionIcon(
                action = instruction.action,
                tint = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = if (singleLine) 2 else 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (instruction.distanceMeters > 0.5) {
                Text(
                    context.formatDistance(instruction.distanceMeters, distanceUnit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            number.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun routeInstructionLabel(context: Context, instruction: RouteInstruction, state: IndoorUiState): String {
    val floor = instruction.targetFloor ?: state.destination?.floor ?: state.selectedFloor
    return when (instruction.action) {
        RouteAction.START -> instruction.destinationName?.let { context.getString(R.string.step_start_room, it) }
            ?: context.getString(R.string.step_start)
        RouteAction.STRAIGHT -> context.getString(R.string.step_straight)
        RouteAction.TURN_LEFT -> context.getString(R.string.step_turn_left)
        RouteAction.TURN_RIGHT -> context.getString(R.string.step_turn_right)
        RouteAction.SLIGHT_LEFT -> context.getString(R.string.step_slight_left)
        RouteAction.SLIGHT_RIGHT -> context.getString(R.string.step_slight_right)
        RouteAction.U_TURN -> context.getString(R.string.step_u_turn)
        RouteAction.DOOR -> instruction.destinationName?.let { context.getString(R.string.step_door, it) }
            ?: context.getString(R.string.step_door_generic)
        RouteAction.STAIRS_UP -> context.getString(R.string.step_stairs_up, floor)
        RouteAction.STAIRS_DOWN -> context.getString(R.string.step_stairs_down, floor)
        RouteAction.ELEVATOR -> context.getString(R.string.step_elevator, floor)
        RouteAction.ARRIVAL -> instruction.destinationName?.let { context.getString(R.string.step_arrival, it) }
            ?: context.getString(R.string.step_start)
    }
}

@Composable
private fun RouteActionIcon(action: RouteAction, tint: Color, modifier: Modifier = Modifier) {
    if (action == RouteAction.STAIRS_UP || action == RouteAction.STAIRS_DOWN) {
        Icon(painterResource(R.drawable.ic_stairs_24), contentDescription = null, tint = tint, modifier = modifier)
        return
    }
    val vector = when (action) {
        RouteAction.START -> Icons.Default.PlayArrow
        RouteAction.STRAIGHT, RouteAction.ELEVATOR -> Icons.Default.ArrowUpward
        RouteAction.TURN_LEFT, RouteAction.SLIGHT_LEFT -> Icons.Default.KeyboardArrowLeft
        RouteAction.TURN_RIGHT, RouteAction.SLIGHT_RIGHT -> Icons.Default.KeyboardArrowRight
        RouteAction.U_TURN -> Icons.Default.Replay
        RouteAction.DOOR -> Icons.Default.Home
        RouteAction.ARRIVAL -> Icons.Default.Flag
        RouteAction.STAIRS_UP, RouteAction.STAIRS_DOWN -> Icons.Default.ArrowDownward
    }
    Icon(vector, contentDescription = null, tint = tint, modifier = modifier)
}

@Composable
private fun OpenDoorsRoomInfo(venue: OpenDoorsVenue) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.open_doors_venue_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                venue.title.resolve(context),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                venue.highlights.joinToString(" · ") { it.resolve(context) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                venue.description.resolve(context),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                venue.audience.resolve(context),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                venue.leader.resolve(context),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomDetailsSheet(
    room: Room,
    openDoorsVenue: OpenDoorsVenue?,
    isFavorite: Boolean,
    canSetPosition: Boolean,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
    onSetPosition: () -> Unit,
    onRoute: () -> Unit,
    onShare: () -> Unit,
) {
    val context = LocalContext.current
    val cabinetLabel = room.number?.let { stringResource(R.string.cabinet_number_format, it) }
    val floorLabel = stringResource(R.string.floor_number_format, room.floor)
    val roomCategory = context.categoryLabel(room.category)
    val roomMetadata = if (cabinetLabel == null) {
        stringResource(R.string.room_floor_category_only, floorLabel, roomCategory)
    } else {
        stringResource(R.string.room_number_floor_category, cabinetLabel, floorLabel, roomCategory)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        scrimColor = Color.Transparent,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(room.localizedName(context), modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
                        tint = if (isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close_room_card))
                }
            }
            Text(roomMetadata, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            if (openDoorsVenue != null) {
                OpenDoorsRoomInfo(venue = openDoorsVenue)
            } else {
                room.localizedDescription(context)?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (canSetPosition) {
                OutlinedButton(onClick = onSetPosition, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.MyLocation, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.set_location_here))
                }
            }
            if (room.routeAvailable && !room.nodeId.isNullOrBlank()) {
                Button(onClick = onRoute, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.start_route)) }
            }
            OutlinedButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.share_room_button))
            }
        }
    }
}

@Composable
private fun LoadingPanel(modifier: Modifier = Modifier, message: String) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        CircularProgressIndicator()
        Text(message)
    }
}

@Composable
private fun ErrorPanel(title: String, details: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(details, style = MaterialTheme.typography.bodySmall)
            Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }
}

private fun shareLocation(context: Context, viewModel: MainViewModel) {
    shareText(context, viewModel.shareLocationText(), context.getString(R.string.share_location))
}

private fun shareRoom(context: Context, room: Room) {
    val roomNumber = room.number?.let { number ->
        context.getString(R.string.share_room_number_format, context.getString(R.string.cabinet_number_format, number))
    }.orEmpty()
    val shareMessage = context.getString(
        R.string.share_room_text,
        context.getString(R.string.organization_name),
        room.localizedName(context),
        roomNumber,
        context.getString(R.string.floor_number_format, room.floor),
    )
    shareText(context, shareMessage, context.getString(R.string.share_room_button))
}

private fun isGpsProviderEnabled(context: Context): Boolean = runCatching {
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return@runCatching false
    LocationManagerCompat.isLocationEnabled(locationManager) &&
        (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
}.getOrDefault(true)

private fun shareText(context: Context, text: String, chooserTitle: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(sendIntent, chooserTitle)) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
