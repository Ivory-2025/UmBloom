package com.umbloom.app.data.location

import kotlinx.coroutines.flow.Flow

data class LocationSample(
    val lat: Double,
    val lng: Double,
    val accuracyM: Float,
    val timeMs: Long
)

interface LocationSource {
    fun samples(): Flow<LocationSample>
}
