package com.umbloom.app.data

import android.content.Context

data class Place(
    val code: String,
    val name: String,
    val type: String,
    val lat: Double,
    val lng: Double
)

object PlaceRepository {
    fun load(context: Context): List<Place> =
        context.assets.open("locations.csv").bufferedReader().useLines { lines ->
            lines.drop(1).mapNotNull { line ->
                val c = line.trim().split(",")
                val lat = c.getOrNull(3)?.toDoubleOrNull()
                val lng = c.getOrNull(4)?.toDoubleOrNull()
                if (c.size >= 5 && lat != null && lng != null)
                    Place(c[0], c[1], c[2], lat, lng)
                else null
            }.toList()
        }
}