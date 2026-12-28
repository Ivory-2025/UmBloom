package com.umbloom.app.ui.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Straight
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.TurnSlightLeft
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.umbloom.app.data.Place
import com.umbloom.app.domain.RouteProgress
import com.umbloom.app.domain.RouteStep
import com.umbloom.app.domain.Turn
import com.umbloom.app.domain.WalkingRoute
import com.umbloom.app.ui.theme.BotanicalGreen
import com.umbloom.app.ui.theme.BotanicalGreenDark
import com.umbloom.app.ui.theme.CoralRed
import com.umbloom.app.ui.theme.MutedSlate
import com.umbloom.app.ui.theme.SageMist
import java.util.Date
import kotlin.math.ceil
import kotlin.math.max

internal const val TOP_CONTROLS_DP = 168f   // search bar, filters and the map credit
private const val ROUTE_PANEL_DP = 290f     // the route panel with its steps closed

/** Minutes, arrival time, the next step and, when opened, every step. */
@Composable
internal fun RouteDetails(
    route: WalkingRoute,
    place: Place,
    progress: RouteProgress?,
    updating: Boolean,
    error: String?,
    showSteps: Boolean,
    onShowSteps: () -> Unit,
    onUpdate: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val seconds = progress?.remainingSec ?: route.durationSec
    val metres = progress?.remainingM ?: route.distanceM
    val arrival = DateFormat.getTimeFormat(context).format(Date(System.currentTimeMillis() + (seconds * 1000).toLong()))

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(minutesText(seconds) + " walk", style = MaterialTheme.typography.headlineMedium, color = BotanicalGreenDark)
                Text(
                    "${distanceText(metres)} to ${place.shortName}, arrive about $arrival",
                    style = MaterialTheme.typography.bodyMedium, color = MutedSlate
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.Top)) {
                Icon(Icons.Default.Close, contentDescription = "Close route", tint = MutedSlate)
            }
        }

        if (progress != null) NextStepCard(progress)
        if (progress?.offRoute == true) {
            OutlinedButton(onClick = onUpdate, enabled = !updating, modifier = Modifier.fillMaxWidth()) {
                Text(if (updating) "Finding the route…" else "Update route", color = BotanicalGreen)
            }
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = CoralRed) }

        if (showSteps) LazyColumn(Modifier.weight(1f, fill = false)) {
            items(route.steps) { step -> StepRow(step) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onShowSteps) {
                Text(if (showSteps) "Hide steps" else "All ${route.steps.size} steps", color = BotanicalGreen)
            }
            Spacer(Modifier.weight(1f))
            // The route service asks for this link.
            TextButton(onClick = { uriHandler.openUri("https://www.openstreetmap.org/fixthemap") }) {
                Text("Route by OSRM, FOSSGIS. Fix the map", style = MaterialTheme.typography.labelSmall, color = MutedSlate)
            }
        }
    }
}

/** The next instruction and how far away it is. */
@Composable
private fun NextStepCard(progress: RouteProgress) {
    val step = progress.nextStep ?: return
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = SageMist) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (progress.offRoute) {
                StepIcon(Icons.Default.Route)
                Text(
                    "You are ${distanceText(progress.offRouteM)} from the route",
                    style = MaterialTheme.typography.titleMedium, color = BotanicalGreenDark
                )
            } else {
                StepIcon(step.turn.icon)
                Column {
                    Text(step.text, style = MaterialTheme.typography.titleMedium, color = BotanicalGreenDark)
                    Text(
                        if (progress.toNextStepM < 10) "Now" else "In ${distanceText(progress.toNextStepM)}",
                        style = MaterialTheme.typography.bodyMedium, color = MutedSlate
                    )
                }
            }
        }
    }
}

@Composable
private fun StepRow(step: RouteStep) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StepIcon(step.turn.icon)
        Text(step.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (step.turn != Turn.START) {
            Text(distanceText(step.atM), style = MaterialTheme.typography.bodyMedium, color = MutedSlate)
        }
    }
}

@Composable
private fun StepIcon(icon: ImageVector) {
    Box(Modifier.size(36.dp).background(BotanicalGreen, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.White)
    }
}

internal val Turn.icon: ImageVector
    get() = when (this) {
        Turn.START -> Icons.AutoMirrored.Filled.DirectionsWalk
        Turn.STRAIGHT -> Icons.Default.Straight
        Turn.LEFT -> Icons.Default.TurnLeft
        Turn.RIGHT -> Icons.Default.TurnRight
        Turn.SLIGHT_LEFT -> Icons.Default.TurnSlightLeft
        Turn.SLIGHT_RIGHT -> Icons.Default.TurnSlightRight
        Turn.U_TURN -> Icons.Default.UTurnLeft
        Turn.ARRIVE -> Icons.Default.Place
    }

@Composable
internal fun RouteButton(loading: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = !loading, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(19.dp), tint = BotanicalGreen)
        Spacer(Modifier.width(8.dp))
        Text(if (loading) "Finding the route…" else "Show walking route", color = BotanicalGreen)
    }
}

/** Live bus positions are in the university's own app, so this opens it. */
@Composable
internal fun LiveBusLink() {
    val context = LocalContext.current
    TextButton(onClick = { openUmTouch(context) }) {
        Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(19.dp), tint = BotanicalGreen)
        Spacer(Modifier.width(8.dp))
        Text("Track live buses in UM Touch", color = BotanicalGreen)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp), tint = BotanicalGreen)
    }
}

private const val UM_TOUCH = "my.edu.um.app"

/** Opens UM Touch, or its Google Play page when it is not installed. */
private fun openUmTouch(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(UM_TOUCH)
        ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$UM_TOUCH"))
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // No browser and no Play Store: there is nothing to open.
    }
}

internal fun minutesText(seconds: Double): String {
    val minutes = ceil(seconds / 60).toInt().coerceAtLeast(1)
    return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
}

/**
 * Returns the north and south edges to show, so that zooming to them puts the route between the
 * search bar and the panel. The size of the map is in dp.
 */
internal fun edgesAroundRoute(
    north: Double, south: Double, lngSpan: Double, mapWidth: Float, mapHeight: Float
): Pair<Double, Double> {
    val free = mapHeight - TOP_CONTROLS_DP - ROUTE_PANEL_DP
    if (mapWidth <= 0f || free < 60f) return north to south
    // A wide route decides the zoom by its width, so count the height that this zoom shows.
    val height = max(north - south, lngSpan * free / mapWidth)
    val middle = (north + south) / 2
    return Pair(
        middle + height / 2 + height * TOP_CONTROLS_DP / free,
        middle - height / 2 - height * ROUTE_PANEL_DP / free
    )
}
