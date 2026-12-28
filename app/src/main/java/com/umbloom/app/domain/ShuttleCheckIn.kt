package com.umbloom.app.domain

import com.umbloom.app.data.Place
import com.umbloom.app.data.location.LocationSample
import com.umbloom.app.util.GeoUtils

/** How close to a bus stop a check-in must be. checkin_bus.sql uses the same distance. */
const val CHECK_IN_RADIUS_M = 150.0

/** A less exact position could show the user at the wrong stop. */
const val CHECK_IN_ACCURACY_M = 50f

private const val MAX_AGE_MS = 30_000L

data class NearestStop(val stop: Place, val distanceM: Double) {
    val inRange: Boolean get() = distanceM <= CHECK_IN_RADIUS_M
}

/** The bus stop closest to the phone, or null when the list has no bus stops. */
fun nearestStop(places: List<Place>, lat: Double, lng: Double): NearestStop? =
    places.filter { it.type == "bus_stop" }
        .map { NearestStop(it, GeoUtils.haversineM(lat, lng, it.lat, it.lng)) }
        .minByOrNull { it.distanceM }

/** False for an old or rough position. Android first sends the last known one, which can be from another place. */
fun LocationSample.goodForCheckIn(nowMs: Long): Boolean =
    accuracyM <= CHECK_IN_ACCURACY_M && nowMs - timeMs <= MAX_AGE_MS
