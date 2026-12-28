package com.umbloom.app.ui.map

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.umbloom.app.data.Place
import com.umbloom.app.data.PlaceRepository
import com.umbloom.app.data.location.LiveLocationSource
import com.umbloom.app.data.route.OsmWalkingRouteRepository
import com.umbloom.app.data.route.RouteException
import com.umbloom.app.domain.RoutePoint
import com.umbloom.app.domain.WalkingRoute
import com.umbloom.app.domain.progressAt
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.BotanicalGreenDark
import com.umbloom.app.ui.theme.Brass
import com.umbloom.app.ui.theme.CharcoalText
import com.umbloom.app.ui.theme.CoralRed
import com.umbloom.app.ui.theme.HairlineBorder
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.SageMistBorder
import com.umbloom.app.util.GeoUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView

private val CampusCentre = GeoPoint(3.1222, 101.6530)
private const val START_ZOOM = 15.3
private const val PLACE_ZOOM = 17.0
private const val MAX_BOTH_IN_VIEW_M = 4000.0

private val LocationPermissions =
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

@Composable
fun MapScreen(onStartTracking: (placeCode: String?, startNow: Boolean) -> Unit, onShuttleCheckIn: () -> Unit = {}) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val focusManager = LocalFocusManager.current

    // Start with the bundled CSV so markers show instantly, then refresh from the table.
    var places by remember { mutableStateOf(PlaceRepository.load(context).filter { it.type != "campus" }) }
    LaunchedEffect(Unit) {
        places = PlaceRepository.loadWithFallback(context).filter { it.type != "campus" }
    }

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<PlaceGroup?>(null) }
    var selectedCode by rememberSaveable { mutableStateOf<String?>(null) }
    var night by rememberSaveable { mutableStateOf(false) }
    val selected = places.find { it.code == selectedCode }

    var myLocation by remember { mutableStateOf<GeoPoint?>(null) }

    val scope = rememberCoroutineScope()
    var route by remember { mutableStateOf<WalkingRoute?>(null) }
    var routeError by remember { mutableStateOf<String?>(null) }
    var routeJob by remember { mutableStateOf<Job?>(null) }
    var showSteps by rememberSaveable { mutableStateOf(false) }
    fun clearRoute() {
        routeJob?.cancel()
        routeJob = null
        route = null
        routeError = null
        showSteps = false
    }
    LaunchedEffect(selectedCode) { clearRoute() }
    val routeLine = remember(route) { route?.points.orEmpty().map { GeoPoint(it.lat, it.lng) } }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    // Android stops showing its pop-up after repeated refusals. Then only Settings can turn it on.
    var needsSettings by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        granted = it[Manifest.permission.ACCESS_FINE_LOCATION] == true
        needsSettings = !granted && activity != null &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(LocationPermissions) }

    // current position (FR2.2)
    LaunchedEffect(granted) {
        if (granted) {
            try {
                LiveLocationSource(context).samples().collect { myLocation = GeoPoint(it.lat, it.lng) }
            } catch (e: SecurityException) {
                granted = false
            }
        }
    }

    val overlay = remember { CampusOverlay(context) { place -> selectedCode = place?.code } }
    val mapView = remember {
        campusMapView(context, overlay).apply {
            controller.setZoom(START_ZOOM)
            controller.setCenter(CampusCentre)
        }
    }

    DisposableEffect(mapView) {
        val lifecycle = (context as? ComponentActivity)?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    mapView.onResume()
                    // The user may have just allowed location in Settings.
                    granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                }
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            mapView.onDetach()
        }
    }

    LaunchedEffect(night) {
        mapView.overlayManager.tilesOverlay.apply {
            setColorFilter(if (night) NightTiles else DayTiles)
            loadingBackgroundColor = if (night) 0xFF14271F.toInt() else 0xFFEFEEE6.toInt()
            loadingLineColor = if (night) 0xFF1C3329.toInt() else 0xFFE4E5DB.toInt()
        }
        mapView.invalidate()
    }

    fun open(place: Place) {
        selectedCode = place.code
        query = ""
        focusManager.clearFocus()
        // A filter must never hide the place the user just picked.
        if (filter != null && filter != place.group) filter = null
        val target = GeoPoint(place.lat, place.lng)
        val me = myLocation
        if (me != null && me.metresTo(place) in 50.0..MAX_BOTH_IN_VIEW_M) {
            // Show the user and the place together.
            val border = (120 * context.resources.displayMetrics.density).toInt()
            mapView.zoomToBoundingBox(BoundingBox.fromGeoPoints(listOf(me, target)), true, border, PLACE_ZOOM, 900L)
        } else {
            mapView.controller.animateTo(target, PLACE_ZOOM, 900L)
        }
    }

    fun showRoute(place: Place) {
        val me = myLocation
        if (me == null) {
            routeError = if (granted) "Waiting for your location. Try again in a moment."
                else "Allow location to see the route from where you are."
            return
        }
        routeError = null
        routeJob?.cancel()
        routeJob = scope.launch {
            try {
                val found = OsmWalkingRouteRepository.route(
                    RoutePoint(me.latitude, me.longitude), RoutePoint(place.lat, place.lng), place.shortName
                )
                route = found
                val density = context.resources.displayMetrics.density
                val lats = found.points.map { it.lat }
                val lngs = found.points.map { it.lng }
                val (north, south) = edgesAroundRoute(
                    lats.max(), lats.min(), lngs.max() - lngs.min(),
                    mapView.width / density, mapView.height / density
                )
                val box = BoundingBox(north, lngs.max(), south, lngs.min())
                mapView.zoomToBoundingBox(box, true, (24 * density).toInt(), PLACE_ZOOM, 900L)
            } catch (e: RouteException) {
                routeError = e.message
            }
            routeJob = null
        }
    }

    BackHandler(enabled = query.isNotEmpty() || selected != null) {
        when {
            query.isNotEmpty() -> query = ""
            route != null -> clearRoute()
            else -> selectedCode = null
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        // The panel never covers the search bar and the filters.
        val panelMax = maxHeight - TOP_CONTROLS_DP.dp
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { mapView },
            update = { map ->
                overlay.places = places.filter { filter == null || it.group == filter }
                overlay.selected = selected
                overlay.me = myLocation
                overlay.route = routeLine
                overlay.night = night
                map.invalidate()
            }
        )

        Column(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SearchBar(query, onQueryChange = { query = it }, Modifier.padding(horizontal = 16.dp))
            if (query.isBlank()) {
                FilterRow(
                    groups = PlaceGroup.entries.filter { group -> places.any { it.group == group } },
                    selected = filter,
                    onSelect = {
                        filter = it
                        if (it != null && selected?.group != it) selectedCode = null
                    }
                )
                if (!granted) {
                    LocationOffCard(
                        needsSettings = needsSettings,
                        onAllow = { launcher.launch(LocationPermissions) },
                        onOpenSettings = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                            )
                        }
                    )
                }
            } else {
                SearchResults(places.filter { it.matches(query) }, myLocation, ::open)
            }
        }

        // The results list needs this space while searching.
        if (query.isBlank()) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MapCredit()
                // The open list of steps needs this space.
                if (!showSteps) MapControls(
                    night = night,
                    canCentre = myLocation != null,
                    onNight = { night = !night },
                    onZoomIn = { mapView.controller.zoomIn() },
                    onZoomOut = { mapView.controller.zoomOut() },
                    onCentre = { myLocation?.let { mapView.controller.animateTo(it, PLACE_ZOOM, 900L) } }
                )
            }
            Spacer(Modifier.height(12.dp))
            BottomPanel(
                places = places,
                selected = selected,
                myLocation = myLocation,
                route = route,
                routeLoading = routeJob != null,
                routeError = routeError,
                showSteps = showSteps,
                onOpen = ::open,
                onClose = { selectedCode = null },
                onShowRoute = ::showRoute,
                onCloseRoute = ::clearRoute,
                onShowSteps = { showSteps = !showSteps },
                onStartTracking = { onStartTracking(selectedCode, false) },
                onStartWalk = { onStartTracking(selectedCode, true) },
                onShuttleCheckIn = onShuttleCheckIn,
                modifier = Modifier.heightIn(max = panelMax)
            )
        }
    }
}

/** The OpenStreetMap map without its own buttons. Also used during a walk. */
internal fun campusMapView(context: Context, overlay: CampusOverlay): MapView {
    Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
    Configuration.getInstance().userAgentValue = context.packageName
    return MapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(true)
        zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        // Street names are too small to read on a sharp screen without some scaling.
        isTilesScaledToDpi = true
        tilesScaleFactor = 0.65f
        minZoomLevel = 4.0
        overlays.add(overlay)
    }
}

// ---------------------------------------------------------------- top

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val focusManager = LocalFocusManager.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        Row(
            Modifier.heightIn(min = 52.dp).padding(start = 18.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = BotanicalGreen)
            Spacer(Modifier.width(12.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                cursorBrush = SolidColor(BotanicalGreen),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                decorationBox = { field ->
                    if (query.isEmpty()) {
                        Text("Search campus", style = MaterialTheme.typography.bodyLarge, color = MutedSlate)
                    }
                    field()
                }
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search", tint = MutedSlate)
                }
            }
        }
    }
}

@Composable
private fun FilterRow(groups: List<PlaceGroup>, selected: PlaceGroup?, onSelect: (PlaceGroup?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { FilterPill("All", null, selected == null) { onSelect(null) } }
        items(groups) { group ->
            FilterPill(group.filterName, group, selected == group) {
                onSelect(if (selected == group) null else group)
            }
        }
    }
}

@Composable
private fun FilterPill(name: String, group: PlaceGroup?, selected: Boolean, onClick: () -> Unit) {
    val color = group?.color ?: BotanicalGreen
    Surface(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) color else Color.White,
        shadowElevation = 3.dp
    ) {
        Row(
            Modifier.height(38.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (group != null) {
                Icon(
                    painterResource(group.icon),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (selected) Color.White else color
                )
            }
            Text(
                name,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else CharcoalText
            )
        }
    }
}

@Composable
private fun SearchResults(results: List<Place>, myLocation: GeoPoint?, onOpen: (Place) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        if (results.isEmpty()) {
            Text(
                "No campus place matches that. Try a faculty, a college or a code such as KK8.",
                modifier = Modifier.padding(20.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate
            )
        } else {
            LazyColumn(Modifier.heightIn(max = 320.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                items(results, key = { it.code }) { place ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(place) }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GroupBadge(place.group, 34)
                        Text(
                            place.name,
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        myLocation?.let {
                            Text(distanceText(it.metresTo(place)), style = MaterialTheme.typography.bodyMedium, color = MutedSlate)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationOffCard(needsSettings: Boolean, onAllow: () -> Unit, onOpenSettings: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.medium,
        color = Color.White,
        shadowElevation = 4.dp
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (needsSettings) "Location is off. In Settings, open Permissions, then Location, and allow it."
                else "Location is off, so your position is not shown.",
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate
            )
            Button(onClick = if (needsSettings) onOpenSettings else onAllow) {
                Text(if (needsSettings) "Settings" else "Allow", color = Color.White)
            }
        }
    }
}

// ---------------------------------------------------------------- map corners

/** OpenStreetMap asks every app that uses its map to show this credit. */
@Composable
internal fun MapCredit() {
    val uriHandler = LocalUriHandler.current
    Surface(
        onClick = { uriHandler.openUri("https://www.openstreetmap.org/copyright") },
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.86f)
    ) {
        Text(
            "© OpenStreetMap contributors",
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = CharcoalText
        )
    }
}

@Composable
private fun MapControls(
    night: Boolean,
    canCentre: Boolean,
    onNight: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onCentre: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(shape = CircleShape, color = Color.White, shadowElevation = 5.dp) {
            Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ControlIcon(
                    if (night) Icons.Default.LightMode else Icons.Default.DarkMode,
                    if (night) "Switch to day map" else "Switch to night map",
                    onNight
                )
                HorizontalDivider(Modifier.width(22.dp), color = HairlineBorder)
                ControlIcon(Icons.Default.Add, "Zoom in", onZoomIn)
                ControlIcon(Icons.Default.Remove, "Zoom out", onZoomOut)
            }
        }
        Surface(
            onClick = onCentre,
            enabled = canCentre,
            shape = CircleShape,
            color = if (canCentre) BotanicalGreen else Color.White,
            shadowElevation = 5.dp
        ) {
            Icon(
                Icons.Default.MyLocation,
                contentDescription = "Centre on me",
                modifier = Modifier.padding(14.dp).size(22.dp),
                tint = if (canCentre) Color.White else MutedSlate.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun ControlIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(46.dp)) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(21.dp), tint = BotanicalGreen)
    }
}

// ---------------------------------------------------------------- bottom panel

@Composable
private fun BottomPanel(
    places: List<Place>,
    selected: Place?,
    myLocation: GeoPoint?,
    route: WalkingRoute?,
    routeLoading: Boolean,
    routeError: String?,
    showSteps: Boolean,
    onOpen: (Place) -> Unit,
    onClose: () -> Unit,
    onShowRoute: (Place) -> Unit,
    onCloseRoute: () -> Unit,
    onShowSteps: () -> Unit,
    onStartTracking: () -> Unit,
    onStartWalk: () -> Unit,
    onShuttleCheckIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = Color.White,
        shadowElevation = 16.dp
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp)) {
            AnimatedContent(
                targetState = selected,
                // Only this part shrinks, so the buttons under it always stay on the screen.
                modifier = Modifier.weight(1f, fill = false),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "place"
            ) { place ->
                if (place == null) CampusSummary(places, myLocation, onOpen)
                else if (route == null || place.code != selected?.code) PlaceDetails(place, myLocation, onClose)
                else RouteDetails(
                    route = route,
                    place = place,
                    progress = myLocation?.let { route.progressAt(it.latitude, it.longitude) },
                    updating = routeLoading,
                    error = routeError,
                    showSteps = showSteps,
                    onShowSteps = onShowSteps,
                    onUpdate = { onShowRoute(place) },
                    onClose = onCloseRoute
                )
            }
            if (selected != null && route == null) {
                Spacer(Modifier.height(12.dp))
                RouteButton(routeLoading) { onShowRoute(selected) }
                routeError?.let {
                    Text(it, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = CoralRed)
                }
            }
            if (selected == null || selected.group == PlaceGroup.BUS) LiveBusLink()
            Spacer(Modifier.height(12.dp))
            if (selected != null && route != null) {
                PanelButton("Start walk", Icons.AutoMirrored.Filled.DirectionsWalk, true, onStartWalk, Modifier.fillMaxWidth())
            } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PanelButton("Track a walk", Icons.AutoMirrored.Filled.DirectionsWalk, true, onStartTracking, Modifier.weight(1f))
                PanelButton("Bus check-in", Icons.Default.DirectionsBus, false, onShuttleCheckIn, Modifier.weight(1f))
            }
        }
    }
}

/** Nothing chosen: the campus name and the closest shuttle stop. */
@Composable
private fun CampusSummary(places: List<Place>, myLocation: GeoPoint?, onOpen: (Place) -> Unit) {
    val nearest = myLocation?.let { me ->
        places.filter { it.group == PlaceGroup.BUS }.minByOrNull { me.metresTo(it) }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Universiti Malaya", style = MaterialTheme.typography.headlineMedium, color = BotanicalGreenDark)
        if (nearest == null) {
            Text("Tap a pin to see what is there.", style = MaterialTheme.typography.bodyLarge, color = MutedSlate)
        } else {
            Text(
                "Nearest bus stop: ${nearest.shortName}, ${distanceText(myLocation.metresTo(nearest))}",
                modifier = Modifier.clickable { onOpen(nearest) }.padding(vertical = 4.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = MutedSlate
            )
        }
    }
}

@Composable
private fun PlaceDetails(place: Place, myLocation: GeoPoint?, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GroupBadge(place.group, 48, ring = true)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                place.name,
                style = MaterialTheme.typography.titleLarge,
                color = BotanicalGreenDark,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            val away = myLocation?.let { ", ${distanceText(it.metresTo(place))} away in a straight line" }.orEmpty()
            Text(place.group.singleName + away, style = MaterialTheme.typography.bodyMedium, color = MutedSlate)
        }
        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.Top)) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = MutedSlate)
        }
    }
}

@Composable
private fun PanelButton(
    text: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (primary) Color.White else BotanicalGreen
    val content: @Composable () -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = if (primary) Brass else tint)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1)
    }
    val padding = PaddingValues(horizontal = 12.dp)
    if (primary) {
        Button(onClick, modifier.heightIn(min = 52.dp), contentPadding = padding) { content() }
    } else {
        OutlinedButton(
            onClick,
            modifier.heightIn(min = 52.dp),
            border = BorderStroke(1.dp, SageMistBorder),
            contentPadding = padding
        ) { content() }
    }
}

@Composable
private fun GroupBadge(group: PlaceGroup, sizeDp: Int, ring: Boolean = false) {
    Box(
        Modifier
            .size(sizeDp.dp)
            .background(if (ring) Brass else group.color, CircleShape)
            .padding(if (ring) 2.dp else 0.dp)
            .background(group.color, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(group.icon),
            contentDescription = null,
            modifier = Modifier.size((sizeDp * 0.5f).dp),
            tint = Color.White
        )
    }
}

private fun GeoPoint.metresTo(place: Place) = GeoUtils.haversineM(latitude, longitude, place.lat, place.lng)

// ---------------------------------------------------------------- map colours

/** Softens the OpenStreetMap colours towards ivory and sage, so the pins stand out. */
private val DayTiles = tileFilter(saturation = 0.36f) {
    postConcat(
        ColorMatrix(
            floatArrayOf(
                0.88f, 0f, 0f, 0f, 27f,
                0f, 0.89f, 0f, 0f, 27f,
                0f, 0f, 0.86f, 0f, 24f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
}

/** Turns the light map into a deep green one. */
private val NightTiles = tileFilter(saturation = 0f) {
    postConcat(
        ColorMatrix(
            floatArrayOf(
                -0.62f, 0f, 0f, 0f, 176f,
                0f, -0.62f, 0f, 0f, 198f,
                0f, 0f, -0.62f, 0f, 184f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
}

private fun tileFilter(saturation: Float, change: ColorMatrix.() -> Unit) =
    ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation); change() })
