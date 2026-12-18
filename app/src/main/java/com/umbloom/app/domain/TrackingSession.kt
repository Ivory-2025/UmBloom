package com.umbloom.app.domain

import com.umbloom.app.data.location.LocationSample
import com.umbloom.app.util.GeoUtils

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
    private val maxSpeedMps: Double = 50.0
) {
    private var first: LocationSample? = null
    private var last: LocationSample? = null
    var distanceM = 0.0
        private set
    var acceptedPoints = 0
        private set
    private var insideCount = 0

    /** Returns true when the user has arrived at the destination. */
    fun onSample(s: LocationSample): Boolean {
        if (s.accuracyM > maxAccuracyM) return false      // accuracy gate

        val prev = last
        if (prev != null) {
            val dtSec = (s.timeMs - prev.timeMs) / 1000.0
            if (dtSec <= 0) return false
            val d = GeoUtils.haversineM(prev.lat, prev.lng, s.lat, s.lng)
            if (d / dtSec > maxSpeedMps) return false     // impossible jump
            distanceM += d
        } else {
            first = s
        }
        last = s
        acceptedPoints++

        if (destLat != null && destLng != null) {
            val toDest = GeoUtils.haversineM(s.lat, s.lng, destLat, destLng)
            insideCount = if (toDest <= arrivalRadiusM) insideCount + 1 else 0
            return insideCount >= arrivalSamplesNeeded
        }
        return false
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
