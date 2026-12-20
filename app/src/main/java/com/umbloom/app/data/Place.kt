package com.umbloom.app.data

import android.content.Context
import com.umbloom.app.data.remote.requireBackend
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

data class Place(
    val code: String,
    val name: String,
    val type: String,
    val lat: Double,
    val lng: Double
)

/** One row of the Supabase `locations` table (lat/lng can be null there). */
@Serializable
private data class PlaceRow(
    val code: String,
    val name: String,
    val type: String,
    val lat: Double? = null,
    val lng: Double? = null
)

object PlaceRepository {
    /** Offline copy bundled in the app (assets/locations.csv). */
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

    /** Reads the `locations` table (FR2.1); falls back to the CSV if offline or empty. */
    suspend fun loadWithFallback(context: Context): List<Place> = try {
        requireBackend().postgrest["locations"].select().decodeList<PlaceRow>()
            .mapNotNull { r ->
                val lat = r.lat
                val lng = r.lng
                if (lat != null && lng != null) Place(r.code, r.name, r.type, lat, lng) else null
            }
            .ifEmpty { load(context) }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        load(context)
    }
}