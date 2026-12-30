package com.umbloom.app.data.route

import com.umbloom.app.domain.RoutePoint
import com.umbloom.app.domain.RouteStep
import com.umbloom.app.domain.Turn
import com.umbloom.app.domain.WalkingRoute
import com.umbloom.app.util.GeoUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Its message can be shown to the user. */
class RouteException(message: String) : Exception(message)

interface WalkingRouteRepository {
    /** With [cycling], the route uses roads and paths where a bicycle may go. */
    suspend fun route(from: RoutePoint, to: RoutePoint, toName: String, cycling: Boolean = false): WalkingRoute
}

/**
 * Walking and cycling routes on OpenStreetMap paths, from the free FOSSGIS server that AI Help also uses.
 * Its rules: at most one request per second, a real user agent, and the credit shown on screen.
 */
object OsmWalkingRouteRepository : WalkingRouteRepository {
    private const val WALK_SERVER = "https://routing.openstreetmap.de/routed-foot/route/v1/foot/"
    private const val BIKE_SERVER = "https://routing.openstreetmap.de/routed-bike/route/v1/bike/"
    private const val MAX_TRIP_M = 10_000.0
    private val oneAtATime = Mutex()
    private var lastCallMs = 0L

    override suspend fun route(
        from: RoutePoint, to: RoutePoint, toName: String, cycling: Boolean
    ): WalkingRoute {
        val server = if (cycling) BIKE_SERVER else WALK_SERVER
        if (GeoUtils.haversineM(from.lat, from.lng, to.lat, to.lng) > MAX_TRIP_M) {
            throw RouteException("You are too far away to ${if (cycling) "ride" else "walk"} there.")
        }
        val path = String.format(Locale.US, "%.6f,%.6f;%.6f,%.6f", from.lng, from.lat, to.lng, to.lat)
        val body = try {
            oneAtATime.withLock {
                delay((lastCallMs + 1000 - System.currentTimeMillis()).coerceIn(0, 1000))
                lastCallMs = System.currentTimeMillis()
                download(URL("$server$path?overview=full&geometries=geojson&steps=true"))
            }
        } catch (e: IOException) {
            throw RouteException("The route could not be loaded. Check your connection and try again.")
        }
        return try {
            parseWalkingRoute(body, toName, cycling)
        } catch (e: IllegalArgumentException) {
            null
        } ?: throw RouteException("No ${if (cycling) "cycling" else "walking"} route was found to this place.")
    }

    private suspend fun download(url: URL): String = withContext(Dispatchers.IO) {
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("User-Agent", "UMbloom/1.0 (Android)")
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream.bufferedReader().readText()
            } else if (connection.responseCode == HttpURLConnection.HTTP_BAD_REQUEST) {
                "{}" // the server's answer when there is no route
            } else {
                throw IOException("Route server answered ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }
}

@Serializable
private data class RouteResponse(
    val code: String = "",
    val routes: List<RouteRow> = emptyList(),
    val waypoints: List<Waypoint> = emptyList()
)
@Serializable
private data class Waypoint(val distance: Double = 0.0)
@Serializable
private data class RouteRow(
    val distance: Double, val duration: Double, val geometry: Geometry, val legs: List<Leg> = emptyList()
)
@Serializable
private data class Geometry(val coordinates: List<List<Double>>)
@Serializable
private data class Leg(val steps: List<StepRow> = emptyList())
@Serializable
private data class StepRow(
    val distance: Double = 0.0, val name: String = "", val mode: String = "", val maneuver: Maneuver
)
@Serializable
private data class Maneuver(
    val type: String = "", val modifier: String = "", @SerialName("bearing_after") val bearing: Double = 0.0
)

private val json = Json { ignoreUnknownKeys = true }

/** A place further than this from any mapped path gives no reliable route. Same limit as AI Help. */
private const val MAX_SNAP_M = 100.0

/** Returns null when there is no route that can be trusted. */
internal fun parseWalkingRoute(body: String, toName: String, cycling: Boolean = false): WalkingRoute? {
    val response = json.decodeFromString<RouteResponse>(body)
    val route = response.routes.firstOrNull()
    if (response.code != "Ok" || route == null || response.waypoints.any { it.distance > MAX_SNAP_M }) return null
    val points = route.geometry.coordinates.map { RoutePoint(lat = it[1], lng = it[0]) }
    if (points.size < 2) return null

    val steps = mutableListOf<RouteStep>()
    var atM = 0.0
    route.legs.flatMap { it.steps }.forEach { row ->
        val step = row.toStep(atM, toName, cycling)
        atM += row.distance
        // "Continue straight" without a new path name tells the user nothing.
        val nothingNew = step.turn == Turn.STRAIGHT &&
            (row.name.isBlank() || steps.lastOrNull()?.text?.endsWith(" ${row.name}") == true)
        val last = steps.lastOrNull()
        when {
            nothingNew -> {}
            // Right and at once left again, such as crossing to another path: the user goes straight on.
            last != null && step.atM - last.atM < JOG_M && step.turn.isOppositeOf(last.turn) -> {
                steps.removeAt(steps.lastIndex)
                if (row.name.isNotBlank()) steps += RouteStep(Turn.STRAIGHT, row.pushed("Continue onto ${row.name}"), last.atM)
            }
            else -> steps += step
        }
    }
    return WalkingRoute(points, route.distance, route.duration, steps)
}

private const val JOG_M = 10.0
private val lefts = setOf(Turn.LEFT, Turn.SLIGHT_LEFT)
private val rights = setOf(Turn.RIGHT, Turn.SLIGHT_RIGHT)

private fun Turn.isOppositeOf(other: Turn) =
    (this in lefts && other in rights) || (this in rights && other in lefts)

/** Short parts, such as a footpath or the wrong way of a one-way road, where the rider must get off. */
private fun StepRow.pushed(text: String): String =
    if (mode == "pushing bike") "Push your bike: " + text.replaceFirstChar { it.lowercase() } else text

private fun StepRow.toStep(atM: Double, toName: String, cycling: Boolean): RouteStep {
    val onto = if (name.isBlank()) "" else " onto $name"
    val turn = when (maneuver.type) {
        "depart" -> Turn.START
        "arrive" -> Turn.ARRIVE
        "notification" -> Turn.STRAIGHT // only the way of travelling changes, there is no turn
        else -> when (maneuver.modifier) {
            "left", "sharp left" -> Turn.LEFT
            "right", "sharp right" -> Turn.RIGHT
            "slight left" -> Turn.SLIGHT_LEFT
            "slight right" -> Turn.SLIGHT_RIGHT
            "uturn" -> Turn.U_TURN
            else -> Turn.STRAIGHT
        }
    }
    val text = when (turn) {
        Turn.START -> "${if (cycling) "Ride" else "Walk"} ${compass(maneuver.bearing)}" + if (name.isBlank()) "" else " on $name"
        Turn.ARRIVE -> "Arrive at $toName"
        Turn.LEFT -> "Turn left$onto"
        Turn.RIGHT -> "Turn right$onto"
        Turn.SLIGHT_LEFT -> "Keep left$onto"
        Turn.SLIGHT_RIGHT -> "Keep right$onto"
        Turn.U_TURN -> "Turn around"
        Turn.STRAIGHT -> "Continue straight$onto"
    }
    return RouteStep(turn, if (turn == Turn.ARRIVE) text else pushed(text), atM)
}

private fun compass(bearing: Double): String =
    listOf("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west")[
        (((bearing % 360) + 382.5) / 45).toInt() % 8
    ]
