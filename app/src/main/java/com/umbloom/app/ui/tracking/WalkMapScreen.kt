package com.umbloom.app.ui.tracking

import android.annotation.SuppressLint
import android.text.format.DateFormat
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.umbloom.app.data.Place
import com.umbloom.app.domain.RoutePoint
import com.umbloom.app.domain.RouteProgress
import com.umbloom.app.domain.Turn
import com.umbloom.app.domain.WalkingRoute
import com.umbloom.app.domain.splitAt
import com.umbloom.app.domain.stepAfter
import com.umbloom.app.ui.map.CampusOverlay
import com.umbloom.app.ui.map.MapCredit
import com.umbloom.app.ui.map.campusMapView
import com.umbloom.app.ui.map.icon
import com.umbloom.app.ui.map.minutesText
import com.umbloom.app.ui.map.shortName
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.BotanicalGreenDark
import com.umbloom.app.ui.theme.Brass
import com.umbloom.app.ui.theme.CharcoalText
import com.umbloom.app.ui.theme.CoralRed
import com.umbloom.app.ui.theme.HairlineBorder
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.SageMist
import org.osmdroid.util.GeoPoint
import java.util.Date
import java.util.Locale

private const val WALK_ZOOM = 18.0

/** What the walk screen shows. The view model fills it while a walk or ride is recorded. */
data class WalkUiState(
    val cycling: Boolean = false,
    val destination: Place? = null,
    val position: RoutePoint? = null,
    /** Walking direction in degrees from north. */
    val heading: Float? = null,
    val route: WalkingRoute? = null,
    val progress: RouteProgress? = null,
    /** The route service gave no answer, so there are no directions for now. */
    val routeFailed: Boolean = false,
    val steps: Int? = null,
    val stepsHint: String? = null,
    val distanceM: Int = 0,
    val elapsedSec: Long = 0,
    val remainingM: Int? = null
)

/** The page during a walk or ride: a big map with directions, and the numbers in a small bar. */
@Composable
fun WalkMapScreen(state: WalkUiState, onStop: () -> Unit) {
    // The back button does nothing here, so a walk is not ended by accident.
    // It only closes the list of directions.
    var showSteps by rememberSaveable { mutableStateOf(false) }
    BackHandler { showSteps = false }
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    // The map stays on the user until they drag it.
    var following by remember { mutableStateOf(true) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            WalkMap(state, following, onDragged = { following = false })
            Column(
                Modifier.align(Alignment.TopCenter).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val route = state.route
                DirectionBanner(state, showSteps, onToggleSteps = { showSteps = !showSteps })
                if (route != null && showSteps) StepList(route, state.progress, state.cycling, Modifier.weight(1f, fill = false))
            }
            // The open list needs this space
            if (state.route == null || !showSteps) Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Each credit keeps a large touch area, so the two may overlap a little
                Column(verticalArrangement = Arrangement.spacedBy((-18).dp)) {
                    if (state.route != null) RouteCredit()
                    MapCredit()
                }
                if (!following) CentreButton { following = true }
            }
        }
        WalkBar(state, onStop)
    }
}

// ------------------------------------------------------------------------- map

@SuppressLint("ClickableViewAccessibility") // it only watches for drags; the map handles the touch
@Composable
private fun WalkMap(state: WalkUiState, following: Boolean, onDragged: () -> Unit) {
    val context = LocalContext.current
    val overlay = remember { CampusOverlay(context) {} }
    val mapView = remember {
        campusMapView(context, overlay).apply {
            controller.setZoom(WALK_ZOOM)
            var downX = 0f
            var downY = 0f
            val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { downX = event.x; downY = event.y }
                    // Two fingers only zoom, so the map can keep following
                    MotionEvent.ACTION_MOVE -> if (event.pointerCount == 1 &&
                        kotlin.math.hypot(event.x - downX, event.y - downY) > slop
                    ) onDragged()
                }
                false
            }
        }
    }
    DisposableEffect(mapView) {
        val lifecycle = (context as? ComponentActivity)?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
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

    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(state.position, following) {
        val at = state.position?.let { GeoPoint(it.lat, it.lng) } ?: return@LaunchedEffect
        if (!following) return@LaunchedEffect
        if (placed) mapView.controller.animateTo(at) else mapView.controller.setCenter(at)
        placed = true
    }

    val (walked, ahead) = remember(state.route, state.progress?.alongM) {
        val (before, after) = state.route?.splitAt(state.progress?.alongM ?: 0.0) ?: (emptyList<RoutePoint>() to emptyList())
        before.map { GeoPoint(it.lat, it.lng) } to after.map { GeoPoint(it.lat, it.lng) }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { mapView },
        update = { map ->
            overlay.selected = state.destination
            overlay.me = state.position?.let { GeoPoint(it.lat, it.lng) }
            overlay.heading = state.heading
            overlay.route = ahead
            overlay.walked = walked
            map.invalidate()
        }
    )
}

@Composable
private fun CentreButton(onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = BotanicalGreen, shadowElevation = 5.dp) {
        Icon(
            Icons.Default.MyLocation,
            contentDescription = "Centre on me",
            modifier = Modifier.padding(14.dp).size(22.dp),
            tint = Color.White
        )
    }
}

/** The route service asks for this credit and link. */
@Composable
private fun RouteCredit() {
    val uriHandler = LocalUriHandler.current
    Surface(
        onClick = { uriHandler.openUri("https://www.openstreetmap.org/fixthemap") },
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.86f)
    ) {
        Text(
            "Route by OSRM, FOSSGIS. Fix the map",
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = CharcoalText
        )
    }
}

// ------------------------------------------------------------------ directions

@Composable
private fun DirectionBanner(state: WalkUiState, showSteps: Boolean, onToggleSteps: () -> Unit) {
    val toggle = state.route?.let { StepsToggle(it.steps.size, showSteps, onToggleSteps) }
    val progress = state.progress
    val step = progress?.nextStep
    val place = state.destination
    when {
        place == null -> Banner(
            tripIcon(state.cycling),
            if (state.cycling) "Ride in progress" else "Walk in progress",
            "Tap ${endLabel(state)} when you finish.", null, toggle
        )
        progress != null && progress.offRoute -> Banner(
            Icons.Default.Route, "You left the route",
            if (state.routeFailed) "Go back to the blue line." else "Finding a new route…", null, toggle
        )
        step != null -> {
            val then = state.route?.stepAfter(step)
            Banner(
                step.turn.icon,
                if (progress.toNextStepM < 10) "Now" else distanceText(progress.toNextStepM.toInt()),
                step.text, then?.let { "Then: ${it.text}" }, toggle
            )
        }
        state.routeFailed -> Banner(
            Icons.Default.Place, "To ${place.shortName}",
            "No directions now. The dotted line shows the direction.", null, toggle
        )
        else -> Banner(Icons.Default.Route, "To ${place.shortName}", "Finding the route…", null, toggle)
    }
}

private fun tripIcon(cycling: Boolean) =
    if (cycling) Icons.AutoMirrored.Filled.DirectionsBike else Icons.AutoMirrored.Filled.DirectionsWalk

private class StepsToggle(val count: Int, val open: Boolean, val onClick: () -> Unit)

/** With a [toggle], tapping the box opens or closes the list of all directions. */
@Composable
private fun Banner(icon: ImageVector, title: String, text: String, then: String?, toggle: StepsToggle?) {
    Surface(
        onClick = { toggle?.onClick?.invoke() },
        enabled = toggle != null,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = BotanicalGreenDark,
        shadowElevation = 8.dp
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(48.dp), tint = Color.White)
            Column(Modifier.weight(1f)) {
                Text(
                    title, color = Color.White, fontSize = 26.sp, lineHeight = 30.sp,
                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    text, color = Color.White, style = MaterialTheme.typography.titleMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                if (then != null) Text(
                    then, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (toggle != null) Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (toggle.open) "Hide the list" else "Show all ${toggle.count} directions",
                        color = Brass, style = MaterialTheme.typography.labelLarge
                    )
                    Icon(
                        if (toggle.open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null, modifier = Modifier.size(20.dp), tint = Brass
                    )
                }
            }
        }
    }
}

/** Every direction, with the next one marked and the passed ones in grey. */
@Composable
private fun StepList(route: WalkingRoute, progress: RouteProgress?, cycling: Boolean, modifier: Modifier = Modifier) {
    val next = route.steps.indexOf(progress?.nextStep).coerceAtLeast(0)
    // Opens at the direction before the next one, and moves along during the walk
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (next - 1).coerceAtLeast(0))
    LaunchedEffect(next) { list.animateScrollToItem((next - 1).coerceAtLeast(0)) }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Color.White, shadowElevation = 8.dp) {
        LazyColumn(Modifier.padding(vertical = 8.dp).clipToBounds(), state = list) {
            itemsIndexed(route.steps) { i, step ->
                val passed = i < next
                Row(
                    Modifier.fillMaxWidth().background(if (i == next) SageMist else Color.Transparent)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        when {
                            passed -> Icons.Default.Check
                            step.turn == Turn.START -> tripIcon(cycling)
                            else -> step.turn.icon
                        },
                        contentDescription = if (passed) "Done" else null,
                        modifier = Modifier.size(24.dp),
                        tint = if (passed) MutedSlate else BotanicalGreen
                    )
                    Text(
                        step.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (i == next) FontWeight.Bold else null,
                        color = if (passed) MutedSlate else CharcoalText
                    )
                    if (!passed) Text(
                        distanceText((step.atM - (progress?.alongM ?: 0.0)).toInt().coerceAtLeast(0)),
                        style = MaterialTheme.typography.bodyMedium, color = MutedSlate
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------- small bar

private fun endLabel(state: WalkUiState) = if (state.cycling) "End ride" else "End walk"

@Composable
private fun WalkBar(state: WalkUiState, onStop: () -> Unit) {
    val context = LocalContext.current
    val place = state.destination
    val progress = state.progress
    Surface(Modifier.fillMaxWidth(), color = Color.White, shadowElevation = 16.dp) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    val title: String
                    val detail: String?
                    if (place != null && progress != null) {
                        val arrival = DateFormat.getTimeFormat(context)
                            .format(Date(System.currentTimeMillis() + (progress.remainingSec * 1000).toLong()))
                        title = minutesText(progress.remainingSec) + " left"
                        detail = "${distanceText(progress.remainingM.toInt())} to ${place.shortName}, arrive $arrival"
                    } else if (place != null) {
                        title = state.remainingM?.let { distanceText(it) + " to go" } ?: "To ${place.shortName}"
                        detail = "Straight line to ${place.shortName}".takeIf { state.remainingM != null }
                    } else {
                        title = timeText(state.elapsedSec)
                        detail = null
                    }
                    Text(
                        title, style = MaterialTheme.typography.titleLarge,
                        color = BotanicalGreenDark, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    if (detail != null) Text(
                        detail, style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onStop,
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRed, contentColor = Color.White)
                ) { Text(endLabel(state)) }
            }
            HorizontalDivider(color = HairlineBorder)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (!state.cycling) Stat(state.steps?.let { String.format(Locale.US, "%,d", it) } ?: "-", "steps")
                Stat(distanceText(state.distanceM), if (state.cycling) "ridden" else "walked")
                if (place != null) Stat(timeText(state.elapsedSec), "time")
            }
            if (!state.cycling && state.stepsHint != null) {
                Text(state.stepsHint, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = CharcoalText)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MutedSlate)
    }
}

internal fun distanceText(metres: Int): String =
    if (metres < 1000) "$metres m" else String.format(Locale.US, "%.2f km", metres / 1000.0)

internal fun timeText(seconds: Long): String = String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)
