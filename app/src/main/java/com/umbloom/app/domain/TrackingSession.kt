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

class TrackingSession(
    private val destLat: Double? = null,
    private val destLng: Double? = null,
    private val arrivalRadiusM: Double = 30.0,
    private val arrivalSamplesNeeded: Int = 3,
    private val maxAccuracyM: Float = 15f,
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

    /** Straight-line distance left to the destination. */
    var remainingM: Double? = null
        private set

    val elapsedSec: Long
        get() = ((last?.timeMs ?: 0L) - (first?.timeMs ?: 0L)) / 1000

    /**
     * Returns true when the user has arrived at the destination.
     * [steps] is the step count so far, or null when steps are not counted (cycling, replay).
     */
    fun onSample(s: LocationSample, steps: Int? = null): Boolean {
        if (s.accuracyM > maxAccuracyM) return false      // accuracy gate

        val prev = last
        if (prev != null) {
            val dtSec = (s.timeMs - prev.timeMs) / 1000.0
            if (dtSec <= 0) return false
            val d = GeoUtils.haversineM(prev.lat, prev.lng, s.lat, s.lng)
            if (d / dtSec > maxSpeedMps) return false     // impossible jump
            countDistance(s, steps)
        } else {
            first = s
            lastCounted = s
        }
        last = s
        acceptedPoints++

        if (destLat != null && destLng != null) {
            val toDest = GeoUtils.haversineM(s.lat, s.lng, destLat, destLng)
            remainingM = toDest
            insideCount = if (toDest <= arrivalRadiusM) insideCount + 1 else 0
            return insideCount >= arrivalSamplesNeeded
        }
        return false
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
