package com.umbloom.app.data

import android.content.Context
import com.umbloom.app.domain.ArrivalPoint

/** The pin of a place counts from this far away. */
private const val PIN_RADIUS_M = 40.0

/**
 * Where a walk to a place may end: at its pin or, for a faculty, at any of its buildings.
 * The buildings are in assets/faculty_buildings.csv, from OpenStreetMap (ODbL).
 */
object FacultyBuildings {
    fun arrivalPoints(context: Context, place: Place): List<ArrivalPoint> =
        listOf(ArrivalPoint(place.lat, place.lng, PIN_RADIUS_M)) +
            context.assets.open("faculty_buildings.csv").bufferedReader()
                .useLines { parseFacultyBuildings(it, place.code) }
}

/** Lines are: code,building,lat,lng,radius_m. The first line holds the column names. */
internal fun parseFacultyBuildings(lines: Sequence<String>, code: String): List<ArrivalPoint> =
    lines.drop(1).mapNotNull { line ->
        val c = line.trim().split(",")
        if (c.size != 5 || c[0] != code) return@mapNotNull null
        val lat = c[2].toDoubleOrNull()
        val lng = c[3].toDoubleOrNull()
        val radius = c[4].toDoubleOrNull()
        if (lat != null && lng != null && radius != null) ArrivalPoint(lat, lng, radius) else null
    }.toList()
