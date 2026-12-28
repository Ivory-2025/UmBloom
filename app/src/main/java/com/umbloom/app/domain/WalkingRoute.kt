package com.umbloom.app.domain

import com.umbloom.app.util.GeoUtils
import kotlin.math.cos
import kotlin.math.max

data class RoutePoint(val lat: Double, val lng: Double)

enum class Turn { START, STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, U_TURN, ARRIVE }

/** One instruction, given [atM] metres from the start of the route. */
data class RouteStep(val turn: Turn, val text: String, val atM: Double)

data class WalkingRoute(
    val points: List<RoutePoint>,
    val distanceM: Double,
    val durationSec: Double,
    val steps: List<RouteStep>
)

/** Where the user is on the route. */
data class RouteProgress(
    val alongM: Double,
    /** Distance from the user to the nearest part of the route. */
    val offRouteM: Double,
    val remainingM: Double,
    val remainingSec: Double,
    /** The next instruction, or null once the last one has been passed. */
    val nextStep: RouteStep?
) {
    val offRoute: Boolean get() = offRouteM > OFF_ROUTE_M
    val toNextStepM: Double get() = nextStep?.let { max(0.0, it.atM - alongM) } ?: 0.0
}

/** GPS drifts beside buildings and trees, so a small distance from the line is still on the route. */
const val OFF_ROUTE_M = 50.0

/** Finds the nearest point of the route line, and from it how much is left. */
fun WalkingRoute.progressAt(lat: Double, lng: Double): RouteProgress {
    // On a few kilometres the earth is flat enough: work in metres around the user.
    val metresPerLat = 111_195.0
    val metresPerLng = metresPerLat * cos(Math.toRadians(lat))
    var lineM = 0.0
    var bestAlong = 0.0
    var bestOff = points.firstOrNull()?.let { GeoUtils.haversineM(lat, lng, it.lat, it.lng) } ?: 0.0

    points.zipWithNext { a, b ->
        val ax = (a.lng - lng) * metresPerLng
        val ay = (a.lat - lat) * metresPerLat
        val dx = (b.lng - a.lng) * metresPerLng
        val dy = (b.lat - a.lat) * metresPerLat
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0.0) 0.0 else (-(ax * dx + ay * dy) / lengthSquared).coerceIn(0.0, 1.0)
        val off = kotlin.math.hypot(ax + t * dx, ay + t * dy)
        val length = kotlin.math.sqrt(lengthSquared)
        if (off < bestOff) {
            bestOff = off
            bestAlong = lineM + t * length
        }
        lineM += length
    }

    // The line is measured here, but the route service gives the official distance.
    val along = if (lineM > 0) bestAlong / lineM * distanceM else 0.0
    val remaining = max(0.0, distanceM - along)
    return RouteProgress(
        alongM = along,
        offRouteM = bestOff,
        remainingM = remaining,
        remainingSec = if (distanceM > 0) durationSec * remaining / distanceM else 0.0,
        nextStep = steps.firstOrNull { it.turn != Turn.START && it.atM > along + PASSED_M } ?: steps.lastOrNull()
    )
}

private const val PASSED_M = 5.0

/** The line in two parts, cut [alongM] metres from the start: already walked, and still ahead. */
fun WalkingRoute.splitAt(alongM: Double): Pair<List<RoutePoint>, List<RoutePoint>> {
    val lengths = points.zipWithNext { a, b -> GeoUtils.haversineM(a.lat, a.lng, b.lat, b.lng) }
    val lineM = lengths.sum()
    if (alongM <= 0 || lineM <= 0 || distanceM <= 0) return emptyList<RoutePoint>() to points
    // As in progressAt: the line is a little longer or shorter than the official distance
    val cut = (alongM / distanceM * lineM).coerceAtMost(lineM)
    var before = 0.0
    lengths.forEachIndexed { i, length ->
        if (length > 0 && before + length >= cut) {
            val part = (cut - before) / length
            val a = points[i]
            val b = points[i + 1]
            val middle = RoutePoint(a.lat + (b.lat - a.lat) * part, a.lng + (b.lng - a.lng) * part)
            return points.take(i + 1) + middle to listOf(middle) + points.drop(i + 1)
        }
        before += length
    }
    return points to listOf(points.last())
}

/** The instruction after [step], or null when it is the last one. */
fun WalkingRoute.stepAfter(step: RouteStep): RouteStep? =
    steps.getOrNull(steps.indexOf(step) + 1).takeIf { step in steps }

/** Direction from one point to another, in degrees from north. */
fun headingBetween(from: RoutePoint, to: RoutePoint): Float {
    val east = (to.lng - from.lng) * cos(Math.toRadians(from.lat))
    val north = to.lat - from.lat
    return ((Math.toDegrees(kotlin.math.atan2(east, north)) + 360) % 360).toFloat()
}
