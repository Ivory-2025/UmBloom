package com.umbloom.app.domain

import com.umbloom.app.data.location.LocationSample
import com.umbloom.app.util.GeoUtils
import kotlin.math.max

data class TrackingResult(
    val distanceM: Double,
    val durationSec: Long,
    val startLat: Double, val startLng: Double,
    val endLat: Double, val endLng: Double
)

/** The user has arrived when they are within [radiusM] of this point. */
data class ArrivalPoint(val lat: Double, val lng: Double, val radiusM: Double)

/** [destination] holds every point that counts as arriving, such as each building of a faculty. */
class TrackingSession(
    private val destination: List<ArrivalPoint> = emptyList(),
    private val arrivalSamplesNeeded: Int = 3,
    private val maxAccuracyM: Float = 15f,
    // Next to tall buildings GPS is rarely better than this. It is good enough to notice an
    // arrival, but such points do not add to the distance.
    private val maxArrivalAccuracyM: Float = 35f,
    private val maxSpeedMps: Double = 50.0,
    private val minMoveM: Double = 10.0
) {
    private var first: LocationSample? = null
    private var last: LocationSample? = null
    private var lastCounted: LocationSample? = null   // the distance is counted up to this point
    private var stepsCounted = 0
    var distanceM = 0.0
        private set
    var acceptedPoints = 0
        private set
    private var insideCount = 0
    private var lastSeenMs = Long.MIN_VALUE

    // A point only counts once the user has been outside it. Otherwise a walk that starts at one
    // building of a faculty and goes to another one would end at once.
    private val reachable = mutableSetOf<ArrivalPoint>()

    /** Straight-line distance left to the nearest point of the destination. */
    var remainingM: Double? = null
        private set

    val elapsedSec: Long
        get() = ((last?.timeMs ?: 0L) - (first?.timeMs ?: 0L)) / 1000

    /**
     * Returns true when the user has arrived at the destination.
     * [steps] is the step count so far, or null when steps are not counted (cycling).
     */
    fun onSample(s: LocationSample, steps: Int? = null): Boolean {
        if (s.accuracyM > maxArrivalAccuracyM || s.timeMs <= lastSeenMs) return false
        lastSeenMs = s.timeMs
        if (s.accuracyM <= maxAccuracyM) {
            if (!record(s, steps)) return false
        } else if (first == null) {
            return false
        }
        return hasArrived(s)
    }

    /** Adds an accurate point to the trip. Returns false for an impossible jump. */
    private fun record(s: LocationSample, steps: Int?): Boolean {
        val prev = last
        if (prev != null) {
            val dtSec = (s.timeMs - prev.timeMs) / 1000.0
            val d = GeoUtils.haversineM(prev.lat, prev.lng, s.lat, s.lng)
            if (d / dtSec > maxSpeedMps) return false     // impossible jump
            countDistance(s, steps)
        } else {
            first = s
            lastCounted = s
        }
        last = s
        acceptedPoints++
        return true
    }

    private fun hasArrived(s: LocationSample): Boolean {
        if (destination.isEmpty()) return false
        val distances = destination.associateWith { GeoUtils.haversineM(s.lat, s.lng, it.lat, it.lng) }
        if (s.accuracyM <= maxAccuracyM) {
            distances.forEach { (point, d) -> if (d > point.radiusM) reachable += point }
        }
        val open = distances.filterKeys { it in reachable }
        remainingM = open.ifEmpty { distances }.values.min()
        insideCount = if (open.any { (point, d) -> d <= point.radiusM }) insideCount + 1 else 0
        return insideCount >= arrivalSamplesNeeded
    }

    /**
     * GPS drifts by a few metres while the phone is still. A move only counts once it is larger
     * than that drift and, when steps are counted, the user has taken new steps.
     */
    private fun countDistance(s: LocationSample, steps: Int?) {
        val from = lastCounted ?: return
        val moved = GeoUtils.haversineM(from.lat, from.lng, s.lat, s.lng)
        if (moved < max(minMoveM, s.accuracyM.toDouble())) return
        if (steps != null && steps <= stepsCounted) return
        distanceM += moved
        lastCounted = s
        stepsCounted = steps ?: 0
    }

    fun result(): TrackingResult? {
        val f = first ?: return null
        val l = last ?: return null
        return TrackingResult(
            distanceM, (l.timeMs - f.timeMs) / 1000,
            f.lat, f.lng, l.lat, l.lng
        )
    }
}
